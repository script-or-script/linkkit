<#
  LINK KIT - build sem Gradle (javac + d8 + aapt2 + zipalign + apksigner)

  Uso:
    ./build.ps1

  A chave de assinatura fica FORA da arvore do repositorio (variavel
  LINKKIT_KEYSTORE). Sem ela, o build gera APK nao assinado e avisa - assim um
  clone limpo ainda compila.

  Duas armadilhas de ambiente ja' resolvidas aqui:
    - d8.bat/apksigner.bat expandem "%" no cmd: o build roda num diretorio
      temporario sem "%" no caminho;
    - aapt2 recusa manifesto com BOM: o arquivo e' gravado sem BOM.
#>
param(
    [string]$Out = "",
    [string]$Keystore = $env:LINKKIT_KEYSTORE,
    [string]$Alias = "linkkit"
)

$ErrorActionPreference = "Stop"

$S     = if ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT }
         else { "$env:LOCALAPPDATA\Android\Sdk" }

# Versao numerica a partir do nome do diretorio. "android-34" e "34.0.0"
# precisam funcionar: [version]"34" lanca excecao, entao completa com .0.
function ComoVersao($nome) {
    $n = ($nome -replace '[^0-9]', '.').Trim('.')
    if (-not $n) { return $null }
    $partes = $n -split '\.'
    while ($partes.Count -lt 4) { $partes += '0' }
    try { return [version]($partes -join '.') } catch { return $null }
}

# build-tools e plataforma: a maior instalada, comparada numericamente.
function Maior($pai, $filtro) {
    $p = Join-Path $S $pai
    if (-not (Test-Path $p)) { throw "nao achei $p - instale o SDK do Android" }
    $itens = @(Get-ChildItem $p -Directory |
        Where-Object { $_.Name -match $filtro } |
        ForEach-Object {
            $v = ComoVersao $_.Name
            if ($null -ne $v) { [pscustomobject]@{ V = $v; Dir = $_ } }
        })
    if ($itens.Count -eq 0) { throw "nao achei nenhum $pai\* com versao em $p" }
    ($itens | Sort-Object V | Select-Object -Last 1).Dir
}

$BTdir = Maior "build-tools" '^\d+(\.\d+)+$'
$Plat  = Maior "platforms" '^android-\d+(\.\d+)?$'
$BT    = $BTdir.FullName
$AJAR  = Join-Path $Plat.FullName "android.jar"

# JDK: JAVA_HOME, depois o PATH, depois os diretorios padrao - e em todos os
# casos conferindo a versao, porque um JDK 8 aceito aqui morre depois em
# "javac --release 17" com uma mensagem que nao explica nada.
function VersaoDoJdk($raizJdk) {
    $javac = Join-Path $raizJdk "bin\javac.exe"
    if (-not (Test-Path $javac)) { return $null }
    $saida = & $javac -version 2>&1 | Select-Object -First 1
    if ($saida -match '(\d+)') { return [int]$Matches[1] }
    return $null
}

$candidatos = @()
if ($env:JAVA_HOME) { $candidatos += $env:JAVA_HOME }
$javacPath = Get-Command javac.exe -ErrorAction SilentlyContinue
if ($javacPath) { $candidatos += (Split-Path -Parent (Split-Path -Parent $javacPath.Source)) }
foreach ($raiz in @("C:\Program Files\Java", "$env:LOCALAPPDATA\Programs\Eclipse Adoptium", "C:\Program Files\Eclipse Adoptium")) {
    if (Test-Path $raiz) {
        $candidatos += (Get-ChildItem $raiz -Directory -ErrorAction SilentlyContinue |
            ForEach-Object { $_.FullName })
    }
}

$JDK = $null
$melhor = 0
foreach ($c in $candidatos) {
    $v = VersaoDoJdk $c
    if ($null -ne $v -and $v -ge 17 -and $v -gt $melhor) { $melhor = $v; $JDK = $c }
}
if (-not $JDK) {
    throw "nao achei um JDK 17+. Defina JAVA_HOME ou ponha o javac 17+ no PATH."
}

$AAPT2 = Join-Path $BT "aapt2.exe"
$D8    = Join-Path $BT "d8.bat"
$ZIPAL = Join-Path $BT "zipalign.exe"
$SIGN  = Join-Path $BT "apksigner.bat"

$Raiz = Split-Path -Parent $MyInvocation.MyCommand.Path
$App  = Join-Path $Raiz "app"
if ([string]::IsNullOrWhiteSpace($Out)) { $Out = Join-Path $Raiz "out" }
New-Item -ItemType Directory -Force -Path $Out | Out-Null

$W = Join-Path $env:TEMP "linkkit_build"
if (Test-Path $W) { Remove-Item -Recurse -Force $W }
New-Item -ItemType Directory -Force -Path $W | Out-Null

$nomeApk = "linkkit.apk"

Write-Host "LINK KIT"
Write-Host "  jdk        : $JDK"
Write-Host "  build-tools: $BT"
Write-Host "  platform   : $AJAR"
Write-Host "  saida      : $(Join-Path $Out $nomeApk)"

# 1. manifesto sem BOM (aapt2 recusa BOM)
$manifesto = [System.IO.File]::ReadAllText((Join-Path $App "AndroidManifest.xml"))
[System.IO.File]::WriteAllText((Join-Path $W "AndroidManifest.xml"), $manifesto,
    (New-Object System.Text.UTF8Encoding($false)))

# 2. recursos + assets
& $AAPT2 compile --dir (Join-Path $App "res") -o (Join-Path $W "res.zip")
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile falhou" }

$genDir = New-Item -ItemType Directory -Force -Path (Join-Path $W "gen")
$assetsDir = Join-Path $App "assets"
$argsLink = @(
    "link", "-o", (Join-Path $W "base-unsigned.apk"),
    "-I", $AJAR,
    "--manifest", (Join-Path $W "AndroidManifest.xml"),
    "--auto-add-overlay",
    "-R", (Join-Path $W "res.zip"),
    "--java", $genDir
)
if (Test-Path $assetsDir) { $argsLink += @("-A", $assetsDir) }
& $AAPT2 @argsLink
if ($LASTEXITCODE -ne 0) { throw "aapt2 link falhou" }

# 3. Java
$classes = New-Item -ItemType Directory -Force -Path (Join-Path $W "classes")
$src = @(Get-ChildItem -Recurse -Filter *.java (Join-Path $App "src") | ForEach-Object { $_.FullName })
$rJava = Join-Path $genDir "dev\linkkit\R.java"
if (Test-Path $rJava) { $src += $rJava }
& "$JDK\bin\javac.exe" --release 17 -classpath $AJAR -d $classes $src
if ($LASTEXITCODE -ne 0) { throw "javac falhou" }

# 4. dex
$dexDir = New-Item -ItemType Directory -Force -Path (Join-Path $W "dex")
$classFiles = @(Get-ChildItem -Recurse -Filter *.class $classes | ForEach-Object { $_.FullName })
if ($classFiles.Count -eq 0) { throw "nenhuma classe compilada" }
& $D8 --lib $AJAR --min-api 21 --output $dexDir $classFiles
if ($LASTEXITCODE -ne 0) { throw "d8 falhou" }

# 5. empacota
Copy-Item (Join-Path $W "base-unsigned.apk") (Join-Path $W "unsigned.apk") -Force
Push-Location (Join-Path $W "dex")
& "$JDK\bin\jar.exe" uf (Join-Path $W "unsigned.apk") classes.dex
Pop-Location
if ($LASTEXITCODE -ne 0) { throw "jar uf falhou" }

& $ZIPAL -f 4 (Join-Path $W "unsigned.apk") (Join-Path $W "aligned.apk")
if ($LASTEXITCODE -ne 0) { throw "zipalign falhou" }

# 6. assina, se houver chave fora da arvore
$saida = Join-Path $Out $nomeApk
if ([string]::IsNullOrWhiteSpace($Keystore) -or -not (Test-Path $Keystore)) {
    Copy-Item (Join-Path $W "aligned.apk") $saida -Force
    Write-Host ""
    Write-Host "AVISO: chave de assinatura nao encontrada (LINKKIT_KEYSTORE)."
    Write-Host "       APK gerado NAO assinado - serve para build local, nao para"
    Write-Host "       distribuir. Veja docs/BUILD.md."
} else {
    & $SIGN sign --ks $Keystore --ks-key-alias $Alias `
        --ks-pass env:LINKKIT_KS_PASS --key-pass env:LINKKIT_KEY_PASS `
        --out $saida (Join-Path $W "aligned.apk")
    if ($LASTEXITCODE -ne 0) { throw "apksigner falhou" }
}
Write-Host "OK $saida"

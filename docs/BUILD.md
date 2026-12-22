# Build

No Gradle. `javac` + `d8` + `aapt2` + `zipalign` + `apksigner`, all from the
Android SDK.

## Requirements

- JDK 17 or newer (`JAVA_HOME`, `javac` on `PATH`, or a JDK under
  `C:\Program Files\Java`, `C:\Program Files\Eclipse Adoptium` or
  `%LOCALAPPDATA%\Programs\Eclipse Adoptium`)
- Android SDK with `build-tools` and a platform. The script takes the highest
  installed version of each, so it is not pinned to a release.
- `adb` with an authorised device, for install

`build.ps1` looks for the SDK at `$env:ANDROID_SDK_ROOT`, falling back to
`%LOCALAPPDATA%\Android\Sdk`.

## The output

```powershell
./build.ps1
# out/linkkit.apk — manager + all four vectors, one APK
```

## Signing

**The signing key lives outside the repository.** Keep it out of any folder that
might get zipped or shared, and back it up separately from the code.

```
LINKKIT_KEYSTORE   path to the .jks
LINKKIT_KS_PASS    keystore password
LINKKIT_KEY_PASS   key password
```

The key alias defaults to `linkkit`; pass `-Alias <name>` to `build.ps1` if
your key uses another alias.

```powershell
$env:LINKKIT_KEYSTORE = "C:\Users\<you>\linkkit-keys\linkkit-release.jks"
$env:LINKKIT_KS_PASS  = "..."
$env:LINKKIT_KEY_PASS = "..."
./build.ps1
```

With no key present the build still succeeds and produces an **unsigned** APK,
with a warning. That is so a clean clone builds; it is not distributable.

`*.jks`, `*.keystore` and `*.p12` are in `.gitignore` — the one exception is
`app/assets/selfsigned.p12`, the 127.0.0.1 test certificate with the public
password `linkkit` (it signs nothing; see below).

## Environment traps

Each of these cost a build cycle and is not obvious from the error message.

**`%` in the working path breaks `d8.bat` and `apksigner.bat`.**
They are `.bat` files, and `cmd.exe` expands `%VAR%` before the JVM sees the
argument. A folder named `my%20project` reaches `d8` as `my0project`, and it fails
with `NoSuchFileException` on a file that plainly exists. `build.ps1` therefore does all its work in a temp directory
with no `%` in the path and copies the APK back.

**`aapt2` rejects a manifest with a BOM.** Writing the manifest with
PowerShell's default `Set-Content -Encoding utf8` inserts a BOM before `<?xml`,
and `aapt2` reports `not well-formed (invalid token)` on a line that looks
fine. The script writes with `UTF8Encoding($false)`.

**`--` inside an XML comment is invalid XML.** A comment containing
`--target` fails to parse. Reword it.

**`-bootclasspath` is not allowed with `--release`.** Use
`javac --release 17 -classpath <android.jar>`; `-source 17 -target 17` with
`-bootclasspath` is refused outright.

**Assets need `-A`.** `aapt2 link` does not pick up `app/assets/` unless you
pass `-A app/assets`; `build.ps1` does. Without it the canary page is missing
and the probe reports "could not open canary.html".

**The TLS test certificate is PKCS12 with 3DES and SHA-1 MAC.** RSA-4096/SHA-256
PKCS12 files written by a modern JDK (`keytool -genkeypair` default) fail on
Android 10 with `NoSuchAlgorithmException: 1.2.840.113549.1.5.12 SecretKeyFactory
not available`. `app/assets/selfsigned.p12` was built with
`openssl pkcs12 -export -keypbe PBE-SHA1-3DES -certpbe PBE-SHA1-3DES -macalg sha1`
(CN=127.0.0.1, SAN `IP:127.0.0.1`, password `linkkit`). If the TLS listener
does not start, the log says `TLS server did not start` and the probe still runs
on plain HTTP.

## Reproducing the release

```powershell
$env:LINKKIT_KEYSTORE  = "<...>\linkkit-release.jks"
$env:LINKKIT_KS_PASS   = "<...>"
$env:LINKKIT_KEY_PASS  = "<...>"
./build.ps1
```

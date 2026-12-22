# -*- coding: utf-8 -*-
"""Gera o banner e o icone do LINK KIT.

Versionado para poder re-renderizar: `python assets/make-art.py`.
O icone e' fundo BRANCO cheio com o elo da corrente em azul-marinho; o banner
usa a mesma marca sobre o azul-marinho profundo do app.

Dependencia: Pillow. Fontes do Windows (Arial Black / Arial / Consolas).
"""
import math
import os
from PIL import Image, ImageDraw, ImageFont

F = lambda n: r"C:\Windows\Fonts\%s" % n
AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.dirname(AQUI)

BRANCO = (255, 255, 255)
NAVY = (11, 42, 91)        # #0B2A5B - azul-marinho do icone
NAVY_ESCURO = (7, 17, 31)  # #07111F - fundo do app
AZUL = (76, 141, 255)      # #4C8DFF - acento
CINZA = (163, 180, 202)
CINZA3 = (110, 131, 160)


def elo_rotacionado(tam, cor_fundo):
    """Elo de corrente: dois 'C' encaixados com barra central (geometria do
    icone link do Material, em grade 24), girado 45 graus. Desenhado num
    canvas proprio e girado; cor_fundo e' usado para o recorte interno."""
    S = 4  # supersampling
    N = tam * S
    camada = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(camada)
    u = N / 24.0

    def r(x0, y0, x1, y1, rad, cor):
        d.rounded_rectangle([x0 * u, y0 * u, x1 * u, y1 * u], radius=rad * u, fill=cor)

    # C esquerdo: externo [2,7,11,17] r=5 ; recorte [3.9,8.9,13,15.1] r=3.1
    r(2, 7, 11, 17, 5, NAVY)
    r(3.9, 8.9, 13, 15.1, 3.1, cor_fundo + (255,))
    # C direito: espelho
    r(13, 7, 22, 17, 5, NAVY)
    r(11, 8.9, 20.1, 15.1, 3.1, cor_fundo + (255,))
    # barra central
    d.rectangle([8 * u, 11 * u, 16 * u, 13 * u], fill=NAVY)

    camada = camada.resize((tam, tam), Image.LANCZOS)
    return camada.rotate(-45, resample=Image.BICUBIC, center=(tam / 2, tam / 2))


def banner():
    W, H = 1280, 660
    im = Image.new("RGB", (W, H), NAVY_ESCURO)
    d = ImageDraw.Draw(im)

    # grade discreta na metade esquerda
    for x in range(0, 760, 34):
        d.line([(x, 0), (x, H)], fill=(10, 22, 40))
    for y in range(0, H, 34):
        d.line([(0, y), (760, y)], fill=(10, 22, 40))

    # halo azul atras do aparelho
    for i in range(70):
        raio = 430 - i * 5
        if raio <= 0:
            break
        a = max(0, 90 - i)
        tom = (NAVY_ESCURO[0] + a // 3, NAVY_ESCURO[1] + a // 2, NAVY_ESCURO[2] + a)
        d.ellipse([1010 - raio, 330 - raio, 1010 + raio, 330 + raio], outline=tom)

    # ---- mockup do aparelho ----
    cx, cy = 1010, 340
    pw, ph = 232, 470

    d.rounded_rectangle([cx - pw // 2 + 14, cy - ph // 2 + 18,
                         cx + pw // 2 + 14, cy + ph // 2 + 18], radius=34, fill=(3, 7, 14))
    for k in range(7):
        v = 120 - k * 14
        d.rounded_rectangle([cx - pw // 2 - 7 + k, cy - ph // 2 - 7 + k,
                             cx + pw // 2 + 7 - k, cy + ph // 2 + 7 - k],
                            radius=34, outline=(v, v + 20, v + 45))
    d.rounded_rectangle([cx - pw // 2, cy - ph // 2, cx + pw // 2, cy + ph // 2], radius=27, fill=NAVY_ESCURO)

    x0 = cx - pw // 2 + 20
    x1 = cx + pw // 2 - 20
    d.rounded_rectangle([x0, cy - ph // 2 + 44, x1, cy - ph // 2 + 78],
                        radius=10, fill=(14, 28, 48), outline=(32, 57, 92))
    d.text((x0 + 12, cy - ph // 2 + 52), "https://…", font=ImageFont.truetype(F("consola.ttf"), 15),
           fill=CINZA)

    d.rounded_rectangle([x0, cy - ph // 2 + 96, x1, cy + ph // 2 - 70],
                        radius=8, fill=(14, 28, 48), outline=(32, 57, 92))
    for i in range(5):
        yy = cy - ph // 2 + 116 + i * 22
        w = (x1 - x0 - 28) if i % 2 == 0 else (x1 - x0 - 70)
        d.rounded_rectangle([x0 + 14, yy, x0 + 14 + w, yy + 8], radius=4, fill=(28, 50, 78))

    oy = cy + ph // 2 - 86
    d.rounded_rectangle([x0, oy, x1, oy + 58], radius=10, fill=NAVY, outline=AZUL, width=2)
    d.text((x0 + 12, oy + 8), "CALLBACK", font=ImageFont.truetype(F("consola.ttf"), 13), fill=AZUL)
    d.text((x0 + 12, oy + 27), "myapp://cb?code=…", font=ImageFont.truetype(F("consola.ttf"), 14), fill=BRANCO)

    # ---- marca: tile branco com elo azul-marinho ----
    lado = 140
    d.rounded_rectangle([72, 146, 72 + lado, 146 + lado], radius=32, fill=BRANCO)
    elo_img = elo_rotacionado(lado, BRANCO)
    im.paste(elo_img, (72, 146), elo_img)

    d.text((246, 132), "LINK KIT", font=ImageFont.truetype(F("ariblk.ttf"), 88), fill=BRANCO)
    d.text((250, 244), "Android link & WebView testing kit",
           font=ImageFont.truetype(F("arial.ttf"), 28), fill=CINZA)

    fm = ImageFont.truetype(F("consola.ttf"), 20)
    d.text((250, 298), "deep links   ·   webview probe", font=fm, fill=AZUL)
    d.text((250, 326), "webview renderer   ·   clipboard", font=fm, fill=AZUL)

    d.line([250, 376, 706, 376], fill=(32, 57, 92), width=2)
    fx = ImageFont.truetype(F("consola.ttf"), 16)
    d.text((250, 396), "one binary · target picked on the device", font=fx, fill=CINZA3)
    d.text((250, 420), "enumerates every deep link on the phone · spawns from inside", font=fx, fill=CINZA3)

    d.text((250, 486), "Android 5.0 (API 21) and up", font=fm, fill=BRANCO)
    d.text((250, 520), "authorised testing only", font=fx, fill=CINZA3)

    im.save(os.path.join(AQUI, "banner.png"))
    return im.size


def icone(tam):
    """Fundo TOTAL branco, elo em azul-marinho, sangrando ate' a borda."""
    im = Image.new("RGBA", (tam, tam), (255, 255, 255, 255))
    quad = int(tam * 0.74)
    desenho = elo_rotacionado(quad, BRANCO)
    off = (tam - quad) // 2
    im.paste(desenho, (off, off), desenho)
    return im


if __name__ == "__main__":
    print("banner", banner())
    for nome, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96,
                     "xxhdpi": 144, "xxxhdpi": 192}.items():
        pasta = os.path.join(RAIZ, "app", "res", "mipmap-" + nome)
        os.makedirs(pasta, exist_ok=True)
        icone(px).save(os.path.join(pasta, "ic_launcher.png"))
        print("icone", nome, px)

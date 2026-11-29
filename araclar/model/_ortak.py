"""3B şampiyon modellerinin doku ve silah üretiminde ortak yardımcılar (araclar/model/<id>.py bunları kullanır:
`from _ortak import *`). Çalıştırma: `python araclar/modeller.py [id ...]`.

Ortak kitaplık üç dosya (docs/MODEL_REHBERI.md → "Doku kitaplığı"):
    _ortak.py   temel: küp açılımı (kutu, yuz, boya), renk (hex_, ton, karistir, gur, merdiven_kur), silah, kaydet
    _doku.py    1 piksel = 1 texel "elle boyanmış" boyayıcılar: ton merdiveni + titreşim, pul, karın plakası, kemik, damar,
                yara, diş (yaratık); metal, kıvrımlı kumaş (insan ek parçası, kılıç)
    _minik.py   2 kat çözünürlük tuvali (Tuval), malzemeler (kürk, kumaş, deri), 3B benek (kutu3b), minik gövde, minik yüz

Doku yerleşimi Java'daki texOffs ile aynıdır. Bir küp (w, h, d) texOffs(u, v)'de şu alanı kaplar:

        u        u+d      u+d+w    u+d+2w
    v   +--------+--------+--------+
        |        |  ÜST   |  ALT   |            genişlik 2*(w+d), yükseklik d+h
    v+d +--------+--------+--------+--------+
        |  SAĞ   |   ÖN   |  SOL   |  ARKA  |   (SAĞ = modelin sağı, bakana göre solda)
  v+d+h +--------+--------+--------+--------+
        u        u+d      u+d+w    u+2d+w   u+2d+2w

Çıktılar:
    doku   src/main/resources/assets/sampiyonlar/textures/model/<id>.png
    silah  assets/sampiyonlar/items/silah/<ad>.json + models/item/silah/<ad>.json + textures/item/silah/<ad>.png
"""
import colorsys
import json
import math
import os
import random

from PIL import Image

import sys as _sys, os as _os
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), ".."))
import parcalar  # noqa: E402  (içerik seti: icerik/lol)
_VARLIK = str(parcalar.VARLIK)
DOKU_KOK = os.path.join(_VARLIK, "textures", "model")


# --- Renk ----------------------------------------------------------------------------------------------------------

def golge(renk, oran):
    """Rengi oranla koyulaştır / aç (alfa 255). Düz çarpma: ton kaymaz (metal, kemik); canlı malzemede ton() daha iyi."""
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def hex_(s):
    """"#d8a868" → (216, 168, 104)."""
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16))


def _kaydir(h, hedef, miktar):
    """Rengin tonunu (0..1 çember) hedefe doğru en kısa yoldan, hedefi aşmadan kaydır."""
    fark = (hedef - h + 0.5) % 1.0 - 0.5
    adim = max(-abs(fark), min(abs(fark), math.copysign(miktar, fark)))
    return (h + adim) % 1.0


def ton(renk, k):
    """Ton kaydırmalı açma / koyulaştırma. k = 0 aynı renk; -1 bir ton koyu (biraz mora), +1 bir ton açık (biraz sarıya).
    Elle boyanmış görünüşün yarısı budur: gölge düz koyu değil soğuk, ışık düz açık değil sıcak."""
    if k == 0:
        return tuple(renk[:3]) + (255,)
    r, g, b = (c / 255 for c in renk[:3])
    h, l, s = colorsys.rgb_to_hls(r, g, b)
    if k < 0:
        l = l * max(0.0, 1 + 0.16 * k)
        s = min(1.0, s * (1 - 0.05 * k))
        h = _kaydir(h, 0.72, -k * 0.016)
    else:
        l = l + (1 - l) * min(1.0, 0.14 * k)
        s = s * max(0.0, 1 - 0.05 * k)
        h = _kaydir(h, 0.13, k * 0.018)
    r, g, b = colorsys.hls_to_rgb(h, l, s)
    return (round(r * 255), round(g * 255), round(b * 255), 255)


def karistir(a, b, oran):
    """a'dan b'ye oran kadar (0 = a, 1 = b)."""
    return tuple(round(a[i] + (b[i] - a[i]) * oran) for i in range(3)) + (255,)


def gur(x, y, tohum=0):
    """Konuma bağlı sabit gürültü 0..1 (her çalıştırmada aynı; random.Random'dan farklı olarak çağrı sırasına bağlı değil)."""
    n = (x * 374761393 + y * 668265263 + tohum * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def merdiven_kur(renk, n=7, koyu=-4.5, acik=3.0):
    """Tek renkten koyu → açık ton merdiveni (n basamak, ton() ile: gölgeler mora, ışıklar sarıya kayar). Doymaz Canavar'ın
    elle seçilmiş merdivenleri (DERI, KARIN...) gibi kullanılır: _doku.merdiven(ramp, değer, x, y). Orta basamak (n // 2)
    ana renge yakın durur."""
    return [ton(renk, koyu + (acik - koyu) * i / (n - 1))[:3] for i in range(n)]


# --- Kutu boyama -----------------------------------------------------------------------------------------------------


def yeni(en, boy):
    return Image.new("RGBA", (en, boy), (0, 0, 0, 0))


def kutu(img, u, v, w, h, d, renk, gurultu=0.08, kenar=0.7, tohum=0, alt_golge=0.0):
    """Bir küpün açılımını boya: üst yüz biraz açık, yanlar taban, yüz kenarları koyu, hafif piksel gürültüsü.
    alt_golge > 0: yan yüzler aşağı doğru o kadar koyulaşır (hacim hissi)."""
    r = random.Random(tohum)
    gen, yuk = 2 * (w + d), d + h
    for x in range(gen):
        for y in range(yuk):
            ust = y < d
            if ust and not (d <= x < d + 2 * w):
                continue  # açılımın boş köşeleri
            oran = (1.12 if ust else 1.0) * (1 + r.uniform(-gurultu, gurultu))
            if not ust and alt_golge and h > 1:
                oran *= 1 - alt_golge * (y - d) / (h - 1)
            yuz_kenar = y in (0, yuk - 1) or (not ust and y == d) or x in (0, gen - 1)
            if ust:
                if x in (d, d + w - 1, d + w, d + 2 * w - 1):
                    yuz_kenar = True
            else:
                for sinir in (d, d + w, 2 * d + w):
                    if x in (sinir - 1, sinir):
                        yuz_kenar = True
            if yuz_kenar:
                oran *= kenar
            img.putpixel((u + x, v + y), golge(renk, oran))


def yuz(u, v, w, h, d, ad):
    """Bir küpün yüzünün dokudaki dikdörtgeni (x0, y0, x1, y1), x1/y1 hariç. ad: on, arka, sag, sol, ust, alt."""
    return {
        "ust": (u + d, v, u + d + w, v + d),
        "alt": (u + d + w, v, u + d + 2 * w, v + d),
        "sag": (u, v + d, u + d, v + d + h),
        "on": (u + d, v + d, u + d + w, v + d + h),
        "sol": (u + d + w, v + d, u + 2 * d + w, v + d + h),
        "arka": (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h),
    }[ad]


def boya(img, dikdortgen, renk, desen=None):
    """Dikdörtgeni düz renkle (ya da desen(x, y) → oran ile) doldur."""
    x0, y0, x1, y1 = dikdortgen
    for x in range(x0, x1):
        for y in range(y0, y1):
            img.putpixel((x, y), golge(renk, desen(x - x0, y - y0) if desen else 1.0))


def nokta(img, x, y, renk, oran=1.0):
    img.putpixel((x, y), golge(renk, oran))


def kaydet(img, ad):
    os.makedirs(DOKU_KOK, exist_ok=True)
    img.save(os.path.join(DOKU_KOK, ad + ".png"))


# --- Minik iskelet (client/model/MinikIskelet) ---------------------------------------------------------------------

def minik_govde(ten, giysi, bacak=None, goz=(40, 30, 30), tohum=0):
    """Ortak minik gövdenin 128x64 dokusu (MinikIskelet.DOKU_EN/BOY): sol üst çeyrek (x < 64, y < 32) burada boyanır, geri
    kalanı şampiyonun ek parçalarına kalır. ten: kafa ve eller, giysi: gövde ve kollar, bacak: pantolon (verilmezse giysinin
    koyusu). Yüz sade: iki göz, yanak. Daha ayrıntılı (2 kat çözünürlük, kürk / kumaş deseni) gövde: _minik.py."""
    img = yeni(128, 64)
    bacak = bacak or golge(giysi, 0.7)
    kutu(img, 0, 0, 9, 8, 8, ten, gurultu=0.05, kenar=0.82, tohum=tohum + 1, alt_golge=0.1)      # kafa
    kutu(img, 0, 16, 7, 7, 4, giysi, kenar=0.75, tohum=tohum + 2, alt_golge=0.15)                # gövde
    kutu(img, 24, 16, 2, 6, 2, giysi, kenar=0.8, tohum=tohum + 3)                                # kol
    kutu(img, 36, 16, 3, 4, 3, bacak, kenar=0.78, tohum=tohum + 4)                               # bacak
    kutu(img, 48, 16, 3, 9, 3, giysi, kenar=0.8, tohum=tohum + 5)                                # birinci şahıs kolu
    # eller: kolun alt iki satırı ten rengi (üçüncü ve birinci şahıs kolunda)
    for (u, v, w, h, d) in ((24, 16, 2, 6, 2), (48, 16, 3, 9, 3)):
        for x in range(u, u + 2 * (w + d)):
            for y in range(v + d + h - 2, v + d + h):
                nokta(img, x, y, ten, 0.92)
    # ayak: bacağın alt satırı koyu
    for x in range(36, 48):
        nokta(img, x, 22, bacak, 0.6)
    # yüz (kafanın ön yüzü): gözler iki piksel yüksek, beyaz parıltı, pembe yanak
    x0, y0, _, _ = yuz(0, 0, 9, 8, 8, "on")
    for gx in (x0 + 2, x0 + 6):
        nokta(img, gx, y0 + 4, goz)
        nokta(img, gx, y0 + 5, goz)
    nokta(img, x0 + 1, y0 + 6, (232, 150, 140))
    nokta(img, x0 + 7, y0 + 6, (232, 150, 140))
    nokta(img, x0 + 4, y0 + 6, golge(ten, 0.7))  # ağız
    return img


# --- Silah (elde çizilen eşya modeli) ------------------------------------------------------------------------------

# Tutuş ayarları (models/item "display"): kılıç gibi dikey modellenen (uç +Y, kabza altta, x=z=8 ekseninde) silahlar için.
# Değerler kral_muhafizi kılıcıyla ModelTest ekran görüntülerinden ayarlandı; aynı biçimde modellenen silah bunu kullanır.
TUTUS_DIK = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 90, -22], "translation": [1.13, 1.2, 1.13], "scale": [0.6, 0.6, 0.6]},
    "firstperson_lefthand": {"rotation": [0, 90, -22], "translation": [1.13, 1.2, 1.13], "scale": [0.6, 0.6, 0.6]},
}


def silah(ad, kutular, doku, tutus=None):
    """Elde çizilen 3B silahı yazar (envantere girmez; ModelKurucu.silah(ad) kullanır).

    kutular: [(x, y, z, w, h, d, u, v), ...] eşya modeli uzayında (0..16; taşabilir, -16..32), y yukarı; (u, v) kutunun
             dokudaki açılımının sol üst köşesi (yukarıdaki küp açılımı; `kutu()` ile boyanır).
    doku:    kare PIL resmi (16, 32 ya da 64 piksel).
    tutus:   "display" sözlüğü (verilmezse TUTUS_DIK)."""
    boyut = doku.size[0]
    assert doku.size[0] == doku.size[1], "silah dokusu kare olmalı"
    k = 16.0 / boyut

    def uv(x0, y0, x1, y1):
        return [round(x0 * k, 4), round(y0 * k, 4), round(x1 * k, 4), round(y1 * k, 4)]

    elemanlar = []
    for (x, y, z, w, h, d, u, v) in kutular:
        elemanlar.append({
            "from": [x, y, z], "to": [x + w, y + h, z + d],
            "faces": {
                "up": {"uv": uv(u + d, v, u + d + w, v + d), "texture": "#0"},
                "down": {"uv": uv(u + d + w, v, u + d + 2 * w, v + d), "texture": "#0"},
                "west": {"uv": uv(u, v + d, u + d, v + d + h), "texture": "#0"},
                "north": {"uv": uv(u + d, v + d, u + d + w, v + d + h), "texture": "#0"},
                "east": {"uv": uv(u + d + w, v + d, u + 2 * d + w, v + d + h), "texture": "#0"},
                "south": {"uv": uv(u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h), "texture": "#0"},
            },
        })
    model = {
        "textures": {"0": "sampiyonlar:item/silah/" + ad, "particle": "sampiyonlar:item/silah/" + ad},
        "elements": elemanlar,
        "display": tutus or TUTUS_DIK,
    }
    esya = {"model": {"type": "minecraft:model", "model": "sampiyonlar:item/silah/" + ad}, "hand_animation_on_swap": False}
    for klasor, icerik in ((os.path.join(_VARLIK, "items", "silah"), esya), (os.path.join(_VARLIK, "models", "item", "silah"), model)):
        os.makedirs(klasor, exist_ok=True)
        with open(os.path.join(klasor, ad + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(icerik, f, ensure_ascii=False, indent=1)
            f.write("\n")
    klasor = os.path.join(_VARLIK, "textures", "item", "silah")
    os.makedirs(klasor, exist_ok=True)
    doku.save(os.path.join(klasor, ad + ".png"))

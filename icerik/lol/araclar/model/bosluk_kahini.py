"""Hiçlik Kâhini: ek parçalar (client/model/sampiyon/BoslukKahiniModeli, 128x64) ve elde göz taşlı asa (silah("bosluk_kahini")).
Renkler skinle aynı aile (araclar/skin/bosluk_kahini.py): koyu mürdüm cüppe, altın süs, eflatun ışık.

Tasarım (özgün): mürdüm başlık (kenarı altın dikişli), alında altın taç bandı ve eflatun taş; başın arkasında ve iki yanında
yükselen yüksek yaka (dış yüzü koyu, kenarı altın, iç yüzü eflatun ışıltılı); koyu kuşak + eflatun göz tokası, göğüste göz
taşı; önde uzun etek (ortası altın şeritli), iki yanda yan etek, arkada uzun pelerin (iç yüzü eflatun); altın yuvarlak
omuzluk; çan yen (altın kenar). Asa: koyu mor sap, altın halkalar, tepede altın pençe arasında eflatun göz.
"""
import random

from _doku import *

CUPPE = (58, 16, 80)
CUPPE_K = (30, 6, 40)
ALTIN = (224, 176, 80)
ALTIN_K = (150, 104, 40)
EFLATUN = (208, 112, 255)
PEMBE = (255, 112, 224)

YER = {
    "bas_ust": (0, 0, 10, 1, 10), "bas_arka": (40, 0, 10, 9, 1), "bas_yan": (62, 0, 1, 9, 9),
    "tac": (82, 0, 8, 1, 1), "tas": (102, 0, 2, 2, 1),
    "yaka_arka": (0, 20, 10, 7, 1), "yaka_yan": (22, 20, 1, 6, 5),
    **kemer_yerleri(36, 20), **pelerin_yerleri(72, 20, 10, 16), **pestamal_yerleri(94, 20, 8, 12),
    "gogus_tasi": (112, 20, 2, 2, 1), "yan_etek": (76, 38, 1, 12, 4), "yen": (56, 38, 5, 3, 5),
    **omuzluk_yerleri(0, 38, yuvarlak=True),
}
P = YER


def baslik(img, yer, tohum):
    kumas_boya(img, yer, CUPPE, tohum=tohum, kivrim=2, kenar=CUPPE_K)
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        yuz_boya(img, yer, yz, lambda i, j, w, h: golge(ALTIN, 0.8) if (i == 0 or i == w - 1) and j % 2 == 0 else None)


def tas(img, yer, tohum):
    metal_boya(img, yer, EFLATUN, tohum=tohum, parlama=0.5)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, yer, yz, lambda i, j, w, h: golge(PEMBE, 1.2) if 0 < i < w - 1 and 0 < j < h - 1 else None)


def kafa(img):
    for ad, tohum in (("bas_ust", 1), ("bas_yan", 2), ("bas_arka", 3)):
        baslik(img, P[ad], tohum)
    metal_boya(img, P["tac"], ALTIN, tohum=4, parlama=0.35, alt_kenar=0.7)
    tas(img, P["tas"], 5)


def yaka(img, yer, tohum):
    """Dış yüz koyu mürdüm, kenarlar altın, iç yüz (ön) eflatun ışıltı."""
    kumas_boya(img, yer, CUPPE_K, tohum=tohum, kivrim=2, kenar=ALTIN, ust_kenar=ALTIN)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, yer, yz, lambda i, j, w, h: golge(ALTIN, 1.0) if i == 0 or i == w - 1 or j == 0 else None)
    yuz_boya(img, yer, "on", lambda i, j, w, h: golge(EFLATUN, 0.45 + 0.35 * (1 - j / max(1, h - 1)))
             if 0 < i < w - 1 and j > 0 else None)


def govde(img):
    yaka(img, P["yaka_arka"], 10)
    yaka(img, P["yaka_yan"], 11)
    metal_boya(img, P["kemer"], CUPPE_K, tohum=12, parlama=0.1, trim=ALTIN)
    tas(img, P["toka"], 13)
    tas(img, P["gogus_tasi"], 14)
    kumas_boya(img, P["pelerin"], CUPPE, tohum=15, kivrim=3, kenar=ALTIN_K)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(EFLATUN, 0.3 + 0.25 * j / max(1, h - 1)))
    kumas_boya(img, P["etek"], CUPPE, tohum=16, kivrim=3, kenar=ALTIN)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: golge(ALTIN, 0.9 - 0.02 * j) if i in (3, 4) else None)
    kumas_boya(img, P["yan_etek"], CUPPE, tohum=17, kivrim=2, kenar=ALTIN_K)


def kollar(img):
    kumas_boya(img, P["yen"], CUPPE, tohum=20, kivrim=2, kenar=ALTIN)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["yen"], yz, lambda i, j, w, h: golge(ALTIN, 1.0) if j == h - 1 else None)
    metal_boya(img, P["omuz"], ALTIN, tohum=22, parlama=0.3, trim=ALTIN_K, percin=EFLATUN)
    for ad, tohum in (("omuz_x", 23), ("omuz_z", 24)):
        metal_boya(img, P[ad], ALTIN, tohum=tohum, parlama=0.3, trim=CUPPE_K)
    metal_boya(img, P["lam1"], CUPPE_K, tohum=25, parlama=0.15, alt_kenar=0.5, trim=ALTIN)
    metal_boya(img, P["lam2"], CUPPE, tohum=26, parlama=0.15, alt_kenar=0.5, trim=ALTIN)


# --- Asa ---------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dip altta, uç +Y, sap ekseni x = z = 8).
ASA = [
    ("sap", 7.5, -10, 7.5, 1, 30, 1, 0, 0),
    ("dip", 7, -12, 7, 2, 2, 2, 4, 0),
    ("halka", 7, 4, 7, 2, 1, 2, 4, 5),
    ("halka2", 7, 15, 7, 2, 1, 2, 4, 5),
    ("bas", 6.5, 19, 6.5, 3, 2, 3, 16, 0),
    ("pence_sol", 5.5, 20, 7.5, 1, 6, 1, 30, 0),
    ("pence_sag", 9.5, 20, 7.5, 1, 6, 1, 34, 0),
    ("pence_on", 7.5, 20, 5.5, 1, 5, 1, 38, 0),
    ("pence_arka", 7.5, 20, 9.5, 1, 5, 1, 42, 0),
    ("goz", 7, 21.5, 7, 2, 2, 2, 16, 6),
]


def _ayer(ad):
    for k in ASA:
        if k[0] == ad:
            _, x, y, z, w, h, d, u, v = k
            return (u, v, w, h, d)
    raise KeyError(ad)


def asa():
    doku = yeni(64, 64)
    r = random.Random(31)
    metal_kutu(doku, _ayer("sap"), CUPPE_K, r, isik=1.1, parlama=0.1)
    for ad in ("dip", "halka", "halka2", "bas"):
        metal_kutu(doku, _ayer(ad), ALTIN, r, isik=1.05, parlama=0.3)
    for ad in ("pence_sol", "pence_sag", "pence_on", "pence_arka"):
        metal_kutu(doku, _ayer(ad), ALTIN_K, r, isik=1.15, parlama=0.3)
    metal_kutu(doku, _ayer("goz"), EFLATUN, r, isik=1.25, parlama=0.5)
    kutular = [k[1:] for k in ASA]
    silah("bosluk_kahini", kutular, doku, tutus=TUTUS)


TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 6.0, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 6.0, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.0, 1.13], "scale": [0.45, 0.45, 0.45]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.0, 1.13], "scale": [0.45, 0.45, 0.45]},
}


def uret():
    img = yeni(128, 64)
    kafa(img)
    govde(img)
    kollar(img)
    kaydet(img, "bosluk_kahini")
    asa()

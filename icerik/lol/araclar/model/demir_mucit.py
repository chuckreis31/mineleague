"""Demir Mucit: ek parçalar (client/model/sampiyon/DemirMucitModeli, 128x64) ve elde demir asa (silah("demir_mucit")).
Renkler skinle aynı aile (araclar/skin/demir_mucit.py): koyu kahve kumaş, koyu çelik, turuncu-altın çekirdek.

Tasarım (özgün): koyu kahve kukuleta (kenarı turuncu dikişli), yüzün tamamında metal maske (turuncu göz yarığı, dikey
sırt, iki yatay ağız ızgarası); çelik kemer + çekirdek tokası, göğüste çekirdek, alt ucu kesik uzun kahve pelerin (iç yüzü
turuncu); sırtta mekanik kol (çelik boğumlar, turuncu mafsal çizgileri, pençeli çekirdek ucu); yuvarlak çelik omuzluk,
dirsek / bilek zırhı, uyluk plakası / dizlik. Asa: koyu çelik sap, çelik halkalar, tepede turuncu çekirdekli çatal baş.
"""
import random

from _doku import *

KUMAS = (64, 40, 26)
KUMAS_K = (34, 22, 14)
CELIK = (104, 104, 118)
CELIK_K = (40, 40, 48)
TURUNCU = (255, 154, 48)
ALTIN = (255, 208, 96)

YER = {
    "kuk_ust": (0, 0, 10, 1, 10), "kuk_arka": (40, 0, 10, 9, 1), "kuk_yan": (62, 0, 1, 9, 9), "maske": (82, 0, 8, 7, 1),
    **kemer_yerleri(0, 20), **pelerin_yerleri(36, 20, 10, 16), "cekirdek": (58, 20, 3, 3, 1),
    "mk_omuz": (66, 20, 2, 2, 2), "mk_kol1": (74, 20, 2, 8, 2), "mk_kol2": (82, 20, 2, 7, 2), "mk_uc": (90, 20, 3, 3, 3),
    **kol_zirhi_yerleri(0, 40), **omuzluk_yerleri(60, 37, yuvarlak=True), **bacak_zirhi_yerleri(40, 40),
}
P = YER


def kumas_kuk(img, yer, tohum):
    kumas_boya(img, yer, KUMAS, tohum=tohum, kivrim=2, kenar=KUMAS_K)
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        yuz_boya(img, yer, yz, lambda i, j, w, h: golge(TURUNCU, 0.7) if (i == 0 or i == w - 1) and j % 2 == 0 else None)


def cekirdek(img, yer, tohum):
    metal_boya(img, yer, TURUNCU, tohum=tohum, parlama=0.45)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, yer, yz, lambda i, j, w, h: golge(ALTIN, 1.15) if 0 < i < w - 1 and 0 < j < h - 1 else None)


def kafa(img):
    for ad, tohum in (("kuk_ust", 1), ("kuk_yan", 2), ("kuk_arka", 3)):
        kumas_kuk(img, P[ad], tohum)
    metal_boya(img, P["maske"], CELIK, tohum=4, parlama=0.2, alt_kenar=0.7)

    def maske_on(i, j, w, h):
        if j == 2 and 1 <= i <= 6:
            return golge(TURUNCU, 1.15 if i in (2, 5) else 0.95)
        if i in (3, 4) and j >= 3:
            return golge(CELIK_K, 1.0)
        if j in (4, 6) and 1 <= i <= 6:
            return golge(CELIK_K, 0.85)
        return None
    yuz_boya(img, P["maske"], "on", maske_on)


def govde(img):
    metal_boya(img, P["kemer"], CELIK_K, tohum=10, parlama=0.12, trim=CELIK)
    cekirdek(img, P["toka"], 11)
    kumas_boya(img, P["pelerin"], KUMAS, tohum=12, kivrim=3, kenar=KUMAS_K)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(TURUNCU, 0.35 + 0.2 * j / max(1, h - 1)))
    cekirdek(img, P["cekirdek"], 13)
    r = random.Random(14)
    for ad in ("mk_omuz", "mk_kol1", "mk_kol2"):
        metal_boya(img, P[ad], CELIK, tohum=r.randrange(1000), parlama=0.25, alt_kenar=0.5)
        for yz in ("on", "arka", "sag", "sol"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge(TURUNCU, 1.0) if j % 4 == 3 else None)
    cekirdek(img, P["mk_uc"], 15)


def kollar(img):
    metal_boya(img, P["dirsek"], CELIK, tohum=20, parlama=0.2, percin=ALTIN)
    metal_boya(img, P["bilek"], CELIK_K, tohum=21, parlama=0.2, trim=TURUNCU)
    metal_boya(img, P["omuz"], CELIK, tohum=22, parlama=0.22, trim=CELIK_K, percin=ALTIN)
    for ad, tohum in (("omuz_x", 23), ("omuz_z", 24)):
        metal_boya(img, P[ad], CELIK, tohum=tohum, parlama=0.22, trim=TURUNCU)
    metal_boya(img, P["lam1"], CELIK_K, tohum=25, parlama=0.15, alt_kenar=0.5)
    metal_boya(img, P["lam2"], CELIK, tohum=26, parlama=0.15, alt_kenar=0.5)
    metal_boya(img, P["dizlik"], CELIK, tohum=27, parlama=0.22)
    metal_boya(img, P["uyluk"], CELIK_K, tohum=28, parlama=0.16, trim=CELIK)


# --- Asa ---------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dip altta, uç +Y, sap ekseni x = z = 8).
ASA = [
    ("sap", 7.5, -10, 7.5, 1, 30, 1, 0, 0),
    ("dip", 7, -12, 7, 2, 2, 2, 4, 0),
    ("halka", 7, 2, 7, 2, 1, 2, 4, 5),
    ("halka2", 7, 14, 7, 2, 1, 2, 4, 5),
    ("bas", 6.5, 20, 6.5, 3, 2, 3, 16, 0),
    ("catal_sol", 5.5, 21, 7.5, 1, 5, 1, 30, 0),
    ("catal_sag", 9.5, 21, 7.5, 1, 5, 1, 34, 0),
    ("cekirdek", 7, 22, 7, 2, 3, 2, 16, 6),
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
    metal_kutu(doku, _ayer("sap"), CELIK_K, r, isik=1.0, parlama=0.1)
    for ad in ("dip", "halka", "halka2", "bas"):
        metal_kutu(doku, _ayer(ad), CELIK, r, isik=1.05, parlama=0.2)
    for ad in ("catal_sol", "catal_sag"):
        metal_kutu(doku, _ayer(ad), CELIK, r, isik=1.1, parlama=0.25)
    metal_kutu(doku, _ayer("cekirdek"), TURUNCU, r, isik=1.2, parlama=0.45)
    kutular = [k[1:] for k in ASA]
    silah("demir_mucit", kutular, doku, tutus=TUTUS)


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
    kaydet(img, "demir_mucit")
    asa()

"""Yeminli Mızrak: ek parçalar (client/model/sampiyon/YeminliMizrakModeli, 128x64) ve elde kara mızrak
(silah("yeminli_mizrak")). Renkler skinle aynı aile (araclar/skin/yeminli_mizrak.py): koyu çelik, hayalet yeşili, kemik akı.

Tasarım (özgün): koyu yeşil-siyah kukuleta (öne uzanan sivri uç, kenarlarında solgun yeşil dikiş), yüzün üst yarısında
ak kemik maske (yeşil parlayan göz yarıkları, ortada dikiş çizgisi); koyu çelik kemer + yeşil taşlı toka, kısa koyu
peştamal, alt ucu yırtık uzun pelerin (iç yüzü hayalet yeşili parıltılı); iki lamlı kanatlı koyu çelik omuzluk (yeşil
çatlaklar), dirseklik / bileklik, uyluk plakası / dizlik. Mızrak: kara sap, kemik halkalar, dipte kemik topuz, kanca dişli
hayalet yeşili uç.
"""
import random

from _doku import *

KUK = (20, 40, 34)
KUK_K = (10, 22, 18)
YESIL = (80, 255, 200)
YESIL_K = (30, 170, 130)
KEMIK = (232, 228, 208)
KEMIK_K = (168, 164, 144)
CELIK = (64, 78, 84)
CELIK_K = (36, 44, 48)
KARA = (22, 26, 28)

YER = {
    "kuk_ust": (0, 0, 10, 1, 10), "kuk_yan": (40, 0, 1, 9, 9), "kuk_arka": (60, 0, 10, 9, 1), "kuk_uc": (82, 0, 4, 2, 3),
    "maske": (96, 0, 8, 5, 1),
    **kemer_yerleri(0, 20), **pelerin_yerleri(36, 20, 10, 16), **pestamal_yerleri(58, 20, 4, 8),
    **omuzluk_yerleri(0, 37), **kol_zirhi_yerleri(40, 40), **bacak_zirhi_yerleri(80, 40),
}
P = YER


def kumas_kukuleta(img, yer, tohum):
    kumas_boya(img, yer, KUK, tohum=tohum, kivrim=2, kenar=KUK_K)
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        yuz_boya(img, yer, yz, lambda i, j, w, h: golge(YESIL_K, 0.8) if (i == 0 or i == w - 1) and j % 2 == 0 else None)


def catlak(img, yer, yuzler, tohum, oran=0.08):
    """Zırhta yeşil parlayan ince çatlaklar (kısa çapraz çizgiler)."""
    r = random.Random(tohum)
    for yz in yuzler:
        noktalar = set()

        def f(i, j, w, h):
            if not noktalar:
                for _ in range(max(1, int(w * h * oran / 3))):
                    x, y = r.randrange(w), r.randrange(h)
                    for k in range(3):
                        noktalar.add((x + k, y + k // 2))
            return golge(YESIL, 0.9) if (i, j) in noktalar else None
        yuz_boya(img, yer, yz, f)


def kafa(img):
    for ad, tohum in (("kuk_ust", 1), ("kuk_yan", 2), ("kuk_arka", 3), ("kuk_uc", 4)):
        kumas_kukuleta(img, P[ad], tohum)
    # Maske: kemik ak, kenarlar koyu; göz yarıkları yeşil; ortada dikiş
    metal_boya(img, P["maske"], KEMIK, tohum=5, parlama=0.1, alt_kenar=0.75)

    def maske_on(i, j, w, h):
        if j == 2 and i in (1, 2, 5, 6):
            return golge(YESIL, 1.1 if i in (2, 5) else 0.85)
        if i in (3, 4) and j in (0, 1, 3, 4) and (i + j) % 2 == 0:
            return golge(KEMIK_K, 0.9)
        return None
    yuz_boya(img, P["maske"], "on", maske_on)


def govde(img):
    metal_boya(img, P["kemer"], CELIK, tohum=11, parlama=0.12, alt_kenar=0.6)
    metal_boya(img, P["toka"], CELIK_K, tohum=12, parlama=0.2)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(YESIL, 1.1) if (i, j) == (1, 1) else None)
    # Pelerin: dış (arka) koyu, alt ucu yırtık; iç (ön) hayalet yeşili parıltı
    kumas_boya(img, P["pelerin"], KUK, tohum=13, kivrim=3, kenar=KUK_K)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(YESIL_K, 0.35 + 0.25 * j / max(1, h - 1)))
    for yz in ("on", "arka", "sag", "sol"):
        def yirtik(i, j, w, h):
            alt = h - 1 - j
            if alt < 3 and (i * 7 + alt * 3) % 5 < alt + 1:
                return (0, 0, 0, 0)
            return None
        yuz_boya(img, P["pelerin"], yz, yirtik)
    kumas_boya(img, P["etek"], KUK, tohum=14, kivrim=2, ust_kenar=CELIK)
    # Omuzluk: koyu çelik kubbe, yeşil çatlak; lamlar; kanat kemik
    metal_boya(img, P["omuz"], CELIK, tohum=15, parlama=0.2, trim=CELIK_K, percin=KEMIK)
    catlak(img, P["omuz"], ("ust", "on", "sag", "sol", "arka"), 16)
    metal_boya(img, P["lam1"], CELIK_K, tohum=17, parlama=0.14, alt_kenar=0.5)
    metal_boya(img, P["lam2"], CELIK, tohum=18, parlama=0.14, alt_kenar=0.5, trim=YESIL_K)
    metal_boya(img, P["kanat"], KEMIK, tohum=19, parlama=0.1)
    # Kol ve bacak zırhı
    metal_boya(img, P["dirsek"], CELIK_K, tohum=20, parlama=0.18, percin=KEMIK)
    metal_boya(img, P["bilek"], CELIK, tohum=21, parlama=0.18, trim=YESIL_K)
    metal_boya(img, P["dizlik"], CELIK, tohum=22, parlama=0.22)
    yuz_boya(img, P["dizlik"], "on", lambda i, j, w, h: golge(YESIL, 1.0) if (i, j) == (1, 1) else None)
    metal_boya(img, P["uyluk"], CELIK_K, tohum=23, parlama=0.16, trim=CELIK)
    catlak(img, P["uyluk"], ("on", "sag", "sol"), 24)


# --- Mızrak ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dip altta, uç +Y, sap ekseni x = z = 8).
MIZRAK = [
    ("sap", 7.5, -12, 7.5, 1, 34, 1, 0, 0),
    ("dip", 7, -14, 7, 2, 2, 2, 4, 0),
    ("halka", 7, 3, 7, 2, 1, 2, 4, 5),
    ("halka2", 7, 19, 7, 2, 1, 2, 4, 5),
    ("boyun", 7, 21, 7, 2, 2, 2, 4, 9),
    ("uc1", 6.5, 23, 7.5, 3, 4, 1, 16, 0),
    ("uc2", 7, 27, 7.5, 2, 3, 1, 16, 6),
    ("uc3", 7.5, 30, 7.5, 1, 2, 1, 16, 11),
    ("kanca_sol", 5.5, 22, 7.5, 1, 2, 1, 24, 0),
    ("kanca_sag", 9.5, 22, 7.5, 1, 2, 1, 24, 4),
]


def _myer(ad):
    for k in MIZRAK:
        if k[0] == ad:
            _, x, y, z, w, h, d, u, v = k
            return (u, v, w, h, d)
    raise KeyError(ad)


def mizrak():
    doku = yeni(64, 64)
    r = random.Random(53)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_myer("sap"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                alt = y1 - 1 - y
                c = golge(KARA, 1.0 + r.uniform(-0.15, 0.15))
                if 7 <= alt <= 15 and alt % 2 == 0:
                    c = golge(KEMIK_K, 0.8)
                if alt > 16 and (alt + x) % 9 == 0:
                    c = golge(YESIL_K, 0.7)
                doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_myer("sap"), yz), golge(KARA, 0.8))
    for ad in ("dip", "halka", "halka2", "boyun"):
        metal_kutu(doku, _myer(ad), KEMIK, r, isik=1.0, parlama=0.1)
    for ad in ("uc1", "uc2", "uc3", "kanca_sol", "kanca_sag"):
        metal_kutu(doku, _myer(ad), YESIL, r, isik=1.1, parlama=0.3)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = yuz(*_myer("uc1"), yz)
        for y in range(y0, y1):
            doku.putpixel((x0 + 1, y), golge((220, 255, 244), 1.0))
    kutular = [k[1:] for k in MIZRAK]
    silah("yeminli_mizrak", kutular, doku, tutus=TUTUS)


TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 6.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 6.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.0, 1.13], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.0, 1.13], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    img = yeni(128, 64)
    kafa(img)
    govde(img)
    kaydet(img, "yeminli_mizrak")
    mizrak()

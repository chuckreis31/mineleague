"""Rüzgar Perisi: ek parçalar (client/model/sampiyon/RuzgarPerisiModeli, 128x64) ve elde rüzgâr asası
(silah("ruzgar_perisi")). Renkler skinle aynı aile (araclar/skin/ruzgar_perisi.py): ak saç, açık mavi, camgöbeği, gümüş.

Tasarım (özgün): ak-gümüş saç (kakküllü tepe, yüzün iki yanında göğse inen perçemler, dize inen uzun saç; içinde soluk mavi
rüzgâr çizgileri), şakaklarda arkaya kıvrık gümüş-camgöbeği rüzgâr kanatları, alında camgöbeği taş; açık mavi kemer +
kıvrım desenli gümüş toka, beyaz-mavi puf omuz, gümüş bilezik; dört panelli açık mavi etek (beyaz kıvrım, lila kenar,
alt kenarda dalga işlemesi). Asa: açık gri ahşap sap, gümüş halkalar, tepede açık kıvrım (yarım halka) ve ortasında
asılı camgöbeği taş.
"""
import math
import random

from _doku import *

SAC = (232, 240, 250)
SAC_KOYU = (168, 188, 214)
ELBISE = (150, 206, 236)
ELBISE_A = (224, 242, 252)
LILA = (190, 170, 246)
CAM = (110, 214, 246)
GUMUS = (214, 222, 232)
AHSAP = (196, 188, 176)

YER = {
    "sac": (0, 0, 9, 3, 9), "sac_arka": (36, 0, 9, 8, 1), "perce": (56, 0, 2, 10, 2), "tas": (64, 0, 2, 2, 1),
    "kanat": (76, 0, 1, 5, 3),
    **kemer_yerleri(0, 12), **pestamal_yerleri(36, 12, 9, 11), "arka_etek": (56, 12, 9, 11, 1), "yan_etek": (76, 12, 1, 11, 5),
    "uzun_sac": (88, 0, 9, 16, 2), "puf": (0, 24, 5, 3, 5), "bilek": (20, 24, 5, 2, 5),
}


def ruzgar_cizgisi(img, yer, tohum, renk=SAC_KOYU, oran=0.06):
    """Saçta seyrek, yatay soluk rüzgâr çizgileri (2-3 piksel)."""
    r = random.Random(tohum)
    for yz in ("on", "arka", "sag", "sol"):
        satirlar = {}

        def f(i, j, w, h):
            if j not in satirlar:
                satirlar[j] = r.randrange(max(1, w)) if r.random() < oran * 6 else -9
            bas = satirlar[j]
            return golge(renk, 1.0) if bas <= i < bas + 3 else None
        yuz_boya(img, yer, yz, f)


def sac_ucu(img, yer, yuzler, satir_say=1, desen=3):
    for yz in yuzler:
        def f(i, j, w, h):
            alt = h - 1 - j
            if alt < satir_say and (i + alt) % desen != 0:
                return (0, 0, 0, 0)
            return None
        yuz_boya(img, yer, yz, f)


def kafa(img):
    sac_boya(img, YER["sac"], SAC, SAC_KOYU, tohum=1)
    yuz_boya(img, YER["sac"], "ust", lambda i, j, w, h: golge(SAC_KOYU, 1.0) if i == w // 2 else
             (golge(SAC, 1.06) if (i - 2) ** 2 + (j - 3) ** 2 < 5 else golge(SAC, 1.0 - 0.03 * abs(i - 4))))
    yuz_boya(img, YER["sac"], "on", lambda i, j, w, h: ((0, 0, 0, 0) if j == h - 1 and i % 3 != 1 else None))
    sac_boya(img, YER["sac_arka"], SAC, SAC_KOYU, tohum=3)
    ruzgar_cizgisi(img, YER["sac_arka"], 4)
    sac_boya(img, YER["perce"], SAC, SAC_KOYU, tohum=5)
    sac_ucu(img, YER["perce"], ("on", "arka", "sag", "sol"), 2, 2)
    # Alın taşı: camgöbeği, ortası parlak
    metal_boya(img, YER["tas"], CAM, tohum=6, parlama=0.35)
    yuz_boya(img, YER["tas"], "on", lambda i, j, w, h: golge((236, 252, 255), 1.0) if (i, j) == (0, 0) else None)
    # Rüzgâr kanadı: gümüş kökten camgöbeği uca, kıvrım çizgileri
    metal_boya(img, YER["kanat"], GUMUS, tohum=7, parlama=0.25, alt_kenar=0.8)
    for yz in ("on", "arka", "sag", "sol", "ust"):
        yuz_boya(img, YER["kanat"], yz, lambda i, j, w, h: golge(CAM, 1.0 - 0.08 * j) if j < h // 2 else
                 (golge(LILA, 1.0) if (i + j) % 3 == 0 else None))


def govde(img):
    metal_boya(img, YER["kemer"], ELBISE, tohum=12, parlama=0.12, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, YER["kemer"], yz, lambda i, j, w, h: golge(GUMUS, 1.05) if j == 0 else None)
    metal_boya(img, YER["toka"], GUMUS, tohum=13, parlama=0.3)
    yuz_boya(img, YER["toka"], "on", lambda i, j, w, h: golge(CAM, 1.2) if (i, j) in ((0, 0), (1, 1), (2, 2)) else None)
    # Uzun saç: dış yüz (arka) ak lifler, iç yüz soluk mavi, uç dişli, rüzgâr çizgileri
    sac_boya(img, YER["uzun_sac"], SAC, SAC_KOYU, tohum=14)
    yuz_boya(img, YER["uzun_sac"], "on", lambda i, j, w, h: golge(SAC_KOYU, 0.9 + 0.08 * math.sin(i * 1.7)))
    sac_ucu(img, YER["uzun_sac"], ("on", "arka", "sag", "sol"), 3, 3)
    ruzgar_cizgisi(img, YER["uzun_sac"], 15)
    # Etek panelleri: açık mavi kumaş, lila kenar, alt kenarda beyaz dalga işlemesi
    for ad, tohum in (("etek", 16), ("arka_etek", 17), ("yan_etek", 18)):
        kumas_boya(img, YER[ad], ELBISE, tohum=tohum, kivrim=3, kenar=LILA)
        for yz in ("on", "arka", "sag", "sol"):
            def dalga(i, j, w, h):
                if j == h - 3 and (i % 4 in (0, 1)) or j == h - 4 and i % 4 in (2, 3):
                    return golge(ELBISE_A, 1.0)
                return None
            yuz_boya(img, YER[ad], yz, dalga)


def kollar(img):
    kumas_boya(img, YER["puf"], ELBISE_A, tohum=21, kivrim=2, kenar=CAM)
    boya(img, yuz(*YER["puf"], "ust"), golge(ELBISE_A, 1.0))
    yuz_boya(img, YER["puf"], "ust", lambda i, j, w, h: golge(ELBISE, 1.0) if i in (0, w - 1) or j in (0, h - 1) else None)
    metal_boya(img, YER["bilek"], GUMUS, tohum=22, parlama=0.3)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, YER["bilek"], yz, lambda i, j, w, h: golge(CAM, 1.2) if j == 0 and i == w // 2 else None)


# --- Asa ---------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dip altta, tepe +Y, sap ekseni x = z = 8).
ASA = [
    ("sap", 7.5, -12, 7.5, 1, 34, 1, 0, 0),
    ("dip", 7, -13, 7, 2, 1, 2, 4, 0),
    ("halka", 7, 4, 7, 2, 1, 2, 4, 3),
    ("halka2", 7, 20, 7, 2, 1, 2, 4, 3),
    ("kivrim_sol", 5, 22, 7.5, 2, 5, 1, 12, 0),
    ("kivrim_ust", 6, 27, 7.5, 5, 1, 1, 12, 7),
    ("kivrim_sag", 10, 23, 7.5, 1, 4, 1, 12, 10),
    ("kivrim_uc", 9, 22, 7.5, 1, 1, 1, 12, 16),
    ("tas", 7.5, 23.5, 7.5, 1, 2, 1, 20, 0),
]


def _yer(ad):
    for k in ASA:
        if k[0] == ad:
            _, x, y, z, w, h, d, u, v = k
            return (u, v, w, h, d)
    raise KeyError(ad)


def asa():
    doku = yeni(64, 64)
    r = random.Random(41)
    # Sap: açık gri ahşap, boyuna lif; tutuşta gümüş sarım
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_yer("sap"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                alt = y1 - 1 - y
                c = golge(AHSAP, 1.0 + r.uniform(-0.06, 0.06))
                if 8 <= alt <= 14 and alt % 2 == 0:
                    c = golge(GUMUS, 0.9)
                doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_yer("sap"), yz), golge(AHSAP, 0.8))
    for ad in ("dip", "halka", "halka2", "kivrim_sol", "kivrim_ust", "kivrim_sag", "kivrim_uc"):
        metal_kutu(doku, _yer(ad), GUMUS, r, isik=1.1, parlama=0.25)
    metal_kutu(doku, _yer("tas"), CAM, r, isik=1.2, parlama=0.4)
    kutular = [k[1:] for k in ASA]
    silah("ruzgar_perisi", kutular, doku, tutus=TUTUS)


TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 6.0, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 6.0, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.0, 1.13], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.0, 1.13], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    img = yeni(128, 64)
    kafa(img)
    govde(img)
    kollar(img)
    kaydet(img, "ruzgar_perisi")
    asa()

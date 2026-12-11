"""Mantra Bilgesi: ek parçalar (client/model/sampiyon/MantraBilgesiModeli, 128x64). Silah yok (eller ruh ateşiyle).

Tasarım (özgün): kuzgun siyahı saç (tepe, ense, iki yanda perçem, sırta inen uzun saç; içinde mor yansıma), tepede topuz ve
altın halka, alında pembe taş; mor cüppe: dört panelli etek (koyu mor kıvrım, pembe alt kenar, altın nokta işlemesi),
altın işlemeli mor kemer + altın lotus toka, altın kenarlı mor omuz yakası, altın bilezik (pembe taşlı).
"""
import math

from _doku import *

SAC = (36, 22, 40)
SAC_KOYU = (18, 10, 22)
SAC_ISIK = (96, 60, 120)
MOR = (92, 40, 132)
MOR_K = (58, 22, 86)
PEMBE = (255, 90, 170)
ALTIN = (255, 200, 96)

YER = {
    "sac": (0, 0, 9, 3, 9), "sac_arka": (36, 0, 9, 8, 1), "perce": (56, 0, 2, 10, 2), "topuz": (64, 0, 4, 4, 4),
    "halka": (64, 8, 5, 1, 5), "tas": (110, 0, 1, 1, 1),
    **kemer_yerleri(0, 14), **pestamal_yerleri(36, 14, 9, 11), "arka_etek": (56, 14, 9, 11, 1), "yan_etek": (76, 14, 1, 11, 5),
    "uzun_sac": (88, 0, 9, 16, 2), "yaka": (0, 30, 5, 3, 5), "bilek": (20, 30, 5, 2, 5),
}


def sac_ucu(img, yer, yuzler, satir_say=1, desen=3):
    for yz in yuzler:
        def f(i, j, w, h):
            alt = h - 1 - j
            if alt < satir_say and (i + alt) % desen != 0:
                return (0, 0, 0, 0)
            return None
        yuz_boya(img, yer, yz, f)


def mor_yansima(img, yer):
    """Siyah saçta çapraz mor parlaklık şeridi."""
    for yz in ("on", "arka", "sag", "sol", "ust"):
        yuz_boya(img, yer, yz, lambda i, j, w, h: golge(SAC_ISIK, 1.0) if (i + j) % 7 == 0 and j < h - 1 else None)


def kafa(img):
    sac_boya(img, YER["sac"], SAC, SAC_KOYU, tohum=1)
    yuz_boya(img, YER["sac"], "on", lambda i, j, w, h: ((0, 0, 0, 0) if j == h - 1 and i % 3 != 1 else None))
    mor_yansima(img, YER["sac"])
    sac_boya(img, YER["sac_arka"], SAC, SAC_KOYU, tohum=3)
    mor_yansima(img, YER["sac_arka"])
    sac_boya(img, YER["perce"], SAC, SAC_KOYU, tohum=5)
    sac_ucu(img, YER["perce"], ("on", "arka", "sag", "sol"), 2, 2)
    sac_boya(img, YER["topuz"], SAC, SAC_KOYU, tohum=6)
    mor_yansima(img, YER["topuz"])
    metal_boya(img, YER["halka"], ALTIN, tohum=7, parlama=0.3)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, YER["halka"], yz, lambda i, j, w, h: golge(PEMBE, 1.1) if i == w // 2 else None)
    metal_boya(img, YER["tas"], PEMBE, tohum=8, parlama=0.4)


def govde(img):
    metal_boya(img, YER["kemer"], MOR, tohum=12, parlama=0.1, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, YER["kemer"], yz, lambda i, j, w, h: golge(ALTIN, 1.0) if j == 0 or (j == 1 and i % 2 == 0) else None)
    metal_boya(img, YER["toka"], ALTIN, tohum=13, parlama=0.3)
    yuz_boya(img, YER["toka"], "on", lambda i, j, w, h: golge(PEMBE, 1.15) if (i, j) == (1, 1) else None)
    sac_boya(img, YER["uzun_sac"], SAC, SAC_KOYU, tohum=14)
    yuz_boya(img, YER["uzun_sac"], "on", lambda i, j, w, h: golge(SAC_KOYU, 0.9 + 0.08 * math.sin(i * 1.7)))
    sac_ucu(img, YER["uzun_sac"], ("on", "arka", "sag", "sol"), 3, 3)
    mor_yansima(img, YER["uzun_sac"])
    for ad, tohum in (("etek", 16), ("arka_etek", 17), ("yan_etek", 18)):
        kumas_boya(img, YER[ad], MOR, tohum=tohum, kivrim=3, kenar=PEMBE, ust_kenar=ALTIN)
        for yz in ("on", "arka", "sag", "sol"):
            yuz_boya(img, YER[ad], yz, lambda i, j, w, h: golge(ALTIN, 1.0) if j == h - 4 and i % 3 == 1 else None)
    yuz_boya(img, YER["etek"], "on", lambda i, j, w, h: golge(PEMBE, 1.1) if (i, j) in ((4, 3), (3, 4), (5, 4), (4, 5)) else None)


def kollar(img):
    kumas_boya(img, YER["yaka"], MOR, tohum=21, kivrim=2, kenar=ALTIN)
    boya(img, yuz(*YER["yaka"], "ust"), golge(MOR, 1.0))
    yuz_boya(img, YER["yaka"], "ust", lambda i, j, w, h: golge(ALTIN, 1.0) if i in (0, w - 1) or j in (0, h - 1) else None)
    metal_boya(img, YER["bilek"], ALTIN, tohum=22, parlama=0.3)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, YER["bilek"], yz, lambda i, j, w, h: golge(PEMBE, 1.2) if j == 0 and i == w // 2 else None)


def uret():
    img = yeni(128, 64)
    kafa(img)
    govde(img)
    kollar(img)
    kaydet(img, "mantra_bilgesi")

"""Yıldız Şifacısı: ek parçalar (client/model/sampiyon/YildizSifacisiModeli, 128x64). Silah yok.

Tasarım (özgün): lavanta saç (kakküllü tepe, yüzün iki yanında göğse inen perçemler, dize inen uzun saç; içinde seyrek yıldız
tozu), alında burgulu altın boynuz, sivri açık mavi kulaklar, beyaz puf omuzlar (altın kenar), göğüste altın yıldız broş,
altın kemer + mavi taşlı yıldız toka, altın bilezik; dört panelli uzun beyaz etek: hafif mavi gölgeli kıvrım, lavanta kenar,
dağınık altın yıldız işlemesi.
"""
import math
import random

from _doku import *

TEN = (168, 214, 246)
SAC = (196, 176, 238)
SAC_KOYU = (128, 104, 196)
ELBISE = (236, 240, 255)
LAVANTA = (150, 136, 222)
ALTIN = (255, 210, 92)
TAS = (110, 190, 255)
YILDIZ_TOZU = (255, 246, 200)

YER = {
    "sac": (0, 0, 9, 3, 9), "sac_arka": (36, 0, 9, 8, 1), "perce": (56, 0, 2, 10, 2), "boynuz": (64, 0, 2, 3, 2),
    "boynuz_uc": (72, 0, 1, 4, 1), "kulak": (76, 0, 1, 4, 2), "bros": (110, 0, 3, 3, 1),
    **kemer_yerleri(0, 12), **pestamal_yerleri(36, 12, 9, 11), "arka_etek": (56, 12, 9, 11, 1), "yan_etek": (76, 12, 1, 11, 5),
    "uzun_sac": (88, 0, 9, 16, 2), "puf": (0, 24, 5, 3, 5), "bilek": (20, 24, 5, 2, 5),
}

# Beş köşeli küçük yıldız (5x5) ve parıltı (artı); işleme ve broş için
YILDIZ = ["..#..", ".###.", "#####", ".#.#.", "#...#"]


def yildiz_isle(img, yer, yz, noktalar, renk=ALTIN):
    """Yüzün verilen (i, j) noktalarına küçük parıltı (artı) işle: orta açık, kollar koyu altın."""
    def f(i, j, w, h):
        for (x, y) in noktalar:
            if (i, j) == (x, y):
                return golge(renk, 1.15)
            if abs(i - x) + abs(j - y) == 1:
                return golge(renk, 0.82)
        return None
    yuz_boya(img, yer, yz, f)


def sac_parlat(img, yer, tohum):
    """Saçta seyrek yıldız tozu (açık sarı-beyaz tek piksel)."""
    r = random.Random(tohum)
    for yz in ("on", "arka", "sag", "sol", "ust"):
        yuz_boya(img, yer, yz, lambda i, j, w, h: golge(YILDIZ_TOZU, 1.0) if r.random() < 0.035 else None)


def sac_ucu(img, yer, yuzler, satir_say=1, desen=3):
    """Saç ucunu sivrilt: alt satırlarda dişli saydamlık."""
    for yz in yuzler:
        def f(i, j, w, h):
            alt = h - 1 - j
            if alt < satir_say and (i + alt) % desen != 0:
                return (0, 0, 0, 0)
            return None
        yuz_boya(img, yer, yz, f)


def kafa(img):
    # Saç tepesi: lavanta lifler; önde kakül (alt satırı dişli), üstte ayrık ve parlaklık
    sac_boya(img, YER["sac"], SAC, SAC_KOYU, tohum=1)
    yuz_boya(img, YER["sac"], "ust", lambda i, j, w, h: golge(SAC_KOYU, 1.0) if i == w // 2 else
             (golge(SAC, 1.18) if (i - 2) ** 2 + (j - 3) ** 2 < 5 else golge(SAC, 1.0 - 0.04 * abs(i - 4))))
    yuz_boya(img, YER["sac"], "on", lambda i, j, w, h: ((0, 0, 0, 0) if j == h - 1 and i % 3 != 1 else None))
    sac_parlat(img, YER["sac"], 2)
    sac_boya(img, YER["sac_arka"], SAC, SAC_KOYU, tohum=3)
    sac_parlat(img, YER["sac_arka"], 4)
    sac_boya(img, YER["perce"], SAC, SAC_KOYU, tohum=5)
    sac_ucu(img, YER["perce"], ("on", "arka", "sag", "sol"), 2, 2)
    # Boynuz: altın, burgulu (çapraz koyu şerit), uç parlak
    for ad, tohum in (("boynuz", 6), ("boynuz_uc", 7)):
        metal_boya(img, YER[ad], ALTIN, tohum=tohum, parlama=0.3)
        for yz in ("on", "arka", "sag", "sol"):
            yuz_boya(img, YER[ad], yz, lambda i, j, w, h: golge(ALTIN, 0.68) if (i + j) % 3 == 0 else None)
    boya(img, yuz(*YER["boynuz_uc"], "ust"), golge((255, 248, 214), 1.0))
    # Kulak: açık mavi ten, iç yüz koyu
    metal_boya(img, YER["kulak"], TEN, tohum=8, parlama=0.06, alt_kenar=0.85)
    for yz in ("sag", "sol"):
        yuz_boya(img, YER["kulak"], yz, lambda i, j, w, h: golge(TEN, 0.78) if 0 < j < h - 1 and i == 0 else None)


def govde(img):
    # Broş: altın yıldız, ortası mavi taş
    metal_boya(img, YER["bros"], ALTIN, tohum=11, parlama=0.3)
    yuz_boya(img, YER["bros"], "on", lambda i, j, w, h: golge(TAS, 1.2) if (i, j) == (1, 1) else
             (golge(ALTIN, 1.2) if i == 1 or j == 1 else golge(ALTIN, 0.75)))
    # Kemer: altın, ince yıldız noktaları; toka: yıldız + mavi taş
    metal_boya(img, YER["kemer"], ALTIN, tohum=12, parlama=0.25, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, YER["kemer"], yz, lambda i, j, w, h: golge((255, 250, 220), 1.0) if j == 0 and i % 3 == 1 else None)
    metal_boya(img, YER["toka"], ALTIN, tohum=13, parlama=0.3)
    yuz_boya(img, YER["toka"], "on", lambda i, j, w, h: golge(TAS, 1.25) if (i, j) == (1, 1) else None)
    # Uzun saç (pelerin): dış yüz (arka) lavanta lifler, iç yüz koyu, uç dişli, yıldız tozu
    sac_boya(img, YER["uzun_sac"], SAC, SAC_KOYU, tohum=14)
    yuz_boya(img, YER["uzun_sac"], "on", lambda i, j, w, h: golge(SAC_KOYU, 0.85 + 0.1 * math.sin(i * 1.7)))
    sac_ucu(img, YER["uzun_sac"], ("on", "arka", "sag", "sol"), 3, 3)
    sac_parlat(img, YER["uzun_sac"], 15)
    # Etek panelleri: beyaz kumaş (kıvrım), lavanta alt kenar, altın parıltı işlemesi
    for ad, tohum in (("etek", 16), ("arka_etek", 17), ("yan_etek", 18)):
        kumas_boya(img, YER[ad], ELBISE, tohum=tohum, kivrim=3, kenar=LAVANTA)
        for yz in ("on", "arka", "sag", "sol"):
            yuz_boya(img, YER[ad], yz, lambda i, j, w, h: golge((214, 222, 250), 1.0) if j > h * 0.55 and (i + j) % 4 == 0 else None)
    yildiz_isle(img, YER["etek"], "on", [(2, 3), (6, 6), (3, 8)])
    yildiz_isle(img, YER["arka_etek"], "arka", [(6, 2), (2, 5), (5, 8)])
    for yz in ("sag", "sol"):
        yildiz_isle(img, YER["yan_etek"], yz, [(2, 3), (3, 7)])


def kollar(img):
    # Puf omuz: beyaz kumaş, altın alt kenar, üstte kabarık parlaklık
    kumas_boya(img, YER["puf"], ELBISE, tohum=21, kivrim=2, kenar=ALTIN)
    boya(img, yuz(*YER["puf"], "ust"), golge(ELBISE, 1.0))
    yuz_boya(img, YER["puf"], "ust", lambda i, j, w, h: golge(LAVANTA, 1.3) if i in (0, w - 1) or j in (0, h - 1) else None)
    metal_boya(img, YER["bilek"], ALTIN, tohum=22, parlama=0.3)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, YER["bilek"], yz, lambda i, j, w, h: golge(TAS, 1.2) if j == 0 and i == w // 2 else None)


def uret():
    img = yeni(128, 64)
    kafa(img)
    govde(img)
    kollar(img)
    kaydet(img, "yildiz_sifacisi")

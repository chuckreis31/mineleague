"""Boşluk Avcısı: ek parçalar (client/model/sampiyon/BoslukAvcisiModeli, 128x64). Silahsız (pençe kolun parçası).
Renkler skinle aynı aile (araclar/skin/bosluk_avcisi.py): koyu mor kabuk, menekşe parlak kenarlar, yeşil zar.

Tasarım (özgün): sivri kabuklu böcek başı (tepe, arkaya uzanan ense kabuğu, iki geriye kıvrık boynuz dikeni, çene
kıskaçları); göğüs ve sırt kabuğu plakaları (eklem çizgileri, menekşe kenar), kemer; dirsek kabuğu, önkoldan ele uzanan
menekşe uçlu pençe; bacak kabuğu. Evrimler: önkolda iri orak (Hilal Pençeler), sırtta üç diken (Diken Yelpazesi), damarlı
yeşil zar kanatlar (Zar Kanatlar), omuzda yeşil benekli kabuk plakası (Bukalemun Kabuk).
"""
import random

from _doku import *

KABUK = (78, 54, 116)
KABUK_K = (26, 16, 40)
KABUK_A = (120, 90, 170)
MENEKSE = (210, 150, 255)
MOR = (138, 60, 255)
YESIL = (96, 210, 150)
YESIL_K = (40, 110, 80)

YER = {
    "kabuk_tepe": (0, 0, 9, 2, 9), "ense": (36, 0, 6, 4, 4), "boynuz": (56, 0, 1, 5, 1), "cene": (60, 0, 1, 2, 1),
    "omuz_kabuk": (64, 0, 5, 3, 5), "pence": (84, 0, 3, 6, 1), "orak": (92, 0, 1, 10, 3),
    **gogus_yerleri(0, 12), **kemer_yerleri(0, 21), "sirt": (28, 12, 8, 8, 1),
    "diken0": (46, 12, 1, 5, 1), "diken1": (50, 12, 1, 5, 1), "diken2": (54, 12, 1, 5, 1),
    "zar": (0, 30, 11, 9, 1), "kanat_kemik": (24, 30, 12, 1, 1),
    "dirsek": (100, 0, 5, 2, 5), **bacak_zirhi_yerleri(64, 40),
}
YER.pop("amblem")
YER.pop("toka")
P = YER


def kabuk_boya(img, yer, tohum, renk=KABUK, eklem=3, kenar=True):
    """Kitin: parlak metal gibi, aralıklı koyu eklem çizgileri ve menekşe kenar."""
    metal_boya(img, yer, renk, tohum=tohum, parlama=0.22, alt_kenar=0.5, trim=MENEKSE if kenar else None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, yer, yz, lambda i, j, w, h: golge(KABUK_K, 0.9) if eklem and j % eklem == eklem - 1 and 0 < i < w - 1 else None)


def uc_boya(img, yer, tohum):
    """Pençe / diken / boynuz: kökte koyu kabuk, uca doğru parlayan menekşe."""
    metal_boya(img, yer, KABUK_K, tohum=tohum, parlama=0.3)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, yer, yz, lambda i, j, w, h: golge(MENEKSE, 0.7 + 0.5 * j / max(1, h - 1)) if j >= h // 2 else None)


def kafa(img):
    kabuk_boya(img, P["kabuk_tepe"], 1, eklem=0)
    yuz_boya(img, P["kabuk_tepe"], "ust", lambda i, j, w, h: golge(MOR, 1.0) if i == w // 2 else None)
    kabuk_boya(img, P["ense"], 2, eklem=2)
    uc_boya(img, P["boynuz"], 3)
    uc_boya(img, P["cene"], 4)


def govde(img):
    kabuk_boya(img, P["gogus"], 10, eklem=2)
    yuz_boya(img, P["gogus"], "on", lambda i, j, w, h: golge(MOR, 1.1) if i == w // 2 and j in (2, 3) else None)
    metal_boya(img, P["kemer"], KABUK_K, tohum=11, parlama=0.1, trim=KABUK_A)
    kabuk_boya(img, P["sirt"], 12, eklem=2)
    for k in range(3):
        uc_boya(img, P["diken%d" % k], 13 + k)
    # Zar kanat: yeşil zar, koyu damarlar, kenar menekşe
    r = random.Random(17)
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        def zar(i, j, w, h, yz=yz):
            if yz in ("ust", "alt", "sag", "sol"):
                return golge(YESIL_K, 0.9)
            if j == 0 or i == 0:
                return golge(MENEKSE, 0.9)
            if (i + 2 * j) % 5 == 0 or i % 4 == 0 and j < h - 2:
                return golge(YESIL_K, 0.85)
            return golge(YESIL, 0.75 + 0.25 * (1 - j / max(1, h)) + r.uniform(-0.05, 0.05))
        yuz_boya(img, P["zar"], yz, zar)
    uc_boya(img, P["kanat_kemik"], 18)


def kollar(img):
    kabuk_boya(img, P["omuz_kabuk"], 20, eklem=0)
    for yz in ("ust", "on", "arka", "sag", "sol"):
        yuz_boya(img, P["omuz_kabuk"], yz, lambda i, j, w, h: golge(YESIL, 0.9) if (i * 3 + j * 5) % 7 == 0 else None)
    uc_boya(img, P["pence"], 21)
    metal_boya(img, P["orak"], (170, 110, 240), tohum=22, parlama=0.4, trim=MENEKSE)
    kabuk_boya(img, P["dirsek"], 23, eklem=0)
    kabuk_boya(img, P["dizlik"], 24, eklem=0)
    kabuk_boya(img, P["uyluk"], 25, eklem=2)


def uret():
    img = yeni(128, 64)
    kafa(img)
    govde(img)
    kollar(img)
    kaydet(img, "bosluk_avcisi")

"""Sis Nişancısı: kapüşon, alın bandı, uzun pelerin, örtü omuzlar, toka, kemer, etek, pelerin ön kenarları ve bileklik ek
parçaları (client/model/sampiyon/SisNisancisiModeli, 128x64); elde boyundan büyük kalıntı topu (silah("sis_nisancisi")).
Renkler skinle aynı aile (araclar/skin/sis_nisancisi.py): koyu orman yeşili, sis yeşili, eski altın, kara demir.

Tasarım (özgün): önü açık derin kapüşon (iç gölgeli), arkada sivri ucu; alında ince altın bant, ortasında sis yeşili taş;
yerlere inen koyu yeşil pelerin (sis yeşili kıvrımlı desen, yırtık alt kenar, altın biye), omuzlarda pelerinin örtü katı,
göğüste yuvarlak altın toka, kara deri kemer, kara yeşil etek, kara demir bileklik (altın çizgi).
Top: kara demir gövde, eski altın halkalar ve iki yan kanat, gövdede ve ağızda parlayan sis yeşili yarıklar; iri ağız
başlığı, kısa namlu ve ağız tacı (içi parlak yeşil); arkada sivri dip, altta kabza, üstte ikinci tutamak.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
YESIL = (32, 70, 54)
YESIL_K = (14, 34, 26)
SIS = (120, 240, 180)
SIS_K = (50, 150, 110)
ALTIN = (214, 176, 90)
ALTIN_K = (140, 104, 44)
DEMIR = (52, 56, 62)
DEMIR_K = (26, 28, 32)
DERI = (40, 34, 30)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "kapuson": (0, 0, 9, 9, 9),
    "kapuson_uc": (36, 0, 3, 3, 3),
    "alin": (36, 6, 6, 1, 1),
    "alin_tasi": (50, 6, 2, 2, 1),
    "omuz": (56, 0, 5, 4, 6),
    "toka": (78, 0, 3, 3, 1),
    **pelerin_yerleri(0, 18, 10, 19),
    **kemer_yerleri(22, 18),               # kemer, toka2 → "toka" adını ezmesin diye aşağıda
    **pestamal_yerleri(58, 18, 6, 9),      # etek
    "bilek": (72, 18, 5, 2, 5),
    "pelerin_on": (92, 18, 2, 12, 1),
}
PARCALAR["kemer_toka"] = (50, 18, 3, 3, 1)
PARCALAR["toka"] = (78, 0, 3, 3, 1)
P = PARCALAR


def sis_deseni(i, j, faz=0.0):
    """Sis yeşili kıvrımlı desen (pelerin, kapüşon): ince, dalgalı yatay sis çizgileri, araları boş."""
    return abs(math.sin(j * 0.55 + math.sin(i * 0.7 + faz) * 1.4 + faz)) < 0.2


def zirh():
    img = yeni(128, 64)
    # Kapüşon: koyu yeşil kumaş; ön yüz yalnız çerçeve (içi saydam: yüz görünür), altı açık; iç gölge için kenar koyu
    kumas_boya(img, P["kapuson"], YESIL, tohum=1, kivrim=3, kenar=None)
    yuz_boya(img, P["kapuson"], "on", lambda i, j, w, h: (golge(ALTIN, 0.95) if j == 0 else golge(YESIL, 0.85 - 0.02 * j))
             if i in (0, w - 1) or j == 0 else (0, 0, 0, 0))
    yuz_boya(img, P["kapuson"], "alt", lambda i, j, w, h: golge(YESIL_K, 0.8) if i in (0, w - 1) or j in (0, h - 1) else (0, 0, 0, 0))
    for yz in ("sag", "sol", "arka", "ust"):
        yuz_boya(img, P["kapuson"], yz, lambda i, j, w, h: golge(SIS_K, 0.9) if sis_deseni(i, j, 0.7) else None)
    for yz in ("sag", "sol"):                # yan yüzlerin ön kenarı altın biye
        yuz_boya(img, P["kapuson"], yz, lambda i, j, w, h: golge(ALTIN, 0.9) if (i == 0 if yz == "sag" else i == w - 1) else None)
    kumas_boya(img, P["kapuson_uc"], YESIL, tohum=2, kivrim=2, kenar=None)
    # Alın bandı: altın, ortada sis yeşili taş
    metal_boya(img, P["alin"], ALTIN, tohum=3, parlama=0.3)
    metal_boya(img, P["alin_tasi"], SIS, tohum=4, parlama=0.4)
    yuz_boya(img, P["alin_tasi"], "on", lambda i, j, w, h: golge((220, 255, 236), 1.0) if (i, j) == (0, 0) else golge(SIS, 1.1))
    # Omuz örtüsü: pelerin kumaşı, alt kenar altın biye, üstte sis deseni
    kumas_boya(img, P["omuz"], YESIL, tohum=5, kivrim=2, kenar=ALTIN)
    yuz_boya(img, P["omuz"], "ust", lambda i, j, w, h: golge(SIS_K, 0.9) if sis_deseni(i, j, 1.9) else golge(YESIL, 0.95))
    # Toka: yuvarlak altın, ortada yeşil
    metal_boya(img, P["toka"], ALTIN, tohum=6, parlama=0.35)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(SIS, 1.1) if (i, j) == (1, 1) else (golge(ALTIN_K, 1.0) if (i + j) % 2 == 0 else None))
    # Pelerin: dış (arka) koyu yeşil + sis deseni + altın kenar; alt kenar yırtık; iç (ön) daha koyu
    kumas_boya(img, P["pelerin"], YESIL, tohum=7, kivrim=3, kenar=None, ust_kenar=ALTIN)
    yuz_boya(img, P["pelerin"], "arka", lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 3 != 1 else
             (golge(ALTIN, 0.9) if i in (0, w - 1) else (golge(SIS_K, 0.85 + 0.15 * (j / h)) if sis_deseni(i, j) else None)))
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 3 != 1 else golge(YESIL_K, 0.85 + 0.08 * math.sin(i * 1.7)))
    # Kemer: kara deri, altın toka
    metal_boya(img, P["kemer"], DERI, tohum=8, parlama=0.06, alt_kenar=0.6)
    metal_boya(img, P["kemer_toka"], ALTIN, tohum=9, parlama=0.3)
    # Etek: kara yeşil, altın alt kenar, ortada sis yeşili dikey şerit
    kumas_boya(img, P["etek"], YESIL_K, tohum=10, kivrim=2, kenar=ALTIN)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: golge(SIS_K, 0.9) if i in (2, 3) and j < h - 2 and j % 2 == 0 else None)
    # Bileklik: kara demir, altın çizgi
    metal_boya(img, P["bilek"], DEMIR, tohum=11, parlama=0.2, trim=ALTIN)
    # Pelerinin ön kenarları: dış yüz pelerin rengi, altın biye
    kumas_boya(img, P["pelerin_on"], YESIL, tohum=12, kivrim=2, kenar=None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["pelerin_on"], yz, lambda i, j, w, h: golge(ALTIN, 0.9) if (i == w - 1 and yz == "on") or (j == h - 1) else None)
    kaydet(img, "sis_nisancisi")


# --- Kalıntı topu --------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dip altta, ağız +Y). Tutarken −X üst (ikinci tutamak),
# +X alt (kabza x = z = 8). Gövde ekseni x = 4: top elin üstünden geçer.
TOP = [
    ("govde", 1, -8, 5, 6, 22, 6, 0, 0),
    ("bas", 0, 14, 4, 8, 4, 8, 24, 0),
    ("namlu", 2, 18, 6, 4, 6, 4, 24, 12),
    ("agiz", 1, 24, 5, 6, 2, 6, 40, 12),
    ("dip", 2, -14, 6, 4, 6, 4, 0, 28),
    ("dip_uc", 1.5, -16, 5.5, 5, 2, 5, 16, 28),
    ("kanat", 2, 2, 4, 4, 10, 1, 36, 22),
    ("kanat2", 2, 2, 11, 4, 10, 1, 36, 22),
    ("kabza", 7, -2, 7, 2, 4, 2, 46, 22),
    ("sap", -1, 2, 7.5, 1, 6, 1, 54, 22),
    ("sap_ayak", 0, 2, 7.5, 1, 1, 1, 58, 22),
    ("sap_ayak2", 0, 7, 7.5, 1, 1, 1, 58, 22),
    ("halka", 0.5, -6, 4.5, 7, 1, 7, 16, 36),
    ("halka2", 0.5, 10, 4.5, 7, 1, 7, 16, 36),
]


def _t(ad):
    for k in TOP:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _tyer(ad):
    _, x, y, z, w, h, d, u, v = _t(ad)
    return (u, v, w, h, d)


def _tyuz(ad, yz):
    return yuz(*_tyer(ad), yz)


def top():
    doku = yeni(64, 64)
    r = random.Random(50)
    metal_kutu(doku, _tyer("govde"), DEMIR, r, isik=1.05, parlama=0.22)
    for yz in ("sag", "sol", "on", "arka"):    # gövdede parlayan sis yeşili yarıklar (ortada, boyuna) ve altın perçinler
        x0, y0, x1, y1 = _tyuz("govde", yz)
        cx = (x0 + x1) // 2
        for y in range(y0 + 3, y1 - 5):
            if (y - y0) % 4 != 0:
                doku.putpixel((cx, y), golge(SIS, 1.1 if (y - y0) % 4 == 2 else 0.85))
                doku.putpixel((cx - 1, y), golge(SIS_K, 0.8))
        for y in (y0 + 1, y1 - 2):
            doku.putpixel((x0 + 1, y), golge(ALTIN, 1.2))
            doku.putpixel((x1 - 2, y), golge(ALTIN, 1.2))
    metal_kutu(doku, _tyer("bas"), DEMIR, r, isik=1.0, parlama=0.25)
    for yz in ("sag", "sol", "on", "arka"):    # ağız başlığında altın çerçeve ve yeşil göz
        x0, y0, x1, y1 = _tyuz("bas", yz)
        for x in range(x0, x1):
            doku.putpixel((x, y0), golge(ALTIN, 1.1))
            doku.putpixel((x, y1 - 1), golge(ALTIN_K, 0.9))
        for x in range(x0 + 3, x1 - 3):
            doku.putpixel((x, y0 + 1), golge(SIS, 1.15))
            doku.putpixel((x, y0 + 2), golge(SIS_K, 0.9))
    boya(doku, _tyuz("bas", "ust"), golge(DEMIR, 1.2))
    boya(doku, _tyuz("bas", "alt"), golge(DEMIR, 0.6))
    metal_kutu(doku, _tyer("namlu"), DEMIR, r, isik=1.0, parlama=0.2)
    metal_kutu(doku, _tyer("agiz"), ALTIN, r, isik=1.0, parlama=0.3)
    x0, y0, x1, y1 = _tyuz("agiz", "ust")       # ağız: parlak yeşil çekirdek
    for x in range(x0, x1):
        for y in range(y0, y1):
            dx, dy = x - (x0 + x1 - 1) / 2, y - (y0 + y1 - 1) / 2
            dd = dx * dx + dy * dy
            if dd < 1.2:
                doku.putpixel((x, y), (230, 255, 240, 255))
            elif dd < 5:
                doku.putpixel((x, y), golge(SIS, 1.05))
            elif dd < 7:
                doku.putpixel((x, y), golge(SIS_K, 0.7))
    metal_kutu(doku, _tyer("dip"), DEMIR, r, isik=0.95, parlama=0.15)
    metal_kutu(doku, _tyer("dip_uc"), ALTIN, r, isik=0.95, parlama=0.25)
    metal_kutu(doku, _tyer("kanat"), ALTIN, r, isik=1.05, parlama=0.3)
    for yz in ("on", "arka"):                  # kanatta oyma çizgi
        x0, y0, x1, y1 = _tyuz("kanat", yz)
        for y in range(y0 + 1, y1 - 1, 2):
            doku.putpixel((x0 + 1 + (y // 2) % 2, y), golge(ALTIN_K, 0.85))
    metal_kutu(doku, _tyer("kabza"), DERI, r, isik=1.2, parlama=0.1)
    for ad in ("sap", "sap_ayak"):
        metal_kutu(doku, _tyer(ad), DEMIR_K, r, isik=1.3, parlama=0.15)
    metal_kutu(doku, _tyer("halka"), ALTIN, r, isik=1.05, parlama=0.3)
    kutular = [k[1:] for k in TOP]
    silah("sis_nisancisi", kutular, doku, tutus=TUTUS)


# Tutuş: el kabzada (y ≈ 0 → translation 5,5). Birinci şahısta top küçük, ağzı ekranın içine, sağ altta.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [-75, 90, 0], "translation": [3.0, -3.0, -3.0], "scale": [0.36, 0.36, 0.36]},
    "firstperson_lefthand": {"rotation": [-75, 90, 0], "translation": [3.0, -3.0, -3.0], "scale": [0.36, 0.36, 0.36]},
}


def uret():
    zirh()
    top()

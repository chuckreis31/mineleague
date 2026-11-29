"""Denge Bekçisi: manastır bekçisinin ek parçaları (client/model/sampiyon/DengeBekcisiModeli, 128x64) ve elde geniş düz
kılıç (silah("denge_bekcisi")). Renkler skinle aynı aile (araclar/skin/denge_bekcisi.py): lacivert, gri çelik, ruh mavisi.

Tasarım (özgün): burun altından enseye saran lacivert bez maske (yatay kıvrım, önde dikiş), çeneden sarkan bez; mavi alın
bandı (önde gümüş ay-yıldız değil: tek gümüş düğme), tepede kara topuz ve içinden geçen gümüş saç çubuğu (uçları mavi); gümüş tokalı koyu kemer, göğüste
mor-lacivert çapraz kuşak (gümüş dikiş), lacivert önlük (mavi kenar), arkada uzun lacivert etek; tek lamlı, kanatlı gri çelik
omuzluk (mavi bağ ipi), gri bileklik, gri uyluk plakası ve dizlik. Kılıç: geniş, kesik uçlu düz kara çelik namlu; ortasında
soluk mavi ruh oluğu, kare siper, lacivert sargılı kabza, halka topuz.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
LACI = (36, 42, 92)
LACI_K = (18, 22, 50)
LACI_A = (64, 76, 150)
MOR = (66, 70, 170)
MAVI = (70, 110, 230)
RUH = (160, 196, 255)
GRI = (128, 134, 156)
GRI_K = (76, 80, 98)
GUMUS = (206, 212, 228)
SAC = (26, 26, 40)
DEMIR = (72, 76, 90)
DEMIR_A = (150, 156, 172)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "maske": (0, 0, 9, 3, 9),
    "cene_bez": (36, 0, 6, 2, 1),
    "alin_bandi": (36, 4, 9, 1, 9),
    "topuz": (72, 0, 3, 3, 3),
    "sac_cubugu": (84, 0, 7, 1, 1),
    **kemer_yerleri(0, 14),                # kemer, toka (28, 14)
    "kusak": (36, 14, 2, 13, 1),
    **pestamal_yerleri(42, 14, 6, 9),
    **pelerin_yerleri(56, 14, 8, 12),
    **omuzluk_yerleri(0, 30),              # omuz, lam1, lam2, kanat (28, 30)
    "bilek": (60, 30, 5, 2, 5),
    **bacak_zirhi_yerleri(80, 30),         # dizlik, uyluk (80, 36)
}
P = PARCALAR
YANLAR = ("on", "arka", "sag", "sol")


def zirh():
    img = yeni(128, 64)
    # Maske: lacivert bez, yatay kıvrımlar; önde ortada dikiş, burun çıkıntısı gölgesi
    kumas_boya(img, P["maske"], LACI, tohum=1, kivrim=4, kenar=None)
    for yz in YANLAR:
        yuz_boya(img, P["maske"], yz, lambda i, j, w, h: golge(LACI_K, 0.95) if j == 1 and i % 3 == 0 else (golge(LACI_A, 0.9) if j == 0 else None))
    yuz_boya(img, P["maske"], "on", lambda i, j, w, h: golge(LACI_K, 0.8) if i == 4 and j > 0 else (golge(LACI_A, 1.05) if j == 0 and i in (3, 5) else None))
    kumas_boya(img, P["cene_bez"], LACI, tohum=2, kivrim=3, kenar=None)
    yuz_boya(img, P["cene_bez"], "on", lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i in (0, w - 1) else None)
    # Alın bandı: mavi, önde gümüş düğme
    kumas_boya(img, P["alin_bandi"], MAVI, tohum=3, kivrim=3, kenar=None)
    yuz_boya(img, P["alin_bandi"], "on", lambda i, j, w, h: golge(GUMUS, 1.1) if i == 4 else None)
    # Topuz: kara saç (tepede halka parlaması); bağ gümüş
    sac_boya(img, P["topuz"], SAC, (14, 14, 22), tohum=4)
    yuz_boya(img, P["topuz"], "ust", lambda i, j, w, h: golge((70, 70, 100), 1.0) if (i, j) == (1, 1) else golge(SAC, 1.2))
    metal_boya(img, P["sac_cubugu"], GUMUS, tohum=5, parlama=0.2)
    yuz_boya(img, P["sac_cubugu"], "on", lambda i, j, w, h: golge(MAVI, 1.0) if i in (0, w - 1) else None)
    # Kemer: koyu deri, gümüş toka
    metal_boya(img, P["kemer"], LACI_K, tohum=6, parlama=0.08, alt_kenar=0.6)
    for yz in YANLAR:
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(MOR, 0.9) if j == 0 else None)
    metal_boya(img, P["toka"], GUMUS, tohum=7, parlama=0.3)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(MAVI, 1.0) if (i, j) == (1, 1) else None)
    # Çapraz kuşak: mor-lacivert, kenarlarda gümüş dikiş
    kumas_boya(img, P["kusak"], MOR, tohum=8, kivrim=5, kenar=None)
    for yz in ("on", "arka"):
        yuz_boya(img, P["kusak"], yz, lambda i, j, w, h: golge(GUMUS, 0.9) if j % 3 == 1 and i == 0 else None)
    # Önlük: lacivert, mavi kenar; ortada dikey koyu kıvrım
    kumas_boya(img, P["etek"], LACI, tohum=9, kivrim=3, kenar=MAVI, ust_kenar=LACI_A)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: golge(LACI_K, 0.9) if i in (2, 3) and j < h - 2 and j % 2 == 0 else None)
    # Arka etek: lacivert, mavi kenar; iç (ön yüz) koyu
    kumas_boya(img, P["pelerin"], LACI, tohum=10, kivrim=3, kenar=MAVI, ust_kenar=LACI_A)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(LACI_K, 0.95 + 0.08 * math.sin(i * 1.7)))
    # Omuzluk: gri çelik kubbe (mavi bağ ipi: üstte çapraz), lam koyu gri, kanat gri
    metal_boya(img, P["omuz"], GRI, tohum=11, parlama=0.2, trim=GRI_K, percin=GUMUS)
    yuz_boya(img, P["omuz"], "ust", lambda i, j, w, h: golge(MAVI, 0.9) if i == j or i == w - 1 - j else None)
    metal_boya(img, P["lam1"], GRI_K, tohum=12, parlama=0.16, alt_kenar=0.5)
    for yz in YANLAR:
        yuz_boya(img, P["lam1"], yz, lambda i, j, w, h: golge(MAVI, 0.8) if j == 1 and i % 2 == 0 else None)
    metal_boya(img, P["lam2"], GRI_K, tohum=13, parlama=0.14)
    metal_boya(img, P["kanat"], GRI, tohum=14, parlama=0.22)
    # Bileklik, uyluk, dizlik: gri
    metal_boya(img, P["bilek"], GRI, tohum=15, parlama=0.2, trim=MAVI)
    metal_boya(img, P["uyluk"], GRI_K, tohum=16, parlama=0.18)
    for yz in YANLAR:
        yuz_boya(img, P["uyluk"], yz, lambda i, j, w, h: golge(GRI, 1.0) if j == 1 else None)
    metal_boya(img, P["dizlik"], GRI, tohum=17, parlama=0.25)
    kaydet(img, "denge_bekcisi")


# --- Kılıç ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik (kabza altta, uç +Y, eksen x = z = 8)
KILIC = [
    ("namlu", 5.5, 5, 7.5, 5, 15, 1, 0, 0),
    ("oluk", 7.5, 6, 7.25, 1, 12, 1.5, 12, 0),
    ("uc", 5.5, 20, 7.5, 3, 2, 1, 20, 0),
    ("siper", 4, 3, 7, 8, 2, 2, 0, 22),
    ("kabza", 7, -4, 7, 2, 7, 2, 20, 22),
    ("topuz", 6.5, -6, 6.5, 3, 2, 3, 28, 22),
]


def _k(ad):
    for k in KILIC:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _kyer(ad):
    _, x, y, z, w, h, d, u, v = _k(ad)
    return (u, v, int(math.ceil(w)), int(math.ceil(h)), int(math.ceil(d)))


def _kyuz(ad, yz):
    return yuz(*_kyer(ad), yz)


def kilic():
    doku = yeni(64, 64)
    r = random.Random(47)
    # Namlu (5x15x1): kara çelik, ağız kenarı (sağ sütun) parlak çelik, sırt (sol sütun) koyu; uca doğru aydınlanır
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _kyuz("namlu", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                i = x - x0
                t = (y - y0) / (y1 - y0 - 1)
                agiz = (i == 4) if yz == "on" else (i == 0)
                renk = DEMIR_A if agiz else DEMIR
                doku.putpixel((x, y), golge(renk, (1.1 - 0.15 * t) * (1 + r.uniform(-0.04, 0.04))))
    for yz in ("sag", "sol"):
        boya(doku, _kyuz("namlu", yz), golge(DEMIR_A, 0.9))
    for yz in ("ust", "alt"):
        boya(doku, _kyuz("namlu", yz), DEMIR)
    # Ruh oluğu: soluk mavi, nabız gibi açık-koyu
    for yz in YANLAR + ("ust", "alt"):
        x0, y0, x1, y1 = _kyuz("oluk", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                doku.putpixel((x, y), golge(RUH, 0.85 + 0.2 * math.sin((y - y0) * 0.8)))
    # Kesik uç: parlak çelik
    metal_kutu(doku, _kyer("uc"), DEMIR_A, r, isik=1.1)
    # Siper: kare koyu çelik, gümüş kenar
    metal_kutu(doku, _kyer("siper"), DEMIR, r, isik=1.15, parlama=0.2)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _kyuz("siper", yz)
        for x in range(x0, x1):
            doku.putpixel((x, y0), golge(GUMUS, 1.0))
    # Kabza: lacivert sargı, baklava deseni; topuz gri halka
    for yz in YANLAR:
        x0, y0, x1, y1 = _kyuz("kabza", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                sarim = (y - y0 + (x - x0)) % 3 == 0
                doku.putpixel((x, y), golge(LACI_A if sarim else LACI, 1.0))
    for yz in ("ust", "alt"):
        boya(doku, _kyuz("kabza", yz), LACI_K)
    metal_kutu(doku, _kyer("topuz"), GRI, r, isik=1.15, parlama=0.22)
    for yz in YANLAR:
        x0, y0, x1, y1 = _kyuz("topuz", yz)
        doku.putpixel((x0 + 1, y0), golge(GRI_K, 0.6))
    kutular = [k[1:] for k in KILIC]
    silah("denge_bekcisi", kutular, doku, tutus=TUTUS)


# Tutuş: kabzanın ortası (y ≈ −0,5) ele (translation 5). Birinci şahısta ekranın sağ altında yatık.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.0, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 5.0, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.4, 2.6, 1.13], "scale": [0.48, 0.48, 0.48]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.4, 2.6, 1.13], "scale": [0.48, 0.48, 0.48]},
}


def uret():
    zirh()
    kilic()

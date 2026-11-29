"""Şerif Nişancı: şapka, saç, yaka, ceket eteği / kuyruğu, apolet, manşet ve çizme ağzı ek parçaları
(client/model/sampiyon/SerifNisanciModeli, 128x64), elde uzun dürbünlü tüfek (silah("serif_nisanci")). Renkler skinle aynı
aile (araclar/skin/serif_nisanci.py): lacivert, mor, altın, pirinç, ceviz.

Tasarım (özgün): kenarı geniş, gövdesi uzun mor silindir şapka; altın bant, bantta pirinç dürbün (camgöbeği mercek);
arkaya ve iki yana dökülen düz koyu saç; altın kenarlı mor yaka; lacivert ceketin önde iki parçalı eteği, arkada ortası
yarık uzun kuyruğu (altın biye); altın püsküllü mor apolet, altın manşet, kahve çizme ağzı.
Tüfek: ceviz dipçik (pirinç dip plakası, kakma), tabanca kabzası, pirinç kaplı mekanizma, uzun kara çelik namlu (pirinç
bilezik), ağızda fren, namlu üstünde pirinç dürbün (iki uçta mercek); ince altın kakma çizgileri.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
LACI = (44, 60, 128)
LACI_K = (24, 32, 74)
MOR = (104, 56, 160)
MOR_K = (58, 26, 96)
MOR_A = (150, 100, 206)
ALTIN = (236, 190, 82)
ALTIN_K = (160, 112, 34)
PIRINC = (200, 150, 72)
SAC = (54, 34, 30)
SAC_K = (30, 18, 16)
DERI = (104, 64, 40)
CEVIZ = (120, 70, 40)
CEVIZ_K = (74, 40, 22)
CELIK = (64, 68, 82)
CAM = (110, 230, 240)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "kenar": (0, 0, 11, 1, 11),
    "bant": (44, 0, 9, 2, 9),
    "sapka": (0, 12, 8, 7, 8),
    "durbun": (80, 0, 2, 2, 3),
    "sac": (32, 12, 9, 10, 2),
    "sac_yan": (54, 12, 1, 7, 4),
    "yaka": (64, 12, 2, 6, 1),
    **kemer_yerleri(0, 27),                # kemer, toka (28, 27)
    **pestamal_yerleri(36, 27, 8, 7),      # etek
    **pelerin_yerleri(54, 27, 9, 10),      # ceket kuyruğu
    "bilek": (74, 27, 5, 2, 5),
    "apolet": (94, 27, 5, 1, 5),
    "cizme": (0, 35, 5, 2, 5),
}
P = PARCALAR


def zirh():
    img = yeni(128, 64)
    # Şapka: mor keçe (hafif kıvrım, üstü açık), kenar koyu mor (üstü biraz açık), altın bant + ön ortada mor taş
    kumas_boya(img, P["sapka"], MOR, tohum=1, kivrim=4, kenar=None)
    yuz_boya(img, P["sapka"], "ust", lambda i, j, w, h: golge(MOR_A, 0.85 - 0.04 * (abs(i - 3.5) + abs(j - 3.5)) / 2))
    for yz in ("on", "sag", "sol", "arka"):  # gövdenin üst satırı açık (keçe kenarı), alt satırı bantın gölgesi
        yuz_boya(img, P["sapka"], yz, lambda i, j, w, h: golge(MOR_A, 0.8) if j == 0 else (golge(MOR_K, 0.9) if j == h - 1 else None))
    kumas_boya(img, P["kenar"], MOR_K, tohum=2, kivrim=3, kenar=None)
    yuz_boya(img, P["kenar"], "ust", lambda i, j, w, h: golge(MOR, 0.9 + 0.08 * math.sin(i * 1.3 + j)) if 0 < i < w - 1 and 0 < j < h - 1 else golge(MOR_K, 1.1))
    yuz_boya(img, P["kenar"], "alt", lambda i, j, w, h: golge(MOR_K, 0.6))
    metal_boya(img, P["bant"], ALTIN, tohum=3, parlama=0.26, alt_kenar=0.6)
    yuz_boya(img, P["bant"], "on", lambda i, j, w, h: golge((180, 90, 230), 1.15 if j == 0 else 0.85) if i == w // 2 else None)
    # Dürbün: pirinç tüp, ön yüzde camgöbeği mercek (ışık lekeli), arkada koyu göz merceği
    metal_boya(img, P["durbun"], PIRINC, tohum=4, parlama=0.3)
    yuz_boya(img, P["durbun"], "on", lambda i, j, w, h: golge(CAM, 1.15 if (i, j) == (0, 0) else 0.9))
    yuz_boya(img, P["durbun"], "arka", lambda i, j, w, h: golge((20, 40, 50), 1.0))
    # Saç: koyu kestane, aşağı akan lifler; yan perçemler aynı
    sac_boya(img, P["sac"], SAC, SAC_K, tohum=5)
    sac_boya(img, P["sac_yan"], SAC, SAC_K, tohum=6)
    # Yaka: mor kadife, dış kenarda altın biye
    kumas_boya(img, P["yaka"], MOR, tohum=7, kivrim=2, kenar=None, ust_kenar=MOR_A)
    yuz_boya(img, P["yaka"], "on", lambda i, j, w, h: golge(ALTIN, 1.0) if i == 0 else None)
    yuz_boya(img, P["yaka"], "arka", lambda i, j, w, h: golge(ALTIN, 1.0) if i == w - 1 else None)
    # Kemer: kahve deri, altın toka (ortada mor taş)
    metal_boya(img, P["kemer"], DERI, tohum=8, parlama=0.08, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(ALTIN_K, 0.9) if j == 0 and i % 2 == 0 else None)
    metal_boya(img, P["toka"], ALTIN, tohum=9, parlama=0.3)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge((180, 90, 230), 1.1) if (i, j) == (1, 1) else None)
    # Ceket eteği (önde): lacivert, altın biye alt kenarda, ortada yarık (iki parça), pirinç düğme sırası iki yanda
    kumas_boya(img, P["etek"], LACI, tohum=10, kivrim=3, kenar=ALTIN)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: (0, 0, 0, 0) if i in (3, 4) and j >= 3 else
             (golge(LACI_K, 0.9) if i in (2, 5) and j >= 2 else (golge(PIRINC, 1.15) if i in (1, 6) and j in (1,) else None)))
    yuz_boya(img, P["etek"], "arka", lambda i, j, w, h: (0, 0, 0, 0) if i in (3, 4) and j >= 3 else golge(LACI_K, 0.95))
    # Ceket kuyruğu (arkada): dış yüz lacivert, altın biye, ortada yarık; iç yüz mor astar
    kumas_boya(img, P["pelerin"], LACI, tohum=11, kivrim=3, kenar=ALTIN)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: (0, 0, 0, 0) if i == 4 and j >= 4 else golge(MOR_K, 0.9 + 0.08 * math.sin(i * 1.7)))
    yuz_boya(img, P["pelerin"], "arka", lambda i, j, w, h: (0, 0, 0, 0) if i == 4 and j >= 4 else
             (golge(ALTIN, 0.95) if i in (0, w - 1) else (golge(PIRINC, 1.15) if j == 1 and i in (2, 6) else None)))
    # Manşet: altın, ortasında mor şerit
    metal_boya(img, P["bilek"], ALTIN, tohum=12, parlama=0.22)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["bilek"], yz, lambda i, j, w, h: golge(MOR, 1.0) if j == 1 and i % 2 == 0 else None)
    # Apolet: üstü mor, altın çerçeve; yanlarda altın saçak
    kumas_boya(img, P["apolet"], MOR, tohum=13, kivrim=2, kenar=None)
    yuz_boya(img, P["apolet"], "ust", lambda i, j, w, h: golge(ALTIN, 1.05) if i in (0, w - 1) or j in (0, h - 1) else golge(MOR, 1.0 + 0.05 * ((i + j) % 2)))
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["apolet"], yz, lambda i, j, w, h: golge(ALTIN, 1.1 if i % 2 == 0 else 0.8))
    # Çizme ağzı: kahve deri, üst kenar açık, ortada dikiş
    metal_boya(img, P["cizme"], DERI, tohum=14, parlama=0.12, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["cizme"], yz, lambda i, j, w, h: golge(ALTIN_K, 0.8) if j == 1 and i % 2 == 1 else None)
    kaydet(img, "serif_nisanci")


# --- Tüfek ---------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dipçik altta, namlu +Y, kabza x = z = 8). Nişan alırken
# eşyanın −X yüzü yukarı bakar (dürbün −X'te), +X aşağı (kabza); namlu ekseni x = 5,5: tüfek kolun üstünden geçer.
TUFEK = [
    ("dipcik", 4, -11, 7, 3, 10, 2, 0, 0),
    ("dipcik_alt", 7, -11, 7, 2, 5, 2, 10, 0),
    ("dip", 4, -12, 6.5, 5, 1, 3, 18, 0),
    ("kabza", 7, -2, 7, 2, 4, 2, 34, 0),
    ("govde", 4, -1, 6.5, 3, 8, 3, 42, 0),
    ("namlu", 4.5, 7, 7, 2, 19, 2, 0, 12),
    ("kundak", 6.5, 7, 7, 2, 9, 2, 8, 12),
    ("agiz", 4, 26, 6.5, 3, 2, 3, 16, 12),
    ("bilezik", 4, 19, 6.5, 3, 1, 3, 28, 12),
    ("durbun", 2, 3, 7, 2, 10, 2, 40, 12),
    ("durbun_on", 1.5, 13, 6.5, 3, 1, 3, 16, 17),
    ("durbun_arka", 1.5, 2, 6.5, 3, 1, 3, 28, 17),
    ("ayak", 3.5, 6, 7.5, 1, 3, 1, 50, 12),
]


def _t(ad):
    for k in TUFEK:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _tyer(ad):
    _, x, y, z, w, h, d, u, v = _t(ad)
    return (u, v, w, h, d)


def _tyuz(ad, yz):
    return yuz(*_tyer(ad), yz)


def ahsap(doku, yer, renk, koyu, r, damar=3):
    """Ceviz ağacı: boyuna damar (yüz boyunca dalgalı koyu çizgiler), yan yüzlerde yukarıdan ışık."""
    u, v, w, h, d = yer
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                dalga = math.sin((y - y0) * 0.7 + (x - x0) * 1.9 + r.uniform(0, 0.4))
                c = golge(koyu, isik_ * 1.05) if dalga > 0.82 and (x - x0) % damar != 1 else golge(renk, isik_ * (1.0 + 0.1 * dalga))
                doku.putpixel((x, y), c)
    boya(doku, yuz(u, v, w, h, d, "ust"), golge(renk, 1.15))
    boya(doku, yuz(u, v, w, h, d, "alt"), golge(koyu, 0.9))


def tufek():
    doku = yeni(64, 64)
    r = random.Random(20)
    for ad in ("dipcik", "dipcik_alt", "kabza", "kundak"):
        ahsap(doku, _tyer(ad), CEVIZ, CEVIZ_K, r)
    # Dipçikte altın kakma (yan yüzlerde bir eşkenar dörtgen), kabzada kesik çizgili tutamak
    for yz in ("sag", "sol"):
        x0, y0, x1, y1 = _tyuz("dipcik", yz)
        for (i, j) in ((0, 4), (1, 3), (1, 5), (0, 6)):
            if x0 + i < x1:
                doku.putpixel((x0 + i, y0 + j), golge(ALTIN, 1.05))
        x0, y0, x1, y1 = _tyuz("kabza", yz)
        for j in range(y0 + 1, y1 - 1, 2):
            for x in range(x0, x1):
                doku.putpixel((x, j), golge(CEVIZ_K, 0.8))
    for ad in ("dip", "bilezik", "durbun_on", "durbun_arka", "ayak"):
        metal_kutu(doku, _tyer(ad), PIRINC, r, isik=1.1, parlama=0.25)
    metal_kutu(doku, _tyer("govde"), PIRINC, r, isik=1.0, parlama=0.3)
    for yz in ("sag", "sol", "on", "arka"):   # mekanizmada kara çelik pencere ve vida
        x0, y0, x1, y1 = _tyuz("govde", yz)
        for y in range(y0 + 2, y1 - 2):
            doku.putpixel((x0 + 1, y), golge(CELIK, 0.9))
        doku.putpixel((x1 - 1, y0 + 1), golge(ALTIN, 1.3))
    metal_kutu(doku, _tyer("namlu"), CELIK, r, isik=1.05, parlama=0.22)
    for yz in ("sag", "sol", "on", "arka"):   # namlu boyunca ince parlak çizgi (cilalı çelik)
        x0, y0, x1, y1 = _tyuz("namlu", yz)
        for y in range(y0, y1):
            doku.putpixel((x0, y), golge(CELIK, 1.45 if (y - y0) % 6 else 1.1))
    metal_kutu(doku, _tyer("agiz"), CELIK, r, isik=0.85, parlama=0.15)
    boya(doku, _tyuz("agiz", "ust"), (14, 14, 18))
    for yz in ("sag", "sol", "on", "arka"):   # namlu ağzı freninde yarıklar
        x0, y0, x1, y1 = _tyuz("agiz", yz)
        doku.putpixel((x0 + 1, y0), (20, 20, 26))
    metal_kutu(doku, _tyer("durbun"), PIRINC, r, isik=0.95, parlama=0.3)
    for yz in ("sag", "sol", "on", "arka"):
        x0, y0, x1, y1 = _tyuz("durbun", yz)
        for x in range(x0, x1):
            doku.putpixel((x, y0 + 4), golge(ALTIN_K, 0.85))
    boya(doku, _tyuz("durbun_on", "ust"), golge(CAM, 1.0))
    doku.putpixel(_tyuz("durbun_on", "ust")[:2], golge((230, 255, 255), 1.0))
    boya(doku, _tyuz("durbun_arka", "alt"), golge(CAM, 0.6))
    kutular = [k[1:] for k in TUFEK]
    silah("serif_nisanci", kutular, doku, tutus=TUTUS)


# Tutuş: el kabzada (y ≈ 0 → translation 5,5). Birinci şahısta namlu ekranın içine, tüfek sağ altta (nişangâhtan uzak).
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [-70, 90, 0], "translation": [3.0, -2.5, -3.0], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [-70, 90, 0], "translation": [3.0, -2.5, -3.0], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    zirh()
    tufek()

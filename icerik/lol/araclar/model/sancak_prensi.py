"""Sancak Prensi: genç prensin zırh ek parçaları ve sırt sancağı (client/model/sampiyon/SancakPrensiModeli, 128x64), elde
kanatlı mızrak (silah("sancak_prensi")). Renkler skinle aynı aile (araclar/skin/sancak_prensi.py): altın, gece mavisi, gümüş.

Tasarım (özgün): mavi tüylü altın miğfer, altın yanaklıklar, alında mavi taş; gümüş göğüs plakasının üstünde altın kenarlı
mavi tabard (göğüste altın kanatlı kalkan arması), belden dize inen tabard eteği, sırtta dar mavi pelerin; iri, yuvarlak
altın omuzluklar (kubbe + artı biçimli iki kat), gümüş-altın dirseklik / bileklik, uyluk plakası, dizlik. Sol omzun arkasında
sırt sancağı: altın topuzlu direk, üstte yatay kol, ondan sarkan mavi-altın bayrak (sancak dikiliyken gizli).
Mızrak: altın-beyaz sap, altın halkalar, kanat biçimli siper, geniş gümüş yaprak uç, uca yakın küçük çatal mavi flama.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
ALTIN = (242, 190, 64)
ALTIN_K = (170, 120, 30)
MAVI = (40, 78, 196)
MAVI_K = (22, 44, 120)
MAVI_A = (80, 130, 236)
GUMUS = (210, 218, 230)
GUMUS_K = (150, 160, 178)
TAS = (70, 150, 255)
BEYAZ = (240, 238, 228)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    **migfer_yerleri(0, 0),                # bant, kubbe (0, 12), tepe (40, 0)
    **tuy_yerleri(60, 0),
    "yanak": (72, 0, 1, 5, 4),
    "alin_tasi": (82, 0, 2, 2, 1),
    "dirsek": (88, 0, 5, 2, 5), "bilek": (108, 0, 5, 2, 5),
    **bacak_zirhi_yerleri(88, 8),          # dizlik, uyluk (88, 14)
    "gogus": (0, 23, 9, 7, 1),
    "kemer": (28, 23, 9, 2, 5),
    "tabard": (56, 23, 6, 8, 1),
    **pelerin_yerleri(0, 31, 7, 14),
    **pestamal_yerleri(16, 31, 6, 9),
    "direk": (30, 31, 1, 26, 1),
    "direk_uc": (34, 31, 2, 2, 2),
    "direk_kol": (34, 35, 7, 1, 1),
    "bayrak": (34, 37, 7, 10, 1),
    "omuz": (70, 31, 7, 4, 7),             # InsanParcalari.omuzluk(lam = 2, kanatsız)
    "lam1": (70, 42, 6, 2, 6),
    "lam2": (70, 50, 5, 2, 5),
    "omuz_x": (98, 31, 9, 3, 5),           # artı biçimli yuvarlatma katları
    "omuz_z": (98, 39, 5, 3, 9),
}
P = PARCALAR


def altin(img, yer, tohum, **k):
    k.setdefault("parlama", 0.24)
    metal_boya(img, yer, ALTIN, tohum=tohum, **k)


def arma(i, j, w, h, ox=0, oy=0):
    """Altın kanatlı kalkan arması (6 genişliğinde yüz için): ortada küçük kalkan, iki yanda yukarı açılan kanat."""
    i -= ox
    j -= oy
    if 2 <= i <= 3 and 1 <= j <= 4:
        return golge(ALTIN, 1.15 if j == 1 else 1.0 - 0.05 * j) if not (j == 4 and i == 3) else golge(ALTIN_K, 1.0)
    if j == 1 and i in (0, 5):
        return golge(ALTIN, 1.05)
    if j == 2 and i in (1, 4):
        return golge(ALTIN, 0.95)
    return None


def zirh():
    img = yeni(128, 64)
    # Miğfer: altın; bantın alt kenarı koyu altın, perçin mavi taş; kubbede ön-arka mavi sırt
    altin(img, P["bant"], 1, trim=ALTIN_K, percin=TAS)
    altin(img, P["kubbe"], 2, parlama=0.3)
    altin(img, P["tepe"], 3, parlama=0.3)
    yuz_boya(img, P["kubbe"], "ust", lambda i, j, w, h: golge(MAVI, 1.0 if j % 2 else 0.85) if i == w // 2 else None)
    for yz in ("on", "arka"):
        yuz_boya(img, P["kubbe"], yz, lambda i, j, w, h: golge(MAVI, 0.95) if i == w // 2 else None)
    # Tüy: mavi, yan yüzlerde arkaya yatık açık / koyu lifler
    kumas_boya(img, P["tuy"], MAVI, tohum=4, kivrim=2, kenar=None)
    kumas_boya(img, P["tuy_uc"], MAVI_A, tohum=5, kivrim=2, kenar=None)
    for ad in ("tuy", "tuy_uc"):
        for yz in ("sag", "sol"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge((150, 190, 255), 1.0) if (j - i) % 3 == 0
                     else (golge(MAVI_K, 1.0) if (j - i) % 3 == 2 else None))
    # Yanaklıklar: altın, iç kenar koyu; alın taşı mavi
    altin(img, P["yanak"], 6, parlama=0.2, trim=ALTIN_K)
    metal_boya(img, P["alin_tasi"], TAS, tohum=7, parlama=0.4)
    yuz_boya(img, P["alin_tasi"], "on", lambda i, j, w, h: golge((210, 236, 255), 1.0) if i == 0 and j == 0 else None)
    # Göğüs plakası (tabardın altında kenarları görünür): gümüş
    metal_boya(img, P["gogus"], GUMUS, tohum=8, parlama=0.22)
    # Kemer: altın kakmalı koyu mavi deri
    metal_boya(img, P["kemer"], MAVI_K, tohum=9, parlama=0.1, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(ALTIN, 1.05) if j == 0 or (j == 1 and i % 3 == 1) else None)
    # Tabard: mavi kumaş, altın kenar (iki yan ve üst), göğüste kanatlı kalkan arması
    kumas_boya(img, P["tabard"], MAVI, tohum=10, kivrim=3, kenar=None, ust_kenar=ALTIN)
    yuz_boya(img, P["tabard"], "on", lambda i, j, w, h: golge(ALTIN, 0.95) if i in (0, w - 1) else arma(i, j, w, h, 0, 1))
    # Tabard eteği: mavi, altın alt kenar, ortada dikey altın şerit
    kumas_boya(img, P["etek"], MAVI, tohum=11, kivrim=2, ust_kenar=None)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: golge(ALTIN, 0.95) if i in (0, w - 1) or (i in (2, 3) and j < h - 2 and j % 3 == 1) else None)
    # Pelerin: dış (arka) mavi, altın kenar; iç koyu mavi
    kumas_boya(img, P["pelerin"], MAVI, tohum=12, kivrim=3, ust_kenar=ALTIN)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(MAVI_K, 0.9 + 0.1 * math.sin(i * 2.1)))
    yuz_boya(img, P["pelerin"], "arka", lambda i, j, w, h: golge(ALTIN, 1.0) if i in (0, w - 1) and 0 < j < h - 2 else None)
    # Sırt sancağı: koyu tahta direk (altın sarmal), altın topuz ve kol; bayrak mavi, altın kenar, ortada arma
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["direk"], yz, lambda i, j, w, h: golge(ALTIN, 0.95) if j % 5 == 0 else golge((92, 60, 40), 1.0 - 0.15 * (j % 2)))
    for yz in ("ust", "alt"):
        boya(img, yuz(*P["direk"], yz), (92, 60, 40))
    altin(img, P["direk_uc"], 13, parlama=0.35)
    altin(img, P["direk_kol"], 14, parlama=0.2)
    kumas_boya(img, P["bayrak"], MAVI, tohum=15, kivrim=3, kenar=ALTIN, ust_kenar=ALTIN)
    for yz in ("on", "arka"):
        yuz_boya(img, P["bayrak"], yz, lambda i, j, w, h: arma(i, j, w, h, 0, 2) if 2 <= j <= 6 and i < 6 else None)
        yuz_boya(img, P["bayrak"], yz, lambda i, j, w, h: golge(ALTIN, 0.9) if i in (0, w - 1) and j > 0 else None)
        # alt kenar iki uçlu (ortası saydam çentik)
        yuz_boya(img, P["bayrak"], yz, lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and 2 <= i <= 4 else None)
    # Omuzluk: altın kubbe (koyu altın alt kenar, mavi perçin), lamlar; artı biçimli yuvarlatma katları
    altin(img, P["omuz"], 16, parlama=0.3, trim=ALTIN_K, percin=TAS)
    altin(img, P["lam1"], 17, parlama=0.18, alt_kenar=0.5)
    metal_boya(img, P["lam2"], GUMUS, tohum=18, parlama=0.16, alt_kenar=0.5, trim=ALTIN)
    altin(img, P["omuz_x"], 19, parlama=0.3, trim=ALTIN_K)
    altin(img, P["omuz_z"], 20, parlama=0.3, trim=ALTIN_K)
    # Dirseklik, bileklik, dizlik, uyluk
    metal_boya(img, P["dirsek"], GUMUS, tohum=21, parlama=0.2, percin=ALTIN)
    altin(img, P["bilek"], 22, parlama=0.2, trim=ALTIN_K)
    altin(img, P["dizlik"], 23, parlama=0.28)
    yuz_boya(img, P["dizlik"], "on", lambda i, j, w, h: golge(TAS, 1.1) if i == 1 and j == 1 else None)
    metal_boya(img, P["uyluk"], GUMUS, tohum=24, parlama=0.18, trim=ALTIN)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, P["uyluk"], yz, lambda i, j, w, h: golge(GUMUS_K, 0.7) if j == 1 else None)
    kaydet(img, "sancak_prensi")


# --- Mızrak ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dip altta, uç +Y, sap ekseni x = z = 8).
MIZRAK = [
    ("sap", 7, -12, 7, 2, 34, 2, 0, 0),
    ("dip", 6.5, -14, 6.5, 3, 2, 3, 8, 0),
    ("halka", 6.5, 3, 6.5, 3, 1, 3, 8, 5),
    ("halka2", 6.5, 14, 6.5, 3, 1, 3, 8, 5),
    ("boyun", 6.5, 21, 6.5, 3, 3, 3, 8, 9),
    ("kanat", 3, 22, 7.5, 10, 1, 1, 8, 15),
    ("kanat_sag", 2, 21, 7.5, 1, 2, 1, 30, 15),
    ("kanat_sol", 13, 21, 7.5, 1, 2, 1, 30, 15),
    ("uc1", 6, 24, 7.5, 4, 3, 1, 20, 0),
    ("uc2", 6.5, 27, 7.5, 3, 3, 1, 20, 4),
    ("uc3", 7, 30, 7.5, 2, 1, 1, 20, 8),
    ("uc4", 7.5, 31, 7.5, 1, 1, 1, 20, 10),
    ("flama", 9, 16, 7.5, 5, 4, 1, 32, 0),
    ("flama_uc", 14, 16, 7.5, 3, 4, 1, 32, 5),
]


def _m(ad):
    for k in MIZRAK:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _myer(ad):
    _, x, y, z, w, h, d, u, v = _m(ad)
    return (u, v, w, h, d)


def _myuz(ad, yz):
    return yuz(*_myer(ad), yz)


def mizrak():
    doku = yeni(64, 64)
    r = random.Random(27)
    PARLAK = (246, 248, 255)
    # Sap: fildişi beyazı, altın sarmal şerit; tutuşta (alt kısım) mavi deri sarım
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _myuz("sap", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                alt = y1 - 1 - y
                if 6 <= alt <= 15:
                    c = golge(MAVI_K if (alt + x - x0) % 3 == 0 else MAVI, 1.05)
                elif (y - y0 + 2 * (x - x0)) % 5 == 0:
                    c = golge(ALTIN, 1.0)
                else:
                    c = golge(BEYAZ, (1.0 if x == x0 else 0.9) * (1 + r.uniform(-0.03, 0.03)))
                doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, _myuz("sap", yz), golge(BEYAZ, 0.8))
    for ad in ("dip", "halka", "boyun", "kanat", "kanat_sag"):
        metal_kutu(doku, _myer(ad), ALTIN, r, isik=1.1, parlama=0.25)
    for yz in ("on", "arka"):   # boyunda mavi taş
        x0, y0, x1, y1 = _myuz("boyun", yz)
        doku.putpixel((x0 + 1, y0 + 1), golge(TAS, 1.2))
    # Uç: gümüş geniş yaprak, ortada sırt, kenarlar parlak
    for ad in ("uc1", "uc2", "uc3", "uc4"):
        metal_kutu(doku, _myer(ad), GUMUS, r, isik=1.12, parlama=0.2)
        for yz in ("on", "arka"):
            x0, y0, x1, y1 = _myuz(ad, yz)
            for y in range(y0, y1):
                doku.putpixel((x0, y), golge(PARLAK, 1.0))
                doku.putpixel((x1 - 1, y), golge(PARLAK, 1.0))
                if x1 - x0 >= 3:
                    doku.putpixel(((x0 + x1 - 1) // 2, y), golge(GUMUS_K, 0.92))
    # Flama: mavi, altın üst kenar; çatal uç (ortası saydam)
    for ad in ("flama", "flama_uc"):
        kumas_boya(doku, _myer(ad), MAVI, tohum=28, kivrim=2, kenar=None, ust_kenar=ALTIN)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _myuz("flama_uc", yz)
        dis = x0 if yz == "on" else x1 - 1               # eşya modelinde kuzey yüzün u başı +x (dış uç)
        for y in (y0 + 1, y0 + 2):                        # çatal: dış sütunun ortası saydam
            doku.putpixel((dis, y), (0, 0, 0, 0))
        x0, y0, x1, y1 = _myuz("flama", yz)
        doku.putpixel(((x0 + x1) // 2, y0 + 2), golge(ALTIN, 1.1))
    kutular = [k[1:] for k in MIZRAK]
    silah("sancak_prensi", kutular, doku, tutus=TUTUS)


# Tutuş: el sapın mavi sarımında (y ≈ 0 → translation 6). Birinci şahısta mızrak sağ altta.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 6.0, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 6.0, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.0, 1.13], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.0, 1.13], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    zirh()
    mizrak()

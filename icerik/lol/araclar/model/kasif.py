"""Kaşif: saç kabuğu ve dikenleri, saçın üstünde gözlük, ceket yakası / kenarları / kuyruğu, kemer, çanta ve altın büyü
eldiveni ek parçaları (client/model/sampiyon/KasifModeli, 128x64). Silah yok. Renkler skinle aynı aile
(araclar/skin/kasif.py): kraliyet mavisi, beyaz, kahve deri, parlak altın, gök mavisi.

Tasarım (özgün): geriye taranmış, uçları açık sarı dikenli saç; kahve deri bantlı, pirinç çerçeveli iki yuvarlak kehribar
camlı gözlük saçın üstünde; dik mavi yaka (beyaz iç astar), önde açık mavi ceketin kenarları (altın biye), arkada ortası
yarık kısa ceket kuyruğu; kahve kemer (pirinç toka) ve sağ kalçada kapaklı çanta. Eldiven: parlak altın önkol kabuğu,
koyu altın lam çizgileri, parmak plakası, dış yanda sırt ve gök mavisi parlayan taş.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
SARI = (246, 206, 80)
SARI_K = (190, 140, 40)
SARI_A = (255, 240, 170)
MAVI = (46, 84, 178)
MAVI_K = (26, 46, 110)
BEYAZ = (238, 236, 228)
DERI = (112, 72, 42)
DERI_K = (70, 44, 26)
ALTIN = (255, 204, 70)
ALTIN_K = (178, 120, 30)
PIRINC = (204, 156, 76)
KEHRIBAR = (255, 168, 60)
GOK = (110, 210, 255)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "kabuk": (0, 0, 9, 3, 9),
    "gozluk": (36, 0, 10, 1, 10),
    "cam_yatay": (76, 0, 3, 2, 1),
    "cam_dikey": (84, 0, 2, 3, 1),
    **kemer_yerleri(0, 12),                # kemer, toka (28, 12)
    "yaka": (36, 12, 9, 2, 5),
    "canta": (64, 12, 2, 3, 3),
    "ceket_on": (74, 12, 2, 11, 1),
    **pelerin_yerleri(80, 12, 9, 8),       # ceket kuyruğu
    "eldiven": (0, 21, 5, 7, 5),
    "plaka": (20, 21, 4, 2, 1),
    "sirt": (30, 21, 1, 4, 2),
    "tas": (36, 21, 1, 2, 2),
    "diken_b": (60, 21, 2, 5, 2),
    "diken_k": (100, 12, 2, 3, 2),
}
P = PARCALAR


def sac(img, yer, tohum, uc_yukari=True):
    """Sarı saç: boyuna lifler (üç sütunda bir koyu), uca doğru açılır; uç yüzü en açık."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fh = y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, fh - 1)
                oran = isik_ * ((1.18 - 0.38 * t) if uc_yukari else (1.0 - 0.12 * t))
                c = SARI_K if (x - x0 + y // 2) % 3 == 0 else SARI
                img.putpixel((x, y), golge(c, oran * (1 + r.uniform(-0.04, 0.04))))
    boya(img, yuz(u, v, w, h, d, "ust"), golge(SARI_A, 1.0))
    boya(img, yuz(u, v, w, h, d, "alt"), golge(SARI_K, 0.85))


def zirh():
    img = yeni(128, 64)
    sac(img, P["kabuk"], 1, uc_yukari=False)
    yuz_boya(img, P["kabuk"], "ust", lambda i, j, w, h: golge(SARI_A if (i + 2 * j) % 5 == 0 else SARI, 1.05 - 0.02 * abs(i - 4)))
    sac(img, P["diken_b"], 2)
    sac(img, P["diken_k"], 3)
    # Gözlük bandı: kahve deri; camlar pirinç çerçeve, kehribar cam (köşede parıltı)
    metal_boya(img, P["gozluk"], DERI, tohum=4, parlama=0.1, alt_kenar=0.7)
    for ad in ("cam_yatay", "cam_dikey"):
        metal_boya(img, P[ad], PIRINC, tohum=5, parlama=0.3)
    yuz_boya(img, P["cam_yatay"], "on", lambda i, j, w, h: golge(KEHRIBAR, 1.05) if i == 1 else golge(PIRINC, 1.0))
    yuz_boya(img, P["cam_dikey"], "on", lambda i, j, w, h: golge((255, 236, 200), 1.0) if (i, j) == (0, 0) else
             (golge(KEHRIBAR, 1.1 if j == 1 else 0.9) if j < h - 1 or i == 0 else golge(PIRINC, 1.0)))
    # Kemer: kahve deri, pirinç toka
    metal_boya(img, P["kemer"], DERI, tohum=6, parlama=0.08, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(DERI_K, 0.9) if j == 1 and i % 3 == 0 else None)
    metal_boya(img, P["toka"], PIRINC, tohum=7, parlama=0.35)
    # Yaka: dış mavi, iç (ön yüz arkası) beyaz astar görünür; üst kenar beyaz
    kumas_boya(img, P["yaka"], MAVI, tohum=8, kivrim=3, kenar=None, ust_kenar=BEYAZ)
    yuz_boya(img, P["yaka"], "ust", lambda i, j, w, h: golge(BEYAZ, 0.9) if 0 < j < h - 1 and 0 < i < w - 1 else golge(MAVI, 1.1))
    # Çanta: kahve deri, kapak koyu, pirinç düğme
    metal_boya(img, P["canta"], DERI, tohum=9, parlama=0.12)
    for yz in ("sag", "on", "sol", "arka"):
        yuz_boya(img, P["canta"], yz, lambda i, j, w, h: golge(DERI_K, 1.0) if j == 0 else None)
    yuz_boya(img, P["canta"], "sag", lambda i, j, w, h: golge(PIRINC, 1.2) if (i, j) == (1, 1) else None)
    # Ceketin ön kenarları: mavi, iç yanda altın biye
    kumas_boya(img, P["ceket_on"], MAVI, tohum=10, kivrim=2, kenar=None)
    for yz in ("on", "arka"):
        yuz_boya(img, P["ceket_on"], yz, lambda i, j, w, h: golge(ALTIN, 0.95) if (i == w - 1 if yz == "on" else i == 0) or j == h - 1 else None)
    # Ceket kuyruğu: mavi, altın biye, ortada yarık; iç yüz koyu mavi
    kumas_boya(img, P["pelerin"], MAVI, tohum=11, kivrim=3, kenar=ALTIN)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: (0, 0, 0, 0) if i == 4 and j >= 3 else golge(MAVI_K, 0.9 + 0.08 * math.sin(i * 1.7)))
    yuz_boya(img, P["pelerin"], "arka", lambda i, j, w, h: (0, 0, 0, 0) if i == 4 and j >= 3 else (golge(ALTIN, 0.95) if i in (0, w - 1) else None))
    # Eldiven: parlak altın, koyu altın lam çizgileri (iki satır), bilek ağzında gök mavisi ışık çizgisi
    metal_boya(img, P["eldiven"], ALTIN, tohum=12, parlama=0.32, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["eldiven"], yz, lambda i, j, w, h: golge(ALTIN_K, 0.9) if j in (2, 4) else
                 (golge(GOK, 1.1) if j == 0 and i % 2 == 0 else None))
    yuz_boya(img, P["eldiven"], "alt", lambda i, j, w, h: golge(ALTIN_K, 0.8) if i in (0, w - 1) or j in (0, h - 1) else golge(GOK, 0.9))
    metal_boya(img, P["plaka"], ALTIN, tohum=13, parlama=0.4)
    yuz_boya(img, P["plaka"], "on", lambda i, j, w, h: golge(ALTIN_K, 0.85) if i in (1, 2) and j == 1 else None)
    metal_boya(img, P["sirt"], ALTIN, tohum=14, parlama=0.4)
    metal_boya(img, P["tas"], GOK, tohum=15, parlama=0.45)
    for yz in ("sag", "sol"):
        yuz_boya(img, P["tas"], yz, lambda i, j, w, h: golge((235, 250, 255), 1.0) if (i, j) == (0, 0) else golge(GOK, 1.15))
    kaydet(img, "kasif")


def uret():
    zirh()

"""Gölge Ustası: gölge savaşçısının ek parçaları (client/model/sampiyon/GolgeUstasiModeli, 128x64). Elde silah yok: bıçaklar
önkolda (ek parça). Renkler skinle aynı aile (araclar/skin/golge_ustasi.py): kara, koyu metal, kan kızılı, mor gölge.

Tasarım (özgün): önü açık kara kapüşon (kenarı kızıl dikişli, sırtta mor kıvrım gölgesi, tepede geriye sivrilen uç); yüzü
örten koyu metal siper: kızıl parlayan yatay göz yarığı, alından çeneye sırt, yanlarda kulağın üstünden geriye açılan iki
kanatçık; kara göğüs plakası ve kızıl V; kızıl kemer, kara metal toka; yırtık kenarlı kısa kara pelerin (iç yüz mor);
kat kat sivri koyu metal omuz plakaları (kızıl kenar); önkolu saran kara metal kılıf ve dış yanda kolun boyunca çelik
bıçak, yumruğun ötesinde öne kıvrılan uç (ağız tarafı parlak, sırtı koyu).
"""
import math
import random

from _doku import *

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
KARA = (30, 26, 38)
KARA_A = (54, 46, 66)
METAL = (92, 92, 108)
METAL_K = (52, 52, 64)
KIZIL = (232, 40, 58)
KIZIL_K = (140, 20, 34)
MOR = (96, 48, 160)
CELIK = (206, 210, 224)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "kapuson": (0, 0, 9, 9, 9),
    "siper": (36, 0, 8, 6, 1),
    "sirt": (54, 0, 1, 7, 1),
    "kapuson_uc": (58, 0, 3, 3, 3),
    "kanatcik": (70, 0, 1, 2, 5),
    "kanatcik_sol": (84, 0, 1, 2, 5),
    "gogus": (0, 20, 9, 7, 1),
    **kemer_yerleri(0, 28),                # kemer, toka (28, 28)
    **pelerin_yerleri(40, 20, 8, 12),
    "kilif": (60, 20, 5, 5, 5),
    **omuzluk_yerleri(80, 20),             # omuz, lam1 (80, 31), lam2 (80, 39), kanat (108, 20)
    "bicak": (60, 32, 1, 9, 2),
    "bicak_uc": (68, 32, 1, 5, 1),
}
P = PARCALAR


def zirh():
    img = yeni(128, 64)
    # Kapüşon: kara kumaş, aşağı akan kıvrımlar, mor gölge; ön yüz yalnız 1 piksellik kızıl dikişli kenar (önü açık)
    kumas_boya(img, P["kapuson"], KARA, tohum=1, kivrim=3, kenar=None)
    for yz in ("sag", "sol", "arka"):
        yuz_boya(img, P["kapuson"], yz, lambda i, j, w, h: golge(MOR, 0.55 + 0.1 * (j / h)) if (i + j // 3) % 5 == 0 else None)
    yuz_boya(img, P["kapuson"], "on", lambda i, j, w, h: (golge(KIZIL_K, 1.0) if (i + j) % 2 else golge(KARA_A, 1.0))
             if i in (0, w - 1) or j == 0 else (0, 0, 0, 0))
    yuz_boya(img, P["kapuson"], "ust", lambda i, j, w, h: golge(KARA_A, 0.95 if (i + j) % 3 else 0.8))
    yuz_boya(img, P["kapuson"], "alt", lambda i, j, w, h: golge(KARA, 0.6))
    kumas_boya(img, P["kapuson_uc"], KARA, tohum=2, kivrim=2, kenar=None)
    # Yüz siperi: koyu metal, yatay kızıl göz yarığı (2. satır, kenarlara doğru incelir), altta ağız ızgarası
    metal_boya(img, P["siper"], METAL, tohum=3, parlama=0.2)

    def yarik(i, j, w, h):
        if j == 2 and 0 < i < w - 1:
            return golge(KIZIL, 1.3 if i in (1, 2, w - 3, w - 2) else 0.9)
        if j == 3 and i in (1, 2, w - 3, w - 2):
            return golge(KIZIL_K, 1.0)
        if j == h - 2 and i % 2 == 1:
            return golge(METAL_K, 0.8)
        return None
    yuz_boya(img, P["siper"], "on", yarik)
    metal_boya(img, P["sirt"], METAL, tohum=4, parlama=0.3)
    yuz_boya(img, P["sirt"], "on", lambda i, j, w, h: golge(KIZIL_K, 1.0) if j == 3 else None)
    for ad in ("kanatcik", "kanatcik_sol"):
        metal_boya(img, P[ad], METAL, tohum=5, parlama=0.25, trim=KIZIL)
    # Göğüs plakası: kara metal, kızıl V
    metal_boya(img, P["gogus"], METAL_K, tohum=6, parlama=0.18)
    yuz_boya(img, P["gogus"], "on", lambda i, j, w, h: golge(KIZIL, 1.1 - 0.06 * j) if abs(abs(i - 4) - (4 - j)) < 0.6 and j < 5 else None)
    # Kemer: kızıl kumaş, koyu kenar; toka kara metal
    kumas_boya(img, P["kemer"], KIZIL, tohum=7, kivrim=2, kenar=None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(KIZIL_K, 0.9) if j == h - 1 else None)
    metal_boya(img, P["toka"], METAL, tohum=8, parlama=0.25)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(KIZIL, 1.2) if i == 1 and j == 1 else None)
    # Pelerin: kara, iç yüz mor, alt kenar yırtık
    kumas_boya(img, P["pelerin"], KARA, tohum=9, kivrim=3, kenar=None, ust_kenar=KARA_A)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(MOR, 0.45 + 0.08 * math.sin(i * 2.1)))

    def yirtik(i, j, w, h):
        if j == h - 1 and i % 3 != 0:
            return (0, 0, 0, 0)
        if j == h - 2 and i % 4 == 2:
            return (0, 0, 0, 0)
        return None
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["pelerin"], yz, yirtik)
    # Omuz plakaları: koyu metal, kızıl alt kenar, kanat kızıl kenarlı
    metal_boya(img, P["omuz"], METAL_K, tohum=10, parlama=0.22, trim=KIZIL, percin=KIZIL)
    metal_boya(img, P["lam1"], METAL_K, tohum=11, parlama=0.16, alt_kenar=0.5)
    metal_boya(img, P["lam2"], KARA_A, tohum=12, parlama=0.14, alt_kenar=0.5, trim=KIZIL_K)
    metal_boya(img, P["kanat"], METAL, tohum=13, parlama=0.22, trim=KIZIL)
    # Önkol kılıfı: kara metal, kızıl çizgi
    metal_boya(img, P["kilif"], METAL_K, tohum=14, parlama=0.18, trim=KIZIL_K)
    # Bıçaklar: dış yan (sag/sol yüzleri geniş) parlak ağız, sırt koyu; uç parlak
    for ad in ("bicak", "bicak_uc"):
        for yz, isik_ in YAN_ISIK.items():
            yuz_boya(img, P[ad], yz, lambda i, j, w, h, isik_=isik_: golge(CELIK if (i == 0 or w == 1) else METAL,
                                                                          isik_ * (1.15 - 0.1 * j / max(1, h))))
        for yz in ("ust", "alt"):
            boya(img, yuz(*P[ad], yz), golge(CELIK, 0.8))
    kaydet(img, "golge_ustasi")


def uret():
    zirh()

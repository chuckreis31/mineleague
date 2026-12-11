"""Ekko / Zaman Bükücü: genç zaman mucidinin ek parçaları (client/model/sampiyon/ZamanBukucuModeli, 128x64) ve elde dişli sopa
(silah("zaman_bukucu")). Renkler skinle aynı aile (araclar/skin/zaman_bukucu.py): gece laciverdi, camgöbeği, mor, altın.

Tasarım (özgün): başta beyaz dikey saç tepesi (taban + yüksek sırt); göğüste çapraz kayışlı lacivert koruma, ortada camgöbeği
çekirdek; deri kemer, altın toka; boyunda geriye savrulan kısa mor atkı; sırtta perçinli pirinç kutu içinde dönen camgöbeği zaman
çekirdeği; dirsek ve bilekte camgöbeği şeritli bilezik, dizde lacivert dizlik. Sopa: koyu sap, deri sarım, ucunda pirinç başlık,
başlığı çaprazlayan iki dişli levha ve camgöbeği çekirdek.
"""
import math
import random

from _doku import *

LACI = (30, 36, 72)
LACI_K = (16, 20, 44)
CAM = (64, 240, 224)
CAM_A = (200, 255, 248)
MOR = (122, 76, 224)
MOR_K = (58, 28, 128)
ALTIN = (255, 200, 74)
PIRINC = (200, 150, 70)
PIRINC_K = (120, 84, 36)
DERI = (84, 54, 32)
SAC = (238, 238, 244)
SAC_K = (176, 180, 196)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "sac": (0, 0, 2, 7, 9),                # saç sırtı (yüksek)
    "sac_taban": (24, 0, 4, 3, 8),         # saç tabanı
    "kutu": (64, 0, 6, 7, 3),              # sırttaki çekirdek kutusu
    "cekirdek": (84, 0, 4, 4, 1),          # kutunun arkasındaki zaman çekirdeği
    **gogus_yerleri(0, 16),                # gogus, amblem (20, 16)
    **kemer_yerleri(28, 16),               # kemer, toka (56, 16)
    **pelerin_yerleri(0, 24, 8, 7),        # kısa atkı
    **kol_zirhi_yerleri(0, 40),            # dirsek, bilek (20, 40)
    **bacak_zirhi_yerleri(40, 40),         # dizlik, uyluk (40, 46)
}
P = PARCALAR


def zirh():
    img = yeni(128, 64)
    # Saç: beyaz, boyuna gri çizgiler (tutamlar), üstte daha açık
    for ad in ("sac", "sac_taban"):
        metal_boya(img, P[ad], SAC, tohum=1, parlama=0.1, alt_kenar=0.85)
        for yz in ("on", "arka", "sag", "sol", "ust"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge(SAC_K, 0.97) if (i + 3 * j) % 7 == 0 else None)
    # Sırt kutusu: pirinç, perçinli; arka yüzde camgöbeği pencere
    metal_boya(img, P["kutu"], PIRINC, tohum=2, parlama=0.22, percin=ALTIN, trim=PIRINC_K)
    yuz_boya(img, P["kutu"], "arka", lambda i, j, w, h: golge(CAM, 0.8 + 0.1 * j) if 0 < i < w - 1 and 1 < j < h - 1 else None)

    def cekirdek(i, j, w, h):
        m = 1 - min(1, math.hypot(i - (w - 1) / 2, j - (h - 1) / 2) / 2.2)
        return golge(CAM_A if m > 0.5 else CAM, 0.8 + 0.4 * m)
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        yuz_boya(img, P["cekirdek"], yz, cekirdek)
    # Göğüs koruması: lacivert, çapraz kayış, ortada çekirdek
    metal_boya(img, P["gogus"], LACI, tohum=3, parlama=0.12)

    def kayis(i, j, w, h):
        if abs(i - j * (w - 1) / max(1, h - 1)) < 1.0:
            return golge(DERI, 1.0)
        return None
    yuz_boya(img, P["gogus"], "on", kayis)
    metal_boya(img, P["amblem"], ALTIN, tohum=4, parlama=0.25)
    yuz_boya(img, P["amblem"], "on", lambda i, j, w, h: golge(CAM, 1.2) if i == 1 and j in (1, 2) else None)
    metal_boya(img, P["kemer"], DERI, tohum=5, parlama=0.08, alt_kenar=0.6)
    metal_boya(img, P["toka"], ALTIN, tohum=6, parlama=0.25)
    # Atkı: mor, uçta camgöbeği şerit
    kumas_boya(img, P["pelerin"], MOR, tohum=7, kivrim=2, ust_kenar=MOR_K)
    yuz_boya(img, P["pelerin"], "arka", lambda i, j, w, h: golge(CAM, 0.9) if j == h - 2 else None)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(MOR_K, 0.9 + 0.1 * math.sin(i * 2.1)))
    # Bilezikler ve dizlik
    metal_boya(img, P["dirsek"], LACI, tohum=8, parlama=0.14, trim=CAM)
    metal_boya(img, P["bilek"], PIRINC, tohum=9, parlama=0.2, trim=CAM)
    metal_boya(img, P["dizlik"], LACI, tohum=10, parlama=0.16)
    yuz_boya(img, P["dizlik"], "on", lambda i, j, w, h: golge(CAM, 1.1) if i == 1 and j == 1 else None)
    metal_boya(img, P["uyluk"], LACI_K, tohum=11, parlama=0.1, trim=CAM)
    kaydet(img, "zaman_bukucu")


# --- Sopa: (ad, x, y, z, w, h, d, u, v); eşya uzayı, y yukarı, dik modellenir (tutuş altta, uç +Y, eksen x = z = 8) -------
SOPA = [
    ("sap", 7, -4, 7, 2, 20, 2, 0, 0),
    ("sarim", 6.5, -2, 6.5, 3, 5, 3, 8, 0),
    ("topuz", 6.5, -6, 6.5, 3, 2, 3, 20, 0),
    ("bas", 6, 15, 6, 4, 5, 4, 0, 24),
    ("disli1", 5, 15.5, 7.5, 6, 4, 1, 24, 24),
    ("disli2", 7.5, 15.5, 5, 1, 4, 6, 24, 32),
    ("cekirdek", 6.5, 16.5, 5.5, 3, 2, 5, 0, 44),
]


def _yer(ad):
    for k in SOPA:
        if k[0] == ad:
            _, x, y, z, w, h, d, u, v = k
            return (u, v, w, h, d)
    raise KeyError(ad)


def sopa():
    doku = yeni(64, 64)
    r = random.Random(2301)
    # Sap: koyu lacivert boyalı metal, boyuna ince camgöbeği çizgi
    metal_kutu(doku, _yer("sap"), LACI, r, isik=1.0, parlama=0.15)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_yer("sap"), yz)
        for y in range(y0, y1, 3):
            doku.putpixel((x0, y), golge(CAM, 0.8))
    # Sarım: deri, çapraz altın tel
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_yer("sarim"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                tel = (x - x0 + y - y0) % 3 == 0
                doku.putpixel((x, y), golge(ALTIN, 1.0) if tel else golge(DERI, 1.1 - 0.2 * ((x - x0) % 2)))
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_yer("sarim"), yz), DERI)
    metal_kutu(doku, _yer("topuz"), PIRINC, r, isik=1.1, parlama=0.25)
    # Baş: pirinç, kenarda koyu bant
    metal_kutu(doku, _yer("bas"), PIRINC, r, isik=1.05, parlama=0.25)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_yer("bas"), yz)
        for x in range(x0, x1):
            doku.putpixel((x, y0), golge(ALTIN, 1.2))
            doku.putpixel((x, y1 - 1), golge(PIRINC_K, 0.8))
    # Dişli levhalar: altın, kenarda diş girintileri (koyu), ortada delik
    for ad in ("disli1", "disli2"):
        metal_kutu(doku, _yer(ad), ALTIN, r, isik=1.05, parlama=0.2)
        for yz in ("on", "arka", "sag", "sol"):
            x0, y0, x1, y1 = yuz(*_yer(ad), yz)
            for x in range(x0, x1):
                if (x - x0) % 2 == 1:
                    doku.putpixel((x, y0), golge(PIRINC_K, 0.7))
                    doku.putpixel((x, y1 - 1), golge(PIRINC_K, 0.7))
    # Çekirdek: camgöbeği, ortası açık
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        x0, y0, x1, y1 = yuz(*_yer("cekirdek"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                fx = (x - x0 + 0.5) / max(1, x1 - x0) - 0.5
                fy = (y - y0 + 0.5) / max(1, y1 - y0) - 0.5
                m = 1 - min(1, math.hypot(fx, fy) * 1.6)
                doku.putpixel((x, y), golge(CAM_A if m > 0.5 else CAM, 0.85 + 0.35 * m))
    silah("zaman_bukucu", [k[1:] for k in SOPA], doku)


def uret():
    zirh()
    sopa()

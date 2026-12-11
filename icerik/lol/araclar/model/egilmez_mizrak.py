"""Eğilmez Mızrak: mızrakçı savaşçının zırh ek parçaları (client/model/sampiyon/EgilmezMizrakModeli, 128x64) ve elde
yaprak uçlu mızrak (silah("egilmez_mizrak")). Renkler skinle aynı aile (araclar/skin/egilmez_mizrak.py): tunç, kızıl, deri.

Tasarım (özgün): yüzü saran kapalı tunç miğfer (iki yanaklık, burun siperi, gözler için T yarık), tepede önden arkaya kızıl
at kılı sorguç sırtı ve arkaya akan sorguç; ortasında kızıl yıldız kakmalı tunç göğüs plakası, deri kemer, kızıl peştamal,
kızıl pelerin; iki lamlı tunç omuzluk, dirseklik, bileklik, uyluk plakası, dizlik. Öbür kolda yuvarlak tunç kalkan (dış yüzde
kızıl çember içinde dört kollu yıldız, perçinli kenar). Mızrak: koyu ceviz sap, tunç halkalar, kızıl püskül, tunç yaprak uç.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
TUNC = (196, 138, 62)
TUNC_A = (236, 190, 104)
TUNC_K = (128, 82, 36)
KIZIL = (168, 30, 24)
KIZIL_A = (214, 62, 44)
KIZIL_K = (100, 16, 12)
DERI = (92, 58, 34)
CEVIZ = (78, 50, 30)
KARANLIK = (24, 16, 12)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    **migfer_yerleri(0, 0),                # bant, kubbe (0, 12), tepe (40, 0)
    **tuy_yerleri(60, 0),                  # arkaya akan sorguç (tuy, tuy_uc (60, 10))
    "sorguc": (72, 0, 2, 3, 10),           # önden arkaya sorguç sırtı
    "yanak": (96, 0, 2, 7, 5),             # iki yanaklık (ayna)
    "burun": (110, 0, 1, 4, 1),
    **bacak_zirhi_yerleri(108, 37),        # dizlik, uyluk (108, 43)
    **gogus_yerleri(0, 23),                # gogus, amblem (20, 23)
    **kemer_yerleri(28, 23),               # kemer, toka (56, 23)
    **kol_zirhi_yerleri(64, 23),           # dirsek, bilek (84, 23)
    **pelerin_yerleri(0, 31, 10, 16),
    **pestamal_yerleri(22, 31, 6, 8),
    "omuz": (36, 31, 7, 4, 7),             # InsanParcalari.omuzluk(lam = 2, kanatsız)
    "lam1": (36, 42, 6, 2, 6),
    "lam2": (36, 50, 5, 2, 5),
    "kalkan1": (64, 31, 1, 11, 9),
    "kalkan2": (84, 31, 1, 9, 11),
    "gobek": (108, 31, 1, 3, 3),
}
P = PARCALAR


def zirh():
    img = yeni(128, 64)
    # Miğfer: tunç bant (perçinli), tunç kubbe, tepe; önde T yarık (göz yarığı bandın alt satırı)
    metal_boya(img, P["bant"], TUNC, tohum=1, parlama=0.26, percin=TUNC_A)

    def goz_yarigi(i, j, w, h):    # ön yüzde: alt satır boyunca göz yarığı, ortası (burun) dolu
        if j == h - 1 and i not in (w // 2 - 1, w // 2):
            return KARANLIK + (255,)
        return None
    yuz_boya(img, P["bant"], "on", goz_yarigi)
    metal_boya(img, P["kubbe"], TUNC, tohum=2, parlama=0.32)
    for yz in ("on", "arka", "sag", "sol"):   # kubbede yatay oyma çizgi
        yuz_boya(img, P["kubbe"], yz, lambda i, j, w, h: golge(TUNC_K, 0.8) if j == 1 and i % 2 == 0 else None)
    metal_boya(img, P["tepe"], TUNC_A, tohum=3, parlama=0.3)
    # Yanaklıklar ve burun siperi: tunç, ön kenarı parlak, iç yüzü koyu
    metal_boya(img, P["yanak"], TUNC, tohum=4, parlama=0.22, alt_kenar=0.7)
    for yz in ("sag", "sol"):
        yuz_boya(img, P["yanak"], yz, lambda i, j, w, h: golge(TUNC_A, 1.05) if i in (0, w - 1) else None)
    metal_boya(img, P["burun"], TUNC_A, tohum=5, parlama=0.3)
    # Sorguç sırtı ve akan sorguç: kızıl at kılı
    sac_boya(img, P["sorguc"], KIZIL_A, KIZIL_K, tohum=6)
    sac_boya(img, P["tuy"], KIZIL_A, KIZIL_K, tohum=7)
    sac_boya(img, P["tuy_uc"], KIZIL, KIZIL_K, tohum=8)
    # Göğüs plakası: tunç, kas kabartması (gölge), ortada kızıl dört kollu yıldız
    metal_boya(img, P["gogus"], TUNC, tohum=9, parlama=0.24, trim=TUNC_K)

    def gogus_on(i, j, w, h):
        cx, cy = (w - 1) / 2, 2.5
        dx, dy = abs(i - cx), abs(j - cy)
        if (dx < 0.6 and dy <= 2.2) or (dy < 0.6 and dx <= 2.2) or (dx + dy <= 1.2):
            return golge(KIZIL_A, 1.05 - 0.08 * (dx + dy))
        if j == 5 and i in (2, w - 3):
            return golge(TUNC_K, 0.8)                  # kas çizgisi
        if i == int(cx) and j >= 5:
            return golge(TUNC_K, 0.85)
        return None
    yuz_boya(img, P["gogus"], "on", gogus_on)
    metal_boya(img, P["amblem"], TUNC_A, tohum=10, parlama=0.3)
    yuz_boya(img, P["amblem"], "on", lambda i, j, w, h: golge(KIZIL, 1.0) if i == 1 and j in (1, 2) else None)
    # Kemer: koyu deri, tunç perçin; toka tunç
    metal_boya(img, P["kemer"], DERI, tohum=11, parlama=0.06, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(TUNC_A, 1.0) if j == 0 and i % 3 == 1 else None)
    metal_boya(img, P["toka"], TUNC_A, tohum=12, parlama=0.3)
    # Peştamal: deri şeritler (pteruges), aralarında koyu yarık, uçları tunç
    kumas_boya(img, P["etek"], KIZIL, tohum=13, kivrim=2, ust_kenar=TUNC)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: golge(KIZIL_K, 0.7) if i % 2 == 1 and j > 0 else (golge(TUNC, 1.0) if j == h - 1 else None))
    # Pelerin: dış (arka) kızıl, iç koyu kızıl; kenarda tunç şerit
    kumas_boya(img, P["pelerin"], KIZIL, tohum=14, kivrim=3, ust_kenar=TUNC)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(KIZIL_K, 0.9 + 0.1 * math.sin(i * 2.1)))
    yuz_boya(img, P["pelerin"], "arka", lambda i, j, w, h: golge(TUNC, 0.95) if j == h - 1 else None)
    # Omuzluk: tunç kubbe (perçin), iki lam
    metal_boya(img, P["omuz"], TUNC, tohum=15, parlama=0.26, trim=TUNC_K, percin=TUNC_A)
    metal_boya(img, P["lam1"], TUNC_K, tohum=16, parlama=0.16, alt_kenar=0.5, trim=TUNC)
    metal_boya(img, P["lam2"], TUNC, tohum=17, parlama=0.14, alt_kenar=0.5)
    # Dirseklik, bileklik, dizlik, uyluk plakası
    metal_boya(img, P["dirsek"], TUNC_K, tohum=18, parlama=0.2, percin=TUNC_A)
    metal_boya(img, P["bilek"], TUNC, tohum=19, parlama=0.2, trim=TUNC_K)
    metal_boya(img, P["dizlik"], TUNC, tohum=20, parlama=0.26)
    yuz_boya(img, P["dizlik"], "on", lambda i, j, w, h: golge(TUNC_A, 1.15) if i == 1 and j == 1 else None)
    metal_boya(img, P["uyluk"], TUNC, tohum=21, parlama=0.18, trim=TUNC_K)
    # Kalkan: iki kat tunç; dış yüz ("sag") kızıl çember içinde dört kollu tunç yıldız, perçinli kenar; iç yüz ("sol") deri kayış
    for ad, (cw, ch) in (("kalkan1", (9, 11)), ("kalkan2", (11, 9))):
        metal_boya(img, P[ad], TUNC, tohum=22, parlama=0.24, alt_kenar=0.7)
        cx, cy = (cw - 1) / 2, (ch - 1) / 2

        def dis(i, j, w, h, cx=cx, cy=cy):
            r = math.hypot(i - cx, j - cy)
            dx, dy = abs(i - cx), abs(j - cy)
            if r >= 4.3:
                return golge(TUNC_K, 0.95) if (i + j) % 3 else golge(TUNC_A, 1.2)   # kenar + perçin
            if 2.9 <= r < 4.1:
                return golge(KIZIL, 1.0 - 0.04 * r)                                  # kızıl çember
            if (dx < 0.6 and dy < 2.9) or (dy < 0.6 and dx < 2.9) or dx + dy < 1.6:
                return golge(TUNC_A, 1.1)                                            # yıldız
            return golge(KIZIL_K, 0.9)
        yuz_boya(img, P[ad], "sag", dis)
        yuz_boya(img, P[ad], "sol", lambda i, j, w, h: golge(DERI, 0.8) if abs(j - (h - 1) / 2) < 1 else golge(TUNC_K, 0.75))
        for yz in ("on", "arka", "ust", "alt"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge(TUNC_K, 1.0))
    metal_boya(img, P["gobek"], TUNC_A, tohum=23, parlama=0.35)
    kaydet(img, "egilmez_mizrak")


# --- Mızrak ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dip altta, uç +Y, sap ekseni x = z = 8).
MIZRAK = [
    ("sap", 7, -12, 7, 2, 36, 2, 0, 0),
    ("dip", 6.5, -14, 6.5, 3, 2, 3, 8, 0),
    ("halka", 6.5, 4, 6.5, 3, 1, 3, 8, 5),
    ("puskul", 6, 17, 6, 4, 3, 4, 8, 9),
    ("boyun", 6.5, 20, 6.5, 3, 3, 3, 8, 17),
    ("uc1", 6, 23, 7.5, 4, 3, 1, 24, 0),
    ("uc2", 6.5, 26, 7.5, 3, 3, 1, 24, 5),
    ("uc3", 7, 29, 7.5, 2, 2, 1, 24, 10),
    ("uc4", 7.5, 31, 7.5, 1, 1, 1, 24, 14),
    ("sirt", 7.5, 23, 7, 1, 7, 2, 34, 0),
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
    r = random.Random(53)
    PARLAK = (250, 226, 170)
    # Sap: koyu ceviz; tutuşta deri sarım
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _myuz("sap", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                alt = y1 - 1 - y
                if 6 <= alt <= 16:
                    c = golge(DERI, 1.0 if (alt + x - x0) % 2 else 0.75)
                else:
                    c = golge(CEVIZ, (1.15 if x == x0 else 0.95) * (1 + r.uniform(-0.05, 0.05)))
                doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, _myuz("sap", yz), golge(CEVIZ, 0.8))
    for ad in ("dip", "halka", "boyun"):
        metal_kutu(doku, _myer(ad), TUNC, r, isik=1.1, parlama=0.25)
    # Püskül: kızıl at kılı
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _myuz("puskul", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                lif = (x - x0) % 2
                doku.putpixel((x, y), golge(KIZIL_A if lif else KIZIL, 1.05 - 0.2 * (y - y0) / max(1, y1 - y0 - 1)))
    boya(doku, _myuz("puskul", "ust"), golge(KIZIL, 1.0))
    boya(doku, _myuz("puskul", "alt"), golge(KIZIL_K, 1.0))
    # Uç: tunç yaprak, kenarlar bilenmiş (parlak), ortada sırt
    for ad in ("uc1", "uc2", "uc3", "uc4"):
        metal_kutu(doku, _myer(ad), TUNC, r, isik=1.12, parlama=0.22)
        for yz in ("on", "arka"):
            x0, y0, x1, y1 = _myuz(ad, yz)
            for y in range(y0, y1):
                doku.putpixel((x0, y), golge(PARLAK, 1.0))
                doku.putpixel((x1 - 1, y), golge(PARLAK, 1.0))
    metal_kutu(doku, _myer("sirt"), TUNC_K, r, isik=1.0, parlama=0.15)
    kutular = [k[1:] for k in MIZRAK]
    silah("egilmez_mizrak", kutular, doku, tutus=TUTUS)


# Tutuş: el sapın sarımında (y ≈ 1 → translation 6,5). Birinci şahısta mızrak sağ altta, uç sol üste yatık.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 6.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 6.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.0, 1.13], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.0, 1.13], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    zirh()
    mizrak()

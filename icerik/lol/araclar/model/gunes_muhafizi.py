"""Güneş Muhafızı: güneş taçlı kalkan savaşçısının ek parçaları (client/model/sampiyon/GunesMuhafiziModeli, 128x64) ve elde
güneş kılıcı (silah("gunes_muhafizi")). Renkler skinle aynı aile (araclar/skin/gunes_muhafizi.py): altın, turuncu, kızıl saç.

Tasarım (özgün): altın taç halkası (önde üç küçük kakma), alnın üstünde ışık saçan güneş diski (ortası beyaz-sarı, kenarı
turuncu) ve ondan yelpaze gibi açılan beş sivri ışın; arkada sırta inen dalgalı kızıl saç (açık tutam çizgileri), yüzün iki
yanında perçem; ortasında sekiz ışınlı güneş kakmalı altın göğüs plakası, turuncu deri kemer + güneş toka, turuncu peştamal
(altın kenar), kalçada altın lam etek; iri yuvarlak altın omuzluk (turuncu kenar), dirseklik, bileklik, dizlik. Kalkan:
yuvarlak altın, dış yüzünde iç içe halkalı güneş arması, kenarda turuncu çember ve perçinler. Kılıç: geniş, kısa, altın
sırtlı; ağzı beyaz-sıcak parlak, siper güneş diski, kabza turuncu deri sargı, topuz altın.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
ALTIN = (236, 180, 52)
ALTIN_K = (168, 118, 26)
ALTIN_A = (255, 226, 120)
BEYAZ_SICAK = (255, 246, 206)
TURUNCU = (206, 104, 30)
TURUNCU_K = (128, 58, 16)
SAC = (176, 62, 30)
SAC_K = (110, 32, 16)
SAC_A = (214, 98, 52)
DERI = (130, 70, 30)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "tac": (0, 0, 9, 2, 9),
    "disk_x": (36, 0, 5, 3, 1),
    "disk_y": (48, 0, 3, 5, 1),
    "isin": (56, 0, 1, 3, 1),
    "percem": (60, 0, 1, 8, 5),
    "sac_kutle": (72, 0, 9, 9, 2),
    "sac_uc": (94, 0, 6, 7, 2),
    **gogus_yerleri(0, 14),                # gogus, amblem (20, 14)
    **kemer_yerleri(28, 14),               # kemer, toka (56, 14)
    **pestamal_yerleri(64, 14, 6, 8),
    "lam_etek": (78, 14, 9, 3, 5),
    **omuzluk_yerleri(0, 24, yuvarlak=True),   # omuz, lam1, lam2, omuz_x, omuz_z
    **kol_zirhi_yerleri(56, 24),           # dirsek, bilek (76, 24)
    **bacak_zirhi_yerleri(108, 24),        # dizlik, uyluk (108, 30)
    "kalkan1": (56, 32, 1, 11, 9),
    "kalkan2": (76, 32, 1, 9, 11),
    "gobek": (100, 40, 1, 3, 3),
}
P = PARCALAR
YANLAR = ("on", "arka", "sag", "sol")


def gunes_deseni(cx, cy, r_ic, r_dis, isin_sayisi=8):
    """(i, j) → renk | None: merkezde parlak disk, çevresinde sivri ışınlar (yüz boyamak için)."""
    def fn(i, j, w, h):
        dx, dy = i - cx, j - cy
        r = math.hypot(dx, dy)
        if r <= r_ic:
            return golge(BEYAZ_SICAK if r < r_ic * 0.55 else ALTIN_A, 1.0)
        a = math.atan2(dy, dx) * isin_sayisi / (2 * math.pi)
        if r <= r_dis and abs(a - round(a)) < 0.18 * (1 - (r - r_ic) / max(0.1, r_dis - r_ic)) + 0.06:
            return golge(TURUNCU, 1.1)
        return None
    return fn


def sac_tutam(img, yer, tohum=0):
    """Dalgalı kızıl saç: aşağı akan, satırla hafifçe kayan açık / koyu tutamlar; uçta açık."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                i, j = x - x0, y - y0
                dalga = math.sin(j * 0.9 + i * 0.4)
                lif = (i + int(1.5 * dalga)) % 3
                renk = SAC_A if lif == 0 else SAC_K if lif == 2 else SAC
                img.putpixel((x, y), golge(renk, isik_ * (1.06 - 0.12 * j / max(1, y1 - y0 - 1)) * (1 + r.uniform(-0.04, 0.04))))
    for yz in ("ust", "alt"):
        boya(img, yuz(u, v, w, h, d, yz), golge(SAC, 0.95 if yz == "ust" else 0.7))


def zirh():
    img = yeni(128, 64)
    # Taç halkası: altın, önde üç kakma (turuncu taş, ortadaki büyük)
    metal_boya(img, P["tac"], ALTIN, tohum=1, parlama=0.28, alt_kenar=0.6)
    yuz_boya(img, P["tac"], "on", lambda i, j, w, h: golge(TURUNCU, 1.05) if (i in (2, 6) and j == 1) or (i == 4) else None)
    # Güneş diski: ortası beyaz-sıcak, kenarı altın-turuncu; ışınlar altın, ucu açık
    for ad in ("disk_x", "disk_y"):
        metal_boya(img, P[ad], ALTIN, tohum=2, parlama=0.3, alt_kenar=0.7)
    yuz_boya(img, P["disk_x"], "on", lambda i, j, w, h: golge(BEYAZ_SICAK, 1.0) if 1 <= i <= 3 and j == 1 else golge(ALTIN_A, 1.0) if 1 <= i <= 3 else golge(TURUNCU, 1.0))
    yuz_boya(img, P["disk_y"], "on", lambda i, j, w, h: golge(BEYAZ_SICAK, 1.0) if i == 1 and 1 <= j <= 3 else golge(ALTIN_A, 1.0) if 1 <= j <= 3 else golge(TURUNCU, 1.0))
    yuz_boya(img, P["disk_x"], "arka", lambda i, j, w, h: golge(ALTIN_K, 0.9))
    yuz_boya(img, P["disk_y"], "arka", lambda i, j, w, h: golge(ALTIN_K, 0.9))
    metal_boya(img, P["isin"], ALTIN, tohum=3, parlama=0.2)
    for yz in YANLAR:
        yuz_boya(img, P["isin"], yz, lambda i, j, w, h: golge(ALTIN_A, 1.1) if j == 0 else None)
    # Saç: arka kütle, sarkan uç, perçemler
    sac_tutam(img, P["sac_kutle"], 4)
    sac_tutam(img, P["sac_uc"], 5)
    for yz in YANLAR:   # ucun alt kenarı dalgalı (saydam diş)
        yuz_boya(img, P["sac_uc"], yz, lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 3 == 1 else None)
    sac_tutam(img, P["percem"], 6)
    # Göğüs plakası: altın, ortada güneş kakması; amblem turuncu taş
    metal_boya(img, P["gogus"], ALTIN, tohum=7, parlama=0.24, trim=TURUNCU)
    yuz_boya(img, P["gogus"], "on", gunes_deseni(4, 2.6, 1.3, 3.3))
    metal_boya(img, P["amblem"], ALTIN_A, tohum=8, parlama=0.3)
    yuz_boya(img, P["amblem"], "on", lambda i, j, w, h: golge(BEYAZ_SICAK, 1.0) if i == 1 and j in (1, 2) else None)
    # Kemer: turuncu deri, altın perçin; toka güneş
    metal_boya(img, P["kemer"], DERI, tohum=9, parlama=0.08, alt_kenar=0.6)
    for yz in YANLAR:
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(ALTIN, 1.05) if j == 0 and i % 3 == 1 else None)
    metal_boya(img, P["toka"], ALTIN, tohum=10, parlama=0.3)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(BEYAZ_SICAK, 1.0) if (i, j) == (1, 1) else None)
    # Peştamal: turuncu, altın kenar, ortada küçük güneş
    kumas_boya(img, P["etek"], TURUNCU, tohum=11, kivrim=3, kenar=ALTIN, ust_kenar=ALTIN)
    yuz_boya(img, P["etek"], "on", gunes_deseni(2.5, 3, 0.8, 2.0, 6))
    # Lam etek: altın, iki sıra lam çizgisi
    metal_boya(img, P["lam_etek"], ALTIN, tohum=12, parlama=0.18, alt_kenar=0.55)
    for yz in YANLAR:
        yuz_boya(img, P["lam_etek"], yz, lambda i, j, w, h: golge(ALTIN_K, 0.85) if j == 1 else None)
    # Omuzluk: iri yuvarlak altın, turuncu kenar, lam
    metal_boya(img, P["omuz"], ALTIN, tohum=13, parlama=0.26, trim=TURUNCU, percin=ALTIN_A)
    for ad in ("omuz_x", "omuz_z"):
        metal_boya(img, P[ad], ALTIN, tohum=14, parlama=0.28, alt_kenar=0.7)
    metal_boya(img, P["lam1"], ALTIN_K, tohum=15, parlama=0.16, alt_kenar=0.5, trim=TURUNCU)
    metal_boya(img, P["lam2"], ALTIN_K, tohum=16, parlama=0.14)   # (yuvarlak omuzlukta lam = 1; doku yine boyalı)
    # Dirseklik, bileklik, dizlik, uyluk: altın + turuncu
    metal_boya(img, P["dirsek"], ALTIN_K, tohum=17, parlama=0.2, percin=ALTIN_A)
    metal_boya(img, P["bilek"], ALTIN, tohum=18, parlama=0.2, trim=TURUNCU)
    metal_boya(img, P["dizlik"], ALTIN, tohum=19, parlama=0.25)
    yuz_boya(img, P["dizlik"], "on", lambda i, j, w, h: golge(BEYAZ_SICAK, 1.0) if (i, j) == (1, 1) else None)
    metal_boya(img, P["uyluk"], ALTIN, tohum=20, parlama=0.18, trim=TURUNCU)
    # Kalkan: iki kat altın; dış yüz ("sag") güneş arması, kenar turuncu çember + perçin; iç yüz ("sol") koyu deri kayış
    for ad, (cw, ch) in (("kalkan1", (9, 11)), ("kalkan2", (11, 9))):
        metal_boya(img, P[ad], ALTIN, tohum=21, parlama=0.22, alt_kenar=0.7)
        cx, cy = (cw - 1) / 2, (ch - 1) / 2

        def dis(i, j, w, h, cx=cx, cy=cy):
            r = math.hypot(i - cx, j - cy)
            if r >= 4.3:
                return golge(TURUNCU, 0.95) if (i + j) % 3 else golge(ALTIN_A, 1.2)     # kenar çemberi + perçin
            if 3.2 <= r < 3.9:
                return golge(ALTIN_K, 0.8)                                             # iç halka
            return gunes_deseni(cx, cy, 1.4, 3.1)(i, j, w, h)
        yuz_boya(img, P[ad], "sag", dis)
        yuz_boya(img, P[ad], "sol", lambda i, j, w, h: golge(DERI, 0.8) if abs(j - (h - 1) / 2) < 1 else golge(ALTIN_K, 0.75))
        for yz in ("on", "arka", "ust", "alt"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge(TURUNCU_K, 1.0))
    metal_boya(img, P["gobek"], ALTIN_A, tohum=22, parlama=0.35)
    yuz_boya(img, P["gobek"], "sag", lambda i, j, w, h: golge(BEYAZ_SICAK, 1.0) if (i, j) == (1, 1) else None)
    kaydet(img, "gunes_muhafizi")


# --- Kılıç ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik (kabza altta, uç +Y, eksen x = z = 8)
KILIC = [
    ("namlu", 5.5, 8, 7.5, 5, 13, 1, 0, 0),
    ("sirt", 7.5, 8.5, 7, 1, 11, 2, 12, 0),
    ("uc1", 6.5, 21, 7.5, 3, 2, 1, 20, 0),
    ("uc2", 7.5, 23, 7.5, 1, 1, 1, 20, 3),
    ("siper_x", 4, 2.5, 7, 8, 4, 2, 0, 20),
    ("siper_y", 5.5, 1, 7.5, 5, 7, 1, 20, 20),
    ("isin_sol", 3, 4, 7.5, 1, 1, 1, 32, 20),
    ("isin_sag", 12, 4, 7.5, 1, 1, 1, 32, 20),
    ("kabza", 7, -4, 7, 2, 6, 2, 0, 28),
    ("topuz", 6.5, -6, 6.5, 3, 2, 3, 8, 28),
]


def _k(ad):
    for k in KILIC:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _kyer(ad):
    _, x, y, z, w, h, d, u, v = _k(ad)
    return (u, v, w, h, d)


def _kyuz(ad, yz):
    return yuz(*_kyer(ad), yz)


def kilic():
    doku = yeni(64, 64)
    r = random.Random(41)
    # Namlu (5x13x1): ortası altın sırt (ayrı kutu), kenar sütunları beyaz-sıcak ağız, uca doğru aydınlanır
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _kyuz("namlu", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / (y1 - y0 - 1)          # 0 uç, 1 siper
                kenar = (x - x0) in (0, 4)
                c = golge(BEYAZ_SICAK if kenar else ALTIN_A, (1.05 - 0.12 * t) * (1 + r.uniform(-0.03, 0.03)))
                doku.putpixel((x, y), c)
    for yz in ("sag", "sol"):
        boya(doku, _kyuz("namlu", yz), golge(BEYAZ_SICAK, 0.95))
    for yz in ("ust", "alt"):
        boya(doku, _kyuz("namlu", yz), ALTIN)
    # Sırt: altın, ortasında turuncu güneş çizgisi
    metal_kutu(doku, _kyer("sirt"), ALTIN, r, isik=1.05, parlama=0.2)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _kyuz("sirt", yz)
        for y in range(y0, y1):
            if (y - y0) % 4 == 1:
                doku.putpixel((x0, y), golge(TURUNCU, 1.0))
    for ad in ("uc1", "uc2"):
        metal_kutu(doku, _kyer(ad), BEYAZ_SICAK, r, isik=1.0)
    # Siper: güneş diski (artı), ortası beyaz, kenarı turuncu; iki yanda ışın
    for ad in ("siper_x", "siper_y"):
        metal_kutu(doku, _kyer(ad), ALTIN, r, isik=1.15, parlama=0.22)
        for yz in ("on", "arka"):
            x0, y0, x1, y1 = _kyuz(ad, yz)
            for x in range(x0, x1):
                for y in range(y0, y1):
                    if x in (x0, x1 - 1) or y in (y0, y1 - 1):
                        doku.putpixel((x, y), golge(TURUNCU, 1.0))
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _kyuz("siper_x", yz)
        doku.putpixel((x0 + 3, y0 + 1), golge(BEYAZ_SICAK, 1.0))
    metal_kutu(doku, _kyer("isin_sol"), ALTIN_A, r, isik=1.1)
    # Kabza: turuncu deri sarım; topuz altın
    for yz in YANLAR:
        x0, y0, x1, y1 = _kyuz("kabza", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                sarim = (y - y0 + (x - x0)) % 3 == 0
                doku.putpixel((x, y), golge(TURUNCU_K, 0.85) if sarim else golge(TURUNCU, 1.0 - 0.12 * ((x - x0) % 2)))
    for yz in ("ust", "alt"):
        boya(doku, _kyuz("kabza", yz), TURUNCU_K)
    metal_kutu(doku, _kyer("topuz"), ALTIN, r, isik=1.15, parlama=0.25)
    kutular = [k[1:] for k in KILIC]
    silah("gunes_muhafizi", kutular, doku, tutus=TUTUS)


# Tutuş: kabzanın ortası (y ≈ −1) ele (translation 4,5). Birinci şahısta ekranın sağ altında yatık.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 4.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 4.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.4, 2.8, 1.13], "scale": [0.5, 0.5, 0.5]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.4, 2.8, 1.13], "scale": [0.5, 0.5, 0.5]},
}


def uret():
    zirh()
    kilic()

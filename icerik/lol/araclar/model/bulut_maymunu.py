"""Bulut Maymunu: maymun savaşçının ek parçaları (client/model/sampiyon/BulutMaymunuModeli, 128x64) ve elde uzun asa
(silah("bulut_maymunu")). Renkler skinle aynı aile (araclar/skin/bulut_maymunu.py): kahve kürk, krem yüz, kızıl lake, altın.

Tasarım (özgün): öne çıkık krem ağız (burun delikleri, ağız çizgisi), kalın kahve kürk kaş, iki yanda iri yuvarlak kulak (içi
pembe-krem), tepede kabarık kürk; alında altın taç bandı (bulut kıvrımı oyma) ve ortada kızıl taş; altın göğüs plakası (kızıl
taşlı amblem, bulut oyması), altın kenarlı kızıl kemer + altın toka, kızıl peştamal (altın bulut deseni); kızıl lake kat kat
omuzluk (altın kenar, altın kanat), altın dirseklik, kürk bileklik, kızıl uyluk plakası ve altın dizlik; kürk kuyruk (ucu
koyu). Asa: kızıl lake uzun sap, ortada siyah ip tutuş, iki uçta altın başlık (bulut oymalı) ve altın halka.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
KURK = (138, 96, 56)
KURK_K = (84, 54, 28)
KURK_A = (182, 136, 88)
KREM = (236, 200, 156)
KREM_K = (196, 156, 114)
PEMBE = (214, 150, 136)
ALTIN = (246, 196, 62)
ALTIN_K = (150, 98, 18)
ALTIN_A = (255, 232, 140)
KIZIL = (176, 40, 24)
KIZIL_K = (96, 14, 8)
KIZIL_A = (222, 76, 50)
TAS = (210, 30, 40)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "bant": (0, 0, 9, 2, 9),
    "tas": (36, 0, 2, 2, 1),
    "agiz": (42, 0, 5, 3, 2),
    "kas": (56, 0, 8, 1, 1),
    "kulak": (56, 3, 2, 4, 3),
    "tepe": (74, 0, 6, 2, 6),
    "kuyruk1": (98, 0, 2, 2, 6),
    "kuyruk2": (98, 8, 2, 2, 6),
    "kuyruk3": (114, 0, 2, 2, 5),
    **gogus_yerleri(0, 16),                # gogus, amblem (20, 16)
    **kemer_yerleri(28, 16),               # kemer, toka (56, 16)
    **pestamal_yerleri(64, 16, 6, 8),
    **omuzluk_yerleri(0, 26),              # omuz, lam1, lam2, kanat (28, 26)
    **kol_zirhi_yerleri(40, 26),           # dirsek, bilek (60, 26)
    **bacak_zirhi_yerleri(80, 26),         # dizlik, uyluk (80, 32)
}
P = PARCALAR
YANLAR = ("on", "arka", "sag", "sol")


def bulut_oymasi(renk, oran=0.8, faz=0):
    """Yüze küçük bulut kıvrımı oyması (yinelenen iki yarım halka): koyu çizgi."""
    def fn(i, j, w, h):
        x = (i + faz) % 5
        if (j == h // 2 and x in (0, 4)) or (j == h // 2 - 1 and x in (1, 3)) or (j == h // 2 + 1 and x == 2):
            return golge(renk, oran)
        return None
    return fn


def zirh():
    img = yeni(128, 64)
    # Taç bandı: altın, bulut oyması; kızıl taş
    metal_boya(img, P["bant"], ALTIN, tohum=1, parlama=0.28, alt_kenar=0.6)
    for yz in YANLAR:
        yuz_boya(img, P["bant"], yz, lambda i, j, w, h: golge(ALTIN_K, 0.85) if j == 1 and i % 3 == 0 else None)
    metal_boya(img, P["tas"], TAS, tohum=2, parlama=0.4, alt_kenar=0.6)
    yuz_boya(img, P["tas"], "on", lambda i, j, w, h: golge((255, 170, 160), 1.0) if (i, j) == (0, 0) else None)
    # Ağız: krem, burun delikleri ve ağız çizgisi; yanlar ve alt krem gölge
    kurk_boya(img, P["agiz"], KREM, uc_renk=KREM, tohum=3, alt_koyu=0.2)

    def agiz_on(i, j, w, h):
        if j == 0 and i in (1, 3):
            return golge(KURK_K, 0.9)                       # burun delikleri
        if j == 2 and 1 <= i <= 3:
            return golge(KURK_K, 0.75)                      # ağız çizgisi
        if j == 2 and i in (0, 4):
            return golge(KREM_K, 0.9)
        return None
    yuz_boya(img, P["agiz"], "on", agiz_on)
    yuz_boya(img, P["agiz"], "ust", lambda i, j, w, h: golge(KREM, 1.1))
    # Kaş: koyu kürk; kulak: dış kürk, ön yüz içi pembe-krem
    kurk_boya(img, P["kas"], KURK_K, uc_renk=KURK, tohum=4)
    kurk_boya(img, P["kulak"], KURK, uc_renk=KURK_A, tohum=5, alt_koyu=0.25)
    for yz in ("on", "sag"):
        yuz_boya(img, P["kulak"], yz, lambda i, j, w, h: golge(PEMBE, 1.0 - 0.1 * j) if 0 < j < h - 1 and 0 < i < w - 1 or (w <= 2 and 0 < j < h - 1) else None)
    # Tepe kürkü: kabarık, açık uçlu
    kurk_boya(img, P["tepe"], KURK, uc_renk=KURK_A, tohum=6, alt_koyu=0.2)
    # Kuyruk: kürk, kökten uca koyulaşır; ucu koyu püskül
    kurk_boya(img, P["kuyruk1"], KURK, uc_renk=KURK_A, tohum=7, alt_koyu=0.35, uzun=1.5)
    kurk_boya(img, P["kuyruk2"], KURK, uc_renk=KURK_A, tohum=8, alt_koyu=0.35, uzun=1.5)
    kurk_boya(img, P["kuyruk3"], KURK_K, uc_renk=KURK, tohum=9, alt_koyu=0.3, uzun=1.5)
    # Göğüs plakası: altın, bulut oyması, alt kenar kızıl; amblem kızıl taş
    metal_boya(img, P["gogus"], ALTIN, tohum=10, parlama=0.24, trim=KIZIL)
    yuz_boya(img, P["gogus"], "on", bulut_oymasi(ALTIN_K, 0.8, 1))
    metal_boya(img, P["amblem"], TAS, tohum=11, parlama=0.4)
    yuz_boya(img, P["amblem"], "on", lambda i, j, w, h: golge(ALTIN, 1.0) if i in (0, w - 1) or j in (0, h - 1) else (golge((255, 170, 160), 1.0) if (i, j) == (1, 1) else None))
    # Kemer: kızıl, altın kenar ve perçin; toka altın
    metal_boya(img, P["kemer"], KIZIL, tohum=12, parlama=0.12, alt_kenar=0.6)
    for yz in YANLAR:
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(ALTIN, 1.05) if (j == 0 and i % 2 == 0) else None)
    metal_boya(img, P["toka"], ALTIN, tohum=13, parlama=0.3)
    # Peştamal: kızıl, altın kenar ve bulut deseni
    kumas_boya(img, P["etek"], KIZIL, tohum=14, kivrim=3, kenar=ALTIN, ust_kenar=ALTIN)
    yuz_boya(img, P["etek"], "on", bulut_oymasi(ALTIN, 1.0, 0))
    # Omuzluk: kızıl lake kubbe (altın kenar, perçin), iki lam (altın ve kızıl), altın kanat
    metal_boya(img, P["omuz"], KIZIL, tohum=15, parlama=0.3, trim=ALTIN, percin=ALTIN_A)
    yuz_boya(img, P["omuz"], "ust", bulut_oymasi(ALTIN, 0.9, 2))
    metal_boya(img, P["lam1"], ALTIN, tohum=16, parlama=0.18, alt_kenar=0.5)
    metal_boya(img, P["lam2"], KIZIL, tohum=17, parlama=0.16, alt_kenar=0.5, trim=ALTIN)
    metal_boya(img, P["kanat"], ALTIN, tohum=18, parlama=0.22)
    # Dirseklik altın, bileklik kürk, uyluk kızıl, dizlik altın
    metal_boya(img, P["dirsek"], ALTIN, tohum=19, parlama=0.2, percin=KIZIL)
    kurk_boya(img, P["bilek"], KURK, uc_renk=KURK_A, tohum=20, alt_koyu=0.2)
    metal_boya(img, P["uyluk"], KIZIL, tohum=21, parlama=0.2, trim=ALTIN)
    metal_boya(img, P["dizlik"], ALTIN, tohum=22, parlama=0.26)
    yuz_boya(img, P["dizlik"], "on", lambda i, j, w, h: golge(TAS, 1.0) if (i, j) == (1, 1) else None)
    kaydet(img, "bulut_maymunu")


# --- Asa -------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik (eksen x = z = 8), tutuş y ≈ 3 (sapın ortası), iki uç simetrik.
ASA = [
    ("sap", 7, -11, 7, 2, 34, 2, 0, 0),
    ("tutus", 6.75, -1, 6.75, 2.5, 8, 2.5, 8, 0),
    ("halka_alt", 6.5, -10, 6.5, 3, 1, 3, 20, 0),
    ("halka_ust", 6.5, 21, 6.5, 3, 1, 3, 20, 0),
    ("bas_alt", 6, -15, 6, 4, 4, 4, 20, 4),
    ("bas_ust", 6, 23, 6, 4, 4, 4, 20, 4),
    ("uc_alt", 6.5, -16, 6.5, 3, 1, 3, 20, 12),
    ("uc_ust", 6.5, 27, 6.5, 3, 1, 3, 20, 12),
]


def _a(ad):
    for k in ASA:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _ayer(ad):
    _, x, y, z, w, h, d, u, v = _a(ad)
    return (int(math.ceil(u)), int(v), int(math.ceil(w)), int(math.ceil(h)), int(math.ceil(d)))


def _ayuz(ad, yz):
    return yuz(*_ayer(ad), yz)


def asa():
    doku = yeni(64, 64)
    r = random.Random(53)
    # Sap: kızıl lake, ince altın sarmal
    for yz in YANLAR:
        x0, y0, x1, y1 = _ayuz("sap", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                c = golge(KIZIL, (1.12 if x == x0 else 0.92) * (1 + r.uniform(-0.03, 0.03)))
                if (y - y0 + (x - x0)) % 7 == 0:
                    c = golge(ALTIN, 0.95)
                doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, _ayuz("sap", yz), golge(KIZIL_K, 1.0))
    # Tutuş: siyah ip sarım (3 boyutlu kutu: 3x8x3 boyanır, 2,5 kalınlık)
    for yz in YANLAR:
        x0, y0, x1, y1 = _ayuz("tutus", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                doku.putpixel((x, y), golge((44, 34, 30), 1.05 if (y - y0 + (x - x0)) % 2 else 0.75))
    for yz in ("ust", "alt"):
        boya(doku, _ayuz("tutus", yz), (30, 24, 22))
    # Halkalar, başlıklar, uçlar: altın; başlıkta bulut oyması
    for ad in ("halka_alt", "bas_alt", "uc_alt"):
        metal_kutu(doku, _ayer(ad), ALTIN, r, isik=1.1, parlama=0.25)
    for yz in YANLAR:
        x0, y0, x1, y1 = _ayuz("bas_alt", yz)
        for (i, j) in ((0, 1), (1, 0), (2, 1), (1, 2), (3, 2)):
            doku.putpixel((x0 + i, y0 + j), golge(ALTIN_K, 0.85))
    kutular = [k[1:] for k in ASA]
    silah("bulut_maymunu", kutular, doku, tutus=TUTUS)


# Tutuş: el sapın ortasındaki ip sarımda (y ≈ 3 → translation 8,5). Birinci şahısta sağ altta, uç sol üste yatık.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 8.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 8.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.0, 1.13], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.0, 1.13], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    zirh()
    asa()

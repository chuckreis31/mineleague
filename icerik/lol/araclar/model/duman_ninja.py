"""Duman Ninja (Akali): suikastçının ek parçaları (client/model/sampiyon/DumanNinjaModeli, 128x64), orak biçimli kama
(silah("duman_ninja"), sağ el) ve kunai (silah("duman_ninja_sol"), sol el, ters tutuş). Renkler skinle aynı aile
(araclar/skin/duman_ninja.py): gece moru, yeşim yeşili, mürekkep karası saç, çelik.

Tasarım (özgün): tepede ince koyu saç kabuğu, ensede topuz ve ondan inen uzun at kuyruğu (yeşil saç bağı); burnun altından
çeneye koyu mor yüz örtüsü (yeşil dikiş, ağız hizasında koyu kat); boyunda yeşil atkı halkası ve arkaya savrulan uzun ucu;
belde mor kuşak + yeşim toka, sol kalçada sarkan mor kuşak ucu; bilek ve baldırlarda açık-koyu çapraz sargı.
Kama: koyu ahşap sap (yeşil sargı), çelik bilezik, sapın tepesinden yana kıvrılan orak ağzı (iç kenar parlak).
Kunai: halka topuz, sargılı kısa sap, yaprak biçimli kısa namlu.
"""
import random

from _doku import *

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
MOR = (74, 44, 112)
MOR_K = (40, 22, 64)
MOR_A = (118, 80, 168)
YESIL = (64, 196, 140)
YESIL_K = (30, 112, 82)
SAC = (26, 24, 40)
SAC_A = (58, 54, 84)
SARGI = (196, 188, 172)
SARGI_K = (128, 120, 110)
AHSAP = (70, 44, 30)
CELIK = (214, 220, 232)
PARLAK = (248, 250, 255)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "sac_tepe": (0, 0, 9, 1, 9),
    "ortu": (36, 0, 8, 4, 5),
    "topuz": (64, 0, 3, 2, 3),
    "sac": (0, 10, 3, 9, 2),
    "sac_uc": (12, 10, 2, 6, 1),
    **kemer_yerleri(0, 26),                # kemer, toka
    "atki_halka": (40, 26, 8, 2, 5),
    "atki": (72, 26, 3, 8, 1),
    "atki_uc": (80, 26, 3, 4, 1),
    "kusak": (88, 26, 2, 7, 1),
    "bilek": (96, 26, 5, 3, 5),
    "baldir": (96, 40, 5, 4, 5),
}
P = PARCALAR


def sac_boya(img, yer, tohum):
    """Mürekkep karası saç: aşağı akan lifler, ara sıra morumsu parlama."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                serit = (x - x0 + (y - y0) // 3) % 3
                renk = SAC_A if serit == 0 else SAC
                img.putpixel((x, y), golge(renk, isik_ * (1 + r.uniform(-0.04, 0.04))))
    for yz in ("ust", "alt"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                img.putpixel((x, y), golge(SAC_A if (x + y) % 3 == 0 else SAC, 1.0))


def sargi_boya(img, yer, tohum):
    """Bez sargı: çapraz açık-koyu şeritler, üst/alt kenar koyu."""
    u, v, w, h, d = yer
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                renk = SARGI_K if (x - x0 + y - y0) % 3 == 0 or y in (y0, y1 - 1) else SARGI
                img.putpixel((x, y), golge(renk, isik_))
    for yz in ("ust", "alt"):
        boya(img, yuz(u, v, w, h, d, yz), golge(SARGI_K, 0.9))


def zirh():
    img = yeni(128, 64)
    # Saç: tepe kabuğu (ortadan ayrık), topuz (yeşil bağ), at kuyruğu
    sac_boya(img, P["sac_tepe"], 1)
    yuz_boya(img, P["sac_tepe"], "ust", lambda i, j, w, h: golge(SAC_A, 1.1) if i == w // 2 else None)
    sac_boya(img, P["topuz"], 2)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["topuz"], yz, lambda i, j, w, h: golge(YESIL, 1.0) if j == h - 1 else None)
    sac_boya(img, P["sac"], 3)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["sac"], yz, lambda i, j, w, h: golge(YESIL, 1.05) if j in (0, 1) else None)   # saç bağı
    sac_boya(img, P["sac_uc"], 4)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["sac_uc"], yz, lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 2 == 1 else None)
    # Yüz örtüsü: koyu mor bez, üst kenarda yeşil dikiş, ağız hizasında koyu kıvrım; arka yüz görünmez (kafanın içinde)
    kumas_boya(img, P["ortu"], MOR, tohum=5, kivrim=2, kenar=None)
    for yz in ("on", "sag", "sol"):
        yuz_boya(img, P["ortu"], yz, lambda i, j, w, h: golge(YESIL, 1.0) if j == 0 and i % 2 == 0 else
                 (golge(MOR_K, 1.0) if j == 2 else None))
    # Kuşak: mor, yeşim toka
    kumas_boya(img, P["kemer"], MOR, tohum=6, kivrim=2, kenar=None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(MOR_A, 1.0) if j == 0 else (golge(MOR_K, 1.0) if j == h - 1 else None))
    metal_boya(img, P["toka"], YESIL, tohum=7, parlama=0.3)
    # Atkı: yeşil, koyu kenar; uçları saçaklı
    for ad, t in (("atki_halka", 8), ("atki", 9), ("atki_uc", 10)):
        kumas_boya(img, P[ad], YESIL, tohum=t, kivrim=2, kenar=None)
        for yz in ("on", "arka", "sag", "sol"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge(YESIL_K, 1.0) if (j == h - 1 or (h > 3 and i == 0)) else None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["atki_uc"], yz, lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 2 == 0 else None)
    # Kuşak ucu: mor, yeşil şerit
    kumas_boya(img, P["kusak"], MOR, tohum=11, kivrim=2, kenar=None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kusak"], yz, lambda i, j, w, h: golge(YESIL, 0.95) if j == h - 2 else None)
    # Sargılar
    sargi_boya(img, P["bilek"], 12)
    sargi_boya(img, P["baldir"], 13)
    kaydet(img, "duman_ninja")


# --- Kama ve kunai ----------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (sap altta, eksen x = z = 8)
KAMA = [
    ("halka", 7, -6.5, 7.5, 2, 2, 1, 0, 40),
    ("kabza", 7, -4.5, 7.5, 2, 8, 1, 10, 40),
    ("bilezik", 6.5, 3.5, 7, 3, 1, 2, 20, 40),
    ("agiz1", 7, 4.5, 7.5, 6, 2, 1, 0, 0),
    ("agiz2", 11, 2.5, 7.5, 2, 2, 1, 16, 0),
    ("uc", 10, 1.5, 7.5, 1, 1, 1, 24, 0),
]
KUNAI = [
    ("k_halka", 7, -6.5, 7.5, 2, 2, 1, 0, 20),
    ("k_kabza", 7.5, -4.5, 7.5, 1, 5, 1, 8, 20),
    ("k_siper", 7, 0.5, 7.5, 2, 1, 1, 14, 20),
    ("k_namlu", 6.5, 1.5, 7.5, 3, 4, 1, 22, 20),
    ("k_uc", 7.5, 5.5, 7.5, 1, 2, 1, 32, 20),
]


def _yer(liste, ad):
    for k in liste:
        if k[0] == ad:
            return k[7], k[8], k[4], k[5], k[6]
    raise KeyError(ad)


def _celik(doku, yer, r, alt_parlak=True):
    """Ağız: alt (iç) kenar parlak, gövde çelik."""
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = yuz(*yer, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                kenar = (y == y1 - 1) if alt_parlak else (x in (x0, x1 - 1))
                doku.putpixel((x, y), golge(PARLAK if kenar else CELIK, (1.05 if kenar else 0.88) * (1 + r.uniform(-0.03, 0.03))))
    for yz in ("sag", "sol", "ust", "alt"):
        boya(doku, yuz(*yer, yz), golge(PARLAK, 0.95))


def _sap(doku, yer):
    """Ahşap sap, yeşil sargı şeritleri."""
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*yer, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                doku.putpixel((x, y), golge(YESIL if (y - y0) % 3 == 1 else AHSAP, 1.05 if x == x0 else 0.92))
    for yz in ("ust", "alt"):
        boya(doku, yuz(*yer, yz), AHSAP)


def kama():
    doku = yeni(64, 64)
    r = random.Random(71)
    for ad in ("agiz1", "agiz2", "uc"):
        _celik(doku, _yer(KAMA, ad), r)
    _sap(doku, _yer(KAMA, "kabza"))
    metal_kutu(doku, _yer(KAMA, "bilezik"), CELIK, r, isik=1.0, parlama=0.2)
    metal_kutu(doku, _yer(KAMA, "halka"), MOR_A, r, isik=1.0, parlama=0.2)
    silah("duman_ninja", [k[1:] for k in KAMA], doku, tutus=TUTUS)


def kunai():
    doku = yeni(64, 64)
    r = random.Random(72)
    for ad in ("k_namlu", "k_uc"):
        _celik(doku, _yer(KUNAI, ad), r, alt_parlak=False)
    _sap(doku, _yer(KUNAI, "k_kabza"))
    metal_kutu(doku, _yer(KUNAI, "k_siper"), CELIK, r, isik=0.95, parlama=0.2)
    metal_kutu(doku, _yer(KUNAI, "k_halka"), YESIL, r, isik=1.0, parlama=0.2)
    silah("duman_ninja_sol", [k[1:] for k in KUNAI], doku, tutus=TUTUS_TERS)


# Tutuş: Hançer Dansçısı'nınkiyle aynı (kısa silah). Kunai ters tutulur (namlu yumruğun altından kolun doğrultusunda).
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 4.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 4.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 80, -20], "translation": [1.6, 3.0, 1.13], "scale": [0.6, 0.6, 0.6]},
    "firstperson_lefthand": {"rotation": [0, 80, -20], "translation": [1.6, 3.0, 1.13], "scale": [0.6, 0.6, 0.6]},
}
TUTUS_TERS = {
    "thirdperson_righthand": {"rotation": [-90, 90, 0], "translation": [0, 1.0, -4.5], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [-90, 90, 0], "translation": [0, 1.0, -4.5], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 80, -20], "translation": [1.6, 3.0, 1.13], "scale": [0.6, 0.6, 0.6]},
    "firstperson_lefthand": {"rotation": [0, 80, -20], "translation": [1.6, 3.0, 1.13], "scale": [0.6, 0.6, 0.6]},
}


def uret():
    zirh()
    kama()
    kunai()

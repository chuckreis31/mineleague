"""Kum Bilgesi: çöl bilgesinin ek parçaları (client/model/sampiyon/KumBilgesiModeli, 128x64) ve elde ruh taşlı asa
(silah("kum_bilgesi")). Renkler skinle aynı aile (araclar/skin/kum_bilgesi.py): kum rengi cüppe, altın işleme, mor taş.

Tasarım (özgün): önü açık kum rengi kukuleta (kenarı altın işlemeli şerit, sivri tepesi arkaya yatık, üstünde rüzgârın
bıraktığı koyu kum çizgileri), alında altın bant ve ortada mor taş; göğse inen iki parçalı beyaz sakal (bıyık, uca doğru
incelen lifler); dik yaka (altın kenar), altın işlemeli koyu kemer + mor taşlı toka, önde kum rengi cüppe eteği (altın kenar,
ortada dikey işleme şeridi), arkada uzun pelerin (alt kenarı yıpranmış), omuzlarda bez örtü, bilekte geniş yen (altın
kenar). Asa: boğumlu koyu ahşap sap, üstte altın halka ve iki altın pençenin tuttuğu mor ruh taşı.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
KUM = (204, 164, 98)
KUM_K = (140, 106, 58)
KUM_A = (232, 200, 140)
ALTIN = (236, 190, 86)
ALTIN_K = (156, 112, 34)
MOR = (150, 90, 230)
MOR_K = (82, 40, 150)
MOR_A = (214, 180, 255)
SAKAL = (240, 236, 224)
SAKAL_K = (196, 190, 176)
AHSAP = (110, 72, 40)
AHSAP_K = (66, 42, 22)
DERI = (90, 58, 30)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "kukuleta": (0, 0, 9, 9, 9),
    "tepe": (36, 0, 5, 2, 5),
    "tepe_uc": (56, 0, 3, 2, 3),
    "bant": (36, 8, 7, 1, 1),
    "tas": (52, 8, 2, 2, 1),
    "sakal": (68, 0, 6, 5, 1),
    "sakal_uc": (82, 0, 4, 6, 1),
    "yaka": (92, 0, 9, 2, 5),
    **kemer_yerleri(0, 18),                # kemer, toka (28, 18)
    **pestamal_yerleri(36, 18, 6, 10),
    **pelerin_yerleri(50, 18, 10, 16),
    "omuz_ortu": (72, 18, 6, 3, 6),
    "yen": (96, 18, 6, 4, 6),
}
P = PARCALAR
YANLAR = ("on", "arka", "sag", "sol")


def isleme(renk, oran=1.0, aralik=3):
    """Altın işleme şeridi deseni: kenar satırında aralıklı nokta + baklava."""
    def fn(i, j, w, h):
        if j == h - 2 and i % aralik == 1:
            return golge(renk, oran * 1.1)
        if j == h - 1:
            return golge(renk, oran * 0.85)
        return None
    return fn


def zirh():
    img = yeni(128, 64)
    # Kukuleta: kum rengi kumaş; ön yüz yalnız 1 piksel çerçeve (altın işlemeli kenar), alt yüz yalnız çerçeve
    kumas_boya(img, P["kukuleta"], KUM, tohum=1, kivrim=4, kenar=None)
    for yz in ("sag", "sol", "arka"):
        yuz_boya(img, P["kukuleta"], yz, lambda i, j, w, h: golge(KUM_K, 0.9) if (j + i // 3) % 5 == 0 and j > 1 else None)  # kum çizgileri
        yuz_boya(img, P["kukuleta"], yz, lambda i, j, w, h: golge(ALTIN, 0.95) if j == h - 1 else None)

    def on_cerceve(i, j, w, h):
        if i in (0, w - 1) or j == 0:
            return golge(ALTIN, 1.05) if (i + j) % 2 == 0 else golge(KUM_K, 1.0)
        return (0, 0, 0, 0)
    yuz_boya(img, P["kukuleta"], "on", on_cerceve)
    yuz_boya(img, P["kukuleta"], "alt", lambda i, j, w, h: golge(KUM_K, 0.8) if i in (0, w - 1) or j in (0, h - 1) else (0, 0, 0, 0))
    kumas_boya(img, P["tepe"], KUM, tohum=2, kivrim=3, kenar=None)
    kumas_boya(img, P["tepe_uc"], KUM_A, tohum=3, kivrim=3, kenar=None)
    # Alın bandı ve taş
    metal_boya(img, P["bant"], ALTIN, tohum=4, parlama=0.3)
    yuz_boya(img, P["bant"], "on", lambda i, j, w, h: golge(ALTIN_K, 0.9) if i % 2 == 1 else None)
    metal_boya(img, P["tas"], MOR, tohum=5, parlama=0.45, alt_kenar=0.6)
    yuz_boya(img, P["tas"], "on", lambda i, j, w, h: golge(MOR_A, 1.0) if (i, j) == (0, 0) else (golge(MOR_K, 1.0) if (i, j) == (1, 1) else None))
    # Sakal: beyaz lifler; üst satırda bıyık (ortası ağız), alt köşeler saydam (sivrilen sakal)
    sac_boya(img, P["sakal"], SAKAL, SAKAL_K, tohum=6)

    def sakal_on(i, j, w, h):
        if j == 0:
            return golge(SAKAL_K, 0.75) if i in (2, 3) else golge(SAKAL, 1.08)
        if j == 1 and i in (2, 3):
            return golge((150, 110, 90), 0.8)
        return None
    yuz_boya(img, P["sakal"], "on", sakal_on)
    sac_boya(img, P["sakal_uc"], SAKAL, SAKAL_K, tohum=7)
    for yz in YANLAR:
        yuz_boya(img, P["sakal_uc"], yz, lambda i, j, w, h: (0, 0, 0, 0) if (j == h - 1 and i in (0, w - 1)) or (j == h - 2 and i == 0 and w > 2) else None)
    # Yaka: kum, altın üst kenar
    kumas_boya(img, P["yaka"], KUM_A, tohum=8, kivrim=3, kenar=None, ust_kenar=ALTIN)
    # Kemer: koyu deri, altın işleme; toka altın + mor taş
    metal_boya(img, P["kemer"], DERI, tohum=9, parlama=0.08, alt_kenar=0.6)
    for yz in YANLAR:
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(ALTIN, 1.0) if (i + j) % 2 == 0 else None)
    metal_boya(img, P["toka"], ALTIN, tohum=10, parlama=0.3)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(MOR, 1.1) if (i, j) == (1, 1) else None)
    # Cüppe eteği: kum, altın kenar, ortada dikey işleme şeridi
    kumas_boya(img, P["etek"], KUM, tohum=11, kivrim=3, kenar=ALTIN, ust_kenar=ALTIN_K)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: (golge(ALTIN, 1.0) if j % 2 == 0 else golge(MOR_K, 0.9)) if i in (2, 3) and 0 < j < h - 2 else None)
    # Pelerin: dış kum, iç koyu kum; alt kenar yıpranmış
    kumas_boya(img, P["pelerin"], KUM, tohum=12, kivrim=3, kenar=ALTIN)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(KUM_K, 0.85 + 0.08 * math.sin(i * 1.4)))
    for yz in ("on", "arka"):
        yuz_boya(img, P["pelerin"], yz, lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 3 == 2 else None)
    yuz_boya(img, P["pelerin"], "arka", lambda i, j, w, h: golge(ALTIN, 0.9) if j == 2 and i % 2 == 0 else None)
    # Omuz örtüsü: kum, altın alt kenar; yen: kum, altın işleme
    kumas_boya(img, P["omuz_ortu"], KUM_A, tohum=13, kivrim=3, kenar=None)
    for yz in YANLAR:
        yuz_boya(img, P["omuz_ortu"], yz, isleme(ALTIN, 1.0, 2))
    kumas_boya(img, P["yen"], KUM, tohum=14, kivrim=3, kenar=ALTIN)
    yuz_boya(img, P["yen"], "alt", lambda i, j, w, h: golge(KUM_K, 0.6))
    kaydet(img, "kum_bilgesi")


# --- Asa -------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik (eksen x = z = 8), tutuş y ≈ 0
ASA = [
    ("sap", 7, -15, 7, 2, 32, 2, 0, 0),
    ("bogum1", 6.5, -6, 6.5, 3, 2, 3, 8, 0),
    ("bogum2", 6.5, 8, 6.5, 3, 2, 3, 8, 0),
    ("halka", 6.25, 15, 6.25, 3.5, 2, 3.5, 8, 6),
    ("pence_sol", 5.5, 17, 7.5, 1, 6, 1, 24, 0),
    ("pence_sag", 9.5, 17, 7.5, 1, 6, 1, 24, 0),
    ("pence_uc_sol", 6.5, 22, 7.5, 1, 1, 1, 28, 0),
    ("pence_uc_sag", 8.5, 22, 7.5, 1, 1, 1, 28, 0),
    ("tas_x", 6, 18, 7, 4, 2, 2, 0, 36),
    ("tas_y", 7.05, 17, 7.05, 1.9, 4, 1.9, 12, 36),
    ("tas_z", 7.1, 18.05, 6, 1.8, 1.9, 4, 24, 36),
]


def _a(ad):
    for k in ASA:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _ayer(ad):
    _, x, y, z, w, h, d, u, v = _a(ad)
    return (u, v, int(math.ceil(w)), int(math.ceil(h)), int(math.ceil(d)))


def _ayuz(ad, yz):
    return yuz(*_ayer(ad), yz)


def asa():
    doku = yeni(64, 64)
    r = random.Random(59)
    # Sap: koyu ahşap, damarlar, düğümler
    for yz in YANLAR:
        x0, y0, x1, y1 = _ayuz("sap", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                damar = math.sin((y - y0) * 0.7 + (x - x0) * 1.3) > 0.6
                c = golge(AHSAP_K if damar else AHSAP, (1.1 if x == x0 else 0.92) * (1 + r.uniform(-0.05, 0.05)))
                doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, _ayuz("sap", yz), AHSAP_K)
    metal_kutu(doku, _ayer("bogum1"), AHSAP, r, isik=1.0, parlama=0.05)
    metal_kutu(doku, _ayer("halka"), ALTIN, r, isik=1.1, parlama=0.25)
    for yz in YANLAR:
        x0, y0, x1, y1 = _ayuz("halka", yz)
        for x in range(x0, x1):
            if (x - x0) % 2 == 0:
                doku.putpixel((x, y0), golge(MOR, 1.0))
    metal_kutu(doku, _ayer("pence_sol"), ALTIN, r, isik=1.1, parlama=0.2)
    metal_kutu(doku, _ayer("pence_uc_sol"), ALTIN_K, r, isik=1.2)
    # Ruh taşı: mor, ortası açık, kenarı koyu (üç kutuya yayılmış küre)
    for ad in ("tas_x", "tas_y", "tas_z"):
        u, v, w, h, d = _ayer(ad)
        for yz in YANLAR + ("ust", "alt"):
            x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
            for x in range(x0, x1):
                for y in range(y0, y1):
                    fx = (x - x0 + 0.5) / (x1 - x0) - 0.5
                    fy = (y - y0 + 0.5) / (y1 - y0) - 0.5
                    rr = math.hypot(fx, fy)
                    c = MOR_A if rr < 0.2 else MOR if rr < 0.42 else MOR_K
                    doku.putpixel((x, y), golge(c, 1.0 + r.uniform(-0.04, 0.04)))
    kutular = [k[1:] for k in ASA]
    silah("kum_bilgesi", kutular, doku, tutus=TUTUS)


# Tutuş: el sapın alt-ortasında (y ≈ 0 → translation 5,5). Birinci şahısta sağ altta, uç sol üste yatık.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.0, 1.13], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.0, 1.13], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    zirh()
    asa()

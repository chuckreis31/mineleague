"""Hilal Mızrak: yaşlı komutanın zırh ek parçaları (client/model/sampiyon/HilalMizrakModeli, 128x64) ve elde hilal ağızlı
mızrak (silah("hilal_mizrak")). Renkler skinle aynı aile (araclar/skin/hilal_mizrak.py): gümüş, kızıl lake, altın.

Tasarım (özgün): kızıl lake miğfer (altın bant, altın sorguç çubuğu, arkaya akan kızıl at kılı püskül, dışa açık ense
siperi), çeneden göğse inen kır sakal ve bıyık; altın hilal armalı gümüş göğüs plakası, altın kenarlı kızıl deri kemer,
önde altın kenarlı kızıl peştamal, sırtta uzun kızıl pelerin; kat kat gümüş omuzluk (iki lam, kanatsız), gümüş dirseklik /
bileklik, uyluk plakası, dizlik. Mızrak: kızıl lake sap, altın halkalar, dipte altın topuz; boyunda kızıl püskül, gümüş
yaprak uç, bir yanda dışa bakan hilal ağız.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
GUMUS = (206, 214, 226)
GUMUS_K = (150, 158, 174)
KIZIL = (176, 34, 26)
KIZIL_K = (110, 18, 14)
KIZIL_A = (226, 70, 52)
ALTIN = (240, 192, 72)
SAKAL = (214, 214, 210)
SAKAL_K = (164, 164, 162)
DERI = (110, 40, 30)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    **migfer_yerleri(0, 0),                # bant, kubbe (0, 12), tepe (40, 0)
    **tuy_yerleri(60, 0),                  # püskül (tuy, tuy_uc (60, 10))
    "sorguc": (72, 0, 1, 3, 1),
    "ense": (76, 0, 9, 4, 1),
    "sakal": (96, 0, 6, 5, 1),
    **bacak_zirhi_yerleri(110, 0),         # dizlik, uyluk (110, 6)
    **gogus_yerleri(0, 23),                # gogus, amblem (20, 23)
    **kemer_yerleri(28, 23),               # kemer, toka (56, 23)
    **kol_zirhi_yerleri(64, 23),           # dirsek, bilek (84, 23)
    **pelerin_yerleri(0, 31, 10, 16),
    **pestamal_yerleri(22, 31, 6, 8),
    "omuz": (36, 31, 7, 4, 7),             # InsanParcalari.omuzluk(lam = 2, kanatsız)
    "lam1": (36, 42, 6, 2, 6),
    "lam2": (36, 50, 5, 2, 5),
}
P = PARCALAR


def kizil_lake(img, yer, tohum, **k):
    """Kızıl lake metal (miğfer): metal_boya ama parlama daha keskin (cilalı lake)."""
    k.setdefault("parlama", 0.3)
    metal_boya(img, yer, KIZIL, tohum=tohum, **k)


def zirh():
    img = yeni(128, 64)
    # Miğfer: kızıl lake bant (altın alt kenar, altın perçin), kızıl kubbe, altın tepe; bantın önünde altın hilal
    kizil_lake(img, P["bant"], 1, trim=ALTIN, percin=ALTIN)
    kizil_lake(img, P["kubbe"], 2, parlama=0.34)
    metal_boya(img, P["tepe"], ALTIN, tohum=3, parlama=0.25)

    def hilal_isareti(i, j, w, h):   # bandın önünde küçük altın hilal (iki boynuz yukarı)
        if j == 0 and i in (3, 6):
            return golge(ALTIN, 1.2)
        if j == 1 and i in (4, 5):
            return golge(ALTIN, 1.05)
        return None
    yuz_boya(img, P["bant"], "on", hilal_isareti)
    for yz in ("on", "arka", "sag", "sol"):   # kubbede dikey altın kaburgalar
        yuz_boya(img, P["kubbe"], yz, lambda i, j, w, h: golge(ALTIN, 0.95) if i % 4 == 0 else None)
    metal_boya(img, P["sorguc"], ALTIN, tohum=4, parlama=0.3)
    # Püskül: kızıl at kılı
    sac_boya(img, P["tuy"], KIZIL_A, KIZIL_K, tohum=5)
    sac_boya(img, P["tuy_uc"], KIZIL, KIZIL_K, tohum=6)
    # Ense siperi: kızıl lake, iki yatay altın şerit
    kizil_lake(img, P["ense"], 7, trim=ALTIN, parlama=0.2)
    for yz in ("on", "arka"):
        yuz_boya(img, P["ense"], yz, lambda i, j, w, h: golge(KIZIL_K, 0.8) if j == 1 else None)
    # Sakal: kır, üst satırda bıyık (ortası boş: ağız)
    sac_boya(img, P["sakal"], SAKAL, SAKAL_K, tohum=8)

    def sakal_on(i, j, w, h):
        if j == 0:
            return golge(SAKAL_K, 0.85) if i in (2, 3) else golge(SAKAL, 1.05)
        if j == h - 1 and i in (0, w - 1):
            return (0, 0, 0, 0)
        return None
    yuz_boya(img, P["sakal"], "on", sakal_on)
    # Göğüs plakası: gümüş, ortada altın hilal (yuvarlak ayna plakanın içinde), alt kenar kızıl
    metal_boya(img, P["gogus"], GUMUS, tohum=9, parlama=0.22, trim=KIZIL)

    def gogus_hilal(i, j, w, h):
        cx, cy = (w - 1) / 2, 2.6
        r1 = math.hypot(i - cx, (j - cy) * 1.1)
        r2 = math.hypot(i - cx, (j - cy + 1.2) * 1.1)
        if r1 <= 2.6 and r2 > 2.0:
            return golge(ALTIN, 1.15 - 0.06 * j)
        if 2.6 < r1 <= 3.4 and j < h - 2:
            return golge(GUMUS_K, 0.75)        # ayna plakanın kenarı
        return None
    yuz_boya(img, P["gogus"], "on", gogus_hilal)
    metal_boya(img, P["amblem"], ALTIN, tohum=10, parlama=0.3)
    yuz_boya(img, P["amblem"], "on", lambda i, j, w, h: golge(KIZIL_A, 1.0) if i == 1 and j in (1, 2) else None)
    # Kemer: kızıl deri, altın perçin; toka altın
    metal_boya(img, P["kemer"], DERI, tohum=11, parlama=0.08, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(ALTIN, 1.05) if j == 0 and i % 3 == 1 else None)
    metal_boya(img, P["toka"], ALTIN, tohum=12, parlama=0.3)
    # Peştamal: kızıl, altın kenar, ortada altın hilal
    kumas_boya(img, P["etek"], KIZIL, tohum=13, kivrim=2, ust_kenar=ALTIN)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: golge(ALTIN, 1.05) if (j == 2 and i in (1, 4)) or (j == 3 and i in (2, 3)) else None)
    # Pelerin: dış (arka) kızıl, altın kenar şeridi iki yanda; iç koyu kızıl
    kumas_boya(img, P["pelerin"], KIZIL, tohum=14, kivrim=3, ust_kenar=ALTIN)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(KIZIL_K, 0.9 + 0.1 * math.sin(i * 2.1)))
    yuz_boya(img, P["pelerin"], "arka", lambda i, j, w, h: golge(ALTIN, 1.0) if i in (0, w - 1) and 0 < j < h - 2 else None)
    # Omuzluk: gümüş kubbe (altın kenar), iki lam (biri kızıl lake: lamel zırh)
    metal_boya(img, P["omuz"], GUMUS, tohum=15, parlama=0.24, trim=ALTIN, percin=ALTIN)
    kizil_lake(img, P["lam1"], 16, parlama=0.16, alt_kenar=0.5)
    metal_boya(img, P["lam2"], GUMUS_K, tohum=17, parlama=0.14, alt_kenar=0.5, trim=ALTIN)
    # Dirseklik, bileklik, dizlik, uyluk plakası: gümüş + altın
    metal_boya(img, P["dirsek"], GUMUS_K, tohum=18, parlama=0.2, percin=ALTIN)
    metal_boya(img, P["bilek"], GUMUS, tohum=19, parlama=0.2, trim=ALTIN)
    metal_boya(img, P["dizlik"], GUMUS, tohum=20, parlama=0.25)
    yuz_boya(img, P["dizlik"], "on", lambda i, j, w, h: golge(ALTIN, 1.15) if i == 1 and j == 1 else None)
    kizil_lake(img, P["uyluk"], 21, parlama=0.18, trim=ALTIN)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, P["uyluk"], yz, lambda i, j, w, h: golge(KIZIL_K, 0.75) if j == 1 else None)
    kaydet(img, "hilal_mizrak")


# --- Mızrak ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dip altta, uç +Y, sap ekseni x = z = 8).
# Hilal ağız +x yanında, boynuzları dışa (sapın tersine) bakar.
MIZRAK = [
    ("sap", 7, -12, 7, 2, 36, 2, 0, 0),
    ("dip", 6.5, -14, 6.5, 3, 2, 3, 8, 0),
    ("halka", 6.5, 4, 6.5, 3, 1, 3, 8, 5),
    ("halka2", 6.5, 19, 6.5, 3, 1, 3, 8, 5),
    ("puskul", 6, 15, 6, 4, 4, 4, 8, 9),
    ("boyun", 6.5, 20, 6.5, 3, 4, 3, 8, 17),
    ("uc1", 6.5, 24, 7.5, 3, 4, 1, 24, 0),
    ("uc2", 7, 28, 7.5, 2, 2, 1, 24, 5),
    ("uc3", 7.5, 30, 7.5, 1, 2, 1, 24, 8),
    ("hilal_kok", 9, 21, 7.5, 2, 2, 1, 32, 0),
    ("hilal_orta", 11, 19, 7.5, 2, 7, 1, 32, 3),
    ("boynuz_ust", 12, 26, 7.5, 2, 3, 1, 38, 0),
    ("boynuz_alt", 12, 16, 7.5, 2, 3, 1, 38, 4),
    ("ust_uc", 13, 29, 7.5, 1, 1, 1, 44, 0),
    ("alt_uc", 13, 15, 7.5, 1, 1, 1, 44, 2),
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
    r = random.Random(37)
    PARLAK = (240, 244, 250)
    # Sap: kızıl lake; tutuşta (alt kısım) siyah ip sarım, üstte ince altın sarmal
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _myuz("sap", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                alt = y1 - 1 - y
                if 6 <= alt <= 16:
                    c = golge((40, 30, 30), 1.0 if (alt + x - x0) % 2 else 0.75)
                else:
                    c = golge(KIZIL, (1.15 if x == x0 else 0.95) * (1 + r.uniform(-0.03, 0.03)))
                    if (y - y0 + (x - x0)) % 6 == 0 and alt > 16:
                        c = golge(ALTIN, 0.95)
                doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, _myuz("sap", yz), golge(KIZIL_K, 1.0))
    for ad in ("dip", "halka", "boyun"):
        metal_kutu(doku, _myer(ad), ALTIN, r, isik=1.1, parlama=0.25)
    # Püskül: kızıl at kılı, aşağı akan
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _myuz("puskul", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                lif = (x - x0) % 2
                doku.putpixel((x, y), golge(KIZIL_A if lif else KIZIL, 1.05 - 0.2 * (y - y0) / max(1, y1 - y0 - 1)))
    boya(doku, _myuz("puskul", "ust"), golge(KIZIL, 1.0))
    boya(doku, _myuz("puskul", "alt"), golge(KIZIL_K, 1.0))
    # Uç: gümüş yaprak, ortası sırt (açık), kenarlar parlak
    for ad in ("uc1", "uc2", "uc3"):
        metal_kutu(doku, _myer(ad), GUMUS, r, isik=1.12, parlama=0.2)
        for yz in ("on", "arka"):
            x0, y0, x1, y1 = _myuz(ad, yz)
            for y in range(y0, y1):
                doku.putpixel((x0, y), golge(PARLAK, 1.0))
                doku.putpixel((x1 - 1, y), golge(PARLAK, 1.0))
            if x1 - x0 >= 3:
                for y in range(y0, y1):
                    doku.putpixel((x0 + 1, y), golge(GUMUS_K, 0.9))
    # Hilal: gümüş ağız, sapa yakın kökü altın; dış (boynuz) kenar parlak
    metal_kutu(doku, _myer("hilal_kok"), ALTIN, r, isik=1.1, parlama=0.2)
    for ad in ("hilal_orta", "boynuz_ust", "boynuz_alt", "ust_uc", "alt_uc"):
        metal_kutu(doku, _myer(ad), GUMUS, r, isik=1.1, parlama=0.22)
    for ad in ("hilal_orta", "boynuz_ust", "boynuz_alt"):
        for yz in ("on", "arka"):
            x0, y0, x1, y1 = _myuz(ad, yz)
            dis = x0 if yz == "on" else x1 - 1          # eşya modelinde kuzey yüzün u başı +x (dış)
            for y in range(y0, y1):
                doku.putpixel((dis, y), golge(PARLAK, 1.0))
        boya(doku, _myuz(ad, "sol"), golge(PARLAK, 0.95))   # doğu (+x) yüz: bilenmiş ağız
    for yz in ("on", "arka"):   # hilalin ortasında altın hilal kakma çizgisi
        x0, y0, x1, y1 = _myuz("hilal_orta", yz)
        ic = x1 - 1 if yz == "on" else x0
        for y in range(y0 + 1, y1 - 1):
            doku.putpixel((ic, y), golge(ALTIN, 1.0))
    kutular = [k[1:] for k in MIZRAK]
    silah("hilal_mizrak", kutular, doku, tutus=TUTUS)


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

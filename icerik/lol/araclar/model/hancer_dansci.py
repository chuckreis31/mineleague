"""Hançer Dansçısı: suikastçının ek parçaları (client/model/sampiyon/HancerDansciModeli, 128x64) ve iki hançer
(silah("hancer_dansci") sağda düz, silah("hancer_dansci_sol") solda ters tutuş; aynı model ve doku). Renkler skinle aynı aile
(araclar/skin/hancer_dansci.py): kızıl saç, kara deri, kan kızılı, altın.

Tasarım (özgün): tepede ince saç kabuğu, yüzü çerçeveleyen iki uzun perçem, arkada omuz altına inen dalgalı kızıl saç ve
ucu (açık-koyu lifler, uçları sivri); altın tokalı kızıl kemer, göğüste çapraz kızıl kayışlar (altın halka), iki kalçada
kara deri kında yedek hançer (kızıl sap, altın ağız); deri bilek kaftanı, solda tek kara deri omuzluk (kızıl dikiş), diz
boyu çizmenin kıvrık ağzı.
Hançer: geniş yaprak biçimli kısa namlu (ortasında kızıl kan oluğu), uçları öne kıvrık altın siper, kızıl deri kabza,
altın halka topuz.
"""
import math
import random

from _doku import *

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
KIZIL_SAC = (190, 36, 44)
KIZIL_SAC_K = (106, 14, 24)
KIZIL_SAC_A = (232, 84, 76)
DERI = (34, 32, 40)
DERI_A = (66, 62, 76)
KIZIL = (184, 32, 46)
KIZIL_K = (106, 14, 24)
ALTIN = (240, 200, 90)
CELIK = (220, 226, 236)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "sac_tepe": (0, 0, 9, 1, 9),
    "percem": (36, 0, 1, 8, 3),            # sağ; sol (44, 0)
    "percem_sol": (44, 0, 1, 8, 3),
    "sac": (0, 10, 9, 10, 2),
    "sac_uc": (52, 0, 7, 5, 1),
    **kemer_yerleri(0, 26),                # kemer, toka (28, 26)
    "kayis_sag": (40, 26, 1, 12, 1),
    "kayis_sol": (44, 26, 1, 12, 1),
    "kin": (48, 26, 1, 5, 2),
    "kin_sap": (56, 26, 1, 3, 1),
    "kin_agiz": (60, 26, 2, 1, 3),
    "bilek": (70, 26, 5, 2, 5),
    "cizme": (90, 26, 5, 2, 5),
    **omuzluk_yerleri(70, 34),             # omuz, lam1 (70, 45); lam2 / kanat kullanılmıyor
}
P = PARCALAR


def sac_kizil(img, yer, tohum, uc_sivri=False):
    """Kızıl saç: aşağı akan lifli şeritler (dört sütunda bir açık, bir koyu; dört satırda bir kayar), uç satırında sivri
    tutamlar."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, y1 - y0 - 1)
                serit = (x - x0 + (y - y0) // 4) % 4
                renk = KIZIL_SAC_A if serit == 0 else (KIZIL_SAC_K if serit == 2 and (y - y0) % 3 else KIZIL_SAC)
                img.putpixel((x, y), golge(renk, isik_ * (1.04 - 0.16 * t) * (1 + r.uniform(-0.02, 0.02))))
            if uc_sivri and y1 - y0 >= 3 and (x - x0) % 2 == 1:
                img.putpixel((x, y1 - 1), (0, 0, 0, 0))
    for yz in ("ust", "alt"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                img.putpixel((x, y), golge(KIZIL_SAC if yz == "ust" else KIZIL_SAC_K, 1.05 if (x + y) % 3 else 0.88))


def deri(img, yer, renk=DERI, tohum=0, dikis=None):
    metal_boya(img, yer, renk, tohum=tohum, parlama=0.1, alt_kenar=0.6)
    if dikis:
        for yz in ("on", "arka", "sag", "sol"):
            yuz_boya(img, yer, yz, lambda i, j, w, h: golge(dikis, 1.0) if h > 2 and j in (0, h - 1) and i % 2 == 0 else None)


def zirh():
    img = yeni(128, 64)
    # Saç: tepe kabuğu (ortadan ayrık), perçemler, arka kütle ve ucu
    sac_kizil(img, P["sac_tepe"], 1)
    yuz_boya(img, P["sac_tepe"], "ust", lambda i, j, w, h: golge(KIZIL_SAC_K, 0.9) if i == w // 2 else None)
    sac_kizil(img, P["percem"], 2, uc_sivri=False)
    sac_kizil(img, P["percem_sol"], 3, uc_sivri=False)
    sac_kizil(img, P["sac"], 4)
    sac_kizil(img, P["sac_uc"], 5, uc_sivri=True)
    # Kemer: kızıl deri, altın perçin; toka altın
    deri(img, P["kemer"], KIZIL, tohum=6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(ALTIN, 1.1) if j == 0 and i % 4 == 2 else None)
    metal_boya(img, P["toka"], ALTIN, tohum=7, parlama=0.25)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(KIZIL_K, 1.0) if i == 1 and j == 1 else None)
    # Çapraz kayışlar: kızıl deri, ortada (göğüs kesişmesi) altın halka
    for ad in ("kayis_sag", "kayis_sol"):
        for yz, isik_ in YAN_ISIK.items():
            yuz_boya(img, P[ad], yz, lambda i, j, w, h, isik_=isik_: golge(ALTIN, 1.1) if j in (5, 6) else
                     golge(KIZIL, isik_ * (1.05 if j % 3 else 0.85)))
        for yz in ("ust", "alt"):
            boya(img, yuz(*P[ad], yz), KIZIL_K)
    # Kalça kınları: kara deri, kızıl dikiş; yedek hançer sapı kızıl, ağız altın
    deri(img, P["kin"], DERI, tohum=8)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kin"], yz, lambda i, j, w, h: golge(KIZIL, 0.9) if j % 2 == 0 and i == 0 else None)
    for yz, isik_ in YAN_ISIK.items():
        yuz_boya(img, P["kin_sap"], yz, lambda i, j, w, h, isik_=isik_: golge(ALTIN if j == 0 else KIZIL, isik_ * (1.1 if j == 0 else 0.95)))
    for yz in ("ust", "alt"):
        boya(img, yuz(*P["kin_sap"], yz), ALTIN)
    metal_boya(img, P["kin_agiz"], ALTIN, tohum=9, parlama=0.25)
    # Bilek kaftanı, çizme ağzı, omuzluk: kara deri, kızıl dikiş / kenar
    deri(img, P["bilek"], DERI, tohum=10, dikis=KIZIL)
    deri(img, P["cizme"], DERI, tohum=11)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["cizme"], yz, lambda i, j, w, h: golge(DERI_A, 1.1) if j == 0 else None)
    metal_boya(img, P["omuz"], DERI, tohum=12, parlama=0.12, trim=KIZIL)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["omuz"], yz, lambda i, j, w, h: golge(KIZIL, 0.85) if j == 1 and i % 2 == 0 else None)
    deri(img, P["lam1"], DERI_A, tohum=13)
    kaydet(img, "hancer_dansci")


# --- Hançer -----------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (kabza altta, uç +Y, eksen x = z = 8)
HANCER = [
    ("topuz", 6.5, -5.5, 7, 3, 2, 2, 0, 24),
    ("kabza", 7, -3.5, 7, 2, 5, 2, 10, 24),
    ("siper", 4.5, 1.5, 7, 7, 1, 2, 0, 18),
    ("siper_uc_sag", 4, 2.5, 6.5, 1, 1, 2, 18, 18),
    ("siper_uc_sol", 11, 2.5, 6.5, 1, 1, 2, 18, 18),
    ("namlu1", 6.5, 2.5, 7.5, 3, 5, 1, 0, 0),
    ("namlu2", 7, 7.5, 7.5, 2, 4, 1, 8, 0),
    ("uc", 7.5, 11.5, 7.5, 1, 2, 1, 14, 0),
]


def _kyer(ad):
    for k in HANCER:
        if k[0] == ad:
            return k[7], k[8], k[4], k[5], k[6]
    raise KeyError(ad)


def hancer():
    doku = yeni(64, 64)
    r = random.Random(53)
    PARLAK = (248, 250, 255)
    # Namlu: kenar sütunları parlak ağız, ortada kızıl kan oluğu (namlu1'de), uca doğru açılır
    for ad in ("namlu1", "namlu2"):
        for yz in ("on", "arka"):
            x0, y0, x1, y1 = yuz(*_kyer(ad), yz)
            for x in range(x0, x1):
                for y in range(y0, y1):
                    kenar = x in (x0, x1 - 1)
                    olu = ad == "namlu1" and x == x0 + 1 and y > y0
                    renk = golge(KIZIL, 0.95) if olu else golge(PARLAK if kenar else CELIK, (1.05 if kenar else 0.9) * (1 + r.uniform(-0.03, 0.03)))
                    doku.putpixel((x, y), renk)
        for yz in ("sag", "sol", "ust", "alt"):
            boya(doku, yuz(*_kyer(ad), yz), golge(PARLAK, 0.95))
    metal_kutu(doku, _kyer("uc"), PARLAK, r, isik=1.0)
    for ad in ("siper", "siper_uc_sag", "topuz"):
        metal_kutu(doku, _kyer(ad), ALTIN, r, isik=1.08, parlama=0.24)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = yuz(*_kyer("topuz"), yz)
        doku.putpixel((x0 + 1, y0 + 1), golge(KIZIL_K, 1.0))   # halka topuzun deliği
    # Kabza: kızıl deri sargı (yatay şerit)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_kyer("kabza"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                doku.putpixel((x, y), golge(KIZIL if (y - y0) % 2 else KIZIL_K, 1.05 if x == x0 else 0.95))
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_kyer("kabza"), yz), KIZIL_K)
    kutular = [k[1:] for k in HANCER]
    silah("hancer_dansci", kutular, doku, tutus=TUTUS)
    silah("hancer_dansci_sol", kutular, doku, tutus=TUTUS_TERS)


# Tutuş: kabza ortası y = −1 → üçüncü şahıs y = −1 + 5,5. Ters tutuş: namlu yumruğun altından kolun doğrultusunda (x −90; kol
# kalkınca hedefe saplar), kabza yumrukta (x 180 / geriye yatık denendi: kabza yumruktan taştı); birinci şahısta ikisi de küçük ve ekranın kenarında.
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
    hancer()

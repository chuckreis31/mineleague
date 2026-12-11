"""Saçma Haydut: saç, gür sakal, puro, çapraz fişek kemeri, kemer, omuz yaması, eldiven ağzı ve çizme ağzı ek parçaları
(client/model/sampiyon/SacmaHaydutModeli, 128x64) ve elde çifte namlulu kısa av tüfeği (silah("sacma_haydut")). Renkler skinle
aynı aile (araclar/skin/sacma_haydut.py): pas rengi deri, koyu kahve, pirinç fişek, kirli krem, kara demir.

Tasarım (özgün): kısa geriye taranmış koyu saç, çene boyu gür sakal, ağzın kenarında puro (yanan ucu turuncu); göğüste
sağ omuzdan sol kalçaya inen kalın deri fişek kemeri (pirinç fişek sırası, arkada da sürer); kalın kemer + demir toka; omuzda
pas rengi deri yama (dikişli); kalın deri eldiven ağzı; tozlu çizme ağzı.
Tüfek: yan yana iki kalın kara demir namlu (ağızda halka, ortada bilezik), iri demir mekanizma (perçin, pirinç kakma),
ceviz dipçik + kabza + namlu altı kundak, demir dip plakası, tetik korkuluğu, arpacık.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
PAS = (138, 80, 48)
PAS_A = (166, 100, 64)
PAS_K = (74, 42, 24)
KAHVE = (58, 36, 20)
KAHVE_K = (34, 20, 12)
PIRINC = (224, 176, 64)
PIRINC_K = (150, 108, 34)
SAC = (42, 32, 24)
SAC_K = (22, 16, 12)
SAKAL = (58, 42, 32)
CIZME = (74, 48, 32)
DEMIR = (60, 62, 70)
CEVIZ = (112, 66, 36)
CEVIZ_K = (70, 38, 20)
KOR = (255, 138, 32)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "sac": (0, 0, 9, 2, 9),
    "sakal": (36, 0, 8, 3, 1),
    "puro": (56, 0, 1, 1, 3),
    "kayis_on": (0, 12, 2, 16, 1),
    "kayis_arka": (8, 12, 2, 16, 1),
    **kemer_yerleri(0, 30),                 # kemer, toka (28, 30)
    "yama": (40, 12, 6, 2, 5),
    "eldiven": (40, 20, 5, 2, 5),
    "cizme": (64, 12, 5, 2, 5),
}
P = PARCALAR


def fisek_kemeri(img, yer, tohum):
    """Kalın deri kayış, boyunca pirinç fişek sırası (her 2 satırda bir), kenarlarda dikiş."""
    r = random.Random(tohum)
    u, v, w, h, d = yer
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                c = golge(KAHVE, isik_ * (1.0 + r.uniform(-0.06, 0.06)))
                if yz in ("on", "arka") and (y - y0) % 2 == 0 and 0 < (y - y0) < y1 - y0 - 1:
                    c = golge(PIRINC if (x - x0) == 0 else PIRINC_K, isik_ * 1.05)
                img.putpixel((x, y), c)
    boya(img, yuz(*yer, "ust"), golge(KAHVE_K, 1.0))
    boya(img, yuz(*yer, "alt"), golge(KAHVE_K, 0.9))


def zirh():
    img = yeni(128, 64)
    # Saç: koyu, geriye taranmış; sakal: gür, aşağı uçları açık; puro: kahve, ön ucu yanan kor
    sac_boya(img, P["sac"], SAC, SAC_K, tohum=1)
    yuz_boya(img, P["sac"], "ust", lambda i, j, w, h: golge(SAC, 1.0 + 0.14 * math.sin(j * 1.6 + i * 0.4)))
    sac_boya(img, P["sakal"], SAKAL, SAC_K, tohum=2)
    yuz_boya(img, P["sakal"], "on", lambda i, j, w, h: golge((106, 58, 42), 1.0) if j == 0 and 2 <= i <= 5 else None)  # ağız
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        boya(img, yuz(*P["puro"], yz), (106, 64, 32), lambda i, j: 0.9 + 0.1 * ((i + j) % 2))
    yuz_boya(img, P["puro"], "on", lambda i, j, w, h: golge(KOR, 1.0))
    for yz in ("sag", "sol", "ust", "alt"):   # ön uca yakın kor halkası
        yuz_boya(img, P["puro"], yz, lambda i, j, w, h: golge((90, 80, 76), 1.0) if (i == 0 if yz in ("sag", "sol") else j == 0) else None)
    # Fişek kemeri (önde ve arkada)
    fisek_kemeri(img, P["kayis_on"], 3)
    fisek_kemeri(img, P["kayis_arka"], 4)
    # Kemer: koyu deri, demir toka
    metal_boya(img, P["kemer"], KAHVE, tohum=5, parlama=0.06, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(PIRINC_K, 0.9) if j == 1 and i % 3 == 1 else None)
    metal_boya(img, P["toka"], DEMIR, tohum=6, parlama=0.3)
    # Omuz yaması: pas rengi deri, kenar dikişi
    kumas_boya(img, P["yama"], PAS, tohum=7, kivrim=2, kenar=None, ust_kenar=PAS_A)
    yuz_boya(img, P["yama"], "ust", lambda i, j, w, h: golge(PAS_K, 1.0) if (i in (0, w - 1) or j in (0, h - 1)) and (i + j) % 2 == 0 else
             golge(PAS, 1.0 + 0.08 * math.sin(i + j * 1.3)))
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["yama"], yz, lambda i, j, w, h: golge(PAS_K, 1.0) if j == h - 1 else None)
    # Eldiven ağzı: kalın koyu pas deri, üstte açık kenar
    kumas_boya(img, P["eldiven"], PAS_K, tohum=8, kivrim=2, kenar=None, ust_kenar=PAS)
    # Çizme ağzı: tozlu kahve, toz lekeleri
    metal_boya(img, P["cizme"], CIZME, tohum=9, parlama=0.06, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["cizme"], yz, lambda i, j, w, h: golge((150, 120, 90), 0.9) if (i * 3 + j) % 5 == 0 else None)
    kaydet(img, "sacma_haydut")


# --- Tüfek ---------------------------------------------------------------------------------------------------------------
# Eşya uzayı, y yukarı; dik modellenir (dipçik altta, namlu +Y, kabza x = z = 8). Nişan alırken eşyanın −X yüzü yukarı bakar
# (arpacık −X'te), +X aşağı (kabza, kundak); namlular z'de yan yana (6..8, 8..10). (ad, x, y, z, w, h, d)
TUFEK = [
    ("dipcik", 4, -9, 6.5, 3.5, 8, 3),
    ("dip", 3.6, -10, 6.3, 4.4, 1, 3.4),
    ("kabza", 7, -2, 7, 2, 4, 2),
    ("govde", 3.5, -1.5, 6, 4, 6, 4),
    ("namlu_sol", 3.5, 4.5, 6, 2, 13, 2),
    ("namlu_sag", 3.5, 4.5, 8, 2, 13, 2),
    ("kundak", 5.5, 4.5, 6.5, 2, 7, 3),
    ("bilezik", 3.3, 11, 5.8, 2.4, 1, 4.4),
    ("agiz", 3.2, 16.5, 5.8, 2.6, 1.2, 4.4),
    ("tetik", 7.5, 1, 7.6, 1, 1.5, 0.8),
    ("arpacik", 2.9, 15.5, 7.7, 0.6, 0.6, 0.6),
]


def _yerlestir(kutular, en):
    u = v = raf = 0
    out = []
    for ad, x, y, z, w, h, d in kutular:
        gw, gh = 2 * (math.ceil(w) + math.ceil(d)), math.ceil(d) + math.ceil(h)
        if u + gw > en:
            u, v, raf = 0, v + raf, 0
        out.append((ad, x, y, z, w, h, d, u, v))
        u += gw
        raf = max(raf, gh)
    return out


def ahsap(doku, yer, r):
    """Ceviz: boyuna dalgalı damar, yan yüzlerde ışık."""
    u, v, w, h, d = yer
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                dalga = math.sin((y - y0) * 0.7 + (x - x0) * 1.9 + r.uniform(0, 0.4))
                c = golge(CEVIZ_K, isik_ * 1.05) if dalga > 0.8 else golge(CEVIZ, isik_ * (1.0 + 0.1 * dalga))
                doku.putpixel((x, y), c)
    boya(doku, yuz(*yer, "ust"), golge(CEVIZ, 1.15))
    boya(doku, yuz(*yer, "alt"), golge(CEVIZ_K, 0.9))


def tufek():
    doku = yeni(64, 64)
    kutular = _yerlestir(TUFEK, 64)
    r = random.Random(29)
    for ad, x, y, z, w, h, d, u, v in kutular:
        yer = (u, v, math.ceil(w), math.ceil(h), math.ceil(d))
        if ad in ("dipcik", "kabza", "kundak"):
            ahsap(doku, yer, r)
            if ad == "kabza":   # kesik çizgili tutamak
                for yz in ("sag", "sol"):
                    x0, y0, x1, y1 = yuz(*yer, yz)
                    for yy in range(y0 + 1, y1 - 1, 2):
                        for xx in range(x0, x1):
                            doku.putpixel((xx, yy), golge(CEVIZ_K, 0.8))
        elif ad.startswith("namlu"):
            metal_kutu(doku, yer, DEMIR, r, isik=1.0, parlama=0.2)
            for yz in ("sag", "sol", "on", "arka"):     # dövme demir: koyu halkalar, kenarda parlak çizgi
                x0, y0, x1, y1 = yuz(*yer, yz)
                for yy in range(y0, y1):
                    doku.putpixel((x0, yy), golge(DEMIR, 1.5 if (yy - y0) % 4 else 1.1))
            boya(doku, yuz(*yer, "ust"), (14, 14, 16))   # namlu deliği
        elif ad == "govde":
            metal_kutu(doku, yer, DEMIR, r, isik=1.05, parlama=0.25)
            for yz in ("sag", "sol"):        # pirinç kakma ve perçin
                x0, y0, x1, y1 = yuz(*yer, yz)
                for xx in range(x0, x1):
                    doku.putpixel((xx, y0 + 1), golge(PIRINC, 1.0))
                doku.putpixel((x0 + 1, y1 - 2), golge(PIRINC, 1.3))
                doku.putpixel((x1 - 2, y1 - 2), golge(PIRINC, 1.3))
        elif ad == "arpacik":
            metal_kutu(doku, yer, PIRINC, r, isik=1.2, parlama=0.3)
        else:
            metal_kutu(doku, yer, DEMIR, r, isik=0.95, parlama=0.2)
            if ad == "agiz":
                x0, y0, x1, y1 = yuz(*yer, "ust")
                for xx in range(x0, x1):
                    for yy in range(y0, y1):
                        if xx in (x0, x1 - 1) or yy in (y0, y1 - 1) or (yy - y0) == (y1 - y0) // 2:
                            continue
                        doku.putpixel((xx, yy), (14, 14, 16))
    silah("sacma_haydut", [k[1:] for k in kutular], doku, tutus=TUTUS)


# Tutuş (serif_nisanci.py → TUTUS gibi): el kabzada (y ≈ 0 → translation 5,5). Birinci şahısta namlu ekranın içine, sağ altta.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [-70, 90, 0], "translation": [3.0, -2.0, -3.0], "scale": [0.45, 0.45, 0.45]},
    "firstperson_lefthand": {"rotation": [-70, 90, 0], "translation": [3.0, -2.0, -3.0], "scale": [0.45, 0.45, 0.45]},
}


def uret():
    zirh()
    tufek()

"""Ring Patronu: yarı-canavar yumruk dövüşçüsünün ek parçaları (client/model/sampiyon/RingPatronuModeli, 128x64) ve elde altın
muşta (silah("ring_patronu") sağda, silah("ring_patronu_sol") solda; aynı model ve doku). Renkler skinle aynı aile
(araclar/skin/ring_patronu.py): kızıl saç, esmer ten, kum rengi kürk, koyu deri kemer, altın toka ve muşta, keten sargı.

Tasarım (özgün): arkaya taranmış kızıl saç kabuğu, önde kalkık perçem (açık kızıl uçlar), ensede kısa saç; iki yanda
tüylü uçlu sivri kulak (yarı-canavar); omuzlara taşan kum rengi kürk yaka; geniş koyu deri kemer, ortada kabartmalı altın
toka (yumruk kabartması); önkollarda keten sargı (çapraz katlar, eklemde aşınma); çizme ağzında deri bağ; dört halkalı,
kabartmalı altın muşta.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
SAC = (176, 64, 42)
SAC_K = (106, 32, 20)
SAC_A = (220, 104, 70)
TEN = (200, 138, 98)
TEN_K = (154, 100, 68)
KURK = (216, 176, 128)
KURK_K = (150, 112, 70)
DERI = (70, 44, 30)
DERI_K = (40, 24, 16)
ALTIN = (255, 196, 64)
ALTIN_K = (176, 120, 30)
KETEN = (232, 220, 192)
KETEN_K = (164, 146, 112)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "sac": (0, 0, 9, 2, 9),
    "percem": (36, 0, 6, 2, 3),
    "ense": (56, 0, 9, 5, 1),
    "kulak": (78, 0, 1, 3, 2),
    "yaka": (0, 12, 10, 3, 6),
    "kemer": (0, 22, 9, 2, 5),
    "toka": (32, 12, 3, 3, 1),
    "sargi": (30, 22, 5, 5, 5),
    "cizme_bag": (52, 22, 5, 2, 5),
}
P = PARCALAR
YANLAR = ("on", "arka", "sag", "sol")


def sac_kabugu(img, yer, tohum=0):
    """Arkaya taranmış saç: önden arkaya akan lifler (sütun başına ton, üç pikselde bir koyu çizgi), üst yüz parlak tarak izi."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                c = SAC_K if (x + (y - y0)) % 3 == 0 else SAC
                img.putpixel((x, y), golge(c, isik_ * (1 + r.uniform(-0.05, 0.05))))
    for yz in ("ust", "alt"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                if yz == "alt":
                    img.putpixel((x, y), golge(SAC_K, 0.8))
                else:
                    # tarak izi: önden arkaya (y boyunca) düz çizgiler, ortası parlak
                    i = x - x0
                    c = SAC_A if i in (3, 5) else SAC_K if i % 2 == 0 else SAC
                    img.putpixel((x, y), golge(c, 1.08 - 0.03 * abs(i - 4) + r.uniform(-0.03, 0.03)))


def zirh():
    img = yeni(128, 64)
    # Saç kabuğu, perçem (uçları açık kızıl), ense
    sac_kabugu(img, P["sac"], tohum=1)
    sac_kabugu(img, P["percem"], tohum=2)
    for yz in ("on", "sag", "sol"):
        yuz_boya(img, P["percem"], yz, lambda i, j, w, h: golge(SAC_A, 1.05) if j == 0 else None)
    sac_kabugu(img, P["ense"], tohum=3)
    yuz_boya(img, P["ense"], "arka", lambda i, j, w, h: golge(SAC_K, 0.85) if j == h - 1 and i % 2 == 0 else None)
    # Kulaklar: ten, uçta kızıl tüy, iç yüz koyu
    for yz in YANLAR + ("ust", "alt"):
        yuz_boya(img, P["kulak"], yz, lambda i, j, w, h, yz=yz: golge(SAC if j == 0 or yz == "ust" else TEN_K if yz in ("on", "sol") else TEN, 1.0))
    # Kürk yaka: kum rengi tutamlar, uçları açık, alt kenar yırtık
    kurk_boya(img, P["yaka"], KURK, tohum=4, uc_saydam=True, alt_koyu=0.35, uc_renk=(244, 222, 180))
    # Kemer: koyu deri, üst-alt kenar dikişli, yanlarda pirinç perçin
    u, v, w, h, d = P["kemer"]
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        deri_serit(img, x0, y0, x1 - x0, y1 - y0, list(range(y1 - y0)))
        if yz in ("sag", "sol"):
            img.putpixel((x0 + (x1 - x0) // 2, y0), golge(ALTIN, 0.95))
    for yz in ("ust", "alt"):
        boya(img, yuz(u, v, w, h, d, yz), golge(DERI_K, 0.9))
    # Toka: altın, ortada yumruk kabartması (koyu çerçeve, açık eklemler)
    metal_boya(img, P["toka"], ALTIN, tohum=5, parlama=0.3, alt_kenar=0.6)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(ALTIN_K, 0.9) if j == 2 else golge((255, 240, 180), 1.0) if (i, j) == (1, 0) else None)
    # Kol sargısı: keten, çapraz katlar, eklemde aşınmış, üst kenarda deri bağ
    u, v, w, h, d = P["sargi"]
    r = random.Random(6)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                i, j = x - x0, y - y0
                faz = (i + j) % 3
                c = golge(KETEN if faz else KETEN_K, isik_ * (1.06 - 0.03 * j) * (1 + r.uniform(-0.04, 0.04)))
                if j == 0:
                    c = golge(DERI, isik_ * 1.1)
                if r.random() < 0.06:
                    c = golge(KETEN_K, isik_ * 0.9)
                img.putpixel((x, y), c)
    boya(img, yuz(u, v, w, h, d, "ust"), golge(DERI, 0.9))
    x0, y0, x1, y1 = yuz(u, v, w, h, d, "alt")
    for x in range(x0, x1):
        for y in range(y0, y1):
            img.putpixel((x, y), golge(KETEN_K, 0.8 + 0.1 * ((x + y) % 2)))
    # Çizme bağı: deri kayış, önde pirinç halka
    u, v, w, h, d = P["cizme_bag"]
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        deri_serit(img, x0, y0, x1 - x0, y1 - y0, list(range(y1 - y0)), dikis=False)
    yuz_boya(img, P["cizme_bag"], "on", lambda i, j, w, h: golge(ALTIN, 0.95) if i == w // 2 else None)
    for yz in ("ust", "alt"):
        boya(img, yuz(u, v, w, h, d, yz), golge(DERI_K, 0.85))
    kaydet(img, "ring_patronu")


# --- Muşta -----------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, dik modelleme (tutuş ekseni +Y); yumruğun eklemleri boyunca dört halka.
MUSTA = [
    ("avuc", 7.5, -2.2, 7, 1, 5, 2, 0, 0),
    ("halka1", 6.5, -2.2, 6.5, 3, 1, 3, 8, 0),
    ("halka2", 6.5, -0.9, 6.5, 3, 1, 3, 8, 0),
    ("halka3", 6.5, 0.4, 6.5, 3, 1, 3, 8, 0),
    ("halka4", 6.5, 1.7, 6.5, 3, 1, 3, 8, 0),
    ("kabarti", 6, -2.1, 7.5, 1, 5, 1, 0, 10),
]


def _myer(ad):
    for k in MUSTA:
        if k[0] == ad:
            return k[7], k[8], k[4], k[5], k[6]
    raise KeyError(ad)


def musta():
    doku = yeni(32, 32)
    r = random.Random(67)
    metal_kutu(doku, _myer("avuc"), ALTIN_K, r, isik=1.0, parlama=0.2)
    metal_kutu(doku, _myer("halka1"), ALTIN, r, isik=1.1, parlama=0.3)
    metal_kutu(doku, _myer("kabarti"), ALTIN, r, isik=1.15, parlama=0.35)
    kutular = [k[1:] for k in MUSTA]
    silah("ring_patronu", kutular, doku, tutus=TUTUS)
    silah("ring_patronu_sol", kutular, doku, tutus=TUTUS)


# Tutuş: muşta ortası y = 0 → üçüncü şahıs y = 0 + 5,5 (yumruğun içinde, halkalar eklemlerin üstünde); birinci şahısta küçük,
# ekranın kenarında.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.0, 0.6], "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 5.0, 0.6], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, 80, -20], "translation": [1.6, 3.0, 1.13], "scale": [0.6, 0.6, 0.6]},
    "firstperson_lefthand": {"rotation": [0, 80, -20], "translation": [1.6, 3.0, 1.13], "scale": [0.6, 0.6, 0.6]},
}


def uret():
    zirh()
    musta()

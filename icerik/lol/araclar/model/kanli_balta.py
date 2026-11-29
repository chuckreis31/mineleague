"""Kanlı Balta: kara zırh ek parçaları (client/model/sampiyon/KanliBaltaModeli, 128x64) ve elde dev balta
(silah("kanli_balta")). Renkler skinle aynı aile (araclar/skin/kanli_balta.py): kara çelik, koyu kızıl, çelik diken.

Tasarım (özgün): başı açık savaş lordu (gri şakaklar, yara izi skinde). Dikenli kara omuzluklar (her omuzda bir büyük, üç
küçük diken), kızıl kırık-balta armalı kara göğüs plakası, kızıl kenarlı kara kemer ve diken tokası, önde zincir-plaka
peştamal, sırtta geniş kızıl pelerin (yırtık alt kenar), kara dirseklik / dikenli bileklik, uyluk plakası, dizlik.
Balta: zincir sarılı uzun kara sap, demir halkalar, sivri dip; iki boynuzlu (hilal) geniş ağız, ağızda kızıl kanal ve
parlak bilenmiş kenar, arkada kanca diken, tepede sivri uç.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
KARA = (62, 58, 74)              # kara çelik (yan yüzler oyunda gölgelenir: taban biraz açık)
KARA_K = (40, 36, 48)
CELIK = (176, 178, 190)          # diken, ağız
KIZIL = (156, 24, 32)
KIZIL_K = (96, 14, 22)
KIZIL_A = (206, 52, 52)
DERI = (70, 44, 34)
SAP = (52, 40, 36)               # balta sapı (kara meşe)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    **gogus_yerleri(0, 0),                 # gogus, amblem (20, 0)
    **kemer_yerleri(0, 8),                 # kemer, toka (28, 8)
    **pelerin_yerleri(0, 16, 10, 15),      # pelerin 10x15
    **pestamal_yerleri(28, 16, 6, 8),      # etek 6x8
    "omuz": (44, 0, 7, 4, 7),              # omuzluk kubbesi (InsanParcalari.omuzluk, lam = 1, kanatsız)
    "lam1": (44, 11, 6, 2, 6),
    "diken_b": (72, 0, 2, 5, 2),           # büyük diken tabanı
    "diken_b_uc": (80, 0, 1, 3, 1),
    "diken_k": (84, 0, 2, 3, 2),           # küçük diken tabanı
    "diken_k_uc": (92, 0, 1, 2, 1),
    **kol_zirhi_yerleri(44, 20),           # dirsek, bilek (64, 20)
    "bilek_diken": (96, 0, 1, 2, 3),       # bilekliğin dış yanında yüzgeç diken
    **bacak_zirhi_yerleri(84, 20),         # dizlik, uyluk (84, 26)
}
P = PARCALAR


def kara_metal(img, yer, tohum, **k):
    k.setdefault("parlama", 0.2)
    metal_boya(img, yer, KARA, tohum=tohum, **k)


def zirh():
    img = yeni(128, 64)
    # Göğüs plakası: kara çelik, ortada kızıl kırık-balta arması (iki eğik kol + ortada dikey çizgi), alt kenar kızıl
    kara_metal(img, P["gogus"], 1, parlama=0.22, trim=KIZIL_K)

    def arma(i, j, w, h):
        orta = (w - 1) / 2
        if j >= h - 2:
            return None
        if abs(i - orta) < 0.6 and 1 <= j <= 5:
            return golge(KIZIL_A if j == 1 else KIZIL, 1.0)
        if 1 <= j <= 3 and abs(abs(i - orta) - (j + 0.5)) < 0.6:   # yukarı açılan V (balta boynuzları)
            return golge(KIZIL, 1.05 - 0.08 * j)
        return None
    yuz_boya(img, P["gogus"], "on", arma)
    # Amblem: kızıl taşlı kara kalkan
    kara_metal(img, P["amblem"], 2, parlama=0.3)
    yuz_boya(img, P["amblem"], "on", lambda i, j, w, h: (golge(KIZIL_A, 1.1) if j == 1 else golge(KIZIL, 0.9)) if i == 1 and j in (1, 2) else None)
    # Kemer: koyu deri, kızıl dikiş; toka diken biçimli çelik
    metal_boya(img, P["kemer"], DERI, tohum=3, parlama=0.06, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(KIZIL, 0.95) if j == 0 and i % 2 == 0 else None)
    metal_boya(img, P["toka"], CELIK, tohum=4, parlama=0.3)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(KIZIL_A, 1.0) if i == 1 and j == 1 else None)
    # Pelerin: dış (arka) zengin kızıl, kıvrımlı; iç (ön) koyu kızıl; alt kenar yırtık (saydam dişler)
    kumas_boya(img, P["pelerin"], KIZIL, tohum=5, kivrim=3, kenar=KIZIL_K, ust_kenar=KARA)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(KIZIL_K, 0.85 + 0.12 * math.sin(i * 1.9)))
    for yz in ("on", "arka"):
        yuz_boya(img, P["pelerin"], yz, lambda i, j, w, h: (0, 0, 0, 0) if (j == h - 1 and i % 3 != 1) or (j == h - 2 and i % 5 == 2) else None)
    # Peştamal: kara zincir-plaka (yatay lam şeritleri), kızıl alt kenar
    kara_metal(img, P["etek"], 6, parlama=0.12, trim=KIZIL)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["etek"], yz, lambda i, j, w, h: golge(KARA, 0.62) if j % 2 == 1 and j < h - 2 else None)
    # Omuzluk: kara çelik kubbe (kızıl alt kenar, çelik perçin), altında koyu lam
    kara_metal(img, P["omuz"], 7, parlama=0.26, trim=KIZIL, percin=CELIK)
    kara_metal(img, P["lam1"], 8, parlama=0.16, alt_kenar=0.5, trim=KIZIL_K)
    # Dikenler
    diken_boya(img, P["diken_b"], False, 9)
    diken_boya(img, P["diken_b_uc"], True, 10)
    diken_boya(img, P["diken_k"], False, 11)
    diken_boya(img, P["diken_k_uc"], True, 12)
    diken_boya(img, P["bilek_diken"], False, 13)
    # Dirseklik (kara, perçinli), bileklik (kara + kızıl şerit)
    kara_metal(img, P["dirsek"], 14, parlama=0.22, percin=CELIK)
    kara_metal(img, P["bilek"], 15, parlama=0.2, trim=KIZIL)
    # Dizlik ve uyluk plakası
    kara_metal(img, P["dizlik"], 16, parlama=0.28)
    yuz_boya(img, P["dizlik"], "on", lambda i, j, w, h: golge(KIZIL_A, 1.0) if i == 1 and j == 1 else None)
    kara_metal(img, P["uyluk"], 17, parlama=0.16, trim=KIZIL_K)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, P["uyluk"], yz, lambda i, j, w, h: golge(KARA, 0.6) if j == 1 else None)
    kaydet(img, "kanli_balta")


# --- Balta ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dip altta, ağız üstte, sap ekseni x = z = 8).
# Ağız −x yanında (vuruşta öne gelen yan; kontak sayfasından doğrulandı), kanca diken +x yanında.
BALTA = [
    ("sap", 7, -12, 7, 2, 38, 2, 0, 0),
    ("topuz", 6.5, -14, 6.5, 3, 2, 3, 8, 0),
    ("dip", 7.5, -16, 7.5, 1, 2, 1, 8, 5),
    ("halka", 6.5, 3, 6.5, 3, 1, 3, 12, 5),
    ("halka2", 6.5, 13, 6.5, 3, 1, 3, 12, 5),
    ("yuva", 6, 16, 6.5, 4, 9, 3, 8, 9),
    ("agiz_ic", 3, 17, 7.5, 3, 8, 1, 24, 0),
    ("agiz_dis", 0, 14, 7.5, 3, 15, 1, 24, 10),
    ("boynuz_ust", -1, 26, 7.5, 2, 4, 1, 32, 0),
    ("boynuz_alt", -1, 12, 7.5, 2, 4, 1, 32, 5),
    ("kanca", 10, 19, 7.5, 3, 3, 1, 40, 0),
    ("kanca_uc", 13, 20, 7.5, 2, 1, 1, 40, 4),
    ("tepe", 7.5, 25, 7.5, 1, 5, 1, 40, 6),
]


def _b(ad):
    for k in BALTA:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _byer(ad):
    _, x, y, z, w, h, d, u, v = _b(ad)
    return (u, v, w, h, d)


def _byuz(ad, yz):
    return yuz(*_byer(ad), yz)


def balta():
    doku = yeni(64, 64)
    r = random.Random(18)
    PARLAK = (236, 240, 248)
    # Sap: kara meşe, üstte ve altta deri-zincir sarım (çapraz çelik halkalar), ortası çıplak tahta (lif)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _byuz("sap", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                j = y - y0                       # 0 = üst (ağız ucu)
                alt = y1 - 1 - y                 # 0 = dip
                if 4 <= alt <= 14:               # tutuş: deri sarım + çapraz çelik tel
                    tel = (x - x0 + j) % 3 == 0
                    c = golge(CELIK, 0.75) if tel else golge(DERI, 1.05 - 0.2 * ((x - x0) % 2))
                elif j <= 12:                    # ağız altı: kızıl sarım (kan kanalı ipi)
                    c = golge(KIZIL_K if (j + x - x0) % 2 else KIZIL, 1.0)
                else:
                    c = golge(SAP, (1.05 if (x - x0) == 0 else 0.92) * (1 + 0.08 * math.sin(j * 0.9 + x)))
                doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, _byuz("sap", yz), golge(SAP, 0.8))
    # Topuz, dip, halkalar, yuva: kara çelik
    for ad in ("topuz", "halka", "yuva"):
        metal_kutu(doku, _byer(ad), KARA, r, isik=1.15, parlama=0.25)
    metal_kutu(doku, _byer("dip"), CELIK, r, isik=1.0)
    for yz in ("on", "arka"):   # yuvada kızıl perçin sırası
        x0, y0, x1, y1 = _byuz("yuva", yz)
        for y in range(y0 + 1, y1 - 1, 3):
            doku.putpixel((x0 + 1, y), golge(KIZIL_A, 1.0))
            doku.putpixel((x1 - 2, y), golge(KIZIL_A, 1.0))
    # Ağız (geniş yüzler on/arka): kökte kara, dışa doğru çelik; en dış sütun parlak bilenmiş kenar; ortada kızıl kanal
    def agiz(ad, dis_sutun):
        for yz in ("on", "arka"):
            x0, y0, x1, y1 = _byuz(ad, yz)
            w = x1 - x0
            for x in range(x0, x1):
                for y in range(y0, y1):
                    # eşya modelinde kuzey (on) yüzün u başı +x (sap yanı), güney (arka) yüzünki −x (dış); i = 0 dış sütun
                    i = (w - 1 - (x - x0)) if yz == "on" else (x - x0)
                    disa = 1 - i / max(1, w - 1) if dis_sutun else 0.3 * (1 - i / max(1, w - 1))
                    renk = karistir(golge(KARA, 1.05), golge(CELIK, 1.0), min(1, disa * 1.2))
                    t = (y - y0) / max(1, y1 - y0 - 1)
                    oran = (1.08 - 0.18 * t) * (1 + r.uniform(-0.03, 0.03))
                    c = golge(renk, oran)
                    if dis_sutun and i == 0:
                        c = golge(PARLAK, 1.0 - 0.1 * t)
                    doku.putpixel((x, y), c)
        for yz in ("sag", "sol", "ust", "alt"):
            x0, y0, x1, y1 = _byuz(ad, yz)
            boya(doku, (x0, y0, x1, y1), golge(PARLAK if yz in ("sag", "ust", "alt") else KARA, 0.92))
    agiz("agiz_ic", False)
    agiz("agiz_dis", True)
    for yz in ("on", "arka"):   # kızıl kan kanalı: iç ağızda ortadan geçen yay
        x0, y0, x1, y1 = _byuz("agiz_ic", yz)
        for y in range(y0 + 2, y1 - 2):
            doku.putpixel((x0 + 1, y), golge(KIZIL, 1.0 if (y - y0) % 3 else 1.25))
        x0, y0, x1, y1 = _byuz("agiz_dis", yz)
        xi = x0 if yz == "on" else x1 - 1          # dış ağzın sap yanı
        for y in range(y0 + 3, y1 - 3):
            doku.putpixel((xi, y), golge(KIZIL_K, 1.1))
    for ad in ("boynuz_ust", "boynuz_alt"):
        metal_kutu(doku, _byer(ad), CELIK, r, isik=1.05, parlama=0.2)
        for yz in ("on", "arka"):
            x0, y0, x1, y1 = _byuz(ad, yz)
            for y in range(y0, y1):
                doku.putpixel((x1 - 1 if yz == "on" else x0, y), golge(PARLAK, 1.0))
    # Kanca diken ve tepe: kara çelik kökten parlak uca
    for ad in ("kanca", "kanca_uc", "tepe"):
        metal_kutu(doku, _byer(ad), KARA if ad == "kanca" else CELIK, r, isik=1.1, parlama=0.2)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _byuz("tepe", yz)
        doku.putpixel((x0, y0), golge(PARLAK, 1.0))
        doku.putpixel((x0, y0 + 1), golge(PARLAK, 0.92))
    kutular = [k[1:] for k in BALTA]
    silah("kanli_balta", kutular, doku, tutus=TUTUS)


# Tutuş: TUTUS_DIK temel; el sapın tutuş sarımında (y ≈ 1 → translation 6,5). Birinci şahısta balta ekranın sağ altında,
# ağız sağ üstte, nişangâhtan uzak.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 6.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 6.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    zirh()
    balta()

"""Ölümsüz Komutan: diriltilmiş dev generalin ek parçaları (client/model/sampiyon/OlumsuzKomutanModeli, 128x128) ve elde dev
balta (silah("olumsuz_komutan")). Renkler skinle aynı aile (araclar/skin/olumsuz_komutan.py): paslı kara demir, kurumuş kan
kızılı, kemik, kızıl göz ışığı, ruh yeşili.

Tasarım (özgün): bütün başı örten çatlak kapalı miğfer (kızıl parlayan göz yarığı, alından çeneye inen çatlak), önde demir
çene kafesi, tepede sırt, yanlardan çıkıp yukarı kıvrılan iki kemik boynuz; göğüste perçinli paslı zırh ve ortasında
yarıktan sızan yeşil ruh ışığı, kafatası tokalı kemer, zincirli plaka peştamal, sırtta uzun yırtık kızıl pelerin; kat kat
paslı omuzluk ve üstünde kemik dikenler, dirseklik, bileklik, uyluk plakası, dizlik, demir çizme. Diriliş (görünüş bayrağı):
miğferin ve omuzların üstünde yeşil ruh alevi, göğüste büyüyen ruh ışığı.
Balta: uzun kara sap (kemik halkalı tutuş), dipte sivri uç; çok geniş, kare ağızlı paslı cellat baltası (çentikli kenar,
yeşil oyma), arkada kanca, tepede sivri uç.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
DEMIR = (98, 86, 80)             # paslı kara demir
DEMIR_K = (60, 50, 46)
PAS = (138, 64, 40)
PAS_A = (172, 92, 56)
KIZIL = (110, 26, 20)            # kurumuş kan kızılı (pelerin)
KIZIL_K = (66, 14, 12)
KEMIK = (232, 220, 192)
KEMIK_K = (150, 132, 100)
GOZ = (255, 48, 32)
RUH = (110, 255, 150)
RUH_K = (30, 170, 80)
RUH_A = (220, 255, 230)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "migfer": (0, 0, 9, 9, 9),
    "cene_kafes": (36, 0, 7, 3, 1),
    "tepe": (52, 0, 1, 2, 8),
    "boynuz": (70, 0, 3, 5, 3),
    "boynuz_uc": (82, 0, 2, 4, 2),
    "alev": (90, 0, 6, 5, 4),              # diriliş: ruh alevi (miğfer ve omuz aynı yeri paylaşır)
    "gogus": (0, 18, 9, 9, 6),
    "ruh": (32, 18, 3, 3, 1),
    "ruh_buyuk": (40, 18, 5, 5, 1),        # diriliş: büyüyen ruh ışığı
    "kemer": (52, 18, 10, 2, 7),
    "toka": (86, 18, 3, 3, 1),
    **pestamal_yerleri(94, 18, 8, 7),      # etek
    **pelerin_yerleri(0, 34, 11, 17),
    **omuzluk_yerleri(24, 34),             # omuz, lam1, lam2 (kanat kullanılmaz)
    "kemik_diken": (52, 34, 2, 4, 2),
    "kemik_diken_uc": (60, 34, 1, 3, 1),
    **kol_zirhi_yerleri(64, 34),           # dirsek, bilek
    **bacak_zirhi_yerleri(104, 34),        # dizlik, uyluk
    "cizme": (0, 52, 5, 3, 5),
}
del PARCALAR["kanat"]
P = PARCALAR


def pas_metal(img, yer, tohum, parlama=0.18, percin=True, trim=None):
    """Paslı demir: metal ışığı, üstüne pas lekeleri (alt kenarda yoğun, yüzeyde seyrek)."""
    metal_boya(img, yer, DEMIR, tohum=tohum, parlama=parlama, alt_kenar=0.55, percin=(150, 140, 130) if percin else None, trim=trim)
    r = random.Random(tohum + 100)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, yer, yz, lambda i, j, w, h: (golge(PAS, 0.9 + 0.2 * r.random()) if (j == h - 1 and r.random() < 0.5) or r.random() < 0.025 else None))


def alev_boya(img, yer, tohum):
    """Ruh alevi: yan yüzlerde alttan yukarı sivrilen dilimler (saydam aralıklı), kökü açık, ucu koyu yeşil."""
    r = random.Random(tohum)
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        x0, y0, x1, y1 = yuz(*yer, yz)
        fw, fh = x1 - x0, y1 - y0
        tepe = [r.randint(0, max(0, fh - 2)) for _ in range(fw)]
        for x in range(x0, x1):
            for y in range(y0, y1):
                i, j = x - x0, y - y0
                if yz in ("ust", "alt"):
                    c = golge(RUH, 1.0) if (i + j) % 2 == 0 else (0, 0, 0, 0)
                elif j < tepe[i]:
                    c = (0, 0, 0, 0)
                else:
                    t = (j - tepe[i]) / max(1, fh - 1 - tepe[i])
                    c = karistir(RUH_K, RUH_A, t)
                    c = golge(c, 1.0)
                img.putpixel((x, y), c)
        img.putpixel((x0, y1 - 1), golge(RUH_A, 1.0))


def zirh():
    img = yeni(128, 128)
    # Miğfer: paslı demir, kızıl göz yarığı, alından çeneye çatlak
    pas_metal(img, P["migfer"], 1, parlama=0.22, percin=False)

    def migfer_on(i, j, w, h):
        if j == 4 and 1 <= i <= 7:
            return golge(GOZ, 1.15) if i in (2, 3, 5, 6) else golge((30, 8, 6), 1.0)
        if j in (3, 5) and 1 <= i <= 7:
            return golge(DEMIR_K, 0.75)
        if (i, j) in ((5, 0), (5, 1), (4, 2), (4, 3), (3, 6), (3, 7), (2, 8)):
            return golge((20, 14, 12), 1.0)
        return None
    yuz_boya(img, P["migfer"], "on", migfer_on)
    for yz in ("sag", "sol"):
        yuz_boya(img, P["migfer"], yz, lambda i, j, w, h: golge(DEMIR_K, 0.8) if j == 4 else None)
    yuz_boya(img, P["migfer"], "ust", lambda i, j, w, h: golge((20, 14, 12), 1.0) if (i, j) in ((5, 2), (5, 3), (6, 4), (4, 6)) else None)
    # Çene kafesi: dikey demir çubuklar, arası karanlık
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        yuz_boya(img, P["cene_kafes"], yz, lambda i, j, w, h: golge(DEMIR, 1.15 - 0.1 * j) if i % 2 == 0 or yz != "on" else golge((18, 10, 8), 1.0))
    pas_metal(img, P["tepe"], 2, parlama=0.3, percin=False)
    # Boynuzlar: kemik, kökü koyu, ucu açık; halkalı
    diken_boya(img, P["boynuz"], False, 3, uc_renk=KEMIK, kok_renk=KEMIK_K)
    diken_boya(img, P["boynuz_uc"], True, 4, uc_renk=(250, 244, 226), kok_renk=KEMIK)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["boynuz"], yz, lambda i, j, w, h: golge(KEMIK_K, 0.85) if j % 2 == 1 else None)
    alev_boya(img, P["alev"], 5)
    # Göğüs zırhı: paslı plakalar (yatay ek yerleri), ortada dikey yarık (ruh ışığının sızdığı)
    pas_metal(img, P["gogus"], 6, parlama=0.2)

    def gogus_on(i, j, w, h):
        if i == 4 and 1 <= j <= 6:
            return golge(RUH_K, 1.0) if j % 2 else golge(RUH, 0.9)
        if j in (4, 7):
            return golge(DEMIR_K, 0.8)
        return None
    yuz_boya(img, P["gogus"], "on", gogus_on)
    for yz in ("arka", "sag", "sol"):
        yuz_boya(img, P["gogus"], yz, lambda i, j, w, h: golge(DEMIR_K, 0.8) if j in (4, 7) else None)
    # Ruh ışığı: parlak yeşil, ortası beyazımsı
    for ad in ("ruh", "ruh_buyuk"):
        for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge(RUH_A if abs(i - (w - 1) / 2) + abs(j - (h - 1) / 2) < 1.1 else (RUH if abs(i - (w - 1) / 2) + abs(j - (h - 1) / 2) < 2.2 else RUH_K), 1.0))
    # Kemer: koyu deri; toka: kemik kafatası
    metal_boya(img, P["kemer"], (58, 40, 32), tohum=7, parlama=0.05, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(DEMIR, 1.1) if j == 0 and i % 3 == 0 else None)

    def kafatasi(i, j, w, h):
        if j == 1 and i in (0, 2):
            return golge((20, 14, 12), 1.0)
        if j == 2 and i == 1:
            return golge(KEMIK_K, 0.8)
        return golge(KEMIK, 1.05 - 0.08 * j)
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        yuz_boya(img, P["toka"], yz, kafatasi if yz == "on" else (lambda i, j, w, h: golge(KEMIK_K, 1.0)))
    # Peştamal: zincir plaka (paslı), kızıl alt kenar
    pas_metal(img, P["etek"], 8, parlama=0.1, percin=False, trim=KIZIL)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["etek"], yz, lambda i, j, w, h: golge(DEMIR_K, 0.7) if j % 2 == 1 and j < h - 2 else None)
    # Pelerin: kurumuş kan kızılı, kıvrımlı, alt kenar ve yanları yırtık (saydam dişler), birkaç delik
    kumas_boya(img, P["pelerin"], KIZIL, tohum=9, kivrim=3, kenar=KIZIL_K, ust_kenar=DEMIR)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(KIZIL_K, 0.85 + 0.1 * math.sin(i * 1.7)))
    r = random.Random(10)
    delikler = {(2, 9), (8, 12), (5, 14)}
    for yz in ("on", "arka"):
        yuz_boya(img, P["pelerin"], yz, lambda i, j, w, h: (0, 0, 0, 0) if (j >= h - 3 and (i * 7 + j * 3) % 5 < (j - (h - 4))) or (i, j) in delikler else None)
    # Omuzluk: kat kat paslı demir; kemik dikenler
    pas_metal(img, P["omuz"], 11, parlama=0.26, trim=KIZIL_K)
    pas_metal(img, P["lam1"], 12, parlama=0.14, percin=False)
    pas_metal(img, P["lam2"], 13, parlama=0.12, percin=False)
    diken_boya(img, P["kemik_diken"], False, 14, uc_renk=KEMIK, kok_renk=KEMIK_K)
    diken_boya(img, P["kemik_diken_uc"], True, 15, uc_renk=(250, 244, 226), kok_renk=KEMIK)
    # Kol ve bacak zırhı, çizme
    pas_metal(img, P["dirsek"], 16, parlama=0.22)
    pas_metal(img, P["bilek"], 17, parlama=0.2, trim=KIZIL_K)
    pas_metal(img, P["dizlik"], 18, parlama=0.28, percin=False)
    pas_metal(img, P["uyluk"], 19, parlama=0.16, percin=False)
    pas_metal(img, P["cizme"], 20, parlama=0.14, percin=False)
    kaydet(img, "olumsuz_komutan")


# --- Balta ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dip altta, ağız üstte, sap ekseni x = z = 8).
# Ağız −x yanında (vuruşta öne gelen yan), kanca +x yanında.
BALTA = [
    ("sap", 7, -12, 7, 2, 34, 2, 0, 0),
    ("dip", 7.5, -15, 7.5, 1, 3, 1, 8, 0),
    ("topuz", 6.5, -13, 6.5, 3, 1, 3, 8, 4),
    ("yuva", 6, 12, 6.5, 4, 11, 3, 20, 0),
    ("agiz", -1, 10, 7.5, 7, 16, 1, 0, 36),
    ("kenar", -2, 9, 7.5, 1, 18, 1, 16, 36),
    ("kanca", 10, 15, 7, 4, 3, 2, 34, 0),
    ("kanca_uc", 14, 16, 7.5, 2, 1, 1, 34, 5),
    ("tepe", 7.5, 23, 7.5, 1, 5, 1, 46, 0),
]


def _b(ad):
    for k in BALTA:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _byer(ad):
    _, x, y, z, w, h, d, u, v = _b(ad)
    return (u, v, w, h, d)


def balta():
    doku = yeni(64, 64)
    r = random.Random(61)
    SAP = (46, 36, 34)
    PARLAK = (214, 210, 200)
    # Sap: kara ağaç, tutuşta kemik halkalar, ağız altında kızıl sargı
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_byer("sap"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                j = y - y0
                alt = y1 - 1 - y
                if 3 <= alt <= 14:
                    c = golge(KEMIK if alt % 3 == 0 else (90, 70, 56), 1.0 if x == x0 else 0.9)
                elif j <= 10:
                    c = golge(KIZIL if (j + x) % 2 else KIZIL_K, 1.0)
                else:
                    c = golge(SAP, (1.08 if x == x0 else 0.92) * (1 + 0.08 * math.sin(j * 0.8 + x)))
                doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_byer("sap"), yz), golge(SAP, 0.8))
    for ad in ("dip", "tepe"):
        metal_kutu(doku, _byer(ad), DEMIR, r, isik=1.15, parlama=0.25)
    metal_kutu(doku, _byer("topuz"), KEMIK, r, isik=1.0, parlama=0.1)
    metal_kutu(doku, _byer("yuva"), DEMIR, r, isik=1.1, parlama=0.22)
    for yz in ("on", "arka"):   # yuvada kemik perçin
        x0, y0, x1, y1 = yuz(*_byer("yuva"), yz)
        for y in range(y0 + 1, y1 - 1, 3):
            doku.putpixel((x0 + 1, y), golge(KEMIK, 1.0))
    # Ağız: paslı demir, ortada yeşil oyma çizgisi, dış kenara doğru açılır; kenar bilenmiş, çentikli (saydam)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = yuz(*_byer("agiz"), yz)
        w = x1 - x0
        for x in range(x0, x1):
            for y in range(y0, y1):
                i = (w - 1 - (x - x0)) if yz == "on" else (x - x0)     # 0 = dış sütun
                j = y - y0
                disa = 1 - i / max(1, w - 1)
                c = golge(karistir(DEMIR_K, DEMIR, 0.4 + 0.6 * disa), (1.05 - 0.15 * j / 16) * (1 + r.uniform(-0.04, 0.04)))
                if r.random() < 0.12:
                    c = golge(PAS, 0.95)
                if i == 3 and 3 <= j <= 12 and j % 3 != 0:
                    c = golge(RUH, 0.9)
                doku.putpixel((x, y), c)
    for yz in ("sag", "sol", "ust", "alt"):
        boya(doku, yuz(*_byer("agiz"), yz), golge(DEMIR, 0.85))
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        yuz_boya(doku, _byer("kenar"), yz, lambda i, j, w, h: (0, 0, 0, 0) if (yz in ("on", "arka", "sag") and j in (5, 6, 12)) else golge(PARLAK, 1.0 - 0.012 * j))
    for ad in ("kanca", "kanca_uc"):
        metal_kutu(doku, _byer(ad), DEMIR, r, isik=1.1, parlama=0.2)
    silah("olumsuz_komutan", [k[1:] for k in BALTA], doku, tutus=TUTUS)


# Tutuş: TUTUS_DIK temel; el kemik halkalı tutuşta (y ≈ −3; ölçülen: el eşya y ≈ 8,5 − translation → 11,5).
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 11.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 11.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.4, 0.4, 0.4]},
}


def uret():
    zirh()
    balta()

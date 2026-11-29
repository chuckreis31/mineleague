"""Roketçi: saç kabuğu ve dikenleri, gözlük, atkı, fişek kemerleri, sol bilekte şok bobini, roketatar (sırtta / omuzda)
ve sırttaki makineli ek parçaları (client/model/sampiyon/RoketciModeli, 128x64); elde makineli (silah("roketci")). Renkler
skinle aynı aile (araclar/skin/roketci.py): pembe, camgöbeği, turuncu, kömür grisi, pirinç.

Tasarım (özgün): dik dikenli pembe saç (uçları açık), alında kalın bantlı iki camgöbeği camlı gözlük; turuncu örgü atkı,
önde iki ucu sarkar; göğüste çapraz, sarı fişekli deri kemer; pembe fişekli bel kemeri; sol bilekte bakır bobinli şok
aleti. Roketatar: kömür grisi tüp, iki pembe bilezik ve elle boyanmış camgöbeği zikzak, turuncu-siyah çizgili savaş başlığı,
pembe uç, pembe kanatçıklar, turuncu ağızlı egzoz. Makineli: mor-gri gövde, pembe-sarı tehlike çizgisi, dört namlulu demet
(pirinç bilezikler), yanda pembe fişek tamburu, üstte tutamak.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
PEMBE = (238, 84, 172)
PEMBE_K = (150, 36, 104)
PEMBE_A = (255, 160, 214)
CAM = (84, 232, 250)
TURUNCU = (255, 150, 56)
TURUNCU_K = (196, 92, 24)
KOMUR = (58, 60, 74)
KOMUR_K = (30, 30, 40)
MORGRI = (96, 84, 120)
DERI = (96, 62, 40)
SARI = (246, 206, 84)
PIRINC = (204, 156, 76)
BAKIR = (200, 110, 60)
CELIK = (70, 74, 88)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "kabuk": (0, 0, 9, 3, 9),
    "diken_b": (36, 0, 2, 5, 2),
    "diken_k": (44, 0, 2, 3, 2),
    "gozluk": (52, 0, 9, 2, 9),
    "cam": (88, 0, 3, 3, 1),
    "atki": (0, 12, 9, 2, 5),
    "atki_uc": (28, 12, 2, 6, 1),
    "atki_uc2": (36, 12, 2, 4, 1),
    "fisek": (42, 12, 2, 14, 1),
    **kemer_yerleri(0, 27),                # kemer, toka (28, 27)
    "tup": (48, 12, 4, 4, 14),
    "burun": (84, 12, 5, 5, 3),
    "uc": (100, 12, 3, 3, 2),
    "egzoz": (110, 12, 5, 5, 1),
    "kanat": (84, 20, 1, 3, 3),
    "kabza": (92, 20, 1, 4, 2),
    "nisangah": (98, 20, 1, 2, 2),
    "mak_govde": (0, 35, 4, 5, 8),
    "mak_namlu": (24, 35, 3, 3, 8),
    "bobin": (46, 35, 5, 3, 5),
    "yayici": (66, 35, 2, 2, 1),
}
P = PARCALAR


def sac(img, yer, tohum, uc_yukari=True):
    """Pembe saç: boyuna lifler (üç sütunda bir koyu), uca doğru açılır; uç yüzü en açık."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fh = y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, fh - 1)          # 0 = üst (dikenin ucu)
                oran = isik_ * ((1.25 - 0.45 * t) if uc_yukari else (1.0 - 0.15 * t))
                c = PEMBE_K if (x - x0 + y // 2) % 3 == 0 else PEMBE
                img.putpixel((x, y), golge(c, oran * (1 + r.uniform(-0.04, 0.04))))
    boya(img, yuz(u, v, w, h, d, "ust"), golge(PEMBE_A, 1.0))
    boya(img, yuz(u, v, w, h, d, "alt"), golge(PEMBE_K, 0.8))


def zirh():
    img = yeni(128, 64)
    # Saç kabuğu ve dikenler
    sac(img, P["kabuk"], 1, uc_yukari=False)
    yuz_boya(img, P["kabuk"], "ust", lambda i, j, w, h: golge(PEMBE_A if (i * 3 + j * 5) % 7 == 0 else PEMBE, 1.1 - 0.03 * abs(i - 4)))
    sac(img, P["diken_b"], 2)
    sac(img, P["diken_k"], 3)
    # Gözlük: kalın kahve deri bant (dikiş), çerçeve pirinç, cam camgöbeği (köşede parıltı)
    metal_boya(img, P["gozluk"], DERI, tohum=4, parlama=0.1, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["gozluk"], yz, lambda i, j, w, h: golge(PIRINC, 0.9) if j == 0 and i % 3 == 1 else None)
    metal_boya(img, P["cam"], PIRINC, tohum=5, parlama=0.3)
    yuz_boya(img, P["cam"], "on", lambda i, j, w, h: golge((235, 255, 255), 1.0) if (i, j) == (0, 0) else
             (golge(PIRINC, 1.0) if i in (0, w - 1) or j in (0, h - 1) else golge(CAM, 1.05)))
    yuz_boya(img, P["cam"], "on", lambda i, j, w, h: golge(CAM, 1.2) if (i, j) == (1, 1) else None)
    # Atkı: turuncu örgü (yatay ilmek satırları), uçlarda püskül
    for ad in ("atki", "atki_uc", "atki_uc2"):
        kumas_boya(img, P[ad], TURUNCU, tohum=6, kivrim=2, kenar=None)
        for yz in ("on", "arka", "sag", "sol"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge(TURUNCU_K, 0.95) if (j + i) % 2 == 0 and j % 2 == 1 else None)
    for ad in ("atki_uc", "atki_uc2"):
        for yz in ("on", "arka"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: (golge(PEMBE, 1.0) if i % 2 == 0 else (0, 0, 0, 0)) if j == h - 1 else None)
    # Fişek kemeri: deri kayış, ön yüzde sarı fişekler (pirinç kovan, kırmızı uç)
    metal_boya(img, P["fisek"], DERI, tohum=7, parlama=0.06)
    yuz_boya(img, P["fisek"], "on", lambda i, j, w, h: golge(SARI, 1.1 - 0.2 * i) if j % 2 == 0 and 0 < j < h - 1 else golge(DERI, 0.8))
    # Bel kemeri: pembe deri, sarı fişek sırası; toka kafatası değil, yıldırım işaretli kare pirinç
    metal_boya(img, P["kemer"], PEMBE_K, tohum=8, parlama=0.1, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(SARI, 1.05) if j == 0 and i % 2 == 1 else None)
    metal_boya(img, P["toka"], PIRINC, tohum=9, parlama=0.3)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(CAM, 1.0) if (i, j) in ((2, 0), (1, 1), (0, 2)) else None)
    # Roketatar tüpü: kömür grisi, iki pembe bilezik, yanlarda camgöbeği zikzak, egzoz tarafı is lekeli
    metal_boya(img, P["tup"], KOMUR, tohum=10, parlama=0.22)
    for yz in ("on", "arka", "sag", "sol"):    # tüpün yan yüzleri: boy 14 (−z → +z), bileziklerde pembe şerit
        yuz_boya(img, P["tup"], yz, lambda i, j, w, h: golge(PEMBE, 1.05) if i in (2, 3, 10) else None)
    for yz in ("sag", "sol"):
        yuz_boya(img, P["tup"], yz, lambda i, j, w, h: golge(CAM, 1.1) if 4 < i < 10 and j == (1 if (i % 4) < 2 else 2) else None)
    for yz in ("ust", "alt"):
        yuz_boya(img, P["tup"], yz, lambda i, j, w, h: golge(PEMBE, 1.05) if j in (2, 3, 10) else
                 (golge(CAM, 1.1) if 4 < j < 10 and i == (1 if (j % 4) < 2 else 2) else None))
    # Savaş başlığı: turuncu, siyah çapraz çizgiler; uç pembe
    metal_boya(img, P["burun"], TURUNCU, tohum=11, parlama=0.28)
    for yz in ("ust", "alt", "sag", "sol"):
        yuz_boya(img, P["burun"], yz, lambda i, j, w, h: golge(KOMUR_K, 1.0) if (i + j) % 4 == 0 else None)
    metal_boya(img, P["uc"], PEMBE, tohum=12, parlama=0.35)
    # Egzoz: kömür halka, ortada turuncu-kor ağız
    metal_boya(img, P["egzoz"], KOMUR_K, tohum=13, parlama=0.15)
    yuz_boya(img, P["egzoz"], "arka", lambda i, j, w, h: golge(TURUNCU, 1.1 if (i, j) == (2, 2) else 0.8) if 1 <= i <= 3 and 1 <= j <= 3 else None)
    metal_boya(img, P["kanat"], PEMBE, tohum=14, parlama=0.25)
    metal_boya(img, P["kabza"], KOMUR_K, tohum=15, parlama=0.1)
    metal_boya(img, P["nisangah"], PIRINC, tohum=16, parlama=0.3)
    yuz_boya(img, P["nisangah"], "on", lambda i, j, w, h: golge(CAM, 1.2))
    # Sırttaki makineli: mor-gri gövde, pembe-sarı tehlike şeridi; namlu demeti çelik
    metal_boya(img, P["mak_govde"], MORGRI, tohum=17, parlama=0.22)
    for yz in ("sag", "sol", "ust", "alt"):
        yuz_boya(img, P["mak_govde"], yz, lambda i, j, w, h: golge(SARI if (i + j) % 4 < 2 else PEMBE, 1.0) if (i if yz in ("sag", "sol") else j) in (5, 6) else None)
    metal_boya(img, P["mak_namlu"], CELIK, tohum=18, parlama=0.25)
    yuz_boya(img, P["mak_namlu"], "on", lambda i, j, w, h: (20, 20, 26) if (i + j) % 2 == 0 else golge(CELIK, 1.2))
    for yz in ("sag", "sol", "ust", "alt"):
        yuz_boya(img, P["mak_namlu"], yz, lambda i, j, w, h: golge(PIRINC, 1.05) if (i if yz in ("sag", "sol") else j) in (1, 6) else None)
    # Şok bobini: bakır sarım (yatay şeritler), camgöbeği yayıcı
    metal_boya(img, P["bobin"], BAKIR, tohum=19, parlama=0.3)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["bobin"], yz, lambda i, j, w, h: golge(BAKIR, 0.7) if j == 1 else None)
    metal_boya(img, P["yayici"], CAM, tohum=20, parlama=0.4)
    yuz_boya(img, P["yayici"], "on", lambda i, j, w, h: golge((235, 255, 255), 1.0) if (i, j) == (0, 0) else golge(CAM, 1.15))
    kaydet(img, "roketci")


# --- Makineli ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dip altta, namlular +Y). Tutarken −X üst (tutamak),
# +X alt (kabza x = z = 8), +Z dış yan (tambur).
MAKINELI = [
    ("govde", 1, -8, 5, 6, 12, 6, 0, 0),
    ("kabza", 7, -3, 7, 2, 4, 2, 24, 0),
    ("dip", 2, -10, 6, 4, 2, 4, 32, 0),
    ("namlu", 2, 4, 6, 4, 16, 4, 0, 18),
    ("halka", 1.5, 7, 5.5, 5, 1, 5, 24, 6),
    ("halka2", 1.5, 17, 5.5, 5, 1, 5, 24, 6),
    ("agiz", 1.5, 20, 5.5, 5, 2, 5, 16, 18),
    ("sap", -1, -5, 7.5, 1, 7, 1, 44, 6),
    ("sap_ayak", 0, -5, 7.5, 1, 1, 1, 48, 0),
    ("sap_ayak2", 0, 1, 7.5, 1, 1, 1, 48, 0),
    ("tambur", 2, -6, 11, 5, 6, 3, 16, 25),
]


def _m(ad):
    for k in MAKINELI:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _myer(ad):
    _, x, y, z, w, h, d, u, v = _m(ad)
    return (u, v, w, h, d)


def _myuz(ad, yz):
    return yuz(*_myer(ad), yz)


def makineli():
    doku = yeni(64, 64)
    r = random.Random(12)
    metal_kutu(doku, _myer("govde"), MORGRI, r, isik=1.0, parlama=0.25)
    for yz in ("sag", "sol", "on", "arka"):    # gövdede pembe-sarı tehlike şeridi ve perçinler
        x0, y0, x1, y1 = _myuz("govde", yz)
        for x in range(x0, x1):
            for y in (y0 + 7, y0 + 8):
                doku.putpixel((x, y), golge(SARI if (x + y) % 4 < 2 else PEMBE, 1.0))
        for (x, y) in ((x0 + 1, y0 + 1), (x1 - 2, y0 + 1), (x0 + 1, y1 - 2), (x1 - 2, y1 - 2)):
            doku.putpixel((x, y), golge(PIRINC, 1.2))
    for yz in ("on", "arka"):                  # yanlarda pembe yıldırım
        x0, y0, x1, y1 = _myuz("govde", yz)
        for (i, j) in ((3, 1), (2, 2), (3, 3), (2, 4), (3, 4), (2, 5)):
            doku.putpixel((x0 + i, y0 + j), golge(PEMBE_A, 1.0))
    metal_kutu(doku, _myer("kabza"), KOMUR_K, r, isik=1.0, parlama=0.1)
    metal_kutu(doku, _myer("dip"), KOMUR, r, isik=0.9, parlama=0.15)
    metal_kutu(doku, _myer("namlu"), CELIK, r, isik=1.05, parlama=0.2)
    for yz in ("sag", "sol", "on", "arka"):    # dört namlunun arası koyu oluk
        x0, y0, x1, y1 = _myuz("namlu", yz)
        for y in range(y0, y1):
            doku.putpixel((x0 + 1, y), golge(CELIK, 0.6))
            doku.putpixel((x0 + 2, y), golge(CELIK, 1.35))
    metal_kutu(doku, _myer("halka"), PIRINC, r, isik=1.1, parlama=0.3)
    metal_kutu(doku, _myer("agiz"), KOMUR, r, isik=0.9, parlama=0.2)
    x0, y0, x1, y1 = _myuz("agiz", "ust")       # dört namlu ağzı
    boya(doku, (x0, y0, x1, y1), golge(KOMUR, 1.1))
    for (i, j) in ((1, 1), (3, 1), (1, 3), (3, 3)):
        doku.putpixel((x0 + i, y0 + j), (14, 14, 18))
    for ad in ("sap", "sap_ayak"):
        metal_kutu(doku, _myer(ad), KOMUR_K, r, isik=1.1, parlama=0.15)
    metal_kutu(doku, _myer("tambur"), PEMBE, r, isik=1.0, parlama=0.3)
    for yz in ("sag", "sol", "on", "arka", "ust", "alt"):   # tambur: koyu çerçeve, ortada pirinç fişek sırası
        x0, y0, x1, y1 = _myuz("tambur", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                if x in (x0, x1 - 1) or y in (y0, y1 - 1):
                    doku.putpixel((x, y), golge(PEMBE_K, 0.9))
                elif yz in ("sag", "sol") and (y - y0) % 2 == 1:
                    doku.putpixel((x, y), golge(SARI, 1.1 if x == x0 + 1 else 0.85))
    kutular = [k[1:] for k in MAKINELI]
    silah("roketci", kutular, doku, tutus=TUTUS)


# Tutuş: el kabzada (y ≈ −1 → translation 4,5). Birinci şahısta namlular ekranın içine, sağ altta.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 4.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 4.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [-75, 90, 0], "translation": [3.0, -2.5, -2.5], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [-75, 90, 0], "translation": [3.0, -2.5, -2.5], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    zirh()
    makineli()

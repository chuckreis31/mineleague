"""Deli Hekim: dev cüsseli kaçık hekimin ek parçaları (client/model/sampiyon/DeliHekimModeli, 128x64) ve elde paslı kemik
testeresi (silah("deli_hekim")). Renkler skinle aynı aile (araclar/skin/deli_hekim.py): solgun zeytin ten, kirli krem önlük,
yeşil-kahve lekeler, mor-gri lastik, pirinç gözlük, zehir yeşili iksir.

Tasarım (özgün): kel kafada deri kayışlı gözlük: bir gözde iri yuvarlak büyüteç camı, öbüründe küçük kare cam; öne taşan alt
çene ve kocaman dişler; omuzlarla boyun arasında şişkin kas; gövdeyi saran lekeli krem önlük ve dizlere inen önlük eteği,
kemerde iki şırınga; sırtta iki yeşil iksir tüpü (pirinç kapaklı) ve tutma kayışı; şişkin pazılar (mor damarlı ten), dirseğe
çıkan mor-gri lastik eldivenler, lastik çizme.
Testere: kemik sarılı sap, kafatası topuz, demir siper; geniş paslı satır ağzı, öne bakan kenarda testere dişleri, arkada
kalın sırt, ağızda delik ve kurumuş yeşil leke.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
TEN = (168, 176, 136)
TEN_K = (126, 134, 100)
DAMAR = (122, 96, 150)
ONLUK = (224, 220, 204)
ONLUK_K = (176, 170, 150)
LEKE = (122, 150, 70)
LEKE_K = (110, 84, 52)
LASTIK = (92, 82, 112)
LASTIK_K = (58, 50, 74)
PIRINC = (196, 156, 72)
CAM = (210, 240, 220)
CAM_K = (120, 170, 150)
IKSIR = (112, 232, 72)
IKSIR_K = (40, 140, 40)
DERI = (90, 58, 40)
DIS = (240, 232, 206)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "bant": (0, 0, 9, 1, 9),               # gözlük kayışı (kafayı saran halka)
    "buyuk_cam": (36, 0, 4, 4, 1),
    "kucuk_cam": (46, 0, 3, 2, 1),
    "cene": (54, 0, 8, 3, 1),              # öne taşan alt çene + dişler
    "onluk": (0, 10, 9, 11, 5),
    "kambur": (28, 10, 10, 2, 4),          # boyun-omuz kası
    "kemer": (56, 10, 10, 2, 6),
    "igne": (88, 10, 1, 3, 1),             # kemerde şırınga (ayna)
    **pestamal_yerleri(92, 10, 7, 9),      # etek: önlüğün alt kısmı
    "tup": (28, 16, 2, 7, 2),              # sırtta iksir tüpü (ayna)
    "tup_kapak": (36, 16, 3, 1, 3),        # üst / alt kapak (dördü aynı yeri paylaşır)
    "tup_kayis": (48, 18, 8, 2, 1),
    "pazu": (0, 26, 5, 6, 5),              # şişkin pazı (ayna)
    "eldiven": (20, 26, 5, 5, 5),
    "potin": (40, 26, 5, 3, 5),
}
P = PARCALAR


def leke_ser(img, yer, tohum, yuzler=("on", "arka", "sag", "sol"), oran=0.1):
    """Kurumuş leke: bir iki pikselden küçük kümeler (yeşil ya da kahve)."""
    r = random.Random(tohum)
    for yz in yuzler:
        x0, y0, x1, y1 = yuz(*yer, yz)
        for _ in range(max(1, int((x1 - x0) * (y1 - y0) * oran / 3))):
            x, y = r.randrange(x0, x1), r.randrange(y0, y1)
            renk = LEKE if r.random() < 0.6 else LEKE_K
            for dx, dy in ((0, 0), (1, 0), (0, 1)):
                if x + dx < x1 and y + dy < y1 and r.random() < 0.8:
                    img.putpixel((x + dx, y + dy), golge(renk, 0.95 + 0.1 * r.random()))


def zirh():
    img = yeni(128, 64)
    # Gözlük kayışı: kahve deri, perçin
    metal_boya(img, P["bant"], DERI, tohum=1, parlama=0.06, alt_kenar=0.7)
    for yz in ("sag", "sol"):
        yuz_boya(img, P["bant"], yz, lambda i, j, w, h: golge(PIRINC, 1.1) if i == 4 else None)
    # Büyük cam: kalın pirinç çerçeve, içi açık yeşilimsi büyüteç (parlak nokta); küçük cam: koyu
    metal_boya(img, P["buyuk_cam"], PIRINC, tohum=2, parlama=0.3)

    def buyuk(i, j, w, h):
        if i in (0, w - 1) or j in (0, h - 1):
            return golge(PIRINC, 1.05 if j == 0 else 0.9)
        if (i, j) == (1, 1):
            return golge((255, 255, 255), 1.0)
        if (i, j) == (2, 2):
            return golge((30, 40, 30), 1.0)      # büyümüş göz bebeği
        return golge(CAM, 1.0)
    yuz_boya(img, P["buyuk_cam"], "on", buyuk)
    metal_boya(img, P["kucuk_cam"], PIRINC, tohum=3, parlama=0.3)
    yuz_boya(img, P["kucuk_cam"], "on", lambda i, j, w, h: golge(CAM_K, 0.8) if i == 1 else golge(PIRINC, 0.95))
    # Alt çene: ten, üst satırda kocaman kare dişler
    metal_boya(img, P["cene"], TEN, tohum=4, parlama=0.05, alt_kenar=0.6)
    yuz_boya(img, P["cene"], "on", lambda i, j, w, h: (golge(DIS, 1.0) if i % 2 == 0 or i in (3, 4) else golge((40, 30, 30), 1.0)) if j == 0 else (golge(TEN_K, 0.9) if j == h - 1 else None))
    yuz_boya(img, P["cene"], "ust", lambda i, j, w, h: golge(DIS, 0.95))
    # Önlük: kirli krem kumaş, lekeler, önde iki cep çizgisi, yakada ten
    kumas_boya(img, P["onluk"], ONLUK, tohum=5, kivrim=4, kenar=None, ust_kenar=ONLUK_K)
    yuz_boya(img, P["onluk"], "on", lambda i, j, w, h: golge(ONLUK_K, 0.9) if (j == 7 and i in (1, 2, 3, 5, 6, 7)) or (i == 4 and j < 3) else None)
    leke_ser(img, P["onluk"], 6, oran=0.14)
    kumas_boya(img, P["kambur"], TEN, tohum=7, kivrim=5, kenar=None)
    yuz_boya(img, P["kambur"], "ust", lambda i, j, w, h: golge(TEN, 1.1 if 2 <= i <= 7 else 0.95))
    # Kemer: deri; şırınga: cam gövde yeşil iksir, metal iğne
    metal_boya(img, P["kemer"], DERI, tohum=8, parlama=0.06, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(PIRINC, 1.0) if j == 0 and i % 4 == 1 else None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["igne"], yz, lambda i, j, w, h: golge((200, 204, 210), 1.0) if j == 2 else golge(IKSIR if j == 1 else CAM, 1.0))
    boya(img, yuz(*P["igne"], "ust"), golge(CAM_K, 1.0))
    boya(img, yuz(*P["igne"], "alt"), golge((200, 204, 210), 1.0))
    # Önlük eteği: krem, alt kenar yıpranmış, lekeli
    kumas_boya(img, P["etek"], ONLUK, tohum=9, kivrim=3, kenar=ONLUK_K)
    leke_ser(img, P["etek"], 10, oran=0.16)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 3 == 1 else None)
    # İksir tüpleri: yeşil sıvı (yukarısı boş cam), kabarcık; pirinç kapak; deri kayış
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["tup"], yz, lambda i, j, w, h: golge(CAM, 0.9) if j < 2 else (golge((240, 255, 220), 1.0) if (i, j) in ((0, 3), (1, 5)) else golge(IKSIR if i == 0 else IKSIR_K, 1.05 - 0.04 * j)))
    for yz in ("ust", "alt"):
        boya(img, yuz(*P["tup"], yz), golge(IKSIR_K, 1.0))
    metal_boya(img, P["tup_kapak"], PIRINC, tohum=11, parlama=0.3)
    metal_boya(img, P["tup_kayis"], DERI, tohum=12, parlama=0.05, alt_kenar=0.7)
    # Pazı: solgun ten, kas ışığı, mor damarlar
    kumas_boya(img, P["pazu"], TEN, tohum=13, kivrim=5, kenar=None)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, P["pazu"], yz, lambda i, j, w, h: golge(DAMAR, 1.0) if (i * 2 + j) % 11 == 3 and j > 2 and yz == "on" else (golge(TEN, 1.12) if j in (1, 2) and 1 <= i <= 3 else None))
    yuz_boya(img, P["pazu"], "ust", lambda i, j, w, h: golge(TEN, 1.05))
    # Eldiven ve çizme: mor-gri lastik, parlak şerit, ağız kıvrık
    metal_boya(img, P["eldiven"], LASTIK, tohum=14, parlama=0.32, alt_kenar=0.6)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, P["eldiven"], yz, lambda i, j, w, h: golge(LASTIK, 1.3) if j == 0 else (golge(LASTIK_K, 0.9) if yz == "on" and j >= 3 and i % 2 == 1 else None))
    metal_boya(img, P["potin"], LASTIK_K, tohum=15, parlama=0.25, alt_kenar=0.6)
    kaydet(img, "deli_hekim")


# --- Testere ----------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (topuz altta, ağız üstte, sap ekseni x = z = 8).
# Ağız −x yanına uzanır (öne bakan kenar dişli), sırt +x yanında.
TESTERE = [
    ("sap", 7, -4, 7, 2, 8, 2, 0, 0),
    ("topuz", 6.5, -6, 6.5, 3, 2, 3, 8, 0),
    ("siper", 6, 4, 6.5, 4, 1, 3, 20, 0),
    ("agiz", 3, 5, 7.5, 7, 15, 1, 0, 10),
    ("dis", 2, 6, 7.5, 1, 13, 1, 16, 10),
    ("sirt", 10, 5, 7, 1, 15, 2, 20, 10),
]


def _t(ad):
    for k in TESTERE:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _tyer(ad):
    _, x, y, z, w, h, d, u, v = _t(ad)
    return (u, v, w, h, d)


def testere():
    doku = yeni(64, 64)
    r = random.Random(71)
    DEMIR = (128, 120, 116)
    PAS = (150, 84, 48)
    KEMIK = (226, 214, 186)
    # Sap: kemik, sargı çizgileri; topuz kafatası; siper koyu demir
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(doku, _tyer("sap"), yz, lambda i, j, w, h: golge(KEMIK, (1.05 if i == 0 else 0.92) * (0.82 if j % 3 == 2 else 1.0)))
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_tyer("sap"), yz), golge(KEMIK, 0.8))
    metal_kutu(doku, _tyer("topuz"), KEMIK, r, isik=1.05, parlama=0.1)
    yuz_boya(doku, _tyer("topuz"), "sag", lambda i, j, w, h: golge((40, 30, 26), 1.0) if j == 0 and i in (0, 2) else None)
    metal_kutu(doku, _tyer("siper"), (70, 66, 64), r, isik=1.1, parlama=0.2)
    # Ağız: paslı demir (geniş yüzler on / arka), kökte koyu, yukarı ve öne açılır; delik, yeşil leke
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = yuz(*_tyer("agiz"), yz)
        w = x1 - x0
        for x in range(x0, x1):
            for y in range(y0, y1):
                i = (w - 1 - (x - x0)) if yz == "on" else (x - x0)    # 0 = dış (dişli) sütun
                j = y - y0
                c = golge(DEMIR, (1.08 - 0.012 * j) * (1 - 0.04 * i) * (1 + r.uniform(-0.05, 0.05)))
                if r.random() < 0.2 or (j > 10 and r.random() < 0.3):
                    c = golge(PAS, 0.9 + 0.2 * r.random())
                if i == 0:
                    c = golge((200, 196, 192), 1.0)
                if (i, j) in ((4, 2), (5, 2), (4, 3), (5, 3)):
                    c = (0, 0, 0, 0)                                     # asma deliği
                if (i, j) in ((2, 7), (3, 8), (2, 9), (3, 10)):
                    c = golge(LEKE, 1.0)
                doku.putpixel((x, y), c)
    for yz in ("sag", "sol", "ust", "alt"):
        boya(doku, yuz(*_tyer("agiz"), yz), golge(DEMIR, 0.8))
    # Dişler: testere: her iki pikselde bir saydam
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        yuz_boya(doku, _tyer("dis"), yz, lambda i, j, w, h: (0, 0, 0, 0) if j % 2 == 1 and yz in ("on", "arka", "sag") else golge((210, 206, 200), 1.0))
    metal_kutu(doku, _tyer("sirt"), (84, 78, 76), r, isik=1.1, parlama=0.2)
    silah("deli_hekim", [k[1:] for k in TESTERE], doku, tutus=TUTUS)


# Tutuş: TUTUS_DIK temel; el kemik sapın ortasında (y ≈ 0; ölçülen: el eşya y ≈ 8,5 − translation → 8,5).
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 8.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 8.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 90, -22], "translation": [1.13, 1.2, 1.13], "scale": [0.6, 0.6, 0.6]},
    "firstperson_lefthand": {"rotation": [0, 90, -22], "translation": [1.13, 1.2, 1.13], "scale": [0.6, 0.6, 0.6]},
}


def uret():
    zirh()
    testere()

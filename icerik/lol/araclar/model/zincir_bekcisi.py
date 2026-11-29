"""Zincir Bekçisi: ek parçalar (client/model/sampiyon/ZincirBekcisiModeli, 128x64) ve sağ elde asılı yeşil fener
(silah("zincir_bekcisi"), 64x64).

Tasarım (özgün): önü açık derin kapüşon (koyu yeşil-kara yıpranmış kumaş, ön kenarda soluk yeşil şerit, ensede sarkan sivri
uç, alında gözleri gölgeleyen saçak), göğüste çapraz iki demir zincir, kemik tokalı deri kemer, sol kalçada zincir makarası
ve sarkan kancalı zincir, yırtık ön etek ve uzun yırtık cüppe, iki lamlı kara demir omuzluk (yeşil ışıklı yarık) ve iki
diken, yırtık cüppe yenleri, çizme ağzı. Fener: kara demir kapak ve taban, köşe çubukları arasında yeşil parlayan ruh
çekirdeği (içinde dönen soluk izler), altta sivri uç.
"""
import random

from _doku import *

KUMAS = (40, 50, 48)            # koyu yeşil-kara cüppe
KUMAS_KOYU = (22, 28, 28)
SOLUK = (92, 156, 120)          # yıpranmış yeşil şerit
DEMIR = (92, 98, 108)
DEMIR_KOYU = (54, 58, 66)
ISIK = (110, 255, 176)          # ruh yeşili
ISIK_KOYU = (30, 140, 90)
KEMIK = (214, 214, 192)
DERI = (58, 44, 36)

YER = {
    "kapusun": (0, 0, 9, 9, 9), "kapusun_ucu": (36, 0, 4, 4, 4), "sacak": (52, 0, 9, 1, 2),
    "zincir": (0, 18, 2, 14, 1), **kemer_yerleri(6, 18), **pestamal_yerleri(42, 18, 7, 11), **pelerin_yerleri(58, 18, 10, 16),
    "makara": (80, 18, 4, 4, 1), "sarkan": (90, 18, 1, 7, 1), "kanca": (94, 18, 1, 4, 2), "kanca_agzi": (100, 18, 1, 2, 3),
    **omuzluk_yerleri(0, 36), "yen": (40, 36, 5, 4, 5), "diken": (60, 36, 2, 3, 2), "diken_uc": (68, 36, 1, 3, 1),
    "cizme": (72, 36, 5, 2, 5),
}


def zincir_boya(img, yer, acik=DEMIR, koyu=DEMIR_KOYU):
    """Zincir halkaları: boy boyunca dönüşümlü halka (parlak üst kavis, koyu alt) ve halkalar arası koyu boşluk.
    (Demir Boynuz'daki zincir_boya ile aynı fikir; ortaklaşmaya aday.)"""
    u, v, w, h, d = yer
    for yz in ("on", "arka", "sag", "sol"):
        def f(i, j, fw, fh, yz=yz):
            faz = (j + (1 if yz in ("sag", "sol") else 0)) % 4
            if faz == 3:
                return golge(koyu, 0.45)
            if faz == 0:
                return golge(acik, 1.3)
            if fw >= 2:
                return golge(acik, 1.0 if i == 0 else 0.62) if faz == 1 else golge(koyu, 0.95 if i == 0 else 0.65)
            return golge(acik, 0.95 if faz == 1 else 0.7)
        yuz_boya(img, yer, yz, f)
    for yz in ("ust", "alt"):
        boya(img, yuz(u, v, w, h, d, yz), golge(koyu, 0.8))


def yirtik(img, yer, yuzler, satir=2, desen=3):
    """Alt kenarı yırtık: son satırlarda düzensiz saydam dişler."""
    for yz in yuzler:
        def f(i, j, w, h):
            alt = h - 1 - j
            if alt < satir and gur(i, alt, 7) < (0.65 if alt == 0 else 0.3):
                return (0, 0, 0, 0)
            return None
        yuz_boya(img, yer, yz, f)


def isik_yarigi(img, yer, yuzler, satir):
    """Metalde yeşil parlayan yarık (yatay çizgi, uçları sönük)."""
    for yz in yuzler:
        yuz_boya(img, yer, yz, lambda i, j, w, h: (golge(ISIK, 1.0 if 0 < i < w - 1 else 0.6) if j == satir and 0 < i < w - 1
                                                    else (golge(ISIK_KOYU, 0.8) if abs(j - satir) == 1 and 1 < i < w - 2 else None)))


def kafa(img):
    # Kapüşon: koyu kumaş, kıvrım; ön yüz yalnız çerçeve (önü açık: içi skinin karanlığı), ön kenarda soluk yeşil şerit
    kumas_boya(img, YER["kapusun"], KUMAS, tohum=1, kivrim=3, kenar=None)
    yuz_boya(img, YER["kapusun"], "on", lambda i, j, w, h: golge(SOLUK, 0.9) if i in (0, w - 1) or j == 0 else
             (golge(KUMAS_KOYU, 1.0) if j == h - 1 else (0, 0, 0, 0)))
    for yz in ("sag", "sol", "ust"):
        yuz_boya(img, YER["kapusun"], yz, lambda i, j, w, h, yz=yz: golge(SOLUK, 0.8) if
                 ((yz == "sag" and i == w - 1) or (yz == "sol" and i == 0) or (yz == "ust" and j == h - 1)) else None)
    yuz_boya(img, YER["kapusun"], "arka", lambda i, j, w, h: golge(KUMAS_KOYU, 1.1) if i == w // 2 and j > 1 else None)  # dikiş
    kumas_boya(img, YER["kapusun_ucu"], KUMAS, tohum=2, kivrim=2, kenar=None)
    kumas_boya(img, YER["sacak"], KUMAS_KOYU, tohum=3, kivrim=2, kenar=None)
    yuz_boya(img, YER["sacak"], "on", lambda i, j, w, h: golge(SOLUK, 0.85))
    boya(img, yuz(*YER["sacak"], "alt"), golge(KUMAS_KOYU, 0.5))


def govde(img):
    zincir_boya(img, YER["zincir"])
    # Kemer: koyu deri; toka: kemik kafatası (iki göz çukuru yeşil ışıltılı)
    metal_boya(img, YER["kemer"], DERI, tohum=11, parlama=0.06, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, YER["kemer"], yz, lambda i, j, w, h: golge(DEMIR, 1.1) if j == 0 and i % 3 == 1 else None)
    metal_boya(img, YER["toka"], KEMIK, tohum=12, parlama=0.1)
    yuz_boya(img, YER["toka"], "on", lambda i, j, w, h: golge(ISIK, 0.9) if j == 1 and i in (0, 2) else
             (golge(KEMIK, 0.55) if j == 2 and i == 1 else None))
    # Ön etek ve cüppe: koyu kumaş, soluk yeşil şerit, yırtık alt kenar
    kumas_boya(img, YER["etek"], KUMAS, tohum=13, kivrim=3, kenar=SOLUK)
    yirtik(img, YER["etek"], ("on", "arka", "sag", "sol"), 2)
    kumas_boya(img, YER["pelerin"], KUMAS, tohum=14, kivrim=3, kenar=SOLUK, ust_kenar=KUMAS_KOYU)
    yuz_boya(img, YER["pelerin"], "on", lambda i, j, w, h: golge(KUMAS_KOYU, 0.9 + 0.1 * ((i * 3) % 4) / 3))
    yirtik(img, YER["pelerin"], ("on", "arka", "sag", "sol"), 3)
    # Makara (sarılı zincir halkası): demir, iç içe koyu / açık halkalar
    metal_boya(img, YER["makara"], DEMIR, tohum=15, parlama=0.2)
    for yz in ("on", "arka"):
        yuz_boya(img, YER["makara"], yz, lambda i, j, w, h: golge(DEMIR_KOYU, 0.5) if 1 <= i <= 2 and 1 <= j <= 2 else
                 (golge(DEMIR, 1.3) if (i + j) % 2 == 0 else golge(DEMIR_KOYU, 1.0)))
    zincir_boya(img, YER["sarkan"])
    # Kanca: demir, iç kenar (keskin ağız) parlak
    for ad, tohum in (("kanca", 16), ("kanca_agzi", 17)):
        metal_boya(img, YER[ad], DEMIR, tohum=tohum, parlama=0.25)
    for yz in ("sag", "sol"):
        yuz_boya(img, YER["kanca_agzi"], yz, lambda i, j, w, h: golge((214, 222, 230), 1.0) if j == h - 1 else None)
        yuz_boya(img, YER["kanca"], yz, lambda i, j, w, h: golge((200, 208, 218), 1.0) if i == 0 else None)


def kollar_bacaklar(img):
    # Omuzluk: kara demir, kubbede yeşil ışıklı yarık, lamlar daha koyu; dikenler
    metal_boya(img, YER["omuz"], DEMIR_KOYU, tohum=21, parlama=0.22, percin=DEMIR)
    isik_yarigi(img, YER["omuz"], ("on",), 2)
    metal_boya(img, YER["lam1"], DEMIR_KOYU, tohum=22, parlama=0.14, alt_kenar=0.5)
    metal_boya(img, YER["lam2"], DEMIR_KOYU, tohum=23, parlama=0.12, alt_kenar=0.5)
    metal_boya(img, YER["kanat"], DEMIR_KOYU, tohum=24, parlama=0.2)
    diken_boya(img, YER["diken"], False, 25, uc_renk=DEMIR, kok_renk=DEMIR_KOYU)
    diken_boya(img, YER["diken_uc"], True, 26, uc_renk=(176, 184, 196), kok_renk=DEMIR)
    # Yen: koyu kumaş, yıpranmış yeşil şerit, yırtık ağız
    kumas_boya(img, YER["yen"], KUMAS, tohum=27, kivrim=2, kenar=SOLUK)
    yirtik(img, YER["yen"], ("on", "arka", "sag", "sol"), 1)
    # Çizme ağzı: koyu deri, demir perçin
    metal_boya(img, YER["cizme"], DERI, tohum=28, parlama=0.08, percin=DEMIR)


# --- Fener (eşya uzayı; y yukarı, dik modellenir: sap y 0..3 yumrukta, gövde +Y yönünde; ters tutuşta yumruğun altında asılı) --
FENER = [
    ("sap", 7.5, 0, 7.5, 1, 3, 1, 40, 0),
    ("kapak_ust", 6, 3, 6, 4, 1, 4, 24, 0),
    ("kapak", 5, 4, 5, 6, 2, 6, 0, 0),
    ("cekirdek", 6, 6, 6, 4, 6, 4, 16, 8),
    ("cubuk1", 5, 6, 5, 1, 6, 1, 12, 8),
    ("cubuk2", 10, 6, 5, 1, 6, 1, 12, 8),
    ("cubuk3", 5, 6, 10, 1, 6, 1, 12, 8),
    ("cubuk4", 10, 6, 10, 1, 6, 1, 12, 8),
    ("taban", 5, 12, 5, 6, 2, 6, 0, 18),
    ("sivri", 7, 14, 7, 2, 2, 2, 24, 18),
]


def _fyer(ad):
    for k in FENER:
        if k[0] == ad:
            return (k[7], k[8], k[4], k[5], k[6])
    raise KeyError(ad)


def fener():
    doku = yeni(64, 64)
    r = random.Random(31)
    for ad in ("kapak", "taban"):
        metal_kutu(doku, _fyer(ad), DEMIR_KOYU, r, isik=1.1, parlama=0.2)
        for yz in ("on", "arka", "sag", "sol"):
            yuz_boya(doku, _fyer(ad), yz, lambda i, j, w, h: golge(ISIK_KOYU, 1.1) if i in (1, w - 2) and j == 0 else None)
    for ad in ("kapak_ust", "sivri"):
        metal_kutu(doku, _fyer(ad), DEMIR, r, isik=1.15, parlama=0.25)
    metal_kutu(doku, _fyer("sap"), DEMIR, r, isik=1.0)
    metal_kutu(doku, _fyer("cubuk1"), DEMIR, r, isik=1.1, parlama=0.3)
    # Ruh çekirdeği: parlak yeşil, ortası beyaza yakın, içinde dönen koyu izler
    u, v, w, h, d = _fyer("cekirdek")
    for yz in ("on", "arka", "sag", "sol"):
        def f(i, j, fw, fh, yz=yz):
            orta = 1 - (abs(i - (fw - 1) / 2) / fw + abs(j - (fh - 1) / 2) / fh)
            iz = (i + j + (2 if yz in ("sag", "sol") else 0)) % 5 == 0
            if iz:
                return golge(ISIK_KOYU, 1.0)
            return karistir(ISIK, (230, 255, 240), max(0.0, orta - 0.35))
        yuz_boya(doku, (u, v, w, h, d), yz, f)
    for yz in ("ust", "alt"):
        boya(doku, yuz(u, v, w, h, d, yz), ISIK)
    kutular = [k[1:] for k in FENER]
    silah("zincir_bekcisi", kutular, doku, tutus=TUTUS)


# Ters tutuş (Hançer Dansçısı'nın sol hançeri gibi): x −90 ile fener kolun doğrultusunda yumruğun altına iner; sap ortası
# y = 1,5 → z = −(1,5 + 5,5). Birinci şahısta ters çevrilmiş (z 180), ekranın sağ altında küçük.
TUTUS = {
    "thirdperson_righthand": {"rotation": [-90, 90, 0], "translation": [0, 1.0, -4.5], "scale": [0.62, 0.62, 0.62]},
    "thirdperson_lefthand": {"rotation": [-90, 90, 0], "translation": [0, 1.0, -4.5], "scale": [0.62, 0.62, 0.62]},
    "firstperson_righthand": {"rotation": [0, 90, 180], "translation": [3.0, 5.5, 1.13], "scale": [0.32, 0.32, 0.32]},
    "firstperson_lefthand": {"rotation": [0, 90, 180], "translation": [3.0, 5.5, 1.13], "scale": [0.32, 0.32, 0.32]},
}


def uret():
    img = yeni(128, 64)
    kafa(img)
    govde(img)
    kollar_bacaklar(img)
    kaydet(img, "zincir_bekcisi")
    fener()

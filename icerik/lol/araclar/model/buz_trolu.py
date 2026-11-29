"""Buz Trolü: iri trolün ek parçaları (client/model/sampiyon/BuzTroluModeli, 128x64) ve elde buz sopa
(silah("buz_trolu")). Renkler skinle aynı aile (araclar/skin/buz_trolu.py): buz mavisi ten, beyaz kürk, kırağı mavisi buz,
koyu arduvaz kürk, ham deri.

Tasarım (özgün): kalın kaşlı, öne taşan alt çeneli trol kafası; çenenin iki köşesinden yukarı kalkan sarı-beyaz dişler, yana
sivrilen kulaklar. Başta kırık buz taç: kırağılı bant ve üstünde düzensiz buz sivrileri (sol arkadaki kırık, yok). Boynun
çevresinde kabarık beyaz kürk yaka, omuzlarda iri beyaz kürk yığını ve içinden fışkıran buz kristalleri; göğüste koyu arduvaz
kürk yelek (beyaz kenarlı), ham deri kemer + buz tokası, önde kürk peştamal; bileklerde ve baldırlarda kürk sargı.
Sopa: deri sarılı kalın kütük sap, kemik topuz; başı tek parça iri buz kütlesi (içi koyu mavi, kenarı kırağı beyazı),
dört yana kırık buz kıymıkları, tepede sivri kristal.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
KURK = (226, 234, 242)           # beyaz kürk (yan yüz gölgesinde gri kalmasın: açık)
KURK_K = (150, 168, 188)
YELEK = (112, 98, 86)            # boz kurt kürkü (tenin mavisinden ayrılsın)
YELEK_K = (70, 58, 50)
BUZ = (178, 228, 250)
BUZ_K = (70, 140, 200)
BUZ_A = (236, 252, 255)
TEN = (106, 154, 200)            # buz mavisi ten (skinle aynı)
TEN_K = (70, 116, 164)
DIS = (240, 232, 204)
DIS_K = (196, 180, 140)
DERI = (104, 74, 52)
DERI_K = (66, 44, 30)
KEMIK = (226, 214, 186)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "tac_bant": (0, 0, 9, 2, 9),
    "diken_b": (36, 0, 2, 5, 2),           # büyük buz sivrisi tabanı (taç ortası, omuz)
    "diken_b_uc": (44, 0, 1, 3, 1),
    "diken_o": (48, 0, 2, 3, 2),           # orta sivri (taç yanları, omuz)
    "diken_o_uc": (56, 0, 1, 2, 1),
    "cene": (60, 0, 9, 3, 2),              # öne taşan alt çene
    "dis": (82, 0, 1, 3, 1),               # çene köşesinden yukarı diş (sağ / sol ayna)
    "kulak": (86, 0, 3, 2, 1),             # yana sivri kulak (ayna)
    "kas": (94, 0, 9, 1, 1),               # kalın kaş çıkıntısı
    "yelek": (36, 8, 9, 7, 5),             # kürk göğüslük
    "kemer": (64, 8, 9, 2, 5),
    "toka": (92, 8, 3, 3, 1),
    "etek": (100, 8, 6, 7, 1),             # kürk peştamal
    "bilek": (0, 12, 5, 3, 5),             # kürk bilek sargısı
    "cizme": (0, 20, 5, 3, 5),             # kürk baldır sargısı
    "yaka": (64, 20, 11, 3, 7),            # boyunda kabarık beyaz kürk
    **kurk_omuzluk_yerleri(0, 30),         # kurk_omuz (0, 30), kurk_omuz2 (32, 30)
}
P = PARCALAR


def buz_boya(img, yer, tohum, kirik=True):
    """Buz kristali: kökü koyu mavi, uca doğru kırağı beyazı; yan yüzün bir sütunu parlak kırılma çizgisi."""
    diken_boya(img, yer, False, tohum, uc_renk=BUZ_A, kok_renk=BUZ_K)
    r = random.Random(tohum)
    for yz in ("on", "sag"):
        yuz_boya(img, yer, yz, lambda i, j, w, h: golge(BUZ_A, 1.05) if i == (w - 1) // 2 and r.random() < 0.8 else None)


def zirh():
    img = yeni(128, 64)
    # Taç bandı: kırağılı buz, üst kenar beyaz, içte koyu çatlaklar
    metal_boya(img, P["tac_bant"], BUZ, tohum=1, parlama=0.3, alt_kenar=0.6)
    r = random.Random(2)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["tac_bant"], yz, lambda i, j, w, h: golge(BUZ_A, 1.0) if j == 0 else (golge(BUZ_K, 0.95) if r.random() < 0.18 else None))
    # Buz sivrileri
    diken_boya(img, P["diken_b"], False, 3, uc_renk=BUZ_A, kok_renk=BUZ_K)
    diken_boya(img, P["diken_b_uc"], True, 4, uc_renk=BUZ_A, kok_renk=BUZ)
    diken_boya(img, P["diken_o"], False, 5, uc_renk=BUZ_A, kok_renk=BUZ_K)
    diken_boya(img, P["diken_o_uc"], True, 6, uc_renk=BUZ_A, kok_renk=BUZ)
    for ad in ("diken_b", "diken_o"):
        yuz_boya(img, P[ad], "on", lambda i, j, w, h: golge(BUZ_A, 1.1) if i == 0 else None)
    # Alt çene: buz mavisi ten, üst kenarda alt dişler, altı koyu
    metal_boya(img, P["cene"], TEN, tohum=7, parlama=0.05, alt_kenar=0.6)

    def cene_on(i, j, w, h):
        if j == 0:
            return golge(DIS, 1.0) if i % 2 == 0 else golge(TEN_K, 0.7)
        if j == h - 1:
            return golge(TEN_K, 0.85)
        return None
    yuz_boya(img, P["cene"], "on", cene_on)
    yuz_boya(img, P["cene"], "ust", lambda i, j, w, h: golge(DIS, 0.95) if j == 0 and i % 2 == 0 else golge((40, 30, 50), 1.0))
    # Diş: kemik sarısı, uca doğru açık
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["dis"], yz, lambda i, j, w, h: golge(DIS, 1.1 - 0.12 * j) if j < h - 1 else golge(DIS_K, 0.9))
    boya(img, yuz(*P["dis"], "ust"), golge(DIS, 1.2))
    boya(img, yuz(*P["dis"], "alt"), golge(DIS_K, 0.8))
    # Kulak: ten, ucu koyu
    metal_boya(img, P["kulak"], TEN, tohum=8, parlama=0.04, alt_kenar=0.7)
    for yz in ("on", "arka"):
        yuz_boya(img, P["kulak"], yz, lambda i, j, w, h: golge(TEN_K, 0.8) if i == (0 if yz == "on" else w - 1) else None)
    # Kaş: koyu ten çıkıntısı, üstünde beyaz kıl
    metal_boya(img, P["kas"], TEN_K, tohum=9, parlama=0.05, alt_kenar=0.6)
    yuz_boya(img, P["kas"], "ust", lambda i, j, w, h: golge(KURK, 0.95) if i not in (4,) else None)
    yuz_boya(img, P["kas"], "on", lambda i, j, w, h: golge(KURK, 0.9) if i in (0, 1, 2, 6, 7, 8) else golge(TEN_K, 0.7))
    # Kürk yelek: koyu arduvaz, üst kenarda ve önde ortada beyaz kürk şerit
    kurk_boya(img, P["yelek"], YELEK, tohum=10, alt_koyu=0.25, uc_renk=KURK)
    yuz_boya(img, P["yelek"], "on", lambda i, j, w, h: golge(KURK, 0.95 + 0.06 * math.sin(j * 1.7)) if i in (4,) else (golge(YELEK_K, 0.9) if i in (3, 5) else None))
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["yelek"], yz, lambda i, j, w, h: golge(KURK, 1.0 if i % 2 else 0.88) if j == h - 1 else None)
    # Kemer: ham deri, kemik tokası buz kristali gibi
    metal_boya(img, P["kemer"], DERI, tohum=11, parlama=0.05, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(DERI_K, 0.9) if (j == 1 and i % 3 == 0) else None)
    metal_boya(img, P["toka"], BUZ, tohum=12, parlama=0.35)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(BUZ_A, 1.1) if (i == 1 or j == 1) else golge(BUZ_K, 1.0))
    # Peştamal: arduvaz kürk, yırtık alt kenar
    kurk_boya(img, P["etek"], YELEK, tohum=13, alt_koyu=0.3, uc_saydam=True, uc_renk=KURK)
    # Bilek ve baldır sargıları: beyaz kürk, ortada deri bağ
    for ad, t in (("bilek", 14), ("cizme", 15)):
        kurk_boya(img, P[ad], KURK, tohum=t, alt_koyu=0.35, uc_renk=(250, 252, 255))
        for yz in ("on", "arka", "sag", "sol"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge(DERI, 0.95 if i % 2 else 0.8) if j == 1 else None)
    # Yaka: kabarık beyaz kürk
    kurk_boya(img, P["yaka"], KURK, tohum=16, alt_koyu=0.3, uc_renk=(250, 252, 255))
    # Omuz kürkü: iri beyaz yığın, alt katta koyu tutam uçları
    kurk_boya(img, P["kurk_omuz"], KURK, tohum=17, alt_koyu=0.3, uc_renk=(250, 252, 255))
    kurk_boya(img, P["kurk_omuz2"], KURK_K, tohum=18, alt_koyu=0.3, uc_saydam=True)
    kaydet(img, "buz_trolu")


# --- Buz sopa ---------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (topuz altta, buz başı üstte, sap ekseni x = z = 8).
SOPA = [
    ("sap", 7, -6, 7, 2, 20, 2, 0, 0),
    ("topuz", 6.5, -8, 6.5, 3, 2, 3, 8, 0),
    ("bilezik", 6, 11, 6, 4, 2, 4, 20, 0),
    ("bas", 4.5, 13, 4.5, 7, 9, 7, 0, 24),
    ("tepe", 5.5, 22, 5.5, 5, 3, 5, 28, 24),
    ("kristal", 6.5, 25, 6.5, 3, 4, 3, 48, 24),
    ("kiymik_on", 2.5, 15, 7, 2, 5, 2, 36, 0),
    ("kiymik_arka", 11.5, 16, 7, 2, 4, 2, 44, 0),
    ("kiymik_sag", 7, 17, 2.5, 2, 4, 2, 52, 0),
    ("kiymik_sol", 7, 14, 11.5, 2, 5, 2, 36, 8),
]


def _s(ad):
    for k in SOPA:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _syer(ad):
    _, x, y, z, w, h, d, u, v = _s(ad)
    return (u, v, w, h, d)


def sopa():
    doku = yeni(64, 64)
    r = random.Random(31)
    # Sap: kalın kütük, tutuşta deri sargı (çapraz), üstte demir bilezik
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_syer("sap"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                alt = y1 - 1 - y
                if 3 <= alt <= 11:
                    c = golge(DERI if (x - x0 + y) % 3 else DERI_K, 1.05 - 0.1 * ((x - x0) % 2))
                else:
                    c = golge((112, 82, 56), (1.08 if x == x0 else 0.92) * (1 + 0.08 * math.sin(y * 1.1 + x)))
                doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_syer("sap"), yz), golge((90, 64, 44), 0.8))
    metal_kutu(doku, _syer("topuz"), KEMIK, r, isik=1.05, parlama=0.15)
    metal_kutu(doku, _syer("bilezik"), (96, 104, 116), r, isik=1.1, parlama=0.25)
    # Buz başı: içi koyu mavi (derinlik), kenarlar kırağı beyazı, rastgele kırılma çizgileri
    for ad in ("bas", "tepe"):
        u, v, w, h, d = _syer(ad)
        for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
            x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
            fw, fh = x1 - x0, y1 - y0
            for x in range(x0, x1):
                for y in range(y0, y1):
                    i, j = x - x0, y - y0
                    kenar = min(i, fw - 1 - i, j, fh - 1 - j)
                    t = min(1.0, kenar / 2.5)
                    c = karistir(BUZ_A, BUZ_K, 0.35 + 0.5 * t)
                    c = golge(c, (1.0 if yz in ("on", "ust") else 0.9) * (1 + r.uniform(-0.05, 0.05)))
                    if (i + 2 * j + (3 if ad == "bas" else 0)) % 7 == 0 and kenar > 0:
                        c = golge(BUZ_A, 1.05)
                    doku.putpixel((x, y), c)
    for ad, t in (("kristal", 32), ("kiymik_on", 33), ("kiymik_arka", 34), ("kiymik_sag", 35), ("kiymik_sol", 36)):
        diken_boya(doku, _syer(ad), False, t, uc_renk=BUZ_A, kok_renk=BUZ_K)
    silah("buz_trolu", [k[1:] for k in SOPA], doku, tutus=TUTUS)


# Tutuş: TUTUS_DIK temel; el sapın deri sargısında (y ≈ −1; ölçülen: el eşya y ≈ 8,5 − translation → 9,5). Birinci şahısta sopa ekranın sağ altında.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 9.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 9.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.45, 0.45, 0.45]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.45, 0.45, 0.45]},
}


def uret():
    zirh()
    sopa()

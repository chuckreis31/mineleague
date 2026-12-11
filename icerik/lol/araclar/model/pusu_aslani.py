"""Pusu Aslanı: aslan başlı avcının ek parçaları (client/model/sampiyon/PusuAslaniModeli, 128x64) ve elde kavisli kemik
bıçak (silah("pusu_aslani")). Renkler skinle aynı aile (araclar/skin/pusu_aslani.py): altın-kum kürk, koyu kahve yele,
kızıl savaş boyası, kemik beyazı.

Tasarım (özgün): başın arkasını ve yanlarını saran gür koyu yele (tepede kabarık tutam), öne çıkan kürk burun ve koyu
burun ucu, yelenin üstünde iki yuvarlak kulak; boyunda kızıl ipe dizili üç kemik diş; kemer + kemik toka, deri peştamal;
arkaya sarkan kuyruk ve koyu püskül; omuzlarda yele kürkü; deri bileklik.
Bıçak: büyük bir canavar dişinden oyulmuş kavisli kemik ağız (uca doğru incelir ve öne kıvrılır), içte kızıl çizgi,
deri sarılı kabza, sapın dibinde diş topuz.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
KURK = (196, 150, 82)
KURK_A = (226, 190, 120)
KURK_K = (132, 92, 46)
YELE = (92, 54, 30)
YELE_A = (138, 86, 44)
YELE_K = (54, 30, 18)
DERI = (104, 70, 42)
DERI_K = (64, 42, 26)
KEMIK = (232, 222, 196)
KEMIK_K = (176, 162, 132)
KIZIL = (196, 36, 30)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "yele": (0, 0, 10, 11, 7),
    "burun": (36, 0, 4, 3, 2),
    "burun_uc": (50, 0, 2, 1, 1),
    "tepe": (36, 8, 6, 2, 5),
    "kulak": (58, 0, 2, 2, 1),
    "kolye": (66, 0, 7, 1, 1),
    "dis": (84, 0, 1, 2, 1),
    **kemer_yerleri(0, 20),                # kemer, toka (28, 20)
    **pestamal_yerleri(40, 20, 6, 7),
    "kuyruk": (60, 20, 1, 1, 9),
    "kuyruk_uc": (82, 20, 2, 2, 3),
    **kurk_omuzluk_yerleri(0, 34),
    "bilek": (60, 34, 5, 2, 5),
}
P = PARCALAR


def deri_boya(img, yer, renk, tohum=0, dikis=None):
    """Deri (kemer, bileklik, peştamal): hafif kırışık, alt satır koyu, isteğe bağlı dikiş."""
    metal_boya(img, yer, renk, tohum=tohum, parlama=0.06, alt_kenar=0.65)
    if dikis:
        for yz in ("on", "arka", "sag", "sol"):
            yuz_boya(img, yer, yz, lambda i, j, w, h: golge(dikis, 1.0) if (j in (0, h - 1) and h > 2 and i % 2 == 0) else None)


def zirh():
    img = yeni(128, 64)
    # Yele: gür koyu kahve kürk, uçları açık; ön yüz (yüzün çevresi) ortası saydam → yüz skinden görünür, kenarda tutam
    kurk_boya(img, P["yele"], YELE, uc_renk=YELE_A, tohum=1, alt_koyu=0.25, uzun=1.4)
    yuz_boya(img, P["yele"], "on", lambda i, j, w, h: (0, 0, 0, 0) if 1 <= i <= w - 2 and 2 <= j <= h - 2 else None)
    yuz_boya(img, P["yele"], "alt", lambda i, j, w, h: (0, 0, 0, 0) if 1 <= i <= w - 2 and j <= h - 2 else None)
    for yz in ("sag", "sol", "arka"):   # alt kenar tırtıklı
        yuz_boya(img, P["yele"], yz, lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 3 == 1 else None)
    # Tepe tutamı: yelenin en koyusu, ön ucu açık
    kurk_boya(img, P["tepe"], YELE_K, uc_renk=YELE_A, tohum=2, alt_koyu=0.2)
    # Burun: altın kürk, alt satırda kızıl boya çizgisi; burun ucu koyu
    kurk_boya(img, P["burun"], KURK, uc_renk=KURK_A, tohum=3, alt_koyu=0.15)
    yuz_boya(img, P["burun"], "ust", lambda i, j, w, h: golge(KIZIL, 0.95) if i in (1, 2) else None)
    for yz in ("sag", "sol"):
        yuz_boya(img, P["burun"], yz, lambda i, j, w, h: golge(KURK_K, 0.6) if j == h - 1 else None)
    boya(img, yuz(*P["burun_uc"], "on"), (40, 26, 24))
    for yz in ("ust", "alt", "sag", "sol", "arka"):
        boya(img, yuz(*P["burun_uc"], yz), (58, 38, 32))
    # Kulaklar: dış koyu kürk, ön içi açık
    kurk_boya(img, P["kulak"], YELE, uc_renk=YELE_A, tohum=4)
    yuz_boya(img, P["kulak"], "on", lambda i, j, w, h: golge(KURK_A, 0.85))
    # Kolye: kızıl ip; dişler kemik, uçları sivri (alt satır kirli)
    metal_boya(img, P["kolye"], KIZIL, tohum=5, parlama=0.05, alt_kenar=0.7)
    metal_boya(img, P["dis"], KEMIK, tohum=6, parlama=0.12, alt_kenar=0.85)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["dis"], yz, lambda i, j, w, h: golge(KEMIK_K, 0.95) if j == h - 1 else None)
    # Kemer: koyu deri + kemik toka
    deri_boya(img, P["kemer"], DERI_K, tohum=7, dikis=DERI)
    metal_boya(img, P["toka"], KEMIK, tohum=8, parlama=0.15, alt_kenar=0.75)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(KIZIL, 0.8) if j == 1 and i == 1 else None)
    # Peştamal: deri, kızıl pençe izi (üç çizgi), altta saçak
    deri_boya(img, P["etek"], DERI, tohum=9, dikis=DERI_K)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: golge(KIZIL, 0.9) if i in (1, 3, 5) and 1 <= j - (i // 2) <= 3 else None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["etek"], yz, lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 2 == 1 else None)
    # Kuyruk: altın kürk, püskül koyu yele
    kurk_boya(img, P["kuyruk"], KURK, uc_renk=KURK_A, tohum=10, alt_koyu=0.3)
    kurk_boya(img, P["kuyruk_uc"], YELE, uc_renk=YELE_A, tohum=11, alt_koyu=0.2)
    # Omuz kürkü: yele rengi iri yığın, alt kat altın kürk
    kurk_boya(img, P["kurk_omuz"], YELE, uc_renk=YELE_A, tohum=12, alt_koyu=0.35)
    kurk_boya(img, P["kurk_omuz2"], KURK, uc_renk=KURK_A, tohum=13, uc_saydam=True, alt_koyu=0.4)
    # Bileklik: deri, kemik perçin
    deri_boya(img, P["bilek"], DERI_K, tohum=14)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["bilek"], yz, lambda i, j, w, h: golge(KEMIK, 1.0) if j == 0 and i == w // 2 else None)
    kaydet(img, "pusu_aslani")


# --- Bıçak ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dikey (kabza altta, uç +Y), ağız öne (+X) kıvrılır
BICAK = [
    ("kok", 6, 4, 7, 4, 5, 2, 0, 0),         # dişin kalın kökü
    ("govde1", 6.5, 9, 7.5, 4, 5, 1, 12, 0),
    ("govde2", 7.5, 14, 7.5, 3, 5, 1, 24, 0),
    ("govde3", 8.5, 19, 7.5, 3, 4, 1, 36, 0),
    ("uc1", 10, 23, 7.5, 2, 3, 1, 44, 0),
    ("uc2", 11.5, 26, 7.5, 1, 2, 1, 50, 0),
    ("sirt", 5.5, 5, 7.5, 1, 10, 1, 56, 0),  # arka sırtta tırtıklı kemik
    ("bag", 5.5, 3, 6.5, 5, 2, 3, 0, 20),    # kızıl ip bağ
    ("kabza", 7, -5, 7, 2, 8, 2, 0, 28),
    ("topuz", 6.5, -8, 6.5, 3, 3, 3, 8, 28),
    ("dis_topuz", 7.5, -10, 7.5, 1, 2, 1, 20, 28),
]


def _k(ad):
    for k in BICAK:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _kyer(ad):
    _, x, y, z, w, h, d, u, v = _k(ad)
    return (u, v, w, h, d)


def _kyuz(ad, yz):
    return yuz(*_kyer(ad), yz)


def bicak():
    doku = yeni(64, 64)
    r = random.Random(41)
    # Kemik ağız: köke doğru sarımsı, uca doğru beyaz; ön kenar (ağız, +X) parlak, arka kenar gölgeli; ortada kızıl çizgi
    for ad, ton in (("kok", 0.86), ("govde1", 0.92), ("govde2", 0.98), ("govde3", 1.03), ("uc1", 1.06), ("uc2", 1.08)):
        metal_kutu(doku, _kyer(ad), KEMIK, r, isik=ton, parlama=0.08)
        for yz in ("on", "arka"):
            x0, y0, x1, y1 = _kyuz(ad, yz)
            for x in range(x0, x1):
                for y in range(y0, y1):
                    i = x - x0
                    c = doku.getpixel((x, y))
                    if r.random() < 0.08:
                        c = golge(KEMIK_K, 0.95)
                    if i == x1 - x0 - 1:
                        c = golge((250, 246, 232), 1.0)
                    if i == 0:
                        c = golge(KEMIK_K, 0.85)
                    doku.putpixel((x, y), c)
            if ad in ("govde1", "govde2", "govde3"):
                for y in range(y0, y1):
                    doku.putpixel((x0 + 1, y), golge(KIZIL, 0.85))
    # Sırt: tırtıklı koyu kemik
    metal_kutu(doku, _kyer("sirt"), KEMIK_K, r, isik=0.9)
    for yz in ("on", "arka", "sol"):
        x0, y0, x1, y1 = _kyuz("sirt", yz)
        for y in range(y0, y1):
            if (y - y0) % 2 == 0:
                doku.putpixel((x0, y), golge(KEMIK_K, 0.65))
    # Bağ: kızıl ip sarım
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        x0, y0, x1, y1 = _kyuz("bag", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                doku.putpixel((x, y), golge(KIZIL, 0.75 if (x + y) % 2 else 1.0))
    # Kabza: koyu deri sarım
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _kyuz("kabza", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                sarim = (y - y0 + (x - x0)) % 3 == 0
                doku.putpixel((x, y), golge(DERI_K, 0.8) if sarim else golge(DERI, 1.05 - 0.15 * ((x - x0) % 2)))
    for yz in ("ust", "alt"):
        boya(doku, _kyuz("kabza", yz), DERI_K)
    # Topuz: kemik yumru + aşağı sarkan küçük diş
    metal_kutu(doku, _kyer("topuz"), KEMIK_K, r, isik=1.05, parlama=0.1)
    metal_kutu(doku, _kyer("dis_topuz"), KEMIK, r, isik=1.1, parlama=0.1)
    kutular = [k[1:] for k in BICAK]
    silah("pusu_aslani", kutular, doku, tutus=TUTUS)


# Tutuş: kabzanın ortası (y ≈ -1 → translation ~9); birinci şahısta sağ altta, ağız öne kıvrık.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 8.0, 1.0], "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 8.0, 1.0], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, 70, -25], "translation": [2.4, 3.2, 1.13], "scale": [0.5, 0.5, 0.5]},
    "firstperson_lefthand": {"rotation": [0, 70, -25], "translation": [2.4, 3.2, 1.13], "scale": [0.5, 0.5, 0.5]},
}


def uret():
    zirh()
    bicak()

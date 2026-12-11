"""Vahşi Cadı (Parti 21): insan biçiminin ek parçaları (client/model/sampiyon/VahsiCadiModeli, vahsi_cadi.png 128x64),
puma biçiminin tam modeli (vahsi_cadi_puma.png 128x64) ve elde mızrak (silah("vahsi_cadi")). Renkler skinle aynı aile
(araclar/skin/vahsi_cadi.py): orman yeşili, altın-kahve post, kemik, taş.

Tasarım (özgün): insan: iki omuzda altın-kahve kürk yığını, dikişli deri kemer + kemik toka, önde post peştamal (yeşil
kenar), başta yeşil tüy. Puma: altın-kahve post (sırt koyu, karın ve çene altı krem), kuyruk ucu koyu kahve, kulak içi koyu,
yeşil gözler, boynunda yeşil taşlı kemik kolye (dokuda). Mızrak: uzun dişbudak sap, deri bağ, yeşil tüy, yaprak biçimli
yontma taş uç.
"""
from _doku import *

POST = (200, 144, 80)
POST_K = (122, 80, 40)
KREM = (240, 228, 200)
YESIL = (64, 224, 112)
ZUMRUT = (32, 140, 80)
DERI = (106, 64, 36)
KEMIK = (240, 240, 220)
TAS = (176, 184, 176)
AHSAP = (140, 100, 60)

PARCALAR = {
    **kurk_omuzluk_yerleri(0, 0),
    **pestamal_yerleri(64, 0),
    **kemer_yerleri(0, 16),
    "tuy": (80, 0, 1, 6, 2),
}
P = PARCALAR

# Puma: ad → (u, v, w, h, d); Java'daki VahsiCadiModeli.YER ve addBox ölçüleriyle aynı
PUMA = {
    "kalca": (0, 0, 8, 7, 8), "gogus": (32, 0, 9, 8, 9), "kafa": (68, 0, 6, 5, 5), "burun": (90, 0, 3, 2, 3),
    "cene": (102, 0, 3, 1, 3), "kulak": (114, 0, 1, 2, 1), "kol": (0, 20, 3, 6, 3), "on_kol": (12, 20, 2, 3, 2),
    "el": (20, 20, 3, 1, 4), "uyluk": (34, 20, 3, 6, 4), "baldir": (48, 20, 2, 4, 2), "ayak": (56, 20, 3, 1, 4),
    "kuyruk1": (70, 20, 2, 2, 5), "kuyruk2": (84, 20, 2, 2, 5), "kuyruk3": (98, 20, 2, 2, 5),
}
POST_R = merdiven_kur(POST, 8)
KOYU_R = merdiven_kur(POST_K, 6)
KREM_R = merdiven_kur(KREM, 6)


def insan():
    img = yeni(128, 64)
    for ad in ("kurk_omuz", "kurk_omuz2"):
        kurk_boya(img, P[ad], POST, tohum=1 if ad == "kurk_omuz" else 2, uc_renk=POST_K)
    kurk_boya(img, P["etek"], POST, tohum=3, uc_renk=POST_K)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: golge(YESIL, 1.0) if j == 0 else (golge(ZUMRUT, 1.0) if j == 1 and i % 2 == 0 else None))
    metal_boya(img, P["kemer"], DERI, tohum=4, parlama=0.06, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(KEMIK, 1.0) if j == 0 and i % 3 == 1 else None)
    metal_boya(img, P["toka"], KEMIK, tohum=5, parlama=0.2)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(YESIL, 1.1) if i == 1 and j == 1 else None)
    kumas_boya(img, P["tuy"], YESIL, tohum=6, kivrim=2, kenar=None)
    for yz in ("sag", "sol"):
        yuz_boya(img, P["tuy"], yz, lambda i, j, w, h: golge(ZUMRUT, 1.0) if (i + j) % 3 == 0 else None)
    kaydet(img, "vahsi_cadi")


def puma():
    img = yeni(128, 64)
    kurk = kurk_boyayici(4.6, tutam=(2, 3), tohum=11, desen=0.8)
    for i, ad in enumerate(("kalca", "gogus", "kafa", "kol", "on_kol", "uyluk", "baldir", "kuyruk1", "kuyruk2", "kulak")):
        boya_kutu(img, PUMA[ad], POST_R, kurk, tohum=20 + i)
    for ad in ("burun", "cene"):
        boya_kutu(img, PUMA[ad], KREM_R, kurk_boyayici(3.6, tutam=(1, 2), tohum=12), tohum=13)
    for ad in ("el", "ayak", "kuyruk3"):
        boya_kutu(img, PUMA[ad], KOYU_R, kurk_boyayici(3.0, tutam=(1, 2), tohum=14), tohum=15)
    # Sırt koyu şerit (üst yüzlerin ortası), karın krem (alt yüzler)
    for ad in ("kalca", "gogus"):
        x0, y0, w, h = yuzler(PUMA[ad])["ust"]
        for fy in range(h):
            for fx in range(w):
                if abs(fx - (w - 1) / 2) < w * 0.25:
                    img.putpixel((x0 + fx, y0 + fy), golge(POST_K, 1.0 + 0.1 * ((fx + fy) % 2)))
        x0, y0, w, h = yuzler(PUMA[ad])["alt"]
        for fy in range(h):
            for fx in range(w):
                img.putpixel((x0 + fx, y0 + fy), golge(KREM, 0.92 + 0.08 * ((fx * 3 + fy) % 3) / 2))
    # Kafa önü: yeşil gözler, koyu gözyaşı çizgisi; burun ucu koyu
    x0, y0, w, h = yuzler(PUMA["kafa"])["on"]
    for gx in (1, w - 2):
        img.putpixel((x0 + gx, y0 + 2), YESIL + (255,))
        img.putpixel((x0 + gx, y0 + 3), golge(POST_K, 0.8))
    x0, y0, w, h = yuzler(PUMA["burun"])["on"]
    img.putpixel((x0 + 1, y0), (60, 34, 24, 255))
    x0, y0, w, h = yuzler(PUMA["kulak"])["on"]
    img.putpixel((x0, y0 + 1), golge(POST_K, 0.7))
    # Göğüs önünde kemik kolye ve yeşil taş
    x0, y0, w, h = yuzler(PUMA["gogus"])["on"]
    for fx in range(1, w - 1):
        fy = 2 + round(2 * (1 - ((fx - (w - 1) / 2) / ((w - 1) / 2)) ** 2))
        img.putpixel((x0 + fx, y0 + fy), golge(KEMIK, 1.0 if fx % 2 else 0.85))
    img.putpixel((x0 + w // 2, y0 + 5), YESIL + (255,))
    img.putpixel((x0 + w // 2, y0 + 6), golge(ZUMRUT, 1.0))
    kaydet(img, "vahsi_cadi_puma")


MIZRAK = [
    ("sap", 7.5, -8, 7.5, 1, 30, 1, 0, 0),
    ("uc", 6.5, 22, 7.5, 3, 5, 1, 8, 0),
    ("uc_tepe", 7.5, 27, 7.5, 1, 2, 1, 8, 8),
    ("bag", 7, 20, 7, 2, 2, 2, 16, 8),
    ("tuy", 8.5, 16, 7.5, 3, 4, 1, 20, 0),
]


def _m(ad):
    for k in MIZRAK:
        if k[0] == ad:
            _, x, y, z, w, h, d, u, v = k
            return (u, v, w, h, d)
    raise KeyError(ad)


def mizrak():
    doku = yeni(32, 32)
    r = random.Random(2111)
    metal_kutu(doku, _m("sap"), AHSAP, r, isik=1.0, parlama=0.05)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_m("sap"), yz)
        for y in range(y0, y1, 4):
            doku.putpixel((x0, y), golge(AHSAP, 0.7))
    for ad in ("uc", "uc_tepe"):
        metal_kutu(doku, _m(ad), TAS, r, isik=1.1, parlama=0.25)
    metal_kutu(doku, _m("bag"), DERI, r, isik=1.0, parlama=0.05)
    metal_kutu(doku, _m("tuy"), YESIL, r, isik=1.0, parlama=0.1)
    silah("vahsi_cadi", [k[1:] for k in MIZRAK], doku)


def uret():
    insan()
    puma()
    mizrak()

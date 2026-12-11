"""Boşluk Gezgini: ek parçalar (client/model/sampiyon/BoslukGezginiModeli, 128x64). Silahsız.
Renkler skinle aynı aile (araclar/skin/bosluk_gezgini.py): mor-siyah boşluk zırhı, pembe plazma, camgöbeği vizör.

Tasarım (özgün): yüzün üst yarısını örten kask (camgöbeği vizör, arkada sırt yüzgeci); göğüs plakası + pembe plazma çekirdeği,
sırt plakası; omuzlarda kapalı füze kapsülü (pembe ağızlar), bileklik; bacak zırhı. Evrimler: kapsül kapağı açılır (içi pembe
füze uçları), sağ önkolda plazma topu, sırtta iki çift yüzgeç kanat (uçları camgöbeği).
"""
from _doku import *

ZIRH = (44, 30, 70)
ZIRH_K = (20, 14, 34)
ZIRH_A = (80, 58, 120)
PEMBE = (255, 90, 220)
CAM = (96, 240, 255)
MOR = (138, 64, 255)

YER = {
    "kask": (0, 0, 9, 5, 9), "vizor": (36, 0, 7, 2, 1), "yuzgec": (52, 0, 2, 3, 5),
    "sirt": (0, 14, 7, 9, 2), **gogus_yerleri(18, 14), "kanat": (46, 14, 8, 3, 1), "kanat_alt": (64, 14, 6, 2, 1),
    "kapsul": (0, 26, 5, 4, 6), "kapak": (22, 26, 6, 1, 7), **kol_zirhi_yerleri(28, 26), "top": (68, 26, 5, 4, 4),
    **bacak_zirhi_yerleri(0, 40),
}
YER.pop("dirsek")
P = YER


def zirh(img, yer, tohum, renk=ZIRH, trim=MOR):
    metal_boya(img, yer, renk, tohum=tohum, parlama=0.25, alt_kenar=0.5, trim=trim)


def damar(img, yer, yuzler, renk=PEMBE, adim=4):
    """Zırhta ince parlayan plazma damarları."""
    for yz in yuzler:
        yuz_boya(img, yer, yz, lambda i, j, w, h: golge(renk, 0.9) if (i + j) % adim == 0 and 0 < j < h - 1 else None)


def kafa(img):
    zirh(img, P["kask"], 1)
    damar(img, P["kask"], ("sag", "sol"), MOR, 5)
    yuz_boya(img, P["kask"], "on", lambda i, j, w, h: golge(PEMBE, 1.0) if i == w // 2 and j < 3 else None)
    metal_boya(img, P["vizor"], CAM, tohum=2, parlama=0.4)
    yuz_boya(img, P["vizor"], "on", lambda i, j, w, h: golge((230, 255, 255), 1.0) if j == 0 and i % 2 == 0 else None)
    zirh(img, P["yuzgec"], 3, ZIRH_A, PEMBE)


def govde(img):
    zirh(img, P["sirt"], 10)
    damar(img, P["sirt"], ("arka",), PEMBE, 5)
    zirh(img, P["gogus"], 11)
    damar(img, P["gogus"], ("on",), MOR, 4)
    metal_boya(img, P["amblem"], PEMBE, tohum=12, parlama=0.4)
    yuz_boya(img, P["amblem"], "on", lambda i, j, w, h: golge(CAM, 1.1) if (i, j) in ((1, 1), (1, 2)) else None)
    for ad, tohum in (("kanat", 13), ("kanat_alt", 14)):
        zirh(img, P[ad], tohum, ZIRH_A, PEMBE)
        for yz in ("on", "arka"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge(CAM, 1.0) if i < 2 else None)


def kollar(img):
    zirh(img, P["kapsul"], 20)
    # kapalı kapsülün üstünde pembe ağız çizgileri
    yuz_boya(img, P["kapsul"], "ust", lambda i, j, w, h: golge(PEMBE, 0.9) if j % 2 == 1 and 0 < i < w - 1 else None)
    zirh(img, P["kapak"], 21, ZIRH_A, PEMBE)
    yuz_boya(img, P["kapak"], "alt", lambda i, j, w, h: golge(PEMBE, 1.1) if (i + j) % 2 == 0 else golge((255, 230, 250), 1.0))
    zirh(img, P["bilek"], 22, ZIRH_K, PEMBE)
    zirh(img, P["top"], 23, ZIRH_A, MOR)
    for yz in ("on", "sag", "sol"):
        yuz_boya(img, P["top"], yz, lambda i, j, w, h: golge(PEMBE, 1.1) if 1 <= i <= w - 2 and 1 <= j <= h - 2 and (i + j) % 2 == 0 else None)
    yuz_boya(img, P["top"], "alt", lambda i, j, w, h: golge(CAM, 1.1) if 1 <= i <= w - 2 and 1 <= j <= h - 2 else None)
    zirh(img, P["dizlik"], 24, ZIRH_A)
    zirh(img, P["uyluk"], 25)
    damar(img, P["uyluk"], ("on", "sag", "sol"), PEMBE, 5)


def uret():
    img = yeni(128, 64)
    kafa(img)
    govde(img)
    kollar(img)
    kaydet(img, "bosluk_gezgini")

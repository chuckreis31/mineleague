"""Kart Falcısı: geniş kenarlı şapka, dik yaka, kuşak, uzun ceket kuyruğu, ön etek parçaları ve manşet ek parçaları
(client/model/sampiyon/KartFalcisiModeli, 128x64) ve elde üç kartlık yelpaze (silah("kart_falcisi")). Renkler skinle aynı
aile (araclar/skin/kart_falcisi.py): koyu mor, altın, krem, kırmızı.

Tasarım (özgün): hafif yana yatık, geniş kenarlı koyu mor şapka (altın bant, bantta kırmızı taş); altın kenarlı mor dik yaka
(içi kırmızı astar); kırmızı kuşak + altın toka; ceketin arkada yere yakın uzun, yarık kuyruğu (altın biye, kırmızı astar),
önde bacaklara bağlı ceket etekleri; krem dantel manşet. Kartlar: arka yüz mor (altın çerçeve, ortada altın baklava),
ön yüz krem (kırmızı / mavi / altın simge).
"""
import math
import random

from _doku import *

MOR = (58, 26, 90)
MOR_A = (90, 42, 138)
MOR_K = (30, 12, 48)
ALTIN = (255, 208, 64)
ALTIN_K = (170, 120, 30)
KREM = (244, 236, 220)
KREM_K = (200, 188, 168)
KIRMIZI = (192, 42, 40)
KIRMIZI_K = (110, 20, 22)
MAVI = (50, 110, 220)

PARCALAR = {
    "kenar": (0, 0, 12, 1, 12),
    "tepe": (48, 0, 8, 4, 8),
    "bant": (80, 0, 9, 1, 9),
    "yaka": (0, 13, 10, 3, 6),
    **kemer_yerleri(0, 22),                 # kuşak, toka (28, 22)
    **pelerin_yerleri(48, 13, 9, 16),       # ceket kuyruğu
    "etek": (70, 13, 4, 9, 5),
    "manset": (0, 32, 5, 2, 5),
}
P = PARCALAR


def cerceve(img, yer, yz, renk):
    x0, y0, x1, y1 = yuz(*yer, yz)
    for x in range(x0, x1):
        for y in range(y0, y1):
            img.putpixel((x, y), golge(renk, 0.95) if x in (x0, x1 - 1) or y in (y0, y1 - 1) else (0, 0, 0, 0))


def zirh():
    img = yeni(128, 64)
    # Şapka: koyu mor keçe; kenarın üstü hafif dalgalı, altı koyu; tepe kıvrımlı, üstünde ortadan çukur; altın bant + kırmızı taş
    kumas_boya(img, P["kenar"], MOR_K, tohum=1, kivrim=3, kenar=None)
    yuz_boya(img, P["kenar"], "ust", lambda i, j, w, h: golge(MOR, 0.95 + 0.08 * math.sin(i * 1.1 + j * 0.7))
             if 0 < i < w - 1 and 0 < j < h - 1 else golge(MOR_A, 0.9))
    yuz_boya(img, P["kenar"], "alt", lambda i, j, w, h: golge(MOR_K, 0.6))
    kumas_boya(img, P["tepe"], MOR, tohum=2, kivrim=4, kenar=None)
    yuz_boya(img, P["tepe"], "ust", lambda i, j, w, h: golge(MOR_K, 0.9) if i in (3, 4) else golge(MOR_A, 0.85 - 0.03 * abs(j - 3.5)))
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, P["tepe"], yz, lambda i, j, w, h: golge(MOR_A, 0.85) if j == 0 else None)
    metal_boya(img, P["bant"], ALTIN, tohum=3, parlama=0.26, alt_kenar=0.6)
    yuz_boya(img, P["bant"], "on", lambda i, j, w, h: golge(KIRMIZI, 1.2) if i == w // 2 else None)
    # Dik yaka: mor dış, altın üst kenar; önü açık, içi kırmızı astar; üst / alt yalnız kenar
    kumas_boya(img, P["yaka"], MOR, tohum=4, kivrim=3, kenar=None)
    for yz in ("arka", "sag", "sol"):
        yuz_boya(img, P["yaka"], yz, lambda i, j, w, h: golge(ALTIN, 1.05) if j == 0 else None)

    def yaka_on(i, j, w, h):
        if i < 2 or i >= w - 2:
            if j == 0:
                return golge(ALTIN, 1.05)
            return golge(KIRMIZI if i in (1, w - 2) else MOR, 1.0 - 0.08 * j)
        return (0, 0, 0, 0)
    yuz_boya(img, P["yaka"], "on", yaka_on)
    cerceve(img, P["yaka"], "ust", KIRMIZI_K)
    cerceve(img, P["yaka"], "alt", MOR_K)
    # Kuşak: kırmızı ipek (çapraz kıvrım), altın toka (ortada mor taş)
    kumas_boya(img, P["kemer"], KIRMIZI, tohum=5, kivrim=2, kenar=None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(KIRMIZI_K, 1.0) if (i + j) % 3 == 0 else None)
    metal_boya(img, P["toka"], ALTIN, tohum=6, parlama=0.3)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(MOR_A, 1.1) if (i, j) == (1, 1) else None)
    # Ceket kuyruğu: dış mor + altın biye + iki altın düğme, ortası yarık; iç kırmızı astar
    kumas_boya(img, P["pelerin"], MOR, tohum=7, kivrim=3, kenar=ALTIN)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: (0, 0, 0, 0) if i == 4 and j >= 6 else golge(KIRMIZI_K, 0.9 + 0.08 * math.sin(i * 1.7)))
    yuz_boya(img, P["pelerin"], "arka", lambda i, j, w, h: (0, 0, 0, 0) if i == 4 and j >= 6 else
             (golge(ALTIN, 0.95) if i in (0, w - 1) else (golge(ALTIN, 1.2) if j == 1 and i in (2, 6) else
              (golge(MOR_A, 1.0) if (i + 2 * j) % 9 == 0 else None))))
    # Ön etek parçaları: mor, alt kenarda altın şerit, dış yanda altın düğme
    kumas_boya(img, P["etek"], MOR, tohum=8, kivrim=3, kenar=ALTIN)
    yuz_boya(img, P["etek"], "sag", lambda i, j, w, h: golge(ALTIN, 1.15) if i == 2 and j in (2, 5) else None)
    # Manşet: krem dantel (kenarda diş diş)
    kumas_boya(img, P["manset"], KREM, tohum=9, kivrim=2, kenar=None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["manset"], yz, lambda i, j, w, h: golge(KREM_K, 0.9) if j == h - 1 and i % 2 == 0 else None)
    kaydet(img, "kart_falcisi")


# --- Kart yelpazesi -----------------------------------------------------------------------------------------------------
# Eşya uzayı, y yukarı; kabza noktası x = z = 8, y ≈ 0. Kartlar ince (x 0,5), Y-Z düzleminde; z'de basamaklı yelpaze, her
# kart bir öncekinden 0,5 dışarıda (yüzler çakışmasın). (ad, x, y, z, w, h, d)
KARTLAR = [
    ("kart_mavi", 7.75, -0.5, 3.5, 0.5, 6, 4),
    ("kart_altin", 7.25, 1, 6, 0.5, 6, 4),
    ("kart_kirmizi", 6.75, -0.5, 8.5, 0.5, 6, 4),
]
SIMGE = {"kart_mavi": MAVI, "kart_altin": ALTIN, "kart_kirmizi": KIRMIZI}


def _yerlestir(kutular, en):
    u = v = raf = 0
    out = []
    for ad, x, y, z, w, h, d in kutular:
        gw, gh = 2 * (math.ceil(w) + math.ceil(d)), math.ceil(d) + math.ceil(h)
        if u + gw > en:
            u, v, raf = 0, v + raf, 0
        out.append((ad, x, y, z, w, h, d, u, v))
        u += gw
        raf = max(raf, gh)
    return out


def kartlar():
    doku = yeni(32, 32)
    kutular = _yerlestir(KARTLAR, 32)
    for ad, x, y, z, w, h, d, u, v in kutular:
        yer = (u, v, math.ceil(w), math.ceil(h), math.ceil(d))
        for yz in ("on", "arka", "ust", "alt"):          # ince kenarlar: altın yaldız
            boya(doku, yuz(*yer, yz), ALTIN_K, lambda i, j: 1.0 + 0.1 * (j % 2))

        def arka(i, j, w_, h_):
            if i in (0, w_ - 1) or j in (0, h_ - 1):
                return golge(ALTIN, 1.0)
            if abs(i - (w_ - 1) / 2) + abs(j - (h_ - 1) / 2) <= 1.0:
                return golge(ALTIN, 1.15)
            return golge(MOR if (i + j) % 2 else MOR_A, 1.0)

        def on(i, j, w_, h_):
            if i in (0, w_ - 1) or j in (0, h_ - 1):
                return golge(KREM_K, 1.0)
            if abs(i - (w_ - 1) / 2) + abs(j - (h_ - 1) / 2) <= 1.0:
                return golge(SIMGE[ad], 1.0)
            if (i, j) in ((1, 1), (w_ - 2, h_ - 2)):
                return golge(SIMGE[ad], 0.9)
            return golge(KREM, 1.0)
        yuz_boya(doku, yer, "sag", arka)
        yuz_boya(doku, yer, "sol", on)
    silah("kart_falcisi", [k[1:] for k in kutular], doku, tutus=TUTUS)


# Tutuş: kartlar el bileğinde dik (TUTUS_DIK gibi); birinci şahısta ekranın sağ altında, nişangâhtan uzak.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 3.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 3.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, 10], "translation": [2.0, 3.0, -2.0], "scale": [0.6, 0.6, 0.6]},
    "firstperson_lefthand": {"rotation": [0, 70, 10], "translation": [2.0, 3.0, -2.0], "scale": [0.6, 0.6, 0.6]},
}


def uret():
    zirh()
    kartlar()

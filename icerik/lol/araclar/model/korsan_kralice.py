"""Korsan Kraliçe: giysi ek parçaları (client/model/sampiyon/KorsanKraliceModeli, 128x64) ve iki çakmaklı tabanca
(silah("korsan_kralice") ana elde, yanSilah("korsan_kralice_sol") öbür elde). Renkler skinle aynı aile
(araclar/skin/korsan_kralice.py): bordo, altın, kara şapka keçesi, pembe tüy, kızıl-kahve saç, deri.

Tasarım (özgün): kara keçe üç köşeli şapka (kalkık kenarların üst kenarı altın şerit, tepe bandı altın), sol yanda arkaya
kıvrık pembe tüy (beyaz kök, koyu pembe uç); sırta inen dalgalı kızıl-kahve saç kütlesi ve yanaklarda bukleler (dalga
şeritleri, açık parıltı); altın tokalı kemer, beyaz dantel jabo; bordo ceketin arka eteği (altın kenar, ortada yırtmaç);
saçaklı altın apolet, altın şeritli katlı bordo manşet, diz üstünde açılan deri çizme konçları. Tabanca: pirinç namlu ve çan
ağız, koyu ceviz kundak ve eğri kabza, pirinç dipçik, çelik çakmak.

Tabanca eksenleri cifte_tabanca.py'deki gibi (ana: namlu +Y, kabza +X; sol: namlu +X, kabza −Y; sol el [0, -90, 0]).
"""
import math
import random

from _doku import *

KECE = (34, 28, 34)
KECE_A = (58, 48, 58)
ALTIN = (236, 188, 72)
BORDO = (128, 26, 44)
BORDO_A = (164, 44, 64)
BORDO_K = (74, 14, 26)
PEMBE = (246, 120, 176)
PEMBE_A = (255, 196, 222)
PEMBE_K = (198, 60, 128)
SAC = (138, 56, 30)
SAC_A = (184, 88, 46)
SAC_K = (86, 32, 18)
DANTEL = (240, 236, 228)
DERI = (110, 70, 40)
DERI_K = (64, 40, 24)
PIRINC = (214, 164, 72)
CEVIZ = (92, 54, 30)
CELIK = (170, 176, 188)

YER = {
    "tepe": (0, 0, 9, 4, 9),
    "kenar": (36, 0, 14, 4, 1),          # üç kalkık kenar aynı yer
    **tuy_yerleri(66, 0, 78, 0),
    "sac": (0, 13, 9, 13, 2),
    "bukle": (22, 13, 1, 10, 4),         # iki bukle aynı yer (sol ayna)
    **kemer_yerleri(0, 28),
    "jabo": (36, 6, 3, 3, 1),
    **pelerin_yerleri(0, 35, 10, 13),
    "apolet": (88, 0, 6, 1, 5),
    "sacak": (88, 6, 6, 2, 5),
    "bilek": (36, 12, 5, 2, 5),
    "konc": (56, 12, 5, 2, 5),
}
Y = YER


def kece_boya(img, yer, tohum, altin_ust=False):
    """Kara keçe: yumuşak benek, aşağı koyulaşma; altin_ust: yan yüzlerin üst satırı altın şerit."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fh = y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, fh - 1)
                c = golge(KECE_A if gur(x, y, tohum) > 0.72 else KECE, isik_ * (1.15 - 0.25 * t) * (1 + r.uniform(-0.06, 0.06)))
                if altin_ust and y == y0:
                    c = golge(ALTIN, isik_ * (1.15 if (x - x0) % 2 else 0.95))
                img.putpixel((x, y), c)
    boya(img, yuz(*yer, "ust"), golge(KECE_A, 1.0) if not altin_ust else golge(ALTIN, 1.0))
    boya(img, yuz(*yer, "alt"), golge(KECE, 0.7))


def sac_dalga(img, yer, tohum):
    """Dalgalı saç: aşağı akan, satırla kayan dalga şeritleri (açık / koyu), uçlarda kıvrım; üst / alt koyu."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                kay = int(round(1.2 * math.sin((y - y0) * 0.9 + tohum)))
                serit = (x - x0 + kay) % 3
                c = SAC_A if serit == 0 else (SAC_K if serit == 2 else SAC)
                img.putpixel((x, y), golge(c, isik_ * (1.08 - 0.12 * (y - y0) / max(1, y1 - y0 - 1)) * (1 + r.uniform(-0.04, 0.04))))
        if y1 - y0 > 4:   # uçlar: alt satırda dalgalı kesik
            for x in range(x0, x1):
                if (x - x0) % 3 == 1:
                    img.putpixel((x, y1 - 1), (0, 0, 0, 0))
    boya(img, yuz(*yer, "ust"), golge(SAC, 0.9))
    boya(img, yuz(*yer, "alt"), golge(SAC_K, 0.9))


def giysi():
    img = yeni(128, 64)
    # Şapka: tepe keçe + altın bant (alt satır), kenarlar keçe + altın üst şerit
    kece_boya(img, Y["tepe"], 1)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, Y["tepe"], yz, lambda i, j, w, h: golge(ALTIN, 1.05 if i % 2 else 0.9) if j == h - 1 else None)
    kece_boya(img, Y["kenar"], 2, altin_ust=True)
    yuz_boya(img, Y["kenar"], "on", lambda i, j, w, h: golge(ALTIN, 0.8) if j == 1 and i % 4 == 2 else None)
    # Tüy: pembe, kökte beyaz, uçta koyu pembe; yanlarda arkaya yatık lifler
    kumas_boya(img, Y["tuy"], PEMBE, tohum=3, kivrim=2, kenar=None)
    kumas_boya(img, Y["tuy_uc"], PEMBE_K, tohum=4, kivrim=2, kenar=None)
    for ad in ("tuy", "tuy_uc"):
        for yz in ("sag", "sol"):
            yuz_boya(img, Y[ad], yz, lambda i, j, w, h: golge(PEMBE_A, 1.0) if (j - i) % 3 == 0
                     else (golge(PEMBE_K, 0.95) if (j - i) % 3 == 2 else None))
    yuz_boya(img, Y["tuy"], "on", lambda i, j, w, h: golge(DANTEL, 1.0) if j >= h - 2 else None)
    # Saç
    sac_dalga(img, Y["sac"], 5)
    sac_dalga(img, Y["bukle"], 6)
    # Kemer + altın toka (kırmızı taş), jabo dantel (kat çizgileri)
    metal_boya(img, Y["kemer"], DERI_K, tohum=7, parlama=0.06, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, Y["kemer"], yz, lambda i, j, w, h: golge(ALTIN, 1.0) if j == 0 and i % 2 == 0 else None)
    metal_boya(img, Y["toka"], ALTIN, tohum=8, parlama=0.25)
    yuz_boya(img, Y["toka"], "on", lambda i, j, w, h: golge(BORDO_A, 1.2) if (i, j) == (1, 1) else None)
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        boya(img, yuz(*Y["jabo"], yz), DANTEL, lambda i, j: 0.82 if (i + j) % 2 else 1.0)
    # Ceket eteği: bordo, altın kenar, ortada yırtmaç, iç yüz koyu
    kumas_boya(img, Y["pelerin"], BORDO, tohum=9, kivrim=3, kenar=ALTIN)
    yuz_boya(img, Y["pelerin"], "on", lambda i, j, w, h: golge(BORDO_K, 0.95 + 0.08 * math.sin(i * 1.7)))

    def etek(i, j, w, h):
        if j >= h - 5 and i in (w // 2 - 1, w // 2):
            return (0, 0, 0, 0)
        if i in (0, w - 1):
            return golge(ALTIN, 0.95)
        return None
    for yz in ("on", "arka"):
        yuz_boya(img, Y["pelerin"], yz, etek)
    # Apolet: altın plaka (perçin), saçak: altın teller (arası saydam), altta düğüm
    metal_boya(img, Y["apolet"], ALTIN, tohum=10, parlama=0.25)
    u, v, w, h, d = Y["sacak"]
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, Y["sacak"], yz, lambda i, j, w, h: golge(ALTIN, 1.1 - 0.15 * j) if i % 2 == 0 else (0, 0, 0, 0))
    for yz in ("ust", "alt"):
        x0, y0, x1, y1 = yuz(*Y["sacak"], yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                kenar = x in (x0, x1 - 1) or y in (y0, y1 - 1)
                img.putpixel((x, y), golge(ALTIN, 0.8) if kenar else (0, 0, 0, 0))
    # Manşet: bordo, altın şerit ve düğme
    kumas_boya(img, Y["bilek"], BORDO_A, tohum=11, kivrim=3, kenar=None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, Y["bilek"], yz, lambda i, j, w, h: golge(ALTIN, 1.05) if j == 0 else None)
    yuz_boya(img, Y["bilek"], "sag", lambda i, j, w, h: golge(ALTIN, 1.3) if (i, j) == (2, 1) else None)
    # Çizme konçu: deri, üst kenar açık, ortada dikiş
    metal_boya(img, Y["konc"], DERI, tohum=12, parlama=0.1, alt_kenar=0.6)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, Y["konc"], yz, lambda i, j, w, h: golge(DERI, 1.35) if j == 0 else None)
    kaydet(img, "korsan_kralice")


# --- Tabancalar (yerel çerçeve: a = namlu, b = kabza ekseni, c = yan; cifte_tabanca.py ile aynı eşleme) ------------------
TABANCA = [
    ("namlu", 0, 11, -3.2, 1.6, 7.2, 1.6),
    ("agiz", 11, 1.2, -3.6, 2.4, 6.8, 2.4),
    ("kundak", -1, 8, -1.8, 1.2, 7.25, 1.5),
    ("kabza", -2.5, 2.5, -1.2, 4, 7.2, 1.6),
    ("dipcik", -3.2, 1.4, 2.2, 1.4, 7.1, 1.8),
    ("cakmak", -0.8, 1.2, -4.4, 1.4, 7.6, 0.8),
    ("koruma", 0.4, 1.4, -0.6, 1.4, 7.6, 0.8),
]


def eslestir(yerel, ana):
    out = []
    for ad, a0, la, b0, lb, c0, lc in yerel:
        if ana:
            out.append((ad, 8 + b0, a0, c0, lb, la, lc))
        else:
            out.append((ad, 8 + a0, -(b0 + lb), c0, la, lb, lc))
    return out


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


def tabanca(ad, ana):
    doku = yeni(64, 64)
    kutular = _yerlestir(eslestir(TABANCA, ana), 64)
    r = random.Random(71)
    for parca, x, y, z, w, h, d, u, v in kutular:
        yer = (u, v, math.ceil(w), math.ceil(h), math.ceil(d))
        if parca in ("kundak", "kabza"):
            for yz, isik_ in YAN_ISIK.items():
                x0, y0, x1, y1 = yuz(*yer, yz)
                for xx in range(x0, x1):
                    for yy in range(y0, y1):
                        damar = (yy - y0 + (xx - x0)) % 3 == 0
                        doku.putpixel((xx, yy), golge(CEVIZ, isik_ * (0.8 if damar else 1.08) * (1 + r.uniform(-0.04, 0.04))))
            boya(doku, yuz(*yer, "ust"), golge(CEVIZ, 1.2))
            boya(doku, yuz(*yer, "alt"), golge(CEVIZ, 0.6))
        elif parca == "cakmak":
            metal_kutu(doku, yer, CELIK, r, isik=1.0, parlama=0.2)
        else:
            metal_kutu(doku, yer, PIRINC, r, isik=1.0, parlama=0.28)
            if parca == "agiz":   # çan ağzın içi koyu
                x0, y0, x1, y1 = yuz(*yer, "ust" if ana else "on")
                for xx in range(x0 + 1, x1 - 1):
                    for yy in range(y0 + 1, y1 - 1):
                        doku.putpixel((xx, yy), golge(KECE, 0.6))
            if parca == "namlu":   # namluda iki halka
                for yz in ("on", "arka", "sag", "sol"):
                    x0, y0, x1, y1 = yuz(*yer, yz)
                    if (y1 - y0) >= (x1 - x0):
                        for yy in (y0 + 2, y1 - 3):
                            for xx in range(x0, x1):
                                doku.putpixel((xx, yy), golge(PIRINC, 0.7))
                    else:
                        for xx in (x0 + 2, x1 - 3):
                            for yy in range(y0, y1):
                                doku.putpixel((xx, yy), golge(PIRINC, 0.7))
    silah(ad, [k[1:] for k in kutular], doku, tutus=TUTUS_ANA if ana else TUTUS_YAN)


# Birinci şahıs: cifte_tabanca.py'deki gibi (ana tabancada x −80 namluyu ekranın içine çevirir; sol el bağlamında y ters).
TUTUS_ANA = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, -90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [-80, 90, 0], "translation": [2.5, 2.0, -4.0], "scale": [0.45, 0.45, 0.45]},
    "firstperson_lefthand": {"rotation": [-80, -90, 0], "translation": [2.5, 2.0, -4.0], "scale": [0.45, 0.45, 0.45]},
}
TUTUS_YAN = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, -90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 90, -10], "translation": [2.5, 2.0, -4.0], "scale": [0.45, 0.45, 0.45]},
    "firstperson_lefthand": {"rotation": [0, -90, 10], "translation": [2.5, 2.0, -4.0], "scale": [0.45, 0.45, 0.45]},
}


def uret():
    giysi()
    tabanca("korsan_kralice", True)
    tabanca("korsan_kralice_sol", False)

"""Dört Kurşun: maske, saç kabuğu, dik yaka, çiçek iğnesi, kemer, ceket eteği / kuyruğu, tek omuzluk, manşet ve çizme ağzı
ek parçaları (client/model/sampiyon/DortKursunModeli, 128x64) ve elde uzun namlulu tabanca (silah("dort_kursun")). Renkler
skinle aynı aile (araclar/skin/dort_kursun.py): bordo, krem, altın, koyu kızıl saç, siyah.

Tasarım (özgün): yüzün alt yarısını örten krem sahne maskesi; sağ yarıda yukarı kıvrık gülen kırmızı ağız, sol yarıda düz
çizgi, ortada altın dikiş, göz deliklerinde kızıl parıltı; taranmış koyu kızıl saç; krem dik yaka (içi bordo astar, altın
kenar), kırmızı çiçekli yaka iğnesi; altın tokalı koyu kemer; bordo ceketin önde iki parçalı eteği, arkada yarık uzun kuyruğu
(altın biye, krem astar); sol omuzda altın kakmalı tek omuzluk; altın manşet; siyah çizme ağzı.
Tabanca: krem fildişi kabza (kırmızı taş), altın işlemeli kara gövde, dört kızıl gözlü altın silindir, uzun kara namlu
(altın bilezik, üstünde altın sırt), çiçek biçimli altın namlu ağzı.
"""
import math
import random

from _doku import *

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
BORDO = (106, 16, 32)
BORDO_A = (138, 26, 44)
BORDO_K = (58, 8, 18)
KREM = (244, 232, 208)
KREM_K = (196, 178, 150)
ALTIN = (224, 176, 64)
ALTIN_K = (150, 104, 30)
KIRMIZI = (192, 24, 40)
KIRMIZI_A = (255, 80, 96)
SAC = (58, 20, 16)
SAC_K = (32, 10, 8)
SIYAH = (26, 20, 24)
CELIK = (40, 36, 46)
FILDISI = (236, 224, 196)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "maske": (0, 0, 9, 5, 1),
    "sac": (24, 0, 9, 2, 9),
    "cicek": (62, 0, 2, 2, 1),
    **omuzluk_yerleri(80, 0),               # omuz (80, 0), lam1 (80, 11); lam2 / kanat Java'da yok
    "yaka": (0, 12, 10, 3, 6),
    **kemer_yerleri(0, 22),                 # kemer, toka (28, 22)
    **pestamal_yerleri(36, 22, 8, 7),       # etek
    **pelerin_yerleri(56, 22, 9, 15),       # ceket kuyruğu
    "bilek": (0, 32, 5, 2, 5),
    "cizme": (24, 32, 5, 2, 5),
}
for _ad in ("lam2", "kanat"):
    PARCALAR.pop(_ad)
P = PARCALAR


def cerceve(img, yer, yz, renk):
    """Üstü / altı açık halkanın yüzü: yalnız 1 piksellik dış kenar (DokuDenetimi boş saymasın)."""
    x0, y0, x1, y1 = yuz(*yer, yz)
    for x in range(x0, x1):
        for y in range(y0, y1):
            kenar = x in (x0, x1 - 1) or y in (y0, y1 - 1)
            img.putpixel((x, y), golge(renk, 0.95) if kenar else (0, 0, 0, 0))


def zirh():
    img = yeni(128, 64)
    # Maske: krem, kenarda hafif gölge; göz delikleri (üst satır) koyu + kızıl parıltı; sağda (model −x = resmin solu) gülen
    # kırmızı ağız, solda düz çizgi; ortada altın dikiş
    kumas_boya(img, P["maske"], KREM, tohum=1, kivrim=5, kenar=None)

    def maske_on(i, j, w, h):
        if i == w // 2:
            return golge(ALTIN, 1.05 - 0.05 * j)
        if j == 1 and i in (1, 2, 6, 7):
            return golge(KIRMIZI_A, 1.0) if i in (2, 6) else golge((32, 6, 8), 1.0)
        if i < w // 2 and (i, j) in ((1, 2), (2, 3), (3, 3)):
            return golge(KIRMIZI, 1.0)
        if i > w // 2 and j == 3 and i in (5, 6, 7):
            return golge(BORDO_K, 1.0)
        if i in (0, w - 1) or j == h - 1:
            return golge(KREM_K, 0.95)
        return None
    yuz_boya(img, P["maske"], "on", maske_on)
    for yz in ("sag", "sol", "ust", "alt", "arka"):
        yuz_boya(img, P["maske"], yz, lambda i, j, w, h: golge(KREM_K, 0.9 if (i + j) % 2 else 0.85))
    # Saç kabuğu: koyu kızıl, geriye taranmış lifler; üstte ortadan ayrık
    sac_boya(img, P["sac"], SAC, SAC_K, tohum=2)
    yuz_boya(img, P["sac"], "ust", lambda i, j, w, h: golge(SAC_K, 0.9) if i == w // 2 - 1 else
             golge(SAC, 1.0 + 0.16 * math.sin(i * 1.4 + j * 0.3)))
    # Çiçek iğnesi: kırmızı taç, altın göbek
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        boya(img, yuz(*P["cicek"], yz), KIRMIZI, lambda i, j: 0.85 + 0.15 * ((i + j) % 2))
    yuz_boya(img, P["cicek"], "on", lambda i, j, w, h: golge(ALTIN, 1.1) if (i, j) == (0, 0) else golge(KIRMIZI_A, 0.95))
    # Dik yaka: krem dış yüz (altın üst kenar), önü açık (iki yan sütun), içi bordo astar; üst / alt yüz yalnız kenar
    kumas_boya(img, P["yaka"], KREM, tohum=3, kivrim=3, kenar=None)
    for yz in ("arka", "sag", "sol"):
        yuz_boya(img, P["yaka"], yz, lambda i, j, w, h: golge(ALTIN, 1.05) if j == 0 else None)

    def yaka_on(i, j, w, h):
        if i < 2 or i >= w - 2:
            if j == 0:
                return golge(ALTIN, 1.05)
            return golge(BORDO if i in (1, w - 2) else KREM, 1.0 - 0.08 * j)
        return (0, 0, 0, 0)
    yuz_boya(img, P["yaka"], "on", yaka_on)
    cerceve(img, P["yaka"], "ust", BORDO_K)
    cerceve(img, P["yaka"], "alt", KREM_K)
    # Kemer: kara deri, altın toka (ortada kırmızı taş)
    metal_boya(img, P["kemer"], SIYAH, tohum=4, parlama=0.06, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(ALTIN_K, 0.9) if j == 0 and i % 3 == 0 else None)
    metal_boya(img, P["toka"], ALTIN, tohum=5, parlama=0.3)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(KIRMIZI, 1.15) if (i, j) == (1, 1) else None)
    # Ceket eteği (önde): bordo, altın biye, ortada yarık; iç yüz krem astar
    kumas_boya(img, P["etek"], BORDO, tohum=6, kivrim=3, kenar=ALTIN)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: (0, 0, 0, 0) if i in (3, 4) and j >= 3 else
             (golge(BORDO_K, 0.9) if i in (2, 5) and j >= 2 else (golge(ALTIN, 1.15) if i in (1, 6) and j == 1 else None)))
    yuz_boya(img, P["etek"], "arka", lambda i, j, w, h: (0, 0, 0, 0) if i in (3, 4) and j >= 3 else golge(KREM_K, 0.9))
    # Ceket kuyruğu (arkada): dış yüz bordo + altın biye + iki altın düğme, ortası yarık; iç yüz krem astar
    kumas_boya(img, P["pelerin"], BORDO, tohum=7, kivrim=3, kenar=ALTIN)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: (0, 0, 0, 0) if i == 4 and j >= 5 else golge(KREM_K, 0.85 + 0.06 * math.sin(i * 1.7)))
    yuz_boya(img, P["pelerin"], "arka", lambda i, j, w, h: (0, 0, 0, 0) if i == 4 and j >= 5 else
             (golge(ALTIN, 0.95) if i in (0, w - 1) else (golge(ALTIN, 1.2) if j == 1 and i in (2, 6) else
              (golge(BORDO_A, 1.0) if (i + j) % 5 == 0 else None))))
    # Tek omuzluk: altın kubbe, bordo kakma; lam bordo, altın kenar
    metal_boya(img, P["omuz"], ALTIN, tohum=8, parlama=0.28, alt_kenar=0.55)
    yuz_boya(img, P["omuz"], "ust", lambda i, j, w, h: golge(BORDO, 1.0) if (i + j) % 4 == 0 and 0 < i < w - 1 and 0 < j < h - 1 else None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["omuz"], yz, lambda i, j, w, h: golge(KIRMIZI, 1.0) if j == 1 and i == w // 2 else None)
    metal_boya(img, P["lam1"], BORDO, tohum=9, parlama=0.12, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["lam1"], yz, lambda i, j, w, h: golge(ALTIN, 1.0) if j == h - 1 else None)
    # Manşet: altın, ortasında bordo şerit; çizme ağzı: siyah deri, üst kenar açık
    metal_boya(img, P["bilek"], ALTIN, tohum=10, parlama=0.22)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["bilek"], yz, lambda i, j, w, h: golge(BORDO, 1.0) if j == 1 and i % 2 == 0 else None)
    metal_boya(img, P["cizme"], SIYAH, tohum=11, parlama=0.1, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["cizme"], yz, lambda i, j, w, h: golge((70, 60, 66), 1.0) if j == 0 else None)
    kaydet(img, "dort_kursun")


# --- Tabanca ------------------------------------------------------------------------------------------------------------
# Eksenler cifte_tabanca.py'deki gibi (MC 26.3 ItemInHandLayer + TUTUS_DIK zinciri): ana elde namlu eşya +Y, kabza +X;
# silah kemiği −88 ile namlu kolun uzantısı. Yerel çerçeve: a = namlu ekseni (0 = el), b = kabza ekseni (+ = kabzanın
# ucu; namlu −b'de, elin üstünde), c = yan (z). (ad, a0, la, b0, lb, c0, lc)
TABANCA = [
    ("kabza", -1.8, 2, -1.6, 4, 7.25, 1.5),
    ("topuz", -2.1, 2.6, 2.4, 0.8, 7.1, 1.8),
    ("govde", -2.2, 5, -3.6, 2, 7.1, 1.8),
    ("silindir", 0.4, 2.6, -4, 2.8, 6.8, 2.4),
    ("namlu", 3, 8, -3.5, 1.4, 7.3, 1.4),
    ("sirt", 3, 7.5, -3.9, 0.4, 7.5, 1),
    ("bilezik", 6.4, 0.8, -3.8, 2, 7.0, 2),
    ("agiz", 10.6, 1.2, -4, 2.4, 6.8, 2.4),
    ("koruma", 0.2, 1.6, -1.6, 1.2, 7.6, 0.6),
    ("cekic", -2.8, 0.8, -3.9, 1, 7.5, 1),
    ("arpacik", 9.8, 0.6, -4.5, 0.6, 7.7, 0.6),
]


def eslestir(yerel):
    """Yerel kutuları eşya uzayına (ana el: namlu +Y, kabza +X)."""
    return [(ad, 8 + b0, a0, c0, lb, la, lc) for ad, a0, la, b0, lb, c0, lc in yerel]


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


def tabanca():
    doku = yeni(64, 64)
    kutular = _yerlestir(eslestir(TABANCA), 64)
    r = random.Random(17)
    for parca, x, y, z, w, h, d, u, v in kutular:
        yer = (u, v, math.ceil(w), math.ceil(h), math.ceil(d))
        if parca == "kabza":
            # fildişi kabza: boyuna damar, ortada kırmızı taş, altın çerçeve
            for yz, isik_ in YAN_ISIK.items():
                x0, y0, x1, y1 = yuz(*yer, yz)
                for xx in range(x0, x1):
                    for yy in range(y0, y1):
                        dalga = math.sin((xx - x0) * 1.3 + (yy - y0) * 0.6)
                        doku.putpixel((xx, yy), golge(FILDISI, isik_ * (1.0 + 0.06 * dalga)))
                if yz in ("sag", "sol"):
                    doku.putpixel((x0 + (x1 - x0) // 2, y0 + (y1 - y0) // 2), golge(KIRMIZI, 1.1))
            boya(doku, yuz(*yer, "ust"), golge(ALTIN, 1.0))
            boya(doku, yuz(*yer, "alt"), golge(ALTIN_K, 0.9))
        elif parca == "govde":
            # kara gövde, altın kakma çizgileri
            metal_kutu(doku, yer, CELIK, r, isik=1.05, parlama=0.18)
            for yz in ("on", "arka", "sag", "sol"):
                x0, y0, x1, y1 = yuz(*yer, yz)
                for xx in range(x0, x1):
                    for yy in range(y0, y1):
                        i, j = xx - x0, yy - y0
                        if (i + j) % 3 == 0 and 0 < j < y1 - y0 - 1:
                            doku.putpixel((xx, yy), golge(ALTIN, 0.95))
        elif parca == "silindir":
            # altın silindir, dört kızıl göz (her yanda bir)
            metal_kutu(doku, yer, ALTIN, r, isik=1.0, parlama=0.3)
            for yz in ("on", "arka", "sag", "sol"):
                x0, y0, x1, y1 = yuz(*yer, yz)
                doku.putpixel((x0 + (x1 - x0) // 2, y0 + (y1 - y0) // 2), golge(KIRMIZI_A, 1.0))
        elif parca == "namlu":
            metal_kutu(doku, yer, CELIK, r, isik=1.1, parlama=0.22)
            for yz in ("sag", "sol", "on", "arka"):     # cilalı çizgi
                x0, y0, x1, y1 = yuz(*yer, yz)
                for yy in range(y0, y1):
                    doku.putpixel((x0, yy), golge(CELIK, 1.6 if (yy - y0) % 5 else 1.2))
        elif parca == "agiz":
            # çiçek biçimli namlu ağzı: altın, uçta koyu delik, kenarda kırmızı taç
            metal_kutu(doku, yer, ALTIN, r, isik=1.05, parlama=0.25)
            x0, y0, x1, y1 = yuz(*yer, "ust")
            for xx in range(x0, x1):
                for yy in range(y0, y1):
                    ic = x0 < xx < x1 - 1 and y0 < yy < y1 - 1
                    doku.putpixel((xx, yy), (16, 10, 12) if ic else golge(KIRMIZI, 1.0))
        else:
            metal_kutu(doku, yer, ALTIN, r, isik=1.05, parlama=0.25)
    silah("dort_kursun", [k[1:] for k in kutular], doku, tutus=TUTUS)


# Tutuş (cifte_tabanca.py → TUTUS_ANA ile aynı): birinci şahısta x −80 namluyu ekranın içine çevirir; sol el bağlamında
# MC y'yi eksiler, aynı eşleme için y ters yazılır.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, -90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [-80, 90, 0], "translation": [2.5, 1.5, -4.0], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [-80, -90, 0], "translation": [2.5, 1.5, -4.0], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    zirh()
    tabanca()

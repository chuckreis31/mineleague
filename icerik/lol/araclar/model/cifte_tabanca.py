"""Çifte Tabanca: palto ek parçaları (client/model/sampiyon/CifteTabancaModeli, 128x64) ve iki ışık tabancası
(silah("cifte_tabanca") ana elde, yanSilah("cifte_tabanca_sol") öbür elde). Renkler skinle aynı aile
(araclar/skin/cifte_tabanca.py): gece laciverti-kömür palto, gümüş, soluk altın ışık, koyu deri.

Tasarım (özgün): düz tepeli kısa siyah saç, sivri keçi sakalı; dik palto yakası (içi koyu kırmızı astar, dışı kömür, gümüş
kenar), ışık saçan kolye taşı, gümüş tokalı kemer; arka etek baldıra iner (alt kenarı gümüş şerit, ortasında yırtmaç), ön
etek parçaları ortadan yarık; katlı manşet (gümüş düğme), çizme kıvrımı. Tabanca: beyaz-gümüş gövde, kara kabza, namlu
üstünde ve ağzında soluk altın ışık şeridi.

Tabanca eksenleri (MC 26.3 ItemInHandLayer + TUTUS_DIK zincirinden): eşya +X = kol boyunca aşağı (elde kabza yönü), +Y =
kolun önü (silah 0'da namlu öne), Z = yan. Ana tabanca namlu +Y, kabza +X (silah kemiği −88 ile namlu kolun uzantısı).
Öbür elin silah kemiği yok: sol tabanca namlu +X (kolun doğrultusu), kabza −Y; kol öne kalkınca namlu da öne bakar.
Sol el bağlamında (ana silah sol elli oyuncuda da) display y dönüşü ters yazılır ([0, -90, 0]; MC sol elde y'yi eksiler).
"""
import math
import random

from _doku import *

KOMUR = (40, 42, 52)
KOMUR_A = (62, 64, 80)
KOMUR_K = (22, 22, 30)
ASTAR = (110, 30, 40)
GUMUS = (204, 210, 222)
GUMUS_K = (130, 136, 152)
CELIK_K = (78, 82, 96)
ISIK = (255, 236, 170)
ISIK_A = (255, 252, 228)
SAC = (24, 20, 20)
DERI = (58, 40, 30)

YER = {
    "sac": (0, 0, 9, 2, 9),
    "sakal": (36, 0, 2, 2, 1),
    "kolye": (42, 0, 1, 2, 1),
    "yaka": (0, 11, 10, 3, 6),
    **kemer_yerleri(0, 20),
    **pelerin_yerleri(0, 27, 9, 17),
    "etek": (36, 4, 4, 9, 5),
    "manset": (54, 0, 5, 3, 5),
    "cizme": (54, 8, 5, 1, 5),
}
Y = YER


def cerceve(img, yer, yz, renk, kalin=1, yanlar_only=False):
    u, v, w, h, d = yer
    x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
    for x in range(x0, x1):
        for y in range(y0, y1):
            if yanlar_only:
                kenar = x < x0 + kalin or x >= x1 - kalin
            else:
                kenar = x < x0 + kalin or x >= x1 - kalin or y < y0 + kalin or y >= y1 - kalin
            img.putpixel((x, y), golge(renk, 0.95) if kenar else (0, 0, 0, 0))


def palto_kumas(img, yer, tohum, kivrim=3):
    """Koyu palto yünü: ince çapraz örgü ışıltısı, dikey kıvrım, aşağı koyulaşma."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fh = y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, fh - 1)
                faz = (x - x0 + (y - y0) * 0.18) * 2 * math.pi / kivrim
                oran = isik_ * (1.1 - 0.22 * t) * (1 + 0.14 * math.sin(faz)) * (1 + r.uniform(-0.05, 0.05))
                c = golge(KOMUR_A if (x - x0 - (y - y0)) % 7 == 0 else KOMUR, oran)
                img.putpixel((x, y), c)
    boya(img, yuz(*yer, "ust"), golge(KOMUR, 1.0))
    boya(img, yuz(*yer, "alt"), golge(KOMUR_K, 0.9))


def palto():
    img = yeni(128, 64)
    # Saç: düz tepe (siyah, kısa lifler), yanlarda kesik çizgi
    sac_boya(img, Y["sac"], SAC, (8, 6, 6), tohum=1)
    x0, y0, x1, y1 = yuz(*Y["sac"], "ust")
    for x in range(x0, x1):
        for y in range(y0, y1):
            img.putpixel((x, y), golge(SAC, 1.3 if (x + y) % 3 == 0 else 1.0))
    sac_boya(img, Y["sakal"], SAC, (6, 4, 4), tohum=2)
    # Kolye: soluk altın ışık taşı (ortası beyaz)
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        boya(img, yuz(*Y["kolye"], yz), ISIK, lambda i, j: 1.0 - 0.1 * j)
    yuz_boya(img, Y["kolye"], "on", lambda i, j, w, h: golge(ISIK_A, 1.0) if j == 0 else None)
    # Yaka: dış yüzler kömür, gümüş üst kenar; önü açık (yalnız iki yan sütun), içi koyu kırmızı astar (ön yüz kenarları)
    palto_kumas(img, Y["yaka"], 3)
    for yz in ("arka", "sag", "sol"):
        yuz_boya(img, Y["yaka"], yz, lambda i, j, w, h: golge(GUMUS, 1.05) if j == 0 else None)

    def yaka_on(i, j, w, h):
        if i < 2 or i >= w - 2:
            return golge(ASTAR if i in (1, w - 2) else KOMUR, 1.0 - 0.08 * j) if j > 0 else golge(GUMUS, 1.05)
        return (0, 0, 0, 0)
    yuz_boya(img, Y["yaka"], "on", yaka_on)
    cerceve(img, Y["yaka"], "ust", ASTAR)
    cerceve(img, Y["yaka"], "alt", KOMUR_K)
    # Kemer: koyu deri, gümüş toka (ortada ışık taşı)
    metal_boya(img, Y["kemer"], DERI, tohum=4, parlama=0.05, alt_kenar=0.6)
    metal_boya(img, Y["toka"], GUMUS, tohum=5, parlama=0.25)
    yuz_boya(img, Y["toka"], "on", lambda i, j, w, h: golge(ISIK, 1.0) if (i, j) == (1, 1) else None)
    # Arka etek: dış yüz (arka) kömür + gümüş alt şerit + ortada yırtmaç; iç yüz koyu kırmızı astar
    palto_kumas(img, Y["pelerin"], 6, kivrim=4)
    yuz_boya(img, Y["pelerin"], "on", lambda i, j, w, h: golge(ASTAR, 0.8 + 0.08 * math.sin(i * 1.7)))

    def etek_alt(i, j, w, h):
        if j >= h - 5 and i == w // 2:
            return (0, 0, 0, 0)                         # yırtmaç
        if j == h - 2:
            return golge(GUMUS, 0.95)
        if j == 0:
            return golge(KOMUR_A, 1.1)
        return None
    for yz in ("on", "arka"):
        yuz_boya(img, Y["pelerin"], yz, etek_alt)
    # Ön etek parçaları: palto, alt kenarda gümüş şerit, dış yanda iki gümüş düğme
    palto_kumas(img, Y["etek"], 7)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, Y["etek"], yz, lambda i, j, w, h: golge(KOMUR_A, 1.15) if j == h - 1 else None)
    yuz_boya(img, Y["etek"], "sag", lambda i, j, w, h: golge(GUMUS, 1.15) if i == 1 and j in (2, 5) else None)
    # Manşet: katlı palto kumaşı, gümüş kenar ve düğme
    palto_kumas(img, Y["manset"], 8)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, Y["manset"], yz, lambda i, j, w, h: golge(GUMUS, 1.0) if j == 0 else (golge(GUMUS, 1.2) if (j == 1 and i == w // 2) else None))
    metal_boya(img, Y["cizme"], DERI, tohum=9, parlama=0.05, alt_kenar=0.7)
    kaydet(img, "cifte_tabanca")


# --- Tabancalar ---------------------------------------------------------------------------------------------------------
# Yerel çerçeve: a = namlu ekseni (0 = el), b = kabza ekseni (+ = kabzanın ucu; namlu −b'de, elin üstünde), c = yan (z).
# (ad, a0, la, b0, lb, c0, lc)
TABANCA = [
    ("govde", -1.5, 8, -3.4, 1.8, 7.2, 1.6),
    ("agiz", 6.5, 1, -3.6, 2.2, 7, 2),
    ("alt", 1, 4.5, -1.6, 0.8, 7.4, 1.2),
    ("kabza", -1.5, 2, -1.6, 3.8, 7.25, 1.5),
    ("koruma", 0.5, 1.2, -0.8, 1.4, 7.6, 0.8),
    ("serit", -0.5, 6.5, -3.7, 0.3, 7.7, 0.6),
    ("cekic", -2.3, 0.8, -3.2, 1, 7.5, 1),
]


def eslestir(yerel, ana):
    """Yerel kutuları eşya uzayına: ana = namlu +Y, kabza +X; sol (öbür el) = namlu +X, kabza −Y."""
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
    r = random.Random(61)
    for parca, x, y, z, w, h, d, u, v in kutular:
        yer = (u, v, math.ceil(w), math.ceil(h), math.ceil(d))
        if parca in ("serit", "agiz"):
            for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
                boya(doku, yuz(*yer, yz), ISIK, lambda i, j: 1.0 + 0.04 * ((i + j) % 2))
            if parca == "agiz":
                for yz in ("ust", "alt", "on", "arka", "sag", "sol"):
                    x0, y0, x1, y1 = yuz(*yer, yz)
                    for xx in range(x0, x1):
                        for yy in range(y0, y1):
                            if xx in (x0, x1 - 1) or yy in (y0, y1 - 1):
                                doku.putpixel((xx, yy), golge(GUMUS, 1.0))
                            else:
                                doku.putpixel((xx, yy), golge(ISIK_A, 1.0))
        elif parca == "kabza":
            for yz, isik_ in YAN_ISIK.items():
                x0, y0, x1, y1 = yuz(*yer, yz)
                for xx in range(x0, x1):
                    for yy in range(y0, y1):
                        tirtik = (xx + yy) % 2 == 0
                        doku.putpixel((xx, yy), golge(KOMUR_K if tirtik else KOMUR, isik_ * 1.1))
            boya(doku, yuz(*yer, "ust"), golge(GUMUS, 0.9))
            boya(doku, yuz(*yer, "alt"), golge(GUMUS_K, 0.8))
        elif parca == "govde":
            # namlu gövdesi: koyu çelik, kenarları gümüş, yanda iki ışık yarığı
            metal_kutu(doku, yer, CELIK_K, r, isik=1.0, parlama=0.2)
            for yz in ("on", "arka", "sag", "sol"):
                x0, y0, x1, y1 = yuz(*yer, yz)
                uzun_y = (y1 - y0) >= (x1 - x0)
                for xx in range(x0, x1):
                    for yy in range(y0, y1):
                        i, j = xx - x0, yy - y0
                        kenar = (i in (0, x1 - x0 - 1)) if uzun_y else (j in (0, y1 - y0 - 1))
                        if kenar:
                            doku.putpixel((xx, yy), golge(GUMUS, 1.05))
                        elif (j if uzun_y else i) % 3 == 1:
                            doku.putpixel((xx, yy), golge(ISIK, 0.9))
        else:
            metal_kutu(doku, yer, GUMUS, r, isik=1.0, parlama=0.22)
    tutus = TUTUS_ANA if ana else TUTUS_YAN
    silah(ad, [k[1:] for k in kutular], doku, tutus=tutus)


# Birinci şahıs: ana tabancada x −80 namluyu ekranın içine çevirir; öbür tabanca (namlu +X) için y 90 yeter. Sol el
# bağlamında MC y / z'yi eksiler: aynı eşlemeyi korumak için y ters yazılır.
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
    palto()
    tabanca("cifte_tabanca", True)
    tabanca("cifte_tabanca_sol", False)

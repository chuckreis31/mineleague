"""Gece Avcısı: giysi ek parçaları (client/model/sampiyon/GeceAvcisiModeli, 128x64) ve elde küçük arbalet
(silah("gece_avcisi")). Renkler skinle aynı aile (araclar/skin/gece_avcisi.py): gece moru, gümüş, kızıl ışık, koyu deri.

Tasarım (özgün): önü açık, tepesi iki boğumla arkaya kıvrılan sivri mor kapüşon (ön kenarı gümüş şerit); yüzü kesen siyah
çerçeveli kızıl ışıklı vizör; ensede ve iki yanda yükselen dik gümüş yaka (içi mor); gümüş tokalı kemer, arka kalçada deri
cıvata kesesi ve kızıl uçlu cıvatalar; uzun mor pelerin (iç yüzü koyu, alt ortası yırtmaçlı, kenarı gümüş); önkolda yüzgeçli
gümüş koruyucu; gümüş dizlik, deri çizme kıvrımı. Arbalet: koyu mor ahşap gövde, gümüş yay kolları ve namlu ağzı, gümüş
kiriş, üstte kızıl uçlu cıvata.
"""
import math
import random

from _doku import *

MOR = (88, 50, 128)
MOR_A = (124, 80, 170)
MOR_K = (44, 24, 70)
GUMUS = (200, 206, 222)
GUMUS_K = (126, 132, 152)
KIZIL = (236, 44, 84)
KIZIL_A = (255, 150, 176)
SIYAH = (26, 22, 32)
DERI = (82, 56, 44)
DERI_K = (46, 30, 24)
AHSAP = (70, 46, 74)

YER = {
    "kapus": (0, 0, 9, 8, 9),
    "kapus_ucu": (36, 0, 5, 3, 5),
    "kapus_ucu2": (56, 0, 3, 4, 3),
    "kapus_ucu3": (68, 9, 1, 3, 1),
    "vizor": (36, 8, 10, 2, 1),
    "yaka_arka": (0, 17, 11, 6, 1),
    **kemer_yerleri(0, 27),
    "kese": (38, 17, 3, 4, 2),
    "civata": (48, 17, 1, 2, 1),
    **pelerin_yerleri(0, 34, 10, 17),
    "koruyucu": (68, 0, 5, 4, 5),
    "yuzgec": (88, 0, 1, 3, 2),
    **{"dizlik": (94, 0, 3, 3, 2)},
    "cizme": (72, 9, 5, 1, 5),
}
Y = YER


def cerceve(img, yer, yz, renk):
    u, v, w, h, d = yer
    x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
    for x in range(x0, x1):
        for y in range(y0, y1):
            kenar = x in (x0, x1 - 1) or y in (y0, y1 - 1)
            img.putpixel((x, y), golge(renk, 0.9) if kenar else (0, 0, 0, 0))


def mor_kumas(img, yer, tohum, kivrim=3, isik_ust=1.08):
    """Mor kumaş: çapraz dokuma ışıltısı (açık / koyu çapraz çizgiler), dikey kıvrım, aşağı koyulaşma."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fh = y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, fh - 1)
                faz = (x - x0 + (y - y0) * 0.2) * 2 * math.pi / kivrim
                oran = isik_ * (isik_ust - 0.24 * t) * (1 + 0.12 * math.sin(faz)) * (1 + r.uniform(-0.04, 0.04))
                c = golge(MOR, oran)
                if (x - x0 + y - y0) % 5 == 0:
                    c = golge(MOR_A, oran)
                img.putpixel((x, y), c)
    boya(img, yuz(*yer, "ust"), golge(MOR, 0.95))
    boya(img, yuz(*yer, "alt"), golge(MOR_K, 0.8))


def giysi():
    img = yeni(128, 64)
    # Kapüşon: mor, ön ve alt yüz yalnız çerçeve (ön çerçeve gümüş şerit)
    mor_kumas(img, Y["kapus"], 1)
    cerceve(img, Y["kapus"], "on", GUMUS)
    cerceve(img, Y["kapus"], "alt", MOR_K)
    for yz in ("sag", "sol"):   # yanların ön kenarında gümüş şerit
        yuz_boya(img, Y["kapus"], yz, lambda i, j, w, h: golge(GUMUS, 1.0 - 0.03 * j) if (i == (w - 1 if yz == "sag" else 0)) else None)
    mor_kumas(img, Y["kapus_ucu"], 2)
    mor_kumas(img, Y["kapus_ucu2"], 3)
    metal_boya(img, Y["kapus_ucu3"], GUMUS, tohum=14, parlama=0.3)
    yuz_boya(img, Y["kapus_ucu2"], "ust", lambda i, j, w, h: golge(GUMUS, 1.05) if i == 1 and j == 1 else None)
    # Vizör: siyah çerçeve, ortada kızıl ışıklı mercek (iki göz, ortası köprü), üst kenarda parlama
    u, v, w, h, d = Y["vizor"]
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        boya(img, yuz(*Y["vizor"], yz), SIYAH, lambda i, j: 1.0 + 0.3 * (j == 0))
    yuz_boya(img, Y["vizor"], "on", lambda i, j, w, h: (golge(KIZIL_A, 1.0) if j == 0 else golge(KIZIL, 1.05))
             if 1 <= i <= 8 and i not in (4, 5) else (golge(KIZIL, 0.6) if i in (4, 5) and j == 1 else None))
    for yz in ("sag", "sol"):
        yuz_boya(img, Y["vizor"], yz, lambda i, j, w, h: golge(GUMUS, 0.9) if j == 0 else None)
    # Yaka: dik gümüş plaka (dış yüz gümüş, iç yüz mor), üst kenar parlak
    metal_boya(img, Y["yaka_arka"], GUMUS, tohum=4, parlama=0.22, alt_kenar=0.6)
    yuz_boya(img, Y["yaka_arka"], "on", lambda i, j, w, h: golge(MOR_K, 1.0 - 0.06 * j) if j > 0 else None)
    # Kemer: koyu deri + gümüş toka (ortada kızıl taş)
    metal_boya(img, Y["kemer"], DERI_K, tohum=6, parlama=0.06, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, Y["kemer"], yz, lambda i, j, w, h: golge(GUMUS_K, 1.1) if j == 0 else None)
    metal_boya(img, Y["toka"], GUMUS, tohum=7, parlama=0.25)
    yuz_boya(img, Y["toka"], "on", lambda i, j, w, h: golge(KIZIL, 1.1) if (i, j) == (1, 1) else None)
    # Kese: deri, gümüş kapak kenarı; cıvatalar: gümüş sap, kızıl uç
    metal_boya(img, Y["kese"], DERI, tohum=8, parlama=0.05, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, Y["kese"], yz, lambda i, j, w, h: golge(GUMUS_K, 1.0) if j == 0 else None)
        yuz_boya(img, Y["civata"], yz, lambda i, j, w, h: golge(KIZIL, 1.1) if j == 0 else golge(GUMUS, 0.9))
    boya(img, yuz(*Y["civata"], "ust"), golge(KIZIL_A, 1.0))
    boya(img, yuz(*Y["civata"], "alt"), golge(GUMUS_K, 0.9))
    # Pelerin: dış yüz (arka) mor, iç yüz (ön) koyu; kenarlar gümüş şerit; alt ortası yırtmaç (saydam V), altta saçak
    mor_kumas(img, Y["pelerin"], 9, kivrim=4)
    yuz_boya(img, Y["pelerin"], "on", lambda i, j, w, h: golge(MOR_K, 0.95 + 0.08 * math.sin(i * 1.9)))

    def pelerin_kenar(i, j, w, h):
        orta = (w - 1) / 2
        if j >= h - 6 and abs(i - orta) < (j - (h - 6)) * 0.45 + 0.1:
            return (0, 0, 0, 0)                       # yırtmaç
        if i in (0, w - 1) and j > 0:
            return golge(GUMUS, 0.95)
        if j == h - 1 and i % 2 == 0:
            return (0, 0, 0, 0)                       # saçak
        return None
    for yz in ("on", "arka"):
        yuz_boya(img, Y["pelerin"], yz, pelerin_kenar)
    # Koruyucu (gümüş, kızıl çizgi), yüzgeç; dizlik; çizme kıvrımı
    metal_boya(img, Y["koruyucu"], GUMUS, tohum=10, parlama=0.22, alt_kenar=0.55)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, Y["koruyucu"], yz, lambda i, j, w, h: golge(KIZIL, 0.9) if j == 2 and 0 < i < w - 1 else None)
    metal_boya(img, Y["yuzgec"], GUMUS, tohum=11, parlama=0.3)
    metal_boya(img, Y["dizlik"], GUMUS, tohum=12, parlama=0.25)
    yuz_boya(img, Y["dizlik"], "on", lambda i, j, w, h: golge(KIZIL, 1.0) if (i, j) == (1, 1) else None)
    metal_boya(img, Y["cizme"], DERI, tohum=13, parlama=0.05, alt_kenar=0.7)
    kaydet(img, "gece_avcisi")


# --- Arbalet ------------------------------------------------------------------------------------------------------------
# Eşya uzayı, y yukarı = namlu yönü (dik modelleme: TUTUS_DIK, el y = 0'da). KABZA: kabzanın uzandığı eşya x yönü (elde
# "aşağı"); gövde ve cıvata kabzanın ters yanında (üstte). Yay kolları z boyunca (sağ-sol).
KABZA = 1


def _x(c, w):
    """Merkezi kabza ekseninde c olan, genişliği w kutunun x başı."""
    return 8 + c * KABZA - w / 2


def _kutular():
    return [
        ("govde", _x(-2.0, 2), -4, 7, 2, 13, 2),
        ("kabza", _x(0.6, 3), -1, 7.25, 3, 2, 1.5),
        ("tetik", _x(0.3, 1), 1.2, 7.5, 1, 1, 1),
        ("namlu", _x(-2.0, 2.4), 8, 6.8, 2.4, 2, 2.4),
        ("yay", _x(-2.0, 1), 7.5, 2.5, 1, 1, 11),
        ("yay_uc1", _x(-2.0, 1), 6, 2.5, 1, 1.5, 1),
        ("yay_uc2", _x(-2.0, 1), 6, 12.5, 1, 1.5, 1),
        ("kiris", _x(-2.0, 0.4), 5.6, 3.0, 0.4, 0.4, 10),
        ("civata", _x(-3.3, 0.6), 0, 7.7, 0.6, 11, 0.6),
        ("civata_uc", _x(-3.3, 1), 11, 7.5, 1, 1.4, 1),
        ("dipcik", _x(-1.2, 2), -6, 7.25, 2, 2, 1.5),
    ]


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


def arbalet():
    doku = yeni(64, 64)
    kutular = _yerlestir(_kutular(), 64)
    r = random.Random(51)
    for ad, x, y, z, w, h, d, u, v in kutular:
        yer = (u, v, math.ceil(w), math.ceil(h), math.ceil(d))
        if ad in ("govde", "dipcik", "kabza"):
            for yz, isik_ in YAN_ISIK.items():
                x0, y0, x1, y1 = yuz(*yer, yz)
                for xx in range(x0, x1):
                    for yy in range(y0, y1):
                        damar = (yy - y0 + (xx - x0) * 2) % 4 == 0
                        doku.putpixel((xx, yy), golge(AHSAP, isik_ * (0.82 if damar else 1.05) * (1 + r.uniform(-0.04, 0.04))))
            boya(doku, yuz(*yer, "ust"), golge(AHSAP, 1.15))
            boya(doku, yuz(*yer, "alt"), golge(AHSAP, 0.6))
            if ad == "govde":   # gövdede gümüş bilezikler
                for yz in ("on", "arka", "sag", "sol"):
                    x0, y0, x1, y1 = yuz(*yer, yz)
                    for xx in range(x0, x1):
                        for yy in (y0 + 2, y0 + 8):
                            doku.putpixel((xx, yy), golge(GUMUS, 1.05))
        elif ad == "kiris":
            for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
                boya(doku, yuz(*yer, yz), golge(GUMUS, 1.15))
        elif ad == "civata":
            for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
                boya(doku, yuz(*yer, yz), golge(GUMUS_K, 1.0))
        elif ad == "civata_uc":
            for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
                boya(doku, yuz(*yer, yz), KIZIL, lambda i, j: 1.15 - 0.2 * j)
        else:
            metal_kutu(doku, yer, GUMUS, r, isik=1.0, parlama=0.25)
    silah("gece_avcisi", [k[1:] for k in kutular], doku, tutus=TUTUS)


TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, -90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [-80, 90, 0], "translation": [2.5, 2.0, -4.0], "scale": [0.45, 0.45, 0.45]},
    "firstperson_lefthand": {"rotation": [-80, -90, 0], "translation": [2.5, 2.0, -4.0], "scale": [0.45, 0.45, 0.45]},
}


def uret():
    giysi()
    arbalet()

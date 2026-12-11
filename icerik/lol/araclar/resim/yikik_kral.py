"""Yıkık Kral (Parti 24): koyu petrol-siyah sis zemini, soluk ten, gümüş saç, kara metal, yeşil-turkuaz sis, az altın.
Ortak öğeler: ortasında turkuaz damar parlayan geniş kara kılıç, sis tutamları, kırık üç uçlu taç. 32x32 ikon, 64x64 portre.
Özgün çizim."""
import math

from resimler import *  # noqa: F401,F403

Z = ("#123a36", "#030a0c", "#58e0c0")
SIS, SIS_A, SIS_K = renk("#58e0c0"), renk("#c4fff0"), renk("#1e7a6c")
SIS_S = renk("#58e0c0", 110)
METAL, METAL_A, METAL_K = renk("#3a4650"), renk("#7c8c98"), renk("#161c22")
ALTIN, ALTIN_K = renk("#d8b050"), renk("#8a6a28")
TEN, TEN_K = renk("#d8d2d0"), renk("#a49ca4")
SAC, SAC_A, SAC_K = renk("#d4dae4"), renk("#f6f8fc"), renk("#8e98aa")
PALTO, PALTO_A = renk("#122428"), renk("#1e4844")
KARA = renk("#05090b")


def _kilic(d, x0, y0, x1, y1, gen=3.0, siper=True):
    """(x0, y0) kabzadan (x1, y1) uca geniş kara kılıç: iki yanı kara metal, ortasında parlayan turkuaz damar, sivri uç."""
    a = math.atan2(y1 - y0, x1 - x0)
    ux, uy = math.cos(a), math.sin(a)
    px, py = -uy, ux
    L = math.hypot(x1 - x0, y1 - y0)
    sap = L * 0.2
    sx, sy = x0 + ux * sap, y0 + uy * sap
    omuz = L * 0.82
    ox, oy = x0 + ux * omuz, y0 + uy * omuz
    d.line([(x0, y0), (sx, sy)], fill=METAL_K, width=3)
    d.line([(x0, y0), (sx, sy)], fill=ALTIN_K, width=1)
    d.polygon([(sx + px * gen, sy + py * gen), (ox + px * gen, oy + py * gen), (x1, y1),
               (ox - px * gen, oy - py * gen), (sx - px * gen, sy - py * gen)], fill=METAL, outline=METAL_K)
    d.line([(sx + px * (gen - 1), sy + py * (gen - 1)), (ox + px * (gen - 1), oy + py * (gen - 1))], fill=METAL_A)
    d.line([(sx + ux, sy + uy), (x0 + ux * L * 0.9, y0 + uy * L * 0.9)], fill=SIS, width=2 if gen >= 3 else 1)
    d.line([(sx + ux * 2, sy + uy * 2), (x0 + ux * L * 0.8, y0 + uy * L * 0.8)], fill=SIS_A)
    if siper:
        g = gen + 2.5
        d.line([(sx + px * g, sy + py * g), (sx - px * g, sy - py * g)], fill=METAL_K, width=3)
        d.line([(sx + px * g, sy + py * g), (sx - px * g, sy - py * g)], fill=ALTIN, width=1)
    d.ellipse([x0 - 1.5, y0 - 1.5, x0 + 1.5, y0 + 1.5], fill=SIS, outline=METAL_K)


def _sis(d, boyut, satirlar, c=None):
    """Zeminde yatay sis tutamları (dalgalı kısa çizgiler)."""
    for k, y in enumerate(satirlar):
        x = 2 + (k * 7) % 9
        while x < boyut - 4:
            uz = 4 + (x * 3 + k * 5) % 6
            d.line([(x, y), (min(boyut - 3, x + uz), y - (1 if (x + k) % 2 else 0))], fill=c or SIS_K)
            x += uz + 3 + (x + k) % 4


def saplama():
    im, d = zemin(32, *Z)
    # sol alttan sağ üste saplanan büyük kılıç, arkasında hız çizgileri, ucunda sis parlaması
    for k, c in enumerate((SIS_K, SIS, SIS_K)):
        d.line([(3 + k * 4, 14 + k * 5), (12 + k * 4, 6 + k * 5)], fill=c)
    _kilic(d, 5, 27, 27, 5, gen=3.4)
    for (x, y) in ((28, 3), (25, 2), (29, 7)):
        d.point((x, y), fill=SIS_A)
    return im


def hortlak_agzi():
    im, d = zemin(32, *Z)
    # öne atılan sis hortlağı: yuvarlak sis başı, arkaya uzayan kuyruk, dişli açık ağız, iki boş göz
    for k, (y, uz) in enumerate(((9, 9), (15, 12), (21, 8))):
        d.line([(2, y + (k % 2)), (2 + uz, y)], fill=SIS_K, width=2)
        d.line([(3, y), (1 + uz, y)], fill=SIS)
    d.ellipse([9, 5, 29, 27], fill=SIS_K, outline=KARA)
    d.ellipse([11, 6, 28, 25], fill=SIS)
    d.ellipse([13, 7, 24, 14], fill=SIS_A)
    for x in (14, 21):                                           # gözler
        d.polygon([(x, 10), (x + 4, 11), (x + 2, 14)], fill=KARA)
    d.ellipse([13, 15, 27, 25], fill=KARA)                       # ağız
    for x in (15, 18, 21, 24):                                   # üst dişler
        d.polygon([(x - 1, 15), (x + 1, 15), (x, 19)], fill=SIS_A)
    for x in (16, 20, 23):                                       # alt dişler
        d.polygon([(x - 1, 25), (x + 1, 25), (x, 22)], fill=SIS_A)
    return im


def sis_yolu():
    im, d = zemin(32, *Z)
    # sis koridoru içinde süzülen hayalet silueti: başlık, uzayan yırtık etek, iki turkuaz göz
    _sis(d, 32, (6, 11, 24, 28))
    d.polygon([(13, 26), (9, 29), (12, 22), (8, 24), (12, 14), (14, 8), (19, 5), (24, 8), (25, 15), (23, 22), (26, 27),
               (21, 24), (19, 29), (17, 24)], fill=SIS_K, outline=KARA)
    d.polygon([(14, 20), (14, 10), (19, 7), (23, 10), (23, 19), (19, 22)], fill=SIS)
    d.ellipse([15, 8, 22, 15], fill=SIS_A)
    d.rectangle([16, 11, 17, 12], fill=KARA)
    d.rectangle([20, 11, 21, 12], fill=KARA)
    for (x0, y0, x1, y1) in ((2, 17, 8, 16), (3, 20, 7, 20), (25, 18, 30, 17)):
        d.line([(x0, y0), (x1, y1)], fill=SIS_A)
    return im


def kirik_yurek():
    im, d = zemin(32, *Z)
    # ortadan çatlamış turkuaz yürek, yukarıdan inen kara kılıç çatlağa saplanır
    d.polygon([(16, 28), (5, 17), (5, 11), (9, 8), (13, 9), (16, 13), (19, 9), (23, 8), (27, 11), (27, 17)],
              fill=SIS_K, outline=KARA)
    d.polygon([(16, 25), (8, 16), (8, 12), (10, 10), (13, 11), (16, 15), (19, 11), (22, 10), (24, 12), (24, 16)], fill=SIS)
    d.line([(10, 12), (12, 11)], fill=SIS_A)
    d.line([(16, 13), (14, 17), (17, 20), (15, 24), (16, 28)], fill=KARA, width=2)   # çatlak
    _kilic(d, 16, 1, 16, 21, gen=2.2)
    for (x, y) in ((6, 24), (26, 23), (4, 6), (28, 5)):
        d.point((x, y), fill=SIS_A)
    return im


def ikonlar():
    return {"yikik_kral_0": saplama(), "yikik_kral_1": hortlak_agzi(), "yikik_kral_2": sis_yolu(),
            "yikik_kral_3": kirik_yurek()}


def portre():
    im, d = portre_zemin("#174640", "#030a0c", "#58e0c0")
    _sis(d, 64, (8, 14, 52, 58), c=renk("#1e6a5e"))
    # sırtta uzun gümüş saç (omuzların arkasına dökülür)
    d.polygon([(15, 18), (12, 50), (18, 56), (46, 56), (52, 50), (49, 18)], fill=SAC_K)
    # omuzlar: kara palto (açık yaka), ortada çıplak soluk göğüs
    d.polygon([(0, 63), (4, 48), (16, 43), (48, 43), (60, 48), (64, 63)], fill=PALTO, outline=KARA)
    d.polygon([(22, 44), (42, 44), (40, 63), (24, 63)], fill=TEN)
    d.line([(22, 44), (24, 63)], fill=ALTIN_K)
    d.line([(42, 44), (40, 63)], fill=ALTIN_K)
    d.line([(6, 50), (15, 46)], fill=PALTO_A)
    d.line([(58, 50), (49, 46)], fill=PALTO_A)
    # göğüste üçgen yarık: içinden turkuaz sis sızar
    d.polygon([(27, 50), (37, 50), (32, 61)], fill=SIS_K, outline=KARA)
    d.polygon([(29, 51), (35, 51), (32, 58)], fill=SIS)
    d.line([(32, 52), (32, 56)], fill=SIS_A)
    for (x, y) in ((30, 47), (34, 46), (32, 44)):
        d.point((x, y), fill=SIS_S)
    # boyun
    d.rectangle([28, 40, 36, 45], fill=TEN_K)
    # kafa (blok): soluk ten
    d.rectangle([20, 14, 44, 42], fill=TEN, outline=TEN_K)
    # saç: tepe ve yüzü çerçeveleyen uzun perçemler
    d.rectangle([19, 11, 45, 18], fill=SAC, outline=SAC_K)
    d.rectangle([19, 18, 23, 44], fill=SAC)
    d.rectangle([41, 18, 45, 44], fill=SAC)
    d.line([(21, 18), (21, 43)], fill=SAC_A)
    d.line([(43, 18), (43, 43)], fill=SAC_A)
    d.line([(23, 19), (23, 40)], fill=SAC_K)
    d.line([(41, 19), (41, 40)], fill=SAC_K)
    d.polygon([(24, 18), (31, 18), (26, 23)], fill=SAC)          # alına düşen tutam
    d.line([(22, 13), (42, 13)], fill=SAC_A)
    # kaşlar (kederli: iç uçlar yukarı), turkuaz gözler, göz altı gölgesi
    d.line([(24, 25), (29, 23)], fill=SAC_K, width=1)
    d.line([(35, 23), (40, 25)], fill=SAC_K, width=1)
    for x in (25, 35):
        d.rectangle([x, 26, x + 4, 28], fill=KARA)
        d.rectangle([x + 1, 26, x + 3, 28], fill=SIS)
        d.point((x + 2, 27), fill=SIS_A)
    # burun, ağız (ince, aşağı kıvrık)
    d.line([(32, 28), (32, 33)], fill=TEN_K)
    d.line([(29, 37), (35, 37)], fill=renk("#7c6470"))
    d.point((28, 38), fill=renk("#7c6470"))
    d.point((36, 38), fill=renk("#7c6470"))
    # kırık taç: kara metal bant, ortada uzun, sağda orta, solda kırık kısa uç; önde turkuaz taş, altın kenar
    d.rectangle([21, 9, 43, 12], fill=METAL, outline=METAL_K)
    d.line([(22, 12), (42, 12)], fill=ALTIN_K)
    d.polygon([(29, 9), (35, 9), (32, 1)], fill=METAL, outline=METAL_A)
    d.polygon([(37, 9), (42, 9), (41, 3)], fill=METAL, outline=METAL_A)
    d.polygon([(22, 9), (27, 9), (25, 6), (24, 7), (23, 5)], fill=METAL, outline=METAL_A)
    d.line([(32, 4), (32, 8)], fill=ALTIN)
    d.line([(22, 9), (42, 9)], fill=METAL_A)
    d.rectangle([31, 10, 33, 11], fill=SIS)
    # geniş kara kılıç sağ omuzda dik
    _kilic(d, 55, 62, 57, 14, gen=4.0)
    return im

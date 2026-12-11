"""Eğilmez Mızrak (Parti 22): koyu kızıl-kahve zemin, tunç-altın mızrak ve yuvarlak kalkan, kızıl sorguç, turuncu kor.
Ortak öğeler: yaprak uçlu mızrak, ortası göbekli yuvarlak tunç kalkan, sorguçlu kapalı miğfer. 32x32 ikon, 64x64 portre.
Özgün çizim."""
import math

from resimler import *  # noqa: F401,F403

Z = ("#3a1a10", "#100604", "#ffb040")
ALTIN, ALTIN_A, ALTIN_K = renk("#f0b840"), renk("#fff0b0"), renk("#9a6a1a")
TUNC, TUNC_K = renk("#c07a30"), renk("#6a3a14")
KIZIL, KIZIL_A, KIZIL_K = renk("#d0301a"), renk("#ff7050"), renk("#801808")
KOR, KOR_A = renk("#ff7a1e"), renk("#ffd080")
CELIK = renk("#c8ccd4")
BEYAZ = renk("#ffffff")


def _mizrak(d, x0, y0, x1, y1, uc=5):
    """(x0, y0) dipten (x1, y1) uca mızrak: tunç sap, altın yaprak uç."""
    d.line([(x0, y0), (x1, y1)], fill=TUNC_K, width=3)
    d.line([(x0, y0), (x1, y1)], fill=TUNC, width=1)
    a = math.atan2(y1 - y0, x1 - x0)
    ux, uy = math.cos(a), math.sin(a)
    px, py = -uy, ux
    uc_x, uc_y = x1 + ux * uc, y1 + uy * uc
    d.polygon([(x1 + px * 2.5, y1 + py * 2.5), (uc_x, uc_y), (x1 - px * 2.5, y1 - py * 2.5), (x1 - ux * 1.5, y1 - uy * 1.5)],
              fill=ALTIN, outline=ALTIN_K)
    d.line([(x1, y1), (uc_x - ux, uc_y - uy)], fill=ALTIN_A)


def _kalkan(d, x, y, r):
    """Yuvarlak tunç kalkan: altın kenar, iç halka, göbek, kızıl şerit."""
    d.ellipse([x - r, y - r, x + r, y + r], fill=TUNC, outline=ALTIN_K, width=1)
    d.ellipse([x - r + 1, y - r + 1, x + r - 1, y + r - 1], outline=ALTIN)
    d.ellipse([x - r * 0.62, y - r * 0.62, x + r * 0.62, y + r * 0.62], outline=TUNC_K)
    d.line([(x - r * 0.8, y + r * 0.2), (x + r * 0.8, y - r * 0.2)], fill=KIZIL, width=max(1, int(r / 4)))
    d.ellipse([x - r * 0.25, y - r * 0.25, x + r * 0.25, y + r * 0.25], fill=ALTIN_A, outline=ALTIN_K)


def meteor_mizragi():
    im, d = zemin(32, *Z)
    # kuyruklu yıldız gibi uçan mızrak, arkasında kor izi
    for k, c in enumerate((KIZIL_K, KIZIL, KOR)):
        d.line([(2 + k * 2, 28 - k), (16, 16)], fill=c, width=3 - k)
    _mizrak(d, 6, 26, 24, 8, uc=6)
    d.ellipse([25, 2, 31, 8], outline=KOR_A)
    for (x, y) in [(5, 18), (12, 27), (3, 23)]:
        d.point((x, y), fill=KOR_A)
    return im


def kalkan_hucumu():
    im, d = zemin(32, *Z)
    # hız izleri + öne atılan kalkan, sersem yıldızları
    for y in (9, 14, 19, 24):
        d.line([(1, y), (9, y)], fill=ALTIN_A if y % 2 else KOR)
    _kalkan(d, 17, 17, 10)
    for (x, y) in [(27, 5), (30, 10), (24, 3)]:
        d.polygon([(x, y - 2), (x + 1, y), (x, y + 2), (x - 1, y)], fill=ALTIN_A)
    return im


def siperli_saldiri():
    im, d = zemin(32, *Z)
    # kalkan solda, sağa açılan koni içinde üç mızrak hamlesi
    d.polygon([(10, 16), (31, 3), (31, 29)], fill=renk("#ffb040", 70))
    for (yy, uz) in ((7, 30), (16, 31), (25, 30)):
        d.line([(12, 16 + (yy - 16) * 0.35), (uz, yy)], fill=ALTIN_A)
        d.polygon([(uz, yy), (uz - 3, yy - 1.5), (uz - 3, yy + 1.5)], fill=ALTIN)
    _kalkan(d, 9, 16, 8)
    return im


def gokkubbenin_cokusu():
    im, d = zemin(32, *Z)
    # gökten düşen ateş topu + yerde iniş halkası
    d.ellipse([3, 24, 29, 31], outline=KIZIL, width=1)
    d.ellipse([9, 26, 23, 30], outline=KOR)
    for k, c in enumerate((KIZIL_K, KIZIL, KOR, KOR_A)):
        w = 7 - k * 2
        d.line([(26 - k, 1), (15, 19)], fill=c, width=max(1, w))
    d.ellipse([10, 15, 20, 25], fill=KOR, outline=KIZIL)
    d.ellipse([12, 17, 17, 22], fill=KOR_A)
    for (x, y) in [(5, 20), (27, 19), (8, 14), (24, 14)]:
        d.line([(x, y), (x + (1 if x < 16 else -1) * 2, y - 3)], fill=KOR_A)
    return im


def ikonlar():
    return {"egilmez_mizrak_0": meteor_mizragi(), "egilmez_mizrak_1": kalkan_hucumu(), "egilmez_mizrak_2": siperli_saldiri(),
            "egilmez_mizrak_3": gokkubbenin_cokusu()}


def portre():
    im, d = portre_zemin("#4a2010", "#100604", "#ffb040")
    # arka planda düşen kor kıvılcımları
    for (x, y) in [(6, 8), (12, 3), (55, 10), (50, 4), (58, 22)]:
        d.point((x, y), fill=KOR_A)
        d.point((x + 1, y + 1), fill=KOR)
    # omuzlar: tunç omuz plakaları, kızıl pelerin
    d.polygon([(0, 63), (4, 48), (60, 48), (64, 63)], fill=KIZIL_K)
    d.polygon([(4, 52), (14, 44), (26, 48), (22, 58)], fill=TUNC, outline=ALTIN_K)
    d.polygon([(60, 52), (50, 44), (38, 48), (42, 58)], fill=TUNC, outline=ALTIN_K)
    d.rectangle([24, 46, 40, 63], fill=renk("#8a5a26"), outline=ALTIN_K)
    # kapalı tunç miğfer: yüzü saran yanaklıklar, T yarığı (gözler karanlıkta parlıyor)
    d.rectangle([18, 14, 46, 46], fill=TUNC, outline=ALTIN_K)
    d.polygon([(18, 30), (24, 46), (18, 46)], fill=TUNC_K)
    d.polygon([(46, 30), (40, 46), (46, 46)], fill=TUNC_K)
    d.line([(19, 16), (45, 16)], fill=ALTIN_A)
    d.rectangle([22, 26, 42, 30], fill=renk("#1a0804"))           # göz yarığı
    d.rectangle([30, 30, 34, 44], fill=renk("#1a0804"))           # burun-ağız yarığı
    d.rectangle([25, 27, 28, 28], fill=KOR_A)
    d.rectangle([36, 27, 39, 28], fill=KOR_A)
    d.line([(32, 14), (32, 26)], fill=ALTIN_K)                     # alın sırtı
    # kızıl at kılı sorguç: kulaktan kulağa yay
    d.polygon([(14, 16), (20, 4), (32, 0), (44, 4), (50, 16), (44, 12), (32, 6), (20, 12)], fill=KIZIL, outline=KIZIL_K)
    for x in range(18, 48, 3):
        d.line([(x, 8 + abs(32 - x) // 4), (x + 1, 13 + abs(32 - x) // 5)], fill=KIZIL_A)
    # sağ altta kalkanın kenarı, solda mızrak ucu
    _kalkan(d, 56, 58, 10)
    _mizrak(d, 4, 62, 8, 34, uc=7)
    return im

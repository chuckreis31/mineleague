"""Saçma Haydut (Parti 17): barut turuncusu, is grisi, pas rengi deri; iri av tüfeği ve puro. 32x32 ikon, 64x64 portre."""
import math

from resimler import *  # noqa: F401,F403

SH = ("#3a2a1a", "#120a06", "#c08040")
ATES, SARI, IS, PAS, PAS_K, DEMIR = renk("#ff8a20"), renk("#ffe070"), renk("#5a5a5a"), renk("#9a5a30"), renk("#5a3418"), renk("#8a8a90")


def _sacma_konisi(d, x, y, aci, uzunluk, sayi, yay):
    for i in range(sayi):
        a = aci - yay / 2 + yay * i / max(1, sayi - 1)
        x2, y2 = x + math.cos(a) * uzunluk, y + math.sin(a) * uzunluk
        d.line([(x, y), (x2, y2)], fill=renk("#ff8a20", 150))
        d.point((x2, y2), fill=SARI)


def barut_izi():
    im, d = zemin(32, *SH)
    d.line([(3, 26), (20, 12)], fill=renk("#5a3418"), width=2)
    for i in range(4):
        d.point((5 + i * 4, 24 - i * 3), fill=SARI)
    # dik şerit patlaması
    d.polygon([(16, 4), (30, 18), (26, 22), (12, 8)], fill=renk("#ff8a20", 200))
    d.line([(14, 6), (28, 20)], fill=SARI, width=2)
    return im


def is_bulutu():
    im, d = zemin(32, *SH)
    for x, y, r in [(10, 18, 7), (19, 15, 8), (22, 22, 6), (13, 23, 5)]:
        d.ellipse([x - r, y - r, x + r, y + r], fill=renk("#4a4a4a"), outline=renk("#2a2a2a"))
    d.ellipse([16, 11, 22, 16], fill=renk("#6a6a6a"))
    d.rectangle([4, 6, 9, 10], fill=DEMIR, outline=renk("#3a3a40"))  # kutu
    d.point((7, 5), fill=ATES)
    return im


def yana_kayis():
    im, d = zemin(32, *SH)
    # atılma izi + demir kalkan halkası
    for i, x in enumerate((4, 9, 14)):
        d.line([(x, 22), (x + 4, 12)], fill=renk("#c08040", 90 + i * 50), width=2)
    d.ellipse([16, 8, 30, 22], outline=PAS, width=2)
    for k in range(6):
        a = k * math.pi / 3
        d.point((23 + math.cos(a) * 6, 15 + math.sin(a) * 6), fill=renk("#e0b080"))
    d.rectangle([21, 26, 27, 28], fill=SARI)  # fişek
    return im


def son_fisek():
    im, d = zemin(32, *SH)
    d.ellipse([4, 12, 12, 20], fill=ATES, outline=renk("#a04010"))
    d.ellipse([6, 14, 10, 18], fill=SARI)
    _sacma_konisi(d, 12, 16, 0, 17, 6, math.radians(60))
    d.polygon([(12, 16), (29, 6), (29, 26)], outline=renk("#ff8a20", 120))
    return im


def ikonlar():
    return {"sacma_haydut_0": barut_izi(), "sacma_haydut_1": is_bulutu(), "sacma_haydut_2": yana_kayis(),
            "sacma_haydut_3": son_fisek()}


def portre():
    im, d = portre_zemin("#4a3420", "#120a06", "#c08040")
    # duman arka plan
    for x, y, r in [(8, 10, 8), (54, 14, 9), (50, 30, 6)]:
        d.ellipse([x - r, y - r, x + r, y + r], fill=renk("#3a3028"))
    # omuzlar: pas rengi deri ceket, fişek kemeri
    d.polygon([(2, 63), (8, 44), (56, 44), (62, 63)], fill=PAS, outline=PAS_K)
    d.line([(10, 48), (50, 62)], fill=renk("#3a2414"), width=4)
    for i in range(6):
        d.rectangle([13 + i * 6, 50 + i * 2, 15 + i * 6, 53 + i * 2], fill=SARI)
    # kafa (blok): kısa koyu saç, sakal, puro
    d.rectangle([18, 12, 46, 42], fill=TEN, outline=TEN_K)
    d.rectangle([18, 12, 46, 18], fill=renk("#2a2018"))
    d.rectangle([18, 34, 46, 42], fill=renk("#3a2a20"))  # sakal
    d.rectangle([22, 25, 27, 27], fill=renk("#201410"))
    d.rectangle([37, 25, 42, 27], fill=renk("#201410"))
    d.line([(21, 23), (28, 22)], fill=renk("#2a2018"))  # kaşlar
    d.line([(36, 22), (43, 23)], fill=renk("#2a2018"))
    d.line([(26, 33), (35, 33)], fill=renk("#7a4a34"))
    d.rectangle([35, 32, 44, 34], fill=renk("#6a4020"))  # puro
    d.point((45, 33), fill=ATES)
    d.point((46, 31), fill=renk("#8a8a8a"))
    # namlu (önde, çift)
    d.rectangle([50, 38, 54, 63], fill=renk("#3a3a40"), outline=renk("#1a1a20"))
    d.rectangle([55, 38, 59, 63], fill=renk("#3a3a40"), outline=renk("#1a1a20"))
    return im

"""Boşluk Gezgini (Parti 20): plazma pembe-mor, koyu zırh, camgöbeği çekirdek; canlı zırhlı avcı, omuz kapsülleri. 32x32 ikon, 64x64 portre."""
from resimler import *  # noqa: F401,F403

BG = ("#401a58", "#0a0414", "#ff70e0")
PEMBE, MOR, CAM, ZIRH, ZIRH_A, AK = (renk("#ff5adc"), renk("#8a40ff"), renk("#60f0ff"), renk("#1e1630"), renk("#3c2e5a"),
                                     renk("#f4e8ff"))


def fuze_yagmuru():
    im, d = zemin(32, *BG)
    # omuz kapsülünden yay çizen füzeler
    d.rectangle([4, 20, 12, 28], fill=ZIRH_A, outline=MOR)
    for k, (x1, y1) in enumerate(((14, 4), (20, 6), (26, 10), (28, 16), (24, 3))):
        d.line([(9, 21), ((9 + x1) // 2, min(y1, 21) - 4), (x1, y1)], fill=renk("#ff5adc", 110 + 25 * k))
        d.ellipse([x1 - 1, y1 - 1, x1 + 1, y1 + 1], fill=AK)
    return im


def iz_suren_atis():
    im, d = zemin(32, *BG)
    d.line([(3, 26), (28, 6)], fill=renk("#60f0ff", 120), width=3)
    d.line([(3, 26), (28, 6)], fill=AK, width=1)
    d.ellipse([22, 2, 31, 11], fill=PEMBE, outline=AK)
    d.ellipse([25, 5, 28, 8], fill=CAM)
    return im


def guc_taskini():
    im, d = zemin(32, *BG)
    d.ellipse([5, 5, 27, 27], outline=renk("#ff5adc", 180), width=2)
    d.arc([2, 2, 30, 30], start=-90, end=150, fill=CAM, width=2)
    for k in range(3):
        d.polygon([(10 + k * 5, 22), (14 + k * 5, 16), (12 + k * 5, 16), (15 + k * 5, 10), (11 + k * 5, 17), (13 + k * 5, 17)], fill=AK)
    return im


def av_atilimi():
    im, d = zemin(32, *BG)
    for k in range(4):
        d.line([(3 + k * 2, 28 - k * 2), (18, 14)], fill=renk("#8a40ff", 60 + 40 * k))
    d.ellipse([16, 4, 28, 16], outline=PEMBE, width=2)
    d.line([(22, 2), (22, 18)], fill=PEMBE)
    d.line([(14, 10), (30, 10)], fill=PEMBE)
    d.ellipse([20, 8, 24, 12], fill=CAM)
    return im


def ikonlar():
    return {"bosluk_gezgini_0": fuze_yagmuru(), "bosluk_gezgini_1": iz_suren_atis(), "bosluk_gezgini_2": guc_taskini(),
            "bosluk_gezgini_3": av_atilimi()}


def portre():
    im, d = portre_zemin("#2a1040", "#06020c", "#ff70e0")
    # omuz kapsülleri (açık), sırtta iki plaka
    d.polygon([(2, 63), (8, 42), (56, 42), (62, 63)], fill=ZIRH, outline=ZIRH_A)
    for sx in (1, -1):
        cx = 32 + sx * 22
        d.polygon([(cx - 8, 46), (cx + 8, 46), (cx + 6 * sx, 36), (cx - 6 * sx, 38)], fill=ZIRH_A, outline=MOR)
        d.ellipse([cx - 3, 40, cx + 3, 46], fill=PEMBE)
    # miğfer: boşluk zırhı, ortada camgöbeği vizör; arkaya uzanan koyu saç
    d.polygon([(18, 46), (12, 30), (20, 12), (44, 12), (52, 30), (46, 46)], fill=renk("#2a1838"))
    d.polygon([(20, 44), (18, 22), (24, 12), (40, 12), (46, 22), (44, 44), (32, 50)], fill=ZIRH_A, outline=MOR)
    d.polygon([(22, 26), (42, 26), (38, 34), (26, 34)], fill=renk("#1a3a48"), outline=CAM)
    d.line([(24, 30), (40, 30)], fill=CAM)
    # alt yüz: açık ten, ince dudak
    d.polygon([(26, 36), (38, 36), (36, 46), (28, 46)], fill=renk("#d8b8a8"))
    d.line([(29, 42), (35, 42)], fill=renk("#8a5a60"))
    d.polygon([(32, 12), (30, 4), (34, 4)], fill=PEMBE)
    return im

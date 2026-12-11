"""Demir Mucit (Parti 20): koyu çelik, turuncu-altın çekirdek, mor bükülme; maskeli mucit, sırtta mekanik kol. 32x32 ikon, 64x64 portre."""
from resimler import *  # noqa: F401,F403

DM = ("#3a2410", "#0a0604", "#ffb050")
TURUNCU, ALTIN, MOR, CELIK, CELIK_A, AK = (renk("#ff9a30"), renk("#ffd060"), renk("#7a50ff"), renk("#3a3a44"), renk("#5a5a68"),
                                           renk("#f0f4ff"))


def kivilcim_soku():
    im, d = zemin(32, *DM)
    d.ellipse([3, 18, 13, 28], fill=CELIK_A, outline=ALTIN)
    pts = [(10, 20), (15, 15), (13, 14), (19, 9), (17, 8), (26, 4)]
    d.line(pts, fill=TURUNCU, width=2)
    d.line(pts, fill=AK, width=1)
    d.ellipse([23, 2, 29, 8], fill=ALTIN)
    d.arc([1, 16, 15, 30], start=180, end=360, fill=renk("#ffd060", 160), width=1)
    return im


def bukulme_alani():
    im, d = zemin(32, *DM)
    for k in range(4):
        d.ellipse([3 + k * 3, 9 + k * 2, 29 - k * 3, 27 - k * 2], outline=renk("#7a50ff", 90 + 40 * k))
    d.arc([6, 12, 26, 24], start=0, end=200, fill=renk("#50a0ff"), width=2)
    d.ellipse([14, 16, 18, 20], fill=AK)
    return im


def kesici_isin():
    im, d = zemin(32, *DM)
    d.polygon([(6, 22), (28, 6), (30, 9), (8, 26)], fill=renk("#ff9a30", 180))
    d.line([(7, 24), (29, 7)], fill=AK)
    d.ellipse([3, 20, 10, 27], fill=ALTIN, outline=AK)
    return im


def firtina_cekirdegi():
    im, d = zemin(32, *DM)
    d.ellipse([4, 2, 28, 14], fill=renk("#2a2050"), outline=MOR)
    d.ellipse([12, 5, 20, 11], fill=ALTIN)
    for x in (9, 16, 23):
        d.line([(x, 13), (x - 2, 19), (x + 1, 20), (x - 1, 28)], fill=ALTIN, width=1)
    d.ellipse([3, 25, 29, 31], outline=renk("#7a50ff", 160))
    return im


def ikonlar():
    return {"demir_mucit_0": kivilcim_soku(), "demir_mucit_1": bukulme_alani(), "demir_mucit_2": kesici_isin(),
            "demir_mucit_3": firtina_cekirdegi()}


def portre():
    im, d = portre_zemin("#2a1a10", "#060404", "#ffb050")
    # sırttaki mekanik kol (omzun üstünden öne kıvrık), ucunda çekirdek
    d.line([(46, 46), (56, 22), (48, 8), (38, 10)], fill=CELIK_A, width=4)
    d.ellipse([33, 6, 41, 14], fill=TURUNCU, outline=ALTIN)
    # omuzlar: koyu çelik + kumaş yaka
    d.polygon([(4, 63), (10, 44), (54, 44), (60, 63)], fill=renk("#3a2418"), outline=renk("#5a3a28"))
    d.polygon([(18, 44), (32, 54), (46, 44), (40, 63), (24, 63)], fill=CELIK, outline=CELIK_A)
    d.ellipse([28, 50, 36, 58], fill=TURUNCU, outline=ALTIN)
    # kukuleta ve metal maske; turuncu tek göz yarığı
    d.polygon([(14, 46), (14, 18), (24, 8), (40, 8), (50, 18), (50, 46)], fill=renk("#2a1a12"), outline=renk("#4a2e1e"))
    d.polygon([(20, 44), (20, 22), (26, 14), (38, 14), (44, 22), (44, 44), (32, 48)], fill=CELIK_A, outline=renk("#8a8a98"))
    d.rectangle([22, 26, 42, 30], fill=renk("#201008"))
    d.rectangle([24, 27, 40, 29], fill=TURUNCU)
    d.line([(32, 32), (32, 46)], fill=CELIK)
    for y in (36, 40):
        d.line([(26, y), (38, y)], fill=CELIK)
    return im

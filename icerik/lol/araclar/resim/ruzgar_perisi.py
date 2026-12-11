"""Rüzgar Perisi (Parti 18): soluk camgöbeği, beyaz, lila; uçuşan ak saç, rüzgâr kıvrımları. 32x32 ikon, 64x64 portre."""
import math

from resimler import *  # noqa: F401,F403

RP = ("#1a4a60", "#061420", "#a8e8ff")
CAM, CAM_A, BEYAZ, LILA = renk("#60b8e0"), renk("#a8e8ff"), renk("#f4fcff"), renk("#c8b0ff")
SIFA = renk("#9cffb8")


def _kivrim(d, cx, cy, r, bas, son, renk_, w=2):
    d.arc([cx - r, cy - r, cx + r, cy + r], start=bas, end=son, fill=renk_, width=w)


def donen_hortum():
    im, d = zemin(32, *RP)
    # alttan yukarı genişleyen halkalar
    for i in range(6):
        k = i / 5
        r = 2 + k * k * 10
        y = 27 - i * 4
        d.ellipse([16 - r, y - 1.5 - k, 16 + r, y + 1.5 + k], outline=CAM_A if i % 2 else BEYAZ, width=1)
    d.line([(16, 28), (16, 30)], fill=CAM_A)
    return im


def esinti_oku():
    im, d = zemin(32, *RP)
    for k in range(3):
        d.line([(4, 10 + k * 6), (20, 8 + k * 6)], fill=renk("#a8e8ff", 110 + k * 40), width=1)
    d.polygon([(18, 13), (29, 16), (18, 19)], fill=BEYAZ, outline=CAM)
    _kivrim(d, 12, 16, 6, 120, 300, CAM_A)
    return im


def hava_kalkani():
    im, d = zemin(32, *RP)
    d.ellipse([6, 5, 26, 27], outline=CAM_A, width=2)
    _kivrim(d, 16, 16, 7, 200, 520 % 360, BEYAZ)
    _kivrim(d, 16, 16, 4, 20, 250, LILA)
    d.polygon([(16, 9), (20, 16), (16, 23), (12, 16)], fill=renk("#a8e8ff", 120))
    return im


def sifa_kasirgasi():
    im, d = zemin(32, *RP)
    for i, r in enumerate((13, 10, 7, 4)):
        _kivrim(d, 16, 16, r, i * 70, i * 70 + 260, (CAM_A, BEYAZ, SIFA, LILA)[i])
    d.rectangle([15, 13, 17, 19], fill=SIFA)
    d.rectangle([13, 15, 19, 17], fill=SIFA)
    return im


def ikonlar():
    return {"ruzgar_perisi_0": donen_hortum(), "ruzgar_perisi_1": esinti_oku(), "ruzgar_perisi_2": hava_kalkani(),
            "ruzgar_perisi_3": sifa_kasirgasi()}


def portre():
    im, d = portre_zemin("#2a6a88", "#061420", "#a8e8ff")
    # arkada uçuşan ak saç (rüzgâra savrulan tutamlar)
    for k in range(5):
        y = 14 + k * 7
        d.polygon([(46, y), (62, y - 6 + k), (60, y + 3), (46, y + 5)], fill=renk("#e8f4ff"), outline=renk("#a8c8e0"))
    # omuzlar: açık mavi elbise, lila kuşak
    d.polygon([(6, 63), (12, 47), (52, 47), (58, 63)], fill=renk("#5aa8d0"), outline=CAM_A)
    d.line([(14, 52), (50, 52)], fill=LILA, width=2)
    # kafa: soluk ten, sakin gözler, açık mavi göz
    d.rectangle([18, 18, 46, 44], fill=renk("#f0dcd0"), outline=renk("#c8a898"))
    d.rectangle([22, 28, 27, 30], fill=renk("#2a6a88"))
    d.rectangle([37, 28, 42, 30], fill=renk("#2a6a88"))
    d.point((23, 28), fill=BEYAZ)
    d.point((38, 28), fill=BEYAZ)
    d.line([(29, 38), (35, 38)], fill=renk("#c07888"))
    # saç: ak, tepede rüzgâr tacı (kıvrık iki tüy)
    d.rectangle([16, 12, 48, 20], fill=renk("#eef6ff"), outline=renk("#a8c8e0"))
    d.rectangle([16, 18, 20, 40], fill=renk("#eef6ff"))
    d.rectangle([44, 18, 48, 34], fill=renk("#eef6ff"))
    _kivrim(d, 26, 8, 6, 180, 360, CAM_A)
    _kivrim(d, 38, 8, 6, 180, 360, CAM_A)
    d.ellipse([30, 10, 34, 14], fill=LILA)
    # elde küçük hortum
    for i in range(4):
        r = 2 + i * 1.5
        d.ellipse([8 - r, 58 - i * 3 - 1, 8 + r, 58 - i * 3 + 1], outline=BEYAZ)
    return im

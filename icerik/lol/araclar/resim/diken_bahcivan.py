"""Diken Bahçıvan (Parti 19): yaprak yeşili, zeytin, pembe çiçek; sarmaşık saç ve dikenler. 32x32 ikon, 64x64 portre."""
import math

from resimler import *  # noqa: F401,F403

DB = ("#1e4a1c", "#081408", "#8fd86a")
YESIL, ACIK, ZEYTIN, PEMBE, KOYU = renk("#3e9a3a"), renk("#8fd86a"), renk("#5b6e22"), renk("#e04a9a"), renk("#1e3a18")
TOPRAK = renk("#5a3a1e")


def _diken(d, x, y, boy, aci, c=YESIL):
    ux, uy = math.sin(aci), -math.cos(aci)
    d.polygon([(x - uy * 1.5, y + ux * 1.5), (x + uy * 1.5, y - ux * 1.5), (x + ux * boy, y + uy * boy)], fill=c, outline=KOYU)


def _cicek(d, x, y, r=3):
    for k in range(5):
        a = k * math.tau / 5
        d.ellipse([x + math.cos(a) * r - 2, y + math.sin(a) * r - 2, x + math.cos(a) * r + 2, y + math.sin(a) * r + 2], fill=PEMBE)
    d.ellipse([x - 1, y - 1, x + 1, y + 1], fill=renk("#ffe060"))


def diken_patlamasi():
    im, d = zemin(32, *DB)
    d.rectangle([3, 22, 29, 26], fill=TOPRAK)
    for i, x in enumerate(range(5, 29, 4)):
        _diken(d, x, 24, 10 + (i % 3) * 3, (i - 3) * 0.12)
    return im


def filiz_atisi():
    im, d = zemin(32, *DB)
    d.arc([4, 4, 28, 26], start=200, end=330, fill=ACIK, width=2)
    d.ellipse([18, 20, 28, 28], fill=TOPRAK)
    d.line([(23, 22), (23, 14)], fill=YESIL, width=2)
    d.ellipse([18, 10, 24, 16], fill=ACIK)
    d.ellipse([22, 9, 28, 15], fill=YESIL)
    d.ellipse([5, 5, 9, 9], fill=PEMBE)
    return im


def sarmasik_kokleri():
    im, d = zemin(32, *DB)
    pts = [(3, 26), (9, 22), (14, 25), (19, 19), (24, 21), (29, 14)]
    d.line(pts, fill=ZEYTIN, width=4)
    d.line(pts, fill=YESIL, width=2)
    for x, y in pts[1:]:
        _diken(d, x, y, 6, 0.4)
    ok_ucu(d, 29, 14, -0.6, 6, ACIK)
    return im


def bogan_calilik():
    im, d = zemin(32, *DB)
    d.ellipse([3, 14, 29, 30], fill=KOYU, outline=YESIL, width=2)
    for k in range(9):
        a = -math.pi / 2 + (k - 4) * 0.32
        _diken(d, 16 + math.cos(a) * 6, 25, 14 - abs(k - 4), (k - 4) * 0.25)
    _cicek(d, 16, 9, 3)
    return im


def ikonlar():
    return {"diken_bahcivan_0": diken_patlamasi(), "diken_bahcivan_1": filiz_atisi(), "diken_bahcivan_2": sarmasik_kokleri(),
            "diken_bahcivan_3": bogan_calilik()}


def portre():
    im, d = portre_zemin("#2a5a24", "#081408", "#8fd86a")
    # omuzlar: yaprak elbise, boyunda sarmaşık
    d.polygon([(4, 63), (12, 46), (52, 46), (60, 63)], fill=renk("#2e6a2a"), outline=ACIK)
    for x in range(10, 56, 8):
        d.polygon([(x, 48), (x + 4, 56), (x + 8, 48)], fill=YESIL, outline=KOYU)
    # kafa (blok): açık ten, yeşil gözler
    ten, ten_k = renk("#e8c8a8"), renk("#b89070")
    d.rectangle([20, 18, 44, 44], fill=ten, outline=ten_k)
    d.rectangle([24, 28, 28, 31], fill=renk("#3ac040"))
    d.rectangle([36, 28, 40, 31], fill=renk("#3ac040"))
    d.line([(28, 38), (36, 38)], fill=renk("#a04060"), width=2)
    # kızıl-bordo saç, içinden sarmaşık ve dikenler
    sac = renk("#8a1e2e")
    d.rectangle([16, 10, 48, 20], fill=sac)
    d.rectangle([14, 16, 20, 46], fill=sac)
    d.rectangle([44, 16, 50, 46], fill=sac)
    for k in range(6):
        _diken(d, 16 + k * 6, 11, 7, (k - 2.5) * 0.3, ZEYTIN)
    d.line([(14, 22), (20, 30), (14, 40)], fill=YESIL, width=2)
    d.line([(50, 22), (44, 30), (50, 40)], fill=YESIL, width=2)
    _cicek(d, 46, 14, 3)
    return im

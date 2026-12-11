"""Dişli Profesör (Parti 19): bakır, pirinç, elektrik mavisi; iri dişli ve taret. 32x32 ikon, 64x64 portre."""
import math

from resimler import *  # noqa: F401,F403

DP = ("#3a2a1a", "#0c0806", "#e8c060")
BAKIR, PIRINC, MAVI, BEYAZ, KOYU = renk("#c87a3a"), renk("#e8c060"), renk("#50c8ff"), renk("#e8f8ff"), renk("#2a1a10")


def _disli(d, x, y, r, dis=8, c=PIRINC):
    for k in range(dis):
        a = k * math.tau / dis
        d.rectangle([x + math.cos(a) * r - 1.5, y + math.sin(a) * r - 1.5, x + math.cos(a) * r + 1.5, y + math.sin(a) * r + 1.5], fill=c)
    d.ellipse([x - r + 1, y - r + 1, x + r - 1, y + r - 1], fill=c, outline=KOYU)
    d.ellipse([x - r / 3, y - r / 3, x + r / 3, y + r / 3], fill=KOYU)


def taret_kur():
    im, d = zemin(32, *DP)
    d.polygon([(8, 28), (11, 18), (21, 18), (24, 28)], fill=BAKIR, outline=KOYU)
    d.rectangle([10, 10, 22, 18], fill=PIRINC, outline=KOYU)
    d.rectangle([20, 12, 29, 15], fill=renk("#808080"), outline=KOYU)
    d.ellipse([12, 12, 16, 16], fill=MAVI)
    d.point((29, 13), fill=BEYAZ)
    return im


def mikro_roketler():
    im, d = zemin(32, *DP)
    for i, (x, y) in enumerate(((6, 24), (10, 18), (16, 14), (22, 18), (26, 24))):
        a = -0.9 + i * 0.45
        ux, uy = math.sin(a), -math.cos(a)
        d.line([(x - ux * 6, y - uy * 6), (x, y)], fill=renk("#a0a0a0", 160), width=2)
        d.line([(x, y), (x + ux * 4, y + uy * 4)], fill=PIRINC, width=2)
        d.point((x - ux * 2, y - uy * 2), fill=renk("#ff8a30"))
    return im


def firtina_bombasi():
    im, d = zemin(32, *DP)
    d.ellipse([9, 9, 23, 23], fill=BAKIR, outline=KOYU)
    d.line([(16, 9), (16, 23)], fill=PIRINC)
    for pts in (((4, 6), (8, 11), (6, 13), (10, 17)), ((28, 6), (24, 11), (26, 13), (22, 17)), ((14, 28), (17, 24), (15, 22), (18, 19))):
        d.line(pts, fill=MAVI, width=2)
    d.point((16, 16), fill=BEYAZ)
    return im


def buyuk_guncelleme():
    im, d = zemin(32, *DP)
    _disli(d, 12, 18, 7)
    _disli(d, 23, 11, 5, 6, BAKIR)
    d.polygon([(22, 20), (28, 20), (25, 28)], fill=MAVI)
    d.polygon([(25, 15), (29, 21), (21, 21)], fill=MAVI)
    return im


def ikonlar():
    return {"disli_profesor_0": taret_kur(), "disli_profesor_1": mikro_roketler(), "disli_profesor_2": firtina_bombasi(),
            "disli_profesor_3": buyuk_guncelleme()}


def portre():
    im, d = portre_zemin("#4a3420", "#0c0806", "#e8c060")
    # omuzlar: önlük ve bakır düğmeler
    d.polygon([(6, 63), (14, 48), (50, 48), (58, 63)], fill=renk("#e8e0d0"), outline=renk("#a09880"))
    d.ellipse([29, 52, 33, 56], fill=BAKIR)
    # iri kafa (minik): sarı ten, kocaman sarı saç tutamı, kalın bıyık
    ten, ten_k = renk("#f0c890"), renk("#c09060")
    d.rectangle([16, 20, 48, 48], fill=ten, outline=ten_k)
    sac = renk("#f4e8a0")
    d.ellipse([8, 2, 56, 26], fill=sac, outline=renk("#c0b060"))
    d.rectangle([10, 16, 16, 34], fill=sac)
    d.rectangle([48, 16, 54, 34], fill=sac)
    # gözlük
    d.ellipse([20, 26, 30, 34], fill=MAVI, outline=PIRINC, width=2)
    d.ellipse([34, 26, 44, 34], fill=MAVI, outline=PIRINC, width=2)
    d.line([(30, 30), (34, 30)], fill=PIRINC, width=2)
    d.rectangle([22, 37, 42, 41], fill=sac)  # bıyık
    _disli(d, 54, 54, 6)
    return im

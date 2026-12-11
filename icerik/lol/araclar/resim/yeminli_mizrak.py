"""Yeminli Mızrak (Parti 18): hayalet yeşili, koyu çelik, kemik akı; kukuletalı maske, kara mızrak. 32x32 ikon, 64x64 portre."""
from resimler import *  # noqa: F401,F403

YM = ("#0e3a30", "#03100c", "#70ffd0")
YESIL, YESIL_A, CELIK, KEMIK, KOYU = renk("#30d8a0"), renk("#90ffe0"), renk("#3a4a50"), renk("#e8e4d0"), renk("#0a1612")


def _mizrak(d, x0, y0, x1, y1, uc=4):
    d.line([(x0, y0), (x1, y1)], fill=KOYU, width=2)
    dx, dy = x1 - x0, y1 - y0
    l = max(1e-6, (dx * dx + dy * dy) ** 0.5)
    ux, uy = dx / l, dy / l
    px, py = -uy, ux
    d.polygon([(x1 + ux * uc, y1 + uy * uc), (x1 + px * 2, y1 + py * 2), (x1 - px * 2, y1 - py * 2)], fill=YESIL_A, outline=YESIL)


def hayalet_mizrak():
    im, d = zemin(32, *YM)
    for k in range(3):
        d.line([(3, 26 - k * 2), (12, 18 - k * 2)], fill=renk("#30d8a0", 80 + k * 50))
    _mizrak(d, 6, 26, 24, 8, 5)
    return im


def gozcu_hayalet():
    im, d = zemin(32, *YM)
    d.ellipse([9, 6, 23, 20], fill=renk("#30d8a0", 150), outline=YESIL_A)
    d.polygon([(9, 13), (23, 13), (21, 27), (18, 23), (16, 28), (14, 23), (11, 27)], fill=renk("#30d8a0", 150))
    d.rectangle([12, 11, 14, 13], fill=KOYU)
    d.rectangle([18, 11, 20, 13], fill=KOYU)
    d.ellipse([3, 3, 29, 29], outline=renk("#90ffe0", 90))
    return im


def ruh_sokumu():
    im, d = zemin(32, *YM)
    d.ellipse([10, 10, 22, 22], fill=renk("#702020"), outline=renk("#c04040"))
    for (x0, y0, x1, y1) in ((16, 16, 26, 6), (16, 16, 6, 7), (16, 16, 27, 22), (16, 16, 5, 24)):
        _mizrak(d, x0, y0, x1, y1, 3)
    return im


def yemin_cagrisi():
    im, d = zemin(32, *YM)
    # fırlatılan dost: yeşil hayalet beden + arkasında iz, çarpma yıldızı
    for k in range(3):
        d.line([(3, 26 - k * 3), (12, 21 - k * 3)], fill=renk("#30d8a0", 70 + k * 50), width=1)
    d.ellipse([12, 11, 19, 18], fill=YESIL_A)
    d.polygon([(11, 18), (20, 18), (18, 25), (13, 25)], fill=YESIL)
    d.polygon([(25, 4), (27, 9), (31, 9), (28, 12), (29, 16), (25, 13), (21, 16), (22, 12), (19, 9), (23, 9)], fill=KEMIK)
    d.arc([2, 20, 30, 36], start=200, end=340, fill=KEMIK, width=2)
    return im


def ikonlar():
    return {"yeminli_mizrak_0": hayalet_mizrak(), "yeminli_mizrak_1": gozcu_hayalet(), "yeminli_mizrak_2": ruh_sokumu(),
            "yeminli_mizrak_3": yemin_cagrisi()}


def portre():
    im, d = portre_zemin("#145a48", "#03100c", "#70ffd0")
    # omuzlar: koyu çelik zırh, yeşil parıltılı çatlaklar
    d.polygon([(4, 63), (10, 46), (54, 46), (60, 63)], fill=CELIK, outline=renk("#5a6a70"))
    d.line([(14, 50), (20, 58), (18, 63)], fill=YESIL)
    d.line([(48, 49), (44, 57)], fill=YESIL)
    # sırtta kara mızrak (kukuletanın arkasında)
    _mizrak(d, 50, 63, 60, 4, 5)
    # kukuleta (koyu yeşil-siyah) ve ak kemik maske
    d.polygon([(12, 46), (14, 10), (32, 2), (50, 10), (52, 46)], fill=renk("#0e2620"), outline=renk("#1e4a3e"))
    d.rectangle([20, 18, 44, 42], fill=KEMIK, outline=renk("#a8a490"))
    d.rectangle([23, 26, 28, 29], fill=YESIL_A)
    d.rectangle([36, 26, 41, 29], fill=YESIL_A)
    d.line([(32, 20), (32, 40)], fill=renk("#a8a490"))
    d.line([(26, 36), (38, 36)], fill=renk("#6a6858"))
    return im

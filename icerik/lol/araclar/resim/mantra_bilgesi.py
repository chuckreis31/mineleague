"""Mantra Bilgesi (Parti 18): pembe-mor ruh ateşi, altın, koyu mor cüppe; alnında taş, tepede topuz. 32x32 ikon, 64x64 portre."""
from resimler import *  # noqa: F401,F403

MB = ("#4a1a4a", "#12061a", "#ff8fd0")
PEMBE, PEMBE_A, MOR, ALTIN, KREM = renk("#ff4fa8"), renk("#ff9fd0"), renk("#8030c0"), renk("#ffc860"), renk("#ffe8f4")


def _alev(d, cx, cy, b, renk_, ic=None):
    d.polygon([(cx, cy - b * 1.6), (cx + b, cy), (cx + b * 0.6, cy + b * 0.8), (cx - b * 0.6, cy + b * 0.8), (cx - b, cy)], fill=renk_)
    if ic is not None:
        d.ellipse([cx - b * 0.4, cy - b * 0.2, cx + b * 0.4, cy + b * 0.6], fill=ic)


def alev_kuresi():
    im, d = zemin(32, *MB)
    for k in range(3):
        d.line([(3 + k * 2, 22 + k * 2), (14, 17 + k)], fill=renk("#ff4fa8", 90 + k * 40))
    d.ellipse([12, 8, 28, 24], fill=PEMBE, outline=PEMBE_A)
    d.ellipse([16, 12, 24, 20], fill=KREM)
    return im


def odak_bagi():
    im, d = zemin(32, *MB)
    d.ellipse([3, 18, 11, 26], fill=PEMBE)
    d.ellipse([21, 5, 29, 13], fill=MOR, outline=PEMBE_A)
    pts = [(7 + (25 - 7) * k / 8, 22 - (22 - 9) * k / 8 + (1 if k % 2 else -1)) for k in range(9)]
    d.line(pts, fill=PEMBE_A, width=2)
    d.ellipse([22, 20, 30, 24], outline=ALTIN)
    return im


def cesaret_kalkani():
    im, d = zemin(32, *MB)
    d.ellipse([5, 5, 27, 27], outline=PEMBE_A, width=2)
    d.polygon([(16, 7), (24, 12), (22, 23), (16, 27), (10, 23), (8, 12)], fill=renk("#ff4fa8", 120), outline=PEMBE)
    d.polygon([(16, 11), (20, 16), (16, 22), (12, 16)], fill=ALTIN, outline=KREM)
    return im


def sozun_gucu():
    im, d = zemin(32, *MB)
    d.ellipse([7, 4, 25, 10], outline=ALTIN, width=2)
    _alev(d, 9, 20, 4, PEMBE, KREM)
    _alev(d, 23, 20, 4, PEMBE, KREM)
    d.polygon([(16, 12), (19, 17), (16, 22), (13, 17)], fill=ALTIN)
    return im


def ikonlar():
    return {"mantra_bilgesi_0": alev_kuresi(), "mantra_bilgesi_1": odak_bagi(), "mantra_bilgesi_2": cesaret_kalkani(),
            "mantra_bilgesi_3": sozun_gucu()}


def portre():
    im, d = portre_zemin("#5a2060", "#12061a", "#ff8fd0")
    # omuzlar: koyu mor cüppe, altın yaka, pembe kuşak
    d.polygon([(4, 63), (10, 46), (54, 46), (60, 63)], fill=renk("#3a1450"), outline=MOR)
    d.polygon([(22, 46), (32, 56), (42, 46)], fill=ALTIN)
    d.line([(10, 58), (54, 58)], fill=PEMBE, width=2)
    # kafa: bronz ten, kararlı bakış, alnında taş
    d.rectangle([18, 18, 46, 44], fill=renk("#c89070"), outline=renk("#8a5a40"))
    d.rectangle([22, 28, 27, 30], fill=renk("#2a0c30"))
    d.rectangle([37, 28, 42, 30], fill=renk("#2a0c30"))
    d.line([(21, 26), (27, 25)], fill=renk("#1a0810"))
    d.line([(37, 25), (43, 26)], fill=renk("#1a0810"))
    d.line([(29, 38), (35, 38)], fill=renk("#8a3a50"))
    d.rectangle([31, 21, 33, 23], fill=PEMBE)
    # saç: koyu, yanlarda düz, tepede altın halkalı topuz
    d.rectangle([16, 12, 48, 20], fill=renk("#1a0c18"))
    d.rectangle([16, 18, 20, 42], fill=renk("#1a0c18"))
    d.rectangle([44, 18, 48, 42], fill=renk("#1a0c18"))
    d.ellipse([26, 2, 38, 13], fill=renk("#1a0c18"))
    d.rectangle([26, 11, 38, 13], fill=ALTIN)
    # iki elde ruh ateşi
    _alev(d, 6, 54, 5, PEMBE, KREM)
    _alev(d, 58, 54, 5, PEMBE, KREM)
    return im

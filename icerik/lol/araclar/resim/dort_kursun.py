"""Dört Kurşun (Parti 17): koyu kırmızı, altın, krem; sahne maskesi ve uzun tüfek. 32x32 ikon, 64x64 portre."""
import math

from resimler import *  # noqa: F401,F403

DK = ("#4a0c14", "#14040a", "#d0a040")
KIRMIZI, KIRMIZI_K, ALTIN, ALTIN_K, KREM = renk("#b01828"), renk("#6a0c18"), renk("#ffc850"), renk("#a07020"), renk("#fff0d8")


def _kursun(d, x, y, kirmizi=False):
    d.rectangle([x, y + 1, x + 5, y + 3], fill=ALTIN_K)
    d.polygon([(x + 5, y), (x + 8, y + 2), (x + 5, y + 4)], fill=KIRMIZI if kirmizi else ALTIN)


def ziplayan_fisek():
    im, d = zemin(32, *DK)
    # sekme yayı: üç zıplama
    pts = [(4, 24), (10, 12), (16, 22), (21, 13), (26, 20)]
    for a, b in zip(pts, pts[1:]):
        d.line([a, b], fill=renk("#ff6070", 160), width=1)
    for x, y in [(10, 12), (21, 13)]:
        d.point((x, y - 1), fill=KREM)
    d.ellipse([22, 14, 30, 22], fill=ALTIN, outline=ALTIN_K)
    d.rectangle([24, 17, 28, 19], fill=KIRMIZI)
    d.point((26, 13), fill=KREM)
    d.point((27, 12), fill=renk("#ffe070"))
    return im


def uzak_hukum():
    im, d = zemin(32, *DK)
    # ufka uzanan çizgi ve nişan
    d.line([(3, 26), (29, 6)], fill=KIRMIZI, width=3)
    d.line([(3, 26), (29, 6)], fill=KREM, width=1)
    d.ellipse([20, 3, 30, 13], outline=ALTIN)
    d.line([(25, 2), (25, 14)], fill=ALTIN)
    d.line([(19, 8), (31, 8)], fill=ALTIN)
    # kök: yerde zincir halkaları
    for x in (6, 11):
        d.ellipse([x, 26, x + 4, 29], outline=ALTIN_K)
    return im


def sahne_kapani():
    im, d = zemin(32, *DK)
    # açan kırmızı çiçek
    cx, cy = 16, 18
    for k in range(5):
        a = k * 2 * math.pi / 5 - math.pi / 2
        x, y = cx + math.cos(a) * 7, cy + math.sin(a) * 7
        d.ellipse([x - 4, y - 4, x + 4, y + 4], fill=KIRMIZI, outline=KIRMIZI_K)
    d.ellipse([cx - 3, cy - 3, cx + 3, cy + 3], fill=ALTIN, outline=ALTIN_K)
    d.point((cx, cy), fill=KREM)
    # yaprak
    d.polygon([(4, 28), (12, 25), (9, 29)], fill=renk("#2a6a30"))
    return im


def buyuk_final():
    im, d = zemin(32, *DK)
    # koni ve dört kurşun
    d.polygon([(3, 28), (29, 6), (29, 28)], fill=renk("#6a0c18", 140))
    d.line([(3, 28), (29, 6)], fill=KIRMIZI)
    d.line([(3, 28), (29, 28)], fill=KIRMIZI)
    for i, (x, y) in enumerate([(9, 22), (14, 18), (19, 14), (22, 21)]):
        _kursun(d, x, y, kirmizi=(i == 3))
    d.ellipse([1, 25, 7, 31], fill=ALTIN, outline=ALTIN_K)
    return im


def ikonlar():
    return {"dort_kursun_0": ziplayan_fisek(), "dort_kursun_1": uzak_hukum(), "dort_kursun_2": sahne_kapani(),
            "dort_kursun_3": buyuk_final()}


def portre():
    im, d = portre_zemin("#5a1020", "#10040a", "#d0a040")
    # perde katları
    for x in range(0, 64, 8):
        d.rectangle([x, 0, x + 3, 63], fill=renk("#3a0812"))
    # omuzlar: koyu kırmızı ceket, altın kenar
    d.polygon([(4, 63), (10, 46), (54, 46), (60, 63)], fill=renk("#6a1020"), outline=ALTIN)
    d.polygon([(26, 46), (32, 58), (38, 46)], fill=KREM)
    # uzun tüfek omuzda
    d.line([(46, 62), (60, 20)], fill=renk("#3a2414"), width=4)
    d.line([(55, 34), (61, 16)], fill=ALTIN, width=2)
    # kafa (blok) ve maske: yarısı gülen, yarısı soğuk
    d.rectangle([18, 14, 46, 44], fill=TEN, outline=TEN_K)
    d.rectangle([18, 14, 46, 22], fill=renk("#2a1810"))  # saç
    d.polygon([(18, 22), (46, 22), (46, 38), (32, 42), (18, 38)], fill=renk("#f4e8d0"), outline=ALTIN_K)
    d.line([(32, 22), (32, 42)], fill=ALTIN)
    d.rectangle([22, 27, 27, 29], fill=renk("#200608"))
    d.rectangle([37, 27, 42, 29], fill=renk("#200608"))
    d.point((24, 28), fill=renk("#ff5060"))
    d.point((39, 28), fill=renk("#ff5060"))
    d.arc([22, 30, 30, 37], start=20, end=160, fill=KIRMIZI)   # sol yarı gülümser
    d.line([(35, 35), (42, 35)], fill=KIRMIZI_K)                # sağ yarı düz
    # yaka çiçeği
    d.ellipse([12, 48, 18, 54], fill=KIRMIZI, outline=KIRMIZI_K)
    d.point((15, 51), fill=ALTIN)
    return im

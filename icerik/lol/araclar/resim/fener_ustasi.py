"""Fener Ustası (Parti 19): mor gece, fener sarısı, demir; kukuletalı usta ve sokak feneri. 32x32 ikon, 64x64 portre."""
from resimler import *  # noqa: F401,F403

FU = ("#2a1a4a", "#0a0614", "#ffd25a")
MOR, SARI, KREM, DEMIR, DEMIR_K = renk("#7a4ac8"), renk("#ffd25a"), renk("#fff4d0"), renk("#6a6a78"), renk("#2a2a34")


def _fener(d, x, y, olcek=1.0, isik=True):
    s = olcek
    d.line([(x, y + 10 * s), (x, y + 20 * s)], fill=DEMIR, width=max(1, int(2 * s)))
    d.polygon([(x - 4 * s, y + 10 * s), (x + 4 * s, y + 10 * s), (x + 3 * s, y), (x - 3 * s, y)], fill=SARI if isik else KREM, outline=DEMIR_K)
    d.polygon([(x - 5 * s, y), (x + 5 * s, y), (x, y - 4 * s)], fill=DEMIR, outline=DEMIR_K)


def fener_sicrayisi():
    im, d = zemin(32, *FU)
    d.arc([4, 8, 28, 34], start=200, end=320, fill=SARI, width=2)
    _fener(d, 22, 6, 0.8)
    ok_ucu(d, 26, 14, 0.6, 5, KREM)
    return im


def parlayan_fener():
    im, d = zemin(32, *FU)
    d.ellipse([6, 4, 26, 24], fill=renk("#ffd25a", 90))
    _fener(d, 16, 8, 1.0)
    return im


def karsi_durus():
    im, d = zemin(32, *FU)
    d.ellipse([3, 3, 29, 29], outline=SARI, width=2)
    d.ellipse([8, 8, 24, 24], outline=MOR, width=2)
    _fener(d, 16, 9, 0.6)
    for x, y in ((4, 16), (28, 16), (16, 4)):
        d.point((x, y), fill=KREM)
    return im


def usta_fenerci():
    im, d = zemin(32, *FU)
    d.rectangle([2, 24, 30, 27], fill=renk("#3a2a5a"))
    for k in range(5):
        d.line([(16, 24), (4 + k * 6, 30)], fill=SARI)
    _fener(d, 16, 6, 0.9)
    d.line([(4, 10), (8, 12)], fill=KREM)
    d.line([(28, 10), (24, 12)], fill=KREM)
    return im


def ikonlar():
    return {"fener_ustasi_0": fener_sicrayisi(), "fener_ustasi_1": parlayan_fener(), "fener_ustasi_2": karsi_durus(),
            "fener_ustasi_3": usta_fenerci()}


def portre():
    im, d = portre_zemin("#3a2a6a", "#0a0614", "#ffd25a")
    # omuzlar: mor pelerin, demir omuzluk
    d.polygon([(4, 63), (10, 46), (54, 46), (60, 63)], fill=renk("#4a2a8a"), outline=MOR)
    d.rectangle([8, 44, 20, 52], fill=DEMIR, outline=DEMIR_K)
    d.rectangle([44, 44, 56, 52], fill=DEMIR, outline=DEMIR_K)
    # kukuleta + yüz gölgede, iki parlayan göz
    d.polygon([(14, 46), (14, 16), (22, 6), (42, 6), (50, 16), (50, 46)], fill=renk("#3a1e6a"), outline=MOR)
    d.rectangle([20, 18, 44, 44], fill=renk("#140c24"))
    d.rectangle([24, 28, 29, 31], fill=SARI)
    d.rectangle([35, 28, 40, 31], fill=SARI)
    d.rectangle([20, 34, 44, 44], fill=renk("#5a4a6a"))  # ağız örtüsü
    _fener(d, 56, 34, 0.9)
    return im

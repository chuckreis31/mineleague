"""Örümcek Kraliçe (Parti 21): kızıl, koyu mor, siyah; insan ikonları (0-3) mor zemin, örümcek ikonları (4-7) kızıl-kara
zemin. 32x32 ikon, 64x64 portre."""
from resimler import *  # noqa: F401,F403

INSAN_Z = ("#3a1450", "#10041a", "#c070ff")
ORUMCEK_Z = ("#4a0a14", "#140205", "#ff4060")
KIZIL, KIZIL_A, MOR, KOYU = renk("#e02040"), renk("#ff8090"), renk("#7a30b0"), renk("#1a0624")
AG, YESIL, ALTIN = renk("#f0e8f4"), renk("#80ff60"), renk("#e0b050")


def _orumcek(d, x, y, b=1.0, govde=None, goz=None):
    govde = govde or KOYU
    for k in range(4):
        aci = -0.9 + k * 0.6
        for s in (-1, 1):
            ux = x + s * (5 + 2 * k * 0.3) * b
            uy = y - 3 * b + k * 2 * b
            d.line([(x, y + (k - 1.5) * b), (ux, uy - 3 * b), (ux + s * 3 * b, uy + 4 * b)], fill=renk("#8a4a9a"), width=max(1, int(b)))
    d.ellipse([x - 4 * b, y - 1 * b, x + 4 * b, y + 8 * b], fill=govde, outline=KIZIL)
    d.ellipse([x - 3 * b, y - 5 * b, x + 3 * b, y + 1 * b], fill=govde, outline=KIZIL)
    for gx in (-1.5, 1.5):
        d.point((x + gx * b, y - 3 * b), fill=goz or KIZIL_A)


def zehir_damlasi():
    im, d = zemin(32, *INSAN_Z)
    for k in range(4):
        d.line([(2 + k * 2, 26 - k), (14, 18)], fill=renk("#80ff60", 60 + k * 40))
    d.polygon([(20, 6), (27, 18), (20, 26), (13, 18)], fill=KIZIL, outline=KIZIL_A)
    d.ellipse([17, 15, 23, 21], fill=YESIL)
    return im


def patlayan_yavru():
    im, d = zemin(32, *INSAN_Z)
    _orumcek(d, 14, 16, 1.2, MOR)
    for k in range(6):
        d.line([(24, 8), (24 + (k - 2.5) * 1.5, 3 + (k % 2) * 2)], fill=KIZIL_A)
    d.ellipse([20, 6, 28, 12], fill=KIZIL)
    return im


def koza():
    im, d = zemin(32, *INSAN_Z)
    d.ellipse([9, 4, 23, 28], fill=renk("#f0e8f4", 200), outline=AG)
    for k in range(5):
        d.line([(9, 8 + k * 4), (23, 10 + k * 4)], fill=renk("#a890b8"))
    d.line([(16, 0), (16, 4)], fill=AG)
    return im


def orumcek_bicimi():
    im, d = zemin(32, *INSAN_Z)
    d.ellipse([3, 8, 13, 18], fill=MOR, outline=AG)
    ok_ucu(d, 19, 13, 0, 5, ALTIN)
    d.line([(14, 13), (19, 13)], fill=ALTIN, width=2)
    _orumcek(d, 24, 20, 0.7)
    return im


def zehirli_isirik():
    im, d = zemin(32, *ORUMCEK_Z)
    d.polygon([(8, 6), (14, 6), (12, 22)], fill=AG, outline=KIZIL_A)
    d.polygon([(18, 6), (24, 6), (20, 22)], fill=AG, outline=KIZIL_A)
    d.ellipse([10, 22, 22, 30], fill=YESIL)
    return im


def cilgin_kosusturma():
    im, d = zemin(32, *ORUMCEK_Z)
    _orumcek(d, 10, 18, 0.7)
    _orumcek(d, 22, 12, 0.7)
    for k in range(3):
        d.arc([2 + k * 3, 2 + k * 3, 30 - k * 3, 30 - k * 3], 300, 360, fill=KIZIL_A, width=1)
    return im


def iple_yukselis():
    im, d = zemin(32, *ORUMCEK_Z)
    d.line([(16, 0), (16, 16)], fill=AG, width=1)
    _orumcek(d, 16, 20, 1.0)
    ok_ucu(d, 26, 10, -90, 5, AG)
    return im


def insan_bicimi():
    im, d = zemin(32, *ORUMCEK_Z)
    _orumcek(d, 8, 14, 0.6)
    ok_ucu(d, 21, 14, 0, 5, ALTIN)
    d.line([(15, 14), (21, 14)], fill=ALTIN, width=2)
    d.ellipse([22, 18, 30, 28], fill=MOR, outline=AG)
    return im


def ikonlar():
    return {"orumcek_kralice_0": zehir_damlasi(), "orumcek_kralice_1": patlayan_yavru(), "orumcek_kralice_2": koza(),
            "orumcek_kralice_3": orumcek_bicimi(), "orumcek_kralice_4": zehirli_isirik(), "orumcek_kralice_5": cilgin_kosusturma(),
            "orumcek_kralice_6": iple_yukselis(), "orumcek_kralice_7": insan_bicimi()}


def portre():
    im, d = portre_zemin("#3a1040", "#0a0210", "#ff4060")
    # omuzlar: kızıl-siyah elbise, örümcek bacağı gibi sivri omuzluklar
    d.polygon([(4, 63), (10, 46), (54, 46), (60, 63)], fill=renk("#1a0620"), outline=KIZIL)
    for s in (-1, 1):
        cx = 32 + s * 20
        d.polygon([(cx, 46), (cx + s * 12, 30), (cx + s * 4, 47)], fill=renk("#2a0a30"), outline=KIZIL)
    d.polygon([(24, 46), (32, 58), (40, 46)], fill=KIZIL)
    # kafa: soluk ten, kızıl dudak, koyu göz
    d.rectangle([18, 18, 46, 44], fill=renk("#e8d0d0"), outline=renk("#a08888"))
    d.rectangle([22, 28, 27, 30], fill=renk("#4a0a20"))
    d.rectangle([37, 28, 42, 30], fill=renk("#4a0a20"))
    d.line([(21, 25), (27, 27)], fill=renk("#1a0410"), width=2)
    d.line([(37, 27), (43, 25)], fill=renk("#1a0410"), width=2)
    d.rectangle([29, 37, 35, 38], fill=KIZIL)
    # saç: siyah, uzun, ortadan ayrık; tepede kızıl taşlı taç
    d.rectangle([16, 10, 48, 20], fill=renk("#0a0410"))
    d.rectangle([14, 16, 19, 52], fill=renk("#0a0410"))
    d.rectangle([45, 16, 50, 52], fill=renk("#0a0410"))
    d.polygon([(20, 12), (24, 2), (28, 10), (32, 0), (36, 10), (40, 2), (44, 12)], fill=renk("#2a0a30"), outline=KIZIL)
    d.ellipse([30, 5, 34, 9], fill=KIZIL)
    _orumcek(d, 56, 10, 0.6)
    return im

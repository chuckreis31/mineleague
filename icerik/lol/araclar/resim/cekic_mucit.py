"""Çekiç Mucit (Parti 21): çelik mavisi, camgöbeği enerji, altın süsler. Çekiç formu ikonları (0-3) mavi zemin, top formu
ikonları (4-7) camgöbeği zemin: HUD'da form bir bakışta okunur. 32x32 ikon, 64x64 portre."""
from resimler import *  # noqa: F401,F403

CEKIC_Z = ("#1c3050", "#08101c", "#7ab8ff")
TOP_Z = ("#0c3a40", "#041416", "#60f0e0")
MAVI, MAVI_A, CELIK, CELIK_K = renk("#4fa8ff"), renk("#b8dcff"), renk("#a8b4c4"), renk("#5a6474")
CAM, CAM_A, ALTIN, ALTIN_K, BEYAZ = renk("#40f0e0"), renk("#b0fff6"), renk("#ffc850"), renk("#b08020"), renk("#f0f8ff")


def _cekic(d, x, y, aci=0):
    """Çekiç: sap + iri baş (x, y: baş ortası)."""
    if aci == 0:
        d.rectangle([x - 1, y + 3, x + 1, y + 13], fill=renk("#6a4a2a"))
        d.rectangle([x - 7, y - 4, x + 7, y + 3], fill=CELIK, outline=CELIK_K)
        d.rectangle([x - 2, y - 3, x + 2, y + 2], fill=CAM)
    else:
        d.line([(x, y), (x + 9, y + 9)], fill=renk("#6a4a2a"), width=2)
        d.polygon([(x - 6, y - 2), (x - 2, y - 6), (x + 4, y), (x, y + 4)], fill=CELIK, outline=CELIK_K)
        d.ellipse([x - 2, y - 2, x + 1, y + 1], fill=CAM)


def _simsek(d, x, y, boy, c):
    d.line([(x, y), (x - 2, y + boy * 0.45), (x + 2, y + boy * 0.5), (x - 1, y + boy)], fill=c, width=2)


def gok_sicrayisi():
    im, d = zemin(32, *CEKIC_Z)
    d.arc([2, 4, 30, 34], 200, 340, fill=MAVI_A, width=1)
    _cekic(d, 16, 9)
    for k, (x, y) in enumerate([(5, 27), (11, 29), (21, 29), (27, 27)]):
        d.line([(16, 26), (x, y)], fill=MAVI, width=1)
    d.ellipse([10, 24, 22, 30], outline=MAVI_A)
    return im


def kivilcim_halesi():
    im, d = zemin(32, *CEKIC_Z)
    d.ellipse([3, 3, 29, 29], outline=MAVI, width=2)
    d.ellipse([8, 8, 24, 24], outline=renk("#4fa8ff", 120))
    _simsek(d, 9, 5, 9, BEYAZ)
    _simsek(d, 24, 18, 9, BEYAZ)
    _simsek(d, 5, 17, 7, MAVI_A)
    d.ellipse([13, 13, 19, 19], fill=MAVI_A)
    return im


def sarsici_vurus():
    im, d = zemin(32, *CEKIC_Z)
    _cekic(d, 10, 10, 1)
    d.polygon([(20, 14), (30, 10), (26, 18), (31, 22), (21, 20)], fill=MAVI, outline=BEYAZ)
    for k in range(3):
        ok_ucu(d, 22 + k * 3, 26, 0, 3, MAVI_A)
    return im


def topa_gecis():
    im, d = zemin(32, *CEKIC_Z)
    _cekic(d, 9, 12)
    ok_ucu(d, 21, 16, 0, 5, ALTIN)
    d.line([(15, 16), (21, 16)], fill=ALTIN, width=2)
    d.rectangle([22, 10, 30, 22], fill=CAM, outline=CAM_A)
    return im


def _top(d, x, y):
    """Kola takılı top: gövde + namlu (sağa bakar)."""
    d.rectangle([x - 8, y - 4, x + 2, y + 4], fill=CELIK, outline=CELIK_K)
    d.rectangle([x + 2, y - 3, x + 10, y + 3], fill=renk("#6a7888"), outline=CELIK_K)
    d.rectangle([x - 5, y - 2, x - 1, y + 2], fill=CAM)
    d.line([(x - 8, y - 5), (x + 2, y - 5)], fill=ALTIN)


def yuklu_gulle():
    im, d = zemin(32, *TOP_Z)
    for k in range(4):
        d.line([(2 + k * 3, 24 - k), (14, 18)], fill=renk("#40f0e0", 70 + k * 40))
    d.ellipse([13, 8, 27, 22], fill=CAM, outline=CAM_A)
    d.ellipse([17, 12, 23, 18], fill=BEYAZ)
    return im


def asiri_devir():
    im, d = zemin(32, *TOP_Z)
    _top(d, 14, 17)
    for k in range(3):
        d.arc([2 + k * 2, 5 + k * 2, 30 - k * 2, 29 - k * 2], 300 - k * 30, 360 - k * 30, fill=CAM_A, width=2)
    for k in range(3):
        d.rectangle([4 + k * 4, 26, 6 + k * 4, 29], fill=ALTIN)
    return im


def hiz_kemeri():
    im, d = zemin(32, *TOP_Z)
    d.rectangle([4, 6, 7, 28], fill=CELIK, outline=CELIK_K)
    d.rectangle([25, 6, 28, 28], fill=CELIK, outline=CELIK_K)
    d.ellipse([3, 3, 8, 8], fill=CAM_A)
    d.ellipse([24, 3, 29, 8], fill=CAM_A)
    for k, c in enumerate([CAM, ALTIN, CAM]):
        d.line([(8, 12 + k * 5), (24, 12 + k * 5)], fill=c, width=2)
    ok_ucu(d, 22, 17, 0, 4, BEYAZ)
    return im


def cekice_gecis():
    im, d = zemin(32, *TOP_Z)
    d.rectangle([2, 10, 10, 22], fill=CAM, outline=CAM_A)
    d.line([(11, 16), (17, 16)], fill=ALTIN, width=2)
    ok_ucu(d, 17, 16, 0, 5, ALTIN)
    _cekic(d, 25, 12)
    return im


def ikonlar():
    return {"cekic_mucit_0": gok_sicrayisi(), "cekic_mucit_1": kivilcim_halesi(), "cekic_mucit_2": sarsici_vurus(),
            "cekic_mucit_3": topa_gecis(), "cekic_mucit_4": yuklu_gulle(), "cekic_mucit_5": asiri_devir(),
            "cekic_mucit_6": hiz_kemeri(), "cekic_mucit_7": cekice_gecis()}


def portre():
    im, d = portre_zemin("#1c3a5a", "#08101c", "#7ab8ff")
    # omuzlar: çelik zırh yelek, altın kenar, camgöbeği çekirdek
    d.polygon([(4, 63), (10, 46), (54, 46), (60, 63)], fill=renk("#34465c"), outline=CELIK)
    d.line([(10, 47), (54, 47)], fill=ALTIN, width=2)
    d.ellipse([27, 50, 37, 60], fill=CAM, outline=CAM_A)
    # kafa: açık ten, kararlı bakış, kısa kahverengi saç, tek gözde mercek
    d.rectangle([18, 18, 46, 44], fill=renk("#e0b090"), outline=renk("#9a6a50"))
    d.rectangle([22, 28, 27, 30], fill=renk("#203048"))
    d.rectangle([37, 28, 42, 30], fill=renk("#203048"))
    d.line([(21, 25), (27, 26)], fill=renk("#3a2414"), width=2)
    d.line([(37, 26), (43, 25)], fill=renk("#3a2414"), width=2)
    d.line([(29, 38), (35, 38)], fill=renk("#8a4a40"))
    d.ellipse([35, 25, 45, 33], outline=ALTIN)
    d.rectangle([16, 10, 48, 20], fill=renk("#5a3a20"))
    d.polygon([(16, 20), (24, 12), (32, 18), (40, 10), (48, 18), (48, 10), (16, 10)], fill=renk("#6a4628"))
    d.rectangle([16, 18, 19, 30], fill=renk("#5a3a20"))
    d.rectangle([45, 18, 48, 30], fill=renk("#5a3a20"))
    # omzunda çekiç sapı, köşede kıvılcım
    d.line([(52, 46), (62, 22)], fill=renk("#6a4a2a"), width=3)
    d.rectangle([54, 12, 63, 24], fill=CELIK, outline=CELIK_K)
    d.rectangle([57, 15, 60, 20], fill=CAM)
    _simsek(d, 6, 8, 12, MAVI_A)
    return im

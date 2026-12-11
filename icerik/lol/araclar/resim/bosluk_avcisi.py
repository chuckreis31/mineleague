"""Boşluk Avcısı (Parti 20): boşluk moru, koyu kabuk, menekşe uçlar; böcek kabuklu avcı, pençeler, dikenler. 32x32 ikon, 64x64 portre."""
from resimler import *  # noqa: F401,F403

BA = ("#3a1a5a", "#0a0412", "#c080ff")
MOR, MENEKSE, KABUK, KABUK_A, YESIL, KOYU = (renk("#8a3cff"), renk("#e0a8ff"), renk("#2a1e3e"), renk("#4a3a6a"), renk("#6ae0a0"),
                                             renk("#08040e"))


def _pence(d, x, y, boy, aci_sag=True):
    """Üç çapraz pençe izi (hilal)."""
    for k in range(3):
        ox = x + k * 4
        if aci_sag:
            d.line([(ox, y), (ox + boy // 2, y + boy)], fill=MENEKSE, width=2)
            d.line([(ox + 1, y), (ox + boy // 2 + 1, y + boy)], fill=renk("#ffffff", 120))
        else:
            d.line([(ox + boy // 2, y), (ox, y + boy)], fill=MENEKSE, width=2)


def yarik_pence():
    im, d = zemin(32, *BA)
    d.polygon([(4, 28), (8, 12), (14, 6), (12, 16), (16, 26)], fill=KABUK_A, outline=MOR)
    _pence(d, 12, 6, 18)
    d.ellipse([22, 3, 28, 9], fill=renk("#8a3cff", 120))
    return im


def diken_atisi():
    im, d = zemin(32, *BA)
    for k, (x0, y0, x1, y1) in enumerate(((4, 26, 20, 12), (6, 20, 24, 8), (10, 28, 26, 18))):
        d.line([(x0, y0), (x1, y1)], fill=renk("#8a3cff", 90 + 50 * k), width=1)
        d.polygon([(x1 + 3, y1 - 3), (x1 - 1, y1 - 1), (x1 + 1, y1 + 1)], fill=MENEKSE)
    d.ellipse([20, 3, 30, 13], outline=YESIL)
    return im


def av_sicrayisi():
    im, d = zemin(32, *BA)
    d.arc([3, 6, 29, 34], start=200, end=330, fill=renk("#c080ff", 150), width=2)
    # kanatlı siluet havada
    d.polygon([(16, 6), (19, 12), (16, 16), (13, 12)], fill=KABUK_A, outline=MENEKSE)
    d.polygon([(13, 10), (3, 6), (8, 14)], fill=renk("#6ae0a0", 140))
    d.polygon([(19, 10), (29, 6), (24, 14)], fill=renk("#6ae0a0", 140))
    d.line([(6, 28), (26, 28)], fill=MOR, width=2)
    d.line([(10, 25), (8, 29)], fill=MENEKSE)
    d.line([(22, 25), (24, 29)], fill=MENEKSE)
    return im


def golge_kiligi():
    im, d = zemin(32, *BA)
    d.ellipse([6, 6, 26, 26], fill=renk("#08040e", 200), outline=renk("#8a3cff", 160))
    d.ellipse([10, 10, 22, 22], outline=renk("#e0a8ff", 120))
    d.rectangle([12, 14, 14, 15], fill=MENEKSE)
    d.rectangle([18, 14, 20, 15], fill=MENEKSE)
    for k in range(4):
        d.point((4 + k * 7, 4 + (k % 2) * 22), fill=YESIL)
    return im


def ikonlar():
    return {"bosluk_avcisi_0": yarik_pence(), "bosluk_avcisi_1": diken_atisi(), "bosluk_avcisi_2": av_sicrayisi(),
            "bosluk_avcisi_3": golge_kiligi()}


def portre():
    im, d = portre_zemin("#2a1240", "#06020c", "#b070ff")
    # sırtta kanat zarları
    d.polygon([(10, 40), (0, 14), (16, 30)], fill=renk("#6ae0a0", 110), outline=renk("#6ae0a0"))
    d.polygon([(54, 40), (64, 14), (48, 30)], fill=renk("#6ae0a0", 110), outline=renk("#6ae0a0"))
    # omuz kabukları
    d.polygon([(4, 63), (12, 44), (52, 44), (60, 63)], fill=KABUK, outline=KABUK_A)
    d.polygon([(10, 48), (22, 44), (20, 54)], fill=KABUK_A)
    d.polygon([(54, 48), (42, 44), (44, 54)], fill=KABUK_A)
    # baş: sivri, uzun böcek başı; boynuz dikenleri
    d.polygon([(20, 44), (18, 22), (24, 10), (32, 6), (40, 10), (46, 22), (44, 44), (32, 50)], fill=KABUK_A, outline=MOR)
    d.polygon([(24, 12), (16, 2), (26, 10)], fill=MOR)
    d.polygon([(40, 12), (48, 2), (38, 10)], fill=MOR)
    d.polygon([(32, 6), (30, 0), (34, 0)], fill=MENEKSE)
    # gözler: menekşe yarıklar, ağız: dişli çene
    d.polygon([(22, 24), (30, 27), (24, 29)], fill=MENEKSE)
    d.polygon([(42, 24), (34, 27), (40, 29)], fill=MENEKSE)
    d.line([(26, 40), (32, 44), (38, 40)], fill=KOYU, width=2)
    for x in (27, 30, 34, 37):
        d.line([(x, 40), (x + 1, 43)], fill=MENEKSE)
    d.line([(32, 12), (32, 22)], fill=MOR)
    return im

"""Ring Patronu (Parti 22): yarı-canavar yumruk dövüşçüsü. Renk dili özgün: koyu bordo zemin, inat altın sarısı, darbe turuncu,
sargı keteni. 32x32 ikon, 64x64 portre."""
from resimler import *  # noqa: F401,F403

RP_Z = ("#4a1a14", "#140604", "#ffc440")
ALTIN, ALTIN_A, TURUNCU, KIZIL = renk("#ffc440"), renk("#fff0b0"), renk("#ff7a28"), renk("#e03020")
TEN, TEN_K, SARGI, SARGI_K = renk("#c88a62"), renk("#8a5a3c"), renk("#e8dcc0"), renk("#9a8a6a")
SAC, SAC_K, KURK, BEYAZ = renk("#b0402a"), renk("#5a1a10"), renk("#d8b080"), renk("#fff8ec")


def _yumruk(d, x, y, boy=1.0, yon=1):
    """Sargılı yumruk (x, y: ortası; yon 1 = sağa bakar)."""
    w, h = int(7 * boy), int(6 * boy)
    d.rectangle([x - w, y - h, x + w, y + h], fill=TEN, outline=TEN_K)
    # parmak eklemleri
    for k in range(4):
        px = x + yon * (w - 1)
        py = y - h + 1 + k * (2 * h - 1) // 4
        d.line([(px - yon, py), (px, py)], fill=TEN_K)
    # bilekte sargı
    bx = x - yon * w
    x0, x1 = sorted([bx, bx - yon * int(5 * boy)])
    d.rectangle([x0, y - h + 1, x1, y + h - 1], fill=SARGI, outline=SARGI_K)
    d.line([(x0 + 2, y - h + 1), (x0 + 2, y + h - 1)], fill=SARGI_K)


def yapistir():
    im, d = zemin(32, *RP_Z)
    for k in range(3):
        d.line([(2, 9 + k * 7), (9, 9 + k * 7)], fill=renk("#ff7a28", 110 + k * 40), width=1)
    _yumruk(d, 17, 11, 0.9)
    _yumruk(d, 19, 23, 0.9)
    d.ellipse([22, 5, 30, 17], outline=ALTIN)
    d.ellipse([24, 17, 31, 29], outline=TURUNCU)
    return im


def balyoz_gibi():
    im, d = zemin(32, *RP_Z)
    # yamuk şok dalgası
    d.polygon([(10, 12), (31, 3), (31, 29), (10, 20)], fill=renk("#ffc440", 70))
    d.line([(10, 16), (31, 16)], fill=BEYAZ, width=2)
    d.line([(10, 12), (31, 3)], fill=ALTIN)
    d.line([(10, 20), (31, 29)], fill=ALTIN)
    _yumruk(d, 9, 16, 1.1)
    d.ellipse([12, 10, 18, 22], outline=ALTIN_A)
    return im


def surat_dagitan():
    im, d = zemin(32, *RP_Z)
    # iki kafa ortada çarpışır
    d.rectangle([3, 11, 12, 20], fill=renk("#7a6a8a"), outline=renk("#3a2a4a"))
    d.rectangle([20, 11, 29, 20], fill=renk("#7a6a8a"), outline=renk("#3a2a4a"))
    d.rectangle([5, 14, 7, 15], fill=renk("#1a1020"))
    d.rectangle([25, 14, 27, 15], fill=renk("#1a1020"))
    ok_ucu(d, 14, 16, 0, 4, TURUNCU)
    ok_ucu(d, 18, 16, 180, 4, TURUNCU)
    for (x, y) in ((16, 6), (11, 25), (21, 26)):
        d.polygon([(x, y - 3), (x + 1, y - 1), (x + 3, y), (x + 1, y + 1), (x, y + 3), (x - 1, y + 1), (x - 3, y), (x - 1, y - 1)], fill=ALTIN)
    return im


def yurek_hoplatan():
    im, d = zemin(32, *RP_Z)
    # yere çakılan gövde + krater
    d.ellipse([3, 22, 29, 30], fill=renk("#2a1208"), outline=TURUNCU)
    d.line([(8, 26), (4, 30)], fill=KIZIL)
    d.line([(24, 26), (29, 30)], fill=KIZIL)
    d.rectangle([13, 8, 19, 22], fill=renk("#7a6a8a"), outline=renk("#3a2a4a"))
    d.rectangle([12, 21, 20, 25], fill=renk("#7a6a8a"), outline=renk("#3a2a4a"))
    _yumruk(d, 16, 5, 0.6)
    for k in range(3):
        ok_ucu(d, 7 + k * 9, 14, 90, 3, ALTIN)
    return im


def ikonlar():
    return {"ring_patronu_0": yapistir(), "ring_patronu_1": balyoz_gibi(), "ring_patronu_2": surat_dagitan(),
            "ring_patronu_3": yurek_hoplatan()}


def portre():
    im, d = portre_zemin("#5a1e14", "#140604", "#ffc440")
    # omuzlar: çıplak kaslı omuz, kürk yaka, göğüste altın zincir
    d.polygon([(2, 63), (8, 46), (56, 46), (62, 63)], fill=TEN, outline=TEN_K)
    d.polygon([(10, 48), (20, 42), (44, 42), (54, 48), (46, 54), (18, 54)], fill=KURK, outline=renk("#8a6a40"))
    d.line([(24, 56), (32, 62), (40, 56)], fill=ALTIN, width=2)
    # kafa: geniş çene, kalın kaş, yarı-canavar sivri kulaklar
    d.rectangle([18, 18, 46, 44], fill=TEN, outline=TEN_K)
    d.polygon([(14, 22), (18, 20), (18, 30)], fill=TEN, outline=TEN_K)
    d.polygon([(50, 22), (46, 20), (46, 30)], fill=TEN, outline=TEN_K)
    d.rectangle([22, 28, 27, 30], fill=renk("#2a1408"))
    d.rectangle([37, 28, 42, 30], fill=renk("#2a1408"))
    d.rectangle([24, 28, 25, 29], fill=ALTIN)
    d.rectangle([39, 28, 40, 29], fill=ALTIN)
    d.line([(20, 25), (28, 27)], fill=SAC_K, width=2)
    d.line([(36, 27), (44, 25)], fill=SAC_K, width=2)
    # sırıtış ve köpek dişi
    d.line([(26, 38), (38, 37)], fill=renk("#5a2a20"), width=2)
    d.point([(28, 39), (36, 39)], fill=BEYAZ)
    # favoriler ve arkaya taranmış kızıl saç
    d.rectangle([18, 26, 20, 38], fill=SAC)
    d.rectangle([44, 26, 46, 38], fill=SAC)
    d.polygon([(16, 20), (20, 10), (32, 7), (46, 9), (50, 18), (46, 20), (40, 14), (24, 14), (18, 22)], fill=SAC, outline=SAC_K)
    d.line([(24, 11), (40, 10)], fill=renk("#d86040"))
    # köşede sargılı yumruk
    _yumruk(d, 54, 12, 0.9, -1)
    return im

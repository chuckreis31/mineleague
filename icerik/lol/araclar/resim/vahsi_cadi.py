"""Vahşi Cadı (Parti 21): orman yeşili, altın, toprak; insan ikonları (0-3) yeşil zemin, puma ikonları (4-7) turuncu-kahve
zemin. 32x32 ikon, 64x64 portre."""
from resimler import *  # noqa: F401,F403

INSAN_Z = ("#1a3a20", "#06140a", "#70e090")
PUMA_Z = ("#4a2a10", "#140a04", "#ffa040")
YESIL, YESIL_A, ZUMRUT = renk("#40e070"), renk("#b0ffc0"), renk("#20b060")
ALTIN, KREM, TURUNCU, TURUNCU_A = renk("#ffd060"), renk("#f0ffe8"), renk("#ff9030"), renk("#ffd0a0")
TAS, AHSAP, POST, POST_K = renk("#b0b8b0"), renk("#7a5230"), renk("#c89050"), renk("#7a5028")


def _mizrak(d, x0, y0, x1, y1):
    d.line([(x0, y0), (x1, y1)], fill=AHSAP, width=2)
    d.polygon([(x1 - 1, y1 + 3), (x1 + 4, y1 - 4), (x1 + 3, y1 + 2)], fill=TAS, outline=KREM)
    d.line([(x0 + 2, y0 - 1), (x0 + 4, y0 - 4)], fill=YESIL, width=1)


def _pence(d, x, y, c, boy=10):
    for k in range(3):
        d.line([(x + k * 4, y), (x + k * 4 + 3, y + boy)], fill=c, width=2)


def av_mizragi():
    im, d = zemin(32, *INSAN_Z)
    for k in range(4):
        d.line([(2 + k * 2, 28 - k), (12, 20)], fill=renk("#40e070", 60 + k * 45))
    _mizrak(d, 8, 26, 24, 8)
    return im


def diken_kapani():
    im, d = zemin(32, *INSAN_Z)
    d.ellipse([5, 16, 27, 28], outline=ZUMRUT, width=2)
    for k in range(7):
        x = 7 + k * 3
        d.polygon([(x - 1, 22), (x + 1, 22), (x, 12 + (k % 2) * 3)], fill=YESIL_A)
    d.ellipse([13, 19, 19, 25], fill=ALTIN)
    return im


def yaban_pinari():
    im, d = zemin(32, *INSAN_Z)
    d.polygon([(16, 4), (24, 16), (16, 28), (8, 16)], fill=renk("#40e070", 120), outline=YESIL_A)
    d.ellipse([12, 12, 20, 20], fill=KREM)
    d.line([(16, 9), (16, 23)], fill=ZUMRUT, width=2)
    d.line([(10, 16), (22, 16)], fill=ZUMRUT, width=2)
    return im


def puma_bicimi():
    im, d = zemin(32, *INSAN_Z)
    d.ellipse([4, 8, 16, 20], fill=YESIL, outline=YESIL_A)
    ok_ucu(d, 21, 14, 0, 5, ALTIN)
    d.line([(16, 14), (21, 14)], fill=ALTIN, width=2)
    _pence(d, 19, 18, TURUNCU, 9)
    return im


def _puma_kafa(d, x, y, b=1.0):
    d.polygon([(x - 7 * b, y - 2 * b), (x - 4 * b, y - 8 * b), (x - 1 * b, y - 4 * b), (x + 1 * b, y - 4 * b), (x + 4 * b, y - 8 * b),
               (x + 7 * b, y - 2 * b), (x + 5 * b, y + 5 * b), (x, y + 8 * b), (x - 5 * b, y + 5 * b)], fill=POST, outline=POST_K)
    d.rectangle([x - 4 * b, y - 1 * b, x - 2 * b, y], fill=YESIL)
    d.rectangle([x + 2 * b, y - 1 * b, x + 4 * b, y], fill=YESIL)
    d.polygon([(x - 2 * b, y + 3 * b), (x + 2 * b, y + 3 * b), (x, y + 5 * b)], fill=renk("#3a2010"))


def pence_darbesi():
    im, d = zemin(32, *PUMA_Z)
    _pence(d, 6, 6, TURUNCU, 18)
    _pence(d, 7, 6, TURUNCU_A, 6)
    d.ellipse([20, 18, 30, 28], fill=renk("#c03020"))
    return im


def sicrayis():
    im, d = zemin(32, *PUMA_Z)
    d.arc([3, 6, 29, 34], 200, 340, fill=TURUNCU_A, width=2)
    _puma_kafa(d, 16, 12, 0.8)
    d.ellipse([8, 25, 24, 30], outline=TURUNCU)
    return im


def pence_savurma():
    im, d = zemin(32, *PUMA_Z)
    d.pieslice([2, 6, 30, 34], 180, 360, fill=renk("#ff9030", 90), outline=TURUNCU)
    _pence(d, 9, 10, TURUNCU_A, 12)
    return im


def insan_bicimi():
    im, d = zemin(32, *PUMA_Z)
    _puma_kafa(d, 9, 14, 0.6)
    ok_ucu(d, 22, 14, 0, 5, ALTIN)
    d.line([(15, 14), (22, 14)], fill=ALTIN, width=2)
    d.ellipse([22, 20, 30, 28], fill=YESIL, outline=YESIL_A)
    return im


def ikonlar():
    return {"vahsi_cadi_0": av_mizragi(), "vahsi_cadi_1": diken_kapani(), "vahsi_cadi_2": yaban_pinari(), "vahsi_cadi_3": puma_bicimi(),
            "vahsi_cadi_4": pence_darbesi(), "vahsi_cadi_5": sicrayis(), "vahsi_cadi_6": pence_savurma(), "vahsi_cadi_7": insan_bicimi()}


def portre():
    im, d = portre_zemin("#1e4a28", "#06140a", "#70e090")
    # omuzlar: post omuzluk, yeşil kumaş, kemik kolye
    d.polygon([(4, 63), (10, 46), (54, 46), (60, 63)], fill=renk("#2e6a3a"), outline=ZUMRUT)
    d.polygon([(8, 50), (14, 44), (22, 48), (18, 56)], fill=POST, outline=POST_K)
    d.polygon([(56, 50), (50, 44), (42, 48), (46, 56)], fill=POST, outline=POST_K)
    for k in range(5):
        d.ellipse([22 + k * 4, 50, 25 + k * 4, 53], fill=KREM)
    # kafa: esmer ten, kararlı bakış, yüzde yeşil boya çizgisi
    d.rectangle([18, 18, 46, 44], fill=renk("#b07850"), outline=renk("#7a4a30"))
    d.rectangle([22, 28, 27, 30], fill=renk("#183018"))
    d.rectangle([37, 28, 42, 30], fill=renk("#183018"))
    d.line([(21, 26), (27, 25)], fill=renk("#201008"), width=2)
    d.line([(37, 25), (43, 26)], fill=renk("#201008"), width=2)
    d.line([(29, 38), (35, 38)], fill=renk("#6a3028"))
    d.line([(20, 33), (25, 34)], fill=YESIL, width=1)
    d.line([(39, 34), (44, 33)], fill=YESIL, width=1)
    # saç: koyu kahve, uzun, yanlarda omuza iner; tepede tüy
    d.rectangle([16, 10, 48, 20], fill=renk("#2a1608"))
    d.rectangle([14, 16, 19, 50], fill=renk("#2a1608"))
    d.rectangle([45, 16, 50, 50], fill=renk("#2a1608"))
    d.polygon([(44, 10), (52, 0), (50, 12)], fill=YESIL, outline=ZUMRUT)
    # mızrak sapı çaprazda
    d.line([(2, 62), (14, 30)], fill=AHSAP, width=3)
    d.polygon([(12, 30), (18, 18), (17, 31)], fill=TAS, outline=KREM)
    return im

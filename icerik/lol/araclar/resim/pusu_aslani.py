"""Pusu Aslanı (Parti 23): koyu yeşil-kahve av zemini (çalılık), altın kürk, koyu kahve yele, kızıl av boyası, kemik.
Ortak öğeler: kavisli kemik bıçak, pençe izi, çalı otları. 32x32 ikon, 64x64 portre. Özgün çizim."""
import math

from resimler import *  # noqa: F401,F403

Z = ("#2a3a1a", "#0a1006", "#d8a850")
KURK, KURK_A, KURK_K = renk("#c49652"), renk("#e8c47c"), renk("#7a5228")
YELE, YELE_A = renk("#5c361e"), renk("#8a5630")
KIZIL, KIZIL_A, KIZIL_K = renk("#d02a20"), renk("#ff6a50"), renk("#801810")
KEMIK, KEMIK_K = renk("#ece2c6"), renk("#a8987a")
OT, OT_A = renk("#3e6a26"), renk("#6a9a3a")
GOZ = renk("#ffb428")
KARA = renk("#1a0e06")


def _bicak(d, x0, y0, x1, y1, kavis=4):
    """(x0, y0) kabzadan (x1, y1) uca kavisli kemik bıçak: ağız öne kıvrık, sap deri."""
    a = math.atan2(y1 - y0, x1 - x0)
    ux, uy = math.cos(a), math.sin(a)
    px, py = -uy, ux
    L = math.hypot(x1 - x0, y1 - y0)
    sap = L * 0.28
    d.line([(x0, y0), (x0 + ux * sap, y0 + uy * sap)], fill=YELE, width=3)
    d.line([(x0, y0), (x0 + ux * sap, y0 + uy * sap)], fill=KURK_K, width=1)
    ust, alt = [], []
    for k in range(9):
        t = k / 8
        bx = x0 + ux * (sap + (L - sap) * t)
        by = y0 + uy * (sap + (L - sap) * t)
        egri = kavis * math.sin(t * math.pi * 0.9) * t
        gen = 2.6 * (1 - t) + 0.3
        ust.append((bx + px * (egri + gen), by + py * (egri + gen)))
        alt.append((bx + px * (egri - gen * 0.6), by + py * (egri - gen * 0.6)))
    d.polygon(ust + alt[::-1], fill=KEMIK, outline=KEMIK_K)
    d.line(ust, fill=renk("#ffffff"))
    d.line([(x0 + ux * sap - px * 2, y0 + uy * sap - py * 2), (x0 + ux * sap + px * 2, y0 + uy * sap + py * 2)], fill=KIZIL, width=2)


def _otlar(d, boyut, yogun=1.0):
    for k, x in enumerate(range(1, boyut, 3)):
        h = (5 + (k * 7) % 6) * yogun
        d.line([(x, boyut - 2), (x + (1 if k % 2 else -1), boyut - 2 - h)], fill=OT_A if k % 3 else OT)


def yabani():
    im, d = zemin(32, *Z)
    # üç kızıl pençe izi çaprazına kemik bıçak
    for k in range(3):
        x = 9 + k * 6
        d.line([(x, 4), (x + 8, 26)], fill=KIZIL_K, width=3)
        d.line([(x, 4), (x + 8, 26)], fill=KIZIL_A, width=1)
    _bicak(d, 5, 27, 26, 5, kavis=3)
    return im


def savas_kukremesi():
    im, d = zemin(32, *Z)
    # kükreyen aslan başı (yandan), önüne yayılan ses halkaları
    for r, c in ((14, KIZIL_K), (11, KIZIL), (8, KIZIL_A)):
        d.arc([18 - r, 16 - r, 18 + r, 16 + r], start=-50, end=50, fill=c, width=2)
    d.ellipse([2, 6, 20, 26], fill=YELE, outline=KARA)                       # yele
    d.polygon([(8, 10), (19, 12), (21, 16), (17, 17), (21, 21), (12, 23), (7, 18)], fill=KURK, outline=KURK_K)
    d.polygon([(17, 17), (21, 16), (21, 21)], fill=KIZIL_K)                   # açık ağız
    d.line([(18, 16), (18, 18)], fill=KEMIK)
    d.point((14, 13), fill=GOZ)
    d.line([(9, 9), (11, 6)], fill=YELE_A)
    return im


def bola_atisi():
    im, d = zemin(32, *Z)
    # dönerek uçan bola: iki kemik ağırlık, ortada ip; arkasında hız izi
    for k, c in enumerate((KURK_K, KURK)):
        d.line([(2, 24 - k * 3), (12, 19 - k * 3)], fill=c)
    d.arc([8, 6, 28, 26], start=200, end=340, fill=KURK_A, width=1)
    d.line([(11, 21), (18, 15), (26, 9)], fill=KURK_A, width=1)
    for (x, y) in ((11, 21), (26, 9)):
        d.ellipse([x - 3, y - 3, x + 3, y + 3], fill=KEMIK, outline=KEMIK_K)
        d.point((x - 1, y - 1), fill=renk("#ffffff"))
    d.ellipse([16, 13, 20, 17], fill=KIZIL, outline=KIZIL_K)                  # düğüm
    return im


def av_heyecani():
    im, d = zemin(32, *Z)
    # çalılıkta karanlık; ortada tek kehribar göz, etrafında av işareti
    _otlar(d, 32, 1.6)
    d.ellipse([7, 9, 25, 21], fill=KARA, outline=KURK_K)
    d.ellipse([11, 11, 21, 19], fill=GOZ)
    d.rectangle([15, 11, 17, 19], fill=KARA)
    for (x0, y0, x1, y1) in ((2, 4, 6, 4), (2, 4, 2, 8), (26, 4, 30, 4), (30, 4, 30, 8), (2, 26, 6, 26), (2, 22, 2, 26),
                             (26, 26, 30, 26), (30, 22, 30, 26)):
        d.line([(x0, y0), (x1, y1)], fill=KIZIL_A)
    return im


def ikonlar():
    return {"pusu_aslani_0": yabani(), "pusu_aslani_1": savas_kukremesi(), "pusu_aslani_2": bola_atisi(),
            "pusu_aslani_3": av_heyecani()}


def portre():
    im, d = portre_zemin("#33461e", "#0a1006", "#d8a850")
    _otlar(d, 64, 2.2)
    # omuzlar: yele kürkü, kemik diş kolye
    d.polygon([(0, 63), (6, 48), (58, 48), (64, 63)], fill=YELE)
    d.polygon([(10, 52), (22, 46), (42, 46), (54, 52), (50, 63), (14, 63)], fill=KURK, outline=KURK_K)
    d.line([(20, 52), (44, 52)], fill=KIZIL, width=1)
    for x in (25, 32, 39):
        d.polygon([(x - 1, 53), (x + 1, 53), (x, 58)], fill=KEMIK, outline=KEMIK_K)
    # yele: kafanın arkasında ve yanlarında gür, tırtıklı kenar
    pts = []
    for k in range(24):
        a = math.pi * 2 * k / 24
        r = 26 if k % 2 else 22
        pts.append((32 + math.cos(a) * r, 28 + math.sin(a) * r * 0.95))
    d.polygon(pts, fill=YELE, outline=KARA)
    # kafa (blok): altın kürk, alt yarı açık ağız çevresi
    d.rectangle([18, 12, 46, 42], fill=KURK, outline=KURK_K)
    d.rectangle([21, 32, 43, 42], fill=KURK_A)
    # kulaklar
    for x in (15, 43):
        d.rectangle([x, 6, x + 6, 12], fill=YELE, outline=KARA)
        d.rectangle([x + 2, 8, x + 4, 11], fill=KURK_A)
    # burun köprüsü ve burun
    d.rectangle([29, 22, 35, 34], fill=KURK_K)
    d.rectangle([28, 33, 36, 36], fill=KARA)
    # kaşlar, gözler: sol göz kehribar, sağ göz soluk + yara
    d.rectangle([20, 20, 28, 21], fill=YELE)
    d.rectangle([36, 20, 44, 21], fill=YELE)
    d.rectangle([37, 23, 43, 26], fill=GOZ)
    d.rectangle([40, 23, 41, 26], fill=KARA)
    d.rectangle([21, 23, 27, 26], fill=renk("#c8bea6"))
    d.line([(25, 14), (22, 30)], fill=renk("#7a2a20"), width=2)
    # kızıl av boyası: alında, yanakta
    for x in (26, 32, 38):
        d.line([(x, 13), (x, 17)], fill=KIZIL)
    for y in (31, 34):
        d.line([(40, y), (45, y - 1)], fill=KIZIL)
    # ağız ve dişler
    d.line([(26, 39), (38, 39)], fill=KARA)
    d.polygon([(27, 39), (29, 39), (28, 42)], fill=KEMIK)
    d.polygon([(35, 39), (37, 39), (36, 42)], fill=KEMIK)
    # kemik bıçak sağ omuzda
    _bicak(d, 46, 62, 62, 34, kavis=4)
    return im

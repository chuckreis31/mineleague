"""Sylas (Parti 25): gece mavisi zemin, kara demir zincirler, buz mavisi petrisit büyüsü, çalınan güçte mor. Ortak öğeler:
iri halkalı zincir, bilekte kırık pranga, mavi kıvılcım. 32x32 ikon, 64x64 portre. Özgün çizim."""
import math

from resimler import *  # noqa: F401,F403

Z = ("#1c2a4a", "#060a14", "#6fc8ff")
MAVI, MAVI_A, MAVI_K = renk("#6fc8ff"), renk("#e0f4ff"), renk("#2a5c8a")
MOR, MOR_A = renk("#9a7cff"), renk("#d8ccff")
DEMIR, DEMIR_A, DEMIR_K = renk("#4a525e"), renk("#8a96a6"), renk("#1a1e26")
TEN, TEN_K = renk("#c89878"), renk("#9c6e52")
SAC, SAC_A = renk("#3a2a22"), renk("#5a4434")
GOMLEK, GOMLEK_A = renk("#2c3a5a"), renk("#44567c")
KARA = renk("#05070c")


def _zincir(d, x0, y0, x1, y1, halka=3.0, renkler=(DEMIR, DEMIR_A, DEMIR_K)):
    """(x0, y0)'dan (x1, y1)'e halka halka zincir: sırayla yassı (elips) ve yandan (çizgi) halkalar."""
    a = math.atan2(y1 - y0, x1 - x0)
    ux, uy = math.cos(a), math.sin(a)
    L = math.hypot(x1 - x0, y1 - y0)
    n = max(1, int(L / (halka * 1.5)))
    for k in range(n):
        t = (k + 0.5) * L / n
        cx, cy = x0 + ux * t, y0 + uy * t
        if k % 2 == 0:
            r = halka
            d.ellipse([cx - r, cy - r * 0.75, cx + r, cy + r * 0.75], outline=renkler[2], width=2)
            d.ellipse([cx - r + 0.5, cy - r * 0.75 + 0.5, cx + r - 0.5, cy + r * 0.75 - 0.5], outline=renkler[0])
            d.point((cx - r * 0.5, cy - r * 0.5), fill=renkler[1])
        else:
            d.line([(cx - ux * halka, cy - uy * halka), (cx + ux * halka, cy + uy * halka)], fill=renkler[2], width=3)
            d.line([(cx - ux * halka, cy - uy * halka), (cx + ux * halka, cy + uy * halka)], fill=renkler[1], width=1)


def _kivilcim(d, noktalar, c=None):
    for (x, y) in noktalar:
        d.point((x, y), fill=c or MAVI_A)


def kirbac():
    im, d = zemin(32, *Z)
    # iki zincir iki köşeden gelip ortada kesişir, kesişmede mavi patlama
    _zincir(d, 2, 28, 22, 10)
    _zincir(d, 30, 28, 10, 10)
    d.ellipse([10, 4, 22, 16], fill=MAVI_K)
    d.ellipse([12, 6, 20, 14], fill=MAVI)
    d.ellipse([14, 8, 18, 12], fill=MAVI_A)
    for a in range(0, 360, 45):
        r = math.radians(a)
        d.line([(16 + math.cos(r) * 6, 10 + math.sin(r) * 6), (16 + math.cos(r) * 9, 10 + math.sin(r) * 9)], fill=MAVI)
    return im


def kral_katili():
    im, d = zemin(32, *Z)
    # yukarıdan inen zincirli yumruk, altında kırık taç; çevrede mavi iyileşme kıvılcımı
    d.polygon([(8, 26), (10, 20), (13, 24), (16, 18), (19, 24), (22, 20), (24, 26)], fill=renk("#c8a040"), outline=KARA)
    d.line([(15, 19), (17, 25)], fill=KARA, width=1)                      # tacın çatlağı
    d.rectangle([12, 4, 20, 13], fill=TEN, outline=TEN_K)                 # yumruk
    for x in (13, 15, 17):
        d.line([(x, 5), (x, 8)], fill=TEN_K)
    d.rectangle([11, 13, 21, 16], fill=DEMIR, outline=DEMIR_K)            # pranga
    d.line([(14, 14), (18, 14)], fill=MAVI)
    _zincir(d, 21, 15, 30, 22, halka=2.2)
    _kivilcim(d, ((5, 8), (27, 6), (6, 15), (26, 12), (4, 22)))
    return im


def firar():
    im, d = zemin(32, *Z)
    # öne atılan siluet, arkasında mavi hız izi; önde uçan zincir ve pençe
    for k, y in enumerate((10, 15, 20)):
        d.line([(2, y), (11 - k, y)], fill=MAVI_K, width=2)
        d.line([(3, y), (9 - k, y)], fill=MAVI)
    d.polygon([(10, 26), (13, 16), (12, 10), (16, 7), (19, 10), (18, 17), (21, 26), (17, 22), (15, 22)], fill=GOMLEK, outline=KARA)
    d.ellipse([13, 4, 19, 10], fill=TEN, outline=TEN_K)
    d.line([(13, 5), (18, 4)], fill=SAC)
    _zincir(d, 18, 13, 28, 8, halka=2.0)
    ok_ucu(d, 29, 7, -0.45, 4, MAVI_A)
    return im


def gasp():
    im, d = zemin(32, *Z)
    # açık avuçtan karşıdakine gerilen mor-mavi zincir; avucun üstünde çalınmış mor güç küresi
    _zincir(d, 4, 26, 28, 6, halka=2.6, renkler=(DEMIR, MOR_A, DEMIR_K))
    d.ellipse([18, 2, 30, 14], fill=renk("#3a2a6a"))
    d.ellipse([20, 4, 28, 12], fill=MOR)
    d.ellipse([22, 6, 26, 10], fill=MOR_A)
    d.rectangle([3, 22, 11, 30], fill=TEN, outline=TEN_K)                 # avuç
    d.rectangle([2, 28, 12, 31], fill=DEMIR, outline=DEMIR_K)             # pranga
    _kivilcim(d, ((16, 3), (30, 16), (14, 12), (8, 4)), MOR_A)
    return im


def ikonlar():
    return {"kirik_zincir_0": kirbac(), "kirik_zincir_1": kral_katili(), "kirik_zincir_2": firar(),
            "kirik_zincir_3": gasp()}


def portre():
    im, d = portre_zemin("#20325a", "#060a14", "#6fc8ff")
    # arkada çapraz iki zincir (omuzların arkasından yükselir), uçlarında mavi parıltı
    _zincir(d, 2, 60, 18, 6, halka=3.2)
    _zincir(d, 62, 60, 46, 6, halka=3.2)
    for (x, y) in ((18, 6), (46, 6)):
        d.ellipse([x - 3, y - 3, x + 3, y + 3], fill=MAVI)
        d.point((x, y), fill=MAVI_A)
    # omuzlar: yırtık lacivert kolsuz gömlek, çıplak omuz başları, sol omuzda yün yığını, çapraz deri kayış
    d.polygon([(0, 63), (3, 50), (14, 44), (50, 44), (61, 50), (64, 63)], fill=TEN_K, outline=KARA)
    d.polygon([(12, 63), (14, 46), (50, 46), (52, 63)], fill=GOMLEK, outline=KARA)
    d.polygon([(27, 46), (37, 46), (32, 54)], fill=TEN)                  # yaka yarığı
    d.polygon([(46, 44), (60, 46), (63, 54), (52, 55), (44, 50)], fill=renk("#46506a"), outline=KARA)
    d.line([(16, 47), (48, 63)], fill=renk("#6e4a2e"), width=3)          # kayış
    d.ellipse([29, 53, 33, 57], outline=DEMIR_A)
    # boyun ve kafa (blok)
    d.rectangle([28, 40, 36, 46], fill=TEN_K)
    d.rectangle([20, 14, 44, 42], fill=TEN, outline=TEN_K)
    # dağınık saç: tepe, yanlar, alna düşen perçem
    d.rectangle([19, 10, 45, 18], fill=SAC, outline=KARA)
    for x in (20, 25, 30, 36, 41):
        d.polygon([(x, 10), (x + 3, 10), (x + 1, 6)], fill=SAC)
    d.rectangle([19, 18, 22, 30], fill=SAC)
    d.rectangle([42, 18, 45, 30], fill=SAC)
    d.polygon([(22, 18), (30, 18), (24, 24)], fill=SAC_A)
    d.line([(26, 12), (40, 12)], fill=SAC_A)
    # kızgın kaşlar (iç uçlar aşağı), buz mavisi gözler
    d.line([(24, 23), (29, 25)], fill=SAC, width=2)
    d.line([(35, 25), (40, 23)], fill=SAC, width=2)
    for x in (25, 35):
        d.rectangle([x, 27, x + 4, 29], fill=renk("#f4f8ff"))
        d.rectangle([x + 1, 27, x + 3, 29], fill=MAVI)
        d.point((x + 2, 28), fill=KARA)
    # burun, ağız (ince, yan gülüş), kirli sakal
    d.rectangle([21, 34, 43, 41], fill=renk("#a07a62"))                  # kirli sakal gölgesi
    d.rectangle([24, 39, 40, 41], fill=renk("#8a6450"))
    d.line([(32, 29), (32, 34)], fill=TEN_K)
    d.line([(28, 37), (35, 37)], fill=renk("#5a3428"))
    d.point((36, 36), fill=renk("#5a3428"))
    # önde kaldırılmış sağ yumruk: bilekte pranga, sarkan kırık zincir
    d.rectangle([4, 30, 14, 40], fill=TEN, outline=TEN_K)
    d.rectangle([3, 40, 15, 45], fill=DEMIR, outline=DEMIR_K)
    d.line([(6, 42), (12, 42)], fill=MAVI)
    _zincir(d, 9, 45, 12, 60, halka=2.4)
    return im

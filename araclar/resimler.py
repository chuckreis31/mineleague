"""
Yetenek ikonlarını (32x32) ve şampiyon portrelerini (64x64) piksel sanat olarak çizer.
Minecraft dokuları gibi keskin piksellerdir; oyunda büyütülünce bulanıklaşmaz.

Çalıştırma (proje kökünden):  python araclar/resimler.py
Çıktı: src/main/resources/assets/sampiyonlar/textures/gui/...
"""
import math
import os
from PIL import Image, ImageDraw

import sys as _sys, os as _os
_sys.path.insert(0, _os.path.dirname(_os.path.abspath(__file__)))
import parcalar  # noqa: E402  (içerik seti: icerik/lol)
KOK = str(parcalar.VARLIK / "textures" / "gui")
IKON = os.path.join(KOK, "yetenek")
PORTRE = os.path.join(KOK, "portre")


def renk(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def karis(c1, c2, t):
    return tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(4))


def zemin(boyut, ust, alt, cerceve):
    """Dikey gradyanlı, 1 piksel çerçeveli kare zemin."""
    im = Image.new("RGBA", (boyut, boyut))
    d = ImageDraw.Draw(im)
    for y in range(boyut):
        d.line([(0, y), (boyut - 1, y)], fill=karis(renk(ust), renk(alt), y / (boyut - 1)))
    d.rectangle([0, 0, boyut - 1, boyut - 1], outline=renk(cerceve))
    # iç parlama: üst-sol açık, alt-sağ koyu (Minecraft düğme hissi)
    d.line([(1, 1), (boyut - 2, 1)], fill=renk("#ffffff", 40))
    d.line([(1, 1), (1, boyut - 2)], fill=renk("#ffffff", 40))
    d.line([(1, boyut - 2), (boyut - 2, boyut - 2)], fill=renk("#000000", 70))
    d.line([(boyut - 2, 1), (boyut - 2, boyut - 2)], fill=renk("#000000", 70))
    return im, d


def ok_ucu(d, x, y, aci, uzunluk, c):
    a1, a2 = aci + math.radians(150), aci - math.radians(150)
    d.polygon([(x, y), (x + math.cos(a1) * uzunluk, y + math.sin(a1) * uzunluk),
               (x + math.cos(a2) * uzunluk, y + math.sin(a2) * uzunluk)], fill=c)


def kaydet(im, klasor, ad):
    os.makedirs(klasor, exist_ok=True)
    im.save(os.path.join(klasor, ad + ".png"))


# ---------------------------------------------------------------------------
# Gece Avcısı (mor / gümüş)
# ---------------------------------------------------------------------------
GA = ("#2a1f4a", "#120c22", "#7a64b8")
GUMUS, GUMUS_K, BEYAZ = renk("#dfe6ee"), renk("#8f9bb0"), renk("#ffffff")
MOR, MOR_A = renk("#6b4fb0"), renk("#a98cf0")


def takla():
    im, d = zemin(32, *GA)
    # Dairesel savrulma oku
    for i, w in enumerate([3, 2]):
        c = GUMUS if i == 0 else BEYAZ
        d.arc([6, 6, 26, 26], start=200, end=470 - i * 10, fill=c, width=w)
    ux, uy = 16 + 10 * math.cos(math.radians(470)), 16 + 10 * math.sin(math.radians(470))
    ok_ucu(d, ux + 2, uy, math.radians(560), 6, BEYAZ)
    # hız çizgileri
    for y, l in [(11, 5), (16, 7), (21, 5)]:
        d.line([(2, y), (2 + l, y)], fill=MOR_A)
    # ortada yuvarlanan figür (küçük top)
    d.ellipse([13, 13, 19, 19], fill=MOR, outline=MOR_A)
    return im


# ===========================================================================
# Parti 10: Zehirli İzci, Ölmez Savaşçı, Buz Trolü (main() bunları PARTI10_* ile ekler)
# ===========================================================================
ZI = ("#1e3a14", "#081206", "#90ff50")
ZI_KIRMIZI, ZI_BENEK, ZI_YESIL, ZI_MOR = renk("#c82222"), renk("#fff4e0"), renk("#80e040"), renk("#9050ff")


def mantar_ciz(d, cx, cy, r):
    """Kırmızı benekli şapkalı mantar (cy = şapkanın alt kenarı)."""
    d.rectangle([cx - r * 0.35, cy, cx + r * 0.35, cy + r * 0.9], fill=renk("#ede2c4"), outline=renk("#a89870"))
    d.pieslice([cx - r, cy - r, cx + r, cy + r], start=180, end=360, fill=ZI_KIRMIZI, outline=renk("#701010"))
    for dx, dy, s in [(-0.5, -0.35, 0.18), (0.1, -0.65, 0.2), (0.55, -0.3, 0.15), (-0.1, -0.2, 0.12)]:
        x, y = cx + dx * r, cy + dy * r
        d.ellipse([x - s * r, y - s * r, x + s * r, y + s * r], fill=ZI_BENEK)


def kor_eden_dart():
    im, d = zemin(32, *ZI)
    # koyu mor körlük bulutu, içinden geçen dart
    for x, y, r in [(22, 10, 6), (26, 14, 5), (19, 15, 4)]:
        d.ellipse([x - r, y - r, x + r, y + r], fill=renk("#3a1a5a", 200))
    d.line([(4, 28), (20, 12)], fill=renk("#c8a070"), width=2)
    d.polygon([(4, 28), (3, 24), (8, 27)], fill=renk("#e0e0e0"))
    ok_ucu(d, 22, 10, math.radians(-45), 6, ZI_YESIL)
    d.point((22, 10), fill=renk("#ffffff"))
    return im


def cevik_adimlar():
    im, d = zemin(32, "#20401a", "#081408", "#c0ff80")
    for i, y in enumerate((9, 15, 21)):
        d.line([(3 + i * 2, y), (14 + i * 2, y)], fill=renk("#b0ff70", 120 + i * 40), width=2)
    # küçük çizme
    d.polygon([(16, 8), (22, 8), (22, 20), (28, 22), (28, 26), (16, 26)], fill=renk("#7a5a30"), outline=renk("#3a2a10"))
    d.line([(16, 22), (28, 22)], fill=renk("#c8a060"))
    return im


def zehirli_atis():
    im, d = zemin(32, "#163010", "#060e04", "#a0ff40")
    d.line([(5, 26), (24, 7)], fill=renk("#8a6a3a"), width=2)
    ok_ucu(d, 25, 6, math.radians(-45), 7, ZI_YESIL)
    for x, y in [(22, 14), (18, 19), (25, 18)]:
        d.ellipse([x - 2, y - 1, x + 2, y + 3], fill=renk("#70e030"))
        d.point((x, y), fill=renk("#e0ffc0"))
    return im


def zehirli_tuzak():
    im, d = zemin(32, "#2a1a10", "#0a0604", "#ff6040")
    for x, y, r in [(16, 22, 13), (16, 22, 9)]:
        d.ellipse([x - r, y - r * 0.4, x + r, y + r * 0.4], outline=renk("#80ff40", 90))
    mantar_ciz(d, 16, 19, 10)
    return im


def zehirli_izci_portre():
    im, d = portre_zemin("#1e3a14", "#081206", "#90ff50")
    # yeşil pelerin, kahve kayış, mantar torbası
    d.polygon([(4, 63), (10, 46), (54, 46), (60, 63)], fill=renk("#3a6a28"), outline=renk("#1a3a10"))
    d.line([(16, 46), (40, 63)], fill=renk("#6a4a28"), width=3)
    mantar_ciz(d, 48, 56, 5)
    # yuvarlak tüylü yüz (ten değil kürk: açık kahve), iri koyu gözler
    d.ellipse([16, 18, 48, 48], fill=renk("#d8a868"), outline=renk("#8a6038"))
    d.ellipse([22, 34, 42, 46], fill=renk("#f0d8b0"))
    d.ellipse([21, 26, 29, 35], fill=renk("#1a1208"))
    d.ellipse([35, 26, 43, 35], fill=renk("#1a1208"))
    d.point((23, 28), fill=renk("#ffffff"))
    d.point((37, 28), fill=renk("#ffffff"))
    d.ellipse([30, 36, 34, 39], fill=renk("#5a2a1a"))
    d.arc([27, 37, 37, 43], start=20, end=160, fill=renk("#5a2a1a"))
    # kocaman kırmızı benekli mantar şapka + iki tüy
    d.pieslice([8, 2, 56, 34], start=180, end=360, fill=ZI_KIRMIZI, outline=renk("#701010"))
    d.rectangle([10, 17, 54, 20], fill=renk("#a01818"))
    for x, y, r in [(18, 10, 3), (30, 6, 3), (42, 9, 3), (24, 14, 2), (48, 14, 2)]:
        d.ellipse([x - r, y - r, x + r, y + r], fill=ZI_BENEK)
    d.line([(52, 12), (60, 2)], fill=renk("#80e040"), width=2)
    d.line([(54, 14), (62, 8)], fill=renk("#e0e040"), width=2)
    # sırtta üfleme borusu
    d.line([(4, 30), (12, 54)], fill=renk("#8a6a3a"), width=2)
    return im


OS = ("#3a0c0c", "#120404", "#ff5040")
OS_KIZIL, OS_CELIK, OS_KURK = renk("#e02020"), renk("#c8d0d8"), renk("#8a8478")


def kilic_ciz(d, x0, y0, x1, y1, gen=2):
    d.line([(x0, y0), (x1, y1)], fill=OS_CELIK, width=gen)
    d.line([(x0, y0), (x1, y1)], fill=renk("#ffffff", 120), width=1)


def kan_hirsi():
    im, d = zemin(32, *OS)
    kilic_ciz(d, 6, 27, 22, 9, 3)
    d.line([(4, 22), (11, 29)], fill=renk("#8a6a3a"), width=2)
    # kan damlası
    d.ellipse([18, 14, 28, 26], fill=OS_KIZIL, outline=renk("#600808"))
    d.polygon([(19, 17), (23, 6), (27, 17)], fill=OS_KIZIL)
    d.ellipse([20, 16, 23, 19], fill=renk("#ff9080"))
    return im


def alayci_kukreme():
    im, d = zemin(32, "#401010", "#100404", "#ff8060")
    # bağıran ağız ve yayılan dalgalar
    d.ellipse([3, 9, 15, 23], fill=renk("#3a0a0a"), outline=OS_KIZIL)
    d.rectangle([5, 10, 13, 12], fill=renk("#f0f0f0"))
    for r in (6, 10, 14):
        d.arc([16 - r, 16 - r, 16 + r, 16 + r], start=-50, end=50, fill=renk("#ff6040", 255 - r * 10), width=2)
    return im


def donen_kesik():
    im, d = zemin(32, "#2a0a0a", "#0a0202", "#ffa080")
    for i in range(3):
        a0 = i * 120
        d.arc([4, 4, 28, 28], start=a0, end=a0 + 80, fill=renk("#ff4030", 220), width=3)
    kilic_ciz(d, 8, 24, 24, 8, 3)
    d.ellipse([13, 13, 19, 19], fill=renk("#ffd0c0"))
    return im


def olumsuz_ofke():
    im, d = zemin(32, "#500808", "#140202", "#ffd040")
    # alev aurası içinde dimdik siluet
    for i, (x, h) in enumerate([(6, 14), (11, 20), (16, 24), (21, 20), (26, 14)]):
        d.polygon([(x - 4, 30), (x, 30 - h), (x + 4, 30)], fill=renk("#ff3010" if i % 2 else "#ff8020", 200))
    d.ellipse([13, 7, 19, 13], fill=renk("#2a0808"))
    d.rectangle([12, 13, 20, 26], fill=renk("#2a0808"))
    d.point((15, 10), fill=renk("#ffff60"))
    d.point((17, 10), fill=renk("#ffff60"))
    return im


def olmez_savasci_portre():
    im, d = portre_zemin("#3a0c0c", "#120404", "#ff5040")
    # kurt postu omuzluk, deri zırh
    d.polygon([(0, 63), (4, 44), (60, 44), (63, 63)], fill=renk("#5a3a22"), outline=renk("#2a1a0a"))
    d.polygon([(0, 46), (14, 40), (28, 46), (36, 46), (50, 40), (63, 46), (63, 52), (0, 52)], fill=OS_KURK, outline=renk("#4a4438"))
    # kafa: geniş çene, gür kızıl kahve sakal
    d.rectangle([18, 16, 46, 44], fill=renk("#e0a880"), outline=renk("#8a5a3a"))
    d.polygon([(16, 32), (20, 50), (32, 56), (44, 50), (48, 32), (44, 38), (32, 42), (20, 38)], fill=renk("#7a3a1a"),
              outline=renk("#3a1a0a"))
    # kızıl savaş boyası, öfkeli kızıl gözler
    d.line([(20, 24), (28, 28)], fill=OS_KIZIL, width=2)
    d.line([(44, 24), (36, 28)], fill=OS_KIZIL, width=2)
    d.rectangle([22, 27, 29, 30], fill=renk("#ff3020"))
    d.rectangle([35, 27, 42, 30], fill=renk("#ff3020"))
    d.point((25, 28), fill=renk("#ffff80"))
    d.point((38, 28), fill=renk("#ffff80"))
    d.line([(29, 34), (35, 34)], fill=renk("#8a4a2a"))
    # kurt başı başlık (gri post, kulaklar)
    d.polygon([(12, 22), (14, 6), (22, 2), (42, 2), (50, 6), (52, 22), (46, 18), (18, 18)], fill=OS_KURK, outline=renk("#4a4438"))
    d.polygon([(16, 6), (18, 0), (24, 4)], fill=renk("#a8a294"))
    d.polygon([(48, 6), (46, 0), (40, 4)], fill=renk("#a8a294"))
    d.rectangle([26, 8, 38, 12], fill=renk("#6a6458"))
    d.point((28, 10), fill=renk("#ffd040"))
    d.point((36, 10), fill=renk("#ffd040"))
    # omuzdan yükselen dev kılıç
    kilic_ciz(d, 52, 60, 62, 18, 3)
    d.rectangle([49, 52, 57, 55], fill=renk("#c8a040"))
    return im


BT = ("#14304a", "#040c18", "#a0e0ff")
BT_TEN, BT_TEN_K, BT_BUZ, BT_BUZ_K = renk("#6a9ac8"), renk("#2a4a78"), renk("#c8f0ff"), renk("#4a90c8")


def isirik():
    im, d = zemin(32, *BT)
    # buzdan üst ve alt çene, sivri dişler
    d.pieslice([4, 2, 28, 22], start=180, end=360, fill=renk("#2a5a8a"), outline=BT_BUZ_K)
    d.pieslice([4, 12, 28, 30], start=0, end=180, fill=renk("#2a5a8a"), outline=BT_BUZ_K)
    for x in range(7, 26, 4):
        d.polygon([(x, 12), (x + 2, 17), (x + 4, 12)], fill=BT_BUZ)
        d.polygon([(x, 21), (x + 2, 16), (x + 4, 21)], fill=renk("#ffffff"))
    return im


def donmus_diyar():
    im, d = zemin(32, "#18405a", "#061018", "#e0f6ff")
    d.ellipse([3, 14, 29, 28], fill=renk("#a8dcff", 160), outline=BT_BUZ)
    for i in range(6):
        a = math.radians(i * 60)
        d.line([(16, 12), (16 + math.cos(a) * 9, 12 + math.sin(a) * 9)], fill=renk("#ffffff"), width=1)
    d.ellipse([14, 10, 18, 14], fill=renk("#ffffff"))
    return im


def buz_sutunu():
    im, d = zemin(32, "#102438", "#040a12", "#b8ecff")
    d.ellipse([5, 24, 27, 30], fill=renk("#1a3a5a"))
    d.polygon([(9, 27), (10, 6), (16, 2), (22, 6), (23, 27)], fill=BT_BUZ, outline=BT_BUZ_K)
    d.line([(13, 8), (12, 25)], fill=renk("#ffffff"))
    d.line([(19, 6), (20, 22)], fill=renk("#80c0f0"))
    for x in (6, 26):
        ok_ucu(d, x, 27, math.pi if x < 16 else 0, 4, renk("#e0f6ff"))
    return im


def boyunduruk():
    im, d = zemin(32, "#0a1a30", "#02060c", "#80c0ff")
    # zincir halkaları ve aşağı akan emme oku
    for i in range(4):
        x, y = 5 + i * 5, 6 + i * 5
        d.ellipse([x, y, x + 6, y + 4], outline=BT_BUZ, width=1)
    ok_ucu(d, 26, 27, math.radians(45), 7, renk("#60b0ff"))
    d.line([(20, 21), (26, 27)], fill=renk("#60b0ff"), width=2)
    d.polygon([(22, 4), (24, 9), (29, 9), (25, 12), (27, 17), (22, 14), (17, 17), (19, 12), (15, 9), (20, 9)], fill=renk("#ff6060", 200))
    return im


def buz_trolu_portre():
    im, d = portre_zemin("#14304a", "#040c18", "#a0e0ff")
    # iri omuzlar, kürk yaka, buz sopanın ucu
    d.polygon([(0, 63), (4, 42), (60, 42), (63, 63)], fill=renk("#3a5a7a"), outline=renk("#14243a"))
    d.polygon([(2, 42), (62, 42), (56, 50), (8, 50)], fill=renk("#e8f0f8"))
    d.polygon([(50, 63), (54, 30), (62, 26), (63, 63)], fill=BT_BUZ, outline=BT_BUZ_K)
    # geniş mavi yüz, iri çene, dışarı taşan dişler
    d.rectangle([14, 14, 50, 44], fill=BT_TEN, outline=BT_TEN_K)
    d.rectangle([12, 32, 52, 46], fill=renk("#5a88b8"), outline=BT_TEN_K)
    d.polygon([(18, 38), (20, 26), (24, 38)], fill=renk("#f4f0e0"))
    d.polygon([(40, 38), (44, 26), (46, 38)], fill=renk("#f4f0e0"))
    d.line([(22, 40), (42, 40)], fill=renk("#1a2a48"), width=2)
    # küçük parlak gözler, kalın kaş, iri burun
    d.rectangle([18, 18, 29, 21], fill=renk("#e8f0f8"))
    d.rectangle([35, 18, 46, 21], fill=renk("#e8f0f8"))
    d.rectangle([21, 22, 26, 25], fill=renk("#ffd040"))
    d.rectangle([38, 22, 43, 25], fill=renk("#ffd040"))
    d.polygon([(28, 22), (32, 32), (36, 22)], fill=renk("#4a78a8"))
    # kırık buz taç, beyaz tüy perçemi
    for x, h in [(14, 10), (22, 14), (32, 16), (42, 14), (50, 10)]:
        d.polygon([(x - 4, 16), (x, 16 - h), (x + 4, 16)], fill=BT_BUZ, outline=BT_BUZ_K)
    d.rectangle([12, 14, 52, 17], fill=renk("#e8f0f8"))
    return im


PARTI10_IKONLAR = {
    "zehirli_izci_0": kor_eden_dart, "zehirli_izci_1": cevik_adimlar, "zehirli_izci_2": zehirli_atis,
    "zehirli_izci_3": zehirli_tuzak,
    "olmez_savasci_0": kan_hirsi, "olmez_savasci_1": alayci_kukreme, "olmez_savasci_2": donen_kesik,
    "olmez_savasci_3": olumsuz_ofke,
    "buz_trolu_0": isirik, "buz_trolu_1": donmus_diyar, "buz_trolu_2": buz_sutunu, "buz_trolu_3": boyunduruk,
}
PARTI10_PORTRELER = [("zehirli_izci", zehirli_izci_portre), ("olmez_savasci", olmez_savasci_portre),
                     ("buz_trolu", buz_trolu_portre)]


# ---------------------------------------------------------------------------
# Parti 13 (39-41): Bulut Maymunu, Hilal Mızrak, Fırtına Ayısı
# ---------------------------------------------------------------------------
# Bulut Maymunu (taş kahvesi, altın asa, bulut beyazı, kızıl alın bandı)
BM = ("#3a2a10", "#100a04", "#ffd060")
BM_ALTIN, BM_ALTIN_K, BM_KURK, BM_KURK_K, BM_BULUT, BM_KIZIL = (renk("#ffc840"), renk("#8a5a10"), renk("#8a6038"),
                                                               renk("#4a3018"), renk("#f4f0e8"), renk("#d03020"))


def bm_asa(d, x0, y0, x1, y1, kalin=2):
    d.line([(x0, y0), (x1, y1)], fill=renk("#a06a28"), width=kalin)
    for x, y in ((x0, y0), (x1, y1)):
        d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=BM_ALTIN, outline=BM_ALTIN_K)


def bm_bulut(d, x, y, r=4, c=None):
    c = c or BM_BULUT
    for dx, dy, k in ((-r, 1, r), (0, -1, r + 1), (r, 1, r), (r * 2 - 1, 2, r - 1)):
        d.ellipse([x + dx - k, y + dy - k, x + dx + k, y + dy + k], fill=c)


def ezici_darbe():
    im, d = zemin(32, *BM)
    # yukarıdan inen asa, yerde taş çatlağı
    for i, c in enumerate(["#fff0b0", "#ffc840", "#a06a28"]):
        d.arc([4 + i, 2 + i, 28 - i, 26 - i], start=200, end=290, fill=renk(c, 150))
    bm_asa(d, 6, 4, 22, 24)
    d.polygon([(14, 30), (18, 24), (22, 28), (26, 23), (30, 29)], fill=renk("#6a5a48"), outline=renk("#3a2a1a"))
    for a in (200, 250, 300, 340):
        r = math.radians(a)
        d.line([(22, 24), (22 + math.cos(r) * 7, 24 + math.sin(r) * 7)], fill=BM_ALTIN)
    return im


def savasci_hilekar():
    im, d = zemin(32, "#2a2a30", "#0a0a10", "#ffd060")
    # arkada soluk kopya, önde koşan maymun silüeti
    d.ellipse([3, 6, 11, 14], fill=renk("#ffc840", 90))
    d.polygon([(4, 14), (10, 14), (11, 26), (3, 26)], fill=renk("#ffc840", 90))
    d.ellipse([16, 5, 25, 14], fill=BM_KURK, outline=BM_KURK_K)
    d.rectangle([17, 8, 24, 9], fill=BM_ALTIN)
    d.polygon([(16, 14), (25, 14), (27, 26), (14, 26)], fill=BM_KURK, outline=BM_KURK_K)
    bm_asa(d, 12, 28, 30, 10, 1)
    for y in (18, 22):
        d.line([(4, y), (13, y)], fill=renk("#ffffff", 120))
    return im


def bulut_darbesi():
    im, d = zemin(32, "#1a3050", "#060a18", "#ffd060")
    # bulut izi ve hedefe vuran asa
    for i in range(4):
        d.line([(2, 26 - i), (22, 10 - i)], fill=renk("#ffffff", 70 + i * 30))
    bm_bulut(d, 7, 25, 3)
    bm_asa(d, 14, 22, 26, 6, 2)
    d.ellipse([22, 3, 30, 11], outline=BM_ALTIN)
    d.point((26, 7), fill=renk("#ffffff"))
    return im


def kasirga_ikon():
    im, d = zemin(32, *BM)
    # dönen asa kasırgası
    for i, a0 in enumerate((0, 120, 240)):
        d.arc([4 + i * 2, 6 + i * 2, 28 - i * 2, 26 - i * 2], start=a0, end=a0 + 90, fill=renk("#fff0b0", 220 - i * 50), width=2)
    for k in range(3):
        a = math.radians(k * 60 + 20)
        bm_asa(d, 16 - math.cos(a) * 10, 16 - math.sin(a) * 6, 16 + math.cos(a) * 10, 16 + math.sin(a) * 6, 1)
    bm_bulut(d, 9, 27, 2)
    return im


def bulut_maymunu_portre():
    im, d = portre_zemin("#3a2a10", "#100a04", "#ffd060")
    # kızıl-altın zırh, omuzda asa
    d.polygon([(2, 63), (8, 48), (56, 48), (62, 63)], fill=renk("#a02818"), outline=renk("#4a0a04"))
    d.polygon([(8, 48), (20, 44), (24, 56)], fill=BM_ALTIN, outline=BM_ALTIN_K)
    d.polygon([(56, 48), (44, 44), (40, 56)], fill=BM_ALTIN, outline=BM_ALTIN_K)
    # kürklü baş, kulaklar
    d.ellipse([10, 22, 20, 34], fill=BM_KURK, outline=BM_KURK_K)
    d.ellipse([44, 22, 54, 34], fill=BM_KURK, outline=BM_KURK_K)
    d.ellipse([16, 10, 48, 46], fill=BM_KURK, outline=BM_KURK_K)
    # açık renk yüz (kalp biçimi) ve ağız
    d.ellipse([21, 22, 43, 44], fill=renk("#e8c49a"))
    d.ellipse([24, 33, 40, 45], fill=renk("#f0d4b0"))
    d.line([(28, 40), (36, 40)], fill=renk("#6a3a20"))
    d.point((30, 36), fill=renk("#4a2a10"))
    d.point((34, 36), fill=renk("#4a2a10"))
    # kehribar gözler
    d.rectangle([24, 27, 29, 30], fill=renk("#ffffff"))
    d.rectangle([35, 27, 40, 30], fill=renk("#ffffff"))
    d.rectangle([26, 27, 28, 30], fill=renk("#e0a020"))
    d.rectangle([37, 27, 39, 30], fill=renk("#e0a020"))
    # altın taç bandı, ortada kızıl taş
    d.polygon([(17, 20), (32, 16), (47, 20), (46, 24), (32, 21), (18, 24)], fill=BM_ALTIN, outline=BM_ALTIN_K)
    d.ellipse([29, 16, 35, 22], fill=BM_KIZIL, outline=BM_ALTIN_K)
    # omuzda asa
    d.line([(4, 60), (60, 4)], fill=renk("#a06a28"), width=3)
    d.ellipse([56, 1, 63, 8], fill=BM_ALTIN, outline=BM_ALTIN_K)
    bm_bulut(d, 8, 58, 4)
    return im


# Hilal Mızrak (kızıl pelerin, gümüş zırh, altın hilal)
HM = ("#3a0e0e", "#120404", "#ffc040")
HM_KIZIL, HM_KIZIL_K, HM_GUMUS, HM_ALTIN = renk("#c02818"), renk("#5a0a04"), renk("#d8e0ea"), renk("#ffc840")


def hilal_mizrak_ciz(d, x0, y0, x1, y1):
    d.line([(x0, y0), (x1, y1)], fill=renk("#6a3a1a"), width=2)
    a = math.atan2(y1 - y0, x1 - x0)
    ok_ucu(d, x1 + math.cos(a) * 5, y1 + math.sin(a) * 5, a, 7, HM_GUMUS)
    # hilal ağız
    cx, cy = x1 - math.cos(a) * 2, y1 - math.sin(a) * 2
    d.arc([cx - 5, cy - 5, cx + 5, cy + 5], start=math.degrees(a) + 60, end=math.degrees(a) + 200, fill=HM_ALTIN, width=2)
    d.point((x1 - math.cos(a) * 6, y1 - math.sin(a) * 6), fill=HM_KIZIL)


def uc_pence():
    im, d = zemin(32, *HM)
    # üç pençe kesiği
    for i in range(3):
        x = 8 + i * 7
        d.line([(x, 4), (x + 6, 28)], fill=renk("#fff0d0"), width=2)
        d.line([(x + 1, 4), (x + 7, 28)], fill=renk("#ff5030", 160))
    d.ellipse([22, 20, 30, 28], outline=HM_ALTIN)
    d.text((24, 20), "3", fill=HM_ALTIN)
    return im


def ruzgar_simsek():
    im, d = zemin(32, "#2a1010", "#0a0404", "#80c0ff")
    # yelpaze kesikler ve ileri saplanan mızrak
    for k in range(4):
        a = math.radians(-60 + k * 30)
        d.arc([2, 6, 22, 26], start=math.degrees(a) - 15, end=math.degrees(a) + 15, fill=renk("#ffe0a0" if k % 2 else "#ff6040"), width=2)
    hilal_mizrak_ciz(d, 6, 16, 24, 16)
    for y in (13, 19):
        d.line([(14, y), (30, y)], fill=renk("#a0d8ff", 140))
    return im


def curetkar_hucum():
    im, d = zemin(32, *HM)
    # şimşekli hücum izi, ileri mızrak
    d.line([(2, 28), (8, 22), (6, 20), (14, 14)], fill=renk("#ffd060"), width=2)
    for i in range(3):
        d.line([(3 + i * 2, 30 - i), (18, 12 - i)], fill=renk("#ff7040", 90))
    hilal_mizrak_ciz(d, 10, 22, 24, 8)
    d.ellipse([22, 18, 30, 26], outline=renk("#ff5030"))
    return im


def hilal_muhafiz():
    im, d = zemin(32, "#2a1a08", "#0a0604", "#ffc040")
    # çevreyi saran altın hilal halkası, ortada dik mızrak
    d.ellipse([3, 10, 29, 28], outline=HM_ALTIN, width=2)
    d.arc([5, 12, 27, 26], start=200, end=340, fill=renk("#fff4d0"), width=1)
    for k in range(6):
        a = math.radians(k * 60)
        d.point((16 + math.cos(a) * 13, 19 + math.sin(a) * 9), fill=HM_KIZIL)
    hilal_mizrak_ciz(d, 16, 28, 16, 8)
    return im


def hilal_mizrak_portre():
    im, d = portre_zemin("#3a0e0e", "#120404", "#ffc040")
    # kızıl pelerin, gümüş göğüslük
    d.polygon([(2, 63), (6, 46), (58, 46), (62, 63)], fill=HM_KIZIL, outline=HM_KIZIL_K)
    d.polygon([(18, 46), (46, 46), (42, 63), (22, 63)], fill=HM_GUMUS, outline=renk("#7a8696"))
    d.ellipse([28, 50, 36, 58], fill=HM_ALTIN)
    # yüz (yaşlı, kır sakallı)
    d.rectangle([20, 18, 44, 42], fill=renk("#d8a888"), outline=renk("#7a4a30"))
    d.polygon([(20, 34), (44, 34), (40, 48), (32, 52), (24, 48)], fill=renk("#c8c8c8"), outline=renk("#8a8a8a"))
    d.line([(28, 38), (36, 38)], fill=renk("#6a4a3a"))
    d.rectangle([24, 27, 29, 30], fill=renk("#ffffff"))
    d.rectangle([35, 27, 40, 30], fill=renk("#ffffff"))
    d.rectangle([26, 27, 28, 30], fill=renk("#3a2a1a"))
    d.rectangle([37, 27, 39, 30], fill=renk("#3a2a1a"))
    d.line([(23, 25), (29, 24)], fill=renk("#a0a0a0"), width=2)
    d.line([(35, 24), (41, 25)], fill=renk("#a0a0a0"), width=2)
    # kızıl-altın miğfer, tepede kızıl püskül
    d.polygon([(16, 22), (18, 10), (32, 5), (46, 10), (48, 22), (44, 22), (42, 14), (22, 14), (20, 22)],
              fill=renk("#a02010"), outline=HM_ALTIN)
    d.line([(18, 15), (46, 15)], fill=HM_ALTIN, width=2)
    d.polygon([(30, 6), (34, 0), (38, 2), (35, 7)], fill=HM_KIZIL)
    # omuzda hilal mızrak
    hilal_mizrak_ciz(d, 54, 63, 56, 8)
    return im


# Fırtına Ayısı (kar beyazı kürk, fırtına mavisi, gece laciverti)
FA = ("#0e1a3a", "#04060e", "#80c0ff")
FA_KURK, FA_KURK_K, FA_MAVI, FA_BEYAZ = renk("#e8eef4"), renk("#8a9ab0"), renk("#60b0ff"), renk("#ffffff")


def fa_simsek(d, x, y, boy, c=None):
    c = c or renk("#e0f0ff")
    d.line([(x, y), (x - 3, y + boy * 0.4), (x + 2, y + boy * 0.45), (x - 2, y + boy)], fill=c, width=2)


def fa_pence_izi(d, x, y, c):
    d.ellipse([x - 4, y, x + 4, y + 7], fill=c)
    for i, dx in enumerate((-4, -1, 2, 5)):
        d.ellipse([x + dx - 2, y - 5 + abs(i - 1.5), x + dx + 1, y - 2 + abs(i - 1.5)], fill=c)


def gok_gurultusu_darbesi():
    im, d = zemin(32, *FA)
    fa_pence_izi(d, 13, 16, FA_KURK)
    fa_simsek(d, 24, 3, 24)
    for i in range(3):
        d.line([(2, 24 + i * 2), (9, 24 + i * 2)], fill=renk("#80c0ff", 120))
    return im


def cilgin_pence():
    im, d = zemin(32, "#1a1030", "#06040e", "#a080ff")
    # dişli ağız ve mavi pençe kesikleri
    for i in range(3):
        d.line([(6 + i * 6, 4), (12 + i * 6, 26)], fill=renk("#c0e4ff"), width=2)
    for x in range(6, 27, 4):
        d.polygon([(x, 22), (x + 2, 27), (x + 4, 22)], fill=FA_BEYAZ)
    d.arc([4, 18, 28, 32], start=180, end=360, fill=renk("#8a70ff"), width=2)
    return im


def gok_yaran():
    im, d = zemin(32, "#101a30", "#04060c", "#80c0ff")
    d.ellipse([4, 22, 28, 30], outline=FA_MAVI, width=2)
    d.ellipse([8, 24, 24, 28], fill=renk("#2a4a80", 160))
    fa_simsek(d, 17, 1, 25, renk("#ffffff"))
    fa_simsek(d, 18, 2, 24, renk("#80c0ff", 160))
    return im


def firtina_getiren():
    im, d = zemin(32, *FA)
    # sıçrayan ayı silüeti ve altında kule
    d.rectangle([22, 20, 28, 30], fill=renk("#6a6a7a"), outline=renk("#2a2a3a"))
    d.polygon([(21, 20), (25, 15), (29, 20)], fill=renk("#4a4a5a"))
    d.line([(20, 16), (30, 26)], fill=renk("#ff4040"), width=1)
    d.ellipse([4, 4, 18, 14], fill=FA_KURK, outline=FA_KURK_K)
    d.ellipse([12, 2, 20, 10], fill=FA_KURK, outline=FA_KURK_K)
    d.point((17, 5), fill=FA_MAVI)
    fa_simsek(d, 8, 14, 14)
    fa_simsek(d, 14, 13, 12, renk("#80c0ff"))
    return im


def firtina_ayisi_portre():
    im, d = portre_zemin("#0e1a3a", "#04060e", "#80c0ff")
    # sırtta yıldırım, omuzlarda kürk
    fa_simsek(d, 8, 2, 30, renk("#80c0ff"))
    fa_simsek(d, 56, 4, 28, renk("#80c0ff"))
    d.polygon([(0, 63), (4, 44), (60, 44), (64, 63)], fill=FA_KURK, outline=FA_KURK_K)
    for x in range(6, 60, 8):
        d.line([(x, 50), (x + 3, 58)], fill=FA_KURK_K)
    # ayı başı: yuvarlak kulaklar, iri kafa, uzun burun
    d.ellipse([12, 8, 24, 20], fill=FA_KURK, outline=FA_KURK_K)
    d.ellipse([40, 8, 52, 20], fill=FA_KURK, outline=FA_KURK_K)
    d.ellipse([15, 11, 21, 17], fill=renk("#8aa0c0"))
    d.ellipse([43, 11, 49, 17], fill=renk("#8aa0c0"))
    d.ellipse([14, 12, 50, 48], fill=FA_KURK, outline=FA_KURK_K)
    d.ellipse([24, 30, 40, 46], fill=renk("#d0d8e0"), outline=FA_KURK_K)
    d.polygon([(29, 32), (35, 32), (32, 36)], fill=renk("#1a1a2a"))
    d.line([(28, 41), (32, 43), (36, 41)], fill=renk("#3a3a4a"))
    # parlayan mavi gözler, alnında yara izi gibi şimşek
    d.rectangle([22, 24, 27, 27], fill=FA_MAVI)
    d.rectangle([37, 24, 42, 27], fill=FA_MAVI)
    d.point((24, 25), fill=FA_BEYAZ)
    d.point((39, 25), fill=FA_BEYAZ)
    d.line([(32, 14), (30, 19), (33, 20), (31, 25)], fill=renk("#60b0ff"), width=1)
    return im


def gumus_oklar():
    im, d = zemin(32, *GA)
    # çapraz gümüş ok
    d.line([(6, 25), (23, 8)], fill=GUMUS, width=3)
    d.line([(6, 25), (23, 8)], fill=BEYAZ, width=1)
    ok_ucu(d, 25, 6, math.radians(-45), 7, BEYAZ)
    d.line([(4, 24), (7, 27)], fill=MOR_A, width=2)  # tüy
    # 3 yük halkası
    for i, (x, y) in enumerate([(19, 21), (24, 25), (14, 26)]):
        d.ellipse([x - 3, y - 3, x + 3, y + 3], outline=GUMUS if i < 2 else BEYAZ, width=1)
        d.point((x, y), fill=BEYAZ)
    return im


def kinama():
    im, d = zemin(32, *GA)
    # sağda tuğla duvar
    for y in range(3, 29, 4):
        o = 0 if (y // 4) % 2 == 0 else 2
        d.rectangle([24, y, 29, y + 3], fill=renk("#6d5a4c"), outline=renk("#3a2f27"))
        d.line([(24 + o + 2, y), (24 + o + 2, y + 3)], fill=renk("#3a2f27"))
    # kalın ok duvara saplanıyor
    d.line([(3, 16), (21, 16)], fill=GUMUS, width=4)
    d.line([(3, 16), (21, 16)], fill=BEYAZ, width=1)
    d.polygon([(24, 16), (18, 10), (18, 22)], fill=BEYAZ)
    d.line([(3, 12), (6, 16), (3, 20)], fill=MOR_A, width=2)
    # darbe kıvılcımları
    for a in (-60, -25, 25, 60):
        r = math.radians(180 + a)
        d.line([(23, 16), (23 + math.cos(r) * 5, 16 + math.sin(r) * 5)], fill=renk("#ffe27a"))
    return im


def son_saat():
    im, d = zemin(32, "#3a1030", "#12060f", "#c0587a")
    # kanatlar
    kanat = renk("#1a0d1f")
    kenar = renk("#e05a7a")
    for s in (-1, 1):
        pts = [(16, 14), (16 + s * 14, 5), (16 + s * 12, 12), (16 + s * 15, 16), (16 + s * 11, 19), (16 + s * 13, 24), (16, 20)]
        d.polygon(pts, fill=kanat, outline=kenar)
    # gümüş arbalet
    d.arc([7, 9, 25, 23], start=200, end=340, fill=GUMUS, width=2)
    d.line([(16, 10), (16, 28)], fill=renk("#7a5230"), width=3)
    d.line([(16, 6), (16, 16)], fill=BEYAZ, width=1)
    ok_ucu(d, 16, 4, math.radians(-90), 4, BEYAZ)
    # altın parıltı
    for x, y in [(6, 26), (26, 27), (9, 4), (24, 3)]:
        d.point((x, y), fill=renk("#ffd86a"))
    return im


# ---------------------------------------------------------------------------
# Güneş Muhafızı (altın / turuncu)
# ---------------------------------------------------------------------------
GM = ("#6b3f12", "#2a1406", "#e8b84a")
ALTIN, ALTIN_A, ALTIN_K = renk("#ffcf4a"), renk("#fff0a8"), renk("#b07a1a")
TURUNCU = renk("#ff8a2a")


def gunes(d, cx, cy, r, isin=4, c=ALTIN_A):
    for i in range(8):
        a = math.radians(i * 45 + 22.5)
        d.line([(cx + math.cos(a) * (r + 1), cy + math.sin(a) * (r + 1)),
                (cx + math.cos(a) * (r + isin), cy + math.sin(a) * (r + isin))], fill=c)
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=ALTIN, outline=c)


def safak_kalkani():
    im, d = zemin(32, *GM)
    d.ellipse([4, 4, 28, 28], fill=ALTIN_K, outline=renk("#5a3a0a"))
    d.ellipse([6, 6, 26, 26], fill=renk("#d9962a"))
    d.ellipse([7, 7, 25, 25], outline=ALTIN_A)
    gunes(d, 16, 16, 4, 4, renk("#fff6d0"))
    d.arc([7, 7, 25, 25], start=200, end=260, fill=renk("#ffffff"), width=1)  # parlama
    return im


def tutulma():
    im, d = zemin(32, "#2c1a2e", "#0c0610", "#e8b84a")
    # taç ışınları
    for i in range(16):
        a = math.radians(i * 22.5)
        uz = 13 if i % 2 == 0 else 11
        d.line([(16 + math.cos(a) * 9, 16 + math.sin(a) * 9), (16 + math.cos(a) * uz, 16 + math.sin(a) * uz)],
               fill=ALTIN if i % 2 == 0 else TURUNCU)
    d.ellipse([6, 6, 26, 26], outline=ALTIN_A, width=2)
    d.ellipse([8, 8, 24, 24], fill=renk("#140a14"))
    d.arc([8, 8, 24, 24], start=120, end=240, fill=TURUNCU, width=1)
    return im


def zirve_kilici():
    im, d = zemin(32, *GM)
    # iz
    for i in range(5):
        d.line([(3 + i, 28 - i * 0), (12 + i * 2, 19 - i * 2)], fill=renk("#ffcf4a", 60 + i * 25))
    # bıçak
    d.polygon([(27, 4), (24, 4), (9, 21), (12, 24), (28, 8)], fill=ALTIN, outline=ALTIN_K)
    d.line([(26, 5), (11, 22)], fill=ALTIN_A)
    # kabza
    d.line([(7, 19), (14, 26)], fill=renk("#8a4a12"), width=3)
    d.line([(5, 27), (9, 23)], fill=renk("#5a2f0a"), width=3)
    gunes(d, 26, 6, 1, 2)
    return im


def gunes_patlamasi():
    im, d = zemin(32, "#3a2a10", "#120a04", "#ffd86a")
    # yerdeki halka
    d.ellipse([3, 21, 29, 29], outline=ALTIN, width=1)
    d.ellipse([10, 23, 22, 27], outline=TURUNCU)
    # ışın sütunu
    for x, c in [(11, renk("#ffcf4a", 120)), (12, renk("#ffe27a", 200)), (13, ALTIN_A), (14, BEYAZ), (15, BEYAZ),
                 (16, BEYAZ), (17, BEYAZ), (18, ALTIN_A), (19, renk("#ffe27a", 200)), (20, renk("#ffcf4a", 120))]:
        d.line([(x, 2), (x, 25)], fill=c)
    gunes(d, 16, 6, 4, 3)
    for x, y in [(6, 18), (26, 17), (8, 12), (24, 11)]:
        d.point((x, y), fill=ALTIN_A)
    return im


# ---------------------------------------------------------------------------
# Kara Büyücü (koyu mor / sarı gözler)
# ---------------------------------------------------------------------------
KB = ("#2a0f40", "#0a0414", "#9a5cff")
KB_MOR, KB_ACIK, KB_KOYU, KB_SARI = renk("#8a3cff"), renk("#d2a8ff"), renk("#2a0a4a"), renk("#ffe040")


def kotucul_darbe():
    im, d = zemin(32, *KB)
    # kuyruk izi
    for i in range(7):
        x = 4 + i * 2
        d.ellipse([x - 1, 22 - i - 1, x + 1, 22 - i + 1], fill=renk("#8a3cff", 60 + i * 25))
    # büyü topu
    d.ellipse([15, 6, 27, 18], fill=KB_KOYU, outline=KB_MOR)
    d.ellipse([17, 8, 25, 16], fill=KB_MOR)
    d.ellipse([19, 10, 23, 14], fill=KB_ACIK)
    d.point((20, 11), fill=BEYAZ)
    # ikinci hedefi delen çizgi
    d.line([(26, 12), (30, 9)], fill=KB_ACIK)
    for x, y in [(8, 9), (28, 24), (12, 27)]:
        d.point((x, y), fill=KB_SARI)
    return im


def karanlik_madde():
    im, d = zemin(32, *KB)
    # yerdeki hedef halkası
    d.ellipse([4, 22, 28, 30], outline=KB_MOR)
    d.ellipse([10, 24, 22, 28], outline=renk("#5a2a9a"))
    # düşen karanlık küre ve iz
    for i in range(6):
        d.line([(16 - 3 + i, 1), (16 - 3 + i, 12)], fill=renk("#8a3cff", 40 + i * 10))
    d.ellipse([9, 8, 23, 22], fill=renk("#140624"), outline=KB_MOR)
    d.ellipse([11, 10, 21, 20], outline=renk("#5a2a9a"))
    d.arc([10, 9, 22, 21], start=200, end=290, fill=KB_ACIK)
    return im


def olay_ufku():
    im, d = zemin(32, *KB)
    # kafes: elips taban/tepe + dikey çubuklar
    d.ellipse([3, 20, 29, 28], outline=KB_MOR, width=2)
    d.ellipse([3, 5, 29, 13], outline=KB_ACIK)
    for x in (4, 9, 16, 23, 28):
        d.line([(x, 9), (x, 24)], fill=KB_MOR if x not in (4, 28) else KB_ACIK)
    # içeride sersemlemiş yıldızlar
    for x, y in [(12, 15), (19, 13), (16, 18)]:
        d.point((x, y), fill=KB_SARI)
        d.point((x - 1, y), fill=renk("#ffe040", 120))
        d.point((x + 1, y), fill=renk("#ffe040", 120))
    return im


def ilkel_patlama():
    im, d = zemin(32, "#3a0a4a", "#0a0414", "#ff6ad5")
    # yıldız patlaması
    for i in range(12):
        a = math.radians(i * 30 + 15)
        uz = 14 if i % 2 == 0 else 10
        d.line([(16 + math.cos(a) * 4, 16 + math.sin(a) * 4), (16 + math.cos(a) * uz, 16 + math.sin(a) * uz)],
               fill=renk("#ff6ad5") if i % 2 == 0 else KB_MOR, width=2 if i % 2 == 0 else 1)
    d.ellipse([9, 9, 23, 23], fill=KB_MOR, outline=renk("#ff6ad5"))
    d.ellipse([12, 12, 20, 20], fill=KB_ACIK)
    d.ellipse([14, 14, 18, 18], fill=BEYAZ)
    return im


# ---------------------------------------------------------------------------
# Portreler (64x64, Minecraft kafası tarzında blok yüzler)
# ---------------------------------------------------------------------------
TEN = renk("#e0ac86")
TEN_K = renk("#c48e6a")


def portre_zemin(ust, alt, cerceve):
    return zemin(64, ust, alt, cerceve)


def gece_avcisi_portre():
    im, d = portre_zemin("#3a2c66", "#0e0a1c", "#9a84e0")
    # ay
    d.ellipse([42, 6, 56, 20], fill=renk("#e8e6ff"))
    d.ellipse([46, 4, 60, 18], fill=renk("#2f2456"))
    # pelerin / omuzlar
    d.polygon([(6, 63), (12, 44), (52, 44), (58, 63)], fill=renk("#3b2a6a"), outline=renk("#6b4fb0"))
    d.polygon([(22, 44), (32, 58), (42, 44)], fill=renk("#c9cfdb"))  # gümüş yaka
    d.line([(32, 46), (32, 58)], fill=renk("#8f9bb0"))
    # arbalet omuzda
    d.line([(44, 40), (58, 58)], fill=renk("#7a5230"), width=3)
    d.arc([46, 36, 62, 52], start=180, end=300, fill=GUMUS, width=2)
    # kafa (blok)
    d.rectangle([18, 14, 46, 42], fill=TEN, outline=TEN_K)
    # kapüşon
    d.polygon([(14, 42), (14, 16), (20, 8), (44, 8), (50, 16), (50, 42), (46, 42), (46, 18), (18, 18), (18, 42)],
              fill=renk("#2a1c50"), outline=renk("#6b4fb0"))
    d.rectangle([18, 14, 46, 19], fill=renk("#1b1236"))  # saç çizgisi gölgesi
    # vizör (göz bandı)
    d.rectangle([18, 24, 46, 29], fill=renk("#5a1030"))
    d.line([(18, 24), (46, 24)], fill=renk("#e05a7a"))
    d.rectangle([23, 26, 27, 27], fill=renk("#ff8ab0"))
    d.rectangle([37, 26, 41, 27], fill=renk("#ff8ab0"))
    # ağız / çene
    d.line([(28, 36), (36, 36)], fill=renk("#8a5a44"))
    d.rectangle([18, 39, 46, 42], fill=TEN_K)
    return im


def gunes_muhafizi_portre():
    im, d = portre_zemin("#ffb347", "#7a2e08", "#ffe08a")
    # arka güneş
    for i in range(16):
        a = math.radians(i * 22.5)
        d.line([(32 + math.cos(a) * 20, 26 + math.sin(a) * 20), (32 + math.cos(a) * 31, 26 + math.sin(a) * 31)],
               fill=renk("#fff0b0", 140), width=2)
    # zırh omuzlar
    d.polygon([(4, 63), (8, 46), (56, 46), (60, 63)], fill=renk("#c8902a"), outline=renk("#6a420c"))
    d.ellipse([2, 42, 22, 58], fill=ALTIN, outline=renk("#6a420c"))
    d.ellipse([42, 42, 62, 58], fill=ALTIN, outline=renk("#6a420c"))
    d.polygon([(26, 46), (32, 56), (38, 46)], fill=renk("#fff0a8"))
    # saç (kızıl, omuzlara dökülen)
    d.rectangle([14, 18, 50, 50], fill=renk("#a8401c"))
    d.rectangle([14, 44, 20, 54], fill=renk("#8a3014"))
    d.rectangle([44, 44, 50, 54], fill=renk("#8a3014"))
    # kafa
    d.rectangle([19, 18, 45, 44], fill=TEN, outline=TEN_K)
    # gözler (yeşil) ve kaşlar
    d.rectangle([23, 28, 28, 30], fill=renk("#ffffff"))
    d.rectangle([36, 28, 41, 30], fill=renk("#ffffff"))
    d.rectangle([25, 28, 27, 30], fill=renk("#2f8a4a"))
    d.rectangle([38, 28, 40, 30], fill=renk("#2f8a4a"))
    d.line([(23, 26), (28, 26)], fill=renk("#7a2e10"))
    d.line([(36, 26), (41, 26)], fill=renk("#7a2e10"))
    d.line([(29, 38), (35, 38)], fill=renk("#a8604a"))
    # altın miğfer / taç
    d.rectangle([16, 12, 48, 21], fill=ALTIN, outline=renk("#6a420c"))
    d.polygon([(16, 12), (32, 2), (48, 12)], fill=renk("#e8a828"), outline=renk("#6a420c"))
    gunes(d, 32, 10, 4, 3, renk("#fff6d0"))
    d.line([(17, 13), (47, 13)], fill=renk("#fff0a8"))
    return im


def kara_buyucu_portre():
    im, d = portre_zemin("#3a1a5a", "#08040f", "#b07aff")
    # yıldızlar
    for x, y in [(6, 8), (12, 20), (54, 26), (58, 10), (8, 34)]:
        d.point((x, y), fill=renk("#d2a8ff"))
    # cüppe (geniş, yaka dikenli)
    d.polygon([(4, 63), (14, 44), (50, 44), (60, 63)], fill=renk("#3a1866"), outline=renk("#8a5ad0"))
    for x in (16, 24, 40, 48):
        d.polygon([(x - 3, 46), (x, 38), (x + 3, 46)], fill=renk("#4a2a7a"), outline=renk("#8a5ad0"))
    # asa (sağda, mor kristal)
    d.line([(54, 63), (54, 22)], fill=renk("#5a3a1a"), width=3)
    d.polygon([(54, 12), (59, 20), (54, 26), (49, 20)], fill=KB_MOR, outline=KB_ACIK)
    d.point((53, 18), fill=BEYAZ)
    # gölgede kalan yüz (blok)
    d.rectangle([20, 26, 44, 46], fill=renk("#120820"), outline=renk("#2a1640"))
    # parlayan sarı gözler
    d.rectangle([24, 33, 28, 35], fill=KB_SARI)
    d.rectangle([36, 33, 40, 35], fill=KB_SARI)
    d.point((25, 32), fill=renk("#fff6b0"))
    d.point((37, 32), fill=renk("#fff6b0"))
    # büyük sivri şapka (metal bantlı, uçta kıvrım)
    d.polygon([(10, 28), (54, 28), (46, 22), (18, 22)], fill=renk("#3a1a66"), outline=renk("#8a5ad0"))  # kenar
    d.polygon([(18, 22), (46, 22), (36, 6), (30, 3)], fill=renk("#4a2280"), outline=renk("#8a5ad0"))
    d.polygon([(30, 3), (36, 6), (42, 2), (38, 0)], fill=renk("#4a2280"), outline=renk("#8a5ad0"))  # kıvrık uç
    d.rectangle([18, 19, 46, 23], fill=renk("#8a8fa0"), outline=renk("#4a4f60"))  # metal bant
    for x in (22, 32, 42):
        d.point((x, 21), fill=renk("#d0d4e0"))
    return im


# ---------------------------------------------------------------------------
# Parti 1: Kral Muhafızı, Işık Büyücüsü, Rüzgar Kılıcı, Kaşif
# ---------------------------------------------------------------------------
KM = ("#1c2c5a", "#0a1028", "#d8b04a")
KM_MAVI, KM_ALTIN, KM_CELIK, KM_CELIK_K = renk("#3a6fd8"), renk("#f2c94c"), renk("#d8dee8"), renk("#7a8496")


def kilic(d, x1, y1, x2, y2, govde=KM_CELIK, kenar=KM_CELIK_K, kabza=renk("#7a5230"), siper=KM_ALTIN):
    d.line([(x1, y1), (x2, y2)], fill=kenar, width=4)
    d.line([(x1, y1), (x2, y2)], fill=govde, width=2)
    dx, dy = x1 - x2, y1 - y2
    n = math.hypot(dx, dy) or 1
    ux, uy = dx / n, dy / n
    d.line([(x1 + uy * 3, y1 - ux * 3), (x1 - uy * 3, y1 + ux * 3)], fill=siper, width=2)
    d.line([(x1, y1), (x1 + ux * 4, y1 + uy * 4)], fill=kabza, width=2)


def kesin_zafer():
    im, d = zemin(32, *KM)
    for y in (24, 19, 14):
        d.line([(5, y + 4), (9, y), (13, y + 4)], fill=renk("#6fa0ff"), width=1)
    kilic(d, 12, 27, 26, 5)
    d.line([(24, 3), (28, 3)], fill=BEYAZ)
    for x, y in [(27, 10), (20, 4)]:
        d.point((x, y), fill=KM_ALTIN)
    return im


def cesaret():
    im, d = zemin(32, *KM)
    d.ellipse([3, 3, 29, 29], outline=renk("#6fa0ff", 140), width=2)
    d.polygon([(16, 5), (26, 9), (25, 19), (16, 27), (7, 19), (6, 9)], fill=KM_MAVI, outline=KM_ALTIN)
    d.polygon([(16, 8), (23, 11), (22, 18), (16, 24)], fill=renk("#5a8ae8"))
    d.line([(16, 8), (16, 24)], fill=KM_ALTIN)
    d.line([(9, 13), (23, 13)], fill=KM_ALTIN)
    return im


def yargi():
    im, d = zemin(32, *KM)
    d.arc([3, 3, 29, 29], start=0, end=300, fill=KM_CELIK, width=2)
    d.arc([7, 7, 25, 25], start=180, end=470, fill=renk("#9fc0ff"), width=1)
    ok_ucu(d, 29, 14, math.radians(-80), 5, KM_CELIK)
    kilic(d, 11, 21, 22, 10)
    return im


def kralin_adaleti():
    im, d = zemin(32, "#2a3a7a", "#0a1028", "#ffe08a")
    for x, a in [(13, 60), (14, 120), (15, 200), (16, 255), (17, 200), (18, 120), (19, 60)]:
        d.line([(x, 1), (x, 30)], fill=renk("#fff0b0", a))
    d.polygon([(13, 9), (19, 9), (19, 24), (16, 29), (13, 24)], fill=KM_CELIK, outline=KM_CELIK_K)
    d.line([(16, 10), (16, 27)], fill=BEYAZ)
    d.rectangle([9, 6, 23, 8], fill=KM_ALTIN, outline=renk("#8a6a1a"))
    d.rectangle([15, 1, 17, 6], fill=renk("#7a5230"))
    d.ellipse([4, 27, 28, 31], outline=KM_ALTIN)
    return im


IB = ("#3a2a5a", "#120a24", "#ffe9a8")
IB_ISIK, IB_PEMBE, IB_SARI = renk("#fff6c8"), renk("#ff9ad8"), renk("#ffe27a")


def isik_bagi():
    im, d = zemin(32, *IB)
    for i in range(6):
        d.point((4 + i * 2, 24 - i), fill=renk("#fff6c8", 80 + i * 25))
    d.ellipse([12, 8, 26, 22], fill=renk("#fff6c8", 90))
    d.ellipse([14, 10, 24, 20], fill=IB_ISIK)
    d.ellipse([17, 13, 21, 17], fill=BEYAZ)
    d.arc([10, 11, 28, 19], start=0, end=360, fill=IB_SARI)
    d.arc([15, 6, 23, 24], start=0, end=360, fill=IB_PEMBE)
    return im


def prizma_kalkani():
    im, d = zemin(32, *IB)
    pts = [(16 + 11 * math.cos(math.radians(a)), 16 + 11 * math.sin(math.radians(a))) for a in range(-90, 270, 60)]
    d.polygon(pts, fill=renk("#ff9ad8", 70), outline=IB_PEMBE)
    pts2 = [(16 + 7 * math.cos(math.radians(a)), 16 + 7 * math.sin(math.radians(a))) for a in range(-90, 270, 60)]
    d.polygon(pts2, outline=IB_ISIK)
    d.line([(9, 25), (23, 7)], fill=renk("#c8a0ff"), width=2)
    d.ellipse([21, 4, 26, 9], fill=IB_SARI, outline=BEYAZ)
    return im


def isik_kivilcimi():
    im, d = zemin(32, *IB)
    d.ellipse([4, 18, 28, 28], outline=IB_SARI, width=1)
    d.ellipse([9, 20, 23, 26], fill=renk("#fff6c8", 60))
    for i in range(8):
        a = math.radians(i * 45)
        uz = 9 if i % 2 == 0 else 6
        d.line([(16, 13), (16 + math.cos(a) * uz, 13 + math.sin(a) * uz)], fill=IB_ISIK if i % 2 == 0 else IB_PEMBE)
    d.ellipse([13, 10, 19, 16], fill=BEYAZ)
    return im


def son_kivilcim():
    im, d = zemin(32, "#4a2a5a", "#120a24", "#ff9ad8")
    for y, c in [(11, renk("#ff9ad8", 120)), (12, IB_PEMBE), (13, IB_ISIK), (14, BEYAZ), (15, BEYAZ), (16, BEYAZ),
                 (17, BEYAZ), (18, IB_ISIK), (19, IB_PEMBE), (20, renk("#ff9ad8", 120))]:
        d.line([(8, y), (31, y)], fill=c)
    d.ellipse([2, 9, 13, 22], fill=IB_ISIK, outline=IB_PEMBE)
    d.ellipse([5, 12, 10, 19], fill=BEYAZ)
    return im


RK = ("#1a3a3a", "#081414", "#9fe0d8")
RK_RUZGAR, RK_TURKUAZ = renk("#cfe8ff"), renk("#6fd8c8")


def celik_firtina():
    im, d = zemin(32, *RK)
    for i, (w, y) in enumerate([(4, 26), (6, 22), (8, 18), (10, 14), (11, 10), (12, 6)]):
        d.arc([20 - w, y - 2, 20 + w, y + 2], start=0, end=300, fill=RK_RUZGAR if i % 2 else RK_TURKUAZ)
    kilic(d, 4, 28, 16, 16, siper=renk("#c8504a"))
    return im


def ruzgar_duvari():
    im, d = zemin(32, *RK)
    for x in range(8, 25, 4):
        d.arc([x - 4, 4, x + 4, 28], start=270, end=90, fill=RK_RUZGAR)
    d.line([(6, 4), (26, 4)], fill=RK_TURKUAZ)
    d.line([(6, 28), (26, 28)], fill=RK_TURKUAZ)
    d.line([(1, 16), (6, 16)], fill=renk("#d8b080"), width=1)
    for a in (-40, 0, 40):
        r = math.radians(180 + a)
        d.point((7 + math.cos(r) * 2, 16 + math.sin(r) * 2), fill=BEYAZ)
    return im


def kilic_akisi():
    im, d = zemin(32, *RK)
    d.rectangle([14, 8, 18, 12], fill=renk("#3a4a4a"))
    d.rectangle([13, 13, 19, 22], fill=renk("#3a4a4a"))
    for i, x in enumerate(range(3, 29, 3)):
        d.line([(x, 18 - i // 3), (x + 2, 18 - i // 3)], fill=renk("#cfe8ff", 80 + i * 18), width=2)
    ok_ucu(d, 30, 15, 0, 5, RK_RUZGAR)
    d.line([(8, 6), (24, 26)], fill=RK_TURKUAZ)
    return im


def son_nefes():
    im, d = zemin(32, "#1a2a4a", "#060a14", "#cfe8ff")
    d.rectangle([13, 4, 19, 12], fill=renk("#4a5a6a"))
    for i in range(4):
        y = 14 + i * 4
        d.arc([4 + i, y - 3, 28 - i, y + 3], start=200, end=340, fill=RK_RUZGAR if i % 2 == 0 else RK_TURKUAZ, width=1)
    for x, y in [(6, 6), (26, 8), (24, 3)]:
        d.point((x, y), fill=BEYAZ)
    return im


KS = ("#2a3a6a", "#0c1428", "#ffcf4a")
KS_ALTIN, KS_MOR, KS_MAVI = renk("#ffd34a"), renk("#b07cff"), renk("#7fd4ff")


def gizemli_atis():
    im, d = zemin(32, *KS)
    d.rectangle([3, 20, 10, 28], fill=renk("#c8902a"), outline=renk("#6a420c"))
    d.ellipse([5, 21, 9, 25], fill=KS_ALTIN)
    for i in range(6):
        d.line([(10 + i * 3, 21 - i * 3), (12 + i * 3, 19 - i * 3)], fill=renk("#ffd34a", 90 + i * 30), width=2)
    d.ellipse([25, 2, 30, 7], fill=BEYAZ, outline=KS_ALTIN)
    return im


def buyu_akisi():
    im, d = zemin(32, *KS)
    d.ellipse([8, 8, 24, 24], fill=renk("#3a1a6a"), outline=KS_MOR)
    d.arc([5, 5, 27, 27], start=30, end=150, fill=KS_MOR, width=2)
    d.arc([5, 5, 27, 27], start=210, end=330, fill=KS_MOR, width=2)
    d.ellipse([13, 13, 19, 19], fill=renk("#d8b8ff"))
    d.point((15, 14), fill=BEYAZ)
    return im


def gizemli_goc():
    im, d = zemin(32, *KS)
    # soldaki solgun iz (ışınlanılan yer) -> kesik altın yay -> sağda belirgin figür
    d.ellipse([3, 20, 11, 24], outline=renk("#ffd34a", 120))
    for i in range(6):
        a = math.radians(200 + i * 25)
        d.point((15 + math.cos(a) * 9, 18 + math.sin(a) * 9), fill=KS_ALTIN)
    d.rectangle([20, 8, 25, 13], fill=TEN, outline=renk("#6a4a3a"))       # kafa
    d.rectangle([20, 7, 25, 9], fill=renk("#f2c84a"))                       # saç
    d.rectangle([19, 14, 26, 22], fill=renk("#3a6ad8"), outline=renk("#1a3a8a"))  # gövde
    d.rectangle([20, 23, 22, 27], fill=renk("#2a2a3a"))
    d.rectangle([23, 23, 25, 27], fill=renk("#2a2a3a"))
    for x, y in [(28, 6), (17, 5), (29, 15)]:
        d.line([(x - 1, y), (x + 1, y)], fill=BEYAZ)
        d.line([(x, y - 1), (x, y + 1)], fill=BEYAZ)
    return im


def gizemli_ok():
    im, d = zemin(32, "#3a3a10", "#0c0c04", "#ffe27a")
    d.polygon([(2, 12), (22, 12), (22, 7), (31, 16), (22, 25), (22, 20), (2, 20)], fill=renk("#ffd34a", 160), outline=KS_ALTIN)
    d.polygon([(4, 14), (23, 14), (23, 11), (28, 16), (23, 21), (23, 18), (4, 18)], fill=renk("#fff6c8"))
    for y in (8, 24):
        d.line([(2, y), (14, y)], fill=renk("#ffd34a", 120))
    return im


def goz(d, x, y, renk_):
    d.rectangle([x, y, x + 5, y + 2], fill=renk("#ffffff"))
    d.rectangle([x + 2, y, x + 4, y + 2], fill=renk_)


def kral_muhafizi_portre():
    im, d = portre_zemin("#3a5aa8", "#0a1028", "#f2c94c")
    d.polygon([(4, 63), (8, 44), (56, 44), (60, 63)], fill=renk("#2a4aa0"), outline=renk("#0e1e50"))
    d.polygon([(10, 63), (14, 46), (50, 46), (54, 63)], fill=renk("#c8ccd6"), outline=renk("#6a7080"))
    d.polygon([(26, 46), (32, 58), (38, 46)], fill=KM_ALTIN)
    d.ellipse([4, 40, 20, 54], fill=renk("#d8dee8"), outline=renk("#6a7080"))
    d.ellipse([44, 40, 60, 54], fill=renk("#d8dee8"), outline=renk("#6a7080"))
    d.rectangle([19, 18, 45, 44], fill=TEN, outline=TEN_K)
    d.rectangle([19, 18, 45, 22], fill=renk("#4a3020"))
    goz(d, 23, 29, renk("#2a5aa8"))
    goz(d, 36, 29, renk("#2a5aa8"))
    d.line([(23, 27), (28, 26)], fill=renk("#3a2010"), width=1)
    d.line([(36, 26), (41, 27)], fill=renk("#3a2010"), width=1)
    d.line([(28, 38), (36, 38)], fill=renk("#8a5a44"))
    d.rectangle([19, 40, 45, 44], fill=TEN_K)
    d.rectangle([17, 12, 47, 19], fill=renk("#c8ccd6"), outline=renk("#6a7080"))
    d.polygon([(30, 12), (34, 12), (40, 2), (36, 2)], fill=KM_MAVI, outline=renk("#1a3a8a"))
    d.line([(17, 13), (47, 13)], fill=renk("#f0f4fa"))
    return im


def isik_buyucusu_portre():
    im, d = portre_zemin("#6a5aa8", "#1a1030", "#ffe9a8")
    for x, y in [(8, 8), (56, 12), (50, 30), (10, 28)]:
        d.point((x, y), fill=IB_ISIK)
    d.polygon([(8, 63), (12, 46), (52, 46), (56, 63)], fill=renk("#f4f0ff"), outline=renk("#a89ad8"))
    d.polygon([(24, 46), (32, 56), (40, 46)], fill=IB_SARI)
    d.rectangle([12, 16, 52, 52], fill=renk("#f2d27a"))
    d.rectangle([12, 44, 18, 58], fill=renk("#e0b85a"))
    d.rectangle([46, 44, 52, 58], fill=renk("#e0b85a"))
    d.rectangle([19, 20, 45, 44], fill=TEN, outline=TEN_K)
    d.rectangle([19, 20, 45, 24], fill=renk("#f2d27a"))
    goz(d, 23, 30, renk("#3a8ad8"))
    goz(d, 36, 30, renk("#3a8ad8"))
    d.line([(29, 39), (35, 39)], fill=renk("#c86a7a"))
    d.line([(20, 18), (44, 18)], fill=IB_SARI, width=2)
    d.polygon([(32, 8), (34, 14), (40, 14), (35, 17), (37, 22), (32, 19), (27, 22), (29, 17), (24, 14), (30, 14)],
              fill=IB_ISIK, outline=IB_SARI)
    return im


def ruzgar_kilici_portre():
    im, d = portre_zemin("#3a6a6a", "#081414", "#9fe0d8")
    for i in range(5):
        d.arc([2 + i * 3, 4 + i * 2, 62 - i * 3, 40 + i * 2], start=200, end=320, fill=renk("#cfe8ff", 60 + i * 15))
    d.polygon([(6, 63), (12, 46), (52, 46), (58, 63)], fill=renk("#2a4a6a"), outline=renk("#102030"))
    d.ellipse([4, 40, 22, 56], fill=renk("#c8504a"), outline=renk("#6a1a14"))
    d.rectangle([16, 14, 48, 30], fill=renk("#2a1a14"))
    d.polygon([(44, 18), (56, 14), (60, 22), (50, 26)], fill=renk("#2a1a14"))
    d.rectangle([20, 18, 44, 44], fill=renk("#d8a07a"), outline=renk("#b0805a"))
    d.rectangle([20, 18, 44, 23], fill=renk("#2a1a14"))
    goz(d, 24, 29, renk("#3a2a1a"))
    goz(d, 35, 29, renk("#3a2a1a"))
    d.line([(23, 26), (29, 27)], fill=renk("#1a0a04"), width=1)
    d.line([(35, 27), (41, 26)], fill=renk("#1a0a04"), width=1)
    d.line([(38, 33), (41, 40)], fill=renk("#a86a5a"))
    d.line([(29, 39), (35, 39)], fill=renk("#8a5a44"))
    d.line([(52, 63), (62, 30)], fill=KM_CELIK, width=2)
    return im


def kasif_portre():
    im, d = portre_zemin("#3a5aa8", "#0c1428", "#ffcf4a")
    d.polygon([(6, 63), (12, 46), (52, 46), (58, 63)], fill=renk("#2a4aa0"), outline=renk("#102050"))
    d.polygon([(26, 46), (32, 54), (38, 46)], fill=renk("#e8e0d0"))
    d.rectangle([4, 50, 14, 62], fill=renk("#c8902a"), outline=renk("#6a420c"))
    d.ellipse([6, 52, 12, 58], fill=KS_ALTIN)
    d.rectangle([17, 12, 47, 26], fill=renk("#f2c84a"))
    for x in (17, 23, 29, 35, 41):
        d.polygon([(x, 12), (x + 3, 6), (x + 6, 12)], fill=renk("#f2c84a"))
    d.rectangle([20, 18, 44, 44], fill=TEN, outline=TEN_K)
    d.rectangle([20, 19, 44, 23], fill=renk("#5a3a1a"))
    d.ellipse([23, 18, 30, 24], fill=renk("#7fd4ff"), outline=renk("#3a2a1a"))
    d.ellipse([34, 18, 41, 24], fill=renk("#7fd4ff"), outline=renk("#3a2a1a"))
    goz(d, 23, 30, renk("#3a8ad8"))
    goz(d, 36, 30, renk("#3a8ad8"))
    d.line([(28, 38), (32, 39), (36, 37)], fill=renk("#8a5a44"))
    return im


# ---------------------------------------------------------------------------
# Zincir Bekçisi (hayalet yeşili / zincir grisi)
# ---------------------------------------------------------------------------
ZB = ("#1a3a30", "#04100c", "#5affb0")
ZB_YESIL, ZB_ACIK, ZB_ZINCIR, ZB_ZINCIR_K = renk("#3ae8a0"), renk("#b0ffe0"), renk("#9aa4a8"), renk("#4a5458")


def zincir_ciz(d, noktalar, c=None, k=None):
    """Noktalar boyunca sırayla yatay/dikey zincir halkaları."""
    c = c or ZB_ZINCIR
    k = k or ZB_ZINCIR_K
    for i, (x, y) in enumerate(noktalar):
        if i % 2 == 0:
            d.ellipse([x - 2, y - 1, x + 2, y + 1], outline=c)
        else:
            d.line([(x - 1, y), (x + 1, y)], fill=k)


def olum_hukmu():
    im, d = zemin(32, *ZB)
    zincir_ciz(d, [(4 + i * 2.2, 28 - i * 2.2) for i in range(8)])
    # orak kanca
    d.arc([14, 2, 30, 18], start=150, end=330, fill=ZB_ACIK, width=3)
    d.arc([14, 2, 30, 18], start=150, end=330, fill=ZB_YESIL, width=1)
    d.polygon([(15, 9), (12, 5), (18, 7)], fill=ZB_ACIK)
    return im


def karanlik_gecit():
    im, d = zemin(32, *ZB)
    zincir_ciz(d, [(16, 2 + i * 2) for i in range(4)])
    d.rectangle([11, 10, 21, 12], fill=ZB_ZINCIR, outline=ZB_ZINCIR_K)
    d.rectangle([10, 13, 22, 25], fill=renk("#0a2a20"), outline=ZB_ZINCIR)
    d.ellipse([12, 14, 20, 24], fill=ZB_YESIL)
    d.ellipse([14, 16, 18, 21], fill=ZB_ACIK)
    d.rectangle([11, 26, 21, 28], fill=ZB_ZINCIR, outline=ZB_ZINCIR_K)
    for x, y in [(6, 18), (26, 16), (7, 26), (25, 26)]:
        d.point((x, y), fill=ZB_YESIL)
    return im


def savurus():
    im, d = zemin(32, *ZB)
    for i in range(3):
        d.arc([3 + i * 2, 5 + i * 2, 29 - i * 2, 31 - i * 2], start=190, end=350, fill=renk("#3ae8a0", 90 + i * 60), width=2)
    zincir_ciz(d, [(5 + i * 2.5, 16) for i in range(9)])
    d.polygon([(27, 12), (31, 16), (27, 20)], fill=ZB_ACIK)
    return im


def ruh_kafesi():
    im, d = zemin(32, "#103a2a", "#020a06", "#5affb0")
    nok = [(16 + math.cos(math.radians(-90 + i * 72)) * 12, 17 + math.sin(math.radians(-90 + i * 72)) * 12) for i in range(5)]
    d.polygon(nok, fill=renk("#3ae8a0", 50), outline=ZB_YESIL)
    for x, y in nok:
        d.line([(x, y), (x, y - 5)], fill=ZB_ACIK, width=2)
        d.point((x, y - 6), fill=BEYAZ)
    d.ellipse([13, 14, 19, 20], fill=ZB_ACIK)
    return im


# ---------------------------------------------------------------------------
# Tilki Büyücü (pembe / camgöbeği tilki ateşi)
# ---------------------------------------------------------------------------
TB = ("#4a1a4a", "#14061a", "#ff8ad8")
TB_PEMBE, TB_ACIK, TB_MAVI = renk("#ff6ac8"), renk("#ffc8ec"), renk("#7ad8ff")


def aldatma_kuresi():
    im, d = zemin(32, *TB)
    d.arc([3, 6, 29, 28], start=200, end=340, fill=renk("#ff6ac8", 120), width=2)
    d.arc([3, 6, 29, 28], start=20, end=160, fill=renk("#7ad8ff", 120), width=2)
    d.ellipse([9, 10, 23, 24], fill=TB_PEMBE, outline=TB_MAVI)
    d.ellipse([12, 13, 20, 21], fill=TB_ACIK)
    d.point((14, 15), fill=BEYAZ)
    return im


def tilki_atesi():
    im, d = zemin(32, *TB)
    for cx, cy in [(9, 10), (23, 10), (16, 23)]:
        d.polygon([(cx, cy - 6), (cx + 4, cy + 1), (cx, cy + 4), (cx - 4, cy + 1)], fill=renk("#3a8aff"))
        d.polygon([(cx, cy - 3), (cx + 2, cy + 1), (cx, cy + 3), (cx - 2, cy + 1)], fill=renk("#bfe8ff"))
    d.ellipse([13, 13, 19, 19], outline=renk("#7ad8ff", 120))
    return im


def buyuleme():
    im, d = zemin(32, *TB)
    d.ellipse([6, 8, 16, 18], fill=TB_PEMBE)
    d.ellipse([16, 8, 26, 18], fill=TB_PEMBE)
    d.polygon([(6, 14), (26, 14), (16, 27)], fill=TB_PEMBE)
    d.ellipse([9, 10, 13, 14], fill=TB_ACIK)
    for x, y in [(4, 4), (27, 5), (28, 25), (3, 24)]:
        d.line([(x - 1, y), (x + 1, y)], fill=BEYAZ)
        d.line([(x, y - 1), (x, y + 1)], fill=BEYAZ)
    return im


def ruh_hucumu():
    im, d = zemin(32, "#2a1a5a", "#0a0618", "#c89aff")
    for i, (x, y) in enumerate([(6, 26), (13, 19), (20, 12)]):
        d.ellipse([x - 3, y - 3, x + 3, y + 3], fill=renk("#c89aff", 90 + i * 60))
    d.polygon([(22, 4), (30, 8), (26, 14), (20, 10)], fill=TB_ACIK, outline=TB_PEMBE)
    for i in range(3):
        d.line([(4 + i * 7, 30), (12 + i * 7, 22)], fill=renk("#7ad8ff", 140), width=1)
    return im


# ---------------------------------------------------------------------------
# Yıldız Şifacısı (altın / açık yeşil)
# ---------------------------------------------------------------------------
YS = ("#1a3a5a", "#060c1a", "#ffe070")
YS_ALTIN, YS_YESIL, YS_ACIK = renk("#ffd860"), renk("#8aff9a"), renk("#fff4c0")


def yildiz_sekli(d, cx, cy, r1, r2, c, o=None):
    nok = []
    for i in range(10):
        a = math.radians(-90 + i * 36)
        r = r1 if i % 2 == 0 else r2
        nok.append((cx + math.cos(a) * r, cy + math.sin(a) * r))
    d.polygon(nok, fill=c, outline=o)


def yildiz_dususu():
    im, d = zemin(32, *YS)
    for i in range(6):
        d.line([(4 + i, 2 + i * 2), (14 + i, 12 + i * 2)], fill=renk("#ffd860", 40 + i * 25))
    yildiz_sekli(d, 20, 18, 9, 4, YS_ALTIN, YS_ACIK)
    d.ellipse([18, 16, 22, 20], fill=YS_ACIK)
    d.arc([8, 24, 30, 31], start=180, end=360, fill=YS_YESIL)
    return im


def astral_bagis():
    im, d = zemin(32, *YS)
    d.rectangle([12, 6, 19, 25], fill=YS_YESIL)
    d.rectangle([6, 12, 25, 19], fill=YS_YESIL)
    d.rectangle([14, 8, 17, 23], fill=renk("#d8ffe0"))
    d.rectangle([8, 14, 23, 17], fill=renk("#d8ffe0"))
    yildiz_sekli(d, 25, 6, 4, 2, YS_ALTIN)
    return im


def esitleme():
    im, d = zemin(32, "#1a3a2a", "#040e08", "#8aff9a")
    d.ellipse([3, 9, 29, 27], outline=YS_YESIL, width=2)
    yildiz_sekli(d, 16, 18, 8, 3.5, renk("#ffd860", 200))
    d.line([(9, 5), (23, 5)], fill=renk("#ff6a5a"), width=2)
    d.line([(16, 2), (16, 8)], fill=YS_ACIK)
    return im


def dilek():
    im, d = zemin(32, "#2a2a6a", "#08081e", "#fff4c0")
    for x in (6, 16, 26):
        d.line([(x, 2), (x, 30)], fill=renk("#8aff9a", 110), width=3)
    yildiz_sekli(d, 16, 14, 11, 5, YS_ALTIN, YS_ACIK)
    d.ellipse([13, 11, 19, 17], fill=BEYAZ)
    return im


# ---------------------------------------------------------------------------
# Taş Dev (kaya kahvesi / lav turuncusu)
# ---------------------------------------------------------------------------
TD = ("#4a3a2a", "#140e08", "#ff9a40")
TD_TAS, TD_TAS_A, TD_TAS_K, TD_LAV = renk("#8a7a68"), renk("#b8a890"), renk("#3a3026"), renk("#ff8a30")


def kaya_ciz(d, kutu, c=None):
    x0, y0, x1, y1 = kutu
    w, h = x1 - x0, y1 - y0
    nok = [(x0 + w * 0.2, y0), (x0 + w * 0.8, y0 + h * 0.1), (x1, y0 + h * 0.5), (x0 + w * 0.75, y1),
           (x0 + w * 0.15, y1 - h * 0.1), (x0, y0 + h * 0.4)]
    d.polygon(nok, fill=c or TD_TAS, outline=TD_TAS_K)
    d.line([nok[0], (x0 + w * 0.45, y0 + h * 0.45)], fill=TD_TAS_A)


def sismik_parca():
    im, d = zemin(32, *TD)
    for i in range(4):
        d.line([(3 + i * 2, 27 - i), (15 + i * 2, 17 - i)], fill=renk("#ff8a30", 60 + i * 40))
    kaya_ciz(d, (14, 4, 28, 17))
    d.line([(18, 9), (22, 13)], fill=TD_LAV)
    return im


def gok_gurultusu():
    im, d = zemin(32, *TD)
    d.rectangle([8, 14, 22, 26], fill=TD_TAS, outline=TD_TAS_K)
    for x in (10, 14, 18):
        d.rectangle([x, 11, x + 3, 15], fill=TD_TAS_A, outline=TD_TAS_K)
    d.line([(24, 4), (20, 12), (26, 12), (21, 22)], fill=renk("#ffd080"), width=2)
    d.arc([2, 8, 30, 32], start=200, end=260, fill=TD_LAV, width=2)
    return im


def yer_darbesi():
    im, d = zemin(32, *TD)
    d.rectangle([2, 22, 29, 29], fill=TD_TAS_K)
    for a in (200, 240, 290, 330):
        r = math.radians(a)
        d.line([(16, 24), (16 + math.cos(r) * 13, 24 + math.sin(r) * 5 + 3)], fill=TD_LAV, width=1)
    kaya_ciz(d, (10, 6, 22, 20), TD_TAS_A)
    d.arc([1, 16, 31, 32], start=180, end=360, fill=renk("#ffb060", 150))
    return im


def durdurulamaz_guc():
    im, d = zemin(32, "#5a2a10", "#140804", "#ffb060")
    for i in range(4):
        d.line([(2, 6 + i * 4), (12, 6 + i * 4)], fill=renk("#ff8a30", 70 + i * 40), width=2)
    kaya_ciz(d, (11, 3, 27, 19))
    d.ellipse([4, 22, 28, 30], outline=TD_LAV)
    for x in (8, 16, 24):
        d.line([(x, 24), (x + 1, 20)], fill=renk("#ffd080"))
    return im


# --- Portreler ---------------------------------------------------------------


def zincir_bekcisi_portre():
    im, d = portre_zemin("#1a4a3a", "#020a06", "#5affb0")
    d.polygon([(4, 63), (10, 42), (54, 42), (60, 63)], fill=renk("#2a3a3a"), outline=renk("#0a1414"))
    d.polygon([(2, 46), (14, 38), (18, 50), (6, 54)], fill=renk("#5a6468"), outline=renk("#1a2024"))
    d.polygon([(62, 46), (50, 38), (46, 50), (58, 54)], fill=renk("#5a6468"), outline=renk("#1a2024"))
    for i in range(6):
        x = 18 + i * 5
        d.ellipse([x, 52, x + 4, 55], outline=renk("#9aa4a8"))
    # başlık: koyu kapüşon, içinde soluk yeşil yüz
    d.polygon([(14, 42), (16, 12), (32, 4), (48, 12), (50, 42)], fill=renk("#1a2424"), outline=renk("#0a1010"))
    d.rectangle([21, 18, 43, 40], fill=renk("#9ac8b0"), outline=renk("#4a7a64"))
    d.rectangle([21, 18, 43, 21], fill=renk("#1a2424"))
    d.rectangle([24, 26, 29, 29], fill=renk("#5affb0"))
    d.rectangle([35, 26, 40, 29], fill=renk("#5affb0"))
    d.point((26, 27), fill=BEYAZ)
    d.point((37, 27), fill=BEYAZ)
    d.line([(27, 35), (37, 35)], fill=renk("#2a4a3a"))
    for x in range(28, 37, 2):
        d.line([(x, 34), (x, 36)], fill=renk("#d8f0e0"))
    # fener
    d.rectangle([52, 16, 60, 28], fill=renk("#0a2a20"), outline=renk("#9aa4a8"))
    d.ellipse([53, 18, 59, 26], fill=renk("#3ae8a0"))
    return im


def tilki_buyucu_portre():
    im, d = portre_zemin("#6a2a6a", "#14061a", "#ff8ad8")
    for x, y in [(6, 10), (58, 8), (8, 34), (56, 30)]:
        d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=renk("#7ad8ff"))
    d.polygon([(6, 63), (12, 46), (52, 46), (58, 63)], fill=renk("#c83a6a"), outline=renk("#5a0a2a"))
    d.polygon([(26, 46), (32, 54), (38, 46)], fill=renk("#f4e8f0"))
    # siyah uzun saç + tilki kulakları
    d.rectangle([14, 14, 50, 54], fill=renk("#1a1424"))
    d.polygon([(16, 16), (18, 2), (26, 12)], fill=renk("#1a1424"))
    d.polygon([(48, 16), (46, 2), (38, 12)], fill=renk("#1a1424"))
    d.polygon([(18, 13), (19, 6), (23, 12)], fill=renk("#ff8ad8"))
    d.polygon([(46, 13), (45, 6), (41, 12)], fill=renk("#ff8ad8"))
    d.rectangle([20, 18, 44, 44], fill=renk("#f4d0bc"), outline=renk("#c8a08a"))
    d.rectangle([20, 18, 44, 22], fill=renk("#1a1424"))
    goz(d, 23, 29, renk("#d8a020"))
    goz(d, 36, 29, renk("#d8a020"))
    d.line([(22, 33), (25, 34)], fill=renk("#c84a6a"))
    d.line([(39, 34), (42, 33)], fill=renk("#c84a6a"))
    d.line([(29, 39), (35, 39)], fill=renk("#c84a6a"))
    # arkada beyaz kuyruk ucu
    d.ellipse([50, 44, 62, 60], fill=renk("#f4f0f8"), outline=renk("#c8a8d8"))
    return im


def yildiz_sifacisi_portre():
    im, d = portre_zemin("#2a3a7a", "#060a1e", "#fff4c0")
    for x, y in [(8, 6), (56, 10), (52, 34), (10, 30), (30, 4)]:
        d.point((x, y), fill=YS_ACIK)
    d.polygon([(6, 63), (12, 46), (52, 46), (58, 63)], fill=renk("#e8f0ff"), outline=renk("#8a9ad8"))
    d.polygon([(24, 46), (32, 56), (40, 46)], fill=YS_ALTIN)
    # uzun beyaz-lila saç ve tek boynuz
    d.rectangle([14, 16, 50, 56], fill=renk("#d8d0f8"))
    d.polygon([(30, 14), (34, 14), (32, 0)], fill=YS_ALTIN, outline=renk("#b08a20"))
    d.rectangle([20, 18, 44, 44], fill=renk("#a8d8f8"), outline=renk("#6a9ac8"))
    d.rectangle([20, 18, 44, 22], fill=renk("#d8d0f8"))
    goz(d, 23, 29, renk("#3aa86a"))
    goz(d, 36, 29, renk("#3aa86a"))
    d.line([(29, 38), (35, 38)], fill=renk("#5a7aa8"))
    # kulaklar
    d.polygon([(14, 26), (8, 20), (16, 22)], fill=renk("#a8d8f8"))
    d.polygon([(50, 26), (56, 20), (48, 22)], fill=renk("#a8d8f8"))
    yildiz_sekli(d, 54, 52, 6, 2.5, YS_ALTIN, YS_ACIK)
    return im


def tas_dev_portre():
    im, d = portre_zemin("#5a3a20", "#140a04", "#ff9a40")
    d.polygon([(2, 63), (6, 40), (58, 40), (62, 63)], fill=renk("#6a5a48"), outline=renk("#2a2018"))
    for x0, y0 in [(4, 34), (44, 32)]:
        d.polygon([(x0, y0 + 10), (x0 + 6, y0), (x0 + 16, y0 + 2), (x0 + 18, y0 + 12), (x0 + 8, y0 + 16)],
                  fill=renk("#8a7a68"), outline=renk("#2a2018"))
    for x, y in [(14, 50), (30, 56), (46, 50), (24, 46)]:
        d.line([(x, y), (x + 5, y + 4)], fill=TD_LAV)
    # kaya kafa: köşeli, sakalsız, parlayan turuncu gözler
    d.polygon([(18, 40), (16, 18), (22, 10), (42, 10), (48, 18), (46, 40)], fill=renk("#9a8a76"), outline=renk("#3a3026"))
    d.line([(22, 10), (28, 22)], fill=renk("#b8a890"))
    d.line([(42, 14), (40, 24)], fill=renk("#6a5a48"))
    d.rectangle([22, 24, 29, 28], fill=renk("#2a1a10"))
    d.rectangle([35, 24, 42, 28], fill=renk("#2a1a10"))
    d.rectangle([24, 25, 28, 27], fill=TD_LAV)
    d.rectangle([36, 25, 40, 27], fill=TD_LAV)
    d.rectangle([25, 34, 39, 37], fill=renk("#3a3026"))
    d.line([(26, 35), (38, 35)], fill=renk("#ff8a30", 160))
    return im


# ---------------------------------------------------------------------------
# Roketçi (pembe / camgöbeği / koyu metal)
# ---------------------------------------------------------------------------
RC = ("#3a1a3a", "#100814", "#ff6ac8")
RC_PEMBE, RC_CAM, RC_METAL, RC_METAL_K, RC_TURUNCU = renk("#ff6ac8"), renk("#5ae8ff"), renk("#6a6a7a"), renk("#2a2a34"), renk("#ffa040")


def roket_ciz(d, x, y, uzunluk, kalin, burun=None):
    """Sağa bakan küçük roket: gövde, pembe burun, kanatçık, alev."""
    d.rectangle([x, y - kalin, x + uzunluk, y + kalin], fill=RC_METAL, outline=RC_METAL_K)
    d.polygon([(x + uzunluk, y - kalin), (x + uzunluk + kalin * 2, y), (x + uzunluk, y + kalin)], fill=burun or RC_PEMBE)
    d.polygon([(x, y - kalin), (x - kalin, y - kalin * 2), (x + kalin, y - kalin)], fill=RC_PEMBE)
    d.polygon([(x, y + kalin), (x - kalin, y + kalin * 2), (x + kalin, y + kalin)], fill=RC_PEMBE)
    d.polygon([(x, y - kalin + 1), (x - kalin * 2 - 2, y), (x, y + kalin - 1)], fill=RC_TURUNCU)


def degistir():
    im, d = zemin(32, *RC)
    # üstte makineli (üç namlu), altta roket; aralarında dönen oklar
    for i in range(3):
        d.rectangle([5, 5 + i * 2, 20, 5 + i * 2], fill=renk("#b8b8c8") if i != 1 else RC_METAL)
    d.rectangle([3, 4, 7, 10], fill=RC_METAL_K)
    for x in (22, 25, 28):
        d.point((x, 7), fill=renk("#ffe080"))
    roket_ciz(d, 9, 23, 12, 2)
    d.arc([22, 10, 30, 22], start=270, end=90, fill=RC_CAM, width=2)
    ok_ucu(d, 25, 22, math.radians(160), 4, RC_CAM)
    return im


def sok():
    im, d = zemin(32, "#102a3a", "#060a14", "#5ae8ff")
    d.rectangle([2, 20, 13, 25], fill=RC_METAL, outline=RC_METAL_K)
    d.rectangle([4, 25, 7, 29], fill=RC_METAL_K)
    d.line([(13, 22), (19, 16), (17, 15), (24, 9), (22, 8), (29, 3)], fill=RC_CAM, width=2)
    d.line([(13, 22), (19, 16), (17, 15), (24, 9), (22, 8), (29, 3)], fill=renk("#ffffff"), width=1)
    for p in [(20, 20), (26, 14), (11, 14)]:
        d.point(p, fill=RC_PEMBE)
    return im


def catirti_tuzaklari():
    im, d = zemin(32, "#3a2010", "#120804", "#ffa040")
    for cx in (8, 16, 24):
        cy = 18 if cx == 16 else 22
        d.ellipse([cx - 5, cy - 4, cx + 5, cy + 4], fill=RC_TURUNCU, outline=renk("#5a2a10"))
        d.line([(cx - 4, cy), (cx + 4, cy)], fill=renk("#2a1008"))
        for k in range(-3, 4, 2):
            d.point((cx + k, cy - 1), fill=renk("#ffffff"))
            d.point((cx + k + 1, cy + 1), fill=renk("#ffffff"))
        d.point((cx - 2, cy - 3), fill=RC_PEMBE)
        d.point((cx + 2, cy - 3), fill=RC_PEMBE)
    return im


def mega_roket():
    im, d = zemin(32, "#4a1a2a", "#10060a", "#ff4a8a")
    for i in range(4):
        d.line([(2, 10 + i * 4), (8, 10 + i * 4)], fill=renk("#ffa040", 60 + i * 40), width=2)
    d.ellipse([7, 10, 27, 22], fill=RC_METAL, outline=RC_METAL_K)
    d.polygon([(26, 12), (31, 16), (26, 20)], fill=RC_PEMBE)
    # köpekbalığı ağzı ve gözü
    d.line([(20, 18), (27, 17)], fill=renk("#2a0a14"))
    for x in range(20, 27, 2):
        d.point((x, 17), fill=renk("#ffffff"))
    d.point((22, 13), fill=RC_CAM)
    d.polygon([(13, 10), (17, 4), (19, 10)], fill=RC_PEMBE)
    d.polygon([(10, 22), (8, 27), (14, 22)], fill=RC_PEMBE)
    return im


def roketci_portre():
    im, d = portre_zemin("#3a1a3a", "#100814", "#ff6ac8")
    # omuzlar: turuncu atkı, koyu yelek
    d.polygon([(2, 63), (8, 44), (56, 44), (62, 63)], fill=renk("#2a2a3a"), outline=renk("#100814"))
    d.polygon([(14, 46), (50, 46), (44, 54), (20, 54)], fill=RC_TURUNCU, outline=renk("#7a3a10"))
    # omuzdaki roketatar
    d.rectangle([40, 30, 63, 38], fill=RC_METAL, outline=RC_METAL_K)
    d.polygon([(40, 30), (34, 34), (40, 38)], fill=RC_PEMBE)
    # yüz
    d.rectangle([20, 16, 44, 44], fill=renk("#f0c8a8"), outline=renk("#5a3a2a"))
    # kısa, dikenli pembe saçlar
    d.polygon([(16, 22), (18, 8), (24, 12), (28, 4), (33, 10), (38, 3), (42, 11), (48, 8), (48, 22), (44, 16), (20, 16)],
              fill=renk("#e04aa8"), outline=renk("#6a1a4a"))
    # alında camgöbeği gözlük
    d.rectangle([19, 17, 45, 21], fill=RC_METAL_K)
    d.ellipse([21, 16, 29, 22], fill=RC_CAM, outline=RC_METAL_K)
    d.ellipse([35, 16, 43, 22], fill=RC_CAM, outline=RC_METAL_K)
    # gözler ve sırıtış
    d.rectangle([24, 27, 28, 30], fill=renk("#ffffff"))
    d.rectangle([36, 27, 40, 30], fill=renk("#ffffff"))
    d.rectangle([26, 28, 27, 30], fill=renk("#3a8aff"))
    d.rectangle([38, 28, 39, 30], fill=renk("#3a8aff"))
    d.line([(26, 37), (32, 39), (38, 36)], fill=renk("#7a2a3a"), width=2)
    d.point((28, 38), fill=renk("#ffffff"))
    d.point((35, 38), fill=renk("#ffffff"))
    # yanakta küçük pembe şimşek boyası
    d.line([(21, 32), (23, 34), (22, 35), (24, 37)], fill=RC_PEMBE)
    return im


# ---------------------------------------------------------------------------
# Kılıç Ustası (yeşil / altın / mor)
# ---------------------------------------------------------------------------
KU = ("#1a3a20", "#06120a", "#9aff6a")
KU_YESIL, KU_ALTIN, KU_CELIK, KU_CELIK_K, KU_MOR = renk("#7aff5a"), renk("#ffd860"), renk("#d8e0e8"), renk("#6a7480"), renk("#b06aff")


def alfa_saldirisi():
    im, d = zemin(32, *KU)
    for x0, y0, x1, y1 in [(4, 26, 26, 4), (6, 6, 28, 26), (3, 16, 29, 14)]:
        d.line([(x0, y0), (x1, y1)], fill=renk("#9aff6a", 140), width=3)
        d.line([(x0, y0), (x1, y1)], fill=renk("#ffffff"), width=1)
    for p in [(16, 15), (8, 9), (24, 22)]:
        d.ellipse([p[0] - 2, p[1] - 2, p[0] + 2, p[1] + 2], fill=KU_YESIL)
    return im


def meditasyon():
    im, d = zemin(32, "#3a3010", "#120e04", "#ffd860")
    d.ellipse([4, 4, 28, 28], outline=renk("#ffd860", 120))
    d.ellipse([8, 8, 24, 24], outline=renk("#ffe890", 180))
    # bağdaş kurmuş siluet
    d.ellipse([13, 7, 19, 13], fill=KU_ALTIN)
    d.polygon([(12, 14), (20, 14), (21, 21), (11, 21)], fill=KU_ALTIN)
    d.polygon([(6, 25), (16, 20), (26, 25), (16, 27)], fill=renk("#e8b840"))
    for x in (6, 26):
        d.line([(x, 12), (x, 6)], fill=renk("#fff0b0", 150))
    return im


def wuju_tarzi():
    im, d = zemin(32, *KU)
    d.ellipse([3, 3, 29, 29], fill=renk("#235a2a"), outline=renk("#7aff5a"))
    kilic(d, 6, 26, 26, 6, govde=renk("#c8ff9a"), kenar=renk("#4aaa3a"), siper=KU_ALTIN)
    for p in [(10, 10), (22, 24), (25, 14), (8, 19)]:
        d.point(p, fill=renk("#ffffff"))
    return im


def dagli():
    im, d = zemin(32, "#2a1a4a", "#0a0614", "#b06aff")
    for i in range(5):
        d.line([(2, 6 + i * 5), (12 - i, 6 + i * 5)], fill=renk("#ffd860", 80 + i * 30), width=2)
    kilic(d, 12, 28, 28, 4, govde=KU_CELIK, kenar=KU_CELIK_K, siper=KU_MOR)
    d.arc([10, 2, 30, 22], start=300, end=60, fill=KU_MOR, width=2)
    return im


def kilic_ustasi_portre():
    im, d = portre_zemin("#1a3a20", "#06120a", "#9aff6a")
    # yeşil pelerin, altın kenar
    d.polygon([(2, 63), (10, 42), (54, 42), (62, 63)], fill=renk("#2a6a3a"), outline=renk("#0a1a0e"))
    d.line([(10, 42), (32, 58), (54, 42)], fill=KU_ALTIN, width=2)
    # sırttaki kılıç kabzası
    d.line([(46, 44), (58, 20)], fill=renk("#5a3a20"), width=3)
    d.rectangle([54, 18, 60, 21], fill=KU_ALTIN)
    # yüz ve bez maske
    d.rectangle([22, 22, 42, 42], fill=renk("#e0b890"), outline=renk("#5a3a2a"))
    d.rectangle([22, 32, 42, 42], fill=renk("#3a5a40"), outline=renk("#1a2a1e"))
    # geniş hasır şapka
    d.polygon([(4, 24), (32, 6), (60, 24)], fill=renk("#c8a860"), outline=renk("#6a5020"))
    d.line([(10, 22), (54, 22)], fill=renk("#8a6a30"))
    d.line([(20, 18), (44, 18)], fill=renk("#e8c880"))
    # keskin gözler (yeşil parıltı)
    d.rectangle([25, 27, 30, 29], fill=renk("#1a1a1a"))
    d.rectangle([34, 27, 39, 29], fill=renk("#1a1a1a"))
    d.point((28, 28), fill=KU_YESIL)
    d.point((36, 28), fill=KU_YESIL)
    d.line([(24, 25), (30, 26)], fill=renk("#3a2a1a"))
    d.line([(34, 26), (40, 25)], fill=renk("#3a2a1a"))
    return im


# ---------------------------------------------------------------------------
# Hançer Dansçısı (kızıl / çelik)
# ---------------------------------------------------------------------------
HD = ("#4a0e16", "#14040a", "#ff3a4a")
HD_KIZIL, HD_KIZIL_A, HD_CELIK, HD_CELIK_K = renk("#c8283a"), renk("#ff6a7a"), renk("#e8e8f0"), renk("#7a7e8a")


def hancer(d, x1, y1, x2, y2, govde=None, kabza=None):
    """Kısa, geniş ağızlı hançer: (x1,y1) kabza ucu, (x2,y2) bıçak ucu."""
    govde = govde or HD_CELIK
    kabza = kabza or HD_KIZIL
    mx, my = x1 + (x2 - x1) * 0.35, y1 + (y2 - y1) * 0.35
    d.line([(x1, y1), (mx, my)], fill=kabza, width=3)
    d.line([(mx, my), (x2, y2)], fill=govde, width=3)
    d.line([(mx, my), (x2, y2)], fill=renk("#ffffff"), width=1)
    px, py = -(y2 - y1), (x2 - x1)
    n = max(1, math.hypot(px, py))
    px, py = px / n * 3, py / n * 3
    d.line([(mx - px, my - py), (mx + px, my + py)], fill=renk("#ffd860"), width=2)


def seken_bicak():
    im, d = zemin(32, *HD)
    noktalar = [(5, 24), (14, 8), (22, 22), (28, 9)]
    for a, b in zip(noktalar, noktalar[1:]):
        d.line([a, b], fill=renk("#ff6a7a", 120), width=1)
    for p in noktalar[1:]:
        d.ellipse([p[0] - 2, p[1] - 2, p[0] + 2, p[1] + 2], outline=HD_KIZIL_A)
    hancer(d, 4, 28, 13, 19)
    return im


def hazirlik():
    im, d = zemin(32, "#3a0a12", "#0a0206", "#ff6a7a")
    hancer(d, 16, 14, 16, 3)
    for i in range(4):
        d.arc([4 + i * 2, 16 + i, 28 - i * 2, 30 - i], start=200, end=340, fill=renk("#ff3a4a", 90 + i * 40), width=1)
    d.line([(6, 26), (26, 26)], fill=renk("#ffffff", 120))
    return im


def sunpo():
    im, d = zemin(32, *HD)
    for i, a in enumerate((0.0, 0.25, 0.5)):
        d.ellipse([3 + i * 4, 10 + i * 2, 13 + i * 4, 26 - i * 2], outline=renk("#ff3a4a", 60 + i * 50))
    d.polygon([(18, 6), (23, 16), (28, 6), (23, 26)], fill=HD_KIZIL, outline=HD_KIZIL_A)
    hancer(d, 22, 28, 29, 21)
    return im


def olum_lotusu():
    im, d = zemin(32, "#2a040a", "#0a0204", "#ff3a4a")
    d.ellipse([3, 3, 29, 29], outline=renk("#c8283a"), width=2)
    for k in range(8):
        a = k * math.pi / 4
        x1, y1 = 16 + math.cos(a) * 5, 16 + math.sin(a) * 5
        x2, y2 = 16 + math.cos(a) * 13, 16 + math.sin(a) * 13
        hancer(d, x1, y1, x2, y2)
    d.ellipse([13, 13, 19, 19], fill=HD_KIZIL_A)
    return im


def hancer_dansci_portre():
    im, d = portre_zemin("#3a0a14", "#0e0206", "#ff3a4a")
    # kızıl uzun saç arkada
    d.polygon([(12, 20), (32, 4), (52, 20), (56, 60), (8, 60)], fill=renk("#a01828"), outline=renk("#400810"))
    # siyah deri yaka
    d.polygon([(4, 63), (14, 46), (50, 46), (60, 63)], fill=renk("#1a1a22"), outline=renk("#000000"))
    d.line([(14, 46), (32, 60), (50, 46)], fill=HD_KIZIL, width=2)
    # yüz
    d.rectangle([22, 18, 42, 42], fill=renk("#f0c8a8"), outline=renk("#6a3a2a"))
    # alnı örten kızıl perçem
    d.polygon([(20, 16), (44, 16), (44, 22), (34, 20), (26, 24), (20, 22)], fill=renk("#c82838"))
    # sol gözün üstünden geçen yara izi
    d.line([(26, 22), (29, 32)], fill=renk("#b0605a"))
    # yeşil keskin gözler
    d.rectangle([25, 27, 29, 29], fill=renk("#ffffff"))
    d.rectangle([35, 27, 39, 29], fill=renk("#ffffff"))
    d.point((27, 28), fill=renk("#2a9a5a"))
    d.point((37, 28), fill=renk("#2a9a5a"))
    d.line([(30, 37), (34, 37)], fill=renk("#8a3a3a"))
    # omuzda çapraz iki hançer kabzası
    hancer(d, 52, 52, 60, 34)
    hancer(d, 12, 52, 4, 34)
    return im


# ---------------------------------------------------------------------------
# Lanetli Mumya (sargı beji / zehir yeşili)
# ---------------------------------------------------------------------------
LM = ("#2a3a1a", "#0a1206", "#9aff6a")
LM_SARGI, LM_SARGI_K, LM_YESIL, LM_YESIL_K = renk("#e8dcc0"), renk("#a89870"), renk("#8aff5a"), renk("#2a7a2a")


def sargi_serit(d, noktalar, kalin=3):
    d.line(noktalar, fill=LM_SARGI_K, width=kalin + 1)
    d.line(noktalar, fill=LM_SARGI, width=kalin)


def bandaj_atisi():
    im, d = zemin(32, *LM)
    sargi_serit(d, [(4, 26), (12, 20), (18, 18), (26, 8)])
    d.ellipse([22, 4, 30, 12], fill=LM_SARGI, outline=LM_SARGI_K)
    d.line([(24, 6), (28, 10)], fill=LM_SARGI_K)
    d.ellipse([2, 22, 10, 30], fill=renk("#5a8a3a"), outline=LM_YESIL_K)
    return im


def umutsuzluk():
    im, d = zemin(32, "#1a2a10", "#060a04", "#9aff6a")
    d.ellipse([3, 14, 29, 30], fill=renk("#2a5a1a", 160), outline=LM_YESIL)
    for x, y in [(8, 10), (16, 6), (24, 11), (12, 16), (21, 18)]:
        d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=renk("#9aff6a", 200))
    # ağlayan göz
    d.ellipse([11, 18, 21, 24], fill=renk("#1a1a10"))
    d.point((16, 21), fill=LM_YESIL)
    d.line([(17, 24), (18, 28)], fill=renk("#6ac8ff"))
    return im


def ofke_nobeti():
    im, d = zemin(32, "#3a2a10", "#0e0a04", "#c8e07a")
    d.ellipse([3, 3, 29, 29], outline=renk("#8ac84a"), width=2)
    for k in range(8):
        a = k * math.pi / 4
        d.line([(16 + math.cos(a) * 7, 16 + math.sin(a) * 7), (16 + math.cos(a) * 13, 16 + math.sin(a) * 13)],
               fill=LM_SARGI, width=2)
    d.ellipse([11, 11, 21, 21], fill=renk("#6a5030"), outline=LM_SARGI)
    return im


def mumya_laneti():
    im, d = zemin(32, "#0e2a1a", "#020a06", "#5ae07a")
    d.ellipse([2, 2, 30, 30], fill=renk("#1a4a2a"), outline=renk("#5ae07a"), width=2)
    for k in range(6):
        a = k * math.pi / 3 + 0.3
        d.line([(16, 16), (16 + math.cos(a) * 13, 16 + math.sin(a) * 13)], fill=renk("#9af0a0"), width=1)
    d.ellipse([10, 10, 22, 22], fill=LM_SARGI, outline=LM_SARGI_K)
    d.rectangle([12, 14, 15, 16], fill=renk("#1a1a10"))
    d.rectangle([17, 14, 20, 16], fill=renk("#1a1a10"))
    d.point((13, 15), fill=LM_YESIL)
    d.point((18, 15), fill=LM_YESIL)
    return im


def lanetli_mumya_portre():
    im, d = portre_zemin("#1a3a1a", "#060e06", "#9aff6a")
    # sargılı küçük gövde
    d.polygon([(10, 63), (16, 46), (48, 46), (54, 63)], fill=LM_SARGI, outline=LM_SARGI_K)
    for y in range(48, 63, 4):
        d.line([(14, y), (50, y + 2)], fill=LM_SARGI_K)
    # büyük yuvarlak kafa, sargılar
    d.ellipse([14, 8, 50, 46], fill=LM_SARGI, outline=LM_SARGI_K)
    for y, egim in [(14, 3), (21, -2), (34, 2), (40, -3)]:
        d.line([(16, y), (48, y + egim)], fill=LM_SARGI_K, width=1)
    # göz yarığı: karanlık bant, yeşil parlayan hüzünlü gözler, gözyaşı
    d.rectangle([18, 24, 46, 32], fill=renk("#1a1a12"))
    d.ellipse([22, 25, 29, 31], fill=renk("#2a5a1a"))
    d.ellipse([35, 25, 42, 31], fill=renk("#2a5a1a"))
    d.rectangle([24, 27, 27, 29], fill=LM_YESIL)
    d.rectangle([37, 27, 40, 29], fill=LM_YESIL)
    d.line([(26, 32), (25, 40)], fill=renk("#6ac8ff"), width=2)
    # sarkan bandaj ucu
    sargi_serit(d, [(46, 18), (54, 26), (58, 40)], kalin=2)
    return im


# ---------------------------------------------------------------------------
# Gölge Ustası (kara gölge / kan kızılı / mor duman)
# ---------------------------------------------------------------------------
GU = ("#1e0a2a", "#06020a", "#e8203a")
GU_KIZIL, GU_KIZIL_A, GU_MOR, GU_KARA, GU_CELIK = renk("#e8203a"), renk("#ff6a7a"), renk("#8a2ad8"), renk("#0c0814"), renk("#c8c8d8")


def golge_siluet(d, x, y, boy, c=None, kenar=None):
    """Küçük insan silüeti: (x, y) ayak ortası."""
    c = c or GU_KARA
    kenar = kenar or GU_MOR
    b = boy / 10
    d.ellipse([x - b, y - boy, x + b, y - boy + 2 * b], fill=c, outline=kenar)
    d.polygon([(x - 1.6 * b, y - boy + 2 * b), (x + 1.6 * b, y - boy + 2 * b), (x + 1.3 * b, y - 4 * b),
               (x - 1.3 * b, y - 4 * b)], fill=c, outline=kenar)
    d.line([(x - 0.7 * b, y - 4 * b), (x - 1.0 * b, y)], fill=c, width=max(1, int(b)))
    d.line([(x + 0.7 * b, y - 4 * b), (x + 1.0 * b, y)], fill=c, width=max(1, int(b)))
    d.point((x + 0.4 * b, y - boy + b), fill=GU_KIZIL)


def yildiz_bicak(d, cx, cy, r, c=None):
    """Dört kollu yıldız bıçak."""
    c = c or GU_CELIK
    for k in range(4):
        a = k * math.pi / 2 + 0.4
        u = (cx + math.cos(a) * r, cy + math.sin(a) * r)
        s1 = (cx + math.cos(a + 0.6) * r * 0.3, cy + math.sin(a + 0.6) * r * 0.3)
        s2 = (cx + math.cos(a - 0.6) * r * 0.3, cy + math.sin(a - 0.6) * r * 0.3)
        d.polygon([s1, u, s2], fill=c, outline=renk("#5a5a6a"))
    d.ellipse([cx - r * 0.25, cy - r * 0.25, cx + r * 0.25, cy + r * 0.25], fill=GU_KIZIL)


def keskin_yildiz():
    im, d = zemin(32, *GU)
    for i, a in enumerate((90, 160, 230)):
        d.line([(4 + i * 3, 27 - i * 2), (14 + i * 3, 17 - i * 2)], fill=renk("#e8203a", a), width=1)
    yildiz_bicak(d, 21, 11, 9)
    golge_siluet(d, 7, 30, 11)
    return im


def yasayan_golge():
    im, d = zemin(32, "#1a0828", "#040208", "#8a2ad8")
    golge_siluet(d, 9, 29, 20, c=renk("#2a1a3a"), kenar=GU_KIZIL)
    golge_siluet(d, 23, 29, 20)
    for y in (8, 13, 18):
        d.line([(13, y), (19, y)], fill=renk("#8a2ad8", 180))
    d.polygon([(18, 6), (21, 8), (18, 10)], fill=GU_MOR)
    return im


def golge_kesigi():
    im, d = zemin(32, *GU)
    d.arc([3, 3, 29, 29], start=200, end=520, fill=GU_KIZIL, width=3)
    d.arc([7, 7, 25, 25], start=20, end=300, fill=renk("#ffffff", 200), width=1)
    golge_siluet(d, 16, 24, 14)
    return im


def olum_isareti():
    im, d = zemin(32, "#2a040a", "#060004", "#ff2030")
    d.ellipse([6, 6, 26, 26], outline=GU_KIZIL, width=2)
    d.polygon([(16, 7), (25, 16), (16, 25), (7, 16)], outline=GU_KIZIL_A)
    d.polygon([(11, 13), (21, 13), (16, 21)], fill=GU_KIZIL)
    d.line([(2, 30), (30, 2)], fill=renk("#ffffff", 140), width=1)
    return im


def golge_ustasi_portre():
    im, d = portre_zemin("#1e0a2a", "#040208", "#e8203a")
    # arkada mor gölge hâlesi
    d.ellipse([6, 2, 58, 58], fill=renk("#3a1a5a", 140))
    # kara zırhlı omuzlar, kızıl şerit
    d.polygon([(2, 63), (10, 44), (54, 44), (62, 63)], fill=renk("#16101e"), outline=renk("#000000"))
    d.line([(10, 44), (32, 60), (54, 44)], fill=GU_KIZIL, width=2)
    d.polygon([(2, 50), (12, 40), (18, 50)], fill=renk("#2a2236"), outline=GU_KIZIL)
    d.polygon([(62, 50), (52, 40), (46, 50)], fill=renk("#2a2236"), outline=GU_KIZIL)
    # kapüşon ve metal yüz siperi
    d.polygon([(16, 14), (32, 4), (48, 14), (48, 44), (16, 44)], fill=renk("#1a1424"), outline=renk("#000000"))
    d.rectangle([21, 18, 43, 40], fill=renk("#5a5a6a"), outline=renk("#22222a"))
    d.line([(32, 18), (32, 40)], fill=renk("#3a3a46"))
    # göz yarığı: kızıl parıltı
    d.rectangle([22, 26, 42, 29], fill=renk("#0a0408"))
    d.line([(24, 27), (30, 28)], fill=GU_KIZIL_A, width=2)
    d.line([(34, 28), (40, 27)], fill=GU_KIZIL_A, width=2)
    # ağız ızgarası
    for x in range(25, 41, 3):
        d.line([(x, 34), (x, 38)], fill=renk("#2a2a34"))
    # omuzdan uzanan kol bıçağı
    d.polygon([(54, 46), (63, 30), (60, 46)], fill=GU_CELIK, outline=renk("#6a6a7a"))
    return im


# ---------------------------------------------------------------------------
# Kurt Avcı (kurt grisi / kan kızılı / deri kahvesi)
# ---------------------------------------------------------------------------
KA = ("#3a1a14", "#0e0604", "#e82838")
KA_KIZIL, KA_KIZIL_A, KA_GRI, KA_GRI_K, KA_DERI = renk("#c81828"), renk("#ff5a6a"), renk("#8a8a90"), renk("#4a4a52"), renk("#6a4428")


def pence_izi(d, x, y, boy, c=None):
    c = c or KA_KIZIL_A
    for k in range(3):
        d.line([(x + k * 4, y), (x + k * 4 + boy * 0.5, y + boy)], fill=c, width=2)


def canavarin_cenesi():
    im, d = zemin(32, *KA)
    d.chord([4, 4, 28, 22], start=180, end=360, fill=KA_GRI, outline=KA_GRI_K)
    d.chord([4, 12, 28, 30], start=0, end=180, fill=KA_GRI, outline=KA_GRI_K)
    d.rectangle([5, 13, 27, 21], fill=renk("#3a0408"))
    for x in range(7, 27, 4):
        d.polygon([(x, 13), (x + 2, 13), (x + 1, 17)], fill=renk("#ffffff"))
        d.polygon([(x + 1, 21), (x + 3, 21), (x + 2, 17)], fill=renk("#ffffff"))
    d.ellipse([20, 6, 24, 9], fill=KA_KIZIL_A)
    return im


def kan_avi():
    im, d = zemin(32, "#2a0a0a", "#080202", "#ff3040")
    for i, (x, y) in enumerate([(5, 27), (10, 22), (15, 19), (20, 14), (24, 9)]):
        d.ellipse([x - 2, y - 1, x + 2, y + 2], fill=renk("#c81828", 120 + i * 25))
    d.ellipse([16, 3, 30, 13], fill=renk("#1a0404"), outline=KA_KIZIL)
    d.ellipse([21, 5, 25, 11], fill=KA_KIZIL_A)
    d.line([(23, 5), (23, 11)], fill=renk("#000000"))
    return im


def ilkel_uluma():
    im, d = zemin(32, "#1a2230", "#04060a", "#a8c0e0")
    for i in range(3):
        d.arc([2 + i * 3, 2 + i * 3, 30 - i * 3, 30 - i * 3], start=200, end=340, fill=renk("#a8c0e0", 230 - i * 60), width=2)
    # yukarı bakan kurt başı silüeti
    d.polygon([(10, 30), (12, 20), (16, 12), (20, 8), (22, 12), (19, 15), (22, 22), (22, 30)], fill=KA_GRI, outline=KA_GRI_K)
    d.polygon([(12, 20), (11, 15), (14, 17)], fill=KA_GRI_K)
    d.point((18, 13), fill=KA_KIZIL_A)
    return im


def sonsuz_baski():
    im, d = zemin(32, "#3a0408", "#0a0002", "#ff2030")
    d.ellipse([4, 18, 28, 30], fill=renk("#5a0810", 200), outline=KA_KIZIL)
    pence_izi(d, 8, 3, 16)
    pence_izi(d, 13, 9, 14, c=renk("#ffffff"))
    return im


def kurt_avci_portre():
    im, d = portre_zemin("#3a1a14", "#0a0402", "#e82838")
    # deri omuz, kemik toka
    d.polygon([(2, 63), (10, 46), (54, 46), (62, 63)], fill=KA_DERI, outline=renk("#2a1608"))
    d.ellipse([28, 50, 36, 58], fill=renk("#e8dcc0"), outline=renk("#8a7a5a"))
    # yele
    d.polygon([(8, 50), (12, 22), (22, 10), (42, 10), (52, 22), (56, 50), (32, 44)], fill=renk("#5a5a62"), outline=renk("#2a2a30"))
    # kulaklar
    d.polygon([(16, 18), (18, 2), (26, 12)], fill=KA_GRI, outline=KA_GRI_K)
    d.polygon([(48, 18), (46, 2), (38, 12)], fill=KA_GRI, outline=KA_GRI_K)
    # yüz ve uzun burun
    d.rectangle([20, 14, 44, 36], fill=KA_GRI, outline=KA_GRI_K)
    d.rectangle([25, 30, 39, 44], fill=renk("#a8a8ae"), outline=KA_GRI_K)
    d.rectangle([29, 30, 35, 33], fill=renk("#1a1a1a"))
    # kızıl savaş boyası ve gözler
    d.line([(20, 22), (28, 26)], fill=KA_KIZIL, width=2)
    d.line([(44, 22), (36, 26)], fill=KA_KIZIL, width=2)
    d.rectangle([23, 23, 27, 26], fill=renk("#1a0404"))
    d.rectangle([37, 23, 41, 26], fill=renk("#1a0404"))
    d.rectangle([24, 24, 26, 25], fill=KA_KIZIL_A)
    d.rectangle([38, 24, 40, 25], fill=KA_KIZIL_A)
    # dişler
    for x in (26, 30, 34, 37):
        d.polygon([(x, 44), (x + 2, 44), (x + 1, 47)], fill=renk("#ffffff"))
    return im


# ---------------------------------------------------------------------------
# Kanlı Balta (çelik grisi / kan kızılı / kara zırh)
# ---------------------------------------------------------------------------
KB = ("#3a0a0c", "#0a0204", "#e02030")
KB_KIZIL, KB_KIZIL_A, KB_CELIK, KB_CELIK_K, KB_SAP = renk("#b81020"), renk("#ff4050"), renk("#c8ccd8"), renk("#6a7080"), renk("#4a2a18")


def balta(d, x, y, boy, aci, agiz=None):
    """Sap (x,y)'den aci yönünde boy kadar; ucunda geniş hilal ağız."""
    agiz = agiz or KB_CELIK
    ux, uy = x + math.cos(aci) * boy, y + math.sin(aci) * boy
    d.line([(x, y), (ux, uy)], fill=KB_SAP, width=3)
    nx, ny = -math.sin(aci), math.cos(aci)
    p1 = (ux + nx * 7, uy + ny * 7)
    p2 = (ux - nx * 3, uy - ny * 3)
    ax, ay = ux + math.cos(aci) * 2 + nx * 2, uy + math.sin(aci) * 2 + ny * 2
    d.polygon([p1, (ax + math.cos(aci) * 5, ay + math.sin(aci) * 5), p2, (ux - math.cos(aci) * 2, uy - math.sin(aci) * 2)],
              fill=agiz, outline=KB_CELIK_K)
    d.line([p1, (ax + math.cos(aci) * 5, ay + math.sin(aci) * 5)], fill=renk("#ffffff"), width=1)


def kiyim():
    im, d = zemin(32, *KB)
    d.ellipse([3, 3, 29, 29], outline=KB_KIZIL, width=3)
    d.ellipse([10, 10, 22, 22], outline=renk("#5a0810"), width=1)
    d.arc([3, 3, 29, 29], start=200, end=320, fill=KB_KIZIL_A, width=3)
    balta(d, 16, 16, 9, math.radians(-40))
    return im


def sakatlayan_vurus():
    im, d = zemin(32, "#2a0a0a", "#080202", "#ff3040")
    balta(d, 6, 26, 14, math.radians(-50))
    d.line([(14, 6), (28, 20)], fill=KB_KIZIL_A, width=2)
    d.line([(18, 4), (29, 15)], fill=renk("#ffffff", 200), width=1)
    for x, y in [(22, 24), (26, 27), (19, 28)]:
        d.ellipse([x - 1, y - 1, x + 1, y + 2], fill=KB_KIZIL)
    return im


def yakalama():
    im, d = zemin(32, "#1a1a22", "#060608", "#c8ccd8")
    d.pieslice([2, 2, 30, 30], start=-115, end=-65, fill=renk("#5a0810", 160), outline=KB_KIZIL)
    for y in (10, 16, 22):
        ok_ucu(d, 16, y + 4, math.radians(90), 5, KB_KIZIL_A)
    balta(d, 16, 29, 14, math.radians(-90))
    return im


def nox_giyotini():
    im, d = zemin(32, "#3a0408", "#0a0002", "#ff2030")
    d.rectangle([2, 26, 30, 30], fill=renk("#5a0810"))
    d.line([(4, 27), (12, 25), (16, 28), (24, 25), (28, 27)], fill=KB_KIZIL_A, width=1)
    balta(d, 25, 3, 18, math.radians(125), agiz=renk("#e8ecf4"))
    for i in range(3):
        d.line([(6 + i * 3, 4 + i * 2), (10 + i * 3, 14 + i * 2)], fill=renk("#ffffff", 120), width=1)
    return im


def kanli_balta_portre():
    im, d = portre_zemin("#3a0a0c", "#0a0204", "#e02030")
    # sırtındaki dev balta (omuzun arkasından yükselir)
    balta(d, 54, 48, 34, math.radians(-100), agiz=renk("#d8dce8"))
    # kara zırh omuzlar, kızıl pelerin
    d.polygon([(0, 63), (6, 44), (58, 44), (63, 63)], fill=renk("#7a1018"), outline=renk("#2a0408"))
    d.polygon([(2, 50), (14, 40), (22, 52)], fill=renk("#3a3a44"), outline=renk("#1a1a20"))
    d.polygon([(62, 50), (50, 40), (42, 52)], fill=renk("#3a3a44"), outline=renk("#1a1a20"))
    for x in (8, 13, 51, 56):
        d.polygon([(x, 44), (x + 2, 36), (x + 4, 44)], fill=KB_CELIK, outline=KB_CELIK_K)
    # baş: kare çene, kısa siyah saç, gri şakaklar
    d.rectangle([20, 12, 44, 40], fill=renk("#c89a7a"), outline=renk("#6a4a3a"))
    d.rectangle([20, 8, 44, 16], fill=renk("#1a1418"))
    d.rectangle([20, 14, 22, 26], fill=renk("#6a6a72"))
    d.rectangle([42, 14, 44, 26], fill=renk("#6a6a72"))
    # çatık kaşlar ve sert gözler
    d.line([(23, 21), (30, 23)], fill=renk("#1a1418"), width=2)
    d.line([(41, 21), (34, 23)], fill=renk("#1a1418"), width=2)
    d.rectangle([25, 24, 29, 26], fill=renk("#ffffff"))
    d.rectangle([35, 24, 39, 26], fill=renk("#ffffff"))
    d.rectangle([27, 24, 28, 26], fill=renk("#5a0810"))
    d.rectangle([36, 24, 37, 26], fill=renk("#5a0810"))
    # yara izi ve sakal gölgesi
    d.line([(38, 18), (41, 31)], fill=renk("#8a3a3a"), width=1)
    d.rectangle([24, 34, 40, 40], fill=renk("#8a6a5a"))
    d.line([(28, 35), (36, 35)], fill=renk("#4a2a22"), width=1)
    return im


# ---------------------------------------------------------------------------
# Peri Cadısı (mor / pembe / yaprak yeşili)
# ---------------------------------------------------------------------------
PC = ("#3a1a4a", "#120620", "#d080ff")
PC_MOR, PC_MOR_A, PC_PEMBE, PC_YESIL, PC_ALTIN = renk("#8a3ad8"), renk("#c890ff"), renk("#ff9ae0"), renk("#6ad050"), renk("#ffd860")


def peri(d, x, y, c=None):
    """Küçük kanatlı peri: mor gövde, iki açık kanat."""
    c = c or PC_MOR
    d.ellipse([x - 5, y - 5, x - 1, y + 1], fill=renk("#e8d8ff", 200))
    d.ellipse([x + 1, y - 5, x + 5, y + 1], fill=renk("#e8d8ff", 200))
    d.ellipse([x - 2, y - 2, x + 2, y + 3], fill=c, outline=renk("#4a1a7a"))
    d.point((x, y), fill=renk("#ffffff"))


def piriltili_mizrak():
    im, d = zemin(32, *PC)
    for i, c in enumerate([renk("#ff6060"), PC_ALTIN, PC_YESIL, renk("#60a0ff"), PC_MOR_A]):
        d.line([(3, 26 - i), (16, 13 - i)], fill=c, width=1)
    d.line([(10, 22), (26, 6)], fill=PC_ALTIN, width=3)
    d.polygon([(26, 3), (29, 6), (26, 9), (23, 6)], fill=renk("#ffffff"))
    peri(d, 8, 9)
    return im


def heves():
    im, d = zemin(32, "#3a1a3a", "#100410", "#ff9ae0")
    # hayvancık: yuvarlak tüy topu, uzun kulaklar
    d.ellipse([7, 13, 25, 29], fill=renk("#f8d8f0"), outline=renk("#c890b0"))
    d.ellipse([9, 3, 14, 16], fill=renk("#f8d8f0"), outline=renk("#c890b0"))
    d.ellipse([18, 3, 23, 16], fill=renk("#f8d8f0"), outline=renk("#c890b0"))
    d.rectangle([12, 19, 13, 21], fill=renk("#201028"))
    d.rectangle([19, 19, 20, 21], fill=renk("#201028"))
    d.point((16, 23), fill=PC_PEMBE)
    for x, y in [(4, 6), (28, 10), (27, 25)]:
        d.line([(x - 2, y), (x + 2, y)], fill=PC_ALTIN)
        d.line([(x, y - 2), (x, y + 2)], fill=PC_ALTIN)
    return im


def yardim_et_piril():
    im, d = zemin(32, "#2a1a4a", "#0a0618", "#c890ff")
    d.ellipse([5, 5, 27, 27], outline=PC_MOR_A, width=2)
    d.ellipse([8, 8, 24, 24], fill=renk("#c890ff", 70))
    d.arc([5, 5, 27, 27], start=200, end=260, fill=renk("#ffffff"), width=2)
    peri(d, 16, 16, c=renk("#b060ff"))
    return im


def vahsi_buyume():
    im, d = zemin(32, "#1a3a1a", "#041004", "#8af070")
    d.ellipse([3, 22, 29, 30], fill=renk("#2a6a20", 200), outline=PC_YESIL)
    # büyüyen dev silüet
    d.polygon([(10, 24), (11, 12), (14, 8), (18, 8), (21, 12), (22, 24)], fill=renk("#5a3a8a"), outline=renk("#2a1a4a"))
    d.ellipse([12, 2, 20, 10], fill=renk("#c89ad8"), outline=renk("#2a1a4a"))
    for x, y in [(4, 8), (28, 6), (6, 16), (26, 16)]:
        ok_ucu(d, x, y, math.radians(-90), 4, PC_YESIL)
    return im


def peri_cadisi_portre():
    im, d = portre_zemin("#3a1a4a", "#120620", "#d080ff")
    # mor elbise yakası, yaprak süs
    d.polygon([(2, 63), (12, 46), (52, 46), (62, 63)], fill=renk("#6a2ab0"), outline=renk("#2a0a4a"))
    d.polygon([(26, 48), (32, 56), (38, 48)], fill=PC_YESIL, outline=renk("#2a6a20"))
    # kocaman sivri cadı şapkası
    d.polygon([(10, 16), (54, 16), (40, 2), (30, 0)], fill=renk("#5a2a90"), outline=renk("#2a0a4a"))
    d.rectangle([6, 14, 58, 18], fill=renk("#4a1a80"), outline=renk("#2a0a4a"))
    d.ellipse([40, 6, 46, 12], fill=PC_ALTIN)
    # beyaz-lila saç
    d.polygon([(14, 18), (50, 18), (54, 44), (46, 38), (18, 38), (10, 44)], fill=renk("#e8e0f8"), outline=renk("#9a8ab8"))
    # yüz (açık mor ten)
    d.rectangle([20, 18, 44, 40], fill=renk("#c8a8e8"), outline=renk("#6a4a8a"))
    d.rectangle([20, 18, 44, 22], fill=renk("#e8e0f8"))
    # iri gözler
    d.rectangle([24, 25, 29, 30], fill=renk("#ffffff"))
    d.rectangle([35, 25, 40, 30], fill=renk("#ffffff"))
    d.rectangle([26, 26, 29, 30], fill=renk("#4a1a8a"))
    d.rectangle([37, 26, 40, 30], fill=renk("#4a1a8a"))
    d.point((26, 26), fill=renk("#ffffff"))
    d.point((37, 26), fill=renk("#ffffff"))
    d.rectangle([22, 32, 25, 33], fill=renk("#ff9ae0", 160))
    d.rectangle([39, 32, 42, 33], fill=renk("#ff9ae0", 160))
    d.line([(30, 36), (34, 36)], fill=renk("#6a2a6a"))
    # omzunda Pırıl
    peri(d, 54, 30)
    return im


# ---------------------------------------------------------------------------
# Şerif Nişancı (lacivert-mor üniforma, pirinç-altın)
# ---------------------------------------------------------------------------
SN = ("#1a2a4a", "#080c1a", "#d8b060")
SN_MOR, SN_ALTIN, SN_LACI, SN_KIZIL = renk("#7a50d8"), renk("#e8c060"), renk("#2a3a7a"), renk("#ff3a3a")


def tufek(d, x0, y0, x1, y1):
    """Uzun tüfek: koyu namlu, pirinç gövde."""
    d.line([(x0, y0), (x1, y1)], fill=renk("#3a3040"), width=3)
    mx, my = (x0 * 2 + x1) / 3, (y0 * 2 + y1) / 3
    d.line([(x0, y0), (mx, my)], fill=renk("#8a5a30"), width=4)
    d.line([(mx, my), (x1, y1)], fill=SN_ALTIN, width=1)


def baris_yapici():
    im, d = zemin(32, *SN)
    tufek(d, 3, 28, 18, 13)
    # delici şok mermisi: mor halkalar + altın iz
    d.line([(18, 13), (29, 2)], fill=SN_ALTIN, width=2)
    for r in (3, 5):
        d.ellipse([24 - r, 7 - r, 24 + r, 7 + r], outline=SN_MOR)
    d.ellipse([27, 1, 31, 5], fill=renk("#fff0b0"))
    return im


def kapan_ikon():
    im, d = zemin(32, "#2a2418", "#0c0a06", "#e0b050")
    d.ellipse([4, 14, 28, 28], fill=renk("#2a2030"), outline=SN_ALTIN, width=2)
    for i in range(8):
        a = math.pi * 2 * i / 8
        x, y = 16 + math.cos(a) * 11, 21 + math.sin(a) * 6
        d.polygon([(x, y), (16 + math.cos(a) * 6, 21 + math.sin(a) * 3.5 - 4), (16 + math.cos(a + 0.3) * 8, 21 + math.sin(a + 0.3) * 4.5)],
                  fill=renk("#e8d090"))
    d.ellipse([12, 4, 20, 12], outline=SN_MOR, width=2)
    return im


def kalibre_ag():
    im, d = zemin(32, "#1a2a3a", "#060a10", "#c8b890")
    # ağ: çapraz ipler
    for i in range(0, 5):
        d.line([(8 + i * 4, 4), (4 + i * 4, 20)], fill=renk("#d8c8a0"))
        d.line([(4, 6 + i * 3), (26, 4 + i * 3)], fill=renk("#d8c8a0"))
    # geri sıçrayan silüet + duman
    d.ellipse([20, 22, 30, 30], fill=renk("#8a8a90", 160))
    ok_ucu(d, 25, 18, math.radians(30), 6, SN_ALTIN)
    return im


def kozunu_oyna():
    im, d = zemin(32, "#2a0a12", "#0a0206", "#ff4a4a")
    d.ellipse([5, 5, 27, 27], outline=SN_KIZIL, width=2)
    d.ellipse([11, 11, 21, 21], outline=SN_KIZIL)
    d.line([(16, 2), (16, 10)], fill=SN_KIZIL, width=2)
    d.line([(16, 22), (16, 30)], fill=SN_KIZIL, width=2)
    d.line([(2, 16), (10, 16)], fill=SN_KIZIL, width=2)
    d.line([(22, 16), (30, 16)], fill=SN_KIZIL, width=2)
    d.ellipse([14, 14, 18, 18], fill=SN_ALTIN)
    return im


def serif_nisanci_portre():
    im, d = portre_zemin("#22325a", "#0a0e1c", "#d8b060")
    # lacivert ceket, pirinç düğmeler, mor yaka
    d.polygon([(2, 63), (12, 44), (52, 44), (62, 63)], fill=renk("#2a3a7a"), outline=renk("#101a3a"))
    d.polygon([(24, 44), (32, 54), (40, 44)], fill=renk("#7a50d8"))
    for y in (52, 58):
        d.ellipse([30, y, 34, y + 3], fill=SN_ALTIN)
    # uzun koyu saç
    d.polygon([(14, 12), (50, 12), (56, 50), (46, 42), (18, 42), (8, 50)], fill=renk("#3a2018"), outline=renk("#1a0a08"))
    # yüz
    d.rectangle([20, 18, 44, 40], fill=renk("#e8c0a0"), outline=renk("#8a5a40"))
    # gözler (mavi) + kararlı kaşlar
    d.rectangle([24, 26, 29, 29], fill=renk("#ffffff"))
    d.rectangle([35, 26, 40, 29], fill=renk("#ffffff"))
    d.rectangle([26, 26, 28, 29], fill=renk("#3a6ad8"))
    d.rectangle([37, 26, 39, 29], fill=renk("#3a6ad8"))
    d.line([(23, 23), (29, 24)], fill=renk("#3a2018"), width=2)
    d.line([(35, 24), (41, 23)], fill=renk("#3a2018"), width=2)
    d.line([(29, 35), (35, 35)], fill=renk("#a04040"))
    # mor silindir şapka + altın bant + nişan dürbünü
    d.rectangle([16, 2, 48, 14], fill=renk("#4a2a8a"), outline=renk("#1a0a3a"))
    d.rectangle([10, 13, 54, 17], fill=renk("#3a1a6a"), outline=renk("#1a0a3a"))
    d.rectangle([16, 10, 48, 12], fill=SN_ALTIN)
    d.ellipse([40, 4, 46, 10], fill=renk("#80c0ff"), outline=SN_ALTIN)
    # omuzda tüfek namlusu
    d.line([(46, 63), (62, 30)], fill=renk("#3a3040"), width=3)
    d.line([(52, 52), (62, 30)], fill=SN_ALTIN, width=1)
    return im


# ---------------------------------------------------------------------------
# Kör Keşiş (turuncu ejder ateşi, mavi ses dalgası, kırmızı göz bağı)
# ---------------------------------------------------------------------------
KK = ("#3a1a0a", "#100604", "#ff9a40")
KK_TURUNCU, KK_MAVI, KK_ALTIN, KK_KIZIL = renk("#ff8a30"), renk("#5ab0ff"), renk("#ffd060"), renk("#d02020")


def ses_dalgasi():
    im, d = zemin(32, "#0a1a3a", "#040814", "#5ab0ff")
    for i, r in enumerate((6, 10, 14)):
        d.arc([20 - r, 16 - r, 20 + r, 16 + r], start=-50, end=50, fill=karis(renk("#e8f6ff"), KK_MAVI, i / 2), width=2)
    # yumruk
    d.rectangle([3, 12, 10, 20], fill=renk("#e8b890"), outline=renk("#8a5a30"))
    d.line([(4, 15), (9, 15)], fill=renk("#8a5a30"))
    return im


def koruma_ikon():
    im, d = zemin(32, "#3a2a0a", "#100a02", "#ffd060")
    d.ellipse([6, 4, 26, 28], outline=KK_ALTIN, width=2)
    d.ellipse([9, 7, 23, 25], fill=renk("#ffd060", 60))
    # açık el
    d.rectangle([12, 12, 20, 22], fill=renk("#e8b890"), outline=renk("#8a5a30"))
    for x in (12, 14, 16, 18):
        d.rectangle([x, 7, x + 1, 12], fill=renk("#e8b890"))
    return im


def firtina():
    im, d = zemin(32, "#0a1a2a", "#020608", "#8ad0ff")
    d.ellipse([3, 18, 29, 30], outline=KK_MAVI, width=2)
    d.line([(16, 24), (8, 27)], fill=renk("#a8e0ff"))
    d.line([(16, 24), (25, 28)], fill=renk("#a8e0ff"))
    d.line([(16, 24), (20, 20)], fill=renk("#a8e0ff"))
    # yere inen yumruk
    d.rectangle([12, 4, 20, 14], fill=renk("#e8b890"), outline=renk("#8a5a30"))
    d.rectangle([12, 14, 20, 17], fill=KK_KIZIL)
    for x in (5, 27):
        ok_ucu(d, x, 12, math.radians(90), 4, KK_MAVI)
    return im


def ejder_ofkesi():
    im, d = zemin(32, "#4a1a04", "#120400", "#ff8a30")
    # alev ejderi: kıvrılan turuncu şerit
    pts = [(4, 26), (10, 20), (8, 14), (14, 9), (20, 12), (24, 6), (29, 4)]
    d.line(pts, fill=KK_TURUNCU, width=4)
    d.line(pts, fill=KK_ALTIN, width=1)
    d.polygon([(26, 2), (31, 6), (25, 8)], fill=KK_ALTIN)
    # tekme ayağı
    d.polygon([(2, 30), (12, 24), (14, 28), (4, 31)], fill=renk("#e8b890"), outline=renk("#8a5a30"))
    return im


def kor_kesis_portre():
    im, d = portre_zemin("#4a2010", "#140604", "#ff9a40")
    # çıplak omuzlar, turuncu kemer kuşağı
    d.polygon([(2, 63), (12, 44), (52, 44), (62, 63)], fill=renk("#d8a080"), outline=renk("#8a5a30"))
    d.rectangle([2, 58, 62, 63], fill=renk("#ff8a30"))
    # kazınmış baş
    d.ellipse([16, 6, 48, 42], fill=renk("#e0a888"), outline=renk("#8a5a30"))
    d.rectangle([20, 22, 44, 40], fill=renk("#e0a888"))
    # kızıl göz bağı, arkada uçuşan uçları
    d.rectangle([16, 22, 48, 28], fill=KK_KIZIL, outline=renk("#6a0a0a"))
    d.polygon([(48, 24), (60, 30), (58, 34), (47, 28)], fill=KK_KIZIL)
    d.polygon([(48, 26), (56, 38), (53, 40), (46, 28)], fill=renk("#a01818"))
    # kararlı ağız, burun gölgesi
    d.line([(31, 30), (31, 33)], fill=renk("#b07858"))
    d.line([(28, 37), (36, 37)], fill=renk("#7a3a28"))
    # alnında ejder dövmesi (turuncu)
    d.arc([26, 10, 38, 20], start=180, end=360, fill=KK_TURUNCU, width=2)
    d.point((32, 12), fill=KK_ALTIN)
    # yanda mavi ses halkası
    d.arc([2, 30, 18, 46], start=120, end=240, fill=KK_MAVI, width=2)
    return im


# ---------------------------------------------------------------------------
# Kor Kız (kor turuncusu, kıvılcım sarısı, mor elbise)
# ---------------------------------------------------------------------------
KZ = ("#4a1404", "#140400", "#ffa040")
KZ_ATES, KZ_SARI, KZ_KIZIL = renk("#ff6a10"), renk("#ffd040"), renk("#c01a0a")


def alev(d, x, y, boy, c1=None, c2=None):
    c1 = c1 or KZ_ATES
    c2 = c2 or KZ_SARI
    d.polygon([(x, y - boy), (x + boy * 0.55, y), (x, y + boy * 0.35), (x - boy * 0.55, y)], fill=c1)
    d.polygon([(x, y - boy * 0.5), (x + boy * 0.28, y + boy * 0.05), (x, y + boy * 0.25), (x - boy * 0.28, y + boy * 0.05)], fill=c2)


def parcala():
    im, d = zemin(32, *KZ)
    d.line([(4, 28), (18, 14)], fill=renk("#ff8a30", 160), width=4)
    d.ellipse([16, 4, 28, 16], fill=KZ_ATES, outline=KZ_KIZIL)
    d.ellipse([19, 7, 25, 13], fill=KZ_SARI)
    d.point((22, 10), fill=renk("#ffffff"))
    return im


def yak_ikon():
    im, d = zemin(32, "#3a1004", "#100200", "#ff8030")
    d.polygon([(3, 16), (29, 3), (29, 29)], fill=renk("#ff6a10", 140))
    for x, y, b in [(12, 16, 5), (20, 10, 6), (20, 22, 6), (26, 16, 6)]:
        alev(d, x, y, b)
    d.ellipse([1, 13, 7, 19], fill=renk("#e8b890"))
    return im


def erimis_kalkan():
    im, d = zemin(32, "#3a1a08", "#100602", "#ffb040")
    d.ellipse([5, 3, 27, 29], outline=KZ_ATES, width=2)
    d.ellipse([8, 6, 24, 26], outline=KZ_SARI)
    for a in range(0, 360, 60):
        r = math.radians(a)
        alev(d, 16 + math.cos(r) * 11, 17 + math.sin(r) * 12, 4)
    return im


def ayicik_cagir():
    im, d = zemin(32, "#4a1004", "#140200", "#ff6a10")
    # ateş ayısı: iri gövde, kulaklar, alevli sırt
    d.ellipse([5, 10, 27, 30], fill=renk("#c85a20"), outline=renk("#5a1a04"))
    d.ellipse([6, 7, 12, 13], fill=renk("#c85a20"), outline=renk("#5a1a04"))
    d.ellipse([20, 7, 26, 13], fill=renk("#c85a20"), outline=renk("#5a1a04"))
    d.rectangle([11, 17, 13, 19], fill=KZ_SARI)
    d.rectangle([19, 17, 21, 19], fill=KZ_SARI)
    d.ellipse([13, 21, 19, 26], fill=renk("#f0c090"))
    alev(d, 16, 6, 6)
    alev(d, 4, 22, 4)
    alev(d, 28, 22, 4)
    return im


def kor_kiz_portre():
    im, d = portre_zemin("#4a1a08", "#140602", "#ffa040")
    # mor elbise, beyaz yaka
    d.polygon([(4, 63), (14, 46), (50, 46), (60, 63)], fill=renk("#8a2a6a"), outline=renk("#3a0a2a"))
    d.polygon([(24, 46), (32, 52), (40, 46)], fill=renk("#f0e8e0"))
    # kızıl saç, iki yanda tokalı kısa örgü
    d.polygon([(12, 10), (52, 10), (54, 40), (10, 40)], fill=renk("#d0401a"), outline=renk("#6a1a0a"))
    d.ellipse([4, 30, 14, 42], fill=renk("#d0401a"), outline=renk("#6a1a0a"))
    d.ellipse([50, 30, 60, 42], fill=renk("#d0401a"), outline=renk("#6a1a0a"))
    d.rectangle([12, 26, 15, 30], fill=renk("#ffd040"))
    d.rectangle([49, 26, 52, 30], fill=renk("#ffd040"))
    # yüz (çocuksu, iri gözler)
    d.rectangle([18, 18, 46, 42], fill=renk("#f0c8a8"), outline=renk("#8a5a40"))
    d.rectangle([18, 18, 46, 23], fill=renk("#d0401a"))
    d.rectangle([22, 26, 28, 32], fill=renk("#ffffff"))
    d.rectangle([36, 26, 42, 32], fill=renk("#ffffff"))
    d.rectangle([24, 27, 28, 32], fill=renk("#3a8a3a"))
    d.rectangle([38, 27, 42, 32], fill=renk("#3a8a3a"))
    d.point((24, 27), fill=renk("#ffffff"))
    d.point((38, 27), fill=renk("#ffffff"))
    d.rectangle([20, 34, 23, 35], fill=renk("#ff8a8a", 160))
    d.rectangle([41, 34, 44, 35], fill=renk("#ff8a8a", 160))
    d.arc([28, 34, 36, 40], start=20, end=160, fill=renk("#8a2a2a"))
    # elinde alev
    alev(d, 56, 54, 7)
    return im


# ---------------------------------------------------------------------------
# Kara Melek (gece moru, ruh yeşili, siyah kanatlar)
# ---------------------------------------------------------------------------
KR = ("#2a0a3a", "#0a0210", "#9a50e8")
KR_MOR, KR_YESIL, KR_KOYU = renk("#8a30e8"), renk("#60ffb0"), renk("#1a0428")


def karanlik_bag():
    im, d = zemin(32, *KR)
    # zincir izi + mor küre
    for i in range(4):
        d.ellipse([3 + i * 4, 23 - i * 4, 7 + i * 4, 27 - i * 4], outline=renk("#b070ff"))
    d.ellipse([18, 4, 29, 15], fill=KR_MOR, outline=KR_YESIL)
    d.ellipse([21, 7, 26, 12], fill=KR_KOYU)
    return im


def iskence_golgesi():
    im, d = zemin(32, "#1a0828", "#06020a", "#8a30e8")
    d.ellipse([3, 15, 29, 29], fill=renk("#180428"), outline=KR_MOR, width=2)
    for x, y in [(10, 18), (18, 14), (23, 20), (13, 24)]:
        d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=KR_YESIL)
        d.line([(x, y - 3), (x, y - 7)], fill=renk("#60ffb0", 120))
    return im


def kara_kalkan():
    im, d = zemin(32, "#1a0a2a", "#050208", "#c090ff")
    d.ellipse([4, 3, 28, 29], fill=renk("#1a0428", 220), outline=renk("#b070ff"), width=2)
    d.arc([6, 5, 26, 27], start=200, end=270, fill=renk("#ffffff"), width=1)
    # içte kırık kanat simgesi
    d.polygon([(16, 10), (22, 14), (20, 22), (16, 18), (12, 22), (10, 14)], fill=KR_MOR)
    return im


def ruh_prangalari():
    im, d = zemin(32, "#2a0a3a", "#08020c", "#60ffb0")
    d.ellipse([12, 12, 20, 20], fill=KR_MOR, outline=KR_YESIL)
    for x, y in [(3, 4), (28, 6), (4, 28), (28, 27)]:
        d.line([(16, 16), (x, y)], fill=renk("#b070ff"), width=2)
        d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=KR_YESIL)
    return im


def kara_melek_portre():
    im, d = portre_zemin("#2a0a3a", "#0a0210", "#9a50e8")
    # arkada açık koyu kanatlar
    d.polygon([(0, 20), (14, 30), (16, 50), (0, 56)], fill=renk("#2a1040"), outline=renk("#6a30a8"))
    d.polygon([(64, 20), (50, 30), (48, 50), (64, 56)], fill=renk("#2a1040"), outline=renk("#6a30a8"))
    # mor elbise, yeşil taş
    d.polygon([(6, 63), (14, 46), (50, 46), (58, 63)], fill=renk("#4a1a6a"), outline=renk("#1a0428"))
    d.ellipse([29, 50, 35, 56], fill=KR_YESIL, outline=renk("#1a6a40"))
    # siyah uzun saç
    d.polygon([(14, 8), (50, 8), (54, 48), (44, 40), (20, 40), (10, 48)], fill=renk("#1a1020"), outline=renk("#000000"))
    # soluk mor ten
    d.rectangle([20, 16, 44, 40], fill=renk("#c8b0d8"), outline=renk("#5a3a6a"))
    d.rectangle([20, 16, 44, 20], fill=renk("#1a1020"))
    # yeşil parlayan gözler
    d.rectangle([24, 25, 29, 28], fill=renk("#1a0a1a"))
    d.rectangle([35, 25, 40, 28], fill=renk("#1a0a1a"))
    d.rectangle([25, 26, 28, 27], fill=KR_YESIL)
    d.rectangle([36, 26, 39, 27], fill=KR_YESIL)
    d.line([(29, 35), (35, 35)], fill=renk("#5a1a5a"))
    # alnında taç: mor sivri uçlar
    for x in (24, 32, 40):
        d.polygon([(x - 3, 16), (x, 9), (x + 3, 16)], fill=KR_MOR, outline=renk("#2a0a3a"))
    return im


# ---------------------------------------------------------------------------
# Buz Okçusu (koyu deniz mavisi kürk, buz mavisi, kemik beyazı)
# ---------------------------------------------------------------------------
BO = ("#0e2a3a", "#040c14", "#80d0ff")
BO_BUZ, BO_ACIK, BO_KOYU = renk("#80d0ff"), renk("#e0f6ff"), renk("#1a4a6a")


def yay(d, x0, y0, x1, y1, c=None):
    """Dikey yay (sol kenarı x0, ip x1)."""
    c = c or renk("#c8a070")
    d.arc([x0, y0, x0 + 2 * (x1 - x0), y1], start=90, end=270, fill=c, width=2)
    d.line([(x1, y0), (x1, y1)], fill=renk("#e8e8e8"))


def korucu_odagi():
    im, d = zemin(32, *BO)
    yay(d, 5, 4, 14, 28)
    # beş ok yan yana uçuyor
    for i, y in enumerate([8, 12, 16, 20, 24]):
        d.line([(12, y), (27, y)], fill=BO_ACIK)
        ok_ucu(d, 29, y, 0, 3, BO_BUZ)
    # hız halkaları
    d.arc([16, 2, 30, 30], start=-60, end=60, fill=renk("#80d0ff", 120))
    return im


def ok_yagmuru():
    im, d = zemin(32, *BO)
    for a in range(-40, 41, 16):
        r = math.radians(a - 90)
        x, y = 16 + math.cos(r) * 24, 29 + math.sin(r) * 24
        d.line([(16, 29), (x, y)], fill=BO_BUZ)
        ok_ucu(d, x, y, r, 4, BO_ACIK)
    d.ellipse([13, 26, 19, 31], fill=BO_KOYU, outline=BO_BUZ)
    return im


def sahin_atisi():
    im, d = zemin(32, "#103048", "#04101c", "#9ad8ff")
    # açık kanatlı ışık şahini
    d.polygon([(16, 13), (2, 8), (6, 15), (2, 18), (14, 19)], fill=renk("#9ad8ff"), outline=renk("#e0f6ff"))
    d.polygon([(16, 13), (30, 8), (26, 15), (30, 18), (18, 19)], fill=renk("#9ad8ff"), outline=renk("#e0f6ff"))
    d.ellipse([13, 11, 19, 21], fill=renk("#e0f6ff"))
    d.polygon([(14, 21), (18, 21), (16, 27)], fill=renk("#80d0ff"))
    d.point((15, 14), fill=renk("#0e2a3a"))
    d.point((17, 14), fill=renk("#0e2a3a"))
    # göz halkası
    d.arc([6, 22, 26, 31], start=180, end=360, fill=renk("#80d0ff", 150))
    return im


def kristal_ok():
    im, d = zemin(32, "#163a5a", "#040c18", "#e0f6ff")
    # çapraz dev kristal ok, buz izi
    for i in range(5):
        d.line([(3 + i, 28 - i), (7 + i, 24 - i)], fill=renk("#80d0ff", 60 + 30 * i))
    d.line([(6, 26), (22, 10)], fill=BO_BUZ, width=3)
    d.polygon([(20, 6), (29, 3), (26, 12), (22, 14), (18, 10)], fill=BO_ACIK, outline=BO_BUZ)
    d.line([(21, 11), (27, 5)], fill=renk("#ffffff"))
    for x, y in [(8, 8), (26, 22), (13, 4)]:
        d.point((x, y), fill=BO_ACIK)
        d.point((x - 1, y), fill=renk("#80d0ff", 150))
        d.point((x + 1, y), fill=renk("#80d0ff", 150))
    return im


def buz_okcusu_portre():
    im, d = portre_zemin("#0e2a3a", "#040c14", "#80d0ff")
    # kürk yakalı koyu deniz mavisi parka
    d.polygon([(4, 63), (12, 46), (52, 46), (60, 63)], fill=renk("#1a4a6a"), outline=renk("#081a28"))
    d.polygon([(10, 46), (54, 46), (50, 52), (14, 52)], fill=renk("#8a6a4a"))
    for x in range(12, 52, 4):
        d.line([(x, 46), (x + 2, 52)], fill=renk("#5a4028"))
    # kapüşon (kürk kenarlı)
    d.polygon([(10, 14), (32, 4), (54, 14), (56, 46), (8, 46)], fill=renk("#1a4a6a"), outline=renk("#081a28"))
    d.ellipse([14, 12, 50, 46], fill=renk("#8a6a4a"))
    # yüz, kısa siyah saç, buz mavisi gözler
    d.rectangle([20, 18, 44, 42], fill=renk("#e8c8a8"), outline=renk("#8a5a40"))
    d.polygon([(20, 18), (44, 18), (44, 22), (36, 24), (26, 22), (20, 25)], fill=renk("#1a1a22"))
    d.rectangle([24, 28, 29, 31], fill=renk("#ffffff"))
    d.rectangle([35, 28, 40, 31], fill=renk("#ffffff"))
    d.rectangle([26, 28, 29, 31], fill=renk("#3aa0e0"))
    d.rectangle([37, 28, 40, 31], fill=renk("#3aa0e0"))
    d.line([(28, 37), (36, 37)], fill=renk("#8a4a3a"))
    # yanakta buz deseni
    d.line([(21, 33), (24, 35)], fill=renk("#80d0ff"))
    d.line([(43, 33), (40, 35)], fill=renk("#80d0ff"))
    # omzunda yay ucu ve kristal
    d.line([(56, 20), (60, 63)], fill=renk("#c8a070"), width=2)
    d.polygon([(55, 16), (58, 10), (61, 16), (58, 20)], fill=BO_ACIK, outline=BO_BUZ)
    return im


# ---------------------------------------------------------------------------
# Alev Lordu (obsidyen kara, lav turuncusu, kor sarısı)
# ---------------------------------------------------------------------------
AL = ("#3a0c04", "#100200", "#ff7a20")
AL_LAV, AL_KOR, AL_KARA = renk("#ff6a10"), renk("#ffd060"), renk("#1a1210")


def kavurma():
    im, d = zemin(32, *AL)
    for i in range(6):
        d.line([(3 + i * 2, 24 - i), (12 + i * 2, 20 - i)], fill=renk("#ff6a10", 60 + 25 * i))
    d.ellipse([15, 7, 29, 21], fill=AL_LAV, outline=renk("#8a2004"))
    d.ellipse([19, 10, 26, 17], fill=AL_KOR)
    d.ellipse([21, 12, 24, 15], fill=renk("#ffffff"))
    return im


def alev_sutunu():
    im, d = zemin(32, "#2a0802", "#0c0200", "#ffa040")
    d.ellipse([4, 24, 28, 31], fill=renk("#3a1004"), outline=AL_LAV)
    alev(d, 16, 26, 22, AL_LAV, AL_KOR)
    alev(d, 9, 27, 9, AL_LAV, AL_KOR)
    alev(d, 23, 27, 9, AL_LAV, AL_KOR)
    return im


def yangin():
    im, d = zemin(32, *AL)
    # hedefte patlama, dört yana sıçrayan alev
    d.ellipse([10, 10, 22, 22], fill=AL_LAV, outline=AL_KOR)
    d.ellipse([13, 13, 19, 19], fill=AL_KOR)
    for a in range(0, 360, 45):
        r = math.radians(a)
        d.line([(16 + math.cos(r) * 8, 16 + math.sin(r) * 8), (16 + math.cos(r) * 14, 16 + math.sin(r) * 14)], fill=AL_LAV, width=2)
    return im


def alevler_firtinasi():
    im, d = zemin(32, "#4a1004", "#140200", "#ffd060")
    pts = [(4, 26), (12, 8), (20, 24), (28, 6)]
    for i in range(3):
        d.line([pts[i], pts[i + 1]], fill=renk("#ff8a30", 160), width=1)
    for x, y in pts:
        d.ellipse([x - 3, y - 3, x + 3, y + 3], fill=AL_LAV, outline=AL_KOR)
    d.ellipse([25, 3, 31, 9], fill=AL_KOR)
    return im


def alev_lordu_portre():
    im, d = portre_zemin("#3a0c04", "#0c0200", "#ff7a20")
    # obsidyen zırh, lav çatlakları
    d.polygon([(4, 63), (12, 46), (52, 46), (60, 63)], fill=AL_KARA, outline=renk("#000000"))
    for x0, y0, x1, y1 in [(16, 50, 22, 63), (40, 48, 46, 60), (28, 54, 34, 63)]:
        d.line([(x0, y0), (x1, y1)], fill=AL_LAV)
    # alev taç
    for x, h in [(18, 8), (25, 12), (32, 16), (39, 12), (46, 8)]:
        alev(d, x, 16, h, AL_LAV, AL_KOR)
    # taş yüz, lav çatlakları, kor gözler
    d.rectangle([18, 16, 46, 44], fill=renk("#2a2220"), outline=renk("#000000"))
    d.line([(22, 18), (26, 26), (24, 32)], fill=AL_LAV)
    d.line([(42, 20), (39, 28)], fill=AL_LAV)
    d.line([(30, 38), (34, 44)], fill=AL_LAV)
    d.rectangle([23, 27, 29, 30], fill=AL_KOR)
    d.rectangle([35, 27, 41, 30], fill=AL_KOR)
    d.rectangle([25, 28, 27, 29], fill=renk("#ffffff"))
    d.rectangle([37, 28, 39, 29], fill=renk("#ffffff"))
    d.line([(27, 37), (37, 37)], fill=AL_LAV, width=2)
    # omuzda alev
    alev(d, 8, 50, 8, AL_LAV, AL_KOR)
    alev(d, 56, 50, 8, AL_LAV, AL_KOR)
    return im


# ---------------------------------------------------------------------------
# Derin Dalgıç (bakır, yosun yeşili, derin deniz mavisi)
# ---------------------------------------------------------------------------
DD = ("#0a2a30", "#020a0e", "#40c0a0")
DD_BAKIR, DD_BAKIR_K, DD_YESIL, DD_CELIK = renk("#c87a3a"), renk("#6a3a14"), renk("#40e0a0"), renk("#8a96a0")


def capa(d, x, y, s, c=None):
    c = c or DD_CELIK
    d.line([(x, y - 9 * s), (x, y + 7 * s)], fill=c, width=max(1, int(2 * s)))
    d.line([(x - 4 * s, y - 6 * s), (x + 4 * s, y - 6 * s)], fill=c, width=max(1, int(2 * s)))
    d.ellipse([x - 2 * s, y - 12 * s, x + 2 * s, y - 8 * s], outline=c)
    d.arc([x - 8 * s, y - 2 * s, x + 8 * s, y + 9 * s], start=10, end=170, fill=c, width=max(1, int(2 * s)))


def tarama_halati():
    im, d = zemin(32, *DD)
    for i in range(5):
        d.ellipse([2 + i * 3, 26 - i * 3, 5 + i * 3, 29 - i * 3], outline=renk("#a0b0b8"))
    capa(d, 22, 13, 0.9)
    return im


def titanin_gazabi():
    im, d = zemin(32, "#0a3040", "#020c12", "#80e0ff")
    d.ellipse([4, 4, 28, 28], outline=renk("#40b8f0"), width=2)
    d.arc([7, 7, 25, 25], start=200, end=330, fill=renk("#e0f6ff"), width=1)
    capa(d, 16, 17, 0.7, DD_BAKIR)
    return im


def girdap():
    im, d = zemin(32, "#0a2a40", "#020a12", "#40b0f0")
    for r, c in [(13, "#2a80c0"), (9, "#40b0f0"), (5, "#a0f0ff")]:
        d.ellipse([16 - r, 18 - r // 2, 16 + r, 18 + r // 2], outline=renk(c), width=2)
    for x in (6, 16, 26):
        d.polygon([(x - 2, 14), (x, 6), (x + 2, 14)], fill=renk("#80e0ff"))
    return im


def derinlik_bombasi():
    im, d = zemin(32, "#0a2030", "#020610", "#40e0a0")
    # yerde ilerleyen çatlak, sonda gayzer
    d.line([(3, 27), (10, 25), (15, 27), (20, 24)], fill=renk("#40a0c0"), width=2)
    d.rectangle([2, 27, 29, 29], fill=renk("#2a1a10"))
    d.polygon([(19, 27), (23, 4), (27, 27)], fill=renk("#40b8f0"))
    d.polygon([(21, 27), (23, 9), (25, 27)], fill=renk("#e0f6ff"))
    for x, y in [(18, 10), (28, 8), (26, 16)]:
        d.ellipse([x - 1, y - 1, x + 1, y + 1], fill=renk("#a0f0ff"))
    return im


def derin_dalgic_portre():
    im, d = portre_zemin("#0a2a30", "#020a0e", "#40c0a0")
    # ağır bakır dalgıç gövdesi, midye kabukları
    d.polygon([(2, 63), (8, 44), (56, 44), (62, 63)], fill=renk("#4a5660"), outline=renk("#1a2028"))
    for x, y in [(12, 54), (46, 50), (52, 58)]:
        d.ellipse([x - 3, y - 2, x + 3, y + 2], fill=renk("#d8d0b0"), outline=renk("#6a6050"))
    # bakır kask: yuvarlak, cıvatalı
    d.ellipse([10, 4, 54, 48], fill=DD_BAKIR, outline=DD_BAKIR_K)
    d.arc([12, 6, 52, 46], start=200, end=260, fill=renk("#f0b070"), width=2)
    for a in range(0, 360, 45):
        r = math.radians(a)
        x, y = 32 + math.cos(r) * 19, 26 + math.sin(r) * 19
        d.ellipse([x - 1, y - 1, x + 1, y + 1], fill=DD_BAKIR_K)
    # tek büyük, yeşil parlayan cam
    d.ellipse([20, 14, 44, 38], fill=renk("#0a2a20"), outline=renk("#3a2a1a"), width=2)
    d.ellipse([25, 19, 39, 33], fill=renk("#20a070"))
    d.ellipse([29, 23, 35, 29], fill=DD_YESIL)
    d.point((28, 21), fill=renk("#e0fff0"))
    # yosun
    d.line([(14, 40), (12, 48)], fill=renk("#2a8a4a"), width=2)
    d.line([(50, 38), (53, 47)], fill=renk("#2a8a4a"), width=2)
    return im


def esya_ikonlari():
    """Eşya ikonları ayrı modülde (araclar/esya_ikonlari.py; 16x16, textures/gui/esya)."""
    import esya_ikonlari as ei
    veri, resimler = ei.uret()
    ei.kaydet(resimler)
    ei.onizleme(veri, resimler)


# ---------------------------------------------------------------------------
# Sancak Prensi (altın, kraliyet mavisi, gümüş)
# ---------------------------------------------------------------------------
SP = ("#1a2a5a", "#060a1c", "#ffd060")
SP_ALTIN, SP_ALTIN_K, SP_MAVI, SP_GUMUS = renk("#ffc840"), renk("#8a5a10"), renk("#2a5ae0"), renk("#d8e0ea")


def mizrak(d, x0, y0, x1, y1, c=None):
    c = c or SP_GUMUS
    d.line([(x0, y0), (x1, y1)], fill=renk("#8a6a3a"), width=2)
    a = math.atan2(y1 - y0, x1 - x0)
    ok_ucu(d, x1 + math.cos(a) * 5, y1 + math.sin(a) * 5, a, 8, c)


def ejder_darbesi():
    im, d = zemin(32, *SP)
    # ileri saplanan mızrak, ucunda altın ejder parıltısı
    for i, c in enumerate(["#ffe8a0", "#ffc840", "#c88a20"]):
        d.line([(6 + i, 26 - i), (20, 12)], fill=renk(c, 120), width=1)
    mizrak(d, 4, 28, 20, 12)
    d.polygon([(22, 6), (30, 4), (26, 10), (30, 14), (22, 12)], fill=SP_ALTIN, outline=SP_ALTIN_K)
    d.point((25, 8), fill=renk("#ff4020"))
    return im


def altin_kalkan():
    im, d = zemin(32, "#2a2a10", "#0a0a04", "#ffd060")
    d.ellipse([4, 8, 28, 30], outline=SP_ALTIN, width=2)
    d.arc([7, 11, 25, 27], start=200, end=330, fill=renk("#fff4d0"), width=1)
    # ortada kalkan arması
    d.polygon([(11, 10), (21, 10), (21, 18), (16, 24), (11, 18)], fill=SP_MAVI, outline=SP_ALTIN)
    d.line([(16, 11), (16, 21)], fill=SP_ALTIN)
    d.line([(12, 15), (20, 15)], fill=SP_ALTIN)
    return im


def sancak_ikon():
    im, d = zemin(32, *SP)
    d.line([(10, 4), (10, 29)], fill=SP_ALTIN, width=2)
    d.ellipse([8, 2, 12, 6], fill=renk("#fff0b0"))
    d.polygon([(11, 6), (27, 8), (23, 13), (27, 18), (11, 17)], fill=SP_MAVI, outline=renk("#14307a"))
    d.polygon([(15, 9), (20, 10), (17, 14)], fill=SP_ALTIN)
    d.ellipse([4, 26, 16, 30], outline=renk("#ffd060", 160))
    return im


def kiyamet():
    im, d = zemin(32, "#2a1a10", "#0a0604", "#ffc840")
    # kaya halkası
    for i in range(10):
        a = math.radians(i * 36)
        x, y = 16 + math.cos(a) * 11, 19 + math.sin(a) * 7
        d.polygon([(x - 3, y + 3), (x - 1, y - 4), (x + 2, y - 3), (x + 3, y + 3)], fill=renk("#d8d0c0"), outline=renk("#6a5a48"))
    # ortada inen mızrak ve altın şok
    d.ellipse([10, 16, 22, 22], outline=SP_ALTIN, width=1)
    d.line([(16, 2), (16, 19)], fill=SP_GUMUS, width=2)
    ok_ucu(d, 16, 21, math.pi / 2, 6, SP_ALTIN)
    return im


def sancak_prensi_portre():
    im, d = portre_zemin("#1a2a5a", "#060a1c", "#ffd060")
    # mavi pelerin, altın omuzluklar
    d.polygon([(2, 63), (8, 46), (56, 46), (62, 63)], fill=renk("#1a3a9a"), outline=renk("#0a1a4a"))
    d.ellipse([2, 40, 20, 54], fill=SP_ALTIN, outline=SP_ALTIN_K)
    d.ellipse([44, 40, 62, 54], fill=SP_ALTIN, outline=SP_ALTIN_K)
    d.polygon([(24, 46), (32, 60), (40, 46)], fill=SP_GUMUS, outline=renk("#8a96a0"))
    # yüz
    d.rectangle([20, 18, 44, 42], fill=renk("#e8c0a0"), outline=renk("#8a5a40"))
    d.rectangle([24, 28, 29, 31], fill=renk("#ffffff"))
    d.rectangle([35, 28, 40, 31], fill=renk("#ffffff"))
    d.rectangle([26, 28, 29, 31], fill=renk("#4a3a2a"))
    d.rectangle([37, 28, 40, 31], fill=renk("#4a3a2a"))
    d.line([(24, 26), (29, 25)], fill=renk("#3a2a1a"), width=2)
    d.line([(35, 25), (40, 26)], fill=renk("#3a2a1a"), width=2)
    d.line([(28, 37), (36, 37)], fill=renk("#8a4a3a"))
    # altın miğfer: alın bandı, yanaklıklar, tepede mavi tüy
    d.polygon([(16, 22), (18, 10), (32, 4), (46, 10), (48, 22), (44, 22), (42, 14), (22, 14), (20, 22)],
              fill=SP_ALTIN, outline=SP_ALTIN_K)
    d.rectangle([16, 22, 20, 38], fill=SP_ALTIN, outline=SP_ALTIN_K)
    d.rectangle([44, 22, 48, 38], fill=SP_ALTIN, outline=SP_ALTIN_K)
    d.polygon([(30, 4), (36, 0), (44, 2), (38, 6)], fill=SP_MAVI)
    d.ellipse([29, 8, 35, 13], fill=renk("#2a5ae0"), outline=SP_ALTIN_K)
    # omzunda mızrak
    d.line([(58, 8), (52, 63)], fill=renk("#8a6a3a"), width=2)
    d.polygon([(56, 0), (61, 8), (55, 9)], fill=SP_GUMUS)
    return im


# ---------------------------------------------------------------------------
# Kurmalı Bebek (pirinç, porselen, elektrik mavisi)
# ---------------------------------------------------------------------------
KUR = ("#102040", "#040812", "#60c0ff")
KUR_PIRINC, KUR_PIRINC_K, KUR_MAVI, KUR_PORSELEN = renk("#d0a858"), renk("#6a4a1a"), renk("#50b8ff"), renk("#f0e8e0")


def top(d, x, y, r):
    d.ellipse([x - r, y - r, x + r, y + r], fill=KUR_PIRINC, outline=KUR_PIRINC_K)
    d.ellipse([x - r * 0.55, y - r * 0.55, x + r * 0.55, y + r * 0.55], fill=renk("#1a2a4a"), outline=KUR_PIRINC_K)
    d.ellipse([x - r * 0.3, y - r * 0.3, x + r * 0.3, y + r * 0.3], fill=KUR_MAVI)
    d.point((int(x - r * 0.5), int(y - r * 0.6)), fill=renk("#fff4d0"))


def komut_saldiri():
    im, d = zemin(32, *KUR)
    for i in range(4):
        d.line([(3 + i * 3, 27 - i), (14 + i * 2, 18)], fill=renk("#40a8ff", 90 + i * 40))
    top(d, 20, 14, 7)
    d.ellipse([22, 20, 30, 28], outline=renk("#ff6040"))
    return im


def komut_ahenk():
    im, d = zemin(32, "#0a1a40", "#020610", "#80d0ff")
    d.ellipse([3, 3, 29, 29], outline=renk("#40a8ff"), width=2)
    for i in range(6):
        a = math.radians(i * 60 + 15)
        x0, y0 = 16 + math.cos(a) * 8, 16 + math.sin(a) * 8
        x1, y1 = 16 + math.cos(a + 0.3) * 11, 16 + math.sin(a + 0.3) * 11
        x2, y2 = 16 + math.cos(a) * 13, 16 + math.sin(a) * 13
        d.line([(x0, y0), (x1, y1), (x2, y2)], fill=renk("#c0eaff"))
    top(d, 16, 16, 6)
    return im


def komut_koruma():
    im, d = zemin(32, "#102a40", "#040a12", "#60c0ff")
    d.polygon([(6, 8), (16, 4), (26, 8), (24, 20), (16, 28), (8, 20)], fill=renk("#2a6ab0", 160), outline=KUR_MAVI)
    d.polygon([(10, 10), (16, 7), (22, 10)], fill=renk("#a0e0ff", 160))
    top(d, 23, 9, 5)
    return im


def komut_sok():
    im, d = zemin(32, "#0a1a40", "#020610", "#ffffff")
    for r, c in [(14, "#2a80ff"), (10, "#60c0ff"), (6, "#c0eaff")]:
        d.ellipse([16 - r, 16 - r, 16 + r, 16 + r], outline=renk(c), width=1)
    for i in range(8):
        a = math.radians(i * 45)
        x, y = 16 + math.cos(a) * 14, 16 + math.sin(a) * 14
        ok_ucu(d, 16 + math.cos(a) * 9, 16 + math.sin(a) * 9, a + math.pi, 4, renk("#e0f4ff"))
    top(d, 16, 16, 4)
    return im


def kurmali_bebek_portre():
    im, d = portre_zemin("#102040", "#040812", "#60c0ff")
    # pirinç gövde, dişli göğüs
    d.polygon([(6, 63), (12, 48), (52, 48), (58, 63)], fill=KUR_PIRINC, outline=KUR_PIRINC_K)
    d.ellipse([26, 50, 38, 62], outline=KUR_PIRINC_K, width=2)
    d.ellipse([30, 54, 34, 58], fill=KUR_MAVI)
    # boyun eklemi
    d.rectangle([28, 42, 36, 48], fill=renk("#8a6a3a"))
    # porselen yüz
    d.ellipse([18, 14, 46, 44], fill=KUR_PORSELEN, outline=renk("#a09080"))
    # kısa düz pirinç saç (küt kesim)
    d.polygon([(14, 30), (16, 10), (32, 4), (48, 10), (50, 30), (46, 30), (44, 18), (20, 18), (18, 30)],
              fill=renk("#e8c070"), outline=KUR_PIRINC_K)
    d.rectangle([20, 16, 44, 20], fill=renk("#e8c070"))
    # mavi parlayan iri gözler
    d.ellipse([22, 24, 30, 32], fill=renk("#ffffff"), outline=renk("#5a4a3a"))
    d.ellipse([34, 24, 42, 32], fill=renk("#ffffff"), outline=renk("#5a4a3a"))
    d.ellipse([24, 26, 29, 31], fill=KUR_MAVI)
    d.ellipse([36, 26, 41, 31], fill=KUR_MAVI)
    d.point((25, 27), fill=renk("#ffffff"))
    d.point((37, 27), fill=renk("#ffffff"))
    # eklem çizgileri ve küçük ağız
    d.line([(20, 34), (23, 40)], fill=renk("#b8a898"))
    d.line([(44, 34), (41, 40)], fill=renk("#b8a898"))
    d.line([(30, 38), (34, 38)], fill=renk("#c06060"))
    # sırtta kurma anahtarı, yanda top
    d.ellipse([52, 34, 60, 42], outline=KUR_PIRINC, width=2)
    d.line([(52, 44), (56, 42)], fill=KUR_PIRINC, width=2)
    top(d, 9, 12, 6)
    return im


# ---------------------------------------------------------------------------
# Koca Yürek (buz mavisi, deri kahvesi, kızıl bıyık)
# ---------------------------------------------------------------------------
KY = ("#14304a", "#040c16", "#a0e0ff")
KY_BUZ, KY_BUZ_K, KY_DERI, KY_BIYIK = renk("#b8ecff"), renk("#3a80b0"), renk("#7a4a2a"), renk("#e8e0d0")


def kapi_kalkani(d, x0, y0, x1, y1):
    d.rectangle([x0, y0, x1, y1], fill=renk("#8a6a48"), outline=renk("#3a2a1a"))
    d.rectangle([x0 + 2, y0 + 2, x1 - 2, y1 - 2], outline=renk("#c8a878"))
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    r = min(x1 - x0, y1 - y0) / 4
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=renk("#d8d0c0"), width=2)
    d.line([(cx - r, cy), (cx + r, cy)], fill=renk("#d8d0c0"))
    d.line([(cx, cy - r), (cx, cy + r)], fill=renk("#d8d0c0"))


def kis_isirigi():
    im, d = zemin(32, *KY)
    for i in range(4):
        d.line([(3 + i * 2, 28 - i * 2), (14, 18)], fill=renk("#c0f0ff", 70 + i * 40))
    d.polygon([(14, 12), (22, 6), (29, 12), (26, 22), (16, 22)], fill=KY_BUZ, outline=KY_BUZ_K)
    d.polygon([(18, 12), (22, 8), (26, 12), (22, 16)], fill=renk("#ffffff"))
    return im


def arkamda_dur():
    im, d = zemin(32, "#1a2a3a", "#060a10", "#a0e0ff")
    # arkada küçük dost silueti, önde kalkan
    d.ellipse([20, 6, 26, 12], fill=renk("#80c0f0"))
    d.rectangle([20, 12, 26, 22], fill=renk("#80c0f0"))
    kapi_kalkani(d, 4, 8, 18, 28)
    ok_ucu(d, 28, 26, 0, 5, KY_BUZ)
    d.line([(20, 26), (27, 26)], fill=KY_BUZ)
    return im


def kirilmaz():
    im, d = zemin(32, "#1a2430", "#06080c", "#e0f6ff")
    kapi_kalkani(d, 7, 4, 25, 28)
    # önden çarpan oklar kırılıyor
    for y in (8, 16, 24):
        d.line([(28, y), (30, y)], fill=renk("#ff8060"))
        d.point((27, y - 1), fill=renk("#ffffff"))
        d.point((27, y + 1), fill=renk("#ffffff"))
    d.arc([3, 0, 29, 32], start=-60, end=60, fill=renk("#a0e0ff"), width=1)
    return im


def buzul_yarigi():
    im, d = zemin(32, "#102438", "#040a12", "#b8ecff")
    d.line([(2, 28), (30, 20)], fill=renk("#1a3a5a"), width=3)
    for i, h in enumerate([6, 10, 14, 11, 16, 12]):
        x = 4 + i * 5
        y = 28 - i * 1.5
        d.polygon([(x - 2, y), (x, y - h), (x + 2, y)], fill=KY_BUZ if i % 2 else renk("#ffffff"), outline=KY_BUZ_K)
    return im


def koca_yurek_portre():
    im, d = portre_zemin("#14304a", "#040c16", "#a0e0ff")
    # kalın kürklü omuzlar, deri kayış
    d.polygon([(0, 63), (4, 44), (60, 44), (63, 63)], fill=renk("#5a7a9a"), outline=renk("#1a2a3a"))
    d.polygon([(2, 44), (62, 44), (58, 50), (6, 50)], fill=renk("#d8d0c0"))
    d.line([(14, 50), (40, 63)], fill=KY_DERI, width=3)
    # geniş yüz, kızarmış yanaklar
    d.rectangle([16, 14, 48, 44], fill=renk("#f0c0a0"), outline=renk("#8a5a40"))
    d.ellipse([16, 30, 24, 36], fill=renk("#f09080"))
    d.ellipse([40, 30, 48, 36], fill=renk("#f09080"))
    # kel tepe, arkada beyaz örgü
    d.rectangle([16, 10, 48, 16], fill=renk("#f0c0a0"), outline=renk("#8a5a40"))
    d.line([(48, 18), (54, 30), (52, 40)], fill=KY_BIYIK, width=3)
    # kalın kaşlar, güler gözler
    d.rectangle([20, 20, 29, 23], fill=KY_BIYIK)
    d.rectangle([35, 20, 44, 23], fill=KY_BIYIK)
    d.arc([22, 24, 29, 30], start=200, end=340, fill=renk("#3a2a1a"), width=2)
    d.arc([35, 24, 42, 30], start=200, end=340, fill=renk("#3a2a1a"), width=2)
    # dev bıyık
    d.polygon([(10, 40), (20, 34), (32, 36), (44, 34), (54, 40), (46, 42), (32, 39), (18, 42)], fill=KY_BIYIK,
              outline=renk("#a09888"))
    d.ellipse([28, 30, 36, 37], fill=renk("#e0a080"))
    # arkada kapı kalkanının köşesi
    kapi_kalkani(d, 50, 2, 63, 26)
    return im


# ---------------------------------------------------------------------------
# Parti 12: Kum Bilgesi (kum altını / mor ruh), Doymaz Canavar (arduvaz / kemik / kehribar), Deli Hekim (zehir yeşili)
# ---------------------------------------------------------------------------
KUM = ("#5a4220", "#1a1006", "#e8c070")
KUM_A = renk("#e8c070")
KUM_K = renk("#8a6a30")
RUH = renk("#a060ff")
RUH_A = renk("#d8b8ff")


def asa(d, x1, y1, x2, y2):
    d.line([(x1, y1), (x2, y2)], fill=renk("#6a4a28"), width=3)
    d.line([(x1, y1), (x2, y2)], fill=renk("#a07a48"), width=1)
    d.ellipse([x2 - 4, y2 - 4, x2 + 4, y2 + 4], fill=RUH, outline=RUH_A)
    d.point((x2 - 1, y2 - 1), fill=renk("#ffffff"))


def emici_darbe():
    im, d = zemin(32, *KUM)
    asa(d, 5, 28, 20, 9)
    # emilen ruhlar asanın ucuna akar
    for i, (x, y) in enumerate(((28, 4), (29, 14), (24, 22))):
        d.line([(x, y), (21, 10)], fill=renk("#c090ff", 90 + i * 40))
        d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=RUH_A)
    return im


def soldurma():
    im, d = zemin(32, "#3a3020", "#100c06", "#c0a070")
    # kuruyan çiçek + aşağı sarmal
    d.line([(16, 28), (16, 14)], fill=renk("#6a5a30"), width=2)
    for a in range(0, 360, 72):
        x = 16 + math.cos(math.radians(a)) * 6
        y = 11 + math.sin(math.radians(a)) * 6
        d.ellipse([x - 3, y - 2, x + 3, y + 2], fill=renk("#8a7a50"))
    d.ellipse([13, 8, 19, 14], fill=renk("#5a4a28"))
    d.arc([4, 4, 28, 28], start=200, end=520, fill=RUH, width=2)
    ok_ucu(d, 6, 22, math.radians(100), 5, RUH)
    return im


def ruh_atesi():
    im, d = zemin(32, "#20184a", "#080614", "#8a7aff")
    d.ellipse([3, 20, 29, 30], fill=renk("#2a1a6a"), outline=renk("#6a60ff"))
    for x, h in ((9, 12), (16, 18), (23, 13)):
        d.polygon([(x - 4, 26), (x, 26 - h), (x + 4, 26)], fill=renk("#5a7aff"))
        d.polygon([(x - 2, 26), (x, 26 - h + 5), (x + 2, 26)], fill=renk("#c0e0ff"))
    return im


def kumlarin_ofkesi():
    im, d = zemin(32, *KUM)
    # dev siluet + çevresinde kum girdabı
    d.arc([2, 4, 30, 30], start=0, end=300, fill=KUM_A, width=2)
    d.arc([6, 8, 26, 26], start=120, end=420, fill=KUM_K, width=2)
    d.polygon([(12, 28), (12, 14), (16, 8), (20, 14), (20, 28)], fill=renk("#3a2a12"))
    d.ellipse([13, 9, 19, 15], fill=renk("#3a2a12"))
    d.point((15, 12), fill=RUH_A)
    d.point((17, 12), fill=RUH_A)
    return im


DC = ("#2a2a3a", "#0a0a12", "#c8b8e8")
KEMIK = renk("#ece4d4")
KEHRIBAR = renk("#ffb040")


def yarilma():
    im, d = zemin(32, *DC)
    d.line([(2, 24), (10, 22), (14, 26), (20, 21), (30, 23)], fill=renk("#140a1a"), width=2)
    for x, h in ((8, 10), (14, 15), (20, 12), (25, 8)):
        d.polygon([(x - 2, 24), (x, 24 - h), (x + 2, 24)], fill=KEMIK, outline=renk("#9a40e0"))
    return im


def vahsi_ciglik():
    im, d = zemin(32, *DC)
    d.polygon([(4, 16), (30, 4), (30, 28)], fill=renk("#5a2a8a", 140))
    for r in (8, 14, 20):
        d.arc([4 - r, 16 - r, 4 + r, 16 + r], start=-25, end=25, fill=renk("#d0a0ff"), width=2)
    d.ellipse([1, 12, 8, 20], fill=renk("#140a1a"), outline=KEHRIBAR)
    return im


def keskin_dikenler():
    im, d = zemin(32, *DC)
    for i in range(5):
        x = 5 + i * 5
        d.polygon([(x - 2, 28), (x + 1, 28 - 8 - i * 3), (x + 3, 28)], fill=KEMIK, outline=renk("#9a40e0"))
    ok_ucu(d, 29, 8, math.radians(-40), 5, KEHRIBAR)
    return im


def ziyafet():
    im, d = zemin(32, "#3a1a2a", "#100408", "#ffb040")
    # kocaman çene
    d.pieslice([2, 2, 30, 30], start=200, end=340, fill=renk("#2a0a1a"), outline=KEMIK)
    d.pieslice([2, 6, 30, 34], start=20, end=160, fill=renk("#2a0a1a"), outline=KEMIK)
    for x in range(7, 27, 4):
        d.polygon([(x, 11), (x + 2, 16), (x + 4, 11)], fill=KEMIK)
        d.polygon([(x, 25), (x + 2, 20), (x + 4, 25)], fill=KEMIK)
    return im


DH = ("#1a3a1a", "#061006", "#80ff50")
ZEHIR = renk("#70e040")


def mikroplu_testere():
    im, d = zemin(32, *DH)
    d.ellipse([6, 6, 24, 24], fill=renk("#9a8a7a"), outline=renk("#4a3a2a"))
    for a in range(0, 360, 30):
        x = 15 + math.cos(math.radians(a)) * 10
        y = 15 + math.sin(math.radians(a)) * 10
        d.point((x, y), fill=renk("#e0d0c0"))
    d.ellipse([12, 12, 18, 18], fill=renk("#4a3a2a"))
    # dişlerden damlayan zehir
    for x, y in ((9, 25), (15, 27), (21, 25)):
        d.ellipse([x - 1, y, x + 1, y + 3], fill=ZEHIR)
    return im


def kalp_soku():
    im, d = zemin(32, "#1a2a3a", "#060a10", "#80e8ff")
    # kalp + şimşek
    d.polygon([(16, 26), (5, 14), (8, 7), (13, 7), (16, 11), (19, 7), (24, 7), (27, 14)], fill=renk("#e04050"))
    d.line([(18, 4), (13, 14), (19, 14), (12, 28)], fill=renk("#c0ffff"), width=2)
    return im


def kunt_darbe():
    im, d = zemin(32, *DH)
    # iri kemik sopa
    d.line([(6, 26), (22, 10)], fill=KEMIK, width=5)
    d.ellipse([18, 4, 26, 12], fill=KEMIK, outline=renk("#8a7a6a"))
    d.ellipse([22, 8, 30, 16], fill=KEMIK, outline=renk("#8a7a6a"))
    for i in range(3):
        d.line([(4 + i * 3, 10 + i), (8 + i * 3, 6 + i)], fill=ZEHIR)
    return im


def azami_doz():
    im, d = zemin(32, *DH)
    # iksir şişesi + yukarı ok
    d.rectangle([13, 4, 19, 9], fill=renk("#8a6a4a"))
    d.ellipse([7, 9, 25, 29], fill=renk("#2a6a1a"), outline=renk("#c0ffa0"))
    d.ellipse([10, 15, 22, 27], fill=ZEHIR)
    d.ellipse([12, 17, 15, 20], fill=renk("#e0ffd0"))
    ok_ucu(d, 27, 5, math.radians(-90), 5, renk("#ffffff"))
    d.line([(27, 6), (27, 14)], fill=renk("#ffffff"))
    return im


def kum_bilgesi_portre():
    im, d = portre_zemin("#6a4a20", "#1a1006", "#e8c070")
    # kum rengi cüppe, omuzlarda altın işleme
    d.polygon([(0, 63), (6, 44), (58, 44), (63, 63)], fill=renk("#c8a060"), outline=renk("#5a3a18"))
    d.line([(6, 46), (58, 46)], fill=KUM_A, width=2)
    # başlık (kukuleta)
    d.polygon([(10, 46), (12, 10), (32, 2), (52, 10), (54, 46)], fill=renk("#a07a40"), outline=renk("#4a3018"))
    # yüz: yaşlı, koyu ten
    d.rectangle([20, 16, 44, 38], fill=renk("#a8784a"), outline=renk("#4a3018"))
    # kalın beyaz kaşlar, mor parlayan gözler
    d.rectangle([22, 20, 30, 22], fill=renk("#f0ece0"))
    d.rectangle([34, 20, 42, 22], fill=renk("#f0ece0"))
    d.rectangle([24, 24, 28, 27], fill=RUH_A)
    d.rectangle([36, 24, 40, 27], fill=RUH_A)
    # uzun beyaz sakal
    d.polygon([(20, 32), (44, 32), (40, 54), (32, 60), (24, 54)], fill=renk("#f0ece0"), outline=renk("#a8a090"))
    d.line([(32, 36), (32, 56)], fill=renk("#d0c8b8"))
    # alında altın taç bandı + mor taş
    d.rectangle([20, 14, 44, 16], fill=KUM_A)
    d.ellipse([30, 11, 34, 15], fill=RUH)
    # yanda asa
    asa(d, 58, 62, 58, 10)
    return im


def doymaz_canavar_portre():
    im, d = portre_zemin("#2a2a3a", "#060610", "#c8b8e8")
    # kambur sırt ve dikenler
    for x in (6, 14, 50, 58):
        d.polygon([(x - 4, 30), (x, 4 + (x % 7)), (x + 4, 30)], fill=KEMIK, outline=renk("#6a5a8a"))
    d.polygon([(0, 63), (2, 34), (62, 34), (63, 63)], fill=renk("#3a3a50"), outline=renk("#14141e"))
    # iri baş
    d.rectangle([12, 14, 52, 46], fill=renk("#4a4a62"), outline=renk("#14141e"))
    # kehribar gözler (dört)
    for x, y in ((18, 20), (26, 18), (38, 18), (46, 20)):
        d.rectangle([x - 2, y - 2, x + 2, y + 1], fill=KEHRIBAR)
    # göğse kadar açılan ağız, kemik dişler
    d.rectangle([16, 28, 48, 50], fill=renk("#1a0610"))
    d.rectangle([18, 32, 46, 48], fill=renk("#5a1020"))
    for x in range(17, 47, 5):
        d.polygon([(x, 28), (x + 2, 34), (x + 4, 28)], fill=KEMIK)
        d.polygon([(x, 50), (x + 2, 44), (x + 4, 50)], fill=KEMIK)
    return im


def deli_hekim_portre():
    im, d = portre_zemin("#1a3a1a", "#040c04", "#80ff50")
    # lekeli beyaz önlük, omuzlarda yeşil iksir tüpleri
    d.polygon([(0, 63), (2, 44), (62, 44), (63, 63)], fill=renk("#e0ddd0"), outline=renk("#5a5a4a"))
    for x, y in ((14, 52), (40, 56), (26, 60)):
        d.ellipse([x - 3, y - 2, x + 3, y + 2], fill=renk("#8a9a50"))
    for x in (4, 52):
        d.rectangle([x, 36, x + 7, 50], fill=renk("#2a5a1a"), outline=renk("#c0ffa0"))
        d.rectangle([x + 2, 40, x + 5, 48], fill=ZEHIR)
    # kel, iri, solgun zeytin tenli kafa
    d.rectangle([16, 8, 48, 44], fill=renk("#a8b08a"), outline=renk("#4a503a"))
    # alında dikiş izi
    d.line([(22, 12), (36, 16)], fill=renk("#5a3a3a"))
    for x in range(23, 36, 3):
        d.line([(x, 12), (x + 1, 16)], fill=renk("#5a3a3a"))
    # gözlük (biri büyük), çılgın gözler
    d.ellipse([18, 18, 30, 30], fill=renk("#d0ffd0"), outline=renk("#3a3a2a"), width=2)
    d.ellipse([34, 20, 44, 30], fill=renk("#d0ffd0"), outline=renk("#3a3a2a"), width=2)
    d.rectangle([23, 23, 25, 25], fill=renk("#1a1a1a"))
    d.rectangle([38, 24, 40, 26], fill=renk("#1a1a1a"))
    # sırıtan ağız
    d.rectangle([20, 34, 44, 39], fill=renk("#2a1a1a"))
    for x in range(21, 44, 3):
        d.rectangle([x, 34, x + 1, 36], fill=renk("#f0e8c0"))
    return im


def parti12_ikonlari():
    return {
        "kum_bilgesi_0": emici_darbe(), "kum_bilgesi_1": soldurma(), "kum_bilgesi_2": ruh_atesi(), "kum_bilgesi_3": kumlarin_ofkesi(),
        "doymaz_canavar_0": yarilma(), "doymaz_canavar_1": vahsi_ciglik(), "doymaz_canavar_2": keskin_dikenler(),
        "doymaz_canavar_3": ziyafet(),
        "deli_hekim_0": mikroplu_testere(), "deli_hekim_1": kalp_soku(), "deli_hekim_2": kunt_darbe(), "deli_hekim_3": azami_doz(),
    }


def parti12_portreleri():
    return [("kum_bilgesi", kum_bilgesi_portre), ("doymaz_canavar", doymaz_canavar_portre), ("deli_hekim", deli_hekim_portre)]


def main():
    esya_ikonlari()
    ikonlar = {
        "gece_avcisi_0": takla(), "gece_avcisi_1": gumus_oklar(), "gece_avcisi_2": kinama(), "gece_avcisi_3": son_saat(),
        "gunes_muhafizi_0": safak_kalkani(), "gunes_muhafizi_1": tutulma(), "gunes_muhafizi_2": zirve_kilici(),
        "gunes_muhafizi_3": gunes_patlamasi(),
        "kara_buyucu_0": kotucul_darbe(), "kara_buyucu_1": karanlik_madde(), "kara_buyucu_2": olay_ufku(),
        "kara_buyucu_3": ilkel_patlama(),
        "kral_muhafizi_0": kesin_zafer(), "kral_muhafizi_1": cesaret(), "kral_muhafizi_2": yargi(),
        "kral_muhafizi_3": kralin_adaleti(),
        "isik_buyucusu_0": isik_bagi(), "isik_buyucusu_1": prizma_kalkani(), "isik_buyucusu_2": isik_kivilcimi(),
        "isik_buyucusu_3": son_kivilcim(),
        "ruzgar_kilici_0": celik_firtina(), "ruzgar_kilici_1": ruzgar_duvari(), "ruzgar_kilici_2": kilic_akisi(),
        "ruzgar_kilici_3": son_nefes(),
        "kasif_0": gizemli_atis(), "kasif_1": buyu_akisi(), "kasif_2": gizemli_goc(), "kasif_3": gizemli_ok(),
        "zincir_bekcisi_0": olum_hukmu(), "zincir_bekcisi_1": karanlik_gecit(), "zincir_bekcisi_2": savurus(),
        "zincir_bekcisi_3": ruh_kafesi(),
        "tilki_buyucu_0": aldatma_kuresi(), "tilki_buyucu_1": tilki_atesi(), "tilki_buyucu_2": buyuleme(),
        "tilki_buyucu_3": ruh_hucumu(),
        "yildiz_sifacisi_0": yildiz_dususu(), "yildiz_sifacisi_1": astral_bagis(), "yildiz_sifacisi_2": esitleme(),
        "yildiz_sifacisi_3": dilek(),
        "tas_dev_0": sismik_parca(), "tas_dev_1": gok_gurultusu(), "tas_dev_2": yer_darbesi(), "tas_dev_3": durdurulamaz_guc(),
        "roketci_0": degistir(), "roketci_1": sok(), "roketci_2": catirti_tuzaklari(), "roketci_3": mega_roket(),
        "kilic_ustasi_0": alfa_saldirisi(), "kilic_ustasi_1": meditasyon(), "kilic_ustasi_2": wuju_tarzi(),
        "kilic_ustasi_3": dagli(),
        "hancer_dansci_0": seken_bicak(), "hancer_dansci_1": hazirlik(), "hancer_dansci_2": sunpo(),
        "hancer_dansci_3": olum_lotusu(),
        "lanetli_mumya_0": bandaj_atisi(), "lanetli_mumya_1": umutsuzluk(), "lanetli_mumya_2": ofke_nobeti(),
        "lanetli_mumya_3": mumya_laneti(),
        "golge_ustasi_0": keskin_yildiz(), "golge_ustasi_1": yasayan_golge(), "golge_ustasi_2": golge_kesigi(),
        "golge_ustasi_3": olum_isareti(),
        "kurt_avci_0": canavarin_cenesi(), "kurt_avci_1": kan_avi(), "kurt_avci_2": ilkel_uluma(),
        "kurt_avci_3": sonsuz_baski(),
        "kanli_balta_0": kiyim(), "kanli_balta_1": sakatlayan_vurus(), "kanli_balta_2": yakalama(),
        "kanli_balta_3": nox_giyotini(),
        "peri_cadisi_0": piriltili_mizrak(), "peri_cadisi_1": heves(), "peri_cadisi_2": yardim_et_piril(),
        "peri_cadisi_3": vahsi_buyume(),
        "serif_nisanci_0": baris_yapici(), "serif_nisanci_1": kapan_ikon(), "serif_nisanci_2": kalibre_ag(),
        "serif_nisanci_3": kozunu_oyna(),
        "kor_kesis_0": ses_dalgasi(), "kor_kesis_1": koruma_ikon(), "kor_kesis_2": firtina(), "kor_kesis_3": ejder_ofkesi(),
        "kor_kiz_0": parcala(), "kor_kiz_1": yak_ikon(), "kor_kiz_2": erimis_kalkan(), "kor_kiz_3": ayicik_cagir(),
        "kara_melek_0": karanlik_bag(), "kara_melek_1": iskence_golgesi(), "kara_melek_2": kara_kalkan(),
        "kara_melek_3": ruh_prangalari(),
        "buz_okcusu_0": korucu_odagi(), "buz_okcusu_1": ok_yagmuru(), "buz_okcusu_2": sahin_atisi(), "buz_okcusu_3": kristal_ok(),
        "alev_lordu_0": kavurma(), "alev_lordu_1": alev_sutunu(), "alev_lordu_2": yangin(), "alev_lordu_3": alevler_firtinasi(),
        "derin_dalgic_0": tarama_halati(), "derin_dalgic_1": titanin_gazabi(), "derin_dalgic_2": girdap(),
        "derin_dalgic_3": derinlik_bombasi(),
        "sancak_prensi_0": ejder_darbesi(), "sancak_prensi_1": altin_kalkan(), "sancak_prensi_2": sancak_ikon(),
        "sancak_prensi_3": kiyamet(),
        "kurmali_bebek_0": komut_saldiri(), "kurmali_bebek_1": komut_ahenk(), "kurmali_bebek_2": komut_koruma(),
        "kurmali_bebek_3": komut_sok(),
        "koca_yurek_0": kis_isirigi(), "koca_yurek_1": arkamda_dur(), "koca_yurek_2": kirilmaz(), "koca_yurek_3": buzul_yarigi(),
        **{ad: f() for ad, f in PARTI14_IKONLAR.items()},  # Parti 14
        # Parti 13
        "bulut_maymunu_0": ezici_darbe(), "bulut_maymunu_1": savasci_hilekar(), "bulut_maymunu_2": bulut_darbesi(),
        "bulut_maymunu_3": kasirga_ikon(),
        "hilal_mizrak_0": uc_pence(), "hilal_mizrak_1": ruzgar_simsek(), "hilal_mizrak_2": curetkar_hucum(),
        "hilal_mizrak_3": hilal_muhafiz(),
        "firtina_ayisi_0": gok_gurultusu_darbesi(), "firtina_ayisi_1": cilgin_pence(), "firtina_ayisi_2": gok_yaran(),
        "firtina_ayisi_3": firtina_getiren(),
    }
    ikonlar.update(parti11_ikonlari())  # Parti 11 (dosya sonunda)
    ikonlar.update(parti12_ikonlari())  # Parti 12
    ikonlar.update(parti15_ikonlari())  # Parti 15
    ikonlar.update(parti16_ikonlar())  # Parti 16
    ikonlar.update({ad: f() for ad, f in PARTI10_IKONLAR.items()})  # Parti 10
    # Parti 17+: şampiyon başına ayrı dosya araclar/resim/<id>.py (ikonlar() → {"<id>_0".."<id>_3": resim}, portre());
    # bu betiğe ekleme yapma (paralel dallar çakışmasın)
    import parcalar
    ek = parcalar.ek_moduller("resim")
    for _, m in ek:
        ikonlar.update(m.ikonlar())
    for ad, im in ikonlar.items():
        kaydet(im, IKON, ad)
        # HUD için 24 piksellik yumuşak küçültülmüş sürüm
        kaydet(im.resize((24, 24), Image.LANCZOS), IKON, ad + "_k")
    kaydet(gece_avcisi_portre(), PORTRE, "gece_avcisi")
    kaydet(gunes_muhafizi_portre(), PORTRE, "gunes_muhafizi")
    kaydet(kara_buyucu_portre(), PORTRE, "kara_buyucu")
    for ad, f in [("kral_muhafizi", kral_muhafizi_portre), ("isik_buyucusu", isik_buyucusu_portre),
                  ("ruzgar_kilici", ruzgar_kilici_portre), ("kasif", kasif_portre),
                  ("zincir_bekcisi", zincir_bekcisi_portre), ("tilki_buyucu", tilki_buyucu_portre),
                  ("yildiz_sifacisi", yildiz_sifacisi_portre), ("tas_dev", tas_dev_portre),
                  ("roketci", roketci_portre), ("kilic_ustasi", kilic_ustasi_portre),
                  ("hancer_dansci", hancer_dansci_portre), ("lanetli_mumya", lanetli_mumya_portre),
                  ("golge_ustasi", golge_ustasi_portre), ("kurt_avci", kurt_avci_portre),
                  ("kanli_balta", kanli_balta_portre), ("peri_cadisi", peri_cadisi_portre),
                  ("serif_nisanci", serif_nisanci_portre), ("kor_kesis", kor_kesis_portre), ("kor_kiz", kor_kiz_portre),
                  ("kara_melek", kara_melek_portre), ("buz_okcusu", buz_okcusu_portre), ("alev_lordu", alev_lordu_portre),
                  ("derin_dalgic", derin_dalgic_portre), ("sancak_prensi", sancak_prensi_portre),
                  ("kurmali_bebek", kurmali_bebek_portre), ("koca_yurek", koca_yurek_portre),
                  ("bulut_maymunu", bulut_maymunu_portre), ("hilal_mizrak", hilal_mizrak_portre),
                  ("firtina_ayisi", firtina_ayisi_portre)] + parti12_portreleri() + PARTI15_PORTRELER + PARTI14_PORTRELER:
        kaydet(f(), PORTRE, ad)
    for ad, f in parti11_portreleri():
        kaydet(f(), PORTRE, ad)
    for ad, f in PARTI10_PORTRELER:
        kaydet(f(), PORTRE, ad)

    # Önizleme: hepsi büyütülmüş tek resimde (sadece kontrol için, moda girmez)
    portreler = [gece_avcisi_portre(), gunes_muhafizi_portre(), kara_buyucu_portre(), kral_muhafizi_portre(),
                 isik_buyucusu_portre(), ruzgar_kilici_portre(), kasif_portre(), zincir_bekcisi_portre(),
                 tilki_buyucu_portre(), yildiz_sifacisi_portre(), tas_dev_portre(), roketci_portre(), kilic_ustasi_portre(),
                 hancer_dansci_portre(), lanetli_mumya_portre(), golge_ustasi_portre(), kurt_avci_portre(),
                 kanli_balta_portre(), peri_cadisi_portre(), serif_nisanci_portre(), kor_kesis_portre(), kor_kiz_portre(),
                 kara_melek_portre(), buz_okcusu_portre(), alev_lordu_portre(), derin_dalgic_portre(),
                 sancak_prensi_portre(), kurmali_bebek_portre(), koca_yurek_portre(),
                 bulut_maymunu_portre(), hilal_mizrak_portre(), firtina_ayisi_portre()]
    portreler += [f() for _, f in parti11_portreleri()]
    portreler += [f() for _, f in parti12_portreleri()]  # Parti 12
    portreler += [f() for _, f in PARTI15_PORTRELER]  # Parti 15
    portreler += [f() for _, f in PARTI14_PORTRELER]  # Parti 14
    portreler += [f() for _, f in PARTI10_PORTRELER]  # Parti 10
    portreler += [f() for _, f in PARTI16_PORTRE]  # Parti 16
    for ad, f in PARTI16_PORTRE:  # Parti 16
        kaydet(f(), PORTRE, ad)
    for ad, m in ek:  # araclar/resim/<id>.py
        portreler.append(m.portre())
        kaydet(portreler[-1], PORTRE, ad)
    satir = (len(ikonlar) + 3) // 4
    on = Image.new("RGBA", (4 * 136 + 4 * 272, max(satir * 136, (len(portreler) + 3) // 4 * 272)), (30, 30, 30, 255))
    for i, im in enumerate(ikonlar.values()):
        on.paste(im.resize((128, 128), Image.NEAREST), ((i % 4) * 136, (i // 4) * 136))
    for i, im in enumerate(portreler):
        on.paste(im.resize((256, 256), Image.NEAREST), (4 * 136 + (i % 4) * 272, (i // 4) * 272))
    yol = os.path.join(os.path.dirname(__file__), "onizleme.png")
    on.save(yol)
    print("tamam:", yol)
    # Rün ikonları (ayrı modül: araclar/run_ikonlari.py)
    import run_ikonlari
    run_ikonlari.main()


# ---------------------------------------------------------------------------
# Parti 14: Fitil Cini (bomba turuncusu, is kara), Ağıt Hortlağı (ruh yeşili, mor), Ak Melek (altın, beyaz, gök mavisi)
# ---------------------------------------------------------------------------
FC = ("#3a2410", "#120804", "#ffb040")
FC_BOMBA, FC_BOMBA_K, FC_KIVILCIM, FC_ALEV = renk("#2a2a34"), renk("#5a5a6a"), renk("#ffe070"), renk("#ff7a20")


def bomba(d, x, y, r, fitil=True):
    d.ellipse([x - r, y - r, x + r, y + r], fill=FC_BOMBA, outline=renk("#0a0a10"))
    d.ellipse([x - r * 0.6, y - r * 0.7, x - r * 0.1, y - r * 0.2], fill=FC_BOMBA_K)
    if fitil:
        d.rectangle([x - 1, y - r - 2, x + 1, y - r], fill=renk("#8a7050"))
        d.line([(x, y - r - 2), (x + 2, y - r - 5)], fill=renk("#c0a070"))
        d.point((x + 3, y - r - 6), fill=FC_KIVILCIM)
        d.point((x + 2, y - r - 7), fill=FC_ALEV)
        d.point((x + 4, y - r - 5), fill=FC_ALEV)


def seken_bomba():
    im, d = zemin(32, *FC)
    for x0, x1, h in [(2, 14, 10), (14, 22, 6), (22, 28, 3)]:
        d.arc([x0, 26 - h, x1, 26 + h], start=180, end=360, fill=renk("#ffd080", 140))
    d.line([(1, 27), (31, 27)], fill=renk("#6a4a2a"))
    bomba(d, 25, 21, 4)
    return im


def canta_bombasi():
    im, d = zemin(32, *FC)
    # kese: kahverengi çuval, ağzı iple bağlı, üstünde fitil
    d.polygon([(8, 14), (24, 14), (27, 28), (5, 28)], fill=renk("#8a5a2a"), outline=renk("#3a2010"))
    d.rectangle([11, 10, 21, 14], fill=renk("#6a4020"), outline=renk("#3a2010"))
    d.line([(10, 14), (22, 14)], fill=renk("#e0c080"), width=2)
    d.line([(16, 10), (19, 4)], fill=renk("#c0a070"))
    d.point((20, 3), fill=FC_KIVILCIM)
    d.point((21, 4), fill=FC_ALEV)
    # yan oklar: iter
    ok_ucu(d, 2, 21, 180, 4, FC_ALEV)
    ok_ucu(d, 30, 21, 0, 4, FC_ALEV)
    d.text((12, 17), "!", fill=renk("#ffe070"))
    return im


def mayin_tarlasi():
    im, d = zemin(32, *FC)
    d.ellipse([3, 9, 29, 29], outline=renk("#a07040"))
    for i in range(8):
        a = i * math.pi / 4
        x, y = 16 + math.cos(a) * 10, 19 + math.sin(a) * 7
        d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=renk("#e04020"), outline=renk("#401008"))
    for i in range(3):
        a = i * 2 * math.pi / 3 + 0.4
        x, y = 16 + math.cos(a) * 4, 19 + math.sin(a) * 3
        d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=renk("#ffd040"), outline=renk("#604010"))
    return im


def mega_bomba():
    im, d = zemin(32, "#4a1a08", "#120402", "#ff8040")
    for i in range(5):
        d.line([(4 + i, 2), (13 + i, 14)], fill=renk("#ff7a20", 70 + i * 30), width=2)
    bomba(d, 18, 18, 9)
    d.arc([2, 24, 30, 32], start=180, end=360, fill=renk("#ff4020"), width=2)
    return im


def fitil_cini_portre():
    im, d = portre_zemin("#3a2410", "#120804", "#ffb040")
    # yeşilimsi deri, sivri kulaklar, kızıl bandana, isli yüz
    d.polygon([(0, 63), (6, 48), (58, 48), (63, 63)], fill=renk("#6a4a2a"), outline=renk("#2a1a0a"))
    d.line([(12, 50), (52, 60)], fill=renk("#c0a070"), width=2)  # bomba kayışı
    for x in (18, 30, 42):
        d.ellipse([x, 52, x + 6, 58], fill=FC_BOMBA)
    d.polygon([(4, 18), (16, 24), (14, 32)], fill=renk("#8ab060"), outline=renk("#3a5020"))
    d.polygon([(60, 18), (48, 24), (50, 32)], fill=renk("#8ab060"), outline=renk("#3a5020"))
    d.rectangle([16, 16, 48, 46], fill=renk("#9ac070"), outline=renk("#3a5020"))
    d.rectangle([14, 10, 50, 18], fill=renk("#c02818"), outline=renk("#601008"))
    d.polygon([(50, 12), (58, 8), (56, 18)], fill=renk("#c02818"))
    # kavrulmuş turuncu saç uçları
    for x in (18, 26, 34, 42):
        d.polygon([(x, 10), (x + 3, 3), (x + 6, 10)], fill=renk("#ff8a30"))
    # iri gözler, is lekesi
    d.ellipse([20, 22, 30, 32], fill=renk("#ffffff"), outline=renk("#2a2a2a"))
    d.ellipse([34, 22, 44, 32], fill=renk("#ffffff"), outline=renk("#2a2a2a"))
    d.rectangle([24, 25, 27, 29], fill=renk("#2a1a0a"))
    d.rectangle([38, 25, 41, 29], fill=renk("#2a1a0a"))
    d.ellipse([16, 32, 26, 40], fill=renk("#5a6a40"))
    # geniş sırıtış
    d.arc([22, 30, 42, 44], start=10, end=170, fill=renk("#3a1a0a"), width=2)
    d.line([(26, 39), (38, 39)], fill=renk("#ffffff"))
    # elde fitili yanan bomba
    bomba(d, 52, 40, 7)
    return im


AH = ("#102a20", "#040a08", "#60ff90")
AH_RUH, AH_RUH_K, AH_MOR = renk("#80ffb0"), renk("#1a8a50"), renk("#9a50e0")


def corak_toprak():
    im, d = zemin(32, *AH)
    d.ellipse([4, 20, 28, 30], fill=renk("#1a3a20"), outline=AH_RUH_K)
    for x, h in [(10, 10), (16, 16), (22, 11)]:
        d.polygon([(x - 3, 25), (x, 25 - h), (x + 3, 25)], fill=AH_RUH)
    d.line([(6, 26), (12, 24), (16, 28), (22, 25), (26, 27)], fill=renk("#0a1a10"))
    d.ellipse([13, 4, 19, 9], fill=AH_MOR)
    return im


def aci_duvari():
    im, d = zemin(32, *AH)
    for i in range(6):
        x = 4 + i * 4.5
        d.rectangle([x, 6 + (i % 2) * 2, x + 3, 28], fill=renk("#60ffa0", 110 + (i % 2) * 60))
    d.line([(2, 28), (30, 28)], fill=AH_RUH, width=2)
    for x in (8, 17, 26):
        d.ellipse([x - 1, 12, x + 1, 14], fill=renk("#e0b0ff"))
    return im


def kirletme():
    im, d = zemin(32, *AH)
    d.ellipse([3, 14, 29, 30], outline=AH_RUH, width=2)
    d.ellipse([7, 17, 25, 27], outline=AH_MOR)
    d.rectangle([14, 6, 18, 22], fill=renk("#4a5a6a"))
    d.ellipse([13, 2, 19, 8], fill=renk("#c0d0c8"))
    for x, y in [(5, 10), (26, 9), (8, 4), (24, 3)]:
        d.ellipse([x, y, x + 3, y + 3], fill=renk("#60ff90", 160))
    return im


def agit():
    im, d = zemin(32, "#1a1030", "#06040a", "#a070ff")
    # kafatası
    d.ellipse([9, 12, 23, 26], fill=renk("#e0e8e0"), outline=renk("#606860"))
    d.rectangle([12, 24, 20, 28], fill=renk("#e0e8e0"))
    d.ellipse([11, 16, 15, 20], fill=renk("#40ff80"))
    d.ellipse([17, 16, 21, 20], fill=renk("#40ff80"))
    # notalar
    for x, y in [(3, 8), (24, 5)]:
        d.ellipse([x, y + 5, x + 4, y + 8], fill=AH_RUH)
        d.line([(x + 4, y + 6), (x + 4, y)], fill=AH_RUH)
        d.line([(x + 4, y), (x + 7, y + 2)], fill=AH_RUH)
    return im


def agit_hortlagi_portre():
    im, d = portre_zemin("#102a20", "#040a08", "#60ff90")
    # koyu deniz yeşili kukuleta, solgun maske, dikişli ağız, yeşil gözler; elde kemik lir
    d.polygon([(0, 63), (6, 40), (58, 40), (63, 63)], fill=renk("#1a3a3a"), outline=renk("#081414"))
    d.polygon([(10, 44), (32, 4), (54, 44)], fill=renk("#204a48"), outline=renk("#081414"))
    d.ellipse([20, 16, 44, 46], fill=renk("#c8d4cc"), outline=renk("#506058"))
    d.rectangle([24, 26, 30, 30], fill=renk("#0a1a10"))
    d.rectangle([34, 26, 40, 30], fill=renk("#0a1a10"))
    d.rectangle([26, 27, 28, 29], fill=renk("#60ff90"))
    d.rectangle([36, 27, 38, 29], fill=renk("#60ff90"))
    d.line([(26, 38), (38, 38)], fill=renk("#404a44"))
    for x in range(27, 38, 3):
        d.line([(x, 36), (x, 40)], fill=renk("#404a44"))
    # kemik lir (sağ altta)
    d.arc([44, 34, 62, 60], start=180, end=360, fill=renk("#e8e0d0"), width=2)
    d.line([(46, 47), (46, 60)], fill=renk("#e8e0d0"), width=2)
    d.line([(60, 47), (60, 60)], fill=renk("#e8e0d0"), width=2)
    d.line([(46, 60), (60, 60)], fill=renk("#e8e0d0"), width=2)
    for x in (50, 53, 56):
        d.line([(x, 46), (x, 59)], fill=renk("#80ffb0"))
    # çevrede ruh ışıkları
    for x, y in [(6, 10), (56, 8), (4, 30)]:
        d.ellipse([x, y, x + 4, y + 4], fill=renk("#60ff90", 170))
    return im


AM = ("#3a3018", "#100c04", "#ffe070")
AM_ALTIN, AM_ALTIN_K, AM_BEYAZ, AM_MAVI = renk("#ffd050"), renk("#a07818"), renk("#f8f8ff"), renk("#80c8ff")


def isik_patlamasi():
    im, d = zemin(32, *AM)
    for i in range(4):
        d.line([(3 + i * 2, 27 - i), (16, 18)], fill=renk("#ffe070", 60 + i * 40))
    kilic(d, 12, 22, 29, 5, govde=renk("#fff0b0"), kenar=AM_ALTIN_K, kabza=renk("#80c8ff"), siper=AM_ALTIN)
    d.ellipse([25, 2, 31, 8], fill=renk("#ffffff", 200))
    return im


def goksel_lutuf():
    im, d = zemin(32, "#1a2a3a", "#060a10", "#ffe070")
    # kanatlar + artı
    d.polygon([(16, 14), (2, 6), (4, 14), (1, 18), (8, 20)], fill=AM_BEYAZ, outline=renk("#a0a8c0"))
    d.polygon([(16, 14), (30, 6), (28, 14), (31, 18), (24, 20)], fill=AM_BEYAZ, outline=renk("#a0a8c0"))
    d.rectangle([14, 16, 18, 28], fill=renk("#80ff90"))
    d.rectangle([10, 20, 22, 24], fill=renk("#80ff90"))
    ok_ucu(d, 28, 28, 0, 4, AM_MAVI)
    return im


def yildiz_atesi_kilici():
    im, d = zemin(32, "#4a2008", "#120602", "#ffb040")
    for i in range(6):
        x = 10 + i * 3
        d.polygon([(x, 22 - i * 3), (x + 2, 14 - i * 3), (x + 4, 22 - i * 3)], fill=renk("#ff8a20", 150))
    kilic(d, 5, 27, 26, 6, govde=renk("#fff0c0"), kenar=renk("#c08020"), kabza=renk("#6a3a10"), siper=AM_ALTIN)
    d.ellipse([22, 2, 28, 8], fill=renk("#ffe070"))
    return im


def ilahi_yargi():
    im, d = zemin(32, *AM)
    d.arc([4, 8, 28, 36], start=180, end=360, fill=renk("#ffe070"), width=2)
    d.ellipse([12, 18, 20, 26], fill=AM_BEYAZ)
    d.rectangle([14, 26, 18, 30], fill=AM_BEYAZ)
    for x in (4, 26):
        d.polygon([(x - 1, 2), (x + 1, 2), (x + 1, 12), (x + 3, 12), (x, 17), (x - 3, 12), (x - 1, 12)], fill=renk("#fff0b0"))
    d.ellipse([12, 4, 20, 8], outline=AM_ALTIN)
    return im


def ak_melek_portre():
    im, d = portre_zemin("#2a3a5a", "#0a1020", "#ffe070")
    # beyaz kanatlar (arkada), altın hale, gümüş saç, gök mavisi kenarlı beyaz cüppe
    d.polygon([(0, 20), (14, 30), (12, 50), (0, 56)], fill=AM_BEYAZ, outline=renk("#a0a8c0"))
    d.polygon([(63, 20), (50, 30), (52, 50), (63, 56)], fill=AM_BEYAZ, outline=renk("#a0a8c0"))
    d.polygon([(4, 63), (10, 46), (54, 46), (60, 63)], fill=AM_BEYAZ, outline=renk("#8090b0"))
    d.line([(32, 46), (32, 63)], fill=AM_MAVI, width=2)
    d.line([(10, 48), (54, 48)], fill=AM_ALTIN, width=2)
    d.ellipse([20, 2, 44, 8], outline=AM_ALTIN, width=2)
    d.rectangle([20, 12, 44, 44], fill=renk("#f4d8c0"), outline=renk("#a07860"))
    d.polygon([(16, 10), (48, 10), (50, 40), (44, 40), (44, 18), (20, 18), (20, 40), (14, 40)], fill=renk("#e8ecf4"),
              outline=renk("#a0a8b8"))
    d.rectangle([24, 24, 29, 27], fill=renk("#ffffff"))
    d.rectangle([35, 24, 40, 27], fill=renk("#ffffff"))
    d.rectangle([26, 24, 28, 27], fill=renk("#3a7ac8"))
    d.rectangle([37, 24, 39, 27], fill=renk("#3a7ac8"))
    d.line([(28, 37), (36, 37)], fill=renk("#a06050"))
    # alnında altın yıldız
    d.polygon([(32, 13), (33, 16), (36, 16), (34, 18), (35, 21), (32, 19), (29, 21), (30, 18), (28, 16), (31, 16)], fill=AM_ALTIN)
    return im


PARTI14_IKONLAR = {
    "fitil_cini_0": seken_bomba, "fitil_cini_1": canta_bombasi, "fitil_cini_2": mayin_tarlasi, "fitil_cini_3": mega_bomba,
    "agit_hortlagi_0": corak_toprak, "agit_hortlagi_1": aci_duvari, "agit_hortlagi_2": kirletme, "agit_hortlagi_3": agit,
    "ak_melek_0": isik_patlamasi, "ak_melek_1": goksel_lutuf, "ak_melek_2": yildiz_atesi_kilici, "ak_melek_3": ilahi_yargi,
}
PARTI14_PORTRELER = [("fitil_cini", fitil_cini_portre), ("agit_hortlagi", agit_hortlagi_portre), ("ak_melek", ak_melek_portre)]



# ===========================================================================
# Parti 11 (33-35): Denge Bekçisi, Ölümsüz Komutan, Küçük Çekiç
# ===========================================================================
DB_RUH, DB_RUH_K, DB_MOR = renk("#9ab0ff"), renk("#3a48c0"), renk("#5a3ab0")


def ruh_kilici(d, x0, y0, x1, y1, c=None, k=None):
    """Çapraz hayalet kılıç (x0,y0 kabza → x1,y1 uç)."""
    c = c or DB_RUH
    k = k or DB_RUH_K
    d.line([(x0, y0), (x1, y1)], fill=k, width=4)
    d.line([(x0, y0), (x1, y1)], fill=c, width=2)
    dx, dy = x1 - x0, y1 - y0
    n = max(1, math.hypot(dx, dy))
    px, py = -dy / n * 4, dx / n * 4
    gx, gy = x0 + dx * 0.2, y0 + dy * 0.2
    d.line([(gx - px, gy - py), (gx + px, gy + py)], fill=renk("#e0e8ff"), width=2)


def alacakaranlik_saldirisi():
    im, d = zemin(32, "#1a1a48", "#06061a", "#9ab0ff")
    for i in range(5):
        d.line([(28 - i * 2, 4 + i), (12, 18)], fill=renk("#7a90ff", 60 + i * 35))
    ruh_kilici(d, 26, 6, 8, 24)
    d.ellipse([3, 21, 13, 31], outline=renk("#c0d0ff"), width=1)
    return im


def ruh_siginagi():
    im, d = zemin(32, "#141a40", "#04061a", "#a8b8ff")
    d.ellipse([3, 8, 29, 30], outline=DB_RUH, width=2)
    d.pieslice([3, 8, 29, 30], 180, 360, fill=renk("#3a48c0", 120))
    ruh_kilici(d, 16, 4, 16, 22)
    for x in (6, 26):
        d.line([(x - 2, 16), (x + 2, 12)], fill=renk("#ff8060"))
        d.line([(x - 2, 12), (x + 2, 16)], fill=renk("#ff8060"))
    return im


def golge_atilisi():
    im, d = zemin(32, "#20123a", "#08040e", "#b090ff")
    for i in range(4):
        x = 4 + i * 4
        d.polygon([(x, 10), (x + 6, 16), (x, 22)], fill=renk("#6a40d0", 60 + i * 50))
    d.ellipse([20, 8, 28, 16], fill=renk("#2a1a4a"), outline=DB_MOR)
    d.rectangle([20, 16, 28, 26], fill=renk("#2a1a4a"), outline=DB_MOR)
    d.rectangle([21, 11, 27, 12], fill=renk("#c0d0ff"))
    d.text((24, 1), "!", fill=renk("#ff6050"))
    return im


def birlik_halinde():
    im, d = zemin(32, "#141e48", "#040818", "#c0d0ff")
    d.ellipse([16, 4, 30, 18], outline=DB_RUH, width=2)
    d.ellipse([20, 7, 26, 13], fill=renk("#80c0f0"))
    d.rectangle([21, 13, 25, 18], fill=renk("#80c0f0"))
    d.line([(6, 28), (18, 14)], fill=renk("#7a90ff"), width=3)
    d.line([(6, 28), (18, 14)], fill=renk("#e0e8ff"), width=1)
    d.ellipse([2, 24, 10, 31], fill=renk("#2a1a4a"), outline=DB_RUH)
    return im


def denge_bekcisi_portre():
    im, d = portre_zemin("#1a1e48", "#05061a", "#9ab0ff")
    # koyu mavi yelek, omuz zırhı
    d.polygon([(0, 63), (4, 46), (60, 46), (63, 63)], fill=renk("#22285a"), outline=renk("#0a0c24"))
    d.polygon([(4, 46), (18, 42), (22, 50), (6, 52)], fill=renk("#5a6080"))
    d.polygon([(60, 46), (46, 42), (42, 50), (58, 52)], fill=renk("#5a6080"))
    # yüz: göz bandı dışında maske
    d.rectangle([18, 12, 46, 44], fill=renk("#2a2f5a"), outline=renk("#0a0c24"))
    d.rectangle([18, 22, 46, 30], fill=renk("#e0b898"))
    # parlayan mavi gözler
    d.rectangle([22, 24, 29, 27], fill=renk("#c0e0ff"))
    d.rectangle([35, 24, 42, 27], fill=renk("#c0e0ff"))
    d.rectangle([24, 25, 27, 26], fill=renk("#3a60ff"))
    d.rectangle([37, 25, 40, 26], fill=renk("#3a60ff"))
    # kaş çizgisi ve alın bandı
    d.rectangle([18, 16, 46, 19], fill=renk("#3a48c0"))
    d.line([(46, 17), (56, 12), (60, 16)], fill=renk("#3a48c0"), width=2)
    # tepede topuz
    d.ellipse([27, 4, 37, 13], fill=renk("#1a1a2a"))
    # arkada süzülen ruh kılıcı
    ruh_kilici(d, 54, 58, 60, 4)
    return im


OK_PAS, OK_KEMIK, OK_RUH = renk("#8a3a2a"), renk("#e8dcc0"), renk("#60ff80")


def ok_balta(d, x0, y0, x1, y1, buyuk=6):
    d.line([(x0, y0), (x1, y1)], fill=renk("#5a3a20"), width=3)
    d.pieslice([x1 - buyuk, y1 - buyuk, x1 + buyuk, y1 + buyuk], 120, 300, fill=renk("#a0a0a8"), outline=renk("#3a3a40"))


def kiyim_darbesi():
    im, d = zemin(32, "#3a1410", "#120404", "#ff8060")
    d.polygon([(2, 30), (30, 30), (30, 24), (2, 27)], fill=renk("#5a3020"))
    for x in (8, 15, 22):
        d.line([(x, 30), (x + 3, 24), (x + 1, 20)], fill=renk("#ff6040"), width=1)
    ok_balta(d, 6, 4, 20, 20, 8)
    return im


def ruh_ocagi():
    im, d = zemin(32, "#0e2a14", "#040e06", "#80ffa0")
    d.ellipse([5, 5, 27, 27], outline=OK_RUH, width=2)
    d.ellipse([10, 10, 22, 22], fill=renk("#2a8040", 180))
    d.polygon([(16, 7), (20, 16), (16, 24), (12, 16)], fill=renk("#c0ffd0"))
    for a in range(0, 360, 60):
        x = 16 + math.cos(math.radians(a)) * 13
        y = 16 + math.sin(math.radians(a)) * 13
        d.point((x, y), fill=renk("#ffffff"))
    return im


def gozdagi_kukremesi():
    im, d = zemin(32, "#3a1010", "#100404", "#ff6050")
    d.ellipse([3, 10, 13, 22], fill=OK_KEMIK, outline=renk("#5a4a3a"))
    d.rectangle([6, 17, 11, 20], fill=renk("#2a0a0a"))
    for i, r in enumerate((6, 10, 14)):
        d.arc([12 - r, 16 - r, 12 + r, 16 + r], start=-40, end=40, fill=renk("#ff6040", 255 - i * 60), width=2)
    return im


def durdurulamaz_saldiri():
    im, d = zemin(32, "#40140c", "#100402", "#ffa060")
    for i in range(5):
        d.line([(2, 8 + i * 4), (14, 8 + i * 4)], fill=renk("#ff6040", 60 + i * 30), width=2)
    d.polygon([(14, 6), (28, 16), (14, 26)], fill=renk("#c03020"), outline=renk("#ffd0a0"))
    d.polygon([(18, 12), (24, 16), (18, 20)], fill=renk("#ffd0a0"))
    return im


def olumsuz_komutan_portre():
    im, d = portre_zemin("#3a1410", "#0e0404", "#ff8060")
    # paslı omuz zırhları, kemik süs
    d.polygon([(0, 63), (2, 42), (62, 42), (63, 63)], fill=renk("#5a3a30"), outline=renk("#1a0a08"))
    d.polygon([(2, 42), (20, 38), (22, 50), (4, 52)], fill=OK_PAS)
    d.polygon([(62, 42), (44, 38), (42, 50), (60, 52)], fill=OK_PAS)
    for x in (8, 14, 50, 56):
        d.polygon([(x, 38), (x + 2, 30), (x + 4, 38)], fill=OK_KEMIK)
    # çatlak miğfer
    d.rectangle([16, 10, 48, 42], fill=renk("#6a5a50"), outline=renk("#1a0a08"))
    d.polygon([(16, 12), (8, 2), (20, 10)], fill=OK_KEMIK)
    d.polygon([(48, 12), (56, 2), (44, 10)], fill=OK_KEMIK)
    d.line([(30, 10), (27, 18), (31, 22)], fill=renk("#2a1a10"), width=1)
    # göz yarığı: kızıl gözler
    d.rectangle([20, 22, 44, 27], fill=renk("#1a0806"))
    d.rectangle([23, 23, 28, 25], fill=renk("#ff3020"))
    d.rectangle([36, 23, 41, 25], fill=renk("#ff3020"))
    # metal çene kafesi
    d.rectangle([22, 32, 42, 42], fill=renk("#8a8a90"), outline=renk("#2a2a30"))
    for x in range(25, 42, 4):
        d.line([(x, 32), (x, 42)], fill=renk("#3a3a40"))
    # yeşil ruh kıvılcımı
    d.ellipse([28, 44, 36, 52], fill=renk("#60ff80", 200))
    return im


KC_ALTIN, KC_MAVI, KC_SAC = renk("#ffd060"), renk("#3a70c0"), renk("#ffe8a0")


def kc_cekic(d, x0, y0, x1, y1, bas=7):
    d.line([(x0, y0), (x1, y1)], fill=renk("#6a4020"), width=3)
    d.rectangle([x1 - bas, y1 - bas // 2 - 2, x1 + bas, y1 + bas // 2 + 2], fill=renk("#a8a8b8"), outline=renk("#3a3a48"))
    d.rectangle([x1 - 2, y1 - bas // 2 - 2, x1 + 2, y1 + bas // 2 + 2], fill=KC_ALTIN)


def yuvarlak_kalkan(d, cx, cy, r):
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=renk("#c0c0d0"), outline=KC_ALTIN, width=2)
    d.ellipse([cx - r / 3, cy - r / 3, cx + r / 3, cy + r / 3], fill=KC_ALTIN)


def cekic_soku():
    im, d = zemin(32, "#2a2410", "#0e0a02", "#ffd060")
    d.line([(4, 28), (30, 28)], fill=renk("#5a4a2a"), width=3)
    for x in (10, 18, 26):
        d.line([(x, 28), (x - 2, 22), (x + 1, 18)], fill=KC_ALTIN)
    kc_cekic(d, 6, 4, 14, 22, 6)
    return im


def sarsilmaz_durus():
    im, d = zemin(32, "#1a2440", "#060a14", "#ffd060")
    d.ellipse([2, 2, 30, 30], outline=KC_ALTIN, width=2)
    yuvarlak_kalkan(d, 16, 16, 8)
    d.line([(28, 6), (22, 12)], fill=renk("#ff6050"), width=2)
    d.line([(22, 6), (28, 12)], fill=renk("#ff6050"), width=2)
    return im


def kahramanca_hucum():
    im, d = zemin(32, "#2a1a10", "#0a0604", "#ffd060")
    d.rectangle([26, 2, 31, 30], fill=renk("#6a6a70"), outline=renk("#2a2a30"))
    for y in (8, 16, 24):
        d.line([(26, y), (31, y)], fill=renk("#3a3a40"))
    d.ellipse([16, 10, 24, 20], fill=renk("#c06050"))
    yuvarlak_kalkan(d, 11, 15, 7)
    for i in range(3):
        d.line([(1, 10 + i * 5), (4, 10 + i * 5)], fill=KC_ALTIN)
    return im


def hukum_cekici():
    im, d = zemin(32, "#302810", "#0c0a02", "#fff0b0")
    for i, r in enumerate((14, 10, 6)):
        d.ellipse([16 - r, 16 - r, 16 + r, 16 + r], outline=renk("#ffd060", 90 + i * 60), width=1)
    kc_cekic(d, 6, 28, 18, 10, 8)
    d.polygon([(22, 4), (24, 9), (29, 9), (25, 12), (27, 17), (22, 14), (17, 17), (19, 12), (15, 9), (20, 9)], fill=renk("#fff4c0"))
    return im


def kucuk_cekic_portre():
    im, d = portre_zemin("#1a2a48", "#060a16", "#ffd060")
    # mavi-gümüş zırh, büyük yaka
    d.polygon([(0, 63), (6, 48), (58, 48), (63, 63)], fill=KC_MAVI, outline=renk("#102040"))
    d.rectangle([24, 48, 40, 63], fill=renk("#c0c0d0"))
    # açık tenli yuvarlak yüz
    d.rectangle([18, 18, 46, 46], fill=renk("#f8d0b0"), outline=renk("#8a5a40"))
    d.ellipse([20, 36, 26, 41], fill=renk("#f8a0a0"))
    d.ellipse([38, 36, 44, 41], fill=renk("#f8a0a0"))
    # kararlı gözler ve kaşlar
    d.rectangle([23, 28, 28, 33], fill=renk("#ffffff"))
    d.rectangle([36, 28, 41, 33], fill=renk("#ffffff"))
    d.rectangle([25, 29, 28, 33], fill=renk("#3a60c0"))
    d.rectangle([38, 29, 41, 33], fill=renk("#3a60c0"))
    d.line([(22, 26), (29, 27)], fill=renk("#c09040"), width=2)
    d.line([(42, 26), (35, 27)], fill=renk("#c09040"), width=2)
    d.line([(29, 42), (35, 42)], fill=renk("#8a3a2a"))
    # sarı saç ve iki örgü
    d.rectangle([16, 10, 48, 20], fill=KC_SAC, outline=renk("#c0a050"))
    d.polygon([(16, 20), (12, 40), (16, 52), (20, 40)], fill=KC_SAC, outline=renk("#c0a050"))
    d.polygon([(48, 20), (52, 40), (48, 52), (44, 40)], fill=KC_SAC, outline=renk("#c0a050"))
    # alında altın taç bandı
    d.rectangle([20, 14, 44, 16], fill=KC_ALTIN)
    # arkada dev çekiç başı
    d.rectangle([50, 2, 63, 14], fill=renk("#a8a8b8"), outline=renk("#3a3a48"))
    d.line([(56, 14), (56, 40)], fill=renk("#6a4020"), width=3)
    return im


def parti11_ikonlari():
    return {
        "denge_bekcisi_0": alacakaranlik_saldirisi(), "denge_bekcisi_1": ruh_siginagi(),
        "denge_bekcisi_2": golge_atilisi(), "denge_bekcisi_3": birlik_halinde(),
        "olumsuz_komutan_0": kiyim_darbesi(), "olumsuz_komutan_1": ruh_ocagi(),
        "olumsuz_komutan_2": gozdagi_kukremesi(), "olumsuz_komutan_3": durdurulamaz_saldiri(),
        "kucuk_cekic_0": cekic_soku(), "kucuk_cekic_1": sarsilmaz_durus(),
        "kucuk_cekic_2": kahramanca_hucum(), "kucuk_cekic_3": hukum_cekici(),
    }


def parti11_portreleri():
    return [("denge_bekcisi", denge_bekcisi_portre), ("olumsuz_komutan", olumsuz_komutan_portre),
            ("kucuk_cekic", kucuk_cekic_portre)]



# ---------------------------------------------------------------------------
# Parti 15 — Korsan Kraliçe (bordo / altın / pembe)
# ---------------------------------------------------------------------------
KRK = ("#4a1020", "#16040a", "#e0b050")
KRK_ALTIN, KRK_ALTIN_K, KRK_BORDO, KRK_PEMBE = renk("#f0c050"), renk("#8a6420"), renk("#8a1830"), renk("#ff6aa0")


def tabanca(d, x, y, yon=1, govde=renk("#3a3a44"), kabza=renk("#6a3a20"), suslu=KRK_ALTIN):
    """Küçük yan görünüm tabanca: (x, y) namlu dibi, yon 1 = sağa bakar."""
    d.rectangle([min(x, x + 9 * yon), y, max(x, x + 9 * yon), y + 2], fill=govde)
    d.point((x + 9 * yon, y + 1), fill=renk("#101014"))
    d.line([(x + 1 * yon, y + 3), (x - 1 * yon, y + 7)], fill=kabza, width=3)
    d.line([(x + 2 * yon, y), (x + 6 * yon, y)], fill=suslu)


def cifte_atis():
    im, d = zemin(32, *KRK)
    tabanca(d, 2, 22)
    # kurşun yolu: hedefe, oradan sekip arkadakine
    d.line([(12, 23), (19, 15)], fill=KRK_ALTIN, width=1)
    d.ellipse([17, 11, 23, 17], fill=renk("#c04050"), outline=renk("#ffd0d0"))
    d.arc([18, 2, 32, 18], start=180, end=300, fill=renk("#ffe090"), width=1)
    d.ellipse([25, 3, 30, 8], fill=renk("#c04050"), outline=renk("#ffd0d0"))
    for x, y in ((14, 21), (21, 6)):
        d.point((x, y), fill=renk("#ffffff"))
    return im


def salinim():
    im, d = zemin(32, "#4a1030", "#14040c", "#ff8ab8")
    # topuklu çizme ve hız çizgileri
    d.polygon([(14, 4), (21, 4), (21, 18), (26, 22), (26, 26), (12, 26), (12, 22), (14, 20)], fill=renk("#3a1018"), outline=KRK_ALTIN)
    d.line([(14, 26), (14, 29)], fill=renk("#3a1018"), width=2)
    d.line([(14, 8), (21, 8)], fill=KRK_ALTIN)
    for y, l in ((8, 7), (14, 9), (20, 6)):
        d.line([(2, y), (2 + l, y)], fill=KRK_PEMBE)
    d.polygon([(26, 6), (29, 9), (26, 12), (23, 9)], fill=KRK_PEMBE)
    return im


def yagmur_yagdir():
    im, d = zemin(32, *KRK)
    d.ellipse([3, 20, 29, 30], outline=KRK_ALTIN, width=2)
    d.ellipse([7, 22, 25, 28], fill=renk("#401018"))
    for i, (x, y) in enumerate([(8, 4), (14, 9), (20, 2), (25, 8), (11, 13), (18, 14), (23, 15)]):
        d.line([(x, y), (x - 1, y + 5)], fill=KRK_ALTIN if i % 2 else renk("#fff0b0"), width=1)
        d.point((x - 1, y + 5), fill=renk("#ffffff"))
    return im


def kursun_zamani():
    im, d = zemin(32, "#3a0a18", "#0c0204", "#ffd060")
    # koni biçiminde kurşun dalgaları
    for a in (-34, -22, -10, 2, 14):
        r = math.radians(a)
        for k, uz in enumerate((10, 18, 26)):
            x, y = 3 + math.cos(r) * uz, 28 + math.sin(r) * uz - uz * 0.6
            d.line([(x, y), (x + math.cos(r) * 3, y + math.sin(r) * 3 - 2)], fill=KRK_ALTIN if k % 2 else renk("#fff4c0"))
    tabanca(d, 1, 24)
    d.ellipse([0, 21, 6, 27], fill=renk("#ff8040", 160))
    return im


def korsan_kralice_portre():
    im, d = portre_zemin("#4a1020", "#16040a", "#e0b050")
    # bordo ceket, altın apolet
    d.polygon([(0, 63), (6, 46), (58, 46), (63, 63)], fill=KRK_BORDO, outline=renk("#3a0810"))
    d.rectangle([2, 44, 14, 48], fill=KRK_ALTIN)
    d.rectangle([50, 44, 62, 48], fill=KRK_ALTIN)
    d.polygon([(26, 46), (32, 56), (38, 46)], fill=renk("#f4e8e0"))
    # koyu kızıl-kahve dalgalı saç
    SAC = renk("#7a2a18")
    d.polygon([(10, 22), (14, 12), (50, 12), (54, 22), (56, 46), (48, 46), (46, 26), (18, 26), (16, 46), (8, 46)], fill=SAC)
    # yüz
    d.rectangle([18, 18, 46, 42], fill=renk("#f2c8a8"), outline=renk("#9a6a50"))
    d.polygon([(18, 18), (32, 14), (46, 18), (46, 24), (40, 20), (24, 22), (18, 26)], fill=SAC)
    # gözler (biri göz kırpıyor), kırmızı dudak, ben
    d.rectangle([22, 28, 29, 31], fill=renk("#ffffff"))
    d.rectangle([25, 28, 28, 31], fill=renk("#3a8a5a"))
    d.line([(35, 30), (42, 29)], fill=renk("#3a1a10"), width=2)
    d.rectangle([28, 37, 36, 39], fill=renk("#c01830"))
    d.point((39, 36), fill=renk("#5a2a18"))
    # siyah üç köşeli kaptan şapkası, altın şerit ve pembe tüy
    d.polygon([(4, 16), (32, 2), (60, 16), (50, 20), (32, 14), (14, 20)], fill=renk("#1a1018"), outline=KRK_ALTIN)
    d.line([(14, 18), (32, 12), (50, 18)], fill=KRK_ALTIN)
    d.polygon([(44, 8), (58, 0), (62, 4), (50, 12)], fill=KRK_PEMBE)
    # altın küpe
    d.ellipse([15, 34, 19, 38], outline=KRK_ALTIN)
    return im


# ---------------------------------------------------------------------------
# Parti 15 — Minik Topçu (pirinç / zeytin / turuncu)
# ---------------------------------------------------------------------------
MT = ("#3a3018", "#120e06", "#f0a040")
MT_PIRINC, MT_PIRINC_K, MT_TURUNCU, MT_KARA = renk("#e0b050"), renk("#7a5a20"), renk("#ff8a30"), renk("#2a2a30")


def top_namlusu(d, x0, y0, x1, y1, w):
    d.line([(x0, y0), (x1, y1)], fill=MT_PIRINC_K, width=w + 2)
    d.line([(x0, y0), (x1, y1)], fill=MT_PIRINC, width=w)
    d.ellipse([x1 - w / 2 - 1, y1 - w / 2 - 1, x1 + w / 2 + 1, y1 + w / 2 + 1], fill=renk("#201810"), outline=MT_PIRINC_K)


def hizli_ates():
    im, d = zemin(32, *MT)
    top_namlusu(d, 4, 26, 14, 18, 5)
    for i, (x, y) in enumerate([(19, 15), (24, 11), (28, 7)]):
        d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=MT_KARA, outline=MT_TURUNCU)
    for y, l in ((22, 5), (26, 7), (30, 4)):
        d.line([(18, y), (18 + l, y - 3)], fill=renk("#ffd060"))
    return im


def roket_ziplayisi():
    im, d = zemin(32, "#2a2a3a", "#0a0a12", "#ff9a40")
    d.arc([2, 4, 30, 40], start=200, end=330, fill=renk("#ffd060"), width=1)
    for x, y, r in ((4, 26, 2), (7, 18, 3), (12, 12, 3)):
        d.ellipse([x - r, y - r, x + r, y + r], fill=renk("#9a9aa0"))
    d.ellipse([16, 4, 22, 10], fill=MT_TURUNCU, outline=renk("#fff0a0"))
    # iniş patlaması
    for a in range(0, 360, 45):
        r = math.radians(a)
        d.line([(26, 26), (26 + math.cos(r) * 5, 26 + math.sin(r) * 4)], fill=MT_TURUNCU, width=2)
    d.ellipse([22, 22, 30, 30], fill=renk("#ffe080"))
    return im


def patlayici_yuk():
    im, d = zemin(32, "#3a1810", "#100604", "#ff6040")
    d.ellipse([7, 10, 25, 28], fill=renk("#3a1818"), outline=renk("#ff4030"))
    d.ellipse([10, 13, 15, 17], fill=renk("#8a3a3a"))
    d.rectangle([14, 6, 18, 10], fill=MT_PIRINC_K)
    d.line([(16, 6), (20, 2)], fill=renk("#c0a080"))
    d.point((21, 2), fill=renk("#ffff80"))
    d.point((22, 1), fill=renk("#ff8030"))
    for i in range(4):
        d.rectangle([3 + i * 7, 29, 6 + i * 7, 30], fill=MT_TURUNCU if i < 3 else renk("#6a3a20"))
    return im


def patlatici_atis():
    im, d = zemin(32, *MT)
    top_namlusu(d, 2, 28, 9, 21, 7)
    d.ellipse([12, 8, 24, 20], fill=MT_KARA, outline=MT_TURUNCU)
    d.ellipse([14, 10, 17, 13], fill=renk("#6a6a70"))
    for i, r in enumerate((14, 18)):
        d.arc([18 - r / 2, 14 - r, 18 + r * 1.2, 14 + r], start=-50, end=50, fill=renk("#ffd060", 220 - i * 80), width=2)
    return im


def minik_topcu_portre():
    im, d = portre_zemin("#3a3018", "#120e06", "#f0a040")
    # zeytin yeşili tulum, pirinç tokalar
    d.polygon([(0, 63), (8, 48), (56, 48), (63, 63)], fill=renk("#5a6a30"), outline=renk("#2a3010"))
    d.rectangle([20, 50, 24, 54], fill=MT_PIRINC)
    d.rectangle([40, 50, 44, 54], fill=MT_PIRINC)
    # yuvarlak yüz, çiller, kocaman sivri kulaklar
    d.polygon([(6, 26), (16, 30), (16, 36)], fill=renk("#f0b890"), outline=renk("#9a6a40"))
    d.polygon([(58, 26), (48, 30), (48, 36)], fill=renk("#f0b890"), outline=renk("#9a6a40"))
    d.ellipse([14, 16, 50, 50], fill=renk("#f0b890"), outline=renk("#9a6a40"))
    for x, y in ((22, 38), (25, 40), (40, 38), (43, 40)):
        d.point((x, y), fill=renk("#c07a50"))
    # iri yeşil gözler, sırıtış
    d.ellipse([21, 29, 29, 37], fill=renk("#ffffff"))
    d.ellipse([35, 29, 43, 37], fill=renk("#ffffff"))
    d.ellipse([24, 31, 28, 36], fill=renk("#3aa060"))
    d.ellipse([38, 31, 42, 36], fill=renk("#3aa060"))
    d.arc([26, 38, 38, 46], start=10, end=170, fill=renk("#7a2a20"), width=2)
    # deri pilot başlığı, alında gözlük; turuncu perçemler
    d.chord([12, 6, 52, 40], start=180, end=360, fill=renk("#8a5a30"), outline=renk("#4a2a10"))
    d.polygon([(14, 22), (20, 14), (24, 22)], fill=MT_TURUNCU)
    d.polygon([(40, 22), (46, 14), (50, 22)], fill=MT_TURUNCU)
    d.ellipse([20, 12, 30, 20], fill=renk("#80d0ff"), outline=MT_PIRINC)
    d.ellipse([34, 12, 44, 20], fill=renk("#80d0ff"), outline=MT_PIRINC)
    d.line([(30, 16), (34, 16)], fill=MT_PIRINC, width=2)
    # köşede top namlusu
    top_namlusu(d, 50, 62, 60, 50, 7)
    return im


# ---------------------------------------------------------------------------
# Parti 15 — Çifte Tabanca (gece mavisi / ışık altını / camgöbeği)
# ---------------------------------------------------------------------------
CT = ("#1a2230", "#06080e", "#f0e0a0")
CT_ISIK, CT_ALTIN, CT_CAM = renk("#fff4c8"), renk("#f0c860"), renk("#60e0ff")


def isik_tabanca(d, x, y, yon=1):
    d.rectangle([min(x, x + 8 * yon), y, max(x, x + 8 * yon), y + 2], fill=renk("#d8d8e0"), outline=renk("#6a6a78"))
    d.line([(x + 1 * yon, y + 3), (x, y + 6)], fill=renk("#4a4a58"), width=2)
    d.point((x + 4 * yon, y + 1), fill=CT_CAM)


def delici_isik():
    im, d = zemin(32, *CT)
    isik_tabanca(d, 2, 15)
    d.line([(11, 16), (31, 16)], fill=CT_ALTIN, width=5)
    d.line([(11, 16), (31, 16)], fill=CT_ISIK, width=2)
    for x in (18, 25):
        d.ellipse([x - 2, 11, x + 2, 21], outline=renk("#ffffff", 140))
    return im


def atesli_alev():
    im, d = zemin(32, "#2a1410", "#0a0404", "#ffb040")
    isik_tabanca(d, 2, 24)
    d.line([(10, 24), (19, 15)], fill=renk("#ff8030"), width=2)
    # artı biçimli patlama
    d.line([(14, 13), (30, 13)], fill=renk("#ff6020"), width=4)
    d.line([(22, 5), (22, 21)], fill=renk("#ff6020"), width=4)
    d.line([(14, 13), (30, 13)], fill=renk("#ffe080"), width=1)
    d.line([(22, 5), (22, 21)], fill=renk("#ffe080"), width=1)
    d.ellipse([19, 10, 25, 16], fill=renk("#fff4c0"))
    return im


def amansiz_takip():
    im, d = zemin(32, *CT)
    # atılan silüet ve arkasında soluk izler
    for k, a in ((0, 60), (5, 110), (10, 255)):
        c = renk("#c8d8f0", a)
        x = 6 + k
        d.ellipse([x + 4, 6, x + 9, 11], fill=c)
        d.polygon([(x + 3, 12), (x + 10, 12), (x + 12, 22), (x + 1, 22)], fill=c)
        d.line([(x + 3, 22), (x, 28)], fill=c, width=2)
        d.line([(x + 9, 22), (x + 13, 27)], fill=c, width=2)
    ok_ucu(d, 30, 17, 0, 5, CT_ALTIN)
    d.line([(2, 17), (28, 17)], fill=CT_ALTIN)
    return im


def kiyim_ikon():
    im, d = zemin(32, "#101a28", "#04060a", "#60e0ff")
    isik_tabanca(d, 2, 10)
    isik_tabanca(d, 2, 20)
    for i, y in enumerate((5, 9, 13, 17, 21, 25)):
        x0 = 12 + (i % 3) * 4
        d.line([(x0, y), (x0 + 6, y)], fill=CT_CAM if i % 2 else CT_ISIK, width=1)
        d.point((x0 + 6, y), fill=renk("#ffffff"))
    return im


def cifte_tabanca_portre():
    im, d = portre_zemin("#1a2230", "#06080e", "#f0e0a0")
    # uzun koyu palto, yüksek yaka, gümüş tokalar
    d.polygon([(0, 63), (6, 44), (58, 44), (63, 63)], fill=renk("#2a3040"), outline=renk("#10141c"))
    d.polygon([(10, 44), (22, 36), (24, 50)], fill=renk("#3a4458"))
    d.polygon([(54, 44), (42, 36), (40, 50)], fill=renk("#3a4458"))
    d.rectangle([30, 48, 34, 52], fill=renk("#c8d0e0"))
    # koyu tenli yüz, kısa siyah saç, keçi sakal
    d.rectangle([20, 12, 44, 40], fill=renk("#7a4a30"), outline=renk("#3a2010"))
    d.rectangle([20, 8, 44, 16], fill=renk("#141010"))
    d.polygon([(20, 16), (24, 16), (20, 22)], fill=renk("#141010"))
    d.polygon([(44, 16), (40, 16), (44, 22)], fill=renk("#141010"))
    d.rectangle([28, 35, 36, 41], fill=renk("#201410"))
    d.line([(28, 33), (36, 33)], fill=renk("#201410"))
    # kararlı bakış: ışıklı gözler
    d.rectangle([23, 23, 29, 25], fill=renk("#ffffff"))
    d.rectangle([35, 23, 41, 25], fill=renk("#ffffff"))
    d.rectangle([26, 23, 28, 25], fill=renk("#3a2a1a"))
    d.rectangle([36, 23, 38, 25], fill=renk("#3a2a1a"))
    d.line([(22, 21), (29, 20)], fill=renk("#141010"), width=2)
    d.line([(35, 20), (42, 21)], fill=renk("#141010"), width=2)
    # iki yanda ışık tabancaları
    for x, yon in ((2, 1), (61, -1)):
        isik_tabanca(d, x, 52, yon)
        d.ellipse([x + 8 * yon - 3, 50, x + 8 * yon + 3, 56], fill=renk("#fff4c8", 150))
    return im


def parti15_ikonlari():
    return {
        "korsan_kralice_0": cifte_atis(), "korsan_kralice_1": salinim(), "korsan_kralice_2": yagmur_yagdir(),
        "korsan_kralice_3": kursun_zamani(),
        "minik_topcu_0": hizli_ates(), "minik_topcu_1": roket_ziplayisi(), "minik_topcu_2": patlayici_yuk(),
        "minik_topcu_3": patlatici_atis(),
        "cifte_tabanca_0": delici_isik(), "cifte_tabanca_1": atesli_alev(), "cifte_tabanca_2": amansiz_takip(),
        "cifte_tabanca_3": kiyim_ikon(),
    }


PARTI15_PORTRELER = [("korsan_kralice", korsan_kralice_portre), ("minik_topcu", minik_topcu_portre),
                     ("cifte_tabanca", cifte_tabanca_portre)]




# ===========================================================================
# Parti 16: Buhar Golemi, Demir Boynuz, Sis Nişancısı, Nehir Oburu
# ===========================================================================
BG = ("#3a2a14", "#100a04", "#ffd060")
BG_PIRINC, BG_PIRINC_K, BG_BUHAR, BG_SIMSEK = renk("#d8a040"), renk("#6a4410"), renk("#e8f0f8"), renk("#fff080")


def simsek(d, noktalar, c=None, w=1):
    d.line(noktalar, fill=c or BG_SIMSEK, width=w)


def roket_kancasi():
    im, d = zemin(32, *BG)
    # zincir (çapraz), uçta pirinç pençe
    for i in range(6):
        x, y = 4 + i * 3, 27 - i * 3
        d.ellipse([x - 1, y - 1, x + 1, y + 1], outline=renk("#a0a0a8"))
    d.polygon([(21, 10), (27, 4), (30, 7), (24, 13)], fill=BG_PIRINC, outline=BG_PIRINC_K)
    d.line([(26, 5), (30, 2)], fill=BG_PIRINC, width=2)
    d.line([(29, 6), (31, 9)], fill=BG_PIRINC, width=2)
    # buhar ve kıvılcım
    d.ellipse([2, 24, 8, 30], fill=renk("#e8f0f8", 120))
    simsek(d, [(18, 6), (20, 9), (18, 11)])
    return im


def asiri_yuk():
    im, d = zemin(32, "#3a2010", "#100804", "#ffb050")
    # basınç göstergesi, ibre kırmızıda
    d.ellipse([5, 7, 27, 29], fill=renk("#f0e8d0"), outline=BG_PIRINC_K, width=2)
    d.arc([8, 10, 24, 26], start=180, end=270, fill=renk("#60c060"), width=2)
    d.arc([8, 10, 24, 26], start=270, end=360, fill=renk("#e04030"), width=2)
    d.line([(16, 18), (24, 12)], fill=renk("#202020"), width=2)
    d.ellipse([14, 16, 18, 20], fill=BG_PIRINC)
    # buhar üstten fışkırır
    for x in (8, 16, 24):
        d.ellipse([x - 3, 1, x + 3, 6], fill=renk("#ffffff", 150))
    return im


def guc_yumrugu():
    im, d = zemin(32, "#3a1a08", "#100602", "#ff9030")
    # kocaman pirinç yumruk, turuncu parıltı
    d.ellipse([3, 3, 29, 29], fill=renk("#ff7020", 60))
    d.rectangle([8, 10, 24, 24], fill=BG_PIRINC, outline=BG_PIRINC_K)
    for x in (8, 12, 16, 20):
        d.rectangle([x, 7, x + 3, 12], fill=renk("#e8b050"), outline=BG_PIRINC_K)
    d.rectangle([10, 24, 22, 29], fill=renk("#8a6020"), outline=BG_PIRINC_K)
    for x, y in ((10, 14), (21, 14), (10, 21), (21, 21)):
        d.point((x, y), fill=renk("#fff0c0"))
    d.line([(14, 15), (18, 15)], fill=renk("#ffe080"))
    return im


def statik_alan():
    im, d = zemin(32, "#1a2040", "#060812", "#fff080")
    d.ellipse([2, 2, 30, 30], outline=renk("#80c0ff"), width=2)
    d.ellipse([6, 6, 26, 26], outline=renk("#80c0ff", 120))
    d.polygon([(18, 3), (10, 17), (15, 17), (12, 29), (22, 13), (17, 13), (20, 3)], fill=BG_SIMSEK, outline=renk("#c09020"))
    for a in range(0, 360, 60):
        x, y = 16 + math.cos(math.radians(a)) * 13, 16 + math.sin(math.radians(a)) * 13
        d.point((x, y), fill=renk("#ffffff"))
    return im


def buhar_golemi_portre():
    im, d = portre_zemin("#3a2a14", "#100a04", "#ffd060")
    # gövde: kazan göğüs, perçinler
    d.rectangle([4, 46, 60, 63], fill=renk("#a07030"), outline=BG_PIRINC_K)
    for x in range(8, 60, 8):
        d.point((x, 50), fill=renk("#f0d090"))
    # kutu kafa
    d.rectangle([14, 12, 50, 44], fill=BG_PIRINC, outline=BG_PIRINC_K, width=2)
    d.rectangle([14, 12, 50, 16], fill=renk("#e8c070"))
    for x, y in ((17, 15), (47, 15), (17, 41), (47, 41)):
        d.point((x, y), fill=renk("#5a3a10"))
    # yuvarlak sarı gözler
    for x in (20, 36):
        d.ellipse([x, 20, x + 9, 29], fill=renk("#2a1a08"), outline=BG_PIRINC_K)
        d.ellipse([x + 2, 22, x + 7, 27], fill=BG_SIMSEK)
        d.point((x + 3, 23), fill=renk("#ffffff"))
    # ızgara ağız
    d.rectangle([22, 33, 42, 39], fill=renk("#2a1a08"))
    for x in range(24, 42, 4):
        d.line([(x, 33), (x, 39)], fill=BG_PIRINC_K)
    # kafada baca ve buhar
    d.rectangle([42, 4, 47, 12], fill=renk("#6a6a70"), outline=renk("#303034"))
    d.ellipse([40, 0, 50, 6], fill=renk("#ffffff", 160))
    d.ellipse([48, 0, 58, 5], fill=renk("#ffffff", 100))
    # yanda anten şimşeği
    simsek(d, [(8, 22), (11, 26), (8, 30)], w=2)
    simsek(d, [(56, 22), (53, 26), (56, 30)], w=2)
    return im


DB = ("#3a1610", "#100604", "#ffb060")
DB_DEMIR, DB_DEMIR_K, DB_POST, DB_YESIL = renk("#9aa0a8"), renk("#3a3e44"), renk("#6a3a24"), renk("#80f080")


def ezme():
    im, d = zemin(32, *DB)
    # iki yumruk yere iner, çatlak dalga
    d.rectangle([7, 4, 14, 13], fill=DB_POST, outline=renk("#2a140a"))
    d.rectangle([18, 4, 25, 13], fill=DB_POST, outline=renk("#2a140a"))
    d.line([(2, 22), (30, 22)], fill=renk("#8a6a4a"))
    d.arc([2, 16, 30, 30], start=180, end=360, fill=renk("#ffc080"), width=2)
    for x, y in ((6, 20), (16, 18), (26, 20)):
        d.line([(x, y + 3), (x - 2, y + 8)], fill=renk("#ffe0b0"))
        d.line([(x, y + 3), (x + 2, y + 8)], fill=renk("#ffe0b0"))
    return im


def kafa_atma():
    im, d = zemin(32, "#3a1a10", "#100604", "#ffb060")
    # boynuzlu kafa sağa saldırıyor, toz izi
    d.ellipse([12, 10, 24, 24], fill=DB_POST, outline=renk("#2a140a"))
    d.polygon([(20, 11), (28, 4), (26, 11)], fill=DB_DEMIR, outline=DB_DEMIR_K)
    d.polygon([(20, 23), (28, 29), (26, 22)], fill=DB_DEMIR, outline=DB_DEMIR_K)
    for i in range(3):
        d.line([(2, 13 + i * 4), (10, 13 + i * 4)], fill=renk("#c0a080", 200 - i * 50))
    ok_ucu(d, 31, 17, 0, 5, renk("#ffe0a0"))
    return im


def cigneme():
    im, d = zemin(32, "#2a1a10", "#0a0604", "#d0a070")
    # yerde toz halkası, nal izleri
    d.ellipse([2, 8, 30, 30], outline=renk("#c0a080"), width=2)
    d.ellipse([7, 13, 25, 25], outline=renk("#8a6a4a"))
    for x, y in ((10, 16), (19, 20)):
        d.arc([x, y, x + 6, y + 6], start=200, end=340, fill=DB_DEMIR, width=2)
    for x, y in ((4, 6), (26, 5), (16, 3)):
        d.ellipse([x, y, x + 3, y + 3], fill=renk("#d8c0a0", 160))
    return im


def kirilmaz_irade():
    im, d = zemin(32, "#3a2008", "#100802", "#ffd060")
    d.ellipse([3, 3, 29, 29], fill=renk("#ffb030", 70))
    # kırılan zincir halkaları
    d.ellipse([4, 12, 12, 20], outline=DB_DEMIR, width=2)
    d.ellipse([20, 12, 28, 20], outline=DB_DEMIR, width=2)
    d.line([(13, 14), (15, 12)], fill=renk("#ffffff"))
    d.line([(17, 20), (19, 18)], fill=renk("#ffffff"))
    simsek(d, [(16, 4), (14, 10), (18, 12), (15, 18)], renk("#ffe080"), 2)
    for x, y in ((14, 24), (18, 26), (10, 26), (22, 24)):
        d.point((x, y), fill=renk("#ffd060"))
    return im


def demir_boynuz_portre():
    im, d = portre_zemin("#3a1610", "#100604", "#ffb060")
    # omuzlarda demir pauldron
    d.polygon([(0, 63), (2, 48), (62, 48), (63, 63)], fill=renk("#5a3020"), outline=renk("#200a04"))
    d.rectangle([2, 46, 16, 56], fill=DB_DEMIR, outline=DB_DEMIR_K)
    d.rectangle([48, 46, 62, 56], fill=DB_DEMIR, outline=DB_DEMIR_K)
    # geniş boğa kafası
    d.polygon([(16, 14), (48, 14), (52, 30), (44, 46), (20, 46), (12, 30)], fill=DB_POST, outline=renk("#2a140a"))
    # demir kaplı boynuzlar
    d.polygon([(16, 16), (2, 8), (4, 2), (20, 12)], fill=renk("#e8d8b8"), outline=renk("#6a5a40"))
    d.polygon([(48, 16), (62, 8), (60, 2), (44, 12)], fill=renk("#e8d8b8"), outline=renk("#6a5a40"))
    d.rectangle([6, 4, 10, 9], fill=DB_DEMIR)
    d.rectangle([54, 4, 58, 9], fill=DB_DEMIR)
    # kızgın gözler
    d.polygon([(20, 24), (28, 26), (20, 28)], fill=renk("#ffd060"))
    d.polygon([(44, 24), (36, 26), (44, 28)], fill=renk("#ffd060"))
    # açık burun ve kırık burun halkası
    d.ellipse([22, 34, 42, 46], fill=renk("#9a6a54"), outline=renk("#2a140a"))
    d.ellipse([26, 37, 30, 41], fill=renk("#200a04"))
    d.ellipse([34, 37, 38, 41], fill=renk("#200a04"))
    d.arc([27, 40, 37, 50], start=20, end=160, fill=DB_DEMIR, width=2)
    d.point((26, 44), fill=renk("#ffffff"))
    # alında küçük demir plaka
    d.rectangle([28, 15, 36, 20], fill=DB_DEMIR, outline=DB_DEMIR_K)
    return im


SN = ("#0e1e18", "#020604", "#60ffb0")
SN_SIS, SN_ALTIN, SN_YESIL = renk("#203a30"), renk("#f0c860"), renk("#80ffc0")


def delen_karanlik():
    im, d = zemin(32, *SN)
    d.line([(2, 26), (30, 6)], fill=renk("#0a1410"), width=6)
    d.line([(2, 26), (30, 6)], fill=renk("#40c890"), width=3)
    d.line([(2, 26), (30, 6)], fill=renk("#e0fff0"), width=1)
    # yoldaki dost (yeşil artı) ve düşman (kırmızı kıvılcım)
    d.line([(9, 17), (13, 17)], fill=SN_YESIL, width=2)
    d.line([(11, 15), (11, 19)], fill=SN_YESIL, width=2)
    d.ellipse([20, 9, 26, 15], outline=renk("#ff6060"))
    return im


def son_kucak():
    im, d = zemin(32, "#101a16", "#020404", "#60ffb0")
    # kara sis küresi, dallar uzanıyor
    for a in range(0, 360, 45):
        x, y = 16 + math.cos(math.radians(a)) * 13, 16 + math.sin(math.radians(a)) * 13
        d.line([(16, 16), (x, y)], fill=renk("#40a080"), width=1)
    d.ellipse([8, 8, 24, 24], fill=renk("#0a0e0c"), outline=renk("#40c890"))
    d.ellipse([12, 12, 20, 20], fill=renk("#183028"))
    d.point((15, 14), fill=SN_YESIL)
    return im


def kara_sis():
    im, d = zemin(32, "#141e1a", "#040806", "#a0ffd0")
    for x, y, r in ((9, 20, 7), (18, 16, 8), (25, 22, 6), (14, 25, 6)):
        d.ellipse([x - r, y - r, x + r, y + r], fill=renk("#2a4a40", 200))
    for x, y, r in ((10, 19, 4), (19, 15, 5)):
        d.ellipse([x - r, y - r, x + r, y + r], fill=renk("#3a6a5a", 160))
    # sisin içinde parlayan iki göz
    d.rectangle([13, 15, 15, 16], fill=SN_YESIL)
    d.rectangle([19, 15, 21, 16], fill=SN_YESIL)
    return im


def safak_golgesi():
    im, d = zemin(32, "#2a2410", "#080602", "#f0c860")
    d.polygon([(0, 13), (32, 9), (32, 23), (0, 19)], fill=renk("#f0c860", 120))
    d.polygon([(0, 15), (32, 13), (32, 19), (0, 17)], fill=renk("#fff4c0"))
    d.ellipse([2, 10, 12, 22], fill=renk("#ffffff", 200))
    # kalkan alan dost (yeşil kabuk)
    d.arc([18, 22, 28, 32], start=180, end=360, fill=SN_YESIL, width=2)
    return im


def sis_nisancisi_portre():
    im, d = portre_zemin("#0e1e18", "#020604", "#60ffb0")
    # koyu yeşil pelerin, altın tokalar
    d.polygon([(0, 63), (6, 42), (58, 42), (63, 63)], fill=renk("#13261f"), outline=renk("#04100a"))
    d.ellipse([28, 44, 36, 52], fill=SN_ALTIN, outline=renk("#6a5010"))
    # kapüşon
    d.polygon([(12, 44), (10, 18), (20, 6), (44, 6), (54, 18), (52, 44)], fill=renk("#1c3a30"), outline=renk("#04100a"))
    # yüz (gölgede), altın taç bandı
    d.rectangle([20, 16, 44, 42], fill=renk("#c89a7a"), outline=renk("#5a3a2a"))
    d.rectangle([20, 16, 44, 19], fill=SN_ALTIN)
    d.polygon([(30, 16), (32, 12), (34, 16)], fill=SN_ALTIN)
    # sis yeşili parlayan gözler
    d.rectangle([24, 25, 29, 28], fill=renk("#0a1a14"))
    d.rectangle([35, 25, 40, 28], fill=renk("#0a1a14"))
    d.rectangle([25, 26, 28, 27], fill=SN_YESIL)
    d.rectangle([36, 26, 39, 27], fill=SN_YESIL)
    d.line([(29, 36), (35, 36)], fill=renk("#7a4a3a"))
    # yanaktan süzülen sis
    for x, y in ((8, 28), (54, 30), (6, 36), (58, 22)):
        d.ellipse([x - 3, y - 2, x + 3, y + 2], fill=renk("#60ffb0", 90))
    # omuzda kalıntı topunun ağzı
    d.rectangle([46, 38, 62, 46], fill=renk("#2a2a2a"), outline=SN_ALTIN)
    d.ellipse([56, 37, 63, 47], fill=renk("#0a0a0a"), outline=SN_ALTIN)
    return im


NO = ("#1a3020", "#060c08", "#a0e080")
NO_TEN, NO_TEN_K, NO_DIL, NO_SU = renk("#5a7a4a"), renk("#203018"), renk("#f080a0"), renk("#60b0e0")


def dil_kamcisi():
    im, d = zemin(32, *NO)
    d.line([(3, 26), (10, 20), (18, 18), (26, 10)], fill=NO_DIL, width=4)
    d.line([(3, 26), (10, 20), (18, 18), (26, 10)], fill=renk("#ffc0d0"), width=1)
    d.ellipse([23, 5, 31, 13], fill=renk("#ff90b0"), outline=renk("#a04060"))
    # salya damlaları
    for x, y in ((12, 26), (20, 24)):
        d.ellipse([x, y, x + 2, y + 3], fill=renk("#c0f0a0"))
    return im


def derinlere_dalis():
    im, d = zemin(32, "#102838", "#040a10", "#80d0ff")
    d.ellipse([3, 18, 29, 30], outline=NO_SU, width=2)
    d.ellipse([9, 21, 23, 27], outline=renk("#a0e0ff"))
    # yukarı fışkıran su ve aşağı inen ok
    for x in (8, 16, 24):
        d.polygon([(x - 2, 22), (x, 10), (x + 2, 22)], fill=renk("#a0e0ff", 200))
    d.line([(16, 2), (16, 10)], fill=renk("#ffffff"), width=2)
    ok_ucu(d, 16, 13, math.pi / 2, 5, renk("#ffffff"))
    return im


def kalin_deri():
    im, d = zemin(32, "#20281e", "#080a08", "#c0c8b0")
    # pullu deri kalkanı
    d.polygon([(16, 3), (28, 8), (26, 22), (16, 30), (6, 22), (4, 8)], fill=renk("#7a8a70"), outline=renk("#2a3428"))
    for y in range(8, 26, 5):
        for x in range(8, 26, 6):
            d.arc([x, y, x + 6, y + 5], start=0, end=180, fill=renk("#a8b898"))
    d.line([(10, 10), (14, 6)], fill=renk("#ffffff", 120))
    return im


def yutma_ikon():
    im, d = zemin(32, "#2a1a20", "#0a0608", "#f080a0")
    # kocaman açık ağız
    d.ellipse([2, 6, 30, 28], fill=NO_TEN, outline=NO_TEN_K)
    d.ellipse([5, 12, 27, 26], fill=renk("#3a0a14"))
    d.ellipse([10, 18, 22, 26], fill=NO_DIL)
    for x in range(7, 26, 4):
        d.polygon([(x, 12), (x + 2, 12), (x + 1, 15)], fill=renk("#f0f0e0"))
    # içeri çekilen küçük silüet
    d.ellipse([14, 14, 18, 18], fill=renk("#e0e0ff", 160))
    return im


def nehir_oburu_portre():
    im, d = portre_zemin("#1a3020", "#060c08", "#a0e080")
    # su, gövde
    d.rectangle([0, 54, 63, 63], fill=renk("#2a5a7a"))
    d.polygon([(0, 56), (4, 44), (60, 44), (63, 56)], fill=renk("#3a5030"), outline=NO_TEN_K)
    # çok geniş yayın balığı-kurbağa kafası
    d.ellipse([4, 16, 60, 54], fill=NO_TEN, outline=NO_TEN_K)
    d.ellipse([10, 34, 54, 52], fill=renk("#a0b080"))
    # dev ağız çizgisi
    d.arc([8, 26, 56, 50], start=10, end=170, fill=renk("#2a1a10"), width=2)
    # çıkık gözler
    for x in (12, 40):
        d.ellipse([x, 14, x + 12, 26], fill=renk("#e8e090"), outline=NO_TEN_K)
        d.rectangle([x + 4, 18, x + 8, 22], fill=renk("#101010"))
    # yosun bıyıklar
    d.line([(12, 40), (2, 44), (0, 52)], fill=renk("#4a8a3a"), width=2)
    d.line([(52, 40), (62, 44), (63, 52)], fill=renk("#4a8a3a"), width=2)
    # geniş kenarlı sazdan şapka
    d.polygon([(6, 14), (58, 14), (50, 10), (14, 10)], fill=renk("#c8a860"), outline=renk("#6a5020"))
    d.polygon([(20, 10), (24, 2), (40, 2), (44, 10)], fill=renk("#d8b870"), outline=renk("#6a5020"))
    d.line([(20, 9), (44, 9)], fill=renk("#a03030"), width=2)
    # dilin ucu
    d.ellipse([28, 46, 36, 52], fill=NO_DIL)
    return im


def parti16_ikonlar():
    return {
        "buhar_golemi_0": roket_kancasi(), "buhar_golemi_1": asiri_yuk(), "buhar_golemi_2": guc_yumrugu(),
        "buhar_golemi_3": statik_alan(),
        "demir_boynuz_0": ezme(), "demir_boynuz_1": kafa_atma(), "demir_boynuz_2": cigneme(),
        "demir_boynuz_3": kirilmaz_irade(),
        "sis_nisancisi_0": delen_karanlik(), "sis_nisancisi_1": son_kucak(), "sis_nisancisi_2": kara_sis(),
        "sis_nisancisi_3": safak_golgesi(),
        "nehir_oburu_0": dil_kamcisi(), "nehir_oburu_1": derinlere_dalis(), "nehir_oburu_2": kalin_deri(),
        "nehir_oburu_3": yutma_ikon(),
    }


PARTI16_PORTRE = [("buhar_golemi", buhar_golemi_portre), ("demir_boynuz", demir_boynuz_portre),
                  ("sis_nisancisi", sis_nisancisi_portre), ("nehir_oburu", nehir_oburu_portre)]


if __name__ == "__main__":
    import sys
    if sys.argv[1:] == ["esya"]:
        esya_ikonlari()  # yalnız eşya simgeleri (yetenek/portreleri yeniden yazmadan)
    else:
        main()

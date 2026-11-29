"""Kor Kız minik modeli (client/model/sampiyon/KorKizModeli): 128x64 model pikseli, 2 kat çözünürlük (256x128).
Sol üst çeyrek ortak minik gövde (_minik.minik_govde + yüz), geri kalanı kızın parçaları. Renkler skin ve portreyle aynı
aileden (araclar/skinler.py → kor_kiz, resimler.py → kor_kiz_portre): kızıl-turuncu saç, açık ten, yeşil gözler, mor-pembe
elbise, beyaz yaka, altın tokalar; oyuncak ayı kahverengi, yamalı.

Yerleşim (model pikseli; Java'daki texOffs):
    saç kabuğu 9x5x8 (64,0) · topuz (NesneParcalari.kure 3.5/2.5) (98,0) (110,0) (98,6) · toka 1x2x1.5 (120,0)
    ense saçı 8x3x1 (110,6) · göz kapakları 2.5x2.5 (120,12) (124,12)
    yaka 8x1x5 (64,13) · yaka kanadı 3x2x0.5 (90,13) · etek 8x2.5x5.5 (64,20) · dantel 8x0.5x5.5 (91,20)
    ayı: kafa 2.5x2x2 (0,32) · gövde 2.5x2.5x2 (9,32) · kulak 1x1x0.5 (18,32) · burun 1x1x0.5 (21,32) · kol 1x1.5x1 (24,32)
         bacak 1x1x1 (28,32)
    kor (kure 2/1.5) (34,32) (41,32) (47,32) · alev 2x3 (54,32) + (58,32)
"""
import math

from _minik import *

TEN, TEN_K = hex_("f0c8a8"), hex_("c89878")
SAC, SAC_K = hex_("d0401a"), hex_("7a1a0a")
MOR, MOR_K = hex_("8a2a6a"), hex_("5a1a44")
BEYAZ = hex_("f4ece4")
ALTIN = hex_("ffd040")
GOZ, IRIS = hex_("1a3a1a"), hex_("3aaa3a")
YANAK = hex_("ff8a8a")
AYAKKABI = hex_("4a1a1a")
AYI, AYI_A = hex_("8a5a30"), hex_("c8945a")
YAMA = hex_("5a7ab0")
KOR, KOR_A = hex_("ff7a20"), hex_("fff0a0")


def uret():
    t = Tuval()
    minik_govde(t, ten=TEN, giysi=MOR, bacak=TEN, ayak=AYAKKABI, kafa=duz(TEN, 0.06, 1), pence=duz(TEN, 0.06, 4), tohum=22)
    minik_yuz(t, TEN, goz=GOZ, iris=IRIS, ifade="neseli", yanak=YANAK, agiz="gulumseme", alin_golgesi=True)
    yuz_ek(t)
    goz_kapagi_dokusu(t, 120, 12, TEN, hex_("5a3020"))
    kafa_ciz(t)
    bacak(t)
    govde_ciz(t)
    sac(t)
    yaka(t)
    etek(t)
    ayi(t)
    kor(t)
    t.kaydet("kor_kiz")


# --- Kafa ve saç -----------------------------------------------------------------------------------------------------

def yuz_ek(t):
    """Yeşil gözleri büyüt (iris iki satır), burnun iki yanında çil."""
    x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, "on")
    for gx, _ in GOZLER:
        for i in (1, 2, 3):
            t.koy(x0 + gx + i, y0 + 7, ton(IRIS, -0.3))
            t.koy(x0 + gx + i, y0 + 8, IRIS)
        t.koy(x0 + gx + 2, y0 + 9, ton(IRIS, -0.6))
    for (x, y) in ((5, 11), (6, 12), (12, 11), (11, 12)):
        t.koy(x0 + x, y0 + y, ton(TEN, -0.7))


def kafa_ciz(t):
    for ad in ("sag", "sol", "arka", "ust"):
        x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, ad)
        for x in range(x0, x1):
            for y in range(y0, y1 if ad in ("arka", "ust") else y0 + 10):
                t.koy(x, y, sac_rengi(SAC, x, y, 4, 0.1 - 0.04 * (y - y0)))


def sac(t):
    sac_kabugu(t, 64, 0, SAC, SAC_K, tohum=16)
    # topuzlar: saç dokulu küre (kure_boya ışığı, kuşak yerine sarım çizgisi)
    kure_boya(t, ((98, 0, 3.5, 2.5, 2.5), (-1.75, -1.25, -1.25)), ((110, 0, 2.5, 3.5, 2.5), (-1.25, -1.75, -1.25)),
              ((98, 6, 2.5, 2.5, 3.5), (-1.25, -1.25, -1.75)), yaricap=1.9, tohum=17, renk=ton(SAC, 0.1)[:3], kusak=SAC_K)
    t.kutu(120, 0, 1, 2, 1.5, duz(ALTIN, 0.12, 18), kenar=0.4)
    x0, y0, x1, y1 = t.yuz(120, 0, 1, 2, 1.5, "on")
    t.koy(x0, y0, ton(ALTIN, 1.3))
    # ense saçı: küt kesim, tutam çizgili, alt kenar düz koyu
    def ense(x, y, en, boy, yuz):
        return SAC, 0.2 - 0.6 * y / max(1, boy - 1) - (0.5 if (x + y // 3) % 3 == 0 else 0)
    t.kutu(110, 6, 8, 3, 1, ense, isik=False, kenar=0.25)


# --- Gövde -----------------------------------------------------------------------------------------------------------

def bacak(t):
    """Bacak: üstte ten, ortada beyaz çorap şeridi (kıvrık), altta koyu ayakkabı (minik_govde boyar)."""
    u, v, w, h, d = 36, 16, 3, 4, 3
    for ad in ("sag", "on", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        boy = y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y0 + boy // 2 - 1):
                t.koy(x, y, ton(TEN, 0.1 - 0.15 * (y - y0)))
            t.koy(x, y0 + boy // 2 - 1, ton(BEYAZ, 0.2))
            t.koy(x, y0 + boy // 2, ton(BEYAZ, -0.2 if (x % 2) else 0.1))
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "ust")
    t.boya((x0, y0, x1, y1), ton(TEN, -0.3))


def govde_ciz(t):
    """Elbise: önde üç küçük altın düğme, belde koyu dikiş; kolun ucunda beyaz manşet (pati ten rengi kalır)."""
    u, v, w, h, d = 0, 16, 7, 7, 4
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")
    for y in (4, 7, 10):
        t.koy(x0 + 6, y0 + y, ton(ALTIN, 0.3))
        t.koy(x0 + 7, y0 + y, ton(ALTIN, -0.3))
    for ad in ("on", "sag", "sol", "arka"):
        a = t.yuz(u, v, w, h, d, ad)
        t.dikis(a[0], a[1] + 11, a[2] - 1, a[1] + 11, ton(MOR_K, -0.4), 2)
    for (u, v, w, h, d) in ((24, 16, 2, 6, 2), (48, 16, 3, 9, 3)):
        for ad in ("on", "sag", "sol", "arka"):
            x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
            pati = y1 - 2 * t.o
            for x in range(x0, x1):
                t.koy(x, pati - 1, ton(BEYAZ, -0.3))
                t.koy(x, pati - 2, ton(BEYAZ, 0.2))


def yaka(t):
    t.kutu(64, 13, 8, 1, 5, duz(BEYAZ, 0.08, 30), kenar=0.3)
    # kanat: yuvarlak köşeli beyaz yaka, kenarı ince dikişli
    t.kutu(90, 13, 3, 2, 0.5, duz(BEYAZ, 0.06, 31), kenar=0.25)
    for ad in ("on", "arka"):
        x0, y0, x1, y1 = t.yuz(90, 13, 3, 2, 0.5, ad)
        t.sil(x0, y1 - 1)
        t.sil(x1 - 1, y1 - 1)
        t.dikis(x0 + 1, y1 - 2, x1 - 2, y1 - 2, ton(BEYAZ, -0.6), 2)


def etek(t):
    u, v, w, h, d = 64, 20, 8, 2.5, 5.5

    def f(x, y, en, boy, yuz):
        k = 0.25 if x % 4 == 1 else (-0.4 if x % 4 == 3 else 0)
        return MOR, k + (gur(x, y, 34) - 0.5) * 0.12

    t.kutu(u, v, w, h, d, f, kenar=0.2)
    t.cerceve(t.yuz(u, v, w, h, d, "ust"), ton(MOR, -0.3))
    t.cerceve(t.yuz(u, v, w, h, d, "alt"), ton(MOR, -0.6))
    # dantel: beyaz, alt kenarı fistolu (delikli)
    u, v, w, h, d = 91, 20, 8, 0.5, 5.5
    t.kutu(u, v, w, h, d, lambda x, y, en, boy, yuz: (BEYAZ, 0.1 - 0.5 * (x % 3 == 0)), isik=False, kenar=0)
    t.cerceve(t.yuz(u, v, w, h, d, "ust"), ton(BEYAZ, -0.2))
    t.cerceve(t.yuz(u, v, w, h, d, "alt"), ton(BEYAZ, -0.5))


# --- Oyuncak ayı ve kor ------------------------------------------------------------------------------------------------

def ayi(t):
    """Oyuncak ayı: kahverengi kısa tüy, açık ağız-burun, düğme gözler, göbekte mavi yama ve dikişler."""
    tuy = kurk(AYI, 70, 0.15)
    for (u, v, w, h, d) in ((0, 32, 2.5, 2, 2), (9, 32, 2.5, 2.5, 2), (18, 32, 1, 1, 0.5), (24, 32, 1, 1.5, 1), (28, 32, 1, 1, 1)):
        t.kutu(u, v, w, h, d, tuy, kenar=0.3)
    t.kutu(21, 32, 1, 1, 0.5, duz(AYI_A, 0.08, 71), kenar=0.25)
    x0, y0, x1, y1 = t.yuz(21, 32, 1, 1, 0.5, "on")
    t.koy(x0, y0, ton(AYI, -1.6))                            # burun ucu
    t.koy(x0 + 1, y0, ton(AYI, -1.6))
    x0, y0, x1, y1 = t.yuz(18, 32, 1, 1, 0.5, "on")          # kulak içi
    t.koy(x0 + 1, y0 + 1, ton(AYI_A, 0.2))
    # kafa: düğme gözler, bir kulağın yanında dikiş
    x0, y0, x1, y1 = t.yuz(0, 32, 2.5, 2, 2, "on")           # 5x4
    t.koy(x0 + 1, y0 + 1, (20, 14, 10))
    t.koy(x0 + 3, y0 + 1, (20, 14, 10))
    t.koy(x0 + 3, y0, ton(AYI_A, 0.6))
    t.dikis(x0, y0 + 3, x0 + 1, y0 + 3, ton(AYI_A, 0.5), 1)
    # gövde: göbekte mavi yama, iri dikiş
    x0, y0, x1, y1 = t.yuz(9, 32, 2.5, 2.5, 2, "on")         # 5x5
    for x in range(1, 4):
        for y in range(1, 4):
            t.koy(x0 + x, y0 + y, ton(YAMA, 0.2 - 0.2 * y))
    t.dikis(x0 + 1, y0 + 1, x0 + 3, y0 + 1, ton(BEYAZ, -0.1), 2)
    t.dikis(x0 + 1, y0 + 3, x0 + 3, y0 + 3, ton(BEYAZ, -0.1), 2)


def kor(t):
    kure_boya(t, ((34, 32, 2, 1.5, 1.5), (-1, -0.75, -0.75)), ((41, 32, 1.5, 2, 1.5), (-0.75, -1, -0.75)),
              ((47, 32, 1.5, 1.5, 2), (-0.75, -0.75, -1)), yaricap=1.1, tohum=80, renk=KOR, kusak=hex_("ffb040"))
    # alev: tabanda turuncu, ortada sarı, uçta kızıl dil; dış kenar saydam (sivri)
    for (uu, vv, w, h, d, ad) in ((54, 32, 2, 3, 0, "on"), (58, 32, 0, 3, 2, "sag")):
        x0, y0, x1, y1 = t.yuz(uu, vv, w, h, d, ad)          # 4x6
        desen = ["..#.", ".##.", ".#O#", "#OO#", "#OO#", ".##."]
        for y, satir in enumerate(desen):
            for x, c in enumerate(satir):
                if c == "O":
                    t.koy(x0 + x, y0 + y, KOR_A)
                elif c == "#":
                    t.koy(x0 + x, y0 + y, ton(KOR, 0.3) if y > 1 else ton(hex_("e02010"), 0.2))

"""Küçük Çekiç minik modeli (client/model/sampiyon/KucukCekicModeli): 128x64 model pikseli, 2 kat çözünürlük (256x128).
Sol üst çeyrek ortak minik gövde (_minik.minik_govde + yüz), geri kalanı demirci kızın parçaları. Renkler skin ve portreyle
aynı aileden (araclar/skinler.py → kucuk_cekic, resimler.py → kucuk_cekic_portre): açık ten, sarı saç, mavi giysi, gümüş
göğüslük ve kalkan, altın taç bandı.

Yerleşim (model pikseli; Java'daki texOffs):
    saç kabuğu 9x5x8 (64,0) · taç bandı 9x1.5x8 (64,14) · taç 3x2x0.5 (100,0) · göz kapakları 2.5x2.5 (100,6) (104,6)
    örgü boğumu 2x3x2 (108,0) · kurdele 2x1x2 (116,0) · püskül 2x2x2 (108,6)
    göğüslük 6x4x1 (64,24) · kemer 7x1x4 (80,24) · etek 8x2x5 (64,32)
    kalkan 7x5x1 (92,32) + 5x7x1 (108,32) · göbek 2x2x1 (120,32)
    çekiç: sap 1.5x19x1.5 (0,32) · baş 4x4x7 (8,32) · vurma yüzü 5x5x1 (8,44) · bilezik 4x4x1 (20,44) · yaka 3x1x3 (30,32)
           topuz 2x1.5x2 (30,37) · sargı 1.5x4x1.5 (44,32)
"""
import math

from _minik import *

TEN, TEN_K = hex_("f8d0b0"), hex_("e0a888")
SAC, SAC_K, SAC_A = hex_("f0c858"), hex_("b88a2c"), hex_("fff0b0")
GOZ, IRIS = hex_("1a1830"), hex_("3a68d0")
PEMBE = hex_("f4949a")
MAVI, MAVI_K = hex_("3a70c0"), hex_("1e3c78")
GUMUS = hex_("c4c8d8")
CELIK = hex_("8a94a8")
ALTIN = hex_("f0c04a")
YAKUT = hex_("d83040")
DERI = hex_("6a4024")
AHSAP = hex_("8a5a34")
CIZME = hex_("5a3a20")


def uret():
    t = Tuval()
    minik_govde(t, ten=TEN, giysi=MAVI, bacak=MAVI_K, ayak=CIZME, kafa=duz(TEN, 0.06, 1), pence=duz(TEN, 0.08, 4), tohum=41)
    kafa_ciz(t)
    yuz_ciz(t)
    govde_ciz(t)
    kollar(t)
    sac_kabugu(t, 64, 0, SAC, SAC_K)
    tac(t)
    orgu_boya(t, 108, 0, SAC, SAC_A, MAVI, MAVI_K)
    goz_kapagi_dokusu(t, 100, 6, TEN, GOZ)
    gogusluk(t)
    kemer(t)
    etek(t)
    yuvarlak_kalkan_boya(t, 92, 32, GUMUS, ALTIN)
    cekic(t)
    t.kaydet("kucuk_cekic")


# --- Kafa ------------------------------------------------------------------------------------------------------------

def kafa_ciz(t):
    """Kafanın saç kabuğunun altında kalan yanları ve ensesi: ense saçla, yanların alt arkası saç, önü ten (çene)."""
    for ad in ("sag", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, ad)
        for x in range(x0, x1):
            for y in range(y0, y1):
                ic = x - x0
                arka = ad == "arka" or (ad == "sag" and ic < 9) or (ad == "sol" and ic >= 7)
                if arka or y < y0 + 10:
                    t.koy(x, y, sac_rengi(SAC, x, y, 5, 0.1 - 0.5 * (y - y0) / 16))
    t.boya(t.yuz(0, 0, 9, 8, 8, "ust"), ton(SAC, -0.4))


def yuz_ciz(t):
    """Ortak minik yüz: kararlı (iç uçları inik kaşlar), mavi gözler, düz küçük ağız, pembe yanak; saç rengi kaşlar."""
    minik_yuz(t, TEN, goz=GOZ, iris=IRIS, ifade="kizgin", yanak=PEMBE, agiz="duz")
    x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, "on")
    for x in range(18):                                   # kaşlar saç renginin koyusu (minik_yuz tenin koyusuyla çizer)
        for y in range(2, 5):
            c = t.al(x0 + x, y0 + y)
            if c[3] and sum(c[:3]) < sum(ton(TEN, -1.5)[:3]):
                t.koy(x0 + x, y0 + y, ton(SAC_K, -0.4))
    # yanlarda kulak önü saç tutamı (kaküle bağlanır)
    for y in range(0, 9):
        for x in (0, 17):
            t.koy(x0 + x, y0 + y, sac_rengi(SAC, x, y, 6, 0.2 - 0.6 * y / 8))
        if y < 6:
            t.koy(x0 + 1, y0 + y, sac_rengi(SAC, 1, y, 6, -0.1 - 0.4 * y / 6))
            t.koy(x0 + 16, y0 + y, sac_rengi(SAC, 16, y, 6, -0.1 - 0.4 * y / 6))


def tac(t):
    """Altın taç bandı (üstü / altı boş: halka; kabuktan 0,2 dışarıda) önde yakut, yanlarda oyma; önde üç sivrili küçük taç."""
    u, v, w, h, d = 64, 14, 9, 1.5, 8
    for ad in ("on", "sag", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        en, boy = x1 - x0, y1 - y0
        for x in range(en):
            for y in range(boy):
                k = 0.55 - 0.7 * y / max(1, boy - 1) + (gur(x, y, 20) - 0.5) * 0.15
                if y == 0:
                    k += 0.4
                if y == boy - 1:
                    k -= 0.5
                if boy > 2 and y == 1 and x % 4 == 2:
                    k -= 0.7                                      # oyma noktaları
                t.koy(x0 + x, y0 + y, ton(ALTIN, k))
    t.cerceve(t.yuz(u, v, w, h, d, "ust"), ton(ALTIN, 0.5))         # halka: üstü / altı yalnız kalınlığı
    t.cerceve(t.yuz(u, v, w, h, d, "alt"), ton(ALTIN, -0.8))
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")                  # 18x3: ortada yakut
    cx = (x1 - x0) // 2
    for (x, y, k) in ((cx - 1, 0, 0.8), (cx, 0, 0.2), (cx - 1, 1, -0.2), (cx, 1, -0.7), (cx - 1, 2, -0.9), (cx, 2, -1.1)):
        t.koy(x0 + x, y0 + y, ton(YAKUT, k))
    # küçük taç (3x2x0.5): üç sivri, ortadakinde mavi taş
    u, v, w, h, d = 100, 0, 3, 2, 0.5
    for ad in ("on", "arka", "ust", "sag", "sol", "alt"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        en, boy = x1 - x0, y1 - y0
        for x in range(en):
            for y in range(boy):
                if ad in ("on", "arka"):
                    # sivriler: 6 piksel en, uçlar x=0, 2-3, 5; aralar saydam
                    tepe = {0: 0, 1: 2, 2: 0, 3: 0, 4: 2, 5: 0}[x] if en == 6 else 0
                    if x in (1, 4) and y < 2:
                        continue
                    if x in (0, 5) and y < 1:
                        continue
                    k = 0.6 - 0.8 * y / max(1, boy - 1)
                    t.koy(x0 + x, y0 + y, ton(ALTIN, k))
                else:
                    t.koy(x0 + x, y0 + y, ton(ALTIN, -0.3))
        if ad == "on":
            t.koy(x0 + 2, y0 + 2, ton(MAVI, 0.9))
            t.koy(x0 + 3, y0 + 2, ton(MAVI, 0.2))
            t.koy(x0 + 2, y0 + 3, ton(MAVI, -0.3))
            t.koy(x0 + 3, y0 + 3, ton(MAVI, -0.8))


# --- Gövde -----------------------------------------------------------------------------------------------------------

def govde_ciz(t):
    """Mavi tunik: yaka gölgesi, önde göğüslüğün altında beyaz gömlek yakası, yanlarda dikiş, sırtta kalkan kayışları."""
    u, v, w, h, d = 0, 16, 7, 7, 4
    for ad in ("on", "sag", "sol", "arka"):
        a = t.yuz(u, v, w, h, d, ad)
        for x in range(a[0], a[2]):
            t.golgele(x, a[1], -1.2)
            t.golgele(x, a[1] + 1, -0.6)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")             # 14x14: yakada beyaz gömlek
    for x in range(4, 10):
        t.koy(x0 + x, y0, ton(hex_("f4f0e8"), -0.2))
        t.koy(x0 + x, y0 + 1, ton(hex_("f4f0e8"), -0.7))
    a = t.yuz(u, v, w, h, d, "arka")                          # sırt: kalkan kayışları (çapraz)
    for i in range(14):
        for (sx, yon) in ((0, 1), (13, -1)):
            x = sx + yon * i
            if 0 <= x < 14 and i < 12:
                t.koy(a[0] + x, a[1] + i, ton(DERI, 0.2 if i % 3 else -0.2))
    for ad in ("sag", "sol"):
        a = t.yuz(u, v, w, h, d, ad)
        t.dikis(a[0] + 3, a[1] + 2, a[0] + 3, a[3] - 3, ton(MAVI, 1.1), 2)


def kollar(t):
    """Kol: üstte gümüş omuz (yen başı), mavi yen; birinci şahıs kolunda da aynı."""
    for (u, v, w, h, d) in ((24, 16, 2, 6, 2), (48, 16, 3, 9, 3)):
        for ad in ("sag", "on", "sol", "arka", "ust"):
            x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
            satir = 4 if ad != "ust" else 99
            for x in range(x0, x1):
                for y in range(y0, min(y1, y0 + satir)):
                    k = 0.6 - 0.4 * (y - y0) + (0.5 if x == x0 + 1 else 0)
                    if ad != "ust" and y == y0 + satir - 1:
                        k = -0.9
                    t.koy(x, y, ton(GUMUS, k))


def gogusluk(t):
    """Gümüş göğüslük: ortada sırt çizgisi, üst köşeler yuvarlak, kenarda altın şerit, ortada küçük altın örs amblemi."""
    u, v, w, h, d = 64, 24, 6, 4, 1
    t.kutu(u, v, w, h, d, duz(GUMUS, 0.08, 40), kenar=0.5)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")               # 12x8
    for y in range(8):
        for x in range(12):
            k = 0.5 - 0.7 * y / 7 + (0.5 if x in (5, 6) else 0) - (0.4 if x in (4, 7) else 0)
            if x < 3:
                k += 0.3
            if x in (0, 11) or y == 7:
                t.koy(x0 + x, y0 + y, ton(ALTIN, -0.2 if y == 7 else 0.2))
                continue
            t.koy(x0 + x, y0 + y, ton(GUMUS, k))
    for (x, y) in ((0, 0), (11, 0), (1, 0), (10, 0), (0, 1), (11, 1)):
        t.sil(x0 + x, y0 + y)
    # örs amblemi
    for (x, y) in ((3, 3), (4, 3), (5, 3), (6, 3), (7, 3), (8, 3), (4, 4), (5, 4), (6, 4), (7, 4), (5, 5), (6, 5), (4, 6), (5, 6), (6, 6), (7, 6)):
        t.koy(x0 + x, y0 + y, ton(ALTIN, 0.5 if y == 3 else -0.1))


def kemer(t):
    u, v, w, h, d = 80, 24, 7, 1, 4
    t.kutu(u, v, w, h, d, deri(DERI, 50), kenar=0.35)
    for ad in ("on", "sag", "sol", "arka"):
        a = t.yuz(u, v, w, h, d, ad)
        t.dikis(a[0], a[1], a[2] - 1, a[1], ton(DERI, 1.3), 3)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")              # 14x2: altın toka
    for x in range(5, 9):
        for y in range(2):
            ic = x in (6, 7)
            t.koy(x0 + x, y0 + y, ton(DERI, -1.6) if ic and y == 1 else ton(ALTIN, 0.6 if y == 0 else -0.5))


def etek(t):
    """Kısa mavi etek: dik pliler (iki pikselde bir koyu), altta koyu şerit ve altın biye."""
    u, v, w, h, d = 64, 32, 8, 2, 5
    t.kutu(u, v, w, h, d, kumas(MAVI, 60), kenar=0.2)
    for ad in ("on", "sag", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        for x in range(x0, x1):
            if (x - x0) % 3 == 0:
                for y in range(y0, y1):
                    t.golgele(x, y, -0.6)
            t.koy(x, y1 - 1, ton(ALTIN, -0.3 if (x - x0) % 3 else -0.8))
            t.golgele(x, y1 - 2, -0.4)
    t.boya(t.yuz(u, v, w, h, d, "alt"), ton(MAVI_K, -0.8))


# --- Çekiç -----------------------------------------------------------------------------------------------------------

def cekic(t):
    """Savaş çekici: ceviz sap (boyuna damar), mavi deri sargı (çapraz), çelik baş (kenarlar parlak, yanlarda oyuk şerit),
    vurma yüzleri aşınmış açık çelik, altın bilezik / yaka / topuz."""
    def ahsap(x, y, en, boy, yuz):
        k = (gur(x, y // 4, 80) - 0.5) * 0.3
        if x % 3 == 1:
            k -= 0.35
        return AHSAP, k
    t.kutu(0, 32, 1.5, 19, 1.5, ahsap, kenar=0.2)
    t.kutu(44, 32, 1.5, 4, 1.5, deri(MAVI_K, 81), kenar=0.2)
    for ad in ("on", "sag", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(44, 32, 1.5, 4, 1.5, ad)
        for x in range(x0, x1):
            for y in range(y0, y1):
                if (x + y) % 3 == 0:
                    t.koy(x, y, ton(MAVI, 0.4))
    # baş: çelik, kenarlar parlak, uzun yanlarda ortada oyuk şerit
    u, v, w, h, d = 8, 32, 4, 4, 7
    t.kutu(u, v, w, h, d, duz(CELIK, 0.1, 82), kenar=0.0)
    for ad in ("ust", "alt", "sag", "sol", "on", "arka"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        en, boy = x1 - x0, y1 - y0
        for x in range(en):
            for y in range(boy):
                c = t.al(x0 + x, y0 + y)
                k = 0.0
                if x in (0, en - 1) or y in (0, boy - 1):
                    k += 0.7 if (y == 0 or x == 0) else -0.6
                if ad in ("sag", "sol", "ust", "alt") and abs(y - boy / 2 + 0.5) < 1 and 2 < x < en - 3:
                    k -= 0.8
                t.koy(x0 + x, y0 + y, ton(c, k))
    # vurma yüzleri: açık çelik, ortası aşınmış parlak, kenarı koyu
    u, v, w, h, d = 8, 44, 5, 5, 1
    t.kutu(u, v, w, h, d, duz(GUMUS, 0.1, 83), kenar=0.6)
    for ad in ("on", "arka"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        t.daire(x0 + 5, y0 + 5, 2.6, ton(GUMUS, 0.6), 0.8)
        t.daire(x0 + 4.2, y0 + 4.2, 1.0, (255, 255, 255), 0.6)
    t.kutu(20, 44, 4, 4, 1, duz(ALTIN, 0.1, 84), kenar=0.45)
    for ad in ("sag", "sol", "ust", "alt"):
        x0, y0, x1, y1 = t.yuz(20, 44, 4, 4, 1, ad)
        t.dikis(x0, y0, x1 - 1, y0, ton(ALTIN, 1.0), 2)
    t.kutu(30, 32, 3, 1, 3, duz(ALTIN, 0.1, 85), kenar=0.4)
    t.kutu(30, 37, 2, 1.5, 2, duz(ALTIN, 0.1, 86), kenar=0.4)

"""Kara Büyücü minik modeli (client/model/sampiyon/KaraBuyucuModeli): 128x64 model pikseli, 2 kat çözünürlük (256x128).
Sol üst çeyrek ortak minik gövde (_minik.minik_govde + yüz), geri kalanı büyücünün parçaları. Renkler skin ve portreyle aynı
aileden (araclar/skinler.py → kara_buyucu, resimler.py → kara_buyucu_portre): derin mor cüppe ve şapka, gri demir bant,
gölgede kalan kara yüz, parlak sarı gözler, mor kristal.

Yerleşim (model pikseli; Java'daki texOffs):
    şapka kenarı 14x1x10 (64,0) + 10x1x14 (64,11) · 1. kat 10x2.5x9 (0,32) · demir bant 10x1x9 (0,44)
    2. kat 7x2.6x6.5 (38,32) · 3. kat 4.5x2.4x4 (38,42) · 4. kat 2.5x2.2x2.5 (38,50) · uç 1.5x2x1.5 (48,50)
    yaka 8x1.5x5 (0,55) · yaka dikeni 1x2.5x1 (26,55) · göz kapakları 2.5x2.5 (30,55) (34,55)
    etek 8x3.5x5 (66,32) · yen 3x2x3 (92,32)
    asa: sap 1x18x1 (124,0) · yaka 2x1x2 (112,0) · çatal 0.5x2.5x0.5 (112,4) · topuz 1.5x1x1.5 (114,4)
         kristal 2.5x2.5x2.5 (112,8) · kıvılcım 2x2x0 (112,14) + 0x2x2 (116,14)
"""
import math

from _minik import *

MOR, MOR_K, MOR_A = hex_("3a1866"), hex_("1e0a36"), hex_("6a3ab0")
BIYE = hex_("8a5ad0")
GOLGE = hex_("120820")
SARI, SARI_A = hex_("ffe040"), hex_("fff8c8")
DEMIR = hex_("8a8fa0")
ELDIVEN = hex_("1a1026")
CIZME = hex_("0e0618")
ASA = hex_("2a1e2a")
KRISTAL, KRISTAL_A = hex_("8a3cff"), hex_("e0c8ff")


def uret():
    t = Tuval()
    minik_govde(t, ten=MOR_K, giysi=MOR, bacak=MOR_K, ayak=CIZME, kafa=kumas(MOR_K, 3), pence=deri(ELDIVEN, 4), tohum=21)
    kafa_ciz(t)
    yuz_ciz(t)
    goz_kapagi_dokusu(t, 30, 55, GOLGE, hex_("2a1840"))
    govde_ciz(t)
    sapka(t)
    yaka(t)
    etek(t)
    yen(t)
    asa(t)
    t.kaydet("kara_buyucu")


# --- Kafa ------------------------------------------------------------------------------------------------------------

def kafa_ciz(t):
    """Başlık: kafanın yanları ve arkası koyu mor kumaş (şapkanın altında); alt kenarda yakaya düşen gölge."""
    for ad in ("sag", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, ad)
        for x in range(x0, x1):
            for y in range(y0, y0 + 4):
                t.golgele(x, y, -0.9 + 0.2 * (y - y0))      # şapka kenarının gölgesi
            if (x - x0) % 5 == 2:
                for y in range(y0 + 4, y1 - 1):
                    t.golgele(x, y, -0.4)                     # kumaş kıvrımı
            t.golgele(x, y1 - 1, -0.7)


def yuz_ciz(t):
    """Gölgedeki yüz: neredeyse kara, kenarlarda başlığın mor ağzı; iki iri sarı göz (parlak çekirdek, sıcak hale), gözlerin
    altında solgun yansıma. Göz yeri minik yüzle aynı (göz kapakları üstüne oturur)."""
    x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, "on")   # 18x16
    for x in range(18):
        for y in range(16):
            kenar = min(x, 17 - x)
            k = -0.4 + (gur(x, y, 9) - 0.5) * 0.15
            renk = GOLGE
            if kenar < 2:
                renk, k = MOR_K, 0.1 - 0.4 * kenar - 0.5 * (y < 3)
            elif y >= 14:
                k -= 0.4
            t.koy(x0 + x, y0 + y, ton(renk, k))
    for gx, _ in GOZLER:
        for j, satir in enumerate(GOZ_MASKE):
            for i, c in enumerate(satir):
                if c != "#":
                    continue
                d = math.hypot(i - 2, (j - 2) * 1.3)
                if d < 0.8:
                    c = SARI_A
                elif d < 1.7:
                    c = ton(SARI, 0.3 - 0.4 * (j > 2))
                else:
                    c = karistir(GOLGE, ton(SARI, -0.8), 0.55)
                t.koy(x0 + gx + i, y0 + 5 + j, c)
        # gözün altına düşen sarı yansıma
        for i in (1, 2, 3):
            t.koy(x0 + gx + i, y0 + 10, karistir(GOLGE, SARI, 0.18))


def govde_ciz(t):
    """Cüppe: önde iki şerit açık mor biye (yakadan eteğe), aralarında düğmeler; yanlarda kıvrım, arkada omuzdan inen kat."""
    u, v, w, h, d = 0, 16, 7, 7, 4
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")             # 14x14
    for y in range(14):
        for x in (5, 8):
            t.koy(x0 + x, y0 + y, ton(BIYE, 0.2 - 0.05 * y))
        t.koy(x0 + 6, y0 + y, ton(MOR, -0.6))
        t.koy(x0 + 7, y0 + y, ton(MOR, -0.4))
    for y in (3, 7, 11):
        t.koy(x0 + 6, y0 + y, ton(DEMIR, 0.6))
        t.koy(x0 + 7, y0 + y, ton(DEMIR, -0.2))
    for ad in ("sag", "sol", "arka"):
        a = t.yuz(u, v, w, h, d, ad)
        for y in range(a[1], a[3]):
            t.golgele(a[0] + (a[2] - a[0]) // 2, y, -0.5)


# --- Şapka -----------------------------------------------------------------------------------------------------------

def sapka_kumas(kat, tohum):
    """Şapka kumaşı: yukarıdan ışık, katın dibine doğru koyulaşır, eğik kıvrımlar, seyrek yama dikişi."""
    def f(x, y, en, boy, yuz):
        k = (gur(x, y, tohum) - 0.5) * 0.18
        if (x + y // 2) % 6 == 0:
            k -= 0.35
        if yuz == "on" and kat == 2 and 2 <= x <= 5 and 1 <= y <= 3:
            k += 0.35                                      # yama
        return MOR, k + 0.1 * kat
    return f


def sapka(t):
    # kenar: üstü ışıklı mor, altı (yüze gölge düşüren) koyu, dış dudağı açık
    def kenar(x, y, z, yuz):
        r = max(abs(x) / 7, abs(z) / 7)
        if yuz == "alt":
            return ton(MOR_K, -0.9 + 0.3 * r)
        if yuz == "ust":
            k = 0.35 - 0.3 * (x + z) / 14 + (gur(int(x * 2 + 30), int(z * 2 + 30), 5) - 0.5) * 0.2
            if r > 0.9:
                k += 0.35
            return ton(MOR, k)
        return ton(BIYE, -0.4)

    t.kutu3b(64, 0, 14, 1, 10, (-7, -0.5, -5), kenar)
    t.kutu3b(64, 11, 10, 1, 14, (-5, -0.5, -7), kenar)
    t.kutu(0, 32, 10, 2.5, 9, sapka_kumas(0, 1), kenar=0.35)
    t.kutu(38, 32, 7, 2.6, 6.5, sapka_kumas(1, 2), kenar=0.35)
    t.kutu(38, 42, 4.5, 2.4, 4, sapka_kumas(2, 3), kenar=0.35)
    t.kutu(38, 50, 2.5, 2.2, 2.5, sapka_kumas(3, 4), kenar=0.3)
    t.kutu(48, 50, 1.5, 2, 1.5, sapka_kumas(4, 5), kenar=0.3)
    x0, y0, x1, y1 = t.yuz(38, 32, 7, 2.6, 6.5, "on")      # yama dikişi
    t.dikis(x0 + 2, y0, x0 + 5, y0, ton(BIYE, 0.6), 2)
    t.dikis(x0 + 5, y0, x0 + 5, y0 + 3, ton(BIYE, 0.6), 2)
    demir_bant(t, 0, 44, 10, 1, 9, aralik=4)


def demir_bant(t, u, v, w, h, d, aralik=4):
    """Demir bant: üst kenar parlak, alt kenar koyu, yatay ince çizik; aralık pikselde bir perçin (açık nokta, koyu gölge)."""
    def f(x, y, en, boy, yuz):
        k = 0.45 - 0.9 * y / max(1, boy - 1) + (gur(x, y, 7) - 0.5) * 0.2
        if yuz in ("on", "arka", "sag", "sol") and x % aralik == 1 and 0 < y < boy - 1:
            k += 0.9
        return DEMIR, k
    t.kutu(u, v, w, h, d, f, kenar=0.3)
    for ad in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        for x in range(x0, x1):
            if (x - x0) % aralik == 2:
                t.golgele(x, y1 - 1, -0.6)


# --- Gövde parçaları -------------------------------------------------------------------------------------------------

def yaka(t):
    demir_bant(t, 0, 55, 8, 1.5, 5, aralik=3)
    # dikenler: dipte koyu demir, uca doğru parlayan keskin uç
    u, v, w, h, d = 26, 55, 1, 2.5, 1
    for ad in ("on", "sag", "sol", "arka", "ust", "alt"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        for x in range(x0, x1):
            for y in range(y0, y1):
                if ad in ("ust", "alt"):
                    t.koy(x, y, ton(DEMIR, 1.0 if ad == "ust" else -1.0))
                    continue
                oran = (y - y0) / max(1, y1 - y0 - 1)     # 0 uç, 1 dip
                t.koy(x, y, ton(DEMIR, 1.1 - 1.6 * oran - (0.4 if x == x0 else 0)))


def etek(t):
    """Cüppe eteği: dikey pliler (ışık / gölge şeridi), altta açık mor biye ve koyu iç; önde iki biye şeridi sürer."""
    u, v, w, h, d = 66, 32, 8, 3.5, 5

    def f(x, y, en, boy, yuz):
        k = 0.2 if x % 4 == 1 else (-0.45 if x % 4 == 3 else 0)
        k += (gur(x, y, 31) - 0.5) * 0.15
        if yuz in ("on", "arka", "sag", "sol") and y >= boy - 2:
            return BIYE, 0.1 - 0.4 * (y - boy + 2)
        return MOR, k

    t.kutu(u, v, w, h, d, f, kenar=0.25)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")
    for y in range(y0, y1 - 2):
        for x in (5, 10):
            t.koy(x0 + x, y, ton(BIYE, 0.1))
    t.cerceve(t.yuz(u, v, w, h, d, "ust"), ton(MOR, -0.4))
    t.boya(t.yuz(u, v, w, h, d, "alt"), ton(MOR_K, -1.2))
    t.cerceve(t.yuz(u, v, w, h, d, "alt"), ton(BIYE, -0.5))


def yen(t):
    u, v, w, h, d = 92, 32, 3, 2, 3

    def f(x, y, en, boy, yuz):
        if yuz in ("on", "arka", "sag", "sol") and y == boy - 1:
            return BIYE, 0.2
        return MOR, 0.15 * (x % 2) + (gur(x, y, 41) - 0.5) * 0.15

    t.kutu(u, v, w, h, d, f, kenar=0.2)
    t.boya(t.yuz(u, v, w, h, d, "alt"), ton(MOR_K, -1.4))


# --- Asa -------------------------------------------------------------------------------------------------------------

def asa(t):
    # sap: koyu ağaç, sarmal açık çizgi
    def sap(x, y, en, boy, yuz):
        k = 0.15 if (y + x * 3) % 7 < 1 else -0.1
        return ASA, k + (gur(x, y, 51) - 0.5) * 0.2
    t.kutu(124, 0, 1, 18, 1, sap, isik=False, kenar=0.25)
    for (u, v, w, h, d) in ((112, 0, 2, 1, 2), (112, 4, 0.5, 2.5, 0.5), (114, 4, 1.5, 1, 1.5)):
        t.kutu(u, v, w, h, d, duz(DEMIR, 0.12, u + v), kenar=0.4)
    # kristal: köşesi üstünde; her yüz ayrı ton (yontulmuş), ortada parlama
    tonlar = {"ust": 0.9, "on": 0.4, "sag": -0.1, "sol": 0.1, "arka": -0.4, "alt": -0.8}
    for ad, kk in tonlar.items():
        x0, y0, x1, y1 = t.yuz(112, 8, 2.5, 2.5, 2.5, ad)
        for x in range(x0, x1):
            for y in range(y0, y1):
                parla = (x - x0 + y - y0) in (1, 2)
                t.koy(x, y, ton(KRISTAL, kk + (1.2 if parla else 0)))
    kivilcim_boya(t, 112, 14, ton(KRISTAL, 0.6), KRISTAL_A)

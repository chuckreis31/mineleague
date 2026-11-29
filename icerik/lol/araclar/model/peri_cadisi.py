"""Peri Cadısı minik modeli (client/model/sampiyon/PeriCadisiModeli): 128x64 model pikseli, 2 kat çözünürlük (256x128).
Sol üst çeyrek ortak minik gövde (_minik.minik_govde + yüz), geri kalanı cadının parçaları. Renkler skin ve portreyle aynı
aileden (araclar/skinler.py → peri_cadisi, resimler.py → peri_cadisi_portre): lila ten, beyaza çalan lila saç, mor şapka ve
elbise, altın toka, yeşil yaprak yaka, pembe yanaklar.

Yerleşim (model pikseli; Java'daki texOffs):
    saç kabuğu 9x5x8 (64,0) · perçem 1.5x4.5x2 (120,0) · arka saç 9x6x1.5 (98,0) + 8x4x1.5 (98,8)
    şapka kenarı 16x1x12 (0,32) + 12x1x16 (0,45) · taç 10x3x9.5 (64,13) · bant 10x1.5x9.5 (64,26) · toka 3x2.5x0.5 (118,38)
    2. kat 7x3x6.5 (56,38) · 3. kat 4.5x2.5x4 (84,38) · 4. kat 2.5x2.5x2.5 (102,38) · uç 1.5x2x1.5 (112,38)
    göz kapakları 2.5x2.5 (120,55) (124,55)
    yaka 8x1x5 (56,48) · yaprak 4x3 düzlem (82,48) · etek 8x2.5x5.5 (90,46) · fırfır 9x1x6.5 (64,55)
    kol kabarığı 3x2.5x3 (96,55) · bilek fırfırı 3x1x3 (108,55)
    değnek: sap 1x12x1 (124,13) · kıvrım 2.5x1x1 (110,14) + 1x2x1 (117,14) · yıldız 3x3 (110,17) + (114,17)
"""
import math

from _minik import *

TEN, TEN_K = hex_("c8a8e8"), hex_("9a78c0")
SAC, SAC_K = hex_("ece4fa"), hex_("b8a8d8")
MOR, MOR_K, MOR_A = hex_("6a2ab0"), hex_("3a1070"), hex_("9a5ae0")
YESIL, YESIL_K = hex_("6ad050"), hex_("3a8a30")
ALTIN = hex_("ffd860")
GOZ, IRIS = hex_("3a1070"), hex_("8a4ad0")
YANAK = hex_("ff9ae0")
AYAK = hex_("2a0a4a")
DAL = hex_("6a5a30")
YILDIZ = hex_("ffe070")


def uret():
    t = Tuval()
    minik_govde(t, ten=TEN, giysi=MOR, bacak=MOR_A, ayak=AYAK, kafa=duz(TEN, 0.06, 1), pence=duz(TEN, 0.06, 4), tohum=19)
    minik_yuz(t, TEN, goz=GOZ, iris=IRIS, ifade="neseli", yanak=YANAK, agiz="gulumseme", alin_golgesi=True)
    goz_kapagi_dokusu(t, 120, 55, TEN, GOZ)
    kafa_ciz(t)
    govde_ciz(t)
    corap(t)
    sac(t)
    sapka(t)
    yaka(t)
    etek(t)
    kollar(t)
    degnek(t)
    t.kaydet("peri_cadisi")


# --- Kafa ve saç -----------------------------------------------------------------------------------------------------

def kafa_ciz(t):
    """Kafanın yanları ve arkası: saç rengi (kabuğun altından görünen kısa tutamlar), çenede ten."""
    for ad in ("sag", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, ad)
        for x in range(x0, x1):
            for y in range(y0, y1 - (4 if ad != "arka" else 0)):
                t.koy(x, y, sac_rengi(SAC, x, y, 7, -0.2 - 0.05 * (y - y0)))
    x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, "ust")
    for x in range(x0, x1):
        for y in range(y0, y1):
            t.koy(x, y, sac_rengi(SAC, x, y, 8, 0.1))


def sac(t):
    sac_kabugu(t, 64, 0, SAC, SAC_K, tohum=12)
    # perçemler: aşağı inen tutam, ucu sivri
    t.kutu(120, 0, 1.5, 4.5, 2, lambda x, y, en, boy, yuz: (SAC, (0.25 - 0.6 * y / max(1, boy - 1)) + (-0.4 if (x + y // 3) % 3 == 0 else 0)),
           isik=False, kenar=0.25)
    for ad in ("on", "sag", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(120, 0, 1.5, 4.5, 2, ad)
        t.sil(x0, y1 - 1)
        t.sil(x1 - 1, y1 - 1)
    # arka saç: iki parça, tutam çizgileri, ikincinin alt kenarı dalgalı / sivri uçlu
    for (v, w, tohum) in ((0, 9, 14), (8, 8, 15)):
        u, h, d = 98, (6 if v == 0 else 4), 1.5
        for ad in ("on", "sag", "sol", "arka", "ust", "alt"):
            x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
            for x in range(x0, x1):
                for y in range(y0, y1):
                    if ad in ("ust", "alt"):
                        t.koy(x, y, ton(SAC_K, -0.2))
                        continue
                    oran = (y - y0) / max(1, y1 - y0 - 1)
                    k = 0.3 - 0.5 * oran if v == 0 else -0.2 - 0.3 * oran
                    if ad == "on":
                        k -= 0.8                                   # sırta bakan yüz gölgede
                    t.koy(x, y, sac_rengi(SAC, x, y, tohum, k))
            if v == 8 and ad in ("on", "arka", "sag", "sol"):
                for x in range(x0, x1):
                    uz = (x * 5) % 4
                    for y in range(y1 - uz, y1):
                        t.sil(x, y)


# --- Şapka -----------------------------------------------------------------------------------------------------------

def sapka_kumas(kat, tohum):
    def f(x, y, en, boy, yuz):
        k = (gur(x, y, tohum) - 0.5) * 0.18 + 0.12 * kat
        if (x + y) % 7 == 0:
            k -= 0.3                                      # kıvrım
        return MOR, k
    return f


def sapka(t):
    def kenar(x, y, z, yuz):
        r = max(abs(x) / 8, abs(z) / 8)
        if yuz == "alt":
            return ton(MOR_K, -0.6 + 0.4 * r)
        if yuz == "ust":
            k = 0.3 - 0.25 * (x + z) / 16 + (gur(int(x * 2 + 40), int(z * 2 + 40), 6) - 0.5) * 0.2
            if r > 0.88:
                k -= 0.35                                 # kenarın sarkık dudağı
            if 0.6 < r < 0.68:
                k -= 0.25                                 # dikiş halkası
            return ton(MOR, k)
        return ton(MOR_K, 0.3)

    t.kutu3b(0, 32, 16, 1, 12, (-8, -0.5, -6), kenar)
    t.kutu3b(0, 45, 12, 1, 16, (-6, -0.5, -8), kenar)
    t.kutu(64, 13, 10, 3, 9.5, sapka_kumas(0, 1), kenar=0.3)
    t.kutu(56, 38, 7, 3, 6.5, sapka_kumas(1, 2), kenar=0.3)
    t.kutu(84, 38, 4.5, 2.5, 4, sapka_kumas(2, 3), kenar=0.3)
    t.kutu(102, 38, 2.5, 2.5, 2.5, sapka_kumas(3, 4), kenar=0.3)
    t.kutu(112, 38, 1.5, 2, 1.5, sapka_kumas(4, 5), kenar=0.3)
    # yama: 2. katın yanında açık mor kare ve iri dikiş
    x0, y0, x1, y1 = t.yuz(56, 38, 7, 3, 6.5, "sol")
    for x in range(x0 + 3, x0 + 8):
        for y in range(y0 + 1, y0 + 5):
            t.koy(x, y, ton(MOR_A, 0.1 - 0.2 * (y - y0 - 1)))
    t.dikis(x0 + 3, y0 + 1, x0 + 7, y0 + 1, ton(ALTIN, -0.3), 2)
    # bant: koyu mor kumaş, üst ve alt kenarı açık
    def bant(x, y, en, boy, yuz):
        return MOR_K, (0.5 if y == 0 else (-0.4 if y == boy - 1 else 0)) + (gur(x, y, 9) - 0.5) * 0.15
    t.kutu(64, 26, 10, 1.5, 9.5, bant, isik=False, kenar=0)
    # toka: altın çerçeve, ortası bant renginde, sol üstte parlama
    t.kutu(118, 38, 3, 2.5, 0.5, duz(ALTIN, 0.1, 7), kenar=0.35)
    x0, y0, x1, y1 = t.yuz(118, 38, 3, 2.5, 0.5, "on")
    t.boya((x0 + 2, y0 + 1, x1 - 2, y1 - 1), ton(MOR_K, -0.3))
    t.koy(x0 + 2, y0 + 2, ton(ALTIN, -1.0))
    t.koy(x0, y0, ton(ALTIN, 1.4))
    t.koy(x0 + 1, y0, ton(ALTIN, 1.0))


# --- Gövde -----------------------------------------------------------------------------------------------------------

def govde_ciz(t):
    """Elbise: önde altın bağcık (çapraz), belde koyu kuşak, yanlarda kıvrım."""
    u, v, w, h, d = 0, 16, 7, 7, 4
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")             # 14x14
    for y in range(2, 10):
        for x in (5 + (y % 4 < 2), 8 - (y % 4 < 2)):
            t.koy(x0 + x, y0 + y, ton(ALTIN, 0.2 if y % 2 else -0.3))
    for ad in ("on", "sag", "sol", "arka"):
        a = t.yuz(u, v, w, h, d, ad)
        for x in range(a[0], a[2]):
            t.koy(x, a[1] + 10, ton(MOR_K, -0.2))
            t.koy(x, a[1] + 11, ton(MOR_K, 0.2))


def corap(t):
    """Bacakta mor-beyaz çizgili çorap (paçanın üstü)."""
    u, v, w, h, d = 36, 16, 3, 4, 3
    for ad in ("sag", "on", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        boy = y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y0 + boy // 2):
                serit = ((y - y0) // 2) % 2 == 0
                t.koy(x, y, ton(SAC if serit else MOR, (0.1 if serit else 0) - 0.1 * (x == x0)))
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "ust")
    t.boya((x0, y0, x1, y1), ton(MOR, -0.4))


def yaka(t):
    """Yaprak yaka: dış kenarı tırtıllı yeşil yapraklar (açık / koyu sırayla), damarlar; göğüste V biçimli yaprak."""
    u, v, w, h, d = 56, 48, 8, 1, 5

    def f(x, y, en, boy, yuz):
        yaprak = (x // 3) % 2
        k = (0.35 if yaprak else -0.15) + (gur(x, y, 21) - 0.5) * 0.15
        if x % 3 == 1:
            k += 0.25                                     # damar
        return YESIL, k

    t.kutu(u, v, w, h, d, f, kenar=0.25)
    # V yaprak: aşağı sivrilen üçgen, ortada damar
    x0, y0, x1, y1 = t.yuz(82, 48, 4, 3, 0, "on")           # 8x6
    for y in range(6):
        yarim = 4 - y * 0.75
        for x in range(8):
            dx = x + 0.5 - 4
            if abs(dx) <= yarim:
                k = 0.3 - 0.12 * y + (0.6 if abs(dx) < 0.6 else 0) - (0.4 if abs(dx) > yarim - 1 else 0)
                t.koy(x0 + x, y0 + y, ton(YESIL, k))


def etek(t):
    """Etek: pliler, altta koyu biye; fırfır açık mor, alt kenarı dalgalı."""
    u, v, w, h, d = 90, 46, 8, 2.5, 5.5

    def f(x, y, en, boy, yuz):
        k = 0.25 if x % 4 == 1 else (-0.4 if x % 4 == 3 else 0)
        return MOR, k + (gur(x, y, 33) - 0.5) * 0.12

    t.kutu(u, v, w, h, d, f, kenar=0.2)
    t.cerceve(t.yuz(u, v, w, h, d, "ust"), ton(MOR, -0.3))
    t.cerceve(t.yuz(u, v, w, h, d, "alt"), ton(MOR, -0.6))
    u, v, w, h, d = 64, 55, 9, 1, 6.5

    def g(x, y, en, boy, yuz):
        if yuz in ("on", "arka", "sag", "sol") and y == boy - 1 and x % 3 == 2:
            return MOR_A, -0.8                            # dalgalı alt kenar
        return MOR_A, 0.2 - 0.25 * (x % 3 == 0)

    t.kutu(u, v, w, h, d, g, kenar=0.15)
    t.boya(t.yuz(u, v, w, h, d, "alt"), ton(MOR_K, -0.6))


def kollar(t):
    """Omuzda kabarık (dikişli dilimler), bilekte beyaz-lila fırfır."""
    def kabarik(x, y, en, boy, yuz):
        k = 0.3 - 0.35 * (x % 4 == 0) + (gur(x, y, 44) - 0.5) * 0.12
        return MOR_A, k

    t.kutu(96, 55, 3, 2.5, 3, kabarik, kenar=0.3)

    def firfir(x, y, en, boy, yuz):
        return SAC, 0.2 - 0.4 * (x % 2) - 0.3 * (y == boy - 1)

    t.kutu(108, 55, 3, 1, 3, firfir, kenar=0.1)


# --- Değnek ----------------------------------------------------------------------------------------------------------

def degnek(t):
    """Sarmaşık değnek: yeşilimsi kahve dal, sarmal açık yaprak izi; uçta altın yıldız (pembe göbek)."""
    def dal(x, y, en, boy, yuz):
        k = 0.4 if (y + x * 2) % 6 < 2 else -0.1
        renk = YESIL if (y + x * 2) % 6 == 0 else DAL
        return renk, k + (gur(x, y, 61) - 0.5) * 0.2

    for (u, v, w, h, d) in ((124, 13, 1, 12, 1), (110, 14, 2.5, 1, 1), (117, 14, 1, 2, 1)):
        t.kutu(u, v, w, h, d, dal, isik=False, kenar=0.25)
    # yıldız: beş köşeli yerine dört kollu iri parıltı, göbek pembe
    for (uu, vv, w, h, d, ad) in ((110, 17, 3, 3, 0, "on"), (114, 17, 0, 3, 3, "sag")):
        x0, y0, x1, y1 = t.yuz(uu, vv, w, h, d, ad)        # 6x6
        for y in range(6):
            for x in range(6):
                dx, dy = abs(x - 2.5), abs(y - 2.5)
                if dx + dy <= 1.2:
                    t.koy(x0 + x, y0 + y, ton(YANAK, 0.6))
                elif min(dx, dy) < 0.6 or dx + dy <= 2.2:
                    t.koy(x0 + x, y0 + y, ton(YILDIZ, 0.5 - 0.3 * (dx + dy) / 2.5))

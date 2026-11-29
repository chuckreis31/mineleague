"""Minik Topçu minik modeli (client/model/sampiyon/MinikTopcuModeli): 128x64 model pikseli, 2 kat çözünürlük (256x128).
Sol üst çeyrek ortak minik gövde (_minik.minik_govde + yüz), geri kalanı topçunun parçaları. Renkler skin ve portreyle aynı
aileden (araclar/skinler.py → minik_topcu, resimler.py → minik_topcu_portre): açık ten, turuncu saç, deri başlık, mavi camlı
pirinç gözlük, zeytin yeşili tulum, turuncu eldiven, pirinç top.

Yerleşim (model pikseli; Java'daki texOffs):
    başlık kep 10x3x8 (64,0) + 9x3x9 (80,40) · kubbe 8x1x6 (64,12) + 7x1x7 (80,52) · ense kapağı 9x3x1 (96,12) · yan kapak 1x3x3 (104,0, ayna)
    gözlük merceği 3x2.5x1 (112,0, ayna) · köprü 2.5x1x1 (120,0) · kulak 3x2x1 (112,6) + uç 2x1x1 (120,6)
    perçem 3x2x3 (116,12) · göz kapakları 2.5x2.5 (96,20) (100,20) · atkı 8x1.5x5 (64,20) · atkı ucu 2x6x0 (106,20)
    kemer 7x1x4 (64,27) · gülle torbası 3x2x2 (88,27)
    top: namlu 3x3x17 (0,32) · ağız 4x4x2 (40,32) · kuyruk 4x4x3 (52,32) · bilezik 3x3x1 (40,40) · kulp 1.5x1x1 (48,40)
         gez 1x1x2 (54,40) · kuyruk kapağı 2x2x1 (60,40) · bomba 2x2x2 (68,32) + fitil 1x1x1 (76,32)
"""
import math

from _minik import *

TEN, TEN_A = hex_("f0b890"), hex_("f8d4b0")
CIL, AGIZ = hex_("c07a50"), hex_("8a3a2a")
GOZ, IRIS = hex_("1a1410"), hex_("3aa060")
SAC = hex_("f07a28")
DERI, DERI_A, DERI_K = hex_("8a5a30"), hex_("b07a44"), hex_("5a3418")
ZEYTIN, ZEYTIN_K = hex_("5a6a30"), hex_("3a4a1a")
ASKI = hex_("4a3a20")
TURUNCU = hex_("ff8a30")
PIRINC, BAKIR = hex_("e0b050"), hex_("b8703a")
CAM = hex_("80d0ff")
CIZME = hex_("4a2a10")
ATKI, ATKI_A = hex_("d8562c"), hex_("f4e2c0")
DEMIR = hex_("3a3a44")
PEMBE = hex_("ec9a88")


def uret():
    t = Tuval()
    minik_govde(t, ten=TEN, giysi=ZEYTIN, bacak=ZEYTIN, ayak=CIZME, kafa=duz(TEN, 0.06, 1),
                pence=deri(TURUNCU, 4), tohum=46)
    yuz_ciz(t)
    kafa_yanlar(t)
    govde_ciz(t)
    baslik(t)
    gozluk(t)
    kulak(t)
    percem(t)
    goz_kapagi_dokusu(t, 96, 20, TEN, GOZ)
    atki(t)
    kemer_torba(t)
    top(t)
    bomba(t)
    t.kaydet("minik_topcu")


# --- Kafa ------------------------------------------------------------------------------------------------------------

def yuz_ciz(t):
    """Ortak minik yüz: neşeli kaşlar, yeşil gözler, sırıtış; yanaklarda çil, şakaklarda turuncu saç tutamı."""
    minik_yuz(t, TEN, goz=GOZ, iris=IRIS, ifade="neseli", yanak=PEMBE, agiz="sirit")
    x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, "on")
    for (x, y) in ((1, 10), (3, 11), (2, 12), (4, 10), (14, 10), (16, 11), (15, 12), (13, 11)):
        t.koy(x0 + x, y0 + y, ton(CIL, (gur(x, y, 3) - 0.5) * 0.6))
    # şakak tutamları (kep kenarının altından)
    for y in range(4, 9):
        for x in (0, 1, 16, 17):
            if y - 4 < (3 if x in (0, 17) else 2):
                t.koy(x0 + x, y0 + y, ton(SAC, 0.3 - 0.3 * (y - 4) + (gur(x, y, 5) - 0.5) * 0.4))
    # dişler: sırıtışın üstünde bir sıra
    for x in (8, 9, 10):
        t.koy(x0 + x, y0 + 12, (250, 244, 232))


def kafa_yanlar(t):
    """Yanlar ve ense: kep gölgesi, kep altından taşan turuncu saç, ensede saç dibi."""
    for ad in ("sag", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, ad)
        for x in range(x0, x1):
            for y in range(y0 + 4, y0 + 10):
                taraf = (x - x0) if ad != "arka" else 99
                if ad == "arka" or (ad == "sag" and taraf > 7) or (ad == "sol" and taraf < 9):
                    k = 0.2 - 0.2 * (y - y0 - 4) + (gur(x, y, 7) - 0.5) * 0.6
                    if (x + y // 2) % 3 == 0:
                        k -= 0.6
                    t.koy(x, y, ton(SAC, k))
            t.golgele(x, y0 + 5, -0.8)
        if ad == "arka":
            for x in range(x0, x1):
                for y in range(y0 + 10, y1):
                    t.koy(x, y, ton(SAC, -0.3 - 0.25 * (y - y0 - 10) + (gur(x, y, 8) - 0.5) * 0.5))
    t.boya(t.yuz(0, 0, 9, 8, 8, "ust"), ton(SAC, -1.0))


def baslik(t):
    """Deri pilot başlığı (artı biçimli iki kutu kep + iki kutu kubbe, kutu3b ile tek desen): ortada önden arkaya kabarık
    dikiş, yanlarda dilim dikişleri, alt kenarda açık deri şerit, arkada ve yanlarda gözlük kayışı; tepe sol önden ışık."""
    def f(x, y, z, yuz):
        n = (gur(int(x * 2 + 20), int(z * 2 + y * 2 + 40), 20) - 0.5) * 0.3
        if gur(int(x + 10), int(z + y + 20), 21) < 0.12:
            n += 0.35                                                  # aşınmış açık leke
        if yuz == "alt":
            return ton(DERI_K, -0.6 + n)
        if yuz == "ust":
            k = 0.5 + 0.55 * max(0, 1 - math.hypot(x + 1.2, z + 1.2) / 5) + n
            if abs(x) < 0.5:
                return ton(DERI_K, -0.2) if int(z * 2) % 2 else ton(DERI_A, 0.8)   # orta dikiş
            if abs(abs(x) - 2.5) < 0.25 and y > -9:
                k -= 0.6                                               # dilim dikişi (kep üstü)
            return ton(DERI, k)
        k = 0.3 - 0.75 * (y + 9.5) / 4 + n
        if y > -6.5:
            return ton(DERI_A, (0.3 if y < -6 else -0.4) + n)          # alt kenar şeridi
        if -7.0 < y <= -6.5:
            return ton(DERI_A, 1.0) if int((x + z) * 2) % 2 == 0 else ton(DERI, k)  # şerit dikişi
        if -8.0 < y <= -7.5 and yuz != "on":
            return ton(DERI_K, 0.2 if y > -7.75 else -0.3)             # gözlük kayışı
        if yuz in ("sag", "sol") and abs(z) < 0.5:
            return ton(DERI_K, -0.1)                                   # yan dikiş
        if yuz == "on" and abs(x) < 0.5:
            return ton(DERI_K, -0.1)
        return ton(DERI, k)

    for kutu, konum in (((64, 0, 10, 3, 8), (-5, -8.5, -4)), ((80, 40, 9, 3, 9), (-4.5, -8.5, -4.5)),
                        ((64, 12, 8, 1, 6), (-4, -9.5, -3)), ((80, 52, 7, 1, 7), (-3.5, -9.5, -3.5))):
        t.kutu3b(*kutu, konum, f)
    # ense ve yan kapaklar: kalın deri, kürk astar kenarı, pirinç çıtçıt
    t.kutu(96, 12, 9, 3, 1, deri(DERI, 22), kenar=0.4)
    t.kutu(104, 0, 1, 3, 3, deri(DERI, 23), kenar=0.4)
    for (u, v, w, h, d, ad) in ((96, 12, 9, 3, 1, "arka"), (104, 0, 1, 3, 3, "sag"), (104, 0, 1, 3, 3, "sol")):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        for x in range(x0, x1):
            t.koy(x, y1 - 1, ton(hex_("e8d8b8"), -0.3 + (gur(x, 2, 4) - 0.5) * 0.6))   # kürk astar
        t.dikis(x0 + 1, y0 + 1, x1 - 2, y0 + 1, ton(DERI_A, 0.9), 2)
    for ad in ("sag", "sol"):
        x0, y0, x1, y1 = t.yuz(104, 0, 1, 3, 3, ad)
        t.koy(x0 + 2, y0 + 2, PIRINC)
        t.koy(x0 + 3, y0 + 2, ton(PIRINC, -0.8))


def gozluk(t):
    """Pirinç çerçeve, ortada yuvarlak mavi cam (sol üstte parıltı, alt kenarda koyu), köprü ve yanlar pirinç."""
    t.kutu(112, 0, 3, 2.5, 1, duz(PIRINC, 0.12, 30), kenar=0.6)
    x0, y0, x1, y1 = t.yuz(112, 0, 3, 2.5, 1, "on")       # 6x5
    for x in range(6):
        for y in range(5):
            dx, dy = (x + 0.5 - 3) / 2.4, (y + 0.5 - 2.5) / 2.0
            r = dx * dx + dy * dy
            if r <= 1:
                k = 0.6 - 1.2 * (y / 4) - 0.6 * r
                t.koy(x0 + x, y0 + y, ton(CAM, k))
    t.koy(x0 + 1, y0 + 1, (255, 255, 255))
    t.koy(x0 + 2, y0 + 1, ton(CAM, 2.4))
    t.koy(x0 + 4, y0 + 3, ton(CAM, 1.5))
    t.kutu(120, 0, 2.5, 1, 1, duz(PIRINC, 0.1, 31), kenar=0.5)


def kulak(t):
    """Sivri kulak: ten, içi pembe, uç açık."""
    t.kutu(112, 6, 3, 2, 1, duz(TEN, 0.08, 40), kenar=0.35)
    t.kutu(120, 6, 2, 1, 1, duz(TEN, 0.08, 41), kenar=0.35)
    for (u, v, w, h, d) in ((112, 6, 3, 2, 1), (120, 6, 2, 1, 1)):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")
        for x in range(x0 + 1, x1 - 1):
            t.koy(x, y0 + (y1 - y0) // 2, ton(PEMBE, -0.3))
    x0, y0, x1, y1 = t.yuz(120, 6, 2, 1, 1, "on")
    t.koy(x0, y0, ton(TEN, 0.8))


def percem(t):
    """Ensedeki turuncu perçem: uçları açık, tutam çizgileri boyuna."""
    def f(x, y, z, yuz):
        k = 0.3 - 0.25 * z + (gur(int(x * 2 + 9), int(y * 2 + 9), 51) - 0.5) * 0.5
        if int(x * 2 + 9) % 3 == 0:
            k -= 0.7
        k += {"ust": 0.5, "alt": -0.9}.get(yuz, 0)
        return ton(SAC, k)
    t.kutu3b(116, 12, 3, 2, 3, (-1.5, -1, 0), f)


# --- Gövde -----------------------------------------------------------------------------------------------------------

def govde_ciz(t):
    """Tulum: önde göğüs cebi, iki koyu askı (pirinç tokalı), yanlarda dikiş, yaka gölgesi."""
    u, v, w, h, d = 0, 16, 7, 7, 4
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")      # 14x14
    for ad in ("on", "sag", "sol", "arka"):
        a = t.yuz(u, v, w, h, d, ad)
        for x in range(a[0], a[2]):
            t.golgele(x, a[1], -1.2)
            t.golgele(x, a[1] + 1, -0.6)
    # göğüs cebi (bib)
    for x in range(4, 10):
        for y in range(3, 8):
            t.koy(x0 + x, y0 + y, ton(ZEYTIN, 0.35 + (-0.6 if y == 7 or x in (4, 9) else 0) + (gur(x, y, 60) - 0.5) * 0.2))
    t.dikis(x0 + 5, y0 + 4, x0 + 8, y0 + 4, ton(ZEYTIN, 1.4), 2)
    # askılar: önde dik, arkada çapraz
    for x in (2, 11):
        for y in range(0, 10):
            t.koy(x0 + x, y0 + y, ton(ASKI, 0.4 if y % 3 == 0 else 0))
            t.koy(x0 + x + 1, y0 + y, ton(ASKI, -0.6))
        t.koy(x0 + x, y0 + 7, PIRINC)
        t.koy(x0 + x + 1, y0 + 7, ton(PIRINC, -0.8))
        t.koy(x0 + x, y0 + 8, ton(PIRINC, -0.4))
    a = t.yuz(u, v, w, h, d, "arka")
    for i in range(12):
        for (sx, yon) in ((1, 1), (12, -1)):
            x, y = sx + yon * i, i
            if 0 <= x < 14 and y < 10:
                t.koy(a[0] + x, a[1] + y, ton(ASKI, 0.2))
    for ad in ("sag", "sol"):
        a = t.yuz(u, v, w, h, d, ad)
        t.dikis(a[0] + 3, a[1] + 2, a[0] + 3, a[3] - 3, ton(ZEYTIN, 1.1), 2)
    # bacaklarda dizlik yaması
    a = t.yuz(36, 16, 3, 4, 3, "on")
    for x in range(a[0] + 1, a[2] - 1):
        t.koy(x, a[1] + 1, ton(ZEYTIN_K, 0.4))
        t.koy(x, a[1] + 2, ton(ZEYTIN_K, 0.1))


def atki(t):
    """Turuncu-kızıl atkı: kıvrımlar, krem şeritli uçlar."""
    def f(x, y, en, boy, yuz):
        k = -0.35 if (x // 3) % 2 == 0 and yuz not in ("ust", "alt") else 0.1
        return ATKI, k + (gur(x, y, 70) - 0.5) * 0.2
    t.kutu(64, 20, 8, 1.5, 5, f, kenar=0.4)
    x0, y0, x1, y1 = t.yuz(106, 20, 2, 6, 0, "arka")     # 4x12
    for x in range(x1 - x0):
        for y in range(y1 - y0):
            if y >= 10 and x % 2 == (y % 2):
                continue                                   # saçaklı uç
            renk = ATKI_A if y in (7, 8) else ATKI
            k = 0.2 - 0.06 * y + (-0.5 if x in (0, 3) else 0) + (gur(x, y, 71) - 0.5) * 0.25
            t.koy(x0 + x, y0 + y, ton(renk, k))


def kemer_torba(t):
    u, v, w, h, d = 64, 27, 7, 1, 4
    t.kutu(u, v, w, h, d, deri(DERI_K, 80), kenar=0.35)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")
    for x in range(5, 9):
        for y in range(2):
            t.koy(x0 + x, y0 + y, ton(PIRINC, 0.6 if y == 0 else -0.5) if x in (5, 8) or y == 0 else ton(DERI_K, -1.2))
    # gülle torbası: deri, kapakta pirinç toka, altında gülle tümseği
    u, v, w, h, d = 88, 27, 3, 2, 2
    t.kutu(u, v, w, h, d, deri(DERI, 81), kenar=0.45)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")      # 6x4
    for x in range(6):
        t.koy(x0 + x, y0, ton(DERI, -1.0))
    for x in range(1, 5):
        t.koy(x0 + x, y0 + 1, ton(DERI, -0.8))
    t.koy(x0 + 2, y0 + 1, PIRINC)
    t.koy(x0 + 3, y0 + 1, ton(PIRINC, -0.6))
    t.dikis(x0, y1 - 1, x1 - 1, y1 - 1, ton(DERI, 1.2), 2)


# --- Top -------------------------------------------------------------------------------------------------------------

def silindir3b(renk, cx, cy, r, desen=None, tohum=0, parlak=0.9):
    """kutu3b işlevi: z boyunca uzanan kare kesitli parçayı (eksen (cx, cy), yarı kalınlık r) yuvarlak gösterir. Uzun
    yüzlerde kesit boyunca ortası açık, kenarlar koyu, üst-sol çeyrekte parlama; uç yüzlerde halka gölgesi. desen(x, y, z,
    yuz, k) → (renk, k) ya da None: boyuna desen (şerit, perçin) eklemek için. (Ortaklaşmaya aday: namlu, sap, boru.)"""
    def f(x, y, z, yuz):
        if yuz in ("on", "arka"):
            q = max(abs(x - cx), abs(y - cy)) / r
            k = 0.3 - 1.0 * q
        else:
            c = (x - cx) / r if yuz in ("ust", "alt") else (y - cy) / r
            k = 0.35 - 0.95 * c * c + {"ust": 0.35, "alt": -0.7}.get(yuz, 0.0)
            if -0.75 < c < -0.3:
                k += parlak
        k += (gur(int(x * 2 + 50), int(y * 2 + z * 3 + 50), tohum) - 0.5) * 0.15
        renk_ = renk
        if desen:
            d = desen(x, y, z, yuz, k)
            if d is not None:
                renk_, k = d
        return ton(renk_, k)
    return f


def top(t):
    """Pirinç top: yuvarlak gölgeli namlu, ağızda koyu delik, önde turuncu alev şeridi, bakır bilezikler, perçinli kuyruk."""
    def namlu_deseni(x, y, z, yuz, k):
        if yuz in ("on", "arka"):
            return None
        if -11.5 < z < -10.25:
            return TURUNCU, k + 0.2                       # ağza yakın turuncu şerit
        if -10.25 <= z < -9.75 and int(x * 2 + y * 2) % 2 == 0:
            return hex_("c03a1a"), k                      # alev dişleri
        if (z + 0.25) % 3 < 0.5 and -7 < z < 3 and int((x + y) * 2) % 3 == 0:
            return PIRINC, k + 1.4                        # perçin
        return None
    t.kutu3b(0, 32, 3, 3, 17, (-4, -1.5, -13), silindir3b(PIRINC, -2.5, 0, 1.5, namlu_deseni, 90))
    # ağız halkası: kalın pirinç, önde koyu delik
    t.kutu3b(40, 32, 4, 4, 2, (-4.5, -2, -15), silindir3b(PIRINC, -2.5, 0, 2, None, 91, 0.7))
    x0, y0, x1, y1 = t.yuz(40, 32, 4, 4, 2, "on")         # 8x8
    t.daire(x0 + 4, y0 + 4, 2.6, hex_("140c08"))
    t.daire(x0 + 4, y0 + 4, 1.4, hex_("060404"))
    t.koy(x0 + 2, y0 + 2, ton(hex_("140c08"), 2.5))
    # kuyruk: bakır hazne, köşelerde perçin, arkada kapak
    def percin(x, y, z, yuz, k):
        if yuz not in ("on", "arka") and abs((z - 5.5)) > 1 and int((x + y) * 2) % 3 == 0:
            return PIRINC, k + 1.0
        return None
    t.kutu3b(52, 32, 4, 4, 3, (-4.5, -2, 4), silindir3b(BAKIR, -2.5, 0, 2, percin, 92, 0.6))
    t.kutu3b(40, 40, 3, 3, 1, (-4, -1.5, -9), silindir3b(BAKIR, -2.5, 0, 1.5, None, 93, 0.5))
    t.kutu(48, 40, 1.5, 1, 1, deri(DERI_K, 94), kenar=0.3)
    for x in range(48 * 2, 53 * 2):
        for y in range(40 * 2, 42 * 2):
            if (x + y) % 3 == 0:
                t.golgele(x, y, -0.9)
    t.kutu(54, 40, 1, 1, 2, duz(DEMIR, 0.1, 95), kenar=0.4)
    t.kutu(60, 40, 2, 2, 1, duz(ton(BAKIR, -0.6), 0.1, 96), kenar=0.5)
    x0, y0, x1, y1 = t.yuz(60, 40, 2, 2, 1, "arka")
    t.boya((x0 + 1, y0 + 1, x1 - 1, y1 - 1), DEMIR)


def bomba(t):
    """E'deki fitilli bomba: koyu demir küre, parıltı, kırmızı bant; fitil ucu kor."""
    t.kutu3b(68, 32, 2, 2, 2, (-1, -1, -1), silindir3b(DEMIR, 0, 0, 1, None, 97, 1.1))
    for ad in ("sag", "on", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(68, 32, 2, 2, 2, ad)
        for x in range(x0, x1):
            t.koy(x, y0 + 2, ton(hex_("c03a1a"), -0.2))
    t.kutu(76, 32, 1, 1, 1, duz(hex_("d8c090"), 0.1, 98), kenar=0.2)
    x0, y0, x1, y1 = t.yuz(76, 32, 1, 1, 1, "ust")
    t.boya((x0, y0, x1, y1), hex_("ffb040"))

"""Dişli Profesör minik modeli (client/model/sampiyon/DisliProfesorModeli): 128x64 model pikseli, 2 kat çözünürlük
(256x128). Sol üst çeyrek ortak minik gövde (_minik.minik_govde + yüz), geri kalanı mucidin parçaları. Aynı betik iki taret
biriminin dokusunu da yazar (client/model/birim/DisliTaret, UstunTaret → textures/model/birim/<tur>.png, 1x).

Tasarım (özgün): açık ten, kocaman açık sarı kabarık saç (iki kat yığın, yanlarda tutam, dışa fışkıran perçemler; tutamlı
kürk deseni), gür sarı kaşlar, iri burun, kalın sarı bıyık (uçları kıvrık), pirinç çerçeveli mavi camlı gözlük (camın
ardında büyümüş, şaşkın gözler), beyaz laboratuvar önlüğü (yaka, bakır düğmeler, göğüs cebinde iki kalem, alt kenar
dikişli), sırtta deri alet çantası ve üstünde dönen bakır dişli, ağzından tornavida; elde pirinç İngiliz anahtarı (deri
sargılı sap, açık ağızlı baş). Taretler: pirinç sehpa, bakır kafa, mavi (üstünde turuncu) ışık camı, çelik namlu.

Yerleşim (model pikseli; Java'daki texOffs):
    saç 11x4x9 (64,0) + 7x3x6 (64,13) · yan tutam 3x5x6 (104,0) · perçem 1.5x3x1.5 (122,0) · bıyık 8x2x1 (90,13)
    burun 2x2x1.5 (108,13) · cam 3x3x1 (115,13) · köprü 2x1x1 (110,17) · kaş 3x1x1 (102,17) · gözlük sapı 0.5x0.5x4.5 (90,17)
    önlük 8x8x5 (0,32) · çanta 5x5x2 (26,32) · dişli 4x2x1 (40,32) + 2x4x1 (50,32) + göbek 1x1x1 (56,32) · tornavida 1x4x1 (60,32)
    anahtar: sap 1.5x10x1.5 (0,46) · baş 4x2x1.5 (6,46) · çene 1x2.5x1.5 (17,46) + kısa çene 1x2x1.5 (50,49) · topuz 2x1x2 (22,46) · sargı 2x3x2 (30,46)
    küçük taret 3x3x3 (38,46) + namlu 1x1x2 (50,46) · bomba 3x2x2 (64,32) + 2x3x2 (74,32) + 2x2x3 (82,32)
"""
import math
import os

from _minik import *
import _doku as D

TEN, TEN_K = hex_("eac49c"), hex_("c89a72")
SAC, SAC_A, SAC_K = hex_("f4e6a0"), hex_("fff8d0"), hex_("cdb468")
BEYAZ, BEYAZ_K = hex_("f0f0ea"), hex_("b8bccc")
PIRINC, PIRINC_K = hex_("d0a448"), hex_("8a6224")
BAKIR, BAKIR_K = hex_("c47444"), hex_("7a3e22")
MAVI, MAVI_A, MAVI_K = hex_("54b0f0"), hex_("c6ecff"), hex_("1e5aa0")
TURUNCU, TURUNCU_A = hex_("ff9632"), hex_("ffe2a0")
CELIK, CELIK_K = hex_("9aa2b0"), hex_("545a68")
PANTOLON = hex_("5a4a52")
AYAKKABI = hex_("4a2e1c")
DERI = hex_("7a4a28")
GOZ = hex_("1c130b")
KALEM_K, KALEM_M = hex_("c83a2a"), hex_("3a6ad0")


def uret():
    t = Tuval()
    minik_govde(t, ten=TEN, giysi=BEYAZ, bacak=PANTOLON, ayak=AYAKKABI, kafa=duz(TEN, 0.06, 1), pence=duz(TEN, 0.07, 2), tohum=60)
    kafa_ciz(t)
    sac(t)
    yuz_parcalari(t)
    gozluk(t)
    onluk(t)
    canta(t)
    anahtar(t)
    kucuk_taret(t)
    kure_boya(t, ((64, 32, 3, 2, 2), (-1.5, -1, -1)), ((74, 32, 2, 3, 2), (-1, -1.5, -1)), ((82, 32, 2, 2, 3), (-1, -1, -1.5)),
              yaricap=1.6, tohum=66, renk=BAKIR_K, kusak=MAVI, serit=MAVI_A)
    t.kaydet("disli_profesor")
    taret()
    ustun()


# --- Kafa ------------------------------------------------------------------------------------------------------------

def kafa_ciz(t):
    """Yüz (gözlük camlarının ardında kalır; burun ve bıyık 3B), yanak pembesi; tepe ve ense saç dibi (kabarık saçın altı)."""
    minik_yuz(t, TEN, goz=GOZ, ifade="saskin", yanak=hex_("e8907c"), alin_golgesi=False)
    x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, "on")
    for x in range(x0, x1):                                # alında kırışıklık (iki ince çizgi)
        if 3 < x - x0 < 14:
            t.golgele(x, y0 + 1, -0.5 if (x - x0) % 3 else -0.8)
    for ad in ("ust", "arka", "sag", "sol"):
        x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, ad)
        for x in range(x0, x1):
            for y in range(y0, y1):
                if ad == "ust" or y - y0 < 9:
                    t.koy(x, y, sac_rengi(SAC_K, x, y, 61, 0.2))


def sac(t):
    """Kabarık saç: tutamlı kürk (aşağı yatık V tutamlar, açık uçlar), yığının altı koyu; yan tutamlar ve perçemler."""
    kabarik = kurk(SAC, 62, yogunluk=0.24)
    t.kutu(64, 0, 11, 4, 9, kabarik, kenar=0.25)
    t.kutu(64, 13, 7, 3, 6, kurk(SAC_A, 63, yogunluk=0.22), kenar=0.25)
    t.kutu(104, 0, 3, 5, 6, kurk(SAC, 64, yogunluk=0.26), kenar=0.3)
    for (u, v, w, h, d) in ((64, 0, 11, 4, 9), (64, 13, 7, 3, 6), (104, 0, 3, 5, 6)):
        for ad in ("sag", "on", "sol", "arka"):            # alt kenar kırık tutamlar
            x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
            for x in range(x0, x1):
                if (x * 5) % 7 < 2:
                    t.sil(x, y1 - 1)
                elif (x * 3) % 5 == 0:
                    t.golgele(x, y1 - 1, -0.8)
    # perçem: dibi saç rengi, uca doğru açık
    u, v, w, h, d = 122, 0, 1.5, 3, 1.5
    for ad in ("on", "sag", "sol", "arka", "ust", "alt"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        for x in range(x0, x1):
            for y in range(y0, y1):
                oran = (y - y0) / max(1, y1 - y0 - 1)          # 0 uç, 1 dip
                k = 0.9 - 0.9 * oran - (0.4 if (x - x0) == 0 else 0) if ad not in ("ust", "alt") else (1.0 if ad == "ust" else -0.6)
                t.koy(x, y, ton(SAC, k))


def yuz_parcalari(t):
    """Bıyık (kalın, uçları kıvrık; ortası ağzı örter), burun (iri, ışıklı uç), gür kaşlar."""
    t.kutu(90, 13, 8, 2, 1, kurk(SAC, 65, yogunluk=0.3), kenar=0.3)
    x0, y0, x1, y1 = t.yuz(90, 13, 8, 2, 1, "on")          # 16x4
    for x in range(16):
        for y in range(4):
            uc = x in (0, 15)
            if uc and y < 2:
                t.sil(x0 + x, y0 + y)                         # uçlar aşağı kıvrık
            elif x in (7, 8) and y == 0:
                t.koy(x0 + x, y0 + y, ton(SAC_K, -0.5))      # ortada ayrık
            elif y == 3 and x % 3 == 1:
                t.koy(x0 + x, y0 + y, ton(SAC_K, -0.2))
    t.kutu(108, 13, 2, 2, 1.5, duz(TEN, 0.08, 66), kenar=0.35)
    x0, y0, x1, y1 = t.yuz(108, 13, 2, 2, 1.5, "on")
    t.koy(x0 + 1, y0 + 1, ton(TEN, 1.2))                     # parlak burun ucu
    t.koy(x0 + 2, y0 + 1, ton(TEN, 0.8))
    for x in range(x0, x1):
        t.koy(x, y1 - 1, ton(hex_("e8907c"), -0.2))           # kızarık burun altı
    t.kutu(102, 17, 3, 1, 1, kurk(SAC_A, 67, yogunluk=0.3), kenar=0.2)


def gozluk(t):
    """Camlar: pirinç çerçeve, içi mavi cam; camın ardında büyümüş beyaz göz, koyu bebek, iki parıltı. Köprü ve saplar pirinç."""
    u, v, w, h, d = 115, 13, 3, 3, 1
    t.kutu(u, v, w, h, d, duz(PIRINC, 0.1, 68), kenar=0.3)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")             # 6x6
    for x in range(6):
        for y in range(6):
            kenar = x in (0, 5) or y in (0, 5)
            kose = (x in (0, 5)) and (y in (0, 5))
            if kose:
                c = ton(PIRINC_K, 0)
            elif kenar:
                c = ton(PIRINC, 0.6 if y == 0 or x == 0 else -0.4)
            else:
                dx, dy = x - 2.5, y - 2.6
                r = math.hypot(dx, dy)
                if r < 1.55:
                    c = (252, 252, 246) if r > 0.75 else GOZ   # büyümüş göz: beyaz halka, koyu bebek
                else:
                    c = ton(MAVI, 0.4 - 0.3 * y / 5)
            t.koy(x0 + x, y0 + y, c)
    t.koy(x0 + 1, y0 + 1, MAVI_A + (255,))                  # parıltı
    t.koy(x0 + 2, y0 + 2, (255, 255, 255))
    t.kutu(110, 17, 2, 1, 1, duz(PIRINC, 0.1, 69), kenar=0.3)
    t.kutu(90, 17, 0.5, 0.5, 4.5, duz(PIRINC_K, 0.1, 70), kenar=0.0)


# --- Gövde -----------------------------------------------------------------------------------------------------------

def onluk(t):
    """Beyaz önlük: kumaş deseni, önde V yaka (içi koyu gömlek), dikey düğme sırası (bakır), göğüs cebi + iki kalem, alt
    kenar dikişi; yanlarda ve arkada kıvrım, arkada orta dikiş."""
    u, v, w, h, d = 0, 32, 8, 8, 5
    t.kutu(u, v, w, h, d, kumas(BEYAZ, 71), kenar=0.3)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")             # 16x16
    for y in range(0, 8):                                     # V yaka
        for x in range(16):
            if abs(x - 7.5) < 4.5 - y * 0.55:
                t.koy(x0 + x, y0 + y, ton(hex_("6a8aa8"), -0.2 + 0.1 * y) if abs(x - 7.5) < 3.6 - y * 0.55 else ton(BEYAZ_K, -0.2))
    for y in (8, 11, 14):                                     # düğmeler
        t.koy(x0 + 8, y0 + y, ton(BAKIR, 0.4))
        t.koy(x0 + 9, y0 + y, ton(BAKIR, -0.4))
        t.koy(x0 + 8, y0 + y + 1, ton(BAKIR_K, 0))
    for x in range(10, 15):                                   # göğüs cebi (bakana göre sağ)
        t.koy(x0 + x, y0 + 7, ton(BEYAZ_K, -0.6))
        t.koy(x0 + x, y0 + 10, ton(BEYAZ_K, -0.2))
    for x in (10, 14):
        for y in range(7, 11):
            t.koy(x0 + x, y0 + y, ton(BEYAZ_K, -0.4))
    for (x, renk) in ((11, KALEM_K), (13, KALEM_M)):          # kalemler cepten bakar
        for y in (4, 5, 6):
            t.koy(x0 + x, y0 + y, ton(renk, 0.3 if y == 4 else 0))
    for x in range(x0, x1):                                   # alt kenar dikişi
        t.koy(x, y1 - 1, ton(BEYAZ_K, -0.3))
        if x % 2 == 0:
            t.koy(x, y1 - 3, ton(BEYAZ_K, 0))
    a = t.yuz(u, v, w, h, d, "arka")
    for y in range(a[1] + 4, a[3]):
        t.koy(a[0] + 8, y, ton(BEYAZ_K, -0.2))
    for ad in ("sag", "sol"):
        a = t.yuz(u, v, w, h, d, ad)
        for y in range(a[1], a[3]):
            t.koy(a[0] + 4, y, ton(BEYAZ_K, 0.2 if y % 4 else -0.3))
    t.cerceve(t.yuz(u, v, w, h, d, "alt"), ton(BEYAZ_K, -0.5))


def canta(t):
    """Deri alet çantası (kapak, toka, dikiş); dişli bakır (dişleri açık, göbek pirinç); tornavida: kızıl sap, çelik uç."""
    t.kutu(26, 32, 5, 5, 2, deri(DERI, 72), kenar=0.45)
    x0, y0, x1, y1 = t.yuz(26, 32, 5, 5, 2, "arka")          # dışa bakan yüz, 10x10
    for x in range(10):
        t.koy(x0 + x, y0 + 3, ton(DERI, -1.0))
        for y in range(3):
            t.golgele(x0 + x, y0 + y, -0.4)
    t.boya((x0 + 4, y0 + 3, x0 + 6, y0 + 5), ton(PIRINC, 0.3))
    t.dikis(x0 + 1, y0 + 6, x0 + 1, y1 - 2, ton(DERI, 1.2), 2)
    t.dikis(x0 + 8, y0 + 6, x0 + 8, y1 - 2, ton(DERI, 1.2), 2)

    def disli_f(x, y, z, yz):
        r = math.hypot(x, y)
        if yz in ("on", "arka"):
            if r < 0.6:
                return ton(BAKIR_K, -0.6)
            dis = (abs(x) > 1.4 or abs(y) > 1.4)
            return ton(BAKIR, (0.6 if dis else 0.1) - 0.25 * (x + y) / 2)
        return ton(BAKIR, -0.3 if yz in ("alt", "sol") else 0.3)
    t.kutu3b(40, 32, 4, 2, 1, (-2, -1, -0.5), disli_f)
    t.kutu3b(50, 32, 2, 4, 1, (-1, -2, -0.5), disli_f)
    t.kutu(56, 32, 1, 1, 1, duz(PIRINC, 0.1, 73), kenar=0.3)
    u, v, w, h, d = 60, 32, 1, 4, 1
    for ad in ("on", "sag", "sol", "arka", "ust", "alt"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        for x in range(x0, x1):
            for y in range(y0, y1):
                j = (y - y0) / max(1, y1 - y0 - 1)
                if ad == "ust":
                    c = ton(CELIK, 0.6)
                elif ad == "alt":
                    c = ton(KALEM_K, -0.8)
                else:
                    c = ton(CELIK, 0.4 - 0.3 * j) if j < 0.5 else ton(KALEM_K, 0.2 - 0.5 * (j - 0.5))
                t.koy(x, y, c)


def anahtar(t):
    """İngiliz anahtarı: pirinç sap (ışıklı kenar), deri sargı, açık ağızlı baş (iç yüzler koyu), bakır topuz."""
    for (u, v, w, h, d), renk, kenar in (((0, 46, 1.5, 10, 1.5), PIRINC, 0.3), ((6, 46, 4, 2, 1.5), PIRINC, 0.4),
                                         ((17, 46, 1, 2.5, 1.5), PIRINC, 0.4), ((50, 49, 1, 2, 1.5), PIRINC, 0.4),
                                         ((22, 46, 2, 1, 2), BAKIR, 0.4)):
        t.kutu(u, v, w, h, d, duz(renk, 0.08, u + v), kenar=kenar)
    x0, y0, x1, y1 = t.yuz(0, 46, 1.5, 10, 1.5, "on")
    for y in range(y0, y1):
        t.koy(x0, y, ton(PIRINC, 1.0))                        # sapın ışıklı kenarı
        if (y - y0) % 5 == 2:
            t.koy(x1 - 1, y, ton(PIRINC_K, 0.2))              # perçin izi
    x0, y0, x1, y1 = t.yuz(6, 46, 4, 2, 1.5, "on")
    t.boya((x0 + 3, y0, x1 - 3, y0 + 1), ton(PIRINC_K, -0.4))   # baş üstü: ağzın dibi (iki çene arası) koyu
    t.kutu(30, 46, 2, 3, 2, deri(DERI, 74), kenar=0.4)
    for ad in ("on", "sag", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(30, 46, 2, 3, 2, ad)
        for y in range(y0, y1, 2):
            for x in range(x0, x1):
                t.golgele(x, y, -0.6)                         # sargı halkaları


def kucuk_taret(t):
    """Q'da elde taşınan katlanmış küçük taret: bakır kutu, önünde mavi göz, çelik namlu."""
    t.kutu(38, 46, 3, 3, 3, duz(BAKIR, 0.1, 75), kenar=0.45)
    x0, y0, x1, y1 = t.yuz(38, 46, 3, 3, 3, "on")
    t.boya((x0 + 2, y0 + 1, x0 + 4, y0 + 3), ton(MAVI, 0.6))
    t.kutu(50, 46, 1, 1, 2, duz(CELIK, 0.1, 76), kenar=0.3)


# --- Taret birimleri (client/model/birim; 1 piksel = 1 texel) ----------------------------------------------------------
# Kutu yerleşimi Java'daki texOffs + addBox ile aynı tablo; birim_denetle aynı tabloyla çakışma / boş yüz / taşma arar.

TARET = {                          # DisliTaret, 64x32
    "ayak": (0, 0, 1, 8, 1),
    "ayak_uc": (4, 0, 2, 1, 2),
    "gobek": (12, 0, 4, 2, 4),
    "govde": (0, 10, 5, 4, 6),
    "namlu": (22, 10, 2, 2, 6),
    "agiz": (38, 10, 3, 3, 1),
    "egzoz": (46, 10, 3, 2, 1),
    "cam": (0, 20, 3, 2, 3),
    "disli": (12, 20, 1, 3, 3),
    "cerceve": (20, 20, 4, 1, 4),
}
USTUN = {                          # UstunTaret, 64x64
    "ayak": (0, 0, 2, 11, 2),
    "ayak_uc": (8, 0, 3, 1, 3),
    "gobek": (20, 0, 6, 3, 6),
    "govde": (0, 13, 8, 6, 8),
    "namlu": (32, 13, 2, 2, 8),
    "agiz": (52, 13, 3, 3, 1),
    "cam": (0, 27, 4, 3, 4),
    "plaka": (16, 27, 1, 5, 6),
    "egzoz": (30, 27, 2, 3, 2),
    "anten": (38, 27, 1, 4, 1),
    "cerceve": (42, 27, 5, 1, 5),
    "disli": (0, 38, 1, 4, 4),
}


def birim_denetle(ad, tablo, img):
    """Birim dokusu ile yerleşim tablosu uyumlu mu (ModelAltyapiTest'in DokuDenetimi'nin betik eşi; diken_bahcivan.py'deki
    eşiyle aynı, ortaklaşmaya aday): her yüz dokunun içinde, en az bir opak piksel, farklı kutuların yüzleri üst üste binmiyor."""
    en, boy = img.size
    yuzler_ = []
    for parca, (u, v, w, h, d) in tablo.items():
        for yz in D.YUZLER:
            x0, y0, x1, y1 = D.yuz(u, v, w, h, d, yz)
            if x1 <= x0 or y1 <= y0:
                continue
            assert x1 <= en and y1 <= boy, f"{ad}: {parca} {yz} yüzü dokudan taşıyor ({x0},{y0})-({x1},{y1})"
            assert any(img.getpixel((x, y))[3] for x in range(x0, x1) for y in range(y0, y1)), f"{ad}: {parca} {yz} yüzü boyanmamış"
            yuzler_.append((parca, (x0, y0, x1, y1)))
    for i, (a, ra) in enumerate(yuzler_):
        for b, rb in yuzler_[i + 1:]:
            if a != b and min(ra[2], rb[2]) > max(ra[0], rb[0]) and min(ra[3], rb[3]) > max(ra[1], rb[1]):
                raise AssertionError(f"{ad}: doku çakışması {a} {ra} ↔ {b} {rb}")


def birim_kaydet(img, tur):
    klasor = os.path.join(DOKU_KOK, "birim")
    os.makedirs(klasor, exist_ok=True)
    img.save(os.path.join(klasor, tur + ".png"))


def isik_cami(img, yer, renk, acik, koyu):
    """Parlayan cam: yan yüzlerde ortası açık (iç ışık), kenara doğru renk, alt kenar koyu; üst yüz en açık, ortada beyaz nokta."""
    u, v, w, h, d = yer
    for yz in D.YUZLER:
        x0, y0, x1, y1 = D.yuz(u, v, w, h, d, yz)
        fw, fh = x1 - x0, y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                dx = abs((x - x0 + 0.5) / fw - 0.5) * 2
                dy = abs((y - y0 + 0.5) / fh - 0.5) * 2
                m = max(dx, dy)
                if yz == "alt":
                    c = golge(koyu, 1.0)
                elif yz == "ust":
                    c = karistir(acik, renk, m * 0.7)
                else:
                    c = karistir(acik, renk, min(1.0, m * 0.9 + 0.15))
                    if y == y1 - 1:
                        c = karistir(c, koyu, 0.5)
                img.putpixel((x, y), c)
        if yz == "ust" and fw >= 3:
            img.putpixel((x0 + fw // 2, y0 + fh // 2), (255, 255, 255, 255))


def disli_yuz(img, yer, renk, koyu):
    """Yan dişli (1 kalın): geniş yüzlerde dişler (dış halka benekli), göbek koyu; kalınlık yüzleri dama dişli."""
    u, v, w, h, d = yer
    for yz in D.YUZLER:
        x0, y0, x1, y1 = D.yuz(u, v, w, h, d, yz)
        fw, fh = x1 - x0, y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                i, j = x - x0, y - y0
                if yz in ("sag", "sol"):
                    cx, cy = (fw - 1) / 2, (fh - 1) / 2
                    r = max(abs(i - cx), abs(j - cy))
                    kose = abs(i - cx) == cx and abs(j - cy) == cy
                    if kose:
                        c = (0, 0, 0, 0)
                    elif r < 0.6:
                        c = golge(koyu, 0.9)
                    else:
                        c = golge(renk, 1.15 if (i + j) % 2 == 0 else 0.9)
                else:
                    c = golge(renk if (i + j) % 2 == 0 else koyu, D.YAN_ISIK.get(yz, 1.05 if yz == "ust" else 0.7))
                img.putpixel((x, y), c)


def taret_boya(img, T, cam, cam_a, cam_k, tohum):
    """İki taretin ortak boyası: pirinç ayaklar (uçta koyu taban), pirinç göbek, bakır gövde (önde perçin, arkada ızgara), çelik
    namlu (ağız koyu), egzoz, pirinç cam çerçevesi, parlayan cam, yan dişliler."""
    D.metal_boya(img, T["ayak"], PIRINC, tohum=tohum, parlama=0.22)
    D.metal_boya(img, T["ayak_uc"], PIRINC_K, tohum=tohum + 1, parlama=0.1)
    D.metal_boya(img, T["gobek"], PIRINC, tohum=tohum + 2, parlama=0.25, percin=PIRINC_K)
    D.metal_boya(img, T["govde"], BAKIR, tohum=tohum + 3, parlama=0.24, percin=PIRINC, trim=PIRINC)
    u, v, w, h, d = T["govde"]
    D.yuz_boya(img, T["govde"], "arka", lambda i, j, fw, fh: golge(BAKIR_K, 0.8) if 0 < j < fh - 2 and i % 2 == 1 and 0 < i < fw - 1 else None)
    D.yuz_boya(img, T["govde"], "on", lambda i, j, fw, fh: golge(cam, 1.0) if (i in (0, fw - 1)) and j == 1 else None)   # yan ışıklar
    D.metal_boya(img, T["namlu"], CELIK, tohum=tohum + 4, parlama=0.3)
    D.metal_boya(img, T["agiz"], CELIK_K, tohum=tohum + 5, parlama=0.2)
    D.yuz_boya(img, T["agiz"], "on", lambda i, j, fw, fh: golge((20, 20, 26), 1.0) if 0 < i < fw - 1 and 0 < j < fh - 1 else None)
    D.yuz_boya(img, T["namlu"], "on", lambda i, j, fw, fh: golge((20, 20, 26), 1.0))
    D.metal_boya(img, T["egzoz"], CELIK_K, tohum=tohum + 6, parlama=0.15)
    D.yuz_boya(img, T["egzoz"], "arka", lambda i, j, fw, fh: golge((30, 26, 24), 1.0) if 0 < i < fw - 1 or fw <= 2 else None)
    D.metal_boya(img, T["cerceve"], PIRINC, tohum=tohum + 7, parlama=0.3)
    isik_cami(img, T["cam"], cam, cam_a, cam_k)
    disli_yuz(img, T["disli"], BAKIR, BAKIR_K)


def taret():
    img = D.yeni(64, 32)
    taret_boya(img, TARET, MAVI, MAVI_A, MAVI_K, 80)
    birim_denetle("disli_profesor_taret", TARET, img)
    birim_kaydet(img, "disli_profesor_taret")


def ustun():
    img = D.yeni(64, 64)
    taret_boya(img, USTUN, TURUNCU, TURUNCU_A, BAKIR_K, 90)
    D.metal_boya(img, USTUN["plaka"], CELIK, tohum=98, parlama=0.25, percin=PIRINC, trim=TURUNCU)
    D.metal_boya(img, USTUN["anten"], CELIK_K, tohum=99, parlama=0.2)
    D.yuz_boya(img, USTUN["anten"], "ust", lambda i, j, fw, fh: golge(TURUNCU_A, 1.0))
    birim_denetle("disli_profesor_ustun", USTUN, img)
    birim_kaydet(img, "disli_profesor_ustun")

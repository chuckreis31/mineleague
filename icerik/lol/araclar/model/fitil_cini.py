"""Fitil Cini minik modeli (client/model/sampiyon/FitilCiniModeli): 128x64 model pikseli, 2 kat çözünürlük (256x128).
Sol üst çeyrek ortak minik gövde (_minik.minik_govde + yüz), geri kalanı patlayıcı ustasının parçaları. Renkler skin ve
portreyle aynı aileden (araclar/skinler.py → fitil_cini, resimler.py → fitil_cini_portre): açık yeşil ten, kızıl bandana,
kavrulmuş turuncu saç, kahverengi deri giysi, açık kayış, koyu demir bombalar.

Yerleşim (model pikseli; Java'daki texOffs):
    bandana 9x2x8 (64,0) · düğüm 2x2x1.5 (100,0) · bandana ucu 2x5x0 (108,0) · diken saç 1.5x4.5x1.5 (112,0)
    kulak 5x2.5x1 (64,12) + uç 3x1.5x1 (76,12) · küpe 1x1.5x0.5 (84,12) · göz kapakları 2.5x2.5 (88,12) (92,12)
    göğüs bombası 1.5x1.5x1.5 (96,12) · kemer 7x1x4 (64,16)
    sırt çantası 5x5x2.5 (64,22) + kapak 5x2x3 (80,22) · çantadaki bomba 2x2x2 (96,22) + fitil 0x2x1 (104,22)
    bomba 4x3x3 (0,32) + 3x4x3 (14,32) + 3x3x4 (26,32) · ağız 1.5x1x1.5 (40,32) · fitil 0x2.5x1.5 (46,32)
    kıvılcım 2x2x0 (50,32) + 0x2x2 (54,32) · elde çanta 3x3x2 (92,36)
    dev bomba 8x6x6 (0,40) + 6x8x6 (28,40) + 6x6x8 (64,36) · ağız 3x2x3 (52,40) · fitil 0x4x2 (52,46)
"""
import math

from _minik import *

TEN, TEN_K = hex_("9ac070"), hex_("6a9048")
GOZ = hex_("1a1408")
SAC = hex_("ff8a30")
KAVRUK = hex_("3a1a0c")
KIZIL = hex_("c02818")
DERI, DERI_A = hex_("6a4a2a"), hex_("8a5a2a")
PANTOLON = hex_("4a3a2a")
CIZME = hex_("2a1a0a")
KAYIS = hex_("c0a070")
DEMIR = hex_("2e2e3a")
PIRINC = hex_("d8a848")
IS = hex_("4a4a40")
KIVILCIM, KIVILCIM_A = hex_("ff9a20"), hex_("fff2a0")
FITIL = hex_("8a6a40")
CUVAL = hex_("c8a878")
ALTIN = hex_("f0c04a")


def uret():
    t = Tuval()
    minik_govde(t, ten=TEN, giysi=DERI, bacak=PANTOLON, ayak=CIZME, kafa=duz(TEN, 0.07, 1), pence=duz(TEN, 0.08, 4), tohum=14)
    kafa_ciz(t)
    yuz_ciz(t)
    govde_ciz(t)
    bandana(t)
    dikenler(t)
    kulak(t)
    goz_kapagi_dokusu(t, 88, 12, TEN, GOZ)
    kemer(t)
    sirt_cantasi(t)
    kure_boya(t, ((0, 32, 4, 3, 3), (-2, -1.5, -1.5)), ((14, 32, 3, 4, 3), (-1.5, -2, -1.5)), ((26, 32, 3, 3, 4), (-1.5, -1.5, -2)),
               yaricap=2.1, tohum=60)
    kure_boya(t, ((0, 40, 8, 6, 6), (-4, -3, -3)), ((28, 40, 6, 8, 6), (-3, -4, -3)), ((64, 36, 6, 6, 8), (-3, -3, -4)),
               yaricap=4.2, tohum=61, dev=True)
    kure_boya(t, ((96, 12, 1.5, 1.5, 1.5), (-0.75, -0.75, -0.75)), yaricap=0.9, tohum=62)
    kure_boya(t, ((96, 22, 2, 2, 2), (-1, -2, -1)), yaricap=1.2, tohum=63, merkez=(0, -1, 0))
    agizlar(t)
    fitiller(t)
    kivilcim_boya(t, 50, 32, KIVILCIM, KIVILCIM_A)
    el_cantasi(t)
    t.kaydet("fitil_cini")


# --- Kafa ------------------------------------------------------------------------------------------------------------

def kafa_ciz(t):
    """Tepe kavruk turuncu saç (bandananın içinden görünür), ense ve yanlarda kısa kırpık saç, alt kısımlar yeşil ten."""
    x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, "ust")
    for x in range(x0, x1):
        for y in range(y0, y1):
            k = 0.1 + (gur(x, y, 3) - 0.5) * 0.6 - (0.6 if (x + y) % 3 == 0 else 0)
            t.koy(x, y, ton(SAC, k) if gur(x // 2, y // 2, 4) > 0.2 else ton(KAVRUK, 0.3))
    for ad in ("sag", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, ad)
        for x in range(x0, x1):
            for y in range(y0 + 5, y0 + 7):
                t.koy(x, y, ton(SAC, -0.4 - 0.3 * (y - y0 - 5) + (gur(x, y, 5) - 0.5) * 0.5))
            t.golgele(x, y0 + 7, -0.6)


def yuz_ciz(t):
    """Deli bakışlı yüz: iri beyaz gözler (göz bebekleri farklı yerde), kalın koyu kaşlar, kulaktan kulağa sırıtış ve diş
    sırası, yanakta ve alında is lekeleri."""
    minik_yuz(t, TEN, goz=GOZ, ifade="neseli", yanak=hex_("c87858"), alin_golgesi=True)
    x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, "on")

    def k(x, y, renk):
        t.koy(x0 + x, y0 + y, renk)

    for gx, ic in GOZLER:
        for j, satir in enumerate(GOZ_MASKE):
            for i, c in enumerate(satir):
                if c == "#":
                    k(gx + i, 5 + j, ton((250, 248, 236), -0.6 if j == 4 or i in (0, 4) and j > 2 else 0.2))
        # göz bebeği: sol göz büyük ve içe-yukarı, sağ göz küçük ve dışa (çılgın bakış)
        if gx < 9:
            for (px, py) in ((2, 1), (3, 1), (2, 2), (3, 2)):
                k(gx + px, 5 + py, GOZ)
            k(gx + 2, 6, (255, 255, 255))
        else:
            for (px, py) in ((1, 2), (1, 3)):
                k(gx + px, 5 + py, GOZ)
        k(gx - 1 if gx < 9 else gx + 5, 6, ton(TEN, -1.0))
    for (gx, kas) in ((2, ((0, 3), (1, 3), (2, 2), (3, 2), (4, 3))), (11, ((0, 2), (1, 2), (2, 3), (3, 3), (4, 3)))):
        for (x, y) in kas:
            k(gx + x, y, ton(TEN_K, -1.6))
            k(gx + x, y + 1, ton(TEN_K, -0.9))
    # sırıtış: geniş, uçları kalkık; üstte diş sırası
    for x in range(5, 14):
        k(x, 13, ton(TEN_K, -2.4))
        if 6 <= x <= 12:
            k(x, 12, (250, 246, 228) if x % 3 else (210, 204, 180))
    for (x, y) in ((4, 12), (14, 12), (4, 11), (14, 11)):
        k(x, y, ton(TEN_K, -2.0))
    for x in range(7, 12):
        k(x, 14, ton(TEN_K, -0.8))
    # is lekeleri
    for (cx, cy, r) in ((2.6, 11.6, 1.8), (15.2, 3.8, 1.3), (12.5, 14.0, 1.0)):
        t.daire(x0 + cx, y0 + cy, r, IS, 0.55)


def bandana(t):
    """Kızıl bandana: kıvrımlar (çapraz), beyaz benekler, alt ve üst kenar koyu dikiş; düğüm ve uçlar aynı kumaş."""
    u, v, w, h, d = 64, 0, 9, 2, 8

    def kumas_k(x, y, en, boy, yuz):
        k = 0.35 - 0.7 * y / max(1, boy - 1) + (gur(x, y, 20) - 0.5) * 0.2
        if (x + y * 2) % 7 == 0:
            k -= 0.45                                         # kıvrım
        return KIZIL, k

    for ad in ("on", "sag", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        en, boy = x1 - x0, y1 - y0
        for x in range(en):
            for y in range(boy):
                renk, k = kumas_k(x, y, en, boy, ad)
                if y in (0, boy - 1):
                    k -= 0.5
                c = ton(renk, k)
                if (x * 5 + y * 3) % 11 == 0 and 0 < y < boy - 1:
                    c = ton((240, 230, 220), -0.2)            # benek
                t.koy(x0 + x, y0 + y, c)
    for ad, k in (("ust", 0.2), ("alt", -0.8)):                   # halka: üstü / altı yalnız kalınlığı (saç içinden görünür)
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        for x in range(x0, x1):
            for y in range(y0, y1):
                if x in (x0, x1 - 1) or y in (y0, y1 - 1):
                    t.koy(x, y, ton(KIZIL, k))
    t.kutu(100, 0, 2, 2, 1.5, kumas_k, kenar=0.5)
    x0, y0, x1, y1 = t.yuz(100, 0, 2, 2, 1.5, "arka")
    t.koy(x0 + 1, y0 + 1, ton(KIZIL, -1.2))
    t.koy(x0 + 2, y0 + 2, ton(KIZIL, -1.2))
    # uç (güney yüzü, 4x10): aşağı daralan, ucu çatal
    x0, y0, x1, y1 = t.yuz(108, 0, 2, 5, 0, "arka")
    for y in range(y1 - y0):
        for x in range(x1 - x0):
            if y >= 8 and x in (1, 2):
                continue
            k = 0.2 - 0.08 * y - (0.5 if x == 0 else 0) + (gur(x, y, 21) - 0.5) * 0.2
            t.koy(x0 + x, y0 + y, ton(KIZIL, k))


def dikenler(t):
    """Diken saç tutamı: dibi parlak turuncu, uca doğru kavrulmuş (kızıl, sonra is karası)."""
    u, v, w, h, d = 112, 0, 1.5, 4.5, 1.5
    for ad in ("on", "sag", "sol", "arka", "ust", "alt"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        en, boy = x1 - x0, y1 - y0
        for x in range(en):
            for y in range(boy):
                if ad == "ust":
                    t.koy(x0 + x, y0 + y, ton(KAVRUK, -0.2))
                    continue
                if ad == "alt":
                    t.koy(x0 + x, y0 + y, ton(SAC, -0.8))
                    continue
                oran = y / max(1, boy - 1)               # 0 uç, 1 dip
                if oran < 0.13:
                    c = ton(KAVRUK, 0.2 - (0.4 if x % 2 else 0))
                elif oran < 0.3:
                    c = ton(karistir(KIZIL, SAC, 0.4), 0.3)
                else:
                    c = ton(SAC, 0.7 - 0.7 * oran - (0.45 if x == 0 else 0) + (0.3 if x == 1 else 0))
                t.koy(x0 + x, y0 + y, c)


def kulak(t):
    """Uzun sivri kulak: yeşil, önde koyu iç kulak oluğu, uç sivri (köşeler boş); küpe altın halka."""
    for (u, v, w, h, d) in ((64, 12, 5, 2.5, 1), (76, 12, 3, 1.5, 1)):
        t.kutu(u, v, w, h, d, duz(TEN, 0.08, 40 + u), kenar=0.35)
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")
        for x in range(x0 + 1, x1 - 1):
            t.koy(x, y0 + (y1 - y0) // 2, ton(TEN_K, -0.8))
            if (y1 - y0) > 3:
                t.koy(x, y0 + (y1 - y0) // 2 + 1, ton(TEN_K, -0.4))
    for ad in ("on", "arka"):
        x0, y0, x1, y1 = t.yuz(76, 12, 3, 1.5, 1, ad)
        t.sil(x0, y1 - 1) if ad == "on" else t.sil(x1 - 1, y1 - 1)
    t.kutu(84, 12, 1, 1.5, 0.5, duz(ALTIN, 0.1, 45), kenar=0.3)
    for ad in ("on", "arka"):
        x0, y0, x1, y1 = t.yuz(84, 12, 1, 1.5, 0.5, ad)
        t.koy(x0 + 0, y0 + 1, (0, 0, 0, 0))
        t.koy(x0 + 1, y0 + 1, (0, 0, 0, 0))


# --- Gövde -----------------------------------------------------------------------------------------------------------

def govde_ciz(t):
    """Deri yelek: yaka gölgesi, önde açık kayış (sağ omuzdan sol kalçaya; üstüne bomba takılı), yamalar, is lekeleri; arkada
    çanta kayışları."""
    u, v, w, h, d = 0, 16, 7, 7, 4
    for ad in ("on", "sag", "sol", "arka"):
        a = t.yuz(u, v, w, h, d, ad)
        for x in range(a[0], a[2]):
            t.golgele(x, a[1], -1.2)
            t.golgele(x, a[1] + 1, -0.6)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")             # 14x14
    for i in range(14):
        x, y = i, round(i * 0.85)
        if y > 11:
            break
        for (dy, k) in ((0, 0.6), (1, 0.0), (2, -0.6)):
            t.koy(x0 + x, y0 + y + dy, ton(KAYIS, k + (0.3 if i % 3 == 0 and dy == 1 else 0)))
    # yama (sol göğüs, bakana göre sağ) ve dikiş
    for x in range(9, 13):
        for y in range(2, 5):
            t.koy(x0 + x, y0 + y, ton(DERI_A, 0.3 - (0.5 if y == 4 else 0)))
    t.dikis(x0 + 9, y0 + 2, x0 + 12, y0 + 2, ton(KAYIS, 0.6), 2)
    t.daire(x0 + 3.0, y0 + 10.5, 1.6, IS, 0.5)
    a = t.yuz(u, v, w, h, d, "arka")
    for x in (2, 3, 10, 11):
        for y in range(0, 12):
            t.koy(a[0] + x, a[1] + y, ton(KAYIS, -0.3 if x in (3, 11) else 0.2))
    for ad in ("sag", "sol"):
        a = t.yuz(u, v, w, h, d, ad)
        t.dikis(a[0] + 3, a[1] + 2, a[0] + 3, a[3] - 3, ton(DERI, 1.1), 2)


def kemer(t):
    u, v, w, h, d = 64, 16, 7, 1, 4
    t.kutu(u, v, w, h, d, deri(hex_("4a3018"), 50), kenar=0.35)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")
    for x in range(5, 9):
        for y in range(2):
            t.koy(x0 + x, y0 + y, ton(PIRINC, 0.5 if y == 0 else -0.5) if x in (5, 8) or y == 0 else ton(hex_("4a3018"), -1.3))
    for ad in ("sag", "sol"):                                 # yanlarda fitil sargısı
        a = t.yuz(u, v, w, h, d, ad)
        for x in range(a[0], a[2]):
            t.koy(x, a[1] + (x % 2), ton(FITIL, 0.3))


def sirt_cantasi(t):
    """Sırt çantası: yıpranmış deri, yanlarda dikiş, önde (sırta bakan değil, dışa bakan arka yüzde) yama ve kızıl çarpı
    işareti; kapak koyu, pirinç tokalı."""
    u, v, w, h, d = 64, 22, 5, 5, 2.5
    t.kutu(u, v, w, h, d, deri(DERI_A, 70), kenar=0.45)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "arka")            # 10x10, dışa bakan yüz
    for i in range(2, 8):
        for (x, y) in ((i, i), (9 - i, i)):
            t.koy(x0 + x, y0 + y, ton(KIZIL, 0.2 if i % 2 else -0.3))
    for ad in ("sag", "sol"):
        a = t.yuz(u, v, w, h, d, ad)
        t.dikis(a[0] + 1, a[1] + 1, a[0] + 1, a[3] - 2, ton(DERI_A, 1.2), 2)
    u, v, w, h, d = 80, 22, 5, 2, 3
    t.kutu(u, v, w, h, d, deri(DERI, 71), kenar=0.45)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "arka")            # 10x4
    for x in range(4, 6):
        for y in range(2, 4):
            t.koy(x0 + x, y0 + y, ton(PIRINC, 0.4 if y == 2 else -0.4))


def agizlar(t):
    t.kutu(40, 32, 1.5, 1, 1.5, duz(PIRINC, 0.1, 80), kenar=0.4)
    t.kutu(52, 40, 3, 2, 3, duz(PIRINC, 0.1, 81), kenar=0.4)
    x0, y0, x1, y1 = t.yuz(52, 40, 3, 2, 3, "ust")
    t.boya((x0 + 2, y0 + 2, x1 - 2, y1 - 2), ton(PIRINC, -1.4))


def fitiller(t):
    """Fitiller (düzlem, batı yüzü): örgülü ip, uca doğru kararır."""
    for (u, v, w, h, d) in ((46, 32, 0, 2.5, 1.5), (52, 46, 0, 4, 2), (104, 22, 0, 2, 1)):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "sag")
        en, boy = x1 - x0, y1 - y0
        orta = en // 2
        for y in range(boy):
            for x in range(en):
                if abs(x - orta + 0.5) > 1:
                    continue                                 # yalnız ortadaki iki sütun ip
                k = 0.3 if (x + y) % 2 else -0.3
                if y < 2:
                    k -= 1.2                                 # yanık uç
                t.koy(x0 + x, y0 + y, ton(FITIL, k))


def el_cantasi(t):
    """W'nin çanta bombası: kaba keten kese, ağzı büzgülü, ortada kızıl şerit."""
    u, v, w, h, d = 92, 36, 3, 3, 2
    t.kutu(u, v, w, h, d, kumas(CUVAL, 90), kenar=0.4)
    for ad in ("on", "sag", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        for x in range(x0, x1):
            t.koy(x, y0 + 3, ton(KIZIL, 0.1))
            t.koy(x, y0 + 4, ton(KIZIL, -0.4))
            t.koy(x, y0, ton(CUVAL, -0.9 if x % 2 else -0.3))

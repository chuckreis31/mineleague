"""Zehirli İzci minik modeli (client/model/sampiyon/ZehirliIzciModeli): 128x64 model pikseli, 2 kat çözünürlük (256x128).
Sol üst çeyrek ortak minik gövde (_minik.minik_govde + yüz), geri kalanı izcinin parçaları. Renkler skin ve portreyle
aynı aileden (araclar/skinler.py → zehirli_izci, resimler.py → zehirli_izci_portre).

Yerleşim (model pikseli; Java'daki texOffs):
    şapka kenarı 14x1.5x12 (64,0) + 12x1.5x14 (64,14) · orta 12x2x10 (0,32) + 10x2x12 (0,44) · tepe 8x1.5x6 (44,32) + 6x1.5x8 (44,40)
    tüy 0x8x2 (120,0) · tüy2 0x6x2 (124,0) · burun 4x2x1 (116,12) · kulak 3x3x1 (116,16) · göz kapakları 2.5x2.5 (72,37) (76,37)
    kemer 7x1x4 (72,32) · torba 3x2x2 (94,32) · torba mantarı 2x1x2 (104,32) + sap 1x1x1 (112,32)
    eldeki mantar 3x2x3 (116,32) + sap 1x2x1 (112,34) · pelerin 8x8x0 (80,37) · kuyruk 4x4x4 (96,37) + uç 3x3x3 (112,37)
    boru 1x1x12 (44,50) · ağızlık 2x2x1 (70,50) · uç halkası 2x2x1 (76,50) · sargı 1x1x3 (82,50) · püskül 0x3x2 (90,50)
"""
import math

from _minik import *

KURK, KURK_A = hex_("d8a868"), hex_("f2dcb4")
GOZ, IRIS, BURUN = hex_("1c130b"), hex_("6a3c1a"), hex_("4e2414")
YESIL = hex_("467a2e")
KAHVE, DERI, DERI_A = hex_("6a4a28"), hex_("5a3a20"), hex_("94643a")
CIZME = hex_("3a2814")
KIRMIZI, BENEK, BENEK_G = hex_("cc2a24"), hex_("fff6e2"), hex_("e2cfae")
PIRINC = hex_("dcb44c")
TUY_Y, TUY_S = hex_("7ed040"), hex_("e8d840")
YAPRAK = [hex_("6aa83a"), hex_("579436"), hex_("467e2c"), hex_("3a6c26")]
KAMIS = hex_("b49a4c")
PEMBE = hex_("e88a7c")


def uret():
    t = Tuval()
    minik_govde(t, ten=KURK, giysi=YESIL, bacak=KAHVE, ayak=CIZME, tohum=30)
    yuz_ciz(t)
    kafa_arka(t)
    govde_ciz(t)
    sapka(t)
    tuyler(t)
    kulak(t)
    burun(t)
    kapaklar(t)
    kemer_torba(t)
    mantarlar(t)
    pelerin(t)
    kuyruk(t)
    boru(t)
    t.kaydet("zehirli_izci")


# --- Kafa ------------------------------------------------------------------------------------------------------------

def yuz_ciz(t):
    """Ortak minik yüz (_minik.minik_yuz): sinsi ifade (iç köşede inik kapak, biri kalkık kaş), şapka gölgesi alında,
    ağız-yanak bölgesi açık kürk (burun kutusunun etrafı)."""
    minik_yuz(t, KURK, goz=GOZ, iris=IRIS, ifade="sinsi", yanak=PEMBE, agiz_cevresi=KURK_A)


def kafa_arka(t):
    """Ense ve yanlar: şapka gölgesi, ensede iki koyu çizgi (arkadan tanınsın), kafa üstü koyu (şapkanın altı)."""
    for ad in ("arka", "sag", "sol"):
        x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, ad)
        for x in range(x0, x1):
            t.golgele(x, y0 + 3, -1.1)
            t.golgele(x, y0 + 4, -0.5)
    x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, "arka")
    for x in (x0 + 6, x0 + 11):
        for y in range(y0 + 6, y0 + 12):
            t.golgele(x, y, -0.7)
    t.boya(t.yuz(0, 0, 9, 8, 8, "ust"), ton(KURK, -1.4))


def burun(t):
    u, v, w, h, d = 116, 12, 4, 2, 1
    t.kutu(u, v, w, h, d, kurk(KURK_A, 42, 0.08), kenar=0.25)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")   # 8x4

    def k(x, y, renk):
        t.koy(x0 + x, y0 + y, renk)

    for x in (2, 3, 4, 5):
        k(x, 0, BURUN)
    k(3, 1, BURUN)
    k(4, 1, ton(BURUN, -0.6))
    k(2, 0, ton(BURUN, 2.2))                     # burun parıltısı
    k(3, 2, ton(BURUN, 0.8))                     # dudak oluğu
    for x in (2, 3, 4):                          # yan gülüş: bir ucu kalkık
        k(x, 3, ton(BURUN, 0.4))
    k(5, 2, ton(BURUN, 0.4))
    k(6, 2, ton(BURUN, 0.9))
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "ust")
    t.koy(x0 + 3, y0, ton(BURUN, 0.6))
    t.koy(x0 + 4, y0, ton(BURUN, 0.6))


def kulak(t):
    u, v, w, h, d = 116, 16, 3, 3, 1
    t.kutu(u, v, w, h, d, kurk(KURK, 43), kenar=0.35)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")   # 6x6: iç kulak pembe
    for x in range(6):
        for y in range(6):
            dx, dy = (x + 0.5 - 3) / 2.0, (y + 0.5 - 3.3) / 2.1
            if dx * dx + dy * dy <= 1:
                t.koy(x0 + x, y0 + y, ton(PEMBE, -0.4 - 0.7 * (dx * dx + dy * dy) + (0.4 if y < 3 else 0)))
    for ad in ("on", "arka"):                     # yuvarlak köşeler
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        for (x, y) in ((0, 0), (1, 0), (0, 1), (5, 0), (4, 0), (5, 1), (0, 5), (5, 5)):
            t.sil(x0 + x, y0 + y)


def kapaklar(t):
    """Kırpma / uyuklama göz kapakları (Java: MinikIskelet.kapaklar(kafa, 72, 37))."""
    goz_kapagi_dokusu(t, 72, 37, KURK, GOZ)


# --- Mantar şapka ----------------------------------------------------------------------------------------------------

# Kutular (texOffs u, v, boyut) ve şapka uzayındaki köşeleri (Java'daki addBox); kat: 0 kenar, 1 orta, 2 tepe
SAPKA = [
    ((64, 0, 14, 1.5, 12), (-7, -1.5, -6), 0), ((64, 14, 12, 1.5, 14), (-6, -1.5, -7), 0),
    ((0, 32, 12, 2, 10), (-6, -3.5, -5), 1), ((0, 44, 10, 2, 12), (-5, -3.5, -6), 1),
    ((44, 32, 8, 1.5, 6), (-4, -5, -3), 2), ((44, 40, 6, 1.5, 8), (-3, -5, -4), 2),
]
# Benekler şapka uzayında (x, y, z, yarıçap; model pikseli): kubbenin yüzeyine dağınık, farklı boyda, bazıları kenardan taşar
BENEKLER = [
    (-1.4, -5, -1.0, 1.35), (2.2, -5, 1.9, 1.0), (1.8, -5, -2.6, 0.7),
    (4.6, -3.5, -2.8, 1.15), (-4.8, -3.5, 2.6, 1.2), (0.6, -3.5, 5.0, 1.0), (-2.6, -3.5, -5.2, 0.95), (5.2, -3.5, 3.6, 0.8),
    (-6, -2.6, -1.2, 1.1), (6, -2.4, 0.6, 0.95), (2.4, -2.5, -6, 1.05), (-2.4, -2.6, 6, 1.0), (-4.2, -2.4, -5.9, 0.75),
    (7, -0.8, 2.8, 0.95), (-7, -0.75, -3.4, 0.9), (-0.8, -0.8, -7, 1.0), (4.4, -0.8, -7, 0.75), (2.6, -0.8, 7, 0.9),
    (-4.6, -0.8, 7, 0.85), (6.6, -1.0, -5.6, 0.7), (-6.5, -1.4, 4.4, 0.75),
]


def sapka(t):
    def boya(x, y, z, yuz, kat):
        if yuz == "alt":
            if kat > 0:
                return ton(KIRMIZI, -1.6)
            # alt yüz: krem lameller merkezden dışa, dış kenarda kırmızı kıvrım, ortada (kafanın üstü) gölge
            r = max(abs(x) / 7, abs(z) / 7)
            if r > 0.86:
                return ton(KIRMIZI, -1.4)
            aci = (math.atan2(z, x) / (2 * math.pi) * 40) % 1
            return ton(BENEK_G, (-1.2 if aci < 0.32 else 0.0) - 1.0 * (1 - r) + (gur(int(x * 4), int(z * 4), 53) - 0.5) * 0.2)
        for (bx, by, bz, br) in BENEKLER:
            dx, dy, dz = x - bx, y - by, z - bz
            if dx * dx + dy * dy + dz * dz <= br * br:
                # alt-dış yarısı krem gölge, üst-iç köşesi parlak
                dis = (dx * bx + dz * bz) / max(0.01, math.hypot(bx, bz))
                if dy + dis * 0.6 > br * 0.45:
                    return BENEK_G
                if dy + dis * 0.6 < -br * 0.6:
                    return (255, 255, 255, 255)
                return BENEK
        k = (-0.55, 0.0, 0.35)[kat] + (gur(int(x * 2 + 40), int(z * 2 + 40), 50 + kat) - 0.5) * 0.22
        if yuz == "ust":
            k += 0.55 + 0.5 * max(0, 1 - math.hypot(x + 1.5, z + 1.5) / 6)      # sol önden ışık, tepe parlak
        else:
            alt = y - (-1.5, -3.5, -5)[kat]                                        # katın üstünden aşağı
            k += 0.25 - 0.6 * alt / (1.5, 2, 1.5)[kat]
            if kat == 0 and alt > 1.2:
                k -= 0.5                                                           # kenarın alt dudağı
        return ton(KIRMIZI, k)

    for kutu, konum, kat in SAPKA:
        t.kutu3b(*kutu, konum, lambda x, y, z, yuz, kat=kat: boya(x, y, z, yuz, kat))


def tuyler(t):
    o = t.o
    tuy_duzlemi(t, 120 * o, 2 * o, 4, 16, TUY_Y, 3)
    tuy_duzlemi(t, 124 * o, 2 * o, 4, 12, TUY_S, 2)


# --- Gövde -----------------------------------------------------------------------------------------------------------

def govde_ciz(t):
    u, v, w, h, d = 0, 16, 7, 7, 4
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")      # 14x14

    def k(x, y, renk):
        t.koy(x0 + x, y0 + y, renk)

    for ad in ("on", "sag", "sol", "arka"):           # yaka gölgesi (kafanın altı) ve yaprak kesik etek
        a = t.yuz(u, v, w, h, d, ad)
        for x in range(a[0], a[2]):
            t.golgele(x, a[1], -1.2)
            t.golgele(x, a[1] + 1, -0.6)
            if (x - a[0]) % 4 in (0, 3):
                t.golgele(x, a[3] - 1, -1.0)
            else:
                t.golgele(x, a[3] - 2, 0.5)
    # çapraz kayış: sağ omuzdan sol kalçaya (bakana göre sol üstten sağ alta), dikişli; omuzda pirinç halka
    for i in range(12):
        x, y = 1 + i, round(i * 0.8)
        if y > 9:
            break
        k(x, y, ton(DERI, 0.9))
        k(x, y + 1, ton(DERI, 1.6) if i % 2 == 0 else DERI)
        k(x, y + 2, ton(DERI, -1.0))
    k(1, 1, PIRINC)
    k(2, 1, ton(PIRINC, -0.8))
    k(1, 2, ton(PIRINC, -1.2))
    for y in (3, 6):                                   # iki tahta düğme (sol göğüs)
        k(11, y, ton(DERI_A, 0.8))
        k(12, y, DERI_A)
        k(11, y + 1, ton(DERI_A, -1.2))
        k(12, y + 1, ton(DERI_A, -1.2))
    for ad in ("sag", "sol"):                          # yanlarda dikiş
        a = t.yuz(u, v, w, h, d, ad)
        t.dikis(a[0] + 3, a[1] + 2, a[0] + 3, a[3] - 3, ton(YESIL, 1.1), 2)


def kemer_torba(t):
    u, v, w, h, d = 72, 32, 7, 1, 4
    t.kutu(u, v, w, h, d, deri(DERI, 60), kenar=0.35)
    for ad in ("on", "sag", "sol", "arka"):
        a = t.yuz(u, v, w, h, d, ad)
        t.dikis(a[0], a[1], a[2] - 1, a[1], ton(DERI, 1.3), 3)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")      # 14x2: ortada pirinç toka
    for x in range(5, 9):
        for y in range(2):
            ic = x in (6, 7)
            t.koy(x0 + x, y0 + y, ton(DERI, -1.6) if ic and y == 1 else ton(PIRINC, 0.6 if y == 0 else -0.5))
    # torba: açık deri, üstte kapak (sivri dil), pirinç düğme
    u, v, w, h, d = 94, 32, 3, 2, 2
    t.kutu(u, v, w, h, d, deri(DERI_A, 61), kenar=0.45)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")      # 6x4
    for x in range(6):
        t.koy(x0 + x, y0, ton(DERI_A, -1.0))
        if 1 <= x <= 4:
            t.koy(x0 + x, y0 + 1, ton(DERI_A, -1.0))
    t.koy(x0 + 2, y0 + 2, ton(DERI_A, -1.4))
    t.koy(x0 + 3, y0 + 2, ton(DERI_A, -1.4))
    t.koy(x0 + 2, y0 + 1, PIRINC)
    t.koy(x0 + 3, y0 + 1, ton(PIRINC, -0.6))
    t.dikis(x0, y1 - 1, x1 - 1, y1 - 1, ton(DERI_A, 1.2), 2)


def mantarlar(t):
    for (sap, kep) in (((112, 32, 1, 1, 1), (104, 32, 2, 1, 2)), ((112, 34, 1, 2, 1), (116, 32, 3, 2, 3))):
        t.kutu(*sap, duz(BENEK_G, 0.08, 70), kenar=0.3)
        t.kutu(*kep, lambda x, y, en, boy, yuz: (KIRMIZI, (gur(x, y, 71) - 0.5) * 0.25), kenar=0.4)
        x0, y0, x1, y1 = t.yuz(*kep, "ust")
        n = x1 - x0
        t.daire(x0 + n * 0.38, y0 + n * 0.4, max(0.9, n * 0.2), BENEK)
        if n >= 6:
            t.daire(x0 + n * 0.75, y0 + n * 0.72, 0.9, BENEK)
        for ad in ("on", "sol"):
            a = t.yuz(*kep, ad)
            if a[2] - a[0] >= 4:
                t.daire(a[0] + (a[2] - a[0]) * 0.5, a[1] + 1, 0.9, BENEK)


def pelerin(t):
    """Yaprak pelerin (güney yüzü 16x16 doku pikseli): üst üste binen yaprak pulları, ortada damar, alt kenar yaprak uçlu."""
    x0, y0, x1, y1 = t.yuz(80, 37, 8, 8, 0, "arka")
    en, boy = x1 - x0, y1 - y0
    for y in range(boy):
        sira = y // 5
        kay = 2 if sira % 2 else 0
        for x in range(en):
            xx = (x + kay) % 5
            yy = y % 5
            if y >= boy - 3 and abs(xx - 2) > (boy - 1 - y) * 0.8 + 0.5:
                continue                                   # alt kenar: yaprak uçları arası saydam
            yaprak = (x + kay) // 5 + sira * 7
            renk = YAPRAK[int(gur(yaprak, sira, 80) * 4) % 4]
            k = 0.35 - 0.35 * yy                          # pulun üstü açık, altı bir sonrakinin gölgesinde
            if xx == 2 and yy < 4:
                k -= 0.9                                   # damar
            if xx in (0, 4):
                k -= 0.55
            t.koy(x0 + x, y0 + y, ton(renk, k + (gur(x, y, 81) - 0.5) * 0.2))
    for x in range(x0, x1):                                # omuz dikişi
        t.golgele(x, y0, -1.0)
    t.dikis(x0, y0 + 1, x1 - 1, y0 + 1, ton(YAPRAK[0], 1.4), 2)


def kuyruk(t):
    """Kabarık kuyruk (kök 3, orta 4, uç 3 piksel): kök koyu kürk, orta kürk, uç krem; tutamlar uzunlamasına (z boyunca)."""
    def parca(renk, tohum, temel, z_isik):
        def f(x, y, z, yuz):
            r, k = kurk(renk, tohum, 0.3)(int(x * 2 + 9), int(z * 1.5 + abs(y) * 2 + 9), 8, 8, yuz)
            return ton(r, k + temel + z_isik * z + {"ust": 0.4, "alt": -0.9}.get(yuz, 0))
        return f

    t.kutu3b(0, 58, 3, 3, 3, (-1.5, -1.5, 0), parca(KURK, 89, -1.3, 0.15))
    t.kutu3b(96, 37, 4, 4, 4, (-2, -2, 0), parca(KURK, 90, -0.8, 0.12))
    # uç: kökü kürk rengi, ucu krem (z boyunca açılır)
    def uc(x, y, z, yuz):
        r, k = kurk(karistir(KURK, KURK_A, min(1, z / 2.4)), 91, 0.25)(int(x * 2 + 9), int(z * 1.5 + abs(y) * 2 + 9), 8, 8, yuz)
        return ton(r, k - 0.3 + {"ust": 0.4, "alt": -0.9}.get(yuz, 0))
    t.kutu3b(112, 37, 3, 3, 3, (-1.5, -1.5, 0), uc)
    a = t.yuz(112, 37, 3, 3, 3, "arka")                      # en uç: açık krem
    t.boya(a, ton(KURK_A, 0.3), 0.7)


# --- Üfleme borusu ---------------------------------------------------------------------------------------------------

def boru(t):
    u, v, w, h, d = 44, 50, 1, 1, 12
    # kamış: boyunca boğumlar (12 piksel = 24 doku pikseli), bir yanda parlak çizgi, uçlar koyu
    for ad in ("ust", "alt", "sag", "sol", "on", "arka"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        en, boy = x1 - x0, y1 - y0
        boyuna = en > boy
        for x in range(en):
            for y in range(boy):
                L, C = (x, y) if boyuna else (y, x)
                k = {"ust": 0.5, "alt": -1.0}.get(ad, 0.0)
                if L in (3, 4, 11, 12, 19, 20):
                    k -= 1.1 if L % 2 else 0.7
                elif L in (5, 13, 21):
                    k += 0.6
                if C == 0:
                    k += 0.45
                if ad in ("on", "arka"):
                    k = -1.4 if (x, y) == (0, 0) else -0.4
                t.koy(x0 + x, y0 + y, ton(KAMIS, k + (gur(x, y, 100 + len(ad)) - 0.5) * 0.18))
    # ağızlık (koyu tahta, arkada üfleme deliği) ve uç halkası (kemik, önde delik)
    t.kutu(70, 50, 2, 2, 1, duz(hex_("5e3c22"), 0.1, 101), kenar=0.4)
    x0, y0, x1, y1 = t.yuz(70, 50, 2, 2, 1, "arka")
    t.boya((x0 + 1, y0 + 1, x1 - 1, y1 - 1), hex_("1a0e08"))
    t.kutu(76, 50, 2, 2, 1, duz(hex_("e6dcc2"), 0.1, 102), kenar=0.5)
    x0, y0, x1, y1 = t.yuz(76, 50, 2, 2, 1, "on")
    t.boya((x0 + 1, y0 + 1, x1 - 1, y1 - 1), hex_("2a1a10"))
    # deri sargı: çapraz şeritler
    t.kutu(82, 50, 1, 1, 3, deri(DERI_A, 103), kenar=0.2)
    for ad in ("ust", "alt", "sag", "sol"):
        x0, y0, x1, y1 = t.yuz(82, 50, 1, 1, 3, ad)
        for x in range(x0, x1):
            for y in range(y0, y1):
                if (x + y) % 3 == 0:
                    t.golgele(x, y, -1.1)
    # püskül: kırmızı-yeşil iplikler, üstte düğüm
    x0, y0, x1, y1 = t.yuz(90, 50, 0, 3, 2, "sag")      # 4x6
    for x in range(x1 - x0):
        for y in range(y1 - y0):
            if y == 0:
                t.koy(x0 + x, y0 + y, ton(DERI, 0.4 if x % 2 else -0.4))
            elif y == y1 - y0 - 1 and x % 2:
                continue
            else:
                renk = KIRMIZI if x % 2 == 0 else TUY_Y
                t.koy(x0 + x, y0 + y, ton(renk, 0.4 - 0.25 * y))

"""Lanetli Mumya minik modeli (client/model/sampiyon/LanetliMumyaModeli): 128x64 model pikseli, 2 kat çözünürlük (256x128).
Sol üst çeyrek ortak minik gövde (baştan ayağa sargı), geri kalanı sargı katları ve uçları. Renkler skin ve portreyle aynı
aileden (araclar/skinler.py → lanetli_mumya, resimler.py → lanetli_mumya_portre): krem sargı, koyu göz bandı, parlak yeşil
gözler, mavi gözyaşı.

Yerleşim (model pikseli; Java'daki texOffs):
    göz kapakları 2.5x2.5 (64,0) (68,0) · sargı ucu 1.5x3x0.5 (72,0) (bütün sarkan uçlar)
    alın sargısı 9x1.5x8 (64,4) · çene sargısı 9x1x8 (64,14) · göğüs sargısı 8x1.2x5 (64,24)
    kuşak 7x1.5x4 (98,0) · göbek 6x4x1 (98,6) · bilek 2x1x2 (114,6) · diz 3x1x3 (98,12)
    Q yumağı (NesneParcalari.kure 3/2): 3x2x2 (0,32) + 2x3x2 (10,32) + 2x2x3 (18,32)
"""
import math

from _minik import *

SARGI, SARGI_K = hex_("e0d4b4"), hex_("a8987a")
KOYU = hex_("1a1a12")
YESIL, YESIL_A = hex_("8aff5a"), hex_("e0ffc8")
YAS = hex_("6ac8ff")
TOZ = hex_("9a8a62")


def sargi(tohum=0, egim=1, aralik=4):
    """Sargı: eğik bantlar; her bandın üst kenarı açık, alt kenarı koyu gölge (bir öncekinin üstüne biner), birkaç pikselde
    bir bant ucu bir satır kayar (sarım başı); bant içinde ince lif, çok seyrek soluk toz lekesi."""
    def f(x, y, en, boy, yuz):
        kay = 1 if gur(x // 5, (y + x * egim // 3) // aralik, tohum) > 0.62 else 0
        faz = (y + x * egim // 3 + kay) % aralik
        k = 0.45 if faz == 0 else (-0.85 if faz == aralik - 1 else 0.08)
        k += (gur(x, y, tohum + 1) - 0.5) * 0.08
        if faz in (1, 2) and (x + y * 3) % 7 == 0:
            k -= 0.12                                    # lif
        renk = SARGI
        if gur(x // 3, y // 3, tohum + 2) < 0.04:
            renk = karistir(SARGI, TOZ, 0.45)
        return renk, k
    return f


def uret():
    t = Tuval()
    minik_govde(t, ten=SARGI, giysi=SARGI, bacak=SARGI, ayak=SARGI_K, kafa=sargi(1, 1), govde=sargi(2, -1), kol=sargi(3, 1),
                pence=sargi(4, 2, 3), tohum=15)
    sargi_bacak(t)
    eller(t)
    yuz_ciz(t)
    goz_kapagi_dokusu(t, 64, 0, KOYU, hex_("3a3a28"))
    seritler(t)
    halkalar(t)
    yumak(t)
    t.kaydet("lanetli_mumya")


def sargi_bacak(t):
    """Bacak: ortak gövdenin paça / ayakkabı bölmesini ez, baştan aşağı sargı; ayak tabanı koyu, parmak ucu kirli."""
    u, v, w, h, d = 36, 16, 3, 4, 3
    t.kutu(u, v, w, h, d, sargi(6, -1), kenar=0.3)
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "alt")
    t.boya((x0, y0, x1, y1), ton(SARGI_K, -0.8))
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "on")
    for x in range(x0, x1):
        t.golgele(x, y1 - 1, -0.6)


def eller(t):
    """Kolun pati bölmesi: sargının ucu, parmak araları koyu (kol ve birinci şahıs kolu)."""
    for (u, v, w, h, d) in ((24, 16, 2, 6, 2), (48, 16, 3, 9, 3)):
        t.kutu(u, v, w, h, d, sargi(7 + u, 1), kenar=0.3)
        for ad in ("on", "sag", "sol", "arka"):
            x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
            for x in range(x0, x1):
                t.golgele(x, y1 - 1, -0.7)
                if (x - x0) % 2 == 1 and ad == "on":
                    t.golgele(x, y1 - 2, -0.6)


def yuz_ciz(t):
    """Yüz: sargının üstünde gözlerin hizasında koyu bant (kenarları yıpranık), içinde iri parlak yeşil gözler (koyu göz
    bebeği, açık parıltı), bakana göre soldaki gözün altından inen mavi gözyaşı; alt yarıda çapraz sargı."""
    x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, "on")   # 18x16
    for x in range(18):
        for y in range(4, 11):
            ust = 4 + (1 if (x * 7) % 5 == 0 else 0)
            alt = 10 - (1 if (x * 3) % 4 == 0 else 0)
            if ust <= y <= alt:
                t.koy(x0 + x, y0 + y, ton(KOYU, 0.15 * (y == ust) + (gur(x, y, 3) - 0.5) * 0.3))
    for gx, _ in GOZLER:
        for j, satir in enumerate(GOZ_MASKE):
            for i, c in enumerate(satir):
                if c != "#":
                    continue
                d = math.hypot(i - 2, j - 2)
                renk = ton(YESIL, 0.3 - 0.3 * d)
                if d < 0.9:
                    renk = ton(KOYU, 0.2)                    # göz bebeği
                t.koy(x0 + gx + i, y0 + 5 + j, renk)
        t.koy(x0 + gx + 1, y0 + 6, YESIL_A)
    # gözyaşı: soldaki gözün altından aşağı, damla ucu
    for y in range(10, 15):
        t.koy(x0 + 4, y0 + y, ton(YAS, 0.3 - 0.15 * (y - 10)))
        if y >= 12:
            t.koy(x0 + 5, y0 + y, ton(YAS, -0.3))
    t.koy(x0 + 4, y0 + 15, ton(YAS, 0.6))


def seritler(t):
    """Sarkan sargı ucu: kenarları koyu, ortada lif, alt ucu yırtık (çatal)."""
    u, v, w, h, d = 72, 0, 1.5, 3, 0.5
    t.kutu(u, v, w, h, d, sargi(30, 0, 3), kenar=0.35)
    for ad in ("on", "arka"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        t.sil(x0 + 1, y1 - 1)
    # halkalar: üstü / altı açık
    for (u, v, w, h, d, egim, tohum) in ((64, 4, 9, 1.5, 8, 1, 31), (64, 14, 9, 1, 8, -1, 32), (64, 24, 8, 1.2, 5, 1, 33)):
        t.kutu(u, v, w, h, d, sargi(tohum, egim, 3), isik=False, yuzler=("on", "sag", "sol", "arka"), kenar=0.3)
        for ad in ("ust", "alt"):
            t.cerceve(t.yuz(u, v, w, h, d, ad), ton(SARGI_K, -0.3 if ad == "alt" else 0.2))


def halkalar(t):
    """Kuşak (kalın, kat kat), göbek (öne çıkık, yuvarlak gölgeli), bilek ve diz halkaları."""
    t.kutu(98, 0, 7, 1.5, 4, sargi(40, 2, 3), kenar=0.35)
    def gobek(x, y, en, boy, yuz):
        renk, k = sargi(41, -1)(x, y, en, boy, yuz)
        if yuz == "on":
            r = math.hypot((x + 0.5) / en - 0.5, (y + 0.5) / boy - 0.45)
            k += 0.35 - 1.2 * r
        return renk, k
    t.kutu(98, 6, 6, 4, 1, gobek, kenar=0.35)
    t.kutu(114, 6, 2, 1, 2, sargi(42, 1, 3), kenar=0.4)
    t.kutu(98, 12, 3, 1, 3, sargi(43, -1, 3), kenar=0.4)


def yumak(t):
    """Q'daki sargı yumağı: kure_boya ile ışık, kuşak yerine sarım çizgileri (sargı renginde)."""
    kure_boya(t, ((0, 32, 3, 2, 2), (-1.5, -1, -1)), ((10, 32, 2, 3, 2), (-1, -1.5, -1)), ((18, 32, 2, 2, 3), (-1, -1, -1.5)),
              yaricap=1.6, tohum=50, renk=SARGI, kusak=SARGI_K)

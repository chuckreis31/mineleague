"""Kurmalı Bebek minik modeli (client/model/sampiyon/KurmaliBebekModeli): 128x64 model pikseli, 2 kat çözünürlük (256x128).
Sol üst çeyrek ortak minik gövde (_minik.minik_govde + yüz), geri kalanı bebeğin parçaları.

Tasarım (özgün): porselen yüz (soğuk beyaz, yanak pembesi), iri parlak mavi gözler (koyu lacivert halka, açık mavi iç, beyaz
parıltı, kirpik), küçük pembe ağız; küt sarı saç (kakül, düz kesim yanlar ve ense), saçta pirinç dişli toka; pirinç dişli
gövde (perçinli plakalar, ince dişli izi), göğüste dişli halka içinde mavi çekirdek; porselen kollar ve bacaklar, omuzda
pirinç bilye, dirsek / dizde koyu eklem şeridi; iki katlı pirinç plaka etek (dikey plaka çizgileri, alt kenar koyu);
sırtta pirinç kurma anahtarı; pirinç pabuç.

Yerleşim (model pikseli; Java'daki texOffs):
    saç kabuğu 9x5x8 (64,0) · yan saç 1x4x7 (98,0) · ense saçı 9x4x1 (64,13) · toka 3x3x1 (114,0) · göz kapakları (84,13)
    dişli halka 5x5x1 (64,18) · çekirdek 3x3x1 (76,18) · anahtar sapı 1x1x3 (84,18) · anahtar kanadı 3x3x1 (92,18)
    anahtar göbeği 1x1x1 (120,18) · omuz bilyesi 3x3x3 (100,18) · dirsek 2x1x2 (112,18) · diz 3x1x3 (64,24)
    etek: 9x2x6 (0,32) + 7x2x8 (30,32) · 11x2x8 (0,42) + 9x2x10 (38,42)
"""
import math

from _minik import *

PORSELEN = hex_("f2eee8")
YANAK = hex_("f0a8b0")
SAC, SAC_K = hex_("fae49a"), hex_("c8a050")
PIRINC, PIRINC_K, PIRINC_A = hex_("b88434"), hex_("5e3a16"), hex_("e8c070")
BRONZ = hex_("8a5a2a")
LACIVERT, MAVI, MAVI_A = hex_("1c2c6a"), hex_("58b4ff"), hex_("c8ecff")
EKLEM = hex_("5a4a40")


def pirinc(tohum=0):
    """Pirinç plaka: hafif fırçalı (yatay ince çizgi), seyrek perçin parıltısı."""
    def f(x, y, en, boy, yuz):
        k = (gur(x // 3, y, tohum) - 0.5) * 0.3
        if y % 4 == 3:
            k -= 0.35
        if gur(x, y, tohum + 5) < 0.03:
            k += 0.8
        return PIRINC, k
    return f


def disli_govde(tohum=0):
    """Gövde: pirinç plakalar, ortada dikey ek yeri, yanlarda yarım dişli izleri."""
    def f(x, y, en, boy, yuz):
        renk, k = pirinc(tohum)(x, y, en, boy, yuz)
        if yuz in ("on", "arka") and x in (en // 2 - 1, en // 2):
            k -= 0.6
        if yuz in ("sag", "sol"):
            cx, cy = en / 2, boy * 0.55
            r = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if abs(r - en * 0.32) < 0.8 and int(math.degrees(math.atan2(y - cy, x - cx)) // 30) % 2 == 0:
                k -= 0.9
        return renk, k
    return f


def yuz_ciz(t):
    """Porselen yüz: iri parlak mavi gözler (5x5; minik_yuz'un göz yeri, göz kapakları aynı yere oturur), kirpik, yanak,
    küçük ağız; alında saç gölgesi."""
    minik_yuz(t, PORSELEN, goz=LACIVERT, iris=MAVI, ifade=((), (), None), yanak=YANAK, agiz=None)   # kaşsız: kirpik yeter
    x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, "on")
    for gx in (2, 11):
        for j, satir in enumerate((".###.", "#####", "#####", "#####", ".###.")):
            for i, c in enumerate(satir):
                if c != "#":
                    continue
                kenar = j in (0, 4) or i in (0, 4)
                renk = LACIVERT if kenar else (MAVI_A if (i, j) == (2, 2) else MAVI)
                t.koy(x0 + gx + i, y0 + 5 + j, renk)
        t.koy(x0 + gx + 1, y0 + 6, (255, 255, 255))          # parıltı
        t.koy(x0 + gx + 3, y0 + 8, ton(MAVI_A, 0.5))
        for i in range(-1, 6):                                # kirpik (gözün üstü)
            if 0 <= gx + i < 18:
                t.koy(x0 + gx + i, y0 + 4, ton(LACIVERT, -0.5))
    for x in (8, 9):                                          # küçük pembe ağız
        t.koy(x0 + x, y0 + 13, ton(YANAK, -1.2))
    t.koy(x0 + 8, y0 + 12, ton(YANAK, -0.4))


def sac(t):
    sac_kabugu(t, 64, 0, SAC, SAC_K)
    # Yan saçlar ve ense: düz kesim, alt kenar düz (küt), boyuna tutam çizgisi
    for (u, v, w, h, d) in ((98, 0, 1, 4, 7), (64, 13, 9, 4, 1)):
        for ad in ("ust", "alt", "sag", "on", "sol", "arka"):
            x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
            for x in range(x0, x1):
                for y in range(y0, y1):
                    k = 0.3 - 0.7 * (y - y0) / max(1, y1 - y0 - 1) if ad not in ("ust", "alt") else (0.2 if ad == "ust" else -1.2)
                    t.koy(x, y, sac_rengi(SAC, x, y, 12, k))
            if ad not in ("ust", "alt"):
                for x in range(x0, x1):
                    t.koy(x, y1 - 1, ton(SAC_K, -0.2))
    # Toka: pirinç dişli (ön yüzde dişli + göbek)
    t.kutu(114, 0, 3, 3, 1, pirinc(3), kenar=0.3)
    x0, y0, x1, y1 = t.yuz(114, 0, 3, 3, 1, "on")
    for x in range(x0, x1):
        for y in range(y0, y1):
            dx, dy = x + 0.5 - (x0 + x1) / 2, y + 0.5 - (y0 + y1) / 2
            r = math.hypot(dx, dy)
            if r > 2.6 and (x + y) % 2 == 0:
                t.sil(x, y)                                   # dişler
            elif r < 1.1:
                t.koy(x, y, ton(PIRINC_K, 0.2))
    goz_kapagi_dokusu(t, 84, 13, PORSELEN, LACIVERT)


def govde_parcalari(t):
    # Dişli halka (pirinç, dişli kenar) ve mavi çekirdek (ortası beyaza yakın)
    t.kutu(64, 18, 5, 5, 1, pirinc(7), kenar=0.35)
    x0, y0, x1, y1 = t.yuz(64, 18, 5, 5, 1, "on")
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    for x in range(x0, x1):
        for y in range(y0, y1):
            r = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            a = math.degrees(math.atan2(y + 0.5 - cy, x + 0.5 - cx))
            if r > 4.4 and int((a + 180) // 30) % 2 == 0:
                t.koy(x, y, ton(PIRINC_K, -0.3))              # diş araları
            elif r < 3.4:
                t.koy(x, y, ton(PIRINC_K, 0.4))
    t.kutu(76, 18, 3, 3, 1, lambda x, y, en, boy, yuz: (MAVI, 0.0), isik=False, kenar=0.0)
    x0, y0, x1, y1 = t.yuz(76, 18, 3, 3, 1, "on")
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    for x in range(x0, x1):
        for y in range(y0, y1):
            r = math.hypot(x + 0.5 - cx, y + 0.5 - cy) / 3
            t.koy(x, y, karistir(MAVI_A, MAVI, min(1, r * 1.3)) if r < 0.95 else ton(MAVI, -1.2))
    # Etek: pirinç plakalar (dikey plaka çizgisi, alt kenar koyu, üst kenar parlak)
    for (u, v, w, h, d), tohum in (((0, 32, 9, 2, 6), 11), ((30, 32, 7, 2, 8), 12), ((0, 42, 11, 2, 8), 13), ((38, 42, 9, 2, 10), 14)):
        def f(x, y, en, boy, yuz, tohum=tohum):
            renk, k = (BRONZ if tohum in (11, 12) else PIRINC), (gur(x, y, tohum) - 0.5) * 0.25
            if yuz not in ("ust", "alt"):
                if x % 5 == 4:
                    k -= 0.7
                if y == 0:
                    k += 0.6
                if y == boy - 1:
                    k -= 0.9
            return renk, k
        t.kutu(u, v, w, h, d, f, kenar=0.25)
    # Kurma anahtarı: pirinç sap, kanatlar (ortası oyuk görünüşlü koyu)
    t.kutu(84, 18, 1, 1, 3, pirinc(15), kenar=0.3)
    t.kutu(120, 18, 1, 1, 1, pirinc(15), kenar=0.3)            # anahtar göbeği
    t.kutu(92, 18, 3, 3, 1, pirinc(16), kenar=0.4)
    for ad in ("on", "arka"):
        x0, y0, x1, y1 = t.yuz(92, 18, 3, 3, 1, ad)
        for x in range(x0 + 2, x1 - 2):
            for y in range(y0 + 2, y1 - 2):
                t.koy(x, y, ton(PIRINC_K, -0.4))
    # Eklemler: omuzda pirinç bilye (parlak üst), dirsek / diz koyu şerit
    t.kutu(100, 18, 3, 3, 3, pirinc(17), kenar=0.5)
    x0, y0, x1, y1 = t.yuz(100, 18, 3, 3, 3, "ust")
    t.daire((x0 + x1) / 2 - 0.5, (y0 + y1) / 2 - 0.5, 1.2, PIRINC_A)
    t.kutu(112, 18, 2, 1, 2, duz(EKLEM, 0.15, 18), kenar=0.2)
    t.kutu(64, 24, 3, 1, 3, duz(EKLEM, 0.15, 19), kenar=0.2)


def uret():
    t = Tuval()
    minik_govde(t, ten=PORSELEN, giysi=PIRINC, bacak=PORSELEN, ayak=PIRINC_K, kafa=duz(PORSELEN, 0.05, 1),
                govde=disli_govde(2), kol=duz(PORSELEN, 0.06, 3), pence=duz(PORSELEN, 0.06, 4), tohum=50)
    yuz_ciz(t)
    sac(t)
    govde_parcalari(t)
    t.kaydet("kurmali_bebek")

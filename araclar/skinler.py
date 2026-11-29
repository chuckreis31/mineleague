"""
Şampiyon skinleri (Minecraft 64x64 "geniş/klasik" skin düzeni). Portrelerle aynı karakterler, özgün çizim.

Çalıştırma (proje kökünden): python araclar/skinler.py
Çıktı: src/main/resources/assets/sampiyonlar/textures/skin/<şampiyon>.png  (+ araclar/skin_onizleme.png)
"""
import os
import random
from PIL import Image

import sys as _sys, os as _os
_sys.path.insert(0, _os.path.dirname(_os.path.abspath(__file__)))
import parcalar  # noqa: E402  (içerik seti: icerik/lol)
KLASOR = str(parcalar.VARLIK / "textures" / "skin")

# Skin düzeni: her parçanın yüzleri (x, y, genişlik, yükseklik). "dis" = dış katman (şapka/ceket/kol/pantolon kılıfı).
PARCALAR = {
    "kafa": {"ust": (8, 0, 8, 8), "alt": (16, 0, 8, 8), "sag": (0, 8, 8, 8), "on": (8, 8, 8, 8), "sol": (16, 8, 8, 8), "arka": (24, 8, 8, 8)},
    "sapka": {"ust": (40, 0, 8, 8), "alt": (48, 0, 8, 8), "sag": (32, 8, 8, 8), "on": (40, 8, 8, 8), "sol": (48, 8, 8, 8), "arka": (56, 8, 8, 8)},
    "govde": {"ust": (20, 16, 8, 4), "alt": (28, 16, 8, 4), "sag": (16, 20, 4, 12), "on": (20, 20, 8, 12), "sol": (28, 20, 4, 12), "arka": (32, 20, 8, 12)},
    "ceket": {"ust": (20, 32, 8, 4), "alt": (28, 32, 8, 4), "sag": (16, 36, 4, 12), "on": (20, 36, 8, 12), "sol": (28, 36, 4, 12), "arka": (32, 36, 8, 12)},
    "sag_kol": {"ust": (44, 16, 4, 4), "alt": (48, 16, 4, 4), "sag": (40, 20, 4, 12), "on": (44, 20, 4, 12), "sol": (48, 20, 4, 12), "arka": (52, 20, 4, 12)},
    "sag_kol_dis": {"ust": (44, 32, 4, 4), "alt": (48, 32, 4, 4), "sag": (40, 36, 4, 12), "on": (44, 36, 4, 12), "sol": (48, 36, 4, 12), "arka": (52, 36, 4, 12)},
    "sol_kol": {"ust": (36, 48, 4, 4), "alt": (40, 48, 4, 4), "sag": (32, 52, 4, 12), "on": (36, 52, 4, 12), "sol": (40, 52, 4, 12), "arka": (44, 52, 4, 12)},
    "sol_kol_dis": {"ust": (52, 48, 4, 4), "alt": (56, 48, 4, 4), "sag": (48, 52, 4, 12), "on": (52, 52, 4, 12), "sol": (56, 52, 4, 12), "arka": (60, 52, 4, 12)},
    "sag_bacak": {"ust": (4, 16, 4, 4), "alt": (8, 16, 4, 4), "sag": (0, 20, 4, 12), "on": (4, 20, 4, 12), "sol": (8, 20, 4, 12), "arka": (12, 20, 4, 12)},
    "sag_bacak_dis": {"ust": (4, 32, 4, 4), "alt": (8, 32, 4, 4), "sag": (0, 36, 4, 12), "on": (4, 36, 4, 12), "sol": (8, 36, 4, 12), "arka": (12, 36, 4, 12)},
    "sol_bacak": {"ust": (20, 48, 4, 4), "alt": (24, 48, 4, 4), "sag": (16, 52, 4, 12), "on": (20, 52, 4, 12), "sol": (24, 52, 4, 12), "arka": (28, 52, 4, 12)},
    "sol_bacak_dis": {"ust": (4, 48, 4, 4), "alt": (8, 48, 4, 4), "sag": (0, 52, 4, 12), "on": (4, 52, 4, 12), "sol": (8, 52, 4, 12), "arka": (12, 52, 4, 12)},
}


def hex_(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


class Skin:
    def __init__(self, tohum):
        self.im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        self.px = self.im.load()
        self.r = random.Random(tohum)

    def nokta(self, x, y, renk, doku=6):
        """Minecraft tarzı hafif renk dokusu ile piksel."""
        if renk is None:
            self.px[x, y] = (0, 0, 0, 0)
            return
        d = self.r.randint(-doku, doku)
        r, g, b = (max(0, min(255, c + d)) for c in renk[:3])
        self.px[x, y] = (r, g, b, renk[3] if len(renk) > 3 else 255)

    def yuz(self, parca, yuz, renk, doku=6):
        x, y, w, h = PARCALAR[parca][yuz]
        for j in range(h):
            for i in range(w):
                self.nokta(x + i, y + j, renk, doku)

    def parca(self, parca, renk, doku=6, yuzler=None):
        for yz in (yuzler or PARCALAR[parca].keys()):
            self.yuz(parca, yz, renk, doku)

    def satir(self, parca, yuz, j, renk, i0=0, i1=None, doku=4):
        """Bir yüzün j. satırını (0 = üst) boya."""
        x, y, w, h = PARCALAR[parca][yuz]
        for i in range(i0, w if i1 is None else i1):
            self.nokta(x + i, y + j, renk, doku)

    def sutun(self, parca, yuz, i, renk, j0=0, j1=None, doku=4):
        x, y, w, h = PARCALAR[parca][yuz]
        for j in range(j0, h if j1 is None else j1):
            self.nokta(x + i, y + j, renk, doku)

    def p(self, parca, yuz, i, j, renk, doku=3):
        x, y, w, h = PARCALAR[parca][yuz]
        self.nokta(x + i, y + j, renk, doku)

    def yan_yuzler(self, parca, renk, doku=6):
        for yz in ("sag", "sol", "arka", "ust"):
            self.yuz(parca, yz, renk, doku)


def temel(s, ten, sac, goz, iris, govde, kol, el, bacak, ayak):
    """Ortak iskelet: ten kafa, saç üst/arka, gözler, gövde, kollar (eller altta ten), bacaklar, ayakkabı."""
    s.parca("kafa", ten)
    s.yuz("kafa", "ust", sac)
    s.yuz("kafa", "arka", sac)
    for yz in ("sag", "sol"):
        for j in range(3):
            s.satir("kafa", yz, j, sac)
        s.sutun("kafa", yz, 0 if yz == "sag" else 7, sac, 0, 6)
        s.sutun("kafa", yz, 7 if yz == "sag" else 0, sac, 0, 6)
    for j in range(2):
        s.satir("kafa", "on", j, sac)
    s.p("kafa", "on", 0, 2, sac)
    s.p("kafa", "on", 7, 2, sac)
    # gözler (satır 4): beyaz + iris
    for i, c in ((1, goz), (2, iris), (5, iris), (6, goz)):
        s.p("kafa", "on", i, 4, c, 1)
    # kaş (satır 3) ve ağız (satır 6)
    koyu = tuple(max(0, c - 70) for c in sac[:3]) + (255,)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 3, koyu, 2)
    for i in (3, 4):
        s.p("kafa", "on", i, 6, tuple(max(0, c - 55) for c in ten[:3]) + (255,), 2)
    s.parca("govde", govde)
    for k in ("sag_kol", "sol_kol"):
        s.parca(k, kol)
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(9, 12):
                s.satir(k, yz, j, el)
        s.yuz(k, "alt", el)
    for k in ("sag_bacak", "sol_bacak"):
        s.parca(k, bacak)
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(9, 12):
                s.satir(k, yz, j, ayak)
        s.yuz(k, "alt", ayak)


TEN = hex_("e0ac86")
BEYAZ = hex_("f4f4f4")


def gece_avcisi():
    s = Skin(1)
    MOR, MOR_K, MOR_A = hex_("3b2a6a"), hex_("2a1c50"), hex_("6b4fb0")
    temel(s, TEN, hex_("1b1236"), BEYAZ, hex_("5a1030"), MOR, MOR, hex_("2a2030"), hex_("1a1820"), hex_("5a1020"))
    # kızıl vizör (göz bandı)
    for i in range(8):
        s.p("kafa", "on", i, 4, hex_("8a1838"), 2)
        s.p("kafa", "on", i, 3, hex_("5a1030"), 2)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, hex_("ff6a9a"), 1)
    # kapüşon (dış katman): üst, yanlar, arka; önde sadece çerçeve
    s.parca("sapka", MOR_K, yuzler=("ust", "sag", "sol", "arka"))
    s.satir("sapka", "on", 0, MOR_K)
    s.sutun("sapka", "on", 0, MOR_K, 0, 8)
    s.sutun("sapka", "on", 7, MOR_K, 0, 8)
    s.satir("sapka", "on", 0, MOR_A, 1, 7)
    # gümüş yaka ve üçgen
    for i in range(8):
        s.p("govde", "on", i, 0, hex_("c9cfdb"), 3)
    for j in range(1, 5):
        for i in range(j, 8 - j):
            s.p("govde", "on", i, j, hex_("c9cfdb"), 3)
    s.sutun("govde", "on", 3, hex_("8f9bb0"), 1, 5)
    # kemer
    s.satir("govde", "on", 8, hex_("2a1810"))
    s.p("govde", "on", 3, 8, hex_("c0c8d8"), 2)
    s.p("govde", "on", 4, 8, hex_("c0c8d8"), 2)
    # pelerin (ceket katmanı arkada)
    s.yuz("ceket", "arka", MOR_K)
    s.satir("ceket", "arka", 0, MOR_A)
    # gümüş kol koruyucular
    for k in ("sag_kol", "sol_kol"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 7, hex_("c9cfdb"))
            s.satir(k, yz, 8, hex_("8f9bb0"))
    return s.im


# ===========================================================================
# Parti 10: Zehirli İzci, Buz Trolü (main() bunları PARTI10_SKINLER ile ekler; Ölmez Savaşçı araclar/skin/ altında)
# ===========================================================================
def zehirli_izci():
    s = Skin(30)
    KURK, KURK_A, YESIL, YESIL_K, KAHVE = hex_("d8a868"), hex_("f0d8b0"), hex_("3a6a28"), hex_("1e3a14"), hex_("6a4a28")
    KIRMIZI, BENEK = hex_("c82222"), hex_("fff4e0")
    temel(s, KURK, KURK, hex_("1a1208"), hex_("1a1208"), YESIL, YESIL, KURK, KAHVE, hex_("3a2a10"))
    # açık kürk ağız çevresi, iri koyu gözler, burun
    for i in range(2, 6):
        s.p("kafa", "on", i, 6, KURK_A, 2)
        s.p("kafa", "on", i, 7, KURK_A, 2)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, hex_("1a1208"), 1)
        s.p("kafa", "on", i, 5, hex_("1a1208"), 1)
    s.p("kafa", "on", 1, 4, hex_("ffffff"), 0)
    s.p("kafa", "on", 5, 4, hex_("ffffff"), 0)
    s.p("kafa", "on", 3, 6, hex_("5a2a1a"), 1)
    s.p("kafa", "on", 4, 6, hex_("5a2a1a"), 1)
    # kırmızı benekli mantar şapka (şapka katmanı: üst + kenarlar)
    s.yuz("sapka", "ust", KIRMIZI)
    for yz in ("on", "arka", "sag", "sol"):
        for j in range(0, 3):
            s.satir("sapka", yz, j, KIRMIZI)
    for i, j in ((1, 1), (5, 2), (3, 5), (6, 6), (2, 4)):
        s.p("sapka", "ust", i, j, BENEK, 1)
    for yz in ("on", "arka", "sag", "sol"):
        s.p("sapka", yz, 2, 1, BENEK, 1)
        s.p("sapka", yz, 5, 0, BENEK, 1)
    # şapkada iki tüy (sağ yanda)
    for j in range(0, 4):
        s.p("sapka", "sag", 6, j, hex_("80e040"), 2)
        s.p("sapka", "sag", 7, j + 1, hex_("e0e040"), 2)
    # yeşil pelerin + çapraz kayış + mantar torbası
    for yz in ("on", "arka", "sag", "sol"):
        s.satir("ceket", yz, 0, YESIL_K)
    for j in range(1, 12):
        i = min(7, max(0, 8 - j))
        s.p("govde", "on", i, j, KAHVE, 2)
    for i, j in ((5, 8), (6, 8), (5, 9), (6, 9)):
        s.p("govde", "on", i, j, KIRMIZI, 2)
    s.p("govde", "on", 5, 8, BENEK, 1)
    for j in range(1, 12):
        for i in range(8):
            s.p("ceket", "arka", i, j, YESIL if j < 11 else YESIL_K, 4)
    # sırtta üfleme borusu (ceket arkası çapraz)
    for j in range(1, 11):
        s.p("ceket", "arka", min(7, j - 1), j, hex_("8a6a3a"), 2)
    return s.im


def buz_trolu():
    s = Skin(32)
    TEN_T, TEN_K, TUY, BUZ, BUZ_K, KURK = hex_("6a9ac8"), hex_("4a78a8"), hex_("e8f0f8"), hex_("c8f0ff"), hex_("4a90c8"), hex_("3a5a7a")
    temel(s, TEN_T, TUY, hex_("e8f0f8"), hex_("ffd040"), KURK, TEN_T, TEN_T, hex_("2a3a5a"), hex_("1a2438"))
    # iri burun, dışarı taşan alt dişler, geniş çene
    s.p("kafa", "on", 3, 5, TEN_K, 1)
    s.p("kafa", "on", 4, 5, TEN_K, 1)
    for i in range(0, 8):
        s.p("kafa", "on", i, 7, TEN_K, 2)
    s.p("kafa", "on", 1, 6, hex_("f4f0e0"), 1)
    s.p("kafa", "on", 6, 6, hex_("f4f0e0"), 1)
    s.p("kafa", "on", 1, 5, hex_("f4f0e0"), 1)
    s.p("kafa", "on", 6, 5, hex_("f4f0e0"), 1)
    for i in (3, 4):
        s.p("kafa", "on", i, 6, hex_("1a2a48"), 1)
    # kırık buz taç (şapka katmanı: üst sıra sivriler)
    for yz in ("on", "arka", "sag", "sol"):
        for i in range(0, 8):
            if i % 2 == 0:
                s.p("sapka", yz, i, 0, BUZ, 2)
            s.p("sapka", yz, i, 1, BUZ if i % 3 else BUZ_K, 2)
    s.yuz("sapka", "ust", None)
    for i, j in ((0, 0), (2, 0), (4, 0), (6, 0), (0, 7), (7, 7), (0, 3), (7, 4)):
        s.p("sapka", "ust", i, j, BUZ, 2)
    # beyaz tüylü yaka ve omuzlar, kürk göğüslük
    for yz in ("on", "arka", "sag", "sol"):
        s.satir("ceket", yz, 0, TUY)
        s.satir("ceket", yz, 1, TUY)
    for k in ("sag_kol_dis", "sol_kol_dis"):
        s.yuz(k, "ust", TUY)
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 0, TUY)
    for j in range(3, 11):
        s.p("govde", "on", 3, j, hex_("2a3a5a"), 2)
        s.p("govde", "on", 4, j, hex_("2a3a5a"), 2)
    # sırtta buz sopa
    for j in range(0, 12):
        s.p("ceket", "arka", 6, j, BUZ, 3)
        s.p("ceket", "arka", 5, j, BUZ_K if j < 4 else hex_("8a6a48"), 3)
    return s.im


PARTI10_SKINLER = {"zehirli_izci": zehirli_izci, "buz_trolu": buz_trolu}


# --- Parti 13 (39-41) ---------------------------------------------------------------------------------------------
def bulut_maymunu():
    s = Skin(39)
    KURK, KURK_K, YUZ, ALTIN, ALTIN_K, KIZIL, KIZIL_K = (hex_("8a6038"), hex_("4a3018"), hex_("e8c49a"), hex_("ffc840"),
                                                        hex_("8a5a10"), hex_("b02818"), hex_("5a0a04"))
    temel(s, YUZ, KURK, BEYAZ, hex_("e0a020"), KIZIL, KIZIL, KURK, hex_("3a2a1a"), KURK_K)
    # yüzün kenarları kürk (maymun yüzü: ortası açık)
    for j in range(2, 8):
        s.p("kafa", "on", 0, j, KURK)
        s.p("kafa", "on", 7, j, KURK)
    for yz in ("sag", "sol"):
        s.parca("kafa", KURK, yuzler=[yz])
    # altın taç bandı (şapka katmanı), ortada kızıl taş
    for yz in ("on", "sag", "sol", "arka"):
        s.satir("sapka", yz, 2, ALTIN)
    s.p("sapka", "on", 3, 2, KIZIL, 2)
    s.p("sapka", "on", 4, 2, KIZIL, 2)
    s.p("sapka", "on", 3, 1, ALTIN, 2)
    s.p("sapka", "on", 4, 1, ALTIN, 2)
    # gövde: kızıl zırh, altın kemer ve göğüs plakası
    for j in range(1, 6):
        for i in (2, 3, 4, 5):
            s.p("govde", "on", i, j, ALTIN if j in (1, 5) else hex_("d0a030"), 3)
    s.satir("govde", "on", 8, ALTIN_K)
    s.satir("govde", "arka", 8, ALTIN_K)
    # altın omuzluklar, kürklü önkollar
    for k in ("sag_kol_dis", "sol_kol_dis"):
        s.yuz(k, "ust", ALTIN)
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 0, ALTIN)
            s.satir(k, yz, 1, ALTIN_K)
            for j in range(6, 9):
                s.satir(k, yz, j, KURK)
    # bacaklarda kızıl pantolon, kürklü ayak
    for k in ("sag_bacak", "sol_bacak"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(0, 9):
                s.satir(k, yz, j, KIZIL_K if j > 6 else KIZIL)
    # sırtta kuyruk izi (ceket arkası)
    for j in range(6, 12):
        s.p("ceket", "arka", 3 + (j % 2), j, KURK, 2)
    return s.im


def firtina_ayisi():
    s = Skin(41)
    KURK, KURK_K, MAVI, BURUN, KOYU = hex_("e8eef4"), hex_("8a9ab0"), hex_("60b0ff"), hex_("1a1a2a"), hex_("3a4a6a")
    temel(s, KURK, KURK, hex_("60b0ff"), hex_("e0f0ff"), KURK, KURK, KURK_K, KURK, KURK_K)
    # ayı yüzü: parlayan mavi gözler, koyu burun, ağız
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 3, KURK, 2)
    for i in (3, 4):
        s.p("kafa", "on", i, 5, BURUN, 1)
        s.p("kafa", "on", i, 6, hex_("c8d0d8"), 2)
    s.satir("kafa", "on", 7, hex_("c8d0d8"), 2, 6)
    # kulaklar (şapka katmanı)
    for i in (0, 1, 6, 7):
        s.p("sapka", "on", i, 0, KURK)
    s.p("sapka", "on", 1, 1, hex_("8aa0c0"))
    s.p("sapka", "on", 6, 1, hex_("8aa0c0"))
    # alnında şimşek izi
    s.p("kafa", "on", 4, 1, MAVI, 1)
    s.p("kafa", "on", 3, 2, MAVI, 1)
    # gövde: kürk dokusu, göğüste mavi şimşek
    for j in range(0, 12, 2):
        s.satir("govde", "on", j, hex_("dfe6ee"))
    for i, j in ((4, 2), (3, 3), (4, 4), (3, 5), (4, 6), (3, 7)):
        s.p("govde", "on", i, j, MAVI, 1)
    # sırtta yıldırım ve pençeler
    for i, j in ((3, 1), (4, 2), (3, 3), (2, 4), (3, 5), (4, 6), (5, 7), (4, 8), (3, 9)):
        s.p("ceket", "arka", i, j, MAVI, 1)
    for k in ("sag_kol", "sol_kol"):
        for i in (0, 2):
            s.p(k, "on", i, 11, KOYU, 1)
    return s.im


def gunes_muhafizi():
    s = Skin(2)
    ALTIN, ALTIN_K, TURUNCU = hex_("e8b030"), hex_("a87a18"), hex_("c86a1a")
    SAC = hex_("a8401c")
    temel(s, TEN, SAC, BEYAZ, hex_("2f8a4a"), ALTIN, ALTIN, TEN, ALTIN_K, hex_("8a5a14"))
    # uzun kızıl saç: yanlar ve arka tamamen, ceket katmanında omuza dökülen saç
    for yz in ("sag", "sol", "arka"):
        s.yuz("kafa", yz, SAC)
    s.yuz("ceket", "arka", None)
    for j in range(5):
        s.satir("ceket", "arka", j, SAC)
    # altın taç (şapka katmanı ön üst) + güneş
    s.satir("sapka", "on", 0, ALTIN)
    s.satir("sapka", "on", 1, ALTIN_K)
    s.p("sapka", "on", 3, 0, hex_("fff6c0"), 1)
    s.p("sapka", "on", 4, 0, hex_("fff6c0"), 1)
    for yz in ("sag", "sol", "arka"):
        s.satir("sapka", yz, 1, ALTIN)
    # zırh: göğüs plakası, güneş amblemi, omuzluklar
    s.yuz("govde", "on", ALTIN)
    for j in (0, 11):
        s.satir("govde", "on", j, ALTIN_K)
    for (i, j) in ((3, 3), (4, 3), (2, 4), (3, 4), (4, 4), (5, 4), (3, 5), (4, 5)):
        s.p("govde", "on", i, j, hex_("fff0a8"), 2)
    s.satir("govde", "on", 8, TURUNCU)
    for k in ("sag_kol_dis", "sol_kol_dis"):
        s.yuz(k, "ust", ALTIN)
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 0, ALTIN)
            s.satir(k, yz, 1, ALTIN)
            s.satir(k, yz, 2, ALTIN_K)
    return s.im


def kara_buyucu():
    s = Skin(3)
    MOR, MOR_K, BANT = hex_("3a1866"), hex_("1e0a36"), hex_("8a8fa0")
    temel(s, hex_("120820"), MOR_K, hex_("ffe040"), hex_("ffe040"), MOR, MOR, hex_("120820"), MOR_K, hex_("0e0618"))
    # tüm yüz gölgede, sadece sarı gözler parlıyor
    s.yuz("kafa", "on", hex_("120820"), 3)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, hex_("ffe040"), 1)
    # şapka: tepe ve yanlar mor, ön üstte metal bant
    s.parca("sapka", MOR, yuzler=("ust", "sag", "sol", "arka"))
    for yz in ("on", "sag", "sol", "arka"):
        s.satir("sapka", yz, 0, MOR)
        s.satir("sapka", yz, 1, BANT)
    s.p("sapka", "on", 2, 1, hex_("d0d4e0"), 1)
    s.p("sapka", "on", 5, 1, hex_("d0d4e0"), 1)
    # cüppe: önde dikenli yaka, ortada koyu şerit
    for i in range(8):
        s.p("govde", "on", i, 0, hex_("6a3ab0"), 3)
    s.p("govde", "on", 1, 1, hex_("8a5ad0"), 2)
    s.p("govde", "on", 6, 1, hex_("8a5ad0"), 2)
    s.sutun("govde", "on", 3, MOR_K, 1, 12)
    s.sutun("govde", "on", 4, MOR_K, 1, 12)
    # bacaklar: cüppenin eteği (dış katman)
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(0, 8):
                s.satir(k, yz, j, MOR)
    return s.im


def isik_buyucusu():
    s = Skin(5)
    SARI_SAC, ALTIN, BEYAZ_C = hex_("f2d27a"), hex_("ffe27a"), hex_("f4f0ff")
    temel(s, TEN, SARI_SAC, BEYAZ, hex_("3a8ad8"), BEYAZ_C, BEYAZ_C, TEN, BEYAZ_C, ALTIN)
    for yz in ("sag", "sol", "arka"):
        s.yuz("kafa", yz, SARI_SAC)
    s.yuz("ceket", "arka", None)
    for j in range(6):
        s.satir("ceket", "arka", j, SARI_SAC)
    # yıldızlı taç
    s.satir("sapka", "on", 1, ALTIN)
    s.p("sapka", "on", 3, 0, hex_("fff6c8"), 1)
    s.p("sapka", "on", 4, 0, hex_("fff6c8"), 1)
    for yz in ("sag", "sol", "arka"):
        s.satir("sapka", yz, 1, ALTIN)
    # beyaz cüppe, altın yaka ve kemer, mavi taş
    s.satir("govde", "on", 0, ALTIN)
    for j in range(1, 4):
        s.p("govde", "on", 3, j, ALTIN, 2)
        s.p("govde", "on", 4, j, ALTIN, 2)
    s.satir("govde", "on", 7, ALTIN)
    s.p("govde", "on", 3, 7, hex_("5ab8ff"), 1)
    s.p("govde", "on", 4, 7, hex_("5ab8ff"), 1)
    # kol kenarları altın
    for k in ("sag_kol", "sol_kol"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 8, ALTIN)
    # etek (dış katman) beyaz, altın kenar
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(6):
                s.satir(k, yz, j, BEYAZ_C if j < 5 else ALTIN)
    return s.im


def ruzgar_kilici():
    s = Skin(6)
    SAC, TEN_E, MAVI, KIRMIZI = hex_("2a1a14"), hex_("d8a07a"), hex_("2a4a6a"), hex_("c8504a")
    temel(s, TEN_E, SAC, BEYAZ, hex_("3a2a1a"), MAVI, MAVI, TEN_E, hex_("1a2430"), hex_("4a3020"))
    # at kuyruğu (şapka katmanı arkada, aşağı uzanan)
    for j in range(2, 8):
        s.p("sapka", "arka", 3, j, SAC, 2)
        s.p("sapka", "arka", 4, j, SAC, 2)
    s.satir("sapka", "on", 0, SAC)
    # yara izi
    s.p("kafa", "on", 5, 5, hex_("a86a5a"), 1)
    # kimono: çapraz yaka, bel bağı
    for j in range(5):
        s.p("govde", "on", j + 1, j, hex_("e8e0d0"), 2)
    s.satir("govde", "on", 7, hex_("c8a040"))
    # kırmızı omuzluk sağ kolda (dış katman)
    s.yuz("sag_kol_dis", "ust", KIRMIZI)
    for yz in ("sag", "on", "sol", "arka"):
        for j in range(3):
            s.satir("sag_kol_dis", yz, j, KIRMIZI)
    # sol kolda sargı
    for yz in ("sag", "on", "sol", "arka"):
        for j in (6, 8):
            s.satir("sol_kol", yz, j, hex_("d8d0c0"))
    return s.im


def kasif():
    s = Skin(7)
    SAC, MAVI, ALTIN = hex_("f2c84a"), hex_("2a4aa0"), hex_("d8a030")
    temel(s, TEN, SAC, BEYAZ, hex_("3a8ad8"), MAVI, MAVI, TEN, hex_("6a4a2a"), hex_("4a3020"))
    # dikenli saç: şapka katmanında üst ve önde birkaç tutam
    s.yuz("sapka", "ust", SAC)
    for i in (0, 2, 4, 6):
        s.p("sapka", "on", i, 0, SAC, 3)
    # alında gözlük (şapka katmanı ön satır 2-3)
    s.satir("sapka", "on", 2, hex_("5a3a1a"))
    for i in (1, 2, 5, 6):
        s.p("sapka", "on", i, 2, hex_("7fd4ff"), 2)
    for yz in ("sag", "sol", "arka"):
        s.satir("sapka", yz, 2, hex_("5a3a1a"))
    # ceket: beyaz gömlek ortada, kahverengi kemer
    for j in range(0, 7):
        s.p("govde", "on", 3, j, hex_("e8e0d0"), 2)
        s.p("govde", "on", 4, j, hex_("e8e0d0"), 2)
    s.satir("govde", "on", 8, hex_("6a4a2a"))
    # sol kolda altın eldiven (önkol + el)
    for yz in ("sag", "on", "sol", "arka"):
        for j in range(6, 12):
            s.satir("sol_kol", yz, j, ALTIN)
        s.satir("sol_kol_dis", yz, 7, hex_("ffd34a"))
    s.yuz("sol_kol", "alt", ALTIN)
    return s.im


def zincir_bekcisi():
    s = Skin(8)
    KOYU, YUZ, YESIL, ZINCIR, ZIRH = hex_("1a2424"), hex_("9ac8b0"), hex_("5affb0"), hex_("9aa4a8"), hex_("5a6468")
    temel(s, YUZ, KOYU, YESIL, YESIL, KOYU, KOYU, hex_("6a7478"), hex_("2a3434"), hex_("141c1c"))
    # gözler tümüyle parlak yeşil, ağız: dişler
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, YESIL, 1)
    for i in (2, 3, 4, 5):
        s.p("kafa", "on", i, 6, hex_("d8f0e0"), 1)
    # kapüşon (şapka katmanı): üst, arka, yanlar ve ön çerçeve
    s.yuz("sapka", "ust", KOYU)
    s.yuz("sapka", "arka", KOYU)
    for yz in ("sag", "sol"):
        s.yuz("sapka", yz, KOYU)
    s.satir("sapka", "on", 0, KOYU)
    s.satir("sapka", "on", 1, KOYU)
    for j in range(2, 8):
        s.p("sapka", "on", 0, j, KOYU)
        s.p("sapka", "on", 7, j, KOYU)
    # göğüste çapraz zincir
    for j in range(12):
        i = j * 7 // 11
        s.p("govde", "on", i, j, ZINCIR if j % 2 == 0 else hex_("4a5458"), 2)
    # omuz zırhları (kol dış katmanı üstü)
    for k in ("sag_kol_dis", "sol_kol_dis"):
        s.yuz(k, "ust", ZIRH)
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(3):
                s.satir(k, yz, j, ZIRH)
            s.satir(k, yz, 3, hex_("3a4448"))
    # bel: yeşil fener süsü
    s.satir("govde", "on", 8, ZINCIR)
    s.p("govde", "on", 5, 9, YESIL, 1)
    return s.im


def tilki_buyucu():
    s = Skin(9)
    SAC, KIRMIZI, BEYAZ_, PEMBE = hex_("1a1424"), hex_("c83a6a"), hex_("f4e8f0"), hex_("ff8ad8")
    temel(s, hex_("f4d0bc"), SAC, BEYAZ, hex_("d8a020"), KIRMIZI, hex_("f4d0bc"), hex_("f4d0bc"), KIRMIZI, hex_("3a1a2a"))
    # yanaklarda tilki çizgileri
    s.p("kafa", "on", 1, 5, hex_("c84a6a"), 1)
    s.p("kafa", "on", 6, 5, hex_("c84a6a"), 1)
    # uzun saç (şapka katmanı arka ve yanlar), tilki kulakları ön üst köşelerde
    s.yuz("sapka", "arka", SAC)
    for yz in ("sag", "sol"):
        for j in range(8):
            s.satir("sapka", yz, j, SAC, 0, 3 if yz == "sag" else 8)
    for i in (0, 1, 6, 7):
        s.p("sapka", "on", i, 0, SAC)
    s.p("sapka", "on", 1, 0, PEMBE)
    s.p("sapka", "on", 6, 0, PEMBE)
    # gövdede beyaz yaka ve göğüs dekoltesi yerine beyaz şerit
    for j in range(4):
        s.p("govde", "on", 3, j, BEYAZ_, 2)
        s.p("govde", "on", 4, j, BEYAZ_, 2)
    s.satir("govde", "on", 7, hex_("ffd860"))
    # arkada beyaz kuyruk izi (ceket arka)
    for j in range(6, 12):
        s.satir("ceket", "arka", j, BEYAZ_, 2, 6)
    return s.im


def yildiz_sifacisi():
    s = Skin(10)
    TEN_, SAC, ELBISE, ALTIN, YESIL = hex_("a8d8f8"), hex_("d8d0f8"), hex_("e8f0ff"), hex_("ffd860"), hex_("3aa86a")
    temel(s, TEN_, SAC, BEYAZ, YESIL, ELBISE, ELBISE, TEN_, ELBISE, hex_("8a9ad8"))
    # alnında altın boynuz (şapka katmanı ön ortası) ve uzun saç
    s.p("sapka", "on", 3, 0, ALTIN, 1)
    s.p("sapka", "on", 4, 0, ALTIN, 1)
    s.p("sapka", "on", 3, 1, ALTIN, 1)
    s.p("sapka", "on", 4, 1, ALTIN, 1)
    s.yuz("sapka", "arka", SAC)
    for yz in ("sag", "sol"):
        s.yuz("sapka", yz, SAC)
    # elbisede altın kemer ve yıldız işlemesi, etek (pantolon dış katmanı)
    s.satir("govde", "on", 6, ALTIN)
    s.p("govde", "on", 3, 3, ALTIN, 1)
    s.p("govde", "on", 4, 2, ALTIN, 1)
    s.p("govde", "on", 4, 4, ALTIN, 1)
    s.p("govde", "on", 5, 3, ALTIN, 1)
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(0, 8):
                s.satir(k, yz, j, ELBISE)
            s.satir(k, yz, 7, hex_("8a9ad8"))
    for k in ("sag_kol_dis", "sol_kol_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 8, ALTIN)
    return s.im


def tas_dev():
    s = Skin(11)
    TAS, TAS_A, TAS_K, LAV = hex_("8a7a68"), hex_("b8a890"), hex_("4a3e32"), hex_("ff8a30")
    temel(s, hex_("9a8a76"), TAS_K, LAV, LAV, TAS, TAS, TAS_A, TAS_K, hex_("2a2018"))
    # gözler: tümüyle lav turuncusu; ağız: koyu yarık içinde turuncu
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, LAV, 1)
    for i in range(2, 6):
        s.p("kafa", "on", i, 6, hex_("3a2a1a"), 1)
    s.p("kafa", "on", 3, 6, LAV, 1)
    s.p("kafa", "on", 4, 6, LAV, 1)
    # her yerde lav çatlakları
    for parca, yz, i, j in [("govde", "on", 2, 3), ("govde", "on", 3, 4), ("govde", "on", 5, 7), ("govde", "on", 6, 8),
                           ("govde", "arka", 1, 5), ("govde", "arka", 2, 6), ("sag_kol", "on", 1, 4), ("sol_kol", "on", 2, 6),
                           ("sag_bacak", "on", 2, 3), ("sol_bacak", "on", 1, 5), ("kafa", "sag", 3, 3), ("kafa", "sol", 4, 2)]:
        s.p(parca, yz, i, j, LAV, 2)
    # dev kaya omuzlar (kol dış katmanı) ve sırt kayası (ceket arka)
    for k in ("sag_kol_dis", "sol_kol_dis"):
        s.yuz(k, "ust", TAS_A)
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(4):
                s.satir(k, yz, j, TAS_A if j < 2 else TAS)
    for j in range(1, 9):
        s.satir("ceket", "arka", j, TAS_A if j % 3 else TAS, 1, 7)
    s.yuz("sapka", "ust", TAS_A)
    return s.im


def roketci():
    s = Skin(12)
    SAC, YELEK, ATKI, METAL, CAM = hex_("e04aa8"), hex_("2a2a3a"), hex_("ffa040"), hex_("6a6a7a"), hex_("5ae8ff")
    temel(s, hex_("f0c8a8"), SAC, BEYAZ, hex_("3a8aff"), YELEK, hex_("f0c8a8"), hex_("3a3a4a"), hex_("3a2a4a"), hex_("1a1a24"))
    # dikenli pembe saç (şapka katmanı) ve alında camgöbeği gözlük
    s.yuz("sapka", "ust", SAC)
    for i in (0, 2, 3, 5, 7):
        s.p("sapka", "on", i, 0, SAC, 3)
    for yz in ("sag", "sol", "arka"):
        s.satir("sapka", yz, 0, SAC)
        s.satir("sapka", yz, 2, METAL)
    s.satir("sapka", "on", 2, METAL)
    for i in (1, 2, 5, 6):
        s.p("sapka", "on", i, 2, CAM, 2)
    # yanakta pembe şimşek boyası
    s.p("kafa", "on", 1, 5, hex_("ff6ac8"), 1)
    # turuncu atkı (gövde üstü + ceket katmanı boyun)
    for yz in ("on", "arka", "sag", "sol"):
        s.satir("govde", yz, 0, ATKI)
        s.satir("govde", yz, 1, ATKI)
    s.p("govde", "on", 5, 2, ATKI, 2)
    s.p("govde", "on", 5, 3, ATKI, 2)
    # kemerde pembe fişek kemeri
    s.satir("govde", "on", 8, hex_("ff6ac8"))
    for i in (1, 3, 5, 7):
        s.p("govde", "on", i, 8, hex_("ffd860"), 1)
    # sağ kolda (omuz) roketatar kılıfı: metal dış katman
    s.yuz("sag_kol_dis", "ust", METAL)
    for yz in ("sag", "on", "sol", "arka"):
        for j in range(0, 5):
            s.satir("sag_kol_dis", yz, j, METAL if j != 2 else hex_("ff6ac8"))
    # sırtta roketatar (ceket arka)
    for j in range(1, 10):
        s.satir("ceket", "arka", j, METAL, 2, 6)
    s.satir("ceket", "arka", 0, hex_("ff6ac8"), 2, 6)
    # kollarda dövme şeritleri
    for yz in ("on", "sag", "sol"):
        s.satir("sol_kol", yz, 4, hex_("5ae8ff"))
        s.satir("sag_kol", yz, 6, hex_("5ae8ff"))
    return s.im


def kilic_ustasi():
    s = Skin(13)
    PELERIN, YESIL_K, ALTIN, HASIR, MASKE = hex_("2a6a3a"), hex_("1a3a22"), hex_("ffd860"), hex_("c8a860"), hex_("3a5a40")
    temel(s, hex_("e0b890"), hex_("2a2018"), BEYAZ, hex_("4aff5a"), PELERIN, PELERIN, hex_("3a2a1a"), YESIL_K, hex_("2a1a10"))
    # bez maske (kafanın alt yarısı)
    for yz in ("on", "sag", "sol", "arka"):
        for j in (5, 6, 7):
            s.satir("kafa", yz, j, MASKE)
    # geniş hasır şapka: şapka katmanının üstü ve kenar satırları
    s.yuz("sapka", "ust", HASIR)
    for yz in ("on", "sag", "sol", "arka"):
        s.satir("sapka", yz, 0, HASIR)
        s.satir("sapka", yz, 1, hex_("8a6a30"))
    # pelerin: altın yaka V'si ve kemer
    for j in range(4):
        s.p("govde", "on", j, j, ALTIN, 2)
        s.p("govde", "on", 7 - j, j, ALTIN, 2)
    s.satir("govde", "on", 7, hex_("5a3a20"))
    # pelerin dış katmanı arkada uzun
    for j in range(0, 12):
        s.satir("ceket", "arka", j, PELERIN if j % 4 else YESIL_K)
    # sırtta kılıç kabzası (ceket arka, çapraz)
    for k in range(6):
        s.p("ceket", "arka", 1 + k, 1 + k, hex_("5a3a20"), 1)
    s.p("ceket", "arka", 1, 1, ALTIN, 1)
    # kol bileklikleri altın
    for k in ("sag_kol", "sol_kol"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 8, ALTIN)
    return s.im


def hancer_dansci():
    s = Skin(14)
    KIZIL, KIZIL_K, DERI_S, CELIK, ALTIN = hex_("b8202e"), hex_("6a0e18"), hex_("1c1c24"), hex_("dfe2ea"), hex_("ffd860")
    temel(s, hex_("f0c8a8"), KIZIL, BEYAZ, hex_("2a9a5a"), DERI_S, DERI_S, hex_("2a2a32"), DERI_S, hex_("120c10"))
    # uzun kızıl saç: kafanın yanları ve arkası, şapka katmanında sırta sarkan perçem
    for yz in ("sag", "sol", "arka"):
        for j in range(8):
            s.satir("sapka", yz, j, KIZIL if j < 7 else KIZIL_K)
    s.yuz("sapka", "ust", KIZIL)
    for j in range(3):
        s.p("sapka", "on", 0, j, KIZIL)
        s.p("sapka", "on", 7, j, KIZIL)
    # sol gözdeki yara izi
    s.p("kafa", "on", 1, 3, hex_("b0605a"), 1)
    s.p("kafa", "on", 2, 5, hex_("b0605a"), 1)
    # kızıl kemer ve çapraz kayışlar, hançer kınları
    s.satir("govde", "on", 8, KIZIL)
    s.satir("govde", "arka", 8, KIZIL)
    for j in range(8):
        s.p("govde", "on", j, j, KIZIL_K, 2)
    for k in ("sag_bacak", "sol_bacak"):
        for j in range(2, 7):
            s.p(k, "sag" if k == "sag_bacak" else "sol", 1, j, CELIK, 2)
        s.p(k, "sag" if k == "sag_bacak" else "sol", 1, 1, ALTIN, 1)
    # kızıl eldiven bantları
    for k in ("sag_kol", "sol_kol"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 8, KIZIL)
    return s.im


def lanetli_mumya():
    s = Skin(15)
    SARGI, SARGI_K, YESIL, KOYU = hex_("e0d4b4"), hex_("a8987a"), hex_("8aff5a"), hex_("1a1a12")
    temel(s, SARGI, SARGI, YESIL, YESIL, SARGI, SARGI, SARGI, SARGI, SARGI_K)
    # her yerde çapraz sargı çizgileri
    for parca in ("kafa", "govde", "sag_kol", "sol_kol", "sag_bacak", "sol_bacak"):
        for yz in ("on", "sag", "sol", "arka"):
            x, y, w, h = PARCALAR[parca][yz]
            for j in range(0, h, 3):
                for i in range(w):
                    if (i + j) % 5 == 0:
                        s.p(parca, yz, i, j, SARGI_K, 3)
    # göz yarığı: karanlık bant + yeşil parlayan gözler + gözyaşı
    s.satir("kafa", "on", 3, KOYU)
    s.satir("kafa", "on", 4, KOYU)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, YESIL, 1)
    s.p("kafa", "on", 2, 5, hex_("6ac8ff"), 1)
    s.p("kafa", "on", 2, 6, hex_("6ac8ff"), 1)
    for i in (3, 4):
        s.p("kafa", "on", i, 6, SARGI, 2)
    # sarkan sargı ucu (şapka katmanı, sağ yan)
    for j in range(2, 8):
        s.p("sapka", "sag", 1, j, SARGI)
    return s.im


def golge_ustasi():
    s = Skin(16)
    KARA, KARA_A, KIZIL, METAL, METAL_K, MOR = hex_("16101e"), hex_("2a2236"), hex_("e8203a"), hex_("6a6a7a"), hex_("3a3a46"), hex_("6a2ab0")
    temel(s, METAL, KARA, KIZIL, KIZIL, KARA, KARA, KARA_A, KARA, hex_("0a0810"))
    # metal yüz siperi: ortada dikey çizgi, göz yarığı kızıl, ağız ızgarası
    for j in range(2, 8):
        s.p("kafa", "on", 3, j, METAL_K, 2)
    s.satir("kafa", "on", 4, hex_("0a0408"))
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, KIZIL, 1)
    for i in (2, 4, 6):
        s.p("kafa", "on", i, 6, METAL_K, 2)
    # kapüşon (şapka katmanı): üst, arka, yanlar, alnın üstü
    s.yuz("sapka", "ust", KARA)
    for yz in ("sag", "sol", "arka"):
        for j in range(7):
            s.satir("sapka", yz, j, KARA if j < 6 else MOR)
    s.satir("sapka", "on", 0, KARA)
    s.satir("sapka", "on", 1, KARA)
    # göğüste kızıl V şeridi ve omuz plakaları
    for j in range(5):
        s.p("govde", "on", j, j, KIZIL, 1)
        s.p("govde", "on", 7 - j, j, KIZIL, 1)
    for k in ("sag_kol", "sol_kol"):
        s.yuz(k, "ust", METAL)
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 0, METAL)
            s.satir(k, yz, 1, METAL_K)
    # kol bıçakları (ön kolun dış yanında çelik çizgi)
    for j in range(4, 11):
        s.p("sag_kol", "sag", 2, j, hex_("d8d8e8"), 1)
        s.p("sol_kol", "sol", 1, j, hex_("d8d8e8"), 1)
    # kızıl kemer
    s.satir("govde", "on", 10, KIZIL)
    s.satir("govde", "arka", 10, KIZIL)
    return s.im


def kurt_avci():
    s = Skin(17)
    GRI, GRI_K, GRI_A, KIZIL, DERI, KEMIK = hex_("7a7a82"), hex_("4a4a52"), hex_("a8a8ae"), hex_("c81828"), hex_("6a4428"), hex_("e8dcc0")
    temel(s, GRI, GRI_K, hex_("1a0404"), KIZIL, DERI, GRI, GRI_K, hex_("4a3020"), hex_("2a1a10"))
    # açık gri burun/ağız bölgesi, burun ucu, dişler
    for i in range(2, 6):
        s.p("kafa", "on", i, 5, GRI_A, 2)
        s.p("kafa", "on", i, 6, GRI_A, 2)
    s.p("kafa", "on", 3, 5, hex_("1a1a1a"), 1)
    s.p("kafa", "on", 4, 5, hex_("1a1a1a"), 1)
    s.p("kafa", "on", 2, 7, KEMIK, 1)
    s.p("kafa", "on", 5, 7, KEMIK, 1)
    # kızıl savaş boyası (gözlerin üstünde)
    for i in (0, 1, 6, 7):
        s.p("kafa", "on", i, 3, KIZIL, 1)
    # kulaklar ve yele (şapka katmanı)
    s.p("sapka", "on", 0, 0, GRI)
    s.p("sapka", "on", 1, 0, GRI)
    s.p("sapka", "on", 6, 0, GRI)
    s.p("sapka", "on", 7, 0, GRI)
    for yz in ("sag", "sol", "arka"):
        for j in range(8):
            s.satir("sapka", yz, j, GRI_K if (j % 2 == 0) else hex_("5a5a62"))
    # yelenin sırta sarkması, deri kayış ve kemik toka
    for j in range(4):
        s.satir("govde", "arka", j, hex_("5a5a62"))
    for j in range(12):
        s.p("govde", "on", min(7, j * 7 // 11), j, hex_("3a2414"), 2)
    s.p("govde", "on", 3, 5, KEMIK, 1)
    s.p("govde", "on", 4, 5, KEMIK, 1)
    # tüylü pençeler: eller koyu gri, uçlarda beyaz tırnak
    for k in ("sag_kol", "sol_kol"):
        s.satir(k, "on", 11, KEMIK)
    return s.im


def peri_cadisi():
    s = Skin(19)
    MOR, MOR_K, MOR_A, LILA, YESIL, ALTIN = hex_("6a2ab0"), hex_("3a1070"), hex_("9a5ae0"), hex_("e8e0f8"), hex_("6ad050"), hex_("ffd860")
    temel(s, hex_("c8a8e8"), LILA, BEYAZ, hex_("4a1a8a"), MOR, MOR, hex_("c8a8e8"), MOR_K, hex_("2a0a4a"))
    # pembe yanaklar, iri gözler (iki satır iris)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 5, hex_("4a1a8a") if i in (2, 5) else BEYAZ, 1)
    s.p("kafa", "on", 0, 6, hex_("ff9ae0"), 1)
    s.p("kafa", "on", 7, 6, hex_("ff9ae0"), 1)
    # büyük cadı şapkası (şapka katmanı): mor üst, altın toka, kenarlar
    s.yuz("sapka", "ust", MOR_K)
    for yz in ("sag", "sol", "arka", "on"):
        s.satir("sapka", yz, 0, MOR)
        s.satir("sapka", yz, 1, MOR_K)
    s.p("sapka", "on", 5, 1, ALTIN, 1)
    s.p("sapka", "on", 6, 1, ALTIN, 1)
    # uzun lila saç arkada sarkar
    for j in range(2, 8):
        s.satir("sapka", "arka", j, LILA)
    for yz in ("sag", "sol"):
        for j in range(2, 8):
            s.p("sapka", yz, 0 if yz == "sag" else 7, j, LILA, 2)
            s.p("sapka", yz, 7 if yz == "sag" else 0, j, LILA, 2)
    # elbise: yaprak yakalık, altın kuşak, etek ucu
    s.p("govde", "on", 3, 0, YESIL, 1)
    s.p("govde", "on", 4, 0, YESIL, 1)
    s.p("govde", "on", 3, 1, YESIL, 1)
    s.p("govde", "on", 4, 1, YESIL, 1)
    s.satir("govde", "on", 7, ALTIN)
    s.satir("govde", "arka", 7, ALTIN)
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(4):
                s.satir(k, yz, j, MOR_A if j < 3 else MOR)
    # bol kollar: uçta mor fırfır
    for k in ("sag_kol", "sol_kol"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 8, MOR_A)
    return s.im


def serif_nisanci():
    s = Skin(20)
    LACI, LACI_K, MOR, MOR_K, ALTIN, SAC = hex_("2a3a7a"), hex_("18224a"), hex_("4a2a8a"), hex_("2a1050"), hex_("e0b850"), hex_("3a2018")
    temel(s, hex_("e8c0a0"), SAC, BEYAZ, hex_("3a6ad8"), LACI, LACI, hex_("3a2a30"), LACI_K, hex_("1a1018"))
    # mor silindir şapka (şapka katmanı): üst ve yanlar, altın bant, dürbün
    s.yuz("sapka", "ust", MOR)
    for yz in ("sag", "sol", "arka", "on"):
        s.satir("sapka", yz, 0, MOR)
        s.satir("sapka", yz, 1, ALTIN if yz != "arka" else MOR_K)
    s.p("sapka", "on", 5, 0, hex_("80c0ff"), 1)
    # uzun koyu saç arkaya sarkar
    for j in range(2, 8):
        s.satir("sapka", "arka", j, SAC)
    # ceket: pirinç düğmeler, mor yaka, kemer
    s.p("govde", "on", 3, 0, MOR, 1)
    s.p("govde", "on", 4, 0, MOR, 1)
    for j in (3, 6):
        s.p("govde", "on", 3, j, ALTIN, 1)
        s.p("govde", "on", 4, j, ALTIN, 1)
    s.satir("govde", "on", 8, hex_("3a2018"))
    s.satir("govde", "arka", 8, hex_("3a2018"))
    s.p("govde", "on", 4, 8, ALTIN, 1)
    # ceket eteği (ceket katmanı alt kısmı)
    for yz in ("on", "arka", "sag", "sol"):
        for j in range(9, 12):
            s.satir("ceket", yz, j, LACI_K)
    # kol manşetleri altın
    for k in ("sag_kol", "sol_kol"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 8, ALTIN)
    return s.im


def kor_kesis():
    s = Skin(21)
    TEN, KIZIL, TURUNCU, KAHVE = hex_("d8a080"), hex_("c01818"), hex_("ff8a30"), hex_("5a3a20")
    temel(s, TEN, TEN, TEN, TEN, TEN, TEN, hex_("e8b890"), hex_("8a6a40"), hex_("3a2a1a"))
    # kazınmış baş: üst ve arka ten; kızıl göz bağı
    s.yuz("kafa", "ust", TEN)
    s.yuz("kafa", "arka", TEN)
    for yz in ("sag", "sol", "arka", "on"):
        s.satir("kafa", yz, 3, KIZIL)
        s.satir("kafa", yz, 4, KIZIL)
    for yz in ("sag", "sol"):
        for j in range(3):
            s.satir("kafa", yz, j, TEN)
    for j in range(2):
        s.satir("kafa", "on", j, TEN)
    s.p("kafa", "on", 3, 1, TURUNCU, 1)
    s.p("kafa", "on", 4, 1, TURUNCU, 1)
    # göz bağı uçları arkadan sarkar (şapka katmanı)
    s.p("sapka", "arka", 3, 5, KIZIL, 1)
    s.p("sapka", "arka", 4, 5, KIZIL, 1)
    s.p("sapka", "arka", 3, 6, KIZIL, 1)
    s.p("sapka", "arka", 4, 7, KIZIL, 1)
    # çıplak gövde, kas çizgileri, turuncu kuşak
    s.sutun("govde", "on", 3, hex_("b88060"), 2, 7)
    s.satir("govde", "on", 4, hex_("c08868"), 1, 7)
    for yz in ("on", "arka", "sag", "sol"):
        s.satir("govde", yz, 8, TURUNCU)
        s.satir("govde", yz, 9, TURUNCU)
    # ellerde sargı, ayakta bez
    for k in ("sag_kol", "sol_kol"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(8, 12):
                s.satir(k, yz, j, hex_("f0e8d0"))
    for k in ("sag_bacak", "sol_bacak"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 0, KAHVE)
    return s.im


def kor_kiz():
    s = Skin(22)
    SAC, MOR, MOR_K, BEYAZ_K, ALTIN = hex_("d0401a"), hex_("8a2a6a"), hex_("5a1a44"), hex_("f0e8e0"), hex_("ffd040")
    temel(s, hex_("f0c8a8"), SAC, BEYAZ, hex_("3a8a3a"), MOR, hex_("f0c8a8"), hex_("f0c8a8"), hex_("f0c8a8"), hex_("4a1a1a"))
    # iri yeşil gözler, pembe yanak
    for i in (2, 5):
        s.p("kafa", "on", i, 5, hex_("3a8a3a"), 1)
    s.p("kafa", "on", 0, 6, hex_("ff8a8a"), 1)
    s.p("kafa", "on", 7, 6, hex_("ff8a8a"), 1)
    # yanlarda tokalı saç topuzları (şapka katmanı)
    for yz in ("sag", "sol"):
        for j in range(3, 7):
            for i in range(2, 6):
                s.p("sapka", yz, i, j, SAC, 3)
        s.p("sapka", yz, 3, 2, ALTIN, 1)
        s.p("sapka", yz, 4, 2, ALTIN, 1)
    # mor elbise: beyaz yaka, etek
    s.p("govde", "on", 3, 0, BEYAZ_K, 1)
    s.p("govde", "on", 4, 0, BEYAZ_K, 1)
    s.p("govde", "on", 2, 0, BEYAZ_K, 1)
    s.p("govde", "on", 5, 0, BEYAZ_K, 1)
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(5):
                s.satir(k, yz, j, MOR if j < 4 else MOR_K)
    # kısa mor kollar
    for k in ("sag_kol", "sol_kol"):
        for yz in ("sag", "on", "sol", "arka", "ust"):
            for j in range(4 if yz != "ust" else 0):
                s.satir(k, yz, j, MOR)
        s.yuz(k, "ust", MOR)
    # sırtta küçük oyuncak ayı
    for j in range(3, 8):
        for i in range(2, 6):
            s.p("ceket", "arka", i, j, hex_("a06030"), 3)
    s.p("ceket", "arka", 2, 2, hex_("a06030"), 2)
    s.p("ceket", "arka", 5, 2, hex_("a06030"), 2)
    return s.im


def kara_melek():
    s = Skin(23)
    SIYAH, MOR, MOR_K, MOR_A, YESIL = hex_("1a1020"), hex_("4a1a6a"), hex_("2a0a3a"), hex_("8a30e8"), hex_("60ffb0")
    temel(s, hex_("c8b0d8"), SIYAH, hex_("1a0a1a"), YESIL, MOR, MOR, hex_("c8b0d8"), MOR_K, hex_("100410"))
    # parlayan yeşil gözler
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, YESIL if i in (2, 5) else hex_("1a0a1a"), 0)
    # taç: mor sivri uçlar (şapka katmanı ön üst)
    for i in (1, 3, 4, 6):
        s.p("sapka", "on", i, 0, MOR_A, 1)
    # uzun siyah saç arkada ve yanlarda
    for j in range(2, 8):
        s.satir("sapka", "arka", j, SIYAH)
    for yz in ("sag", "sol"):
        for j in range(2, 8):
            s.p("sapka", yz, 7 if yz == "sag" else 0, j, SIYAH, 2)
    # göğüste yeşil taş, kuşak
    s.p("govde", "on", 3, 2, YESIL, 1)
    s.p("govde", "on", 4, 2, YESIL, 1)
    s.satir("govde", "on", 7, MOR_A)
    s.satir("govde", "arka", 7, MOR_A)
    # kırık kanatlar: ceket katmanı arkası koyu mor tüyler
    for j in range(12):
        for i in range(8):
            if (i in (0, 7) and j < 10) or (i in (1, 6) and j < 7) or (i in (2, 5) and j < 4):
                s.p("ceket", "arka", i, j, MOR_K if j % 3 else MOR_A, 3)
    # uzun etek
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(10):
                s.satir(k, yz, j, MOR if j < 9 else MOR_A)
    return s.im


def buz_okcusu():
    s = Skin(24)
    MAVI, MAVI_K, KURK, KURK_K, BUZ = hex_("1a4a6a"), hex_("0e2a3a"), hex_("8a6a4a"), hex_("5a4028"), hex_("80d0ff")
    temel(s, hex_("e8c8a8"), hex_("1a1a22"), BEYAZ, hex_("3aa0e0"), MAVI, MAVI, hex_("5a4028"), hex_("2a3a48"), hex_("4a3020"))
    # yanakta buz deseni
    s.p("kafa", "on", 0, 5, BUZ, 1)
    s.p("kafa", "on", 7, 5, BUZ, 1)
    # kürk kenarlı kapüşon (şapka katmanı): üst/yan/arka koyu mavi, önde kürk çerçeve
    s.parca("sapka", MAVI_K, yuzler=("ust", "sag", "sol", "arka"))
    s.satir("sapka", "on", 0, KURK)
    s.sutun("sapka", "on", 0, KURK, 0, 7)
    s.sutun("sapka", "on", 7, KURK, 0, 7)
    for yz in ("sag", "sol"):
        s.sutun("sapka", yz, 7 if yz == "sag" else 0, KURK, 0, 8)
    # kürk yaka, kuşak, buz kristali tokası
    for yz in ("on", "arka", "sag", "sol"):
        s.satir("ceket", yz, 0, KURK)
        s.satir("ceket", yz, 1, KURK_K)
        s.satir("govde", yz, 8, KURK_K)
    s.p("govde", "on", 3, 8, BUZ, 1)
    s.p("govde", "on", 4, 8, BUZ, 1)
    # önde açık parka kenarları
    s.sutun("ceket", "on", 0, MAVI_K, 2, 12)
    s.sutun("ceket", "on", 7, MAVI_K, 2, 12)
    # sırtta sadak: kahve kayış + beyaz ok uçları
    for j in range(12):
        s.p("ceket", "arka", min(7, 1 + j // 2), j, KURK_K, 2)
    for i in (5, 6):
        for j in range(1, 8):
            s.p("ceket", "arka", i, j, hex_("6a4a2a"), 2)
        s.p("ceket", "arka", i, 0, BUZ, 1)
    # kollarda kürk manşet, deri eldiven
    for k in ("sag_kol_dis", "sol_kol_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 8, KURK)
    # kürk çizme konçları
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 8, KURK)
    return s.im


def alev_lordu():
    s = Skin(25)
    KARA, KARA_K, LAV, KOR = hex_("2a2220"), hex_("140e0c"), hex_("ff6a10"), hex_("ffd060")
    temel(s, KARA, KARA_K, hex_("ffd060"), hex_("ffffff"), KARA_K, KARA, KARA, KARA_K, hex_("0a0606"))
    # kor gözler, lav ağız, yüzde çatlaklar
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, KOR if i in (1, 6) else hex_("ffffff"), 0)
    for i in (2, 3, 4, 5):
        s.p("kafa", "on", i, 6, LAV, 1)
    for i, j in ((1, 2), (2, 3), (6, 2), (5, 5)):
        s.p("kafa", "on", i, j, LAV, 2)
    # alev taç (şapka katmanı üst ve kenarlar)
    for i in range(8):
        for j in range(8):
            if (i + j) % 3 == 0:
                s.p("sapka", "ust", i, j, LAV if (i * j) % 2 else KOR, 4)
    for yz in ("on", "sag", "sol", "arka"):
        for i in range(8):
            if i % 2 == 0:
                s.p("sapka", yz, i, 0, LAV, 4)
            else:
                s.p("sapka", yz, i, 0, KOR, 4)
                s.p("sapka", yz, i, 1, LAV, 4)
    # gövde/kollarda lav damarları
    import random as _r
    r = _r.Random(7)
    for parca in ("govde", "sag_kol", "sol_kol", "sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[parca][yz]
            i, j = r.randrange(w), 0
            while j < h:
                s.p(parca, yz, i, j, LAV if j % 3 else KOR, 3)
                i = max(0, min(w - 1, i + r.choice((-1, 0, 1))))
                j += 1
    # ellerde alev (kol dış katmanı ucu)
    for k in ("sag_kol_dis", "sol_kol_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 11, KOR)
            s.satir(k, yz, 10, LAV)
    return s.im


def derin_dalgic():
    s = Skin(26)
    BAKIR, BAKIR_K, CELIK, CELIK_K, YESIL = hex_("c87a3a"), hex_("6a3a14"), hex_("4a5660"), hex_("2a3238"), hex_("40e0a0")
    temel(s, BAKIR, BAKIR, hex_("20a070"), YESIL, CELIK, CELIK, CELIK_K, CELIK_K, hex_("1a1e22"))
    # bakır kask: ortada yuvarlak yeşil cam, çevresinde cıvatalar
    s.parca("kafa", BAKIR)
    for j in range(2, 7):
        for i in range(2, 6):
            s.p("kafa", "on", i, j, hex_("0a2a20"), 1)
    for j in range(3, 6):
        for i in range(3, 5):
            s.p("kafa", "on", i, j, YESIL if j == 4 else hex_("20a070"), 1)
    for i, j in ((1, 1), (6, 1), (1, 7), (6, 7), (0, 4), (7, 4)):
        s.p("kafa", "on", i, j, BAKIR_K, 1)
    for yz in ("sag", "sol"):
        for j in range(3, 6):
            for i in range(3, 5):
                s.p("kafa", yz, i, j, hex_("0a2a20"), 1)
    # kask yakası (ceket üstü) ve göğüste kurşun ağırlıklar
    for yz in ("on", "arka", "sag", "sol"):
        s.satir("ceket", yz, 0, BAKIR)
        s.satir("ceket", yz, 1, BAKIR_K)
    for i in (1, 2, 5, 6):
        s.p("govde", "on", i, 5, hex_("8a96a0"), 2)
    # sırtta hava tankı
    for j in range(2, 10):
        for i in (2, 3, 4, 5):
            s.p("ceket", "arka", i, j, BAKIR if i in (3, 4) else BAKIR_K, 3)
    # midye kabukları ve yosun
    for parca, yz, i, j in (("govde", "on", 6, 9), ("sag_kol", "on", 1, 3), ("sol_bacak", "sag", 2, 4), ("govde", "arka", 1, 10)):
        s.p(parca, yz, i, j, hex_("d8d0b0"), 2)
    for parca, yz, i in (("sag_bacak", "on", 1), ("sol_kol", "arka", 2), ("govde", "sag", 1)):
        for j in range(3, 8):
            s.p(parca, yz, i, j, hex_("2a8a4a"), 3)
    # ağır bakır eldiven ve botlar
    for k in ("sag_kol_dis", "sol_kol_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(9, 12):
                s.satir(k, yz, j, BAKIR if j < 11 else BAKIR_K)
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(9, 12):
                s.satir(k, yz, j, BAKIR_K if j == 9 else hex_("3a2a1a"))
    return s.im


def kurmali_bebek():
    s = Skin(28)
    PORSELEN, PIRINC, PIRINC_K, MAVI, SAC = hex_("f0e8e0"), hex_("d0a858"), hex_("6a4a1a"), hex_("50b8ff"), hex_("e8c070")
    temel(s, PORSELEN, SAC, BEYAZ, MAVI, PIRINC, PIRINC, PORSELEN, PIRINC_K, hex_("3a2a1a"))
    # küt kesim saç: alnı örten kakül (satır 0-2), yanlar uzun
    for j in range(3):
        s.satir("kafa", "on", j, SAC)
    for yz in ("sag", "sol"):
        for j in range(0, 7):
            s.satir("kafa", yz, j, SAC)
    for j in range(0, 7):
        s.satir("kafa", "arka", j, SAC)
    # iri parlak gözler (iki piksel iris), eklem çizgileri
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, MAVI if i in (2, 5) else BEYAZ, 1)
        s.p("kafa", "on", i, 5, MAVI if i in (2, 5) else BEYAZ, 1)
    s.p("kafa", "on", 1, 7, hex_("b8a898"), 1)
    s.p("kafa", "on", 6, 7, hex_("b8a898"), 1)
    # pirinç gövde: ortada mavi enerji çekirdeği, dişli çizgileri
    for i, j in ((3, 3), (4, 3), (3, 4), (4, 4)):
        s.p("govde", "on", i, j, MAVI, 2)
    for i in range(1, 7):
        s.p("govde", "on", i, 1, PIRINC_K, 2)
        s.p("govde", "on", i, 7, PIRINC_K, 2)
    # etek: koyu pirinç, eklemli kollar (porselen el, pirinç dirsek)
    for k in ("sag_bacak", "sol_bacak"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(0, 4):
                s.satir(k, yz, j, PIRINC)
            s.satir(k, yz, 4, PIRINC_K)
            for j in range(5, 9):
                s.satir(k, yz, j, PORSELEN)
    for k in ("sag_kol", "sol_kol"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 5, PIRINC_K)
            for j in range(6, 9):
                s.satir(k, yz, j, PORSELEN)
    # sırtta kurma anahtarı
    for i, j in ((3, 2), (4, 2), (2, 3), (5, 3), (3, 4), (4, 4), (3, 5), (4, 5)):
        s.p("ceket", "arka", i, j, PIRINC if j < 5 else PIRINC_K, 2)
    return s.im


def koca_yurek():
    s = Skin(29)
    TEN_P, BIYIK, KURK, DERI, MAVI = hex_("f0c0a0"), hex_("e8e0d0"), hex_("d8d0c0"), hex_("7a4a2a"), hex_("5a7a9a")
    temel(s, TEN_P, TEN_P, BEYAZ, hex_("3a2a1a"), MAVI, MAVI, TEN_P, DERI, hex_("3a2a1a"))
    # kel tepe, arkada beyaz örgü; kalın beyaz kaşlar, dev bıyık
    s.yuz("kafa", "ust", TEN_P)
    for j in range(0, 8):
        s.p("kafa", "arka", 3, j, BIYIK, 2)
        s.p("kafa", "arka", 4, j, BIYIK, 2)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 3, BIYIK, 2)
    for i in range(0, 8):
        s.p("kafa", "on", i, 6, BIYIK, 2)
    for i in (0, 1, 6, 7):
        s.p("kafa", "on", i, 7, BIYIK, 2)
    s.p("kafa", "on", 3, 5, hex_("e0a080"), 1)
    s.p("kafa", "on", 4, 5, hex_("e0a080"), 1)
    s.p("kafa", "on", 1, 5, hex_("f09080"), 1)
    s.p("kafa", "on", 6, 5, hex_("f09080"), 1)
    # bıyık uçları yanlara taşar (şapka katmanında)
    s.p("sapka", "on", 0, 6, BIYIK, 2)
    s.p("sapka", "on", 7, 6, BIYIK, 2)
    # kürklü yaka ve omuzlar, göğüste çapraz deri kayış
    for yz in ("on", "arka", "sag", "sol"):
        s.satir("ceket", yz, 0, KURK)
        s.satir("ceket", yz, 1, KURK)
    for k in ("sag_kol_dis", "sol_kol_dis"):
        s.yuz(k, "ust", KURK)
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 0, KURK)
            s.satir(k, yz, 1, KURK)
    for j in range(2, 12):
        i = min(7, max(0, j - 3))
        s.p("govde", "on", i, j, DERI, 2)
    s.satir("govde", "on", 9, DERI)
    # kocaman eller (ten), ayaklarda kürklü çizme
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 8, KURK)
    # sırtta kapı kalkanı (ceket arkası)
    for j in range(2, 12):
        for i in range(0, 8):
            s.p("ceket", "arka", i, j, hex_("8a6a48") if 0 < i < 7 and 2 < j < 11 else hex_("3a2a1a"), 3)
    for i, j in ((3, 5), (4, 5), (2, 6), (5, 6), (2, 7), (5, 7), (3, 8), (4, 8)):
        s.p("ceket", "arka", i, j, KURK, 2)
    return s.im


# --- Parti 12 ---------------------------------------------------------------------------------------------------------------

def kum_bilgesi():
    """Yaşlı çöl bilgesi: kum rengi kukuletalı cüppe, uzun beyaz sakal, alında altın bant + mor taş, mor parlayan gözler."""
    s = Skin(36)
    TEN_K, CUPPE, CUPPE_K, ALTIN, SAKAL, MOR = hex_("a8784a"), hex_("c8a060"), hex_("8a6a38"), hex_("e8c070"), hex_("f0ece0"), hex_("c8a0ff")
    temel(s, TEN_K, SAKAL, MOR, MOR, CUPPE, CUPPE, TEN_K, CUPPE_K, hex_("5a3a18"))
    # kukuleta (şapka katmanı): üst, yanlar, arka; önde yüzün çevresi
    for yz in ("ust", "sag", "sol", "arka"):
        s.yuz("sapka", yz, CUPPE_K, 5)
    for j in range(0, 2):
        s.satir("sapka", "on", j, CUPPE_K)
    for j in range(2, 8):
        s.p("sapka", "on", 0, j, CUPPE_K)
        s.p("sapka", "on", 7, j, CUPPE_K)
    # alında altın bant, ortada mor taş
    for i in range(1, 7):
        s.p("kafa", "on", i, 2, ALTIN, 2)
    s.p("kafa", "on", 3, 2, hex_("9a5cff"), 1)
    s.p("kafa", "on", 4, 2, hex_("9a5cff"), 1)
    # kalın beyaz kaşlar, mor gözler, uzun sakal (yüzün alt yarısı + ceket önüne iner)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 3, SAKAL, 2)
    for j in range(5, 8):
        for i in range(1, 7):
            s.p("kafa", "on", i, j, SAKAL, 3)
    for j in range(0, 6):
        for i in range(2, 6):
            s.p("ceket", "on", i, j, SAKAL, 3)
    for j in range(6, 8):
        s.p("ceket", "on", 3, j, SAKAL, 3)
        s.p("ceket", "on", 4, j, SAKAL, 3)
    # cüppe kenarlarında altın işleme, belde altın kemer
    for yz in ("on", "arka", "sag", "sol"):
        s.satir("govde", yz, 7, ALTIN)
    for k in ("sag_kol_dis", "sol_kol_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 8, ALTIN)
    # cüppenin eteği bacaklara iner
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(0, 9):
                s.satir(k, yz, j, CUPPE, doku=5)
    return s.im


def doymaz_canavar():
    """Arduvaz derili, kemik dikenli mağara canavarı: dört kehribar göz, göğse kadar açılan ağız."""
    s = Skin(37)
    DERI, DERI_K, KEMIK, KEHRIBAR, AGIZ = hex_("4a4a62"), hex_("2e2e40"), hex_("ece4d4"), hex_("ffb040"), hex_("5a1020")
    temel(s, DERI, DERI_K, KEHRIBAR, KEHRIBAR, DERI, DERI, DERI_K, DERI_K, hex_("1a1a26"))
    # dört göz (satır 2 ve 3), ağız yüzün altını kaplar
    for i in range(0, 8):
        s.p("kafa", "on", i, 4, DERI, 4)
    for i, j in ((1, 2), (6, 2), (2, 3), (5, 3)):
        s.p("kafa", "on", i, j, KEHRIBAR, 1)
    for j in range(5, 8):
        for i in range(0, 8):
            s.p("kafa", "on", i, j, AGIZ if j > 5 else hex_("1a0610"), 3)
    for i in (0, 2, 4, 6):
        s.p("kafa", "on", i, 5, KEMIK, 1)
    for i in (1, 3, 5, 7):
        s.p("kafa", "on", i, 7, KEMIK, 1)
    # göğüste ikinci ağız (gövde ön ortası)
    for j in range(2, 9):
        for i in range(1, 7):
            s.p("govde", "on", i, j, AGIZ if 2 < j < 8 else hex_("1a0610"), 3)
    for i in (1, 3, 5):
        s.p("govde", "on", i, 3, KEMIK, 1)
        s.p("govde", "on", i + 1, 7, KEMIK, 1)
    # sırtta ve başta kemik dikenler (dış katman)
    for j in range(0, 12, 2):
        s.p("ceket", "arka", 3, j, KEMIK, 2)
        s.p("ceket", "arka", 4, j + 1, KEMIK, 2)
    for i in (1, 3, 4, 6):
        s.p("sapka", "ust", i, 2 + (i % 2), KEMIK, 2)
        s.p("sapka", "arka", i, 0, KEMIK, 2)
    for k in ("sag_kol_dis", "sol_kol_dis"):
        s.p(k, "sag" if k.startswith("sag") else "sol", 2, 1, KEMIK, 2)
        s.p(k, "arka", 1, 2, KEMIK, 2)
    # pençeler
    for k in ("sag_kol", "sol_kol"):
        s.satir(k, "on", 11, KEMIK)
    return s.im


def deli_hekim():
    """İri, kel, solgun zeytin tenli kaçık hekim: lekeli beyaz önlük, tek camı büyük gözlük, sırtta yeşil iksir tüpleri."""
    s = Skin(38)
    TEN_Z, ONLUK, LEKE, YESIL, KAYIS = hex_("a8b08a"), hex_("e0ddd0"), hex_("8a9a50"), hex_("70e040"), hex_("5a3a28")
    temel(s, TEN_Z, TEN_Z, hex_("d0ffd0"), hex_("1a1a1a"), ONLUK, ONLUK, TEN_Z, hex_("4a4a5a"), hex_("2a2a2a"))
    # kel kafa, alında dikiş
    s.yuz("kafa", "ust", TEN_Z)
    s.yuz("kafa", "arka", TEN_Z)
    for i in range(1, 6):
        s.p("kafa", "on", i, 1, hex_("5a3a3a") if i % 2 else TEN_Z, 1)
    # gözlük: sol cam büyük
    for i, j in ((0, 3), (1, 3), (2, 3), (3, 3), (0, 4), (3, 4), (0, 5), (1, 5), (2, 5), (3, 5)):
        s.p("kafa", "on", i, j, hex_("3a3a2a"), 1)
    for i, j in ((1, 4), (2, 4)):
        s.p("kafa", "on", i, j, hex_("d0ffd0"), 1)
    s.p("kafa", "on", 2, 4, hex_("1a1a1a"), 1)
    for i in (5, 6):
        s.p("kafa", "on", i, 3, hex_("3a3a2a"), 1)
    # sırıtan dişler
    for i in range(2, 7):
        s.p("kafa", "on", i, 6, hex_("f0e8c0") if i % 2 else hex_("2a1a1a"), 1)
    # önlükte lekeler, çapraz deri kayış
    for i, j in ((1, 3), (6, 6), (2, 9), (5, 10)):
        s.p("govde", "on", i, j, LEKE, 2)
    for k in range(0, 8):
        s.p("ceket", "on", k, min(11, 2 + k), KAYIS, 2)
    # sırtta iki yeşil iksir tüpü
    for i in (1, 5):
        for j in range(1, 9):
            s.p("ceket", "arka", i, j, YESIL if 1 < j < 8 else hex_("c0ffa0"), 3)
            s.p("ceket", "arka", i + 1, j, YESIL if 1 < j < 8 else hex_("c0ffa0"), 3)
    # lastik eldivenler
    for k in ("sag_kol", "sol_kol"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(8, 12):
                s.satir(k, yz, j, hex_("4a8a3a"))
    return s.im


def parti12_skinleri():
    return {"kum_bilgesi": kum_bilgesi(), "doymaz_canavar": doymaz_canavar(), "deli_hekim": deli_hekim()}
# --- Parti 15 ---------------------------------------------------------------------------------------------------------

def korsan_kralice():
    s = Skin(45)
    BORDO, BORDO_K, ALTIN, SAC, KARA, PEMBE = hex_("8a1830"), hex_("5a0c1c"), hex_("f0c050"), hex_("7a2a18"), hex_("1a1018"), hex_("ff6aa0")
    temel(s, hex_("f2c8a8"), SAC, BEYAZ, hex_("3a8a5a"), BORDO, BORDO, hex_("2a1a1a"), hex_("2a1a20"), KARA)
    # kırmızı dudak, uzun dalgalı saç omuzlara (şapka katmanı arkası ve yanları)
    s.p("kafa", "on", 3, 6, hex_("c01830"), 1)
    s.p("kafa", "on", 4, 6, hex_("c01830"), 1)
    for yz in ("sag", "sol", "arka"):
        for j in range(3, 8):
            s.satir("sapka", yz, j, SAC, 0, 8 if yz == "arka" else 3)
    # siyah üç köşeli kaptan şapkası: altın şerit, pembe tüy
    s.yuz("sapka", "ust", KARA)
    for yz in ("on", "sag", "sol", "arka"):
        s.satir("sapka", yz, 0, KARA)
        s.satir("sapka", yz, 1, ALTIN)
    s.p("sapka", "sol", 2, 0, PEMBE, 1)
    s.p("sapka", "sol", 3, 0, PEMBE, 1)
    s.p("sapka", "ust", 6, 1, PEMBE, 1)
    # beyaz bluz yakası, altın düğmeli bordo ceket, kemer ve iki tabanca kılıfı
    for i in (3, 4):
        for j in range(0, 4):
            s.p("govde", "on", i, j, hex_("f4e8e0"), 2)
    for j in (5, 7):
        s.p("govde", "on", 2, j, ALTIN, 1)
        s.p("govde", "on", 5, j, ALTIN, 1)
    s.satir("govde", "on", 9, hex_("3a2018"))
    s.satir("govde", "arka", 9, hex_("3a2018"))
    s.p("govde", "on", 1, 10, hex_("4a4a52"), 1)
    s.p("govde", "on", 6, 10, hex_("4a4a52"), 1)
    # ceket eteği arkada uzun (ceket katmanı), altın apolet
    for j in range(8, 12):
        s.satir("ceket", "arka", j, BORDO_K)
        s.satir("ceket", "sag", j, BORDO_K)
        s.satir("ceket", "sol", j, BORDO_K)
    for k in ("sag_kol_dis", "sol_kol_dis"):
        s.yuz(k, "ust", ALTIN)
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 0, ALTIN)
    # dizden yüksek çizmeler
    for k in ("sag_bacak", "sol_bacak"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(5, 12):
                s.satir(k, yz, j, KARA)
            s.satir(k, yz, 5, ALTIN)
    return s.im


def minik_topcu():
    s = Skin(46)
    TEN_T, ZEYTIN, ZEYTIN_K, DERI, TURUNCU, PIRINC = hex_("f0b890"), hex_("5a6a30"), hex_("3a4a1a"), hex_("8a5a30"), hex_("ff8a30"), hex_("e0b050")
    temel(s, TEN_T, TURUNCU, BEYAZ, hex_("3aa060"), ZEYTIN, ZEYTIN, TEN_T, ZEYTIN_K, hex_("4a2a10"))
    # çiller, sırıtış
    s.p("kafa", "on", 1, 5, hex_("c07a50"), 1)
    s.p("kafa", "on", 6, 5, hex_("c07a50"), 1)
    for i in (2, 3, 4, 5):
        s.p("kafa", "on", i, 6, hex_("8a3a2a"), 1)
    # deri pilot başlığı, alında mavi camlı gözlük, yanlarda kulak (şapka katmanı)
    s.yuz("sapka", "ust", DERI)
    for yz in ("sag", "sol", "arka"):
        for j in range(0, 3):
            s.satir("sapka", yz, j, DERI)
    s.satir("sapka", "on", 0, DERI)
    for i in range(8):
        s.p("sapka", "on", i, 1, PIRINC if i in (0, 3, 4, 7) else hex_("80d0ff"), 1)
    for yz in ("sag", "sol"):
        s.p("sapka", yz, 3, 4, TEN_T, 2)
        s.p("sapka", yz, 4, 4, TEN_T, 2)
        s.p("sapka", yz, 4, 3, TEN_T, 2)
    # tulum: pirinç tokalı askılar, kemer
    for j in range(0, 6):
        s.p("govde", "on", 1, j, hex_("4a3a20"), 1)
        s.p("govde", "on", 6, j, hex_("4a3a20"), 1)
    s.p("govde", "on", 1, 4, PIRINC, 1)
    s.p("govde", "on", 6, 4, PIRINC, 1)
    s.satir("govde", "on", 7, DERI)
    s.satir("govde", "arka", 7, DERI)
    # sırtta pirinç top namlusu (ceket arkası)
    for j in range(0, 12):
        for i in (2, 3, 4, 5):
            s.p("ceket", "arka", i, j, PIRINC if i in (3, 4) else hex_("7a5a20"), 3)
    for i in (2, 3, 4, 5):
        s.p("ceket", "arka", i, 0, hex_("201810"), 1)
    # turuncu eldivenler
    for k in ("sag_kol", "sol_kol"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 8, TURUNCU)
    return s.im


def cifte_tabanca():
    s = Skin(47)
    TEN_K, PALTO, PALTO_A, KARA, GUMUS, ISIK = hex_("7a4a30"), hex_("2a3040"), hex_("3a4458"), hex_("141010"), hex_("c8d0e0"), hex_("fff4c8")
    temel(s, TEN_K, KARA, BEYAZ, hex_("3a2a1a"), hex_("1a1e28"), PALTO, TEN_K, hex_("1a1e28"), KARA)
    # keçi sakal
    for i in (3, 4):
        s.p("kafa", "on", i, 6, KARA, 1)
        s.p("kafa", "on", i, 7, KARA, 1)
    s.p("kafa", "on", 2, 6, KARA, 1)
    s.p("kafa", "on", 5, 6, KARA, 1)
    # uzun palto (ceket katmanı): yüksek yaka, önü açık, arkası diz altına
    for yz in ("sag", "sol", "arka"):
        for j in range(0, 12):
            s.satir("ceket", yz, j, PALTO)
    for j in range(0, 12):
        s.p("ceket", "on", 0, j, PALTO_A, 2)
        s.p("ceket", "on", 1, j, PALTO, 2)
        s.p("ceket", "on", 6, j, PALTO, 2)
        s.p("ceket", "on", 7, j, PALTO_A, 2)
    s.satir("ceket", "on", 0, PALTO_A)
    s.satir("ceket", "arka", 0, PALTO_A)
    # içte koyu yelek, gümüş tokalar, ışıklı kolye
    for j in (2, 5, 8):
        s.p("govde", "on", 3, j, GUMUS, 1)
        s.p("govde", "on", 4, j, GUMUS, 1)
    s.p("govde", "on", 3, 1, ISIK, 1)
    s.p("govde", "on", 4, 1, ISIK, 1)
    # kollarda palto kolu (dış katman), ellerde gümüş-ışık tabanca kabzası
    for k in ("sag_kol_dis", "sol_kol_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(0, 8):
                s.satir(k, yz, j, PALTO)
            s.satir(k, yz, 8, PALTO_A)
    for k in ("sag_kol", "sol_kol"):
        s.yuz(k, "alt", GUMUS)
        s.p(k, "on", 1, 11, ISIK, 1)
        s.p(k, "on", 2, 11, ISIK, 1)
    # paltonun eteği bacaklarda (bacak dış katmanı üst kısım)
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        for yz in ("sag", "sol", "arka"):
            for j in range(0, 5):
                s.satir(k, yz, j, PALTO)
    return s.im


def parti15_skinleri():
    return {"korsan_kralice": korsan_kralice(), "minik_topcu": minik_topcu(), "cifte_tabanca": cifte_tabanca()}




# ===========================================================================
# Parti 16: Buhar Golemi, Demir Boynuz, Sis Nişancısı, Nehir Oburu
# ===========================================================================
def buhar_golemi():
    s = Skin(48)
    PIRINC, PIRINC_K, KAZAN, DEMIR, SARI = hex_("d8a040"), hex_("6a4410"), hex_("a07030"), hex_("6a6a70"), hex_("fff080")
    temel(s, PIRINC, PIRINC, hex_("2a1a08"), SARI, KAZAN, PIRINC, DEMIR, DEMIR, hex_("3a3a40"))
    # kutu kafa: perçinli kenar, iki yuvarlak sarı göz, ızgara ağız
    s.yuz("kafa", "ust", hex_("e8c070"))
    for i in range(8):
        s.p("kafa", "on", i, 0, PIRINC_K, 2)
        s.p("kafa", "on", i, 7, PIRINC_K, 2)
    for j in range(8):
        s.p("kafa", "on", 0, j, PIRINC_K, 2)
        s.p("kafa", "on", 7, j, PIRINC_K, 2)
    for i in range(1, 7):
        s.p("kafa", "on", i, 3, PIRINC, 3)
    for i, c in ((1, hex_("2a1a08")), (2, SARI), (5, SARI), (6, hex_("2a1a08"))):
        s.p("kafa", "on", i, 4, c, 1)
    for i in range(2, 6):
        s.p("kafa", "on", i, 6, hex_("2a1a08") if i % 2 else PIRINC_K, 1)
    # kafada baca (şapka katmanı)
    for j in range(0, 3):
        s.p("sapka", "on", 5, j, DEMIR, 2)
        s.p("sapka", "on", 6, j, DEMIR, 2)
    s.p("sapka", "ust", 5, 2, hex_("303034"), 1)
    s.p("sapka", "ust", 6, 2, hex_("303034"), 1)
    # kazan göğüs: ortada basınç göstergesi, perçin sıraları
    for j in (0, 11):
        s.satir("govde", "on", j, PIRINC_K)
    for i, j in ((3, 4), (4, 4), (2, 5), (5, 5), (2, 6), (5, 6), (3, 7), (4, 7)):
        s.p("govde", "on", i, j, hex_("f0e8d0"), 2)
    s.p("govde", "on", 4, 5, hex_("e04030"), 1)
    s.p("govde", "on", 3, 6, hex_("202020"), 1)
    for i in (1, 6):
        for j in range(2, 10, 2):
            s.p("govde", "on", i, j, hex_("f0d090"), 1)
    # pistonlu kollar: dirsekte demir halka, kocaman pirinç yumruklar
    for k in ("sag_kol", "sol_kol"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 5, DEMIR)
            for j in range(8, 12):
                s.satir(k, yz, j, hex_("e8b050"))
        s.yuz(k, "alt", hex_("e8b050"))
    for k in ("sag_kol_dis", "sol_kol_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(8, 12):
                s.satir(k, yz, j, hex_("c89030"))
    # sırtta buhar kazanı (ceket arkası)
    for j in range(1, 11):
        for i in range(1, 7):
            s.p("ceket", "arka", i, j, KAZAN if 1 < i < 6 else PIRINC_K, 3)
    for i in (2, 5):
        s.p("ceket", "arka", i, 0, DEMIR, 2)
    return s.im


def demir_boynuz():
    s = Skin(49)
    POST, POST_K, DEMIR, DEMIR_K, BOYNUZ = hex_("6a3a24"), hex_("3a1a0c"), hex_("9aa0a8"), hex_("3a3e44"), hex_("e8d8b8")
    temel(s, POST, POST_K, hex_("ffd060"), hex_("ffd060"), hex_("5a3020"), POST, POST_K, hex_("3a2418"), hex_("201008"))
    # boğa yüzü: geniş burun, burun halkası, sarı gözler
    for i in range(2, 6):
        s.p("kafa", "on", i, 5, hex_("9a6a54"), 2)
        s.p("kafa", "on", i, 6, hex_("9a6a54"), 2)
    s.p("kafa", "on", 2, 6, hex_("200a04"), 1)
    s.p("kafa", "on", 5, 6, hex_("200a04"), 1)
    for i in (3, 4):
        s.p("kafa", "on", i, 7, DEMIR, 1)
    s.p("kafa", "on", 3, 1, DEMIR, 1)
    s.p("kafa", "on", 4, 1, DEMIR, 1)
    # boynuzlar (şapka katmanının yanlarında, ucu demir)
    for yz, i0 in (("sag", 0), ("sol", 0)):
        for i in range(0, 4):
            s.p("sapka", yz, i0 + i, 1, BOYNUZ, 2)
        s.p("sapka", yz, 4, 0, DEMIR, 1)
        s.p("sapka", yz, 5, 0, DEMIR, 1)
    for i in (0, 7):
        s.p("sapka", "on", i, 1, BOYNUZ, 2)
        s.p("sapka", "on", i, 0, DEMIR, 1)
    # demir omuzluklar ve göğüste kırık zincir
    for k in ("sag_kol_dis", "sol_kol_dis"):
        s.yuz(k, "ust", DEMIR)
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(0, 3):
                s.satir(k, yz, j, DEMIR if j < 2 else DEMIR_K)
    for i, j in ((1, 3), (2, 4), (3, 5), (5, 5), (6, 4)):
        s.p("govde", "on", i, j, DEMIR, 2)
    s.satir("govde", "on", 9, hex_("2a140a"))
    # bileklerde kırık prangalar, toynak ayaklar
    for k in ("sag_kol", "sol_kol"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 8, DEMIR)
    for k in ("sag_bacak", "sol_bacak"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(10, 12):
                s.satir(k, yz, j, hex_("2a2a2a"))
    # sırtta kuyruk püskülü
    for j in range(8, 12):
        s.p("ceket", "arka", 3, j, POST_K, 2)
        s.p("ceket", "arka", 4, j, POST_K, 2)
    return s.im


def sis_nisancisi():
    s = Skin(50)
    PELERIN, PELERIN_K, ALTIN, YESIL, TEN_K = hex_("1c3a30"), hex_("0a1a14"), hex_("f0c860"), hex_("80ffc0"), hex_("c89a7a")
    temel(s, TEN_K, hex_("1a1a1a"), hex_("0a1a14"), YESIL, PELERIN, PELERIN, hex_("2a2a2a"), hex_("1a2a24"), hex_("3a2a1a"))
    # parlayan yeşil gözler, alında altın bant
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, YESIL if i in (2, 5) else hex_("0a1a14"), 1)
    for i in range(1, 7):
        s.p("kafa", "on", i, 2, ALTIN, 2)
    s.p("kafa", "on", 3, 1, ALTIN, 1)
    s.p("kafa", "on", 4, 1, ALTIN, 1)
    # kapüşon (şapka katmanı): yüzü çerçeveler
    s.parca("sapka", PELERIN, yuzler=("ust", "sag", "sol", "arka"))
    s.satir("sapka", "on", 0, PELERIN)
    s.sutun("sapka", "on", 0, PELERIN, 0, 8)
    s.sutun("sapka", "on", 7, PELERIN, 0, 8)
    # pelerin (ceket): altın toka, kenarda sis yeşili desen
    for yz in ("arka", "sag", "sol"):
        for j in range(0, 12):
            s.satir("ceket", yz, j, PELERIN_K)
    for j in range(0, 12):
        s.p("ceket", "on", 0, j, PELERIN_K, 2)
        s.p("ceket", "on", 7, j, PELERIN_K, 2)
    for j in range(2, 12, 3):
        s.p("ceket", "arka", 2, j, YESIL, 2)
        s.p("ceket", "arka", 5, j + 1, YESIL, 2)
    s.p("govde", "on", 3, 1, ALTIN, 1)
    s.p("govde", "on", 4, 1, ALTIN, 1)
    s.satir("govde", "on", 7, ALTIN)
    # sağ kolda kalıntı topu kılıfı (koyu metal + altın şerit)
    for yz in ("sag", "on", "sol", "arka"):
        for j in range(2, 12):
            s.satir("sag_kol_dis", yz, j, hex_("2a2a2a") if j % 4 else ALTIN)
    s.yuz("sag_kol_dis", "alt", hex_("0a0a0a"))
    return s.im


def nehir_oburu():
    s = Skin(51)
    TEN, TEN_K, KARIN, YOSUN, SAZ = hex_("5a7a4a"), hex_("2a3a20"), hex_("a0b080"), hex_("4a8a3a"), hex_("c8a860")
    temel(s, TEN, TEN, hex_("e8e090"), hex_("101010"), hex_("3a5030"), TEN, TEN_K, hex_("3a5030"), TEN_K)
    # geniş ağız (satır 6 boydan boya), çıkık gözler, yosun bıyık
    for i in range(0, 8):
        s.p("kafa", "on", i, 6, hex_("2a1a10"), 1)
        s.p("kafa", "on", i, 7, KARIN, 2)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 3, hex_("e8e090"), 1)
    s.p("kafa", "on", 3, 7, hex_("f080a0"), 1)
    s.p("kafa", "on", 4, 7, hex_("f080a0"), 1)
    for i, j in ((0, 7), (7, 7)):
        s.p("sapka", "on", i, j, YOSUN, 2)
    # geniş kenarlı sazdan şapka (şapka katmanı üstü ve üst satırı)
    s.yuz("sapka", "ust", SAZ)
    for yz in ("on", "arka", "sag", "sol"):
        s.satir("sapka", yz, 0, SAZ)
        s.satir("sapka", yz, 1, hex_("a03030"))
    # yeşil-sarı karın, sırtta yosun lekeleri
    for j in range(2, 12):
        for i in range(2, 6):
            s.p("govde", "on", i, j, KARIN, 3)
    for i, j in ((1, 2), (5, 4), (2, 7), (6, 9), (3, 10)):
        s.p("govde", "arka", i, j, YOSUN, 2)
    # yelek (ceket) kenarları ve düğmeler
    for j in range(0, 12):
        s.p("ceket", "on", 0, j, hex_("6a3a2a"), 2)
        s.p("ceket", "on", 1, j, hex_("6a3a2a"), 2)
        s.p("ceket", "on", 6, j, hex_("6a3a2a"), 2)
        s.p("ceket", "on", 7, j, hex_("6a3a2a"), 2)
    for j in (3, 6, 9):
        s.p("ceket", "on", 1, j, hex_("f0d060"), 1)
    # perde ayaklar
    for k in ("sag_bacak", "sol_bacak"):
        s.yuz(k, "alt", hex_("7a9a5a"))
    return s.im


PARTI16_SKIN = {"buhar_golemi": buhar_golemi, "demir_boynuz": demir_boynuz, "sis_nisancisi": sis_nisancisi,
                "nehir_oburu": nehir_oburu}


def main():
    os.makedirs(KLASOR, exist_ok=True)
    skinler = {
        "gece_avcisi": gece_avcisi(), "gunes_muhafizi": gunes_muhafizi(), "kara_buyucu": kara_buyucu(),
        "isik_buyucusu": isik_buyucusu(), "ruzgar_kilici": ruzgar_kilici(), "kasif": kasif(),
        "zincir_bekcisi": zincir_bekcisi(), "tilki_buyucu": tilki_buyucu(), "yildiz_sifacisi": yildiz_sifacisi(),
        "tas_dev": tas_dev(), "roketci": roketci(), "kilic_ustasi": kilic_ustasi(),
        "hancer_dansci": hancer_dansci(), "lanetli_mumya": lanetli_mumya(),
        "golge_ustasi": golge_ustasi(), "kurt_avci": kurt_avci(),
        "peri_cadisi": peri_cadisi(),
        "serif_nisanci": serif_nisanci(), "kor_kesis": kor_kesis(), "kor_kiz": kor_kiz(), "kara_melek": kara_melek(),
        "buz_okcusu": buz_okcusu(), "alev_lordu": alev_lordu(), "derin_dalgic": derin_dalgic(),
        "kurmali_bebek": kurmali_bebek(), "koca_yurek": koca_yurek(),
        **{ad: f() for ad, f in PARTI14_SKINLER.items()},  # Parti 14
        # Parti 13
        "bulut_maymunu": bulut_maymunu(), "firtina_ayisi": firtina_ayisi(),
    }
    skinler.update(parti11_skinleri())  # Parti 11 (dosya sonunda)
    skinler.update(parti12_skinleri())  # Parti 12
    skinler.update(parti15_skinleri())  # Parti 15
    skinler.update({ad: f() for ad, f in PARTI16_SKIN.items()})  # Parti 16
    skinler.update({ad: f() for ad, f in PARTI10_SKINLER.items()})  # Parti 10
    # Parti 17+: şampiyon başına ayrı dosya araclar/skin/<id>.py (skin() → resim); bu betiğe ekleme yapma
    import parcalar
    skinler.update({ad: m.skin() for ad, m in parcalar.ek_moduller("skin")})
    for ad, im in skinler.items():
        im.save(os.path.join(KLASOR, ad + ".png"))
    on = Image.new("RGBA", (len(skinler) * 136, 136), (40, 40, 48, 255))
    for i, im in enumerate(skinler.values()):
        on.alpha_composite(im.resize((128, 128), Image.NEAREST), (i * 136 + 4, 4))
    yol = os.path.join(os.path.dirname(__file__), "skin_onizleme.png")
    on.save(yol)
    print("tamam:", yol)


# ---------------------------------------------------------------------------
# Parti 14
# ---------------------------------------------------------------------------
def fitil_cini():
    s = Skin(1401)
    YESIL, DERI, KIZIL, TURUNCU, BOMBA, KAYIS = hex_("9ac070"), hex_("6a4a2a"), hex_("c02818"), hex_("ff8a30"), hex_("2a2a34"), hex_("c0a070")
    temel(s, YESIL, TURUNCU, BEYAZ, hex_("2a1a0a"), DERI, DERI, YESIL, hex_("4a3a2a"), hex_("2a1a0a"))
    # kızıl bandana (kafa üstü ve alın), arkada uçları
    s.yuz("kafa", "ust", KIZIL)
    for yz in ("on", "sag", "sol", "arka"):
        s.satir("kafa", yz, 1, KIZIL)
        s.satir("kafa", yz, 2, KIZIL)
    for j in (3, 4, 5):
        s.p("sapka", "arka", 6, j, KIZIL, 2)
        s.p("sapka", "arka", 7, j + 1, KIZIL, 2)
    # kavrulmuş turuncu saç uçları (şapka katmanı ön üst)
    for i in (0, 2, 4, 6):
        s.p("sapka", "on", i, 0, TURUNCU, 2)
    # iri gözler, is lekesi, geniş sırıtış
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, BEYAZ, 1)
    s.p("kafa", "on", 2, 4, hex_("2a1a0a"), 0)
    s.p("kafa", "on", 5, 4, hex_("2a1a0a"), 0)
    s.p("kafa", "on", 1, 5, hex_("5a6a40"), 2)
    for i in range(2, 6):
        s.p("kafa", "on", i, 6, hex_("3a1a0a"), 1)
    # sivri kulaklar (şapka katmanı yanlar)
    s.p("sapka", "sag", 3, 3, YESIL, 2)
    s.p("sapka", "sag", 4, 4, YESIL, 2)
    s.p("sapka", "sol", 4, 3, YESIL, 2)
    s.p("sapka", "sol", 3, 4, YESIL, 2)
    # göğüste çapraz kayış ve üç bomba
    for j in range(1, 12):
        s.p("govde", "on", min(7, j - 1), j, KAYIS, 2)
    for i, j in ((1, 6), (3, 8), (5, 10)):
        s.p("ceket", "on", i, j, BOMBA, 2)
        s.p("ceket", "on", i + 1, j, BOMBA, 2)
    s.p("ceket", "on", 2, 5, TURUNCU, 1)
    # sırtta çanta
    for j in range(2, 10):
        s.satir("ceket", "arka", j, hex_("8a5a2a"), 1, 7)
    s.satir("ceket", "arka", 2, KAYIS, 1, 7)
    return s.im


def agit_hortlagi():
    s = Skin(1402)
    SOLUK, KUKULETA, KUKULETA_K, YESIL, MOR, KEMIK = hex_("c8d4cc"), hex_("204a48"), hex_("0a2020"), hex_("60ff90"), hex_("6a3aa0"), hex_("e8e0d0")
    temel(s, SOLUK, KUKULETA, hex_("0a1a10"), YESIL, KUKULETA, KUKULETA, SOLUK, KUKULETA_K, hex_("081010"))
    # kukuleta (şapka katmanı): yanlar, üst, arka ve alın kenarı
    s.yuz("sapka", "ust", KUKULETA)
    s.yuz("sapka", "arka", KUKULETA)
    for yz in ("sag", "sol"):
        s.yuz("sapka", yz, KUKULETA)
    s.satir("sapka", "on", 0, KUKULETA)
    s.satir("sapka", "on", 1, KUKULETA_K)
    for j in range(2, 8):
        s.p("sapka", "on", 0, j, KUKULETA, 2)
        s.p("sapka", "on", 7, j, KUKULETA, 2)
    # parlayan yeşil göz çukurları, dikişli ağız
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, hex_("0a1a10") if i in (1, 6) else YESIL, 0)
    for i in range(2, 6):
        s.p("kafa", "on", i, 6, hex_("404a44"), 1)
    s.p("kafa", "on", 3, 5, hex_("404a44"), 1)
    s.p("kafa", "on", 4, 7, hex_("404a44"), 1)
    # cüppe: mor kenarlar, yeşil ruh düğmeleri, kemik kolye
    s.satir("govde", "on", 0, KEMIK)
    for i in (1, 3, 5):
        s.p("govde", "on", i + 1, 1, KEMIK, 2)
    for j in range(2, 12):
        s.p("govde", "on", 3, j, MOR, 2)
        s.p("govde", "on", 4, j, MOR, 2)
    for j in (4, 7, 10):
        s.p("ceket", "on", 3, j, YESIL, 1)
    # uzun yırtık etek
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(12):
                if j < 10 or (j + (1 if yz in ("on", "arka") else 0)) % 2 == 0:
                    s.satir(k, yz, j, KUKULETA if j < 9 else KUKULETA_K)
    # kemikli eller, kollarda yeşil sargı
    for k in ("sag_kol_dis", "sol_kol_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 8, YESIL)
    return s.im


def ak_melek():
    s = Skin(1403)
    TEN_A, SAC, BEYAZ_C, ALTIN, MAVI, GOK = hex_("f4d8c0"), hex_("e8ecf4"), hex_("f8f8ff"), hex_("ffd050"), hex_("80c8ff"), hex_("3a7ac8")
    temel(s, TEN_A, SAC, BEYAZ, GOK, BEYAZ_C, BEYAZ_C, TEN_A, BEYAZ_C, ALTIN)
    # uzun gümüş saç (şapka katmanı arka ve yanlar), alında altın yıldız
    for j in range(0, 8):
        s.satir("sapka", "arka", j, SAC)
    for yz in ("sag", "sol"):
        for j in range(2, 8):
            s.p("sapka", yz, 7 if yz == "sag" else 0, j, SAC, 2)
            s.p("sapka", yz, 6 if yz == "sag" else 1, j, SAC, 2)
    s.p("kafa", "on", 3, 2, ALTIN, 1)
    s.p("kafa", "on", 4, 2, ALTIN, 1)
    # hale: şapka katmanı üst kenarında altın halka
    x, y, w, h = PARCALAR["sapka"]["ust"]
    for i in range(8):
        for j in range(8):
            if i in (0, 7) or j in (0, 7):
                s.nokta(x + i, y + j, ALTIN, 2)
    # beyaz cüppe, gök mavisi şerit, altın kemer
    for j in range(12):
        s.p("govde", "on", 3, j, MAVI, 2)
        s.p("govde", "on", 4, j, MAVI, 2)
    s.satir("govde", "on", 6, ALTIN)
    s.satir("govde", "arka", 6, ALTIN)
    for k in ("sag_kol_dis", "sol_kol_dis"):
        s.yuz(k, "ust", ALTIN)
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 0, ALTIN)
            s.satir(k, yz, 8, MAVI)
    # sırtta beyaz kanatlar (ceket katmanı arkası)
    for j in range(12):
        for i in range(8):
            if (i in (0, 7) and j < 11) or (i in (1, 6) and 1 < j < 9) or (i in (2, 5) and 2 < j < 6):
                s.p("ceket", "arka", i, j, BEYAZ_C if j % 3 else hex_("c8d0e0"), 3)
    # uzun etek, altın kenar
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(10):
                s.satir(k, yz, j, BEYAZ_C if j < 9 else ALTIN)
    return s.im


PARTI14_SKINLER = {"fitil_cini": fitil_cini, "agit_hortlagi": agit_hortlagi, "ak_melek": ak_melek}



# ===========================================================================
# Parti 11 (33-35): Denge Bekçisi, Ölümsüz Komutan, Küçük Çekiç
# ===========================================================================
def denge_bekcisi():
    s = Skin(33)
    LACI, LACI_K, MOR, RUH, GRI = hex_("22285a"), hex_("10142e"), hex_("3a48c0"), hex_("9ab0ff"), hex_("5a6080")
    temel(s, TEN, hex_("1a1a2a"), hex_("c0e0ff"), hex_("3a60ff"), LACI, LACI, LACI_K, LACI_K, hex_("1a1a24"))
    # yüz maskesi: göz bandı dışında lacivert bez; alında mavi bant (şapka katmanı)
    for j in (5, 6, 7):
        s.satir("kafa", "on", j, LACI, doku=3)
    for yz in ("sag", "sol"):
        for j in range(3, 8):
            s.satir("kafa", yz, j, LACI, doku=3)
    for yz in ("on", "sag", "sol", "arka"):
        s.satir("sapka", yz, 2, MOR, doku=2)
    s.p("sapka", "arka", 3, 3, MOR, 2)
    s.p("sapka", "arka", 4, 3, MOR, 2)
    s.p("sapka", "arka", 3, 4, MOR, 2)
    # tepede topuz
    for i in (3, 4):
        s.p("sapka", "ust", i, 3, hex_("1a1a2a"), 2)
        s.p("sapka", "ust", i, 4, hex_("1a1a2a"), 2)
    # göğüste çapraz kuşak, gri omuzluklar, belde mor kuşak
    for j in range(0, 8):
        s.p("govde", "on", min(7, j), j, MOR, 2)
    s.satir("govde", "on", 8, MOR)
    s.satir("govde", "on", 9, hex_("2a2f6a"))
    for k in ("sag_kol_dis", "sol_kol_dis"):
        s.yuz(k, "ust", GRI)
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 0, GRI)
            s.satir(k, yz, 1, GRI)
            s.satir(k, yz, 8, MOR)
    # sırtta ruh kılıcının kını (ceket arkası, çapraz)
    for j in range(0, 12):
        i = max(0, min(7, 7 - j * 7 // 11))
        s.p("ceket", "arka", i, j, RUH, 2)
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 7, MOR)
    return s.im


def olumsuz_komutan():
    s = Skin(34)
    PAS, PAS_K, KEMIK, METAL, DERI = hex_("8a3a2a"), hex_("4a1a10"), hex_("e8dcc0"), hex_("6a5a50"), hex_("3a2a20")
    temel(s, hex_("8a9a80"), METAL, hex_("ff3020"), hex_("ff3020"), PAS, PAS, METAL, DERI, hex_("2a1a10"))
    # miğfer: bütün kafa metal, göz yarığında kızıl gözler, çatlak; şapka katmanında boynuzlar ve çene kafesi
    s.parca("kafa", METAL)
    s.satir("kafa", "on", 4, hex_("1a0806"))
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, hex_("ff3020"), 1)
    s.p("kafa", "on", 3, 1, hex_("2a1a10"), 1)
    s.p("kafa", "on", 3, 2, hex_("2a1a10"), 1)
    s.p("kafa", "on", 4, 3, hex_("2a1a10"), 1)
    for j in (6, 7):
        for i in range(1, 7):
            s.p("sapka", "on", i, j, hex_("8a8a90") if i % 2 else hex_("3a3a40"), 2)
    for yz, i in (("sag", 3), ("sol", 4)):
        s.p("sapka", yz, i, 0, KEMIK, 2)
        s.p("sapka", yz, i, 1, KEMIK, 2)
    s.p("sapka", "on", 0, 0, KEMIK, 2)
    s.p("sapka", "on", 7, 0, KEMIK, 2)
    # paslı göğüs zırhı, ortada yeşil ruh ışığı, kemik dikenli omuzluklar
    for j in range(0, 12):
        s.satir("govde", "on", j, PAS if j < 9 else PAS_K, doku=8)
    for i, j in ((3, 4), (4, 4), (3, 5), (4, 5)):
        s.p("govde", "on", i, j, hex_("60ff80"), 2)
    for k in ("sag_kol_dis", "sol_kol_dis"):
        s.yuz(k, "ust", PAS)
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 0, PAS)
            s.satir(k, yz, 1, PAS_K)
        s.p(k, "ust", 1, 1, KEMIK, 2)
        s.p(k, "ust", 2, 2, KEMIK, 2)
    # yırtık pelerin (ceket arkası) ve kemer
    for j in range(0, 12):
        for i in range(0, 8):
            if j < 10 or (i + j) % 3:
                s.p("ceket", "arka", i, j, hex_("4a1a14"), 6)
    s.satir("govde", "on", 9, DERI)
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        s.satir(k, "on", 4, METAL)
        s.satir(k, "on", 5, METAL)
    return s.im


def kucuk_cekic():
    s = Skin(35)
    MAVI, MAVI_K, GUMUS, ALTIN, SAC = hex_("3a70c0"), hex_("1a3a70"), hex_("c0c0d0"), hex_("ffd060"), hex_("ffe8a0")
    temel(s, hex_("f8d0b0"), SAC, BEYAZ, hex_("3a60c0"), MAVI, MAVI, hex_("8a8a98"), MAVI_K, hex_("3a2a1a"))
    # yanaklar ve altın taç bandı; iki uzun örgü (şapka katmanı yanlarda aşağı)
    s.p("kafa", "on", 1, 5, hex_("f8a0a0"), 1)
    s.p("kafa", "on", 6, 5, hex_("f8a0a0"), 1)
    for yz in ("on", "sag", "sol", "arka"):
        s.satir("sapka", yz, 1, ALTIN, doku=2)
    for yz in ("sag", "sol"):
        for j in range(2, 8):
            s.p("sapka", yz, 7 if yz == "sag" else 0, j, SAC, 3)
            s.p("sapka", yz, 6 if yz == "sag" else 1, j, SAC, 3)
    # göğüste gümüş zırh, ortada altın düğme
    for j in range(0, 7):
        for i in range(1, 7):
            s.p("govde", "on", i, j, GUMUS, 4)
    s.p("govde", "on", 3, 3, ALTIN, 2)
    s.p("govde", "on", 4, 3, ALTIN, 2)
    s.satir("govde", "on", 8, hex_("6a4020"))
    for k in ("sag_kol_dis", "sol_kol_dis"):
        s.yuz(k, "ust", GUMUS)
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 0, GUMUS)
            s.satir(k, yz, 1, GUMUS)
    # sırtta yuvarlak kalkan (ceket arkası)
    for j in range(1, 11):
        for i in range(0, 8):
            dx, dy = i - 3.5, j - 5.5
            r = (dx * dx + dy * dy) ** 0.5
            if r <= 4.2:
                s.p("ceket", "arka", i, j, ALTIN if r > 3.2 else (ALTIN if r < 1.2 else GUMUS), 3)
    for k in ("sag_bacak_dis", "sol_bacak_dis"):
        s.satir(k, "on", 4, GUMUS)
    return s.im


def parti11_skinleri():
    return {"denge_bekcisi": denge_bekcisi(), "olumsuz_komutan": olumsuz_komutan(), "kucuk_cekic": kucuk_cekic()}


if __name__ == "__main__":
    main()

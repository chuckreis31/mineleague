"""Ölümsüz Komutan skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/olumsuz_komutan.png). Eski skin
skinler.py → olumsuz_komutan()'da kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/olumsuz_komutan.py) miğfer, boynuz, göğüs zırhı, kemer, peştamal, pelerin, omuzluk ve kol / bacak
zırhını çizer; skin aradaki yüzeyleri boyar: miğferin içi karanlık, zırh altında paslı zincir örgü, ölü gri-yeşil ten
(dirseklerde dikiş, açık yaralarda yeşil ışık), demir eldiven, kara deri pantolon, demir çizme. Dış katmanlar boş.
"""
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("7e8a74")
TEN_K = hex_("5a6452")
ZINCIR = hex_("5a4e48")
ZINCIR_K = hex_("3a302c")
PAS = hex_("8a4028")
DEMIR = hex_("6a5a50")
DEMIR_K = hex_("3e342e")
DERI = hex_("3a2a20")
DIKIS = hex_("2a1a14")
RUH = hex_("6eff96")
KARANLIK = hex_("140c0a")


def dolgu(s, parca, fn, yuzler=("on", "arka", "sag", "sol")):
    for yz in yuzler:
        x, y, w, h = PARCALAR[parca][yz]
        for j in range(h):
            for i in range(w):
                c = fn(yz, i, j, w, h)
                if c is not None:
                    s.nokta(x + i, y + j, c, 3)


def skin():
    s = Skin(34)
    temel(s, KARANLIK, KARANLIK, hex_("ff3020"), hex_("ff3020"), ZINCIR, ZINCIR, DEMIR, DERI, DEMIR_K)
    s.parca("kafa", KARANLIK)
    for i in (2, 3, 5, 6):
        s.p("kafa", "on", i, 4, hex_("ff3020"), 1)
    # Gövde: zırhın altında paslı zincir örgü, kemer altı kara deri
    dolgu(s, "govde", lambda yz, i, j, w, h: ((ZINCIR if (i + j) % 2 else ZINCIR_K) if (i * 3 + j) % 7 else PAS) if j < 9 else DERI)
    s.yuz("govde", "ust", ZINCIR)
    # Kollar: üstte zincir yen, ölü gri-yeşil ön kol (dikiş, bir yarada yeşil ışık), demir eldiven
    for kol in ("sag_kol", "sol_kol"):
        def kol_fn(yz, i, j, w, h, kol=kol):
            if j < 4:
                return ZINCIR if (i + j) % 2 else ZINCIR_K
            if j < 9:
                if yz == "on" and j == 6:
                    return DIKIS if i % 2 == 0 else TEN_K
                if (kol, yz, i, j) == ("sag_kol", "sag", 2, 5):
                    return RUH
                return TEN if (i + j) % 3 else TEN_K
            return DEMIR if j < 11 else DEMIR_K
        dolgu(s, kol, kol_fn)
        s.yuz(kol, "ust", ZINCIR)
        s.yuz(kol, "alt", DEMIR_K)
    # Bacaklar: kara deri pantolon (yırtık, yer yer gri ten), demir çizme altında koyu
    for bacak in ("sag_bacak", "sol_bacak"):
        def bacak_fn(yz, i, j, w, h, bacak=bacak):
            if j >= 9:
                return DEMIR_K
            if (bacak, yz, i, j) in (("sag_bacak", "on", 1, 7), ("sol_bacak", "sag", 2, 6)):
                return TEN
            return DERI if (i + j) % 4 else ZINCIR_K
        dolgu(s, bacak, bacak_fn)
        s.yuz(bacak, "alt", DEMIR_K)
        s.yuz(bacak, "ust", DERI)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

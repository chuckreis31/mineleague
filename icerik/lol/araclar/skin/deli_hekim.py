"""Deli Hekim skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/deli_hekim.png). Eski skin
skinler.py → deli_hekim()'de kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/deli_hekim.py) gözlük, alt çene, omuz kası, önlük, kemer, tüpler, pazı, eldiven ve çizmeyi çizer;
skin aradaki yüzeyleri boyar: kel solgun zeytin kafa (tepede yamalı dikiş, alında iri dikiş, kafatasında morluk), çılgın
iri göz, kocaman burun, yanaklarda kirli sakal gölgesi; önlük altında solgun ten, dirsekte mor damar; mor-gri pantolon.
Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("a8b088")
TEN_A = hex_("bcc49c")
TEN_K = hex_("848c68")
DIKIS = hex_("4a2a2a")
MOR = hex_("7a6096")
PANTOLON = hex_("5a5870")
PANTOLON_K = hex_("3e3c52")
ONLUK = hex_("e0dccc")
GOZ = hex_("f0fff0")
IRIS = hex_("1a1a1a")


def dolgu(s, parca, fn, yuzler=("on", "arka", "sag", "sol")):
    for yz in yuzler:
        x, y, w, h = PARCALAR[parca][yz]
        for j in range(h):
            for i in range(w):
                c = fn(yz, i, j, w, h)
                if c is not None:
                    s.nokta(x + i, y + j, c, 3)


def skin():
    s = Skin(38)
    temel(s, TEN, TEN, GOZ, IRIS, ONLUK, TEN, TEN, PANTOLON, PANTOLON_K)
    insan_yuzu(s, TEN, TEN_K, TEN, kas=(DIKIS, TEN_K), ifade="kizgin", agiz="genis", sakal=True, kas_satiri=3)
    # Kel kafa: her yer ten; tepede yamalı dikiş, alında iri dikiş, arkada mor morluk
    s.yuz("kafa", "ust", TEN)
    s.yuz("kafa", "arka", TEN)
    for yz in ("sag", "sol"):
        dolgu(s, "kafa", lambda yz2, i, j, w, h: TEN if (i + j) % 5 else TEN_K, (yz,))
    for i in range(8):
        s.p("kafa", "ust", i, 4, DIKIS if i % 2 == 0 else TEN_K, 1)
    s.p("kafa", "ust", 3, 3, DIKIS, 1)
    s.p("kafa", "ust", 5, 5, DIKIS, 1)
    s.satir("kafa", "on", 0, TEN, 0, 8)
    s.satir("kafa", "on", 1, TEN, 0, 8)
    for i in range(1, 7):
        s.p("kafa", "on", i, 1, DIKIS if i % 2 else TEN_K, 1)
    s.p("kafa", "on", 2, 0, DIKIS, 1)
    s.p("kafa", "on", 4, 0, DIKIS, 1)
    for i, j in ((2, 2), (3, 3), (5, 2)):
        s.p("kafa", "arka", i, j, MOR, 2)
    # Gözler: iri beyaz, kenarda küçük iris (çılgın bakış); kocaman burun
    s.p("kafa", "on", 1, 4, GOZ, 1)
    s.p("kafa", "on", 2, 4, IRIS, 1)
    s.p("kafa", "on", 6, 4, GOZ, 1)
    s.p("kafa", "on", 5, 4, IRIS, 1)
    for i in (3, 4):
        s.p("kafa", "on", i, 4, TEN_A, 1)
        s.p("kafa", "on", i, 5, TEN_A, 1)
    s.p("kafa", "on", 3, 6, TEN_K, 1)
    s.p("kafa", "on", 4, 6, TEN_K, 1)
    # Gövde: önlük altında solgun ten (görünmez), alt kenar pantolon
    dolgu(s, "govde", lambda yz, i, j, w, h: ONLUK if j < 10 else PANTOLON)
    s.yuz("govde", "ust", TEN)
    # Kollar: pazı ve eldiven arası çıplak ön kol, dirsekte mor damar
    for kol in ("sag_kol", "sol_kol"):
        def kol_fn(yz, i, j, w, h):
            if yz == "on" and (i + j) % 5 == 0 and 4 <= j <= 7:
                return MOR
            if j < 6:
                return TEN_A if (yz == "on" and i in (1, 2)) else TEN
            return TEN if j < 8 else TEN_K
        dolgu(s, kol, kol_fn)
        s.yuz(kol, "ust", TEN)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: mor-gri pantolon (dizde yama), çizme içinde koyu
    for bacak in ("sag_bacak", "sol_bacak"):
        def bacak_fn(yz, i, j, w, h):
            if j >= 9:
                return PANTOLON_K
            if yz == "on" and j in (5, 6) and i in (1, 2):
                return hex_("6e5a4e")
            return PANTOLON if (i + j) % 4 else PANTOLON_K
        dolgu(s, bacak, bacak_fn)
        s.yuz(bacak, "alt", PANTOLON_K)
        s.yuz(bacak, "ust", PANTOLON)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

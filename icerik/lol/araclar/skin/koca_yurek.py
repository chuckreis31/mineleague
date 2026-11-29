"""Koca Yürek skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/koca_yurek.png). Eski skin
skinler.py → koca_yurek()'te kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/koca_yurek.py) bıyık, kaşlar, örgü, kürk yaka / omuz, göbek, kayış, kemer, eldiven ve kürk
çizmeleri çizer; skin aradaki yüzeyleri boyar: kel pembe kafa (tepede parlak), şakaklarda ve ensede beyaz saç, gülen kısık
gözler, kırmızı yanaklar, iri yumru burun; mavi yün gömlek (kol yenleri kıvrık), çıplak güçlü ön kol, kahve deri pantolon
(diz yaması), kürk çizme altında koyu deri. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("f0c0a0")
TEN_A = hex_("f8d4b8")
TEN_K = hex_("d09878")
YANAK = hex_("e88c80")
KIL = hex_("eceef2")
KIL_K = hex_("b8bcc8")
YUN = hex_("527cb2")
YUN_K = hex_("34527e")
DERI = hex_("7a4a2a")
DERI_K = hex_("4e301c")
GOZ = hex_("3a2a1a")


def dolgu(s, parca, fn, yuzler=("on", "arka", "sag", "sol")):
    for yz in yuzler:
        x, y, w, h = PARCALAR[parca][yz]
        for j in range(h):
            for i in range(w):
                c = fn(yz, i, j, w, h)
                if c is not None:
                    s.nokta(x + i, y + j, c, 3)


def skin():
    s = Skin(29)
    temel(s, TEN, KIL, TEN, GOZ, YUN, YUN, TEN, DERI, DERI_K)
    insan_yuzu(s, TEN, TEN_K, KIL, kas=(KIL_K, KIL), ifade="duz", agiz="genis", sakal=False, kas_satiri=3)
    # Kel kafa: tepe ve alın pembe, tepede parlama; şakak ve ense beyaz saç
    s.yuz("kafa", "ust", TEN)
    for i, j in ((3, 3), (4, 3), (3, 4), (4, 2), (2, 4)):
        s.p("kafa", "ust", i, j, TEN_A, 1)
    s.satir("kafa", "on", 0, TEN, 0, 8)
    s.satir("kafa", "on", 1, TEN, 0, 8)
    s.p("kafa", "on", 3, 1, TEN_A, 1)
    s.p("kafa", "on", 4, 1, TEN_A, 1)
    dolgu(s, "kafa", lambda yz, i, j, w, h: TEN if j < 3 else (KIL if j < 7 else KIL_K), ("arka",))
    for yz in ("sag", "sol"):
        dolgu(s, "kafa", lambda yz2, i, j, w, h: TEN if j < 3 else (KIL if (i < 3 if yz2 == "sol" else i > 4) else TEN), (yz,))
        s.p("kafa", yz, 3 if yz == "sag" else 4, 4, TEN_K, 1)
    # Gülen kısık gözler: göz satırında kavis (koyu üst çizgi), altında kırmızı yanaklar
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, TEN, 1)
    for i in (1, 6):
        s.p("kafa", "on", i, 4, GOZ, 1)
    for i in (2, 5):
        s.p("kafa", "on", i, 3, GOZ, 1)
    for i in (0, 1, 6, 7):
        s.p("kafa", "on", i, 5, YANAK, 2)
    # İri yumru burun
    for i in (3, 4):
        s.p("kafa", "on", i, 4, TEN_A, 1)
        s.p("kafa", "on", i, 5, YANAK, 1)
    # Gövde: mavi yün gömlek (kayış ve kemer 3B), alt kenar deri
    dolgu(s, "govde", lambda yz, i, j, w, h: (YUN if (i + j) % 4 else YUN_K) if j < 9 else DERI)
    s.yuz("govde", "ust", YUN)
    # Kollar: üstte yün yen (kıvrık), çıplak güçlü ön kol, eller eldiven içinde (koyu deri)
    for kol in ("sag_kol", "sol_kol"):
        def kol_fn(yz, i, j, w, h):
            if j < 3:
                return YUN if (i + j) % 3 else YUN_K
            if j == 3:
                return KIL
            if j < 7:
                return TEN_A if (yz == "on" and i in (1, 2)) else TEN
            return DERI if (i + j) % 2 else DERI_K
        dolgu(s, kol, kol_fn)
        s.yuz(kol, "ust", YUN)
        s.yuz(kol, "alt", DERI_K)
    # Bacaklar: kahve deri pantolon (dizde yama), çizme içinde koyu
    for bacak in ("sag_bacak", "sol_bacak"):
        def bacak_fn(yz, i, j, w, h):
            if j < 7:
                if yz == "on" and j in (4, 5) and i in (1, 2):
                    return hex_("8a6a40")
                return DERI if (i + j) % 4 else DERI_K
            return DERI_K
        dolgu(s, bacak, bacak_fn)
        s.yuz(bacak, "alt", DERI_K)
        s.yuz(bacak, "ust", DERI)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

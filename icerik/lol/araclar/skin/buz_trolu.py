"""Buz Trolü skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/buz_trolu.png). Eski skin
skinler.py → buz_trolu()'da kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/buz_trolu.py) taç, kaş, alt çene + dişler, kulaklar, kürk yaka / yelek / omuz, kemer, peştamal ve
kürk sargıları çizer; skin aradaki yüzeyleri boyar: buz mavisi ten (kaslı kollar, koyu boğumlu eller, kara tırnaklar), sarı
parlayan gözler, iri basık burun, alnın üstünde beyaz kıl perçemi, tepede ve ensede beyaz kıllar; arduvaz kürk don, çıplak
mavi baldır ve ayaklar. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("6a9ac8")
TEN_A = hex_("8ab6de")
TEN_K = hex_("4a78a8")
TEN_KK = hex_("335c88")
KIL = hex_("e8f0f8")
KIL_K = hex_("b8c8dc")
GOZ = hex_("ffd040")
GOZ_A = hex_("fff0a0")
DON = hex_("3a4a64")
DON_K = hex_("26324a")
TIRNAK = hex_("1e2638")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def dolgu(s, parca, fn, yuzler=("on", "arka", "sag", "sol")):
    """Yüzün her pikseli fn(yz, i, j, w, h) → renk | None."""
    for yz in yuzler:
        x, y, w, h = PARCALAR[parca][yz]
        for j in range(h):
            for i in range(w):
                c = fn(yz, i, j, w, h)
                if c is not None:
                    s.nokta(x + i, y + j, c, 3)


def skin():
    s = Skin(32)
    temel(s, TEN, KIL, GOZ, GOZ_A, DON, TEN, TEN_K, DON, TEN_K)
    insan_yuzu(s, TEN, TEN_K, KIL, kas=(TEN_KK, TEN_K), ifade="kizgin", agiz="genis", sakal=False, kas_satiri=3)
    # Kafa: tepe ve ense beyaz kıllı (taç örter), yanlar ten; alında beyaz perçem
    s.yuz("kafa", "ust", KIL)
    s.yuz("kafa", "arka", TEN_K)                 # ense ten (temel saçla boyar: arkadan beyaz kare görünüyordu)
    dolgu(s, "kafa", lambda yz, i, j, w, h: (KIL if j < 2 or (yz == "arka" and j < 3 and (i + j) % 3) else None), ("arka", "sag", "sol"))
    for yz in ("sag", "sol"):
        for j in range(2, 8):
            s.p("kafa", yz, 0 if yz == "sag" else 7, j, TEN_K if j > 2 else KIL, 2)
            s.p("kafa", yz, 7 if yz == "sag" else 0, j, TEN_K, 2)
    s.satir("kafa", "on", 0, KIL)
    s.satir("kafa", "on", 1, TEN_K, 0, 8)
    for i in (2, 3, 4, 5):
        s.p("kafa", "on", i, 1, KIL, 2)
    # Gözler: iki piksel sarı (göz bebeği yok: parlıyor), etrafı koyu
    for i in (0, 7):
        s.p("kafa", "on", i, 4, TEN_KK, 1)
    # İri basık burun (4-5. satır ortası), burun delikleri; ağız çene parçasının arkasında koyu
    for i in (3, 4):
        s.p("kafa", "on", i, 4, TEN_A, 1)
        s.p("kafa", "on", i, 5, TEN, 1)
    s.p("kafa", "on", 2, 5, TEN_K, 1)
    s.p("kafa", "on", 5, 5, TEN_K, 1)
    s.p("kafa", "on", 3, 6, TEN_KK, 1)
    s.p("kafa", "on", 4, 6, TEN_KK, 1)
    for i in range(8):
        s.p("kafa", "on", i, 7, _kat(TEN_K, 0.9), 2)
    # Gövde: yelek / yaka altında ten, kemer altı arduvaz kürk don
    dolgu(s, "govde", lambda yz, i, j, w, h: (TEN if j < 8 else (DON if (i + j) % 3 else DON_K)))
    s.yuz("govde", "ust", TEN)
    # Kollar: kaslı mavi ten (pazı açık, dirsek koyu), bileklik altında koyu boğumlu el, kara tırnak
    for kol in ("sag_kol", "sol_kol"):
        def kol_fn(yz, i, j, w, h):
            if j < 2:
                return TEN_A if yz != "arka" else TEN
            if j < 5:
                return TEN_A if (yz == "on" and i in (1, 2)) else TEN
            if j == 5:
                return TEN_K
            if j < 9:
                return TEN
            if j == 11:
                return TIRNAK if (yz == "on" and i % 2 == 0) else TEN_KK
            return TEN_K if (i + j) % 2 else TEN_KK
        dolgu(s, kol, kol_fn)
        s.yuz(kol, "ust", TEN)
        s.yuz(kol, "alt", TEN_KK)
    # Bacaklar: üstte arduvaz kürk don (yırtık alt kenar), çıplak mavi baldır, kürk sargı altında iri mavi ayak, kara tırnak
    for bacak in ("sag_bacak", "sol_bacak"):
        def bacak_fn(yz, i, j, w, h):
            if j < 5:
                return DON if (i + j) % 3 else DON_K
            if j == 5:
                return DON_K if i % 2 == 0 else TEN_K
            if j < 9:
                return TEN if yz != "arka" else TEN_K
            if j == 11:
                return TIRNAK if (yz == "on" and i % 2 == 1) else TEN_KK
            return TEN_K
        dolgu(s, bacak, bacak_fn)
        s.yuz(bacak, "alt", TEN_KK)
        s.yuz(bacak, "ust", DON)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

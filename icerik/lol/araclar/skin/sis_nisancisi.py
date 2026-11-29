"""Sis Nişancısı skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/sis_nisancisi.png). Eski skin
skinler.py → sis_nisancisi()'de kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/sis_nisancisi.py) kapüşon, alın bandı, pelerin, omuz örtüsü, toka, kemer, etek ve
bilekliği çizer; skin aradaki yüzeyleri boyar: kapüşonun gölgesinde koyu tenli, sis yeşili parlayan gözlü, kararlı yüz
(göz altında yeşil ışık izi, koyu dudak, kara saç); koyu yeşil-kara giysi (göğüste altın çapraz biye), kara yeşil kollar
ve deri eldiven, koyu pantolon, sargılı kara çizme. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("9a6c50")
TEN_K = hex_("6e4a36")
SAC = hex_("141414")
SIS = hex_("78f0b4")
SIS_K = hex_("2e9a6e")
GIYSI = hex_("1c3a30")
GIYSI_K = hex_("0c1c16")
ALTIN = hex_("d6b05a")
DERI = hex_("2a2220")
PANTOLON = hex_("1e2420")
CIZME = hex_("181614")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(50)
    temel(s, TEN, SAC, SIS, SIS, GIYSI, GIYSI, DERI, PANTOLON, CIZME)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(SAC, _kat(TEN_K, 0.8)), dudak=hex_("5a3430"), ifade="kararli", agiz="ince",
               sakal=False, kas_satiri=2)
    # Gözler: iki piksel sis yeşili (dış piksel açık), altında yeşil ışık izi; alın kapüşon gölgesinde koyu
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, SIS if i in (2, 5) else hex_("c8ffe4"), 1)
    for i in (2, 5):
        s.p("kafa", "on", i, 5, _kat(SIS_K, 0.9), 1)
    for i in range(8):
        s.p("kafa", "on", i, 1, _kat(TEN_K, 0.6), 2)
        s.p("kafa", "on", i, 2, _kat(TEN_K, 0.85) if i not in (1, 2, 5, 6) else s.px[8 + i, 8 + 2], 2)
    # Gövde: koyu yeşil giysi, göğüste altın çapraz biye, alt kenar koyu
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = GIYSI if (i + j) % 4 else GIYSI_K
                if j >= 10:
                    renk = PANTOLON
                s.nokta(x + i, y + j, renk, 3)
    for j in range(0, 7):
        s.p("govde", "on", 1 + j, j, ALTIN, 2)
        s.p("govde", "on", 6 - j, j, _kat(ALTIN, 0.8), 2)
    s.yuz("govde", "ust", GIYSI)
    # Kollar: koyu yeşil, dirsekte altın şerit, deri eldiven
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = (GIYSI if (i + j) % 3 else GIYSI_K) if j < 8 else _kat(DERI, 1.2 - 0.05 * (j - 8))
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 4, _kat(ALTIN, 0.85))
        s.yuz(kol, "ust", GIYSI)
        s.yuz(kol, "alt", DERI)
    # Bacaklar: koyu pantolon, dizden aşağı sargılı kara çizme (çapraz sargı çizgisi)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 6:
                        renk = PANTOLON if (i + j) % 4 else _kat(PANTOLON, 0.8)
                    else:
                        renk = _kat(CIZME, 1.6) if (i + j) % 3 == 0 and j < 11 else CIZME
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", CIZME)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

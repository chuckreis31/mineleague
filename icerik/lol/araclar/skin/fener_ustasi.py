"""Fener Ustası skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/fener_ustasi.png).

3B ek parçalar (araclar/model/fener_ustasi.py) kukuleta, ağız örtüsü, demir omuzluklar, kemer, peştamal ve kol / bacak
zırhlarını çizer; skin aradaki yüzeyleri boyar: gölgede kalan yüz (parlayan sarı gözler, mor örtü), mor kumaş gövde
(göğüste çapraz kayış), mor kollar ve koyu deri eldiven, koyu mor pantolon ve demir çizme. Dış katmanlar boş.
"""
from skinler import PARCALAR, Skin, hex_, temel

GOLGE = hex_("140c24")
MOR = hex_("4a2a8a")
MOR_A = hex_("6a44b0")
MOR_K = hex_("2a1858")
ORTU = hex_("5a4a6a")
SARI = hex_("ffd25a")
DERI = hex_("3a2418")
DEMIR = hex_("6a6a78")
DEMIR_K = hex_("3a3a46")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(23)
    temel(s, GOLGE, MOR_K, SARI, SARI, MOR, MOR, DERI, MOR_K, DEMIR_K)
    # Yüz: gölge, iki parlayan göz, alt yarıda ağız örtüsü
    for j in range(8):
        for i in range(8):
            s.p("kafa", "on", i, j, ORTU if j >= 5 else GOLGE, 2)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, SARI, 0)
    for yz in ("sag", "sol", "arka"):
        for j in range(8):
            for i in range(8):
                s.p("kafa", yz, i, j, MOR_K if (i + j) % 3 else MOR, 3)
    s.yuz("kafa", "ust", MOR_K)
    s.yuz("kafa", "alt", GOLGE)
    # Gövde: mor kumaş, çapraz deri kayış
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = MOR_A if (i + j) % 5 == 0 else _kat(MOR, 1.04 - 0.02 * j)
                s.nokta(x + i, y + j, renk, 3)
    for j in range(8):
        s.p("govde", "on", min(7, j), j, DERI, 2)
        s.p("govde", "arka", 7 - min(7, j), j, DERI, 2)
    s.yuz("govde", "ust", MOR)
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = _kat(MOR, 1.02 - 0.02 * j) if j < 8 else _kat(DERI, 1.1 - 0.04 * (j - 8))
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 8, DEMIR)
        s.yuz(kol, "ust", MOR)
        s.yuz(kol, "alt", DERI)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    renk = _kat(MOR_K, 1.1 - 0.02 * j) if j < 8 else (DEMIR if (i + j) % 3 else DEMIR_K)
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", DEMIR_K)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

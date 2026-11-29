"""Gece Avcısı skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/gece_avcisi.png).

3B ek parçalar (araclar/model/gece_avcisi.py) kapüşonu, vizörü, yakayı, kemeri, pelerini, kol koruyucularını ve dizlikleri
çizer; skin aradaki yüzeyleri boyar: yüzün alt yarısı (açık ten, ince ağız, sivri çene; gözler vizörün altında), kapüşon
altından görünen koyu saç, mor deri yelek (göğüste gümüş çapraz bağlar, sağ omuzdan sol kalçaya arbalet kayışı), koyu mor
gömlek kolları ve siyah eldiven, koyu pantolon (dizde gümüş dikiş), siyah deri çizme. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("f0d2bc")
TEN_K = hex_("d2a890")
SAC = hex_("241a2e")
MOR = hex_("4a2a6c")
MOR_A = hex_("62408a")
MOR_K = hex_("2a183e")
GUMUS = hex_("c8cede")
SIYAH = hex_("1a1620")
DERI = hex_("523828")
PANTOLON = hex_("2a2234")
PANTOLON_K = hex_("1a1422")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(401)
    temel(s, TEN, SAC, hex_("f4f4f4"), hex_("c02a50"), MOR, MOR_K, SIYAH, PANTOLON, SIYAH)
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kararli", agiz="ince", sakal=False, kas_satiri=3)
    # --- Gövde: mor deri yelek (önde iki panel, ortada gümüş çapraz bağ), arbalet kayışı ------------------------------
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = MOR_A if (i + j) % 6 == 0 else _kat(MOR, 1.08 - 0.025 * j)
                if yz == "on" and i in (3, 4):
                    renk = MOR_K
                s.nokta(x + i, y + j, renk, 3)
    for j in range(1, 8, 2):                                   # gümüş çapraz bağ
        s.p("govde", "on", 3, j, GUMUS, 1)
        s.p("govde", "on", 4, j + 1, GUMUS, 1)
    for j in range(10):                                        # sağ omuzdan sol kalçaya kayış
        i = min(7, j * 7 // 9)
        s.p("govde", "on", i, j, DERI, 2)
        s.p("govde", "arka", 7 - i, j, DERI, 2)
    s.yuz("govde", "ust", MOR_K)
    # --- Kollar: koyu mor gömlek, dirsekte gümüş dikiş, siyah eldiven -----------------------------------------------
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = SIYAH if j >= 9 else (MOR_A if (i + j) % 5 == 0 else _kat(MOR, 0.95 - 0.02 * j))
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 4, GUMUS if yz == "on" else MOR_K)
        s.yuz(kol, "ust", MOR_K)
        s.yuz(kol, "alt", SIYAH)
    # --- Bacaklar: koyu pantolon, siyah çizme ----------------------------------------------------------------------
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 7:
                        renk = PANTOLON_K if (i + j // 2) % 4 == 0 else PANTOLON
                    else:
                        renk = _kat(SIYAH, 1.25 if (yz == "on" and i == 1) else 1.0)
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", SIYAH)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

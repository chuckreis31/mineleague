"""Çifte Tabanca skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/cifte_tabanca.png).

3B ek parçalar (araclar/model/cifte_tabanca.py) düz tepeli saçı, keçi sakalını, palto yakasını, kolyeyi, kemeri, paltonun arka
ve ön eteğini, manşetleri çizer; skin aradaki yüzeyleri boyar: yüz (koyu kahve ten, kısa kesik saç kenarı, ince bıyık,
kararlı kaş, koyu kahve göz), kömür paltonun gövdesi (önü açık: altında lacivert-gri yelek, iki sıra gümüş toka), palto
kolları ve koyu deri eldiven, koyu pantolon, siyah deri çizme. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("7a4e34")
TEN_K = hex_("5e3a26")
SAC = hex_("181414")
KOMUR = hex_("2a2c36")
KOMUR_A = hex_("3e4050")
KOMUR_K = hex_("16161e")
YELEK = hex_("343c4c")
YELEK_K = hex_("222834")
GUMUS = hex_("ccd2de")
ASTAR = hex_("6e1e28")
DERI = hex_("3a2820")
PANTOLON = hex_("22232c")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(4701)
    temel(s, TEN, SAC, hex_("eeeae4"), hex_("3a2216"), KOMUR, KOMUR, DERI, PANTOLON, KOMUR_K)
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kararli", agiz="duz", sakal=True, kas_satiri=2)
    s.satir("kafa", "on", 0, SAC)
    for i in (2, 5):                                           # ince bıyık uçları
        s.p("kafa", "on", i, 5, _kat(SAC, 1.4), 1)
    s.p("kafa", "on", 3, 5, _kat(SAC, 1.6), 1)
    s.p("kafa", "on", 4, 5, _kat(SAC, 1.6), 1)
    for yz in ("sag", "sol", "arka"):                          # kısa kesik saç kenarı
        for j in range(3):
            s.satir("kafa", yz, j, SAC)
    # --- Gövde: kömür palto, önü açık (ortada yelek + iki sıra gümüş toka), yakanın altında astar --------------------
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = KOMUR_A if (i - j) % 7 == 0 else _kat(KOMUR, 1.06 - 0.02 * j)
                if yz == "on" and 2 <= i <= 5:
                    renk = YELEK if (i + j) % 5 else YELEK_K
                    if i in (2, 5):
                        renk = ASTAR if j < 3 else KOMUR_K
                s.nokta(x + i, y + j, renk, 3)
    for j in (3, 5, 7):
        s.p("govde", "on", 3, j, GUMUS, 1)
        s.p("govde", "on", 4, j, GUMUS, 1)
    s.yuz("govde", "ust", KOMUR_K)
    # --- Kollar: palto kolu (dirsekte kıvrım), koyu deri eldiven ---------------------------------------------------
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = DERI if j >= 10 else (KOMUR_A if (i + j) % 7 == 0 else _kat(KOMUR, 1.04 - 0.015 * j))
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 4, KOMUR_K)
        s.yuz(kol, "ust", KOMUR_K)
        s.yuz(kol, "alt", DERI)
    # --- Bacaklar: koyu pantolon, siyah çizme ---------------------------------------------------------------------
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    renk = (_kat(PANTOLON, 1.15) if (i + j // 3) % 4 == 0 else PANTOLON) if j < 9 else _kat(KOMUR_K, 1.2 if (yz == "on" and i == 1) else 1.0)
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", KOMUR_K)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

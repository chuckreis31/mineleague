"""Duman Ninja (Akali) skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/duman_ninja.png).

3B ek parçalar (araclar/model/duman_ninja.py) saç kabuğunu, topuzu, at kuyruğunu, yüz örtüsünü, atkıyı, kuşağı ve sargıları
çizer; skin aradaki yüzeyleri boyar: koyu kâkül, yeşim gözler, burnun altından koyu mor örtü (model örtüsüyle aynı renk),
mor kısa üst (yeşil kenarlı), açık bel, koyu mor bol pantolon, kara tabi çizme, önkolda mor kol bandı. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("e8c0a0")
TEN_K = hex_("c49478")
SAC = hex_("1a1828")
SAC_A = hex_("3a3654")
MOR = hex_("4a2c70")
MOR_K = hex_("281640")
MOR_A = hex_("7650a8")
YESIL = hex_("40c48c")
YESIL_K = hex_("1e7052")
KARA = hex_("14121c")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(23)
    temel(s, TEN, SAC, hex_("f4f4f0"), YESIL, MOR, TEN, TEN, MOR_K, KARA)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(hex_("1a1828"), hex_("2a2640")), dudak=hex_("b06070"), ifade="kararli",
               agiz="ince", sakal=False, kas_satiri=3)
    # Kâkül: üst iki satır koyu, ortada ayrık; yanlarda alına inen tutam
    for i in range(8):
        s.p("kafa", "on", i, 0, SAC, 2)
        s.p("kafa", "on", i, 1, SAC_A if i in (3, 4) else SAC, 2)
    for i in (0, 7):
        s.p("kafa", "on", i, 2, SAC, 2)
    # Yüz örtüsü: burnun altından çeneye (model örtüsü üstte; skin aynı renk, örtü kenarı yeşil dikiş)
    for j in range(5, 8):
        for i in range(8):
            s.p("kafa", "on", i, j, MOR if (i + j) % 4 else MOR_K, 3)
    for i in range(0, 8, 2):
        s.p("kafa", "on", i, 5, YESIL, 2)
    for yz in ("sag", "sol"):
        for j in range(5, 8):
            for i in range(8):
                s.p("kafa", yz, i, j, MOR, 2)
    # Gövde: mor kısa üst (göğüs, yeşil alt kenar), açık bel (ten), kuşak modelden; sırtta çapraz bağ
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                if j < 5:
                    renk = MOR_A if (yz == "on" and i in (3, 4) and j < 2) else (MOR if (i + j) % 5 else MOR_K)
                elif j == 5:
                    renk = YESIL
                elif j < 9:
                    renk = _kat(TEN, 1.0 - 0.03 * (j - 6))
                else:
                    renk = MOR_K
                s.nokta(x + i, y + j, renk, 3)
    for j in range(5):                                      # sırtta çapraz bağ
        s.p("govde", "arka", 1 + j, j, MOR_K, 1)
        s.p("govde", "arka", 6 - j, j, MOR_K, 1)
    s.yuz("govde", "ust", MOR)
    # Kollar: omuz ten, dirsekte mor bant, önkol ten (sargı modelden), el ten
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j in (4, 5):
                        renk = MOR if j == 4 else YESIL_K
                    else:
                        renk = _kat(TEN, 1.03 - 0.015 * j)
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", TEN)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: koyu mor bol pantolon (kıvrımlı), alt üçte kara tabi çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 8:
                        renk = MOR if (i + j // 3) % 4 else MOR_K
                    else:
                        renk = _kat(KARA, 1.2 - 0.05 * (j - 8))
                    s.nokta(x + i, y + j, renk, 3)
        s.p(bacak, "on", 1, 11, hex_("2a2636"), 1)             # tabi çizmenin ayrık burnu
        s.yuz(bacak, "alt", KARA)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

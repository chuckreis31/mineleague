"""Rüzgar Perisi skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/ruzgar_perisi.png).

3B ek parçalar (araclar/model/ruzgar_perisi.py) saçı, tacı, puf omzu, kemeri, bileziği ve dört panelli eteği çizer; skin
aradaki yüzeyleri boyar: soluk ten, ince kaşlar, açık mavi gözler, ince gülümseme, yanlarda ve arkada ak saç; açık mavi
elbise üstü (beyaz V yaka, lila astar, rüzgâr kıvrımı işlemesi), çıplak soluk kollar, etek altında beyaz çorap ve açık
mavi sandalet. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("f0dcd0")
TEN_K = hex_("d0b4a6")
SAC = hex_("e8f0fa")
SAC_K = hex_("a8bcd6")
ELBISE = hex_("96ceec")
ELBISE_K = hex_("6aa8d0")
BEYAZ = hex_("f4fcff")
LILA = hex_("bea8f6")
MAVI_GOZ = hex_("3a9ad0")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(18)
    temel(s, TEN, SAC, BEYAZ, MAVI_GOZ, ELBISE, TEN, TEN, BEYAZ, ELBISE)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(SAC_K, SAC), dudak=hex_("c07888"), ifade="duz", agiz="ince", sakal=False, kas_satiri=3)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, MAVI_GOZ if i in (2, 5) else BEYAZ, 0)
    s.p("kafa", "on", 2, 4, hex_("9ce0ff"), 0)
    s.p("kafa", "on", 5, 4, hex_("9ce0ff"), 0)
    # Yanlar ve arka: ak saç
    for yz in ("sag", "sol", "arka"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                if yz == "arka" or i in ((0, 1, 2) if yz == "sol" else (5, 6, 7)) or j < 3:
                    s.nokta(x + i, y + j, SAC if (i + j // 2) % 3 else SAC_K, 3)
    # Gövde: açık mavi elbise, beyaz V yaka (lila astar), göğüste beyaz rüzgâr kıvrımı
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = _kat(ELBISE, 1.0 - 0.015 * j) if (i + j) % 5 else ELBISE_K
                if yz == "on" and j < 4 and abs(i - 3.5) < 3.5 - j:
                    renk = LILA if abs(i - 3.5) < 2.5 - j else BEYAZ
                if yz == "on" and j == 6 and i in (1, 2, 5, 6) or yz == "on" and j == 7 and i in (3, 4):
                    renk = BEYAZ
                s.nokta(x + i, y + j, renk, 2)
    s.yuz("govde", "ust", ELBISE)
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = _kat(TEN, 1.03 - 0.02 * j)
                    if j == 5 and yz == "arka":
                        renk = TEN_K
                    s.nokta(x + i, y + j, renk, 2)
        s.yuz(kol, "ust", ELBISE)
        s.yuz(kol, "alt", TEN_K)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 9:
                        renk = _kat(BEYAZ, 0.98 - 0.02 * j)
                    elif j == 9:
                        renk = LILA
                    else:
                        renk = _kat(ELBISE, 0.9 if j == 10 else 0.7)
                    s.nokta(x + i, y + j, renk, 2)
        s.yuz(bacak, "alt", _kat(ELBISE, 0.6))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

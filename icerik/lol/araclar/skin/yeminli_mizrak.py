"""Yeminli Mızrak skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/yeminli_mizrak.png).

3B ek parçalar (araclar/model/yeminli_mizrak.py) kukuletayı, maskeyi, omuzluğu, kemeri, pelerini ve zırh plakalarını çizer;
skin aradaki yüzeyleri boyar: solgun yeşilimsi ten (yüzün alt yarısı, çene), yanlarda kukuletanın gölgesi; koyu çelik göğüs
zırhı (yeşil parlayan çatlaklar, ortada kemik kakma), koyu deri kollar, koyu çelik bacak zırhı. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("a8c4b8")
TEN_K = hex_("7a948a")
KUK = hex_("142822")
CELIK = hex_("404e54")
CELIK_K = hex_("242c30")
YESIL = hex_("50ffc8")
KEMIK = hex_("e8e4d0")
DERI = hex_("2a2420")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(20)
    temel(s, TEN, KUK, KEMIK, YESIL, CELIK, DERI, DERI, CELIK_K, CELIK_K)
    insan_yuzu(s, TEN, TEN_K, KUK, kas=(KUK, KUK), dudak=hex_("5a6a64"), ifade="kararli", agiz="ince", sakal=False, kas_satiri=3)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, YESIL if i in (2, 5) else hex_("204a3e"), 0)
    for yz in ("sag", "sol", "arka", "ust"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                s.nokta(x + i, y + j, KUK if (i + j) % 5 else _kat(KUK, 0.7), 3)
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = _kat(CELIK, 1.0 - 0.02 * j) if (i + 2 * j) % 7 else CELIK_K
                if yz == "on" and i in (3, 4) and 1 <= j <= 6:
                    renk = KEMIK if j % 2 else _kat(KEMIK, 0.8)
                if yz == "on" and (i, j) in ((1, 2), (2, 3), (6, 7), (5, 8), (1, 9)):
                    renk = YESIL
                s.nokta(x + i, y + j, renk, 2)
    s.yuz("govde", "ust", CELIK)
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = _kat(DERI, 1.1 - 0.02 * j) if j < 10 else TEN
                    if j in (3, 7) and (i + j) % 2 == 0:
                        renk = _kat(DERI, 0.7)
                    s.nokta(x + i, y + j, renk, 2)
        s.yuz(kol, "ust", CELIK)
        s.yuz(kol, "alt", TEN_K)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    renk = _kat(CELIK_K, 1.1 - 0.02 * j) if (i + j) % 6 else _kat(CELIK, 0.9)
                    if j >= 10:
                        renk = _kat(DERI, 0.9)
                    s.nokta(x + i, y + j, renk, 2)
        s.yuz(bacak, "alt", _kat(DERI, 0.6))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

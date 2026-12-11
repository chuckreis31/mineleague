"""Demir Mucit skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/demir_mucit.png).

3B ek parçalar (araclar/model/demir_mucit.py) kukuletayı, maskeyi, kemeri, pelerini, mekanik kolu ve zırh plakalarını çizer;
skin aradaki yüzeyleri boyar: maskenin kenarında görünen solgun ten ve koyu kukuleta gölgesi; koyu kahve kumaş giysi, göğüste
çelik plaka ve turuncu çekirdek çizgileri, sağ kol baştan sona metal protez (çelik, turuncu mafsal çizgileri), sol kol kumaş
kolluk; bacaklarda kahve pantolon, çelik çizme. Dış katmanlar boş.
"""
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("c8b4a8")
KUMAS = hex_("402818")
KUMAS_K = hex_("22160e")
CELIK = hex_("4e4e5a")
CELIK_K = hex_("28282e")
TURUNCU = hex_("ff9a30")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def _boya(s, parca, yz, fn):
    x, y, w, h = PARCALAR[parca][yz]
    for j in range(h):
        for i in range(w):
            s.nokta(x + i, y + j, fn(i, j, w, h), 2)


def skin():
    s = Skin(60)
    temel(s, TEN, KUMAS_K, hex_("ffd090"), TURUNCU, KUMAS, KUMAS, CELIK_K, KUMAS, CELIK_K)
    # Yüz: maske çizer; kafa kukuleta gölgesinde koyu, gözler turuncu ışık
    for yz in ("on", "sag", "sol", "arka", "ust"):
        _boya(s, "kafa", yz, lambda i, j, w, h: _kat(KUMAS_K, 1.0 + 0.1 * ((i + j) % 3 == 0)))
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, TURUNCU, 0)
    for yz in ("on", "arka", "sag", "sol"):
        def govde(i, j, w, h, yz=yz):
            if yz == "on" and 2 <= i <= 5 and 1 <= j <= 6:
                return TURUNCU if (i in (3, 4) and j in (3, 4)) else _kat(CELIK, 1.05 - 0.03 * j)
            if j in (8, 9):
                return CELIK_K
            return _kat(KUMAS, 1.05 - 0.02 * j) if (i + j) % 5 else _kat(KUMAS, 0.85)
        _boya(s, "govde", yz, govde)
    s.yuz("govde", "ust", KUMAS)
    for yz in ("on", "arka", "sag", "sol"):
        _boya(s, "sag_kol", yz, lambda i, j, w, h: TURUNCU if j in (4, 8) and i % 2 == 0 else _kat(CELIK, 1.1 - 0.03 * (j % 4)))
        _boya(s, "sol_kol", yz, lambda i, j, w, h: _kat(KUMAS, 1.05 - 0.02 * j) if j < 9 else CELIK_K)
    s.yuz("sag_kol", "ust", CELIK)
    s.yuz("sag_kol", "alt", CELIK_K)
    s.yuz("sol_kol", "ust", KUMAS)
    s.yuz("sol_kol", "alt", CELIK_K)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            _boya(s, bacak, yz, lambda i, j, w, h: _kat(KUMAS, 0.95 - 0.02 * j) if j < 8 else _kat(CELIK, 1.0 - 0.05 * (j - 8)))
        s.yuz(bacak, "alt", CELIK_K)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

"""Hiçlik Kâhini skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/bosluk_kahini.png).

3B ek parçalar (araclar/model/bosluk_kahini.py) başlığı, yüksek yakayı, taç bandını, kuşağı, uzun cüppe eteğini, omuzlukları
ve yenleri çizer; skin aradaki yüzeyleri boyar: başlık gölgesinde solgun gri-mor yüz, iki eflatun ışıklı göz; koyu mürdüm
cüppe, göğüste altın kenarlı eflatun göz taşı ve dikey altın şerit; kollar mürdüm, bileklerde altın bant, gri-mor eller;
bacaklar cüppe rengi, koyu sandalet. Dış katmanlar boş.
"""
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("7a6a88")
TEN_K = hex_("4a3c58")
CUPPE = hex_("3a1050")
CUPPE_K = hex_("1e0628")
ALTIN = hex_("e0b050")
EFLATUN = hex_("d070ff")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def _boya(s, parca, yz, fn):
    x, y, w, h = PARCALAR[parca][yz]
    for j in range(h):
        for i in range(w):
            s.nokta(x + i, y + j, fn(i, j, w, h), 2)


def skin():
    s = Skin(2201)
    temel(s, TEN, CUPPE_K, EFLATUN, EFLATUN, CUPPE, CUPPE, CUPPE_K, CUPPE, CUPPE_K)
    # Kafa: başlığın gölgesinde gri-mor ten; üst ve arka başlık rengi
    def kafa_on(i, j, w, h):
        if j <= 1:
            return _kat(CUPPE_K, 1.0)
        if j == 4 and i in (1, 2, 5, 6):
            return EFLATUN if i in (2, 5) else _kat(EFLATUN, 0.7)
        if j == 6 and 2 <= i <= 5:
            return _kat(TEN_K, 0.8)
        return _kat(TEN, 1.0 - 0.05 * j)
    _boya(s, "kafa", "on", kafa_on)
    for yz in ("sag", "sol"):
        _boya(s, "kafa", yz, lambda i, j, w, h: _kat(CUPPE_K, 1.0) if j < 3 else _kat(TEN_K, 1.0 - 0.04 * j))
    for yz in ("arka", "ust"):
        _boya(s, "kafa", yz, lambda i, j, w, h: _kat(CUPPE_K, 1.0 + 0.1 * ((i + j) % 3 == 0)))
    s.yuz("kafa", "alt", TEN_K)
    # Gövde: cüppe, göğüste altın kenarlı göz taşı, ortada dikey altın şerit, belde koyu kuşak
    for yz in ("on", "arka", "sag", "sol"):
        def govde(i, j, w, h, yz=yz):
            if yz == "on":
                if 2 <= j <= 4 and 3 <= i <= 4:
                    return EFLATUN if j == 3 else ALTIN
                if j in (2, 4) and i in (2, 5):
                    return ALTIN
                if i in (3, 4) and j >= 5:
                    return _kat(ALTIN, 0.85 - 0.02 * j)
            if j in (8, 9):
                return _kat(CUPPE_K, 0.9)
            return _kat(CUPPE, 1.05 - 0.02 * j) if (i + j) % 4 else _kat(CUPPE, 0.85)
        _boya(s, "govde", yz, govde)
    s.yuz("govde", "ust", CUPPE)
    s.yuz("govde", "alt", CUPPE_K)
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            _boya(s, kol, yz, lambda i, j, w, h: _kat(TEN, 0.95) if j >= 10 else ALTIN if j == 9 else _kat(CUPPE, 1.05 - 0.02 * j))
        s.yuz(kol, "ust", CUPPE)
        s.yuz(kol, "alt", TEN_K)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            _boya(s, bacak, yz, lambda i, j, w, h: _kat(CUPPE, 0.95 - 0.02 * j) if j < 10 else _kat(CUPPE_K, 0.8))
        s.yuz(bacak, "alt", CUPPE_K)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

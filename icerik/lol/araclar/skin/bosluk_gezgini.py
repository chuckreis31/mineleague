"""Boşluk Gezgini skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/bosluk_gezgini.png).

3B ek parçalar (araclar/model/bosluk_gezgini.py) kaskı, vizörü, göğüs / sırt plakalarını, kapsülleri ve zırh plakalarını
çizer; skin aradaki yüzeyleri boyar: yüzün alt yarısı açık ten (ince dudak), kaskın altından çıkan koyu mor saç (arka ve
yanlar); gövde, kollar ve bacaklar canlı boşluk zırhı (mor-siyah, pembe plazma damarları, eklem çizgileri). Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("e0bca8")
TEN_K = hex_("b08c7c")
SAC = hex_("2a1838")
ZIRH = hex_("2c1e46")
ZIRH_K = hex_("140e22")
PEMBE = hex_("ff5adc")
CAM = hex_("60f0ff")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def _zirh(s, parca, yz, damar=5):
    x, y, w, h = PARCALAR[parca][yz]
    for j in range(h):
        for i in range(w):
            renk = _kat(ZIRH, 1.1 - 0.02 * j)
            if j % 4 == 3:
                renk = ZIRH_K
            if damar and i == (j // 3 + damar) % w and j % 4 != 3:
                renk = _kat(PEMBE, 0.85)
            s.nokta(x + i, y + j, renk, 2)


def skin():
    s = Skin(59)
    temel(s, TEN, SAC, hex_("f0f0ff"), CAM, ZIRH, ZIRH, ZIRH_K, ZIRH, ZIRH_K)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(SAC, SAC), dudak=hex_("a86070"), ifade="kararli", agiz="ince", sakal=False)
    for yz in ("on", "arka", "sag", "sol"):
        _zirh(s, "govde", yz, 6)
    s.yuz("govde", "ust", ZIRH)
    x, y, w, h = PARCALAR["govde"]["on"]
    for j in (2, 3):
        for i in (3, 4):
            s.nokta(x + i, y + j, PEMBE, 2)
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            _zirh(s, kol, yz, 5)
        s.yuz(kol, "ust", ZIRH)
        s.yuz(kol, "alt", ZIRH_K)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            _zirh(s, bacak, yz, 7)
        s.yuz(bacak, "alt", ZIRH_K)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

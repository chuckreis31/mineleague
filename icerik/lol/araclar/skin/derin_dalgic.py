"""Derin Dalgıç skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/derin_dalgic.png). Eski skin
skinler.py → derin_dalgic()'te kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/derin_dalgic.py) kask, yaka, zırh, kemer, tanklar, omuzluk, eldiven ve çizmeleri çizer; skin
aradaki yüzeyleri boyar: kaskın içi karanlık (görünmez), kalın kauçuklu kanvas dalgıç giysisi (dikiş çizgileri, kol ve
bacakta kuşak, yer yer midye ve yosun lekesi), zırhın altında koyu çelik. Dış katmanlar boş.
"""
from skinler import PARCALAR, Skin, hex_, temel

KANVAS = hex_("6e6250")
KANVAS_K = hex_("4a4034")
KANVAS_A = hex_("8a7c64")
CELIK = hex_("4e5862")
CELIK_K = hex_("2c3238")
MIDYE = hex_("d8d0b8")
YOSUN = hex_("348a46")
KARANLIK = hex_("101418")


def dolgu(s, parca, fn, yuzler=("on", "arka", "sag", "sol")):
    for yz in yuzler:
        x, y, w, h = PARCALAR[parca][yz]
        for j in range(h):
            for i in range(w):
                c = fn(yz, i, j, w, h)
                if c is not None:
                    s.nokta(x + i, y + j, c, 3)


def skin():
    s = Skin(26)
    temel(s, KARANLIK, KARANLIK, KARANLIK, hex_("40e0a0"), CELIK, KANVAS, KANVAS_K, KANVAS, CELIK_K)
    s.parca("kafa", KARANLIK)
    s.p("kafa", "on", 3, 4, hex_("40e0a0"), 1)
    s.p("kafa", "on", 4, 4, hex_("40e0a0"), 1)
    # Gövde: zırh altı koyu çelik, kemer altı kanvas
    dolgu(s, "govde", lambda yz, i, j, w, h: (CELIK if (i + j) % 4 else CELIK_K) if j < 10 else KANVAS)
    s.yuz("govde", "ust", CELIK)
    # Kollar: kanvas giysi, dikiş (yan yüzde düşey çizgi), kuşaklar, midye ve yosun lekeleri
    for kol, leke in (("sag_kol", ("on", 1, 4, MIDYE)), ("sol_kol", ("arka", 2, 2, YOSUN))):
        def kol_fn(yz, i, j, w, h, leke=leke):
            if (yz, i, j) == leke[:3]:
                return leke[3]
            if j == 2:
                return KANVAS_K
            if yz in ("sag", "sol") and i == 1:
                return KANVAS_K
            return KANVAS_A if (yz == "on" and i in (1, 2) and j < 6) else KANVAS
        dolgu(s, kol, kol_fn)
        s.yuz(kol, "ust", KANVAS)
        s.yuz(kol, "alt", KANVAS_K)
    # Bacaklar: kanvas, diz kuşağı, yosun lekesi; çizme içinde koyu
    for bacak, leke in (("sag_bacak", ("on", 1, 5, YOSUN)), ("sol_bacak", ("sag", 2, 4, MIDYE))):
        def bacak_fn(yz, i, j, w, h, leke=leke):
            if (yz, i, j) == leke[:3]:
                return leke[3]
            if j >= 8:
                return CELIK_K
            if j == 6:
                return KANVAS_K
            return KANVAS if (i + j) % 5 else KANVAS_K
        dolgu(s, bacak, bacak_fn)
        s.yuz(bacak, "alt", CELIK_K)
        s.yuz(bacak, "ust", KANVAS)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

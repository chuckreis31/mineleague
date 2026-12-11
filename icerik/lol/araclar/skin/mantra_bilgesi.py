"""Mantra Bilgesi skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/mantra_bilgesi.png).

3B ek parçalar (araclar/model/mantra_bilgesi.py) saçı, topuzu, yakayı, kemeri, bileziği ve cüppe eteğini çizer; skin aradaki
yüzeyleri boyar: bronz ten, belirgin kaşlar, koyu gözler, kararlı ağız, yanlarda ve arkada siyah saç; mor cüppe üstü (altın
V yaka, pembe astar, göğüste altın lotus), çıplak bronz kollar (bilekte pembe dövme çizgisi), etek altında koyu mor şalvar ve
altın pabuç. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("c89070")
TEN_K = hex_("9a6a50")
SAC = hex_("24162a")
SAC_K = hex_("120a16")
MOR = hex_("5c2884")
MOR_K = hex_("3a1656")
PEMBE = hex_("ff5aaa")
ALTIN = hex_("ffc860")
GOZ = hex_("3a1430")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(19)
    temel(s, TEN, SAC, hex_("f4ece8"), GOZ, MOR, TEN, TEN, MOR_K, ALTIN)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(SAC_K, SAC), dudak=hex_("8a3a50"), ifade="kararli", agiz="duz", sakal=False, kas_satiri=3)
    # Gözler: ak + koyu iris (kararlı kaşın altında okunsun)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, GOZ if i in (2, 5) else hex_("f4ece8"), 0)
    for yz in ("sag", "sol", "arka"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                if yz == "arka" or i in ((0, 1, 2) if yz == "sol" else (5, 6, 7)) or j < 3:
                    s.nokta(x + i, y + j, SAC if (i + j) % 4 else SAC_K, 3)
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = _kat(MOR, 1.0 - 0.015 * j) if (i + j) % 5 else MOR_K
                if yz == "on" and j < 4 and abs(i - 3.5) < 3.5 - j:
                    renk = PEMBE if abs(i - 3.5) < 2.5 - j else ALTIN
                if yz == "on" and (i, j) in ((3, 6), (4, 6), (2, 7), (5, 7), (3, 8), (4, 8)):
                    renk = ALTIN
                s.nokta(x + i, y + j, renk, 2)
    s.yuz("govde", "ust", MOR)
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = _kat(TEN, 1.03 - 0.02 * j)
                    if j == 8 and (i + (1 if yz == "on" else 0)) % 2 == 0:
                        renk = PEMBE
                    s.nokta(x + i, y + j, renk, 2)
        s.yuz(kol, "ust", MOR)
        s.yuz(kol, "alt", TEN_K)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 10:
                        renk = _kat(MOR_K, 1.0 - 0.02 * j) if (i + j) % 4 else _kat(MOR_K, 0.8)
                    else:
                        renk = _kat(ALTIN, 0.95 if j == 10 else 0.75)
                    s.nokta(x + i, y + j, renk, 2)
        s.yuz(bacak, "alt", _kat(ALTIN, 0.6))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

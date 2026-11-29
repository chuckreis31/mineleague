"""Ak Melek skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/ak_melek.png). Eski skin
skinler.py → ak_melek()'te kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/ak_melek.py) saçı, haleyi, kanatları, kemeri, eteği, omuzlukları ve bileklikleri çizer; skin
aradaki yüzeyleri boyar: açık ten, alında altın yıldız, gök mavisi gözler, gümüş kaşlar ve kakül; beyaz cüppe (önde gök
mavisi şerit, yakada altın), beyaz yenler ve gök mavisi manşet, açık ten eller; beyaz şalvar, altın-beyaz çizme. Dış
katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("f4d8c0")
TEN_K = hex_("dcb69c")
SAC = hex_("e0e4ee")
BEYAZ = hex_("f6f6fc")
GRI = hex_("c8d0e0")
ALTIN = hex_("ffd050")
GOK = hex_("80c8ff")
GOK_K = hex_("3a7ac8")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(1403)
    temel(s, TEN, SAC, hex_("fafaff"), GOK_K, BEYAZ, BEYAZ, TEN, BEYAZ, ALTIN)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(hex_("b8bccc"), hex_("d0d4e0")), dudak=hex_("c88080"), ifade="kararli",
               agiz="ince", sakal=False, kas_satiri=3)
    # Gümüş kakül ve alında altın yıldız (2. satır ortası + üstü)
    for i in range(8):
        s.p("kafa", "on", i, 0, SAC, 2)
        s.p("kafa", "on", i, 1, SAC if i in (0, 1, 2, 5, 6, 7) else TEN, 2)
    s.p("kafa", "on", 3, 2, ALTIN, 1)
    s.p("kafa", "on", 4, 2, ALTIN, 1)
    s.p("kafa", "on", 3, 1, hex_("fff0a0"), 1)
    for yz in ("sag", "sol", "arka", "ust"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                if yz == "ust" or j < 6 or yz == "arka" or i in ((0, 1) if yz == "sol" else (6, 7)):
                    s.nokta(x + i, y + j, SAC if (i + j) % 3 else GRI, 2)
    # Gövde: beyaz cüppe, önde gök mavisi şerit, yakada altın V, yanlarda gri kıvrım
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = GRI if (i + j // 3) % 5 == 0 else BEYAZ
                if yz == "on" and i in (3, 4):
                    renk = GOK if j % 3 else GOK_K
                s.nokta(x + i, y + j, renk, 2)
    for j in range(3):
        s.p("govde", "on", 1 + j, j, ALTIN, 1)
        s.p("govde", "on", 6 - j, j, ALTIN, 1)
    s.yuz("govde", "ust", BEYAZ)
    # Kollar: beyaz yen (gri kıvrım), bilekte gök mavisi manşet, ten el
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 7:
                        renk = GRI if (i + j) % 5 == 0 else BEYAZ
                    elif j < 9:
                        renk = GOK if j == 7 else GOK_K
                    else:
                        renk = _kat(TEN, 1.0 - 0.03 * (j - 9))
                    s.nokta(x + i, y + j, renk, 2)
        s.yuz(kol, "ust", BEYAZ)
        s.yuz(kol, "alt", TEN)
    # Bacaklar: beyaz şalvar, altın kenarlı beyaz çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 7:
                        renk = GRI if (i + j // 2) % 4 == 0 else BEYAZ
                    elif j == 7:
                        renk = ALTIN
                    else:
                        renk = _kat(ALTIN, 0.9) if j == h - 1 else _kat(BEYAZ, 0.97 - 0.03 * (j - 8))
                    s.nokta(x + i, y + j, renk, 2)
        s.yuz(bacak, "alt", _kat(ALTIN, 0.7))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

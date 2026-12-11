"""Örümcek Kraliçe skini (64x64; araclar/skinler.py → textures/skin/orumcek_kralice.png). Parti 21.

Soluk ten, uzun siyah saç, kızıl dudak; siyah-kızıl elbise (göğüste kızıl örümcek işareti), uzun siyah eldiven, siyah
çorap ve çizme. Dış katmanlar boş: taç, sivri omuzluk ve etek 3B modelde (araclar/model/orumcek_kralice.py).
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("e8d0d0")
TEN_K = hex_("c0a8a8")
SAC = hex_("0a0410")
SIYAH = hex_("1a0620")
KIZIL = hex_("c01830")
KIZIL_A = hex_("ff4060")


def skin():
    s = Skin(2102)
    temel(s, TEN, SAC, hex_("f4ecec"), hex_("4a0a20"), SIYAH, SIYAH, SIYAH, SIYAH, SIYAH)
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kizgin", agiz="ince", sakal=False)
    s.p("kafa", "on", 3, 6, KIZIL, 1)
    s.p("kafa", "on", 4, 6, KIZIL, 1)
    for yz in ("sag", "sol", "arka"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                if yz == "arka" or j > 3 and (i < 2 if yz == "sag" else i > w - 3):
                    s.nokta(x + i, y + j, SAC, 3)
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = SIYAH
                if yz == "on" and j < 3 and 2 <= i <= 5:
                    renk = TEN
                if (i + j) % 6 == 0:
                    renk = hex_("2a0a30")
                s.nokta(x + i, y + j, renk, 3)
    for (i, j) in ((3, 5), (4, 5), (3, 6), (4, 6), (2, 4), (5, 4), (2, 7), (5, 7)):
        s.p("govde", "on", i, j, KIZIL_A if j in (5, 6) else KIZIL, 1)
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    s.nokta(x + i, y + j, TEN if j < 3 else (KIZIL if j == 3 else SIYAH), 3)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    s.nokta(x + i, y + j, KIZIL if j == 8 else SIYAH, 3)
    for yz in ("ceket", "sapka", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(yz, None)
    return s.im

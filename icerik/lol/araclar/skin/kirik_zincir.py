"""Sylas skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/kirik_zincir.png). Özgün çizim.

3B ek parçalar (araclar/model/kirik_zincir.py) bileklerdeki demir prangaları ve sarkan kırık zincirleri, göğüsten geçen
kayışı, kemeri, sol omuzdaki yırtık pelerin parçasını ve ensedeki dağınık saç tutamını çizer; skin aradaki yüzeyleri boyar:
koyu kahve dağınık saç (alna düşen perçem), kirli sakal, kızgın kaşlar ve buz mavisi gözler, yırtık lacivert kolsuz
gömlek (yaka yarığı, yamalar), çıplak kaslı kollar (bilekte pranga izi), eskimiş kahve pantolon, koyu çizme. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("c89878")
TEN_K = hex_("9c6e52")
TEN_A = hex_("e0b294")
SAC = hex_("3a2a22")
SAC_A = hex_("5a4434")
SAC_K = hex_("21170f")
GOZ = hex_("f4f8ff")
IRIS = hex_("6fc8ff")
GOMLEK = hex_("2c3a5a")
GOMLEK_K = hex_("1a2440")
GOMLEK_A = hex_("44567c")
PANTOLON = hex_("5a4232")
PANTOLON_K = hex_("3c2a1e")
CIZME = hex_("2a2220")
CIZME_A = hex_("4a3c34")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(75)
    temel(s, TEN, SAC, GOZ, IRIS, GOMLEK, TEN, TEN, PANTOLON, CIZME)
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kizgin", agiz="ince", sakal=True, kas_satiri=2)
    # Dağınık saç: üstte açık-koyu tutamlar, arkada uzun, alna düşen perçem (sol üst)
    for yz in ("ust", "arka"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                renk = SAC_A if (i * 3 + j * 2) % 5 == 0 else SAC_K if (i + j * 3) % 7 == 0 else SAC
                if yz == "arka" and j >= 6:
                    renk = _kat(renk, 0.85)
                s.nokta(x + i, y + j, renk, 2)
    for i, j in ((1, 2), (2, 2), (1, 3)):
        s.p("kafa", "on", i, j, SAC_A if i == 1 else SAC, 1)
    for i in range(8):
        s.p("kafa", "on", i, 1, SAC_A if i % 3 == 0 else SAC, 1)
    # Kirli sakal: çene ve yanak altı koyu nokta deseni
    for i in range(8):
        s.p("kafa", "on", i, 7, _kat(SAC, 1.15) if i % 2 else _kat(TEN_K, 0.8), 1)
    for i in (0, 1, 6, 7):
        s.p("kafa", "on", i, 6, _kat(TEN_K, 0.85), 1)
    # Gövde: yırtık lacivert kolsuz gömlek; önde yaka yarığı (ten), bir yama, alt kenar yırtık; kenarda dikiş
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = _kat(GOMLEK, 1.04 - 0.01 * j) if (i + j) % 4 else GOMLEK_K
                if yz == "on":
                    if j <= 3 and 3 <= i <= 4 or j <= 1 and 2 <= i <= 5:
                        renk = TEN if j > 0 else TEN_K            # yaka yarığından göğüs
                    elif 7 <= j <= 9 and 5 <= i <= 6:
                        renk = GOMLEK_A                           # yama
                    elif j == 11 and i % 3 == 1:
                        renk = PANTOLON_K                         # yırtık alt kenar
                elif yz == "arka" and j in (3, 4) and i in (1, 6):
                    renk = GOMLEK_A
                s.nokta(x + i, y + j, renk, 2)
    s.yuz("govde", "ust", GOMLEK_K)
    # Kollar: çıplak, omuzda ışık, dirsekte gölge, bilekte (prangaların altında) sürtünme izi
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = _kat(TEN_A if j < 2 else TEN, 1.03 - 0.015 * j)
                    if j == 0:
                        renk = GOMLEK_K                           # kolsuz gömleğin omuz kenarı
                    elif j == 5 and yz == "arka":
                        renk = TEN_K
                    elif j in (8, 9):
                        renk = _kat(TEN_K, 0.9)                   # pranga izi
                    s.nokta(x + i, y + j, renk, 2)
        s.yuz(kol, "ust", GOMLEK_K)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: eskimiş kahve pantolon (diz yaması), koyu çizme (üst kıvrık kenar)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 8:
                        renk = PANTOLON if (i + j // 2) % 3 else PANTOLON_K
                        if yz == "on" and j in (4, 5) and i in (1, 2):
                            renk = _kat(PANTOLON, 1.2)
                    elif j == 8:
                        renk = CIZME_A
                    else:
                        renk = CIZME if (i + j) % 3 else _kat(CIZME, 1.2)
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", _kat(CIZME, 0.7))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

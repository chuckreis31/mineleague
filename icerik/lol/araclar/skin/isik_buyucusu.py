"""Işık Büyücüsü skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/isik_buyucusu.png).

3B ek parçalar (araclar/model/isik_buyucusu.py) saç kabuğu / perçem / uzun saç, alın bandı ve yıldız, yaka, broş, kemer,
önde-arkada etek ve çan yenleri çizer; skin aradaki yüzeyleri boyar: yüz (açık ten, gök mavisi göz, ince gülümseme), saç
çizgisi ve yanlar, beyaz cüppe gövdesi (ortada altın şerit, göğüste ince altın işleme), beyaz kollar ve açık ten eller,
beyaz etek altı (bacaklar: kıvrımlı beyaz, altın kenar) ve altın sandalet. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("f0c8a4")
TEN_K = hex_("d6a682")
SAC = hex_("f6da80")
SAC_K = hex_("cea44a")
BEYAZ = hex_("f6f4fc")
BEYAZ_K = hex_("d2d0e4")
ALTIN = hex_("fac848")
ALTIN_K = hex_("c48a28")
MAVI = hex_("3a8ad8")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(5)
    temel(s, TEN, SAC, hex_("ffffff"), MAVI, BEYAZ, BEYAZ, TEN, BEYAZ, ALTIN)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(hex_("c89a50"), hex_("e0b868")), dudak=hex_("d07c74"), ifade="duz", agiz="ince",
               sakal=False, kas_satiri=3)
    # Yanak pembeliği
    s.p("kafa", "on", 1, 5, hex_("f0b4a0"), 1)
    s.p("kafa", "on", 6, 5, hex_("f0b4a0"), 1)
    # Saç: yanlar ve arka tümüyle saç (3B saç örter ama aralarda görünür)
    for yz in ("sag", "sol", "arka"):
        for j in range(8):
            for i in range(8):
                if yz == "arka" or j < 3 or i in ((0, 1) if yz == "sol" else (6, 7)):
                    s.p("kafa", yz, i, j, SAC if (i + j) % 3 else SAC_K, 3)
    s.yuz("kafa", "ust", SAC)
    # Gövde: beyaz cüppe, ortada altın şerit, göğüste V işleme, yanlar biraz gölgeli
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = _kat(BEYAZ, 1.0 - 0.012 * j) if (i + j // 3) % 4 else BEYAZ_K
                s.nokta(x + i, y + j, renk, 3)
    s.sutun("govde", "on", 3, ALTIN, 6, 12)
    s.sutun("govde", "on", 4, ALTIN, 6, 12)
    for j, (a, b) in enumerate(((1, 6), (2, 5))):
        s.p("govde", "on", a, j + 1, ALTIN, 2)
        s.p("govde", "on", b, j + 1, ALTIN, 2)
    s.yuz("govde", "ust", BEYAZ)
    # Kollar: beyaz kol, dirsekte altın şerit, eller açık ten
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 9:
                        renk = _kat(BEYAZ, 1.02 - 0.02 * j) if (i + j) % 4 else BEYAZ_K
                    else:
                        renk = _kat(TEN, 1.04 - 0.05 * (j - 9))
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 4, ALTIN)
        s.yuz(kol, "ust", BEYAZ)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: etek altı beyaz kıvrımlı, iki altın kenar şeridi, altın sandalet
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 9:
                        renk = BEYAZ_K if (i + (j // 2)) % 3 == 0 else _kat(BEYAZ, 1.0 - 0.015 * j)
                    elif j == 9:
                        renk = ALTIN
                    else:
                        renk = ALTIN_K if (i + j) % 2 else ALTIN
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", ALTIN_K)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

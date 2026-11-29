"""Tilki Büyücü skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/tilki_buyucu.png).

3B ek parçalar (araclar/model/tilki_buyucu.py) saç kabuğu / perçem / sırttaki saç, kulaklar, korse, kuşak ve fiyonk,
kısa etekler, yenler, kuyruk ve süzülen küreyi çizer; skin aradaki yüzeyleri boyar: açık ten, kehribar gözler, yanaklarda
üçer koyu tilki çizgisi, pembe yanak; siyah saç yanları; kızıl-pembe giysi gövdesi (beyaz şerit); kızıl-pembe kollar ve
açık ten eller; açık ten diz üstü, beyaz diz çorabı ve pembe bağ, kızıl-pembe ayakkabı. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("f4d2bc")
TEN_K = hex_("dcb09a")
SAC = hex_("1e1828")
SAC_A = hex_("4e4870")
KEHRIBAR = hex_("e8a830")
KIZIL = hex_("c42854")
KIZIL_K = hex_("7c1436")
BEYAZ = hex_("faf6f8")
PEMBE = hex_("ff96c4")
CIZGI = hex_("6a3a3a")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(9)
    temel(s, TEN, SAC, hex_("fff8e8"), KEHRIBAR, KIZIL, KIZIL, TEN, TEN, KIZIL)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(SAC, SAC_A), dudak=hex_("d8687c"), ifade="duz", agiz="ince", sakal=False, kas_satiri=3)
    # Kehribar gözler (iç köşe koyu), pembe yanak, yanaklarda üçer tilki çizgisi
    s.p("kafa", "on", 2, 4, KEHRIBAR, 1)
    s.p("kafa", "on", 5, 4, KEHRIBAR, 1)
    s.p("kafa", "on", 1, 4, hex_("fff8e8"), 1)
    s.p("kafa", "on", 6, 4, hex_("fff8e8"), 1)
    for i in (0, 7):
        s.p("kafa", "on", i, 5, CIZGI, 1)
        s.p("kafa", "on", i, 6, CIZGI, 1)
    s.p("kafa", "on", 1, 6, CIZGI, 1)
    s.p("kafa", "on", 6, 6, CIZGI, 1)
    s.p("kafa", "on", 1, 5, PEMBE, 1)
    s.p("kafa", "on", 6, 5, PEMBE, 1)
    # Saç yanları ve arka
    for yz in ("sag", "sol", "arka"):
        for j in range(8):
            for i in range(8):
                if yz == "arka" or j < 3 or i in ((0, 1) if yz == "sol" else (6, 7)):
                    s.p("kafa", yz, i, j, SAC_A if (i * 2 + j) % 6 == 0 else SAC, 3)
    s.yuz("kafa", "ust", SAC)
    # Gövde: kızıl-pembe, ortada beyaz şerit, yanlarda koyu
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = _kat(KIZIL, 1.05 - 0.02 * j) if (i + j // 2) % 4 else KIZIL_K
                s.nokta(x + i, y + j, renk, 3)
    s.sutun("govde", "arka", 3, BEYAZ, 0, 12)
    s.sutun("govde", "arka", 4, BEYAZ, 0, 12)
    s.yuz("govde", "ust", KIZIL)
    # Kollar: kızıl-pembe, dirsekte beyaz şerit, eller açık ten
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = (_kat(KIZIL, 1.06 - 0.02 * j) if (i + j) % 4 else KIZIL_K) if j < 9 else _kat(TEN, 1.02 - 0.05 * (j - 9))
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 4, BEYAZ)
        s.yuz(kol, "ust", KIZIL)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: açık ten (etek altı), beyaz diz çorabı + pembe bağ, kızıl-pembe ayakkabı
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 4:
                        renk = _kat(TEN, 1.0 - 0.02 * j)
                    elif j == 4:
                        renk = PEMBE
                    elif j < 10:
                        renk = _kat(BEYAZ, 1.0 - 0.02 * (j - 5)) if (i + j) % 5 else hex_("e4dce0")
                    else:
                        renk = KIZIL if j == 10 else KIZIL_K
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", KIZIL_K)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

"""Hançer Dansçısı skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/hancer_dansci.png). Eski skin
skinler.py → hancer_dansci()'nda kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/hancer_dansci.py) saçı, kemeri, çapraz kayışları, kalça kınlarını, bilek kaftanını, omuzluğu ve
çizme ağzını çizer; skin aradaki yüzeyleri boyar: kızıl kakül, yeşil gözler, sol gözün üstünden yanağa inen yara izi, ince
dudak; kara deri yelek (dikişli, yakası açık), kolsuz omuzda ten, önkolda kara deri eldiven ve kızıl bant, kara deri
pantolon, diz boyu kara çizme (kızıl bağcık). Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("f0c8a8")
TEN_K = hex_("d0a080")
KIZIL_SAC = hex_("b8202e")
KIZIL_SAC_K = hex_("6a0e18")
DERI = hex_("1c1c24")
DERI_A = hex_("34323e")
KIZIL = hex_("b8202e")
YARA = hex_("b0605a")
ALTIN = hex_("ffd860")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(14)
    temel(s, TEN, KIZIL_SAC, hex_("f4f4f0"), hex_("2a9a5a"), DERI, TEN, DERI, DERI, hex_("120c10"))
    insan_yuzu(s, TEN, TEN_K, KIZIL_SAC, kas=(hex_("7a1a20"), hex_("a02a30")), dudak=hex_("b0404a"), ifade="kararli",
               agiz="ince", sakal=False, kas_satiri=3)
    # Kakül: üst iki satır ve sağ alın köşesi kızıl
    for i in range(8):
        s.p("kafa", "on", i, 0, KIZIL_SAC, 2)
        s.p("kafa", "on", i, 1, KIZIL_SAC if i not in (3, 4) else KIZIL_SAC_K, 2)
    for i in (0, 1, 6, 7):
        s.p("kafa", "on", i, 2, KIZIL_SAC, 2)
    # Yara izi: sol gözün (resmin sağı) üstünden yanağa dikey
    for j in (2, 3, 5):
        s.p("kafa", "on", 5, j, YARA, 1)
    # Gövde: kara deri yelek, önde dikiş çizgileri, V yaka (ten), kemer altı deri
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = DERI_A if (i in (2, 5) and j % 2 == 0 and yz == "on") else (DERI if (i + j) % 5 else _kat(DERI_A, 0.9))
                s.nokta(x + i, y + j, renk, 3)
    for j in range(4):
        for i in range(3 - j, 5 + j - 0):
            if 3 - j < i < 4 + j and j < 3:
                s.p("govde", "on", i, j, TEN, 2)
    s.yuz("govde", "ust", DERI)
    # Kollar: omuz-üst kol ten, önkolda kara deri eldiven, bilekte kızıl bant (3B kaftan üstte), el deri
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 5:
                        renk = _kat(TEN, 1.02 - 0.02 * j)
                    elif j == 5:
                        renk = KIZIL
                    else:
                        renk = DERI if (i + j) % 4 else DERI_A
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", TEN)
        s.yuz(kol, "alt", DERI)
    # Bacaklar: kara deri pantolon, dizden aşağı çizme (kızıl bağcık önde)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 6:
                        renk = DERI_A if (i + j // 2) % 4 == 0 else DERI
                    else:
                        renk = _kat(hex_("16121a"), 1.1 - 0.04 * (j - 6))
                    s.nokta(x + i, y + j, renk, 3)
        for j in range(7, 11):                # önde çapraz bağcık (zikzak)
            s.p(bacak, "on", 1 if j % 2 else 2, j, KIZIL, 1)
            s.p(bacak, "on", 2 if j % 2 else 1, j, hex_("5a0a12"), 1)
        s.yuz(bacak, "alt", hex_("0e0a0e"))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

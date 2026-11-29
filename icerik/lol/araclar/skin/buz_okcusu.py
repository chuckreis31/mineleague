"""Buz Okçusu skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/buz_okcusu.png).

3B ek parçalar (araclar/model/buz_okcusu.py) kapüşonu, kürk yakayı, kemeri, sadağı, parka eteğini, manşet ve çizme ağzını
çizer; skin aradaki yüzeyleri boyar: yüz (açık ten, buz mavisi göz, yanaklarda üçer piksellik buz deseni, kapüşon altından
taşan koyu perçem), kapitone gece mavisi parka (önde kürk kenarlı yarık, gümüş-kristal düğmeler, göğüste soldan sağa deri
sadak kayışı), parka kolları ve deri eldiven, koyu pantolon ve deri çizme. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("ecd0b4")
TEN_K = hex_("cfa98a")
SAC = hex_("1e1e2a")
PARKA = hex_("224680")
PARKA_A = hex_("2e5a9c")
PARKA_K = hex_("12264c")
KURK = hex_("e8e2d4")
BUZ = hex_("96deff")
BUZ_A = hex_("e2f8ff")
DERI = hex_("68462c")
DERI_K = hex_("3e281a")
PANTOLON = hex_("2a3446")
PANTOLON_K = hex_("1c2230")
GUMUS = hex_("c4ced8")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def _parka(s, parca, yz, j0=0, j1=12):
    """Kapitone parka: üç sütunda bir koyu dikiş, dört satırda bir yatay dikiş, aşağı koyulaşma."""
    x, y, w, h = PARCALAR[parca][yz]
    for j in range(j0, min(h, j1)):
        for i in range(w):
            dikis = (i + (1 if yz in ("on", "arka") else 0)) % 3 == 0 or j % 4 == 3
            renk = PARKA_K if dikis else _kat(PARKA_A if (i + j) % 5 == 0 else PARKA, 1.06 - 0.02 * j)
            s.nokta(x + i, y + j, renk, 3)


def skin():
    s = Skin(2401)
    temel(s, TEN, SAC, hex_("f4f8ff"), hex_("4ab8f0"), PARKA, PARKA, DERI, PANTOLON, DERI_K)
    # --- Yüz: açık ten, kararlı düz kaş, buz mavisi göz; kapüşon altından alına düşen koyu perçem; yanakta buz deseni ----
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kararli", agiz="ince", sakal=False, kas_satiri=2)
    for i in (0, 1, 2, 5, 6, 7):
        s.p("kafa", "on", i, 1, SAC, 2)
    s.p("kafa", "on", 3, 2, SAC, 2)                       # perçemin ucu
    for i, j, c in ((0, 5, BUZ), (1, 6, BUZ_A), (0, 6, BUZ), (7, 5, BUZ), (6, 6, BUZ_A), (7, 6, BUZ)):
        s.p("kafa", "on", i, j, c, 1)
    # --- Gövde: kapitone parka, önde kürk kenarlı yarık, kristal düğmeler, soldan sağa sadak kayışı ------------------
    for yz in ("on", "arka", "sag", "sol"):
        _parka(s, "govde", yz)
    s.yuz("govde", "ust", PARKA_K)
    for j in range(12):
        s.p("govde", "on", 3, j, KURK, 3)                 # yarığın kürk kenarı
        s.p("govde", "on", 4, j, _kat(KURK, 0.86), 3)
    for j in (2, 5):
        s.p("govde", "on", 3, j, GUMUS, 1)
        s.p("govde", "on", 4, j, BUZ, 1)
    for j in range(8):                                    # kayış: sol omuzdan (i=7) sağ kalçaya (i=0)
        i = 7 - j
        s.p("govde", "on", i, j, DERI, 2)
        if i - 1 >= 0:
            s.p("govde", "on", i - 1, j, DERI_K, 2)
    for j in range(12):                                   # sırtta kayışın devamı (sadak altında)
        i = min(7, j * 7 // 11)
        s.p("govde", "arka", i, j, DERI_K, 2)
    # --- Kollar: parka kolu, dirsekte yatay dikiş, deri eldiven ----------------------------------------------------
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            _parka(s, kol, yz, 0, 8)
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(8, 12):
                for i in range(w):
                    s.nokta(x + i, y + j, DERI if (i + j) % 4 else DERI_K, 3)
        s.yuz(kol, "ust", PARKA_K)
        s.yuz(kol, "alt", DERI_K)
    # --- Bacaklar: koyu pantolon (eteğin altında), deri çizme (kürk ağzın altında) ---------------------------------
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 8:
                        renk = PANTOLON_K if (i + j // 3) % 4 == 0 else PANTOLON
                    else:
                        renk = _kat(DERI, 1.1 - 0.08 * (j - 8)) if not (j == 11) else DERI_K
                    s.nokta(x + i, y + j, renk, 3)
        s.satir(bacak, "on", 10, _kat(DERI, 1.25), 1, 3)
        s.yuz(bacak, "alt", DERI_K)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

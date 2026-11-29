"""Kara Melek skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/kara_melek.png).

3B ek parçalar (araclar/model/kara_melek.py) saç kabuğu / perçem / uzun saç, taç, korse ve yeşil taş, kuşak, etekler,
yenler ve kanatları çizer; skin aradaki yüzeyleri boyar: soluk leylak ten, parlayan yeşil gözler (göz akı da yeşil ışık),
koyu mor dudak, yanlarda ve arkada siyah saç; koyu mor elbise gövdesi (yanlarda mor dikiş), koyu mor dar kollar ve soluk
eller, etek altında koyu mor bacaklar ve kara çizmeler. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("cdb8de")
TEN_K = hex_("a892bc")
SAC = hex_("281c34")
SAC_A = hex_("4a3462")
YESIL = hex_("4ae880")
YESIL_A = hex_("c4ffd6")
KOYU = hex_("3e1c5c")
KOYU_K = hex_("220e34")
MOR = hex_("8a46c8")
CIZME = hex_("1a1022")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(23)
    temel(s, TEN, SAC, YESIL_A, YESIL, KOYU, KOYU, TEN, KOYU, CIZME)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(SAC, SAC_A), dudak=hex_("5a2a6a"), ifade="kararli", agiz="ince", sakal=False)
    # Gözler: yeşil ışık (göz akı da parlak yeşil, iç köşe koyu)
    for i, c in ((1, YESIL_A), (2, YESIL), (5, YESIL), (6, YESIL_A)):
        s.p("kafa", "on", i, 4, c, 1)
    s.p("kafa", "on", 2, 5, _kat(YESIL, 0.55), 1)
    s.p("kafa", "on", 5, 5, _kat(YESIL, 0.55), 1)
    # Saç: yanlar ve arka siyah (mor parıltı)
    for yz in ("sag", "sol", "arka"):
        for j in range(8):
            for i in range(8):
                if yz == "arka" or j < 3 or i in ((0, 1) if yz == "sol" else (6, 7)):
                    s.p("kafa", yz, i, j, SAC_A if (i * 2 + j) % 5 == 0 else SAC, 3)
    s.yuz("kafa", "ust", SAC)
    # Gövde: koyu mor elbise, yanlarda mor dikiş, boyun altında V yaka (ten)
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = _kat(KOYU, 1.06 - 0.02 * j) if (i + j // 2) % 4 else KOYU_K
                s.nokta(x + i, y + j, renk, 3)
        if yz in ("sag", "sol"):
            s.sutun("govde", yz, 1, MOR, 0, 12)
    for j, (a, b) in enumerate(((3, 5), (3, 5))):
        s.p("govde", "on", a, j, TEN, 2)
        s.p("govde", "on", a + 1, j, TEN, 2)
    s.yuz("govde", "ust", KOYU)
    # Kollar: koyu mor dar kol, bilekte mor çizgi, soluk eller
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 10:
                        renk = _kat(KOYU, 1.08 - 0.03 * j) if (i + j) % 3 else KOYU_K
                    else:
                        renk = _kat(TEN, 1.0 - 0.06 * (j - 10))
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", KOYU)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: etek altı koyu mor kıvrım, kara çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    renk = (KOYU_K if (i + j // 2) % 3 == 0 else _kat(KOYU, 1.0 - 0.03 * j)) if j < 8 else _kat(CIZME, 1.2 if i == 1 else 1.0)
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", CIZME)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

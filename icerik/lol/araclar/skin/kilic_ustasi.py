"""Kılıç Ustası skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/kilic_ustasi.png). Eski skin
skinler.py → kilic_ustasi()'nda kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/kilic_ustasi.py) hasır şapkayı, bez maskeyi, atkıyı, kuşağı, eteği, pelerini, kını ve
bileklikleri çizer; skin aradaki yüzeyleri boyar: yeşil ışıklı keskin gözler ve sert kaşlar (maskenin üstünde kalan tek
yüz), maske kumaşının yanlara sarılması, çapraz yakalı koyu yeşil cüppe, yeşil kollar ve bej kol sargıları, koyu deri
eldiven, yeşil şalvar, baldırda bej dolak, koyu çizme. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("e0b890")
TEN_K = hex_("c0946c")
SAC = hex_("2a2018")
YESIL = hex_("2e6a3a")
YESIL_K = hex_("1a3a22")
YESIL_A = hex_("4a8a56")
MASKE = hex_("3a6a46")
SARGI = hex_("d8ccaa")
SARGI_K = hex_("a89a78")
ALTIN = hex_("f0c850")
ELDIVEN = hex_("3a2a1a")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(13)
    temel(s, TEN, SAC, hex_("eaf8ea"), hex_("3ae05a"), YESIL, YESIL, ELDIVEN, YESIL_K, hex_("1e140c"))
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kizgin", agiz="ince", sakal=False, kas_satiri=2)
    # Gözler: yeşil ışıklı iris, dış köşede ince yeşil iz
    s.p("kafa", "on", 2, 4, hex_("7aff8a"), 1)
    s.p("kafa", "on", 5, 4, hex_("7aff8a"), 1)
    # Maske kumaşı: 5-7. satırlar önde ve yanlarda (3B maske önü örter; yanlarda kafayı sarar), arkada düğüm
    for yz in ("on", "sag", "sol", "arka"):
        for j in (5, 6, 7):
            for i in range(8):
                s.p("kafa", yz, i, j, MASKE if (i + j) % 3 else _kat(MASKE, 0.8), 2)
    s.p("kafa", "arka", 3, 5, YESIL_K, 1)
    s.p("kafa", "arka", 4, 5, YESIL_K, 1)
    s.p("kafa", "arka", 3, 6, YESIL_A, 1)
    s.p("kafa", "arka", 4, 7, YESIL_A, 1)
    s.yuz("kafa", "alt", MASKE)
    # Gövde: koyu yeşil cüppe, sağdan sola binen yaka (açık yeşil kenar), kuşak altı etek
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = YESIL if (i + j // 3) % 4 else YESIL_K
                if j >= 10:
                    renk = YESIL_K if i % 2 else _kat(YESIL, 0.9)
                s.nokta(x + i, y + j, renk, 3)
    for j in range(8):
        i = min(7, 1 + j)
        s.p("govde", "on", i, j, YESIL_A, 1)
        if i + 1 < 8:
            s.p("govde", "on", i + 1, j, YESIL_K, 1)
    s.yuz("govde", "ust", YESIL_K)
    # Kollar: yeşil yen (omuz koyu), bilekte bej sargı, koyu deri eldiven
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 7:
                        renk = YESIL if (i + j) % 4 else YESIL_K
                    elif j < 9:
                        renk = SARGI if (i + j) % 4 else SARGI_K
                    else:
                        renk = _kat(ELDIVEN, 1.15 - 0.1 * (j - 9))
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 0, YESIL_K)
        s.yuz(kol, "ust", YESIL_K)
        s.yuz(kol, "alt", ELDIVEN)
    # Bacaklar: koyu yeşil şalvar (kıvrımlı), baldırda bej dolak, koyu çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 6:
                        renk = YESIL_K if (i + j // 2) % 3 == 0 else _kat(YESIL, 0.8)
                    elif j < 10:
                        renk = SARGI_K if j % 2 and i % 2 else SARGI
                    else:
                        renk = _kat(hex_("2a1c12"), 1.1 - 0.1 * (j - 10))
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", hex_("1a120c"))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

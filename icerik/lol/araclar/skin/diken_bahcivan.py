"""Diken Bahçıvan skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/diken_bahcivan.png).

3B ek parçalar (araclar/model/diken_bahcivan.py) bordo saç kabuğu ve uzun saç, saçtaki dikenler ve çiçek, yaprak omuzluk,
yaprak etek ve sırttaki sarmaşık pelerinini çizer; skin aradaki yüzeyleri boyar: yüz (açık ten, yeşil göz, bordo dudak),
yaprak desenli yeşil elbise gövdesi (ortada sarmaşık), kollarda sarılı sarmaşık, açık ten eller, koyu yeşil çorap ve kök
biçimli ayakkabı. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("e8c8a8")
TEN_K = hex_("c8a080")
SAC = hex_("8a1e2e")
SAC_K = hex_("5a1020")
YESIL = hex_("3e9a3a")
YESIL_A = hex_("6cc858")
YESIL_K = hex_("1e5a1c")
ZEYTIN = hex_("5b6e22")
KAHVE = hex_("4a2e18")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(19)
    temel(s, TEN, SAC, hex_("ffffff"), hex_("3ac040"), YESIL, YESIL, TEN, YESIL_K, KAHVE)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(SAC_K, SAC), dudak=hex_("a03050"), ifade="kararli", agiz="ince", sakal=False, kas_satiri=2)
    for yz in ("sag", "sol", "arka"):
        for j in range(8):
            for i in range(8):
                if yz == "arka" or j < 3 or i in ((0, 1) if yz == "sol" else (6, 7)):
                    s.p("kafa", yz, i, j, SAC if (i + 2 * j) % 4 else SAC_K, 3)
    s.yuz("kafa", "ust", SAC)
    # Gövde: yaprak desenli yeşil elbise, ortadan inen sarmaşık
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                d = (i + j // 2) % 4
                renk = YESIL_A if d == 0 else (YESIL_K if d == 3 else _kat(YESIL, 1.04 - 0.02 * j))
                s.nokta(x + i, y + j, renk, 3)
    for j in range(12):
        s.p("govde", "on", 3 + (j // 3) % 2, j, ZEYTIN, 2)
    s.yuz("govde", "ust", YESIL)
    # Kollar: çıplak kol, üstüne sarılı sarmaşık (çapraz şerit)
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    sarmasik = (i + j) % 4 == 0
                    renk = ZEYTIN if sarmasik else _kat(TEN, 1.04 - 0.02 * j)
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 0, YESIL)
            s.satir(kol, yz, 1, YESIL_K)
        s.yuz(kol, "ust", YESIL)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: koyu yeşil çorap, dizde yaprak, kök ayakkabı
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 10:
                        renk = YESIL if (i + j) % 5 == 0 else _kat(YESIL_K, 1.1 - 0.02 * j)
                    else:
                        renk = KAHVE if (i + j) % 2 else _kat(KAHVE, 1.3)
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(bacak, yz, 5, YESIL_A, 1, 3)
        s.yuz(bacak, "alt", KAHVE)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

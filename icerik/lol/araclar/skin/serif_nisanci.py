"""Şerif Nişancı skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/serif_nisanci.png). Eski skin
skinler.py → serif_nisanci()'de kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/serif_nisanci.py) şapka, saç, yaka, kemer, ceket eteği / kuyruğu, apolet, manşet ve çizme
ağzını çizer; skin aradaki yüzeyleri boyar: kararlı genç yüz (mavi göz, ince kaş, koyu saç), lacivert ceket (iki sıra
pirinç düğme, açık önde beyaz gömlek ve mor kravat), lacivert kollar ve koyu mor deri eldiven, koyu gri pantolon, uzun kahve
çizme. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("ecc4a4")
TEN_K = hex_("c89c7c")
SAC = hex_("36221e")
LACI = hex_("2c3c80")
LACI_K = hex_("18204a")
MOR = hex_("6838a0")
MOR_K = hex_("3a1a60")
PIRINC = hex_("c89648")
BEYAZ = hex_("eeeae4")
PANTOLON = hex_("34343e")
CIZME = hex_("5a3622")
CIZME_K = hex_("3a2216")
ELDIVEN = hex_("3a2040")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(20)
    temel(s, TEN, SAC, hex_("f6f2ea"), hex_("3a6ad8"), LACI, LACI, ELDIVEN, PANTOLON, CIZME_K)
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kararli", agiz="ince", sakal=False, kas_satiri=2)
    # Gövde: lacivert ceket; önde açık yaka arasında beyaz gömlek + mor kravat, iki sıra pirinç düğme; arkada dikiş
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = LACI if (i + j // 3) % 4 else _kat(LACI, 0.88)
                if j >= 10:
                    renk = LACI_K
                s.nokta(x + i, y + j, renk, 3)
    for j in range(0, 7):
        for i in (3, 4):
            s.p("govde", "on", i, j, BEYAZ if j < 1 or j > 4 else MOR if i == 3 or j < 4 else MOR_K, 2)
    s.p("govde", "on", 4, 1, MOR, 1)
    for j in (2, 4, 6):
        s.p("govde", "on", 1, j, PIRINC, 1)
        s.p("govde", "on", 6, j, PIRINC, 1)
    for j in range(1, 10):
        s.p("govde", "arka", 3, j, LACI_K, 2)
    s.yuz("govde", "ust", LACI)
    # Kollar: lacivert, dirsekte kıvrım; koyu mor eldiven (manşet 3B)
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 8:
                        renk = LACI if (i + j) % 5 else LACI_K
                    else:
                        renk = _kat(ELDIVEN, 1.1 - 0.06 * (j - 8))
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 5, LACI_K)
        s.yuz(kol, "ust", LACI)
        s.yuz(kol, "alt", ELDIVEN)
    # Bacaklar: koyu gri pantolon, dizden aşağı uzun kahve çizme (ön dikiş, topuk koyu)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 6:
                        renk = PANTOLON if (i + j) % 4 else _kat(PANTOLON, 0.85)
                    elif j < 11:
                        renk = _kat(CIZME, 1.12 - 0.05 * (j - 6))
                    else:
                        renk = CIZME_K
                    s.nokta(x + i, y + j, renk, 3)
            if yz == "on":
                s.sutun(bacak, yz, 1, _kat(CIZME, 0.8), 7, 11)
        s.yuz(bacak, "alt", CIZME_K)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

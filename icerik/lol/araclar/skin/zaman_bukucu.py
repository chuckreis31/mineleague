"""Ekko / Zaman Bükücü skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/zaman_bukucu.png).

3B ek parçalar (araclar/model/zaman_bukucu.py) beyaz dikey saç tepesini, sırttaki zaman çekirdeğini, göğüs kayışını,
kemeri, atkıyı, bileklikleri ve dizlikleri çizer; skin aradaki yüzeyleri boyar: koyu ten, kazınmış yanlar, camgöbeği
parıltılı gözler ve yanakta boya izi; gece laciverdi ceket (camgöbeği dikiş), mor atkı, koyu gri pantolon, kalın bot.
Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("7a4a2c")
TEN_K = hex_("4e2e1a")
SAC = hex_("eeeef4")
CAM = hex_("40f0e0")
CAM_A = hex_("c8fff8")
LACI = hex_("1e2448")
LACI_K = hex_("10142c")
MOR = hex_("7a4ce0")
MOR_K = hex_("3a1c80")
GRI = hex_("3a3a44")
GRI_K = hex_("24242c")
BOT = hex_("2a1a12")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(71)
    temel(s, TEN, SAC, CAM_A, CAM, LACI, LACI, TEN, GRI, BOT)
    insan_yuzu(s, TEN, TEN_K, TEN_K, ifade="kararli", agiz="ince", sakal=False, kas_satiri=3)
    # Saç: yalnız tepede beyaz şerit (3B saç tepesi üstünü örter), yanlar kazınmış (koyu ten)
    s.satir("kafa", "on", 0, SAC, 2, 6)
    s.satir("kafa", "on", 0, TEN_K, 0, 2)
    s.satir("kafa", "on", 0, TEN_K, 6, 8)
    s.satir("kafa", "on", 1, TEN_K, 0, 8)
    for yz in ("sag", "sol"):
        for j in range(0, 7):
            s.satir("kafa", yz, j, _kat(TEN_K, 0.95 if j % 2 else 1.0), 0, 8)
    for j in range(8):
        s.satir("kafa", "arka", j, SAC if j < 2 else _kat(TEN_K, 1.0), 2 if j < 2 else 0, 6 if j < 2 else 8)
    # Yanakta camgöbeği boya izi (sol yanak) ve gözlerin parıltısı
    s.p("kafa", "on", 1, 5, CAM, 1)
    s.p("kafa", "on", 0, 5, _kat(CAM, 0.8), 1)
    # Gövde: lacivert ceket, ortada fermuar (camgöbeği dikiş), boyunda mor atkı, altta kemer gölgesi
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                if j < 2:
                    renk = MOR if (i + j) % 3 else MOR_K
                elif j >= 10:
                    renk = GRI_K
                else:
                    renk = _kat(LACI, 1.05 - 0.02 * j) if (i + j) % 4 else LACI_K
                if yz == "on" and i in (3, 4) and 2 <= j < 10:
                    renk = CAM if i == 3 and j % 2 == 0 else _kat(LACI, 0.8)
                s.nokta(x + i, y + j, renk, 3)
    s.yuz("govde", "ust", MOR)
    # Kollar: ceket kolu, dirsekte camgöbeği şerit, bilekte koyu eldiven
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 8:
                        renk = _kat(LACI, 1.05 - 0.02 * j) if (i + j) % 4 else LACI_K
                        if j == 5:
                            renk = CAM
                    elif j < 10:
                        renk = GRI_K
                    else:
                        renk = _kat(TEN, 0.95)
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", LACI)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: koyu gri pantolon (yanlarda camgöbeği şerit), dizde yama, kalın bot
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 9:
                        renk = GRI if (i + j) % 3 else GRI_K
                        if yz in ("sag", "sol") and i == 1:
                            renk = _kat(CAM, 0.8)
                    else:
                        renk = BOT if j < 11 else _kat(BOT, 0.7)
                    s.nokta(x + i, y + j, renk, 3)
            if yz != "arka":
                s.satir(bacak, yz, 9, GRI_K)
        s.yuz(bacak, "alt", _kat(BOT, 0.6))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

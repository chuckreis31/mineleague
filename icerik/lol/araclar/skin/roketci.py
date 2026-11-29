"""Roketçi skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/roketci.png). Eski skin
skinler.py → roketci()'de kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/roketci.py) saç kabuğu ve dikenleri, gözlük, atkı, fişek kemerleri, şok bobini ve
roketatarı çizer; skin aradaki yüzeyleri boyar: açık tenli, iri camgöbeği gözlü, sol yanağında pembe yıldırım boyası olan
yaramaz yüz (pembe kaş, geniş sırıtış); kömür grisi yelek (pembe biye, fermuar) altında çizgili atlet; çıplak kollarda
pembe-camgöbeği bileklik ve parmaksız eldiven; turuncu yamalı koyu kargo pantolon, kalın tabanlı bot. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("f4d4bc")
TEN_K = hex_("d4a890")
SAC = hex_("ee54ac")
SAC_K = hex_("962468")
YELEK = hex_("3a3c4a")
YELEK_K = hex_("24242e")
PEMBE = hex_("ee54ac")
CAM = hex_("54e8fa")
TURUNCU = hex_("ff9638")
PANTOLON = hex_("2e3038")
BOT = hex_("1e1a20")
ELDIVEN = hex_("2a2a34")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(12)
    temel(s, TEN, SAC, hex_("ffffff"), CAM, YELEK, TEN, ELDIVEN, PANTOLON, BOT)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(SAC_K, SAC), ifade="kizgin", agiz="genis", sakal=False, kas_satiri=2)
    # Göz: iri camgöbeği (iki piksel), sol yanakta (resmin sağı) pembe yıldırım
    for i in (1, 6):
        s.p("kafa", "on", i, 4, CAM, 1)
    for i in (2, 5):
        s.p("kafa", "on", i, 4, _kat(CAM, 0.6), 1)
    for (i, j) in ((6, 5), (7, 5), (6, 6), (7, 7)):
        s.p("kafa", "on", i, j, PEMBE, 1)
    s.p("kafa", "on", 4, 6, hex_("ffffff"), 1)   # sırıtışta diş
    # Gövde: yelek (açık önde çizgili atlet: pembe / beyaz), pembe biye, fermuar
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = YELEK if (i + j) % 5 else YELEK_K
                if j >= 10:
                    renk = PANTOLON
                s.nokta(x + i, y + j, renk, 3)
    for j in range(1, 10):
        for i in (3, 4):
            s.p("govde", "on", i, j, PEMBE if j % 2 else hex_("f0eef4"), 2)
        s.p("govde", "on", 2, j, PEMBE, 1)
        s.p("govde", "on", 5, j, PEMBE, 1)
    s.yuz("govde", "ust", YELEK)
    # Kollar: çıplak, omuzda yelek kenarı, dirsek altında pembe ve camgöbeği bileklikler, parmaksız eldiven
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 2:
                        renk = YELEK
                    elif j < 9:
                        renk = _kat(TEN, 1.0 - 0.015 * j)
                    elif j < 11:
                        renk = ELDIVEN
                    else:
                        renk = TEN_K
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 2, PEMBE)
            s.satir(kol, yz, 7, PEMBE if kol == "sag_kol" else CAM)
        s.yuz(kol, "ust", YELEK)
    # Bacaklar: koyu kargo pantolon, dizde turuncu yama, cep; kalın bot
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 9:
                        renk = PANTOLON if (i + j) % 4 else _kat(PANTOLON, 0.8)
                    elif j == 9:
                        renk = _kat(BOT, 1.6)
                    else:
                        renk = BOT
                    s.nokta(x + i, y + j, renk, 3)
        s.p(bacak, "on", 1, 5, TURUNCU, 1)
        s.p(bacak, "on", 2, 5, TURUNCU, 1)
        s.p(bacak, "on", 1, 6, TURUNCU, 1)
        s.p(bacak, "sag" if bacak == "sag_bacak" else "sol", 1, 3, _kat(PANTOLON, 0.7), 1)
        s.p(bacak, "sag" if bacak == "sag_bacak" else "sol", 2, 3, _kat(PANTOLON, 0.7), 1)
        s.yuz(bacak, "alt", BOT)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

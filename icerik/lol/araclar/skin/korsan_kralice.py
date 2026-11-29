"""Korsan Kraliçe skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/korsan_kralice.png).

3B ek parçalar (araclar/model/korsan_kralice.py) şapkayı, tüyü, saç kütlesini ve bukleleri, kemeri, jaboyu, ceket eteğini,
apoletleri, manşetleri ve çizme konçlarını çizer; skin aradaki yüzeyleri boyar: yüz (açık ten, şapkanın altından alına
düşen kızıl-kahve perçem, yeşil göz, kırmızı dudak, gamze beni, kulakta altın halka), bordo ceketin gövdesi (önde iki sıra
altın düğme, beyaz gömlek yakası), bordo kollar ve deri eldiven, kahve tozluk, yüksek deri çizme. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("f2d0b6")
TEN_K = hex_("d8a88c")
SAC = hex_("8a381e")
SAC_A = hex_("b8582e")
BORDO = hex_("801a2c")
BORDO_A = hex_("a42c40")
BORDO_K = hex_("4a0e1a")
ALTIN = hex_("ecbc48")
GOMLEK = hex_("eeeae2")
DERI = hex_("6e4628")
DERI_K = hex_("402818")
TOZLUK = hex_("3a2a24")
DUDAK = (196, 40, 56, 255)


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(4501)
    temel(s, TEN, SAC, hex_("f6f6f2"), hex_("2e9a5a"), BORDO, BORDO, DERI, TOZLUK, DERI_K)
    insan_yuzu(s, TEN, TEN_K, SAC, dudak=DUDAK, ifade="duz", agiz="genis", sakal=False, kas_satiri=3,
               kas=((92, 36, 20, 255), (128, 56, 30, 255)))
    for i in range(8):                                         # alına düşen perçem (yana taranmış)
        s.p("kafa", "on", i, 1, SAC_A if i in (1, 4) else SAC, 2)
    for i in (0, 1, 2):
        s.p("kafa", "on", i, 2, SAC, 2)
    s.p("kafa", "on", 6, 6, (96, 52, 40, 255), 0)              # dudak kenarında ben
    for yz in ("sag", "sol"):                                  # saç yanlarda uzun, kulakta altın halka
        for j in range(8):
            s.p("kafa", yz, 7 if yz == "sag" else 0, j, SAC, 2)
            s.p("kafa", yz, 6 if yz == "sag" else 1, j, SAC_A if j % 3 == 0 else SAC, 2)
        s.p("kafa", yz, 3 if yz == "sag" else 4, 5, ALTIN, 0)
    # --- Gövde: bordo ceket, beyaz gömlek yakası (V), iki sıra altın düğme, belde koyu kuşak --------------------------
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = BORDO_A if (i + j) % 5 == 0 else _kat(BORDO, 1.06 - 0.02 * j)
                if yz == "on" and j < 5 and abs(i - 3.5) < 2.5 - j * 0.5:
                    renk = GOMLEK
                s.nokta(x + i, y + j, renk, 3)
    for j in (4, 6, 10):
        s.p("govde", "on", 2, j, ALTIN, 1)
        s.p("govde", "on", 5, j, ALTIN, 1)
    s.yuz("govde", "ust", BORDO_K)
    # --- Kollar: bordo, dirsekte koyu kıvrım, deri eldiven -----------------------------------------------------------
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = DERI if j >= 10 else (BORDO_A if (i + j) % 5 == 0 else _kat(BORDO, 1.04 - 0.02 * j))
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 5, BORDO_K)
        s.yuz(kol, "ust", BORDO_K)
        s.yuz(kol, "alt", DERI_K)
    # --- Bacaklar: kahve tozluk (üstte), yüksek deri çizme (konçtan aşağı) --------------------------------------------
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 4:
                        renk = _kat(TOZLUK, 1.15) if (i + j) % 4 == 0 else TOZLUK
                    else:
                        renk = _kat(DERI, (1.12 - 0.04 * (j - 4)) * (1.2 if (yz == "on" and i == 1) else 1.0))
                        if j == 11:
                            renk = DERI_K
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", DERI_K)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

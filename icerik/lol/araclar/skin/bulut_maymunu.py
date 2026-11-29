"""Bulut Maymunu skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/bulut_maymunu.png). Eski skin
skinler.py → bulut_maymunu()'nda kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/bulut_maymunu.py) ağzı, kaşı, kulakları, tepe kürkünü, taç bandını, kuyruğu, göğüs plakasını,
kemeri, peştamalı, omuzluğu, bilekliği ve bacak zırhını çizer; skin aradaki yüzeyleri boyar: kahve kürkle çevrili krem maymun
yüzü (kalp biçimli yüz hattı), altın-kehribar gözler, kürk kafa; kızıl lake pullu gövde yanları ve sırt (sırtta altın bulut),
kızıl kollar, kürk önkol ve koyu avuç; kızıl şalvar, kürk baldır ve koyu ayak. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

KURK = hex_("8a6038")
KURK_K = hex_("54361c")
KURK_A = hex_("b0885a")
YUZ = hex_("ecc89c")
YUZ_K = hex_("c49c74")
ALTIN = hex_("f6c43e")
KIZIL = hex_("b02818")
KIZIL_K = hex_("5a0a04")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def _kurk(i, j):
    return KURK if (i + 2 * j) % 5 else (KURK_K if j % 2 else KURK_A)


def skin():
    s = Skin(36)
    temel(s, YUZ, KURK, hex_("fff4d0"), hex_("d89818"), KIZIL, KIZIL, KURK, KIZIL_K, KURK_K)
    insan_yuzu(s, YUZ, YUZ_K, KURK, kas=(KURK_K, KURK), ifade="kizgin", agiz="genis", sakal=False, kas_satiri=2)
    # Kafa: kürk (tepe, arka, yanlar); önde kalp biçimli krem yüz, kenarlar kürk
    for yz in ("ust", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                s.nokta(x + i, y + j, _kurk(i, j), 3)
    for j in range(8):
        for i in range(8):
            yuz_ici = (j >= 2 and 1 <= i <= 6) or (j == 1 and i in (2, 3, 4, 5))
            if j >= 6 and i in (0, 7):
                yuz_ici = False
            if not yuz_ici:
                s.p("kafa", "on", i, j, _kurk(i, j), 3)
    # Gözler kehribar, göz çevresi koyu krem
    for i in (1, 6):
        s.p("kafa", "on", i, 4, hex_("fff4d0"), 1)
    for i in (2, 5):
        s.p("kafa", "on", i, 4, hex_("d89818"), 1)
    # Gövde: kızıl lake pul zırh, sırtta altın bulut
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = KIZIL if (i + (j % 2)) % 2 else _kat(KIZIL, 0.8)
                if j % 3 == 2:
                    renk = KIZIL_K
                if yz == "arka" and ((j == 4 and i in (1, 2, 5, 6)) or (j == 3 and i in (2, 5)) or (j == 5 and i in (3, 4))):
                    renk = ALTIN
                s.nokta(x + i, y + j, renk, 3)
    s.yuz("govde", "ust", KIZIL)
    # Kollar: kızıl kol, önkol kürk, avuç koyu
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 5:
                        renk = KIZIL if (i + j) % 3 else KIZIL_K
                    elif j < 10:
                        renk = _kurk(i, j)
                    else:
                        renk = _kat(KURK_K, 1.1)
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", KIZIL)
        s.yuz(kol, "alt", KURK_K)
    # Bacaklar: kızıl şalvar, kürk baldır, koyu ayak
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 6:
                        renk = KIZIL if (i + j // 2) % 3 else KIZIL_K
                    elif j < 10:
                        renk = _kurk(i, j)
                    else:
                        renk = KURK_K
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", _kat(KURK_K, 0.8))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

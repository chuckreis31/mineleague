"""Eğilmez Mızrak skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/egilmez_mizrak.png).

3B ek parçalar (araclar/model/egilmez_mizrak.py) kapalı tunç miğferi, sorgucu, göğüs zırhını, kemeri, deri şeritli
eteği, pelerini, omuzlukları, bilekliği ve baldırlığı çizer; skin aradaki yüzeyleri boyar: miğferin T yarığından görünen
sert, koyu sakallı yüz (yanık ten, koyu kaş, kor gözler), tunç lamel gövde yanları, kızıl tunik kollar ve deri sarılı
bilek, kızıl tunik + deri şerit uyluk, tunç baldırlık, kayış sandalet. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("b88058")
TEN_K = hex_("8a5a3a")
SAC = hex_("2a1a12")
TUNC = hex_("c07a30")
TUNC_K = hex_("7a4a1c")
ALTIN = hex_("f0b840")
KIZIL = hex_("b0281a")
KIZIL_K = hex_("6a140c")
DERI = hex_("6a4024")
DERI_K = hex_("3a2414")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(70)
    temel(s, TEN, SAC, hex_("f0e8dc"), hex_("ff8a2a"), TUNC, KIZIL, TEN, KIZIL_K, DERI_K)
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kizgin", agiz="ince", sakal=True, kas_satiri=3)
    # Koyu kısa sakal (5-7. satır), ağız çevresi boş; yanlarda sakal favorisi
    for j in (5, 6, 7):
        for i in range(8):
            if j == 5 and 2 < i < 5:
                continue
            if j == 6 and i in (3, 4):
                continue
            s.p("kafa", "on", i, j, SAC if (i + j) % 3 else hex_("3a2618"), 2)
    for yz in ("sag", "sol"):
        for j in range(4, 8):
            s.satir("kafa", yz, j, SAC, 0, 8)
    s.yuz("kafa", "alt", SAC)
    # Gövde: tunç lamel (yatay şerit), göbekte deri kemer altı, altta kızıl tunik
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                if j < 8:
                    renk = TUNC_K if j % 2 == 1 else _kat(TUNC, 1.05 - 0.03 * j)
                elif j < 10:
                    renk = DERI if (i + j) % 2 else DERI_K
                else:
                    renk = KIZIL if (i + j) % 3 else KIZIL_K
                s.nokta(x + i, y + j, renk, 3)
    s.yuz("govde", "ust", TUNC)
    # Kollar: çıplak üst kol (ten), kızıl tunik kolu omuzda, deri sargılı ön kol, tunç bileklik altında ten el
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 3:
                        renk = KIZIL if (i + j) % 3 else KIZIL_K
                    elif j < 6:
                        renk = _kat(TEN, 1.0 - 0.02 * j)
                    elif j < 10:
                        renk = DERI if (i + j) % 2 else DERI_K
                    else:
                        renk = _kat(TEN, 0.95)
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", KIZIL)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: kızıl tunik + deri şerit, diz, tunç baldırlık (önde), kayış sandalet
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 3:
                        renk = DERI if i % 2 else KIZIL
                    elif j < 5:
                        renk = _kat(TEN, 0.95)
                    elif j < 10:
                        renk = _kat(TUNC, 1.1 - 0.05 * (j - 5)) if yz != "arka" else (DERI if j % 2 else _kat(TEN, 0.9))
                    else:
                        renk = DERI_K if (i + j) % 2 else _kat(TEN, 0.85)
                    s.nokta(x + i, y + j, renk, 3)
            if yz != "arka":
                s.satir(bacak, yz, 5, ALTIN)
        s.yuz(bacak, "alt", DERI_K)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

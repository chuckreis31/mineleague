"""Hilal Mızrak skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/hilal_mizrak.png). Eski skin
skinler.py → hilal_mizrak()'ta kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/hilal_mizrak.py) miğfer, püskül, ense siperi, sakal, göğüs plakası, kemer, peştamal, pelerin,
omuzluk, dirseklik, bileklik, uyluk plakası ve dizliği çizer; skin aradaki yüzeyleri boyar: yaşlı yüz (gür beyaz kaşlar,
koyu göz, alın kırışığı, kır favori ve sakal), gümüş lamel zırhlı gövde yanları, kızıl kollar ve gümüş eldiven, koyu
kızıl pantolon, gümüş baldırlık, kara çizme. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("d8a888")
TEN_K = hex_("b08468")
SAC = hex_("b8b8b4")
SAKAL = hex_("d4d4d0")
GUMUS = hex_("d0d8e2")
GUMUS_K = hex_("8a96a6")
KIZIL = hex_("b02418")
KIZIL_K = hex_("6a120c")
ALTIN = hex_("f0c048")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(40)
    temel(s, TEN, SAC, hex_("f4f0ea"), hex_("3a2a1a"), GUMUS, KIZIL, GUMUS, KIZIL_K, hex_("1e1410"))
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(hex_("e8e8e4"), hex_("c8c8c4")), ifade="kararli", agiz="duz", sakal=False, kas_satiri=2)
    # Gür beyaz kaşlar (iki piksel genişliğinde, dışa sarkık), alında kırışık, göz altı torbası
    for i in (0, 1, 2, 5, 6, 7):
        s.p("kafa", "on", i, 3, hex_("ececea") if i in (2, 5) else hex_("d4d4d0"), 1)
    s.p("kafa", "on", 0, 4, hex_("c8c8c4"), 1)
    s.p("kafa", "on", 7, 4, hex_("c8c8c4"), 1)
    s.satir("kafa", "on", 2, _kat(TEN, 0.9), 2, 6)
    # Kır sakal ve bıyık (3B sakalın altında da görünsün): 5-7. satırlar, yanlar
    for j in (5, 6, 7):
        for i in range(8):
            if j == 5 and 2 < i < 5:
                continue
            s.p("kafa", "on", i, j, SAKAL if (i + j) % 3 else hex_("a8a8a4"), 2)
    for yz in ("sag", "sol"):
        for j in range(4, 8):
            s.satir("kafa", yz, j, SAKAL if j > 4 else SAC, 0, 8)
    s.yuz("kafa", "alt", hex_("a8a8a4"))
    # Gövde: plaka altı gümüş lamel (yatay çizgili), yanlarda kızıl astar, kemer altı kızıl etek
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                if j < 8:
                    renk = GUMUS_K if j % 2 == 1 else _kat(GUMUS, 1.02 - 0.03 * j)
                elif j < 10:
                    renk = hex_("6a2418")
                else:
                    renk = KIZIL if (i + j) % 3 else KIZIL_K
                s.nokta(x + i, y + j, renk, 3)
        if yz in ("sag", "sol"):
            s.sutun("govde", yz, 1, KIZIL, 0, 8)
            s.sutun("govde", yz, 2, KIZIL_K, 0, 8)
    s.yuz("govde", "ust", GUMUS)
    # Kollar: kızıl kumaş (kıvrım), dirsekte altın şerit, gümüş eldiven
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 9:
                        renk = KIZIL if (i + j // 2) % 3 else KIZIL_K
                    else:
                        renk = _kat(GUMUS, 1.1 - 0.1 * (j - 9))
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 3, ALTIN)
        s.yuz(kol, "ust", KIZIL)
        s.yuz(kol, "alt", GUMUS_K)
    # Bacaklar: koyu kızıl pantolon, altın diz şeridi, gümüş baldırlık, kara çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 6:
                        renk = KIZIL_K if (i + j) % 4 else _kat(KIZIL_K, 0.8)
                    elif j == 6:
                        renk = ALTIN if yz != "arka" else KIZIL_K
                    elif j < 10:
                        renk = _kat(GUMUS, 1.05 - 0.05 * (j - 7)) if yz != "arka" else KIZIL_K
                    else:
                        renk = hex_("1e1410")
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", hex_("140c08"))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

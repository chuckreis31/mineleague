"""Güneş Muhafızı skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/gunes_muhafizi.png). Eski skin
skinler.py → gunes_muhafizi()'nde kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/gunes_muhafizi.py) taç, güneş diski ve ışınları, arka saç ve perçemler, göğüs plakası, kemer,
peştamal, lam etek, omuzluk, kalkan, dirseklik, bileklik, uyluk ve dizliği çizer; skin aradaki yüzeyleri boyar: kararlı
yeşil gözlü yüz (açık ten, çilsiz, ince kızıl kaş), kızıl saç (tepe, yanlar, ense), altın pul zırhlı gövde yanları ve sırt,
turuncu kollar ve altın eldiven, altın baldırlık ve turuncu dizaltı, altın çizme. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("f0c0a0")
TEN_K = hex_("c8987a")
SAC = hex_("b0441e")
SAC_K = hex_("7a2a12")
ALTIN = hex_("e8b434")
ALTIN_K = hex_("a87a1a")
TURUNCU = hex_("c8681c")
TURUNCU_K = hex_("8a4210")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(2)
    temel(s, TEN, SAC, hex_("f6f6f0"), hex_("2f8a4a"), ALTIN, TURUNCU, ALTIN, ALTIN_K, ALTIN_K)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(hex_("8a2e14"), hex_("a8401c")), ifade="kararli", agiz="ince", sakal=False, kas_satiri=2)
    # Saç: tepe, yanlar (kulak önüne kadar), ense; tutam çizgili
    for yz in ("ust", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                if yz in ("sag", "sol") and j > 2 and ((yz == "sag" and i < 6) or (yz == "sol" and i > 1)) and j < 6:
                    continue
                s.nokta(x + i, y + j, SAC if (i + j // 2) % 3 else SAC_K, 3)
    s.satir("kafa", "on", 0, SAC, 0, 8)
    s.satir("kafa", "on", 1, SAC, 0, 8)
    s.p("kafa", "on", 0, 2, SAC, 1)
    s.p("kafa", "on", 7, 2, SAC, 1)
    # Yanakta hafif allık
    s.p("kafa", "on", 1, 5, _kat(hex_("e8a090"), 1.0), 1)
    s.p("kafa", "on", 6, 5, _kat(hex_("e8a090"), 1.0), 1)
    # Gövde: altın pul zırh (yanlar ve sırt), önde göğüs plakasının altında turuncu astar ve pul
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                pul = (i + (j % 2)) % 2 == 0
                renk = _kat(ALTIN, 1.05 - 0.02 * j) if pul else ALTIN_K
                if 8 <= j <= 9:
                    renk = TURUNCU_K
                elif j >= 10:
                    renk = TURUNCU if (i + j) % 3 else TURUNCU_K
                s.nokta(x + i, y + j, renk, 3)
    s.yuz("govde", "ust", ALTIN)
    # Kollar: turuncu kumaş, dirsekten sonra altın eldiven
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = (TURUNCU if (i + j // 2) % 3 else TURUNCU_K) if j < 7 else _kat(ALTIN, 1.1 - 0.05 * (j - 7))
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", TURUNCU)
        s.yuz(kol, "alt", ALTIN_K)
    # Bacaklar: turuncu dizaltı, altın baldırlık ve çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 5:
                        renk = TURUNCU_K if (i + j) % 4 == 0 else TURUNCU
                    elif j < 10:
                        renk = _kat(ALTIN, 1.08 - 0.04 * (j - 5)) if yz != "arka" else ALTIN_K
                    else:
                        renk = ALTIN_K if j == 11 else ALTIN
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", _kat(ALTIN_K, 0.7))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

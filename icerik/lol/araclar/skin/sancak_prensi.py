"""Sancak Prensi skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/sancak_prensi.png). Eski skin
skinler.py → sancak_prensi()'de kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/sancak_prensi.py) miğfer, tüy, yanaklık, göğüs plakası, tabard, kemer, pelerin, omuzluk,
dirseklik, bileklik, uyluk plakası, dizlik ve sırt sancağını çizer; skin aradaki yüzeyleri boyar: genç yüz (kahve saç
miğferin altında, kararlı kaş, ela göz, sakalsız), gümüş zincir-plaka gövde yanları, mavi kollar ve gümüş eldiven (altın
parmak eklemi), mavi pantolon, gümüş baldırlık, altın kenarlı çizme; sırtta sancak direğini tutan çapraz deri kayış.
Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("e6b490")
TEN_K = hex_("c08c68")
SAC = hex_("4a3020")
GUMUS = hex_("d4dce8")
GUMUS_K = hex_("8a96a8")
MAVI = hex_("2a52c8")
MAVI_K = hex_("162e78")
ALTIN = hex_("f4c040")
ALTIN_K = hex_("9a6a18")
KAYIS = hex_("5a3a24")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(27)
    temel(s, TEN, SAC, hex_("f6f2ea"), hex_("6a4a2a"), GUMUS, MAVI, GUMUS, MAVI_K, hex_("2a1e18"))
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kararli", agiz="ince", sakal=False, kas_satiri=2)
    # Gövde: plakanın / tabardın yanlarında gümüş zincir-plaka; arkada sancak direğini tutan çapraz kayış
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                if j < 8:
                    renk = GUMUS_K if (i + j) % 2 == 0 else _kat(GUMUS, 1.04 - 0.03 * j)
                elif j < 10:
                    renk = MAVI_K
                else:
                    renk = MAVI if (i + j) % 3 else MAVI_K
                s.nokta(x + i, y + j, renk, 3)
    for j in range(0, 10):                       # arka: sol omuzdan (resmin sağı) sağ kalçaya kayış
        i = 7 - min(7, j * 7 // 9)
        s.p("govde", "arka", i, j, KAYIS, 2)
        if i > 0:
            s.p("govde", "arka", i - 1, j, _kat(KAYIS, 0.8), 2)
    s.p("govde", "arka", 6, 1, ALTIN, 1)
    s.yuz("govde", "ust", GUMUS)
    # Kollar: mavi kumaş (kıvrım), dirsekte altın şerit, gümüş eldiven + altın parmak eklemi
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 9:
                        renk = MAVI if (i + j // 2) % 3 else MAVI_K
                    else:
                        renk = _kat(GUMUS, 1.1 - 0.1 * (j - 9))
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 3, ALTIN)
        s.satir(kol, "on", 10, ALTIN, 0, 4)
        s.yuz(kol, "ust", MAVI)
        s.yuz(kol, "alt", GUMUS_K)
    # Bacaklar: mavi pantolon, altın diz şeridi, gümüş baldırlık, altın kenarlı koyu çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 6:
                        renk = MAVI if (i + j) % 4 else MAVI_K
                    elif j == 6:
                        renk = ALTIN if yz != "arka" else MAVI_K
                    elif j < 10:
                        renk = _kat(GUMUS, 1.06 - 0.05 * (j - 7)) if yz != "arka" else MAVI_K
                    elif j == 10:
                        renk = ALTIN_K
                    else:
                        renk = hex_("2a1e18")
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", hex_("1a120e"))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

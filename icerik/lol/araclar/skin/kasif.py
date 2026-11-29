"""Kaşif skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/kasif.png). Eski skin skinler.py →
kasif()'te kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/kasif.py) saç kabuğu ve dikenleri, gözlük, yaka, ceket kenarları ve kuyruğu, kemer, çanta
ve eldiveni çizer; skin aradaki yüzeyleri boyar: kendinden emin genç yüz (mavi göz, sarı kaş, yan gülüş), açık önde beyaz
gömlek (yakası açık), mavi ceket gövdesi ve kolları (dirsekte altın şerit), kahve deri eldivensiz el, bej pantolon,
kahve çizme. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("eebc96")
TEN_K = hex_("c8946e")
SAC = hex_("f6ce50")
SAC_K = hex_("be8c28")
MAVI = hex_("2e54b2")
MAVI_K = hex_("1a2e6e")
BEYAZ = hex_("eeece4")
ALTIN = hex_("ffcc46")
PANTOLON = hex_("b8a07a")
CIZME = hex_("5a3a22")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(7)
    temel(s, TEN, SAC, hex_("ffffff"), hex_("3a8ad8"), MAVI, MAVI, TEN, PANTOLON, CIZME)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(SAC_K, SAC), ifade="duz", agiz="ince", sakal=False, kas_satiri=2)
    s.p("kafa", "on", 5, 6, _kat(TEN_K, 0.85), 1)             # yan gülüş
    # Gövde: mavi ceket, ortada açık beyaz gömlek (yakası V), altta kahve
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = MAVI if (i + j) % 5 else MAVI_K
                if j >= 10:
                    renk = PANTOLON
                s.nokta(x + i, y + j, renk, 3)
    for j in range(0, 10):
        for i in range(2, 6):
            if j == 0 and i in (3, 4):
                renk = TEN
            elif j == 1 and i in (3, 4):
                renk = _kat(TEN, 0.92)
            else:
                renk = BEYAZ if (i + j) % 4 else _kat(BEYAZ, 0.9)
            s.p("govde", "on", i, j, renk, 2)
    for j in (3, 6):
        s.p("govde", "on", 4, j, _kat(BEYAZ, 0.75), 1)       # gömlek düğmesi
    s.yuz("govde", "ust", MAVI)
    # Kollar: mavi, dirsekte altın şerit, açık el
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = (MAVI if (i + j) % 4 else MAVI_K) if j < 9 else _kat(TEN, 1.0 - 0.03 * (j - 9))
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 5, ALTIN)
            s.satir(kol, yz, 8, BEYAZ)
        s.yuz(kol, "ust", MAVI)
        s.yuz(kol, "alt", TEN)
    # Bacaklar: bej pantolon (dikiş), dizden aşağı kahve çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 7:
                        renk = PANTOLON if (i + j) % 4 else _kat(PANTOLON, 0.88)
                    elif j == 7:
                        renk = _kat(CIZME, 1.3)
                    else:
                        renk = _kat(CIZME, 1.05 - 0.04 * (j - 8))
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", _kat(CIZME, 0.7))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

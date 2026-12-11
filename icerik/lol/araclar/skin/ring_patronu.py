"""Ring Patronu skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/ring_patronu.png).

Tasarım (özgün): yarı-canavar yumruk dövüşçüsü. Esmer ten, arkaya taranmış kızıl saç ve kalın favoriler (3B saç kabuğu ve
sivri kulaklar araclar/model/ring_patronu.py'de), altın sarısı gözler, güçlü çene, köpek dişi görünen sırıtış; önü açık kısa
bordo yelek (altın kenar şeridi), göğüste kas çizgileri, çıplak kaslı kollar; koyu antrasit pantolon (dizde dikiş), koyu
kahve çizme. 3B parçalar kürk yakayı, kemeri, kol sargılarını ve çizme bağlarını çizer. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("c88a62")
TEN_K = hex_("9a6444")
TEN_A = hex_("dca27a")
SAC = hex_("b0402a")
SAC_K = hex_("6a2014")
ALTIN = hex_("ffc440")
YELEK = hex_("5a1a20")
YELEK_K = hex_("3a0e12")
PANTOLON = hex_("3a3238")
PANTOLON_K = hex_("262026")
CIZME = hex_("3a2418")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(67)
    temel(s, TEN, SAC, hex_("f4ecd8"), ALTIN, YELEK, TEN, TEN, PANTOLON, CIZME)
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kizgin", agiz="genis", sakal=False, kas_satiri=2)
    # Kalın favoriler (yanlar 3-6. satır) ve kızıl saç dokusu
    for yz in ("sag", "sol"):
        for j in range(3, 7):
            s.p("kafa", yz, 6 if yz == "sag" else 1, j, SAC_K if j == 6 else SAC, 1)
    for yz in ("ust", "arka"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                s.nokta(x + i, y + j, SAC_K if (i + j * 2) % 5 == 0 else SAC, 2)
    # Köpek dişleri (ağzın iki ucunda beyaz)
    s.p("kafa", "on", 2, 6, hex_("f4f0e8"), 1)
    s.p("kafa", "on", 5, 6, hex_("f4f0e8"), 1)
    # Gövde: önü açık bordo yelek; ortada çıplak göğüs (kas çizgileri), yelek kenarında altın şerit
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = _kat(YELEK, 1.05 - 0.02 * j)
                if yz == "on":
                    if 2 <= i <= 5 and j < 9:
                        renk = _kat(TEN, 1.03 - 0.01 * j)
                        if j == 3 and i in (2, 3, 4, 5):
                            renk = TEN_K                     # göğüs alt çizgisi
                        elif j in (5, 7) and i in (3, 4):
                            renk = _kat(TEN, 0.88)           # karın kasları
                        elif j < 3 and i in (2, 5):
                            renk = TEN_A
                    elif i in (1, 6) and j < 9:
                        renk = ALTIN                         # yelek kenarı
                    elif j >= 9:
                        renk = PANTOLON if j > 9 else PANTOLON_K
                elif yz == "arka":
                    if j in (2, 3) and i in (2, 5):
                        renk = YELEK_K
                    if i in (3, 4):
                        renk = _kat(YELEK, 0.85)
                    if j >= 9:
                        renk = PANTOLON
                elif j >= 9:
                    renk = PANTOLON
                s.nokta(x + i, y + j, renk, 2)
    s.yuz("govde", "ust", YELEK)
    # Kollar: çıplak, omuzda ışık, pazıda kas gölgesi
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = _kat(TEN_A if j < 2 else TEN, 1.03 - 0.012 * j)
                    if j == 4 and yz in ("on", "arka"):
                        renk = TEN_K
                    s.nokta(x + i, y + j, renk, 2)
        s.yuz(kol, "ust", YELEK)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: antrasit pantolon (dizde dikiş, yanlarda katlanma), koyu kahve çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 8:
                        renk = PANTOLON if (i + j) % 4 else PANTOLON_K
                        if j == 5 and yz == "on":
                            renk = _kat(PANTOLON, 1.25)
                    else:
                        renk = _kat(CIZME, 1.1 if j == 8 else 1.0 - 0.04 * (j - 8))
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", _kat(CIZME, 0.6))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

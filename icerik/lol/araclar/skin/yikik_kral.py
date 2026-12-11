"""Yıkık Kral skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/yikik_kral.png).

3B ek parçalar (araclar/model/yikik_kral.py) saç kabuğunu, perçemleri, arkadaki uzun saçı, kırık tacı, göğüs yarığının
sisini, açık paltonun yakalarını, kemeri, sırttaki uzun yırtık pelerini, uyluk eteklerini, sol omuzluğu ve bileklikleri
çizer; skin aradaki yüzeyleri boyar: soluk ten, kederli yüz, turkuaz gözler; çıplak göğüs (ortada içi turkuaz üçgen yarık,
çevresinde koyu çatlak damarlar), yanlar ve sırt koyu petrol palto; palto kolları (turkuaz ince nakış, altın manşet çizgisi),
soluk eller; kara pantolon, altın kenarlı koyu çizme. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("d8d2d0")
TEN_K = hex_("aaa2aa")
TEN_A = hex_("e8e4e2")
SAC = hex_("d4dae4")
SAC_K = hex_("929cae")
PALTO = hex_("1c3438")
PALTO_A = hex_("2a4e50")
PALTO_K = hex_("101e22")
PANTOLON = hex_("20262c")
CIZME = hex_("14181c")
ALTIN = hex_("c8a048")
SIS = hex_("58e0c0")
SIS_A = hex_("c4fff0")
SIS_K = hex_("1e7a6c")
YARA = hex_("3a3440")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(76)
    temel(s, TEN, SAC, hex_("e8f4f0"), hex_("38d8b8"), TEN, PALTO, TEN, PANTOLON, CIZME)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(SAC_K, hex_("b4bcc8")), dudak=hex_("9a8490"), ifade="uzgun", agiz="ince",
               sakal=False)
    # Gözler turkuaz parlar (dış pikseller koyu çerçeve), göz altı morumsu gölge
    for i, c in ((1, hex_("1e4a48")), (2, SIS), (5, SIS), (6, hex_("1e4a48"))):
        s.p("kafa", "on", i, 4, c, 0)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 5, _kat(TEN, 0.95), 1)
    # Saç: yanlar ve arka gümüş lifler (koyu aralık sütunları)
    for yz in ("sag", "sol", "arka"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                if yz != "arka" and j >= 3 and 1 <= (i if yz == "sol" else 7 - i) <= 3:
                    continue        # yanak / kulak (insan_yuzu boyadı)
                renk = SAC_K if (i + j // 3) % 3 == 0 else _kat(SAC, 1.04 - 0.02 * j)
                s.nokta(x + i, y + j, renk, 2)
    # Gövde ön: çıplak soluk göğüs; kas gölgeleri; ortada üçgen yarık (3B sis parçasının altı); kenarlarda palto
    x, y, w, h = PARCALAR["govde"]["on"]
    for j in range(h):
        for i in range(w):
            renk = _kat(TEN, 1.03 - 0.012 * j)
            if j == 4 and i in (1, 2, 5, 6):
                renk = TEN_K                               # göğüs kası altı
            if j in (6, 8) and i in (3, 4):
                renk = _kat(TEN_K, 1.04)                   # karın çizgisi
            if j == 0 and i in (2, 5):
                renk = TEN_K                               # köprücük
            if i in (0, 7):
                renk = PALTO if j % 3 else PALTO_K         # palto kenarı
            if j >= 8:
                renk = PALTO_K                             # kemer altı
            if j >= 10:
                renk = PANTOLON
            s.nokta(x + i, y + j, renk, 2)
    for i, j, c in ((2, 2, YARA), (3, 2, SIS_K), (4, 2, SIS_K), (5, 2, YARA), (3, 3, SIS), (4, 3, SIS_A), (2, 3, YARA),
                    (5, 3, YARA), (3, 4, SIS), (4, 4, SIS), (3, 5, SIS_K), (4, 5, SIS_K), (2, 1, YARA), (5, 1, YARA),
                    (3, 6, YARA), (1, 2, _kat(YARA, 1.6)), (6, 2, _kat(YARA, 1.6)), (4, 7, _kat(YARA, 1.6))):
        s.nokta(x + i, y + j, c, 0)
    # Gövde yanlar ve sırt: palto (dikey kıvrım), belde koyu kuşak
    for yz in ("sag", "sol", "arka"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = PALTO_A if (i + j // 4) % 4 == 1 else _kat(PALTO, 1.06 - 0.02 * j)
                if j in (8, 9):
                    renk = PALTO_K
                if j >= 10:
                    renk = PANTOLON
                s.nokta(x + i, y + j, renk, 3)
    s.yuz("govde", "ust", PALTO)
    # Kollar: palto kolu; dış yüzde turkuaz ince nakış, manşette altın çizgi, soluk el
    for kol in ("sag_kol", "sol_kol"):
        dis = "sag" if kol == "sag_kol" else "sol"
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = PALTO_A if (i + j // 3) % 4 == 2 else _kat(PALTO, 1.08 - 0.02 * j)
                    if j == 0:
                        renk = PALTO_A
                    if yz == dis and i in (1, 2) and 2 <= j <= 6 and (i + j) % 2 == 0:
                        renk = SIS_K
                    if j == 8:
                        renk = PALTO_K                     # manşet (3B bilekliğin altı)
                    elif j >= 9:
                        renk = _kat(TEN, 1.0 - 0.04 * (j - 9))
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", PALTO_A)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: kara pantolon; diz altından koyu çizme (üstte altın kenar, bilekte kayış), koyu taban
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 6:
                        renk = PANTOLON if (i + j) % 5 else _kat(PANTOLON, 1.25)
                    elif j == 6:
                        renk = _kat(CIZME, 2.3) if i % 2 == 0 else _kat(CIZME, 1.8)     # çizme ağzı (kara metal kenar)
                    elif j == 9:
                        renk = _kat(CIZME, 1.9) if i % 2 else _kat(CIZME, 1.5)
                    else:
                        renk = _kat(CIZME, 1.3 if i == 1 else 1.0)
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "ust", PANTOLON)
        s.yuz(bacak, "alt", hex_("0a0c0e"))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

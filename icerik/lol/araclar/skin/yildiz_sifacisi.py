"""Yıldız Şifacısı skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/yildiz_sifacisi.png). Eski skin
skinler.py → yildiz_sifacisi()'da kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/yildiz_sifacisi.py) saçı, boynuzu, kulakları, puf omuzu, broşu, kemeri, bileziği ve dört
panelli eteği çizer; skin aradaki yüzeyleri boyar: açık mavi ten, yumuşak kaşlar, iri yeşil gözler, ince gülümseme, yanlarda
ve arkada lavanta saç; beyaz elbise üstü (altın V yaka, lavanta astar, yıldız işlemesi), çıplak açık mavi kollar, etek altında
beyaz çorap ve lavanta pabuç. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("a8d6f6")
TEN_K = hex_("7eaedc")
SAC = hex_("c4b0ee")
SAC_K = hex_("8068c4")
ELBISE = hex_("eef0ff")
ELBISE_K = hex_("c8d0f0")
LAVANTA = hex_("9688de")
ALTIN = hex_("ffd25c")
YESIL = hex_("3ab07a")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(10)
    temel(s, TEN, SAC, hex_("f4fbff"), YESIL, ELBISE, TEN, TEN, ELBISE, LAVANTA)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(SAC_K, SAC), dudak=hex_("6a8ad0"), ifade="uzgun", agiz="ince", sakal=False, kas_satiri=3)
    # Gözler iri: göz satırı iki piksel (yeşil iris + parıltı), kirpik
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, YESIL if i in (2, 5) else hex_("f4fbff"), 0)
    s.p("kafa", "on", 2, 4, hex_("9cf0c8"), 0)
    s.p("kafa", "on", 5, 4, hex_("9cf0c8"), 0)
    # Yanlar ve arka: lavanta saç (uzun, kafanın altına dek)
    for yz in ("sag", "sol", "arka"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                if yz == "arka" or i in ((0, 1, 2) if yz == "sol" else (5, 6, 7)) or j < 3:
                    s.nokta(x + i, y + j, SAC if (i + j // 2) % 3 else SAC_K, 3)
    # Gövde: beyaz elbise üstü, altın V yaka (lavanta astar), göğüs altı altın şerit, yanlarda yıldız işlemesi
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = _kat(ELBISE, 1.0 - 0.015 * j) if (i + j) % 5 else ELBISE_K
                if yz == "on" and j < 4 and abs(i - 3.5) < 3.5 - j:
                    renk = LAVANTA if abs(i - 3.5) < 2.5 - j else ALTIN
                if j == 6:
                    renk = ALTIN
                s.nokta(x + i, y + j, renk, 2)
    s.p("govde", "sag", 1, 9, ALTIN, 1)
    s.p("govde", "sol", 2, 9, ALTIN, 1)
    s.yuz("govde", "ust", ELBISE)
    # Kollar: açık mavi ten, dirsekte hafif gölge
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = _kat(TEN, 1.04 - 0.02 * j)
                    if j == 5 and yz == "arka":
                        renk = TEN_K
                    s.nokta(x + i, y + j, renk, 2)
        s.yuz(kol, "ust", ELBISE)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: beyaz çorap, bilekte lavanta kurdele, lavanta pabuç
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 9:
                        renk = _kat(ELBISE, 0.98 - 0.02 * j)
                    elif j == 9:
                        renk = ALTIN if yz == "on" and i in (1, 2) else LAVANTA
                    else:
                        renk = _kat(LAVANTA, 0.9 if j == 10 else 0.7)
                    s.nokta(x + i, y + j, renk, 2)
        s.yuz(bacak, "alt", _kat(LAVANTA, 0.6))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

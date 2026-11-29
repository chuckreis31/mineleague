"""Denge Bekçisi skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/denge_bekcisi.png). Eski skin
skinler.py → denge_bekcisi()'nde kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/denge_bekcisi.py) maskeyi, çene bezini, alın bandını, topuzu, kemeri, çapraz kuşağı, önlüğü,
arka eteği, omuzluğu, bilekliği ve bacak zırhını çizer; skin aradaki yüzeyleri boyar: maskenin üstünde açıkta kalan sakin
yüz (soluk mavi parlayan gözler, kalın düz kaş, göz çevresinde koyu bez gölgesi), kara saç (yanlar ve ense), lacivert
giysi (göğüste üst üste binen yaka), lacivert kollar ve koyu eldiven, lacivert şalvar, sargılı baldır ve kara çizme. Dış
katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("d8b090")
TEN_K = hex_("a8805e")
SAC = hex_("1a1a2a")
LACI = hex_("22285a")
LACI_K = hex_("10142e")
LACI_A = hex_("343c7c")
MAVI = hex_("3a60ff")
GRI = hex_("5a6080")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(39)
    temel(s, TEN, SAC, hex_("c0e0ff"), MAVI, LACI, LACI, LACI_K, LACI_K, hex_("1a1a24"))
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(SAC, hex_("2a2a3a")), ifade="kararli", agiz="duz", sakal=False, kas_satiri=2)
    # Saç: kara, yanlar ve ense; önde alın bandının altında kısa kakül yok (bant örter)
    for yz in ("ust", "arka"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                s.nokta(x + i, y + j, SAC if (i + j) % 4 else hex_("2a2a40"), 2)
    # Göz bölgesi: parlayan soluk mavi gözler, göz çevresi koyu (bez gölgesi); maske altı lacivert
    for i in (0, 7):
        s.p("kafa", "on", i, 4, _kat(TEN_K, 0.8), 1)
    for j in (5, 6, 7):
        s.satir("kafa", "on", j, LACI if j > 5 else LACI_A, 0, 8)
    for yz in ("sag", "sol"):
        for j in (5, 6, 7):
            s.satir("kafa", yz, j, LACI, 0, 8)
    s.yuz("kafa", "alt", LACI_K)
    # Gövde: lacivert giysi, önde sol üstten sağ alta binen yaka (açık lacivert kenar), yanlarda dikiş
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = LACI if (i + j // 3) % 4 else _kat(LACI, 0.85)
                if yz == "on" and j < 8 and i == 7 - j:
                    renk = LACI_A
                elif yz == "on" and j < 8 and i < 7 - j:
                    renk = _kat(LACI, 1.08)
                if j >= 10:
                    renk = LACI_K if (i + j) % 2 else LACI
                s.nokta(x + i, y + j, renk, 3)
    s.yuz("govde", "ust", LACI)
    # Kollar: lacivert, dirsekte koyu bağ, el koyu eldiven
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = (LACI if (i + j // 2) % 3 else _kat(LACI, 0.85)) if j < 9 else LACI_K
                    if j == 5:
                        renk = LACI_K
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", LACI)
        s.yuz(kol, "alt", LACI_K)
    # Bacaklar: lacivert şalvar, baldırda gri sargı (çapraz), kara çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 6:
                        renk = LACI if (i + j) % 4 else LACI_K
                    elif j < 10:
                        renk = GRI if (i + j) % 2 else _kat(GRI, 0.75)
                    else:
                        renk = hex_("1a1a24")
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", hex_("101018"))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

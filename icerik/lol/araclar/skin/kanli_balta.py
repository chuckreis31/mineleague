"""Kanlı Balta skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/kanli_balta.png). Eski skin
skinler.py → kanli_balta()'da kalır; bu modül sonradan yüklenip onu ezer.

3B zırh ek parçaları (araclar/model/kanli_balta.py) omuzluk + dikenler, göğüs plakası, kemer, peştamal, pelerin, dirseklik,
bileklik, uyluk plakası ve dizliği çizer; skin aradaki yüzeyleri boyar: başı açık savaş lordu (kısa kara saç, gri şakaklar,
sol kaşın üstünden yanağa inen yara izi, kızgın kaş, kızıl-kahve göz, sakal gölgesi), kara zincir kollar ve kara çelik
eldiven, gövdenin yanları (kara plaka + kızıl astar), kara plakalı pantolon, kızıl dizaltı şeridi, kara çizme.
Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("c89a7a")
TEN_K = hex_("a07458")
SAC = hex_("1a1418")
GRI = hex_("7a7a84")
KARA = hex_("2e2a36")
KARA_A = hex_("4a4656")
KARA_K = hex_("1a1720")
ZINCIR = hex_("3c3a46")
KIZIL = hex_("9a1018")
KIZIL_K = hex_("5a0810")
YARA = hex_("8a3a3a")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(18)
    temel(s, TEN, SAC, hex_("f0ece8"), hex_("6a1a14"), KARA, ZINCIR, KARA, KARA, KARA_K)
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kizgin", agiz="somurtma", sakal=True, kas_satiri=2)
    # Saç: kısa kara, şakaklarda gri (yanların 2-5. satırı, alnın iki ucu)
    for yz in ("sag", "sol"):
        on = 7 if yz == "sag" else 0
        for j in range(1, 6):
            s.p("kafa", yz, on, j, GRI, 3)
            s.p("kafa", yz, 6 if yz == "sag" else 1, j, _kat(GRI, 0.85) if j < 4 else SAC, 3)
    s.p("kafa", "on", 0, 1, GRI, 2)
    s.p("kafa", "on", 7, 1, GRI, 2)
    # Yara izi: sol kaşın (resmin sağı) üstünden göz altına inen açık çizgi
    for j in (1, 2, 3, 5):
        s.p("kafa", "on", 6, j, YARA, 1)
    s.p("kafa", "on", 5, 5, _kat(YARA, 0.85), 1)
    # Gövde: kara plaka (plakanın altı), yanlarda kızıl astar; kemer altı kara zincir etek
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                if j < 8:
                    renk = _kat(KARA_A, 1.05 - 0.04 * j) if yz != "arka" else _kat(KARA, 1.0)
                elif j < 10:
                    renk = hex_("3a2418")
                else:
                    renk = ZINCIR if (i + j) % 2 else KARA_K
                s.nokta(x + i, y + j, renk, 3)
        if yz in ("sag", "sol"):
            s.sutun("govde", yz, 1, KIZIL_K, 1, 8)
            s.sutun("govde", yz, 2, KIZIL, 1, 8)
    s.yuz("govde", "ust", KARA_A)
    # Kollar: kara zincir (halka deseni), dirsek altı kara plaka, kara eldiven + kızıl parmak eklemi
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 8:
                        renk = KARA_K if (i + j) % 2 == 0 else _kat(ZINCIR, 1.1 - 0.02 * j)
                    else:
                        renk = _kat(KARA_A, 1.1 - 0.08 * (j - 8))
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 8, _kat(KARA_A, 1.25))
        s.satir(kol, "on", 10, KIZIL, 0, 4)
        s.yuz(kol, "ust", KARA)
        s.yuz(kol, "alt", KARA_K)
    # Bacaklar: kara plakalı pantolon (yatay lam çizgileri), kızıl diz altı şeridi, kara çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 6:
                        renk = _kat(KARA_A, 0.95) if j % 2 == 0 else KARA
                    elif j == 6:
                        renk = KIZIL if yz != "arka" else KIZIL_K
                    elif j < 10:
                        renk = _kat(KARA, 1.1 - 0.05 * (j - 7))
                    else:
                        renk = KARA_K
                    s.nokta(x + i, y + j, renk, 3)
        s.satir(bacak, "on", 9, _kat(KARA_A, 1.2))
        s.yuz(bacak, "alt", KARA_K)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

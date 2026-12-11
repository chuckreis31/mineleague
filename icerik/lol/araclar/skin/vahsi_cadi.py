"""Vahşi Cadı skini (64x64; araclar/skinler.py → textures/skin/vahsi_cadi.png). Parti 21.

Esmer ten, uzun koyu kahve saç, yanaklarda yeşil boya çizgisi; yeşil-kahve post giysi (kemik kolye), çıplak kollar (bilekte
deri sargı), kahve deri pantolon, çıplak ayak üstünde sargı. Dış katmanlar boş: post omuzluk, peştamal 3B modelde
(araclar/model/vahsi_cadi.py).
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("b07850")
TEN_K = hex_("8a5a3a")
SAC = hex_("2a1608")
YESIL = hex_("2e6a3a")
YESIL_A = hex_("40e070")
POST = hex_("c89050")
KEMIK = hex_("f0ffe8")
DERI = hex_("6a4024")


def skin():
    s = Skin(2101)
    temel(s, TEN, SAC, hex_("f4f0e8"), hex_("183018"), YESIL, TEN, TEN, DERI, TEN_K)
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kararli", agiz="duz", sakal=False)
    s.p("kafa", "on", 1, 5, YESIL_A, 1)
    s.p("kafa", "on", 6, 5, YESIL_A, 1)
    # Uzun saç: yanlarda ve arkada omuza iner
    for yz in ("sag", "sol", "arka"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                if yz == "arka" or j > 3 and (i < 2 if yz == "sag" else i > w - 3):
                    s.nokta(x + i, y + j, SAC, 3)
    # Gövde: yeşil üst, post kenar, kemik kolye
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = POST if j in (0, 7) else (YESIL if j < 7 else DERI)
                s.nokta(x + i, y + j, renk, 3)
    for i in range(1, 7):
        s.p("govde", "on", i, 1 + (1 if i in (3, 4) else 0), KEMIK, 1)
    # Kollar: çıplak, bilekte deri sargı
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    s.nokta(x + i, y + j, DERI if j in (8, 9) else TEN, 3)
    # Bacaklar: deri pantolon, alt kısmı sargılı
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    s.nokta(x + i, y + j, DERI if j < 8 else (POST if j % 2 == 0 else TEN_K), 3)
    for yz in ("ceket", "sapka", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(yz, None)
    return s.im

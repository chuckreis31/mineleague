"""Saçma Haydut skini (64x64; araclar/skinler.py → textures/skin/sacma_haydut.png). Parti 17.

Esmer yüz, kısa koyu saç ve gür sakal, ağzın kenarında puro; pas rengi deri yelek, altında kirli krem gömlek, göğüste çapraz
fişek kemeri, kalın deri eldiven, koyu kot ve tozlu çizme. Dış katmanlar: yeleğin omuz yamaları.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("b07a58")
TEN_K = hex_("8a5c40")
SAC = hex_("2a2018")
SAKAL = hex_("3a2a20")
PAS = hex_("8a5030")
PAS_A = hex_("a66440")
PAS_K = hex_("4a2a18")
GOMLEK = hex_("d8c8a8")
KEMER = hex_("3a2414")
FISEK = hex_("e0b040")
KOT = hex_("34384a")
CIZME = hex_("4a3020")


def skin():
    s = Skin(1702)
    temel(s, TEN, SAC, hex_("eeeae4"), hex_("3a2216"), PAS, GOMLEK, CIZME, KOT, CIZME)
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kizgin", agiz="duz", sakal=True)
    for j in (6, 7):  # gür sakal
        s.satir("kafa", "on", j, SAKAL, 0, 8, 3)
    s.p("kafa", "on", 3, 6, hex_("6a3a2a"), 1)
    s.p("kafa", "on", 4, 6, hex_("6a3a2a"), 1)
    s.p("kafa", "on", 6, 6, hex_("6a4020"), 1)  # puro
    s.p("kafa", "on", 7, 6, hex_("ff8a20"), 1)
    for yz in ("sag", "sol"):
        for j in (5, 6, 7):
            s.p("kafa", yz, 0 if yz == "sol" else 7, j, SAKAL, 2)
    # Gövde: yelek (yanlar ve arka), önde gömlek şeridi, çapraz fişek kemeri
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = PAS_A if (i * 3 + j) % 7 == 0 else PAS
                if yz == "on" and 2 <= i <= 5:
                    renk = GOMLEK
                s.nokta(x + i, y + j, renk, 4)
        if yz in ("on", "arka"):
            for k in range(8):
                j = 1 + k
                i = k if yz == "on" else 7 - k
                if j < h:
                    s.p("govde", yz, i, j, KEMER, 2)
                    if k % 2 == 0 and j + 1 < h:
                        s.p("govde", yz, i, j + 1, FISEK, 1)
    s.satir("govde", "on", 10, KEMER, 0, 8, 2)
    s.p("govde", "on", 3, 10, FISEK, 1)
    s.yuz("govde", "ust", PAS_K)
    # Kollar: kıvrık gömlek kolu, kalın deri eldiven
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = PAS_K if j >= 9 else (TEN if 5 <= j < 9 else GOMLEK)
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", GOMLEK)
        s.yuz(kol, "alt", PAS_K)
    # Bacaklar: kot ve çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    renk = (hex_("40465a") if (i + j) % 5 == 0 else KOT) if j < 7 else (CIZME if j < 11 else hex_("2a1a10"))
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", hex_("2a1a10"))
    for katman in ("sapka", "ceket", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    # Omuz yamaları (kol dış katmanının üst 2 satırı)
    for kol in ("sag_kol_dis", "sol_kol_dis"):
        s.parca(kol, None)
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(2):
                for i in range(w):
                    s.nokta(x + i, y + j, PAS_A, 3)
        s.yuz(kol, "ust", PAS_A)
    return s.im

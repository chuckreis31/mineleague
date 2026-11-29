"""Kör Keşiş skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/kor_kesis.png). Eski skin
skinler.py → kor_kesis()'te kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/kor_kesis.py) göz bağını, düğümü ve kuyruklarını, tesbihi, kuşağı, el ve baldır sargılarını
çizer; skin aradaki yüzeyleri boyar: kazınmış baş (tepede ışık, ensede gölge), alında turuncu yay dövmesi, sakin ağız ve
güçlü çene, çıplak kaslı gövde (göğüs ve karın çizgileri, kaburga gölgesi, sırtta kürek kemiği), çıplak kollar, bol keten
şalvar (diz kıvrımı), ayakta keten sargı ve çıplak parmaklar. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("d8a07c")
TEN_K = hex_("b07a58")
TEN_A = hex_("ecbc98")
TURUNCU = hex_("f08a30")
SALVAR = hex_("6a5038")
SALVAR_K = hex_("4a3624")
KETEN = hex_("ddccaa")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(21)
    temel(s, TEN, TEN, TEN, TEN, TEN, TEN, TEN, SALVAR, KETEN)
    insan_yuzu(s, TEN, TEN_K, TEN, ifade="kararli", agiz="ince", sakal=False, kas_satiri=2)
    # Kazınmış baş: tepe parlak ortadan gölgeye, ense ve yanlar hafif koyu
    for yz in ("ust", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                if yz == "ust":
                    d = ((i - 3.5) ** 2 + (j - 3.5) ** 2) ** 0.5
                    renk = _kat(TEN_A, 1.04 - 0.05 * d)
                elif yz == "arka":
                    renk = _kat(TEN, 1.02 - 0.03 * j)
                else:
                    renk = s.im.getpixel((x + i, y + j)) if j >= 3 else _kat(TEN, 1.0 - 0.02 * j)
                s.nokta(x + i, y + j, renk, 2)
    for yz in ("sag", "sol"):
        for j in range(0, 3):
            s.satir("kafa", yz, j, _kat(TEN, 1.0 - 0.02 * j), 0, 8)
    # Alın: ten, turuncu yay dövmesi (1. satır); kaşlar ince koyu
    s.satir("kafa", "on", 0, _kat(TEN_A, 0.98), 0, 8)
    s.satir("kafa", "on", 1, TEN, 0, 8)
    for i in (2, 3, 4, 5):
        s.p("kafa", "on", i, 0 if i in (3, 4) else 1, TURUNCU, 1)
    # Güçlü çene: çene satırı gölge, ortada çukur
    s.p("kafa", "on", 3, 7, TEN_K, 1)
    s.p("kafa", "on", 4, 7, TEN_K, 1)
    # Gövde: çıplak; göğüs çizgisi, karın kasları, kaburga gölgesi (yanlar), sırtta kürek kemiği ve omurga
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = _kat(TEN, 1.04 - 0.012 * j)
                if yz == "on":
                    if j == 4 and 1 <= i <= 6:
                        renk = TEN_K                      # göğüs alt çizgisi
                    elif j in (6, 8) and i in (2, 3, 4, 5):
                        renk = _kat(TEN, 0.9)             # karın kasları
                    elif i in (3, 4) and 5 <= j <= 9:
                        renk = _kat(TEN, 0.93) if i == 3 else renk
                    elif j < 4 and i in (1, 2, 5, 6):
                        renk = _kat(TEN_A, 1.0 - 0.02 * j)   # göğüs ışığı
                elif yz == "arka":
                    if i in (3, 4) and j > 1:
                        renk = _kat(TEN, 0.9) if i == 3 else renk
                    if j in (2, 3) and i in (1, 6):
                        renk = TEN_K
                else:
                    if j in (4, 6, 8):
                        renk = _kat(TEN, 0.9)
                s.nokta(x + i, y + j, renk, 2)
    s.yuz("govde", "ust", TEN)
    # Kollar: çıplak, omuzda ışık, dirsekte gölge
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = _kat(TEN_A if j < 2 else TEN, 1.03 - 0.015 * j)
                    if j == 5 and yz in ("arka",):
                        renk = TEN_K
                    s.nokta(x + i, y + j, renk, 2)
        s.yuz(kol, "ust", TEN_A)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: bol keten şalvar (kıvrım çizgileri), diz kıvrımı, ayakta keten sargı, önde çıplak parmak ucu
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 10:
                        renk = SALVAR if (i + j // 3) % 3 else SALVAR_K
                        if j == 5:
                            renk = _kat(SALVAR_K, 0.9)
                    else:
                        renk = KETEN if (i + j) % 2 else _kat(KETEN, 0.85)
                        if yz == "on" and j == 11 and i in (1, 2):
                            renk = TEN_K
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", _kat(KETEN, 0.7))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

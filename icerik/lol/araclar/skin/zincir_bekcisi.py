"""Zincir Bekçisi skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/zincir_bekcisi.png). Eski skin
skinler.py → zincir_bekcisi()'nde kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/zincir_bekcisi.py) kapüşonu, zincirleri, kemeri, cüppeyi, omuzluğu, yenleri ve çizme ağzını
çizer; skin aradaki yüzeyleri boyar: kapüşonun gölgesindeki soluk yeşil kafatası yüzü (kenarlar kararır), tümüyle yeşil
parlayan göz çukurları, burun boşluğu, sırıtan diş sırası; koyu cüppe üstü (göğüste soluk yeşil şerit), sıska soluk eller,
koyu pantolon, kara çizme. Dış katmanlar boş.
"""
from skinler import PARCALAR, Skin, hex_, temel

YUZ = hex_("86a896")
YUZ_K = hex_("5e8270")
KARANLIK = hex_("0e1414")
ISIK = hex_("6effb0")
ISIK_A = hex_("d4ffe8")
DIS = hex_("dfeede")
CUPPE = hex_("28322f")
CUPPE_K = hex_("161c1c")
SOLUK = hex_("5c9c78")
EL = hex_("7ea08c")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(8)
    temel(s, YUZ, KARANLIK, ISIK, ISIK, CUPPE, CUPPE, EL, CUPPE_K, hex_("101414"))
    # Yüz: kapüşonun gölgesi kenarlardan ve üstten kararır; ortası soluk yeşil kemik
    x, y, w, h = PARCALAR["kafa"]["on"]
    for j in range(h):
        for i in range(w):
            kenar = min(i, w - 1 - i, j)
            renk = KARANLIK if kenar == 0 else (_kat(YUZ, 0.55) if kenar == 1 and j < 3 else _kat(YUZ, 1.0 - 0.03 * j))
            s.nokta(x + i, y + j, renk, 3)
    # Göz çukurları: tümüyle yeşil parlar (2x2, iç köşe en açık), altında ışık yansıması
    for i, j in ((1, 3), (2, 3), (1, 4), (2, 4), (5, 3), (6, 3), (5, 4), (6, 4)):
        s.p("kafa", "on", i, j, ISIK_A if (i in (2, 5) and j == 3) else ISIK, 0)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 5, _kat(ISIK, 0.55), 1)
    for i, j in ((0, 3), (0, 4), (3, 3), (3, 4), (4, 3), (4, 4), (7, 3), (7, 4), (1, 2), (2, 2), (5, 2), (6, 2)):
        s.p("kafa", "on", i, j, _kat(KARANLIK, 1.6), 1)     # göz çukurlarının gölgesi
    # Burun boşluğu ve sırıtan dişler (6. satır), çene çizgisi
    s.p("kafa", "on", 3, 5, KARANLIK, 0)
    s.p("kafa", "on", 4, 5, KARANLIK, 0)
    for i in range(1, 7):
        s.p("kafa", "on", i, 6, DIS if i % 2 else _kat(KARANLIK, 1.5), 1)
    for i in range(1, 7):
        s.p("kafa", "on", i, 7, _kat(YUZ_K, 0.9) if i in (1, 6) else YUZ_K, 2)
    # Kafanın geri kalanı karanlık (kapüşonun içi)
    for yz in ("sag", "sol", "arka", "ust", "alt"):
        s.yuz("kafa", yz, KARANLIK, 2)
    # Gövde: koyu cüppe, göğüste soluk yeşil şerit (yaka), yanlarda kıvrım
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = CUPPE if (i + j // 3) % 3 else CUPPE_K
                if yz == "on" and j == 0:
                    renk = SOLUK
                if yz == "on" and i in (3, 4) and 1 <= j <= 6:
                    renk = _kat(SOLUK, 0.7)
                s.nokta(x + i, y + j, renk, 3)
    # Kollar: koyu yen, soluk sıska eller (eklem çizgileri)
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 9:
                        renk = CUPPE if (i + j) % 4 else CUPPE_K
                    else:
                        renk = EL if (i + j) % 2 else _kat(EL, 0.75)
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "alt", _kat(EL, 0.7))
    # Bacaklar: koyu pantolon, kara çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    renk = CUPPE_K if j < 8 else hex_("181010")
                    if j < 8 and (i + j) % 5 == 0:
                        renk = CUPPE
                    s.nokta(x + i, y + j, renk, 3)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

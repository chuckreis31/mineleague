"""Rüzgar Kılıcı skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/ruzgar_kilici.png). Eski skin
skinler.py → ruzgar_kilici()'nda kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/ruzgar_kilici.py) at kuyruğunu, bel bağını, göğüs ipini, sağ omuzluğu ve şalvar paçalarını
çizer; skin aradaki yüzeyleri boyar: dağınık kakül, sert kaşlar, burun kemerinden yanağa inen yara izi, hafif sakal gölgesi;
krem yakalı lacivert kimono (çapraz yaka, sol omuz başı açık), sağda lacivert yen, sol kolda çıplak ten ve
önkolda krem sargı, koyu deri bileklik; lacivert şalvar, koyu sargılı ayak. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("d8a07a")
TEN_K = hex_("b07c5a")
SAC = hex_("2a1a14")
LACIVERT = hex_("2a466e")
LACIVERT_K = hex_("182640")
LACIVERT_A = hex_("3c5e8e")
KREM = hex_("e8e0d0")
KREM_K = hex_("b0a080")
YARA = hex_("a86a5a")
DERI = hex_("4a3020")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(6)
    temel(s, TEN, SAC, hex_("f4f0ea"), hex_("3a2a1a"), LACIVERT, LACIVERT, TEN, LACIVERT_K, DERI)
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kizgin", agiz="duz", sakal=True, kas_satiri=2)
    # Dağınık kakül: 2. satırda alna düşen perçemler
    for i in (0, 1, 3, 6, 7):
        s.p("kafa", "on", i, 2, SAC, 2)
    # Yara izi: sol kaşın altından burun kemerine çapraz
    s.p("kafa", "on", 5, 5, YARA, 1)
    s.p("kafa", "on", 4, 4, _kat(YARA, 1.05), 1)
    s.p("kafa", "on", 6, 6, _kat(YARA, 0.92), 1)
    # Gövde: lacivert kimono; krem yaka sağ omuzdan bele çapraz; sol göğüs açık (ten), kuşak altı lacivert
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = LACIVERT if (i + j // 2) % 4 else LACIVERT_K
                if j >= 10:
                    renk = LACIVERT_A if i % 3 == 0 else LACIVERT
                s.nokta(x + i, y + j, renk, 3)
    for j in range(8):                       # önde: krem yaka sağ omuzdan sola-aşağı çapraz şerit (2 piksel)
        i = min(7, j)
        s.p("govde", "on", i, j, KREM, 1)
        if i + 1 < 8:
            s.p("govde", "on", i + 1, j, KREM_K, 1)
    for i in range(3):                       # sol omuz açık: yanda ve arkada üst köşe ten
        for j in range(3 - i):
            s.p("govde", "sol", 3 - i, j, TEN, 2)
    s.yuz("govde", "ust", LACIVERT_K)
    # Sağ kol: lacivert yen, deri bileklik, ten el; sol kol: çıplak, önkolda krem sargı, deri bileklik
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if kol == "sag_kol":
                        renk = (LACIVERT if (i + j) % 4 else LACIVERT_K) if j < 8 else (DERI if j < 9 else TEN)
                    else:
                        renk = TEN if j < 4 else ((KREM_K if j % 2 and i % 2 else KREM) if j < 9 else _kat(TEN, 0.95))
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", LACIVERT if kol == "sag_kol" else TEN)
        s.yuz(kol, "alt", TEN)
    # Bacaklar: lacivert şalvar (paça 3B), koyu sargılı ayak
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 10:
                        renk = LACIVERT_K if (i + j // 2) % 3 == 0 else LACIVERT
                    else:
                        renk = _kat(DERI, 1.1 - 0.15 * (j - 10))
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", _kat(DERI, 0.7))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

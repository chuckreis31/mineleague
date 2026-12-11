"""Demir Yumruk skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/demir_yumruk.png). Özgün tasarım.

3B ek parçalar (araclar/model/demir_yumruk.py) iri çelik eldivenleri, omuzdaki zırh plakasını, saç kabuğunu, kemeri ve diz
plakalarını çizer; skin aradaki yüzeyleri boyar: pembe kısa saç (sağ yan kısa kazınmış, koyu dip), mavi gözler, sol yanakta
küçük çapraz dövme, alt dudakta yara; koyu kırmızı deri ceket (yakası açık, önde fermuar), içte siyah atlet; kolda ten ve
dirsekten aşağı siyah sargı (eldiven üstte); koyu gri kumaş pantolon, diz altı kahverengi bot (bağcıklı). Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("f2c8a8")
TEN_K = hex_("d4a284")
SAC = hex_("ff5aa8")
SAC_K = hex_("b02a6c")
SAC_A = hex_("ffa8d2")
DERI = hex_("6a1a24")
DERI_A = hex_("8e2a34")
DERI_K = hex_("3e0c14")
ATLET = hex_("1c1a22")
PANTOLON = hex_("3a3c46")
PANTOLON_K = hex_("26272e")
BOT = hex_("4a2e1e")
BOT_K = hex_("2a1a10")
DOVME = hex_("3a5a8a")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(22)
    temel(s, TEN, SAC, hex_("f4f4f0"), hex_("3a78c0"), DERI, TEN, TEN, PANTOLON, BOT)
    insan_yuzu(s, TEN, TEN_K, SAC, kas=(hex_("8a2a5a"), hex_("c04a84")), dudak=hex_("c06a6a"), ifade="kararli",
               agiz="ince", sakal=False, kas_satiri=3)
    # Saç: kakül sola taranmış (resmin sağına doğru uzun), sağ yanda kazınmış koyu dip
    for i in range(8):
        s.p("kafa", "on", i, 0, SAC if i % 3 else SAC_A, 2)
        s.p("kafa", "on", i, 1, SAC if i > 1 else SAC_K, 2)
    for i in (4, 5, 6, 7):
        s.p("kafa", "on", i, 2, SAC, 2)
    s.p("kafa", "on", 7, 3, SAC_K, 1)
    for j in range(8):
        for i in range(8):
            if j < 3:
                s.p("kafa", "sag", i, j, SAC_K if (i + j) % 2 else _kat(SAC_K, 0.85), 1)
            if j < 5:
                s.p("kafa", "sol", i, j, SAC if j < 4 else SAC_K, 1)
    # Dövme: sol yanakta (resmin sağı) küçük çarpı; alt dudakta yara
    s.p("kafa", "on", 5, 5, DOVME, 1)
    s.p("kafa", "on", 6, 6, DOVME, 1)
    s.p("kafa", "on", 6, 5, _kat(DOVME, 0.8), 1)
    s.p("kafa", "on", 5, 6, _kat(DOVME, 0.8), 1)
    # Gövde: koyu kırmızı deri ceket, ortada siyah atlet (açık yaka), fermuar şeridi, kemer altı
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = DERI if (i + j * 2) % 7 else DERI_A
                if yz == "on" and 2 <= i <= 5 and j < 9:
                    renk = ATLET if not (i == 2 or i == 5) else DERI_K
                if yz == "arka" and j in (3, 4) and 1 <= i <= 6:
                    renk = DERI_A
                if j >= 10:
                    renk = _kat(DERI_K, 1.0 + 0.05 * (i % 2))
                s.nokta(x + i, y + j, renk, 3)
    s.yuz("govde", "ust", DERI)
    # Kollar: omuzdan dirseğe ceket kolu (kısa), dirsekten aşağı ten + siyah sargı (eldiven üstüne oturur)
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 4:
                        renk = DERI if (i + j) % 3 else DERI_A
                    elif j == 4:
                        renk = DERI_K
                    elif j < 7:
                        renk = _kat(TEN, 1.02 - 0.03 * (j - 5))
                    else:
                        renk = ATLET if (i + j) % 2 else _kat(ATLET, 1.6)
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", DERI)
        s.yuz(kol, "alt", ATLET)
    # Bacaklar: koyu gri pantolon (dikiş), dizden aşağı kahverengi bot, önde bağcık
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 7:
                        renk = PANTOLON_K if (i == 0 and yz in ("sag", "sol")) or (i + j) % 6 == 0 else PANTOLON
                    else:
                        renk = _kat(BOT, 1.08 - 0.04 * (j - 7)) if j < 11 else BOT_K
                    s.nokta(x + i, y + j, renk, 3)
        for j in range(8, 11):
            s.p(bacak, "on", 1 if j % 2 else 2, j, hex_("d8c8a8"), 1)
        s.yuz(bacak, "alt", BOT_K)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

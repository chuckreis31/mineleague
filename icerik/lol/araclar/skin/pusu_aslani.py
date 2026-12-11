"""Pusu Aslanı skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/pusu_aslani.png).

3B ek parçalar (araclar/model/pusu_aslani.py) yele, burun, kulaklar, kolye, kemer, peştamal, kuyruk, omuz kürkü ve
bilekliği çizer; skin aradaki yüzeyleri boyar: altın-kum kürk yüz, açık renk ağız çevresi, kehribar gözler (sağ gözün
üstünden yanağa inen yara izi, o göz soluk), alında ve yanaklarda kızıl av boyası; kürk göğüs, çapraz deri kayış;
kürklü kollar (önkolda deri sargı, pençe gibi koyu el uçları); deri pantolon, sargılı baldır, çıplak kürk ayak.
Dış katmanlar boş.
"""
from skinler import PARCALAR, Skin, hex_, temel

KURK = hex_("c49652")
KURK_A = hex_("e2be78")
KURK_K = hex_("845c2e")
YELE = hex_("5c361e")
DERI = hex_("68462a")
DERI_K = hex_("402a1a")
PANTOLON = hex_("4e3622")
KIZIL = hex_("c4241e")
GOZ = hex_("ffb428")
KEMIK = hex_("e8dec4")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(73)
    temel(s, KURK, YELE, GOZ, hex_("2a1808"), DERI, KURK, KURK_K, PANTOLON, KURK_K)
    # Yüz: altın kürk, alt yarıda açık ağız çevresi, ortada koyu burun köprüsü
    for j in range(8):
        for i in range(8):
            renk = KURK if (i + 2 * j) % 5 else _kat(KURK, 0.92)
            if j >= 5 and 1 <= i <= 6:
                renk = KURK_A
            s.p("kafa", "on", i, j, renk, 2)
    for j in (3, 4):
        s.p("kafa", "on", 3, j, KURK_K, 1)
        s.p("kafa", "on", 4, j, KURK_K, 1)
    # Kaşlar koyu, gözler kehribar (sol göz canlı, sağ göz soluk ve üstünden yara geçer)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 2, YELE, 1)
    s.p("kafa", "on", 5, 3, GOZ, 0)
    s.p("kafa", "on", 6, 3, hex_("2a1808"), 0)
    s.p("kafa", "on", 1, 3, hex_("cfc4a8"), 0)
    s.p("kafa", "on", 2, 3, hex_("a89c84"), 0)
    for i, j in ((2, 1), (2, 2), (1, 3), (1, 4), (0, 5)):
        s.p("kafa", "on", i, j, hex_("7a2a20"), 0)
    # Kızıl av boyası: alında üç çizgi, yanaklarda çift çizgi
    for i in (2, 4, 5):
        s.p("kafa", "on", i, 0, KIZIL, 1)
    s.p("kafa", "on", 3, 1, KIZIL, 1)
    for i, j in ((6, 5), (7, 5), (6, 6), (7, 6)):
        s.p("kafa", "on", i, j, KIZIL if j == 5 else _kat(KIZIL, 0.85), 1)
    # Ağız: koyu çizgi ve iki küçük diş
    for i in (2, 3, 4, 5):
        s.p("kafa", "on", i, 6, hex_("3a2014"), 1)
    s.p("kafa", "on", 2, 7, KEMIK, 0)
    s.p("kafa", "on", 5, 7, KEMIK, 0)
    for yz in ("sag", "sol", "arka", "ust"):
        s.yuz("kafa", yz, YELE)
    s.yuz("kafa", "alt", KURK_A)
    # Gövde: kürk göğüs (ortası açık), sağ omuzdan sol kalçaya deri kayış, kemik perçin
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = _kat(KURK, 1.04 - 0.02 * j) if (i + j) % 4 else KURK_K
                if yz == "on" and 2 <= i <= 5 and 1 <= j <= 8:
                    renk = KURK_A if (i + j) % 3 else KURK
                if yz in ("on", "arka") and abs((w - 1 - i if yz == "on" else i) - j * 0.6) < 1.0 and j < 10:
                    renk = DERI_K if j % 3 else KEMIK
                if j >= 10:
                    renk = PANTOLON
                s.nokta(x + i, y + j, renk, 3)
    s.yuz("govde", "ust", KURK)
    # Kollar: kürk; önkolda deri sargı, el koyu (pençe)
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = _kat(KURK, 1.04 - 0.02 * j) if (i * 3 + j) % 5 else KURK_K
                    if j == 3 and yz != "arka" and i % 2 == 0:
                        renk = KIZIL
                    elif 6 <= j <= 8:
                        renk = DERI if (i + j) % 2 else DERI_K
                    elif j >= 10:
                        renk = KURK_K if i % 2 else _kat(KURK_K, 0.7)
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", KURK)
        s.yuz(kol, "alt", _kat(KURK_K, 0.6))
    # Bacaklar: deri pantolon, dizde yama, baldırda sargı, kürk ayak (koyu pençe uçları)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 5:
                        renk = PANTOLON if (i + j) % 5 else _kat(PANTOLON, 0.8)
                    elif j == 5:
                        renk = DERI if yz == "on" else PANTOLON
                    elif j < 9:
                        renk = hex_("8a7a60") if (i + j) % 3 == 0 else _kat(PANTOLON, 0.9)
                    elif j < 11:
                        renk = KURK
                    else:
                        renk = KURK_K if (yz != "on" or i % 2) else hex_("2a1a0a")
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", hex_("2a1a0a"))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

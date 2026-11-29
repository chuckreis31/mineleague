"""Ölmez Savaşçı skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/olmez_savasci.png). Eski skin
skinler.py → olmez_savasci()'da kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/olmez_savasci.py) kurt kafası başlığı, enseden sarkan post, kürk pelerin, omuz kürkü, kayış,
kemer, peştamal, bileklik ve çizme ağzını çizer; skin aradaki yüzeyleri boyar: kızgın kaşlar, öfkeyle parlayan kızıl gözler,
gözlerin iki yanında kızıl savaş boyası, gür kızıl-kahve sakal ve bıyık; deri yelek (göğüs açık V), çıplak kollar (üst kolda
kızıl boya şeridi), deri sargılı önkol, koyu deri pantolon, sargılı baldır, kara çizme. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("e0a880")
TEN_K = hex_("b87e58")
SAC = hex_("7a3a1a")
SAKAL = hex_("8a4220")
SAKAL_K = hex_("5a2810")
DERI = hex_("6a4228")
DERI_K = hex_("402818")
PANTOLON = hex_("4a3020")
KIZIL = hex_("d02020")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(31)
    temel(s, TEN, SAC, hex_("ffb070"), hex_("ff2a18"), DERI, TEN, TEN, PANTOLON, hex_("2a1a0a"))
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kizgin", agiz="somurtma", sakal=True, kas_satiri=2)
    # Öfkeyle parlayan gözler (göz akı turuncu, bebek kızıl) ve iki yanda kızıl savaş boyası (çapraz çizgi)
    for i in (1, 6):
        s.p("kafa", "on", i, 4, hex_("ffb070"), 1)
    for i in (2, 5):
        s.p("kafa", "on", i, 4, hex_("ff2a18"), 0)
    for i, j in ((0, 3), (0, 4), (7, 3), (7, 4), (1, 5), (6, 5)):
        s.p("kafa", "on", i, j, KIZIL, 1)
    # Gür sakal: burnun altından çeneye (5. satırın yanları, 6-7. satırlar), bıyık; yanaklara ve yanlara taşar
    for j in (5, 6, 7):
        for i in range(8):
            if j == 5 and 2 <= i <= 5:
                continue
            s.p("kafa", "on", i, j, SAKAL if (i + j) % 3 else SAKAL_K, 3)
    for i in (2, 5):
        s.p("kafa", "on", i, 5, SAKAL_K, 2)          # bıyık uçları
    s.p("kafa", "on", 3, 6, hex_("4a1a0a"), 1)       # ağız
    s.p("kafa", "on", 4, 6, hex_("4a1a0a"), 1)
    for yz in ("sag", "sol"):
        for j in (4, 5, 6, 7):
            s.satir("kafa", yz, j, SAKAL if j > 4 else SAC, 0, 8)
    s.yuz("kafa", "alt", SAKAL_K)
    # Gövde: deri yelek, önde açık V (göğüs teni), yanlarda bağcık; kemer altı deri
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = _kat(DERI, 1.05 - 0.03 * j) if (i + j) % 4 else DERI_K
                if yz == "on" and j < 6 and abs(i - 3.5) < 3 - j * 0.5:
                    renk = TEN if j > 0 else _kat(TEN, 0.9)
                s.nokta(x + i, y + j, renk, 3)
        if yz in ("sag", "sol"):
            for j in range(1, 8, 2):
                s.p("govde", yz, 2, j, hex_("c8b080"), 1)
    s.yuz("govde", "ust", DERI)
    # Kollar: çıplak; üst kolda kızıl boya şeridi, önkolda deri sargı (bilekliğin üstü), el teni
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = _kat(TEN, 1.04 - 0.02 * j)
                    if j in (2, 3) and yz in ("sag", "on", "sol") and (i + j) % 3 != 0:
                        renk = KIZIL if yz != "sol" else _kat(KIZIL, 0.85)
                    elif 5 <= j <= 7:
                        renk = DERI if (i + j) % 2 else DERI_K
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", TEN)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: koyu deri pantolon, dizde yama, baldırda çapraz sargı, kara çizme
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
                    else:
                        renk = hex_("2a1a0a")
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", hex_("1a1008"))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

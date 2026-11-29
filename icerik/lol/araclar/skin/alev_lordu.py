"""Alev Lordu skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/alev_lordu.png).

Ateş ruhu: insan yüzü yok, ortak insan_yuzu yerine kömür yüz. 3B ek parçalar (araclar/model/alev_lordu.py) alev tacı,
omuz kayaları ve alevleri, el alevleri, göğüs kayası ve dizlikleri çizer; skin bütün bedeni boyar: kömür karası deri
(yontuk açık-koyu benekler), her yüzde dallanan lav çatlakları; yüzde öfkeli kor gözler (sarı çekirdek, turuncu hale),
alından gözlere inen çatlaklar, ağız yerinde yanan çatlak; ellerin ucu ve ayak tabanı kor. Dış katmanlar boş.
"""
import random

from skinler import PARCALAR, Skin, hex_

KOMUR = hex_("2e2422")
KOMUR_K = hex_("161010")
KOMUR_A = hex_("4e3e38")
LAV = hex_("ff7018")
LAV_A = hex_("ffd650")
KOR = hex_("c42c0e")


def _benek(s, parca, yz, tohum):
    x, y, w, h = PARCALAR[parca][yz]
    r = random.Random(tohum)
    for j in range(h):
        for i in range(w):
            g = r.random()
            s.nokta(x + i, y + j, KOMUR_A if g > 0.9 else (KOMUR_K if g < 0.25 else KOMUR), 3)


def _catlak(s, parca, yz, tohum, sayi):
    """Dallanan lav çatlağı: rastgele yürüyen çizgi, her üçüncü piksel açık lav."""
    x0, y0, w, h = PARCALAR[parca][yz]
    r = random.Random(tohum)
    for _ in range(sayi):
        x, y = r.randrange(w), r.randrange(h)
        for i in range(r.randint(5, 9)):
            s.nokta(x0 + x, y0 + y, LAV_A if i % 3 == 1 else LAV, 2)
            x = max(0, min(w - 1, x + r.choice((-1, 0, 1))))
            y = max(0, min(h - 1, y + (1 if r.random() < 0.7 else 0)))


def skin():
    s = Skin(25)
    tohum = 0
    for parca in ("kafa", "govde", "sag_kol", "sol_kol", "sag_bacak", "sol_bacak"):
        for yz in PARCALAR[parca]:
            tohum += 1
            _benek(s, parca, yz, tohum)
            if yz not in ("ust", "alt") and parca != "kafa":
                w, h = PARCALAR[parca][yz][2:]
                _catlak(s, parca, yz, tohum * 7, max(1, w * h // 44))
    # Yüz: alından gözlere inen çatlaklar, kor gözler (sarı çekirdek + turuncu dış), ağız çatlağı
    for j in range(8):                                          # yüz: düz koyu kömür (çatlaklar seçili)
        for i in range(8):
            s.p("kafa", "on", i, j, KOMUR if (i + j) % 5 else KOMUR_K, 2)
    for i, j in ((2, 1), (2, 2), (5, 1), (5, 2), (1, 0), (6, 0)):
        s.p("kafa", "on", i, j, LAV, 2)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 3, KOMUR_K, 1)                     # öfkeli kaş gölgesi
    for i in (1, 2, 5, 6):                                      # gözler: sarı-beyaz çekirdek, turuncu dış
        s.p("kafa", "on", i, 4, hex_("fff4b0") if i in (2, 5) else LAV_A, 1)
        s.p("kafa", "on", i, 5, LAV if i in (2, 5) else KOMUR_K, 1)
    s.p("kafa", "on", 2, 3, KOR, 1)
    s.p("kafa", "on", 5, 3, KOR, 1)
    for i in range(2, 6):
        s.p("kafa", "on", i, 6, LAV if i in (2, 5) else LAV_A, 1)
    s.p("kafa", "on", 3, 7, KOR, 1)
    _catlak(s, "kafa", "sag", 91, 2)
    _catlak(s, "kafa", "sol", 92, 2)
    _catlak(s, "kafa", "arka", 93, 3)
    # Göğüste ortadan yayılan çatlaklar, ellerin ucu ve ayak tabanı kor
    for j in range(5, 12):
        s.p("govde", "on", 3 + (j % 2), j, LAV if j % 3 else LAV_A, 2)
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            s.satir(kol, yz, 11, KOR)
        s.yuz(kol, "alt", LAV)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            s.satir(bacak, yz, 11, KOR)
        s.yuz(bacak, "alt", KOR)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

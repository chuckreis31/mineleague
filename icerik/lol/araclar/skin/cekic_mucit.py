"""Çekiç Mucit skini (64x64; araclar/skinler.py → textures/skin/cekic_mucit.png). Parti 21.

Kısa kahverengi saç, kararlı bakış, tek gözde altın çerçeveli mercek; lacivert-beyaz mucit ceketi (altın düğmeler, camgöbeği
göğüs çekirdeği), koyu eldiven, gri pantolon, kahverengi çizme. Dış katmanlar boş: zırh, omuzluk, etek 3B modelde
(araclar/model/cekic_mucit.py).
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("e0b090")
TEN_K = hex_("bc8c70")
SAC = hex_("5a3a20")
LACI = hex_("1c2c4a")
LACI_A = hex_("2a4068")
BEYAZ = hex_("e8eef4")
ALTIN = hex_("e8b850")
CAM = hex_("40f0e0")
GRI = hex_("4a5058")
SIYAH = hex_("1a1c22")
KAHVE = hex_("4a3020")


def skin():
    s = Skin(2103)
    temel(s, TEN, SAC, hex_("f0f4f8"), hex_("203048"), LACI, LACI, SIYAH, GRI, KAHVE)
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kararli", agiz="duz", sakal=False)
    # Sağ gözde altın çerçeveli mercek
    for (i, j) in ((4, 3), (6, 3), (4, 5), (6, 5), (5, 3), (5, 5), (4, 4), (6, 4)):
        s.p("kafa", "on", i, j, ALTIN, 1)
    # Gövde: lacivert ceket, beyaz önlük şeridi, altın düğmeler, ortada camgöbeği çekirdek
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = LACI_A if (i + j) % 7 == 0 else LACI
                if yz == "on" and i in (2, 5):
                    renk = BEYAZ
                s.nokta(x + i, y + j, renk, 3)
    for j in (2, 5, 8):
        s.p("govde", "on", 1, j, ALTIN, 1)
        s.p("govde", "on", 6, j, ALTIN, 1)
    for (i, j) in ((3, 3), (4, 3), (3, 4), (4, 4)):
        s.p("govde", "on", i, j, CAM, 1)
    s.satir("govde", "on", 10, KAHVE, 0, 8, 2)  # kemer
    s.yuz("govde", "ust", LACI)
    # Kollar: lacivert, beyaz manşet, koyu eldiven
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = SIYAH if j >= 10 else (BEYAZ if j == 9 else (LACI_A if (i + j) % 5 == 0 else LACI))
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", LACI)
        s.yuz(kol, "alt", SIYAH)
    # Bacaklar: gri pantolon, diz altı kahverengi çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    s.nokta(x + i, y + j, GRI if j < 7 else (KAHVE if j > 7 else ALTIN), 3)
        s.yuz(bacak, "alt", KAHVE)
    for yz in ("ceket", "sapka", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(yz, None)
    return s.im

"""Dört Kurşun skini (64x64; araclar/skinler.py → textures/skin/dort_kursun.png). Parti 17.

Yüzün alt yarısını örten krem sahne maskesi (bir yanı gülen, öbürü düz), koyu kızıl saç, altın kenarlı bordo ceket, krem yaka
ve kırmızı çiçekli yaka iğnesi, altın düğmeler, koyu eldiven, siyah pantolon ve çizme. Dış katmanlar: maskenin altın kenarı
(şapka katmanı) ve ceket etekleri.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("d8b090")
TEN_K = hex_("b48c70")
SAC = hex_("3a1410")
MASKE = hex_("f4e8d0")
BORDO = hex_("6a1020")
BORDO_A = hex_("8a1a2c")
BORDO_K = hex_("3a0812")
ALTIN = hex_("e0b040")
KREM = hex_("fff0d8")
KIRMIZI = hex_("c01828")
SIYAH = hex_("1a1418")


def skin():
    s = Skin(1701)
    temel(s, TEN, SAC, hex_("f0ece6"), hex_("401018"), BORDO, BORDO, SIYAH, SIYAH, SIYAH)
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="kararli", agiz="duz", sakal=False)
    # Maske: yüzün 4-7. satırları krem; sağ yarıda gülümseyen kırmızı ağız, solda düz çizgi; gözler koyu delik
    for j in range(4, 8):
        s.satir("kafa", "on", j, MASKE, 0, 8, 2)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, hex_("200608"), 1)
    s.p("kafa", "on", 2, 4, hex_("ff5060"), 1)
    s.p("kafa", "on", 5, 4, hex_("ff5060"), 1)
    s.p("kafa", "on", 1, 6, KIRMIZI, 1)
    s.p("kafa", "on", 2, 7, KIRMIZI, 1)
    s.p("kafa", "on", 3, 7, KIRMIZI, 1)
    s.p("kafa", "on", 5, 6, BORDO_K, 1)
    s.p("kafa", "on", 6, 6, BORDO_K, 1)
    s.sutun("kafa", "on", 4, ALTIN, 4, 8, 1)  # maskenin ortasındaki altın çizgi
    # Gövde: bordo ceket, krem yaka üçgeni, altın düğmeler, yaka çiçeği
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = BORDO_A if (i + j) % 6 == 0 else BORDO
                if yz == "on" and 3 <= i <= 4 and j < 5 - abs(i - 3.5):
                    renk = KREM
                if yz == "on" and i in (0, 7):
                    renk = ALTIN
                s.nokta(x + i, y + j, renk, 3)
    for j in (6, 8, 10):
        s.p("govde", "on", 4, j, ALTIN, 1)
    s.p("govde", "on", 1, 2, KIRMIZI, 1)
    s.p("govde", "on", 2, 2, ALTIN, 1)
    s.satir("govde", "on", 9, BORDO_K, 0, 8, 2)  # kemer
    s.yuz("govde", "ust", BORDO_K)
    # Kollar: bordo, altın manşet, siyah eldiven
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = SIYAH if j >= 10 else (ALTIN if j == 9 else (BORDO_A if (i + j) % 5 == 0 else BORDO))
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", BORDO_K)
        s.yuz(kol, "alt", SIYAH)
    # Bacaklar: siyah pantolon, diz altı çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    s.nokta(x + i, y + j, hex_("2a2228") if j < 8 else SIYAH, 3)
        s.yuz(bacak, "alt", SIYAH)
    # Dış katmanlar: ceket etekleri (gövde dış katmanının alt 3 satırı) ve maskenin altın kenarı
    s.parca("ceket", None)
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["ceket"][yz]
        for j in range(h - 3, h):
            for i in range(w):
                s.nokta(x + i, y + j, BORDO if (yz != "on" or i in (0, 1, 6, 7)) else None, 3)
    s.parca("sapka", None)
    for yz in ("sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(yz, None)
    return s.im

"""Kart Falcısı skini (64x64; araclar/skinler.py → textures/skin/kart_falcisi.png). Parti 17.

İnce bıyıklı, keçi sakallı yüz; şapka katmanında mor şapka gövdesi ve altın bant (geniş kenar katmanda çizilemez); mor yelek,
krem gömlek, kırmızı kuşak, altın düğmeler; kollarda mor ceket, manşetten çıkan kart; koyu pantolon ve cilalı ayakkabı.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("d0a080")
TEN_K = hex_("aa7e60")
SAC = hex_("2a1a14")
MOR = hex_("3a1a5a")
MOR_A = hex_("5a2a8a")
MOR_K = hex_("1e0c30")
ALTIN = hex_("ffd040")
KREM = hex_("f4ecdc")
KIRMIZI = hex_("c02a28")
SIYAH = hex_("181420")


def skin():
    s = Skin(1703)
    temel(s, TEN, SAC, hex_("f0ece6"), hex_("3a1a4a"), MOR, MOR, TEN, SIYAH, SIYAH)
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="duz", agiz="duz", sakal=False)
    for i in range(2, 6):  # bıyık
        s.p("kafa", "on", i, 5, SAC, 1)
    s.p("kafa", "on", 3, 7, SAC, 1)  # keçi sakal
    s.p("kafa", "on", 4, 7, SAC, 1)
    # Şapka katmanı: mor tepe ve altın bant
    s.parca("sapka", None)
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["sapka"][yz]
        for j in range(3):
            for i in range(w):
                s.nokta(x + i, y + j, ALTIN if j == 2 else MOR, 3)
    s.yuz("sapka", "ust", MOR)
    # Gövde: yelek kenarları mor, ortada krem gömlek, kırmızı kuşak, altın düğmeler
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = MOR_A if (i + 2 * j) % 9 == 0 else MOR
                if yz == "on" and 2 <= i <= 5:
                    renk = KREM
                if j in (8, 9):
                    renk = KIRMIZI
                s.nokta(x + i, y + j, renk, 3)
    for j in (2, 4, 6):
        s.p("govde", "on", 2, j, ALTIN, 1)
    s.p("govde", "on", 3, 0, KIRMIZI, 1)  # boyun bağı
    s.p("govde", "on", 4, 0, KIRMIZI, 1)
    s.yuz("govde", "ust", MOR_K)
    # Kollar: mor ceket kolu, beyaz manşet, ten el; sağ manşette altın kart ucu
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = TEN if j >= 10 else (KREM if j == 9 else (MOR_A if (i + j) % 6 == 0 else MOR))
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", MOR_K)
    s.p("sag_kol", "on", 1, 8, ALTIN, 1)
    s.p("sag_kol", "on", 2, 8, KREM, 1)
    # Bacaklar
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    s.nokta(x + i, y + j, hex_("262234") if j < 10 else SIYAH, 3)
        s.yuz(bacak, "alt", SIYAH)
    for katman in ("ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

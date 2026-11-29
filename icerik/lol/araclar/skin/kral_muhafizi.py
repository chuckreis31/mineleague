"""Kral Muhafızı skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/kral_muhafizi.png).

3B zırh ek parçaları (araclar/model/kral_muhafizi.py) omuzluk, göğüs plakası, kemer, peştamal, pelerin, miğfer, dirseklik,
bileklik, uyluk plakası ve dizliği kendisi çizer; skin aradaki yüzeyleri boyar: yüz (kare çene, sakal gölgesi, mavi göz),
zincir zırhlı kollar ve çelik eldiven, gövdenin yanları (çelik + mavi astar), mavi pantolon (kıvrımlı), çelik baldırlık ve
koyu çelik ayakkabı. Dış katmanlar boş (eski boyalı omuzluk / pelerin 3B parçalara geçti).
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("e0ac86")
TEN_K = hex_("c48a66")
SAC = hex_("4a3020")
CELIK = hex_("c8ccd6")
CELIK_A = hex_("e4e8f0")
CELIK_K = hex_("8a92a4")
ZINCIR = hex_("9aa2b2")
ZINCIR_K = hex_("666e80")
MAVI = hex_("2a4aa0")
MAVI_A = hex_("3a5cc0")
MAVI_K = hex_("1c3478")
ALTIN = hex_("f2c94c")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(4)
    temel(s, TEN, SAC, hex_("f4f4f4"), hex_("2a5aa8"), CELIK, ZINCIR, CELIK, MAVI, CELIK_K)
    # --- Yüz (ortak, _insan.py): düz kaşlar miğfer bandının hemen altında, mavi göz, burun gölgesi, kare çene, sakal gölgesi
    insan_yuzu(s, TEN, TEN_K, SAC, ifade="duz", agiz="duz", sakal=True, kas_satiri=2)
    # --- Gövde: çelik üst (plakanın altı), kemer altı mavi astar ve altın kenar --------------------------------------
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                if j < 8:
                    renk = _kat(CELIK, 1.08 - 0.03 * j)
                elif j < 10:
                    renk = hex_("5a3a28")
                else:
                    renk = MAVI_A if (i + (1 if yz in ("on", "arka") else 0)) % 3 else MAVI_K
                s.nokta(x + i, y + j, renk, 3)
        if yz in ("sag", "sol"):  # yan: kayış ve perçin
            s.sutun("govde", yz, 1, CELIK_K, 0, 8)
            s.p("govde", yz, 1, 2, ALTIN, 1)
        s.satir("govde", yz, 11, ALTIN)
    s.yuz("govde", "ust", CELIK_A)
    # --- Kollar: zincir zırh (koyu halka deseni), dirsek altında çelik şerit, çelik eldiven + altın parmak eklemi -----
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 9:
                        renk = ZINCIR_K if (i + j) % 2 == 0 else _kat(ZINCIR, 1.08 - 0.02 * j)
                    else:
                        renk = _kat(CELIK, 1.12 - 0.1 * (j - 9))
                    s.nokta(x + i, y + j, renk, 3)
            s.satir(kol, yz, 9, CELIK_A)
            s.satir(kol, yz, 11, CELIK_K)
        s.satir(kol, "on", 10, ALTIN, 0, 4)
        s.yuz(kol, "ust", CELIK)
        s.yuz(kol, "alt", CELIK_K)
    # --- Bacaklar: kıvrımlı mavi pantolon, altın kenarlı çelik baldırlık, koyu çelik ayakkabı ------------------------
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 6:
                        renk = MAVI_A if (i + j // 2) % 3 == 0 else (MAVI_K if (i + j // 2) % 3 == 2 else MAVI)
                    elif j == 6:
                        renk = ALTIN if yz != "arka" else MAVI_K
                    elif j < 11:
                        isik = 1.2 if (yz == "on" and i == 1) else 1.0
                        renk = _kat(CELIK, (1.06 - 0.06 * (j - 7)) * isik) if yz != "arka" else MAVI_K
                    else:
                        renk = _kat(CELIK_K, 0.8)
                    s.nokta(x + i, y + j, renk, 3)
        s.satir(bacak, "on", 10, CELIK_K)
        s.yuz(bacak, "alt", _kat(CELIK_K, 0.6))
    # Dış katmanlar boş: şapka, ceket, kol / bacak kılıfları (3B parçalar çiziyor)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

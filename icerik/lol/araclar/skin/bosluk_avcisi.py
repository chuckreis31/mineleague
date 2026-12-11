"""Boşluk Avcısı skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/bosluk_avcisi.png).

3B ek parçalar (araclar/model/bosluk_avcisi.py) kabuk tepesini, enseyi, boynuzları, göğüs / sırt kabuğunu, pençeleri ve zırh
plakalarını çizer; skin aradaki yüzeyleri boyar: koyu mor kitin yüz (iki menekşe yarık göz, alt yüzde dişli çene çizgisi),
yanlarda ve arkada kabuk eklemleri; gövde, kollar ve bacaklar koyu kitin (eklem halkaları, yer yer yeşil benek). İnsan yüzü
yok (böcek başı). Dış katmanlar boş.
"""
from skinler import PARCALAR, Skin, hex_, temel

KABUK = hex_("4a3470")
KABUK_K = hex_("1a1028")
KABUK_A = hex_("7a5aa8")
MENEKSE = hex_("d296ff")
YESIL = hex_("60d296")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def _kitin(s, parca, yz, eklem=4, benek=0):
    x, y, w, h = PARCALAR[parca][yz]
    for j in range(h):
        for i in range(w):
            renk = _kat(KABUK, 1.08 - 0.03 * (j % eklem))
            if j % eklem == eklem - 1:
                renk = KABUK_K
            elif i in (0, w - 1):
                renk = _kat(KABUK, 0.85)
            if benek and (i * 3 + j * 7) % benek == 0:
                renk = _kat(YESIL, 0.7)
            s.nokta(x + i, y + j, renk, 2)


def skin():
    s = Skin(58)
    temel(s, KABUK, KABUK_K, MENEKSE, MENEKSE, KABUK, KABUK, KABUK_K, KABUK, KABUK_K)
    # Yüz: kitin plaka, menekşe yarık gözler (satır 3-4), alt yüzde dişli çene
    for yz in ("on", "sag", "sol", "arka", "ust"):
        _kitin(s, "kafa", yz, eklem=3)
    for i in range(8):
        s.p("kafa", "on", i, 0, KABUK_A, 0)
    for i, j in ((1, 3), (2, 4), (6, 3), (5, 4)):
        s.p("kafa", "on", i, j, MENEKSE, 0)
    s.p("kafa", "on", 3, 2, KABUK_A, 0)
    s.p("kafa", "on", 4, 2, KABUK_A, 0)
    for i in range(2, 6):
        s.p("kafa", "on", i, 6, KABUK_K, 0)
    for i in (2, 4):
        s.p("kafa", "on", i, 7, MENEKSE, 0)
    s.p("kafa", "on", 3, 6, MENEKSE, 0)
    s.p("kafa", "on", 5, 6, MENEKSE, 0)
    for yz in ("on", "arka", "sag", "sol"):
        _kitin(s, "govde", yz, eklem=3, benek=11)
    s.yuz("govde", "ust", KABUK)
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            _kitin(s, kol, yz, eklem=4, benek=13)
        s.yuz(kol, "ust", KABUK_A)
        s.yuz(kol, "alt", MENEKSE)
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            _kitin(s, bacak, yz, eklem=4)
        s.yuz(bacak, "alt", KABUK_K)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

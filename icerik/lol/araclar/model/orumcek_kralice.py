"""Örümcek Kraliçe (Parti 21): insan biçiminin ek parçaları (client/model/sampiyon/OrumcekKraliceModeli,
orumcek_kralice.png 128x64) ve örümcek biçiminin tam modeli (orumcek_kralice_orumcek.png 128x64). Silah yok (büyücü).
Renkler skinle aynı aile (araclar/skin/orumcek_kralice.py): kara-mor, kızıl, kemik beyazı.

Tasarım (özgün): insan: kızıl taşlı kara taç (beş sivri uç), omuzlarda ikişer kıvrık kara örümcek bacağı (kızıl eklem),
kızıl kenarlı kara pelerin ve peştamal, kemer. Örümcek: kara-mor parlak kabuk, karın sırtında kızıl kum saati işareti ve
kızıl yan çizgiler, kızıl gözler, kemik beyazı dişler, başta küçük kara taç, bacaklarda kızıl eklem halkaları.
"""
from _doku import *

KARA = (30, 10, 40)
MOR = (70, 30, 100)
KIZIL = (200, 24, 48)
KIZIL_A = (255, 64, 96)
KEMIK = (240, 232, 236)
DERI = (40, 20, 30)

PARCALAR = {
    "tac": (40, 0, 9, 2, 9), "tac_uc": (76, 0, 1, 3, 1), "omuz_bacak": (80, 0, 1, 6, 1), "uc": (84, 0, 1, 4, 1),
    **kemer_yerleri(0, 16),
    **pestamal_yerleri(24, 30),
    **pelerin_yerleri(0, 30, 10, 18),
}
P = PARCALAR

ORUMCEK = {
    "gogus": (0, 0, 8, 5, 8), "karin": (32, 0, 10, 8, 11), "kafa": (74, 0, 6, 4, 4), "dis": (94, 0, 1, 3, 1),
    "tac": (100, 0, 5, 2, 2), "bacak": (0, 20, 8, 2, 2), "bacak_alt": (20, 20, 2, 14, 2),
}
KABUK = merdiven_kur(MOR, 8)
KIZIL_R = merdiven_kur(KIZIL, 6)


def insan():
    img = yeni(128, 64)
    metal_boya(img, P["tac"], KARA, tohum=1, parlama=0.25, trim=KIZIL)
    yuz_boya(img, P["tac"], "on", lambda i, j, w, h: golge(KIZIL_A, 1.2) if i == w // 2 else None)
    metal_boya(img, P["tac_uc"], KARA, tohum=2, parlama=0.3)
    yuz_boya(img, P["tac_uc"], "on", lambda i, j, w, h: golge(KIZIL, 1.0) if j == 0 else None)
    for ad in ("omuz_bacak", "uc"):
        metal_boya(img, P[ad], KARA, tohum=3, parlama=0.25)
        for yz in ("on", "arka", "sag", "sol"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge(KIZIL, 1.0) if j == h - 1 or (ad == "uc" and j == 0) else None)
    metal_boya(img, P["kemer"], DERI, tohum=4, parlama=0.1, alt_kenar=0.6)
    metal_boya(img, P["toka"], KIZIL, tohum=5, parlama=0.25)
    kumas_boya(img, P["etek"], KARA, tohum=6, kivrim=2, kenar=KIZIL)
    kumas_boya(img, P["pelerin"], KARA, tohum=7, kivrim=3, kenar=KIZIL, ust_kenar=KIZIL)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(KIZIL, 0.6 + 0.08 * (i % 3)))
    yuz_boya(img, P["pelerin"], "arka", lambda i, j, w, h: golge(KIZIL_A, 1.0) if (j == h // 2 and abs(i - w // 2) <= 1) or
             (abs(j - h // 2) == 1 and i == w // 2) else None)
    kaydet(img, "orumcek_kralice")


def orumcek():
    img = yeni(128, 64)
    kabuk = deri_boyayici(3.4, pul=(3, 2), parlaklik=0.25)
    for ad in ("gogus", "karin", "kafa", "bacak", "bacak_alt"):
        boya_kutu(img, ORUMCEK[ad], KABUK, kabuk, tohum=len(ad))
    boya_kutu(img, ORUMCEK["tac"], KIZIL_R, lambda y, fx, fy, fw, fh, r: 2.0 + isik(y, fy, fh), tohum=7)
    boya_kutu(img, ORUMCEK["dis"], merdiven_kur(KEMIK, 6), kemik_boyayici(uc_yukari=False, taban=3.6, halka=0), tohum=8)
    # Karın sırtında kızıl kum saati, yanlarda kızıl çizgi
    x0, y0, w, h = yuzler(ORUMCEK["karin"])["ust"]
    for fy in range(h):
        gen = abs(fy - (h - 1) / 2) / ((h - 1) / 2) * 2.5 + 0.5
        for fx in range(w):
            if abs(fx - (w - 1) / 2) <= gen and 1 <= fy <= h - 2:
                img.putpixel((x0 + fx, y0 + fy), golge(KIZIL_A if abs(fx - (w - 1) / 2) < 0.6 else KIZIL, 1.0))
    for yz in ("sag", "sol"):
        x0, y0, w, h = yuzler(ORUMCEK["karin"])[yz]
        for fx in range(w):
            img.putpixel((x0 + fx, y0 + 2), golge(KIZIL, 0.9))
    # Kafa önü: altı kızıl göz
    x0, y0, w, h = yuzler(ORUMCEK["kafa"])["on"]
    for (gx, gy) in ((1, 0), (4, 0), (2, 1), (3, 1), (0, 1), (5, 1)):
        img.putpixel((x0 + gx, y0 + gy), golge(KIZIL_A, 1.0 if gy == 0 else 0.85))
    # Bacak eklemleri: üst parçanın ucunda, alt parçanın üstünde kızıl halka
    for yz in ("on", "arka", "ust", "alt"):
        x0, y0, w, h = yuzler(ORUMCEK["bacak"])[yz]
        for fy in range(h):
            img.putpixel((x0 + w - 1, y0 + fy), golge(KIZIL, 1.0))
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, w, h = yuzler(ORUMCEK["bacak_alt"])[yz]
        for fx in range(w):
            img.putpixel((x0 + fx, y0), golge(KIZIL, 1.0))
            img.putpixel((x0 + fx, y0 + h - 1), golge(KEMIK, 0.8))
    kaydet(img, "orumcek_kralice_orumcek")


def uret():
    insan()
    orumcek()

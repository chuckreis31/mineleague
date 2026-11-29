"""Kral Muhafızı: zırh ek parçaları (client/model/sampiyon/KralMuhafiziModeli, 128x64) ve elde büyük kılıç
(silah("kral_muhafizi")). Renkler skinle aynı aile (araclar/skinler.py → kral_muhafizi): beyaz-çelik, kraliyet mavisi, altın.

Tasarım (özgün): kat kat yuvarlak beyaz-çelik omuzluklar (boyun yanında dik kanat), altın amblemli göğüs plakası, deri
kemer + altın toka, önde mavi peştamal, sırtta kısa mavi pelerin, altın tepeli miğfer bandı + mavi tüy, dirseklik, bileklik,
uyluk plakası, dizlik. Kılıç: kalın, kabartma orta sırtlı geniş namlu, aşağı kıvrık uçlu altın siper, mavi taşlı göbek,
mavi-altın sarılı uzun kabza, taşlı topuz.

Yüzeyler düz bırakılmaz: metalde yukarıdan aşağı ışık → gölge, cilalı parlama şeridi, üst kenarda parlak çizgi, alt kenarda
koyu çizgi, perçin; kumaşta dikey kıvrım, altın kenar.
"""
import math
import random

from _doku import *

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
CELIK = (206, 212, 224)          # beyaz-çelik (omuzluk, miğfer, göğüs)
CELIK_GRI = (164, 172, 188)      # koyu çelik (lamlar, dizlik)
NAMLU = (196, 206, 220)          # kılıç namlusu
ALTIN = (236, 190, 70)
MAVI = (44, 78, 168)
MAVI_KOYU = (28, 46, 112)
DERI = (96, 62, 42)
TAS = (70, 130, 236)             # mavi taş

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki InsanParcalari kurucularına verilen (u, v) ile aynı ------------------
PARCALAR = {
    **migfer_yerleri(0, 0),            # bant, kubbe (0, 12), tepe (40, 0)
    **tuy_yerleri(60, 0, 40, 6),       # tüy, ucu (40, 6)
    **gogus_yerleri(0, 24),            # göğüs plakası, amblem (20, 24)
    **kemer_yerleri(0, 32),            # kemer, toka (28, 32)
    **pestamal_yerleri(36, 32),        # etek
    **pelerin_yerleri(0, 40),
    **omuzluk_yerleri(80, 0),          # kubbe, lam1 (80, 11), lam2 (80, 19), kanat (108, 0); sol omuz aynalı
    **kol_zirhi_yerleri(80, 26),       # dirseklik, bileklik (100, 26)
    **bacak_zirhi_yerleri(80, 34),     # dizlik, uyluk plakası (80, 40)
}
P = PARCALAR


def zirh():
    img = yeni(128, 64)
    # Miğfer: çelik bant (altın alt kenar), kubbe, altın tepe, mavi tüy
    metal_boya(img, P["bant"], CELIK, tohum=1, trim=ALTIN, percin=ALTIN)
    metal_boya(img, P["kubbe"], CELIK, tohum=2, parlama=0.22)
    metal_boya(img, P["tepe"], ALTIN, tohum=3, parlama=0.2)
    kumas_boya(img, P["tuy"], MAVI, tohum=4, kivrim=2, kenar=None)
    kumas_boya(img, P["tuy_uc"], (66, 104, 206), tohum=5, kivrim=2, kenar=None)
    for ad in ("tuy", "tuy_uc"):   # tüyün yan yüzlerinde arkaya yatık lifler (açık / koyu mavi), ön kenar açık
        for yz in ("sag", "sol"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge((126, 166, 244), 1.0) if (j - i) % 3 == 0
                     else (golge(MAVI_KOYU, 1.0) if (j - i) % 3 == 2 else None))
    # Miğfer bandının önünde altın arma (taç ucu + mavi taş), kubbenin tepesinde ön-arka altın sırt
    yuz_boya(img, P["bant"], "on", lambda i, j, w, h: (golge(TAS, 1.2) if i in (4, 5) and j == 1 else golge(ALTIN, 1.15 - 0.1 * j))
             if 3 <= i <= 6 and (j == 1 or i in (3, 6) or j == 0) else None)
    yuz_boya(img, P["kubbe"], "ust", lambda i, j, w, h: golge(ALTIN, 1.1 if j % 2 else 0.95) if i == w // 2 else None)
    yuz_boya(img, P["kubbe"], "on", lambda i, j, w, h: golge(ALTIN, 1.0) if i == w // 2 else None)
    yuz_boya(img, P["kubbe"], "arka", lambda i, j, w, h: golge(ALTIN, 0.9) if i == w // 2 else None)
    # Göğüs plakası: çelik, ortada altın V (portredeki amblem), kenarlarda koyu çizgi
    metal_boya(img, P["gogus"], CELIK, tohum=6, parlama=0.2)

    def v_amblem(i, j, w, h):
        orta = (w - 1) / 2
        if j <= 4 and abs(i - orta) <= 3.6 - j * 0.8:
            return golge(ALTIN, 1.2 if j == 0 else 1.0 - j * 0.04)
        if j == h - 1:
            return golge(CELIK, 0.55)
        return None
    yuz_boya(img, P["gogus"], "on", v_amblem)
    metal_boya(img, P["amblem"], ALTIN, tohum=7, parlama=0.25)
    yuz_boya(img, P["amblem"], "on", lambda i, j, w, h: (golge(TAS, 1.25) if j == 1 else golge(TAS, 0.9)) if i == 1 and j in (1, 2) else None)
    # Kemer: koyu deri, altın perçinler; toka altın + mavi taş
    metal_boya(img, P["kemer"], DERI, tohum=8, parlama=0.08, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(ALTIN, 1.1) if j == 0 and i % 3 == 1 else None)
    metal_boya(img, P["toka"], ALTIN, tohum=9, parlama=0.25)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(TAS, 1.1) if i == 1 and j == 1 else None)
    # Önde peştamal: mavi, altın kenar, ortada küçük altın taç işareti
    kumas_boya(img, P["etek"], MAVI, tohum=10, kivrim=2, ust_kenar=ALTIN)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: golge(ALTIN, 1.05) if (j == 3 and i in (0, 3)) or (j == 4 and 0 <= i <= 3) or (j == 2 and i in (0, 3)) else None)
    # Pelerin: dış yüz (arka) zengin mavi + altın kenar, iç yüz (ön) koyu mavi
    kumas_boya(img, P["pelerin"], MAVI, tohum=11, kivrim=3, ust_kenar=ALTIN)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(MAVI_KOYU, 0.9 + 0.1 * math.sin(i * 2.1)))
    yuz_boya(img, P["pelerin"], "arka", lambda i, j, w, h: golge(ALTIN, 1.0) if i in (0, w - 1) and 0 < j < h - 2 else None)
    # Omuzluk: beyaz-çelik kubbe (altın alt kenar, perçin), iki lam (biraz koyu), dik kanat
    metal_boya(img, P["omuz"], CELIK, tohum=12, parlama=0.24, trim=ALTIN, percin=ALTIN)
    metal_boya(img, P["lam1"], CELIK, tohum=13, parlama=0.16, alt_kenar=0.5)
    metal_boya(img, P["lam2"], CELIK_GRI, tohum=14, parlama=0.14, alt_kenar=0.5, trim=ALTIN)
    metal_boya(img, P["kanat"], CELIK, tohum=15, parlama=0.2, trim=ALTIN)
    # Dirseklik, bileklik: çelik + altın şerit
    metal_boya(img, P["dirsek"], CELIK_GRI, tohum=16, parlama=0.2, percin=ALTIN)
    metal_boya(img, P["bilek"], CELIK, tohum=17, parlama=0.2, trim=ALTIN)
    # Dizlik ve uyluk plakası
    metal_boya(img, P["dizlik"], CELIK, tohum=18, parlama=0.25)
    yuz_boya(img, P["dizlik"], "on", lambda i, j, w, h: golge(ALTIN, 1.15) if i == 1 and j == 1 else None)
    metal_boya(img, P["uyluk"], CELIK_GRI, tohum=19, parlama=0.16, trim=ALTIN)
    for yz in ("on", "sag", "sol", "arka"):   # uyluk plakasında yatay lam çizgisi
        yuz_boya(img, P["uyluk"], yz, lambda i, j, w, h: golge(CELIK_GRI, 0.62) if j == 1 else None)
    kaydet(img, "kral_muhafizi")


# --- Kılıç ------------------------------------------------------------------------------------------------------------
# (x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dikey modellenir (kabza altta, uç +Y, eksen x = z = 8)
KILIC = [
    ("topuz", 6.5, -5, 6.5, 3, 3, 3, 0, 46),
    ("topuz_uc", 7.5, -6, 7.5, 1, 1, 1, 12, 46),
    ("kabza", 7, -2, 7, 2, 6, 2, 0, 52),
    ("siper", 2, 4, 6.5, 12, 2, 3, 0, 36),
    ("siper_uc_sag", 1, 2, 7, 2, 2, 2, 30, 36),
    ("siper_uc_sol", 13, 2, 7, 2, 2, 2, 30, 36),
    ("gobek", 6.5, 3.5, 6, 3, 3, 4, 38, 36),
    ("namlu", 5.5, 6, 7.5, 5, 18, 1, 0, 0),
    ("sirt", 7.5, 6.5, 7, 1, 16, 2, 12, 0),
    ("uc1", 6.5, 24, 7.5, 3, 2, 1, 18, 0),
    ("uc2", 7.5, 26, 7.5, 1, 2, 1, 26, 0),
]


def _k(ad):
    for k in KILIC:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _kyer(ad):
    _, x, y, z, w, h, d, u, v = _k(ad)
    return (u, v, w, h, d)


def _kyuz(ad, yz):
    return yuz(*_kyer(ad), yz)


def kilic():
    doku = yeni(64, 64)
    r = random.Random(41)
    PARLAK = (246, 250, 255)
    # Namlu (5x18x1): geniş yüzlerde (on/arka) ortası koyu oluk çevresi, kenarlara doğru açılan çelik, en dış sütun parlak
    # kenar (bilenmiş ağız), yukarı doğru hafif aydınlanma; dar yüzler (sag/sol) parlak ağız.
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _kyuz("namlu", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                i = x - x0
                t = (y - y0) / (y1 - y0 - 1)
                ton = {0: 1.22, 1: 0.98, 2: 0.78, 3: 0.98, 4: 1.22}[i]
                oran = ton * (1.06 - 0.16 * t) * (1 + r.uniform(-0.03, 0.03))
                doku.putpixel((x, y), golge(NAMLU, oran))
        # dip (siperin üstü): altın kakma iki satır
        for x in range(x0, x1):
            doku.putpixel((x, y1 - 1), golge(ALTIN, 0.95))
            doku.putpixel((x, y1 - 2), golge(ALTIN, 1.15) if (x - x0) in (1, 3) else golge(NAMLU, 0.8))
    for yz in ("sag", "sol"):
        x0, y0, x1, y1 = _kyuz("namlu", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                doku.putpixel((x, y), golge(PARLAK, 0.95 - 0.12 * (y - y0) / (y1 - y0)))
    for yz in ("ust", "alt"):
        boya(doku, _kyuz("namlu", yz), NAMLU)
    # Orta sırt (kabartma, 1x16x2): ön/arka ince, sag/sol geniş yüz: ışıklı üst sütun, koyu alt; mavi rün çizgileri
    metal_kutu(doku, _kyer("sirt"), NAMLU, r, isik=1.05)
    for yz in ("sag", "sol"):
        x0, y0, x1, y1 = _kyuz("sirt", yz)
        for y in range(y0, y1):
            doku.putpixel((x0, y), golge(PARLAK, 1.0))
            doku.putpixel((x1 - 1, y), golge(NAMLU, 0.62))
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _kyuz("sirt", yz)
        for y in range(y0, y1):
            mavi = (y - y0) % 4 == 1 and y < y1 - 3
            doku.putpixel((x0, y), golge(TAS, 1.15) if mavi else golge(NAMLU, 0.86 - 0.1 * (y - y0) / (y1 - y0)))
    # Uç parçaları
    for ad in ("uc1", "uc2"):
        metal_kutu(doku, _kyer(ad), NAMLU, r, isik=1.12)
        for yz in ("on", "arka"):
            x0, y0, x1, y1 = _kyuz(ad, yz)
            for y in range(y0, y1):
                doku.putpixel((x0, y), golge(PARLAK, 1.0))
                doku.putpixel((x1 - 1, y), golge(PARLAK, 1.0))
    # Siper: altın, üst kenar parlak, alt kenar koyu; uçlar aşağı kıvrık; ortada mavi taşlı göbek
    for ad in ("siper", "siper_uc_sag", "gobek"):
        metal_kutu(doku, _kyer(ad), ALTIN, r, isik=1.1, parlama=0.22)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _kyuz("siper", yz)
        for x in range(x0, x1, 3):  # oyma çizgileri
            doku.putpixel((x, y0 + 1), golge(ALTIN, 0.7))
        x0, y0, x1, y1 = _kyuz("gobek", yz)
        doku.putpixel((x0 + 1, y0 + 1), golge(TAS, 1.35))
        doku.putpixel((x0 + 1, y0 + 2), golge(TAS, 0.9))
        doku.putpixel((x0, y0 + 1), golge(TAS, 0.75))
        doku.putpixel((x0 + 2, y0 + 1), golge(TAS, 0.75))
    # Kabza: koyu mavi deri, çapraz altın tel sarım
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _kyuz("kabza", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                tel = (x - x0 + y - y0) % 3 == 0
                doku.putpixel((x, y), golge(ALTIN, 1.0) if tel else golge(MAVI_KOYU, 1.15 - 0.25 * ((x - x0) % 2)))
    for yz in ("ust", "alt"):
        boya(doku, _kyuz("kabza", yz), MAVI_KOYU)
    # Topuz: altın, dört yanında mavi taş
    metal_kutu(doku, _kyer("topuz"), ALTIN, r, isik=1.1, parlama=0.25)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _kyuz("topuz", yz)
        doku.putpixel((x0 + 1, y0 + 1), golge(TAS, 1.3))
    metal_kutu(doku, _kyer("topuz_uc"), ALTIN, r, isik=0.9)
    kutular = [k[1:] for k in KILIC]
    silah("kral_muhafizi", kutular, doku, tutus=TUTUS)


# Tutuş: TUTUS_DIK temel; birinci şahısta kılıç ekranın sağ altında, uç sol üste yatık, nişangâhtan uzak
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 7.0, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 7.0, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.4, 2.6, 1.13], "scale": [0.45, 0.45, 0.45]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.4, 2.6, 1.13], "scale": [0.45, 0.45, 0.45]},
}


def uret():
    zirh()
    kilic()

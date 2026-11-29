"""Kılıç Ustası: gezgin kılıççının ek parçaları (client/model/sampiyon/KilicUstasiModeli, 128x64) ve elde ince düz kılıç
(silah("kilic_ustasi")). Renkler skinle aynı aile (araclar/skin/kilic_ustasi.py): koyu orman yeşili, hasır sarısı, altın.

Tasarım (özgün): geniş konik hasır şapka (örgü deseni, tepede halkalar, koyu yeşil şapka bağı, tepe düğmesi), alt yüzde
yeşil bez maske (yatay kıvrımlı), omuzları saran yeşil atkı ve önünde altın V yaka, kahverengi bez kuşak + altın toka,
önde koyu yeşil etek (altın kenar), sırtta uzun koyu yeşil pelerin (altın kenar, alt kenarı yırtık) ve pelerinin üstünde
çapraz boş kın (siyah-yeşil cilalı tahta, altın ağızlık ve uç), altın bileklikler.
Kılıç: ince, düz, iki ağızlı uzun namlu (ortası sırtlı, dibinde yeşil kakma), bulut kıvrımlı altın siper, yeşil sargılı
kabza, altın topuz ve topuzdan sarkan yeşil püskül.
"""
import math
import random

from _doku import *

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
YESIL = (46, 106, 58)
YESIL_K = (26, 58, 34)
YESIL_A = (86, 150, 92)
HASIR = (206, 172, 98)
HASIR_K = (140, 108, 52)
HASIR_A = (236, 210, 140)
ALTIN = (240, 200, 80)
ALTIN_K = (168, 124, 40)
KAHVE = (96, 62, 36)
KIN = (30, 40, 34)
CELIK = (200, 214, 214)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "sapka_kenar": (0, 0, 14, 1, 14),
    "sapka1": (0, 15, 10, 2, 10),
    "sapka2": (40, 15, 6, 2, 6),
    "sapka_uc": (64, 15, 2, 1, 2),
    "maske": (22, 47, 9, 3, 1),
    "atki": (38, 27, 9, 3, 5),
    **kemer_yerleri(66, 27),               # kemer, toka (94, 27)
    **pestamal_yerleri(104, 27, 6, 8),     # etek
    **pelerin_yerleri(0, 27, 10, 18),
    "kin": (22, 27, 2, 14, 1),
    "kin_agiz": (28, 27, 3, 2, 2),
    "kin_uc": (28, 31, 3, 2, 2),
    "bilek": (0, 47, 5, 2, 5),
}
P = PARCALAR


def hasir_boya(img, yer, tohum, bant=None):
    """Hasır örgü: yan yüzlerde çapraz örgü (iki yönlü kayık şerit), üst yüzde merkezden halkalar, alt yüz koyu.
    bant: yan yüzlerin alt satırına şapka bağı rengi."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                i, j = x - x0, y - y0
                orgu = ((i + j) % 4 < 2) != ((i - j) % 4 < 2)
                oran = isik_ * (1.08 if orgu else 0.9) * (1 - 0.08 * j) * (1 + r.uniform(-0.05, 0.05))
                img.putpixel((x, y), golge(HASIR, oran))
            if bant and y1 - y0 >= 2:
                img.putpixel((x, y1 - 1), golge(bant, isik_ * (1.0 if (x - x0) % 3 else 1.25)))
    x0, y0, x1, y1 = yuz(u, v, w, h, d, "ust")
    cx, cy = (x0 + x1 - 1) / 2, (y0 + y1 - 1) / 2
    for x in range(x0, x1):
        for y in range(y0, y1):
            rr = math.hypot(x - cx, y - cy)
            aci = math.atan2(y - cy, x - cx)
            halka = int(rr) % 2 == 0
            dikis = int((aci + math.pi) * 6 / math.pi + rr * 0.5) % 2 == 0
            oran = (1.16 if halka else 0.96) * (1.04 if dikis else 0.97) * (1.06 - 0.02 * rr) * (1 + r.uniform(-0.04, 0.04))
            img.putpixel((x, y), golge(HASIR_A if halka and rr < 2 else HASIR, oran))
    x0, y0, x1, y1 = yuz(u, v, w, h, d, "alt")
    for x in range(x0, x1):
        for y in range(y0, y1):
            orgu = ((x + y) % 3 == 0)
            img.putpixel((x, y), golge(HASIR_K, (0.78 if orgu else 0.66) * (1 + r.uniform(-0.05, 0.05))))


def zirh():
    img = yeni(128, 64)
    # Hasır şapka: kenar geniş, koni basamakları, kenarın dış satırı koyu (örgü bitişi), alt basamakta yeşil bağ
    hasir_boya(img, P["sapka_kenar"], 1)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["sapka_kenar"], yz, lambda i, j, w, h: golge(HASIR_K, 1.0 if i % 2 else 0.85))
    yuz_boya(img, P["sapka_kenar"], "ust", lambda i, j, w, h: golge(HASIR_K, 1.05) if i in (0, w - 1) or j in (0, h - 1) else None)
    hasir_boya(img, P["sapka1"], 2, bant=YESIL_K)
    hasir_boya(img, P["sapka2"], 3)
    metal_boya(img, P["sapka_uc"], ALTIN, tohum=4, parlama=0.3)
    # Bez maske: yeşil, yatay kıvrımlar (burnun altında gerili), üst kenar açık
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        yuz_boya(img, P["maske"], yz, lambda i, j, w, h: golge(YESIL, (1.08 if j == 0 else 0.9 + 0.12 * math.sin(i * 1.3 + j * 2.4))
                                                              * (1.0 if j < h - 1 else 0.8)))
    # Atkı: yeşil yün, önde altın V yaka (sivri ucu aşağıda), üst yüzde altın kenar
    kumas_boya(img, P["atki"], YESIL, tohum=5, kivrim=2, kenar=None)

    def v_yaka(i, j, w, h):
        orta = (w - 1) / 2
        if abs(abs(i - orta) - (3.4 - j * 1.3)) < 0.8:
            return golge(ALTIN, 1.15 - 0.1 * j)
        return None
    yuz_boya(img, P["atki"], "on", v_yaka)
    yuz_boya(img, P["atki"], "ust", lambda i, j, w, h: golge(ALTIN, 1.05 if (i + j) % 2 else 0.92) if j in (0, h - 1) or i in (0, w - 1) else None)
    for yz in ("sag", "sol", "arka"):
        yuz_boya(img, P["atki"], yz, lambda i, j, w, h: golge(ALTIN_K, 1.0) if j == h - 1 and i % 2 == 0 else None)
    # Kuşak: kahverengi bez, altın toka (ortasında yeşil taş)
    kumas_boya(img, P["kemer"], KAHVE, tohum=6, kivrim=2, kenar=None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(KAHVE, 0.7) if j == h - 1 else None)
    metal_boya(img, P["toka"], ALTIN, tohum=7, parlama=0.25)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(YESIL_A, 1.2) if i == 1 and j == 1 else None)
    # Etek: koyu yeşil, altın alt kenar, ortada dikey dikiş
    kumas_boya(img, P["etek"], YESIL_K, tohum=8, kivrim=2, kenar=ALTIN)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: golge(YESIL, 0.9) if i in (2, 3) and j < h - 2 and j % 2 == 0 else None)
    # Pelerin: dış (arka) koyu yeşil, kenarlarda altın şerit, alt kenar yırtık; iç yüz daha koyu
    kumas_boya(img, P["pelerin"], YESIL, tohum=9, kivrim=3, kenar=None, ust_kenar=YESIL_K)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(YESIL_K, 0.85 + 0.1 * math.sin(i * 2.1)))
    yuz_boya(img, P["pelerin"], "arka", lambda i, j, w, h: golge(ALTIN, 0.9) if i in (0, w - 1) and 0 < j < h - 3 else None)

    def yirtik(i, j, w, h):
        if j == h - 1 and i % 3 != 1:
            return (0, 0, 0, 0)
        if j == h - 2 and i % 5 == 3:
            return (0, 0, 0, 0)
        if j == h - 3:
            return golge(ALTIN_K, 0.9)
        return None
    for yz in ("on", "arka"):
        yuz_boya(img, P["pelerin"], yz, yirtik)
    # Kın: koyu yeşil-siyah cilalı tahta, uzunlamasına parlama; ağızlık ve uç altın
    for yz, isik_ in YAN_ISIK.items():
        yuz_boya(img, P["kin"], yz, lambda i, j, w, h, isik_=isik_: golge(KIN, isik_ * ((1.6 if i == 0 else 1.0) - 0.02 * j + (0.25 if j % 5 == 2 else 0))))
    for yz in ("ust", "alt"):
        boya(img, yuz(*P["kin"], yz), golge(KIN, 0.8))
    metal_boya(img, P["kin_agiz"], ALTIN, tohum=10, parlama=0.25)
    metal_boya(img, P["kin_uc"], ALTIN, tohum=11, parlama=0.25)
    # Bileklik: altın, ortada yeşil şerit
    metal_boya(img, P["bilek"], ALTIN, tohum=12, parlama=0.22)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["bilek"], yz, lambda i, j, w, h: golge(YESIL_A, 1.0) if j == 0 and i % 2 == 0 else None)
    kaydet(img, "kilic_ustasi")


# --- Kılıç ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (kabza altta, uç +Y, eksen x = z = 8)
KILIC = [
    ("puskul", 7.5, -11.5, 7.5, 1, 5, 1, 10, 24),
    ("topuz", 6.5, -6.5, 6.5, 3, 2, 3, 40, 0),
    ("kabza", 7, -4.5, 7, 2, 6, 2, 0, 24),
    ("siper", 4, 1.5, 7, 8, 1, 2, 12, 0),
    ("siper_uc_sag", 3, 2.5, 7, 1, 1, 2, 32, 0),
    ("siper_uc_sol", 12, 2.5, 7, 1, 1, 2, 32, 0),
    ("namlu", 7, 2.5, 7.5, 2, 21, 1, 0, 0),
    ("uc", 7.5, 23.5, 7.5, 1, 2, 1, 6, 0),
]


def _kyer(ad):
    for k in KILIC:
        if k[0] == ad:
            return k[7], k[8], k[4], k[5], k[6]
    raise KeyError(ad)


def kilic():
    doku = yeni(64, 64)
    r = random.Random(43)
    PARLAK = (244, 252, 250)
    # Namlu (2x21x1): geniş yüzde sol sütun parlak ağız, sağ sütun sırt gölgesi; dipte yeşil kakma; yukarı doğru açılır
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = yuz(*_kyer("namlu"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / (y1 - y0 - 1)
                ton = 1.18 if x == x0 else 0.86
                doku.putpixel((x, y), golge(CELIK, ton * (1.08 - 0.14 * t) * (1 + r.uniform(-0.03, 0.03))))
        for y in range(y1 - 4, y1 - 1):
            doku.putpixel((x0 + (y % 2), y), golge(YESIL_A, 1.1))
        for x in range(x0, x1):
            doku.putpixel((x, y1 - 1), golge(ALTIN, 0.95))
    for yz in ("sag", "sol"):
        x0, y0, x1, y1 = yuz(*_kyer("namlu"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                doku.putpixel((x, y), golge(PARLAK, 0.96 - 0.1 * (y - y0) / (y1 - y0)))
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_kyer("namlu"), yz), CELIK)
    metal_kutu(doku, _kyer("uc"), PARLAK, r, isik=1.0)
    # Siper: altın, bulut kıvrımı (oyma), uçlar yukarı kıvrık
    for ad in ("siper", "siper_uc_sag", "topuz"):
        metal_kutu(doku, _kyer(ad), ALTIN, r, isik=1.08, parlama=0.22)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = yuz(*_kyer("siper"), yz)
        for x in range(x0 + 1, x1 - 1, 2):
            doku.putpixel((x, y0), golge(ALTIN_K, 1.0))
        x0, y0, x1, y1 = yuz(*_kyer("topuz"), yz)
        doku.putpixel((x0 + 1, y0), golge(YESIL_A, 1.2))
    # Kabza: yeşil ipek sargı (çapraz), altın kenar
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_kyer("kabza"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                sargi = (x - x0 + y - y0) % 2 == 0
                doku.putpixel((x, y), golge(YESIL_A if sargi else YESIL_K, 1.0 + (0.1 if x == x0 else 0)))
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_kyer("kabza"), yz), YESIL_K)
    # Püskül: yeşil lifler, ucu açık
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_kyer("puskul"), yz)
        for y in range(y0, y1):
            doku.putpixel((x0, y), golge(YESIL_A if y < y1 - 1 else ALTIN, 1.05 - 0.08 * (y - y0)))
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_kyer("puskul"), yz), YESIL)
    silah("kilic_ustasi", [k[1:] for k in KILIC], doku, tutus=TUTUS)


# Tutuş: TUTUS_DIK temel; kabza ortası y = −1,5 → üçüncü şahıs y = −1,5 + 5,5
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 4.0, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 4.0, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 80, -26], "translation": [1.6, 2.4, 1.13], "scale": [0.55, 0.55, 0.55]},
    "firstperson_lefthand": {"rotation": [0, 80, -26], "translation": [1.6, 2.4, 1.13], "scale": [0.55, 0.55, 0.55]},
}


def uret():
    zirh()
    kilic()

"""Ak Melek: göksel savaşçının ek parçaları (client/model/sampiyon/AkMelekModeli, 128x64) ve elde alevli ışık kılıcı
(silah("ak_melek")). Renkler skinle aynı aile (araclar/skin/ak_melek.py): kar beyazı, gümüş, gök mavisi, altın.

Tasarım (özgün): tepede ince gümüş saç kabuğu, yüzü çerçeveleyen perçemler, arkada omuza inen gümüş saç (açık lifler);
başın üstünde iki kare halkadan sekiz köşeli parlak altın hale; altın kemer ve gök mavisi taşlı toka, önde gök mavisi orta
şeritli uzun beyaz etek (altın kenar); altın kubbeli, beyaz lamlı küçük omuzluklar ve boynun yanında beyaz-altın kanatçık;
altın bileklik. Sırtta iki beyaz tüy kanat: ön kenarda pul pul örtü tüyleri, altında uca doğru uzayan sivri uçlu uçuş
tüyleri (aralarında açık gri gölge, ortalarında tüy sapı); 5 Gayret'te altlarından altın uç tüyleri görünür.
Kılıç: beyaz parlayan geniş namlu ve altın kenarlar, iki yanında turuncudan sarıya akan alev şeritleri, yukarı kalkık altın kanatlı
siper, beyaz deri kabza, gök mavisi taşlı altın topuz.
"""
import math
import random

from _doku import *

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
BEYAZ = (244, 246, 252)
GRI = (196, 204, 222)
GRI_K = (150, 160, 184)
GUMUS = (226, 230, 240)
GUMUS_K = (168, 176, 196)
ALTIN = (255, 206, 80)
ALTIN_K = (200, 142, 40)
ALTIN_A = (255, 236, 160)
GOK = (128, 200, 255)
GOK_K = (58, 122, 200)
ALEV = (255, 150, 40)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "sac_tepe": (0, 0, 9, 1, 9),
    "sac": (0, 10, 8, 9, 2),
    "percem": (36, 0, 1, 7, 3),
    "percem_sol": (44, 0, 1, 7, 3),
    "hale_on_a": (52, 0, 8, 1, 1), "hale_arka_a": (52, 2, 8, 1, 1),
    "hale_on_b": (52, 4, 8, 1, 1), "hale_arka_b": (52, 6, 8, 1, 1),
    "hale_sag_a": (70, 0, 1, 1, 6), "hale_sol_a": (84, 0, 1, 1, 6),
    "hale_sag_b": (98, 0, 1, 1, 6), "hale_sol_b": (112, 0, 1, 1, 6),
    "kemik": (0, 22, 13, 2, 2),
    "tuy": (0, 26, 12, 8, 1),
    "tuy2": (30, 22, 8, 5, 1),
    "isik": (104, 10, 5, 10, 1),
    **kemer_yerleri(52, 10),               # kemer, toka (80, 10)
    **pestamal_yerleri(88, 10, 7, 10),     # etek
    **omuzluk_yerleri(48, 30),             # omuz, lam1 (48, 41), kanat (76, 30); lam2 kullanılmıyor
    "bilek": (88, 30, 5, 2, 5),
}
P = PARCALAR


def gumus_sac(img, yer, tohum):
    """Gümüş saç: aşağı akan ince lifler (beyaz parıltı / gri gölge), aşağı doğru hafif koyulaşma."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, y1 - y0 - 1)
                lif = math.sin((x - x0) * 2.3 + (y - y0) * 0.35)
                renk = BEYAZ if lif > 0.6 else (GUMUS_K if lif < -0.7 else GUMUS)
                img.putpixel((x, y), golge(renk, isik_ * (1.04 - 0.14 * t) * (1 + r.uniform(-0.03, 0.03))))
    for yz in ("ust", "alt"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                img.putpixel((x, y), golge(GUMUS if yz == "ust" else GUMUS_K, 1.05 if (x + y) % 3 else 0.9))


def ucus_tuyleri(img, yer, renk, golge_renk, tohum, uzun_sag=True):
    """Kanat paneli: 3 piksellik tüyler (açık kenar, gövde, gölgeli kenar; ortada belli belirsiz sap), tüy boyu bir uca doğru
    uzar, her tüyün ucu tek piksele sivrilir (saydam). Ön ve arka yüz ayna; ince yan yüzler düz."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fw, fh = x1 - x0, y1 - y0
        for x in range(x0, x1):
            i = x - x0
            sira = i if uzun_sag else fw - 1 - i
            if yz == "arka":
                sira = fw - 1 - sira
            tuy = sira // 3
            tuy_i = sira % 3
            boy = int(round(fh * (0.5 + 0.5 * min(1, (tuy * 3 + 1) / max(1, fw - 1)))))
            for y in range(y0, y1):
                j = y - y0
                if j >= boy or (j == boy - 1 and tuy_i != 1):
                    img.putpixel((x, y), (0, 0, 0, 0))
                    continue
                oran = {0: 1.06, 1: 1.0, 2: 0.9}[tuy_i] * (1.03 - 0.08 * j / fh) * (1 + r.uniform(-0.015, 0.015))
                c = golge(golge_renk, 1.05) if tuy_i == 2 and j > boy * 0.35 else golge(renk, oran)
                img.putpixel((x, y), c)
    for yz in ("sag", "sol", "ust"):
        boya(img, yuz(u, v, w, h, d, yz), golge(renk, 0.85))
    # alt kenar yüzü: tüy uçları saydam olduğu için boyalı kalırsa uçların altında çizgi gibi görünür; yalnız kök ucunda
    # (kısa tüyler, her zaman dolu) bir piksel bırak
    x0, y0, x1, y1 = yuz(u, v, w, h, d, "alt")
    for x in range(x0, x1):
        for y in range(y0, y1):
            img.putpixel((x, y), (0, 0, 0, 0))
    img.putpixel((x1 - 1 if uzun_sag else x0, y0), golge(renk, 0.85))


def ortu_tuyleri(img, yer, tohum):
    """Örtü tüyleri (kanadın ön kenarı ve ikinci kat): kayık sıralı pul pul yarım daireler, üst satır parlak."""
    u, v, w, h, d = yer
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                i, j = x - x0, y - y0
                kay = 1 if (j // 2) % 2 else 0
                pul = (i + kay) % 3
                c = golge(GRI, isik_ * 0.95) if pul == 2 or j % 2 == 1 and pul == 1 else golge(BEYAZ, isik_ * (1.04 if j == 0 else 0.98))
                img.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(img, yuz(u, v, w, h, d, yz), golge(BEYAZ if yz == "ust" else GRI, 1.0))


def zirh():
    img = yeni(128, 64)
    # Saç
    for ad, t in (("sac_tepe", 1), ("sac", 2), ("percem", 3), ("percem_sol", 4)):
        gumus_sac(img, P[ad], t)
    # Hale: parlak altın, üst yüz en açık, kenarlar ışıklı
    for ad in ("hale_on_a", "hale_arka_a", "hale_on_b", "hale_arka_b", "hale_sag_a", "hale_sol_a", "hale_sag_b", "hale_sol_b"):
        u, v, w, h, d = P[ad]
        for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
            yuz_boya(img, P[ad], yz, lambda i, j, fw, fh, yz=yz: golge(ALTIN_A if yz == "ust" or (i + j) % 3 == 0 else ALTIN,
                                                                     0.8 if yz == "alt" else 1.0))
    # Kanatlar: ön kenar örtü tüyleri, ikinci kat örtü, uçuş tüyleri; altın uç tüyleri
    ortu_tuyleri(img, P["kemik"], 5)
    ortu_tuyleri(img, P["tuy2"], 6)
    ucus_tuyleri(img, P["tuy"], BEYAZ, GRI_K, 7)
    ucus_tuyleri(img, P["isik"], ALTIN, ALTIN_K, 8)
    # Kemer: altın, gök mavisi taşlı toka
    metal_boya(img, P["kemer"], ALTIN, tohum=9, parlama=0.22)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(GOK_K, 1.0) if j == 0 and i % 3 == 1 else None)
    metal_boya(img, P["toka"], ALTIN, tohum=10, parlama=0.3)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(GOK, 1.2 if j == 1 else 0.9) if i == 1 and j in (1, 2) else None)
    # Etek: beyaz kumaş, ortada gök mavisi şerit, altın alt kenar
    kumas_boya(img, P["etek"], BEYAZ, tohum=11, kivrim=3, kenar=ALTIN)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: golge(GOK, 1.0 - 0.02 * j) if i == w // 2 and j < h - 2 else
             (golge(GOK_K, 1.0) if abs(i - w // 2) == 1 and j < h - 2 and j % 2 == 0 else None))
    # Omuzluklar: altın kubbe (mavi perçin), beyaz lam, beyaz-altın kanatçık
    metal_boya(img, P["omuz"], ALTIN, tohum=12, parlama=0.3, trim=ALTIN_K, percin=GOK)
    metal_boya(img, P["lam1"], BEYAZ, tohum=13, parlama=0.12, alt_kenar=0.6)
    metal_boya(img, P["kanat"], BEYAZ, tohum=14, parlama=0.15, trim=ALTIN)
    metal_boya(img, P["bilek"], ALTIN, tohum=15, parlama=0.25)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["bilek"], yz, lambda i, j, w, h: golge(GOK, 1.0) if j == 0 and i == w // 2 else None)
    kaydet(img, "ak_melek")


# --- Kılıç ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (kabza altta, uç +Y, eksen x = z = 8)
KILIC = [
    ("topuz", 6.5, -6, 6.5, 3, 2, 3, 10, 30),
    ("kabza", 7, -4, 7, 2, 7, 2, 0, 30),
    ("siper", 3, 3, 7, 10, 1, 2, 0, 24),
    ("kanat_sag", 2, 4, 7, 2, 2, 2, 26, 24),
    ("kanat_sol", 12, 4, 7, 2, 2, 2, 26, 24),
    ("namlu", 6, 4, 7.5, 4, 18, 1, 0, 0),
    ("alev_sag", 5, 5, 7.5, 1, 15, 1, 10, 0),
    ("alev_sol", 10, 5, 7.5, 1, 15, 1, 10, 0),
    ("uc1", 6.5, 22, 7.5, 3, 2, 1, 14, 0),
    ("uc2", 7.5, 24, 7.5, 1, 2, 1, 22, 0),
]


def _kyer(ad):
    for k in KILIC:
        if k[0] == ad:
            return k[7], k[8], k[4], k[5], k[6]
    raise KeyError(ad)


def kilic():
    doku = yeni(64, 64)
    r = random.Random(59)
    # Namlu: ortası beyaz-mavi ışık, kenara doğru açık altın, dipte altın kakma
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = yuz(*_kyer("namlu"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                orta = x in (x0 + 1, x0 + 2)
                renk = (255, 255, 255) if orta else (255, 222, 120)
                if orta and (y - y0) % 6 == 2:
                    renk = (226, 244, 255)
                doku.putpixel((x, y), golge(renk, (1.0 if orta else 1.02) * (1 + r.uniform(-0.015, 0.015))))
        for x in range(x0, x1):
            doku.putpixel((x, y1 - 1), golge(ALTIN, 0.95))
    for yz in ("sag", "sol", "ust", "alt"):
        boya(doku, yuz(*_kyer("namlu"), yz), (255, 240, 190))
    # Alev dilleri: dipten uca turuncudan sarıya akan kesintisiz şerit, arada açık yalaz benekleri (boşluk testere gibi okunuyordu)
    BOSLUK = set()
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_kyer("alev_sag"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                j = y1 - 1 - y
                if (y - y0) in BOSLUK:
                    doku.putpixel((x, y), (0, 0, 0, 0))
                else:
                    t = j / max(1, y1 - y0 - 1)
                    c = karistir(ALEV, (255, 230, 120), t)
                    if (y - y0) % 4 == 1:
                        c = karistir(c, (255, 250, 220), 0.6)
                    doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_kyer("alev_sag"), yz), ALEV)
    for ad in ("uc1", "uc2"):
        metal_kutu(doku, _kyer(ad), (255, 248, 220), r, isik=1.0)
    for ad in ("siper", "kanat_sag", "topuz"):
        metal_kutu(doku, _kyer(ad), ALTIN, r, isik=1.08, parlama=0.25)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = yuz(*_kyer("topuz"), yz)
        doku.putpixel((x0 + 1, y0), golge(GOK, 1.2))
        doku.putpixel((x0 + 1, y0 + 1), golge(GOK_K, 1.0))
        x0, y0, x1, y1 = yuz(*_kyer("siper"), yz)
        doku.putpixel(((x0 + x1) // 2, y0), golge(GOK, 1.2))
    # Kabza: beyaz deri sargı, altın tel
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_kyer("kabza"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                tel = (x - x0 + y - y0) % 3 == 0
                doku.putpixel((x, y), golge(ALTIN, 1.0) if tel else golge(BEYAZ, 0.92 + 0.06 * ((x - x0) % 2)))
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_kyer("kabza"), yz), GRI)
    silah("ak_melek", [k[1:] for k in KILIC], doku, tutus=TUTUS)


# Tutuş: kabza ortası y = −0,5 → üçüncü şahıs y = −0,5 + 5,5; birinci şahıs Kral Muhafızı'nınki gibi (büyük kılıç)
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.0, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 5.0, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.4, 2.6, 1.13], "scale": [0.45, 0.45, 0.45]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.4, 2.6, 1.13], "scale": [0.45, 0.45, 0.45]},
}


def uret():
    zirh()
    kilic()

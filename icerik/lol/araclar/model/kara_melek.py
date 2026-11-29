"""Kara Melek: ek parçalar (client/model/sampiyon/KaraMelekModeli, 128x64). Silah yok. Renkler skinle aynı aile
(araclar/skin/kara_melek.py): mor parıltılı siyah saç, gece moru, ruh yeşili, gümüş.

Tasarım (özgün): dizlere inen siyah saç (mor parlayan dalgalı lifler), çene altına inen perçemler; alında mor taç bandı ve
üç sivri (ortası uzun, yanlar dışa yatık; parlak mor uçlar); koyu mor korse (ön bağcık, gümüş kenar) ortasında parlayan
yeşil taş; gümüş tokalı koyu kuşak; yere değen, alt kenarı yırtık koyu mor etek (ön, arka, iki yan; aşağı koyulaşan,
dikey kıvrımlı, gümüş-mor ince kenar); yırtık uçlu çan yenler. Kanatlar: koyu mor-kara kemik (eklem düğümleri), aralarında
damarlı, delikli, alt kenarı yırtık dişli zar; uçta gümüş pençe; R'de zarların arkasında yeşil ruh tüyleri.
"""
import math
import random

from _doku import *

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
SAC = (40, 28, 52)
SAC_A = (104, 72, 140)
SAC_K = (18, 12, 26)
MOR = (150, 70, 220)
MOR_A = (206, 150, 255)
MOR_K = (82, 34, 132)
KOYU = (62, 28, 92)          # etek / korse
KOYU_K = (34, 14, 52)
GECE = (24, 14, 34)          # kuşak
GUMUS = (196, 196, 214)
YESIL = (64, 232, 128)
YESIL_A = (196, 255, 214)
YESIL_K = (20, 140, 70)
KEMIK = (70, 52, 84)
ZAR = (74, 36, 104)
ZAR_K = (40, 18, 60)
SAYDAM = (0, 0, 0, 0)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "sac_tepe": (0, 0, 9, 1, 9),
    "percem": (36, 0, 1, 9, 3),
    "percem_sol": (44, 0, 1, 9, 3),
    "bant_on": (52, 0, 10, 1, 1),
    "bant_yan": (74, 0, 1, 1, 8),
    "sivri": (52, 3, 2, 3, 1),
    "sivri_uc": (58, 3, 1, 2, 1),
    "sivri_yan": (62, 3, 2, 2, 1),
    "sac": (0, 10, 9, 11, 2),
    "sac_uc": (24, 12, 8, 10, 1),
    "korse": (44, 12, 9, 7, 1),
    "tas": (64, 12, 2, 2, 1),
    **kemer_yerleri(92, 0),                # kemer, toka (120, 0)
    **pestamal_yerleri(0, 24, 8, 12),      # etek (önde)
    "etek_arka": (18, 24, 8, 13, 1),
    "etek_yan": (36, 24, 1, 12, 4),
    "yen": (46, 24, 5, 3, 5),
    "kemik": (66, 24, 9, 2, 2),
    "kemik2": (66, 28, 8, 2, 2),
    "zar": (88, 24, 9, 10, 1),
    "zar2": (108, 24, 7, 8, 1),
    "pence": (108, 34, 2, 1, 1),
    "ruh": (66, 34, 7, 9, 1),
}
P = PARCALAR


def sac_lifli(img, yer, renk, acik, koyu, tohum, uc_koyu=0.16, dalga=0.35):
    """Uzun saç: aşağı akan dalgalı lifler (açık parıltı / koyu aralık), aşağı doğru hafif koyulaşma; üst yüz açık, alt koyu."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, y1 - y0 - 1)
                lif = math.sin((x - x0) * 2.1 + (y - y0) * dalga + tohum)
                c = acik if lif > 0.62 else (koyu if lif < -0.7 else renk)
                img.putpixel((x, y), golge(c, isik_ * (1.08 - uc_koyu * t) * (1 + r.uniform(-0.04, 0.04))))
    for yz in ("ust", "alt"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                img.putpixel((x, y), golge(acik if yz == "ust" and (x + 2 * y) % 4 == 0 else renk if yz == "ust" else koyu, 1.0))


def yirtik_alt(img, yer, yuzler, derin=2, tohum=0):
    """Yüzlerin alt kenarını yırtık diş diş kes (saydam), dişlerin ucunu koyulaştır."""
    u, v, w, h, d = yer
    for yz in yuzler:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            kes = int(gur(x, y0, tohum) * (derin + 1))
            for k in range(kes):
                img.putpixel((x, y1 - 1 - k), SAYDAM)
            yy = y1 - 1 - kes
            if yy > y0:
                c = img.getpixel((x, yy))
                img.putpixel((x, yy), golge(c, 0.7))


def zar_boya(img, yer, tohum, uzun_uc=True):
    """Kanat zarı: koyu mor, kemikten aşağı yayılan açık damarlar, iki üç yırtık delik, alt kenar uca doğru uzayan dişler.
    Ön yüzde u başı +x (kök), arka yüzde −x (uç): delik ve dişler iki yüzde aynı yere düşsün diye uca göre sayılır."""
    u, v, w, h, d = yer
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fw, fh = x1 - x0, y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                i, j = x - x0, y - y0
                if yz in ("on", "arka"):
                    uc = (fw - 1 - i) if yz == "on" else i       # 0 = uç
                    boy = fh - (uc * (fh // 3)) // max(1, fw - 1) - int(gur(uc, 7, tohum) * 2)
                    if j >= boy:
                        img.putpixel((x, y), SAYDAM)
                        continue
                    delik = gur(uc // 2, j // 2, tohum + 5) > 0.86 and 1 < j < boy - 1
                    if delik:
                        img.putpixel((x, y), SAYDAM)
                        continue
                    damar = (uc + j // 3) % 3 == 0
                    t = j / max(1, fh - 1)
                    c = karistir(ZAR, MOR, 0.45) if damar else golge(ZAR, 1.05 - 0.35 * t)
                    if j == boy - 1:
                        c = golge(ZAR_K, 1.0)
                    img.putpixel((x, y), c if len(c) == 4 else c + (255,))
                else:
                    img.putpixel((x, y), golge(ZAR_K, 1.1))


def kemik_boya(img, yer, tohum):
    """Kanat kemiği: koyu mor-kara, üstü açık, alt koyu; iki ucunda eklem düğümü (açık)."""
    metal_boya(img, yer, KEMIK, tohum=tohum, parlama=0.12, alt_kenar=0.6)
    u, v, w, h, d = yer
    for yz in ("on", "arka", "ust"):
        yuz_boya(img, yer, yz, lambda i, j, w_, h_: golge(MOR_K, 1.25) if i in (0, w_ - 1) else None)


def ek_parcalar():
    img = yeni(128, 64)
    # Saç
    sac_lifli(img, P["sac_tepe"], SAC, SAC_A, SAC_K, 1)
    sac_lifli(img, P["percem"], SAC, SAC_A, SAC_K, 2, uc_koyu=0.25)
    sac_lifli(img, P["percem_sol"], SAC, SAC_A, SAC_K, 3, uc_koyu=0.25)
    sac_lifli(img, P["sac"], SAC, SAC_A, SAC_K, 4, uc_koyu=0.1)
    sac_lifli(img, P["sac_uc"], SAC, SAC_A, SAC_K, 5, uc_koyu=0.3)
    yirtik_alt(img, P["sac_uc"], ("on", "arka"), derin=2, tohum=6)
    # Taç: mor bant (gümüş alt çizgi), sivriler mordan parlak uca
    metal_boya(img, P["bant_on"], MOR_K, tohum=7, parlama=0.3)
    metal_boya(img, P["bant_yan"], MOR_K, tohum=8, parlama=0.3)
    yuz_boya(img, P["bant_on"], "on", lambda i, j, w, h: golge(YESIL, 1.1) if i in (2, w - 3) else None)
    metal_boya(img, P["sivri"], MOR, tohum=9, parlama=0.35)
    metal_boya(img, P["sivri_yan"], MOR, tohum=10, parlama=0.35)
    metal_boya(img, P["sivri_uc"], MOR_A, tohum=11, parlama=0.3)
    for ad in ("sivri", "sivri_yan"):
        for yz in ("on", "arka"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge(MOR_A, 1.05) if i == 0 else golge(MOR_K, 1.2) if i == w - 1 else None)
    # Korse: koyu mor, ön bağcık (çapraz gümüş-mor), gümüş üst / alt kenar
    metal_boya(img, P["korse"], KOYU, tohum=12, parlama=0.12, trim=GUMUS)

    def bagcik(i, j, w, h):
        orta = (w - 1) / 2
        if j == 0:
            return golge(GUMUS, 1.0)
        if 1 <= j <= h - 3 and abs(abs(i - orta) - (1 + (j % 2))) < 0.6:
            return golge(MOR_A, 0.85)
        if abs(i - orta) > 3.2 and j < h - 2:
            return golge(KOYU_K, 1.1)
        return None
    yuz_boya(img, P["korse"], "on", bagcik)
    # Yeşil taş: parlak çekirdek, koyu kenar
    metal_boya(img, P["tas"], YESIL, tohum=13, parlama=0.4)
    yuz_boya(img, P["tas"], "on", lambda i, j, w, h: YESIL_A + (255,) if (i, j) == (0, 0) else golge(YESIL, 1.15) if (i, j) == (1, 0) or (i, j) == (0, 1) else golge(YESIL_K, 1.1))
    # Kuşak + toka
    metal_boya(img, P["kemer"], GECE, tohum=14, parlama=0.1, alt_kenar=0.6, trim=MOR_K)
    metal_boya(img, P["toka"], GUMUS, tohum=15, parlama=0.3)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(YESIL, 1.1) if (i, j) == (1, 1) else None)
    # Etekler: koyu mor, dikey kıvrım, aşağı koyulaşan, ince mor kenar, yırtık alt
    for ad, tohum in (("etek", 16), ("etek_arka", 17), ("etek_yan", 18)):
        kumas_boya(img, P[ad], KOYU, tohum=tohum, kivrim=3, kenar=MOR_K, ust_kenar=GUMUS)
        yirtik_alt(img, P[ad], ("on", "arka", "sag", "sol"), derin=2, tohum=tohum)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: golge(MOR, 0.9) if i in (0, w - 1) and 0 < j < h - 3 else None)
    # Yenler: koyu mor, mor ağız, yırtık alt
    kumas_boya(img, P["yen"], KOYU, tohum=19, kivrim=2, kenar=MOR_K, ust_kenar=MOR)
    yirtik_alt(img, P["yen"], ("on", "arka", "sag", "sol"), derin=1, tohum=20)
    # Kanat: kemikler, zarlar, pençe, ruh tüyleri
    kemik_boya(img, P["kemik"], 21)
    kemik_boya(img, P["kemik2"], 22)
    zar_boya(img, P["zar"], 23)
    zar_boya(img, P["zar2"], 24)
    metal_boya(img, P["pence"], GUMUS, tohum=25, parlama=0.3)

    def ruh(i, j, w, h):
        # sönük yeşil ruh tüyleri: aralarında boşluk olan sivri uçlu dikey tüyler (her tüy 2 sütun: açık kenar + gövde),
        # kökü koyu yeşil, uca doğru açılan
        if i % 3 == 2:
            return SAYDAM
        tuy = i // 3
        boy = h - (tuy % 2) * 2 - int(gur(tuy, 3, 31) * 2)
        if j >= boy or (j == boy - 1 and i % 3 == 1):
            return SAYDAM
        t = j / max(1, boy - 1)
        c = karistir(YESIL_K, YESIL, 0.25 + 0.6 * t) if i % 3 == 1 else karistir(YESIL_K, YESIL_A, 0.2 + 0.55 * t)
        return c
    for yz in ("on", "arka"):
        yuz_boya(img, P["ruh"], yz, ruh)
    for yz in ("sag", "sol", "ust", "alt"):
        yuz_boya(img, P["ruh"], yz, lambda i, j, w, h: golge(YESIL_K, 1.0))
    kaydet(img, "kara_melek")


def uret():
    ek_parcalar()

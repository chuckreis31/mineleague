"""Diken Bahçıvan: ek parçalar (client/model/sampiyon/DikenBahcivanModeli, 128x64), elde dikenli sarmaşık asa
(silah("diken_bahcivan")) ve iki bitki biriminin dokusu (client/model/birim/DikenTukurucu, KirbacSarmasigi →
textures/model/birim/<tur>.png, 64x32). Renkler skinle aynı aile (araclar/skin/diken_bahcivan.py): bordo saç, yaprak yeşili,
zeytin yeşili diken, pembe çiçek.

Tasarım (özgün): bordo uzun saç (koyu bordo lifler, uçlara doğru koyulaşan), yüzü çerçeveleyen perçemler ve yana taranmış
kâkül; saçın içinden çıkan dört zeytin yeşili diken (kökü koyu, ucu açık), sol şakakta beş yapraklı pembe çiçek; omuzlara
yayılan yaprak yaka (damarlı yapraklar), sarmaşık örgü kemer ve pembe tomurcuk toka; önde ve arkada sivri uçlu yaprak etek;
omuzlarda yatık ve sarkan yapraklar. Asa: kıvrılan zeytin yeşili sarmaşık sap, boğumlar, yer yer diken ve yaprak, tepede yeşil
çanak üstünde açmış pembe çiçek ve sarı göbek. Bitkiler: yaprak tabanlı etli sap üstünde ağızlı tohum tükürücü kafa; dikenli
uçlu boğumlu kırbaç sarmaşığı.
"""
import math
import os
import random

from _doku import *

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
SAC = (138, 30, 46)
SAC_A = (178, 56, 72)
SAC_K = (90, 16, 32)
YESIL = (62, 154, 58)
YESIL_A = (108, 200, 88)
YESIL_K = (30, 90, 28)
ZEYTIN = (91, 110, 34)
ZEYTIN_A = (150, 168, 70)
ZEYTIN_K = (52, 62, 18)
DIKEN_UC = (214, 220, 150)
PEMBE = (236, 106, 168)
PEMBE_A = (255, 178, 214)
PEMBE_K = (176, 52, 110)
SARI = (250, 214, 74)
KAHVE = (74, 46, 24)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "sac_tepe": (0, 0, 9, 1, 9),
    "percem": (36, 0, 1, 8, 3),
    "percem_sol": (44, 0, 1, 8, 3),
    "kakul": (52, 0, 9, 2, 1),
    "cicek_x": (52, 4, 3, 1, 1),
    "cicek_y": (60, 4, 1, 3, 1),
    "cicek_orta": (64, 4, 1, 1, 1),
    "diken": (68, 4, 1, 2, 1),
    "diken_uc": (72, 4, 1, 2, 1),
    "sac": (0, 10, 9, 10, 2),
    "sac_uc": (24, 12, 8, 8, 1),
    "yaka": (0, 24, 10, 2, 5),
    **kemer_yerleri(32, 24),               # kemer, toka (60, 24)
    **pestamal_yerleri(0, 32, 8, 9),       # etek (önde)
    "etek_arka": (20, 32, 8, 9, 1),
    "omuz": (40, 32, 5, 1, 5),
    "omuz_yaprak": (60, 32, 1, 4, 4),
}
P = PARCALAR


def sac_lifli(img, yer, renk, acik, koyu, tohum, uc_koyu=0.16, dalga=0.35):
    """Uzun saç: aşağı akan dalgalı lifler (açık parıltı / koyu aralık), aşağı doğru hafif koyulaşma; üst yüz açık, alt koyu.
    (Işık Büyücüsü'nün aynı adlı boyayıcısının eşi; ortaklaşmaya aday.)"""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, y1 - y0 - 1)
                lif = math.sin((x - x0) * 2.1 + (y - y0) * dalga + tohum)
                c = acik if lif > 0.55 else (koyu if lif < -0.75 else renk)
                img.putpixel((x, y), golge(c, isik_ * (1.06 - uc_koyu * t) * (1 + r.uniform(-0.03, 0.03))))
    for yz in ("ust", "alt"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                img.putpixel((x, y), golge(acik if yz == "ust" and (x + y) % 3 == 0 else renk if yz == "ust" else koyu, 1.0 if yz == "ust" else 0.85))


def yaprak_deseni(i, j, w, h, renk=YESIL, en=4, boy=3, faz=0):
    """Üst üste binen yaprak pulu (kayık sıralı en×boy hücre): ortada açık damar, kenarlar koyu, alt uç gölgeli."""
    satir = j // boy
    kay = (satir % 2) * (en // 2) + faz
    ic_x, ic_y = (i + kay) % en, j % boy
    k = 0.15 - 0.35 * ic_y / max(1, boy - 1)
    if ic_x == en // 2:
        k += 0.55                                    # damar
    elif ic_x in (0, en - 1):
        k -= 0.55                                    # kenar
    if ic_y == boy - 1 and ic_x != en // 2:
        k -= 0.4
    return ton(renk, k + (gur(i, j, 7 + faz) - 0.5) * 0.25)


def yaprak_parca(img, yer, renk, tohum, sivri=True, dis=("on", "arka", "sag", "sol"), faz=0):
    """Yaprak kaplı kutu: yan yüzlerde yaprak pulu, alt kenarda sivri yaprak uçları (aradaki pikseller saydam), üst yüz
    açık damarlı, alt yüz koyu."""
    u, v, w, h, d = yer
    for yz in dis:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fw, fh = x1 - x0, y1 - y0
        for i in range(fw):
            for j in range(fh):
                c = yaprak_deseni(i, j, fw, fh, renk, faz=faz + tohum)
                c = golge(c, YAN_ISIK.get(yz, 1.0) * (1.04 - 0.12 * j / max(1, fh - 1)))
                if sivri and j == fh - 1 and fh > 2 and (i + faz) % 4 in (0, 3):
                    c = (0, 0, 0, 0)
                img.putpixel((x0 + i, y0 + j), c)
    for yz, k in (("ust", 0.35), ("alt", -1.2)):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                ic = (x - x0 + y - y0) % 3 == 0
                img.putpixel((x, y), ton(renk, k + (0.4 if ic and yz == "ust" else 0) + (gur(x, y, tohum) - 0.5) * 0.2))


def diken_parca(img, yer, kok, uc, tohum):
    """Diken: kökü koyu zeytin, uca doğru açılan, ışık tarafında parlak çizgi."""
    u, v, w, h, d = yer
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fh = y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = 1 - (y - y0) / max(1, fh - 1)          # 1 uç (üst), 0 kök
                c = karistir(kok, uc, t)
                img.putpixel((x, y), golge(c, YAN_ISIK[yz] * (1.1 if (x - x0) == 0 else 0.92)))
    boya(img, yuz(u, v, w, h, d, "ust"), golge(uc, 1.1))
    boya(img, yuz(u, v, w, h, d, "alt"), golge(kok, 0.7))


def ek_parcalar():
    img = yeni(128, 64)
    # Saç: kabuk, perçemler, arkada iki boğum (uç biraz koyu)
    sac_lifli(img, P["sac_tepe"], SAC, SAC_A, SAC_K, 1)
    sac_lifli(img, P["percem"], SAC, SAC_A, SAC_K, 2, uc_koyu=0.22)
    sac_lifli(img, P["percem_sol"], SAC, SAC_A, SAC_K, 3, uc_koyu=0.22)
    sac_lifli(img, P["sac"], SAC, SAC_A, SAC_K, 4, uc_koyu=0.12)
    sac_lifli(img, P["sac_uc"], golge(SAC, 0.96), SAC_A, SAC_K, 5, uc_koyu=0.28)
    for yz in ("on", "arka"):                          # uç boğumu sivri tutamlarla biter
        x0, y0, x1, y1 = yuz(*P["sac_uc"], yz)
        for x in range(x0, x1):
            i = x - x0
            if i % 3 == 1:
                img.putpixel((x, y1 - 1), (0, 0, 0, 0))
            if i % 3 == 0 and i not in (0, 7):
                img.putpixel((x, y1 - 1), golge(SAC_K, 0.9))
    # Kâkül: yana taranmış (sağdan sola uzayan), alt kenarı kırık tutamlı
    sac_lifli(img, P["kakul"], SAC, SAC_A, SAC_K, 6, dalga=0.9)

    def kakul_on(i, j, w, h):
        uzun = 1 if i < 3 else 2 if i < 7 else 1
        if j >= uzun or (j == 1 and i % 3 == 2):
            return (0, 0, 0, 0)
        return None
    yuz_boya(img, P["kakul"], "on", kakul_on)
    yuz_boya(img, P["kakul"], "arka", lambda i, j, w, h: golge(SAC_K, 0.8))
    # Dikenler: kök koyu zeytin, uç açık
    diken_parca(img, P["diken"], ZEYTIN_K, ZEYTIN, 7)
    diken_parca(img, P["diken_uc"], ZEYTIN, DIKEN_UC, 8)
    # Çiçek: pembe taç yaprakları (uçlar açık, köke doğru koyu), sarı göbek
    for ad in ("cicek_x", "cicek_y"):
        u, v, w, h, d = P[ad]
        for yz in YUZLER:
            x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
            fw, fh = x1 - x0, y1 - y0
            for x in range(x0, x1):
                for y in range(y0, y1):
                    uc = (x - x0) in (0, fw - 1) if fw > 1 else (y - y0) in (0, fh - 1)
                    c = PEMBE_A if uc else (PEMBE_K if (fw > 1 and x - x0 == fw // 2) or (fh > 1 and y - y0 == fh // 2) else PEMBE)
                    img.putpixel((x, y), golge(c, YAN_ISIK.get(yz, 1.05 if yz == "ust" else 0.8)))
    metal_boya(img, P["cicek_orta"], SARI, tohum=9, parlama=0.2)
    # Yaprak yaka: omuzlara yayılan yapraklar; üstte boyun çevresi koyu
    yaprak_parca(img, P["yaka"], YESIL, 10)

    def yaka_ust(i, j, w, h):
        dx, dy = i - (w - 1) / 2, j - (h - 1) / 2
        if abs(dx) < 2.6 and abs(dy) < 1.6:
            return ton(YESIL_K, -0.6)
        if (i * 2 + j) % 4 == 0:
            return ton(YESIL_A, 0.2)
        return None
    yuz_boya(img, P["yaka"], "ust", yaka_ust)
    # Kemer: sarmaşık örgü (çapraz zeytin / yeşil şeritler), toka pembe tomurcuk
    for yz in YUZLER:
        u, v, w, h, d = P["kemer"]
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                serit = (x + y) % 4
                c = ton(ZEYTIN, 0.5 if serit == 0 else (-0.8 if serit == 2 else 0)) if yz not in ("alt",) else ton(ZEYTIN_K, -0.4)
                img.putpixel((x, y), golge(c, YAN_ISIK.get(yz, 1.0)))
    u, v, w, h, d = P["toka"]
    for yz in YUZLER:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                j = y - y0
                c = YESIL_K if j == y1 - y0 - 1 and yz not in ("ust", "alt") else (PEMBE_A if (x - x0 + j) % 3 == 0 else PEMBE)
                img.putpixel((x, y), golge(c, YAN_ISIK.get(yz, 0.9)))
    # Etekler: sivri uçlu yaprak pulu; iç yüz (gövdeye bakan) koyu
    yaprak_parca(img, P["etek"], YESIL, 11, faz=0)
    yaprak_parca(img, P["etek_arka"], golge(YESIL, 0.95), 12, faz=1)
    for ad, ic in (("etek", "arka"), ("etek_arka", "on")):
        yuz_boya(img, P[ad], ic, lambda i, j, w, h: ton(YESIL_K, -0.3 + 0.3 * math.sin(i * 1.7)) if not (j == h - 1 and i % 4 in (0, 3)) else (0, 0, 0, 0))
    # Omuz yaprakları: üstte yatık geniş yaprak (ortadan damar), dışta sarkan yaprak
    yaprak_parca(img, P["omuz"], YESIL, 13, sivri=False)

    def omuz_ust(i, j, w, h):
        if i == w // 2 or abs(i - w // 2) == abs(j - h // 2) and j < h // 2:
            return ton(YESIL_A, 0.5)
        return ton(YESIL, 0.3 - 0.4 * abs(i - w // 2) / (w / 2) + (gur(i, j, 13) - 0.5) * 0.2)
    yuz_boya(img, P["omuz"], "ust", omuz_ust)
    yaprak_parca(img, P["omuz_yaprak"], YESIL_A, 14)
    for yz in ("sag", "sol"):                                    # sarkan yaprağın geniş yüzleri: damar + sivri uç
        def f(i, j, w, h):
            if j == h - 1 and i not in (w // 2 - 1, w // 2):
                return (0, 0, 0, 0)
            if j == h - 2 and i in (0, w - 1):
                return (0, 0, 0, 0)
            if i in (w // 2 - 1, w // 2) and j < h - 1:
                return ton(YESIL_A, 0.6)
            return ton(YESIL, 0.2 - 0.3 * j / h)
        yuz_boya(img, P["omuz_yaprak"], yz, f)
    kaydet(img, "diken_bahcivan")


# --- Asa ---------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dip altta, çiçek +Y, sap ekseni x = z = 8)
ASA = [
    ("sap", 7, -13, 7, 2, 30, 2, 0, 0),
    ("dip", 6.5, -15, 6.5, 3, 2, 3, 8, 6),
    ("dugum1", 6.5, -3, 6.5, 3, 2, 3, 8, 0),
    ("dugum2", 6.5, 9, 6.5, 3, 2, 3, 8, 0),
    ("diken1", 9, 3, 7.5, 1, 1, 1, 20, 0),
    ("diken2", 6, 6, 7.5, 1, 1, 1, 20, 0),
    ("diken3", 7.5, 13, 9, 1, 1, 1, 20, 0),
    ("diken4", 7.5, 0, 6, 1, 1, 1, 20, 0),
    ("yaprak1", 9, 10.5, 7.5, 3, 1, 1, 20, 3),
    ("yaprak2", 4, 1.5, 7.5, 3, 1, 1, 20, 3),
    ("filiz", 9.5, 14, 7.5, 1, 3, 1, 48, 0),
    ("canak", 6, 17, 6, 4, 1, 4, 24, 6),
    ("tac_x", 5, 18, 6.5, 6, 2, 3, 24, 11),
    ("tac_z", 6.5, 18, 5, 3, 1.95, 6, 24, 16),
    ("tac_ic", 6, 20, 6, 4, 1, 4, 24, 24),
    ("gobek", 7, 20.5, 7, 2, 1, 2, 40, 0),
]


def _a(ad):
    for k in ASA:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _ayer(ad):
    _, x, y, z, w, h, d, u, v = _a(ad)
    return (u, v, round(w), round(h), round(d))


def asa():
    doku = yeni(64, 64)
    r = random.Random(29)
    # Sap: kıvrılan sarmaşık (çapraz açık şerit), aşağıda koyulaşır; tutuşta (y ≈ −3..3) sıkı sarılmış ince filizler
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_ayer("sap"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                alt = y1 - 1 - y                         # 0 = dip
                t = alt / max(1, y1 - y0 - 1)
                spiral = (y + (x - x0) * 3 + {"on": 0, "sag": 1, "arka": 2, "sol": 3}[yz]) % 6
                c = ton(ZEYTIN, (0.6 if spiral == 0 else (-0.7 if spiral == 3 else 0)) - 0.6 * (1 - t) + r.uniform(-0.1, 0.1))
                if 8 <= alt <= 14:                       # tutuş: koyu yeşil filiz sargısı
                    c = ton(YESIL_K, 0.3 if (alt + x - x0) % 2 else -0.3)
                doku.putpixel((x, y), golge(c, YAN_ISIK[yz]))
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_ayer("sap"), yz), ton(ZEYTIN_K, 0))
    # Boğumlar ve dip kökü: koyu zeytin, halka gibi
    for ad, renk in (("dugum1", ZEYTIN_K), ("dip", KAHVE)):
        u, v, w, h, d = _ayer(ad)
        for yz in YUZLER:
            x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
            for x in range(x0, x1):
                for y in range(y0, y1):
                    k = (0.4 if y == y0 else -0.4) if yz not in ("ust", "alt") else (0.2 if yz == "ust" else -0.8)
                    doku.putpixel((x, y), golge(ton(renk, k + (gur(x, y, 3) - 0.5) * 0.4), YAN_ISIK.get(yz, 1.0)))
    # Dikenler, yapraklar, filiz
    for yz in YUZLER:
        boya(doku, yuz(*_ayer("diken1"), yz), golge(DIKEN_UC if yz == "ust" else ZEYTIN_A, YAN_ISIK.get(yz, 1.0)))
    u, v, w, h, d = _ayer("yaprak1")
    for yz in YUZLER:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                c = YESIL_A if (x - x0) == (x1 - x0) // 2 else YESIL
                doku.putpixel((x, y), golge(c, YAN_ISIK.get(yz, 1.1 if yz == "ust" else 0.7)))
    u, v, w, h, d = _ayer("filiz")
    for yz in YUZLER:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                doku.putpixel((x, y), golge(karistir(YESIL_A, YESIL_K, (y - y0) / max(1, y1 - y0)), YAN_ISIK.get(yz, 1.0)))
    # Çanak: yeşil, sivri uçlu (köşeler açık)
    metal_kutu(doku, _ayer("canak"), YESIL, r, isik=1.0, parlama=0.1)
    # Taç yaprakları: pembe, uçlar açık, köke doğru koyu; iç taç bir ton açık; sarı göbek
    for ad, renk in (("tac_x", PEMBE), ("tac_z", PEMBE), ("tac_ic", golge(PEMBE_A, 0.95))):
        u, v, w, h, d = _ayer(ad)
        for yz in YUZLER:
            x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
            fw, fh = x1 - x0, y1 - y0
            for x in range(x0, x1):
                for y in range(y0, y1):
                    if yz == "ust":
                        cx, cy = (fw - 1) / 2, (fh - 1) / 2
                        m = max(abs(x - x0 - cx) / max(1, cx), abs(y - y0 - cy) / max(1, cy))
                        c = karistir(PEMBE_K, PEMBE_A, m)
                    elif yz == "alt":
                        c = golge(PEMBE_K, 0.8)
                    else:
                        c = golge(renk, YAN_ISIK[yz] * (1.15 - 0.25 * (y - y0) / max(1, fh - 1)))
                        if (x - x0) in (0, fw - 1):
                            c = golge(PEMBE_A, 0.95)
                    doku.putpixel((x, y), c)
    metal_kutu(doku, _ayer("gobek"), SARI, r, isik=1.05, parlama=0.25)
    kutular = [k[1:] for k in ASA]
    silah("diken_bahcivan", kutular, doku, tutus=TUTUS)


# Tutuş: el sapın sarımında (y ≈ 0 → translation 5,5). Birinci şahısta asa sağ altta, çiçek sol üste yatık, nişangâhtan uzak.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.42, 0.42, 0.42]},
}


# --- Bitki birimleri (client/model/birim; 64x32, 1 piksel = 1 texel) --------------------------------------------------
# Kutu yerleşimi Java'daki texOffs + addBox ile aynı tablo; birim_denetle aynı tabloyla çakışma / boş yüz / taşma arar.

TUKURUCU = {                       # DikenTukurucu
    "yaprak": (0, 0, 3, 1, 6),
    "sap": (0, 8, 3, 5, 3),
    "boyun": (12, 8, 2, 5, 2),
    "kafa": (20, 8, 6, 6, 4),
    "diken": (40, 8, 1, 2, 1),
    "boyun_yaprak": (44, 8, 3, 1, 2),
    "ust_cene": (0, 19, 6, 3, 6),
    "alt_cene": (24, 19, 6, 2, 6),
}
SARMASIK = {                       # KirbacSarmasigi
    "yaprak": (0, 0, 3, 1, 6),
    "bogum1": (0, 8, 3, 5, 3),
    "bogum2": (12, 8, 2, 5, 2),
    "bogum3": (20, 8, 2, 4, 2),
    "uc": (28, 8, 1, 4, 1),
    "diken": (32, 8, 1, 1, 1),
    "yaprak_kucuk": (36, 8, 3, 1, 2),
}


def birim_denetle(ad, tablo, img):
    """Birim dokusu ile yerleşim tablosu uyumlu mu (ModelAltyapiTest'in DokuDenetimi'nin betik eşi): her yüz dokunun içinde,
    en az bir opak piksel, farklı kutuların yüzleri üst üste binmiyor."""
    en, boy = img.size
    yuzler_ = []
    for parca, (u, v, w, h, d) in tablo.items():
        for yz in YUZLER:
            x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
            if x1 <= x0 or y1 <= y0:
                continue
            assert x1 <= en and y1 <= boy, f"{ad}: {parca} {yz} yüzü dokudan taşıyor ({x0},{y0})-({x1},{y1})"
            assert any(img.getpixel((x, y))[3] for x in range(x0, x1) for y in range(y0, y1)), f"{ad}: {parca} {yz} yüzü boyanmamış"
            yuzler_.append((parca, (x0, y0, x1, y1)))
    for i, (a, ra) in enumerate(yuzler_):
        for b, rb in yuzler_[i + 1:]:
            if a == b:
                continue
            if min(ra[2], rb[2]) > max(ra[0], rb[0]) and min(ra[3], rb[3]) > max(ra[1], rb[1]):
                raise AssertionError(f"{ad}: doku çakışması {a} {ra} ↔ {b} {rb}")


def birim_kaydet(img, tur):
    klasor = os.path.join(DOKU_KOK, "birim")
    os.makedirs(klasor, exist_ok=True)
    img.save(os.path.join(klasor, tur + ".png"))


def bitki_govde(img, yer, renk, tohum, halka=True):
    """Etli bitki sapı: boyuna lifler, ışık tarafı açık, boğum halkası (üst satır açık, alt satır koyu), alt yüz koyu."""
    u, v, w, h, d = yer
    for yz in YUZLER:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fw, fh = x1 - x0, y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                if yz == "ust":
                    c = ton(renk, 0.6)
                elif yz == "alt":
                    c = ton(renk, -1.4)
                else:
                    t = (y - y0) / max(1, fh - 1)
                    k = 0.35 - 0.6 * t + (0.45 if (x - x0) == 0 else (-0.35 if (x - x0) == fw - 1 else 0))
                    if (x - x0 + (y - y0) // 2) % 3 == 1:
                        k -= 0.3
                    if halka and y == y0:
                        k += 0.5
                    if halka and y == y1 - 1:
                        k -= 0.6
                    c = golge(ton(renk, k + (gur(x, y, tohum) - 0.5) * 0.3), YAN_ISIK[yz])
                img.putpixel((x, y), c)


def taban_yapragi(img, yer, tohum):
    """Yerde yayılan iri yaprak (3x1x6): üstte ortadan damar ve yan damarlar, uca doğru daralan açık kenar; altı koyu."""
    u, v, w, h, d = yer
    for yz in YUZLER:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fw, fh = x1 - x0, y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                i, j = x - x0, y - y0
                if yz == "ust":
                    # üst yüzde j = 0 kutunun arka (+z, gövdeye yakın), j = fh-1 ön (−z, uç)
                    k = 0.2 + 0.25 * (1 - j / max(1, fh - 1))
                    if i == fw // 2:
                        k += 0.6
                    elif (j + i) % 3 == 0:
                        k += 0.3
                    if i in (0, fw - 1):
                        k -= 0.5
                    c = ton(YESIL, k + (gur(x, y, tohum) - 0.5) * 0.25)
                    if j == fh - 1 and i != fw // 2:
                        c = (0, 0, 0, 0)                    # sivri uç
                elif yz == "alt":
                    c = ton(YESIL_K, -0.2)
                else:
                    c = golge(ton(YESIL_K, 0.3), YAN_ISIK[yz])
                img.putpixel((x, y), c)


def diken_birim(img, yer):
    u, v, w, h, d = yer
    for yz in YUZLER:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                uc = yz == "ust" or (yz not in ("alt",) and y == y0)
                # öfkede kızaran dikenler: kökte kızıl halka (renk dokuda sabit; öfke pozla büyür)
                c = DIKEN_UC if uc else ((170, 40, 40) if yz != "alt" and y == y1 - 1 else ZEYTIN_A)
                img.putpixel((x, y), golge(c, YAN_ISIK.get(yz, 0.8)))


def tukurucu():
    img = yeni(64, 32)
    T = TUKURUCU
    taban_yapragi(img, T["yaprak"], 40)
    bitki_govde(img, T["sap"], ZEYTIN, 41)
    bitki_govde(img, T["boyun"], YESIL, 42)
    # Kafa (ağzın arkasındaki şişkin tohum keseleri): yeşil, üstte pembe benekler, arkada koyu damar
    u, v, w, h, d = T["kafa"]
    for yz in YUZLER:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fw, fh = x1 - x0, y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                i, j = x - x0, y - y0
                if yz == "alt":
                    c = ton(YESIL_K, -0.8)
                else:
                    k = (0.55 if yz == "ust" else 0.3 - 0.6 * j / max(1, fh - 1))
                    if (i * 3 + j * 5) % 7 == 0:
                        k -= 0.5                                  # damar
                    c = ton(YESIL, k + (gur(x, y, 43) - 0.5) * 0.3)
                    if (i + 2 * j) % 5 == 0 and yz in ("ust", "sag", "sol"):
                        c = ton(PEMBE, 0.1)                       # pembe benek
                    c = golge(c, YAN_ISIK.get(yz, 1.0))
                img.putpixel((x, y), c)
    # Çeneler: dışı yeşil yaprak gibi (damarlı), ağız içi (alt / üst yüzün iç tarafı) kızıl-pembe ve dişli
    for ad, ic in (("ust_cene", "alt"), ("alt_cene", "ust")):
        u, v, w, h, d = T[ad]
        for yz in YUZLER:
            x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
            fw, fh = x1 - x0, y1 - y0
            for x in range(x0, x1):
                for y in range(y0, y1):
                    i, j = x - x0, y - y0
                    if yz == ic:
                        # ağız içi: kenar halkası diş (açık), içi koyu kızıl, ortada açık dil çizgisi
                        kenar = i in (0, fw - 1) or (yz == "alt" and j == fh - 1) or (yz == "ust" and j == 0)
                        if kenar and (i + j) % 2 == 0:
                            c = (236, 232, 196, 255)
                        elif i == fw // 2:
                            c = ton(PEMBE, 0.2)
                        else:
                            c = ton((150, 30, 52), (gur(x, y, 44) - 0.5) * 0.4)
                    elif yz == "on":
                        # ağzın önü: dudak (pembe kenar) + dişler
                        if (ad == "ust_cene" and j == fh - 1) or (ad == "alt_cene" and j == 0):
                            c = (236, 232, 196, 255) if i % 2 == 0 else ton((150, 30, 52), 0)
                        else:
                            c = ton(PEMBE_K if j in (0, fh - 1) else YESIL, 0.1)
                    else:
                        k = 0.3 - 0.4 * j / max(1, fh - 1) if yz != ("ust" if ad == "ust_cene" else "alt") else (0.6 if ad == "ust_cene" else -1.0)
                        if i % 3 == 1 and yz in ("ust", "sag", "sol", "arka"):
                            k += 0.35                                  # yaprak damarı
                        c = golge(ton(YESIL, k + (gur(x, y, 45) - 0.5) * 0.25), YAN_ISIK.get(yz, 1.0))
                    img.putpixel((x, y), c)
    diken_birim(img, T["diken"])
    u, v, w, h, d = T["boyun_yaprak"]
    for yz in YUZLER:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                c = ton(YESIL_A, 0.4) if yz == "ust" and (y - y0) == (y1 - y0) // 2 else ton(YESIL, 0.1 if yz == "ust" else -0.8)
                img.putpixel((x, y), c)
    birim_denetle("diken_bahcivan_tukuren", T, img)
    birim_kaydet(img, "diken_bahcivan_tukuren")


def sarmasik():
    img = yeni(64, 32)
    S = SARMASIK
    taban_yapragi(img, S["yaprak"], 50)
    bitki_govde(img, S["bogum1"], ZEYTIN, 51)
    bitki_govde(img, S["bogum2"], karistir(ZEYTIN, YESIL, 0.4), 52)
    bitki_govde(img, S["bogum3"], YESIL, 53)
    # Uç: kırbacın sivri ucu, aşağıdan yeşil, uca doğru zeytin-açık; üst yüz diken ucu
    u, v, w, h, d = S["uc"]
    for yz in YUZLER:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = 1 - (y - y0) / max(1, y1 - y0 - 1)
                c = karistir(YESIL, DIKEN_UC, t) if yz not in ("ust", "alt") else (DIKEN_UC if yz == "ust" else YESIL_K)
                img.putpixel((x, y), golge(c, YAN_ISIK.get(yz, 1.0)))
    diken_birim(img, S["diken"])
    u, v, w, h, d = S["yaprak_kucuk"]
    for yz in YUZLER:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                c = ton(YESIL_A, 0.5) if yz == "ust" and (x - x0) == (x1 - x0) // 2 else ton(YESIL_A if yz == "ust" else YESIL_K, 0)
                img.putpixel((x, y), c)
    birim_denetle("diken_bahcivan_sarmasik", S, img)
    birim_kaydet(img, "diken_bahcivan_sarmasik")


def uret():
    ek_parcalar()
    asa()
    tukurucu()
    sarmasik()

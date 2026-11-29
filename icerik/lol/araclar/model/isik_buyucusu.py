"""Işık Büyücüsü: ek parçalar (client/model/sampiyon/IsikBuyucusuModeli, 128x64) ve elde ışık küreli asa
(silah("isik_buyucusu")). Renkler skinle aynı aile (araclar/skin/isik_buyucusu.py): açık sarı saç, kar beyazı, altın, gök
mavisi taş.

Tasarım (özgün): bele inen açık sarı saç (dalgalı açık lifler, uçlara doğru koyulaşan), yüzü çerçeveleyen perçemler; alında
ince altın bant ve önünde beş köşeli altın yıldız (beyaz-sarı parlayan çekirdek); omuzlara yayılan altın yaka (yıldız
işlemeli), göğüste mavi taşlı altın broş; altın kemer ve mavi taşlı toka; önde ve arkada altın kenarlı, yıldız işlemeli uzun
beyaz etek (dikey kıvrımlar); altın kenarlı beyaz çan yenler. Asa: fildişi sap ve altın sarmal, altın halkalar ve dip, uçta
iki altın çatal arasında beyaz-sarı parlayan ışık küresi, tepesinde dört kollu yıldız ışını.
"""
import math
import random

from _doku import *

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
SAC = (246, 218, 128)
SAC_A = (255, 240, 184)
SAC_K = (206, 164, 74)
BEYAZ = (246, 244, 252)
BEYAZ_K = (204, 204, 226)
ALTIN = (250, 200, 72)
ALTIN_A = (255, 236, 150)
ALTIN_K = (196, 138, 40)
MAVI = (70, 160, 250)
MAVI_A = (170, 220, 255)
MAVI_K = (30, 84, 186)
ISIK = (255, 250, 214)
FILDISI = (240, 230, 206)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "sac_tepe": (0, 0, 9, 1, 9),
    "percem": (36, 0, 1, 8, 3),
    "percem_sol": (44, 0, 1, 8, 3),
    "bant": (52, 0, 9, 1, 1),
    "yildiz_yatay": (52, 3, 5, 1, 1),
    "yildiz_dikey": (64, 3, 1, 3, 1),
    "yildiz_ayak": (68, 3, 1, 2, 1),
    "sac": (0, 10, 9, 10, 2),
    "sac_uc": (24, 12, 8, 8, 1),
    "yaka": (0, 24, 10, 2, 5),
    "bros": (32, 24, 4, 4, 1),
    "tas": (44, 24, 2, 2, 1),
    **kemer_yerleri(52, 24),               # kemer, toka (80, 24)
    **pestamal_yerleri(0, 32, 8, 11),      # etek (önde)
    "etek_arka": (20, 32, 8, 11, 1),
    "yen": (40, 32, 5, 4, 5),
}
P = PARCALAR


def sac_lifli(img, yer, renk, acik, koyu, tohum, uc_koyu=0.16, dalga=0.35):
    """Uzun saç: aşağı akan dalgalı lifler (açık parıltı / koyu aralık), aşağı doğru hafif koyulaşma; üst yüz açık, alt koyu.
    (Ak Melek'in gümüş saçının renk parametreli eşi.)"""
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


def yildiz_isle(img, yer, yz, renk, adim=4, faz=0):
    """Kumaşa seyrek küçük artı yıldızlar işle (merkez + dört kol, kollar soluk)."""
    def f(i, j, w, h):
        for cx in range(faz % adim + 1, w - 1, adim):
            for cy in range(2 + (cx // adim) % 2 * 2, h - 2, adim + 1):
                if (i, j) == (cx, cy):
                    return golge(renk, 1.15)
                if abs(i - cx) + abs(j - cy) == 1:
                    return golge(renk, 0.92)
        return None
    yuz_boya(img, yer, yz, f)


def ek_parcalar():
    img = yeni(128, 64)
    # Saç: kabuk, perçemler, arkada iki boğum (uç biraz koyu)
    sac_lifli(img, P["sac_tepe"], SAC, SAC_A, SAC_K, 1)
    sac_lifli(img, P["percem"], SAC, SAC_A, SAC_K, 2, uc_koyu=0.22)
    sac_lifli(img, P["percem_sol"], SAC, SAC_A, SAC_K, 3, uc_koyu=0.22)
    sac_lifli(img, P["sac"], SAC, SAC_A, SAC_K, 4, uc_koyu=0.1)
    sac_lifli(img, P["sac_uc"], golge(SAC, 0.96), SAC_A, SAC_K, 5, uc_koyu=0.25)
    # Uç boğumunun alt kenarı dalgalı (saydam çentik, sivri tutamlar)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = yuz(*P["sac_uc"], yz)
        for x in range(x0, x1):
            i = x - x0
            if i % 3 == 1:
                img.putpixel((x, y1 - 1), (0, 0, 0, 0))
            if i % 3 == 0 and i not in (0, 7):
                img.putpixel((x, y1 - 1), golge(SAC_K, 0.9))
    # Alın bandı: altın, ortada mavi taş noktaları
    metal_boya(img, P["bant"], ALTIN, tohum=6, parlama=0.25)
    yuz_boya(img, P["bant"], "on", lambda i, j, w, h: golge(MAVI, 1.2) if i in (1, w - 2) else None)
    # Yıldız: altın kollar, kenarı koyu altın; çekirdek (yatay kolun ortası) beyaz-sarı ışık
    for ad in ("yildiz_yatay", "yildiz_dikey", "yildiz_ayak"):
        metal_boya(img, P[ad], ALTIN, tohum=7, parlama=0.3)
    for yz in ("on", "arka"):
        yuz_boya(img, P["yildiz_yatay"], yz, lambda i, j, w, h: golge(ISIK, 1.0) if i == 2 else (golge(ALTIN_A, 1.0) if i in (1, 3) else golge(ALTIN_K, 1.05)))
        yuz_boya(img, P["yildiz_dikey"], yz, lambda i, j, w, h: golge(ALTIN_A, 1.0 if j < 2 else 0.95) if j > 0 else golge(ALTIN, 1.2))
        yuz_boya(img, P["yildiz_ayak"], yz, lambda i, j, w, h: golge(ALTIN_A, 0.95) if j == 0 else golge(ALTIN_K, 1.1))
    # Yaka: omuzlara yayılan altın, kenarlarda koyu çizgi, üstte küçük yıldız işleme
    metal_boya(img, P["yaka"], ALTIN, tohum=8, parlama=0.22, alt_kenar=0.6)

    def yaka_ust(i, j, w, h):
        dx, dy = i - (w - 1) / 2, j - (h - 1) / 2
        if abs(dx) < 2.6 and abs(dy) < 1.6:
            return golge(ALTIN_K, 0.8)            # boyun deliği çevresi koyu
        if (i + j * 3) % 5 == 0:
            return golge(ALTIN_A, 1.05)
        return None
    yuz_boya(img, P["yaka"], "ust", yaka_ust)
    # Broş: altın çerçeve, mavi taş (parlak sol üst köşe)
    metal_boya(img, P["bros"], ALTIN, tohum=9, parlama=0.25)
    yuz_boya(img, P["bros"], "on", lambda i, j, w, h: golge(ALTIN_A, 1.1) if (i in (0, w - 1)) != (j in (0, h - 1)) else None)
    metal_boya(img, P["tas"], MAVI, tohum=10, parlama=0.35)
    yuz_boya(img, P["tas"], "on", lambda i, j, w, h: MAVI_A + (255,) if (i, j) == (0, 0) else (golge(MAVI, 1.1) if (i, j) != (1, 1) else golge(MAVI_K, 1.0)))
    # Kemer: altın, ince ışık çizgileri; toka altın + mavi taş
    metal_boya(img, P["kemer"], ALTIN, tohum=11, parlama=0.2, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(ALTIN_K, 0.9) if (i % 3 == 2 and j == 1) else None)
    metal_boya(img, P["toka"], ALTIN, tohum=12, parlama=0.3)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(MAVI, 1.15) if (i, j) == (1, 1) else None)
    # Etekler: beyaz, dikey kıvrımlar, altın alt kenar (kumas_boya), yıldız işleme; iç (gövdeye bakan) yüz soluk
    for ad, tohum in (("etek", 13), ("etek_arka", 14)):
        kumas_boya(img, P[ad], BEYAZ, tohum=tohum, kivrim=3, kenar=ALTIN, ust_kenar=ALTIN)
        dis, ic = ("on", "arka") if ad == "etek" else ("arka", "on")
        yildiz_isle(img, P[ad], dis, ALTIN, adim=4, faz=tohum)
        yuz_boya(img, P[ad], ic, lambda i, j, w, h: golge(BEYAZ_K, 0.95 + 0.06 * math.sin(i * 2.0)) if j < h - 2 else None)
        # dış yüzde ortada ince altın şerit (cüppe ön açıklığı / arka dikiş)
        yuz_boya(img, P[ad], dis, lambda i, j, w, h: golge(ALTIN, 0.95 - 0.1 * j / h) if i in (w // 2 - 1, w // 2) and 0 < j < h - 2 and ad == "etek" else None)
    # Çan yenler: beyaz, altın alt kenar (iki satır), yukarıda ince altın şerit
    kumas_boya(img, P["yen"], BEYAZ, tohum=15, kivrim=2, kenar=ALTIN)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["yen"], yz, lambda i, j, w, h: golge(ALTIN, 1.05) if j == 0 else None)
    kaydet(img, "isik_buyucusu")


# --- Asa ---------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dip altta, küre +Y, sap ekseni x = z = 8)
ASA = [
    ("dip", 6.5, -15, 6.5, 3, 2, 3, 24, 0),
    ("sap", 7, -13, 7, 2, 31, 2, 0, 0),
    ("halka1", 6.5, -2, 6.5, 3, 1, 3, 24, 6),
    ("halka2", 6.5, 4, 6.5, 3, 1, 3, 24, 6),
    ("halka3", 6.5, 13, 6.5, 3, 1, 3, 24, 6),
    ("taban", 6, 17.5, 6, 4, 2, 4, 24, 11),
    ("catal_sag", 4, 18.5, 7.5, 1, 6, 1, 40, 0),
    ("catal_sol", 11, 18.5, 7.5, 1, 6, 1, 40, 0),
    ("kanca_sag", 4.5, 24.5, 7.5, 1, 1, 1, 48, 0),
    ("kanca_sol", 10.5, 24.5, 7.5, 1, 1, 1, 48, 0),
    ("kure_x", 5.5, 20.5, 6.5, 5, 3, 3, 0, 36),
    ("kure_y", 6.5, 19.5, 6.55, 3, 5, 2.9, 0, 44),
    ("kure_z", 6.55, 20.55, 5.5, 2.9, 2.9, 5, 20, 44),
    ("isin_dikey", 7.5, 24.5, 7.5, 1, 4, 1, 20, 36),
    ("isin_yatay", 6.5, 26.5, 7.25, 3, 1, 1.5, 26, 36),
]


def _a(ad):
    for k in ASA:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _ayer(ad):
    _, x, y, z, w, h, d, u, v = _a(ad)
    return (u, v, round(w), round(h), round(d))       # kesirli kutu (çakışmasın diye) boyamada tam piksele yuvarlanır


def _ayuz(ad, yz):
    return yuz(*_ayer(ad), yz)


def kure_boya_asa(doku, kutu, yer):
    """Asa küresi kutusunun yüzleri: her doku pikselinin eşya uzayındaki noktası küre merkezine (8, 22, 8) göre gölgelenir
    (eşya modelinde y yukarı; kuzey yüz −z, u başı +x)."""
    bx, by, bz, w, h, d = kutu
    u, v, W, H, D = yer
    lx, ly, lz = 0.45, 0.7, -0.55
    ln = math.sqrt(lx * lx + ly * ly + lz * lz)
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        x0, y0, x1, y1 = yuz(u, v, W, H, D, yz)
        fw, fh = x1 - x0, y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                s_, t_ = (x - x0 + 0.5) / fw, (y - y0 + 0.5) / fh
                px, py, pz = {
                    "on": (bx + w * (1 - s_), by + h * (1 - t_), bz),
                    "arka": (bx + w * s_, by + h * (1 - t_), bz + d),
                    "sag": (bx, by + h * (1 - t_), bz + d * s_),
                    "sol": (bx + w, by + h * (1 - t_), bz + d * (1 - s_)),
                    "ust": (bx + w * s_, by + h, bz + d * t_),
                    "alt": (bx + w * s_, by, bz + d * t_),
                }[yz]
                nx, ny, nz = px - 8, py - 22, pz - 8
                r = math.sqrt(nx * nx + ny * ny + nz * nz) or 1
                b = (nx * lx + ny * ly + nz * lz) / (r * ln)
                kenar = min(1.0, r / 3.2)
                c = karistir((255, 255, 246), (255, 236, 150), max(0.0, kenar - 0.45) * 1.4)
                c = golge(c, 1.0 + 0.06 * b)
                if b > 0.7:
                    c = (255, 255, 255, 255)
                doku.putpixel((x, y), c)


def asa():
    doku = yeni(64, 64)
    r = random.Random(23)
    # Sap: fildişi, ışık tarafı açık; altın sarmal; tutuşta (alt kısım) beyaz deri sarım
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _ayuz("sap", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                alt = y1 - 1 - y
                if 9 <= alt <= 18:
                    c = golge(BEYAZ_K if (alt + x - x0) % 2 else BEYAZ, 1.0)
                else:
                    c = golge(FILDISI, (1.12 if x == x0 else 0.94) * (1 + r.uniform(-0.03, 0.03)))
                    if (y - y0 + (x - x0)) % 5 == 0:
                        c = golge(ALTIN, 1.0)
                doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, _ayuz("sap", yz), golge(FILDISI, 0.9))
    for ad in ("dip", "halka1", "taban", "catal_sag", "kanca_sag"):
        metal_kutu(doku, _ayer(ad), ALTIN, r, isik=1.1, parlama=0.25)
    for yz in ("on", "arka"):   # taban önünde mavi taş
        x0, y0, x1, y1 = _ayuz("taban", yz)
        doku.putpixel((x0 + 2, y0), golge(MAVI, 1.25))
        doku.putpixel((x0 + 2, y0 + 1), golge(MAVI_K, 1.1))
    # Küre: üç kutuya yayılan tek ışık (merkez (8, 22, 8), yarıçap 2,5): beyaz çekirdek, sarıya kayan kenar, sol üstte parlama
    for ad in ("kure_x", "kure_y", "kure_z"):
        _, bx, by, bz, w, h, d, u, v = _a(ad)
        kure_boya_asa(doku, (bx, by, bz, w, h, d), (u, v, round(w), round(h), round(d)))
    # Yıldız ışını: beyaz çekirdek, altın uç
    for ad in ("isin_dikey", "isin_yatay"):
        for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
            a0, b0, a1, b1 = _ayuz(ad, yz)
            for x in range(a0, a1):
                for y in range(b0, b1):
                    uc = (ad == "isin_dikey" and y == b0 and yz not in ("ust", "alt")) or (ad == "isin_yatay" and x in (a0, a1 - 1) and yz in ("on", "arka"))
                    doku.putpixel((x, y), golge(ALTIN_A, 1.0) if uc else golge(ISIK, 1.0))
    kutular = [k[1:] for k in ASA]
    silah("isik_buyucusu", kutular, doku, tutus=TUTUS)


# Tutuş: el sapın sarımında (y ≈ 0 → translation 5,5). Birinci şahısta asa sağ altta, küre sol üste yatık, nişangâhtan uzak.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    ek_parcalar()
    asa()

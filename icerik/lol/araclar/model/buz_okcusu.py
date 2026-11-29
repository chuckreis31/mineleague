"""Buz Okçusu: parka ek parçaları (client/model/sampiyon/BuzOkcusuModeli, 128x64) ve elde yay (silah("buz_okcusu")).
Renkler skinle aynı aile (araclar/skin/buz_okcusu.py): gece mavisi parka, kar beyazı kürk, buz mavisi kristal, deri.

Tasarım (özgün): önü açık yuvarlak kapüşon ve yüzü çevreleyen kalın kar beyazı kürk, enseye sarkan uç; kürk yaka + buz
kristali toka; kristal tokalı deri kemer; sırtta çapraz deri sadak (gümüş bilezikli ağız, buz mavisi kayış dikişi) ve beyaz-
mavi tüylü üç ok; ortası yarık parka eteği (alt kenarı kürk), kürk manşet ve çizme ağzı; sağ önkolda kristal düğmeli kol
koruyucu. Yay: ince, kristal uçlu, buz mavisi gövdeli; tutamak koyu deri sargı, kiriş gümüş.
"""
import math
import random

from _doku import *

# --- Renkler ------------------------------------------------------------------------------------------------------------
PARKA = (34, 70, 128)            # gece mavisi
PARKA_K = (18, 38, 76)
KURK = (232, 226, 212)           # kar beyazı kürk
KURK_UC = (252, 250, 244)
BUZ = (150, 222, 255)
BUZ_A = (226, 248, 255)
BUZ_K = (60, 128, 206)
DERI = (104, 70, 44)
DERI_K = (62, 40, 26)
GUMUS = (196, 206, 220)
AHSAP = (150, 112, 70)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs + addBox ile aynı ---------------------------------------------
YER = {
    "kapus": (0, 0, 9, 9, 9),
    "kurk_alin": (36, 0, 10, 2, 2),
    "kurk_yanak": (60, 0, 2, 8, 2),       # iki yanak aynı yer (sol ayna)
    "kapus_uc": (36, 4, 4, 6, 1),
    "yaka": (0, 18, 9, 2, 5),
    "kristal": (28, 18, 2, 2, 1),
    **kemer_yerleri(0, 25),               # kemer, toka (28, 25)
    "sadak": (36, 18, 4, 11, 3),
    "sadak_agiz": (50, 18, 5, 1, 4),
    "ok_sap": (50, 24, 1, 4, 1),
    "ok_tuy": (54, 24, 2, 3, 1),
    "etek": (68, 0, 4, 6, 5),             # parka eteği (iki bacak aynı yer, sol ayna)
    "cizme": (86, 0, 5, 2, 5),
    "bilek": (86, 7, 5, 2, 5),            # kürk manşet (InsanParcalari.bileklik)
    "koruyucu": (106, 0, 5, 3, 5),
}
Y = YER


def cerceve(img, yer, yz, renk):
    """Yüzün yalnız 1 piksellik dış kenarı (önü / altı açık kapüşon: DokuDenetimi boş yüz demesin, kalınlık görünsün)."""
    u, v, w, h, d = yer
    x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
    for x in range(x0, x1):
        for y in range(y0, y1):
            kenar = x in (x0, x1 - 1) or y in (y0, y1 - 1)
            img.putpixel((x, y), golge(renk, 0.8) if kenar else (0, 0, 0, 0))


def kristal_boya(img, yer, tohum=0):
    """Buz kristali: üstte beyaza yakın parlak, aşağı doğru derin mavi; çapraz parlama çizgisi, kenarlar koyu."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fw, fh = x1 - x0, y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, fh - 1)
                c = karistir(BUZ_A, BUZ_K, 0.15 + 0.7 * t) if yz not in ("alt",) else BUZ_K
                if (x - x0) == (y - y0) % max(1, fw):
                    c = karistir(c, BUZ_A, 0.6)
                img.putpixel((x, y), golge(c, 1 + r.uniform(-0.04, 0.04)))


def parka_boya(img, yer, tohum, hem=0, hem_renk=KURK):
    """Parka kumaşı: dikey dikiş / kapitone sırtları (her 3 sütunda koyu dikiş), aşağı koyulaşma; alttan hem satır kürk."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fh = y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, fh - 1)
                dikis = (x - x0 + (1 if yz in ("on", "arka") else 0)) % 3 == 0
                oran = isik_ * (1.12 - 0.26 * t) * (0.8 if dikis else 1.0) * (1 + r.uniform(-0.04, 0.04))
                c = golge(PARKA, oran)
                if hem and y >= y1 - hem:
                    kk = y - (y1 - hem)
                    c = golge(hem_renk, isik_ * (1.12 - 0.12 * kk) * (1 + 0.1 * math.sin(x * 2.3)) * (1 + r.uniform(-0.05, 0.05)))
                    if kk == hem - 1 and (x - x0) % 3 == 1:
                        c = golge(hem_renk, 0.78)
                img.putpixel((x, y), c)
    for yz, k in (("ust", 0.85), ("alt", 0.55)):
        boya(img, yuz(*yer, yz), golge(PARKA, k))
    if hem:
        boya(img, yuz(*yer, "alt"), golge(hem_renk, 0.7))


def parka():
    img = yeni(128, 64)
    # Kapüşon: dış yüzler parka (tepeden aşağı ışık, kapitone sırtlar); ön ve alt yalnız çerçeve (yüz görünür)
    parka_boya(img, Y["kapus"], 1)
    for yz in ("ust",):
        x0, y0, x1, y1 = yuz(*Y["kapus"], yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                dx, dy = (x - x0) - 4, (y - y0) - 4
                img.putpixel((x, y), golge(PARKA, 1.25 - 0.04 * (dx * dx + dy * dy) ** 0.5 * 2))
    cerceve(img, Y["kapus"], "on", PARKA_K)
    cerceve(img, Y["kapus"], "alt", PARKA_K)
    # arka yüzde ortadan inen dikiş ve iki kristal düğme (sırttan bakınca okunur)
    yuz_boya(img, Y["kapus"], "arka", lambda i, j, w, h: golge(PARKA_K, 0.9) if i == 4 and j > 1 else None)
    # Kürk çerçeve (alın + yanaklar): kar beyazı, açık uçlu tutam şeritleri
    kurk_boya(img, Y["kurk_alin"], KURK, tohum=2, alt_koyu=0.22, uc_renk=KURK_UC)
    kurk_boya(img, Y["kurk_yanak"], KURK, tohum=3, alt_koyu=0.3, uzun=1.6, uc_renk=KURK_UC)
    parka_boya(img, Y["kapus_uc"], 4)
    yuz_boya(img, Y["kapus_uc"], "arka", lambda i, j, w, h: golge(KURK, 1.0) if j == h - 1 else None)
    # Yaka (kürk), kristal toka
    kurk_boya(img, Y["yaka"], KURK, tohum=5, alt_koyu=0.25, uc_renk=KURK_UC)
    kristal_boya(img, Y["kristal"], 6)
    # Kemer: koyu deri, gümüş perçin; toka buz kristali
    metal_boya(img, Y["kemer"], DERI, tohum=7, parlama=0.06, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, Y["kemer"], yz, lambda i, j, w, h: golge(GUMUS, 1.05) if j == 0 and i % 3 == 1 else None)
    kristal_boya(img, Y["toka"], 8)
    # Sadak: deri gövde, üstte ve altta gümüş bilezik, buz mavisi kayış dikişi, ortada kristal arma
    r = random.Random(9)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(*Y["sadak"], yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                j = y - y0
                if j in (0, 10):
                    c = golge(GUMUS, isik_ * (1.1 if j == 0 else 0.8))
                elif j in (1, 9):
                    c = golge(DERI_K, isik_)
                elif (x - x0) in (0, x1 - x0 - 1):
                    c = golge(DERI_K, isik_ * 1.1)
                elif j % 3 == 2 and (x - x0) % 2 == 1:
                    c = golge(BUZ_K, 1.0)          # kayış dikişi
                else:
                    c = golge(DERI, isik_ * (1.08 - 0.025 * j) * (1 + r.uniform(-0.05, 0.05)))
                img.putpixel((x, y), c)
    yuz_boya(img, Y["sadak"], "arka", lambda i, j, w, h: golge(BUZ_A, 1.0) if (i, j) == (2, 5) else (golge(BUZ, 0.9) if (i, j) in ((2, 4), (2, 6), (1, 5), (3, 5)) else None))
    boya(img, yuz(*Y["sadak"], "ust"), golge(DERI_K, 0.6))
    boya(img, yuz(*Y["sadak"], "alt"), golge(GUMUS, 0.7))
    metal_boya(img, Y["sadak_agiz"], GUMUS, tohum=10, parlama=0.2)
    x0, y0, x1, y1 = yuz(*Y["sadak_agiz"], "ust")       # ağzın içi koyu
    for x in range(x0 + 1, x1 - 1):
        for y in range(y0 + 1, y1 - 1):
            img.putpixel((x, y), golge(DERI_K, 0.5))
    # Oklar: açık ahşap sap, beyaz tüy (ortada buz mavisi şerit)
    for yz in ("on", "arka", "sag", "sol"):
        boya(img, yuz(*Y["ok_sap"], yz), AHSAP, lambda i, j: 1.1 - 0.1 * j)
        yuz_boya(img, Y["ok_tuy"], yz, lambda i, j, w, h: golge(BUZ, 1.0) if j == 1 else golge(KURK_UC, 1.0 - 0.06 * j))
    for yz in ("ust", "alt"):
        boya(img, yuz(*Y["ok_sap"], yz), golge(AHSAP, 0.8))
        boya(img, yuz(*Y["ok_tuy"], yz), golge(KURK, 0.9))
    # Parka eteği: kapitone parka, altta iki satır kürk
    parka_boya(img, Y["etek"], 11, hem=2)
    # Çizme ağzı, manşet: kürk
    kurk_boya(img, Y["cizme"], KURK, tohum=12, alt_koyu=0.3, uc_renk=KURK_UC)
    kurk_boya(img, Y["bilek"], KURK, tohum=13, alt_koyu=0.3, uc_renk=KURK_UC)
    # Kol koruyucu: koyu deri, üstte ve altta açık kenar, ortada kristal düğme (dış yüzde)
    metal_boya(img, Y["koruyucu"], DERI_K, tohum=14, parlama=0.1, alt_kenar=0.7)
    for yz in ("sag", "on"):
        yuz_boya(img, Y["koruyucu"], yz, lambda i, j, w, h: golge(BUZ_A, 1.0) if (i == w // 2 and j == 1) else
                 (golge(BUZ_K, 1.0) if (abs(i - w // 2) == 1 and j == 1) else None))
    kaydet(img, "buz_okcusu")


# --- Yay ------------------------------------------------------------------------------------------------------------
# Eşya uzayı, y yukarı, eksen x = z = 8; tutamak y = 0'da (TUTUS_DIK: el tutamağın ortasında). İLERİ: yayın sırtının (hedefe
# bakan yüzü) eşya ekseni; uçlar ve kiriş okçuya (−İLERİ) doğru.
ILERI = 1


def _kutular():
    o = []                                                         # (ad, x, y, z, w, h, d)
    o.append(("tutamak", 7.25, -2, 7.25, 1.5, 4, 1.5))
    o.append(("kakma", 8 + ILERI * 0.6 - 0.5, -1, 7.5, 1, 2, 1))   # tutamağın sırtında kristal kakma
    for isaret in (1, -1):
        s = "u" if isaret > 0 else "a"
        for i, (y0, boy, kay) in enumerate(((2, 3, 0.0), (5, 3, -0.5), (8, 2, -1.3), (10, 2, -2.2))):
            y = y0 if isaret > 0 else -y0 - boy
            o.append((f"kol{s}{i}", 7.5 + ILERI * kay, y, 7.5, 1, boy, 1))
        yuc = 12 if isaret > 0 else -14.5
        o.append((f"uc{s}", 7.4 + ILERI * -1.6, yuc, 7.4, 1.2, 2.5, 1.2))  # kristal uç
    o.append(("kiris", 8 + ILERI * -2.9 - 0.2, -12.5, 7.8, 0.4, 25, 0.4))
    return o


def _yerlestir(kutular, en):
    """Raf yerleştirme: her kutuya dokuda (u, v) ver (açılım 2(w+d) x (d+h), yukarı yuvarlanmış)."""
    u = v = raf = 0
    out = []
    for ad, x, y, z, w, h, d in kutular:
        gw, gh = 2 * (math.ceil(w) + math.ceil(d)), math.ceil(d) + math.ceil(h)
        if u + gw > en:
            u, v, raf = 0, v + raf, 0
        out.append((ad, x, y, z, w, h, d, u, v))
        u += gw
        raf = max(raf, gh)
    return out


def yay():
    doku = yeni(64, 64)
    kutular = _yerlestir(_kutular(), 64)
    r = random.Random(31)
    for ad, x, y, z, w, h, d, u, v in kutular:
        yer = (u, v, math.ceil(w), math.ceil(h), math.ceil(d))
        if ad == "tutamak":
            for yz in ("on", "arka", "sag", "sol"):
                x0, y0, x1, y1 = yuz(*yer, yz)
                for xx in range(x0, x1):
                    for yy in range(y0, y1):
                        sarim = (yy - y0) % 2 == 0
                        doku.putpixel((xx, yy), golge(DERI_K if sarim else DERI, 1.1 if xx == x0 else 0.95))
            for yz in ("ust", "alt"):
                boya(doku, yuz(*yer, yz), DERI_K)
        elif ad.startswith("kol"):
            # buz mavisi gövde: sırtta açık, kenarda beyaz parlama, uca doğru açılır
            i = int(ad[-1])
            for yz, isik_ in YAN_ISIK.items():
                x0, y0, x1, y1 = yuz(*yer, yz)
                for xx in range(x0, x1):
                    for yy in range(y0, y1):
                        c = karistir(BUZ_K, BUZ, 0.25 + 0.2 * i)
                        if (yy - y0 + i) % 3 == 0:
                            c = karistir(c, BUZ_A, 0.5)
                        doku.putpixel((xx, yy), golge(c, isik_ * (1 + r.uniform(-0.04, 0.04))))
            for yz in ("ust", "alt"):
                boya(doku, yuz(*yer, yz), golge(BUZ, 0.9))
        elif ad.startswith("uc") or ad == "kakma":
            kristal_boya(doku, yer, len(ad))
        else:  # kiriş
            for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
                boya(doku, yuz(*yer, yz), golge(GUMUS, 1.1))
    silah("buz_okcusu", [k[1:] for k in kutular], doku, tutus=TUTUS)


# Tutuş: TUTUS_DIK temel (tutamak eşya y = 0 → translation y 5,5). Birinci şahısta yay ekranın sağında dik, nişangâhtan uzak.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, -90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 90, 10], "translation": [1.5, 4.0, 1.0], "scale": [0.5, 0.5, 0.5]},
    "firstperson_lefthand": {"rotation": [0, 90, 10], "translation": [1.5, 4.0, 1.0], "scale": [0.5, 0.5, 0.5]},
}


def uret():
    parka()
    yay()

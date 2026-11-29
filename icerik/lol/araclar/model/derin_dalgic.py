"""Derin Dalgıç: ağır dalgıç giysisinin ek parçaları (client/model/sampiyon/DerinDalgicModeli, 128x128) ve elde dev çapa
(silah("derin_dalgic")). Renkler skinle aynı aile (araclar/skin/derin_dalgic.py): yeşillenmiş bakır, deniz yeşili cam, koyu
çelik, kurşun grisi, midye kabuğu beyazı, yosun yeşili.

Tasarım (özgün): bütün başı örten iri yuvarlak bakır kask (artı biçimli katlarla yuvarlatılmış), önde cıvatalı kalın
çerçeve içinde parlayan yeşil cam + cam kabarcığı, yanlarda küçük yuvarlak camlar, tepede vana; boyunda cıvatalı bakır
yaka. Gövdede perçinli koyu çelik zırh, kurşun ağırlıklı kemer, sırtta iki bakır hava tankı ve kaska uzanan hortum. Omuzlarda
midye tutmuş iri yuvarlak çelik omuzluk ve sarkan yosun, kalın bakır eldivenler, dirsek halkaları, kurşun tabanlı ağır
botlar, cıvatalı dizlik. Çapa: paslı kara demir gövde, altta halka, üstte çapraz çubuk, iki kıvrık kol ve kürek uçlar, yosun.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
BAKIR = (200, 122, 58)
BAKIR_K = (128, 70, 30)
PATINA = (92, 168, 140)          # yeşillenmiş bakır (yalnız kenar ve perçin diplerinde)
CAM = (64, 224, 160)
CAM_K = (18, 96, 72)
CAM_A = (200, 255, 230)
CELIK = (78, 88, 98)
CELIK_K = (44, 50, 58)
KURSUN = (120, 124, 132)
MIDYE = (216, 208, 184)
MIDYE_K = (120, 112, 98)
YOSUN = (52, 138, 70)
YOSUN_K = (28, 84, 44)
PAS = (122, 70, 44)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "kask": (0, 0, 10, 10, 10),
    "kask_yan": (40, 0, 11, 7, 8),         # yana taşan yuvarlatma katı
    "kask_on": (78, 0, 8, 7, 11),          # öne / arkaya taşan yuvarlatma katı
    "kubbe": (0, 20, 8, 1, 8),
    "cerceve": (32, 20, 7, 7, 1),          # ön cam çerçevesi (cam ön yüzde boyalı)
    "cam": (48, 20, 3, 3, 1),              # cam kabarcığı
    "valf": (56, 20, 2, 2, 2),
    "yan_cam": (64, 20, 1, 3, 3),          # yan yuvarlak cam (ayna)
    "yaka": (72, 20, 11, 2, 8),
    "zirh": (0, 30, 9, 9, 6),
    "kemer": (30, 30, 10, 2, 7),
    "agirlik": (64, 30, 3, 3, 1),          # kurşun ağırlık (önde iki, arkada iki)
    "tank": (72, 30, 3, 10, 3),            # hava tankı (ayna)
    "tank_kapak": (84, 30, 2, 1, 2),
    "hortum": (92, 30, 1, 5, 1),           # tanktan kaskın arkasına çıkan hortum
    **omuzluk_yerleri(0, 46, yuvarlak=True),   # omuz, lam1, (lam2 kullanılmaz), omuz_x, omuz_z
    "eldiven": (56, 46, 6, 5, 6),
    "dirsek": (80, 46, 5, 2, 5),
    "midye": (100, 46, 2, 1, 2),
    "yosun": (108, 46, 1, 4, 1),
    "cizme": (0, 72, 5, 4, 6),
    "taban": (22, 72, 6, 1, 7),
    "dizlik": (48, 72, 3, 3, 2),
}
del PARCALAR["lam2"]
P = PARCALAR


def bakir_boya(img, yer, tohum, parlama=0.24, percin=True):
    """Bakır: metal ışığı, alt kenarda ve perçin diplerinde yeşil patina (yüzeye dağılmaz: küf gibi okunur)."""
    metal_boya(img, yer, BAKIR, tohum=tohum, parlama=parlama, alt_kenar=0.6, percin=(236, 200, 140) if percin else None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, yer, yz, lambda i, j, w, h: golge(PATINA, 0.9) if j == h - 1 and h > 2 and (i * 3 + tohum) % 4 != 0 else None)


def celik_boya(img, yer, tohum, parlama=0.16, percin=True):
    metal_boya(img, yer, CELIK, tohum=tohum, parlama=parlama, alt_kenar=0.55, percin=(150, 156, 166) if percin else None)


def zirh():
    img = yeni(128, 128)
    # Kask: bakır, ortası geniş parlak; yüzeyde dikiş (yatay ek yeri) ve perçin sırası
    for ad, t in (("kask", 1), ("kask_yan", 2), ("kask_on", 3)):
        bakir_boya(img, P[ad], t, parlama=0.3, percin=False)
    for ad in ("kask",):                   # tek ek yeri + perçin sırası (her katta olunca balkabağı gibi çizgili)
        for yz in ("on", "arka", "sag", "sol"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge(BAKIR_K, 0.95) if j == h // 2 else (golge((236, 200, 140), 1.1) if j == h // 2 - 1 and i % 3 == 1 else None))
    bakir_boya(img, P["kubbe"], 4, parlama=0.35, percin=False)
    # Ön çerçeve: kalın bakır halka, köşelerde cıvata; içi parlayan yeşil cam (ışık sol üstte)

    def cerceve_on(i, j, w, h):
        dx, dy = i - (w - 1) / 2, j - (h - 1) / 2
        rr = math.hypot(dx, dy)
        if rr <= 2.3:
            isik = 1.0 - 0.12 * (dx + dy)
            c = karistir(CAM_A, CAM, min(1, rr / 1.6)) if rr < 1.6 else CAM
            if (i, j) in ((2, 2), (3, 2), (2, 3)):
                c = CAM_A
            return golge(c, isik)
        if rr <= 2.9:
            return golge(CAM_K, 1.0)
        if (i, j) in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1), (3, 0), (3, h - 1), (0, 3), (w - 1, 3)):
            return golge((240, 206, 150), 1.15)
        return golge(BAKIR, 1.05 - 0.05 * j)
    bakir_boya(img, P["cerceve"], 5, parlama=0.2, percin=False)
    yuz_boya(img, P["cerceve"], "on", cerceve_on)
    # Cam kabarcığı: açık yeşil, ışık noktası
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        yuz_boya(img, P["cam"], yz, lambda i, j, w, h: golge(CAM_A if (i, j) == (0, 0) else CAM, 1.05 if yz in ("on", "ust") else 0.85))
    bakir_boya(img, P["valf"], 6, parlama=0.3, percin=False)
    yuz_boya(img, P["valf"], "ust", lambda i, j, w, h: golge(CELIK_K, 1.0) if (i + j) % 2 == 0 else golge(CELIK, 1.0))
    # Yan camlar: bakır halka içinde koyu yeşil cam
    bakir_boya(img, P["yan_cam"], 7, percin=False)
    for yz in ("sag", "sol"):
        yuz_boya(img, P["yan_cam"], yz, lambda i, j, w, h: golge(CAM, 0.9) if (i, j) == (1, 1) else (golge(CAM_K, 1.0) if abs(i - 1) + abs(j - 1) == 1 else None))
    # Yaka: cıvatalı bakır halka
    bakir_boya(img, P["yaka"], 8, parlama=0.22, percin=False)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["yaka"], yz, lambda i, j, w, h: golge((240, 206, 150), 1.15) if j == 0 and i % 3 == 1 else None)
    # Zırh: koyu çelik plakalar (yatay ek yerleri, perçin), göğüste bakır levha, yer yer midye
    celik_boya(img, P["zirh"], 9, parlama=0.18)
    r = random.Random(10)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["zirh"], yz, lambda i, j, w, h: golge(CELIK_K, 0.85) if j in (3, 6) else (golge((150, 156, 166), 1.1) if j in (2, 5) and i % 3 == 0 else None))
    yuz_boya(img, P["zirh"], "on", lambda i, j, w, h: golge(BAKIR, 1.0 - 0.06 * j) if 2 <= i <= 6 and 0 < j < 3 else None)
    for yz, i, j in (("on", 7, 7), ("sag", 1, 4), ("arka", 2, 6)):
        x0, y0, _, _ = yuz(*P["zirh"], yz)
        img.putpixel((x0 + i, y0 + j), MIDYE + (255,))
        img.putpixel((x0 + i, y0 + j + 1), MIDYE_K + (255,))
    # Kemer + ağırlıklar: kalın deri kemer üstünde kurşun bloklar
    metal_boya(img, P["kemer"], (70, 52, 40), tohum=11, parlama=0.05, alt_kenar=0.6)
    metal_boya(img, P["agirlik"], KURSUN, tohum=12, parlama=0.12, alt_kenar=0.6)
    yuz_boya(img, P["agirlik"], "on", lambda i, j, w, h: golge(CELIK_K, 0.9) if j == 1 else None)
    # Tanklar: bakır silindir (kenar sütunları koyu: yuvarlak okunur), iki çelik kuşak
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*P["tank"], yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                i, j = x - x0, y - y0
                oran = (1.12 if i == 1 else 0.86) * (1.0 if yz in ("on", "arka") else 0.92) * (1.05 - 0.02 * j)
                c = golge(BAKIR, oran)
                if j in (2, 7):
                    c = golge(CELIK, 1.0)
                if j == 9 and i != 1:
                    c = golge(PATINA, 0.85)
                img.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(img, yuz(*P["tank"], yz), golge(BAKIR_K, 1.0))
    celik_boya(img, P["tank_kapak"], 13, percin=False)
    metal_boya(img, P["hortum"], (60, 60, 64), tohum=14, parlama=0.05)
    for yz in ("sag", "sol", "ust", "alt"):
        yuz_boya(img, P["hortum"], yz, lambda i, j, w, h: golge((90, 90, 96), 1.0) if i % 2 == 0 else None)
    # Omuzluk: yuvarlak koyu çelik, perçinli; üstte yosun lekesi
    celik_boya(img, P["omuz"], 15, parlama=0.26)
    celik_boya(img, P["lam1"], 16, parlama=0.14, percin=False)
    celik_boya(img, P["omuz_x"], 17, parlama=0.22, percin=False)
    celik_boya(img, P["omuz_z"], 18, parlama=0.22, percin=False)
    for ad in ("omuz", "omuz_x", "omuz_z"):
        yuz_boya(img, P[ad], "ust", lambda i, j, w, h: golge(YOSUN, 0.95) if (i * 5 + j * 3) % 7 == 0 else None)
    # Midye: beyaz kabuk, koyu çizgi; yosun: yeşil, uç koyu
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        yuz_boya(img, P["midye"], yz, lambda i, j, w, h: golge(MIDYE, 1.05) if (i + j) % 2 == 0 else golge(MIDYE_K, 1.0))
        yuz_boya(img, P["yosun"], yz, lambda i, j, w, h: golge(YOSUN if j < 3 else YOSUN_K, 1.0 - 0.05 * j))
    # Eldiven: kalın bakır, parmak çizgileri, bilek halkası
    bakir_boya(img, P["eldiven"], 19, parlama=0.2, percin=False)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, P["eldiven"], yz, lambda i, j, w, h: golge(BAKIR_K, 0.85) if (yz == "on" and j >= 2 and i % 2 == 1) or j == 0 else None)
    celik_boya(img, P["dirsek"], 20, percin=False)
    # Çizme: koyu çelik, kurşun taban, cıvatalı dizlik
    celik_boya(img, P["cizme"], 21, parlama=0.12)
    yuz_boya(img, P["cizme"], "on", lambda i, j, w, h: golge(BAKIR, 1.0) if j == 0 else None)
    metal_boya(img, P["taban"], KURSUN, tohum=22, parlama=0.06, alt_kenar=0.6)
    bakir_boya(img, P["dizlik"], 23, parlama=0.3, percin=False)
    yuz_boya(img, P["dizlik"], "on", lambda i, j, w, h: golge((240, 206, 150), 1.15) if (i, j) == (1, 1) else None)
    kaydet(img, "derin_dalgic")


# --- Çapa -------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı. Halka altta (elin altında), gövde yukarı, tepede kollar ve kürekler;
# kollar x boyunca (vuruşta öne / arkaya), çapraz çubuk z boyunca.
CAPA = [
    ("govde", 7, -6, 7, 2, 30, 2, 0, 0),
    ("halka", 6, -10, 7.5, 4, 4, 1, 8, 0),
    ("cubuk", 7.5, 18, 3, 1, 1, 10, 18, 0),
    ("tac", 6.5, 23, 6.5, 3, 3, 3, 8, 6),
    ("kol_on", 2, 23, 7, 5, 2, 2, 20, 12),
    ("kol_arka", 9, 23, 7, 5, 2, 2, 20, 12),
    ("kurek_on", 0, 17, 6, 2, 7, 4, 20, 16),
    ("kurek_arka", 14, 17, 6, 2, 7, 4, 20, 16),
    ("uc", 7.5, 26, 7.5, 1, 3, 1, 40, 0),
    ("yosun", 9, 10, 7.5, 1, 6, 1, 40, 5),
]


def _c(ad):
    for k in CAPA:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _cyer(ad):
    _, x, y, z, w, h, d, u, v = _c(ad)
    return (u, v, w, h, d)


def capa():
    doku = yeni(64, 64)
    r = random.Random(51)
    DEMIR = (70, 74, 82)
    # Gövde: kara demir, pas lekeleri, tutuşta halat sargı
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_cyer("govde"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                alt = y1 - 1 - y
                if 2 <= alt <= 10:
                    c = golge((176, 150, 104) if (x + y) % 3 else (120, 98, 64), 1.0)
                else:
                    c = golge(DEMIR, (1.1 if x == x0 else 0.9) * (1 + r.uniform(-0.06, 0.06)))
                    if r.random() < 0.12:
                        c = golge(PAS, 1.0)
                doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_cyer("govde"), yz), golge(DEMIR, 0.8))
    # Halka: ortası saydam
    metal_kutu(doku, _cyer("halka"), DEMIR, r, isik=1.1, parlama=0.2)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = yuz(*_cyer("halka"), yz)
        for x in range(x0 + 1, x1 - 1):
            for y in range(y0 + 1, y1 - 1):
                doku.putpixel((x, y), (0, 0, 0, 0))
    for ad in ("cubuk", "tac", "kol_on", "uc"):
        metal_kutu(doku, _cyer(ad), DEMIR, r, isik=1.1, parlama=0.22)
    # Kürekler: geniş demir uç, kenarı parlak, pas
    u, v, w, h, d = _cyer("kurek_on")
    metal_kutu(doku, (u, v, w, h, d), DEMIR, r, isik=1.15, parlama=0.25)
    for yz in ("sag", "sol"):
        yuz_boya(doku, (u, v, w, h, d), yz, lambda i, j, w2, h2: golge((180, 186, 196), 1.0) if j == h2 - 1 else (golge(PAS, 0.95) if (i + j) % 4 == 0 else None))
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        yuz_boya(doku, _cyer("yosun"), yz, lambda i, j, w2, h2: golge(YOSUN if j < 4 else YOSUN_K, 1.0))
    silah("derin_dalgic", [k[1:] for k in CAPA], doku, tutus=TUTUS)


# Tutuş: TUTUS_DIK temel; el halat sargının üstünde (y ≈ 0; ölçülen: el eşya y ≈ 8,5 − translation → 8,5).
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 8.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 8.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    zirh()
    capa()

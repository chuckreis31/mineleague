"""Fener Ustası: ek parçalar (client/model/sampiyon/FenerUstasiModeli, 128x64) ve elde uzun saplı demir sokak feneri
(silah("fener_ustasi")). Renkler skinle aynı aile (araclar/skin/fener_ustasi.py): mor kumaş, gri-mor örtü, koyu deri,
demir, sarı ışık.

Tasarım (özgün): kafayı saran önü açık mor kukuleta (kat kat kıvrımlar, kenarında koyu dikiş, iç yüzü gölgede), arkada
sarkan sivri ucu; burnu ve ağzı örten gri-mor örtü (yatay kıvrımlar), çenede sarkan ucu; deri kemer ve demir toka; önde ve
arkada koyu kenarlı mor peştamal; perçinli tek lamlı demir omuzluklar, deri bağlı demir dirseklik ve bileklik, demir dizlik
ve uyluk plakası. Fener: perçinli demir sap (tutuşta deri sargı), demir halkalar ve dip topuzu; tepede dört köşe çubuklu
demir kafes, içinde sarı-beyaz parlayan ışık, üstte kat kat çatı ve taşıma halkası.
"""
import random

from _doku import *

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
MOR = (74, 42, 138)
MOR_A = (106, 68, 176)
MOR_K = (42, 24, 88)
ORTU = (90, 74, 106)
ORTU_K = (58, 46, 72)
DERI = (58, 36, 24)
DERI_A = (96, 62, 40)
DEMIR = (124, 124, 138)
DEMIR_K = (70, 70, 84)
SARI = (255, 210, 90)
ISIK = (255, 246, 196)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "kuku_tepe": (0, 0, 10, 1, 10),
    "kuku_yan": (40, 0, 1, 8, 9),          # iki yan (sol ayna)
    "kuku_arka": (60, 0, 10, 8, 1),
    "kuku_kenar": (82, 0, 10, 2, 1),
    "kuku_kubbe": (82, 4, 6, 1, 6),
    "kuku_uc": (106, 0, 3, 6, 1),
    "ortu": (0, 11, 9, 3, 1),
    "ortu_uc": (20, 11, 5, 2, 1),
    **kemer_yerleri(0, 24),                # kemer, toka (28, 24)
    **pestamal_yerleri(36, 24, 6, 9),      # etek (önde)
    "etek_arka": (50, 24, 6, 8, 1),
    "omuz": (64, 24, 7, 4, 7),             # InsanParcalari.omuzluk(lam = 1, kanatsız)
    "lam1": (64, 35, 6, 2, 6),
    **kol_zirhi_yerleri(0, 40),            # dirsek, bilek (20, 40)
    **bacak_zirhi_yerleri(40, 40),         # dizlik, uyluk (40, 46)
}
P = PARCALAR


def kukuleta_kumas(img, yer, tohum, ic=None, dikis=True):
    """Mor kukuleta kumaşı: kumas_boya kıvrımları + kenarda koyu dikiş; ic: gölgede kalan iç yüz(ler)."""
    kumas_boya(img, yer, MOR, tohum=tohum, kivrim=3, kenar=None)
    for yz in ic or ():
        yuz_boya(img, yer, yz, lambda i, j, w, h: golge(MOR_K, 0.55 + 0.1 * ((i + j) % 2)))
    if dikis:
        for yz in ("on", "arka", "sag", "sol"):
            if yz in (ic or ()):
                continue
            yuz_boya(img, yer, yz, lambda i, j, w, h: golge(MOR_A, 1.0) if (j == h - 1 and i % 2 == 0) else None)


def ek_parcalar():
    img = yeni(128, 64)
    # Kukuleta: tepe, yanlar (iç yüz gölge), arka, alın kenarı (altı gölge), kubbe, sarkan uç
    kukuleta_kumas(img, P["kuku_tepe"], 1)
    yuz_boya(img, P["kuku_tepe"], "alt", lambda i, j, w, h: golge(MOR_K, 0.45))
    yuz_boya(img, P["kuku_tepe"], "ust", lambda i, j, w, h: golge(MOR_A if (i * 3 + j) % 7 == 0 else MOR, 1.0 - 0.012 * abs(i - w / 2)))
    kukuleta_kumas(img, P["kuku_yan"], 2, ic=("sol",))
    kukuleta_kumas(img, P["kuku_arka"], 3, ic=("on",))
    kukuleta_kumas(img, P["kuku_kenar"], 4, ic=("arka",), dikis=False)
    yuz_boya(img, P["kuku_kenar"], "on", lambda i, j, w, h: golge(MOR_A, 1.05) if j == 0 else golge(MOR_K, 0.85 if i % 3 else 0.7))
    yuz_boya(img, P["kuku_kenar"], "alt", lambda i, j, w, h: golge(MOR_K, 0.5))
    kukuleta_kumas(img, P["kuku_kubbe"], 5, dikis=False)
    kumas_boya(img, P["kuku_uc"], MOR, tohum=6, kivrim=2, kenar=MOR_K)
    for yz in ("on", "arka"):                                # sivri uç: alt köşeler saydam
        yuz_boya(img, P["kuku_uc"], yz, lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i != w // 2 else None)
    # Ağız örtüsü: gri-mor, yatay kıvrımlar, üst kenar burun üstünde koyu
    kumas_boya(img, P["ortu"], ORTU, tohum=7, kivrim=4, kenar=None)
    yuz_boya(img, P["ortu"], "on", lambda i, j, w, h: golge(ORTU_K, 0.9) if j == 0 else (golge(ORTU, 1.12) if (i + 2 * j) % 5 == 0 else golge(ORTU, 0.96 - 0.06 * j)))
    kumas_boya(img, P["ortu_uc"], ORTU, tohum=8, kivrim=3, kenar=None)
    yuz_boya(img, P["ortu_uc"], "on", lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i in (0, w - 1) else golge(ORTU, 0.92 - 0.08 * j + 0.06 * (i % 2)))
    # Kemer: koyu deri, dikiş; toka demir
    metal_boya(img, P["kemer"], DERI, tohum=9, parlama=0.08, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(DERI_A, 1.1) if j == 0 and i % 2 == 0 else None)
    metal_boya(img, P["toka"], DEMIR, tohum=10, parlama=0.3)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(DEMIR_K, 0.7) if (i, j) == (1, 1) else None)
    # Peştamallar: mor, koyu deri alt kenar, ortada koyu dikiş
    for ad, tohum, dis in (("etek", 11, "on"), ("etek_arka", 12, "arka")):
        kumas_boya(img, P[ad], MOR, tohum=tohum, kivrim=2, kenar=DERI, ust_kenar=MOR_K)
        yuz_boya(img, P[ad], dis, lambda i, j, w, h: golge(MOR_K, 0.9) if i == w // 2 and 0 < j < h - 2 and j % 2 == 0 else None)
    # Omuzluk: demir, perçinli; lam koyu demir
    metal_boya(img, P["omuz"], DEMIR, tohum=13, parlama=0.22, percin=DEMIR_K)
    for yz in ("on", "arka", "sag", "sol"):                  # aşınma çizikleri
        yuz_boya(img, P["omuz"], yz, lambda i, j, w, h: golge(DEMIR_K, 0.9) if (i * 5 + j * 3) % 11 == 0 and 0 < j < h - 1 else None)
    metal_boya(img, P["lam1"], DEMIR_K, tohum=14, parlama=0.16, alt_kenar=0.5)
    # Kol / bacak zırhı: demir + deri bağ
    metal_boya(img, P["dirsek"], DEMIR, tohum=15, parlama=0.2, percin=DEMIR_K)
    metal_boya(img, P["bilek"], DERI, tohum=16, parlama=0.1, trim=DEMIR)
    metal_boya(img, P["dizlik"], DEMIR, tohum=17, parlama=0.25)
    metal_boya(img, P["uyluk"], DEMIR_K, tohum=18, parlama=0.18, trim=DEMIR)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, P["uyluk"], yz, lambda i, j, w, h: golge(DERI, 1.0) if j == 1 else None)
    kaydet(img, "fener_ustasi")


# --- Fener ---------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (dip altta, fener +Y, sap ekseni x = z = 8)
FENER = [
    ("sap", 7, -12, 7, 2, 28, 2, 0, 0),
    ("dip", 6.5, -14, 6.5, 3, 2, 3, 8, 0),
    ("halka1", 6.5, 3, 6.5, 3, 1, 3, 8, 6),
    ("halka2", 6.5, 13, 6.5, 3, 1, 3, 8, 6),
    ("taban", 5.5, 16, 5.5, 5, 1, 5, 20, 0),
    ("isik", 6.5, 17, 6.5, 3, 4, 3, 20, 6),
    ("cubuk1", 5.5, 17, 5.5, 1, 4, 1, 40, 0),
    ("cubuk2", 9.5, 17, 5.5, 1, 4, 1, 40, 0),
    ("cubuk3", 5.5, 17, 9.5, 1, 4, 1, 40, 0),
    ("cubuk4", 9.5, 17, 9.5, 1, 4, 1, 40, 0),
    ("cati", 5, 21, 5, 6, 1, 6, 0, 32),
    ("cati2", 6.5, 22, 6.5, 3, 1, 3, 32, 6),
    ("tepe_halka", 7.5, 23, 7.5, 1, 2, 1, 44, 0),
]


def _f(ad):
    for k in FENER:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _fyer(ad):
    _, x, y, z, w, h, d, u, v = _f(ad)
    return (u, v, w, h, d)


def fener():
    doku = yeni(64, 64)
    r = random.Random(41)
    # Sap: demir, ışık tarafı açık, aralıklı perçin; tutuşta (alt kısım) koyu deri sargı
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_fyer("sap"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                alt = y1 - 1 - y
                if 6 <= alt <= 15:
                    c = golge(DERI_A if (alt + x - x0) % 2 else DERI, 1.0)
                else:
                    c = golge(DEMIR, (1.15 if x == x0 else 0.9) * YAN_ISIK[yz] * (1 + r.uniform(-0.04, 0.04)))
                    if alt % 7 == 3 and x == x0:
                        c = golge(DEMIR, 1.35)                   # perçin parlaması
                doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_fyer("sap"), yz), golge(DEMIR_K, 1.0))
    for ad in ("dip", "halka1", "taban", "cati", "cati2"):
        metal_kutu(doku, _fyer(ad), DEMIR_K if ad in ("dip", "cati") else DEMIR, r, isik=1.1, parlama=0.22)
    metal_kutu(doku, _fyer("cubuk1"), (54, 54, 66), r, isik=1.0, parlama=0.18)
    metal_kutu(doku, _fyer("tepe_halka"), DEMIR, r, isik=1.15, parlama=0.25)
    # Taban ve çatı altı: ışığın vurduğu sarımsı kenar
    boya(doku, yuz(*_fyer("taban"), "ust"), karistir(DEMIR, SARI, 0.35))
    boya(doku, yuz(*_fyer("cati"), "alt"), karistir(DEMIR_K, SARI, 0.4))
    # Işık: ortası beyaz-sarı, kenarlara doğru sarı, köşeleri turuncumsu; dikey cam çizgileri
    u, v, w, h, d = _fyer("isik")
    for yz in YUZLER:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fw, fh = x1 - x0, y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                dx, dy = (x - x0 + 0.5) / fw - 0.5, (y - y0 + 0.5) / fh - 0.5
                m = min(1.0, (abs(dx) + abs(dy)) * 1.4)
                c = karistir(ISIK, SARI, m)
                if yz in ("ust", "alt"):
                    c = karistir(ISIK, SARI, 0.3)
                doku.putpixel((x, y), c)
    kutular = [k[1:] for k in FENER]
    silah("fener_ustasi", kutular, doku, tutus=TUTUS)


# Tutuş: el sapın sarımında (y ≈ 0 → translation 5,5). Birinci şahısta fener sağ altta, kafes sol üste yatık.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    ek_parcalar()
    fener()

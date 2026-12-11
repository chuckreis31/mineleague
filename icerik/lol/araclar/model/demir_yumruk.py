"""Demir Yumruk: iri çelik eldivenli dövüşçünün ek parçaları (client/model/sampiyon/DemirYumrukModeli, 128x64). Silah
eşyası yok: iki eldiven kola bağlı silahtır. Renkler skinle aynı aile (araclar/skin/demir_yumruk.py): pembe saç, koyu
kırmızı deri, çelik, pembe enerji.

Tasarım (özgün): önkolu dirsekten yumruğa saran köşeli çelik eldiven (üstte perçinli bant, yan yüzlerde panel çizgileri,
dış yüzde pembe parlayan enerji çekirdeği yuvası), altta dört parmak boğumlu kalın plaka, kolun arkasında koyu piston
borusu (halka çizgili); sağ omuzda tek lamlı çelik plaka; başta pembe saç kabuğu, yana taranmış kakül ve alna düşen
perçem; deri kemer + çelik toka; çelik dizlik.
"""
from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
CELIK = (150, 162, 180)
CELIK_K = (74, 82, 98)
CELIK_A = (212, 220, 232)
PEMBE = (255, 79, 160)
PEMBE_A = (255, 184, 220)
PEMBE_K = (160, 32, 94)
SAC = (255, 90, 168)
SAC_K = (176, 42, 108)
DERI = (106, 26, 36)
DERI_K = (62, 12, 20)
BORU = (58, 60, 70)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "eldiven": (0, 0, 7, 8, 7),
    "bogum": (0, 16, 6, 2, 6),
    "piston": (28, 0, 3, 6, 2),
    "cekirdek": (28, 16, 1, 3, 3),
    "sac": (0, 26, 9, 2, 9),
    "kakul": (40, 28, 5, 2, 1),
    "percem": (56, 28, 3, 3, 1),
    **{k: v for k, v in omuzluk_yerleri(40, 0).items() if k in ("omuz", "lam1")},
    **kemer_yerleri(0, 40),
    "dizlik": bacak_zirhi_yerleri(80, 34)["dizlik"],
}
P = PARCALAR
YANLAR = ("on", "arka", "sag", "sol")


def zirh():
    img = yeni(128, 64)
    # Eldiven gövdesi: çelik, üst bantta perçin, yanlarda dikey panel çizgisi, alt kenar koyu
    metal_boya(img, P["eldiven"], CELIK, tohum=1, parlama=0.22, alt_kenar=0.6, percin=CELIK_A)
    for yz in YANLAR:
        yuz_boya(img, P["eldiven"], yz, lambda i, j, w, h: (golge(CELIK_K, 0.9) if i in (2, 4) and 2 <= j <= h - 2 else
                                                          golge(CELIK_A, 1.0) if j == 0 else None))
    # dış yüzde (sağ kol için "sag" yüz, aynada da dış kalır) çekirdeğin oturduğu koyu yuva
    yuz_boya(img, P["eldiven"], "sag", lambda i, j, w, h: golge(PEMBE_K, 0.8) if 2 <= i <= 4 and 3 <= j <= 6 else None)
    # Parmak boğumu plakası: dört boğum (açık-koyu dönüşümlü), ön yüz parlak
    metal_boya(img, P["bogum"], CELIK, tohum=2, parlama=0.3, alt_kenar=0.5)
    for yz in YANLAR:
        yuz_boya(img, P["bogum"], yz, lambda i, j, w, h: golge(CELIK_K, 0.8) if i % 3 == 2 else golge(CELIK_A, 1.0) if j == 0 else None)
    yuz_boya(img, P["bogum"], "alt", lambda i, j, w, h: golge(CELIK_K, 0.8) if i % 3 == 2 else golge(CELIK, 0.95 if j in (0, h - 1) else 1.1))
    # Piston borusu: koyu metal, halka çizgileri
    metal_boya(img, P["piston"], BORU, tohum=3, parlama=0.12, alt_kenar=0.6)
    for yz in YANLAR:
        yuz_boya(img, P["piston"], yz, lambda i, j, w, h: golge(CELIK, 0.9) if j % 2 == 0 else None)
    # Enerji çekirdeği: parlak pembe, ortası açık
    for yz in YANLAR + ("ust", "alt"):
        yuz_boya(img, P["cekirdek"], yz, lambda i, j, w, h: PEMBE_A + (255,) if (j == 1 and 0 < i < w - 1) or w == 1 and j == 1 else PEMBE + (255,))
    # Saç kabuğu, kakül, perçem: pembe lifler
    sac_boya(img, P["sac"], SAC, SAC_K, tohum=4)
    boya(img, yuz(*P["sac"], "ust"), golge(SAC, 1.0))
    yuz_boya(img, P["sac"], "ust", lambda i, j, w, h: golge(SAC_K, 0.95) if (i + j) % 4 == 0 else None)
    sac_boya(img, P["kakul"], SAC, SAC_K, tohum=5)
    sac_boya(img, P["percem"], SAC, SAC_K, tohum=6)
    yuz_boya(img, P["percem"], "on", lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i != 1 else None)
    # Omuz plakası: çelik, kenar şeridi pembe
    metal_boya(img, P["omuz"], CELIK, tohum=7, parlama=0.2, alt_kenar=0.55, percin=CELIK_A)
    for yz in YANLAR:
        yuz_boya(img, P["omuz"], yz, lambda i, j, w, h: golge(PEMBE, 0.9) if j == h - 1 else None)
    metal_boya(img, P["lam1"], CELIK, tohum=8, parlama=0.15, alt_kenar=0.5)
    # Kemer: koyu kırmızı deri, toka çelik
    metal_boya(img, P["kemer"], DERI, tohum=9, parlama=0.05, alt_kenar=0.7)
    for yz in YANLAR:
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(DERI_K, 0.9) if i % 3 == 0 else None)
    metal_boya(img, P["toka"], CELIK, tohum=10, parlama=0.3, alt_kenar=0.6)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(PEMBE, 1.0) if (i, j) == (1, 1) else None)
    # Dizlik: çelik
    metal_boya(img, P["dizlik"], CELIK, tohum=11, parlama=0.25, alt_kenar=0.55)
    kaydet(img, "demir_yumruk")


def uret():
    zirh()

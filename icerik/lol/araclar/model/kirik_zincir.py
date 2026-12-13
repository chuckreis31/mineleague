"""Sylas: isyancı büyücünün ek parçaları (client/model/sampiyon/KirikZincirModeli, 128x64). Silah yok. Renkler skinle
aynı aile (araclar/skin/kirik_zincir.py): koyu kahve saç, kara demir prangalar, buz mavisi petrisit, eskimiş deri.

Tasarım (özgün): dağınık koyu kahve saç (tepede açık tutamlar, ensede uzun tutam); bileklerde iri kara demir pranga
(perçinli kenar, önde buz mavisi parlayan petrisit taş, iç yüzü pas); prangadan sarkan üç halkalı zincir (son halka kırık,
kırık ucu mavi parlar); sağ omuzdan sol kalçaya kahve deri kayış (dikişli, ortada demir halka); tokalı kahve deri kemer;
sol omuzda kaba lacivert-gri yün yığını (yırtık saçaklı alt kenar).
"""
from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
SAC = (58, 42, 34)
SAC_K = (33, 23, 15)
DEMIR = (64, 70, 80)
DEMIR_K = (30, 34, 40)
PAS = (110, 66, 40)
PETRISIT = (111, 200, 255)
PETRISIT_A = (207, 239, 255)
DERI = (110, 74, 46)
DERI_K = (66, 42, 24)
YUN = (70, 80, 100)
YUN_K = (40, 46, 60)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "sac_tepe": (0, 0, 9, 2, 9),
    "sac_arka": (36, 0, 9, 6, 2),
    **kurk_omuzluk_yerleri(58, 0),
    "kayis": (0, 12, 2, 12, 5),
    **kemer_yerleri(16, 12),
    "pranga": (52, 12, 6, 3, 6),
    "halka_a": (76, 12, 1, 2, 2),
    "halka_b": (82, 12, 2, 2, 1),
    "kirik_uc": (88, 12, 1, 1, 2),
}
P = PARCALAR
YANLAR = ("on", "arka", "sag", "sol")


def deri_boya(img, yer, renk, koyu, tohum=0):
    """Eskimiş deri: hafif lekeli, kenar satır / sütunlarında koyu dikiş."""
    import random
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                c = golge(renk, isik_ * (1 + r.uniform(-0.07, 0.07)))
                if (x1 - x0) > 2 and x in (x0, x1 - 1) and (y - y0) % 2 == 0:
                    c = golge(koyu, isik_)
                img.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(img, yuz(u, v, w, h, d, yz), golge(koyu, 0.9))


def zirh():
    img = yeni(128, 64)
    # Saç: koyu kahve lifler
    sac_boya(img, P["sac_tepe"], SAC, SAC_K, tohum=1)
    sac_boya(img, P["sac_arka"], SAC, SAC_K, tohum=2)
    yuz_boya(img, P["sac_tepe"], "ust", lambda i, j, w, h: golge(SAC, 1.35) if (i * 3 + j * 2) % 5 == 0 else golge(SAC, 1.0))
    for yz in YANLAR:
        yuz_boya(img, P["sac_arka"], yz, lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 3 == 1 else None)  # uçları dağınık
    # Yün yığını: lacivert-gri kaba yün, alt kenar yırtık saçak
    kurk_boya(img, P["kurk_omuz"], YUN, tohum=3, uc_saydam=True, uc_renk=(110, 122, 146))
    kurk_boya(img, P["kurk_omuz2"], YUN_K, tohum=4, uc_saydam=True)
    # Kayış: kahve deri, dikişli; önde ortada demir halka
    deri_boya(img, P["kayis"], DERI, DERI_K, tohum=5)
    for yz in ("on", "arka"):
        yuz_boya(img, P["kayis"], yz, lambda i, j, w, h: golge(DEMIR, 1.2) if j in (5, 6) else None)
    # Kemer + toka
    deri_boya(img, P["kemer"], DERI, DERI_K, tohum=6)
    metal_boya(img, P["toka"], DEMIR, tohum=7, parlama=0.3, alt_kenar=0.6)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(DEMIR_K, 0.8) if (i, j) == (1, 1) else None)
    # Pranga: kara demir, perçinli üst-alt kenar, önde petrisit taş; üst/alt yüz iç kısmı pas
    metal_boya(img, P["pranga"], DEMIR, tohum=8, parlama=0.2, alt_kenar=0.55)
    for yz in YANLAR:
        yuz_boya(img, P["pranga"], yz, lambda i, j, w, h: golge(DEMIR_K, 0.9) if j != 1 and i % 2 == 0 else None)
    yuz_boya(img, P["pranga"], "on", lambda i, j, w, h: (PETRISIT_A if i in (2, 3) and j == 1 else
                                                         golge(PETRISIT, 0.9) if i in (1, 4) and j == 1 else None))
    yuz_boya(img, P["pranga"], "arka", lambda i, j, w, h: golge(PETRISIT, 0.8) if i in (2, 3) and j == 1 else None)
    for yz in ("ust", "alt"):
        yuz_boya(img, P["pranga"], yz, lambda i, j, w, h: golge(PAS, 0.8) if 1 <= i <= w - 2 and 1 <= j <= h - 2 else golge(DEMIR_K, 1.0))
    # Zincir halkaları: koyu demir, ortası boş görünsün diye iç pikseller koyu; kırık uç mavi parlar
    metal_boya(img, P["halka_a"], DEMIR, tohum=9, parlama=0.25, alt_kenar=0.6)
    metal_boya(img, P["halka_b"], DEMIR, tohum=10, parlama=0.25, alt_kenar=0.6)
    for yz in ("sag", "sol"):
        yuz_boya(img, P["halka_a"], yz, lambda i, j, w, h: golge(DEMIR_K, 0.6) if (i + j) % 2 == 1 else None)
    for yz in ("on", "arka"):
        yuz_boya(img, P["halka_b"], yz, lambda i, j, w, h: golge(DEMIR_K, 0.6) if (i + j) % 2 == 1 else None)
    metal_boya(img, P["kirik_uc"], PETRISIT, tohum=11, parlama=0.4, alt_kenar=0.8)
    kaydet(img, "kirik_zincir")


def uret():
    zirh()

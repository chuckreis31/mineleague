"""Koca Yürek: iri yürekli kuzey köylüsünün ek parçaları (client/model/sampiyon/KocaYurekModeli, 128x64) ve elde kapı kalkan
(silah("koca_yurek")). Renkler skinle aynı aile (araclar/skin/koca_yurek.py): pembe ten, kar beyazı kıl, mavi yün, ceviz
kahvesi deri, gri-kahve kürk, meşe kapı + demir bant.

Tasarım (özgün): kel tepe, iki yana taşıp uçları sarkan dev beyaz bıyık, gür beyaz kaşlar, ensede uzun beyaz örgü (deri bağ,
püskül); boynun çevresinde kalın kürk yaka, omuzlarda kürk yığını; mavi yün gömlek, öne taşan göbek, çapraz deri kayış ve
pirinç tokalı geniş deri kemer; kollarda kürk manşet ve kocaman deri eldivenler; ayaklarda kürk çizme, kalın taban.
Kalkan: eski bir kale kapısı: dikey meşe tahtalar, iki demir bant + perçinler, ortada yuvarlak demir kabara, arkada tutamak.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
KIL = (238, 240, 244)
KIL_K = (176, 182, 196)
YUN = (82, 124, 178)
YUN_K = (52, 82, 128)
DERI = (122, 80, 48)
DERI_K = (78, 50, 30)
KURK = (150, 132, 112)
KURK_A = (206, 196, 180)
PIRINC = (214, 170, 80)
MESE = (128, 86, 50)
MESE_K = (88, 58, 34)
DEMIR = (112, 118, 128)
DEMIR_K = (66, 70, 80)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "biyik_orta": (0, 0, 7, 2, 1),
    "biyik_kanat": (16, 0, 4, 2, 1),       # yana taşan kanat (ayna)
    "biyik_uc": (26, 0, 2, 3, 1),          # sarkan uç (ayna)
    "kas": (32, 0, 3, 1, 1),               # gür kaş (ayna)
    "orgu": (40, 0, 2, 3, 2),              # örgü boğumu (üç boğum aynı yeri paylaşır)
    "orgu_bag": (48, 0, 3, 1, 3),
    "orgu_puskul": (60, 0, 2, 2, 2),
    "yaka": (0, 8, 12, 3, 7),
    "gomlek": (38, 8, 9, 8, 5),
    "gobek": (66, 8, 7, 5, 1),
    "kayis": (82, 8, 2, 14, 1),
    "kemer": (88, 8, 9, 2, 6),
    "toka": (118, 8, 3, 3, 1),
    **kurk_omuzluk_yerleri(0, 24),         # kurk_omuz (0, 24), kurk_omuz2 (32, 24)
    "eldiven": (60, 24, 6, 5, 6),
    "manset": (84, 24, 5, 2, 5),
    "cizme": (0, 36, 5, 4, 5),
    "taban": (20, 36, 5, 1, 6),
}
P = PARCALAR


def zirh():
    img = yeni(128, 64)
    # Bıyık: kar beyazı kıl lifleri, alt kenarı gri; uçlar aşağı süzülür
    for ad, t in (("biyik_orta", 1), ("biyik_kanat", 2), ("biyik_uc", 3)):
        sac_boya(img, P[ad], KIL, KIL_K, tohum=t)
    for ad in ("biyik_orta", "biyik_kanat"):
        yuz_boya(img, P[ad], "on", lambda i, j, w, h: golge(KIL, 1.12) if j == 0 and i % 2 == 0 else None)
    sac_boya(img, P["kas"], KIL, KIL_K, tohum=4)
    # Örgü: beyaz saç, balıksırtı (çapraz koyu çizgi); bağ deri; püskül beyaz
    sac_boya(img, P["orgu"], KIL, KIL_K, tohum=5)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["orgu"], yz, lambda i, j, w, h: golge(KIL_K, 0.95) if (i + j) % 2 == 0 else golge(KIL, 1.05))
    metal_boya(img, P["orgu_bag"], DERI, tohum=6, parlama=0.06, alt_kenar=0.6)
    sac_boya(img, P["orgu_puskul"], KIL, KIL_K, tohum=7)
    # Kürk yaka ve omuz yığını: gri-kahve, uçlar açık
    kurk_boya(img, P["yaka"], KURK, tohum=8, alt_koyu=0.3, uc_renk=KURK_A)
    kurk_boya(img, P["kurk_omuz"], KURK, tohum=9, alt_koyu=0.32, uc_renk=KURK_A)
    kurk_boya(img, P["kurk_omuz2"], KURK, tohum=10, alt_koyu=0.35, uc_saydam=True, uc_renk=KURK_A)
    # Gömlek: mavi yün (kıvrım), önde düğmeli pat, yakada açık şerit
    kumas_boya(img, P["gomlek"], YUN, tohum=11, kivrim=3, kenar=None, ust_kenar=YUN_K)
    yuz_boya(img, P["gomlek"], "on", lambda i, j, w, h: (golge(YUN_K, 0.9) if i == 4 else (golge(KIL, 0.9) if i == 4 and j % 2 else None)))
    yuz_boya(img, P["gomlek"], "on", lambda i, j, w, h: golge((230, 214, 170), 1.0) if i == 4 and j % 3 == 1 else None)
    # Göbek: mavi yün, önde gerilen kumaş (açık orta, koyu kenar) ve tek düğme
    kumas_boya(img, P["gobek"], YUN, tohum=12, kivrim=4, kenar=None)
    yuz_boya(img, P["gobek"], "on", lambda i, j, w, h: golge(YUN, 1.12 - 0.1 * abs(i - 3) / 3 - 0.06 * j) if 0 < i < w - 1 else golge(YUN_K, 0.95))
    yuz_boya(img, P["gobek"], "on", lambda i, j, w, h: golge((230, 214, 170), 1.0) if i == 3 and j == 2 else None)
    # Çapraz kayış: deri, dikişli; kemer: geniş deri, pirinç toka
    metal_boya(img, P["kayis"], DERI, tohum=13, parlama=0.06, alt_kenar=0.7)
    yuz_boya(img, P["kayis"], "on", lambda i, j, w, h: golge(DERI, 1.08 if i == 0 else 0.9) if j % 4 else golge(PIRINC, 0.95))
    metal_boya(img, P["kemer"], DERI, tohum=14, parlama=0.06, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge((210, 190, 150), 0.9) if j == 0 and i % 2 == 0 else None)
    metal_boya(img, P["toka"], PIRINC, tohum=15, parlama=0.35)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(DERI_K, 0.8) if (i, j) == (1, 1) else None)
    # Eldiven: kalın deri, parmak çizgileri, avuç koyu; manşet kürk
    metal_boya(img, P["eldiven"], DERI, tohum=16, parlama=0.1, alt_kenar=0.55)
    for yz in ("on", "sag", "sol", "arka"):
        yuz_boya(img, P["eldiven"], yz, lambda i, j, w, h: golge(DERI_K, 0.85) if (j >= 2 and i % 2 == 1 and yz == "on") or (j == 1 and yz != "arka") else None)
    yuz_boya(img, P["eldiven"], "alt", lambda i, j, w, h: golge(DERI_K, 0.7))
    kurk_boya(img, P["manset"], KURK, tohum=17, alt_koyu=0.3, uc_renk=KURK_A)
    # Çizme: kürk (beyazımsı uçlar), taban koyu deri
    kurk_boya(img, P["cizme"], KURK, tohum=18, alt_koyu=0.4, uc_renk=KURK_A)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["cizme"], yz, lambda i, j, w, h: golge(DERI, 0.9 if i % 2 else 0.75) if j == 2 else None)
    metal_boya(img, P["taban"], DERI_K, tohum=19, parlama=0.04, alt_kenar=0.6)
    kaydet(img, "koca_yurek")


# --- Kapı kalkan ----------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı. Kapı geniş yüzü z boyunca (eşyada −x öne bakar: ön yüz x = 3),
# kalınlık x; el kapının arkasındaki tutamakta (eksen x = z = 8, y ≈ 8).
KALKAN = [
    ("kapi", 3, -3, 0, 2, 22, 16, 0, 0),
    ("bant_ust", 2.5, 14, -0.5, 3, 2, 17, 0, 38),
    ("bant_alt", 2.5, 1, -0.5, 3, 2, 17, 0, 38),
    ("kabara", 2, 5, 5, 1, 6, 6, 36, 0),
    ("tutamak", 5, 6, 7, 3, 4, 2, 50, 0),
]


def _k(ad):
    for k in KALKAN:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _kyer(ad):
    _, x, y, z, w, h, d, u, v = _k(ad)
    return (u, v, w, h, d)


def kalkan():
    doku = yeni(64, 64)
    r = random.Random(41)
    u, v, w, h, d = _kyer("kapi")
    # Kapı: dikey meşe tahtalar (4 piksel), tahta araları koyu, lif çizgileri, alt kenar yıpranmış
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                i, j = x - x0, y - y0
                if yz in ("sag", "sol"):          # geniş yüzler (d = 16 sütun; sag = eşyada −x = ön)
                    tahta = i // 4
                    ara = i % 4 == 0
                    oran = (1.0 + 0.08 * ((tahta * 37) % 3 - 1)) * (1 + 0.06 * math.sin(j * 0.9 + tahta * 2.1 + i * 0.4))
                    c = golge(MESE_K, 0.8) if ara else golge(MESE, oran * (1.0 if yz == "sag" else 0.88))
                    if (i * 7 + j * 3 + tahta) % 11 == 0 and not ara:
                        c = golge(MESE_K, 0.95)
                else:
                    c = golge(MESE, 0.8 + r.uniform(-0.04, 0.04))
                doku.putpixel((x, y), c)
    # Demir bantlar: koyu demir, perçin sırası
    bu, bv, bw, bh, bd = _kyer("bant_ust")
    metal_boya(doku, (bu, bv, bw, bh, bd), DEMIR, tohum=42, parlama=0.15, alt_kenar=0.6)
    for yz in ("sag", "sol"):
        yuz_boya(doku, (bu, bv, bw, bh, bd), yz, lambda i, j, w, h: golge((200, 204, 212), 1.0) if j == 0 and i % 4 == 2 else None)
    # Kabara: yuvarlak demir göbek (ön yüz kenarı koyu, ortada parlak), dışında perçinler
    metal_kutu(doku, _kyer("kabara"), DEMIR, r, isik=1.1, parlama=0.3)

    def kabara(i, j, w, h):
        dx, dy = i - (w - 1) / 2, j - (h - 1) / 2
        rr = math.hypot(dx, dy)
        if rr > 2.9:
            return golge(DEMIR_K, 0.9)
        if rr < 1.0:
            return golge((214, 220, 228), 1.0)
        return golge(DEMIR, 1.15 - 0.15 * rr)
    for yz in ("sag", "sol"):   # kabaranın geniş yüzleri (w = 1, d = 6): sag / sol
        yuz_boya(doku, _kyer("kabara"), yz, kabara)
    metal_kutu(doku, _kyer("tutamak"), DERI, r, isik=1.0, parlama=0.05)
    silah("koca_yurek", [k[1:] for k in KALKAN], doku, tutus=TUTUS)


# Tutuş: TUTUS_DIK temel; el tutamakta (y ≈ 8; ölçülen: el eşya y ≈ 8,5 − translation → 0,5); kapının ön yüzü (eşyada −x) öne bakar.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 0.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 0.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -10], "translation": [3.0, 0.5, 1.13], "scale": [0.38, 0.38, 0.38]},
    "firstperson_lefthand": {"rotation": [0, 70, -10], "translation": [3.0, 0.5, 1.13], "scale": [0.38, 0.38, 0.38]},
}


def uret():
    zirh()
    kalkan()

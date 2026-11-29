"""Ölmez Savaşçı: kuzey savaşçısının ek parçaları (client/model/sampiyon/OlmezSavasciModeli, 128x64) ve elde dev iki elli
kılıç (silah("olmez_savasci")). Renkler skinle aynı aile (araclar/skin/olmez_savasci.py): gri kurt postu, koyu deri, kızıl.

Tasarım (özgün): başta giyilmiş kurt kafası (alnın üstünde öne uzanan burun, iki kulak, sarı cam gözler, alnın üstünde üst
çene dişleri), başın arkasından sırta inen post ve yırtık kenarlı kürk pelerin; iki omuzda iri gri kürk yığını; göğüste
çapraz deri kayış, kemer + kemik toka, önde kürk kenarlı deri peştamal; çıplak kollar, deri bileklik; kürk çizme ağzı.
Kılıç: Kral Muhafızı'nınkinden uzun ve dar, dövme demir (koyu oluk, çentikli ağız), düz kara demir siper, uzun deri
kabza, halka topuz, siperden sarkan kızıl bez.
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
KURK = (140, 134, 122)
KURK_K = (88, 84, 74)
KURK_A = (192, 186, 170)
DERI = (96, 62, 38)
DERI_K = (62, 40, 24)
KEMIK = (226, 214, 186)
GOZ = (255, 206, 64)
KIZIL = (196, 32, 26)
DEMIR = (150, 156, 164)
DEMIR_K = (78, 80, 88)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "kurt_kafa": (0, 0, 9, 4, 9),
    "burun": (36, 0, 4, 3, 4),
    "burun_uc": (52, 0, 2, 1, 1),
    "kulak": (58, 0, 2, 3, 2),
    "ense_post": (66, 0, 8, 7, 1),
    **kemer_yerleri(0, 13),                # kemer, toka (28, 13)
    **pestamal_yerleri(36, 13, 6, 7),
    "kayis": (50, 13, 2, 14, 1),
    **pelerin_yerleri(0, 20, 10, 13),
    "kurk_omuz": (0, 34, 8, 4, 8),
    "kurk_omuz2": (32, 34, 7, 2, 7),
    "bilek": (60, 34, 5, 2, 5),
    "cizme": (80, 34, 5, 2, 5),
}
P = PARCALAR


def deri_boya(img, yer, renk, tohum=0, dikis=None):
    """Deri (kemer, kayış, bileklik): hafif kırışık, alt satır koyu, isteğe bağlı dikiş (üst ve alt satırda kesik çizgi)."""
    metal_boya(img, yer, renk, tohum=tohum, parlama=0.06, alt_kenar=0.65)
    if dikis:
        for yz in ("on", "arka", "sag", "sol"):
            yuz_boya(img, yer, yz, lambda i, j, w, h: golge(dikis, 1.0) if (j in (0, h - 1) and h > 2 and i % 2 == 0) else None)


def zirh():
    img = yeni(128, 64)
    # Kurt kafası: gri kürk başlık; önde sarı göz, burnun iki yanında; alt satırda üst çene dişleri
    kurk_boya(img, P["kurt_kafa"], KURK, uc_renk=KURK_A, tohum=1, alt_koyu=0.2)

    def kafa_on(i, j, w, h):
        if j == h - 1:
            return golge(KEMIK, 1.05) if i % 2 == 0 else golge(KURK_K, 0.6)
        if j == 1 and i in (1, 7):
            return golge(GOZ, 1.1)
        if j == 1 and i in (0, 8):
            return golge(KURK_K, 0.7)
        if j == 2 and i in (1, 7):
            return golge(KURK_K, 0.6)
        return None
    yuz_boya(img, P["kurt_kafa"], "on", kafa_on)
    for yz in ("sag", "sol"):   # yanlarda dişler sürer (ağız köşesi)
        yuz_boya(img, P["kurt_kafa"], yz, lambda i, j, w, h: golge(KEMIK, 1.0) if j == h - 1 and i < 3 and i % 2 == 0 else None)
    yuz_boya(img, P["kurt_kafa"], "ust", lambda i, j, w, h: golge(KURK_K, 0.85) if i == w // 2 else None)  # sırt çizgisi
    # Burun: üstü açık kürk, önde siyah burun ucu (ayrı kutu) ve alt satırda dişler; yanlarda koyu ağız çizgisi
    kurk_boya(img, P["burun"], KURK, uc_renk=KURK_A, tohum=2, alt_koyu=0.15)
    yuz_boya(img, P["burun"], "on", lambda i, j, w, h: (golge(KEMIK, 1.05) if i % 2 == 0 else golge(KURK_K, 0.5)) if j == h - 1 else None)
    for yz in ("sag", "sol"):
        yuz_boya(img, P["burun"], yz, lambda i, j, w, h: golge(KURK_K, 0.55) if j == h - 1 else (golge(KEMIK, 1.0) if j == h - 2 and i % 2 == 1 else None))
    boya(img, yuz(*P["burun_uc"], "on"), (30, 26, 28))
    for yz in ("ust", "alt", "sag", "sol", "arka"):
        boya(img, yuz(*P["burun_uc"], yz), (46, 40, 40))
    # Kulaklar: dış kürk, ön yüz içi pembe-koyu
    kurk_boya(img, P["kulak"], KURK, uc_renk=KURK_A, tohum=3)
    yuz_boya(img, P["kulak"], "on", lambda i, j, w, h: golge((120, 80, 76), 0.9) if j > 0 else None)
    # Enseden sırta inen post
    kurk_boya(img, P["ense_post"], KURK, uc_renk=KURK_A, tohum=4, uc_saydam=True, uzun=1.6)
    # Kemer: koyu deri + kemik toka (diş biçimli)
    deri_boya(img, P["kemer"], DERI_K, tohum=5, dikis=DERI)
    metal_boya(img, P["toka"], KEMIK, tohum=6, parlama=0.15, alt_kenar=0.75)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(KURK_K, 0.6) if j == 1 and i == 1 else None)
    # Peştamal: deri, altta kürk saçak
    deri_boya(img, P["etek"], DERI, tohum=7, dikis=DERI_K)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["etek"], yz, lambda i, j, w, h: (golge(KURK_A if i % 2 else KURK, 1.0) if j >= h - 2 else None))
        yuz_boya(img, P["etek"], yz, lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 3 == 2 else None)
    # Göğüste çapraz kayış: koyu deri, kemik perçinler
    deri_boya(img, P["kayis"], DERI_K, tohum=8)
    yuz_boya(img, P["kayis"], "on", lambda i, j, w, h: golge(KEMIK, 1.0) if j % 4 == 2 and i == 0 else None)
    # Kürk pelerin: dış (arka) gri kürk, iç (ön) deri tarafı; yırtık alt kenar
    kurk_boya(img, P["pelerin"], KURK, uc_renk=KURK_A, tohum=9, uc_saydam=True, uzun=1.8)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(DERI, 0.8 + 0.1 * math.sin(i * 1.3 + j * 0.4)) if j < h - 1 else None)
    for yz in ("on", "arka"):
        yuz_boya(img, P["pelerin"], yz, lambda i, j, w, h: (0, 0, 0, 0) if (j == h - 1 and i % 3 != 1) or (j == h - 2 and i % 4 == 0) else None)
    # Omuz kürkü: iri yığın + alttaki tutam
    kurk_boya(img, P["kurk_omuz"], KURK, uc_renk=KURK_A, tohum=10, alt_koyu=0.35)
    kurk_boya(img, P["kurk_omuz2"], KURK, uc_renk=KURK_A, tohum=11, uc_saydam=True, alt_koyu=0.4)
    # Bileklik: deri, kızıl bağ
    deri_boya(img, P["bilek"], DERI, tohum=12)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["bilek"], yz, lambda i, j, w, h: golge(KIZIL, 0.9) if j == 1 and i % 2 == 0 else None)
    # Çizme ağzı: kürk
    kurk_boya(img, P["cizme"], KURK, uc_renk=KURK_A, tohum=13, alt_koyu=0.25)
    kaydet(img, "olmez_savasci")


# --- Kılıç ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dikey (kabza altta, uç +Y, eksen x = z = 8)
KILIC = [
    ("namlu", 6, 5, 7.5, 4, 22, 1, 0, 0),
    ("oluk", 7.5, 6, 7, 1, 18, 2, 10, 0),
    ("uc1", 6.5, 27, 7.5, 3, 2, 1, 16, 0),
    ("uc2", 7.5, 29, 7.5, 1, 2, 1, 16, 3),
    ("siper", 3, 3, 7, 10, 2, 2, 0, 24),
    ("siper_orta", 6.5, 2.5, 6.5, 3, 3, 3, 24, 24),
    ("kabza", 7, -6, 7, 2, 9, 2, 0, 28),
    ("topuz", 6.5, -9, 6.5, 3, 3, 3, 8, 28),
    ("bez", 10, -2, 7.5, 1, 5, 1, 20, 28),
    ("bez2", 11, -1, 7.5, 1, 4, 1, 24, 30),
]


def _k(ad):
    for k in KILIC:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _kyer(ad):
    _, x, y, z, w, h, d, u, v = _k(ad)
    return (u, v, w, h, d)


def _kyuz(ad, yz):
    return yuz(*_kyer(ad), yz)


def kilic():
    doku = yeni(64, 64)
    r = random.Random(31)
    PARLAK = (226, 232, 238)
    # Namlu (4x22x1): dövme demir; ortası koyu (oluk ayrı kutuda), kenar sütunları parlak ağız, ağızda çentikler,
    # dövme lekeleri (rastgele koyu benek), uca doğru aydınlanma
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _kyuz("namlu", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                i = x - x0
                t = (y - y0) / (y1 - y0 - 1)          # 0 uç, 1 siper
                ton = {0: 1.2, 1: 0.95, 2: 0.95, 3: 1.2}[i]
                oran = ton * (1.0 + 0.1 * (1 - t)) * (1 + r.uniform(-0.05, 0.05))
                if r.random() < 0.06:
                    oran *= 0.82
                c = golge(DEMIR, oran)
                if i in (0, 3) and (y - y0) % 7 == 3:   # ağızda çentik
                    c = golge(DEMIR_K, 0.9)
                doku.putpixel((x, y), c)
    for yz in ("sag", "sol"):
        x0, y0, x1, y1 = _kyuz("namlu", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                doku.putpixel((x, y), golge(PARLAK, 0.92 - 0.1 * (y - y0) / (y1 - y0)))
    for yz in ("ust", "alt"):
        boya(doku, _kyuz("namlu", yz), DEMIR)
    # Oluk (namlunun ortasında kabartma sırt): koyu, kızıl dövme çizgisi
    metal_kutu(doku, _kyer("oluk"), DEMIR_K, r, isik=1.1)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _kyuz("oluk", yz)
        for y in range(y0, y1):
            doku.putpixel((x0, y), golge(DEMIR_K, 0.75) if (y - y0) % 5 else golge(KIZIL, 0.75))
    for ad in ("uc1", "uc2"):
        metal_kutu(doku, _kyer(ad), DEMIR, r, isik=1.15)
        for yz in ("on", "arka"):
            x0, y0, x1, y1 = _kyuz(ad, yz)
            for y in range(y0, y1):
                doku.putpixel((x0, y), golge(PARLAK, 1.0))
                doku.putpixel((x1 - 1, y), golge(PARLAK, 1.0))
    # Siper: düz kara demir çubuk, ortası kalın; perçin
    metal_kutu(doku, _kyer("siper"), DEMIR_K, r, isik=1.15, parlama=0.18)
    metal_kutu(doku, _kyer("siper_orta"), DEMIR_K, r, isik=1.25, parlama=0.22)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _kyuz("siper_orta", yz)
        doku.putpixel((x0 + 1, y0 + 1), golge(DEMIR, 1.2))
    # Kabza: koyu deri sarım, çapraz kayış çizgisi
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _kyuz("kabza", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                sarim = (y - y0 + (x - x0)) % 3 == 0
                doku.putpixel((x, y), golge(DERI_K, 0.8) if sarim else golge(DERI, 1.05 - 0.15 * ((x - x0) % 2)))
    for yz in ("ust", "alt"):
        boya(doku, _kyuz("kabza", yz), DERI_K)
    # Topuz: kara demir halka
    metal_kutu(doku, _kyer("topuz"), DEMIR_K, r, isik=1.2, parlama=0.2)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _kyuz("topuz", yz)
        doku.putpixel((x0 + 1, y0 + 1), golge(DEMIR_K, 0.5))
    # Kızıl bez: siperden sarkan iki şerit
    for ad in ("bez", "bez2"):
        metal_kutu(doku, _kyer(ad), KIZIL, r, isik=1.0, parlama=0.05)
    kutular = [k[1:] for k in KILIC]
    silah("olmez_savasci", kutular, doku, tutus=TUTUS)


# Tutuş: TUTUS_DIK temel; ana el kabzanın üstünde (siperin altı, y ≈ 1,5 → translation 7). Birinci şahısta ekranın sağ altında.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 7.0, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 7.0, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.4, 2.4, 1.13], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.4, 2.4, 1.13], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    zirh()
    kilic()

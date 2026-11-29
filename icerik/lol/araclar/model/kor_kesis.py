"""Kör Keşiş: dövüşçü keşişin ek parçaları (client/model/sampiyon/KorKesisModeli, 128x64). Silah yok. Renkler skinle aynı
aile (araclar/skin/kor_kesis.py): kızıl göz bağı, turuncu kuşak, ahşap tesbih, keten sargı.

Tasarım (özgün): gözleri örten kızıl bez bağ (kenarlarında koyu dikiş, önde ince altın iplikle işlenmiş tek çizgi), ensede
düğüm ve arkaya sarkan iki uzun kuyruk (uçları yıpranmış saçak); boyundan göğse U çizen iri ahşap boncuklu tesbih, ortada
yeşim taş muska (oyulmuş halka); turuncu kuşak (dokuma çizgili, koyu kenar), sol önde düğüm ve sarkan kuşak ucu (saçaklı);
bilekten yumruğa sarılmış keten bez (kat çizgileri, eklemde aşınmış), baldırda keten dolak (çapraz sarım).
"""
import math
import random

from _doku import *

# --- Renkler --------------------------------------------------------------------------------------------------------
KIZIL = (184, 28, 26)
KIZIL_K = (112, 14, 16)
KIZIL_A = (226, 66, 50)
TURUNCU = (236, 128, 40)
TURUNCU_K = (168, 72, 18)
AHSAP = (138, 88, 48)
AHSAP_K = (84, 50, 26)
AHSAP_A = (186, 130, 76)
YESIM = (86, 170, 120)
YESIM_K = (40, 102, 72)
KETEN = (222, 206, 172)
KETEN_K = (164, 146, 112)
ALTIN = (236, 190, 80)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "bag": (0, 0, 9, 2, 9),
    "dugum": (36, 0, 3, 2, 2),
    "kuyruk": (46, 0, 2, 7, 1),
    "kuyruk_uc": (52, 0, 2, 5, 1),
    "boncuk": (58, 0, 2, 2, 2),
    "muska": (66, 0, 3, 3, 1),
    "kusak": (0, 12, 9, 3, 5),
    "kusak_dugum": (28, 12, 3, 3, 2),
    "kusak_uc": (38, 12, 3, 7, 1),
    "el_sargi": (0, 22, 5, 4, 5),
    "dolak": (20, 22, 5, 5, 5),
}
P = PARCALAR
YANLAR = ("on", "arka", "sag", "sol")


def bez_boya(img, yer, renk, koyu, tohum=0, dikis=True):
    """Bez bağ / kuşak: yatay dokuma çizgileri, kenar satırları koyu (dikiş), yüz ışığı."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                j = y - y0
                oran = isik_ * (1.05 - 0.12 * j / max(1, y1 - y0 - 1)) * (1 + 0.06 * math.sin((x - x0) * 1.9 + j)) * (1 + r.uniform(-0.04, 0.04))
                c = golge(renk, oran)
                if dikis and (y1 - y0) > 2 and j in (0, y1 - y0 - 1):
                    c = golge(koyu, isik_ * (1.0 if (x - x0) % 2 else 0.85))
                img.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(img, yuz(u, v, w, h, d, yz), golge(koyu, 0.95 if yz == "ust" else 0.7))


def sargi_boya(img, yer, tohum=0, capraz=False):
    """Keten sargı: çapraz ya da yatay kat çizgileri, katlar arasında koyu çizgi, aşınmış lekeler."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                i, j = x - x0, y - y0
                faz = (j + (i if capraz else 0) // 2) % 2 if capraz else j % 2
                oran = isik_ * (1.08 if faz == 0 else 0.86) * (1 + r.uniform(-0.05, 0.05))
                c = golge(KETEN, oran)
                if r.random() < 0.08:
                    c = golge(KETEN_K, isik_ * 0.95)
                img.putpixel((x, y), c)
    boya(img, yuz(u, v, w, h, d, "ust"), golge(KETEN, 0.9))
    x0, y0, x1, y1 = yuz(u, v, w, h, d, "alt")
    for x in range(x0, x1):
        for y in range(y0, y1):
            img.putpixel((x, y), golge(KETEN_K, 0.8 + 0.1 * ((x + y) % 2)))


def zirh():
    img = yeni(128, 64)
    # Göz bağı: kızıl bez; önde ince altın iplik çizgisi, kenarlar koyu dikiş
    bez_boya(img, P["bag"], KIZIL, KIZIL_K, tohum=1)
    yuz_boya(img, P["bag"], "on", lambda i, j, w, h: golge(KIZIL_K, 0.95) if j == 1 and i % 2 == 0 else None)
    yuz_boya(img, P["bag"], "arka", lambda i, j, w, h: golge(KIZIL_K, 0.8) if i in (3, 5) else None)   # düğüme giden kıvrımlar
    # Düğüm: kızıl, kıvrım gölgeli
    bez_boya(img, P["dugum"], KIZIL_A, KIZIL_K, tohum=2, dikis=False)
    for yz in ("on", "arka"):
        yuz_boya(img, P["dugum"], yz, lambda i, j, w, h: golge(KIZIL_K, 0.75) if i == 1 else None)
    # Kuyruklar: kızıl bez, aşağı koyulaşır; uçta yıpranmış saçak (alt satırda saydam diş)
    bez_boya(img, P["kuyruk"], KIZIL, KIZIL_K, tohum=3, dikis=False)
    bez_boya(img, P["kuyruk_uc"], KIZIL, KIZIL_K, tohum=4, dikis=False)
    for ad in ("kuyruk", "kuyruk_uc"):
        for yz in ("on", "arka"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge(KIZIL_A, 0.95) if i == 0 else golge(KIZIL_K, 0.85) if i == w - 1 else None)
    for yz in YANLAR:
        yuz_boya(img, P["kuyruk_uc"], yz, lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 2 == 1 else None)
    # Tesbih boncuğu: ahşap, ortası parlak, üst-alt koyu (yuvarlak gibi)
    u, v, w, h, d = P["boncuk"]
    for yz in YANLAR + ("ust", "alt"):
        yuz_boya(img, P["boncuk"], yz, lambda i, j, w, h, yz=yz: golge(AHSAP_A if (i, j) == (0, 0) and yz in ("on", "sag", "ust") else
                                                                       AHSAP if j == 0 or yz == "ust" else AHSAP_K, 1.0))
    # Muska: yeşim, oyulmuş halka (ortası koyu), kenarı ahşap çerçeve
    metal_boya(img, P["muska"], YESIM, tohum=5, parlama=0.3, alt_kenar=0.7)
    yuz_boya(img, P["muska"], "on", lambda i, j, w, h: golge(YESIM_K, 0.8) if (i, j) == (1, 1) else golge((200, 240, 214), 1.0) if (i, j) == (0, 0) else None)
    # Kuşak: turuncu dokuma (iki koyu çizgi), koyu kenar; düğüm ve sarkan uç
    bez_boya(img, P["kusak"], TURUNCU, TURUNCU_K, tohum=6)
    for yz in YANLAR:
        yuz_boya(img, P["kusak"], yz, lambda i, j, w, h: golge(TURUNCU, 1.18) if j == 1 and i % 4 == 0 else None)
    bez_boya(img, P["kusak_dugum"], TURUNCU, TURUNCU_K, tohum=7, dikis=False)
    for yz in ("on", "sag", "sol"):
        yuz_boya(img, P["kusak_dugum"], yz, lambda i, j, w, h: golge(TURUNCU_K, 0.8) if j == 1 and i in (0, w - 1) else None)
    bez_boya(img, P["kusak_uc"], TURUNCU, TURUNCU_K, tohum=8, dikis=False)
    for yz in YANLAR:
        yuz_boya(img, P["kusak_uc"], yz, lambda i, j, w, h: (golge(TURUNCU_K, 0.9) if j == h - 3 else
                                                            (0, 0, 0, 0) if j == h - 1 and i % 2 == 1 else
                                                            golge(TURUNCU, 1.1) if j >= h - 2 else None))
    # Sargılar: el (yatay katlar, eklemde aşınma), baldır (çapraz dolak, üst-alt kenarda bağ ipi)
    sargi_boya(img, P["el_sargi"], tohum=9)
    yuz_boya(img, P["el_sargi"], "on", lambda i, j, w, h: golge(KETEN_K, 0.85) if j == h - 1 and i % 2 == 0 else None)
    sargi_boya(img, P["dolak"], tohum=10, capraz=True)
    for yz in YANLAR:
        yuz_boya(img, P["dolak"], yz, lambda i, j, w, h: golge(AHSAP_K, 0.9) if j in (0, h - 1) and i % 2 == 0 else None)
    kaydet(img, "kor_kesis")


def uret():
    zirh()

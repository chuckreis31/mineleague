"""Tilki Büyücü: ek parçalar (client/model/sampiyon/TilkiBuyucuModeli, 128x64). Silah yok. Renkler skinle aynı aile
(araclar/skin/tilki_buyucu.py): siyah saç, kızıl-pembe giysi, beyaz şerit, kar beyazı kürk, pembe-mavi büyü ışığı.

Tasarım (özgün): sırta inen siyah saç (mavimsi parıltılı lifler), siyah dışlı, içi pembe tüylü sivri tilki kulakları; kızıl
-pembe korse, ortada ve yakada beyaz şeritler, küçük altın düğme; arkada iri fiyonklu beyaz kuşak (pembe kenar); beyaz
kenarlı kısa kızıl-pembe etek; beyaz şeritli çan yenler. Kuyruk: üç boğum + uç tutamı, boyu boyunca akan kar beyazı kürk
tutamları (köke doğru kremsi gölge, uçta en parlak). Küre: içte buz mavisi çekirdek, dışa doğru pembeye dönen, sol üstte
parlama, yüzeyde ince pembe girdap çizgisi.
"""
import math
import random

from _doku import *
from _minik import Tuval

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
SAC = (30, 24, 40)
SAC_A = (78, 72, 110)
SAC_K = (14, 10, 20)
KIZIL = (196, 40, 84)
KIZIL_A = (232, 92, 132)
KIZIL_K = (124, 20, 54)
BEYAZ = (250, 246, 248)
KREM = (222, 210, 214)
PEMBE = (255, 150, 196)
PEMBE_A = (255, 206, 228)
ALTIN = (246, 200, 90)
MAVI = (96, 180, 255)
MAVI_A = (196, 236, 255)
SAYDAM = (0, 0, 0, 0)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "sac_tepe": (0, 0, 9, 1, 9),
    "percem": (36, 0, 1, 8, 3),
    "percem_sol": (44, 0, 1, 8, 3),
    "kulak": (110, 0, 4, 2, 1),
    "kulak_uc": (120, 0, 2, 2, 1),
    "kulak_tepe": (110, 4, 1, 1, 1),
    "sac": (0, 10, 9, 9, 2),
    "sac_uc": (24, 12, 8, 6, 1),
    "korse": (44, 12, 9, 7, 1),
    "kusak": (66, 0, 9, 3, 5),
    "fiyonk": (94, 0, 6, 3, 2),
    **pestamal_yerleri(0, 24, 8, 6),       # etek (önde)
    "etek_arka": (18, 24, 8, 6, 1),
    "yen": (36, 24, 5, 4, 5),
    "kuyruk1": (0, 34, 3, 3, 5),
    "kuyruk2": (16, 34, 5, 5, 7),
    "kuyruk3": (40, 34, 4, 4, 5),
    "kuyruk_uc": (58, 34, 2, 2, 2),
    "kure1": (64, 24, 5, 4, 4),
    "kure2": (82, 24, 4, 5, 4),
    "kure3": (98, 24, 4, 4, 5),
}
P = PARCALAR
# Kuyruk boğumlarının Java addBox köşesi ve kuyruk boyunca konumu (kökten uca 0..1 arası, renk geçişi için)
KUYRUK = {"kuyruk1": ((-1.5, -1.5, 0), 0.0, 0.25), "kuyruk2": ((-2.5, -2.5, 0), 0.25, 0.65),
          "kuyruk3": ((-2, -2, 0), 0.65, 0.9), "kuyruk_uc": ((-1, -1, 0), 0.9, 1.0)}


def sac_lifli(img, yer, renk, acik, koyu, tohum, uc_koyu=0.16, dalga=0.35):
    """Uzun saç: aşağı akan dalgalı lifler (açık parıltı / koyu aralık), aşağı doğru hafif koyulaşma; üst yüz açık, alt koyu."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, y1 - y0 - 1)
                lif = math.sin((x - x0) * 2.1 + (y - y0) * dalga + tohum)
                c = acik if lif > 0.62 else (koyu if lif < -0.7 else renk)
                img.putpixel((x, y), golge(c, isik_ * (1.08 - uc_koyu * t) * (1 + r.uniform(-0.04, 0.04))))
    for yz in ("ust", "alt"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                img.putpixel((x, y), golge(acik if yz == "ust" and (x + 2 * y) % 4 == 0 else renk if yz == "ust" else koyu, 1.0))


def kuyruk_boya(t, ad):
    """Kuyruk boğumu (Tuval.kutu3b): kürk tutamları boyunca (z) akar; tutam sırtı açık, aralar kremsi gölge; köke doğru
    hafif koyu, uca doğru en parlak; üst yüz ışıklı, alt yüz gölgeli."""
    u, v, w, h, d = P[ad]
    konum, bas, son = KUYRUK[ad]

    def f(x, y, z, yz):
        L = bas + (son - bas) * (z - konum[2]) / max(0.001, d)           # kuyruk boyunca 0..1
        aci = math.atan2(y - (konum[1] + h / 2), x - (konum[0] + w / 2))
        tutam = math.sin(aci * 5 + L * 9)
        k = 0.25 + 0.55 * L + 0.3 * tutam
        if yz == "ust":
            k += 0.35
        elif yz == "alt":
            k -= 0.5
        c = BEYAZ if tutam > -0.3 else KREM
        if L > 0.93:
            c = BEYAZ
        return ton(c, min(1.5, k) - 0.4)

    t.kutu3b(u, v, w, h, d, konum, f)


def kure_boya_tilki(t):
    """NesneParcalari.kure(5, 4) üç kutusu, merkez (0, 0, 0): buz mavisi çekirdek → pembe kenar, sol üst-önde parlama,
    yüzeyde pembe girdap çizgisi."""
    lx, ly, lz = -0.45, -0.7, -0.55
    ln = math.sqrt(lx * lx + ly * ly + lz * lz)

    def f(x, y, z, yz):
        r = math.sqrt(x * x + y * y + z * z) or 1
        b = (x * lx + y * ly + z * lz) / (r * ln)
        kenar = min(1.0, r / 2.9)
        c = karistir(MAVI_A, MAVI, min(1.0, kenar * 1.2))
        c = karistir(c, PEMBE, max(0.0, kenar - 0.75) * 2.5)
        girdap = math.sin(math.atan2(z, x) * 2 + y * 1.6)
        if girdap > 0.82:
            c = karistir(c, PEMBE_A, 0.7)
        if b > 0.8:
            return (255, 255, 255, 255)
        return ton(c, 0.2 + 0.6 * b)

    t.kutu3b(64, 24, 5, 4, 4, (-2.5, -2, -2), f)
    t.kutu3b(82, 24, 4, 5, 4, (-2, -2.5, -2), f)
    t.kutu3b(98, 24, 4, 4, 5, (-2, -2, -2.5), f)


def ek_parcalar():
    t = Tuval(128, 64, olcek=1)
    img = t.img
    # Saç
    sac_lifli(img, P["sac_tepe"], SAC, SAC_A, SAC_K, 1)
    sac_lifli(img, P["percem"], SAC, SAC_A, SAC_K, 2, uc_koyu=0.22)
    sac_lifli(img, P["percem_sol"], SAC, SAC_A, SAC_K, 3, uc_koyu=0.22)
    sac_lifli(img, P["sac"], SAC, SAC_A, SAC_K, 4, uc_koyu=0.1)
    sac_lifli(img, P["sac_uc"], SAC, SAC_A, SAC_K, 5, uc_koyu=0.25)
    for yz in ("on", "arka"):   # uç boğumunun alt kenarı sivri tutamlar
        x0, y0, x1, y1 = yuz(*P["sac_uc"], yz)
        for x in range(x0, x1):
            if (x - x0) % 3 == 1:
                img.putpixel((x, y1 - 1), SAYDAM)
    # Kulaklar: siyah dış, ön yüzde pembe iç tüy (kenarı siyah); uç siyah, ortası pembe
    for ad in ("kulak", "kulak_uc", "kulak_tepe"):
        sac_lifli(img, P[ad], SAC, SAC_A, SAC_K, 6, uc_koyu=0.0)
    yuz_boya(img, P["kulak"], "on", lambda i, j, w, h: golge(PEMBE, 1.0 - 0.08 * j) if 0 < i < w - 1 else None)
    yuz_boya(img, P["kulak"], "on", lambda i, j, w, h: golge(PEMBE_A, 1.0) if j == 1 and i in (1, 2) else None)
    yuz_boya(img, P["kulak_uc"], "on", lambda i, j, w, h: golge(PEMBE, 0.95) if j == 1 else None)
    # Korse: kızıl-pembe, yakada beyaz V, ortada dikey beyaz şerit + altın düğmeler
    metal_boya(img, P["korse"], KIZIL, tohum=7, parlama=0.12, trim=BEYAZ)

    def korse_on(i, j, w, h):
        orta = (w - 1) / 2
        if j < 3 and abs(abs(i - orta) - (3 - j)) < 0.6:
            return golge(BEYAZ, 1.0)
        if abs(i - orta) < 0.6:
            return golge(ALTIN, 1.1) if j in (3, 5) else golge(BEYAZ, 0.96)
        if abs(i - orta) > 3.2:
            return golge(KIZIL_K, 1.05)
        return None
    yuz_boya(img, P["korse"], "on", korse_on)
    # Kuşak: beyaz, pembe kenar; fiyonk beyaz, pembe çekirdek
    kumas_boya(img, P["kusak"], BEYAZ, tohum=8, kivrim=2, kenar=None, ust_kenar=PEMBE)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kusak"], yz, lambda i, j, w, h: golge(PEMBE, 0.95) if j == h - 1 else None)
    kumas_boya(img, P["fiyonk"], BEYAZ, tohum=9, kivrim=2, kenar=None)
    for yz in ("arka", "on"):
        yuz_boya(img, P["fiyonk"], yz, lambda i, j, w, h: golge(PEMBE, 1.0) if i in (2, 3) else (golge(KREM, 1.0) if j == 1 and i in (0, w - 1) else None))
    # Etekler: kızıl-pembe, beyaz alt kenar
    for ad, tohum in (("etek", 10), ("etek_arka", 11)):
        kumas_boya(img, P[ad], KIZIL, tohum=tohum, kivrim=2, kenar=BEYAZ)
    # Çan yenler: kızıl-pembe, beyaz alt kenar + ortada beyaz şerit
    kumas_boya(img, P["yen"], KIZIL, tohum=12, kivrim=2, kenar=BEYAZ)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["yen"], yz, lambda i, j, w, h: golge(BEYAZ, 0.95) if j == 0 else None)
    # Kuyruk ve küre
    for ad in KUYRUK:
        kuyruk_boya(t, ad)
    kure_boya_tilki(t)
    kaydet(img, "tilki_buyucu")


def uret():
    ek_parcalar()

"""Rüzgar Kılıcı: gezginin ek parçaları (client/model/sampiyon/RuzgarKiliciModeli, 128x64) ve elde tek ağızlı ince kılıç
(silah("ruzgar_kilici")). Renkler skinle aynı aile (araclar/skin/ruzgar_kilici.py): lacivert, krem, pas kızılı.

Tasarım (özgün): tepeden kızıl iple bağlanmış koyu kahve at kuyruğu (lifli, ucu dağınık), krem bel bağı ve solda sarkan
saçaklı iki ucu, sağ omzu göğüsten tutan bükme krem ip, yalnız sağ omuzda kızıl lamel omuzluk (lamları bağlayan koyu
bağcıklar), geniş paçalı lacivert şalvar (kıvrımlı, paça ağzı koyu).
Kılıç: üç boğumlu hafif kavisli tek ağızlı namlu (ağız tarafında açık dalgalı su çizgisi, sırt koyu çelik), yuvarlak kara
demir siper (altın kenar), lacivert-krem baklava sargılı kabza.
"""
import math
import random

from _doku import *

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
LACIVERT = (42, 70, 112)
LACIVERT_K = (24, 38, 66)
KREM = (232, 222, 200)
KREM_K = (176, 160, 130)
KIZIL = (172, 64, 52)
KIZIL_K = (120, 40, 34)
SAC = (52, 34, 26)
SAC_K = (26, 16, 12)
ALTIN = (214, 170, 70)
CELIK = (186, 198, 214)
DEMIR = (60, 62, 70)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "dugum": (0, 0, 3, 3, 2),
    "kuyruk": (10, 0, 3, 7, 2),
    "kuyruk_uc": (20, 0, 2, 6, 1),
    **kemer_yerleri(0, 12),                # kemer, toka (28, 12)
    "etek": (36, 12, 3, 7, 1),
    "ip": (44, 12, 1, 13, 1),
    **omuzluk_yerleri(60, 0),              # omuz, lam1 (60, 11); lam2 / kanat kullanılmıyor
    "paca": (0, 30, 5, 6, 5),
}
P = PARCALAR


def zirh():
    img = yeni(128, 64)
    # At kuyruğu: kızıl ip bağlı düğüm, lifli kuyruk (aşağı açılır), dağınık uç
    sac_boya(img, P["dugum"], SAC, SAC_K, tohum=1)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["dugum"], yz, lambda i, j, w, h: golge(KIZIL, 1.1 if i % 2 else 0.9) if j == h - 1 else None)
    sac_boya(img, P["kuyruk"], SAC, SAC_K, tohum=2)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kuyruk"], yz, lambda i, j, w, h: golge(KIZIL, 1.0) if j == 0 else None)
    sac_boya(img, P["kuyruk_uc"], SAC, SAC_K, tohum=3)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kuyruk_uc"], yz, lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 2 == 1 else None)
    # Bel bağı: krem bez, kıvrımlı; düğüm (toka yerinde) koyu krem
    kumas_boya(img, P["kemer"], KREM, tohum=4, kivrim=2, kenar=None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(KREM_K, 0.9) if j == h - 1 or (i + j) % 5 == 0 else None)
    kumas_boya(img, P["toka"], KREM_K, tohum=5, kivrim=2, kenar=None)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(KREM, 1.1) if i == 1 else None)
    # Sarkan uçlar: krem, alt kenar saçaklı
    kumas_boya(img, P["etek"], KREM, tohum=6, kivrim=2, kenar=None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["etek"], yz, lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 2 else
                 (golge(KREM_K, 0.95) if j >= h - 2 else None))
    # Göğüs ipi: bükme (çapraz kıvrım)
    for yz, isik_ in YAN_ISIK.items():
        yuz_boya(img, P["ip"], yz, lambda i, j, w, h, isik_=isik_: golge(KREM if j % 2 else KREM_K, isik_ * 1.05))
    for yz in ("ust", "alt"):
        boya(img, yuz(*P["ip"], yz), KREM_K)
    # Sağ omuzluk: kızıl lake lamel, koyu bağcıklar, alt kenarlar koyu
    metal_boya(img, P["omuz"], KIZIL, tohum=7, parlama=0.22, trim=KIZIL_K)
    metal_boya(img, P["lam1"], KIZIL, tohum=8, parlama=0.16, alt_kenar=0.5)
    # lam çizgisi: kubbenin ortasında koyu yatay ek yeri, lamın üst kenarında krem bağcık düğümleri
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["omuz"], yz, lambda i, j, w, h: golge(KIZIL_K, 0.7) if j == 1 else None)
        yuz_boya(img, P["lam1"], yz, lambda i, j, w, h: golge(KREM_K, 0.9) if j == 0 and i % 3 == 1 else None)
    # Paça: lacivert, dikey kıvrımlar, paça ağzı koyu
    kumas_boya(img, P["paca"], LACIVERT, tohum=10, kivrim=2, kenar=None)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["paca"], yz, lambda i, j, w, h: golge(LACIVERT_K, 0.9) if j == h - 1 else None)
    kaydet(img, "ruzgar_kilici")


# --- Kılıç ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dik modellenir (kabza altta, uç +Y, eksen x = z = 8). Namlu üç boğumda
# sırta doğru (x+) kayar: hafif kavis.
KILIC = [
    ("topuz", 7, -6.5, 7, 2, 1, 2, 28, 12),
    ("kabza", 7, -5.5, 7, 2, 7, 2, 20, 12),
    ("siper", 5.5, 1.5, 5.5, 5, 1, 5, 0, 12),
    ("bilezik", 7, 2.5, 7.5, 2, 1, 1, 22, 0),
    ("namlu1", 7, 3.5, 7.5, 2, 8, 1, 0, 0),
    ("namlu2", 7.5, 11.5, 7.5, 2, 8, 1, 6, 0),
    ("namlu3", 8, 19.5, 7.5, 2, 5, 1, 12, 0),
    ("uc", 8.5, 24.5, 7.5, 1, 2, 1, 18, 0),
]


def _kyer(ad):
    for k in KILIC:
        if k[0] == ad:
            return k[7], k[8], k[4], k[5], k[6]
    raise KeyError(ad)


def kilic():
    doku = yeni(64, 64)
    r = random.Random(47)
    PARLAK = (240, 246, 255)
    # Namlu: ağız sütunu (x0) açık, dalgalı su çizgisi; sırt sütunu koyu çelik; uca doğru açılır
    for n, ad in enumerate(("namlu1", "namlu2", "namlu3")):
        for yz in ("on", "arka"):
            x0, y0, x1, y1 = yuz(*_kyer(ad), yz)
            for x in range(x0, x1):
                for y in range(y0, y1):
                    t = (n * 8 + (y1 - 1 - y)) / 24
                    agiz = x == x0
                    dalga = (y + n) % 3 == 0
                    renk = PARLAK if agiz and dalga else CELIK
                    oran = (1.12 if agiz else 0.82) * (0.94 + 0.12 * t) * (1 + r.uniform(-0.03, 0.03))
                    doku.putpixel((x, y), golge(renk, oran))
        for yz in ("sag", "sol"):
            x0, y0, x1, y1 = yuz(*_kyer(ad), yz)
            for x in range(x0, x1):
                for y in range(y0, y1):
                    doku.putpixel((x, y), golge(PARLAK if yz == "sag" else CELIK, 0.95 if yz == "sag" else 0.7))
        for yz in ("ust", "alt"):
            boya(doku, yuz(*_kyer(ad), yz), CELIK)
    metal_kutu(doku, _kyer("uc"), PARLAK, r, isik=1.0)
    metal_kutu(doku, _kyer("bilezik"), ALTIN, r, isik=1.05, parlama=0.2)
    # Siper: kara demir yuvarlak disk (köşeler koyu), altın kenar
    metal_kutu(doku, _kyer("siper"), DEMIR, r, isik=1.1, parlama=0.2)
    for yz in ("ust", "alt"):
        x0, y0, x1, y1 = yuz(*_kyer("siper"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                kose = (x in (x0, x1 - 1)) and (y in (y0, y1 - 1))
                kenar = x in (x0, x1 - 1) or y in (y0, y1 - 1)
                doku.putpixel((x, y), golge(DEMIR, 0.5) if kose else (golge(ALTIN, 0.95) if kenar else golge(DEMIR, 1.15 if yz == "ust" else 0.6)))
    # Kabza: lacivert ip baklava sargı, aralarında krem
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_kyer("kabza"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                baklava = (x - x0 + y - y0) % 2 == 0
                doku.putpixel((x, y), golge(LACIVERT if baklava else KREM, 1.0 if baklava else 0.9))
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_kyer("kabza"), yz), LACIVERT_K)
    metal_kutu(doku, _kyer("topuz"), DEMIR, r, isik=1.1)
    silah("ruzgar_kilici", [k[1:] for k in KILIC], doku, tutus=TUTUS)


# Tutuş: TUTUS_DIK temel; kabza ortası y = −2 → üçüncü şahıs y = −2 + 5,5
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 3.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 3.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 80, -26], "translation": [1.6, 2.4, 1.13], "scale": [0.5, 0.5, 0.5]},
    "firstperson_lefthand": {"rotation": [0, 80, -26], "translation": [1.6, 2.4, 1.13], "scale": [0.5, 0.5, 0.5]},
}


def uret():
    zirh()
    kilic()

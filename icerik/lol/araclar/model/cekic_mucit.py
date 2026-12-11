"""Çekiç Mucit (Parti 21): zırh ek parçaları (client/model/sampiyon/CekicMucitModeli, 128x64; iki formda aynı) ve iki elde
silah: çekiç (silah("cekic_mucit")) ve top (silah("cekic_mucit_top")). Renkler skinle aynı aile (araclar/skin/cekic_mucit.py):
lacivert, çelik, altın, camgöbeği enerji çekirdeği.

Tasarım (özgün): lacivert-çelik mucit zırhı; göğüs plakasında altın çerçeveli camgöbeği çekirdek; lacivert peştamal ve kısa
pelerin (altın kenar); çelik omuzluk ve dizlik. Çekiç: uzun ceviz sap, deri sarım, kocaman çelik baş, iki yanında altın
kapak, ortasından geçen camgöbeği çekirdek. Top: çekicin açılmış hâli gibi: çelik gövde, kalın namlu, altın bilezik,
yanlardan taşan camgöbeği çekirdek.
"""
import math
import random

from _doku import *

CELIK = (176, 188, 204)
CELIK_K = (110, 122, 140)
LACI = (34, 52, 92)
LACI_K = (20, 30, 56)
ALTIN = (232, 184, 80)
CAM = (64, 240, 224)
CAM_A = (190, 255, 248)
CEVIZ = (110, 72, 40)
CEVIZ_K = (70, 44, 24)
DERI = (80, 52, 32)

PARCALAR = {
    **gogus_yerleri(0, 24),
    **kemer_yerleri(0, 32),
    **pestamal_yerleri(36, 32),
    **pelerin_yerleri(0, 40),
    **omuzluk_yerleri(80, 0),
    **kol_zirhi_yerleri(80, 26),
    **bacak_zirhi_yerleri(80, 34),
}
P = PARCALAR


def zirh():
    img = yeni(128, 64)
    metal_boya(img, P["gogus"], CELIK, tohum=1, parlama=0.2)

    def cekirdek(i, j, w, h):
        orta = (w - 1) / 2
        if abs(i - orta) <= 1.5 and 1 <= j <= 4:
            return golge(CAM_A if j == 2 and abs(i - orta) < 1 else CAM, 1.0)
        if abs(i - orta) <= 2.5 and 0 <= j <= 5:
            return golge(ALTIN, 1.1 - 0.05 * j)
        if j == h - 1:
            return golge(CELIK, 0.55)
        return None
    yuz_boya(img, P["gogus"], "on", cekirdek)
    metal_boya(img, P["amblem"], ALTIN, tohum=2, parlama=0.25)
    yuz_boya(img, P["amblem"], "on", lambda i, j, w, h: golge(CAM, 1.2) if i == 1 and j in (1, 2) else None)
    metal_boya(img, P["kemer"], DERI, tohum=3, parlama=0.08, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(ALTIN, 1.1) if j == 0 and i % 3 == 1 else None)
    metal_boya(img, P["toka"], ALTIN, tohum=4, parlama=0.25)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: golge(CAM, 1.1) if i == 1 and j == 1 else None)
    kumas_boya(img, P["etek"], LACI, tohum=5, kivrim=2, ust_kenar=ALTIN)
    yuz_boya(img, P["etek"], "on", lambda i, j, w, h: golge(CAM, 1.0) if j == 3 and i in (1, 2) else None)
    kumas_boya(img, P["pelerin"], LACI, tohum=6, kivrim=3, ust_kenar=ALTIN)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(LACI_K, 0.9 + 0.1 * math.sin(i * 2.1)))
    yuz_boya(img, P["pelerin"], "arka", lambda i, j, w, h: golge(ALTIN, 1.0) if i in (0, w - 1) and 0 < j < h - 2 else
             (golge(CAM, 0.9) if j == h // 2 and i == w // 2 else None))
    metal_boya(img, P["omuz"], CELIK, tohum=7, parlama=0.24, trim=ALTIN, percin=CAM)
    metal_boya(img, P["lam1"], LACI, tohum=8, parlama=0.16, alt_kenar=0.5)
    metal_boya(img, P["lam2"], CELIK_K, tohum=9, parlama=0.14, alt_kenar=0.5, trim=ALTIN)
    metal_boya(img, P["kanat"], CELIK, tohum=10, parlama=0.2, trim=ALTIN)
    metal_boya(img, P["dirsek"], CELIK_K, tohum=11, parlama=0.2, percin=ALTIN)
    metal_boya(img, P["bilek"], CELIK, tohum=12, parlama=0.2, trim=CAM)
    metal_boya(img, P["dizlik"], CELIK, tohum=13, parlama=0.25)
    yuz_boya(img, P["dizlik"], "on", lambda i, j, w, h: golge(CAM, 1.15) if i == 1 and j == 1 else None)
    metal_boya(img, P["uyluk"], LACI, tohum=14, parlama=0.16, trim=ALTIN)
    kaydet(img, "cekic_mucit")


# --- Silahlar: (ad, x, y, z, w, h, d, u, v); eşya uzayı, y yukarı, dik modellenir (tutuş altta, uç +Y, eksen x = z = 8) ----
CEKIC = [
    ("sap", 7, -6, 7, 2, 22, 2, 0, 0),
    ("sarim", 6.5, -3, 6.5, 3, 5, 3, 8, 0),
    ("topuz", 6.5, -8, 6.5, 3, 2, 3, 20, 0),
    ("halka", 6, 14, 6, 4, 2, 4, 32, 0),
    ("bas", 2, 16, 4, 12, 8, 8, 0, 24),
    ("cekirdek", 6, 17, 3, 4, 6, 10, 0, 44),
    ("kapak_sag", 1, 17, 5, 1, 6, 6, 40, 24),
    ("kapak_sol", 14, 17, 5, 1, 6, 6, 40, 36),
]
TOP = [
    ("kabza", 7, -3, 7, 2, 5, 2, 0, 0),
    ("dipcik", 6, -6, 6, 4, 3, 4, 0, 48),
    ("govde", 4, 0, 4, 8, 10, 8, 0, 8),
    ("cekirdek", 6, 3, 2.5, 4, 4, 11, 32, 8),
    ("namlu", 5, 10, 5, 6, 12, 6, 0, 28),
    ("halka", 4.5, 14, 4.5, 7, 1, 7, 24, 38),
    ("agiz", 4.5, 22, 4.5, 7, 2, 7, 24, 28),
]


def _yer(liste, ad):
    for k in liste:
        if k[0] == ad:
            _, x, y, z, w, h, d, u, v = k
            return (u, v, w, h, d)
    raise KeyError(ad)


def _cekirdek_boya(doku, yer, r):
    """Camgöbeği enerji çekirdeği: ortası açık, kenara doğru koyulaşan, damarlı."""
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        x0, y0, x1, y1 = yuz(*yer, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                fx = (x - x0 + 0.5) / max(1, x1 - x0) - 0.5
                fy = (y - y0 + 0.5) / max(1, y1 - y0) - 0.5
                m = 1 - min(1, math.hypot(fx, fy) * 1.6)
                c = CAM_A if m > 0.55 and r.random() < 0.7 else CAM
                doku.putpixel((x, y), golge(c, 0.8 + 0.35 * m))


def cekic():
    doku = yeni(64, 64)
    r = random.Random(2101)
    # Sap: ceviz, boyuna damar; sarım koyu deri, çapraz altın tel
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        x0, y0, x1, y1 = yuz(*_yer(CEKIC, "sap"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                dalga = math.sin((y - y0) * 0.6 + (x - x0) * 2.1)
                doku.putpixel((x, y), golge(CEVIZ_K if dalga > 0.85 else CEVIZ, 1.0 + 0.08 * dalga))
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_yer(CEKIC, "sarim"), yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                tel = (x - x0 + y - y0) % 3 == 0
                doku.putpixel((x, y), golge(ALTIN, 1.0) if tel else golge(DERI, 1.1 - 0.2 * ((x - x0) % 2)))
    for yz in ("ust", "alt"):
        boya(doku, yuz(*_yer(CEKIC, "sarim"), yz), DERI)
    metal_kutu(doku, _yer(CEKIC, "topuz"), ALTIN, r, isik=1.1, parlama=0.25)
    metal_kutu(doku, _yer(CEKIC, "halka"), ALTIN, r, isik=1.0, parlama=0.2)
    # Baş: kalın çelik, kenarlarda koyu bant, yüzeyde perçin
    metal_kutu(doku, _yer(CEKIC, "bas"), CELIK, r, isik=1.05, parlama=0.22)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_yer(CEKIC, "bas"), yz)
        for x in range(x0, x1):
            doku.putpixel((x, y0), golge(CELIK, 1.3))
            doku.putpixel((x, y1 - 1), golge(CELIK_K, 0.8))
        for (i, j) in ((1, 2), (x1 - x0 - 2, 2), (1, y1 - y0 - 3), (x1 - x0 - 2, y1 - y0 - 3)):
            doku.putpixel((x0 + i, y0 + j), golge(ALTIN, 1.1))
    _cekirdek_boya(doku, _yer(CEKIC, "cekirdek"), r)
    for ad in ("kapak_sag", "kapak_sol"):
        metal_kutu(doku, _yer(CEKIC, ad), ALTIN, r, isik=1.05, parlama=0.25)
        for yz in ("sag", "sol"):
            x0, y0, x1, y1 = yuz(*_yer(CEKIC, ad), yz)
            doku.putpixel(((x0 + x1) // 2, (y0 + y1) // 2), golge(CAM, 1.2))
    silah("cekic_mucit", [k[1:] for k in CEKIC], doku, tutus=TUTUS_CEKIC)


def top():
    doku = yeni(64, 64)
    r = random.Random(2102)
    metal_kutu(doku, _yer(TOP, "kabza"), DERI, r, isik=1.0, parlama=0.05)
    metal_kutu(doku, _yer(TOP, "dipcik"), ALTIN, r, isik=1.05, parlama=0.2)
    metal_kutu(doku, _yer(TOP, "govde"), CELIK, r, isik=1.05, parlama=0.25)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_yer(TOP, "govde"), yz)
        for x in range(x0, x1):
            doku.putpixel((x, y0), golge(ALTIN, 1.05))
            doku.putpixel((x, y1 - 1), golge(LACI, 1.0))
        for y in range(y0 + 2, y1 - 2, 3):
            doku.putpixel((x0 + 1, y), golge(CELIK_K, 0.8))
            doku.putpixel((x1 - 2, y), golge(CELIK_K, 0.8))
    _cekirdek_boya(doku, _yer(TOP, "cekirdek"), r)
    metal_kutu(doku, _yer(TOP, "namlu"), CELIK, r, isik=1.0, parlama=0.22)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*_yer(TOP, "namlu"), yz)
        for y in range(y0, y1):
            doku.putpixel((x0, y), golge(CELIK, 1.35))
            doku.putpixel(((x0 + x1) // 2, y), golge(CAM, 0.9) if (y - y0) % 4 == 1 else golge(CELIK_K, 0.9))
    metal_kutu(doku, _yer(TOP, "halka"), ALTIN, r, isik=1.1, parlama=0.25)
    metal_kutu(doku, _yer(TOP, "agiz"), CELIK_K, r, isik=0.95, parlama=0.15)
    boya(doku, yuz(*_yer(TOP, "agiz"), "ust"), golge(CAM, 0.9))
    x0, y0, x1, y1 = yuz(*_yer(TOP, "agiz"), "ust")
    for x in range(x0 + 2, x1 - 2):
        for y in range(y0 + 2, y1 - 2):
            doku.putpixel((x, y), golge(CAM_A, 1.0))
    silah("cekic_mucit_top", [k[1:] for k in TOP], doku, tutus=TUTUS_TOP)


# Tutuş: çekiç kanlı baltanınki gibi (el sarımda, y ≈ 0 → 5,5); birinci şahısta sağ altta, baş sağ üstte.
TUTUS_CEKIC = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 1.6, 1.13], "scale": [0.42, 0.42, 0.42]},
}
# Top: tüfek gibi (el kabzada); birinci şahısta namlu ekranın içine, sağ altta.
TUTUS_TOP = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 5.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [-70, 90, 0], "translation": [3.0, -2.5, -3.0], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [-70, 90, 0], "translation": [3.0, -2.5, -3.0], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    zirh()
    cekic()
    top()

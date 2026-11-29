"""Alev Lordu: ek parçalar (client/model/sampiyon/AlevLorduModeli, 128x64). Silah yok. Renkler skinle aynı aile
(araclar/skin/alev_lordu.py): kömür karası, lav turuncusu, alev sarısı.

Tasarım (özgün): başın tepesinde kor taban (kara kömür üstünde yanan turuncu benekler) ve yedi alev dilinden taç (ortası
uzun); omuzlarda lav çatlaklı kömür kaya ve üstünden yükselen alev; yumrukta alev halkası (alt kenarı kor, üstü diş diş
yalayan alev) ve önkola yalayan üç küçük alev dili; göğüste lav çatlaklı kaya, ortasında eriyik çekirdek; dizde kömür kaya;
taçta ve ellerde dönen kıvılcım. Alevler kökte koyu kızıl → turuncu → sarı → uçta beyaza çalan, dikey dalgalı şeritli.
"""
import math
import random

from _doku import *
from _minik import Tuval

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
KOMUR = (46, 36, 34)
KOMUR_K = (22, 16, 16)
KOMUR_A = (78, 62, 56)
LAV = (255, 112, 24)
LAV_A = (255, 214, 80)
KIZIL = (196, 44, 14)
KOYU_KIZIL = (120, 22, 8)
TURUNCU = (255, 138, 32)
SARI = (255, 212, 72)
BEYAZ_SARI = (255, 248, 196)
SAYDAM = (0, 0, 0, 0)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "taban": (0, 0, 9, 1, 9),
    "alev_b": (36, 0, 3, 4, 3),            # büyük alev tabanı
    "alev_b_uc": (48, 0, 2, 3, 2),
    "alev_uc": (56, 0, 1, 2, 1),           # bütün ince uçlar
    "alev_k": (60, 0, 2, 3, 2),            # küçük alev tabanı
    "kaya_omuz": (0, 10, 6, 4, 6),
    "el_kor": (24, 10, 5, 3, 5),
    "kaya_gogus": (44, 10, 9, 5, 1),
    "dizlik": (64, 10, 3, 3, 2),
}
P = PARCALAR


def alev_boya(img, yer, alt, ust, tohum, uc=False):
    """Alev dili kutusu: yan yüzlerde aşağıdan yukarı alt → ust renk geçişi, dikey dalgalı açık şeritler (yalayan alev),
    kenar sütunlar koyu; uc=True ise üst satır yer yer saydam (sivri, titrek uç). Üst yüz açık, alt yüz koyu."""
    u, v, w, h, d = yer
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fw, fh = x1 - x0, y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                i, j = x - x0, y - y0
                t = 1 - j / max(1, fh - 1)                       # 0 = kök (alt), 1 = uç (üst)
                dalga = math.sin(i * 1.9 + j * 0.9 + tohum)
                c = karistir(alt, ust, min(1.0, max(0.0, t + 0.22 * dalga)))
                if fw > 1 and i in (0, fw - 1):
                    c = golge(c, 0.82)
                if uc and j == 0 and (i + tohum) % 2 == 0 and fw > 1:
                    c = SAYDAM
                img.putpixel((x, y), c)
    boya(img, yuz(u, v, w, h, d, "ust"), golge(ust, 1.0))
    boya(img, yuz(u, v, w, h, d, "alt"), golge(alt, 0.75))


def kaya_boya(img, yer, tohum, catlak=4, cekirdek=False):
    """Kömür kaya: koyu, köşeli açık-koyu benekler (yontuk yüzey), üst yüz biraz açık; her yüzde lav çatlakları."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in (("on", 1.0), ("arka", 0.9), ("sag", 0.86), ("sol", 0.86), ("ust", 1.15), ("alt", 0.6)):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fw, fh = x1 - x0, y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                g = gur(x // 2, y // 2, tohum)
                c = KOMUR_A if g > 0.8 else (KOMUR_K if g < 0.2 else KOMUR)
                t = (y - y0) / max(1, fh - 1)
                img.putpixel((x, y), golge(c, isik_ * (1.08 - 0.2 * t) * (1 + r.uniform(-0.05, 0.05))))
        if yz != "alt" and fw > 2 and fh > 2:
            damar(img, x0, y0, fw, fh, max(1, catlak * fw * fh // 40), tohum + len(yz), uzun=(2, 4), renk=LAV, orta=LAV_A)
    if cekirdek:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, "on")
        cx, cy = (x0 + x1 - 1) / 2, y0 + 2
        for x in range(x0, x1):
            for y in range(y0, y1):
                rr = math.hypot(x - cx, (y - cy) * 1.3)
                if rr < 1.1:
                    img.putpixel((x, y), BEYAZ_SARI + (255,))
                elif rr < 2.0:
                    img.putpixel((x, y), SARI + (255,))
                elif rr < 2.7:
                    img.putpixel((x, y), golge(LAV, 0.9))


def ek_parcalar():
    t = Tuval(128, 64, olcek=1)
    img = t.img
    # Kor taban: kömür, yanan benekler; yan yüzlerin alt satırı kor
    kaya_boya(img, P["taban"], 1, catlak=0)
    x0, y0, x1, y1 = yuz(*P["taban"], "ust")
    for x in range(x0, x1):
        for y in range(y0, y1):
            g = gur(x, y, 3)
            if g > 0.72:
                img.putpixel((x, y), (LAV if g < 0.9 else LAV_A) + (255,))
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["taban"], yz, lambda i, j, w, h: golge(LAV, 0.9) if (i % 3) else golge(KIZIL, 1.0))
    # Alev dilleri
    alev_boya(img, P["alev_b"], KOYU_KIZIL, TURUNCU, 1)
    alev_boya(img, P["alev_b_uc"], TURUNCU, SARI, 2)
    alev_boya(img, P["alev_uc"], SARI, BEYAZ_SARI, 3)
    alev_boya(img, P["alev_k"], KIZIL, SARI, 4)
    # Kayalar
    kaya_boya(img, P["kaya_omuz"], 5, catlak=5)
    kaya_boya(img, P["kaya_gogus"], 6, catlak=3, cekirdek=True)
    kaya_boya(img, P["dizlik"], 7, catlak=2)
    # El alev halkası: kökte kor (alt), yukarı yalayan, üst kenar diş diş saydam
    alev_boya(img, P["el_kor"], KIZIL, SARI, 8, uc=True)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(*P["el_kor"], yz)
        for x in range(x0, x1):
            if (x - x0) % 2 == 1:
                img.putpixel((x, y0 + 1), golge(SARI, 1.05))
    boya(img, yuz(*P["el_kor"], "ust"), golge(SARI, 0.9))
    boya(img, yuz(*P["el_kor"], "alt"), golge(KIZIL, 0.85))
    # Kıvılcım (NesneParcalari.kivilcim)
    # (1x dokuda _minik.kivilcim_boya'nın 4x4 deseni sığmaz: 2x2 yüzlere elle; kuzey (76, 0), batı (80, 2))
    for (x0, y0) in ((76, 0), (80, 2)):
        for (dx, dy), c in (((0, 0), SARI), ((1, 0), BEYAZ_SARI), ((0, 1), TURUNCU), ((1, 1), SARI)):
            img.putpixel((x0 + dx, y0 + dy), c + (255,))
    kaydet(img, "alev_lordu")


def uret():
    ek_parcalar()

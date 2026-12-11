"""Duman Ninja (Akali, Parti 23): gece moru zemin, yeşim yeşili ışıltı, çelik kama ve kunai, mor-yeşil duman. Ortak öğe orak
biçimli kama (koyu sap, yeşil sargı, yana kıvrılan çelik ağız). 32x32 ikon, 64x64 portre. Özgün çizim."""
import math

from resimler import *  # noqa: F401,F403

Z = ("#2c1a46", "#0a0612", "#40c48c")
MOR, MOR_A, MOR_K = renk("#4a2c70"), renk("#8a64c0"), renk("#20102e")
YESIL, YESIL_A, YESIL_K = renk("#40c48c"), renk("#a8f0cc"), renk("#1e7052")
CELIK, CELIK_A, CELIK_K = renk("#b8c0d0"), renk("#f0f4ff"), renk("#5a6070")
AHSAP = renk("#5a3a26")
BEYAZ = renk("#ffffff")


def _kama(d, x, y, s=1.0, ters=False):
    """Orak biçimli kama: (x, y) sapın alt ucu; sap yukarı-sağa, ağız tepeden sağa kıvrılır (ters: sola)."""
    k = -1 if ters else 1
    tx, ty = x + k * int(6 * s), y - int(12 * s)
    d.line([(x, y), (tx, ty)], fill=AHSAP, width=max(2, int(2 * s)))
    for i in range(1, 4):
        px = x + (tx - x) * i // 4
        py = y + (ty - y) * i // 4
        d.point((px, py), fill=YESIL)
    # ağız: tepeden öne kıvrılan yay
    r = int(7 * s)
    kutu = [tx - r, ty - r // 2, tx + r, ty + r + r // 2] if not ters else [tx - r, ty - r // 2, tx + r, ty + r + r // 2]
    d.arc(kutu, start=200 if not ters else -20, end=340 if not ters else 120, fill=CELIK, width=max(2, int(2 * s)))
    d.arc(kutu, start=210 if not ters else -10, end=330 if not ters else 110, fill=CELIK_A, width=1)


def _kunai(d, x, y, aci, boy, c=CELIK):
    """Kunai: (x, y) uç, aci (derece) uçtan sapa doğrultu."""
    a = math.radians(aci)
    sx, sy = x + math.cos(a) * boy, y + math.sin(a) * boy
    nx, ny = -math.sin(a), math.cos(a)
    d.polygon([(x, y), (x + math.cos(a) * boy * 0.55 + nx * 2, y + math.sin(a) * boy * 0.55 + ny * 2),
               (x + math.cos(a) * boy * 0.55 - nx * 2, y + math.sin(a) * boy * 0.55 - ny * 2)], fill=c, outline=CELIK_K)
    d.line([(x + math.cos(a) * boy * 0.55, y + math.sin(a) * boy * 0.55), (sx, sy)], fill=AHSAP, width=1)
    d.ellipse([sx - 1.5, sy - 1.5, sx + 1.5, sy + 1.5], outline=YESIL)


def _duman(d, merkezler, c, ic):
    for (x, y, r) in merkezler:
        d.ellipse([x - r, y - r, x + r, y + r], fill=c)
    for (x, y, r) in merkezler:
        d.ellipse([x - r + 2, y - r + 2, x + r - 3, y + r - 3], fill=ic)


def bes_nokta():
    im, d = zemin(32, *Z)
    # sol altta el, beş kunai yelpaze gibi sağ üste
    for i, aci in enumerate((-60, -40, -20, 0, 20)):
        a = math.radians(aci - 20)
        uzak = 22
        x, y = 6 + math.cos(a) * uzak, 24 + math.sin(a) * uzak
        d.line([(6, 24), (x, y)], fill=YESIL_K)
        _kunai(d, x, y, math.degrees(a) + 180, 8, CELIK_A if i == 2 else CELIK)
    d.ellipse([3, 21, 9, 27], fill=MOR_A, outline=MOR_K)
    return im


def alacakaranlik():
    im, d = zemin(32, *Z)
    _duman(d, [(10, 20, 8), (20, 18, 9), (16, 11, 7), (24, 24, 6), (7, 26, 5)], MOR, renk("#6a4a98"))
    for (x, y) in [(9, 14), (23, 12), (14, 25), (25, 20)]:
        d.point((x, y), fill=YESIL_A)
    # dumanın içinde yalnız yeşil göz yarıkları
    d.rectangle([12, 17, 14, 18], fill=YESIL_A)
    d.rectangle([18, 17, 20, 18], fill=YESIL_A)
    return im


def cevik_silah():
    im, d = zemin(32, *Z)
    # dört kollu shuriken sağ üstte, iz çizgisi; solda geri takla yayı
    cx, cy = 22, 10
    for k in range(4):
        a = math.radians(k * 90 + 20)
        b = math.radians(k * 90 + 65)
        d.polygon([(cx, cy), (cx + math.cos(a) * 7, cy + math.sin(a) * 7), (cx + math.cos(b) * 3, cy + math.sin(b) * 3)],
                  fill=CELIK, outline=CELIK_K)
    d.ellipse([cx - 1, cy - 1, cx + 1, cy + 1], fill=YESIL)
    for i, y in enumerate((13, 16)):
        d.line([(4 + i * 3, y + 2), (15, y - 1)], fill=YESIL_A)
    d.arc([3, 14, 17, 30], start=150, end=330, fill=MOR_A, width=2)
    ok_ucu(d, 16, 22, 100, 4, MOR_A)
    return im


def kusursuz_infaz():
    im, d = zemin(32, *Z)
    # çapraz iki kesik çizgisi (atılma izi) + ortada kama
    d.line([(2, 28), (29, 4)], fill=YESIL_K, width=4)
    d.line([(2, 28), (29, 4)], fill=YESIL_A, width=1)
    d.line([(3, 6), (29, 27)], fill=MOR_A, width=3)
    d.line([(3, 6), (29, 27)], fill=BEYAZ, width=1)
    _kama(d, 12, 26, 1.1)
    for (x, y) in [(26, 8), (6, 24), (24, 22)]:
        d.point((x, y), fill=YESIL_A)
    return im


def ikonlar():
    return {"duman_ninja_0": bes_nokta(), "duman_ninja_1": alacakaranlik(), "duman_ninja_2": cevik_silah(),
            "duman_ninja_3": kusursuz_infaz()}


def portre():
    im, d = portre_zemin("#341e52", "#0a0612", "#40c48c")
    # arka planda duman
    _duman(d, [(8, 50, 10), (56, 48, 11), (52, 14, 7)], renk("#3c2660"), renk("#4a3274"))
    # omuzlar: mor kısa üst, yeşil atkı
    d.polygon([(2, 63), (8, 48), (56, 48), (62, 63)], fill=MOR, outline=MOR_A)
    d.rectangle([16, 44, 48, 50], fill=YESIL, outline=YESIL_K)
    d.polygon([(46, 46), (58, 58), (54, 60), (44, 50)], fill=YESIL, outline=YESIL_K)   # atkının savrulan ucu
    # kafa (blok yüz)
    d.rectangle([18, 14, 46, 44], fill=renk("#e8c0a0"), outline=renk("#a07060"))
    # saç: koyu kâkül, ortadan ayrık; ensede topuz ve at kuyruğu
    d.rectangle([16, 10, 48, 19], fill=renk("#1a1828"))
    d.rectangle([16, 10, 19, 30], fill=renk("#1a1828"))
    d.rectangle([45, 10, 48, 30], fill=renk("#1a1828"))
    d.rectangle([28, 6, 36, 11], fill=renk("#1a1828"))
    d.line([(30, 8), (34, 8)], fill=YESIL)
    d.polygon([(46, 14), (56, 22), (54, 40), (49, 30)], fill=renk("#22203a"), outline=renk("#3a3654"))
    d.line([(31, 14), (33, 19)], fill=renk("#3a3654"))
    # gözler: yeşim, keskin
    d.rectangle([22, 24, 28, 26], fill=renk("#f4f4f0"))
    d.rectangle([36, 24, 42, 26], fill=renk("#f4f4f0"))
    d.rectangle([25, 24, 27, 26], fill=YESIL)
    d.rectangle([37, 24, 39, 26], fill=YESIL)
    d.line([(21, 22), (28, 23)], fill=renk("#1a1828"))
    d.line([(36, 23), (43, 22)], fill=renk("#1a1828"))
    # yüz örtüsü: burnun altından çeneye mor, yeşil dikiş
    d.rectangle([18, 30, 46, 44], fill=MOR, outline=MOR_K)
    for x in range(19, 46, 3):
        d.point((x, 30), fill=YESIL)
    d.line([(22, 37), (42, 37)], fill=MOR_K)
    # sağ omuzun üstünde kama
    _kama(d, 8, 60, 1.6)
    return im

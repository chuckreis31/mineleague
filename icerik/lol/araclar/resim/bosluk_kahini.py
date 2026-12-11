"""Hiçlik Kâhini (Parti 22): koyu mürdüm Hiçlik, eflatun / pembe-mor parıltı, altın süs; yüksek yakalı cüppe, göz taşlı asa.
32x32 ikon, 64x64 portre. Özgün çizim (Riot görseli yok)."""
from resimler import *  # noqa: F401,F403

BK = ("#2a0f3a", "#08020e", "#c070ff")
HICLIK, HICLIK_A = renk("#1a0626"), renk("#3a1450")
EFLATUN, PEMBE, ALTIN, AK = renk("#c050ff"), renk("#ff70e0"), renk("#ffd070"), renk("#fff0ff")


def gecitler():
    """Hiçlik'in Çağrısı: iki dikey geçit, aralarında Hiçlik dalgası."""
    im, d = zemin(32, *BK)
    for x in (4, 23):
        d.ellipse([x, 5, x + 5, 27], fill=HICLIK, outline=EFLATUN)
        d.line([(x + 2, 8), (x + 2, 24)], fill=PEMBE)
    for y, a in ((13, 200), (16, 255), (19, 200)):
        d.line([(9, y), (23, y)], fill=renk("#c050ff", a))
    d.line([(9, 16), (23, 16)], fill=AK)
    d.ellipse([14, 13, 18, 19], fill=PEMBE)
    return im


def hasere():
    """Hiçlik Sürüsü: yarıktan çıkan üç küçük haşere."""
    im, d = zemin(32, *BK)
    d.ellipse([3, 22, 29, 30], fill=HICLIK, outline=EFLATUN)
    for x, y, b in ((7, 15, 6), (14, 9, 8), (21, 15, 6)):
        d.ellipse([x, y, x + b, y + b - 1], fill=HICLIK_A, outline=PEMBE)
        d.point((x + b // 2, y + b // 2), fill=AK)
        d.line([(x, y + b - 1), (x - 2, y + b + 2)], fill=EFLATUN)
        d.line([(x + b, y + b - 1), (x + b + 2, y + b + 2)], fill=EFLATUN)
    return im


def kehanet():
    """Lanetli Kehanet: hedefin başında açılmış göz, aşağı akan kara duman."""
    im, d = zemin(32, *BK)
    d.polygon([(3, 12), (16, 4), (29, 12), (16, 20)], fill=renk("#f0d0ff"), outline=EFLATUN)
    d.ellipse([11, 7, 21, 17], fill=PEMBE)
    d.ellipse([14, 9, 18, 15], fill=HICLIK)
    for x in (8, 14, 20, 25):
        d.line([(x, 18), (x - 1, 23), (x + 1, 26), (x, 30)], fill=renk("#6a2090"), width=2)
    return im


def pence():
    """Ölümün Pençesi: aşağıdaki hedefe uzanan kara pençe, altında negatif enerji alanı."""
    im, d = zemin(32, *BK)
    d.ellipse([4, 22, 28, 30], fill=HICLIK, outline=PEMBE)
    d.ellipse([9, 24, 23, 28], outline=EFLATUN)
    d.polygon([(13, 2), (19, 2), (18, 12), (14, 12)], fill=HICLIK_A, outline=EFLATUN)
    for x0, x1 in ((14, 8), (16, 16), (18, 24)):
        d.line([(x0, 12), (x1, 21)], fill=EFLATUN, width=2)
        d.point((x1, 22), fill=AK)
    d.line([(16, 2), (16, 11)], fill=PEMBE)
    return im


def ikonlar():
    return {"bosluk_kahini_0": gecitler(), "bosluk_kahini_1": hasere(), "bosluk_kahini_2": kehanet(),
            "bosluk_kahini_3": pence()}


def portre():
    im, d = portre_zemin("#2a0f3a", "#06020a", "#c070ff")
    # arkada açılan Hiçlik yarığı
    d.ellipse([6, 2, 58, 40], fill=renk("#3a1050"))
    d.ellipse([14, 6, 50, 34], fill=renk("#1a0626"), outline=renk("#c050ff", 160))
    # asa (sol), tepede göz taşı
    d.line([(8, 63), (12, 14)], fill=renk("#3a2a18"), width=3)
    d.polygon([(7, 14), (12, 6), (17, 14), (12, 18)], fill=ALTIN)
    d.ellipse([9, 9, 15, 15], fill=PEMBE, outline=AK)
    # omuzlar: mürdüm cüppe, altın kenarlı yüksek yaka
    d.polygon([(2, 63), (10, 44), (54, 44), (62, 63)], fill=renk("#3a1050"), outline=renk("#7a30a0"))
    d.polygon([(14, 46), (10, 26), (20, 34), (32, 48), (44, 34), (54, 26), (50, 46)], fill=renk("#2a0a3a"), outline=ALTIN)
    d.ellipse([28, 50, 36, 58], fill=PEMBE, outline=ALTIN)
    # başlık ve gölgede kalan yüz; iki eflatun göz, alında altın taç bandı
    d.polygon([(18, 44), (18, 20), (24, 10), (40, 10), (46, 20), (46, 44)], fill=renk("#2a0a3a"), outline=renk("#7a30a0"))
    d.polygon([(23, 42), (23, 24), (27, 18), (37, 18), (41, 24), (41, 42), (32, 46)], fill=renk("#5a4a6a"))
    d.polygon([(23, 22), (32, 16), (41, 22), (32, 20)], fill=ALTIN)
    d.rectangle([25, 28, 39, 32], fill=renk("#120418"))
    d.rectangle([26, 29, 29, 31], fill=EFLATUN)
    d.rectangle([35, 29, 38, 31], fill=EFLATUN)
    d.point((27, 30), fill=AK)
    d.point((36, 30), fill=AK)
    d.line([(29, 38), (35, 38)], fill=renk("#2a1a30"))
    return im

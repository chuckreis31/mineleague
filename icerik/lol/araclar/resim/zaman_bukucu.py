"""Ekko / Zaman Bükücü (Parti 23): gece laciverdi zemin, camgöbeği zaman enerjisi, mor geri sarma izi, altın dişliler.
Ortak öğeler: dönen zaman cihazı (halkalı çekirdek), saat kadranı, dişli sopa, beyaz dikey saç tepesi. 32x32 ikon, 64x64 portre.
Özgün çizim."""
import math

from resimler import *  # noqa: F401,F403

Z = ("#101a3a", "#04060f", "#40f0e0")
CAM, CAM_A, CAM_K = renk("#40f0e0"), renk("#c8fff8"), renk("#147a78")
MOR, MOR_A, MOR_K = renk("#8a5cff"), renk("#c8b0ff"), renk("#3a1c80")
ALTIN, ALTIN_K = renk("#ffc84a"), renk("#9a6a1a")
TEN, TEN_K = renk("#7a4a2c"), renk("#4a2a18")
SAC, SAC_K = renk("#f4f4f8"), renk("#b0b4c4")
KOYU = renk("#1a1424")


def _disli(d, x, y, r, dis=8, renk_=None, ic=None):
    """Altın dişli: dış dişler, gövde halkası, delik."""
    renk_ = renk_ or ALTIN
    for k in range(dis):
        a = 2 * math.pi * k / dis
        d.line([(x + math.cos(a) * (r - 1), y + math.sin(a) * (r - 1)), (x + math.cos(a) * (r + 1.5), y + math.sin(a) * (r + 1.5))],
               fill=renk_, width=2)
    d.ellipse([x - r, y - r, x + r, y + r], fill=renk_, outline=ALTIN_K)
    d.ellipse([x - r * 0.4, y - r * 0.4, x + r * 0.4, y + r * 0.4], fill=ic or KOYU)


def _cihaz(d, x, y, r):
    """Zaman cihazı: camgöbeği çekirdek, iki halka."""
    d.ellipse([x - r - 2, y - r - 2, x + r + 2, y + r + 2], outline=CAM_K)
    d.ellipse([x - r, y - r, x + r, y + r], outline=CAM, width=2)
    d.ellipse([x - r * 0.5, y - r * 0.5, x + r * 0.5, y + r * 0.5], fill=CAM_A, outline=CAM)


def kurmali_kapan():
    im, d = zemin(32, *Z)
    # bakış yönüne giden cihaz, arkasında akış izi; ucunda geri dönüş oku
    for k, c in enumerate((MOR_K, MOR, CAM_K)):
        d.line([(2 + k * 2, 26 - k), (18, 14)], fill=c, width=4 - k)
    _cihaz(d, 21, 12, 6)
    d.arc([6, 16, 30, 32], 200, 330, fill=MOR_A, width=1)
    d.polygon([(7, 22), (5, 27), (10, 25)], fill=MOR_A)
    return im


def paralel_yakinsama():
    im, d = zemin(32, *Z)
    # yerde kronoküre: kubbe, içinde sersem yıldızları
    d.ellipse([3, 21, 29, 31], fill=renk("#40f0e0", 60), outline=CAM)
    d.arc([4, 4, 28, 40], 180, 360, fill=CAM, width=2)
    d.arc([9, 10, 23, 36], 180, 360, fill=CAM_A, width=1)
    for (x, y) in [(10, 17), (16, 12), (22, 17)]:
        d.polygon([(x, y - 2), (x + 1, y), (x, y + 2), (x - 1, y)], fill=ALTIN)
    return im


def zaman_sicramasi():
    im, d = zemin(32, *Z)
    # iki konum arasında sıçrama: soluk silüet → parlak varış, arada şerit
    d.ellipse([3, 9, 9, 15], outline=MOR)
    d.line([(6, 15), (6, 24)], fill=MOR, width=2)
    for y in (12, 16, 20):
        d.line([(9, y), (19, y - 1)], fill=CAM_A if y == 16 else CAM_K)
    d.ellipse([20, 6, 27, 13], fill=CAM, outline=CAM_A)
    d.line([(23, 13), (23, 25)], fill=CAM, width=3)
    d.line([(23, 17), (30, 12)], fill=ALTIN, width=2)  # sopa
    return im


def kronokirilma():
    im, d = zemin(32, *Z)
    # saat kadranı + ters dönen ok (geri sarma)
    d.ellipse([3, 3, 29, 29], outline=CAM, width=2)
    d.ellipse([7, 7, 25, 25], outline=MOR)
    for k in range(12):
        a = 2 * math.pi * k / 12
        d.point((16 + math.cos(a) * 11, 16 + math.sin(a) * 11), fill=CAM_A)
    d.line([(16, 16), (16, 8)], fill=ALTIN, width=2)
    d.line([(16, 16), (10, 19)], fill=ALTIN, width=1)
    d.arc([1, 1, 31, 31], 120, 250, fill=MOR_A, width=2)
    d.polygon([(2, 12), (1, 18), (6, 15)], fill=MOR_A)
    d.ellipse([14, 14, 18, 18], fill=CAM_A)
    return im


def ikonlar():
    return {"zaman_bukucu_0": kurmali_kapan(), "zaman_bukucu_1": paralel_yakinsama(), "zaman_bukucu_2": zaman_sicramasi(),
            "zaman_bukucu_3": kronokirilma()}


def portre():
    im, d = portre_zemin("#1a1e48", "#04060f", "#40f0e0")
    # arkada büyük saat kadranı ve dişliler
    d.ellipse([2, 2, 62, 62], outline=CAM_K, width=1)
    for k in range(12):
        a = 2 * math.pi * k / 12
        d.point((32 + math.cos(a) * 29, 32 + math.sin(a) * 29), fill=CAM)
    _disli(d, 8, 10, 5)
    _disli(d, 56, 14, 4, dis=6)
    # omuzlar: koyu ceket, camgöbeği çekirdekli kayış, mor atkı
    d.polygon([(0, 63), (6, 48), (58, 48), (64, 63)], fill=KOYU)
    d.polygon([(16, 46), (48, 46), (44, 56), (20, 56)], fill=MOR, outline=MOR_K)
    d.line([(10, 52), (40, 63)], fill=ALTIN_K, width=3)
    d.ellipse([22, 54, 30, 62], fill=CAM, outline=CAM_A)
    # yüz
    d.rectangle([21, 20, 43, 46], fill=TEN, outline=TEN_K)
    d.rectangle([21, 44, 43, 46], fill=TEN_K)
    # gözler: camgöbeği parıltılı, kaşlar
    d.rectangle([25, 29, 29, 31], fill=CAM_A)
    d.rectangle([35, 29, 39, 31], fill=CAM_A)
    d.point((27, 30), fill=KOYU)
    d.point((37, 30), fill=KOYU)
    d.line([(24, 26), (30, 27)], fill=TEN_K, width=2)
    d.line([(34, 27), (40, 26)], fill=TEN_K, width=2)
    d.line([(29, 39), (35, 38)], fill=TEN_K)   # yarım gülüş
    # yanakta camgöbeği boya izi
    d.line([(22, 34), (26, 35)], fill=CAM)
    # beyaz dikey saç tepesi (yanlar kısa)
    d.rectangle([21, 18, 43, 21], fill=TEN_K)                     # kısa kazınmış yanlar
    d.polygon([(25, 21), (23, 10), (26, 12), (25, 3), (29, 7), (31, 0), (34, 6), (38, 2), (38, 9), (42, 7), (40, 21)],
              fill=SAC, outline=SAC_K)
    for (x0, y0, x1, y1) in ((28, 10, 27, 19), (32, 6, 32, 19), (36, 9, 37, 19)):
        d.line([(x0, y0), (x1, y1)], fill=SAC_K)
    # sağ altta dişli sopa
    d.line([(50, 63), (60, 34)], fill=ALTIN_K, width=4)
    d.line([(50, 63), (60, 34)], fill=ALTIN, width=2)
    _disli(d, 60, 34, 4, dis=6, ic=CAM)
    return im

"""Demir Yumruk (Parti 22): koyu lacivert zemin, pembe-macenta enerji, çelik eldiven, turuncu çatlak. Ortak öğe iri, köşeli
çelik eldiven (parmak boğumu plakaları, bilekte pembe enerji çekirdeği). 32x32 ikon, 64x64 portre. Özgün çizim."""
import math

from resimler import *  # noqa: F401,F403

Z = ("#2a1838", "#0c0612", "#ff6ab4")
PEMBE, PEMBE_A, PEMBE_K = renk("#ff4fa0"), renk("#ffb8dc"), renk("#a0205e")
CELIK, CELIK_A, CELIK_K = renk("#9aa6b8"), renk("#d4dce8"), renk("#4a5262")
CAM, CAM_A = renk("#40d8ff"), renk("#b8f2ff")
TURUNCU, TURUNCU_A = renk("#ff9a30"), renk("#ffd890")
BEYAZ = renk("#ffffff")


def _eldiven(d, x, y, s=1.0, sag=True):
    """İri çelik eldiven, yumruk yana (sag: sağa) bakar; (x, y) yumruğun ortası."""
    k = 1 if sag else -1
    w, h = int(8 * s), int(7 * s)
    # bilek / kol borusu
    a, b = sorted([x - k * int(13 * s), x - k * w])
    d.rectangle([a, y - int(4 * s), b, y + int(4 * s)], fill=CELIK_K, outline=renk("#2a2f3a"))
    d.rectangle([min(x - k * int(11 * s), x - k * int(9 * s)), y - int(3 * s), max(x - k * int(11 * s), x - k * int(9 * s)), y + int(3 * s)],
                fill=PEMBE, outline=PEMBE_K)
    # yumruk gövdesi
    d.rectangle([x - w, y - h, x + w, y + h], fill=CELIK, outline=CELIK_K)
    d.line([(x - w + 1, y - h + 1), (x + w - 1, y - h + 1)], fill=CELIK_A)
    # parmak boğumu plakaları (ön yüz)
    on = x + k * w
    for i in range(3):
        yy = y - h + 2 + i * int(4 * s)
        d.rectangle([min(on, on - k * int(3 * s)), yy, max(on, on - k * int(3 * s)), yy + int(3 * s) - 1], fill=CELIK_A, outline=CELIK_K)
    # enerji çekirdeği
    d.ellipse([x - int(3 * s), y - int(2 * s), x + int(1 * s), y + int(2 * s)], fill=PEMBE_A, outline=PEMBE)


def _hiz_cizgileri(d, x0, x1, ys, c):
    for i, y in enumerate(ys):
        d.line([(x0 + i * 2, y), (x1 - i, y)], fill=c)


def duvar_delen():
    im, d = zemin(32, *Z)
    # sağda çatlayan tuğla duvar
    for j in range(0, 32, 5):
        d.line([(26, j), (31, j)], fill=renk("#6a4a3a"))
    d.rectangle([26, 2, 30, 29], outline=renk("#8a6a50"))
    for a, b in [((26, 16), (31, 10)), ((26, 16), (31, 22)), ((26, 16), (29, 30))]:
        d.line([a, b], fill=TURUNCU_A)
    _hiz_cizgileri(d, 1, 10, (9, 13, 19, 23), PEMBE_A)
    _eldiven(d, 17, 16, 1.0)
    d.ellipse([22, 11, 30, 21], outline=PEMBE_A)
    return im


def ezici_darbeler():
    im, d = zemin(32, *Z)
    # ezik zırh plakası
    d.polygon([(6, 6), (26, 6), (28, 18), (16, 28), (4, 18)], fill=renk("#6a7488"), outline=CELIK_A)
    d.polygon([(12, 12), (19, 13), (16, 19)], fill=renk("#3a404c"))
    for a, b in [((16, 15), (8, 9)), ((16, 15), (25, 10)), ((16, 15), (22, 24)), ((16, 15), (9, 22))]:
        d.line([a, b], fill=TURUNCU)
    d.ellipse([13, 12, 19, 18], fill=TURUNCU_A)
    # üç yük noktası
    for i in range(3):
        d.rectangle([7 + i * 7, 27, 11 + i * 7, 30], fill=PEMBE if i < 2 else PEMBE_A, outline=PEMBE_K)
    return im


def yilmaz_guc():
    im, d = zemin(32, *Z)
    # yumruktan sağa açılan koni
    d.polygon([(16, 16), (31, 3), (31, 29)], fill=renk("#ff4fa0", 90))
    d.polygon([(16, 16), (31, 9), (31, 23)], fill=renk("#ffb8dc", 110))
    for k in range(3):
        d.arc([10 + k * 4, 4 + k * 2, 34 + k * 2, 28 - k * 2], -35, 35, fill=PEMBE_A, width=1)
    _eldiven(d, 11, 16, 0.85)
    # iki yük
    d.rectangle([2, 2, 5, 5], fill=CAM, outline=CAM_A)
    d.rectangle([7, 2, 10, 5], fill=CAM, outline=CAM_A)
    return im


def son_uyari():
    im, d = zemin(32, *Z)
    # hedef kilidi
    d.ellipse([16, 2, 30, 16], outline=PEMBE, width=2)
    for x0, y0, x1, y1 in [(23, 0, 23, 4), (23, 14, 23, 18), (14, 9, 18, 9), (28, 9, 32, 9)]:
        d.line([(x0, y0), (x1, y1)], fill=PEMBE_A)
    # yukarı vuran eldiven (dik): kol aşağıdan
    d.rectangle([7, 18, 15, 31], fill=CELIK_K, outline=renk("#2a2f3a"))
    d.rectangle([8, 20, 14, 23], fill=PEMBE, outline=PEMBE_K)
    d.rectangle([4, 7, 18, 19], fill=CELIK, outline=CELIK_K)
    for i in range(3):
        d.rectangle([5 + i * 4, 4, 8 + i * 4, 7], fill=CELIK_A, outline=CELIK_K)
    d.ellipse([9, 11, 13, 15], fill=PEMBE_A, outline=PEMBE)
    # hız izleri aşağıya
    for x in (3, 19, 21):
        d.line([(x, 22), (x, 30)], fill=PEMBE_A)
    ok_ucu(d, 23, 4, -math.pi / 2, 5, BEYAZ)
    return im


def ikonlar():
    return {"demir_yumruk_0": duvar_delen(), "demir_yumruk_1": ezici_darbeler(), "demir_yumruk_2": yilmaz_guc(),
            "demir_yumruk_3": son_uyari()}


def portre():
    im, d = portre_zemin("#3a1e48", "#0c0612", "#ff6ab4")
    # arka planda pembe kıvılcımlar
    for (x, y) in [(6, 10), (10, 4), (56, 12), (52, 5)]:
        d.point((x, y), fill=PEMBE_A)
        d.point((x + 1, y + 1), fill=PEMBE)
    # omuzlar: koyu kırmızı deri ceket, yaka
    d.polygon([(2, 63), (8, 46), (56, 46), (62, 63)], fill=renk("#5a1a22"), outline=renk("#8a2a34"))
    d.polygon([(24, 46), (32, 56), (40, 46)], fill=renk("#2a2a32"))
    d.line([(10, 48), (24, 47)], fill=renk("#a03a44"))
    # kafa: açık ten, kararlı bakış, alt dudakta küçük yara, yanakta dövme çizgisi
    d.rectangle([18, 18, 46, 44], fill=renk("#f0c4a4"), outline=renk("#a06a50"))
    d.rectangle([22, 28, 27, 30], fill=renk("#2a4a6a"))
    d.rectangle([37, 28, 42, 30], fill=renk("#2a4a6a"))
    d.line([(21, 25), (28, 27)], fill=renk("#7a2050"), width=2)
    d.line([(36, 27), (43, 25)], fill=renk("#7a2050"), width=2)
    d.line([(28, 39), (36, 39)], fill=renk("#b0505a"))
    d.line([(39, 33), (42, 36)], fill=renk("#4a6a9a"))
    d.line([(42, 33), (39, 36)], fill=renk("#4a6a9a"))
    # pembe kısa saç: yana taranmış, bir yanı kısa kazınmış
    d.rectangle([16, 9, 48, 19], fill=renk("#ff5aa8"))
    d.polygon([(16, 19), (16, 9), (44, 7), (50, 12), (40, 16), (30, 22), (22, 20)], fill=renk("#ff7ab8"))
    d.line([(20, 11), (42, 9)], fill=renk("#ffc0de"))
    d.rectangle([44, 16, 47, 28], fill=renk("#c8407c"))
    d.rectangle([16, 18, 18, 24], fill=renk("#ff5aa8"))
    # iki iri eldiven altta, yumruklar birbirine dayalı
    for x, sag in ((14, True), (50, False)):
        d.rectangle([x - 12, 48, x + 12, 63], fill=CELIK, outline=CELIK_K)
        d.line([(x - 11, 49), (x + 11, 49)], fill=CELIK_A)
        for i in range(4):
            d.rectangle([x - 10 + i * 5, 51, x - 7 + i * 5, 55], fill=CELIK_A, outline=CELIK_K)
        d.ellipse([x - 4, 56, x + 4, 62], fill=PEMBE_A, outline=PEMBE)
    # yumruklar arasında kıvılcım
    for a in range(0, 360, 60):
        r = math.radians(a)
        d.line([(32, 58), (32 + math.cos(r) * 5, 58 + math.sin(r) * 5)], fill=PEMBE_A)
    return im

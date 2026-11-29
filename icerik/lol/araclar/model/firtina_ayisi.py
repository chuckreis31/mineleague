"""Fırtına Ayısı tam modeli (client/model/sampiyon/FirtinaAyisiModeli), 128x128.

Malzemeler (skin ve portreden: kar beyazı kürk, parlak mavi gözler, alında ve sırtta mavi şimşek, koyu mavi-gri pençeler;
biçim ve desen özgün): soğuk gölgeli beyaz kürk (aşağı inen tutam çizgileri), gri-mavi burun ve ağız çevresi, koyu burun
ucu, mavi-gri iç kulak, koyu mavi-gri taban yastıkları ve tırnaklar, kürk tutamlarının uçlarında fırtına mavisi; sırtta
kamburdan kalçaya inen, alnında kısa zikzak şimşek (açık mavi çekirdek, çevresinde parıltı).

Kürk boyayıcısı ve şimşek çizgisi ortak (_doku.kurk_boyayici, _doku.cizgi). Kutu yerleri Java'daki
FirtinaAyisiModeli.YER ile aynı (YER).
"""
from _doku import *

# --- Ton merdivenleri (koyu → açık) --------------------------------------------------------------------------------
KURK = [(58, 70, 100), (92, 106, 136), (130, 144, 172), (164, 177, 200), (196, 206, 224), (220, 228, 240), (238, 242, 249), (252, 253, 255)]
GRI = [(46, 52, 70), (74, 82, 102), (106, 114, 134), (140, 148, 166), (172, 180, 194), (200, 206, 216)]
SIMSEK = [(36, 80, 180), (64, 130, 236), (116, 186, 255), (196, 232, 255)]
TIRNAK = [(22, 28, 46), (38, 48, 72), (58, 72, 104), (82, 98, 134), (116, 134, 170), (156, 172, 204)]
AGIZ = [(30, 12, 22), (54, 22, 36), (82, 36, 52), (112, 54, 70)]
PARLAKLIK = 0.0

YER = {
    "kalca": (0, 25, 13, 8, 10), "karin": (66, 0, 14, 10, 11), "gogus": (0, 0, 19, 11, 14), "kambur": (64, 43, 15, 4, 10),
    "kafa": (0, 80, 11, 9, 9), "burun": (40, 80, 6, 4, 5), "cene": (108, 59, 5, 2, 5), "kulak": (64, 80, 4, 4, 1),
    "yanak": (76, 59, 2, 5, 4), "kol": (46, 25, 7, 11, 7), "on_kol": (74, 25, 6, 11, 6), "sacak": (0, 69, 5, 6, 1),
    "el": (0, 59, 7, 3, 7), "pence": (48, 69, 1, 4, 1), "uyluk": (36, 43, 7, 9, 7), "baldir": (56, 59, 5, 5, 5),
    "ayak": (28, 59, 6, 2, 8), "ayak_tirnak": (60, 69, 1, 1, 2), "kuyruk": (26, 69, 3, 3, 3), "tutam_taban": (12, 69, 3, 2, 4),
    "tutam_uc": (38, 69, 2, 2, 3),
}


def px(img, x, y, ramp, d):
    img.putpixel((x, y), merdiven(ramp, d, x, y) + (255,))


def simsek(img, x0, y0, w, h, noktalar, kalin=False):
    """Zikzak şimşek: _doku.cizgi parıltılı (çekirdek açık mavi, kalın kenarı mavi, dört komşusu mavi parıltı)."""
    cizgi(img, x0, y0, w, h, noktalar, SIMSEK, kalin=kalin, parilti=True)


def uret():
    img = yeni(128, 128)
    Y = YER

    # --- Gövde: beyaz kürk; karın altı ve göğüs önü bir ton koyu (gölgede kalır), sırtta şimşek ------------------------
    boya_kutu(img, Y["kalca"], KURK, kurk_boyayici(5.0, tohum=1), tohum=1)
    boya_kutu(img, Y["karin"], KURK, kurk_boyayici(5.0, tohum=2), tohum=2)
    boya_kutu(img, Y["gogus"], KURK, kurk_boyayici(5.2, tohum=3), tohum=3)
    boya_kutu(img, Y["kambur"], KURK, kurk_boyayici(5.4, tutam=(2, 3), tohum=4), tohum=4)
    for ad in ("karin", "gogus"):                                # göğüs önü ve karın önü: uzun, gri-mavi gölgeli tüy
        x0, y0, w, h = yuzler(Y[ad])["on"]
        fn = kurk_boyayici(4.3, tutam=(1, 5), tohum=5)
        r = random.Random(5)
        for fy in range(h):
            for fx in range(w):
                px(img, x0 + fx, y0 + fy, KURK, fn("on", fx, fy, w, h, r))
    # Şimşek: kamburun tepesinden (üst) arkasına, göğsün arkası, karnın arkası, kalçanın üstü boyunca tek zikzak
    x0, y0, w, h = yuzler(Y["kambur"])["ust"]
    simsek(img, x0, y0, w, h, [(4, 0), (8, 3), (6, 5), (10, 9)], kalin=True)
    x0, y0, w, h = yuzler(Y["kambur"])["arka"]
    simsek(img, x0, y0, w, h, [(5, 0), (8, 1), (6, 2), (9, 3)], kalin=True)
    x0, y0, w, h = yuzler(Y["gogus"])["arka"]
    simsek(img, x0, y0, w, h, [(9, 0), (12, 3), (8, 5), (11, 8), (9, 10)], kalin=True)
    x0, y0, w, h = yuzler(Y["karin"])["arka"]
    simsek(img, x0, y0, w, h, [(7, 0), (4, 3), (8, 6), (6, 9)], kalin=True)
    x0, y0, w, h = yuzler(Y["kalca"])["ust"]
    simsek(img, x0, y0, w, h, [(6, 9), (4, 6), (7, 3), (6, 0)])
    # omuzlarda ince yan dallar
    x0, y0, w, h = yuzler(Y["gogus"])["ust"]
    simsek(img, x0, y0, w, h, [(9, 13), (6, 10), (8, 8), (4, 5)])
    simsek(img, x0, y0, w, h, [(10, 13), (13, 11), (11, 9), (15, 6)])

    # --- Kürk tutamları: taban beyaz, uç fırtına mavisi ---------------------------------------------------------------
    boya_kutu(img, Y["tutam_taban"], KURK, kurk_boyayici(5.6, tutam=(1, 3), tohum=6), tohum=6)
    boya_kutu(img, Y["tutam_uc"], KURK, kurk_boyayici(5.8, tutam=(1, 2), tohum=7), tohum=7)
    for yz, (x0, y0, w, h) in yuzler(Y["tutam_uc"]).items():
        for fx in range(w):
            for fy in range(h):
                if yz == "ust" or fy == 0:
                    px(img, x0 + fx, y0 + fy, SIMSEK, 2.3 if (fx + fy) % 2 else 1.6)
    boya_kutu(img, Y["kuyruk"], KURK, kurk_boyayici(5.4, tutam=(1, 3), tohum=8), tohum=8)

    # --- Kafa: beyaz; alnında şimşek, parlak mavi gözler, göz altı gri gölge -------------------------------------------
    boya_kutu(img, Y["kafa"], KURK, kurk_boyayici(5.4, tutam=(1, 3), tohum=9), tohum=9)
    x0, y0, w, h = yuzler(Y["kafa"])["on"]
    for fx in range(w):                                          # kaş: göz hizasının üstü gölgeli
        px(img, x0 + fx, y0 + 1, KURK, 3.8 if 1 <= fx <= w - 2 else 4.4)
    for gx in (1, w - 3):                                        # gözler: 2x2 parlak mavi, çevresi koyu göz çukuru
        for ox in (-1, 0, 1, 2):
            for oy in (1, 2, 3, 4):
                if 0 <= gx + ox < w:
                    px(img, x0 + gx + ox, y0 + oy, GRI, 1.4 + 0.3 * (oy in (1, 4)))
        img.putpixel((x0 + gx, y0 + 2), SIMSEK[3] + (255,))
        img.putpixel((x0 + gx + 1, y0 + 2), SIMSEK[2] + (255,))
        img.putpixel((x0 + gx, y0 + 3), SIMSEK[2] + (255,))
        img.putpixel((x0 + gx + 1, y0 + 3), SIMSEK[1] + (255,))
    simsek(img, x0, y0, w, h, [(5, 0), (6, 1), (5, 2), (5, 3)])
    x0, y0, w, h = yuzler(Y["kafa"])["ust"]
    simsek(img, x0, y0, w, h, [(5, 8), (3, 6), (6, 4), (4, 2), (5, 0)], kalin=True)
    x0, y0, w, h = yuzler(Y["kafa"])["alt"]
    for fy in range(h):
        for fx in range(w):
            px(img, x0 + fx, y0 + fy, GRI, 2.6)

    # Burun: gri-mavi, koyu burun ucu (üst ön), ağız çizgisi; çene açık gri, üstü ağız içi
    boya_kutu(img, Y["burun"], GRI, kurk_boyayici(4.0, tutam=(1, 2), tohum=10, desen=0.5), tohum=10)
    x0, y0, w, h = yuzler(Y["burun"])["on"]
    for fx in range(1, w - 1):
        img.putpixel((x0 + fx, y0), (22, 22, 34, 255))
        if 1 < fx < w - 2:
            img.putpixel((x0 + fx, y0 + 1), (40, 40, 58, 255))
    img.putpixel((x0 + 2, y0), (90, 96, 120, 255))                # burun ucunda parıltı
    for fx in range(w):
        px(img, x0 + fx, y0 + h - 1, GRI, 0.8 if 0 < fx < w - 1 else 1.6)
    img.putpixel((x0 + w // 2, y0 + 2), GRI[1] + (255,))
    x0, y0, w, h = yuzler(Y["burun"])["ust"]
    for fy in range(h - 2, h):
        for fx in range(1, w - 1):
            px(img, x0 + fx, y0 + fy, GRI, 1.0)
    boya_kutu(img, Y["cene"], GRI, kurk_boyayici(4.3, tutam=(1, 2), tohum=11, desen=0.5), tohum=11)
    x0, y0, w, h = yuzler(Y["cene"])["ust"]
    for fy in range(h):
        for fx in range(w):
            px(img, x0 + fx, y0 + fy, AGIZ, 1.6 + 0.6 * (fx in (1, 2, 3)) - 0.4 * (fy == 0))
    x0, y0, w, h = yuzler(Y["cene"])["on"]
    for fx in range(w):
        px(img, x0 + fx, y0, GRI, 1.0)

    # Kulaklar: yuvarlak (üst köşeler saydam), önü mavi-gri iç kulak
    boya_kutu(img, Y["kulak"], KURK, kurk_boyayici(5.4, tutam=(1, 2), tohum=12, desen=0.4), tohum=12)
    x0, y0, w, h = yuzler(Y["kulak"])["on"]
    for fx in (1, 2):
        for fy in (1, 2, 3):
            px(img, x0 + fx, y0 + fy, GRI, 3.6 - 0.5 * fy)
    for yz in ("on", "arka"):
        x0, y0, w, h = yuzler(Y["kulak"])[yz]
        img.putpixel((x0, y0), (0, 0, 0, 0))
        img.putpixel((x0 + w - 1, y0), (0, 0, 0, 0))
    boya_kutu(img, Y["yanak"], KURK, kurk_boyayici(5.2, tutam=(1, 3), tohum=13), tohum=13)

    # --- Kollar: kürk, ön kolun arkası uzun tüylü, pençe tabanı koyu yastık, tırnak koyu mavi-gri ---------------------------
    boya_kutu(img, Y["kol"], KURK, kurk_boyayici(5.2, tohum=14), tohum=14)
    boya_kutu(img, Y["on_kol"], KURK, kurk_boyayici(5.0, tohum=15), tohum=15)
    boya_kutu(img, Y["sacak"], KURK, kurk_boyayici(5.4, tutam=(1, 6), tohum=16), tohum=16)
    x0, y0, w, h = yuzler(Y["sacak"])["arka"]
    for fx in range(0, w, 2):                                   # saçak ucu: düzensiz (saydam boşluklu) kenar
        img.putpixel((x0 + fx, y0 + h - 1), (0, 0, 0, 0))
    x0, y0, w, h = yuzler(Y["sacak"])["on"]
    for fx in range(1, w, 2):
        img.putpixel((x0 + fx, y0 + h - 1), (0, 0, 0, 0))
    boya_kutu(img, Y["el"], KURK, kurk_boyayici(4.9, tutam=(1, 2), tohum=17), tohum=17)
    x0, y0, w, h = yuzler(Y["el"])["alt"]
    for fy in range(h):
        for fx in range(w):
            yastik = (1 <= fy <= 3 and 1 <= fx <= w - 2) or (fy >= 5 and fx % 2 == 1)
            px(img, x0 + fx, y0 + fy, TIRNAK, 1.6 if yastik else 3.6)
    x0, y0, w, h = yuzler(Y["el"])["on"]
    for fx in range(w):                                         # parmak ayrımları
        if fx in (1, 3, 5):
            px(img, x0 + fx, y0 + h - 1, KURK, 3.0)
    boya_kutu(img, Y["pence"], TIRNAK, kemik_boyayici(uc_yukari=False, taban=2.6, halka=0), tohum=18)
    for yz in ("sag", "on", "sol", "arka"):                      # tırnak ucu: fırtına mavisiyle parlar
        x0, y0, w, h = yuzler(Y["pence"])[yz]
        img.putpixel((x0, y0 + h - 1), SIMSEK[2] + (255,))

    # --- Bacaklar ---------------------------------------------------------------------------------------------------------
    boya_kutu(img, Y["uyluk"], KURK, kurk_boyayici(5.0, tohum=19), tohum=19)
    boya_kutu(img, Y["baldir"], KURK, kurk_boyayici(4.8, tutam=(1, 3), tohum=20), tohum=20)
    boya_kutu(img, Y["ayak"], KURK, kurk_boyayici(4.8, tutam=(1, 2), tohum=21), tohum=21)
    x0, y0, w, h = yuzler(Y["ayak"])["alt"]
    for fy in range(h):
        for fx in range(w):
            yastik = 2 <= fy <= 6 and 1 <= fx <= w - 2 or fy == 0 and fx % 2 == 0
            px(img, x0 + fx, y0 + fy, TIRNAK, 1.6 if yastik else 3.2)
    boya_kutu(img, Y["ayak_tirnak"], TIRNAK, kemik_boyayici(uc_yukari=True, taban=2.8, halka=0), tohum=22)

    kaydet(img, "firtina_ayisi")


if __name__ == "__main__":
    uret()

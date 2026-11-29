"""Kurt Avcı tam modeli (client/model/sampiyon/KurtAvciModeli), 128x128.

Malzemeler (skin ve portreden: gri kürk, koyu gri yele, kızıl savaş boyası, kahverengi deri kayış, kemik toka, beyaz
tırnaklar; biçim ve desen özgün): soğuk gri kürk (aşağı inen tutamlar; göğüs önü ve karın açık gri, sırt koyu), koyu
mavi-gri uzun yele (ense, omuz örtüsü, sırt tutamları, kuyruk ucu), kızıl boya (alında iki pençe izi, gözden yanağa inen
çizgi, üst kollarda iki bant, göğüste üç tırnak izi), açık gri burun ve çene altı, kara burun ucu, kehribar gözler, koyu
kızıl ağız içi, dikişli deri kemer ve bilek sargıları, kemik toka ve dişler.

Kürk boyayıcısı, savaş boyası çizgisi ve deri şerit ortak (_doku.kurk_boyayici, cizgi, deri_serit). Kutu yerleri Java'daki
KurtAvciModeli.YER ile aynı (YER).
"""
from _doku import *

# --- Ton merdivenleri (koyu → açık) --------------------------------------------------------------------------------
KURK = [(44, 44, 54), (66, 66, 78), (92, 92, 104), (118, 118, 130), (144, 143, 154), (170, 168, 176), (194, 192, 198), (218, 216, 220)]
YELE = [(20, 22, 32), (32, 34, 46), (46, 48, 62), (62, 64, 80), (80, 82, 98), (100, 102, 118)]
ACIK = [(90, 90, 100), (118, 118, 128), (146, 146, 154), (172, 172, 178), (198, 196, 200), (222, 220, 222)]
KIZIL = [(92, 10, 18), (140, 18, 28), (190, 30, 40), (226, 64, 64)]
DERI = DERI_MERDIVENI
KEMIK = [(96, 86, 72), (134, 124, 104), (172, 162, 140), (204, 196, 174), (228, 222, 204), (244, 240, 228)]
AGIZ = [(30, 6, 10), (56, 14, 20), (84, 24, 30), (116, 38, 44)]
GOZ_C, GOZ_K = (255, 214, 96), (196, 120, 24)

YER = {
    "kalca": (56, 20, 9, 6, 7), "karin": (48, 0, 9, 8, 7), "kemer": (42, 34, 10, 2, 8), "toka": (0, 56, 3, 3, 1),
    "gogus": (0, 0, 14, 10, 10), "yele": (16, 20, 11, 4, 9), "kafa": (88, 20, 8, 7, 6), "ense": (16, 34, 9, 7, 4),
    "burun": (0, 47, 4, 3, 6), "cene": (98, 34, 4, 2, 7), "dis": (18, 56, 1, 2, 1), "kulak": (116, 47, 3, 5, 1),
    "kol": (102, 0, 5, 10, 5), "on_kol": (0, 20, 4, 10, 4), "el": (88, 47, 5, 2, 5), "pence": (8, 56, 1, 3, 1),
    "uyluk": (80, 0, 5, 9, 6), "baldir": (0, 34, 4, 9, 4), "ayak": (20, 47, 5, 2, 6), "ayak_tirnak": (12, 56, 1, 1, 2),
    "kuyruk1": (42, 47, 3, 3, 5), "kuyruk2": (78, 34, 4, 4, 6), "kuyruk3": (58, 47, 3, 3, 5), "tutam_taban": (74, 47, 2, 3, 5),
    "tutam_uc": (108, 47, 1, 3, 3),
}


def px(img, x, y, ramp, d):
    img.putpixel((x, y), merdiven(ramp, d, x, y) + (255,))


def kurk(taban, **k):
    """Gri kürk: ortak kürk boyayıcısı (_doku.kurk_boyayici), gri merdivende bir basamak koyu taban."""
    return kurk_boyayici(taban, **k)


def boya_cizgi(img, x0, y0, w, h, noktalar, ramp=KIZIL, kalin=False):
    """Kızıl savaş boyası: _doku.cizgi fırça izi (parıltısız)."""
    cizgi(img, x0, y0, w, h, noktalar, ramp, kalin=kalin)



def uret():
    img = yeni(128, 128)
    Y = YER

    # --- Gövde: sırt koyu, göğüs önü ve karın açık gri (uzun tüy), göğüste çapraz kayış ve üç kızıl tırnak izi -------------
    boya_kutu(img, Y["gogus"], KURK, kurk(4.4, tohum=1), tohum=1)
    boya_kutu(img, Y["karin"], KURK, kurk(4.0, tohum=2), tohum=2)
    boya_kutu(img, Y["kalca"], KURK, kurk(3.8, tohum=3), tohum=3)
    for ad, taban in (("gogus", 3.6), ("karin", 3.2)):            # göğüs önü / karın: açık gri, uzun tüy
        x0, y0, w, h = yuzler(Y[ad])["on"]
        fn = kurk_boyayici(taban, tutam=(1, 4), tohum=4)
        r = random.Random(4)
        for fy in range(h):
            for fx in range(w):
                kenar = min(fx, w - 1 - fx)
                ramp = KURK if kenar < 2 else ACIK
                px(img, x0 + fx, y0 + fy, ramp, fn("on", fx, fy, w, h, r) + (0.8 if kenar < 2 else 0))
    for ad in ("gogus", "karin", "kalca"):                         # sırt koyu: arka ve üst yüzün ortası yeleye karışır
        for yz in ("arka", "ust"):
            x0, y0, w, h = yuzler(Y[ad])[yz]
            for fy in range(h):
                for fx in range(w):
                    if abs(fx - (w - 1) / 2) < w * 0.28:
                        c = img.getpixel((x0 + fx, y0 + fy))
                        img.putpixel((x0 + fx, y0 + fy), golge(c, 0.74))
    # çapraz kayış: göğsün önünde sağ omuzdan sol kalçaya (2 piksel), üstte kemik halka
    x0, y0, w, h = yuzler(Y["gogus"])["on"]
    for fy in range(h):
        fx = 2 + round(fy * (w - 5) / (h - 1))
        for ox, d in ((0, 3.4), (1, 2.4), (2, 1.2)):
            if fx + ox < w:
                px(img, x0 + fx + ox, y0 + fy, DERI, d - 0.12 * fy)
        if fy % 3 == 1 and fx + 1 < w:
            img.putpixel((x0 + fx + 1, y0 + fy), DERI[5] + (255,))
    for (hx, hy) in ((3, 1), (4, 1), (3, 2), (4, 2)):
        px(img, x0 + hx, y0 + hy, KEMIK, 4.0 if hy == 1 else 2.6)
    for i, sx in enumerate((8, 10, 12)):                          # üç kızıl tırnak izi (sol göğüs)
        boya_cizgi(img, x0, y0, w, h, [(sx, 1 + i % 2), (sx - 1, 5 + i % 2)])
    x0, y0, w, h = yuzler(Y["gogus"])["arka"]                     # kayışın sırttaki devamı
    for fy in range(h):
        fx = w - 3 - round(fy * (w - 5) / (h - 1))
        for ox, d in ((0, 2.8), (1, 1.8)):
            px(img, x0 + fx + ox, y0 + fy, DERI, d - 0.1 * fy)

    # Kemer: dikişli deri (bel), toka kemik
    boya_kutu(img, Y["kemer"], DERI, lambda y, fx, fy, fw, fh, r: 3.0 + isik(y, fy, fh) + kenar_golgesi(fx, fy, fw, fh, 0.4)
              + (0.9 if y not in ("ust", "alt") and fx % 2 == 0 and fy == 0 else 0), tohum=5)
    for yz in ("on", "sag", "sol", "arka"):
        x0, y0, w, h = yuzler(Y["kemer"])[yz]
        for fx in range(1, w - 1, 2):
            img.putpixel((x0 + fx, y0 + 1), DERI[4] + (255,))
    boya_kutu(img, Y["toka"], KEMIK, kemik_boyayici(uc_yukari=True, taban=3.2, halka=0), tohum=6)
    x0, y0, w, h = yuzler(Y["toka"])["on"]                        # toka: oyuk ortası (halka), kenarı açık
    px(img, x0 + 1, y0 + 1, DERI, 0.6)
    for (tx, ty) in ((0, 0), (2, 0), (0, 2), (2, 2)):
        px(img, x0 + tx, y0 + ty, KEMIK, 4.2)

    # --- Yele: ense, omuz örtüsü, sırt tutamları ve kuyruk ucu koyu mavi-gri, uzun tüy -----------------------------------
    boya_kutu(img, Y["yele"], YELE, kurk_boyayici(3.2, tutam=(1, 4), tohum=7), tohum=7)
    boya_kutu(img, Y["ense"], YELE, kurk_boyayici(3.0, tutam=(1, 4), tohum=8), tohum=8)
    x0, y0, w, h = yuzler(Y["ense"])["on"]                        # ensenin önü yüzün çevresi: daha açık gri yanak tüyü
    for fy in range(h):
        for fx in range(w):
            px(img, x0 + fx, y0 + fy, KURK, 3.4 - 0.15 * fy + (0.6 if fx in (0, w - 1) else 0))
    boya_kutu(img, Y["tutam_taban"], YELE, kurk_boyayici(3.4, tutam=(1, 3), tohum=9), tohum=9)
    boya_kutu(img, Y["tutam_uc"], YELE, kurk_boyayici(2.6, tutam=(1, 2), tohum=10), tohum=10)
    for ad in ("yele", "ense", "tutam_uc"):                       # yele ucu: düzensiz saydam kenar
        for yz in ("arka",):
            x0, y0, w, h = yuzler(Y[ad])[yz]
            for fx in range(0, w, 3):
                img.putpixel((x0 + fx, y0 + h - 1), (0, 0, 0, 0))

    # --- Kafa: gri; alnında iki kızıl pençe izi, kehribar gözler, gözden yanağa inen kızıl çizgi -------------------------
    boya_kutu(img, Y["kafa"], KURK, kurk(4.6, tutam=(1, 3), tohum=11), tohum=11)
    x0, y0, w, h = yuzler(Y["kafa"])["on"]
    for fx in range(w):                                           # kaş gölgesi
        px(img, x0 + fx, y0 + 2, KURK, 2.6 if 0 < fx < w - 1 else 3.2)
    for gx in (1, w - 3):                                         # gözler: 2 piksel kehribar, dışı koyu
        img.putpixel((x0 + gx, y0 + 3), GOZ_C + (255,))
        img.putpixel((x0 + gx + 1, y0 + 3), GOZ_K + (255,))
        px(img, x0 + gx, y0 + 4, KURK, 1.2)
        px(img, x0 + gx + 1, y0 + 4, KURK, 1.6)
    boya_cizgi(img, x0, y0, w, h, [(1, 0), (2, 1)])               # alın: kaşların üstünde iki kızıl çentik
    boya_cizgi(img, x0, y0, w, h, [(6, 0), (5, 1)])
    for fy in range(5, h):                                        # ağız köşesi koyu
        px(img, x0 + 1, y0 + fy, KURK, 2.0)
        px(img, x0 + w - 2, y0 + fy, KURK, 2.0)
    x0, y0, w, h = yuzler(Y["kafa"])["ust"]                       # tepe: iki pençe izi boydan boya
    boya_cizgi(img, x0, y0, w, h, [(2, h - 1), (2, 0)], kalin=True)
    boya_cizgi(img, x0, y0, w, h, [(5, h - 1), (5, 0)], kalin=True)
    for yz, (x0, y0, w, h) in yuzler(Y["kafa"]).items():          # yanaklar: gözden aşağı-geriye inen kızıl çizgi
        if yz == "sag":
            boya_cizgi(img, x0, y0, w, h, [(w - 1, 3), (w - 3, 5), (w - 5, 6)])
        elif yz == "sol":
            boya_cizgi(img, x0, y0, w, h, [(0, 3), (2, 5), (4, 6)])
    x0, y0, w, h = yuzler(Y["kafa"])["alt"]
    for fy in range(h):
        for fx in range(w):
            px(img, x0 + fx, y0 + fy, ACIK, 2.0 + 0.2 * fy)

    # Burun: üstü gri (ortasında kızıl şerit), yanları ve önü açık gri, kara burun ucu, altı ağız tavanı
    boya_kutu(img, Y["burun"], KURK, kurk(4.6, tutam=(1, 2), tohum=12, desen=0.6), tohum=12)
    for yz in ("sag", "sol", "on"):
        x0, y0, w, h = yuzler(Y["burun"])[yz]
        for fy in range(1, h):
            for fx in range(w):
                px(img, x0 + fx, y0 + fy, ACIK, 3.4 - 0.7 * fy)
    x0, y0, w, h = yuzler(Y["burun"])["ust"]
    for fy in range(h):
        px(img, x0 + 1, y0 + fy, KIZIL, 2.0 + 0.3 * (fy % 2))
        px(img, x0 + 2, y0 + fy, KIZIL, 1.5)
    for fx in range(w):                                           # burun ucu (üstün ön satırı) kara
        img.putpixel((x0 + fx, y0 + h - 1), (24, 22, 28, 255))
    x0, y0, w, h = yuzler(Y["burun"])["on"]
    for fx in range(w):
        img.putpixel((x0 + fx, y0), (18, 16, 22, 255))
    img.putpixel((x0 + 1, y0), (70, 70, 84, 255))                 # burunda parıltı
    x0, y0, w, h = yuzler(Y["burun"])["alt"]
    for fy in range(h):
        for fx in range(w):
            px(img, x0 + fx, y0 + fy, AGIZ, 1.2 + (0.9 if fy % 2 == 0 and 0 < fx < w - 1 else 0))
    # Çene: dışı açık gri, üstü ağız içi (dil ortada)
    boya_kutu(img, Y["cene"], ACIK, kurk_boyayici(3.0, tutam=(1, 2), tohum=13, desen=0.6), tohum=13)
    x0, y0, w, h = yuzler(Y["cene"])["ust"]
    for fy in range(h):
        for fx in range(w):
            px(img, x0 + fx, y0 + fy, AGIZ, 2.4 + 0.15 * fy if 0 < fx < w - 1 else 0.8)
    boya_kutu(img, Y["dis"], KEMIK, kemik_boyayici(uc_yukari=False, taban=3.6, halka=0), tohum=14)

    # Kulaklar: dışı koyu, önü (iç kulak) koyu gri-pembe, uç saydam köşeli
    boya_kutu(img, Y["kulak"], KURK, kurk_boyayici(5.0, tutam=(1, 2), tohum=15, desen=0.5), tohum=15)
    for yz, (x0, y0, w, h) in yuzler(Y["kulak"]).items():         # kulak ucu yele rengi (koyu yelenin önünde de okunsun)
        if yz not in ("ust", "alt"):
            for fx in range(w):
                px(img, x0 + fx, y0, YELE, 2.0)
    x0, y0, w, h = yuzler(Y["kulak"])["on"]
    for fy in range(1, h):                                        # iç kulak: koyu gri-pembe, aşağı genişler
        for fx in range(w):
            if fx == w // 2 or fy >= h - 2:
                img.putpixel((x0 + fx, y0 + fy), (118, 86, 94, 255) if fy > 2 else (92, 66, 74, 255))
    for yz in ("on", "arka"):
        x0, y0, w, h = yuzler(Y["kulak"])[yz]
        img.putpixel((x0 + w - 1, y0), (0, 0, 0, 0))

    # --- Kollar: gri kürk; üst kolda iki kızıl bant, bilekte deri sargı, el koyu, tırnaklar beyaz ------------------------
    boya_kutu(img, Y["kol"], KURK, kurk(4.4, tohum=16), tohum=16)
    for yz in ("sag", "sol", "on", "arka"):
        x0, y0, w, h = yuzler(Y["kol"])[yz]
        if yz == "arka":
            continue
        for fx in range(w):                                       # tek bant, kenarı fırça izi gibi düzensiz
            px(img, x0 + fx, y0 + 3, KIZIL, 2.2 + 0.4 * (fx % 2))
            if gur(fx, YUZLER.index(yz), 31) > 0.55:
                px(img, x0 + fx, y0 + 4, KIZIL, 1.4)
    boya_kutu(img, Y["on_kol"], KURK, kurk(4.2, tohum=17), tohum=17)
    for yz in ("sag", "sol", "on", "arka"):
        x0, y0, w, h = yuzler(Y["on_kol"])[yz]
        deri_serit(img, x0, y0, w, h, (h - 4, h - 3, h - 2))
    boya_kutu(img, Y["el"], KURK, kurk(3.0, tutam=(1, 2), tohum=18), tohum=18)
    x0, y0, w, h = yuzler(Y["el"])["alt"]
    for fy in range(h):
        for fx in range(w):
            px(img, x0 + fx, y0 + fy, YELE, 1.0 if 1 <= fy <= 3 and 0 < fx < w - 1 else 2.2)
    boya_kutu(img, Y["pence"], KEMIK, kemik_boyayici(uc_yukari=False, taban=3.4, halka=0), tohum=19)

    # --- Bacaklar: uyluk koyu gri, baldır ve ayak gri, taban yastığı koyu, tırnak beyaz -------------------------------------
    boya_kutu(img, Y["uyluk"], KURK, kurk(4.0, tohum=20), tohum=20)
    x0, y0, w, h = yuzler(Y["uyluk"])["on"]                       # uyluk önünde bir kızıl çizgi
    boya_cizgi(img, x0, y0, w, h, [(1, 2), (3, 5)])
    boya_kutu(img, Y["baldir"], KURK, kurk(4.2, tutam=(1, 3), tohum=21), tohum=21)
    boya_kutu(img, Y["ayak"], KURK, kurk(4.0, tutam=(1, 2), tohum=22), tohum=22)
    x0, y0, w, h = yuzler(Y["ayak"])["alt"]
    for fy in range(h):
        for fx in range(w):
            px(img, x0 + fx, y0 + fy, YELE, 0.8 if 1 <= fy <= 4 and 0 < fx < w - 1 else 2.0)
    x0, y0, w, h = yuzler(Y["ayak"])["ust"]                       # parmak ayrımları (ön = alt satırlar)
    for fy in range(h - 2, h):
        for fx in (1, 3):
            px(img, x0 + fx, y0 + fy, KURK, 2.0)
    boya_kutu(img, Y["ayak_tirnak"], KEMIK, kemik_boyayici(uc_yukari=True, taban=3.2, halka=0), tohum=23)

    # --- Kuyruk: gri kök, gür orta, koyu (yele rengi) uç; altı açık --------------------------------------------------------
    boya_kutu(img, Y["kuyruk1"], KURK, kurk(4.0, tutam=(1, 3), tohum=24), tohum=24)
    boya_kutu(img, Y["kuyruk2"], KURK, kurk(4.4, tutam=(1, 3), tohum=25), tohum=25)
    boya_kutu(img, Y["kuyruk3"], YELE, kurk_boyayici(3.4, tutam=(1, 3), tohum=26), tohum=26)
    for ad in ("kuyruk1", "kuyruk2"):
        x0, y0, w, h = yuzler(Y[ad])["alt"]
        for fy in range(h):
            for fx in range(w):
                px(img, x0 + fx, y0 + fy, ACIK, 2.2 + 0.4 * ((fx + fy) % 2))
    for yz in ("sag", "sol", "ust"):                              # kuyruk2'nin ucu yeleye döner
        x0, y0, w, h = yuzler(Y["kuyruk2"])[yz]
        for fy in range(h):
            for fx in range(w):
                t = fx if yz != "ust" else fy
                n = w if yz != "ust" else h
                if (yz == "sag" and t >= n - 2) or (yz == "sol" and t <= 1) or (yz == "ust" and t <= 1):
                    c = img.getpixel((x0 + fx, y0 + fy))
                    img.putpixel((x0 + fx, y0 + fy), golge(c, 0.62))

    kaydet(img, "kurt_avci")


if __name__ == "__main__":
    uret()

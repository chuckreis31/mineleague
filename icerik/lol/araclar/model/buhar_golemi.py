"""Buhar Golemi tam modeli (client/model/sampiyon/BuharGolemiModeli), 128x128.

Malzemeler (skin ve portreden: pirinç / altın sarısı gövde, koyu gri demir uzuvlar, yuvarlak sarı gözler, kara ızgara ağız,
bacadan beyaz buhar, göğüste basınç göstergesi; biçim ve desen özgün): cilalı pirinç levhalar (yan yüzde dikey parlama
şeridi, levha ek yerleri ve perçin sıraları, alt kenarda yeşil pas), koyu demir (fırçalanmış, kenarda turuncu pas), kauçuk
körük, çelik piston çubuğu, bakır bobin ve mavi-beyaz kıvılcım, sarı mercek gözler, kor ızgaralı ocak, beyaz buhar.

Metal boyayıcısı (metal_boyayici: ton merdivenli, levha + perçin) ve pas_ekle bu dosyada: ortaklaşmaya aday. Kutu
yerleri Java'daki BuharGolemiModeli.YER ile aynı (YER).
"""
from _doku import *

# --- Ton merdivenleri (koyu → açık) --------------------------------------------------------------------------------
PIRINC = [(50, 30, 12), (84, 54, 20), (122, 82, 30), (160, 112, 40), (194, 146, 54), (220, 178, 76), (238, 206, 112),
          (252, 234, 166)]
DEMIR = [(24, 26, 32), (40, 43, 50), (60, 64, 72), (84, 88, 96), (110, 114, 122), (138, 142, 148), (170, 174, 178),
         (204, 206, 208)]
PAS = [(56, 28, 14), (92, 46, 20), (128, 68, 30), (160, 94, 44)]
PATINA = [(36, 70, 60), (54, 100, 84), (84, 136, 112), (120, 168, 140)]
SARI = [(110, 72, 0), (196, 146, 10), (255, 212, 40), (255, 244, 150)]
BAKIR = [(70, 28, 14), (120, 52, 24), (168, 84, 40), (206, 122, 64), (234, 164, 104)]
KIVILCIM = [(40, 90, 200), (96, 160, 255), (180, 220, 255), (240, 250, 255)]
KOR = [(90, 20, 6), (170, 52, 10), (238, 110, 24), (255, 180, 70), (255, 230, 150)]
BUHAR = [(140, 146, 156), (176, 182, 190), (206, 210, 216), (230, 233, 236), (248, 249, 251)]
KAUCUK = [(18, 16, 16), (30, 28, 28), (46, 42, 40), (64, 60, 56), (86, 80, 74)]

YER = {
    "kazan": (0, 0, 18, 15, 12), "kazan2": (60, 0, 15, 15, 15), "kapak": (0, 27, 13, 2, 11), "kafa": (48, 30, 10, 8, 9),
    "cene": (0, 40, 8, 3, 6), "goz": (118, 30, 4, 4, 1), "gosterge": (84, 48, 5, 5, 1), "ibre": (120, 0, 1, 3, 0),
    "kulak": (120, 4, 1, 3, 3), "baca": (28, 40, 3, 6, 3), "baca_ucu": (86, 43, 4, 1, 4), "buhar1": (68, 47, 4, 4, 4),
    "buhar2": (48, 47, 5, 5, 5), "boru": (120, 10, 2, 8, 2), "kalca": (28, 57, 10, 5, 7), "karin": (96, 48, 8, 5, 6),
    "omuz": (0, 49, 7, 7, 7), "kol": (62, 57, 3, 8, 3), "on_kol": (74, 59, 7, 11, 7), "cubuk": (120, 20, 2, 8, 2),
    "el": (86, 30, 8, 5, 8), "parmak": (102, 67, 2, 4, 2), "bobin": (0, 77, 10, 1, 10), "uyluk": (0, 63, 5, 7, 5),
    "baldir": (40, 77, 6, 7, 6), "ayak": (64, 77, 7, 3, 9), "ocak": (102, 59, 8, 6, 2),
}


def px(img, x, y, ramp, d):
    img.putpixel((x, y), merdiven(ramp, d, x, y) + (255,))


def metal_boyayici(taban=4.2, levha=6, percin=3, parlama=0.9, ek_yeri=1.1, tohum=0, firca=0.12):
    """Metal (boya_kutu için; ton merdiveniyle): yan yüzlerde yukarıdan aşağı ışık, dikey cilalı parlama şeridi (yüzün
    üçte birinde) ve karşısında koyu yansıma; her `levha` satırda bir yatay ek yeri (koyu çizgi, altında parlak kenar) ve
    ek yerinin altındaki satırda `percin` aralıkla perçin (parlak nokta, altı gölge); üst yüz ortası parlak kubbe; ince
    yatay fırça izi. levha=0: eksiz tek levha (çubuk, küçük parça)."""
    def fn(y, fx, fy, fw, fh, r):
        d = taban + isik(y, fy, fh) * 0.8 + kenar_golgesi(fx, fy, fw, fh, 0.5)
        if y in ("ust", "alt"):
            if y == "ust":
                cx, cy = (fw - 1) / 2, (fh - 1) / 2
                d += parlama * 0.8 * max(0.0, 1 - ((fx - cx) ** 2 + (fy - cy) ** 2) ** 0.5 / max(1.0, min(fw, fh) / 2))
        else:
            if fw >= 3:
                parla = fw // 3
                if fx == parla:
                    d += parlama
                elif abs(fx - parla) == 1:
                    d += parlama * 0.45
                elif fx == fw - 1 - parla // 2:
                    d -= 0.45
            if levha and fh > levha:
                if fy % levha == levha - 1 and fy < fh - 1:
                    d -= ek_yeri
                elif fy % levha == 0 and fy > 0:
                    d += 0.45
                    if percin and (fx % percin == 1) and 0 < fx < fw - 1:
                        d += 1.3
                elif fy % levha == 1 and fy > 1 and percin and fx % percin == 1 and 0 < fx < fw - 1:
                    d -= 0.7
        if firca and gur(fx // 3, fy, tohum + YUZLER.index(y)) > 0.85:
            d -= firca * 2
        if r.random() < 0.03:
            d += r.choice((-0.5, 0.5))
        return d
    return fn


def pas_ekle(img, yer, ramp, tohum, yogunluk=0.18, alt_satir=3, yanlar=("sag", "on", "sol", "arka"), dagin=0.35):
    """Pas / küf lekesi: yan yüzlerin alt satırlarında (aşağı doğru yoğunlaşan) ve (dagin > 0) yüzeyde seyrek benek."""
    r = random.Random(tohum)
    yz = yuzler(yer)
    for ad in yanlar:
        if ad not in yz:
            continue
        x0, y0, w, h = yz[ad]
        for fy in range(h):
            alt = fy >= h - alt_satir
            for fx in range(w):
                olasi = yogunluk * (1.6 if alt else dagin) * (1 + (fy - (h - alt_satir)) * 0.3 if alt else 1)
                if gur(fx, fy, tohum + YUZLER.index(ad)) < olasi:
                    px(img, x0 + fx, y0 + fy, ramp, 1.6 + r.uniform(-0.8, 1.0))


def yuz_doldur(img, yer, yz, fn):
    """Bir yüzü fn(fx, fy, w, h) → (ramp, değer) | None ile boya."""
    x0, y0, w, h = yuzler(yer)[yz]
    for fy in range(h):
        for fx in range(w):
            sonuc = fn(fx, fy, w, h)
            if sonuc is not None:
                px(img, x0 + fx, y0 + fy, *sonuc)


def uret():
    img = yeni(128, 128)
    Y = YER

    # --- Kazan: pirinç levhalar, perçin bantları, altta yeşil pas; arkada kor ızgaralı ocak ve borular ----------------------
    boya_kutu(img, Y["kazan"], PIRINC, metal_boyayici(4.3, levha=5, percin=3, tohum=1), tohum=1)
    boya_kutu(img, Y["kazan2"], PIRINC, metal_boyayici(4.5, levha=5, percin=3, tohum=2), tohum=2)
    for ad, t in (("kazan", 3), ("kazan2", 4)):
        pas_ekle(img, Y[ad], PATINA, t, yogunluk=0.1, alt_satir=2, dagin=0)
        for yz in ("sag", "on", "sol", "arka"):                 # iki demir kuşak bandı (perçinli): kazan diye okunsun
            yuz_doldur(img, Y[ad], yz, lambda fx, fy, w, h: (DEMIR, 3.6 + 0.9 * (fy == 3) - 0.9 * (fy == 4)
                                                             + (1.6 if fy == 3 and fx % 3 == 1 else 0)) if fy in (3, 4, 11, 12) else None)
    boya_kutu(img, Y["kapak"], DEMIR, metal_boyayici(3.8, levha=0, tohum=5), tohum=5)
    pas_ekle(img, Y["kapak"], PAS, 6, yogunluk=0.12, alt_satir=1)
    boya_kutu(img, Y["ocak"], DEMIR, metal_boyayici(3.4, levha=0, tohum=7), tohum=7)
    yuz_doldur(img, Y["ocak"], "arka", lambda fx, fy, w, h: (KOR, 2.6 + 0.9 * (fy in (2, 3)) - 0.4 * (fy == 4))
               if 0 < fx < w - 1 and 0 < fy < h - 1 and fx % 2 == 1 else (DEMIR, 1.2) if 0 < fx < w - 1 and 0 < fy < h - 1 else None)
    boya_kutu(img, Y["boru"], PIRINC, metal_boyayici(4.0, levha=3, percin=0, tohum=8), tohum=8)
    yuz_doldur(img, Y["boru"], "ust", lambda fx, fy, w, h: (KAUCUK, 0.5))     # boru ağzı: is
    pas_ekle(img, Y["boru"], PATINA, 9, yogunluk=0.08, alt_satir=2)

    # --- Basınç göstergesi: pirinç çerçeve, beyaz kadran, yeşil-sarı-kırmızı yay; kırmızı ibre --------------------------------
    boya_kutu(img, Y["gosterge"], PIRINC, metal_boyayici(5.0, levha=0, tohum=10), tohum=10)

    def kadran(fx, fy, w, h):
        if fx in (0, w - 1) or fy in (0, h - 1):
            return (PIRINC, 6.2 if fy == 0 else 3.4)
        if fy == 1:
            return ((70, 170, 60), (240, 200, 40), (220, 50, 30))[fx - 1], None
        return (BUHAR, 4.4 - 0.6 * (fy == 3))
    x0, y0, w, h = yuzler(Y["gosterge"])["on"]
    for fy in range(h):
        for fx in range(w):
            k = kadran(fx, fy, w, h)
            if k[1] is None:
                img.putpixel((x0 + fx, y0 + fy), k[0] + (255,))
            else:
                px(img, x0 + fx, y0 + fy, *k)
    img.putpixel((x0 + 2, y0 + 2), (40, 30, 30, 255))             # ibre mili
    for yz, (x0, y0, w, h) in yuzler(Y["ibre"]).items():
        for fy in range(h):
            for fx in range(w):
                img.putpixel((x0 + fx, y0 + fy), ((236, 48, 32) if fy < h - 1 else (60, 30, 30)) + (255,))

    # --- Kafa: pirinç kutu, yan cıvatalar; yuvarlak sarı mercekler; ızgara ağız; tüten baca -----------------------------------
    boya_kutu(img, Y["kafa"], PIRINC, metal_boyayici(4.6, levha=4, percin=3, tohum=11), tohum=11)
    pas_ekle(img, Y["kafa"], PATINA, 12, yogunluk=0.08, alt_satir=1, dagin=0)
    x0, y0, w, h = yuzler(Y["kafa"])["on"]
    for fx in range(w):                                           # alın: koyu kaş şeridi (göz üstü gölge)
        px(img, x0 + fx, y0, PIRINC, 2.4)
    boya_kutu(img, Y["goz"], DEMIR, metal_boyayici(3.0, levha=0, tohum=13), tohum=13)

    def mercek(fx, fy, w, h):
        kose = fx in (0, w - 1) and fy in (0, h - 1)
        if kose:
            return (DEMIR, 1.0)
        if fx == 1 and fy == 1:
            return (SARI, 3.4)
        return (SARI, 2.3 - 0.6 * (fy == h - 1) + 0.4 * (fy == 0))
    yuz_doldur(img, Y["goz"], "on", mercek)
    boya_kutu(img, Y["cene"], DEMIR, metal_boyayici(3.6, levha=0, tohum=14), tohum=14)
    yuz_doldur(img, Y["cene"], "on", lambda fx, fy, w, h: (KAUCUK, 0.3 + 0.4 * (fy == 0))
               if 0 < fx < w - 1 and fx % 2 == 1 else (DEMIR, 4.6 - 1.0 * (fy == h - 1)))
    yuz_doldur(img, Y["cene"], "ust", lambda fx, fy, w, h: (KAUCUK, 0.4))
    boya_kutu(img, Y["kulak"], DEMIR, metal_boyayici(4.0, levha=0, parlama=1.2, tohum=15), tohum=15)
    for yz in ("sag", "sol"):                                     # cıvata başı: altıgen çevre, ortada yarık
        yuz_doldur(img, Y["kulak"], yz, lambda fx, fy, w, h: (DEMIR, 2.0) if fx == 1 and fy == 1 else
                   (DEMIR, 5.4 - 0.8 * fy - 0.6 * fx) if not (fx in (0, w - 1) and fy in (0, h - 1)) else (DEMIR, 2.6))
    boya_kutu(img, Y["baca"], DEMIR, metal_boyayici(3.2, levha=3, percin=2, tohum=16), tohum=16)
    pas_ekle(img, Y["baca"], PAS, 17, yogunluk=0.2, alt_satir=2)
    boya_kutu(img, Y["baca_ucu"], PIRINC, metal_boyayici(4.8, levha=0, tohum=18), tohum=18)
    yuz_doldur(img, Y["baca_ucu"], "ust", lambda fx, fy, w, h: (KAUCUK, 0.2) if 0 < fx < w - 1 and 0 < fy < h - 1 else None)

    # --- Buhar bulutları: yumuşak beyaz, altı gri ----------------------------------------------------------------------------
    def bulut(y, fx, fy, fw, fh, r):
        d = 3.0 + isik(y, fy, fh) * 0.9 + (0.6 if gur(fx, fy, 50 + YUZLER.index(y)) > 0.6 else 0)
        if y not in ("ust", "alt") and fx in (0, fw - 1) and fy in (0, fh - 1):
            d -= 1.2
        return d
    boya_kutu(img, Y["buhar1"], BUHAR, bulut, tohum=19)
    boya_kutu(img, Y["buhar2"], BUHAR, bulut, tohum=20)

    # --- Bel ve kalça: kauçuk körük (yatay kıvrım), demir kalça -----------------------------------------------------------
    boya_kutu(img, Y["karin"], KAUCUK, lambda y, fx, fy, fw, fh, r: 2.4 + (1.1 if fy % 2 == 0 else -0.8) + isik(y, fy, fh) * 0.4
              if y not in ("ust", "alt") else 1.5, tohum=21)
    boya_kutu(img, Y["kalca"], DEMIR, metal_boyayici(3.8, levha=0, tohum=22), tohum=22)
    pas_ekle(img, Y["kalca"], PAS, 23, yogunluk=0.18, alt_satir=2)
    yuz_doldur(img, Y["kalca"], "on", lambda fx, fy, w, h: (PIRINC, 5.2 - 0.8 * fy) if 3 <= fx <= 6 and 1 <= fy <= 3 else None)

    # --- Kollar: pirinç omuz kubbesi, çelik üst kol, pirinç ön kol (iki demir bant), çelik piston, demir el -------------------
    boya_kutu(img, Y["omuz"], PIRINC, metal_boyayici(4.7, levha=3, percin=2, parlama=1.1, tohum=24), tohum=24)
    boya_kutu(img, Y["kol"], DEMIR, metal_boyayici(4.6, levha=0, parlama=1.3, tohum=25), tohum=25)
    boya_kutu(img, Y["on_kol"], PIRINC, metal_boyayici(4.4, levha=0, tohum=26), tohum=26)
    for yz in ("sag", "on", "sol", "arka"):
        yuz_doldur(img, Y["on_kol"], yz, lambda fx, fy, w, h: (DEMIR, 3.4 + 1.0 * (fy in (1, 7)) - 0.8 * (fy in (3, 9)) +
                                                            (1.4 if fx % 2 == 1 and fy in (2, 8) else 0))
                   if fy in (1, 2, 3, 7, 8, 9) else None)
    pas_ekle(img, Y["on_kol"], PATINA, 27, yogunluk=0.08, alt_satir=1, dagin=0)
    boya_kutu(img, Y["cubuk"], DEMIR, metal_boyayici(5.6, levha=0, parlama=1.4, firca=0, tohum=28), tohum=28)
    boya_kutu(img, Y["el"], DEMIR, metal_boyayici(3.8, levha=0, tohum=29), tohum=29)
    pas_ekle(img, Y["el"], PAS, 30, yogunluk=0.12, alt_satir=1, dagin=0.1)
    boya_kutu(img, Y["parmak"], DEMIR, metal_boyayici(4.0, levha=0, tohum=31), tohum=31)
    for yz in ("sag", "on", "sol", "arka"):                     # parmak ucu: pirinç yüksük, orta boğum çizgisi
        yuz_doldur(img, Y["parmak"], yz, lambda fx, fy, w, h: (PIRINC, 5.0 - 0.8 * (fy == h - 1)) if fy >= h - 1 else
                   (DEMIR, 2.0) if fy == 1 else None)
    yuz_doldur(img, Y["parmak"], "alt", lambda fx, fy, w, h: (PIRINC, 3.6))

    # --- Bobin (görünüş bayrağı): bakır sargı, mavi-beyaz kıvılcımlar ----------------------------------------------------------
    boya_kutu(img, Y["bobin"], BAKIR, lambda y, fx, fy, fw, fh, r: 2.4 + isik(y, fy, fh) * 0.6 + (0.9 if (fx + fy) % 2 == 0 else -0.4),
              tohum=32)
    r = random.Random(33)
    for yz, (x0, y0, w, h) in yuzler(Y["bobin"]).items():
        for i in range(max(1, w * h // 6)):
            fx, fy = r.randrange(w), r.randrange(h)
            img.putpixel((x0 + fx, y0 + fy), KIVILCIM[r.choice((2, 3, 3))] + (255,))

    # --- Bacaklar: demir uyluk, pirinç baldır (diz mafsalı), ağır demir çizme, pirinç burunluk -------------------------------
    boya_kutu(img, Y["uyluk"], DEMIR, metal_boyayici(3.9, levha=0, tohum=34), tohum=34)
    boya_kutu(img, Y["baldir"], PIRINC, metal_boyayici(4.3, levha=3, percin=2, tohum=35), tohum=35)
    yuz_doldur(img, Y["baldir"], "on", lambda fx, fy, w, h: (DEMIR, 4.2 + 1.0 * (fx in (2, 3)) - 0.6 * (fy == 1)) if fy < 2 else None)
    pas_ekle(img, Y["baldir"], PATINA, 36, yogunluk=0.1, alt_satir=2, dagin=0)
    boya_kutu(img, Y["ayak"], DEMIR, metal_boyayici(3.6, levha=0, tohum=37), tohum=37)
    yuz_doldur(img, Y["ayak"], "on", lambda fx, fy, w, h: (PIRINC, 5.0 - 0.9 * fy))
    yuz_doldur(img, Y["ayak"], "ust", lambda fx, fy, w, h: (PIRINC, 5.4 - 0.3 * fy) if fy < 3 else None)
    pas_ekle(img, Y["ayak"], PAS, 38, yogunluk=0.2, alt_satir=1)

    kaydet(img, "buhar_golemi")


if __name__ == "__main__":
    uret()

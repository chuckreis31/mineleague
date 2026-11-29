"""Taş Dev tam modeli (client/model/sampiyon/TasDevModeli), 128x128.

Malzemeler (skin ve portreden: sıcak gri-kahve kaya, lav turuncusu göz ve çatlaklar; biçim ve desen özgün): üst üste
yığılmış kaya blokları (her yüzde düzensiz taş hücreleri, aralarında koyu derz çatlakları, hücrenin üst kenarı aşınmış ve
açık, altı gölgeli), üst yüzlerde ve üst kenarlardan sarkan yosun, gövdede ve kollarda parlayan lav çatlakları, kaş
kayasının altında lav göz yarıkları, ağız yarığında kor. Taş kalkan (görünüş bayrağı) açık benekli, soluk taş levhalar.

Taş boyayıcısı (tas_boyayici) ve yosun (yosun_ekle) bu dosyada: ortaklaşmaya aday. Kutu yerleri Java'daki TasDevModeli.YER ile
aynı (YER).
"""
from _doku import *

# --- Ton merdivenleri (koyu → açık) --------------------------------------------------------------------------------
TAS = [(34, 29, 26), (54, 47, 41), (76, 67, 58), (100, 89, 77), (124, 112, 97), (148, 135, 117), (172, 160, 140),
       (196, 186, 166), (216, 208, 190)]
ACIK_TAS = [(70, 66, 70), (100, 96, 98), (130, 126, 126), (158, 154, 150), (184, 180, 174), (208, 204, 196), (228, 224, 216)]
LAV = [(110, 26, 8), (190, 60, 12), (246, 116, 28), (255, 178, 70), (255, 226, 150)]
YOSUN = [(34, 52, 26), (52, 76, 34), (74, 102, 44), (100, 128, 56), (130, 152, 72)]
LAV_RENK, LAV_ORTA = (250, 120, 30), (255, 196, 96)

YER = {
    "gogus": (0, 0, 22, 12, 15), "kafa": (74, 0, 11, 9, 9), "kas": (74, 18, 12, 3, 3), "karin": (0, 27, 16, 10, 12),
    "kalca": (56, 27, 14, 7, 10), "cene": (0, 49, 10, 3, 8), "omuz": (36, 49, 11, 7, 10), "omuz2": (78, 49, 7, 5, 7),
    "kol": (0, 66, 8, 11, 8), "on_kol": (32, 66, 9, 11, 9), "el": (68, 66, 10, 8, 10), "uyluk": (0, 86, 7, 8, 7),
    "baldir": (28, 86, 6, 6, 6), "ayak": (52, 86, 8, 3, 9), "diken": (86, 86, 4, 6, 4), "diken_uc": (102, 86, 2, 4, 2),
    "diken_k": (110, 86, 3, 4, 3), "diken_k_uc": (110, 94, 2, 3, 2), "dis": (110, 100, 1, 2, 1), "parmak": (0, 101, 9, 5, 2),
    "gogus_kabuk": (0, 109, 16, 10, 2), "kol_kabuk": (36, 109, 10, 6, 10), "kambur": (78, 109, 16, 5, 8), "tas": (106, 49, 5, 5, 5),
}


def px(img, x, y, ramp, d):
    img.putpixel((x, y), merdiven(ramp, d, x, y) + (255,))


def tas_boyayici(taban=4.2, hucre=22, derz=1.3, tohum=0, asinma=0.9, parlaklik=0.0):
    """Kaya (boya_kutu için; ton merdiveniyle): her yüzde düzensiz taş hücreleri (yüz başına tohumlu Voronoi; hucre: bir
    taşın ortalama alanı, piksel²), hücreler arası koyu derz çatlağı (derz basamak), hücrenin üst kenarı aşınmış / açık,
    alt kenarı gölgeli (yığılmış taş hacmi), hücre başına ton farkı; yüz kenarları aşınmış (üst kenar açık, alt koyu).
    Pürüzlü yüzey için az benek. Desen genliği basamaktan büyük (yuvarlamada kaybolmasın)."""
    tohumlar = {}

    def hucreler(y, fw, fh):
        anahtar = (y, fw, fh)
        if anahtar not in tohumlar:
            r = random.Random(tohum * 7919 + YUZLER.index(y) * 131 + fw * 17 + fh)
            n = max(1, round(fw * fh / hucre))
            tohumlar[anahtar] = [(r.uniform(-0.5, fw - 0.5), r.uniform(-0.5, fh - 0.5), r.uniform(-0.45, 0.45)) for _ in range(n)]
        return tohumlar[anahtar]

    def fn(y, fx, fy, fw, fh, r):
        d = taban + parlaklik + isik(y, fy, fh) * 0.8 + kenar_golgesi(fx, fy, fw, fh, 0.4)
        # aşınmış kenar: yan yüzün üst satırı ve köşe sütunlarının üstü açık (yontulmuş kenar ışığı yakalar)
        if y not in ("ust", "alt") and fy == 0:
            d += asinma * 0.8
        hs = hucreler(y, fw, fh)
        uzak = sorted((((fx - sx) ** 2 + ((fy - sy) * 1.3) ** 2) ** 0.5, sx, sy, t) for sx, sy, t in hs)
        if len(uzak) > 1 and uzak[1][0] - uzak[0][0] < 0.7:
            return d - derz
        _, sx, sy, t = uzak[0]
        d += t
        if y not in ("ust", "alt"):
            # taşın üstü (derzin hemen altı) aşınmış açık, altı gölgeli
            ust_derz = len(uzak) > 1 and uzak[1][2] < sy and uzak[1][0] - uzak[0][0] < 2.0
            d += 0.5 * asinma if (fy < sy - 0.5 and ust_derz) else (-0.35 if fy > sy + 1 else 0)
        if r.random() < 0.025:
            d += r.choice((-0.7, 0.5))
        return d
    return fn


def yosun_ekle(img, yer, tohum, ust=True, sarkma=2, yogunluk=0.55, yanlar=("sag", "on", "sol", "arka")):
    """Yosun: üst yüzde benekli kümeler, yan yüzlerin üst satırlarından sarkan düzensiz saçak (sarkma satır)."""
    r = random.Random(tohum)
    yz = yuzler(yer)
    if ust and "ust" in yz:
        x0, y0, w, h = yz["ust"]
        for fy in range(h):
            for fx in range(w):
                if gur(fx // 2, fy // 2, tohum) < yogunluk:
                    px(img, x0 + fx, y0 + fy, YOSUN, 2.6 + r.uniform(-0.8, 0.9))
    for ad in yanlar:
        if ad not in yz:
            continue
        x0, y0, w, h = yz[ad]
        for fx in range(w):
            if gur(fx, 7, tohum + YUZLER.index(ad)) > yogunluk + 0.1:
                continue
            boy = min(h, 1 + r.randint(0, sarkma))
            for fy in range(boy):
                px(img, x0 + fx, y0 + fy, YOSUN, 2.4 - 0.7 * fy + r.uniform(-0.4, 0.4))


def lav(img, yer, yuz_adi, sayi, tohum, uzun=(3, 7)):
    """Lav çatlağı: yüzün içinde aşağı doğru kırılan çizgi(ler); çekirdek parlak turuncu (her üçüncü piksel sarımsı),
    iki yanı koyulaşmış taş (çatlağın derinliği). Adımlar çoğunlukla düşey (çapraz basamak dama gibi okunuyordu)."""
    x0, y0, w, h = yuzler(yer)[yuz_adi]
    r = random.Random(tohum)
    for _ in range(sayi):
        x, y = r.randrange(1, max(2, w - 1)), r.randrange(0, max(1, h // 3))
        nok = [(x, y)]
        for _ in range(r.randint(*uzun) // 2 + 1):
            x = max(0, min(w - 1, x + r.choice((-1, 0, 0, 1))))
            y = min(h - 1, y + r.randint(1, 2))
            nok.append((x, y))
        yol = cizgi_yolu(nok)
        for fx, fy in yol:
            for ox in (-1, 1):
                if 0 <= fx + ox < w and (fx + ox, fy) not in yol:
                    c = img.getpixel((x0 + fx + ox, y0 + fy))
                    img.putpixel((x0 + fx + ox, y0 + fy), golge(c, 0.62))
        for i, (fx, fy) in enumerate(yol):
            img.putpixel((x0 + fx, y0 + fy), (LAV[3] if i % 3 == 1 else LAV[2]) + (255,))


def uret():
    img = yeni(128, 128)
    Y = YER

    # --- Gövde: kaya blokları, göğüste ve karında lav çatlakları, sırtta yosun ------------------------------------------
    boya_kutu(img, Y["gogus"], TAS, tas_boyayici(4.7, hucre=28, tohum=1), tohum=1)
    boya_kutu(img, Y["karin"], TAS, tas_boyayici(4.4, hucre=24, tohum=2), tohum=2)
    boya_kutu(img, Y["kalca"], TAS, tas_boyayici(4.2, hucre=20, tohum=3), tohum=3)
    boya_kutu(img, Y["kambur"], TAS, tas_boyayici(4.9, hucre=24, tohum=4), tohum=4)
    lav(img, Y["gogus"], "on", 2, 11, uzun=(4, 8))
    lav(img, Y["gogus"], "sag", 2, 12)
    lav(img, Y["gogus"], "sol", 2, 13)
    lav(img, Y["gogus"], "arka", 3, 14, uzun=(4, 7))
    lav(img, Y["karin"], "on", 3, 15, uzun=(3, 6))
    lav(img, Y["karin"], "arka", 2, 16)
    lav(img, Y["kalca"], "on", 1, 17)
    yosun_ekle(img, Y["kambur"], 21, sarkma=2)
    yosun_ekle(img, Y["gogus"], 22, sarkma=1, yogunluk=0.4)

    # --- Kafa: küt kaya, kaşın altında lav göz yarıkları, ağız yarığında kor; çene ve dişler -----------------------------
    boya_kutu(img, Y["kafa"], TAS, tas_boyayici(4.8, hucre=20, tohum=5), tohum=5)
    x0, y0, w, h = yuzler(Y["kafa"])["on"]
    for fy in (2, 3, 4, 5):                                       # göz çukuru: kaşın gölgesi
        for fx in range(1, w - 1):
            px(img, x0 + fx, y0 + fy, TAS, 1.6 if fy < 5 else 2.4)
    for gx in (1, 7):                                             # gözler: 3 piksel lav yarığı, altında parıltı
        for i in range(3):
            img.putpixel((x0 + gx + i, y0 + 3), (LAV[4] if i == 1 else LAV[3]) + (255,))
            img.putpixel((x0 + gx + i, y0 + 4), LAV[1 if i != 1 else 2] + (255,))
    for fx in range(2, w - 2):                                    # ağız yarığı (çenenin üstü): kor
        px(img, x0 + fx, y0 + h - 1, LAV, 1.4 + 0.8 * (fx % 3 == 1))
    boya_kutu(img, Y["kas"], TAS, tas_boyayici(5.2, hucre=12, tohum=6, asinma=1.2), tohum=6)
    x0, y0, w, h = yuzler(Y["kas"])["alt"]
    for fy in range(h):
        for fx in range(w):
            px(img, x0 + fx, y0 + fy, TAS, 1.0)
    yosun_ekle(img, Y["kas"], 23, sarkma=1, yogunluk=0.5, yanlar=("on",))
    yosun_ekle(img, Y["kafa"], 24, sarkma=1, yogunluk=0.45, yanlar=("sag", "sol", "arka"))
    boya_kutu(img, Y["cene"], TAS, tas_boyayici(4.3, hucre=14, tohum=7), tohum=7)
    x0, y0, w, h = yuzler(Y["cene"])["on"]
    for fx in range(w):                                           # ağzın içi: lav ışığı alt dudakta
        px(img, x0 + fx, y0, LAV, 1.2 + 0.9 * (fx % 4 == 2))
    x0, y0, w, h = yuzler(Y["cene"])["ust"]
    for fy in range(h):
        for fx in range(w):
            px(img, x0 + fx, y0 + fy, LAV, 0.6 + 0.8 * (fy < 3) + 0.5 * (fx % 3 == 1))
    boya_kutu(img, Y["dis"], TAS, kemik_boyayici(uc_yukari=True, taban=5.4, halka=0), tohum=8)

    # --- Omuz kayaları: iri, aşınmış, tepesinde yosun; yan yüzde lav çatlağı ----------------------------------------------
    boya_kutu(img, Y["omuz"], TAS, tas_boyayici(5.0, hucre=26, tohum=9, asinma=1.1), tohum=9)
    yosun_ekle(img, Y["omuz"], 25, sarkma=2, yogunluk=0.6)
    lav(img, Y["omuz"], "sag", 1, 26, uzun=(3, 5))
    lav(img, Y["omuz"], "sol", 1, 27, uzun=(3, 5))
    boya_kutu(img, Y["omuz2"], TAS, tas_boyayici(4.6, hucre=18, tohum=10, asinma=1.1), tohum=10)
    yosun_ekle(img, Y["omuz2"], 28, sarkma=1, yogunluk=0.45)

    # --- Kollar ve yumruk: ön kolda lav damarı, yumruğun önünde dört boğum --------------------------------------------------
    boya_kutu(img, Y["kol"], TAS, tas_boyayici(4.4, hucre=22, tohum=11), tohum=11)
    boya_kutu(img, Y["on_kol"], TAS, tas_boyayici(4.7, hucre=24, tohum=12), tohum=12)
    for ad, n in (("on", 2), ("sag", 1), ("sol", 1)):
        lav(img, Y["on_kol"], ad, n, 30 + n + len(ad), uzun=(3, 6))
    boya_kutu(img, Y["el"], TAS, tas_boyayici(4.9, hucre=20, tohum=13, asinma=1.1), tohum=13)
    x0, y0, w, h = yuzler(Y["el"])["alt"]                         # yumruğun altı: aşınmış, açık vuruş yüzü
    for fy in range(h):
        for fx in range(w):
            px(img, x0 + fx, y0 + fy, TAS, 4.6 + 0.6 * ((fx + fy) % 3 == 0) - 0.9 * (fx in (0, w - 1) or fy in (0, h - 1)))
    boya_kutu(img, Y["parmak"], TAS, tas_boyayici(5.3, hucre=10, tohum=14, asinma=1.3), tohum=14)
    for ad in ("on", "ust", "alt"):                               # boğum aralıkları: koyu yarık
        x0, y0, w, h = yuzler(Y["parmak"])[ad]
        for fx in (2, 4, 6) if w == 9 else ():
            for fy in range(h):
                px(img, x0 + fx, y0 + fy, TAS, 1.4)

    # --- Bacaklar ---------------------------------------------------------------------------------------------------------
    boya_kutu(img, Y["uyluk"], TAS, tas_boyayici(4.3, hucre=20, tohum=15), tohum=15)
    boya_kutu(img, Y["baldir"], TAS, tas_boyayici(4.1, hucre=16, tohum=16), tohum=16)
    boya_kutu(img, Y["ayak"], TAS, tas_boyayici(4.5, hucre=18, tohum=17), tohum=17)
    lav(img, Y["uyluk"], "on", 1, 18, uzun=(3, 5))
    x0, y0, w, h = yuzler(Y["ayak"])["on"]                        # ayak ucu: üç küt parmak yarığı
    for fx in (2, 5):
        for fy in range(h):
            px(img, x0 + fx, y0 + fy, TAS, 1.3)

    # --- Sivri kayalar: kökü koyu, uca doğru açık ve aşınmış; tepelerinde lav ışıltısı yok (sade) ------------------------
    for ad, tohum in (("diken", 19), ("diken_k", 20)):
        boya_kutu(img, Y[ad], TAS, tas_boyayici(4.2, hucre=12, tohum=tohum, asinma=1.2), tohum=tohum)
    for ad, tohum in (("diken_uc", 29), ("diken_k_uc", 31)):
        boya_kutu(img, Y[ad], TAS, tas_boyayici(6.0, hucre=8, tohum=tohum, asinma=1.0, derz=0.9), tohum=tohum)
    for ad in ("diken", "diken_k"):
        kok_karistir(img, Y[ad], TAS, deger=2.4)

    # --- Q kayası: koyu, lav çatlaklı ---------------------------------------------------------------------------------------
    boya_kutu(img, Y["tas"], TAS, tas_boyayici(4.0, hucre=12, tohum=32), tohum=32)
    for ad in ("on", "sag", "ust", "sol"):
        lav(img, Y["tas"], ad, 1, 33 + len(ad), uzun=(2, 4))

    # --- Taş kalkan (görünüş bayrağı): açık benekli taş levhalar -------------------------------------------------------
    def kabuk_tasi(tohum):
        tb = tas_boyayici(4.6, hucre=32, tohum=tohum, derz=1.1, asinma=1.0)

        def fn(y, fx, fy, fw, fh, r):
            d = tb(y, fx, fy, fw, fh, r)
            return d + (0.9 if gur(fx, fy, tohum + 3) > 0.86 else -0.7 if gur(fx, fy, tohum + 5) > 0.88 else 0)
        return fn
    boya_kutu(img, Y["gogus_kabuk"], ACIK_TAS, kabuk_tasi(40), tohum=40)
    boya_kutu(img, Y["kol_kabuk"], ACIK_TAS, kabuk_tasi(41), tohum=41)

    kaydet(img, "tas_dev")


if __name__ == "__main__":
    uret()

"""Doymaz Canavar tam modeli (client/model/sampiyon/DoymazCanavarModeli), 128x128.

Malzemeler (kullanıcı: mor-pembe; biçim ve desen özgün): mor-pembe pullu deri, açık pembe karın plakaları, soluk kemik
(diken, sırt yüzgeçleri, boynuz, kaş yumruları, pençe, azı), koyu erik ağız içi, kehribar gözler, deride boşluk-pembesi damar çatlakları.

Boyama tekniği: her malzeme koyudan açığa bir ton merdiveni (RAMP). Piksel değeri = taban + yüz ışığı (üst açık, alt koyu,
yanlar yukarıdan aşağı koyulaşır) + desen (pul, plaka, halka) + gürültü; sonra 2x2 Bayer titreşimiyle merdivene oturtulur.
Böylece düz renk yerine elle boyanmış gibi basamaklı tonlar çıkar. Kutu doku yerleri Java'daki U_* sabitleriyle aynı (YER).
Boyayıcılar ortak kitaplıkta (_doku.py); burada yalnız malzeme merdivenleri, yerleşim ve şampiyona özel ayrıntı (yüz, ağız).
"""
from _doku import *

# --- Ton merdivenleri (koyu → açık) --------------------------------------------------------------------------------
DERI = [(44, 16, 50), (68, 28, 72), (98, 42, 98), (130, 60, 124), (160, 82, 148), (186, 106, 168), (210, 134, 188), (230, 166, 208)]
# Deri tabanının genel parlaklığı: oyunda yan yüzler gölgelenir (x 0,6), mor-pembe koyu mora kaymasın
PARLAKLIK = 0.25
KARIN = [(110, 62, 110), (146, 92, 138), (180, 122, 162), (206, 152, 184), (228, 184, 206), (244, 212, 226)]
KEMIK = [(74, 56, 72), (110, 90, 98), (150, 130, 130), (188, 172, 162), (218, 206, 190), (240, 234, 220)]
AGIZ = [(26, 4, 20), (46, 10, 32), (70, 18, 48), (98, 30, 66), (132, 46, 88), (170, 70, 112)]
# Kutu doku yerleri: ad → (u, v, w, h, d). Java: DoymazCanavarModeli.U_* + addBox ölçüleri.
YER = {
    "gogus": (0, 0, 17, 11, 12), "karin": (58, 0, 12, 9, 10), "kuyruk3": (102, 0, 3, 3, 5), "diken_uc": (122, 0, 1, 3, 1),
    "kalca": (0, 23, 13, 7, 9), "sirt": (44, 23, 13, 8, 4), "omuz": (78, 23, 7, 4, 7), "boynuz": (106, 23, 2, 4, 2),
    "kuyruk_uc": (114, 23, 2, 2, 3),
    "ayak": (0, 39, 5, 2, 7), "ayak_tirnak": (24, 39, 1, 1, 3), "tirnak": (32, 39, 1, 4, 1), "ust_kol": (38, 39, 6, 10, 6),
    "on_kol": (62, 39, 5, 11, 5), "el": (82, 39, 6, 3, 6), "diken_b": (118, 39, 2, 4, 2),
    "uyluk": (0, 55, 5, 9, 6), "baldir": (22, 55, 4, 9, 4), "kuyruk1": (38, 55, 7, 6, 7), "kuyruk2": (66, 55, 5, 5, 6),
    "diken_o": (114, 55, 2, 3, 2), "diken_uc2": (122, 55, 1, 2, 1),
    "yz_taban": (0, 71, 2, 3, 6), "yz_orta": (16, 71, 2, 3, 4), "yz_uc": (28, 71, 1, 3, 2), "yzk_taban": (34, 71, 2, 2, 4),
    "yzk_orta": (46, 71, 1, 2, 2), "kurek": (52, 71, 5, 6, 2),
    "kafa": (0, 92, 12, 8, 10), "cene": (44, 92, 11, 5, 10), "kas": (86, 92, 13, 3, 3),
    "ust_dis": (0, 110, 10, 2, 0), "alt_dis": (0, 113, 10, 2, 0), "yan_dis": (20, 110, 0, 2, 7), "yan_dis_alt": (34, 110, 0, 2, 7),
    "azi": (48, 110, 1, 4, 1),
}


def deri(*a, **k):
    """Doymaz derisi: ortak pullu deri + genel parlaklık."""
    return deri_boyayici(*a, parlaklik=PARLAKLIK, **k)


def plakala(img, x0, y0, w, h, **k):
    """Doymaz karın plakası (deri ve karın merdiveniyle)."""
    karin_plakasi(img, x0, y0, w, h, DERI, KARIN, **k)


def uret():
    img = yeni(128, 128)

    # --- Gövde ---------------------------------------------------------------------------------------------------
    boya_kutu(img, YER["gogus"], DERI, deri(3.7, karin_yuzu="on", pul=(4, 3)), tohum=1)
    x0, y0, w, h = yuzler(YER["gogus"])["on"]
    plakala(img, x0, y0, w, h, plaka=3, kenar_pay=4, ust_pay=0, tohum=2)
    for (yx, yy, n) in ((x0 + 4, y0 + 2, 4), (x0 + 10, y0 + 6, 3)):
        yara(img, yx, yy, n, KARIN[4])
    xs, ys, ws, hs = yuzler(YER["gogus"])["sag"]
    damar(img, xs, ys, ws, hs, 2, tohum=3)
    xs, ys, ws, hs = yuzler(YER["gogus"])["sol"]
    damar(img, xs, ys, ws, hs, 2, tohum=4)
    xs, ys, ws, hs = yuzler(YER["gogus"])["ust"]
    damar(img, xs, ys, ws, hs, 2, tohum=5)

    boya_kutu(img, YER["karin"], DERI, deri(3.5, karin_yuzu="on", pul=(4, 3)), tohum=6)
    x0, y0, w, h = yuzler(YER["karin"])["on"]
    plakala(img, x0, y0, w, h, plaka=3, kenar_pay=2, tohum=7)

    boya_kutu(img, YER["kalca"], DERI, deri(3.3, karin_yuzu="on", eklem_alt=2, pul=(4, 3)), tohum=8)
    x0, y0, w, h = yuzler(YER["kalca"])["on"]
    plakala(img, x0, y0, w, h, plaka=3, kenar_pay=2, tohum=9)

    # Sırt kamburu: kalın, iri pullu (4x3), damarlı
    boya_kutu(img, YER["sirt"], DERI, deri(3.4, pul=(4, 3)), tohum=10)
    boya_kutu(img, YER["kurek"], DERI, deri(3.8, pul=(4, 3)), tohum=51)
    xs, ys, ws, hs = yuzler(YER["sirt"])["arka"]
    damar(img, xs, ys, ws, hs, 3, tohum=11)

    # --- Kafa ----------------------------------------------------------------------------------------------------
    boya_kutu(img, YER["kafa"], DERI, deri(3.6), tohum=12)
    # ağız tavanı (alt yüz): koyu erik, enine damak sırtları; ön (alt satırlar) biraz açık
    x0, y0, w, h = yuzler(YER["kafa"])["alt"]
    for fy in range(h):
        for fx in range(w):
            d = 1.6 + 0.8 * fy / (h - 1) + (0.7 if fy % 2 == 0 and 0 < fx < w - 1 else -0.2) - (0.6 if fx in (0, w - 1) else 0)
            img.putpixel((x0 + fx, y0 + fy), merdiven(AGIZ, d, x0 + fx, y0 + fy) + (255,))
    # yüz (ön yüz, 12x8): üst üç satır kaşın gölgesi, dört göz (kehribar, parıltı, göz çukuru), burun yarıkları, dudak
    x0, y0, w, h = yuzler(YER["kafa"])["on"]
    for fx in range(w):
        for fy in range(3):
            img.putpixel((x0 + fx, y0 + fy), merdiven(DERI, 0.8 + fy * 0.5, x0 + fx, y0 + fy) + (255,))
        img.putpixel((x0 + fx, y0 + h - 1), merdiven(DERI, 1.6, x0 + fx, y0 + h - 1) + (255,))
    gozler = ((1, 4), (3, 3), (7, 3), (9, 4))
    for gx, gy in gozler:
        for ox in (-1, 0, 1, 2):
            for oy in (-1, 0, 1):
                if 0 <= gx + ox < w and 0 <= gy + oy < h:
                    img.putpixel((x0 + gx + ox, y0 + gy + oy), DERI[1] + (255,))
    for gx, gy in gozler:
        img.putpixel((x0 + gx, y0 + gy), (255, 238, 150, 255))
        img.putpixel((x0 + gx + 1, y0 + gy), (248, 172, 34, 255))
        img.putpixel((x0 + gx, y0 + gy + 1), (168, 78, 36, 255))   # alt kapak: kızıl parıltı
        img.putpixel((x0 + gx + 1, y0 + gy + 1), DERI[2] + (255,))
    for fy in (3, 4):                                    # alın sırtı (iç gözlerin arası)
        img.putpixel((x0 + 5, y0 + fy), DERI[2 + fy - 3] + (255,))
        img.putpixel((x0 + 6, y0 + fy), DERI[2 + fy - 3] + (255,))
    for nx in (4, 7):                                    # burun yarıkları
        img.putpixel((x0 + nx, y0 + 6), DERI[0] + (255,))
        img.putpixel((x0 + nx, y0 + 5), DERI[2] + (255,))
    # kafa üstü: boynuzların arası kemik plaka sırası
    x0, y0, w, h = yuzler(YER["kafa"])["ust"]
    for fy in range(1, h - 1, 2):
        for fx in (w // 2 - 1, w // 2):
            img.putpixel((x0 + fx, y0 + fy), KEMIK[2] + (255,))
            img.putpixel((x0 + fx, y0 + fy + 1), KEMIK[1] + (255,))

    # Kaş: kalın deri çıkıntı (üstü açık, önünün alt satırı göze gölge düşürür), ortada çentik
    boya_kutu(img, YER["kas"], DERI, deri(3.8, pul=(3, 1)), tohum=13)
    x0, y0, w, h = yuzler(YER["kas"])["on"]
    for fx in range(w):
        img.putpixel((x0 + fx, y0 + h - 1), merdiven(DERI, 1.4, x0 + fx, y0 + h - 1) + (255,))
    img.putpixel((x0 + w // 2, y0 + 1), DERI[1] + (255,))

    # Alt çene: deri; üst yüz ağız içi (dil ortada, ucu önde = alt satırlar); altı (gerdan) karın rengi
    boya_kutu(img, YER["cene"], DERI, deri(3.3, eklem_ust=1), tohum=14)
    x0, y0, w, h = yuzler(YER["cene"])["ust"]
    for fy in range(h):
        for fx in range(w):
            dil = 2 <= fx <= w - 3 and fy >= 1
            d = (3.4 + 1.0 * fy / (h - 1) - (0.8 if fx in (2, w - 3) else 0) - (0.5 if fx == w // 2 and fy < h - 2 else 0)) if dil \
                else 1.2 + 0.6 * fy / (h - 1)
            img.putpixel((x0 + fx, y0 + fy), merdiven(AGIZ, d, x0 + fx, y0 + fy) + (255,))
    x0, y0, w, h = yuzler(YER["cene"])["alt"]
    plakala(img, x0, y0, w, h, plaka=2, kenar_pay=2, tohum=15)
    x0, y0, w, h = yuzler(YER["cene"])["on"]
    for fx in range(w):  # dudak çizgisi (üst satır) ve çene altı gölgesi
        img.putpixel((x0 + fx, y0), merdiven(AGIZ, 2.5, x0 + fx, y0) + (255,))
    yara(img, x0 + 6, y0 + 2, 3, KARIN[4])

    # Dişler, azılar, boynuzlar
    for ad, asagi in (("ust_dis", True), ("alt_dis", False)):
        for yz in ("on", "arka"):
            x0, y0, w, h = yuzler(YER[ad])[yz]
            dis_duzlemi(img, x0, y0, w, asagi, KEMIK[4], KEMIK[5])
    for ad, asagi in (("yan_dis", True), ("yan_dis_alt", False)):
        for yz in ("sag", "sol"):
            x0, y0, w, h = yuzler(YER[ad])[yz]
            dis_duzlemi(img, x0, y0, w, asagi, KEMIK[4], KEMIK[5])
    boya_kutu(img, YER["azi"], KEMIK, kemik_boyayici(uc_yukari=True, taban=3.2, halka=0), tohum=16)
    boya_kutu(img, YER["boynuz"], KEMIK, kemik_boyayici(uc_yukari=True, taban=2.4), tohum=17)

    # --- Dikenler (taban + uç) ve sırt yüzgeç-dikenleri ------------------------------------------------------------
    boya_kutu(img, YER["diken_b"], KEMIK, kemik_boyayici(uc_yukari=True, taban=2.0), tohum=18)
    boya_kutu(img, YER["diken_o"], KEMIK, kemik_boyayici(uc_yukari=True, taban=2.1), tohum=19)
    boya_kutu(img, YER["diken_uc"], KEMIK, kemik_boyayici(uc_yukari=True, taban=3.4, halka=0), tohum=20)
    boya_kutu(img, YER["diken_uc2"], KEMIK, kemik_boyayici(uc_yukari=True, taban=3.4, halka=0), tohum=21)
    boya_kutu(img, YER["yz_taban"], KEMIK, kemik_boyayici(uc_yukari=True, taban=1.9, halka=0), tohum=45)
    boya_kutu(img, YER["yz_orta"], KEMIK, kemik_boyayici(uc_yukari=True, taban=2.8, halka=0), tohum=46)
    boya_kutu(img, YER["yz_uc"], KEMIK, kemik_boyayici(uc_yukari=True, taban=3.5, halka=0), tohum=47)
    boya_kutu(img, YER["yzk_taban"], KEMIK, kemik_boyayici(uc_yukari=True, taban=2.1, halka=0), tohum=48)
    boya_kutu(img, YER["yzk_orta"], KEMIK, kemik_boyayici(uc_yukari=True, taban=3.0, halka=0), tohum=49)
    # kökler deriye karışır: tabanların alt satırı mor, yüzgeçlerin ön kenarı (keskin ağız) açık
    for ad in ("diken_b", "diken_o", "yz_taban", "yzk_taban"):
        kok_karistir(img, YER[ad], DERI)
    for ad in ("yz_taban", "yz_orta", "yzk_taban"):
        x0, y0, w, h = yuzler(YER[ad])["on"]
        for fy in range(h - (1 if ad.endswith("taban") else 0)):
            for fx in range(w):
                img.putpixel((x0 + fx, y0 + fy), KEMIK[5 if fy < h - 2 else 4] + (255,))

    # --- Kollar ---------------------------------------------------------------------------------------------------
    boya_kutu(img, YER["ust_kol"], DERI, deri(3.6, eklem_alt=2, pul=(4, 3)), tohum=22)
    x0, y0, w, h = yuzler(YER["ust_kol"])["sag"]
    damar(img, x0, y0, w, h, 1, tohum=23)
    boya_kutu(img, YER["on_kol"], DERI, deri(3.4, eklem_ust=2, eklem_alt=2, pul=(4, 3)), tohum=24)
    # ön kolun iç yüzü (arka = bileğin altı) karın rengi
    x0, y0, w, h = yuzler(YER["on_kol"])["arka"]
    plakala(img, x0, y0, w, h, plaka=3, kenar_pay=1, tohum=25)
    x0, y0, w, h = yuzler(YER["on_kol"])["on"]
    yara(img, x0 + 1, y0 + 4, 3, KARIN[4])
    # el: koyu boğumlar, avuç (alt) koyu pembe
    boya_kutu(img, YER["el"], DERI, deri(3.0, pul=(2, 2)), tohum=26)
    x0, y0, w, h = yuzler(YER["el"])["on"]
    for fx in range(0, w, 2):
        img.putpixel((x0 + fx, y0 + 1), DERI[5] + (255,))   # boğum parıltısı
        img.putpixel((x0 + fx, y0 + 2), DERI[1] + (255,))
    x0, y0, w, h = yuzler(YER["el"])["alt"]
    plakala(img, x0, y0, w, h, plaka=2, kenar_pay=1, tohum=27)
    # pençe tırnakları: uç aşağı (açık), kök koyu
    boya_kutu(img, YER["tirnak"], KEMIK, kemik_boyayici(uc_yukari=False, taban=2.4, halka=0), tohum=28)
    # omuz kası: iri pullu kalın deri, üstü açık; dikenlerin çıktığı yerde koyu kökler
    boya_kutu(img, YER["omuz"], DERI, deri(4.0, pul=(4, 3), eklem_alt=1), tohum=29)
    x0, y0, w, h = yuzler(YER["omuz"])["ust"]
    for (cx, cy) in ((2, 3), (4, 5), (5, 2)):
        img.putpixel((x0 + cx, y0 + cy), DERI[1] + (255,))
    damar(img, x0, y0, w, h, 1, tohum=50, uzun=(2, 4))

    # --- Bacaklar -------------------------------------------------------------------------------------------------
    boya_kutu(img, YER["uyluk"], DERI, deri(3.5, eklem_alt=2, pul=(4, 3)), tohum=30)
    x0, y0, w, h = yuzler(YER["uyluk"])["sag"]
    damar(img, x0, y0, w, h, 1, tohum=31)
    boya_kutu(img, YER["baldir"], DERI, deri(3.2, eklem_ust=2), tohum=32)
    x0, y0, w, h = yuzler(YER["baldir"])["on"]   # baldırın önü: kemik sırtı (incik)
    for fy in range(1, h - 1):
        img.putpixel((x0 + w // 2 - 1, y0 + fy), merdiven(KEMIK, 1.6 + 0.12 * fy, x0, y0 + fy) + (255,))
        img.putpixel((x0 + w // 2, y0 + fy), merdiven(DERI, 2.0 + 0.1 * fy, x0 + 1, y0 + fy) + (255,))
    boya_kutu(img, YER["ayak"], DERI, deri(2.8, pul=(2, 1)), tohum=33)
    x0, y0, w, h = yuzler(YER["ayak"])["ust"]   # parmak ayrımları (ön = alt satırlar)
    for fy in range(h - 3, h):
        for fx in (1, 3):
            img.putpixel((x0 + fx, y0 + fy), DERI[1] + (255,))
    boya_kutu(img, YER["ayak_tirnak"], KEMIK, kemik_boyayici(uc_yukari=True, taban=2.8, halka=0), tohum=34)

    # --- Kuyruk: üstü koyu pullu, altı karın plakası ----------------------------------------------------------------
    for i, ad in enumerate(("kuyruk1", "kuyruk2", "kuyruk3")):
        boya_kutu(img, YER[ad], DERI, deri(3.4 - 0.2 * i, pul=(4, 3) if i < 2 else (3, 2)), tohum=35 + i)
        x0, y0, w, h = yuzler(YER[ad])["alt"]
        plakala(img, x0, y0, w, h, plaka=2, kenar_pay=1 if w > 3 else 0, tohum=40 + i)
    x0, y0, w, h = yuzler(YER["kuyruk1"])["ust"]
    damar(img, x0, y0, w, h, 1, tohum=43)
    boya_kutu(img, YER["kuyruk_uc"], KEMIK, kemik_boyayici(uc_yukari=True, taban=2.6, halka=2), tohum=44)

    # Sırt çizgisi: dikenlerin çıktığı orta şerit koyu (göğüs üstü, kambur arkası, karın arkası, kalça üstü)
    for ad, yz in (("gogus", "ust"), ("sirt", "arka"), ("karin", "arka"), ("kalca", "ust"), ("kuyruk1", "ust"), ("kuyruk2", "ust")):
        sirt_cizgisi(img, *yuzler(YER[ad])[yz])

    kaydet(img, "doymaz_canavar")


if __name__ == "__main__":
    uret()

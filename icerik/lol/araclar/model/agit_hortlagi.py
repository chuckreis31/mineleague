"""Ağıt Hortlağı tam modeli (client/model/sampiyon/AgitHortlagiModeli), 128x128.

Malzemeler (skin ve portreden: koyu deniz yeşili kukuleta ve cüppe, soluk kafatası yüz, yeşil parlayan göz çukurları,
dikişli ağız, mor kuşak, kemik süsler; biçim ve desen özgün): kumaş cüppe (dikey kıvrımlar, aşağı doğru koyulaşır; alt
kenarlar yırtık: saydam dişler, yırtığın üstünde soluk ruh yeşili ışıltı = yarı saydam hissi), soluk
kemik (kafatası, el, ayak, kolye boncukları, lir), yeşil göz ışığı, mor kuşak, ruh alevi
(görünüş bayrağı: saydam kenarlı yeşil alev düzlemi).

Kumaş boyayıcısı (cuppe_boyayici: kıvrım + yırtık uç + ruh ışıltısı) bu dosyada: ortaklaşmaya aday. Kutu yerleri
Java'daki AgitHortlagiModeli.YER ile aynı (YER).
"""
from _doku import *

# --- Ton merdivenleri (koyu → açık) --------------------------------------------------------------------------------
CUPPE = [(8, 20, 20), (12, 32, 32), (18, 46, 46), (26, 62, 60), (36, 80, 76), (50, 100, 94), (68, 124, 116), (92, 150, 140)]
KEMIK = [(64, 68, 60), (104, 110, 98), (146, 154, 140), (182, 190, 176), (208, 216, 202), (230, 236, 224)]
GOZ = [(10, 60, 30), (30, 140, 70), (90, 240, 140), (200, 255, 220)]
MOR = [(36, 14, 54), (64, 28, 94), (100, 48, 140), (140, 80, 180), (176, 120, 210)]
RUH = [(24, 110, 84), (56, 180, 126), (120, 236, 176), (206, 255, 228)]

YER = {
    "gogus": (0, 0, 10, 9, 6), "pelerin": (32, 0, 12, 4, 7), "karin": (70, 0, 7, 7, 5), "kalca": (94, 0, 8, 4, 6),
    "etek": (0, 15, 10, 10, 8), "parca": (36, 15, 3, 6, 1), "kafa": (44, 15, 7, 7, 7), "cene": (72, 15, 6, 2, 5),
    "kukuleta": (0, 33, 9, 9, 10), "uc1": (38, 33, 6, 3, 6), "uc2": (62, 33, 3, 3, 3), "kolye": (74, 33, 7, 3, 1),
    "kolye_kafa": (90, 33, 2, 2, 1), "kol": (0, 52, 4, 9, 4), "on_kol": (16, 52, 5, 8, 5), "el": (36, 52, 2, 5, 3),
    "bacak": (46, 52, 2, 6, 2), "baldir": (54, 52, 2, 6, 2), "ayak": (62, 52, 3, 2, 5), "lir_kol": (78, 52, 1, 6, 1),
    "lir_bar": (82, 52, 5, 1, 1), "lir_taban": (82, 55, 4, 2, 1), "tel": (94, 55, 3, 6, 0), "alev": (100, 52, 5, 7, 0),
    "alev_yan": (110, 52, 0, 7, 5),
}


def px(img, x, y, ramp, d):
    img.putpixel((x, y), merdiven(ramp, d, x, y) + (255,))


def cuppe_boyayici(taban=3.6, kivrim=3, yirtik=0, isilti=True, tohum=0, koyulas=1.2):
    """Kumaş cüppe (boya_kutu için; ton merdiveniyle): yan yüzlerde dikey kıvrımlar (kivrim sütunda bir açık sırt, yanında
    koyu oyuk; aşağı doğru bir sütun kayar), aşağı doğru koyulaşma; yirtik > 0 ise alt kenarda en çok o kadar satır yırtık
    (sütun başına rastgele boy, saydam) ve yırtığın hemen üstündeki piksel soluk ruh ışıltısı (RUH merdiveni; isilti).
    Döndürülen değer: basamak ya da (renk,) düz renk ya da None (saydam)."""
    def fn(y, fx, fy, fw, fh, r):
        if y in ("ust", "alt"):
            return taban - (1.4 if y == "alt" else -0.3) + (0.4 if gur(fx, fy, tohum) > 0.7 else 0)
        ofs = (5 if y == "sol" else 0) + (11 if y == "arka" else 0)
        kay = (fy * 2) // max(1, fh)
        sut = (fx + ofs + kay) % kivrim
        d = taban + isik(y, fy, fh) * 0.5 - koyulas * fy / max(1, fh - 1) + kenar_golgesi(fx, fy, fw, fh, 0.3)
        d += 1.0 if sut == 0 else (-0.6 if sut == kivrim - 1 else 0)
        if yirtik:
            boy = int(gur(fx + ofs, 3, tohum) * (yirtik + 1))
            if fy >= fh - boy:
                return None
            if isilti and fy == fh - boy - 1:
                return (merdiven(RUH, 1.2 + 0.8 * gur(fx, fy, tohum + 9), fx, fy),)
            if isilti and fy == fh - boy - 2 and fh > 4:
                d += 0.6
        if r.random() < 0.02:
            d += r.choice((-0.6, 0.5))
        return d
    return fn


def kemik_yuzey(taban=3.4, tohum=0):
    """Soluk kemik: hafif yüz ışığı, kenar gölgesi, ince çatlak benekleri."""
    def fn(y, fx, fy, fw, fh, r):
        d = taban + isik(y, fy, fh) * 0.7 + kenar_golgesi(fx, fy, fw, fh, 0.4)
        if gur(fx, fy, tohum) > 0.88:
            d -= 0.9
        return d
    return fn


def yuz_doldur(img, yer, yz, fn):
    """Bir yüzü fn(fx, fy, w, h) → (ramp, değer) | renk demeti (r, g, b) | 'saydam' | None (dokunma) ile boya."""
    x0, y0, w, h = yuzler(yer)[yz]
    for fy in range(h):
        for fx in range(w):
            s = fn(fx, fy, w, h)
            if s is None:
                continue
            if s == "saydam":
                img.putpixel((x0 + fx, y0 + fy), (0, 0, 0, 0))
            elif isinstance(s[0], list):
                px(img, x0 + fx, y0 + fy, *s)
            else:
                img.putpixel((x0 + fx, y0 + fy), tuple(s) + (255,))


def alev_boya(img, yer, yz, tohum):
    """Ruh alevi düzlemi: alttan geniş, yukarı sivrilen dalgalı alev; çekirdek açık, kenar koyu yeşil, dışı saydam."""
    def fn(fx, fy, w, h):
        cx = (w - 1) / 2 + (0.6 if fy < h // 2 and gur(fy, 1, tohum) > 0.5 else 0)
        yari = (w / 2) * (0.35 + 0.65 * fy / max(1, h - 1)) + 0.3
        uzak = abs(fx - cx)
        if uzak > yari or (fy == 0 and uzak > 0.6):
            return "saydam"
        return (RUH, 3.2 - 2.2 * uzak / max(0.5, yari) - 0.4 * (fy > h - 2))
    yuz_doldur(img, yer, yz, fn)


def uret():
    img = yeni(128, 128)
    Y = YER

    # --- Cüppe: göğüs, pelerin yakası (yırtık uç), bel (mor kuşak), kalça, etek ------------
    boya_kutu(img, Y["gogus"], CUPPE, cuppe_boyayici(4.0, tohum=1), tohum=1)

    boya_kutu(img, Y["pelerin"], CUPPE, cuppe_boyayici(4.4, kivrim=2, yirtik=2, tohum=2), tohum=2)
    boya_kutu(img, Y["karin"], CUPPE, cuppe_boyayici(3.6, tohum=3), tohum=3)
    for yz in ("sag", "on", "sol", "arka"):                     # mor kuşak (iki satır) + düğüm sağda
        yuz_doldur(img, Y["karin"], yz, lambda fx, fy, w, h: (MOR, 3.0 - 1.4 * (fy == 5) + 0.6 * (fx % 3 == 0)) if fy in (4, 5) else None)
    yuz_doldur(img, Y["karin"], "on", lambda fx, fy, w, h: (MOR, 3.6 - 0.5 * fy % 2) if fx in (1, 2) and fy in (4, 5, 6) else None)
    boya_kutu(img, Y["kalca"], CUPPE, cuppe_boyayici(3.4, tohum=4), tohum=4)
    yuz_doldur(img, Y["kalca"], "on", lambda fx, fy, w, h: (MOR, 2.6 - 0.4 * fy) if fx in (1, 2) else None)  # kuşak ucu
    boya_kutu(img, Y["etek"], CUPPE, cuppe_boyayici(3.8, kivrim=3, yirtik=3, tohum=5, koyulas=1.6), tohum=5)
    boya_kutu(img, Y["parca"], CUPPE, cuppe_boyayici(3.4, kivrim=2, yirtik=2, tohum=6), tohum=6)

    # --- Kafa: soluk kafatası yüz (yeşil göz çukurları, burun yarığı), çene (dikişli ağız); yanlar / arka gölge --------------
    boya_kutu(img, Y["kafa"], CUPPE, lambda y, fx, fy, fw, fh, r: 0.8 + 0.2 * (fy % 2), tohum=7)

    def yuz(fx, fy, w, h):
        # Kukuletanın gölgesi: üst iki satır cüppe karanlığı, yanlar koyu; kafatası alına doğru gölgede kalır
        if fy == 0:
            return (CUPPE, 0.4)
        if fx in (0, w - 1):
            return (KEMIK, 0.6 + 0.3 * fy)
        if fy in (2, 3) and fx in (1, 2, 4, 5):                      # göz çukurları: kara, içinde yeşil ışık
            if fy == 2 and fx in (2, 4):
                return GOZ[3]
            if fy == 3 and fx in (2, 4):
                return GOZ[1]
            return (16, 22, 20)
        if fy == 1:
            return (KEMIK, 1.6 + 0.8 * (fx == 3))                    # alın: gölgede
        if fy == 4:
            return (16, 22, 20) if fx == 3 else (KEMIK, 4.0 - 0.8 * (fx in (1, 5)))   # burun yarığı, elmacık
        if fy == 5:
            return (KEMIK, 2.4 + 0.8 * (fx in (2, 4)))
        return (KEMIK, 1.8)
    yuz_doldur(img, Y["kafa"], "on", yuz)
    boya_kutu(img, Y["cene"], KEMIK, kemik_yuzey(3.0, tohum=8), tohum=8)

    def agiz(fx, fy, w, h):
        if fy == 0:
            return (CUPPE, 0.3) if fx % 2 == 0 else (KEMIK, 4.6)      # dikişli ağız: kara yarık, açık dikiş
        return (KEMIK, 2.6 + 0.5 * (fx in (2, 3)))
    yuz_doldur(img, Y["cene"], "on", agiz)

    # --- Kukuleta: önü ve altı açık (1 piksel çerçeve), içi yüzü gölgeler; sivri tepe ---------------------------------------
    boya_kutu(img, Y["kukuleta"], CUPPE, cuppe_boyayici(4.2, kivrim=3, tohum=9, koyulas=0.8), tohum=9)
    yuz_doldur(img, Y["kukuleta"], "on", lambda fx, fy, w, h: (CUPPE, 4.6 - 0.3 * fy) if fx in (0, w - 1) or fy == 0 else "saydam")
    yuz_doldur(img, Y["kukuleta"], "alt", lambda fx, fy, w, h: (CUPPE, 2.2) if fx in (0, w - 1) or fy == h - 1 else "saydam")
    for yz in ("sag", "sol"):                                    # kukuleta ağzının kenarı: içe kıvrık açık şerit
        yuz_doldur(img, Y["kukuleta"], yz, lambda fx, fy, w, h: (CUPPE, 5.6) if (fx == (w - 1 if yz == "sag" else 0)) else None)
    boya_kutu(img, Y["uc1"], CUPPE, cuppe_boyayici(4.4, kivrim=2, tohum=10, koyulas=0.6), tohum=10)
    boya_kutu(img, Y["uc2"], CUPPE, cuppe_boyayici(4.8, kivrim=2, tohum=11, koyulas=0.4), tohum=11)

    # --- Kemik süsler: kolye (boncuk + diş, aralar saydam), kafatası pandantif, sırtta lir ---------------------------------
    boya_kutu(img, Y["kolye"], KEMIK, kemik_yuzey(3.4, tohum=12), tohum=12)

    def kolye(fx, fy, w, h):
        # yay biçimli tek sıra boncuk: kenarlarda üst satırda, ortada alt satırda; aralar saydam
        sira = 0 if fx in (0, w - 1) else (1 if fx in (1, w - 2) else 2)
        if fy != sira:
            return "saydam"
        return (KEMIK, 4.6 - 1.2 * (fx % 2))
    for yz in ("on", "arka"):
        yuz_doldur(img, Y["kolye"], yz, kolye)
    boya_kutu(img, Y["kolye_kafa"], KEMIK, kemik_yuzey(4.0, tohum=13), tohum=13)
    yuz_doldur(img, Y["kolye_kafa"], "on", lambda fx, fy, w, h: GOZ[2] if fy == 0 else (KEMIK, 4.4))
    for ad, t in (("lir_kol", 14), ("lir_bar", 15), ("lir_taban", 16)):
        boya_kutu(img, Y[ad], KEMIK, kemik_yuzey(3.0, tohum=t), tohum=t)
    yuz_doldur(img, Y["lir_bar"], "arka", lambda fx, fy, w, h: (MOR, 2.6))            # üst çubukta mor sargı
    for yz in ("on", "arka"):                                   # teller: iki ince tel (ortası saydam: levha gibi okunmasın)
        yuz_doldur(img, Y["tel"], yz, lambda fx, fy, w, h: (RUH, 2.2 - 0.5 * (fy % 2)) if fx in (0, 2) else "saydam")

    # --- Kollar: yen (kıvrımlı), geniş ağızlı yırtık ön yen, kemik el (parmak araları saydam) -------------------------------
    boya_kutu(img, Y["kol"], CUPPE, cuppe_boyayici(3.8, kivrim=2, tohum=17), tohum=17)
    boya_kutu(img, Y["on_kol"], CUPPE, cuppe_boyayici(4.0, kivrim=2, yirtik=2, tohum=18), tohum=18)
    yuz_doldur(img, Y["on_kol"], "alt", lambda fx, fy, w, h: (CUPPE, 0.6) if fx in (0, w - 1) or fy in (0, h - 1) else "saydam")
    boya_kutu(img, Y["el"], KEMIK, kemik_yuzey(3.4, tohum=19), tohum=19)
    for yz in ("sag", "on", "sol", "arka"):
        yuz_doldur(img, Y["el"], yz, lambda fx, fy, w, h: "saydam" if fy >= 3 and fx % 2 == 1 else
                   (KEMIK, 2.0) if fy == 2 else None)

    # --- Bacaklar: eteğin gölgesinde kemik, ayak parmakları ------------------------------------------------------------------
    boya_kutu(img, Y["bacak"], KEMIK, kemik_yuzey(1.6, tohum=20), tohum=20)
    boya_kutu(img, Y["baldir"], KEMIK, kemik_yuzey(2.0, tohum=21), tohum=21)
    boya_kutu(img, Y["ayak"], KEMIK, kemik_yuzey(3.0, tohum=22), tohum=22)
    yuz_doldur(img, Y["ayak"], "on", lambda fx, fy, w, h: (KEMIK, 1.2) if fx == 1 else None)
    yuz_doldur(img, Y["ayak"], "ust", lambda fx, fy, w, h: (KEMIK, 1.6) if fx == 1 and fy < 3 else None)

    # --- Ruh alevi (görünüş bayrağı) ------------------------------------------------------------------------------------------
    for yz in ("on", "arka"):
        alev_boya(img, Y["alev"], yz, 23)
    for yz in ("sag", "sol"):
        alev_boya(img, Y["alev_yan"], yz, 24)

    kaydet(img, "agit_hortlagi")


if __name__ == "__main__":
    uret()

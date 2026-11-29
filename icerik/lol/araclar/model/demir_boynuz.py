"""Demir Boynuz: boğa-adam ek parçaları (client/model/sampiyon/DemirBoynuzModeli, 128x64). Silah yok (yumruk, boynuz).

Tasarım (özgün): oyuncu kafasını saran boğa kafatası (koyu kahve kısa post, alında açık kahve girdap, kor sarısı gözler),
öne çıkan geniş burun (nemli gri-kahve, iki iri burun deliği), demir burun halkası, kara perçem, iki yana açılan fildişi
boynuzlar (kökte koyu, halkalı; demir kapak ve sivri demir uç), yana sarkan kulaklar; enseden sırta kara yele kamburu,
göğüste çapraz kırık zincir, perçinli kemer + demir toka, perçinli yırtık deri peştamal (önde / arkada), püsküllü kuyruk;
iri yuvarlak eski demir omuzluk (pas lekeleri, ağır perçin), bileklerde kırık pranga ve sarkan zincir, baldırda kara kürk
tozluk, yarık toynak.

Post / kürk Doymaz Canavar tekniğiyle (ton merdiveni + kurk_boyayici), metal Kral Muhafızı tekniğiyle (metal_boya).
"""
import random

from _doku import *

# --- Renkler ---------------------------------------------------------------------------------------------------------
POST = (112, 62, 36)            # koyu kahve post (skinle aynı aile)
YELE = (52, 30, 22)             # kara yele, perçem, tozluk, püskül
GIRDAP = (156, 98, 60)          # alın girdabı, burun üstü
BURUN = (138, 104, 94)          # nemli burun
FILDISI = (232, 218, 186)
DEMIR = (150, 154, 160)         # eski demir (omuzluk, kapak, halka)
DEMIR_KOYU = (88, 90, 98)       # kara demir (pranga, toka)
PAS = (150, 82, 44)
DERI = (92, 58, 36)
KOR = (255, 208, 80)            # göz
PIRINC = (226, 172, 64)         # burun halkası
TOYNAK = (46, 40, 40)

POST_R = merdiven_kur(POST, 7)
YELE_R = merdiven_kur(YELE, 7, koyu=-3.5, acik=3.5)
GIRDAP_R = merdiven_kur(GIRDAP, 7)
FILDISI_R = merdiven_kur(FILDISI, 7, koyu=-5.0, acik=1.5)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs + addBox ile aynı -------------------------------------------
YER = {
    "bas": (0, 0, 10, 9, 9), "burun": (38, 0, 6, 5, 4), "kas": (58, 0, 10, 2, 2), "percem": (58, 4, 6, 2, 5),
    "halka_alt": (38, 9, 4, 1, 1), "halka_yan": (48, 9, 1, 3, 1), "kulak": (80, 4, 3, 2, 1),
    "boynuz": (88, 0, 5, 3, 3), "boynuz_orta": (104, 0, 2, 5, 2), "boynuz_kapak": (112, 0, 3, 3, 3), "boynuz_sivri": (124, 0, 1, 3, 1),
    "kambur": (0, 18, 9, 4, 4), **kemer_yerleri(26, 18), "zincir": (62, 18, 2, 14, 1), "zincir_ucu": (68, 18, 1, 4, 1),
    **pestamal_yerleri(72, 18, 6, 8), "kuyruk": (86, 18, 1, 8, 1), "puskul": (90, 18, 2, 3, 2), "arka_etek": (98, 18, 6, 7, 1),
    **omuzluk_yerleri(0, 26, yuvarlak=True), "pranga": (56, 34, 5, 3, 5), "pranga_zinciri": (76, 34, 1, 4, 1),
    "tozluk": (80, 34, 5, 5, 5), "toynak": (100, 34, 5, 3, 5),
}


def kenar_cerceve(img, yer, yz, renk):
    """Yüzün dış kenarına renk (ince kutuların koyu çerçevesi)."""
    yuz_boya(img, yer, yz, lambda i, j, w, h: renk if i in (0, w - 1) or j in (0, h - 1) else None)


def zincir_boya(img, yer, acik=DEMIR, koyu=DEMIR_KOYU, kirik=False):
    """Zincir halkaları: yan yüzlerde boy boyunca dönüşümlü dik (çerçeve) ve yan (çubuk) halkalar, aralarında koyu boşluk."""
    u, v, w, h, d = yer
    for yz in ("on", "arka", "sag", "sol"):
        def f(i, j, fw, fh, yz=yz):
            faz = (j + (1 if yz in ("sag", "sol") else 0)) % 4
            if faz == 3:
                return golge(koyu, 0.45)                 # halkalar arası boşluk
            if faz == 0:
                return golge(acik, 1.25)                 # halkanın üst kavsi (ışık)
            if fw >= 2 and faz in (1, 2):
                return golge(acik, 1.0 if i == 0 else 0.62) if faz == 1 else golge(koyu, 0.9 if i == 0 else 0.6)
            return golge(acik, 0.95 if faz == 1 else 0.7)
        yuz_boya(img, yer, yz, f)
    for yz in ("ust", "alt"):
        boya(img, yuz(u, v, w, h, d, yz), golge(koyu, 0.8))
    if kirik:   # kopuk uç: son halka açık (alt satır parlak kesik)
        yuz_boya(img, yer, "on", lambda i, j, fw, fh: golge(acik, 1.35) if j == fh - 1 else None)


def pas(img, yer, tohum, oran=0.12):
    """Metalde pas lekeleri (yan yüzlerde, alt yarıda daha sık)."""
    r = random.Random(tohum)
    for yz in ("on", "arka", "sag", "sol", "ust"):
        def f(i, j, w, h):
            sik = oran * (0.6 + 0.9 * j / max(1, h - 1))
            if gur(i, j, tohum + len(yz)) < sik:
                return golge(PAS, 0.85 + r.uniform(-0.1, 0.15))
            return None
        yuz_boya(img, yer, yz, f)


def percin_sirasi(img, yer, yz, satir, aralik, renk=DEMIR):
    yuz_boya(img, yer, yz, lambda i, j, w, h: (golge(renk, 1.3) if j == satir else golge(renk, 0.55))
             if i % aralik == aralik // 2 and j in (satir, satir + 1) else None)


def kafa(img):
    # Kafatası: kısa koyu kahve post; alt yüz (boyun içinde) koyu
    boya_kutu(img, YER["bas"], POST_R, kurk_boyayici(taban=3.4, parlaklik=0.2, tutam=(2, 3), tohum=11, desen=0.8), tohum=11)
    # Ön yüz (10x9): alında açık kahve girdap, gözler (satır 3), göz altında koyu çukur; burun bu yüzün ortasını örter
    def on(i, j, w, h):
        dx, dy = i - 4.5, j - 1.5
        if j == 3 and i in (1, 2, 7, 8):
            return KOR if i in (2, 7) else golge(KOR, 0.8)          # kor sarısı gözler (iç köşe parlak)
        if j == 4 and i in (1, 2, 7, 8):
            return golge(YELE, 0.7)                                  # göz altı çukuru
        if j == 2 and i in (1, 2, 7, 8):
            return golge(YELE, 0.55)                                 # kaşın gölgesi
        if dx * dx * 0.5 + dy * dy < 4.5 and j < 4:
            return merdiven(GIRDAP_R, 3.6 + (0.8 if (i + j) % 3 == 0 else 0) - 0.3 * j, i, j)  # girdap
        return None
    yuz_boya(img, YER["bas"], "on", on)
    # Yanlarda gözün devamı (göz yandan da parlasın) ve yanak kası
    for yz in ("sag", "sol"):
        yuz_boya(img, YER["bas"], yz, lambda i, j, w, h, yz=yz: (KOR if j == 3 and i == (0 if yz == "sag" else w - 1) else None))
    # Burun: üst yüzü açık kahve kısa post, ön yüz nemli gri-kahve, iki iri burun deliği, ağız çizgisi
    boya_kutu(img, YER["burun"], GIRDAP_R, kurk_boyayici(taban=3.0, parlaklik=0.2, tutam=(1, 2), tohum=12, desen=0.6), tohum=12)

    def burun_on(i, j, w, h):
        if j == 2 and i in (1, 4):
            return (26, 14, 12)                                                  # burun delikleri
        if j == 1 and i in (1, 4):
            return golge(BURUN, 0.7)
        if j == h - 1:
            return golge(BURUN, 0.55)                                            # ağız çizgisi
        return golge(BURUN, 1.12 - 0.12 * j + (0.08 if (i + j) % 4 == 0 else 0))
    yuz_boya(img, YER["burun"], "on", burun_on)
    for yz in ("sag", "sol"):
        yuz_boya(img, YER["burun"], yz, lambda i, j, w, h: golge(BURUN, 0.95 - 0.1 * j) if j >= 2 else None)
    yuz_boya(img, YER["burun"], "alt", lambda i, j, w, h: golge(BURUN, 0.6))
    # Alın çıkıntısı ve perçem: kara yele; çıkıntının altı derin gölge
    boya_kutu(img, YER["kas"], YELE_R, kurk_boyayici(taban=3.6, tutam=(2, 2), tohum=13, desen=0.7), tohum=13)
    yuz_boya(img, YER["kas"], "alt", lambda i, j, w, h: golge(YELE, 0.45))
    boya_kutu(img, YER["percem"], YELE_R, kurk_boyayici(taban=3.8, parlaklik=0.3, tutam=(1, 2), tohum=14), tohum=14)
    boya_kutu(img, YER["kulak"], POST_R, kurk_boyayici(taban=3.4, tutam=(1, 2), tohum=15, desen=0.6), tohum=15)
    yuz_boya(img, YER["kulak"], "on", lambda i, j, w, h: golge(BURUN, 0.95) if 0 < i < w - 1 else None)  # kulak içi
    # Boynuzlar: kökte koyu, uca açılan fildişi, yatay halka çizgileri
    for ad, kok_k in (("boynuz", 0.0), ("boynuz_orta", 0.45)):
        u, v, w, h, d = YER[ad]
        uzun = ad == "boynuz"

        def fn(yz, fx, fy, fw, fh, r, uzun=uzun, kok_k=kok_k):
            # boynuz kökünde koyu, uca doğru açık: kök parçada uç x yönünde (dış), ortada yukarı (−y)
            if uzun and yz in ("on", "arka", "ust", "alt"):
                t = fx / max(1, fw - 1) if yz in ("on", "ust", "alt") else 1 - fx / max(1, fw - 1)
                halka = fx % 2 == 0
            else:
                t = 1 - fy / max(1, fh - 1)
                halka = fy % 2 == 1
            d = 2.0 + 3.6 * (kok_k + (1 - kok_k) * t) * 0.85 + isik(yz, fy, fh) * 0.8 - (0.9 if halka else 0)
            return d
        boya_kutu(img, YER[ad], FILDISI_R, fn, tohum=16)
    metal_boya(img, YER["boynuz_kapak"], DEMIR, tohum=17, parlama=0.22, percin=FILDISI)
    metal_kutu(img, YER["boynuz_sivri"], DEMIR, random.Random(18), isik=1.2, parlama=0.25)
    # Burun halkası: demir
    for ad in ("halka_alt", "halka_yan"):
        metal_kutu(img, YER[ad], PIRINC, random.Random(19), isik=1.2, parlama=0.3)


def govde(img):
    # Ense kamburu: kara yele, aşağı akan uzun tutamlar
    boya_kutu(img, YER["kambur"], YELE_R, kurk_boyayici(taban=3.6, parlaklik=0.25, tutam=(1, 4), tohum=21), tohum=21)
    # Kemer: koyu deri, demir perçin; toka kara demir, ortasında boynuz biçimi (fildişi)
    metal_boya(img, YER["kemer"], DERI, tohum=22, parlama=0.06, alt_kenar=0.6)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, YER["kemer"], yz, lambda i, j, w, h: golge(DEMIR, 1.2) if j == 0 and i % 2 == 1 else None)
    metal_boya(img, YER["toka"], DEMIR_KOYU, tohum=23, parlama=0.25)
    yuz_boya(img, YER["toka"], "on", lambda i, j, w, h: golge(FILDISI, 1.0) if (j == 0 and i in (0, 2)) or (j == 1 and i == 1) else None)
    # Göğüste çapraz zincir ve kopuk ucu
    zincir_boya(img, YER["zincir"])
    zincir_boya(img, YER["zincir_ucu"], kirik=True)
    # Peştamal (ön / arka): koyu deri, iki yanda demir perçin, alt kenar yırtık (saydam diş)
    for ad, tohum in (("etek", 24), ("arka_etek", 25)):
        kumas_boya(img, YER[ad], DERI, tohum=tohum, kivrim=3, kenar=None, ust_kenar=golge(DEMIR_KOYU, 1.0)[:3])
        for yz in ("on", "arka"):
            yuz_boya(img, YER[ad], yz, lambda i, j, w, h: golge(DEMIR, 1.25) if j in (1, 4) and i in (0, w - 1) else None)
            yuz_boya(img, YER[ad], yz, lambda i, j, w, h: (0, 0, 0, 0) if j == h - 1 and i % 3 == 1 else
                     (golge(DERI, 0.6) if j == h - 1 else None))
        yuz_boya(img, YER[ad], "on", lambda i, j, w, h: golge(DERI, 0.62) if i == w // 2 and 1 < j < h - 2 else None)  # dikiş
    # Kuyruk (post) ve püskül (kara yele)
    boya_kutu(img, YER["kuyruk"], POST_R, kurk_boyayici(taban=3.4, tutam=(1, 2), tohum=26, desen=0.6), tohum=26)
    boya_kutu(img, YER["puskul"], YELE_R, kurk_boyayici(taban=3.4, parlaklik=0.3, tutam=(1, 3), tohum=27), tohum=27)


def kollar_bacaklar(img):
    # Omuzluk: iri yuvarlak eski demir, ağır perçin sırası, pas lekeleri; lamlar koyu demir
    metal_boya(img, YER["omuz"], DEMIR, tohum=31, parlama=0.22, percin=DEMIR_KOYU)
    for ad, tohum in (("omuz_x", 32), ("omuz_z", 33)):
        metal_boya(img, YER[ad], DEMIR, tohum=tohum, parlama=0.22)
        for yz in ("on", "arka", "sag", "sol"):
            percin_sirasi(img, YER[ad], yz, 0, 3, DEMIR_KOYU)
    metal_boya(img, YER["lam1"], DEMIR_KOYU, tohum=34, parlama=0.14, alt_kenar=0.5)
    metal_boya(img, YER["lam2"], DEMIR_KOYU, tohum=35, parlama=0.12, alt_kenar=0.5)
    for ad, tohum in (("omuz", 36), ("omuz_x", 37), ("omuz_z", 38)):
        pas(img, YER[ad], tohum, 0.1)
    # Pranga: kara demir, kalın; üst / alt kenar parlak, yanlarda iri perçin, kırık kenarı (ön yüzde çentik)
    metal_boya(img, YER["pranga"], DEMIR_KOYU, tohum=39, parlama=0.28, percin=DEMIR)
    yuz_boya(img, YER["pranga"], "on", lambda i, j, w, h: golge(DEMIR_KOYU, 0.35) if i == 3 and j == 1 else None)
    pas(img, YER["pranga"], 40, 0.08)
    zincir_boya(img, YER["pranga_zinciri"], kirik=True)
    # Baldırda kara kürk tozluk (aşağı akan uzun tutam), yarık toynak
    boya_kutu(img, YER["tozluk"], YELE_R, kurk_boyayici(taban=3.4, parlaklik=0.3, tutam=(1, 4), tohum=41), tohum=41)

    def toynak(i, j, w, h):
        if j == 0:
            return golge(TOYNAK, 1.6)                              # üst kenar (post bitişi)
        return golge(TOYNAK, 1.15 - 0.15 * j + (0.12 if i % 2 == 0 else 0))
    for yz in ("sag", "sol", "arka"):
        yuz_boya(img, YER["toynak"], yz, toynak)
    yuz_boya(img, YER["toynak"], "on", lambda i, j, w, h: golge(TOYNAK, 0.45) if i == w // 2 and j > 0 else toynak(i, j, w, h))
    boya(img, yuz(*YER["toynak"], "ust"), golge(TOYNAK, 1.3))
    boya(img, yuz(*YER["toynak"], "alt"), golge(TOYNAK, 0.7))


def uret():
    img = yeni(128, 64)
    kafa(img)
    govde(img)
    kollar_bacaklar(img)
    kaydet(img, "demir_boynuz")

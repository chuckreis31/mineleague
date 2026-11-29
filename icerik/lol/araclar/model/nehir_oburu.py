"""Nehir Oburu tam modeli (client/model/sampiyon/NehirOburuModeli), 128x128.

Malzemeler (skin ve portreden: zeytin yeşili deri, açık sarımsı karın, sazdan şapka kırmızı bantlı, kahverengi yelek altın
düğmeli, yosun bıyık; biçim ve desen özgün): ıslak, lekeli ve siğilli kurbağa derisi, bacaklarda koyu bantlar, kafa
yanlarında solungaç yarıkları, açık karın / gırtlak (enine kıvrımlar), koyu kırmızı ağız içi ve pembe dil, altın göz (yatay
bebek), örgülü saz, dikişli yelek, yosun tutamları, yayın balığı yüzgeci (ışınlı).

Teknik Doymaz Canavar'ınki (_doku.py): her malzeme bir ton merdiveni, piksel = taban + yüz ışığı + kenar gölgesi + desen +
az gürültü, 2x2 Bayer titreşimiyle basamağa oturur. Kutu yerleri Java'daki NehirOburuModeli.YER ile aynı (YER).
"""
from _doku import *

# --- Ton merdivenleri (koyu → açık) --------------------------------------------------------------------------------
DERI = [(22, 34, 20), (34, 50, 28), (48, 68, 36), (64, 88, 46), (82, 110, 58), (102, 132, 72), (126, 156, 90), (154, 180, 112)]
KARIN = [(92, 100, 62), (118, 128, 82), (146, 156, 104), (172, 180, 128), (198, 202, 152), (222, 222, 178)]
AGIZ = [(28, 8, 12), (50, 16, 20), (76, 26, 30), (106, 38, 42), (138, 54, 58), (168, 74, 78)]
DIL = [(112, 36, 60), (152, 58, 86), (194, 86, 116), (228, 120, 148), (246, 160, 182)]
SAZ = [(84, 60, 28), (116, 88, 42), (152, 120, 62), (186, 152, 86), (212, 182, 112), (234, 208, 142)]
BANT = [(80, 18, 22), (120, 30, 32), (160, 46, 44), (192, 70, 60)]
YELEK = [(36, 20, 14), (58, 32, 22), (82, 46, 32), (106, 62, 42), (132, 82, 56), (158, 104, 72)]
YOSUN = [(26, 48, 18), (40, 70, 26), (56, 96, 36), (76, 124, 48), (100, 150, 64), (130, 176, 84)]
GOZ = [(70, 50, 10), (130, 100, 26), (196, 160, 52), (232, 210, 110), (248, 238, 170)]
DUGME, DUGME_K = (238, 204, 92), (150, 110, 36)
PARLAKLIK = 0.3

YER = {
    "kalca": (70, 47, 16, 8, 13), "karin": (0, 0, 18, 11, 15), "gobek": (66, 100, 11, 8, 3), "gogus": (0, 67, 18, 7, 13),
    "yelek": (116, 109, 4, 10, 1), "kafa": (0, 47, 20, 5, 15), "cene": (0, 26, 21, 5, 16), "dil": (94, 109, 3, 1, 8),
    "goz": (20, 102, 5, 5, 5), "sapka_kenar": (62, 85, 18, 1, 14), "sapka_kenar2": (62, 68, 14, 1, 16),
    "sapka_tepe": (0, 87, 10, 5, 10), "biyik1": (12, 114, 2, 4, 2), "biyik2": (112, 118, 1, 5, 1), "kol": (0, 102, 5, 7, 5),
    "on_kol": (20, 112, 4, 7, 4), "el": (66, 111, 6, 2, 6), "parmak": (104, 118, 1, 1, 3), "uyluk": (40, 100, 6, 6, 7),
    "baldir": (36, 113, 4, 5, 4), "ayak": (94, 100, 7, 1, 8), "ayak_parmak": (66, 119, 1, 1, 3), "yosun": (90, 118, 4, 2, 3),
    "kuyruk1": (52, 113, 2, 4, 5), "kuyruk2": (0, 114, 1, 4, 5),
}


def px(img, x, y, ramp, d):
    img.putpixel((x, y), merdiven(ramp, d, x, y) + (255,))


def kurbaga_derisi(taban=4.0, leke=1.0, bant=0, karin_yuzu=None, tohum=0):
    """Islak kurbağa derisi (boya_kutu için): yüz ışığı + kenar gölgesi, iri yumuşak lekeler (gur ile 3x2 hücre), bant > 0
    ise enine koyu bantlar (bacak), az gürültü. karin_yuzu: o yüz boş kalır (sonra karın boyanır)."""
    def fn(y, fx, fy, fw, fh, r):
        if karin_yuzu and y in karin_yuzu:
            return None
        d = taban + PARLAKLIK + isik(y, fy, fh) + kenar_golgesi(fx, fy, fw, fh, 0.4)
        g = gur(fx // 3 + YUZLER.index(y) * 7, fy // 2, tohum)
        g2 = gur(fx, fy, tohum + 99)
        if g > 1 - 0.28 * leke:
            d -= 1.3 if g2 > 0.25 else 0.7          # koyu leke (kenarı yumuşak)
        elif g < 0.08 * leke:
            d += 0.9                                # açık benek
        if bant and y not in ("ust", "alt") and (fy + bant // 2) % bant == 0:
            d -= 1.4
        if r.random() < 0.03:
            d += r.choice((-0.6, 0.7))
        return d
    return fn


def sigiller(img, yer, yz_adlari, n, tohum):
    """Siğiller: açık bir piksel, altında koyu gölge (ıslak deri kabartısı)."""
    r = random.Random(tohum)
    for yz in yz_adlari:
        x0, y0, w, h = yuzler(yer)[yz]
        for _ in range(n):
            x, y = x0 + r.randrange(0, w), y0 + r.randrange(0, max(1, h - 1))
            px(img, x, y, DERI, 6.2)
            if y + 1 < y0 + h:
                c = img.getpixel((x, y + 1))
                img.putpixel((x, y + 1), golge(c, 0.72))


def karin_boya(img, x0, y0, w, h, kivrim=0, kenar=1, tohum=0, ust_acik=0.0):
    """Açık karın / gırtlak: yukarıdan aşağı hafif koyulaşma, kenarda deriye geçiş, kivrim > 0: enine kıvrım çizgileri."""
    r = random.Random(tohum)
    for fy in range(h):
        for fx in range(w):
            yan = min(fx, w - 1 - fx)
            if yan < kenar:
                px(img, x0 + fx, y0 + fy, DERI, 4.6 - 0.5 * fy / max(1, h - 1))
                continue
            d = 3.4 + ust_acik - 0.9 * fy / max(1, h - 1) - (0.5 if yan == kenar else 0)
            if kivrim and fy % kivrim == kivrim - 1:
                d -= 1.1
            elif kivrim and fy % kivrim == 0:
                d += 0.4
            if gur(fx // 2, fy // 2, tohum) > 0.86:
                d -= 0.8                    # soluk benek
            if r.random() < 0.04:
                d += r.choice((-0.5, 0.5))
            px(img, x0 + fx, y0 + fy, KARIN, d)


def yelek_boya(img, x0, y0, w, h, tohum, alt_kenar=True, ust_kenar=False):
    """Yelek kumaşı: dikey kıvrım, aşağı koyulaşma, kenarlarda dikiş (açık kesik çizgi), alt kenar şeridi."""
    r = random.Random(tohum)
    for fy in range(h):
        for fx in range(w):
            d = 3.3 + 0.5 * math.sin((fx + fy * 0.2) * 2.1) - 0.8 * fy / max(1, h - 1)
            if fx in (0, w - 1):
                d -= 0.6
            if r.random() < 0.05:
                d += r.choice((-0.5, 0.5))
            px(img, x0 + fx, y0 + fy, YELEK, d)
    if alt_kenar and h > 2:
        for fx in range(w):
            px(img, x0 + fx, y0 + h - 1, YELEK, 1.0)
            if fx % 2 == 0:
                px(img, x0 + fx, y0 + h - 2, YELEK, 4.8)     # dikiş
    if ust_kenar:
        for fx in range(w):
            px(img, x0 + fx, y0, YELEK, 4.6 if fx % 2 else 3.6)


def dugme(img, x, y):
    img.putpixel((x, y), DUGME + (255,))
    if y + 1 < 128:
        img.putpixel((x, y + 1), DUGME_K + (255,))


def saz_boya(img, x0, y0, w, h, tohum, isik_=0.0, satir_kay=True):
    """Örgülü saz: çapraz örgü hücreleri (2x2, satır başı kayık), lif çizgisi, kenarlarda koyu."""
    for fy in range(h):
        for fx in range(w):
            hucre = ((fx // 2) + (fy // 2 if satir_kay else 0)) % 2
            ic = (fx + fy) % 2
            d = 3.2 + isik_ + (0.8 if hucre else -0.5) + (0.3 if ic else -0.2)
            if gur(fx, fy, tohum) > 0.9:
                d -= 1.0
            px(img, x0 + fx, y0 + fy, SAZ, d)


def uret():
    img = yeni(128, 128)
    Y = YER

    # --- Gövde: kalça (deri), karın ve göğüs (yelek; önü açık), göbek ------------------------------------------------
    boya_kutu(img, Y["kalca"], DERI, kurbaga_derisi(3.6, karin_yuzu=("on", "alt"), tohum=1), tohum=1)
    karin_boya(img, *yuzler(Y["kalca"])["on"], kenar=2, tohum=2)
    karin_boya(img, *yuzler(Y["kalca"])["alt"], kenar=1, tohum=3, ust_acik=-0.6)
    sigiller(img, Y["kalca"], ("sag", "sol", "arka", "ust"), 4, 4)

    # karın: yanlar ve arka yelek, ön (göbeğin çevresi) açık karın, üst deri
    boya_kutu(img, Y["karin"], DERI, kurbaga_derisi(3.8, tohum=5), tohum=5)
    for yz in ("sag", "sol", "arka"):
        yelek_boya(img, *yuzler(Y["karin"])[yz], tohum=6 + len(yz))
    karin_boya(img, *yuzler(Y["karin"])["on"], kenar=0, tohum=9)
    x0, y0, w, h = yuzler(Y["karin"])["arka"]
    for fy in range(2, h - 2):                                  # sırt dikişi
        px(img, x0 + w // 2, y0 + fy, YELEK, 0.8 if fy % 2 else 4.5)
    for fx in range(w):                                         # omuz pervazı (üstte enine dikiş) ve bel bağı
        px(img, x0 + fx, y0 + 2, YELEK, 4.6 if fx % 2 else 1.2)
        px(img, x0 + fx, y0 + h - 4, YELEK, 1.0)
        px(img, x0 + fx, y0 + h - 3, YELEK, 4.2 - (0.8 if fx % 3 == 0 else 0))
    for fx in range(w // 2 - 2, w // 2 + 2):                   # bel bağı tokası
        px(img, x0 + fx, y0 + h - 3, SAZ, 4.5 if fx % 2 else 3.2)
    for fy in range(4, 8):                                      # yama: soluk kumaş, çevresi çapraz dikişli
        for fx in range(3, 8):
            kenar = fy in (4, 7) or fx in (3, 7)
            px(img, x0 + fx, y0 + fy, SAZ, (1.4 if (fx + fy) % 2 else 2.4) if kenar else 2.6 + 0.4 * ((fx + fy) % 2))
    x0, y0, w, h = yuzler(Y["karin"])["alt"]
    karin_boya(img, x0, y0, w, h, kenar=1, tohum=10, ust_acik=-0.4)

    # göbek: açık, yumuşak kıvrımlı, ortada göbek çukuru
    boya_kutu(img, Y["gobek"], KARIN, lambda y, fx, fy, fw, fh, r: 3.6 + (0.6 if y == "ust" else -0.8 if y == "alt" else 0)
              - 0.7 * fy / max(1, fh - 1) - (0.4 if fx in (0, fw - 1) else 0), tohum=11)
    x0, y0, w, h = yuzler(Y["gobek"])["on"]
    karin_boya(img, x0, y0, w, h, kivrim=3, kenar=0, tohum=12, ust_acik=0.4)
    img.putpixel((x0 + w // 2, y0 + h // 2 + 1), KARIN[0] + (255,))
    img.putpixel((x0 + w // 2, y0 + h // 2), KARIN[1] + (255,))

    # yelek kanatları: önde düğmeler, iç kenar açık (astar), dış kenar dikişli
    boya_kutu(img, Y["yelek"], YELEK, lambda y, fx, fy, fw, fh, r: 3.0 + isik(y, fy, fh) * 0.6, tohum=13)
    x0, y0, w, h = yuzler(Y["yelek"])["on"]
    yelek_boya(img, x0, y0, w, h, tohum=14)
    for fy in range(h):
        px(img, x0 + w - 1, y0 + fy, YELEK, 4.6)               # iç kenar (sağ kanatta göbeğe bakan yan)
    for fy in (1, 4, 7):
        dugme(img, x0 + w - 2, y0 + fy)

    # göğüs: yelek (yanlar, arka, ön kenarlar), ön ortası açık göğüs, üst omuz yelek / ortası deri
    boya_kutu(img, Y["gogus"], DERI, kurbaga_derisi(4.0, tohum=15), tohum=15)
    for yz in ("sag", "sol", "arka"):
        yelek_boya(img, *yuzler(Y["gogus"])[yz], tohum=16 + len(yz), alt_kenar=False, ust_kenar=True)
    x0, y0, w, h = yuzler(Y["gogus"])["on"]
    karin_boya(img, x0, y0, w, h, kivrim=2, kenar=0, tohum=19, ust_acik=0.5)
    for fy in range(h):                                         # yaka: iki yanda yelek, V biçimli açıklık
        kenar = 5 - fy // 2
        for fx in range(w):
            if fx < kenar or fx >= w - kenar:
                px(img, x0 + fx, y0 + fy, YELEK, 3.4 - 0.5 * fy / h + (0.9 if fx in (kenar - 1, w - kenar) else 0))
    dugme(img, x0 + 3, y0 + h - 2)
    dugme(img, x0 + w - 4, y0 + h - 2)
    x0, y0, w, h = yuzler(Y["gogus"])["ust"]
    for fy in range(h):
        for fx in range(w):
            if fx < 4 or fx >= w - 4:
                px(img, x0 + fx, y0 + fy, YELEK, 4.0 - (0.8 if fx in (3, w - 4) else 0))
    sigiller(img, Y["gogus"], ("ust",), 3, 20)

    # --- Kafa: yassı üst çene; tepe lekeli, yanlar solungaç yarıklı, ön dudak ve burun delikleri, altı ağız tavanı ------
    boya_kutu(img, Y["kafa"], DERI, kurbaga_derisi(4.2, leke=1.3, tohum=21), tohum=21)
    sigiller(img, Y["kafa"], ("ust", "sag", "sol"), 6, 22)
    x0, y0, w, h = yuzler(Y["kafa"])["alt"]                       # ağız tavanı: koyu, enine damak sırtları
    for fy in range(h):
        for fx in range(w):
            d = 1.5 + 0.8 * (1 - fy / (h - 1)) + (0.7 if fy % 3 == 0 and 1 < fx < w - 2 else 0) - (0.7 if fx in (0, w - 1) else 0)
            px(img, x0 + fx, y0 + fy, AGIZ, d)
    x0, y0, w, h = yuzler(Y["kafa"])["on"]                        # ön: boydan boya ağız yarığı, üst dudak, gülümseyen köşeler
    for fx in range(w):
        px(img, x0 + fx, y0 + h - 1, AGIZ, 1.2)
        px(img, x0 + fx, y0 + h - 2, KARIN, 3.8 if 1 < fx < w - 2 else 2.6)
    for fx, fy in ((0, 2), (1, 2), (0, 3), (w - 1, 2), (w - 2, 2), (w - 1, 3)):
        px(img, x0 + fx, y0 + fy, AGIZ, 1.6)                      # ağız köşeleri yukarı kıvrık
    for nx in (w // 2 - 3, w // 2 + 2):
        img.putpixel((x0 + nx, y0 + 1), DERI[0] + (255,))
        img.putpixel((x0 + nx, y0 + 2), DERI[2] + (255,))
    for yz in ("sag", "sol"):                                     # solungaç yarıkları (kafa yanlarının arka yarısı)
        x0, y0, w, h = yuzler(Y["kafa"])[yz]
        for i in range(3):
            fx = (w - 4 - i * 2) if yz == "sag" else (3 + i * 2)
            for fy in range(1, h - 1):
                img.putpixel((x0 + fx, y0 + fy), DERI[1] + (255,))
                px(img, x0 + fx + (1 if yz == "sag" else -1), y0 + fy, DERI, 5.4)
        for fx in range(w):                                       # ağız çizgisi yana kadar sürer
            px(img, x0 + fx, y0 + h - 1, AGIZ, 2.0)
    x0, y0, w, h = yuzler(Y["kafa"])["ust"]                       # tepede koyu orta çizgi ve göz arası kabartı
    for fy in range(h):
        c = img.getpixel((x0 + w // 2, y0 + fy))
        img.putpixel((x0 + w // 2, y0 + fy), golge(c, 0.82))

    # Alt çene: üstü ağız içi (dil oluğu), ön alt dudak, altı açık gırtlak (enine kıvrımlar), yanlar deri → karın
    boya_kutu(img, Y["cene"], DERI, kurbaga_derisi(3.9, tohum=23, karin_yuzu=("ust", "alt")), tohum=23)
    x0, y0, w, h = yuzler(Y["cene"])["ust"]
    for fy in range(h):
        for fx in range(w):
            oluk = abs(fx - w // 2) <= 1
            d = 2.6 + 1.2 * (1 - fy / (h - 1)) - (0.9 if oluk else 0) - (1.2 if fx in (0, w - 1) else 0)
            px(img, x0 + fx, y0 + fy, AGIZ, d)
    x0, y0, w, h = yuzler(Y["cene"])["alt"]
    karin_boya(img, x0, y0, w, h, kivrim=2, kenar=1, tohum=24)
    x0, y0, w, h = yuzler(Y["cene"])["on"]
    for fx in range(w):
        px(img, x0 + fx, y0, AGIZ, 1.6)                              # ağız yarığının altı
        px(img, x0 + fx, y0 + 1, KARIN, 4.2 if 0 < fx < w - 1 else 3)   # alt dudak
        px(img, x0 + fx, y0 + 2, KARIN, 3.0)
    for yz in ("sag", "sol"):
        x0, y0, w, h = yuzler(Y["cene"])[yz]
        for fx in range(w):
            px(img, x0 + fx, y0, AGIZ, 2.2)
            for fy in range(h - 2, h):
                px(img, x0 + fx, y0 + fy, KARIN, 2.6)

    # Dil: pembe, ortası oluklu, ucu (ön) açık
    boya_kutu(img, Y["dil"], DIL, lambda y, fx, fy, fw, fh, r: 2.6 + (0.6 if y == "ust" else -0.8 if y == "alt" else 0)
              - (0.9 if y == "ust" and fx == fw // 2 else 0) + (0.8 if y == "on" else 0), tohum=25)

    # Gözler: ön yüz altın iris, yatay kara bebek, parıltı; üst ve yanların üstü yeşil kapak
    boya_kutu(img, Y["goz"], DERI, kurbaga_derisi(4.3, leke=0.6, tohum=26), tohum=26)
    x0, y0, w, h = yuzler(Y["goz"])["on"]
    for fy in range(h):
        for fx in range(w):
            kose = fx in (0, w - 1) and fy in (0, h - 1)
            if kose or fy == 0:
                px(img, x0 + fx, y0 + fy, DERI, 4.0 if fy == 0 else 3.0)
                continue
            d = 3.3 - 0.5 * (fy - 1) / (h - 2) - (0.6 if fx in (0, w - 1) else 0)
            px(img, x0 + fx, y0 + fy, GOZ, d)
    for fx in range(1, w - 1):
        img.putpixel((x0 + fx, y0 + 2), (16, 12, 10, 255))         # yatay bebek
    img.putpixel((x0 + 1, y0 + 1), (255, 252, 230, 255))           # parıltı
    for yz in ("sag", "sol"):
        x0, y0, w, h = yuzler(Y["goz"])[yz]
        for fy in range(2, h):
            for fx in range(w):
                if (fx >= w - 2 and yz == "sag") or (fx < 2 and yz == "sol"):
                    px(img, x0 + fx, y0 + fy, GOZ, 1.6 - 0.3 * (fy - 2))

    # --- Şapka: örgülü saz; kenar üstü ışıklı, kenar dış satırı koyu, tepenin altında kırmızı bant ----------------------
    for ad in ("sapka_kenar", "sapka_kenar2"):
        u, v, w, h, d = Y[ad]
        for yz, (x0, y0, fw, fh) in yuzler(Y[ad]).items():
            saz_boya(img, x0, y0, fw, fh, tohum=27 + len(yz), isik_={"ust": 0.6, "alt": -1.2}.get(yz, -0.3))
        x0, y0, fw, fh = yuzler(Y[ad])["ust"]
        for fx in range(fw):                                       # kenar ağzı (dış halka) koyu
            for fy in (0, fh - 1):
                c = img.getpixel((x0 + fx, y0 + fy))
                img.putpixel((x0 + fx, y0 + fy), golge(c, 0.78))
        for fy in range(fh):
            for fx in (0, fw - 1):
                c = img.getpixel((x0 + fx, y0 + fy))
                img.putpixel((x0 + fx, y0 + fy), golge(c, 0.78))
    for yz, (x0, y0, fw, fh) in yuzler(Y["sapka_tepe"]).items():
        saz_boya(img, x0, y0, fw, fh, tohum=31 + len(yz), isik_={"ust": 0.5, "alt": -1.2}.get(yz, -0.15 * 0))
        if yz in ("sag", "on", "sol", "arka"):
            for fx in range(fw):                                   # kırmızı bant: alt iki satır
                px(img, x0 + fx, y0 + fh - 2, BANT, 2.6 - (0.6 if fx in (0, fw - 1) else 0))
                px(img, x0 + fx, y0 + fh - 1, BANT, 1.4)
            if yz == "sag":                                        # bantta küçük yosun dalı (süs)
                for fx, fy in ((2, 0), (3, 1), (4, 1), (3, 0)):
                    px(img, x0 + fx, y0 + fy, YOSUN, 3.5)
    x0, y0, fw, fh = yuzler(Y["sapka_tepe"])["ust"]
    for fx in range(1, fw - 1):                                    # tepede ezik çizgi
        c = img.getpixel((x0 + fx, y0 + fh // 2))
        img.putpixel((x0 + fx, y0 + fh // 2), golge(c, 0.75))

    # --- Bıyıklar ve yosun tutamları ----------------------------------------------------------------------------------
    for ad, taban in (("biyik1", 2.8), ("biyik2", 3.6)):
        boya_kutu(img, Y[ad], YOSUN, lambda y, fx, fy, fw, fh, r, t=taban: t + isik(y, fy, fh) * 0.5
                  + (0.8 if fy % 2 == 0 else -0.4) + (0.6 if ad == "biyik2" and fy == fh - 1 else 0), tohum=33)
    boya_kutu(img, Y["yosun"], YOSUN, lambda y, fx, fy, fw, fh, r: 3.0 + isik(y, fy, fh) + r.choice((-0.9, 0, 0.4, 0.9)), tohum=34)

    # --- Kollar ve eller ------------------------------------------------------------------------------------------------
    boya_kutu(img, Y["kol"], DERI, kurbaga_derisi(4.0, tohum=35), tohum=35)
    boya_kutu(img, Y["on_kol"], DERI, kurbaga_derisi(3.8, bant=4, tohum=36), tohum=36)
    x0, y0, w, h = yuzler(Y["on_kol"])["arka"]
    karin_boya(img, x0, y0, w, h, kenar=0, tohum=37)
    boya_kutu(img, Y["el"], DERI, kurbaga_derisi(3.6, tohum=38, karin_yuzu=("alt",)), tohum=38)
    karin_boya(img, *yuzler(Y["el"])["alt"], kenar=0, tohum=39)
    x0, y0, w, h = yuzler(Y["el"])["ust"]
    for fy in range(h - 2, h):                                     # parmak kökleri arası perde (açık)
        for fx in (1, 4):
            px(img, x0 + fx, y0 + fy, KARIN, 2.4)
    boya_kutu(img, Y["parmak"], DERI, lambda y, fx, fy, fw, fh, r: 4.0 + isik(y, fy, fh), tohum=40)
    x0, y0, w, h = yuzler(Y["parmak"])["on"]
    px(img, x0, y0, KARIN, 4.6)                                    # parmak ucu yastığı

    # --- Bacaklar: koyu enine bantlı; perdeli ayak ------------------------------------------------------------------------
    boya_kutu(img, Y["uyluk"], DERI, kurbaga_derisi(3.9, bant=3, tohum=41), tohum=41)
    x0, y0, w, h = yuzler(Y["uyluk"])["alt"]
    karin_boya(img, x0, y0, w, h, kenar=1, tohum=42)
    boya_kutu(img, Y["baldir"], DERI, kurbaga_derisi(3.7, bant=3, tohum=43), tohum=43)
    boya_kutu(img, Y["ayak"], DERI, kurbaga_derisi(3.6, leke=0.5, tohum=44), tohum=44)
    x0, y0, w, h = yuzler(Y["ayak"])["ust"]
    for fy in range(h):                                            # üç parmak çizgisi, araları açık perde
        for fx in range(w):
            if fx in (0, 3, 6):
                px(img, x0 + fx, y0 + fy, DERI, 3.0 + 0.1 * fy)
            elif fy >= h - 4:
                px(img, x0 + fx, y0 + fy, KARIN, 2.2 + 0.25 * (fy - h + 4))
    boya_kutu(img, Y["ayak_parmak"], DERI, lambda y, fx, fy, fw, fh, r: 3.4 + isik(y, fy, fh), tohum=45)
    x0, y0, w, h = yuzler(Y["ayak_parmak"])["on"]
    px(img, x0, y0, KARIN, 4.4)

    # --- Kuyruk yüzgeci: koyu yeşil, açık ışınlar, kenar açık ---------------------------------------------------------------
    for ad, taban in (("kuyruk1", 3.0), ("kuyruk2", 2.6)):
        def yuzgec(y, fx, fy, fw, fh, r, t=taban):
            d = t + isik(y, fy, fh) * 0.6
            if y in ("sag", "sol") and (fx + fy) % 3 == 0:
                d += 1.4                                           # yüzgeç ışınları
            if y in ("sag", "sol") and fy == fh - 1:
                d -= 0.8
            return d
        boya_kutu(img, Y[ad], DERI, yuzgec, tohum=46)

    kaydet(img, "nehir_oburu")


if __name__ == "__main__":
    uret()

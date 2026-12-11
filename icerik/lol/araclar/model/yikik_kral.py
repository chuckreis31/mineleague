"""Yıkık Kral: ek parçalar (client/model/sampiyon/YikikKralModeli, 128x64) ve elde iki elli geniş kılıç
(silah("yikik_kral")). Renkler skinle aynı aile (araclar/skin/yikik_kral.py): soluk ten, gümüş saç, koyu petrol-siyah
palto, kara metal, yeşil-turkuaz sis, az altın.

Tasarım (özgün): omuz altına inen gümüş saç (tepe kabuğu, yüzü çerçeveleyen iki uzun perçem, arkada iki boğum), başın
üstünde hafif yana kaymış kırık kara metal taç (bant + ortada uzun, sağda orta, solda kırık kısa uç; önde turkuaz taş);
çıplak göğsün ortasında içinden sis sızan üçgen yarık (nefesle atar); açık paltonun ön kenarında ince altın şeritler, koyu kemer ve
turkuaz taşlı altın toka, sırtta baldıra inen yırtık etekli uzun pelerin, bacakların dışını saran yırtık palto etekleri;
sol omuzda dikenli kara metal omuzluk; iki bilekte altın kenarlı kara bileklik.
Kılıç: çok büyük, geniş ağızlı kara metal namlu (kenarları bilenmiş açık çelik), boydan boya kabarık turkuaz damar, uçları
taç gibi yukarı kıvrık kara-altın siper, turkuaz taşlı göbek, iki el sığan sarılı uzun kabza, taşlı topuz.
"""
import math
import random

from _doku import *

# --- Renkler (skinle aynı aile) -------------------------------------------------------------------------------------
SAC = (212, 218, 228)
SAC_A = (248, 250, 254)
SAC_K = (146, 156, 176)
PALTO = (34, 62, 66)
PALTO_A = (52, 92, 94)
PALTO_K = (18, 34, 38)
ASTAR = (24, 60, 58)             # pelerinin içi (koyu petrol yeşili)
METAL = (66, 76, 90)             # kara metal (taç, omuzluk, bileklik)
METAL_A = (124, 138, 152)
NAMLU = (58, 68, 80)             # kılıç namlusu
AGIZ = (150, 166, 178)           # bilenmiş kenar
ALTIN = (206, 166, 76)
DERI = (40, 36, 44)
SIS = (88, 224, 192)
SIS_A = (200, 255, 242)
SIS_K = (30, 124, 110)

# --- Doku yerleşimi: ad → (u, v, w, h, d); Java'daki texOffs ile aynı -----------------------------------------------------
PARCALAR = {
    "sac_tepe": (0, 0, 9, 1, 9),
    "percem": (36, 0, 1, 9, 3),
    "percem_sol": (44, 0, 1, 9, 3),
    "tac_bant": (52, 0, 7, 1, 7),
    "tac_orta": (80, 0, 1, 4, 1),
    "tac_sag": (84, 0, 1, 3, 1),           # omuzluk dikeni de aynı yer (aynı ölçü)
    "tac_sol": (88, 0, 1, 2, 1),
    "yarik": (92, 0, 3, 4, 1),
    "tac_tas": (100, 0, 1, 1, 1),
    "sac": (0, 13, 9, 10, 2),
    "sac_uc": (22, 13, 8, 8, 1),
    "yaka": (40, 13, 1, 8, 1),             # iki yaka aynı yer (sol ayna)
    **kemer_yerleri(46, 13),               # kemer, toka (74, 13)
    "bilek": (82, 13, 5, 2, 5),
    **pelerin_yerleri(0, 26, 10, 18),
    "etek_yan": (22, 26, 2, 9, 5),         # iki bacak aynı yer (sol ayna)
    "omuz": (36, 26, 7, 4, 7),             # InsanParcalari.omuzluk(36, 26): kubbe + bir lam (yalnız sol omuz)
    "lam1": (36, 37, 6, 2, 6),
}
P = PARCALAR
SEFFAF = (0, 0, 0, 0)


def sac_lifli(img, yer, tohum, uc_koyu=0.14, dalga=0.35):
    """Gümüş saç: aşağı akan dalgalı lifler (açık parıltı / koyu aralık), uca doğru hafif koyulaşır; üst açık, alt koyu."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, y1 - y0 - 1)
                lif = math.sin((x - x0) * 2.1 + (y - y0) * dalga + tohum)
                c = SAC_A if lif > 0.5 else (SAC_K if lif < -0.7 else SAC)
                img.putpixel((x, y), golge(c, isik_ * (1.04 - uc_koyu * t) * (1 + r.uniform(-0.025, 0.025))))
    for yz in ("ust", "alt"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                c = (SAC_A if (x + y) % 3 == 0 else SAC) if yz == "ust" else SAC_K
                img.putpixel((x, y), golge(c, 1.0 if yz == "ust" else 0.9))


def yirtik_etek(img, yer, disler, dis_yuz="arka"):
    """Kumaşın alt kenarını yırt: disler[i] = dış yüzün i. sütununda alttan kaç satır saydam; iç yüz aynalı, yan yüzler ve
    alt yüz kenar sütunlarına uyar. Yırtığın hemen üstündeki satır koyu (lime kenar)."""
    u, v, w, h, d = yer
    ic_yuz = "on" if dis_yuz == "arka" else "arka"
    for yz, sira in ((dis_yuz, disler), (ic_yuz, disler[::-1])):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for i, n in enumerate(sira):
            for j in range(n):
                img.putpixel((x0 + i, y1 - 1 - j), SEFFAF)
            if n and y1 - 1 - n >= y0:
                c = img.getpixel((x0 + i, y1 - 1 - n))
                img.putpixel((x0 + i, y1 - 1 - n), golge(c, 0.7))
    # yan yüzler: komşu kenar sütunu kadar (dış yüzün i = 0 sütunu ile i = w − 1 sütunu)
    for yz in ("sag", "sol"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        n = max(disler[0], disler[-1]) if d > 1 else (disler[-1] if (yz == "sag") == (dis_yuz == "arka") else disler[0])
        for x in range(x0, x1):
            for j in range(min(n, y1 - y0 - 1)):
                img.putpixel((x, y1 - 1 - j), SEFFAF)
    x0, y0, x1, y1 = yuz(u, v, w, h, d, "alt")
    for x in range(x0, x1):
        for y in range(y0, y1):
            i = min(len(disler) - 1, x - x0)
            if disler[i] or disler[len(disler) - 1 - i]:
                img.putpixel((x, y), SEFFAF)


def ek_parcalar():
    img = yeni(128, 64)
    # Saç: kabuk, perçemler (uçları sivri), arkada iki boğum (uç boğumun alt kenarı tutam tutam)
    sac_lifli(img, P["sac_tepe"], 1, uc_koyu=0.05)
    sac_lifli(img, P["percem"], 2, uc_koyu=0.2)
    sac_lifli(img, P["percem_sol"], 3, uc_koyu=0.2)
    for ad in ("percem", "percem_sol"):
        for yz in ("sag", "sol"):       # geniş yüzler (3 sütun): alt satırda ön ve arka köşe saydam → sivri uç
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: SEFFAF if j == h - 1 and i != 1 else None)
    sac_lifli(img, P["sac"], 4, uc_koyu=0.08)
    sac_lifli(img, P["sac_uc"], 5, uc_koyu=0.22)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = yuz(*P["sac_uc"], yz)
        for x in range(x0, x1):
            i = (x - x0) if yz == "arka" else (x1 - 1 - x)
            if i % 3 == 1:
                img.putpixel((x, y1 - 1), SEFFAF)
                img.putpixel((x, y1 - 2), golge(SAC_K, 0.9))
            elif i in (0, 7):
                img.putpixel((x, y1 - 1), SEFFAF)
    # Taç: kara metal bant (altın alt çizgi), üstü / altı açık halka (1 piksel çerçeve); uçlar köke koyu, tepeye açık
    metal_boya(img, P["tac_bant"], METAL, tohum=6, parlama=0.3, alt_kenar=0.9)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["tac_bant"], yz, lambda i, j, w, h: golge(ALTIN, 1.0 if i % 2 else 0.8) if i in (1, 3, 5) else golge(METAL, 1.25))
    for yz in ("ust", "alt"):
        yuz_boya(img, P["tac_bant"], yz, lambda i, j, w, h: golge(METAL, 0.8) if i in (0, w - 1) or j in (0, h - 1) else SEFFAF)
    for ad, tohum in (("tac_orta", 7), ("tac_sag", 8), ("tac_sol", 9)):
        metal_boya(img, P[ad], METAL, tohum=tohum, parlama=0.3, alt_kenar=0.8)
        for yz in ("on", "arka", "sag", "sol"):
            yuz_boya(img, P[ad], yz, lambda i, j, w, h: golge(METAL_A, 1.15) if j == 0 else golge(METAL, 1.3 - 0.12 * j))
    yuz_boya(img, P["tac_orta"], "on", lambda i, j, w, h: golge(ALTIN, 1.05) if j == h - 1 else None)
    # kırık uç: tepesi düz değil, kırık yüzey açık gri (taze kırık)
    for yz in ("ust", "on"):
        yuz_boya(img, P["tac_sol"], yz, lambda i, j, w, h: golge(METAL_A, 1.3) if j == 0 else None)
    for yz in YUZLER:
        boya(img, yuz(*P["tac_tas"], yz), SIS)
    boya(img, yuz(*P["tac_tas"], "on"), SIS_A)
    # Göğüs yarığı: aşağı bakan üçgen; ortası açık sis, kenarı koyu; köşeler saydam
    for yz in YUZLER:
        boya(img, yuz(*P["yarik"], yz), SIS_K)
    desen = {(0, 0): SIS_K, (1, 0): SIS, (2, 0): SIS_K, (0, 1): SIS, (1, 1): SIS_A, (2, 1): SIS, (1, 2): SIS_A, (1, 3): SIS}
    for yz in ("on", "arka"):
        yuz_boya(img, P["yarik"], yz, lambda i, j, w, h: desen.get((i, j), SEFFAF))
    for yz in ("sag", "sol"):
        yuz_boya(img, P["yarik"], yz, lambda i, j, w, h: golge(SIS_K, 1.0) if j < 2 else SEFFAF)
    yuz_boya(img, P["yarik"], "alt", lambda i, j, w, h: golge(SIS, 1.0) if i == 1 else SEFFAF)
    # Yakalar: açık paltonun ön kenarı boyunca ince altın şerit (çıplak göğsün iki yanı); aşağı doğru hafif kararır
    for yz in YUZLER:
        yuz_boya(img, P["yaka"], yz, lambda i, j, w, h: golge(ALTIN, (0.98 if j % 3 else 0.76) - 0.02 * j))
    yuz_boya(img, P["yaka"], "on", lambda i, j, w, h: golge(ALTIN, (1.08 if j % 3 else 0.82) - 0.025 * j))
    # Kemer: koyu deri, altın perçin; toka altın + turkuaz taş
    metal_boya(img, P["kemer"], DERI, tohum=11, parlama=0.1, alt_kenar=0.7)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["kemer"], yz, lambda i, j, w, h: golge(ALTIN, 1.0) if j == 0 and i % 4 == 1 else None)
    metal_boya(img, P["toka"], ALTIN, tohum=12, parlama=0.25)
    yuz_boya(img, P["toka"], "on", lambda i, j, w, h: SIS_A + (255,) if (i, j) == (1, 1) else None)
    # Bileklik: kara metal, altın alt kenar
    metal_boya(img, P["bilek"], METAL, tohum=13, parlama=0.25, alt_kenar=0.9)
    for yz in ("on", "arka", "sag", "sol"):
        yuz_boya(img, P["bilek"], yz, lambda i, j, w, h: golge(ALTIN, 1.0 if i % 2 else 0.82) if j == h - 1 else golge(METAL, 1.1 if i in (1, w - 2) else 0.9))
    # Pelerin: dış (arka) koyu petrol, dikey kıvrım, üstte altın şerit, ortada solmuş turkuaz taç nakışı; iç (ön) astar;
    # etek yırtık (ortası uzun, kenarlara doğru lime lime)
    kumas_boya(img, P["pelerin"], PALTO, tohum=14, kivrim=4, kenar=None, ust_kenar=ALTIN)
    yuz_boya(img, P["pelerin"], "on", lambda i, j, w, h: golge(ASTAR, 0.95 + 0.1 * math.sin(i * 1.9) - 0.012 * j))

    def nakis(i, j, w, h):
        # solmuş üç uçlu taç işareti (5 sütun) + altında aşağı inen kıvrımlı ince sis damarı
        if (j == 3 and i in (3, 5, 7)) or (j == 4 and 3 <= i <= 7):
            return golge(SIS_K, 1.2 if j == 3 else 1.05)
        if 6 <= j <= 12 and i == (5 if (j // 2) % 2 else 4):
            return golge(SIS_K, 0.9)
        return None
    yuz_boya(img, P["pelerin"], "arka", nakis)
    yirtik_etek(img, P["pelerin"], [3, 1, 0, 2, 1, 1, 2, 0, 1, 4])   # sıfırlar aynalı (2, 7): alt yüz iki yönde de uyar
    # Palto etekleri (bacakların dışı): kumaş, öndeki iç kenar açık petrol (paltonun ön kenarı), alt kenar yırtık
    kumas_boya(img, P["etek_yan"], PALTO, tohum=15, kivrim=3, kenar=None)
    yuz_boya(img, P["etek_yan"], "on", lambda i, j, w, h: golge(PALTO_A, 0.82 - 0.02 * j) if i == w - 1 else None)
    for yz, disler in (("on", (1, 0)), ("arka", (2, 0)), ("sag", (1, 0, 2, 0, 1)), ("sol", (1, 0, 2, 0, 1))):
        x0, y0, x1, y1 = yuz(*P["etek_yan"], yz)
        for i, n in enumerate(disler):
            for j in range(n):
                img.putpixel((x0 + i, y1 - 1 - j), SEFFAF)
            c = img.getpixel((x0 + i, y1 - 1 - n))
            img.putpixel((x0 + i, y1 - 1 - n), golge(c, 0.7))
    # alt yüz (2x5): yalnız yan yüzün dişsiz sütunlarının (1, 3) altı dolu
    yuz_boya(img, P["etek_yan"], "alt", lambda i, j, w, h: golge(PALTO_K, 1.0) if j in (1, 3) else SEFFAF)
    # Sol omuzluk: kara metal kubbe (altın alt kenar, perçin) + bir lam
    metal_boya(img, P["omuz"], METAL, tohum=16, parlama=0.3, trim=ALTIN, percin=METAL_A)
    yuz_boya(img, P["omuz"], "ust", lambda i, j, w, h: golge(SIS_K, 1.1) if (i, j) in ((3, 2), (3, 3), (3, 4), (2, 3), (4, 3)) else None)
    metal_boya(img, P["lam1"], golge(METAL, 0.85)[:3], tohum=17, parlama=0.2, alt_kenar=0.8)
    kaydet(img, "yikik_kral")


# --- Kılıç ------------------------------------------------------------------------------------------------------------
# (ad, x, y, z, w, h, d, u, v): eşya uzayı, y yukarı; dikey modellenir (kabza altta, uç +Y, eksen x = z = 8)
KILIC = [
    ("topuz", 6.5, -7, 6.5, 3, 3, 3, 8, 34),
    ("kabza", 7, -4, 7, 2, 9, 2, 0, 34),
    ("siper", 2.5, 5, 6.5, 11, 2, 3, 0, 24),
    ("siper_uc_sag", 1.5, 6, 7, 2, 3, 2, 28, 24),
    ("siper_uc_sol", 12.5, 6, 7, 2, 3, 2, 28, 24),
    ("gobek", 6.5, 4.5, 6, 3, 3, 4, 36, 24),
    ("namlu_alt", 4.5, 7, 7.5, 7, 12, 1, 0, 0),
    ("namlu_ust", 5, 19, 7.5, 6, 7, 1, 16, 0),
    ("uc1", 6, 26, 7.5, 4, 3, 1, 30, 0),
    ("uc2", 7, 29, 7.5, 2, 2, 1, 40, 0),
    ("uc3", 7.5, 31, 7.5, 1, 1, 1, 46, 0),
    ("damar", 7.5, 8, 7, 1, 20, 2, 50, 0),
]


def _k(ad):
    for k in KILIC:
        if k[0] == ad:
            return k
    raise KeyError(ad)


def _kyer(ad):
    _, x, y, z, w, h, d, u, v = _k(ad)
    return (u, v, w, h, d)


def _kyuz(ad, yz):
    return yuz(*_kyer(ad), yz)


def kilic():
    doku = yeni(64, 64)
    r = random.Random(57)
    # Namlu: geniş yüzlerde (on/arka) kara metal, en dış sütunlar bilenmiş açık çelik, damara komşu sütunlar turkuaz
    # yansımalı; yukarı doğru hafif aydınlanır; seyrek çentik / çizik. Dar yüzler (sag/sol) bilenmiş ağız.
    for ad in ("namlu_alt", "namlu_ust", "uc1", "uc2"):
        for yz in ("on", "arka"):
            x0, y0, x1, y1 = _kyuz(ad, yz)
            w = x1 - x0
            for x in range(x0, x1):
                for y in range(y0, y1):
                    i = x - x0
                    kenar = min(i, w - 1 - i)
                    t = (y - y0) / max(1, y1 - y0 - 1)
                    oran = (1.12 - 0.2 * t) * (1 + r.uniform(-0.04, 0.04))
                    c = golge(AGIZ, oran) if kenar == 0 and w > 1 else golge(NAMLU, oran * (0.86 if kenar == 1 else 1.0))
                    if w > 4 and abs(i - (w - 1) / 2) <= 1.0 and ad.startswith("namlu"):
                        c = karistir(c, SIS_K, 0.45)                      # damarın yansıması
                    if kenar and r.random() < 0.05:
                        c = golge(NAMLU, 0.6)                             # çizik
                    doku.putpixel((x, y), c)
        for yz in ("sag", "sol"):
            x0, y0, x1, y1 = _kyuz(ad, yz)
            for x in range(x0, x1):
                for y in range(y0, y1):
                    doku.putpixel((x, y), golge(AGIZ, 1.1 - 0.15 * (y - y0) / max(1, y1 - y0)))
        boya(doku, _kyuz(ad, "ust"), AGIZ)
        boya(doku, _kyuz(ad, "alt"), golge(NAMLU, 0.7)[:3])
    # uc3 (1x1x1) sivri uç: bütün yüzler açık çelik
    for yz in YUZLER:
        boya(doku, _kyuz("uc3", yz), AGIZ)
    # Damar (kabarık, 1x20x2): ortası beyaz-turkuaz, aşağı ve yukarı uçlarda koyulaşır, nabız gibi açık / koyu boğumlar
    for yz in YUZLER:
        x0, y0, x1, y1 = _kyuz("damar", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                j = y - y0
                if yz in ("ust", "alt"):
                    c = golge(SIS_K, 1.0)
                else:
                    nabiz = 0.5 + 0.5 * math.sin(j * 1.05)
                    c = karistir(SIS, SIS_A, nabiz * 0.75)
                    if j < 2 or j > (y1 - y0) - 3:
                        c = karistir(SIS, SIS_K, 0.6)
                    if yz in ("sag", "sol") and (x - x0) != (0 if yz == "sag" else x1 - x0 - 1):
                        c = karistir(c, SIS_K, 0.35)
                doku.putpixel((x, y), c)
    # Siper: kara metal, üstte altın çizgi, ortaya doğru altın oyma; uçlar yukarı kıvrık (taç gibi), tepeleri altın
    metal_kutu(doku, _kyer("siper"), METAL, r, isik=1.15, parlama=0.2)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _kyuz("siper", yz)
        for x in range(x0, x1):
            doku.putpixel((x, y0), golge(ALTIN, 1.05 if (x - x0) % 2 else 0.85))
    metal_kutu(doku, _kyer("siper_uc_sag"), METAL, r, isik=1.2, parlama=0.25)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _kyuz("siper_uc_sag", yz)
        for x in range(x0, x1):
            doku.putpixel((x, y0), golge(ALTIN, 1.1))
    boya(doku, _kyuz("siper_uc_sag", "ust"), ALTIN)
    # Göbek: kara metal çerçeve, ortada turkuaz taş (iki geniş yüzde)
    metal_kutu(doku, _kyer("gobek"), METAL, r, isik=1.1, parlama=0.2)
    for yz in ("on", "arka"):
        x0, y0, x1, y1 = _kyuz("gobek", yz)
        doku.putpixel((x0 + 1, y0 + 1), SIS_A + (255,))
        doku.putpixel((x0 + 1, y0), golge(SIS, 1.0))
        doku.putpixel((x0 + 1, y0 + 2), golge(SIS_K, 1.0))
        doku.putpixel((x0, y0 + 1), golge(SIS, 0.9))
        doku.putpixel((x0 + 2, y0 + 1), golge(SIS, 0.9))
    # Kabza: koyu deri sarım, aralarda altın tel; ortada kara metal halka (iki elin arası)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _kyuz("kabza", yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                j = y - y0
                if j == 4:
                    c = golge(METAL_A, 1.0 - 0.2 * (x - x0))
                elif (x - x0 + 2 * j) % 4 == 0:
                    c = golge(ALTIN, 0.8)
                else:
                    c = golge(DERI, 1.9 - 0.5 * ((x - x0 + j) % 2))
                doku.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(doku, _kyuz("kabza", yz), DERI)
    # Topuz: kara metal, dört yanında turkuaz taş, altı altın
    metal_kutu(doku, _kyer("topuz"), METAL, r, isik=1.15, parlama=0.25)
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = _kyuz("topuz", yz)
        doku.putpixel((x0 + 1, y0 + 1), golge(SIS, 1.0))
    boya(doku, _kyuz("topuz", "alt"), golge(ALTIN, 0.8)[:3])
    kutular = [k[1:] for k in KILIC]
    silah("yikik_kral", kutular, doku, tutus=TUTUS)


# Tutuş: ana el kabzanın üst yarısında (siperin hemen altı; öbür ele yer kalır). Birinci şahısta kılıç ekranın sağ altında,
# uç sol üste yatık, nişangâhtan uzak.
TUTUS = {
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 6.5, 1.0], "scale": [1, 1, 1]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 6.5, 1.0], "scale": [1, 1, 1]},
    "firstperson_righthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.4, 1.13], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, 70, -30], "translation": [2.6, 2.4, 1.13], "scale": [0.42, 0.42, 0.42]},
}


def uret():
    ek_parcalar()
    kilic()

"""1 piksel = 1 texel (vanilya yoğunluğu) dokular için "elle boyanmış" boyayıcılar: tam model yaratıklar (Doymaz Canavar) ve
insan ek parçaları / silahlar (Kral Muhafızı). 2 kat çözünürlüklü minik dokuları için _minik.py.

    from _doku import *          # _ortak'ın her şeyi de gelir

Kutu yeri (yer) her yerde Java'daki texOffs + addBox ölçüsüyle aynı demet: (u, v, w, h, d). Şampiyon betiği bunları bir
tabloda tutar (YER / PARCALAR); `python araclar/model_denetim.py <id>` tabloyu Java'yla karşılaştırır.

Yaratık (Doymaz Canavar tekniği):
    Her malzeme koyudan açığa bir TON MERDİVENİ (ramp: elle seçilmiş liste ya da merdiven_kur(renk)). Piksel değeri =
    taban + yüz ışığı (isik) + kenar gölgesi + desen + az gürültü; sonra 2x2 Bayer titreşimiyle merdivenin bir basamağına
    oturur (merdiven). boya_kutu(img, yer, ramp, boyayici) bütün yüzleri dolaşır; boyayıcılar: deri_boyayici (pul + eklem),
    kemik_boyayici (kökten uca açılır). Üstüne: karin_plakasi, damar, yara, dis_duzlemi.
    Genlik kuralı: desen genliği basamaktan (1,0) büyük olmalı, yoksa yuvarlamada kaybolur; titreşim 0,7 ile kısık (tam
    genlik damalı gürültü verir). Yan yüzler oyunda ~%60 gölgelenir: deri tabanını +0,25 basamak açık tut (parlaklik=).

İnsan ek parçası / silah (Kral Muhafızı tekniği, düz çarpma golge()):
    metal_boya (ışık → gölge, cilalı parlama şeridi, parlak üst / koyu alt kenar, perçin, altın kenar şeridi; ince
    lamlarda yumuşak kenar), kumas_boya (dikey kıvrım, aşağı koyulaşma, altın kenar), metal_kutu (kılıç parçası için kısa
    metal), yuz_boya (bir yüzü işlevle boya: amblem, şerit, lif).
"""
import math
import random

from _ortak import *

# --- Ton merdiveni ve titreşim -----------------------------------------------------------------------------------------

BAYER = [[0.0, 0.5], [0.75, 0.25]]
YUZLER = ("ust", "alt", "sag", "on", "sol", "arka")


def merdiven(ramp, deger, x, y, titresim=0.7):
    """Değeri (ramp indeksi, kesirli) 2x2 Bayer titreşimiyle bir basamağa oturt. titresim: 1 = tam genlik (damalı)."""
    i = int(deger + (BAYER[y & 1][x & 1] - 0.375) * titresim + 0.5)
    return ramp[max(0, min(len(ramp) - 1, i))]


def yuzler(yer):
    """Kutunun yüzleri: {ad: (x0, y0, en, boy)} (boyu 0 olan yüz yok; düzlem kutu yalnız iki yüz verir)."""
    u, v, w, h, d = yer
    out = {}
    for y in YUZLER:
        x0, y0, x1, y1 = yuz(u, v, w, h, d, y)
        if x1 > x0 and y1 > y0:
            out[y] = (x0, y0, x1 - x0, y1 - y0)
    return out


def boya_kutu(img, yer, ramp, fn, tohum=0):
    """Kutunun her yüzünü fn(yuz, fx, fy, fw, fh, r) ile boya; fn döndürür: değer (ramp indeksi) | (renk,) düz renk |
    None (saydam). r: tohumlu random.Random (kutu başına)."""
    r = random.Random(tohum)
    for y, (x0, y0, fw, fh) in yuzler(yer).items():
        for fy in range(fh):
            for fx in range(fw):
                d = fn(y, fx, fy, fw, fh, r)
                px, py = x0 + fx, y0 + fy
                if d is None:
                    img.putpixel((px, py), (0, 0, 0, 0))
                elif isinstance(d, tuple):
                    img.putpixel((px, py), tuple(d[0][:3]) + (255,))
                else:
                    img.putpixel((px, py), merdiven(ramp, d, px, py) + (255,))


def isik(yuz_adi, fy, fh):
    """Yüz ışığı (basamak): üst açık, alt koyu, yanlar yukarıdan aşağı koyulaşır, arka biraz koyu."""
    if yuz_adi == "ust":
        return 0.7
    if yuz_adi == "alt":
        return -1.3
    t = fy / max(1, fh - 1)
    ek = {"on": 0.1, "arka": -0.25}.get(yuz_adi, -0.1)
    return ek + 0.45 - 1.0 * t


def kenar_golgesi(fx, fy, fw, fh, guc=0.45):
    """Yüz kenarında koyulaşma (basamak; kutunun hacmi okunsun)."""
    k = 0.0
    if fx == 0 or fx == fw - 1:
        k -= guc * 0.7
    if fy == fh - 1:
        k -= guc
    if fy == 0:
        k -= guc * 0.3
    return k


# --- Yaratık desenleri ---------------------------------------------------------------------------------------------------

def pul_deseni(fx, fy, hucre_tonlari, en=3, boy=2):
    """Pul: kayık sıralı en×boy hücreler, her biri yuvarlak bir pul: üst ortası parlak, yan kenarları hafif, alt ortası
    koyu (yay biçimli gölge); hücre başına ton farkı. Yan yana yatay çizgi yerine balık pulu gibi okunur.
    hucre_tonlari: kutu başına boş sözlük (hücre tonları burada saklanır)."""
    satir = fy // boy
    kay = (satir % 2) * (en // 2)
    sutun = (fx + kay) // en
    ic_x, ic_y = (fx + kay) % en, fy % boy
    t = hucre_tonlari.get((satir, sutun))
    if t is None:
        t = hucre_tonlari[(satir, sutun)] = random.Random(satir * 131 + sutun * 17).uniform(-0.2, 0.2)
    kenar_x = ic_x == 0 or ic_x == en - 1
    # Genlik merdiven basamağından büyük olmalı (1.0): yoksa yuvarlamada kaybolur, yüz düz görünür
    if ic_y == boy - 1:
        return t - (0.45 if kenar_x and en > 2 else 1.0)
    if ic_y == 0:
        return t + (0.15 if kenar_x and en > 2 else 0.95)
    return t - (0.4 if kenar_x else 0.0)


def deri_boyayici(taban=3.6, eklem_ust=0, eklem_alt=0, karin_yuzu=None, pul=(3, 2), pul_alt=True, golge_alt=True,
                  parlaklik=0.0):
    """Pullu deri (boya_kutu için). taban: ramp basamağı; eklem_ust/alt: yan yüzlerin üst/alt kaç satırı eklem gölgesi;
    karin_yuzu: o yüz boş bırakılır (sonra karin_plakasi); pul: (en, boy) hücre, None = pulsuz; parlaklik: bütün deriye
    eklenen basamak (oyunda yan yüzler gölgelenir: koyu ana renk morun koyusuna kaymasın diye +0,25)."""
    tonlar = {}

    def fn(y, fx, fy, fw, fh, r):
        if karin_yuzu and y == karin_yuzu:
            return None  # sonra plaka boyanır
        d = taban + parlaklik + isik(y, fy, fh) + kenar_golgesi(fx, fy, fw, fh)
        if pul and (y != "alt" or pul_alt):
            d += pul_deseni(fx + (7 if y == "sol" else 0) + (13 if y == "arka" else 0), fy, tonlar, *pul)
        if y not in ("ust", "alt"):
            if eklem_ust and fy < eklem_ust:
                d -= 0.6 * (eklem_ust - fy) / eklem_ust
            if eklem_alt and fy >= fh - eklem_alt:
                d -= 0.6 * (fy - (fh - eklem_alt) + 1) / eklem_alt
        if not golge_alt and y not in ("ust", "alt"):
            d += 0.35 * fy / max(1, fh - 1)
        if r.random() < 0.025:
            d += r.choice((-0.7, 0.6))
        return d
    return fn


def karin_plakasi(img, x0, y0, w, h, deri_ramp, karin_ramp, plaka=3, kenar_pay=1, ust_pay=0, tohum=0):
    """Karın plakaları (yüzün dikdörtgeni x0, y0, w, h içine): yatay bantlar (üst satır parlak, alt satır ek yeri koyu),
    yanlarda kenar_pay kadar deri, geniş yüzde orta dikiş. Göğüs → karın → kalça kesintisiz sürsün diye aynı plaka boyu."""
    r = random.Random(tohum)
    for fy in range(ust_pay, h):
        for fx in range(w):
            px, py = x0 + fx, y0 + fy
            yan = min(fx, w - 1 - fx)
            if yan < kenar_pay:
                d = 3.0 + (0.3 if yan == kenar_pay - 1 else -0.2) - 0.6 * (fy / max(1, h - 1))
                img.putpixel((px, py), merdiven(deri_ramp, d, px, py) + (255,))
                continue
            bant = (fy - ust_pay) % plaka
            d = 3.2 - 0.9 * (fy / max(1, h - 1))
            if bant == 0:
                d += 0.8
            elif bant == plaka - 1:
                d -= 1.1
            if yan == kenar_pay:
                d -= 0.6
            if w >= 8 and fx in (w // 2 - (1 if w % 2 == 0 else 0), w // 2) and bant != 0:
                d -= 0.35
            if r.random() < 0.06:
                d += r.choice((-0.6, 0.5))
            img.putpixel((px, py), merdiven(karin_ramp, d, px, py) + (255,))


def kemik_boyayici(uc_yukari=True, taban=3.0, halka=2):
    """Kemik (diken, boynuz, pençe, diş, kuyruk ucu; boya_kutu için): kökü koyu (deriye karışır), uca doğru açılır;
    büyüme halkaları, ince çatlak. uc_yukari: uç kutunun üstünde (False: pençe gibi aşağıda). Büyük alanda kemik zırh
    gibi okunur: yaratıkta yalnız uçlara."""
    def fn(y, fx, fy, fw, fh, r):
        if y == "ust":
            return taban + 1.6 if uc_yukari else taban - 0.6
        if y == "alt":
            return taban - 1.4 if uc_yukari else taban + 1.2
        t = fy / max(1, fh - 1)          # 0 üst, 1 alt
        uca = (1 - t) if uc_yukari else t  # 1 = uç
        d = taban - 1.0 + 2.4 * uca + kenar_golgesi(fx, fy, fw, fh, 0.35)
        if y in ("sag", "arka"):
            d -= 0.45
        if halka and fh > 3 and fy % halka == 0 and 0 < uca < 0.85:
            d -= 0.4
        if r.random() < 0.08:
            d -= 0.6
        return d
    return fn


def kok_karistir(img, yer, ramp, deger=2.2, yuz_adlari=("sag", "on", "sol", "arka")):
    """Kemik parçanın kökü (yan yüzlerin alt satırı) deri merdiveninden: diken / boynuz deriden çıkıyor gibi okunur."""
    for yz in yuz_adlari:
        x0, y0, w, h = yuzler(yer)[yz]
        for fx in range(w):
            img.putpixel((x0 + fx, y0 + h - 1), merdiven(ramp, deger, x0 + fx, y0 + h - 1) + (255,))


DAMAR = (232, 110, 214)
DAMAR_ORTA = (255, 176, 240)


def damar(img, x0, y0, w, h, sayi, tohum, uzun=(3, 6), renk=DAMAR, orta=DAMAR_ORTA):
    """Deride parlayan damar çatlakları (varsayılan boşluk pembesi; lav, buz, zehir için renk ver): kısa dallanan çizgiler,
    her üçüncü piksel orta rengi, çevresi koyu (derinlik)."""
    r = random.Random(tohum)
    for _ in range(sayi):
        x, y = r.randrange(1, w - 1), r.randrange(1, h - 1)
        for i in range(r.randint(*uzun)):
            px, py = x0 + x, y0 + y
            img.putpixel((px, py), (orta if i % 3 == 1 else renk) + (255,))
            # çatlağın iki yanı koyu (derinlik)
            for ox, oy in ((1, 0), (-1, 0), (0, 1)):
                qx, qy = x + ox, y + oy
                if 0 <= qx < w and 0 <= qy < h:
                    c = img.getpixel((x0 + qx, y0 + qy))
                    if c[:3] not in (renk, orta):
                        img.putpixel((x0 + qx, y0 + qy), golge(c, 0.78))
            x += r.choice((-1, 0, 1))
            y += r.choice((0, 1, 1)) if r.random() < 0.6 else 0
            x, y = max(0, min(w - 1, x)), max(0, min(h - 1, y))


def yara(img, x0, y0, uzun, renk, egim=1):
    """Eski yara izi: açık çizgi (renk: karın merdiveninin açığı), altı koyu."""
    for i in range(uzun):
        px, py = x0 + i, y0 + (i * egim) // 2
        img.putpixel((px, py), tuple(renk[:3]) + (255,))
        c = img.getpixel((px, py + 1))
        img.putpixel((px, py + 1), golge(c, 0.7))


def dis_duzlemi(img, x0, y0, w, asagi, kok, uc):
    """2 satırlık diş sırası (düzlem kutunun yüzüne; saydam aralıklı). asagi: dişler aşağı sivrilir (üst çene).
    kok / uc: diş kökü ve ucu rengi (kemik merdiveninin iki açık basamağı)."""
    for fx in range(w):
        kok_var = fx % 3 != 2
        uc_var = fx % 3 == 0
        kok_y, uc_y = (0, 1) if asagi else (1, 0)
        img.putpixel((x0 + fx, y0 + kok_y), (kok if kok_var else (0, 0, 0)) + ((255,) if kok_var else (0,)))
        img.putpixel((x0 + fx, y0 + uc_y), (uc if uc_var else (0, 0, 0)) + ((255,) if uc_var else (0,)))


def sirt_cizgisi(img, x0, y0, w, h):
    """Yüzün ortasından boyuna koyu şerit (dikenlerin çıktığı sırt çizgisi); var olan pikselleri koyulaştırır."""
    orta = w // 2
    for fy in range(h):
        for fx in (orta - 1, orta) if w % 2 == 0 else (orta - 1, orta, orta + 1):
            c = img.getpixel((x0 + fx, y0 + fy))
            img.putpixel((x0 + fx, y0 + fy), golge(c, 0.72 if fx in (orta - 1, orta + (0 if w % 2 == 0 else 1)) else 0.6))


# --- İnsan ek parçası ve silah: metal, kumaş ------------------------------------------------------------------------------

YAN_ISIK = {"on": 1.0, "arka": 0.9, "sag": 0.86, "sol": 0.86}


def metal_boya(img, yer, renk, tohum=0, parlama=0.16, alt_kenar=0.55, percin=None, trim=None, trim_satir=1):
    """Metal plaka (omuzluk, miğfer, göğüs, dizlik): yan yüzlerde yukarıdan aşağı ışık → gölge, üstten çeyrekte cilalı
    parlama şeridi, üst kenarda parlak çizgi, alt kenarda koyu çizgi, yüz kenar sütunları hafif koyu; üst yüz kubbe gibi
    ortası parlak, alt yüz koyu. İnce (2 satırlık) lamlarda kenar çizgileri yumuşak: yoksa omuzluk çizgili görünür.
    percin: perçin rengi (yan yüzlerin köşelerine); trim: alt kenar şeridinin rengi (altın kenar), trim_satir: kaç satır."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fw, fh = x1 - x0, y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, fh - 1) if fh > 1 else 0.3
                oran = isik_ * (1.14 - 0.42 * t)
                oran += parlama * math.exp(-((t - 0.28) / 0.16) ** 2)
                if fw > 2 and x in (x0, x1 - 1):
                    oran *= 0.84
                oran *= 1 + r.uniform(-0.035, 0.035)
                img.putpixel((x, y), golge(renk, oran))
        if fh > 1:
            ince = fh <= 2
            for x in range(x0, x1):
                img.putpixel((x, y0), golge(renk, isik_ * (1.14 if ince else 1.3)))
            for x in range(x0, x1):
                img.putpixel((x, y1 - 1), golge(renk, isik_ * (max(alt_kenar, 0.8) if ince else alt_kenar)))
        if trim and fh > 2:
            for s in range(trim_satir):
                yy = y1 - 2 - s
                for x in range(x0, x1):
                    img.putpixel((x, yy), golge(trim, (1.15 if s == trim_satir - 1 else 0.95) * (0.9 if x in (x0, x1 - 1) else 1)))
        if percin and fw >= 4 and fh >= 3:
            for px in (x0 + 1, x1 - 2):
                py = y0 + 1 if fh < 5 else y0 + 2
                img.putpixel((px, py), golge(percin, 1.2))
                if py + 1 < y1 - 1:
                    img.putpixel((px, py + 1), golge(percin, 0.7))
    x0, y0, x1, y1 = yuz(u, v, w, h, d, "ust")
    for x in range(x0, x1):
        for y in range(y0, y1):
            dx = (x - x0 + 0.5) / max(1, x1 - x0) - 0.5
            dy = (y - y0 + 0.5) / max(1, y1 - y0) - 0.5
            oran = 1.3 - 0.9 * (dx * dx + dy * dy) + r.uniform(-0.03, 0.03)
            if x in (x0, x1 - 1) or y in (y0, y1 - 1):
                oran *= 0.82
            img.putpixel((x, y), golge(renk, oran))
    x0, y0, x1, y1 = yuz(u, v, w, h, d, "alt")
    for x in range(x0, x1):
        for y in range(y0, y1):
            img.putpixel((x, y), golge(renk, 0.5 + r.uniform(-0.03, 0.03)))


def kumas_boya(img, yer, renk, tohum=0, kivrim=3, kenar=(236, 190, 70), ust_kenar=None):
    """Kumaş (pelerin, peştamal, tüy, sancak): dikey kıvrımlar (açık / koyu sütunlar, aşağı doğru hafif kayık), aşağı doğru
    koyulaşma, altta kenar şeridi (kenar=None: yok), üstte ust_kenar rengi tek satır."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fw, fh = x1 - x0, y1 - y0
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, fh - 1)
                faz = (x - x0 + (y - y0) * 0.15) * 2 * math.pi / kivrim
                oran = isik_ * (1.06 - 0.22 * t) * (1 + 0.13 * math.sin(faz))
                oran *= 1 + r.uniform(-0.04, 0.04)
                img.putpixel((x, y), golge(renk, oran))
        if kenar and fh > 3:
            for x in range(x0, x1):
                img.putpixel((x, y1 - 1), golge(kenar, 0.8))
                img.putpixel((x, y1 - 2), golge(kenar, 1.1 if (x - x0) % 2 == 0 else 0.95))
        if ust_kenar and fh > 3:
            for x in range(x0, x1):
                img.putpixel((x, y0), golge(ust_kenar, 1.05))
    for yz in ("ust", "alt"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                img.putpixel((x, y), golge(renk, 0.8 if yz == "ust" else 0.6))


def yuz_boya(img, yer, yz, fn):
    """Bir yüzün her pikselini fn(i, j, w, h) → renk | None ile boya (None = dokunma): amblem, şerit, lif, arma."""
    u, v, w, h, d = yer
    x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
    for i in range(x1 - x0):
        for j in range(y1 - y0):
            c = fn(i, j, x1 - x0, y1 - y0)
            if c is not None:
                img.putpixel((x0 + i, y0 + j), c if len(c) == 4 else c + (255,))


def metal_kutu(img, yer, renk, r, isik=1.0, parlama=0.15):
    """Silah parçası için kısa metal boyası (siper, topuz, uç): yan yüzlerde ışık → gölge + parlama, alt satır koyu, üst
    yüz aydınlık, alt koyu. r: silah boyunca paylaşılan random.Random (çağrı sırası dokuyu belirler)."""
    u, v, w, h, d = yer
    for yz, yan in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fh = y1 - y0
        for xx in range(x0, x1):
            for yy in range(y0, y1):
                t = (yy - y0) / max(1, fh - 1) if fh > 1 else 0.3
                oran = isik * yan * (1.12 - 0.36 * t) + parlama * math.exp(-((t - 0.25) / 0.2) ** 2)
                if fh > 1 and yy == y1 - 1:
                    oran *= 0.72
                img.putpixel((xx, yy), golge(renk, oran * (1 + r.uniform(-0.03, 0.03))))
    boya(img, yuz(u, v, w, h, d, "ust"), golge(renk, isik * 1.25))
    boya(img, yuz(u, v, w, h, d, "alt"), golge(renk, isik * 0.55))


# --- İnsan ek parçası yerleşimleri (Java InsanParcalari ile aynı; kurucuya verilen (u, v)'den) -----------------------------
# Her işlev {parça adı: (u, v, w, h, d)} döndürür; şampiyon betiği PARCALAR'ına ekler (`PARCALAR.update(omuzluk_yerleri(80, 0))`).

def migfer_yerleri(u, v):
    """InsanParcalari.migfer: bant 10x2x10, kubbe 9x2x9, tepe 5x1x5 (blok 60x23)."""
    return {"bant": (u, v, 10, 2, 10), "kubbe": (u, v + 12, 9, 2, 9), "tepe": (u + 40, v, 5, 1, 5)}


def tuy_yerleri(u, v, u_uc=None, v_uc=None):
    """InsanParcalari.tuy: tüy 2x6x4 (u, v), ucu 2x5x3 (verilmezse (u, v + 10)); blok 12x18."""
    return {"tuy": (u, v, 2, 6, 4), "tuy_uc": (u if u_uc is None else u_uc, v + 10 if v_uc is None else v_uc, 2, 5, 3)}


def gogus_yerleri(u, v):
    """InsanParcalari.gogusPlakasi: plaka 9x7x1, amblem 3x4x1 (u + 20, v); blok 28x8."""
    return {"gogus": (u, v, 9, 7, 1), "amblem": (u + 20, v, 3, 4, 1)}


def kemer_yerleri(u, v):
    """InsanParcalari.kemer: kemer 9x2x5, toka 3x3x1 (u + 28, v); blok 36x7."""
    return {"kemer": (u, v, 9, 2, 5), "toka": (u + 28, v, 3, 3, 1)}


def pestamal_yerleri(u, v, en=4, boy=8):
    """InsanParcalari.pestamal: en x boy x 1 (4x8: blok 10x9)."""
    return {"etek": (u, v, en, boy, 1)}


def pelerin_yerleri(u, v, en=10, boy=14):
    """InsanParcalari.pelerin: en x boy x 1 (10x14: blok 22x15). Ön yüz iç, arka yüz dış."""
    return {"pelerin": (u, v, en, boy, 1)}


def omuzluk_yerleri(u, v, yuvarlak=False):
    """InsanParcalari.omuzluk: kubbe 7x4x7, lam1 6x2x6 (u, v + 11), lam2 5x2x5 (u, v + 19), kanat 1x2x5 (u + 28, v);
    blok 40x26. İki omuz aynı yeri paylaşır (sol ayna). yuvarlak: kanat yerine artı biçimli iki yuvarlatma katı
    omuz_x 9x3x5 (u + 28, v) ve omuz_z 5x3x9 (u + 28, v + 8); blok 56x26."""
    out = {"omuz": (u, v, 7, 4, 7), "lam1": (u, v + 11, 6, 2, 6), "lam2": (u, v + 19, 5, 2, 5)}
    if yuvarlak:
        out.update({"omuz_x": (u + 28, v, 9, 3, 5), "omuz_z": (u + 28, v + 8, 5, 3, 9)})
    else:
        out["kanat"] = (u + 28, v, 1, 2, 5)
    return out


def kurk_omuzluk_yerleri(u, v):
    """InsanParcalari.kurkOmuzluk: iri yığın 8x4x8 (u, v), alt kat 7x2x7 (u + 32, v); blok 60x12."""
    return {"kurk_omuz": (u, v, 8, 4, 8), "kurk_omuz2": (u + 32, v, 7, 2, 7)}


def hayvan_basligi_yerleri(u, v):
    """InsanParcalari.hayvanBasligi: kafa 9x4x9 (u, v), burun 4x3x4 (u + 36, v), burun ucu 2x1x1 (u + 52, v), kulak 2x3x2
    (u + 58, v; iki kulak aynı yer), ense postu 8x7x1 (u + 66, v); blok 84x13."""
    return {"hayvan_kafa": (u, v, 9, 4, 9), "burun": (u + 36, v, 4, 3, 4), "burun_uc": (u + 52, v, 2, 1, 1),
            "kulak": (u + 58, v, 2, 3, 2), "ense_post": (u + 66, v, 8, 7, 1)}


def sancak_yerleri(u, v):
    """NesneParcalari.sirtSancagi: direk 1x26x1 (u, v), topuz 2x2x2 (u + 4, v), kol 7x1x1 (u + 4, v + 4), bayrak 7x10x1
    (u + 4, v + 6); blok 20x27."""
    return {"direk": (u, v, 1, 26, 1), "direk_uc": (u + 4, v, 2, 2, 2), "direk_kol": (u + 4, v + 4, 7, 1, 1),
            "bayrak": (u + 4, v + 6, 7, 10, 1)}


def kol_zirhi_yerleri(u, v):
    """InsanParcalari.dirseklik (u, v) ve bileklik (u + 20, v): ikisi de 5x2x5; blok 40x7."""
    return {"dirsek": (u, v, 5, 2, 5), "bilek": (u + 20, v, 5, 2, 5)}


def bacak_zirhi_yerleri(u, v):
    """InsanParcalari.dizlik (u, v) 3x3x2 ve uylukPlakasi (u, v + 6) 4x4x5; blok 18x15."""
    return {"dizlik": (u, v, 3, 3, 2), "uyluk": (u, v + 6, 4, 4, 5)}


# --- Kürk (1. turdan: Fırtına Ayısı, Kurt Avcı, Ölmez Savaşçı) -----------------------------------------------------------

def kurk_boyayici(taban=5.0, parlaklik=0.0, tutam=(3, 4), tohum=0, golge=1.0, desen=1.0):
    """Kürk (boya_kutu için; yaratık, ton merdiveniyle): yan yüzlerde aşağı sarkan, kayık sıralı tutamlar (tutam = (en, boy)
    piksel): tutamın kökü (üst satırı) açık, ucu koyulaşır, uçta iki köşe (tutamlar arası boşluk) koyu, ortası uzar; tutam
    başına küçük ton farkı. Üst yüzde iri benekli tutam uçları, alt yüz koyu; yüz ışığı golge ile, desen genliği desen ile
    ölçeklenir. Uzun tüy (yele, saçak) için dar ve uzun tutam: (1, 4) / (1, 6); kısa tüy (burun, el): (1, 2).
    Kürk deseni dersleri (Fırtına Ayısı): sütun başına rastgele faz yakından çakıl taşı gibi, her satırda aynı yukarıdan-aşağı
    geçiş yatay bant (zebra) gibi okunur; işe yarayan kayık sıralı V tutam, düşey geçiş küçük (±0,4), V köşeleri büyük."""
    en, boy = tutam
    tonlar = {}

    def fn(y, fx, fy, fw, fh, r):
        d = taban + parlaklik + golge * isik(y, fy, fh) + kenar_golgesi(fx, fy, fw, fh, 0.35)
        if y in ("ust", "alt"):
            d += desen * (0.6 if gur(fx // 2, fy // 2, tohum + YUZLER.index(y)) > 0.55 else -0.35)
        else:
            ofs = (7 if y == "sol" else 0) + (13 if y == "arka" else 0)
            satir = fy // boy
            kay = (satir % 2) * (en // 2 + (en % 2))
            sutun = (fx + ofs + kay) // en
            ic_x, ic_y = (fx + ofs + kay) % en, fy % boy
            t = tonlar.get((satir, sutun))
            if t is None:
                t = tonlar[(satir, sutun)] = (gur(satir, sutun, tohum) - 0.5) * 0.5
            yan = min(ic_x, en - 1 - ic_x)
            # V biçimli tutam: kenar sütunlar ucun iki köşesi (koyu boşluk, yukarı doğru incelir), orta sütun kökte
            # parlak; düz yukarıdan aşağı geçiş yatay bant gibi okunuyordu, onu küçük tutup V'yi büyük tut
            d += t + desen * (0.35 - 0.5 * ic_y / max(1, boy - 1))
            if en > 2 and yan == 0 and ic_y >= boy // 2:
                d -= desen * (0.6 + 0.5 * (ic_y - boy // 2) / max(1, boy - 1 - boy // 2))
            elif yan > 0 and ic_y <= 1:
                d += 0.5 * desen
        if r.random() < 0.02:
            d += r.choice((-0.6, 0.5))
        return d
    return fn


def kurk_boya(img, yer, renk, tohum=0, uc_saydam=False, alt_koyu=0.3, uzun=1.0, uc_renk=None):
    """Kürk (insan ek parçası; düz çarpma golge(), merdivensiz): yan yüzlerde aşağı akan tutam şeritleri (açık / koyu sütunlar,
    tutam başına ton), aşağı doğru koyulaşma (alt_koyu), üst kenarda açık uçlar (uc_renk; verilmezse renk); üst yüz benekli
    açık. uc_saydam: yan yüzlerin alt satırında saydam dişler (yırtık / püsküllü kenar); uzun > 1 şeritleri uzatır (post,
    pelerin). Kürk yığını omuzluk, hayvan kafası başlık, kürk pelerin (Ölmez Savaşçı)."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        fh = y1 - y0
        tutam = {}
        for x in range(x0, x1):
            tutam[x] = r.uniform(-0.1, 0.1)
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, fh - 1)
                serit = 0.12 * math.sin((x - x0) * 2.2 + (y - y0) * 0.5 / uzun + tohum)
                oran = isik_ * (1.1 - alt_koyu * t) * (1 + serit + tutam[x]) * (1 + r.uniform(-0.05, 0.05))
                c = golge(renk, oran)
                if y == y0 and (x - x0) % 2 == 0:
                    c = golge(uc_renk or renk, 1.15)
                if uc_saydam and y == y1 - 1 and (x - x0) % 3 == 1:
                    img.putpixel((x, y), (0, 0, 0, 0))
                    continue
                img.putpixel((x, y), c)
    for yz, k in (("ust", 1.15), ("alt", 0.6)):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                img.putpixel((x, y), golge(renk, k * (1 + 0.12 * math.sin(x * 1.7 + y * 2.3) + r.uniform(-0.06, 0.06))))


def sac_boya(img, yer, renk, koyu, tohum=0):
    """At kılı / sakal / püskül (insan, düz çarpma): aşağı akan ince lifler (üç sütunda bir koyu, satırla kayar); üst ve alt
    yüz koyu (Hilal Mızrak)."""
    u, v, w, h, d = yer
    r = random.Random(tohum)
    for yz, isik_ in YAN_ISIK.items():
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, y1 - y0 - 1)
                lif = (x - x0 + (y - y0) // 3) % 3
                c = golge(renk if lif else koyu, isik_ * (1.08 - 0.18 * t) * (1 + r.uniform(-0.04, 0.04)))
                img.putpixel((x, y), c)
    for yz in ("ust", "alt"):
        boya(img, yuz(u, v, w, h, d, yz), golge(koyu, 0.9))


# --- Çizgi: şimşek / savaş boyası (tek algoritma) ------------------------------------------------------------------------

def cizgi_yolu(noktalar):
    """Noktalar (fx, fy) arası kırık çizginin pikselleri, sırayla (köşe pikselleri iki kez geçer)."""
    yol = []
    for (ax, ay), (bx, by) in zip(noktalar, noktalar[1:]):
        n = max(abs(bx - ax), abs(by - ay), 1)
        for i in range(n + 1):
            yol.append((round(ax + (bx - ax) * i / n), round(ay + (by - ay) * i / n)))
    return yol


def cizgi(img, x0, y0, w, h, noktalar, ramp, kalin=False, parilti=False):
    """Yüzün (x0, y0, w, h) içinde noktalar arası zikzak / fırça çizgisi; yüzün dışına taşan pikseller atlanır.
    parilti=True (şimşek, büyü izi, parlayan damar): çekirdek ramp'ın en açığı (düz renk), kalin ise sağ komşusu bir basamak
    koyu; önce çizginin dört komşusu ramp[0]'a %30 karışır (hafif parıltı: sekiz komşu ya da güçlü karışım lekeler).
    parilti=False (savaş boyası, kan, is): fırça izi; çekirdek ramp'ta 2,4 basamak (her üçüncü piksel +0,4, son piksel −0,6:
    fırça kalkarken incelir), kalin ise sağ komşusu 1,2 basamak (titreşimli). ramp: en az 4 basamaklı koyu → açık liste."""
    yol = cizgi_yolu(noktalar)
    icinde = lambda fx, fy: 0 <= fx < w and 0 <= fy < h
    if parilti:
        for fx, fy in yol:
            for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                if icinde(fx + ox, fy + oy) and (fx + ox, fy + oy) not in yol:
                    c = img.getpixel((x0 + fx + ox, y0 + fy + oy))
                    img.putpixel((x0 + fx + ox, y0 + fy + oy), karistir(c, ramp[0], 0.3))
        for fx, fy in yol:
            if icinde(fx, fy):
                img.putpixel((x0 + fx, y0 + fy), tuple(ramp[-1][:3]) + (255,))
            if kalin and icinde(fx + 1, fy):
                img.putpixel((x0 + fx + 1, y0 + fy), tuple(ramp[-2][:3]) + (255,))
        return
    for i, (fx, fy) in enumerate(yol):
        if icinde(fx, fy):
            px, py = x0 + fx, y0 + fy
            img.putpixel((px, py), merdiven(ramp, 2.4 - 0.6 * (i == len(yol) - 1) + (0.4 if i % 3 == 0 else 0), px, py) + (255,))
        if kalin and icinde(fx + 1, fy):
            px, py = x0 + fx + 1, y0 + fy
            img.putpixel((px, py), merdiven(ramp, 1.2, px, py) + (255,))


# --- Deri şerit / kayış, diken -------------------------------------------------------------------------------------------

DERI_MERDIVENI = [(34, 20, 12), (54, 32, 18), (78, 48, 28), (104, 66, 40), (130, 88, 56), (156, 112, 74)]


def deri_serit(img, x0, y0, w, h, satirlar, ramp=DERI_MERDIVENI, dikis=True):
    """Yüzün (x0, y0, w, h) verilen satırlarına deri sargı / kayış (bilek sargısı, bant): üst satır parlak, alt satır koyu,
    kenar sütunlar koyu; dikis ise ortadaki satırda iki pikselde bir açık dikiş noktası (ramp'ın en açığı). ramp 6 basamak."""
    for j, fy in enumerate(satirlar):
        for fx in range(w):
            d = 3.2 - 1.2 * (j == len(satirlar) - 1) + 0.8 * (j == 0) - 0.4 * (fx in (0, w - 1))
            img.putpixel((x0 + fx, y0 + fy), merdiven(ramp, d, x0 + fx, y0 + fy) + (255,))
        if dikis and len(satirlar) >= 2 and j == len(satirlar) // 2:
            for fx in range(1, w - 1, 2):
                img.putpixel((x0 + fx, y0 + fy), tuple(ramp[-1][:3]) + (255,))


DIKEN_UC = (176, 178, 190)      # çelik
DIKEN_KOK = (62, 58, 74)        # kara çelik


def diken_boya(img, yer, uc, tohum, uc_renk=DIKEN_UC, kok_renk=DIKEN_KOK):
    """İki parçalı diken (Java InsanParcalari.diken / YaratikParcalari.diken: taban + uç) için metal: tabanın (uc=False)
    kökü kok_renk'ten uca doğru uc_renk'e açılır, uç parçası (uc=True) neredeyse bütünüyle parlak; yan yüzlerde sol kenar
    ince parlak sırt, üst yüz parlak, alt yüz koyu. Kemik diken için kemik_boyayici (yaratık)."""
    r = random.Random(tohum)
    u, v, w, h, d = yer
    for yz in ("on", "arka", "sag", "sol"):
        x0, y0, x1, y1 = yuz(u, v, w, h, d, yz)
        for x in range(x0, x1):
            for y in range(y0, y1):
                t = (y - y0) / max(1, y1 - y0 - 1)          # 0 üst (uca yakın), 1 kök
                if uc:
                    t = t * 0.5
                renk = karistir(golge(uc_renk, 1.15), golge(kok_renk, 0.9), min(1, t * 1.1))
                oran = YAN_ISIK[yz] * (1 + r.uniform(-0.04, 0.04))
                if x == x0 and w + d > 2:
                    oran *= 1.12
                img.putpixel((x, y), golge(renk, oran))
    boya(img, yuz(u, v, w, h, d, "ust"), golge(uc_renk, 1.3 if uc else 1.05))
    boya(img, yuz(u, v, w, h, d, "alt"), golge(kok_renk, 0.6))

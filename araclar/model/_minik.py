"""Minik modellerin (client/model/MinikIskelet) elle boyanmış gibi duran dokuları için yardımcılar: 2 kat çözünürlük
(model pikseli başına 2x2 doku pikseli), ton kaydırmalı paletler, malzeme desenleri (kürk, kumaş, deri, kamış) ve ortak
minik gövde. Kullanım (araclar/model/<id>.py):

    from _minik import *

    def uret():
        t = Tuval()                                  # 128x64 model pikseli → 256x128 resim
        minik_govde(t, ten=KURK, giysi=YESIL, bacak=KAHVE, ayak=KOYU)
        t.kutu(64, 0, 14, 2, 14, kumas(KIRMIZI))    # Java: texOffs(64, 0).addBox(.., 14, 2, 14)
        x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, "on")  # yüz dikdörtgeni, DOKU pikseli
        t.koy(x0 + 3, y0 + 6, (20, 16, 10))          # tek doku pikseli
        t.kaydet("zehirli_izci")

Koordinat kuralı: kutu / yüz çağrıları MODEL pikselinde (Java texOffs ve kutu boyutu; yarım piksel olur: 2.5), koy / boya /
daire DOKU pikselinde (yüz dikdörtgeninin içinden). Açılım yerleşimi _ortak.py başındaki çizimle aynı.
Renk tonu: ton(renk, k) — k < 0 koyu (gölge mora / soğuğa kayar), k > 0 açık (ışık sarıya / sıcağa kayar); düz
koyulaştırma yerine bunu kullan, elle boyanmış görünüşün yarısı budur.
"""
from PIL import Image

# Renk yardımcıları _ortak'ta (tek yer); buradan da dışa verilir: `from _minik import *` hepsini getirir.
from _ortak import DOKU_KOK, golge, gur, hex_, karistir, merdiven_kur, ton

import math
import os

OLCEK = 2


# --- Malzemeler: f(x, y, en, boy, yuz) → (renk, k) ------------------------------------------------------------------
# x, y yüzün içinde doku pikseli; en, boy yüzün doku pikseli boyu; yuz: "ust", "alt", "on", "arka", "sag", "sol".

def kurk(renk, tohum=0, yogunluk=0.2):
    """Kürk: aşağı yatık kısa tutamlar (iki piksel boy, sütun başına kaymış), seyrek açık uçlar, ince kırıntı."""
    def f(x, y, en, boy, yuz):
        n = gur(x, (y + (x * 5) % 3) // 2, tohum)
        k = (gur(x, y, tohum + 7) - 0.5) * 0.3
        if n < yogunluk:
            k -= 0.85
        elif n > 1 - yogunluk * 0.55:
            k += 0.7
        return renk, k
    return f


def kumas(renk, tohum=0):
    """Kumaş: çapraz dokuma izi (dimi), seyrek iplik düğümü."""
    def f(x, y, en, boy, yuz):
        k = -0.28 if (x + 2 * y) % 4 == 0 else 0.0
        if gur(x // 2, y, tohum) < 0.06:
            k -= 0.35
        k += (gur(x, y, tohum + 3) - 0.5) * 0.12
        return renk, k
    return f


def deri(renk, tohum=0):
    """Deri: lekeli aşınma (açık), ince çizik."""
    def f(x, y, en, boy, yuz):
        k = (gur(x, y, tohum) - 0.5) * 0.25
        if gur(x // 2, y // 2, tohum + 1) < 0.12:
            k += 0.45
        if gur(x, y // 3, tohum + 2) < 0.04:
            k -= 0.5
        return renk, k
    return f


def duz(renk, gurultu=0.1, tohum=0):
    """Neredeyse düz yüzey (boyalı tahta, kemik, metal): yalnız hafif kırıntı."""
    def f(x, y, en, boy, yuz):
        return renk, (gur(x, y, tohum) - 0.5) * gurultu * 2
    return f


# --- Tuval -----------------------------------------------------------------------------------------------------------

class Tuval:
    """Model pikseli ölçeğinde açılımları olan, OLCEK kat çözünürlüklü doku (Java'da LayerDefinition.create(ag, en, boy))."""

    def __init__(self, en=128, boy=64, olcek=OLCEK):
        self.o = olcek
        self.img = Image.new("RGBA", (en * olcek, boy * olcek), (0, 0, 0, 0))
        self.p = self.img.load()

    # piksel
    def koy(self, x, y, renk):
        x, y = int(x), int(y)
        if 0 <= x < self.img.width and 0 <= y < self.img.height:
            self.p[x, y] = tuple(renk[:3]) + ((renk[3] if len(renk) > 3 else 255),)

    def al(self, x, y):
        return self.p[int(x), int(y)]

    def sil(self, x, y):
        self.koy(x, y, (0, 0, 0, 0))

    def golgele(self, x, y, k):
        """Var olan pikseli k ton aç / koyulaştır (saydamsa dokunma)."""
        c = self.al(x, y)
        if c[3]:
            self.koy(x, y, ton(c, k))

    def boya(self, dik, renk, oran=1.0):
        """Doku dikdörtgenini (x0, y0, x1, y1; x1/y1 hariç) renge karıştır (oran 1 = tam örtme)."""
        x0, y0, x1, y1 = dik
        for x in range(x0, x1):
            for y in range(y0, y1):
                c = self.al(x, y)
                self.koy(x, y, renk if oran >= 1 or not c[3] else karistir(c, renk, oran))

    def daire(self, cx, cy, r, renk, oran=1.0):
        """(cx, cy) merkezli, r yarıçaplı dolu daire (doku pikseli; merkez yarım piksel olabilir)."""
        for x in range(int(cx - r - 1), int(cx + r + 2)):
            for y in range(int(cy - r - 1), int(cy + r + 2)):
                if (x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2 <= r * r:
                    c = self.al(x, y)
                    self.koy(x, y, renk if oran >= 1 or not c[3] else karistir(c, renk, oran))

    # açılım
    def yuz(self, u, v, w, h, d, ad):
        """Kutunun bir yüzünün DOKU pikseli dikdörtgeni (x0, y0, x1, y1; x1/y1 hariç). ad: on, arka, sag, sol, ust, alt."""
        x0, y0, x1, y1 = {
            "ust": (u + d, v, u + d + w, v + d),
            "alt": (u + d + w, v, u + d + 2 * w, v + d),
            "sag": (u, v + d, u + d, v + d + h),
            "on": (u + d, v + d, u + d + w, v + d + h),
            "sol": (u + d + w, v + d, u + 2 * d + w, v + d + h),
            "arka": (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h),
        }[ad]
        o = self.o
        return (round(x0 * o), round(y0 * o), round(x1 * o), round(y1 * o))

    def kutu(self, u, v, w, h, d, malzeme, yuzler=("ust", "alt", "sag", "on", "sol", "arka"), isik=True, kenar=0.45):
        """Kutunun açılımını malzemeyle boya. isik: üst açık, alt koyu, yanlar yukarıdan aşağı kararır (hacim);
        kenar: yüzlerin dış çerçevesi bu kadar ton koyu (0 = yok)."""
        for ad in yuzler:
            x0, y0, x1, y1 = self.yuz(u, v, w, h, d, ad)
            en, boy = x1 - x0, y1 - y0
            for x in range(en):
                for y in range(boy):
                    renk, k = malzeme(x, y, en, boy, ad)
                    if isik:
                        if ad == "ust":
                            k += 0.55
                        elif ad == "alt":
                            k -= 1.1
                        elif boy > 1:
                            k += 0.35 - 0.95 * y / (boy - 1)
                    if kenar and (x in (0, en - 1) or y in (0, boy - 1)):
                        k -= kenar * (1.4 if y == boy - 1 and ad not in ("ust", "alt") else 1.0)
                    self.koy(x0 + x, y0 + y, ton(renk, k))

    def kutu3b(self, u, v, w, h, d, konum, f, yuzler=("ust", "alt", "sag", "on", "sol", "arka")):
        """Kutunun yüzlerini 3B noktanın işleviyle boya: f(x, y, z, yuz) → renk ya da None (dokunma). konum = Java'daki
        addBox köşesi (x0, y0, z0), model pikseli, parçanın uzayında. Birkaç kutuya yayılan desen (benek, şerit) her yüzde
        aynı yere düşer. Yüz yönleri Minecraft'ın küp açılımıyla aynı (ön yüzde solda −x, sağ yüzde solda arka...)."""
        x0, y0, z0 = konum
        o = self.o
        for ad in yuzler:
            a = self.yuz(u, v, w, h, d, ad)
            for tx in range(a[2] - a[0]):
                for ty in range(a[3] - a[1]):
                    s, t_ = (tx + 0.5) / o, (ty + 0.5) / o
                    x, y, z = {
                        "ust": (x0 + s, y0, z0 + d - t_),
                        "alt": (x0 + s, y0 + h, z0 + d - t_),
                        "sag": (x0, y0 + t_, z0 + d - s),
                        "on": (x0 + s, y0 + t_, z0),
                        "sol": (x0 + w, y0 + t_, z0 + s),
                        "arka": (x0 + w - s, y0 + t_, z0 + d),
                    }[ad]
                    renk = f(x, y, z, ad)
                    if renk is not None:
                        self.koy(a[0] + tx, a[1] + ty, renk)

    def dikis(self, x0, y0, x1, y1, renk, aralik=2, baslangic=0):
        """Kesik çizgi (dikiş): (x0, y0)'dan (x1, y1)'e, aralik pikselde bir dolu (yatay, dikey ya da 45 derece)."""
        n = max(abs(x1 - x0), abs(y1 - y0))
        for i in range(n + 1):
            if (i + baslangic) % aralik == 0:
                x = x0 + (x1 - x0) * i // max(1, n)
                y = y0 + (y1 - y0) * i // max(1, n)
                self.koy(x, y, renk)

    def cerceve(self, dik, renk):
        """Doku dikdörtgeninin (x0, y0, x1, y1) yalnız dış kenarına 1 doku pikseli: üstü / altı açık halka (taç bandı,
        bandana, saç kabuğunun altı) yukarıdan ya da aşağıdan bakınca yalnız kalınlığı kadar görünür. DokuDenetimi boş
        bırakılan yüzü "boyanmamış" sayar; çerçeve hem görünüşü doğru verir hem denetimi geçer."""
        x0, y0, x1, y1 = dik
        for x in range(x0, x1):
            for y in range(y0, y1):
                if x in (x0, x1 - 1) or y in (y0, y1 - 1):
                    self.koy(x, y, renk)

    def ayna_kopyala(self, kaynak, hedef):
        """Doku dikdörtgenini yatay aynalayıp başka yere kopyala (aynı boyda)."""
        x0, y0, x1, y1 = kaynak
        hx, hy = hedef[0], hedef[1]
        for x in range(x0, x1):
            for y in range(y0, y1):
                self.koy(hx + (x1 - 1 - x), hy + (y - y0), self.al(x, y))

    def kaydet(self, ad):
        os.makedirs(DOKU_KOK, exist_ok=True)
        self.img.save(os.path.join(DOKU_KOK, ad + ".png"))


# --- Ortak minik gövde (MinikIskelet: sol üst çeyrek) ----------------------------------------------------------------

def minik_govde(t, ten, giysi, bacak, ayak=None, kafa=None, govde=None, kol=None, pence=None, tohum=0):
    """Ortak gövdenin dokusu: kafa (yüz boş kürk; gözü, ağzı şampiyon çizer), gövde, kollar (kol ağzı + pati), bacaklar
    (paça + ayakkabı) ve birinci şahıs kolu. Malzemeler verilmezse: kafa ve pati kürk(ten), gövde ve kol kumaş(giysi).
    ayak: ayakkabı / pençe rengi (verilmezse bacağın koyusu)."""
    ayak = ayak or ton(bacak, -1.6)[:3]
    kafa = kafa or kurk(ten, tohum + 1)
    govde = govde or kumas(giysi, tohum + 2)
    kol = kol or kumas(giysi, tohum + 3)
    pence = pence or kurk(ten, tohum + 4, yogunluk=0.12)
    t.kutu(0, 0, 9, 8, 8, kafa, kenar=0.3)
    t.kutu(0, 16, 7, 7, 4, govde)
    for (u, v, w, h, d) in ((24, 16, 2, 6, 2), (48, 16, 3, 9, 3)):
        kol_boya(t, u, v, w, h, d, kol, pence, giysi)
    # bacak: üstte paça, altta ayakkabı (ön burnu açık, bağcık şeridi)
    u, v, w, h, d = 36, 16, 3, 4, 3
    t.kutu(u, v, w, h, d, kumas(bacak, tohum + 5))
    o = t.o
    for ad in ("sag", "on", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        boy = y1 - y0
        for x in range(x0, x1):
            t.koy(x, y0 + boy // 2 - 1, ton(bacak, -1.2))               # paça kıvrımı
            for y in range(y0 + boy // 2, y1):
                k = -0.5 if y == y1 - 1 else (0.3 if y == y0 + boy // 2 else 0)
                if ad == "on" and y >= y1 - 2 and x0 < x < x1 - 1:
                    k += 0.6                                             # burun
                t.koy(x, y, ton(ayak, k + (gur(x, y, tohum + 6) - 0.5) * 0.2))
        if ad in ("sag", "sol"):
            t.dikis(x0, y0 + boy // 2 + 2, x1 - 1, y0 + boy // 2 + 2, ton(ayak, 1.4), 2)  # bağcık
    x0, y0, x1, y1 = t.yuz(u, v, w, h, d, "alt")
    t.boya((x0, y0, x1, y1), ton(ayak, -1.4))                             # taban
    return t


def kol_boya(t, u, v, w, h, d, kol, pence, giysi):
    """Kol: kumaş yen, koyu kol ağzı (dikişli), altta kürk pati (iki parmak çizgisi). Doku pikselinde son 2 model pikseli pati."""
    t.kutu(u, v, w, h, d, kol)
    o = t.o
    for ad in ("sag", "on", "sol", "arka", "alt"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        en = x1 - x0
        if ad == "alt":
            for x in range(x0, x1):
                for y in range(y0, y1):
                    renk, k = pence(x - x0, y - y0, en, y1 - y0, "alt")
                    t.koy(x, y, ton(renk, k - 0.6))
            continue
        pati = y1 - 2 * o
        for x in range(x0, x1):
            for y in range(pati, y1):
                renk, k = pence(x - x0, y - pati, en, y1 - pati, ad)
                t.koy(x, y, ton(renk, k + 0.25 - 0.9 * (y - pati) / max(1, y1 - pati - 1)))
            t.koy(x, pati - 1, ton(giysi, -1.5))                              # kol ağzı
            t.koy(x, pati - 2, ton(giysi, -0.6))
        t.dikis(x0, pati - 2, x1 - 1, pati - 2, ton(giysi, 0.9), 2, 1)
        if ad == "on" and en >= 4:
            for px in (x0 + en // 3, x0 + 2 * en // 3):
                t.koy(px, y1 - 1, ton(t.al(px, y1 - 1), -1.2))               # parmak araları
                t.koy(px, y1 - 2, ton(t.al(px, y1 - 2), -0.7))


# --- Minik yüz (kafanın ön yüzü, 18x16 doku pikseli) ------------------------------------------------------------------

# 5x5 göz (yuvarlak); bakana göre sol göz 2-6., sağ göz 11-15. sütunda. Java'daki göz kapağı düzlemleri (MinikIskelet.kapaklar)
# aynı yere oturur: model pikselinde x −3.5..−1 ve 1..3.5, y −5.5..−3 (göz satırı 5 iken).
GOZ_MASKE = [".###.", "#####", "#####", "#####", ".###."]
# (sütun, iç köşe): iç köşe burna bakan yan
GOZLER = ((2, 4), (11, 0))

# İfade: (bakana göre sol göz kaşı, sağ göz kaşı, kapak). Kaş pikselleri göze göre (sütun 0-3; satır −2 / −1 = gözün iki ve
# bir satır üstü). Kapak: "ic" iç üst köşe iner (sinsi, kızgın), "ust" üst kapak yarıya iner (uykulu, sıkılmış), None açık.
IFADELER = {
    "sinsi": (((0, -1), (1, -2), (2, -2), (3, -1)), ((0, -2), (1, -2), (2, -2), (3, -1)), "ic"),   # biri düz, öbürü kalkık
    "neseli": (((0, -1), (1, -2), (2, -2), (3, -1)), ((0, -1), (1, -2), (2, -2), (3, -1)), None),  # iki kemer
    "kizgin": (((0, -2), (1, -2), (2, -1), (3, -1)), ((0, -1), (1, -1), (2, -2), (3, -2)), "ic"),  # iç uçlar aşağı
    "uzgun": (((0, -1), (1, -1), (2, -2), (3, -2)), ((0, -2), (1, -2), (2, -1), (3, -1)), None),   # iç uçlar yukarı
    "saskin": (((0, -2), (1, -2), (2, -2), (3, -2)), ((0, -2), (1, -2), (2, -2), (3, -2)), None),  # yüksek düz
    "uykulu": (((0, -1), (1, -1), (2, -1), (3, -1)), ((0, -1), (1, -1), (2, -1), (3, -1)), "ust"),
}

# Ağız (burunsuz yüz için; burunlu minik ağzını burun kutusuna çizer): yüze göre (sütun, satır) pikselleri
AGIZLAR = {
    "gulumseme": ((7, 12), (8, 13), (9, 13), (10, 13), (11, 12)),
    "sirit": ((7, 13), (8, 13), (9, 13), (10, 13), (11, 12)),
    "duz": ((7, 13), (8, 13), (9, 13), (10, 13)),
    "acik": ((8, 12), (9, 12), (10, 12), (8, 13), (9, 13), (10, 13)),
    "somurtma": ((7, 13), (8, 12), (9, 12), (10, 12), (11, 13)),
}


def minik_yuz(t, ten, goz=hex_("1c130b"), iris=hex_("6a3c1a"), ifade="sinsi", yanak=hex_("e88a7c"), agiz_cevresi=None,
              alin_golgesi=True, agiz=None, goz_satiri=5, tohum=41):
    """Ortak minik kafanın yüzü (texOffs(0, 0) 9x8x8'in ön yüzü): iri koyu gözler (sol üstte parıltı, altta iris ve sıcak
    yansıma), ifadeye göre kaş ve göz kapağı, yanak pembesi.
    ten: kafa kürkü / teni (kaş ve kapak bundan); agiz_cevresi: ağız-yanak bölgesinin açık rengi (kürklü yüz, burun kutusu
    önünde) ya da None; alin_golgesi: şapka / saç kenarının alına düşen gölgesi (satır 3-4); agiz: AGIZLAR'dan biri
    (burun kutusu yoksa); ifade: IFADELER'den biri ya da (sol kaş, sağ kaş, kapak) demeti."""
    x0, y0, x1, y1 = t.yuz(0, 0, 9, 8, 8, "on")   # 18x16 doku pikseli

    def k(x, y, renk):
        t.koy(x0 + x, y0 + y, renk)

    if alin_golgesi:
        for x in range(18):
            t.golgele(x0 + x, y0 + 3, -1.1)
            t.golgele(x0 + x, y0 + 4, -0.5)
    if agiz_cevresi is not None:
        acik = kurk(agiz_cevresi, tohum, 0.1)
        for x in range(18):
            for y in range(8, 16):
                if ((x + 0.5 - 9) / 6.6) ** 2 + ((y + 0.5 - 13.2) / 4.6) ** 2 <= 1:
                    renk, kk = acik(x, y, 18, 16, "on")
                    k(x, y, ton(renk, kk + 0.2 - 0.5 * (y - 8) / 7))
    sol_kas, sag_kas, kapak_turu = IFADELER[ifade] if isinstance(ifade, str) else ifade
    gy = goz_satiri
    for gx, ic in GOZLER:
        for j, satir in enumerate(GOZ_MASKE):
            for i, c in enumerate(satir):
                if c == "#":
                    k(gx + i, gy + j, goz)
        for i in (1, 2, 3):
            k(gx + i, gy + 3, iris)
        k(gx + 2, gy + 4, ton(iris, -1.0))
        for (px, py) in ((1, 1), (2, 1), (1, 2)):
            k(gx + px, gy + py, (255, 255, 255))
        k(gx + 3, gy + 3, (214, 184, 150))
        kapak = ton(ten, -0.6)
        if kapak_turu == "ic":
            k(gx + ic, gy + 1, kapak)
            k(gx + (3 if ic else 1), gy, kapak)
            k(gx + ic, gy + 2, ton(goz, 0.8))
        elif kapak_turu == "ust":
            for i in range(5):
                if GOZ_MASKE[0][i] == "#":
                    k(gx + i, gy, kapak)
                k(gx + i, gy + 1, kapak)
                k(gx + i, gy + 2, ton(goz, 0.8))
    kas = ton(ten, -1.9)
    for (gx, _), pikseller in zip(GOZLER, (sol_kas, sag_kas)):
        for (x, y) in pikseller:
            k(gx + x, gy + y, kas)
    for cx in (3.0, 15.0):
        t.daire(x0 + cx, y0 + 11.4, 1.6, yanak, 0.55)
    if agiz:
        for (x, y) in AGIZLAR[agiz]:
            k(x, y, ton(ten, -2.6))


def goz_kapagi_dokusu(t, u, v, ten, goz=hex_("1c130b")):
    """MinikIskelet.kapaklar'ın iki düzleminin dokusu: (u, v) ve (u + 4, v)'de 5x5 doku pikseli, gözle aynı yuvarlak; kürk,
    ortada kirpik çizgisi. Kırpmada ve kapalı göz kliplerinde görünür."""
    for uu in (u, u + 4):
        x0, y0 = uu * t.o, v * t.o
        for x in range(5):
            for y in range(5):
                if GOZ_MASKE[y][x] == "#":
                    t.koy(x0 + x, y0 + y, ton(ten, -0.4 + (gur(x, y, uu) - 0.5) * 0.3))
        for x in range(5):
            t.koy(x0 + x, y0 + 3, ton(goz, 0.6) if 0 < x < 4 else ton(ten, -1))
        for x in (1, 2, 3):
            t.koy(x0 + x, y0 + 2, ton(ten, -1.0))


def tuy_duzlemi(t, x0, y0, en, boy, renk, uc):
    """Düzlem tüy (doku pikseli; Java'da 0 kalınlıklı, tek yüzlü kutu): ortada açık sap, iki yanda çapraz kıllar, uç sivri,
    altta `uc` satır yalnız sap. en 4 doku pikseli için yazıldı."""
    for y in range(boy):
        for x in range(en):
            if y < 2 and x not in (1, 2):
                continue                               # sivri uç
            if y >= boy - uc and x != 2:
                continue                               # sap
            if x == 2:
                t.koy(x0 + x, y0 + y, ton(renk, 1.2 if y >= 2 else 0.5))
                continue
            kil = (y + (x if x < 2 else -x)) % 3 == 0
            k = (-0.9 if kil else 0.0) + (-0.6 if x in (0, 3) else 0.2) + 0.5 * (1 - y / boy)
            t.koy(x0 + x, y0 + y, ton(renk, k))


# --- 1. turdan ortak parçalar (Küçük Çekiç, Fitil Cini): Java tarafı MinikIskelet / NesneParcalari ------------------------
# Tuval'in ölçeği 1 de olabilir (Tuval(olcek=1)): bu boyayıcılar insan ek parçasında da çalışır.

def sac_rengi(renk, x, y, tohum, k=0.0):
    """Saç rengi (tek piksel): boyuna tutam çizgileri (her 3 pikselde koyu, 4 satırda bir kayar), seyrek parlak tel; k ton."""
    n = gur(x, y // 3, tohum)
    kk = k + (gur(x, y, tohum + 1) - 0.5) * 0.25
    if (x + (y // 4)) % 3 == 0:
        kk -= 0.55
    elif n > 0.85:
        kk += 0.6
    return ton(renk, kk)


def sac_kabugu(t, u, v, renk, koyu, tohum=10):
    """MinikIskelet.sacKabugu (9x5x8, kafadan 0,35 büyük): önde yalnız kakül (alnı örten, ucu kırık sivri tutamlar; gözlerin
    üstünde kesilir), yanlar ve arka dolu ve alt kenarı kırık, altı boş (yalnız kabuğun kalınlığı: Tuval.cerceve); tepede
    ortadan ikiye ayrılan ayrık çizgisi (koyu) ve parlaklık, tutamlar ayrıktan iki yana çapraz."""
    w, h, d = 9, 5, 8
    for ad in ("ust", "sag", "sol", "arka", "on"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        en, boy = x1 - x0, y1 - y0
        for x in range(en):
            for y in range(boy):
                if ad == "on":
                    uz = 3 + (2 if (x // 3) % 2 == 0 else 1) + (1 if x in (8, 9) else 0)
                    if y >= uz:
                        continue
                    t.koy(x0 + x, y0 + y, sac_rengi(renk, x, y, tohum, 0.25 - 0.45 * y / uz))
                    continue
                if ad == "ust":
                    cx = en // 2
                    k = 0.5 + 0.5 * max(0, 1 - math.hypot(x - en * 0.35, y - boy * 0.6) / (en * 0.45))
                    if x in (cx - 1, cx):
                        t.koy(x0 + x, y0 + y, ton(koyu, 0.1))
                        continue
                    k -= 0.5 if ((x - cx) * (1 if x >= cx else -1) + y) % 4 == 0 else 0
                    t.koy(x0 + x, y0 + y, ton(renk, k + (gur(x, y, tohum + 1) - 0.5) * 0.2))
                    continue
                k = 0.35 - 0.8 * y / max(1, boy - 1)
                t.koy(x0 + x, y0 + y, sac_rengi(renk, x, y, tohum + 2 + len(ad), k))
        if ad in ("sag", "sol", "arka"):
            for x in range(x0, x1):
                if (x * 7) % 5 < 2:
                    t.sil(x, y1 - 1)
    t.cerceve(t.yuz(u, v, w, h, d, "alt"), ton(renk, -1.0))


def orgu_boya(t, u, v, renk, acik, kurdele, kurdele_koyu, tohum=30):
    """MinikIskelet.orgu: boğum 2x3x2 (u, v) balıksırtı (iki yandan çapraz tutamlar, kenarlar koyu), kurdele 2x1x2 (u + 8, v)
    kumaş düğüm, püskül 2x2x2 (u, v + 6) açık uçlu, kırık kenarlı."""
    w, h, d = 2, 3, 2
    for ad in ("on", "sag", "sol", "arka"):
        x0, y0, x1, y1 = t.yuz(u, v, w, h, d, ad)
        en, boy = x1 - x0, y1 - y0
        for x in range(en):
            for y in range(boy):
                sol = x < en // 2
                faz = (y + (x if sol else en - 1 - x)) % 3
                k = 0.45 - 0.35 * faz
                if x in (0, en - 1):
                    k -= 0.35
                if faz == 2 and x in (en // 2 - 1, en // 2):
                    k -= 0.4
                t.koy(x0 + x, y0 + y, ton(renk, k + (gur(x, y, tohum + len(ad)) - 0.5) * 0.15))
    for ad in ("ust", "alt"):
        t.boya(t.yuz(u, v, w, h, d, ad), ton(renk, -0.6))
    t.kutu(u + 8, v, 2, 1, 2, kumas(kurdele, tohum + 1), kenar=0.4)
    x0, y0, x1, y1 = t.yuz(u + 8, v, 2, 1, 2, "on")
    t.koy(x0 + 1, y0, ton(kurdele, 1.0))
    t.koy(x0 + 2, y0 + 1, ton(kurdele_koyu, 0.3))
    v2 = v + 6
    for ad in ("on", "sag", "sol", "arka", "ust", "alt"):
        x0, y0, x1, y1 = t.yuz(u, v2, 2, 2, 2, ad)
        en, boy = x1 - x0, y1 - y0
        for x in range(en):
            for y in range(boy):
                if ad == "alt":
                    k = 0.3 if (x + y) % 2 else -0.2
                elif ad == "ust":
                    k = -0.6
                else:
                    k = 0.2 + 0.4 * y / boy - (0.6 if x % 2 == 0 else 0)
                    if y == boy - 1 and x % 2:
                        t.sil(x0 + x, y0 + y)
                        continue
                t.koy(x0 + x, y0 + y, ton(acik if ad != "ust" else renk, k))


KURE_DEMIR, KURE_PIRINC, KURE_KIZIL = hex_("2e2e3a"), hex_("d8a848"), hex_("c02818")


def kure_boya(t, *kutular, yaricap, tohum, renk=KURE_DEMIR, kusak=KURE_PIRINC, serit=KURE_KIZIL, dev=False, merkez=(0, 0, 0)):
    """Küre / bomba / büyü küresi (NesneParcalari.kure'nin artı biçimli üç kutusuna yayılan tek gölge): kutular
    ((u, v, w, h, d), (x0, y0, z0)) çiftleri (kutu3b konumu = Java addBox köşesi). Sol üst-önden ışık, b > 0,9'da parlama
    noktası, ortada kusak renginde kuşak ve perçinler; dev=True iki kuşak ve aralarında serit renginde tehlike şeritleri.
    merkez: kürenin merkezi (kutular başka bir noktaya göre yazıldıysa)."""
    lx, ly, lz = -0.45, -0.7, -0.55
    ln = math.sqrt(lx * lx + ly * ly + lz * lz)
    lx, ly, lz = lx / ln, ly / ln, lz / ln
    mx, my, mz = merkez

    def f(x, y, z, yuz):
        x, y, z = x - mx, y - my, z - mz
        r = math.sqrt(x * x + y * y + z * z) or 1
        nx, ny, nz = x / r, y / r, z / r
        b = nx * lx + ny * ly + nz * lz
        k = -0.7 + 1.4 * max(0, b) + (gur(int(x * 4 + 50), int(y * 4 + z * 3 + 50), tohum) - 0.5) * 0.2
        kusak_mi = (abs(abs(y) - yaricap * 0.33) < yaricap * 0.08) if dev else abs(y) < yaricap * 0.1
        if kusak_mi:
            percin = (int((math.atan2(z, x) / math.pi + 1) * (8 if dev else 4)) % 2 == 0) and abs(y) % 1 < 0.6
            return ton(kusak, k * 0.8 + (0.6 if percin else 0))
        if dev and abs(y) < yaricap * 0.2 and int((math.atan2(z, x) / math.pi + 1) * 6) % 2 == 0:
            return ton(serit, k * 0.7)
        if b > 0.9:
            return ton(renk, 2.2)
        return ton(renk, k + 0.2)

    for (kutu, konum) in kutular:
        t.kutu3b(*kutu, konum, f)


def yuvarlak_kalkan_boya(t, u, v, yuz, kenar, tohum=70):
    """NesneParcalari.yuvarlakKalkan (7x5x1 (u, v) + 5x7x1 (u + 16, v) + göbek 2x2x1 (u + 28, v); iki kutu tek desen):
    kenar renginde dış çember ve iç halka, yüz renginde ışıklı (sol üstten) yüz, dört perçin; iç yüz (gövdeye bakan, −z)
    koyu; göbek kenar renginde, ortası parlak."""
    def f(x, y, z, yz):
        da = min(3.5 - abs(x), 2.5 - abs(y))
        db = min(2.5 - abs(x), 3.5 - abs(y))
        kenar_mesafe = max(da, db)
        if yz in ("ust", "alt", "sag", "sol") or kenar_mesafe < 0.6:
            return ton(kenar, (0.4 if y < 0 else -0.3) + (-0.6 if yz == "alt" else 0) + (gur(int(x * 2 + 9), int(y * 2 + 9), tohum) - 0.5) * 0.2)
        r = math.hypot(x, y)
        if abs(r - 2.0) < 0.28:
            return ton(kenar, -0.2)
        k = 0.45 - 0.22 * (x + y) + (gur(int(x * 2 + 9), int(y * 2 + 9), tohum + 1) - 0.5) * 0.15
        if yz == "on":
            k -= 0.6
        for (px, py) in ((1.8, 1.8), (-1.8, 1.8), (1.8, -1.8), (-1.8, -1.8)):
            if abs(x - px) < 0.5 and abs(y - py) < 0.5:
                return ton(kenar, 0.3)
        return ton(yuz, k)

    t.kutu3b(u, v, 7, 5, 1, (-3.5, -2.5, -0.5), f)
    t.kutu3b(u + 16, v, 5, 7, 1, (-2.5, -3.5, -0.5), f)
    t.kutu(u + 28, v, 2, 2, 1, duz(kenar, 0.1, tohum + 2), kenar=0.5)
    x0, y0, x1, y1 = t.yuz(u + 28, v, 2, 2, 1, "arka")
    t.koy(x0 + 1, y0 + 1, ton(kenar, 1.4))


def kivilcim_boya(t, u, v, renk, acik):
    """NesneParcalari.kivilcim (iki çapraz düzlem 2x2: (u, v) kuzey yüzü, (u + 4, v) batı yüzü; minikte 4x4 doku pikseli):
    ortada açık renk, dört kollu yıldız, kollar renk / bir ton açığı dama."""
    for (uu, vv, w, h, d, ad) in ((u, v, 2, 2, 0, "on"), (u + 4, v, 0, 2, 2, "sag")):
        x0, y0, x1, y1 = t.yuz(uu, vv, w, h, d, ad)
        desen = ["..#.", "#O##", "##O#", ".#.."]
        for y, satir in enumerate(desen):
            for x, c in enumerate(satir):
                if c == "O":
                    t.koy(x0 + x, y0 + y, acik)
                elif c == "#":
                    t.koy(x0 + x, y0 + y, renk if (x + y) % 2 else ton(renk, 0.8))

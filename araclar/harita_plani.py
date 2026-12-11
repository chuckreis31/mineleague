#!/usr/bin/env python3
"""Ar-Ge 21 Adım 1 — oyun planı aracı (2B, oyun açmadan, saniyeler içinde).

Ironvale deposundan kopyalandı (06.12.2026, kaynak commit e475f341, araclar/harita_plani.py; Ar-Ge 26 aşama 2). Bu depoda
ayrı yaşar: iki depo arası eşitleme yalnız kullanıcı isteyince. Uyarlamalar: düzen yolu icerik/lol/veri/harita, tek koridorlu
düzen (ARAM), "ofset" (haritanın yerel dünyadaki merkezi; SR'den uzak), "ray": false, "benzerlikSR": false.

Girdi : icerik/lol/veri/harita/duzen_<ad>.json
Çıktı : docs/arge/26_ekler/duzen_<ad>_<olcek>.png        okunaklı plan (minimapteki yönde: mavi solda)
        docs/arge/26_ekler/duzen_<ad>_<olcek>_olcum.json ölçümler (+ dünya koordinatları)
        docs/arge/26_ekler/olcum_ozeti.md                 bütün düzen × ölçeklerin yan yana özeti
        build/harita_plani/<ad>_<olcek>/*.png             1 blok = 1 piksel maskeler (+ maske.npz)

Kullanım:
  py araclar/harita_plani.py                      # bütün duzen_*.json
  py araclar/harita_plani.py icerik/lol/veri/harita/duzen_aram.json

PLAN KOORDİNATI (düzen dosyasındaki bütün sayılar): merkez (0, 0); u sağa, v aşağı (ekrandaki gibi).
Mavi takım u < 0 (solda), kırmızı u > 0. Dünyaya çevirme (minimap kodu değişmesin diye, Ar-Ge 21 §9.2/4):
  dünya x = −v + ofset[0], dünya z = u   →  minimapte ekran x = dünya z, ekran y = 1 − dünya x  (mavi solda, "ust" yukarıda).

Düzen dosyası yalnız MAVİ yarıyı ve tarafsız şeyleri anlatır. Araç haritayı çizer, mavi yarıyı (u < 0) alır ve
öbür yarıyı simetriyle (ayna: u → −u; dönme: (u, v) → (−u, −v)) kopyalar; böylece oyun maskesi kurgu gereği simetriktir.
Kırmızının yapıları/kampları da aynı dönüşümle bulunur. Ölçekler: bütün konumlar × k, genişlik ve yarıçaplar sabit.
"""
import argparse
import glob
import heapq
import json
import math
import os
import random
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BIRIM = 56.0                      # 1 blok = 56 LoL birimi (birimBlok)
MINYON_HIZ = 350 / BIRIM          # 6,25 blok/sn
SAMPIYON_HIZ = 340 / BIRIM        # ~6,07 blok/sn (ortalama temel hareket hızı)
KULE_MENZIL = 750 / BIRIM         # 13,4 blok
GORUS = 1350 / BIRIM              # 24,1 blok
SR_ORTA, SR_YAN = 299.0, 417.0    # Ar-Ge 21 §1 (koridor çizgilerinden ölçüldü)
SR_JSON = os.path.join(KOK, "araclar/sr_benzerlik_noktalari.json")  # SR noktaları (yoksa benzerlik ölçülmez)

# hücre türleri
DUVAR, YOL, KORIDOR, SU, CUKUR, US, KAMP = 0, 1, 2, 3, 4, 5, 6
TUR_ADI = {DUVAR: "duvar/orman", YOL: "orman yolu", KORIDOR: "koridor", SU: "nehir (sığ su)",
           CUKUR: "epik çukur", US: "üs platosu", KAMP: "kamp açıklığı"}
KAMP_ADI = {"mavi_bekci": ("B", "Mavi Bekçi"), "kizil_diken": ("D", "Kızıl Dikenli"), "kurtlar": ("K", "Kurtlar"),
            "kayalar": ("A", "Kayalar"), "yirticilar": ("Y", "Yırtıcılar"), "kurbaga": ("F", "Kurbağa")}
EPIK_ADI = {"kolos": "Kolos", "gozcu": "Gözcü / Larva", "ejder": "Ejderha", "larva": "Larva"}
YUVA_ADI = {"paraliKamp": "paralı asker kampı", "sifaHavuzu": "şifa havuzu", "firlatici": "fırlatıcı",
            "isinlayici": "ışınlayıcı", "saglikPaketi": "sağlık paketi", "usKapisi": "üs kapısı",
            "usKapisiCikis": "üs kapısı çıkışı", "dukkan": "dükkân"}
KORIDOR_ADI = {"ust": "Üst koridor", "orta": "Orta koridor", "alt": "Alt koridor"}

RENK = {
    "duvar": (46, 66, 44), "duvar_dip": (30, 44, 30), "yol": (176, 154, 112), "koridor": (214, 196, 150),
    "su": (88, 150, 205), "su_derin": (60, 118, 182), "cukur": (140, 112, 160), "us": (170, 170, 182),
    "kamp": (196, 170, 118), "cali": (92, 170, 60), "mavi": (40, 110, 230), "kirmizi": (220, 60, 50),
    "notr": (250, 210, 60), "hiz": (250, 230, 120), "ray": (120, 80, 40),
}


# ---------------------------------------------------------------- geometri yardımcıları
def catmull_rom(noktalar, adim=0.5):
    """Kontrol noktalarından (u, v, genişlik) geçen yumuşak eğri; yay boyuna göre `adim` aralıklı örnekler."""
    p = np.array(noktalar, dtype=float)
    if len(p) == 1:
        return p.copy(), np.zeros(1)
    if p.shape[1] == 2:
        p = np.hstack([p, np.full((len(p), 1), 6.0)])
    ek = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]])
    yogun = []
    for i in range(1, len(ek) - 2):
        p0, p1, p2, p3 = ek[i - 1], ek[i], ek[i + 1], ek[i + 2]
        n = max(4, int(np.hypot(*(p2[:2] - p1[:2])) * 2))
        for t in np.linspace(0, 1, n, endpoint=False):
            t2, t3 = t * t, t * t * t
            q = 0.5 * ((2 * p1) + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (-p0 + 3 * p1 - 3 * p2 + p3) * t3)
            q[2] = p1[2] + (p2[2] - p1[2]) * t        # genişlik doğrusal
            yogun.append(q)
    yogun.append(p[-1])
    yogun = np.array(yogun)
    fark = np.hypot(*np.diff(yogun[:, :2], axis=0).T)
    s = np.concatenate([[0], np.cumsum(fark)])
    hedef = np.arange(0, s[-1], adim)
    hedef = np.append(hedef, s[-1])
    cikti = np.stack([np.interp(hedef, s, yogun[:, k]) for k in range(3)], axis=1)
    return cikti, hedef


def gurultu1(s, tohum, dalgalar=(41.0, 19.0, 9.0), genlik=(0.55, 0.3, 0.15)):
    """Yay boyuna bağlı pürüzsüz gürültü (−1…1 civarı)."""
    r = random.Random(tohum)
    toplam = np.zeros_like(np.asarray(s, dtype=float))
    for d, g in zip(dalgalar, genlik):
        toplam = toplam + g * np.sin(2 * math.pi * np.asarray(s) / (d * r.uniform(0.8, 1.25)) + r.uniform(0, 6.283))
    return toplam


def gurultu_aci(theta, tohum):
    r = random.Random(tohum)
    toplam = np.zeros_like(theta)
    for k, g in ((2, 0.5), (3, 0.3), (5, 0.2), (7, 0.1)):
        toplam = toplam + g * np.sin(k * theta + r.uniform(0, 6.283))
    return toplam


class Izgara:
    def __init__(self, n):
        self.n = n
        eks = np.arange(n) - n / 2 + 0.5
        self.U, self.V = np.meshgrid(eks, eks)       # [satır=v, sütun=u]

    def hucre(self, u, v):
        c = int(math.floor(u + self.n / 2))
        r = int(math.floor(v + self.n / 2))
        return min(max(r, 0), self.n - 1), min(max(c, 0), self.n - 1)

    def disk(self, u, v, yaricap):
        n = self.n
        c0 = max(0, int(math.floor(u + n / 2 - yaricap - 1)))
        c1 = min(n, int(math.ceil(u + n / 2 + yaricap + 1)))
        r0 = max(0, int(math.floor(v + n / 2 - yaricap - 1)))
        r1 = min(n, int(math.ceil(v + n / 2 + yaricap + 1)))
        if c0 >= c1 or r0 >= r1:
            return None
        du = self.U[r0:r1, c0:c1] - u
        dv = self.V[r0:r1, c0:c1] - v
        return (slice(r0, r1), slice(c0, c1)), (du * du + dv * dv) <= yaricap * yaricap


# ---------------------------------------------------------------- düzen
class Duzen:
    def __init__(self, yol, olcek_adi, k):
        with open(yol, encoding="utf-8") as f:
            self.ham = json.load(f)
        if "temel" in self.ham:
            # türetilmiş düzen (deneme): temel düzenin üstüne ad + genişlik çarpanları, ör. {"temel": "../duzen_a.json",
            # "ad": "a_genis", "genislikCarpani": {"koridorlar": 1.5, "yollar": 1.4}} — konumlar aynı, şeritler genişler
            turev = self.ham
            with open(os.path.join(os.path.dirname(yol), turev["temel"]), encoding="utf-8") as f:
                self.ham = json.load(f)
            for bolum, carpan in turev.get("genislikCarpani", {}).items():
                ogeler = self.ham[bolum].values() if isinstance(self.ham[bolum], dict) else self.ham[bolum]
                for oge in ogeler:
                    for nokta in oge["nokta"]:
                        if len(nokta) >= 3:
                            nokta[2] = round(nokta[2] * carpan, 1)
            self.ham.update({k: v for k, v in turev.items() if k not in ("temel", "genislikCarpani")})
        self.yol = yol
        self.ad = self.ham["ad"]
        self.olcek_adi, self.k = olcek_adi, k
        self.simetri = self.ham.get("simetri", "ayna")
        n = int(round(self.ham.get("cerceve", 288) * k))
        self.n = n + (n % 2)
        self.iz = Izgara(self.n)
        self.tohum = self.ham.get("tohum", 1)
        # Ar-Ge 26: haritanın yerel dünyadaki merkezi (ek haritalar SR'den uzağa kurulur); z ofseti ayna için 0 olmalı
        self.ofset = tuple(self.ham.get("ofset", (0, 0)))
        if self.ofset[1] != 0 or self.ofset[0] != int(self.ofset[0]):
            raise SystemExit("ofset [x, 0] olmalı (x tam sayı): %s" % (self.ofset,))
        self.kimlik = self.ham.get("kimlik", self.ad)

    # simetri dönüşümü (plan koordinatında)
    def T(self, u, v):
        return (-u, v) if self.simetri == "ayna" else (-u, -v)

    def es_koridor(self, ad):
        if self.simetri == "ayna":
            return ad
        return {"ust": "alt", "alt": "ust", "orta": "orta"}[ad]

    def P(self, nokta):
        """Konumu ölçekle (genişlik/yarıçap üçüncü öğe ise dokunma)."""
        if len(nokta) >= 3:
            return [nokta[0] * self.k, nokta[1] * self.k] + list(nokta[2:])
        return [nokta[0] * self.k, nokta[1] * self.k]


class Plan:
    """Bir düzenin bir ölçekteki bütün maskeleri ve ölçümleri."""

    def __init__(self, d: Duzen):
        self.d = d
        n = d.n
        self.tur = np.zeros((n, n), np.uint8)
        self.cali = np.zeros((n, n), bool)
        self.takim = np.zeros((n, n), np.uint8)       # üs/geçit sahibi: 1 mavi, 2 kırmızı
        self.gecit = np.zeros((n, n), bool)
        self.hiz = np.zeros((n, n), bool)
        self.sayac = 0
        self.ciz()
        self.yarim_kopyala()
        self.yur = self.tur != DUVAR
        self.yukseklik_hesapla()
        self.nesneler()

    # ------------------------------------------------ çizim
    def _tohum(self):
        self.sayac += 1
        return self.d.tohum * 1000 + self.sayac

    def serit(self, noktalar, tur, puruz=0.12, kayma=1.2, maske=None, isaretle=None):
        """Değişen genişlikli, kenarı pürüzlü şerit. Ortalama çizgiyi (örnekleri) döndürür."""
        orn, s = catmull_rom([self.d.P(p) for p in noktalar])
        t1, t2 = self._tohum(), self._tohum()
        gw = 1 + puruz * gurultu1(s, t1)
        gk = kayma * gurultu1(s, t2, dalgalar=(53.0, 23.0, 11.0))
        if len(orn) > 1:
            yon = np.gradient(orn[:, :2], axis=0)
            yon /= np.maximum(np.hypot(yon[:, 0], yon[:, 1])[:, None], 1e-9)
            normal = np.stack([-yon[:, 1], yon[:, 0]], axis=1)
        else:
            normal = np.zeros((1, 2))
        for i, (u, v, w) in enumerate(orn):
            cu, cv = u + normal[i, 0] * gk[i], v + normal[i, 1] * gk[i]
            r = max(1.0, w * gw[i] / 2)
            sonuc = self.d.iz.disk(cu, cv, r)
            if sonuc is None:
                continue
            sl, m = sonuc
            hedef = maske if maske is not None else self.tur
            if maske is not None:
                hedef[sl][m] = True
            else:
                bolge = hedef[sl]
                if tur in (SU,):
                    bolge[m] = tur
                else:
                    # yüksek öncelikli türlerin (üs, su, çukur) üstüne yazma
                    yaz = m & ~np.isin(bolge, (US, SU, CUKUR)) if tur in (YOL, KORIDOR, KAMP) else m
                    if tur == YOL:
                        yaz &= bolge != KORIDOR
                    bolge[yaz] = tur
            if isaretle is not None:
                isaretle[sl][m] = True
        return orn, s

    def lekeyi(self, merkez, yaricap=None, rx=None, ry=None, aci=0.0, puruz=0.15):
        """Pürüzlü elips (yamalı açıklık, ada, çalı...): bool maske."""
        u, v = self.d.P(merkez)[:2]
        rx = rx if rx is not None else yaricap
        ry = ry if ry is not None else yaricap
        rmax = max(rx, ry) * (1 + puruz) + 1
        sonuc = self.d.iz.disk(u, v, rmax)
        bos = np.zeros_like(self.cali)
        if sonuc is None:
            return bos
        sl, m = sonuc
        du = self.d.iz.U[sl] - u
        dv = self.d.iz.V[sl] - v
        a = math.radians(aci)
        x = du * math.cos(a) + dv * math.sin(a)
        y = -du * math.sin(a) + dv * math.cos(a)
        rho = np.hypot(x / rx, y / ry)
        th = np.arctan2(y / ry, x / rx)
        ic = rho <= 1 + puruz * gurultu_aci(th, self._tohum())
        bos[sl] = ic & m
        return bos

    def cokgen(self, noktalar):
        n = self.d.n
        img = Image.new("L", (n, n), 0)
        pts = [(self.d.P(p)[0] + n / 2, self.d.P(p)[1] + n / 2) for p in noktalar]
        ImageDraw.Draw(img).polygon(pts, fill=1)
        return np.array(img, bool)

    def ciz(self):
        h, d = self.d.ham, self.d
        self.cizgiler = {}          # ad -> (örnekler, yay)
        # orman yolları
        for y in h.get("yollar", []):
            self.cizgiler["yol:" + y["ad"]] = self.serit(y["nokta"], YOL, puruz=y.get("puruz", 0.12),
                                                       kayma=y.get("kayma", 1.0))
        # açıklıklar (kamp, çukur ağzı, şifa havuzu...)
        for a in h.get("alanlar", []):
            m = self.lekeyi(a["merkez"], a.get("r"), a.get("rx"), a.get("ry"), a.get("aci", 0), a.get("puruz", 0.15))
            tur = {"acik": YOL, "su": SU, "cukur": CUKUR, "kamp": KAMP}.get(a.get("tur", "acik"))
            if a.get("tur") in ("duvar", "ada"):
                continue
            if tur == YOL or tur == KAMP:
                m &= ~np.isin(self.tur, (US, SU, CUKUR, KORIDOR))
            self.tur[m] = tur
        for kmp in h.get("kamplar", []):
            m = self.lekeyi(kmp["yer"], kmp.get("r", 6.5), puruz=0.2)
            m &= ~np.isin(self.tur, (US, SU, CUKUR, KORIDOR))
            self.tur[m] = KAMP
        # koridorlar (mavi yarı)
        self.koridor_yari = {}
        for ad, kor in h["koridorlar"].items():
            self.koridor_yari[ad] = self.serit(kor["nokta"], KORIDOR, puruz=kor.get("puruz", 0.1),
                                               kayma=kor.get("kayma", 1.0))
        # üs (kale)
        us = h["us"]
        # kale biçimi nexusa göre (ölçekte biçim sabit kalır)
        kale = self.lekeyi(us["nexus"], us.get("r", 26), puruz=0.08)
        if "kale" in us:
            n = d.n
            img = Image.new("L", (n, n), 0)
            cx, cv = d.P(us["nexus"])
            ImageDraw.Draw(img).polygon([(cx + p[0] + n / 2, cv + p[1] + n / 2) for p in us["kale"]], fill=1)
            kale = np.array(img, bool)
        kale &= self.d.iz.U < 0
        self.tur[kale] = US
        self.takim[kale] = 1
        # takım geçitleri
        for g in h.get("gecitler", []):
            m = np.zeros_like(self.cali)
            self.serit(g["nokta"], YOL, puruz=0.0, kayma=0.0, maske=m)
            m &= self.tur != US
            self.tur[m & (self.tur == DUVAR)] = YOL
            self.gecit |= m
            self.takim[m] = 1
        # çukurlar
        self.epik = {}
        for ad, e in h.get("epikler", {}).items():
            m = self.lekeyi(e["yer"], e.get("r", 10), e.get("rx"), e.get("ry"), e.get("aci", 0), e.get("puruz", 0.1))
            self.tur[m] = CUKUR
            self.epik[ad] = e
        # nehir ve göl
        for i, nh in enumerate(h.get("nehir", [])):
            self.cizgiler["nehir%d" % i] = self.serit(nh["nokta"], SU, puruz=nh.get("puruz", 0.2),
                                                      kayma=nh.get("kayma", 1.5))
        for a in h.get("alanlar", []):
            if a.get("tur") == "su":
                m = self.lekeyi(a["merkez"], a.get("r"), a.get("rx"), a.get("ry"), a.get("aci", 0), a.get("puruz", 0.15))
                self.tur[m & ~np.isin(self.tur, (CUKUR, US))] = SU
        # çukur yeniden (su çukuru ezmesin)
        for ad, e in h.get("epikler", {}).items():
            m = self.lekeyi(e["yer"], e.get("r", 10), e.get("rx"), e.get("ry"), e.get("aci", 0), e.get("puruz", 0.1))
            self.tur[m] = CUKUR
        # adalar / kaya sütunları (geri duvar)
        for a in h.get("alanlar", []):
            if a.get("tur") in ("duvar", "ada"):
                m = self.lekeyi(a["merkez"], a.get("r"), a.get("rx"), a.get("ry"), a.get("aci", 0), a.get("puruz", 0.15))
                self.tur[m] = DUVAR
        # çerçeve duvarı
        kenar = h.get("kenarDuvari", 3)
        self.tur[:kenar, :] = DUVAR
        self.tur[-kenar:, :] = DUVAR
        self.tur[:, :kenar] = DUVAR
        self.tur[:, -kenar:] = DUVAR
        # çalılar
        for c in h.get("calilar", []):
            m = self.lekeyi(c["merkez"], c.get("r"), c.get("rx"), c.get("ry"), c.get("aci", 0), c.get("puruz", 0.25))
            self.cali |= m
        # hız yolu
        for hy in h.get("hizYolu", []):
            m = np.zeros_like(self.cali)
            if "koridor" in hy:
                orn, s = self.koridor_yari[hy["koridor"]]
                for u, v, w in orn[(s >= hy["bas"] * d.k) & (s <= hy["son"] * d.k)]:
                    sonuc = d.iz.disk(u, v, hy.get("genislik", 5) / 2)
                    if sonuc:
                        m[sonuc[0]][sonuc[1]] = True
            else:
                self.serit(hy["nokta"], KORIDOR, puruz=0.0, kayma=0.0, maske=m)
            self.hiz |= m

    def yarim_kopyala(self):
        n = self.d.n
        yari = n // 2
        for ad in ("tur", "cali", "takim", "gecit", "hiz"):
            a = getattr(self, ad)
            if self.d.simetri == "ayna":
                a[:, yari:] = a[:, :yari][:, ::-1]
            else:
                a[:, yari:] = a[::-1, :yari][:, ::-1]
        sag = np.zeros((n, n), bool)
        sag[:, yari:] = True
        t = self.takim
        t[sag & (t == 1)] = 2
        self.cali &= self.tur != DUVAR
        self.cali &= ~np.isin(self.tur, (SU, US))
        self.hiz &= self.tur != DUVAR

    # ------------------------------------------------ yükseklik
    def bfs4(self, kaynak, gecer, sinir):
        d = np.full(kaynak.shape, 10 ** 6, np.int32)
        d[kaynak] = 0
        cephe = kaynak.copy()
        for adim in range(1, sinir + 1):
            yeni = np.zeros_like(cephe)
            yeni[1:, :] |= cephe[:-1, :]
            yeni[:-1, :] |= cephe[1:, :]
            yeni[:, 1:] |= cephe[:, :-1]
            yeni[:, :-1] |= cephe[:, 1:]
            yeni &= gecer & (d > adim)
            d[yeni] = adim
            cephe = yeni
        return d

    def yukseklik_hesapla(self):
        h = self.d.ham.get("yukseklik", {})
        plato = h.get("plato", 4)
        dip = h.get("nehir", -2)
        egim = h.get("rampaAdim", 2)        # bir basamak için kaç blok
        yur = self.yur
        y = np.zeros(self.tur.shape, np.int16)
        us = self.tur == US
        dp = self.bfs4(us, yur, plato * egim)
        rampa = plato - (dp + egim - 1) // egim
        y = np.where(dp <= plato * egim, np.maximum(rampa, 0), 0).astype(np.int16)
        y[us] = plato
        su = np.isin(self.tur, (SU, CUKUR))
        dw = self.bfs4(su, yur, -dip * egim)
        alcak = dip + (dw + egim - 1) // egim
        y = np.where(dw <= -dip * egim, np.minimum(y, np.minimum(alcak, 0)), y).astype(np.int16)
        y[su] = dip
        y[~yur] = h.get("duvar", 7)
        self.y = y
        # denetim: komşu yürünür hücrede en çok 1 basamak
        fark_v = (np.abs(y[1:, :] - y[:-1, :]) > 1) & yur[1:, :] & yur[:-1, :]
        fark_u = (np.abs(y[:, 1:] - y[:, :-1]) > 1) & yur[:, 1:] & yur[:, :-1]
        self.basamak_ihlali = int(fark_v.sum() + fark_u.sum())

    # ------------------------------------------------ nesneler (yapılar, kamplar, ...) iki takım için
    def nesneler(self):
        d, h = self.d, self.d.ham
        T = d.T
        self.koridor_tam = {}
        for ad in self.koridor_yari:
            orn, _ = self.koridor_yari[ad]
            es, _ = self.koridor_yari[d.es_koridor(ad)]
            es_t = np.array([[*T(u, v), w] for u, v, w in es[::-1]])
            birles = np.hypot(*(orn[-1, :2] - es_t[0, :2]))
            tam = np.vstack([orn, es_t[1:]])
            boy = float(np.hypot(*np.diff(tam[:, :2], axis=0).T).sum())
            self.koridor_tam[ad] = {"ornek": tam, "boy": boy, "yari_boy": float(_[-1]) if len(_) else 0,
                                    "birlesme_hatasi": float(birles)}
        # yapılar
        self.yapilar = []
        for ad, kl in h.get("kuleler", {}).items():
            if ad.startswith("_"):
                continue
            orn, s = self.koridor_yari[ad]
            for tur, deger in kl.items():
                if tur.startswith("_"):
                    continue
                si = deger * d.k
                u = float(np.interp(si, s, orn[:, 0]))
                v = float(np.interp(si, s, orn[:, 1]))
                self.yapilar.append({"takim": "mavi", "koridor": ad, "tur": tur, "u": u, "v": v, "s": si})
                ru, rv = T(u, v)
                self.yapilar.append({"takim": "kirmizi", "koridor": d.es_koridor(ad), "tur": tur, "u": ru, "v": rv,
                                     "s": si})
        for p in h["us"].get("nexusKuleleri", []):
            u, v = self._us_noktasi(p)
            self.yapilar.append({"takim": "mavi", "tur": "nexusKule", "u": u, "v": v})
            ru, rv = T(u, v)
            self.yapilar.append({"takim": "kirmizi", "tur": "nexusKule", "u": ru, "v": rv})
        nu, nv = d.P(h["us"]["nexus"])
        cu, cv = self._us_noktasi(h["us"]["cesme"])
        self.nexus = {"mavi": (nu, nv), "kirmizi": T(nu, nv)}
        self.cesme = {"mavi": (cu, cv), "kirmizi": T(cu, cv)}
        self.kamplar = []
        for kmp in h.get("kamplar", []):
            u, v = d.P(kmp["yer"])
            self.kamplar.append({"takim": "mavi", "tur": kmp["tur"], "u": u, "v": v})
            ru, rv = T(u, v)
            self.kamplar.append({"takim": "kirmizi", "tur": kmp["tur"], "u": ru, "v": rv})
        self.epikler = {ad: tuple(d.P(e["yer"])[:2]) for ad, e in h.get("epikler", {}).items()}
        self.epik_etiket = {ad: e.get("etiket", EPIK_ADI.get(ad, ad)) for ad, e in h.get("epikler", {}).items()}
        self.yengecler = [tuple(d.P(p)[:2]) for p in h.get("yengecler", [])]
        self.gozetleme = [tuple(d.P(p)[:2]) for p in h.get("gozetleme", [])]
        self.yuvalar = []
        for tur, liste in h.get("yuvalar", {}).items():
            if tur.startswith("_"):
                continue
            for i, p in enumerate(liste):
                u, v = d.P(p)[:2]
                tek = len(p) > 2 and p[2] == "tek"          # eksen üstünde tek nesne
                self.yuvalar.append({"tur": tur, "takim": "notr" if tek else "mavi", "u": u, "v": v, "no": i})
                if not tek:
                    ru, rv = T(u, v)
                    self.yuvalar.append({"tur": tur, "takim": "kirmizi", "u": ru, "v": rv, "no": i})
        # ray hattı: her koridorda üsten (inhibitör kulesi) dış kuleye, koridorun sol kenarında
        self.raylar = []
        ray = h.get("ray", {"kenar": 1.8})
        if ray is False:                       # ray hattı yok (ARAM)
            return
        for ad, (orn, s) in self.koridor_yari.items():
            kl = h.get("kuleler", {}).get(ad, {})
            if "dis" not in kl:
                continue
            bas = kl.get("inhibitor", 0) * d.k
            son = kl["dis"] * d.k
            sec = (s >= bas) & (s <= son)
            p = orn[sec]
            if len(p) < 3:
                continue
            yon = np.gradient(p[:, :2], axis=0)
            yon /= np.maximum(np.hypot(yon[:, 0], yon[:, 1])[:, None], 1e-9)
            taraf = 1 if ray.get("taraf", {}).get(ad, "sol") == "sol" else -1
            normal = np.stack([yon[:, 1], -yon[:, 0]], axis=1) * taraf
            kay = p[:, 2:3] / 2 - ray.get("kenar", 1.8)
            hat = p[:, :2] + normal * kay
            self.raylar.append(("mavi", ad, hat))
            self.raylar.append(("kirmizi", d.es_koridor(ad), np.array([T(a, b) for a, b in hat])))

    def _us_noktasi(self, p):
        """Üs içi noktalar nexusa göre göreli (ölçekte üs biçimi sabit)."""
        nu, nv = self.d.P(self.d.ham["us"]["nexus"])
        if self.d.ham["us"].get("goreli", True):
            return nu + p[0], nv + p[1]
        return tuple(self.d.P(p)[:2])

    # ------------------------------------------------ ölçümler
    def gecilebilir(self, takim):
        rakip = 2 if takim == "mavi" else 1
        return self.yur & ~(self.gecit & (self.takim == rakip))

    def dijkstra(self, bas, gecer):
        n = self.d.n
        gec = gecer.ravel().tolist()
        dist = [math.inf] * (n * n)
        r, c = self.d.iz.hucre(*bas)
        i0 = r * n + c
        if not gec[i0]:
            # en yakın geçilebilir hücre
            ys, xs = np.nonzero(gecer)
            j = int(np.argmin((ys - r) ** 2 + (xs - c) ** 2))
            i0 = int(ys[j]) * n + int(xs[j])
        dist[i0] = 0.0
        yigin = [(0.0, i0)]
        k2 = math.sqrt(2)
        while yigin:
            dd, i = heapq.heappop(yigin)
            if dd > dist[i]:
                continue
            r, c = divmod(i, n)
            for dr, dc, w in ((1, 0, 1.0), (-1, 0, 1.0), (0, 1, 1.0), (0, -1, 1.0),
                              (1, 1, k2), (1, -1, k2), (-1, 1, k2), (-1, -1, k2)):
                rr, cc = r + dr, c + dc
                if rr < 0 or cc < 0 or rr >= n or cc >= n:
                    continue
                j = rr * n + cc
                if not gec[j]:
                    continue
                if dr and dc and not (gec[rr * n + c] and gec[r * n + cc]):
                    continue
                nd = dd + w
                if nd < dist[j]:
                    dist[j] = nd
                    heapq.heappush(yigin, (nd, j))
        return np.array(dist).reshape(n, n)

    def mesafe(self, harita, u, v):
        """Bir noktanın (açıklık ortası) yol mesafesi: 2 blok içindeki en kısa değer."""
        r, c = self.d.iz.hucre(u, v)
        bolge = harita[max(0, r - 2):r + 3, max(0, c - 2):c + 3]
        m = float(bolge.min())
        return None if math.isinf(m) else round(m, 1)

    def duvara_uzaklik(self, sinir=16):
        """Yürünür hücrenin duvara yaklaşık Öklid uzaklığı (4/8 komşu sırayla aşındırma)."""
        d = np.zeros(self.yur.shape, np.int16)
        cur = self.yur.copy()
        for k in range(1, sinir + 1):
            d[cur] = k
            yeni = cur.copy()
            yeni[1:, :] &= cur[:-1, :]
            yeni[:-1, :] &= cur[1:, :]
            yeni[:, 1:] &= cur[:, :-1]
            yeni[:, :-1] &= cur[:, 1:]
            if k % 2 == 0:
                yeni[1:, 1:] &= cur[:-1, :-1]
                yeni[:-1, :-1] &= cur[1:, 1:]
                yeni[1:, :-1] &= cur[:-1, 1:]
                yeni[:-1, 1:] &= cur[1:, :-1]
            cur = yeni
            if not cur.any():
                break
        return d

    def gorus(self, u0, v0, R=GORUS, isin=720):
        """Noktadan duvara çarpana kadar görülen hücreler (çalı ve yükseklik yok sayılır)."""
        n = self.d.n
        gor = np.zeros((n, n), bool)
        for a in np.linspace(0, 2 * math.pi, isin, endpoint=False):
            ca, sa = math.cos(a), math.sin(a)
            t = 0.0
            while t <= R:
                r, c = self.d.iz.hucre(u0 + ca * t, v0 + sa * t)
                if not self.yur[r, c]:
                    break
                gor[r, c] = True
                t += 0.5
        return gor

    def olc(self, sr_noktalari):
        d = self.d
        o = {"duzen": d.ad, "olcek": d.olcek_adi, "k": d.k, "cerceve_blok": d.n, "simetri": d.simetri}
        # koridorlar
        kor = {}
        for ad, kt in self.koridor_tam.items():
            sr = SR_ORTA if ad == "orta" else SR_YAN
            kor[ad] = {"boy_blok": round(kt["boy"], 1), "minyon_sn": round(kt["boy"] / MINYON_HIZ, 1),
                       "sr_blok": sr, "sr_fark_yuzde": round(100 * (kt["boy"] - sr) / sr, 1),
                       "birlesme_hatasi": round(kt["birlesme_hatasi"], 2)}
        o["koridorlar"] = kor
        # kule aralıkları
        yap = {}
        for ad in self.koridor_yari:
            kl = {y["tur"]: y for y in self.yapilar if y["takim"] == "mavi" and y.get("koridor") == ad}
            if "dis" in kl:
                boy = self.koridor_tam[ad]["boy"]
                es = {y["tur"]: y for y in self.yapilar if y["takim"] == "kirmizi" and y.get("koridor") == ad}
                bosluk = boy - kl["dis"]["s"] - (es["dis"]["s"] if "dis" in es else kl["dis"]["s"])
                yap[ad] = {"nexustan_blok": {t: round(y["s"], 1) for t, y in sorted(kl.items(), key=lambda x: x[1]["s"])},
                           "dis_kuleler_arasi_blok": round(bosluk, 1),
                           "dis_kuleler_arasi_sn": round(bosluk / MINYON_HIZ, 1)}
        o["kuleler"] = yap
        # yol mesafeleri
        dmap = {t: self.dijkstra(self.cesme[t], self.gecilebilir(t)) for t in ("mavi", "kirmizi")}
        self._dmap = dmap
        hedefler = []
        for kmp in self.kamplar:
            hedefler.append(("kamp:%s:%s" % (kmp["takim"], kmp["tur"]), kmp["u"], kmp["v"]))
        for ad, (u, v) in self.epikler.items():
            hedefler.append(("epik:" + ad, u, v))
        for i, (u, v) in enumerate(self.yengecler):
            hedefler.append(("yengec:%d" % i, u, v))
        for i, (u, v) in enumerate(self.gozetleme):
            hedefler.append(("gozetleme:%d" % i, u, v))
        for y in self.yuvalar:
            hedefler.append(("yuva:%s:%s:%d" % (y["tur"], y["takim"], y["no"]), y["u"], y["v"]))
        mes = {}
        ulasilamayan = []
        for ad, u, v in hedefler:
            m = {t: self.mesafe(dmap[t], u, v) for t in dmap}
            mes[ad] = m
            if m["mavi"] is None or m["kirmizi"] is None:
                ulasilamayan.append(ad)
        o["mesafeler_cesmeden"] = mes
        o["ulasilamayan"] = ulasilamayan
        # eşitlik: tarafsızlar iki takıma, takım nesneleri kendi/öbür eşine
        # eşitlik: her hedef X için simetri eşi Y = T(X) (takım nesnesinde rakibin eşi; eksendeki tarafsızda
        # kendisi; dönmede Kolos <-> ejderha gibi). Adil düzende mavi(X) = kırmızı(Y).
        esit = []
        for ad, u, v in hedefler:
            if ":kirmizi" in ad:
                continue
            tu, tv = self.d.T(u, v)
            tip = ad.split(":")[0]
            es = next((a2 for a2, u2, v2 in hedefler if a2.split(":")[0] == tip and ":mavi" not in a2
                       and math.hypot(u2 - tu, v2 - tv) < 2.5), None)
            a, b = mes[ad]["mavi"], (mes[es]["kirmizi"] if es else None)
            esit.append({"hedef": ad, "es": es, "mavi": a, "kirmizi_es": b,
                         "fark": None if a is None or b is None else round(abs(a - b), 1)})
        o["esitlik"] = esit
        # aynı tarafsız hedefe iki takımın uzaklığı (dönmede doğal olarak farklı olabilir)
        o["epik_yakinlik"] = {ad: {"mavi": mes["epik:" + ad]["mavi"], "kirmizi": mes["epik:" + ad]["kirmizi"]}
                              for ad in self.epikler}
        o["epik_adlari"] = self.epik_etiket
        o["en_buyuk_esitsizlik"] = max((e["fark"] or 0 for e in o["esitlik"]), default=0)
        # simetri denetimi
        o["simetri_denetimi"] = self.simetri_denetimi()
        # en dar geçit
        du = self.duvara_uzaklik()
        self._du = du
        darlik = {}
        for ad, (orn, s) in list(self.cizgiler.items()) + [("koridor:" + a, v) for a, v in self.koridor_yari.items()]:
            if ad.startswith("nehir"):
                continue
            en_dar, yer = 99, None
            for u, v, w in orn[::2]:
                if u >= 0:
                    continue
                r, c = self.d.iz.hucre(u, v)
                # şerit kenar gürültüsüyle ±2 blok kayabilir: çevredeki en geniş değer o noktanın genişliği
                gen = 2 * int(du[max(0, r - 2):r + 3, max(0, c - 2):c + 3].max()) - 1
                if self.yur[r, c] and gen < en_dar:
                    en_dar, yer = gen, (round(u, 1), round(v, 1))
            darlik[ad] = {"en_dar_blok": en_dar, "yer": yer}
        o["darlik"] = darlik
        kor_dar = min(v["en_dar_blok"] for k, v in darlik.items() if k.startswith("koridor:"))
        yol_dar = min((v["en_dar_blok"] for k, v in darlik.items() if k.startswith("yol:")), default=None)
        o["en_dar"] = {"koridor": kor_dar, "orman_yolu": yol_dar}
        o["basamak_ihlali"] = self.basamak_ihlali
        o["yukseklik"] = {"plato": int(self.y[self.tur == US].max()) if (self.tur == US).any() else None,
                          "nehir": int(self.y[self.tur == SU].min()) if (self.tur == SU).any() else None}
        # gözetleme noktaları
        gz = []
        self._gorus = []
        for i, (u, v) in enumerate(self.gozetleme):
            g = self.gorus(u, v)
            self._gorus.append(g)
            yakin = min(self.epikler.items(), key=lambda e: math.hypot(e[1][0] - u, e[1][1] - v))
            cuk = self.lekeyi(self.d.ham["epikler"][yakin[0]]["yer"], self.d.ham["epikler"][yakin[0]].get("r", 10),
                              self.d.ham["epikler"][yakin[0]].get("rx"), self.d.ham["epikler"][yakin[0]].get("ry"),
                              self.d.ham["epikler"][yakin[0]].get("aci", 0), 0.0)
            # çukurun ağzı = çukura komşu yürünür ve çukur olmayan hücreler
            agiz = np.zeros_like(cuk)
            agiz[1:, :] |= cuk[:-1, :]
            agiz[:-1, :] |= cuk[1:, :]
            agiz[:, 1:] |= cuk[:, :-1]
            agiz[:, :-1] |= cuk[:, 1:]
            agiz &= self.yur & (self.tur != CUKUR)
            gorunen_agiz = int((agiz & g).sum())
            gz.append({"no": i, "yer": (round(u, 1), round(v, 1)), "yakin_cukur": yakin[0],
                       "cukura_uzaklik": round(math.hypot(yakin[1][0] - u, yakin[1][1] - v), 1),
                       "gorulen_hucre": int(g.sum()), "gorulen_cukur_agzi_hucre": gorunen_agiz,
                       "agiz_hucre": int(agiz.sum())})
        o["gozetleme"] = gz
        # ray hattı yürünür mü
        ray_ok = []
        for takim, ad, hat in self.raylar:
            if takim != "mavi":
                continue
            ic = [self.yur[self.d.iz.hucre(u, v)] for u, v in hat]
            boy = float(np.hypot(*np.diff(hat, axis=0).T).sum())
            ray_ok.append({"koridor": ad, "boy_blok": round(boy, 1), "yurunur_oran": round(float(np.mean(ic)), 3)})
        o["ray"] = ray_ok
        o["hiz_yolu_hucre"] = int(self.hiz.sum())
        o["cali_hucre"] = int(self.cali.sum())
        o["yurunur_oran"] = round(float(self.yur.mean()), 3)
        o["benzerlik"] = self.benzerlik(sr_noktalari) if sr_noktalari and d.ham.get("benzerlikSR", True) else None
        o["sayilar"] = {"yapi": len(self.yapilar), "kamp": len(self.kamplar), "epik": len(self.epikler),
                        "gecit": len(self.d.ham.get("gecitler", [])) * 2, "yengec": len(self.yengecler),
                        "gozetleme": len(self.gozetleme),
                        "yuva": {t: sum(1 for y in self.yuvalar if y["tur"] == t) for t in YUVA_ADI}}
        o["dunya"] = self.dunya()
        o["kurallar"] = self.d.ham.get("kurallar", [])
        self.olcum = o
        return o

    def simetri_denetimi(self):
        def T(a):
            return a[:, ::-1] if self.d.simetri == "ayna" else a[::-1, ::-1]
        takim_t = T(self.takim).copy()
        takim_t = np.where(takim_t == 1, 2, np.where(takim_t == 2, 1, 0))
        fark = {
            "tur": int((self.tur != T(self.tur)).sum()),
            "cali": int((self.cali != T(self.cali)).sum()),
            "yukseklik": int((self.y != T(self.y)).sum()),
            "takim": int((self.takim != takim_t).sum()),
        }
        fark["esdeger"] = all(v == 0 for v in fark.values())
        return fark

    def benzerlik(self, sr):
        biz = [self.nexus["mavi"], self.nexus["kirmizi"]] + [(y["u"], y["v"]) for y in self.yapilar] + \
              [(k["u"], k["v"]) for k in self.kamplar] + list(self.epikler.values())
        A = np.array(biz, float)
        B = np.array(sr, float)

        def norm(X):
            X = X - X.mean(0)
            return X / math.sqrt((X ** 2).sum(1).mean()), math.sqrt(((X - X.mean(0)) ** 2).sum(1).mean())

        An, _ = norm(A)
        Bn, olcek_sr = norm(B)

        def chamfer(P, Q):
            D = np.sqrt(((P[:, None, :] - Q[None, :, :]) ** 2).sum(-1))
            return 0.5 * (D.min(1).mean() + D.min(0).mean())

        donusler = []
        for ay in (1, -1):
            for k in range(4):
                a = k * math.pi / 2
                R = np.array([[math.cos(a), -math.sin(a)], [math.sin(a), math.cos(a)]])
                X = An * np.array([ay, 1])
                donusler.append(((ay, k * 90), chamfer(X @ R.T, Bn)))
        en = min(donusler, key=lambda x: x[1])
        rng = np.random.default_rng(7)
        rast = []
        for _ in range(200):
            Rn, _ = norm(rng.uniform(-1, 1, size=A.shape))
            rast.append(min(chamfer(Rn * np.array([ay, 1]) @ np.array(
                [[math.cos(k * math.pi / 2), -math.sin(k * math.pi / 2)],
                 [math.sin(k * math.pi / 2), math.cos(k * math.pi / 2)]]).T, Bn)
                for ay in (1, -1) for k in range(4)))
        rast_ort = float(np.mean(rast))
        return {"en_iyi_oturma_blok": round(en[1] * olcek_sr, 1), "donusum": {"ayna": en[0][0] == -1, "aci": en[0][1]},
                "rastgele_ortalama_blok": round(rast_ort * olcek_sr, 1),
                "oran": round(en[1] / rast_ort, 2),
                "uyari": bool(en[1] / rast_ort < 0.6),
                "_not": "Noktalar (nexus, yapılar, kamplar, çukurlar) ölçek + 8 döndürme/aynalama ile SR'ye oturtulur; "
                        "çift yönlü en yakın komşu ortalaması (SR blok ölçeğinde). Oran = bizim / aynı sayıda rastgele "
                        "noktanın ortalaması; < 0,6 ise uyarı. Hukuki kanıt değildir."}

    def dunya(self):
        """Plan → dünya (yerel): x = −v + ofset, z = u."""
        ox = self.d.ofset[0]

        def w(u, v):
            return [round(-v + ox, 1), round(u, 1)]
        return {
            "_not": "dünya x = −v + %d, dünya z = u (yerel; merkez (%d, 0)). Mavi z−, kırmızı z+." % (ox, ox),
            "cesmeler": {t: w(*p) for t, p in self.cesme.items()},
            "nexuslar": {t: w(*p) for t, p in self.nexus.items()},
            "yapilar": [{**{k: v for k, v in y.items() if k not in ("u", "v", "s")}, "xz": w(y["u"], y["v"])}
                        for y in self.yapilar],
            "kamplar": [{"takim": k["takim"], "tur": k["tur"], "xz": w(k["u"], k["v"])} for k in self.kamplar],
            "cukurlar": {a: w(*p) for a, p in self.epikler.items()},
            "yengecler": [w(*p) for p in self.yengecler],
            "gozetleme": [w(*p) for p in self.gozetleme],
            "yuvalar": [{"tur": y["tur"], "takim": y["takim"], "xz": w(y["u"], y["v"])} for y in self.yuvalar],
            "koridorlar": {a: [w(u, v) for u, v, _ in kt["ornek"][::16]] + [w(*kt["ornek"][-1, :2])]
                           for a, kt in self.koridor_tam.items()},
        }

    # ------------------------------------------------ çıktılar
    def maskeleri_yaz(self, klasor):
        os.makedirs(klasor, exist_ok=True)
        katman = {"yurunur": self.yur, "duvar": ~self.yur, "cali": self.cali, "su": self.tur == SU,
                  "cukur": self.tur == CUKUR, "us": self.tur == US, "koridor": self.tur == KORIDOR,
                  "gecit": self.gecit, "hiz_yolu": self.hiz}
        for ad, m in katman.items():
            Image.fromarray((m * 255).astype(np.uint8)).save(os.path.join(klasor, ad + ".png"))
        Image.fromarray(np.clip((self.y.astype(int) + 4) * 20, 0, 255).astype(np.uint8)).save(
            os.path.join(klasor, "yukseklik.png"))
        np.savez_compressed(os.path.join(klasor, "maske.npz"), tur=self.tur, cali=self.cali, takim=self.takim,
                            gecit=self.gecit, hiz=self.hiz, yukseklik=self.y)
        with open(os.path.join(klasor, "maske.json"), "w", encoding="utf-8") as f:
            json.dump({"_not": "1 piksel = 1 blok; satır = v (aşağı), sütun = u (sağa); dünya x = −v, z = u. "
                               "yukseklik.png: (h + 4) × 20. maske.npz: tur kodları aşağıda.",
                       "tur": {str(k): v for k, v in TUR_ADI.items()}, "boyut": self.d.n}, f, ensure_ascii=False,
                      indent=1)


# ---------------------------------------------------------------- çizim (PNG)
def font(boy, kalin=False):
    for ad in (("arialbd.ttf" if kalin else "arial.ttf"), "DejaVuSans.ttf"):
        try:
            return ImageFont.truetype(ad, boy)
        except OSError:
            pass
    return ImageFont.load_default()


def ciz_png(p: Plan, dosya, olcek=3):
    n = p.d.n
    S = olcek
    tur, y, yur = p.tur, p.y, p.yur
    rgb = np.zeros((n, n, 3), float)
    rng = np.random.default_rng(3)
    doku = rng.normal(0, 1, (n, n))
    for t, ad in ((DUVAR, "duvar"), (YOL, "yol"), (KORIDOR, "koridor"), (SU, "su"), (CUKUR, "cukur"),
                  (US, "us"), (KAMP, "kamp")):
        rgb[tur == t] = RENK[ad]
    # duvar dokusu ve duvar dibi gölgesi
    duvar = ~yur
    rgb[duvar] *= (1 + 0.06 * doku[duvar])[:, None]
    kom = np.zeros_like(duvar)
    kom[1:, :] |= yur[:-1, :]
    kom[:-1, :] |= yur[1:, :]
    kom[:, 1:] |= yur[:, :-1]
    kom[:, :-1] |= yur[:, 1:]
    dip = duvar & kom
    rgb[dip] = RENK["duvar_dip"]
    # yükseklik tonu (yürünürde)
    ton = 1 + 0.045 * np.clip(y, -2, 4)
    rgb[yur] *= ton[yur][:, None]
    rgb[yur] *= (1 + 0.025 * doku[yur])[:, None]
    # çalı
    rgb[p.cali] = RENK["cali"]
    rgb[p.cali] *= (1 + 0.08 * doku[p.cali])[:, None]
    # hız yolu (çizgili)
    cizgi = ((np.add.outer(np.arange(n), np.arange(n)) // 2) % 2 == 0)
    hm = p.hiz & cizgi & (tur != US)
    rgb[hm] = rgb[hm] * 0.45 + np.array(RENK["hiz"]) * 0.55
    # geçitler takım rengiyle
    for t, ad in ((1, "mavi"), (2, "kirmizi")):
        g = p.gecit & (p.takim == t)
        rgb[g] = rgb[g] * 0.35 + np.array(RENK[ad]) * 0.65
    # üs kenarı takım rengi
    for t, ad in ((1, "mavi"), (2, "kirmizi")):
        u = (tur == US) & (p.takim == t)
        ic = u.copy()
        ic[1:, :] &= u[:-1, :]
        ic[:-1, :] &= u[1:, :]
        ic[:, 1:] &= u[:, :-1]
        ic[:, :-1] &= u[:, 1:]
        rgb[u] = rgb[u] * 0.82 + np.array(RENK[ad]) * 0.18
        rgb[u & ~ic] = RENK[ad]
    img = Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8)).resize((n * S, n * S), Image.NEAREST)
    # yükseklik eşyükselti çizgileri (yürünürde basamak sınırı)
    kontur = np.zeros((n * S, n * S), bool)
    yb = np.repeat(np.repeat(np.where(yur, y, 99), S, 0), S, 1)
    kontur[1:, :] |= (yb[1:, :] != yb[:-1, :]) & (yb[1:, :] < 50) & (yb[:-1, :] < 50)
    kontur[:, 1:] |= (yb[:, 1:] != yb[:, :-1]) & (yb[:, 1:] < 50) & (yb[:, :-1] < 50)
    arr = np.array(img)
    arr[kontur] = (arr[kontur] * 0.55).astype(np.uint8)
    img = Image.fromarray(arr).convert("RGBA")

    ust = Image.new("RGBA", img.size, (0, 0, 0, 0))
    dr = ImageDraw.Draw(ust)

    def X(u):
        return (u + n / 2) * S

    def Y(v):
        return (v + n / 2) * S

    def daire(u, v, r, cizgi=None, dolgu=None, kalin=2):
        dr.ellipse([X(u) - r * S, Y(v) - r * S, X(u) + r * S, Y(v) + r * S], outline=cizgi, fill=dolgu, width=kalin)

    def kesik_daire(u, v, r, renk, parca=48, kalin=2):
        for i in range(parca):
            if i % 2:
                continue
            a0, a1 = 360 * i / parca, 360 * (i + 1) / parca
            dr.arc([X(u) - r * S, Y(v) - r * S, X(u) + r * S, Y(v) + r * S], a0, a1, fill=renk, width=kalin)

    TR = {"mavi": RENK["mavi"], "kirmizi": RENK["kirmizi"], "notr": RENK["notr"]}
    # gözetleme görüş alanı
    for g in getattr(p, "_gorus", []):
        gb = np.repeat(np.repeat(g, S, 0), S, 1)
        katman = np.zeros((n * S, n * S, 4), np.uint8)
        katman[gb] = (255, 240, 120, 60)
        ust = Image.alpha_composite(ust, Image.fromarray(katman))
        dr = ImageDraw.Draw(ust)
    # kule menzilleri
    for yp in p.yapilar:
        if yp["tur"] in ("inhibitor",):
            continue
        c = TR[yp["takim"]]
        daire(yp["u"], yp["v"], KULE_MENZIL, cizgi=c + (200,), dolgu=c + (38,), kalin=2)
    # şampiyon görüşü: her koridorun ortasında ve iki dış kulenin önünde örnek şampiyon
    for ad, kt in p.koridor_tam.items():
        o = kt["ornek"]
        u, v = o[len(o) // 2, :2]
        kesik_daire(u, v, GORUS, (255, 255, 255, 170))
        dr.ellipse([X(u) - 4, Y(v) - 4, X(u) + 4, Y(v) + 4], fill=(255, 255, 255, 230))
    # ray hattı
    for takim, ad, hat in p.raylar:
        pts = [(X(u), Y(v)) for u, v in hat]
        dr.line(pts, fill=RENK["ray"] + (255,), width=3)
        for i in range(0, len(pts), 6):
            x, yy = pts[i]
            dr.ellipse([x - 2, yy - 2, x + 2, yy + 2], fill=(60, 40, 20, 255))
    img = Image.alpha_composite(img, ust)
    dr = ImageDraw.Draw(img)
    f_k, f_o, f_b = font(11), font(13, True), font(17, True)

    def etiket(u, v, metin, renk=(255, 255, 255), f=None, golge=True, merkez=True):
        f = f or f_k
        x, yy = X(u), Y(v)
        bb = dr.textbbox((0, 0), metin, font=f)
        w, h = bb[2] - bb[0], bb[3] - bb[1]
        if merkez:
            x, yy = x - w / 2, yy - h / 2 - bb[1]
        if golge:
            for dx, dy in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
                dr.text((x + dx, yy + dy), metin, font=f, fill=(0, 0, 0))
        dr.text((x, yy), metin, font=f, fill=renk)

    # yapılar
    for yp in p.yapilar:
        c = TR[yp["takim"]]
        x, yy = X(yp["u"]), Y(yp["v"])
        if yp["tur"] == "inhibitor":
            dr.ellipse([x - 7, yy - 7, x + 7, yy + 7], fill=c, outline=(255, 255, 255), width=2)
        else:
            r = 6 if yp["tur"] != "nexusKule" else 5
            dr.rectangle([x - r, yy - r, x + r, yy + r], fill=c, outline=(255, 255, 255), width=2)
    for t, (u, v) in p.nexus.items():
        x, yy = X(u), Y(v)
        dr.polygon([(x, yy - 14), (x + 14, yy), (x, yy + 14), (x - 14, yy)], fill=TR[t], outline=(255, 255, 255))
        etiket(u, v - 9, "Nexus", f=f_o)
    for t, (u, v) in p.cesme.items():
        x, yy = X(u), Y(v)
        dr.ellipse([x - 8, yy - 8, x + 8, yy + 8], fill=(255, 255, 255), outline=TR[t], width=3)
        etiket(u, v + 6, "çeşme", f=f_k)
    # kamplar
    for k in p.kamplar:
        kod, ad = KAMP_ADI.get(k["tur"], ("?", k["tur"]))
        x, yy = X(k["u"]), Y(k["v"])
        dr.ellipse([x - 10, yy - 10, x + 10, yy + 10], fill=(40, 30, 20), outline=TR[k["takim"]], width=3)
        etiket(k["u"], k["v"], kod, f=f_o)
    # epikler
    for ad, (u, v) in p.epikler.items():
        x, yy = X(u), Y(v)
        dr.regular_polygon((x, yy, 15), 6, fill=(90, 40, 120), outline=RENK["notr"], width=3)
        etiket(u, v + 9, p.epik_etiket[ad], renk=RENK["notr"], f=f_o)
    for u, v in p.yengecler:
        x, yy = X(u), Y(v)
        dr.ellipse([x - 7, yy - 7, x + 7, yy + 7], fill=(230, 120, 60), outline=(255, 255, 255), width=2)
        etiket(u, v + 5, "yengeç", f=f_k)
    for u, v in p.gozetleme:
        x, yy = X(u), Y(v)
        dr.regular_polygon((x, yy, 10), 4, rotation=45, fill=(255, 240, 120), outline=(60, 40, 0), width=2)
        etiket(u, v - 6, "gözetleme", renk=(255, 240, 150), f=f_k)
    # yuvalar
    YS = {"paraliKamp": "P", "sifaHavuzu": "+", "firlatici": "^", "isinlayici": "I", "saglikPaketi": "S", "usKapisi": "K",
          "usKapisiCikis": "k", "dukkan": "$"}
    isin = [y for y in p.yuvalar if y["tur"] == "isinlayici"]
    for i in range(0, len(isin) - 1, 2):
        a, b = isin[i], isin[i + 1]
        for t in np.linspace(0, 1, 40)[::2]:
            u = a["u"] + (b["u"] - a["u"]) * t
            v = a["v"] + (b["v"] - a["v"]) * t
            dr.ellipse([X(u) - 1.5, Y(v) - 1.5, X(u) + 1.5, Y(v) + 1.5], fill=(200, 160, 255))
    for yv in p.yuvalar:
        x, yy = X(yv["u"]), Y(yv["v"])
        c = TR[yv["takim"]]
        dr.rounded_rectangle([x - 8, yy - 8, x + 8, yy + 8], radius=3, fill=(250, 250, 250), outline=c, width=2)
        bb = dr.textbbox((0, 0), YS[yv["tur"]], font=f_o)
        dr.text((x - (bb[2] - bb[0]) / 2 - bb[0], yy - (bb[3] - bb[1]) / 2 - bb[1]), YS[yv["tur"]], font=f_o,
                fill=(30, 30, 30))
    # koridor adları
    for ad, kt in p.koridor_tam.items():
        o = kt["ornek"]
        u, v = o[len(o) // 4, :2]
        etiket(u, v, KORIDOR_ADI[ad], renk=(255, 250, 220), f=f_o)
    # çerçeve ölçeği
    for i in range(0, n + 1, 32):
        dr.line([(i * S, 0), (i * S, 6)], fill=(255, 255, 255), width=1)
        dr.line([(0, i * S), (6, i * S)], fill=(255, 255, 255), width=1)

    # ---------------- panel
    o = p.olcum
    PW = 430
    tuval = Image.new("RGB", (n * S + PW, max(n * S, 900) + 54), (24, 26, 30))
    tuval.paste(img.convert("RGB"), (0, 54))
    d2 = ImageDraw.Draw(tuval)
    baslik = "%s  —  ölçek: %s (×%.2f), çerçeve %d × %d blok" % (p.d.ham.get("baslik", p.d.ad), p.d.olcek_adi,
                                                                p.d.k, n, n)
    d2.text((12, 8), baslik, font=font(20, True), fill=(240, 240, 240))
    d2.text((12, 33), "Minimapteki yön: mavi solda (dünya z−), \"ust\" yukarıda (dünya x+). 1 blok = %d px. "
                      "Kısa çizgiler 32 blokta bir." % S, font=font(13), fill=(190, 190, 190))
    x0, yy = n * S + 16, 64

    def satir(metin, renk=(225, 225, 225), f=None, ara=17):
        nonlocal yy
        d2.text((x0, yy), metin, font=f or font(13), fill=renk)
        yy += ara

    def kutu(renk, metin):
        nonlocal yy
        d2.rectangle([x0, yy + 2, x0 + 14, yy + 14], fill=renk, outline=(0, 0, 0))
        d2.text((x0 + 22, yy), metin, font=font(13), fill=(225, 225, 225))
        yy += 18

    satir("LEJANT", f=font(15, True), ara=21)
    for ad, metin in (("duvar", "duvar / orman (görüşü keser, 3 blok)"), ("yol", "orman yolu"),
                      ("koridor", "koridor"), ("su", "nehir, sığ su (−2)"), ("cukur", "epik çukur (−2)"),
                      ("us", "üs platosu (+4), kenar takım rengi"), ("kamp", "kamp açıklığı"), ("cali", "çalı"),
                      ("hiz", "hız yolu (çizgili)")):
        kutu(RENK[ad], metin)
    kutu((120, 80, 40), "ray hattı (yuva; koridor kenarı, üs → dış kule)")
    kutu((90, 150, 230), "takım geçidi (yalnız kendi takımı)")
    satir("■ kule (kare)  ● inhibitör  ♦ nexus  ○ çeşme", ara=17)
    satir("Kule dairesi: menzil 750 birim = %.1f blok" % KULE_MENZIL)
    satir("Kesik beyaz daire: şampiyon görüşü 1350 birim = %.1f blok" % GORUS)
    satir("   (her koridorun ortasında örnek şampiyon)")
    satir("Sarı gölge: gözetleme noktasının görüş alanı")
    kv = ["%s %s" % v for v in KAMP_ADI.values()]
    satir("Kamplar: " + ", ".join(kv[:3]))
    satir("   " + ", ".join(kv[3:]))
    satir("Yuvalar (işlevsiz yer): P paralı asker, + şifa havuzu,")
    satir("   ^ fırlatıcı, I ışınlayıcı (noktalı çizgi = eşi)")
    satir("   S sağlık paketi, K üs kapısı, k kapı çıkışı, $ dükkân", ara=24)
    satir("ÖLÇÜMLER", f=font(15, True), ara=21)
    for ad in [a for a in ("ust", "orta", "alt") if a in o["koridorlar"]]:
        k = o["koridorlar"][ad]
        satir("%s: %.0f blok, minyon %.0f sn (SR %.0f, %+.0f%%)" % (KORIDOR_ADI[ad], k["boy_blok"], k["minyon_sn"],
                                                                    k["sr_blok"], k["sr_fark_yuzde"]))
    for ad in ("ust", "orta", "alt"):
        if ad in o["kuleler"]:
            ky = o["kuleler"][ad]
            s = ky["nexustan_blok"]
            satir("  %s kuleler (nexustan): %s" % (ad, " / ".join("%.0f" % v for v in s.values())))
    satir("  dış kuleler arası: " + ", ".join("%s %.0f" % (a, o["kuleler"][a]["dis_kuleler_arasi_blok"])
                                             for a in ("ust", "orta", "alt") if a in o["kuleler"]) + " blok", ara=21)
    satir("Çeşmeden yürüme (blok), aynı hedefe mavi / kırmızı:")
    for ad, m in o["epik_yakinlik"].items():
        fark = abs((m["mavi"] or 0) - (m["kirmizi"] or 0))
        satir("  %s: %s / %s" % (p.epik_etiket[ad], m["mavi"], m["kirmizi"]),
              renk=(225, 225, 225) if fark <= 3 else (255, 170, 120))
    for e in o["esitlik"]:
        if e["hedef"].startswith("gozetleme") or e["hedef"].startswith("yengec"):
            ad = e["hedef"].replace("gozetleme:", "gözetleme ").replace("yengec:", "yengeç ")
            m = o["mesafeler_cesmeden"][e["hedef"]]
            satir("  %s: %s / %s" % (ad, m["mavi"], m["kirmizi"]))
    kendi = [e for e in o["esitlik"] if e["hedef"].startswith("kamp:")]
    if kendi:
        ort = np.mean([e["mavi"] for e in kendi if e["mavi"]])
        satir("  kendi kampları ortalama: %.0f blok (≈%.0f sn)" % (ort, ort / SAMPIYON_HIZ))
    satir("Simetri eşine göre en büyük fark: %.1f blok" % o["en_buyuk_esitsizlik"],
          renk=(140, 230, 140) if o["en_buyuk_esitsizlik"] <= 3 else (255, 170, 120))
    satir("   (mavi→X ile kırmızı→X'in eşi; adil düzende 0)", renk=(170, 170, 170), ara=21)
    sd = o["simetri_denetimi"]
    satir("Simetri (%s): %s" % (p.d.simetri, "eşdeğer (tamam)" if sd["esdeger"] else "FARK %s" % sd),
          renk=(140, 230, 140) if sd["esdeger"] else (255, 120, 120))
    satir("Ulaşılamayan hedef: %s" % (", ".join(o["ulasilamayan"]) or "yok (tamam)"),
          renk=(140, 230, 140) if not o["ulasilamayan"] else (255, 120, 120))
    satir("En dar: koridor %s, orman yolu %s blok" % (o["en_dar"]["koridor"], o["en_dar"]["orman_yolu"]))
    satir("Basamak ihlali (komşu >1 blok): %d" % o["basamak_ihlali"],
          renk=(140, 230, 140) if o["basamak_ihlali"] == 0 else (255, 120, 120))
    for g in o["gozetleme"]:
        satir("Gözetleme %d → %s ağzı: %d/%d hücre görünür" % (g["no"], p.epik_etiket[g["yakin_cukur"]],
                                                              g["gorulen_cukur_agzi_hucre"], g["agiz_hucre"]))
    b = o["benzerlik"]
    if b:
        satir("SR benzerliği: %.1f blok (rastgele %.1f, oran %.2f) %s" % (
            b["en_iyi_oturma_blok"], b["rastgele_ortalama_blok"], b["oran"], "UYARI" if b["uyari"] else "(tamam)"),
            renk=(255, 120, 120) if b["uyari"] else (140, 230, 140))
        satir("   (uyarıdır, hukuki kanıt değil)", renk=(170, 170, 170))
    tuval.save(dosya, optimize=True)


# ---------------------------------------------------------------- özet
def sr_noktalari():
    if not os.path.exists(SR_JSON):
        return None
    with open(SR_JSON, encoding="utf-8") as f:
        sr = json.load(f)
    pts = [(v["x"], v["z"]) for v in sr["nexuslar"].values()]
    pts += [(y["x"], y["z"]) for y in sr["yapilar"]]
    pts += [(k["x"], k["z"]) for k in sr["kamplar"]]
    pts += [(c["x"], c["z"]) for c in sr["cukurlar"].values()]
    return pts


def ozet_md(klasor):
    olcumler = []
    for yol in glob.glob(os.path.join(klasor, "duzen_*_olcum.json")):
        with open(yol, encoding="utf-8") as f:
            olcumler.append(json.load(f))
    olcumler.sort(key=lambda o: (o["duzen"], o["olcek"] != "sr", o["olcek"]))
    if not olcumler:
        return
    sat = ["# Oyun planı ölçüm özeti (Ar-Ge 21 Adım 1 aracı; Ar-Ge 26 ARAM)", "",
           "`py araclar/harita_plani.py` üretir; elle düzenleme. Mesafeler blok; minyon 6,25 blok/sn; "
           "şampiyon ~6,07 blok/sn. Kule menzili 13,4, görüş 24,1 blok.", ""]
    bas = ["Ölçü"] + ["%s / %s" % (o["duzen"].upper(), o["olcek"]) for o in olcumler]
    sat.append("| " + " | ".join(bas) + " |")
    sat.append("|" + "---|" * len(bas))

    def ekle(ad, f):
        sat.append("| " + ad + " | " + " | ".join(f(o) for o in olcumler) + " |")

    ekle("Çerçeve (blok)", lambda o: "%d × %d" % (o["cerceve_blok"], o["cerceve_blok"]))
    ekle("Simetri", lambda o: o["simetri"])
    kor_adlari = [a for a in ("ust", "orta", "alt") if any(a in o["koridorlar"] for o in olcumler)]
    for ad in kor_adlari:
        ekle(KORIDOR_ADI[ad] + " blok (SR farkı)", lambda o, a=ad: "%.0f (%+.0f%%)" % (
            o["koridorlar"][a]["boy_blok"], o["koridorlar"][a]["sr_fark_yuzde"]) if a in o["koridorlar"] else "-")
        ekle(KORIDOR_ADI[ad] + " minyon sn", lambda o, a=ad: "%.0f" % o["koridorlar"][a]["minyon_sn"]
             if a in o["koridorlar"] else "-")
    for ad in kor_adlari:
        ekle("Dış kuleler arası, " + ad, lambda o, a=ad: "%.0f" % o["kuleler"][a]["dis_kuleler_arasi_blok"]
             if a in o["kuleler"] else "-")
    epikler = []
    for o in olcumler:
        for e in o["epik_yakinlik"]:
            if e not in epikler:
                epikler.append(e)
    for e in epikler:
        ekle("Çeşme → " + EPIK_ADI.get(e, e).split(" /")[0] + " yuvası (mavi/kırmızı)", lambda o, e=e: "%s / %s" % (
            o["epik_yakinlik"][e]["mavi"], o["epik_yakinlik"][e]["kirmizi"]) if e in o["epik_yakinlik"] else "-")
    ekle("Kendi kampları ort. (blok)", lambda o: "%.0f" % np.mean(
        [x["mavi"] for x in o["esitlik"] if x["hedef"].startswith("kamp:") and x["mavi"]])
         if any(x["hedef"].startswith("kamp:") for x in o["esitlik"]) else "-")
    ekle("Simetri eşine göre en büyük fark (blok)", lambda o: "%.1f" % o["en_buyuk_esitsizlik"])
    ekle("Simetri denetimi", lambda o: "eşdeğer" if o["simetri_denetimi"]["esdeger"] else "FARK")
    ekle("Ulaşılamayan", lambda o: ", ".join(o["ulasilamayan"]) or "yok")
    ekle("En dar koridor / orman yolu", lambda o: "%s / %s" % (o["en_dar"]["koridor"], o["en_dar"]["orman_yolu"]))
    ekle("Basamak ihlali", lambda o: str(o["basamak_ihlali"]))
    ekle("Yürünür oran", lambda o: "%%%.0f" % (100 * o["yurunur_oran"]))
    ekle("SR benzerliği (blok; rastgele; oran)", lambda o: "%.1f; %.1f; %.2f%s" % (
        o["benzerlik"]["en_iyi_oturma_blok"], o["benzerlik"]["rastgele_ortalama_blok"], o["benzerlik"]["oran"],
        " UYARI" if o["benzerlik"]["uyari"] else "") if o.get("benzerlik") else "-")
    sat += ["", "Uyarı eşiği: oran < 0,60 (aynı sayıda rastgele noktaya göre SR'ye belirgin yakın). "
                "Bu bir uyarıdır, hukuki kanıt değildir (Ar-Ge 21 §9.2/8).", ""]
    with open(os.path.join(klasor, "olcum_ozeti.md"), "w", encoding="utf-8") as f:
        f.write("\n".join(sat) + "\n")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("duzenler", nargs="*")
    ap.add_argument("--cikti", default=os.path.join(KOK, "docs/arge/26_ekler"))
    ap.add_argument("--maske", default=os.path.join(KOK, "build/harita_plani"))
    ap.add_argument("--olcek", help="yalnız bu ölçek adı")
    a = ap.parse_args()
    dosyalar = a.duzenler or sorted(glob.glob(os.path.join(KOK, "icerik/lol/veri/harita/duzen_*.json")))
    os.makedirs(a.cikti, exist_ok=True)
    sr = sr_noktalari()
    for yol in dosyalar:
        with open(yol, encoding="utf-8") as f:
            olcekler = json.load(f).get("olcekler", {"sr": 1.0})
        for oad, k in olcekler.items():
            if a.olcek and oad != a.olcek:
                continue
            d = Duzen(yol, oad, k)
            p = Plan(d)
            o = p.olc(sr)
            ad = "duzen_%s_%s" % (d.ad, oad)
            with open(os.path.join(a.cikti, ad + "_olcum.json"), "w", encoding="utf-8") as f:
                json.dump(o, f, ensure_ascii=False, indent=1)
            ciz_png(p, os.path.join(a.cikti, ad + ".png"))
            p.maskeleri_yaz(os.path.join(a.maske, "%s_%s" % (d.ad, oad)))
            kk = o["koridorlar"]
            print("%-14s %s | esitsizlik %.1f  simetri %s  ulasilamayan %d  basamak %d  dar %s/%s  SR-oran %s" % (
                ad, "  ".join("%s %.0f" % (a, kk[a]["boy_blok"]) for a in kk),
                o["en_buyuk_esitsizlik"], "ok" if o["simetri_denetimi"]["esdeger"] else "FARK",
                len(o["ulasilamayan"]), o["basamak_ihlali"], o["en_dar"]["koridor"], o["en_dar"]["orman_yolu"],
                "%.2f" % o["benzerlik"]["oran"] if o.get("benzerlik") else "-"))
            if o["ulasilamayan"]:
                print("   ulaşılamayan:", ", ".join(o["ulasilamayan"]))
    ozet_md(a.cikti)
    karsilastirma_png(a.cikti)


def karsilastirma_png(klasor, olcek_adi="sr"):
    """duzen_*_<olcek>.png'lerin yalnız harita kısmını yan yana koyar (telefonda hızlı karşılaştırma)."""
    yollar = sorted(glob.glob(os.path.join(klasor, "duzen_*_%s.png" % olcek_adi)))
    if len(yollar) < 2:
        return
    parcalar = []
    for yol in yollar:
        im = Image.open(yol)
        with open(yol.replace(".png", "_olcum.json"), encoding="utf-8") as f:
            o = json.load(f)
        n = o["cerceve_blok"] * 3
        parcalar.append((im.crop((0, 54, n, 54 + n)).resize((n * 2 // 3, n * 2 // 3), Image.LANCZOS), o))
    w = sum(p.width for p, _ in parcalar) + 20 * (len(parcalar) + 1)
    h = max(p.height for p, _ in parcalar) + 110
    tuval = Image.new("RGB", (w, h), (24, 26, 30))
    d = ImageDraw.Draw(tuval)
    x = 20
    for im, o in parcalar:
        tuval.paste(im, (x, 70))
        kk = o["koridorlar"]
        d.text((x, 10), "Seçenek %s (%s simetri)" % (o["duzen"].upper(), {"donme": "dönme"}.get(o["simetri"], o["simetri"])), font=font(22, True),
               fill=(240, 240, 240))
        d.text((x, 40), "koridorlar: " + " / ".join("%s %.0f" % (a, kk[a]["boy_blok"]) for a in kk) + " blok", font=font(15),
               fill=(200, 200, 200))
        x += im.width + 20
    d.text((20, h - 32), "Mavi solda, üst koridor yukarıda (minimapteki yön). Ölçek: SR'ye yakın. Ayrıntı: duzen_<ad>_<ölçek>.png",
           font=font(15), fill=(180, 180, 180))
    tuval.save(os.path.join(klasor, "duzen_karsilastirma.png"), optimize=True)


if __name__ == "__main__":
    main()

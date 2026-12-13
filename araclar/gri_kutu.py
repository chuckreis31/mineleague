#!/usr/bin/env python3
"""Ar-Ge 21 Adım 2 — gri kutu: oyun planından (araclar/harita_plani.py) blok sütunları ve haritanın tanımı.

Ironvale deposundan kopyalandı (06.12.2026, kaynak commit e475f341, araclar/gri_kutu.py; Ar-Ge 26 aşama 2). Bu depoda ayrı
yaşar (iki depo arası eşitleme yalnız kullanıcı isteyince). Uyarlamalar: ek harita (kimlik düzenden, tanım
harita_<kimlik>.json), "ofset" (harita yerel dünyada SR'den uzakta kurulur), "kuleKayma", çukur/türbe/yengeç isteğe bağlı,
ARAM yuvaları (sağlık paketi, üs kapısı, dükkân).

  py araclar/gri_kutu.py                    # ARAM düzeni (varsayılan), sr ölçeği
  py araclar/gri_kutu.py --duzen aram --olcek sr
  py araclar/gri_kutu.py --tanim-yazma      # yalnız sütun dosyası (ölçüm için başka ölçek denerken)

Çıktı:
  build/gri_kutu/<ad>_<olcek>/sutunlar.bin   oyunda Java'nın (GriKutuInsaTest) Vadi boyutuna kuracağı bloklar
  build/gri_kutu/<ad>_<olcek>/harita.json    harita tanımının kopyası (her ölçek için)
  icerik/lol/main/resources/data/sampiyonlar/vadi_haritasi/harita_<kimlik>.json   (--tanim-yazma yoksa) haritanın tanımı

Akış (Ar-Ge 21 §9.4 Adım 2; ARAM için, Ar-Ge 26 §3):
  1. py araclar/gri_kutu.py
  2. .\\gradlew.bat runClientGameTest -Ptest=GriKutuInsaTest -PgriKutu=build/gri_kutu/aram_sr   (blokları kurar, dünyayı
     kaydeder, bölge dosyalarını haritalar/aram/region'a kopyalar; + build/run/clientGameTest/harita-tarama.tsv kuşbakışı)
  3. py araclar/harita_paketle.py --harita=aram       (aram.bin + maske_aram.bin)
  4. py araclar/minimap.py --harita=aram              (minimap_aram.png; 2. adımın taramasından)
  5. py araclar/harita_denetle.py --harita=aram       (paket ↔ oyun planı denetimi)

Gri kutu kuralları (süsleme YOK; Adım 3-4 sanatı bunun yerine geçer, oyun kuralları harita_denetle.py ile korunur):
  - Zemin y = ZEMIN + plan yüksekliği (üs +plato, nehir/çukur −2). Rampada her basamağın alt hücresine yarım basamak (alt
    levha) konur: yürüyen oyuncu zıplamadan çıkar, minyon/bot yolu blok başına en çok 1 basamak görür.
  - Duvar: çevresindeki en yüksek yürünür zeminden DUVAR_BOY (3) blok yukarı (görüşü keser), üstü yosun; üs çevresinde
    platonun yüksekliğinden ölçülür (US_SUR_YAKIN).
  - Nehir: cam (üstünde yürünür) altında 2 blok su; Yengecler.nehirMi bunu tanır. Çukur zemini nehirle aynı seviyede.
  - Çalı: yalnız tanımlı çalı hücrelerinde uzun çimen (iki blok), altı çimen bloğu.
  - Takım geçidi: geçit yolunun ortasında yola dik, 3 blok yüksek takım renkli cam duvar (Gecitler kutusu tanıma yazılır).
  - İşlevsiz yuvalar (hız yolu, ray hattı, gözetleme, paralı asker, şifa havuzu, fırlatıcı, ışınlayıcı; ARAM: sağlık
    paketi, üs kapısı ve çıkışları, dükkân) yalnız zemin işareti.

Koordinat: plan (u sağa, v aşağı, merkez 0) → dünya x = −v + ofset, z = u. Blok: x = floor(−v) + ofset, z = floor(u).
Ayna: z ↔ −1 − z (z ofseti hep 0).
"""
import argparse
import json
import math
import os
import struct
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import harita_plani as HP  # noqa: E402

KOK = HP.KOK
ZEMIN = 10                 # düz zeminin üst bloğunun y'si (SR ile aynı; ayakta durulan y = 11)
DUVAR_BOY = 3              # duvar, yanındaki en yüksek yürünür zeminden bu kadar yüksek. Önce 7'ydi: "hapishane gibi" (kullanıcı,
#                            27.11.2026); hazır SR haritasında ölçülen duvar 2-3 blok. 3 blok ayakta ve zıplarken görüşü keser.
US_SUR_YAKIN = 20          # üs platosuna bu kadar yakın duvarlar platonun yüksekliğinden ölçülür (sur): platodan aşağısı görülmez
SU_DERINLIK = 1            # cam altında 1 blok su: VadiNoktalari.guvenliY çukur.y−4'ten yukarı ararken suyun içinde durmasın
UST_SINIR = 31             # VadiPaketi.YEREL_UST
KULE_KAYMA = 3.5           # kuleler koridor ortasından gidiş yönüne göre sola (minyon geçiş payı; VadiUretici ile aynı);
#                            düzen "kuleKayma" ile değişir (ARAM: 0, LoL'de kuleler eksende)
KULE_MENZIL = HP.KULE_MENZIL
HARITA_KLASORU = os.path.join(KOK, "icerik/lol/main/resources/data/sampiyonlar/vadi_haritasi")


def tanim_yolu(kimlik):
    """Haritanın tanım dosyası: varsayılan (sr) harita.json, ek harita harita_<kimlik>.json (HaritaTanimi.al)."""
    return os.path.join(HARITA_KLASORU, "harita.json" if kimlik == "sr" else "harita_%s.json" % kimlik)

B = {
    "tas": "minecraft:stone",
    "duvar_ust": "minecraft:moss_block",
    "koridor": "minecraft:light_gray_concrete",
    "yol": "minecraft:packed_mud",
    "kamp": "minecraft:brown_concrete",
    "us": "minecraft:polished_andesite",
    "cukur": "minecraft:purple_concrete",
    "cam": "minecraft:glass",
    "su": "minecraft:water",
    "kum": "minecraft:sand",
    "cimen": "minecraft:grass_block",
    "cali_alt": "minecraft:tall_grass[half=lower]",
    "cali_ust": "minecraft:tall_grass[half=upper]",
    "levha_koridor": "minecraft:smooth_stone_slab[type=bottom]",
    "levha_yol": "minecraft:mud_brick_slab[type=bottom]",
    "levha_us": "minecraft:polished_andesite_slab[type=bottom]",
    "levha_tas": "minecraft:stone_slab[type=bottom]",
    "gecit_mavi": "minecraft:light_blue_stained_glass",
    "gecit_kirmizi": "minecraft:orange_stained_glass",
    # zemin işaretleri (işlevsiz yuvalar; Adım 2'de yalnız yer ayırma)
    "isaret_hiz": "minecraft:yellow_concrete",
    "isaret_ray": "minecraft:brown_terracotta",
    "isaret_gozetleme": "minecraft:cyan_concrete",
    "isaret_gozetleme_su": "minecraft:cyan_stained_glass",
    "isaret_parali": "minecraft:orange_concrete",
    "isaret_sifa": "minecraft:lime_concrete",
    "isaret_firlatici": "minecraft:magenta_concrete",
    "isaret_isinlayici": "minecraft:light_blue_concrete",
    "isaret_mavi": "minecraft:blue_concrete",
    "isaret_kirmizi": "minecraft:red_concrete",
}
UST_BLOK = {HP.KORIDOR: "koridor", HP.YOL: "yol", HP.KAMP: "kamp", HP.US: "us", HP.CUKUR: "cukur", HP.SU: "cam"}
LEVHA = {HP.KORIDOR: "levha_koridor", HP.YOL: "levha_yol", HP.KAMP: "levha_yol", HP.US: "levha_us",
         HP.CUKUR: "levha_tas", HP.SU: "levha_tas"}
YUVA_ISARET = {"paraliKamp": ("isaret_parali", 2.5), "sifaHavuzu": ("isaret_sifa", 3.5),
               "firlatici": ("isaret_firlatici", 1.6), "isinlayici": ("isaret_isinlayici", 2.5),
               "saglikPaketi": ("isaret_sifa", 1.6), "usKapisi": ("isaret_isinlayici", 1.6),
               "usKapisiCikis": ("isaret_isinlayici", 1.1), "dukkan": ("isaret_parali", 1.6)}


def r1(x):
    return round(float(x), 1)


def bx(x):
    """x'i blok ortasına oturt."""
    return r1(math.floor(x) + 0.5)


def bz(z):
    """z'yi blok ortasına oturt, ayna simetrisini (z ↔ −z, bloklar z ↔ −1 − z) koruyarak; eksendeki nokta 0."""
    if abs(z) < 1e-6:
        return 0.0
    return r1(math.floor(z - 1e-6 * math.copysign(1, z)) + 0.5)


class GriKutu:
    def __init__(self, duzen_yolu, olcek):
        with open(duzen_yolu, encoding="utf-8") as f:
            olcekler = json.load(f).get("olcekler", {"sr": 1.0})
        self.d = HP.Duzen(duzen_yolu, olcek, olcekler[olcek])
        self.p = HP.Plan(self.d)
        self.n = self.d.n
        self.yari = self.n // 2
        self.ox = int(self.d.ofset[0])            # Ar-Ge 26: yerel dünyada haritanın merkezi x (z hep 0)
        self.kimlik = self.d.kimlik
        self.kule_kayma = float(self.d.ham.get("kuleKayma", KULE_KAYMA))
        p = self.p
        self.tur, self.yur, self.h = p.tur, p.yur, p.y.astype(int)
        # yarım basamak: komşu yürünür hücre 1 yüksekse bu hücreye alt levha
        n = self.n
        ust = np.zeros((n, n), bool)
        for dr, dc in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            kom_h = np.full((n, n), -99)
            kom_y = np.zeros((n, n), bool)
            sr = slice(max(0, dr), n + min(0, dr))
            hd = slice(max(0, -dr), n + min(0, -dr))
            sc = slice(max(0, dc), n + min(0, dc))
            hc = slice(max(0, -dc), n + min(0, -dc))
            kom_h[hd, hc] = self.h[sr, sc]
            kom_y[hd, hc] = self.yur[sr, sc]
            ust |= kom_y & (kom_h == self.h + 1)
        self.levha = ust & self.yur
        # duvar tepesi: 4 blok yarıçapta en yüksek yürünür zemin + DUVAR_BOY
        yh = np.where(self.yur, self.h, -99)
        enb = yh.copy()
        for dr in range(-4, 5):
            for dc in range(-4, 5):
                if dr * dr + dc * dc > 16:
                    continue
                kay = np.full((n, n), -99)
                sr = slice(max(0, dr), n + min(0, dr))
                hd = slice(max(0, -dr), n + min(0, -dr))
                sc = slice(max(0, dc), n + min(0, dc))
                hc = slice(max(0, -dc), n + min(0, -dc))
                kay[hd, hc] = yh[sr, sc]
                enb = np.maximum(enb, kay)
        us = self.yur & (self.tur == HP.US)
        if us.any():
            yakin = us.copy()
            for _ in range(US_SUR_YAKIN):                 # kare (Chebyshev) genişletme
                g = yakin.copy()
                g[1:, :] |= yakin[:-1, :]
                g[:-1, :] |= yakin[1:, :]
                yakin = g.copy()
                yakin[:, 1:] |= g[:, :-1]
                yakin[:, :-1] |= g[:, 1:]
            enb = np.where(yakin, np.maximum(enb, int(self.h[us].max())), enb)
        self.duvar_tepe = ZEMIN + np.maximum(enb, 0) + DUVAR_BOY
        # Kule / inhibitör yerinde çalı olmaz: yapı modeli oraya kurulur (harita_sanat.py), kule çalının içinde durmaz.
        # Plan çalıları koridor kenarına çizer, kule de kenara kayar (KULE_KAYMA): alt dış kule çalının ortasına düşüyordu.
        for yp in p.yapilar:
            (kx, kz), _ = self.kule_yeri(yp)
            r0, c0 = self.blok_hucre(int(math.floor(kx)), int(math.floor(kz)))
            R = 3.0                                                 # model tabanı 3×3 (yarıçap 1,5) + 1,5 blok açıklık
            for dr in range(-5, 6):
                for dc in range(-5, 6):
                    if math.hypot(dr, dc) <= R and 0 <= r0 + dr < n and 0 <= c0 + dc < n:
                        p.cali[r0 + dr, c0 + dc] = False
        self.isaret = {}            # (r, c) -> blok anahtarı (üst bloğun yerine)
        self.gecit_cam = {}         # (r, c) -> takım
        self.isaretleri_kur()
        self.gecitleri_kur()

    # ------------------------------------------------ koordinat
    def hucre_blok(self, r, c):
        """Plan hücresi → dünya bloğu (x, z)."""
        return self.yari - r - 1 + self.ox, c - self.yari

    def blok_hucre(self, x, z):
        return self.yari - (x - self.ox) - 1, z + self.yari

    def nokta(self, u, v):
        """Plan noktası → dünya (x, z) (blok ortası değil, sürekli)."""
        return -v + self.ox, u

    def zemin_y(self, u, v):
        """Bu plan noktasında ayakta durulan y (levha dahil değil)."""
        r, c = self.d.iz.hucre(u, v)
        return ZEMIN + 1 + int(self.h[r, c])

    # ------------------------------------------------ işaretler ve geçitler
    def disk_isaret(self, u, v, yaricap, blok, yalniz=None):
        sonuc = self.d.iz.disk(u, v, yaricap)
        if sonuc is None:
            return
        sl, m = sonuc
        rr, cc = np.nonzero(m)
        for r, c in zip(rr + sl[0].start, cc + sl[1].start):
            if not self.yur[r, c]:
                continue
            if yalniz is not None and self.tur[r, c] not in yalniz:
                continue
            anahtar = blok
            if blok == "isaret_gozetleme" and self.tur[r, c] == HP.SU:
                anahtar = "isaret_gozetleme_su"
            self.isaret[(r, c)] = anahtar

    def isaretleri_kur(self):
        p = self.p
        rr, cc = np.nonzero(p.hiz & self.yur)
        for r, c in zip(rr, cc):
            self.isaret[(r, c)] = "isaret_hiz"
        for _, _, hat in p.raylar:
            for u, v in hat:
                r, c = self.d.iz.hucre(u, v)
                if self.yur[r, c]:
                    self.isaret[(r, c)] = "isaret_ray"
        for u, v in p.gozetleme:
            self.disk_isaret(u, v, 2.5, "isaret_gozetleme")
        for y in p.yuvalar:
            blok, rad = YUVA_ISARET.get(y["tur"], ("isaret_parali", 2))
            self.disk_isaret(y["u"], y["v"], rad, blok)
        for takim in ("mavi", "kirmizi"):
            u, v = p.nexus[takim]
            self.disk_isaret(u, v, 2.5, "isaret_" + takim)
            u, v = p.cesme[takim]
            self.disk_isaret(u, v, 3.5, "isaret_" + takim)

    def _gecit_bandi(self, orn, i):
        """Yolun i. örneğinde yola dik, 2 hücre kalın cam bandının yürünür hücreleri (merkezden en çok 7 blok)."""
        u0, v0 = orn[i, 0], orn[i, 1]
        a, b = orn[min(i + 2, len(orn) - 1), :2], orn[max(i - 2, 0), :2]
        yon = (a - b) / max(1e-9, np.hypot(*(a - b)))
        sl, m = self.d.iz.disk(u0, v0, 7)
        hucreler = []
        for r, c in zip(*np.nonzero(m)):
            r += sl[0].start
            c += sl[1].start
            if not self.yur[r, c]:
                continue
            du, dv = self.d.iz.U[r, c] - u0, self.d.iz.V[r, c] - v0
            if abs(du * yon[0] + dv * yon[1]) <= 1.0:
                hucreler.append((int(r), int(c)))
        return hucreler

    def _sizdirmaz(self, hucreler):
        """Bant çevresinde (8 blok) bantsız yürünür hücreler bandın iki yanında ayrı parçalar mı (yan yoldan dolanılmaz)?"""
        bant = set(hucreler)
        r0 = int(np.mean([r for r, _ in hucreler]))
        c0 = int(np.mean([c for _, c in hucreler]))
        acik = {(r, c) for r in range(r0 - 8, r0 + 9) for c in range(c0 - 8, c0 + 9)
                if 0 <= r < self.n and 0 <= c < self.n and self.yur[r, c] and (r, c) not in bant}
        komsu = {(r + dr, c + dc) for r, c in bant for dr, dc in ((1, 0), (-1, 0), (0, 1), (0, -1))} & acik
        parca = 0
        gorulen = set()
        for k in komsu:
            if k in gorulen:
                continue
            parca += 1
            yigin = [k]
            gorulen.add(k)
            while yigin:
                r, c = yigin.pop()
                for dr, dc in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    q = (r + dr, c + dc)
                    if q in acik and q not in gorulen:
                        gorulen.add(q)
                        yigin.append(q)
        return parca >= 2

    def gecitleri_kur(self):
        """Her mavi geçit yolunun ortasında, yola dik 2 hücre kalın cam; kırmızınınki simetri eşi."""
        self.gecit_kutulari = []
        for g in self.d.ham.get("gecitler", []):
            orn, s = HP.catmull_rom([self.d.P(q) for q in g["nokta"]])
            # Cam düz zeminde olmalı (rampada camın bir kısmı bir blok yukarıda kalır, GecitTest): yolun ortasından başlayıp
            # iki yana doğru, bandındaki bütün hücreleri aynı yükseklikte olan ilk örnek
            orta = len(orn) // 2
            sira = sorted(range(2, len(orn) - 2), key=lambda j: abs(j - orta))
            hucreler = []
            for i in sira:
                hucreler = self._gecit_bandi(orn, i)
                yaklasma = {int(self.h[self.d.iz.hucre(u, v)]) for (u, v, _), sj in zip(orn, s) if abs(sj - s[i]) <= 4}
                if 4 <= len(hucreler) <= 12 and len({int(self.h[r, c]) for r, c in hucreler} | yaklasma) == 1                         and self._sizdirmaz(hucreler):
                    break
            else:
                raise SystemExit("geçit yolunda camın iki yanı 4 blok düz bir yer yok: %s" % g["nokta"])
            for takim, donus in (("mavi", False), ("kirmizi", True)):
                bloklar = []
                for r, c in hucreler:
                    if donus:
                        rr, ccc = (r, self.n - 1 - c) if self.d.simetri == "ayna" else (self.n - 1 - r, self.n - 1 - c)
                    else:
                        rr, ccc = r, c
                    self.gecit_cam[(rr, ccc)] = takim
                    bloklar.append((rr, ccc))
                xs, zs, ys = [], [], []
                for r, c in bloklar:
                    x, z = self.hucre_blok(int(r), int(c))
                    xs.append(int(x))
                    zs.append(int(z))
                    ys.append(ZEMIN + 1 + int(self.h[r, c]))
                self.gecit_kutulari.append({"takim": takim, "min": [min(xs) - 1, min(ys), min(zs) - 1],
                                            "max": [max(xs) + 1, max(ys) + 2, max(zs) + 1],
                                            "_cam": len(bloklar)})

    # ------------------------------------------------ sütunlar
    def sutun(self, r, c):
        """[(y0, uzunluk, blok anahtarı)]."""
        if not self.yur[r, c]:
            tepe = min(UST_SINIR - 1, int(self.duvar_tepe[r, c]))
            return [(0, tepe, "tas"), (tepe, 1, "duvar_ust")]
        t = self.tur[r, c]
        ust = ZEMIN + int(self.h[r, c])
        cali = bool(self.p.cali[r, c]) and not self.levha[r, c] and (r, c) not in self.gecit_cam
        if t == HP.SU:
            taban = ust - SU_DERINLIK - 1
            l = [(0, taban, "tas"), (taban, 1, "kum"), (taban + 1, SU_DERINLIK, "su")]
        else:
            l = [(0, ust, "tas")]
        ust_blok = UST_BLOK.get(t, "yol")
        if (r, c) in self.isaret:
            ust_blok = self.isaret[(r, c)]
        elif cali:
            ust_blok = "cimen" if t != HP.SU else ust_blok
        l.append((ust, 1, ust_blok))
        if (r, c) in self.gecit_cam:
            l.append((ust + 1, 3, "gecit_" + self.gecit_cam[(r, c)]))
        elif self.levha[r, c]:
            l.append((ust + 1, 1, LEVHA.get(t, "levha_tas")))
        elif cali and t != HP.SU:
            l.append((ust + 1, 1, "cali_alt"))
            l.append((ust + 2, 1, "cali_ust"))
        return l

    def sutunlari_yaz(self, yol):
        """GKV1: palet (UTF), x0 z0 genişlik derinlik; her x için her z: bayt k, k × (bayt y0, bayt uzunluk, short blok)."""
        anahtarlar = list(B)
        idx = {a: i for i, a in enumerate(anahtarlar)}
        x0, z0 = -self.yari + self.ox, -self.yari
        w = h = self.n
        govde = bytearray()
        sayac = 0
        for x in range(x0, x0 + w):
            for z in range(z0, z0 + h):
                r, c = self.blok_hucre(x, z)
                l = self.sutun(r, c)
                govde += struct.pack(">B", len(l))
                for y0, ln, a in l:
                    govde += struct.pack(">BBh", y0, ln, idx[a])
                    if a not in ("su",):
                        sayac += ln
        os.makedirs(os.path.dirname(yol), exist_ok=True)
        with open(yol, "wb") as f:
            f.write(b"GKV1")
            f.write(struct.pack(">i", len(anahtarlar)))
            for a in anahtarlar:
                b = B[a].encode("utf-8")
                f.write(struct.pack(">H", len(b)) + b)
            f.write(struct.pack(">iiii", x0, z0, w, h))
            f.write(govde)
        return sayac

    # ------------------------------------------------ harita tanımı
    def kule_yeri(self, y):
        """Plan yapısı → dünya (x, z), kule koridor ortasından gidiş yönünün soluna KULE_KAYMA."""
        p, d = self.p, self.d
        if y["tur"] == "nexusKule":
            return self.nokta(y["u"], y["v"]), None
        ad = y["koridor"] if y["takim"] == "mavi" else d.es_koridor(y["koridor"])
        orn, s = p.koridor_yari[ad]
        si = y["s"]
        u = float(np.interp(si, s, orn[:, 0]))
        v = float(np.interp(si, s, orn[:, 1]))
        u2 = float(np.interp(si + 2, s, orn[:, 0]))
        v2 = float(np.interp(si + 2, s, orn[:, 1]))
        w = float(np.interp(si, s, orn[:, 2]))
        tu, tv = u2 - u, v2 - v
        l = math.hypot(tu, tv)
        tu, tv = tu / l, tv / l
        # ekranda sol: (tv, -tu)
        ku, kv = u + tv * self.kule_kayma, v - tu * self.kule_kayma
        if y["takim"] == "kirmizi":
            ku, kv = d.T(ku, kv)
            u, v = d.T(u, v)
            tu, tv = d.T(tu, tv) if d.simetri != "ayna" else (-tu, tv)
        x, z = self.nokta(ku, kv)
        cx, cz = self.nokta(u, v)
        dx, dz = -tv, tu                      # dünyadaki koridor yönü
        return (x, z), {"merkez": (cx, cz), "yon": (dx, dz), "genislik": w}

    def tanim(self):
        p, d = self.p, self.d
        T = d.T
        x0, x1 = -self.yari + self.ox, self.yari - 1 + self.ox      # yerel x aralığı (ofsetli)
        z0, z1 = -self.yari, self.yari - 1

        def us_noktasi(takim, u, v, yaw):
            x, z = self.nokta(u, v)
            return {"x": bx(x), "y": float(self.zemin_y(u, v)), "z": bz(z), "yaw": yaw}

        usler = {"mavi": us_noktasi("mavi", *p.cesme["mavi"], 0.0),
                 "kirmizi": us_noktasi("kirmizi", *p.cesme["kirmizi"], 180.0)}
        nexuslar = {t: us_noktasi(t, *p.nexus[t], 0.0) for t in ("mavi", "kirmizi")}
        # koridorlar: mavi nexus → kırmızı nexus, ~12 blokta bir nokta; ikinci nokta (minyon doğma) nexustan ~14 blok
        koridorlar = {}
        for ad, kt in p.koridor_tam.items():
            orn = kt["ornek"]
            yay = np.concatenate([[0], np.cumsum(np.hypot(*np.diff(orn[:, :2], axis=0).T))])
            boy = yay[-1]
            hedef = [0.0, 14.0]
            s = 14.0
            while s + 12 < boy - 14:
                s += 12
                hedef.append(s)
            hedef += [boy - 14.0, boy]
            l = []
            for si in hedef:
                u = float(np.interp(si, yay, orn[:, 0]))
                v = float(np.interp(si, yay, orn[:, 1]))
                x, z = self.nokta(u, v)
                l.append([r1(x), r1(z)])
            l[0] = [nexuslar["mavi"]["x"], nexuslar["mavi"]["z"]]
            l[-1] = [nexuslar["kirmizi"]["x"], nexuslar["kirmizi"]["z"]]
            koridorlar[ad] = l
        yapilar = []
        for y in p.yapilar:
            (x, z), kesit = self.kule_yeri(y)
            e = {"takim": y["takim"]}
            if y["tur"] != "nexusKule":
                e["koridor"] = y["koridor"]
            e.update({"tur": y["tur"], "x": bx(x), "z": bz(z)})
            if kesit is not None and y["tur"] in ("dis", "ic"):
                dx, dz = kesit["yon"]
                aci = math.degrees(math.atan2(dz, dx))
                nx, nz = -math.sin(math.radians(aci)), math.cos(math.radians(aci))
                c = (kesit["merkez"][0] - e["x"]) * nx + (kesit["merkez"][1] - e["z"]) * nz
                yw = kesit["genislik"] / 2 * 1.1 + 0.5
                alt, ust = c - yw, c + yw
                e["serit"] = [r1(aci), r1(alt), r1(ust)]
                uzak = max(abs(alt), abs(ust)) + 1.0
                if uzak > KULE_MENZIL:
                    e["menzilBlok"] = r1(uzak)
            yapilar.append(e)
        kamplar = []
        for k in p.kamplar:
            x, z = self.nokta(k["u"], k["v"])
            kamplar.append({"tur": k["tur"], "x": bx(x), "y": float(self.zemin_y(k["u"], k["v"])),
                            "z": bz(z)})

        def nokta_json(u, v):
            x, z = self.nokta(u, v)
            return {"x": bx(x), "y": float(self.zemin_y(u, v)), "z": bz(z), "yaw": 0.0}

        ep = p.epikler
        cukurlar = {}                           # ARAM'da çukur yok (Ar-Ge 26)
        if "ejder" in ep and "kolos" in ep:
            cukurlar = {"ejder": nokta_json(*ep["ejder"]), "baron": nokta_json(*ep["kolos"])}
        if "gozcu" in ep:
            cukurlar["gozcu"] = nokta_json(*ep["gozcu"])
        # türbeler: gözetleme noktaları (karar 11: gözetleme yengeç türbesinin yerine); her biri en yakın çukura
        turbeler = {}
        for u, v in p.gozetleme:
            ad = min(("ejder", "kolos"), key=lambda a: math.hypot(ep[a][0] - u, ep[a][1] - v))
            turbeler["baron" if ad == "kolos" else "ejder"] = nokta_json(u, v)
        # yengeç yolu: çukur→orta çizgisi Gözcü çukurundan geçerdi; yengeç yerlerinin (düzen "yengecler") çevresinde nehir
        # boyunca, Yengecler yolBasi/yolSonu (0,22-0,55) oranlarının tam ortası yengeç yerine düşecek, halka 18 blok (Gözcü çukuruna değmez)
        yengec = {}
        cizgi_boy = 18 / 0.33
        for u, v in p.yengecler:
            yx, yz = self.nokta(u, v)
            ad = "ust" if yx > self.ox else "alt"
            yon = -1.0 if yx > self.ox else 1.0           # Kolos tarafından (+x) ortaya, ejderha tarafından (−x) ortaya
            bas_x = yx - yon * cizgi_boy * 0.385
            yengec[ad] = [{"x": r1(bas_x), "y": float(self.zemin_y(u, v)), "z": 0.0, "yaw": 0.0},
                          {"x": r1(bas_x + yon * cizgi_boy), "y": float(self.zemin_y(u, v)), "z": 0.0, "yaw": 0.0}]
        bariyer = [{"x": nexuslar[t]["x"], "z": nexuslar[t]["z"], "zemin": int(nexuslar[t]["y"]),
                    "tepe": int(nexuslar[t]["y"]) + 3} for t in ("mavi", "kirmizi")]
        # sıra: önce mavi geçitler, sonra kırmızı (SR ile aynı; GecitTest GECITLER[0] mavi, [2] kırmızı alır)
        gecitler = [{k: v for k, v in g.items() if not k.startswith("_")}
                    for g in sorted(self.gecit_kutulari, key=lambda g: g["takim"] != "mavi")]
        yuvalar = []
        for y in p.yuvalar:
            x, z = self.nokta(y["u"], y["v"])
            e = {"tur": y["tur"], "takim": y["takim"], "x": r1(x), "z": r1(z)}
            if y["tur"] in ("saglikPaketi", "usKapisiCikis"):
                e["no"] = y["no"]                       # sıra: düzendeki sıra (sağlık paketi 0 = dış kulenin önü)
            yuvalar.append(e)
        for u, v in p.gozetleme:
            x, z = self.nokta(u, v)
            yuvalar.append({"tur": "gozetleme", "takim": "notr", "x": r1(x), "z": r1(z)})
        for hy in d.ham.get("hizYolu", []):
            yuvalar.append({"tur": "hizYolu", "koridor": hy.get("koridor"), "bas": hy["bas"] * d.k, "son": hy["son"] * d.k,
                            "genislik": hy.get("genislik", 5)})
        for takim, ad, hat in p.raylar:
            xz = [self.nokta(u, v) for u, v in hat[::8]]
            yuvalar.append({"tur": "ray", "takim": takim, "koridor": ad, "nokta": [[r1(a), r1(b)] for a, b in xz]})
        k = self.kimlik
        t = {
            "_not": "Gri kutu (Ar-Ge 21 Adım 2 aracı; Ar-Ge 26). ÜRETİLDİ: py araclar/gri_kutu.py --duzen %s (elle düzenleme; düzen "
                    "dosyası icerik/lol/veri/harita/duzen_%s.json, ölçek %s). Koordinatlar YEREL (paketteki = Vadi boyutundaki); "
                    "harita merkezi x = %d." % (d.ad, d.ad, d.olcek_adi, self.ox),
            "kimlik": k,
            **({"mod": d.ham["mod"]} if d.ham.get("mod") else {}),
            "paket": "%s.bin" % k,
            "maske": "maske_%s.bin" % k,
            "duzen": d.ad,
            "olcek": d.olcek_adi,
            "yapiBloklari": False,
            "arac": {"kaynakKlasor": "haritalar/%s" % k, "paketAlani": [x0, z0, x1, z1], "paketPayi": 1, "maskeKurali": "dolu",
                     "duzenDosyasi": os.path.relpath(d.yol, KOK).replace("\\", "/")},
            "cerceve": {"min": [x0, 0, z0], "max": [x1, UST_SINIR, z1], "zemin": ZEMIN},
            "minimap": {"sinir": [float(x0), float(z0), float(x1 + 1), float(z1 + 1)],
                        "doku": "textures/gui/minimap_%s.png" % k, "donusum": "z_x"},
            "usler": usler,
            "nexuslar": nexuslar,
            "koridorlar": koridorlar,
            "yapilar": yapilar,
            "kamplar": kamplar,
            "cukurlar": cukurlar,
            "turbeler": turbeler,
            "gecitler": gecitler,
            "nexusBariyerleri": bariyer,
            "yengecYollari": yengec,
            "yuvalar": yuvalar,
        }
        for bos in ("kamplar", "cukurlar", "turbeler", "gecitler", "yengecYollari"):
            if not t[bos]:
                del t[bos]
        return t


def tanim_yaz(t, yol):
    os.makedirs(os.path.dirname(yol), exist_ok=True)
    with open(yol, "w", encoding="utf-8", newline="\n") as f:
        json.dump(t, f, ensure_ascii=False, indent=1)
        f.write("\n")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--duzen", default="aram")
    ap.add_argument("--olcek", default="sr")
    ap.add_argument("--tanim-yazma", action="store_true", help="setin harita.json'una yazma")
    a = ap.parse_args()
    yol = os.path.join(KOK, "icerik/lol/veri/harita/duzen_%s.json" % a.duzen)
    g = GriKutu(yol, a.olcek)
    klasor = os.path.join(KOK, "build/gri_kutu/%s_%s" % (a.duzen, a.olcek))
    adet = g.sutunlari_yaz(os.path.join(klasor, "sutunlar.bin"))
    t = g.tanim()
    tanim_yaz(t, os.path.join(klasor, "harita.json"))
    if not a.tanim_yazma:
        # Hazır haritaya geçmiş tanım (ARAM: Howling Abyss, araclar/harita_olcekle.py; 11.12.2026) gri kutuyla ezilmez
        if os.path.exists(tanim_yolu(g.kimlik)):
            with open(tanim_yolu(g.kimlik), encoding="utf-8") as f:
                if json.load(f).get("arac", {}).get("olcekleyici"):
                    raise SystemExit("%s hazır haritanın tanımı (arac.olcekleyici); gri kutu yalnız --tanim-yazma ile çalışır"
                                     % tanim_yolu(g.kimlik))
        tanim_yaz(t, tanim_yolu(g.kimlik))
    print("%s_%s: %dx%d sütun, %d blok, levha %d, çalı %d, geçit camı %d, işaret %d; yapı %d, kamp %d -> %s%s" % (
        a.duzen, a.olcek, g.n, g.n, adet, int(g.levha.sum()), int(g.p.cali.sum()), len(g.gecit_cam), len(g.isaret),
        len(t["yapilar"]), len(t.get("kamplar", [])), klasor, "" if a.tanim_yazma else " + " + tanim_yolu(g.kimlik)))
    for gk in g.gecit_kutulari:
        print("  geçit", gk["takim"], gk["min"], gk["max"], "cam", gk["_cam"])


if __name__ == "__main__":
    main()

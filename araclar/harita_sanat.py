#!/usr/bin/env python3
"""Ar-Ge 21 Adım 3-4 — harita sanatı: gri kutunun (araclar/gri_kutu.py) üstüne "sanat" katmanı (Iron Vale / Demir Vadisi).

Ironvale deposundan kopyalandı (06.12.2026, kaynak commit e475f341; Ar-Ge 26 aşama 2). DİKKAT: tema, dilim koordinatları,
parçalar (orman yakası, kamp/çukur kimliği) ve aşağıdaki komutlar hâlâ Iron Vale'in; ARAM'a Ar-Ge 26 aşama 3'te uyarlanır
(yeni tema, dilim, --harita=aram). Şimdiye kadar yapılan uyarlama yalnız: düzen yolu icerik/lol, plan "ofset"i (dünya x),
--tanim-yaz haritanın kendi tanım dosyasına yazar.

  py araclar/harita_sanat.py                       # görsel dilim (x 8..67, z -64..-5), tohum 21
  py araclar/harita_sanat.py --bolge hepsi         # bütün harita (Adım 4; setin iv.bin'i bundan üretilir, akış aşağıda)
  py araclar/harita_sanat.py --bos                 # sanatsız (gri kutunun aynısı; "önce" kareleri için aynı bakışlarla)
  py araclar/harita_sanat.py --tohum 7 --onizleme  # başka tohum; + build/harita_sanat/<ad>/onizleme.png (kuşbakışı)
  py araclar/harita_sanat.py --duzen-dosyasi <duzen.json> --ad deneme   # türetilmiş (deneme) düzen; denetçiye --tanim ver

Çıktı: build/harita_sanat/<ad>/sutunlar.bin (GKV1, gri kutuyla aynı biçim), harita.json (gri kutunun tanımı, aynen),
bakislar.txt (GriKutuInsaTest'in göz hizası kareleri: "ad x y z yaw pitch"). Oyunda kurmak ve paketlemek:
  .\\gradlew.bat runClientGameTest -Picerik=ozgun -Ptest=GriKutuInsaTest -PgriKutu=build/harita_sanat/dilim
        -PgriKutuCikti=build/harita_sanat/dilim/dunya
  py araclar/harita_paketle.py --icerik=ozgun --kaynak build/harita_sanat/dilim/dunya --cikti build/harita_sanat/dilim/iv.bin
  py araclar/harita_denetle.py --icerik=ozgun --paket build/harita_sanat/dilim/iv.bin --kati

Bütün harita → setin paketi (Adım 4; ~80 sn + ~3 dk oyun):
  py araclar/harita_sanat.py --bolge hepsi
  .\\gradlew.bat runClientGameTest -Picerik=ozgun -Ptest=GriKutuInsaTest -PgriKutu=build/harita_sanat/hepsi
        -PgriKutuCikti=build/harita_sanat/hepsi/dunya
  py araclar/harita_paketle.py --icerik=ozgun --kaynak build/harita_sanat/hepsi/dunya      # iv.bin + maske.bin
  py araclar/minimap.py --icerik=ozgun                                                     # aynı koşunun taramasından
  py araclar/harita_denetle.py --icerik=ozgun --kati
Tüm haritada eklenenler: üs (döşeme, mazgallı sur, takım kuşağı, sancak), üç çukurun kimliği (zemin + duvar kayası), altı kamp
türünün zemini ve süsü, yuva zeminleri (gözetleme, paralı kamp, şifa havuzu, ışınlayıcı, nexus, çeşme), hız yolu şeridi, iki
orman yakası (x > 0 maden, x < 0 koru), dış bölgede vadi yamacı. Yükseklik alanı z ↔ −1−z aynalıdır (duvar boyu iki takımda aynı).
Görsel cila (maç içi bakış, NOT.md Ek 4): konsollu kule, ışıklı inhibitör, kenarda dağ kuşağı + çam perdesi, gece ışıkları.
Maç içi kareler: MacBakisTest (-Dsampiyonlar.macBakis=<tam yol>/build/harita_sanat/hepsi/mac_bakislari.txt, JAVA_TOOL_OPTIONS);
gece ışığı ölçümü: py araclar/harita_isik_olc.py.

Oyun kuralları (harita_denetle.py ölçer; sanat bunları HİÇ değiştirmez):
  - Yürünür sütunun yüzey y'si, levhası, çalısı, geçit camı, nehir camı + altındaki 1 blok su aynen kalır; yalnız yüzey bloğunun
    malzemesi değişir (aynı yükseklikte tam blok, levha yine alt levha). Üstüne yalnız geçilir süs (ray, kısa ot, çiçek) konur;
    uzun çimen / iri eğrelti yalnız planın çalı hücrelerinde.
  - Yürünür sütunun üstüne hiçbir şey taşmaz (ağaç tacı, kaya, direk yürünür sütuna girmez).
  - Duvar: yürünür alana bakan sütun, çevresindeki (4 blok) en yüksek yürünür zeminden en az KENAR_EN_AZ blok yüksek (göz
    hizasını — zıplarken de — ve mermiyi keser); kenar sütununun tepesi yaprak olmaz (Sis.duvarEngeli yaprağı yalnız çitte sayar).
  - Her şey y 0..31 içinde (VadiPaketi.YEREL_UST).
  - Yürünür olmayan yerde (geçit/nehir dışı) cam ve su yok: Yengecler.nehirMi cam ya da su görürse nehir sanar.

Yöntem (Ar-Ge 21 §9.4 sanat bileşenleri): yükseklik alanı (yürünür alana uzaklık + gürültü; kenar dik, içerisi basamaklı ve
tepelik), katmanlı malzeme (kayaç bantları, toprak dudak, yosun, duvar dibinde taş örgü), zemin paleti (koridor = açık renkli
taş yol, orman yolu = sıkışmış toprak, kıyı = kum/çakıl/kil, kamp = çiğnenmiş toprak), parametrik parçalar (4 ağaç türü, kaya,
kütük, demir kayası, çalılık, harabe, maden iskelesi, fener direği, kule kaidesi, ray hattı) ve ışık (duvara gömülü bakır
lamba, fener, kamp ateşi, su altında deniz turşusu). Hepsi tohumlu: aynı tohum aynı haritayı verir.
"""
import argparse
import json
import math
import os
import shutil
import struct
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import harita_plani as HP  # noqa: E402
import gri_kutu as GK  # noqa: E402

KOK = HP.KOK
UST = GK.UST_SINIR            # en yüksek blok y'si (31)
ZEMIN = GK.ZEMIN
KENAR_EN_AZ = 3               # kenar sütunu, çevresindeki en yüksek yürünür zeminin (üst blok) en az bu kadar üstünde.
#                               Ölçüm (araclar/harita_duvar_olc.py): hazır SR haritasında orman duvarı ortanca 2, koridor duvarı 3 blok;
#                               3 blok ayakta ve zıplarken (göz 1,62 + 1,25) görüşü keser, tırmanılmaz. 5-7 "hapishane gibi" (kullanıcı)
ON_SIRA_ESIK = (-0.16, 0.16)  # ön sıra kademesi (gürültü eşiği): altı 1,5 blok, arası 2, üstü 3 (kabaca üçte birer)
#                               Üs çevresinde duvarın platoya göre ölçülmesi gri_kutu.py'de (US_SUR_YAKIN).
DILIM = (8, 68, -64, -4)      # x0, x1, z0, z1 (dünya, yarı açık): orta koridor + dış kule, mavi bekçi kampı, göl kıyısı
AGAC_PAYI = 5                 # tepeden ağaçlara bırakılan en az yükseklik (arazi tepesi ≤ UST - AGAC_PAYI)
RAY_DEKOR = False             # koridor kenarındaki dekor ray (işlevi Faz 5). Kullanıcı (28.11.2026): "mid çok dağınık" → kapalı;
#                               ray yuvası harita.json'da durur, görünümü Faz 5'te yeniden ele alınır.
# Yapı modelleri (kule / inhibitör / nexus): motor yalnız görünmez varlık koyar, görünen yapı haritadaki bloklardır
# (YapiYikimi yıkılınca siler). Motorun yıkım yarıçapı = tür genişliği / 2 + 1,5; model bunun içinde kalır ve duvara değmez.
YAPI_YARICAP = {"dis": 5.0, "ic": 5.0, "inhibKule": 4.0, "nexusKule": 4.0, "inhibitor": 4.0}
NEHIR_RENKLI = 0              # nehir camında açık mavi öbek eşiği (fbm); 0: düz cam. Tur 1 (0,15) göz hizasında havuz karosu
#                               gibi göründü, kapatıldı: ızgara cam dokusunun kenarından (Ek 4 NOT.md)
KUSAK_GENIS = 16             # harita kenarındaki dağ kuşağının genişliği (sütun)
KUSAK_YUKSEK = 11.0           # kuşağın en dış sırasında yamacın üstüne eklenen yükseklik (tavan: UST - AGAC_PAYI)
KONSOL_BOSLUK = 3             # konsol halkasının altında yürünen yüzeyden en az boşluk (blok)
KULE_KONSOL = {"dis": 4, "ic": 4, "inhibKule": 3, "nexusKule": 3}   # konsol halkasının katı (zeminden); altı 3×3 gövde
NEXUS_YARICAP = 6.5          # NexusEngeli.YAPI_YARICAP: bariyer halkasının içi (oyuncu giremez)


# ----------------------------------------------------------------------------------------------------------- gürültü
def _karistir(a):
    a = (a ^ (a >> np.uint64(33))) * np.uint64(0xFF51AFD7ED558CCD)
    a = (a ^ (a >> np.uint64(33))) * np.uint64(0xC4CEB9FE1A85EC53)
    return a ^ (a >> np.uint64(33))


def ozet(*sayilar):
    """Tam sayı dizilerinden [0, 1) sözde rastgele (aynı girdi → aynı çıktı)."""
    with np.errstate(over="ignore"):
        h = np.uint64(0x9E3779B97F4A7C15)
        for s in sayilar:
            s = np.asarray(s).astype(np.int64).astype(np.uint64)
            h = _karistir(h ^ (s + np.uint64(0x632BE59BD9B4E019)))
        return (h >> np.uint64(11)).astype(np.float64) / float(1 << 53)


def deger_gurultusu(x, z, olcek, tohum):
    fx, fz = np.asarray(x, float) / olcek, np.asarray(z, float) / olcek
    ix, iz = np.floor(fx).astype(np.int64), np.floor(fz).astype(np.int64)
    tx, tz = fx - ix, fz - iz
    tx, tz = tx * tx * (3 - 2 * tx), tz * tz * (3 - 2 * tz)
    a, b = ozet(ix, iz, tohum), ozet(ix + 1, iz, tohum)
    c, d = ozet(ix, iz + 1, tohum), ozet(ix + 1, iz + 1, tohum)
    return (a + (b - a) * tx) * (1 - tz) + (c + (d - c) * tx) * tz


def fbm(x, z, olcek, oktav=4, tohum=0):
    """[-1, 1] aralığında kesirli gürültü (değer gürültüsü oktavları)."""
    t, gen, top = 0.0, 1.0, 0.0
    for o in range(oktav):
        t = t + gen * (deger_gurultusu(x, z, olcek / (2 ** o), tohum * 131 + o) * 2 - 1)
        top += gen
        gen *= 0.5
    return t / top


def mesafe(kaynak, sinir=40):
    """Kaynak hücrelere pah (chamfer) uzaklığı (1 / 1,414), en çok `sinir`."""
    n0, n1 = kaynak.shape
    D = np.where(kaynak, 0.0, float(sinir))
    for _ in range(sinir + 2):
        eski = D
        for dr, dc, w in ((1, 0, 1), (-1, 0, 1), (0, 1, 1), (0, -1, 1), (1, 1, 1.414), (1, -1, 1.414), (-1, 1, 1.414),
                          (-1, -1, 1.414)):
            K = np.full((n0, n1), float(sinir))
            K[max(0, dr):n0 + min(0, dr), max(0, dc):n1 + min(0, dc)] = D[max(0, -dr):n0 + min(0, -dr), max(0, -dc):n1 + min(0, -dc)]
            D = np.minimum(D, K + w)
        if np.array_equal(D, eski):
            break
    return np.minimum(D, sinir)


def secim(deger, agirliklar):
    """deger ∈ [0,1) → ağırlıklı listeden ad."""
    top = sum(w for _, w in agirliklar)
    s = 0.0
    for ad, w in agirliklar:
        s += w / top
        if deger < s:
            return ad
    return agirliklar[-1][0]


# ----------------------------------------------------------------------------------------------------------- palet
# Iron Vale paleti: soğuk gri kaya (taş, andezit, tüf, kayrak) + pas (pişmiş toprak, demir cevheri) + yosun yeşili + koyu ahşap.
KAYAC_BANTLARI = [("stone", 34), ("andesite", 24), ("tuff", 14), ("stone", 10), ("terracotta", 6), ("deepslate", 8),
                  ("cobbled_deepslate", 4)]
KAYAC_DEGISKE = {"stone": [("cobblestone", 8), ("andesite", 5), ("stone", 87)],
                 "andesite": [("stone", 10), ("polished_andesite", 3), ("andesite", 87)],
                 "tuff": [("tuff", 85), ("andesite", 15)],
                 "terracotta": [("terracotta", 70), ("brown_terracotta", 18), ("granite", 12)],
                 "deepslate": [("deepslate", 80), ("cobbled_deepslate", 20)],
                 "cobbled_deepslate": [("cobbled_deepslate", 70), ("deepslate", 30)]}
CEVHER = {"stone": "iron_ore", "andesite": "iron_ore", "tuff": "iron_ore", "cobblestone": "iron_ore",
          "deepslate": "deepslate_iron_ore", "cobbled_deepslate": "deepslate_iron_ore"}

# Koridor: sade (kullanıcı, 28.11.2026: "mid çok dağınık"): ortası tek tip taş tuğla döşeme, kenarı ham taş; az çeşit
KORIDOR_DOSELI = [("stone_bricks", 78), ("cracked_stone_bricks", 12), ("mossy_stone_bricks", 4), ("andesite", 6)]
KORIDOR_HAM = [("andesite", 44), ("stone", 34), ("cobblestone", 22)]
KORIDOR_KENAR = [("cobblestone", 34), ("andesite", 30), ("gravel", 22), ("coarse_dirt", 14)]
YOL_ORTA = [("packed_mud", 28), ("coarse_dirt", 34), ("rooted_dirt", 12), ("gravel", 12), ("dirt", 12), ("podzol", 2)]
YOL_KENAR = [("coarse_dirt", 26), ("podzol", 22), ("grass_block", 22), ("moss_block", 14), ("rooted_dirt", 10), ("gravel", 6)]
KIYI = [("sand", 34), ("gravel", 26), ("clay", 14), ("coarse_dirt", 12), ("packed_mud", 10)]
NEHIR_TABANI = [("sand", 34), ("gravel", 24), ("clay", 22), ("dirt", 10), ("tuff", 10)]
KAMP_ZEMIN = [("coarse_dirt", 34), ("rooted_dirt", 18), ("packed_mud", 22), ("gravel", 10), ("podzol", 10), ("bone_block", 2),
              ("mud", 0)]
CUKUR_ZEMIN = [("polished_deepslate", 34), ("deepslate_tiles", 30), ("cracked_deepslate_tiles", 16), ("deepslate_bricks", 14),
               ("cobbled_deepslate", 6)]
TEPE_TOPRAK = [("grass_block", 62), ("moss_block", 14), ("coarse_dirt", 10), ("podzol", 10), ("rooted_dirt", 4)]
ORGU = [("stone_bricks", 50), ("mossy_stone_bricks", 22), ("cracked_stone_bricks", 18), ("mossy_cobblestone", 10)]
TEPE_BITKI = [("short_grass", 50), ("fern", 18), ("cornflower", 5), ("azure_bluet", 6), ("oxeye_daisy", 4), ("allium", 3),
              ("short_dry_grass", 8), ("sweet_berry_bush[age=3]", 2), ("brown_mushroom", 2), ("bush", 6)]
ON_SIRA_KAYA = [("mossy_cobblestone", 34), ("cobblestone", 26), ("stone", 22), ("andesite", 18)]
ON_SIRA_LEVHA = {"stone_bricks": "stone_brick_slab", "cracked_stone_bricks": "stone_brick_slab",
                 "mossy_stone_bricks": "mossy_stone_brick_slab", "mossy_cobblestone": "mossy_cobblestone_slab",
                 "cobblestone": "cobblestone_slab", "stone": "stone_slab", "andesite": "andesite_slab"}
LEVHA_MALZEME = {"stone_bricks": "stone_brick_slab", "cracked_stone_bricks": "stone_brick_slab", "mossy_stone_bricks":
                 "mossy_stone_brick_slab", "polished_andesite": "polished_andesite_slab", "andesite": "andesite_slab",
                 "stone": "stone_slab", "cobblestone": "cobblestone_slab", "tuff": "tuff_slab", "packed_mud": "mud_brick_slab",
                 "mud_bricks": "mud_brick_slab", "polished_deepslate": "polished_deepslate_slab", "deepslate_tiles":
                 "deepslate_tile_slab", "deepslate_bricks": "deepslate_brick_slab", "cobbled_deepslate": "cobbled_deepslate_slab",
                 "cracked_deepslate_bricks": "deepslate_brick_slab", "cracked_deepslate_tiles": "deepslate_tile_slab",
                 "smooth_stone": "smooth_stone_slab", "polished_blackstone": "polished_blackstone_slab",
                 "blackstone": "blackstone_slab", "polished_blackstone_bricks": "polished_blackstone_brick_slab",
                 "cracked_polished_blackstone_bricks": "polished_blackstone_brick_slab", "smooth_basalt": "blackstone_slab",
                 "polished_tuff": "polished_tuff_slab", "tuff_bricks": "tuff_brick_slab", "chiseled_tuff_bricks": "tuff_brick_slab",
                 "waxed_weathered_cut_copper": "waxed_weathered_cut_copper_slab"}
LEVHA_VARSAYILAN = {HP.KORIDOR: "cobblestone_slab", HP.US: "stone_brick_slab", HP.CUKUR: "cobbled_deepslate_slab"}


# Tüm harita (Adım 4): üs, çukur, kamp ve yuva kimlikleri
TAKIM = {"mavi": {"ana": "blue_concrete", "acik": "light_blue_concrete", "vurgu": "blue_concrete", "bayrak": "blue_banner",
                  "fener": "soul_lantern", "cicek": "cornflower"},
         "kirmizi": {"ana": "red_concrete", "acik": "orange_concrete", "vurgu": "red_concrete", "bayrak": "red_banner",
                     "fener": "lantern", "cicek": "poppy"}}
US_ZEMIN = [("stone_bricks", 50), ("polished_andesite", 18), ("cracked_stone_bricks", 10), ("andesite", 12),
            ("mossy_stone_bricks", 4), ("smooth_stone", 6)]
US_KENAR = [("deepslate_bricks", 60), ("cracked_deepslate_bricks", 15), ("polished_deepslate", 25)]
US_ORGU = [("stone_bricks", 58), ("cracked_stone_bricks", 12), ("deepslate_bricks", 20), ("mossy_stone_bricks", 10)]
# çukur kimlikleri (özgün terimler: ejder = Kadim Ejder yuvası, baron = Kolos çukuru, gozcu = Gözcü çukuru)
CUKUR_ZEMINLERI = {
    "ejder": [("polished_blackstone", 28), ("blackstone", 24), ("smooth_basalt", 26), ("polished_blackstone_bricks", 14),
              ("cracked_polished_blackstone_bricks", 8)],
    "baron": CUKUR_ZEMIN,
    "gozcu": [("polished_tuff", 30), ("tuff_bricks", 30), ("tuff", 20), ("chiseled_tuff_bricks", 8),
              ("waxed_weathered_cut_copper", 12)]}
CUKUR_KAYA = {
    "ejder": {"stone": "blackstone", "andesite": "smooth_basalt", "cobblestone": "blackstone", "tuff": "smooth_basalt",
              "mossy_cobblestone": "blackstone", "moss_block": "smooth_basalt", "polished_andesite": "polished_blackstone",
              "terracotta": "magma_block", "brown_terracotta": "magma_block", "granite": "blackstone", "deepslate": "blackstone",
              "cobbled_deepslate": "smooth_basalt", "iron_ore": "gilded_blackstone", "deepslate_iron_ore": "gilded_blackstone",
              "grass_block": "coarse_dirt", "dirt": "blackstone", "coarse_dirt": "smooth_basalt", "podzol": "coarse_dirt",
              "stone_bricks": "polished_blackstone_bricks", "mossy_stone_bricks": "polished_blackstone_bricks",
              "cracked_stone_bricks": "cracked_polished_blackstone_bricks"},
    "baron": {"stone": "deepslate", "andesite": "cobbled_deepslate", "cobblestone": "cobbled_deepslate", "tuff": "deepslate",
              "terracotta": "deepslate_iron_ore", "brown_terracotta": "raw_iron_block", "granite": "deepslate_iron_ore",
              "mossy_cobblestone": "cobbled_deepslate", "iron_ore": "deepslate_iron_ore", "polished_andesite": "polished_deepslate",
              "stone_bricks": "deepslate_bricks", "mossy_stone_bricks": "deepslate_tiles", "dirt": "deepslate",
              "cracked_stone_bricks": "cracked_deepslate_bricks"},
    "gozcu": {"stone": "tuff", "andesite": "tuff", "cobblestone": "tuff", "terracotta": "waxed_exposed_copper",
              "brown_terracotta": "waxed_weathered_copper", "granite": "waxed_oxidized_copper", "stone_bricks": "tuff_bricks",
              "mossy_stone_bricks": "tuff_bricks", "cracked_stone_bricks": "polished_tuff", "polished_andesite": "polished_tuff",
              "dirt": "tuff"}}
# kamp kimlikleri (zemin karışımı; duvar tepesi süsleri kamp_susleri'nde)
KAMP_ZEMINLERI = {
    "kurtlar": [("podzol", 18), ("rooted_dirt", 20), ("coarse_dirt", 40), ("packed_mud", 16), ("gravel", 5), ("bone_block", 1)],
    "mavi_bekci": [("tuff", 22), ("gravel", 12), ("clay", 4), ("coarse_dirt", 38), ("rooted_dirt", 18), ("packed_mud", 6)],
    "kizil_diken": [("rooted_dirt", 22), ("coarse_dirt", 34), ("packed_mud", 14), ("terracotta", 18), ("granite", 9),
                    ("red_terracotta", 3)],
    "kayalar": [("tuff", 16), ("cobblestone", 20), ("andesite", 14), ("gravel", 14), ("coarse_dirt", 24), ("rooted_dirt", 12)],
    "yirticilar": [("podzol", 18), ("rooted_dirt", 22), ("coarse_dirt", 38), ("packed_mud", 18), ("gravel", 4)],
    "kurbaga": [("moss_block", 32), ("rooted_dirt", 14), ("coarse_dirt", 24), ("packed_mud", 30)]}
# orman yakaları: x > 0 "maden yakası" (çam, kuru ağaç, demir kayası, iskele), x < 0 "koru yakası" (meşe, huş, harabe)
MADEN_AGAC = [("cam", 60), ("kuru", 12), ("hus", 10), ("kara_mese", 10), ("mese", 8)]
KORU_AGAC = [("mese", 28), ("kara_mese", 24), ("hus", 26), ("cam", 18), ("kuru", 4)]


class Palet:
    def __init__(self):
        self.adlar = ["minecraft:air"]
        self.idx = {"minecraft:air": 0}

    def __call__(self, ad):
        if ":" not in ad.split("[")[0]:
            ad = "minecraft:" + ad
        i = self.idx.get(ad)
        if i is None:
            i = self.idx[ad] = len(self.adlar)
            self.adlar.append(ad)
        return i

    def ad(self, i):
        return self.adlar[i].split(":", 1)[1].split("[")[0]


# ----------------------------------------------------------------------------------------------------------- sanat
class Sanat:
    def __init__(self, gk, tohum, bolge):
        self.g = gk
        self.t = tohum
        n = self.n = gk.n
        self.pal = P = Palet()
        self.HAVA = 0
        R, C = np.mgrid[0:n, 0:n]
        self.R, self.C = R, C
        self.X = gk.yari - R - 1 + gk.ox  # dünya x (Ar-Ge 26: ofsetli)
        self.Z = C - gk.yari              # dünya z
        if bolge == "hepsi":
            self.bolge = np.ones((n, n), bool)
        else:
            x0, x1, z0, z1 = bolge
            self.bolge = (self.X >= x0) & (self.X < x1) & (self.Z >= z0) & (self.Z < z1)
        # gri kutudan başla
        self.V = np.zeros((n, n, UST + 1), np.int32)
        gpal = {a: P(b) for a, b in GK.B.items()}
        for r in range(n):
            for c in range(n):
                for y0, ln, a in gk.sutun(r, c):
                    self.V[r, c, y0:y0 + ln] = gpal[a]
        self.yur = gk.yur
        self.tur = gk.tur
        self.ust = ZEMIN + gk.h                         # yürünür sütunun üst bloğunun y'si
        self.taban = gk.duvar_tepe - GK.DUVAR_BOY       # duvar: 4 blokta en yüksek yürünür üst blok
        self.dY = mesafe(self.yur)                       # duvar hücresi → en yakın yürünür
        self.dD = mesafe(~self.yur)                      # yürünür hücre → en yakın duvar
        self.dSu = mesafe(self.yur & (self.tur == HP.SU), 12)
        self.dKor = mesafe(self.yur & (self.tur == HP.KORIDOR), 30)
        self.dKamp = mesafe(self.yur & (self.tur == HP.KAMP), 30)
        self.dCali = mesafe(gk.p.cali, 6)
        self.tepe = np.where(self.yur, self.ust, gk.duvar_tepe).astype(int)   # sütunun üst katı bloğu (arazi)
        self.parca_say = {}
        self.isik_say = {}
        self.kenar = ~self.yur & (self.dY < 1.2)          # yürünür alana 4-komşu duvar sütunu
        # --- tüm harita kimlikleri
        self.Zm = np.minimum(self.Z, -1 - self.Z)        # ayna koordinatı (z ↔ −1−z): yükseklik alanı iki takımda aynı
        self._tanim = gk.tanim()
        self.dUs = mesafe(self.yur & (self.tur == HP.US), 30)
        self.dCukur = mesafe(self.yur & (self.tur == HP.CUKUR), 12)
        xm, zm = self.X + 0.5, self.Z + 0.5
        self.nexus = {t: (self._tanim["nexuslar"][t]["x"], self._tanim["nexuslar"][t]["z"]) for t in ("mavi", "kirmizi")}
        self.cesme = {t: (self._tanim["usler"][t]["x"], self._tanim["usler"][t]["z"]) for t in ("mavi", "kirmizi")}
        cuk = self._tanim.get("cukurlar", {})
        self.cukur_ad = np.full((n, n), "", dtype=object)
        if cuk:
            adlar = sorted(cuk)
            uz = np.stack([np.hypot(xm - cuk[a]["x"], zm - cuk[a]["z"]) for a in adlar])
            en = np.argmin(uz, axis=0)
            for i, a in enumerate(adlar):
                self.cukur_ad[(en == i) & (self.dCukur < 7)] = a
        kl = self._tanim.get("kamplar", [])
        self.kamp_no = np.full((n, n), -1)
        if kl:
            uz = np.stack([np.hypot(xm - k["x"], zm - k["z"]) for k in kl])
            self.kamp_no = np.where((self.dKamp < 5) & (uz.min(axis=0) < 22), np.argmin(uz, axis=0), -1)
        self.kamplar = kl
        # dış bölge: harita kenarına yürünmez hücrelerden bağlı duvar (vadi yamacı)
        from collections import deque
        dis = np.zeros((n, n), bool)
        q = deque()
        for i in range(n):
            for rc in ((0, i), (n - 1, i), (i, 0), (i, n - 1)):
                if not self.yur[rc] and not dis[rc]:
                    dis[rc] = True
                    q.append(rc)
        while q:
            r, c = q.popleft()
            for dr, dc in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                rr, cc = r + dr, c + dc
                if 0 <= rr < n and 0 <= cc < n and not self.yur[rr, cc] and not dis[rr, cc]:
                    dis[rr, cc] = True
                    q.append((rr, cc))
        self.dis = dis

    def takim(self, r, c):
        return "mavi" if self.Z[r, c] < 0 else "kirmizi"

    # ------------------------------------------------------------------ yardımcılar
    def blok_hucre(self, x, z):
        return self.g.yari - (x - self.g.ox) - 1, z + self.g.yari

    def icinde(self, r, c):
        return 0 <= r < self.n and 0 <= c < self.n and self.bolge[r, c]

    def koy(self, r, c, y, ad, ez=False, yaprak=False):
        """Süs bloğu (yalnız yürünmez sütuna, bölge içine, y ≤ UST). Yaprak kenar sütununa konmaz."""
        if not self.icinde(r, c) or self.yur[r, c] or not 0 <= y <= UST:
            return False
        if yaprak and self.dY[r, c] < 1.9:
            return False
        if not ez and self.V[r, c, y] != self.HAVA:
            return False
        self.V[r, c, y] = self.pal(ad)
        if y > self.tepe[r, c]:
            self.tepe[r, c] = y
        return True

    def rnd(self, *a):
        return float(ozet(self.t, *a))

    def say(self, ad):
        self.parca_say[ad] = self.parca_say.get(ad, 0) + 1

    def yer(self, r, c):
        """Arazinin (ağaç, kaya, süs hariç) üst bloğunun y'si: parçalar buna oturur, başka bir parçanın tepesine değil."""
        return int(self.arazi_tepe[r, c])

    def ust_kati(self, r, c):
        """Sütunun en üstteki dolu bloğunun y'si."""
        col = self.V[r, c]
        nz = np.nonzero(col)[0]
        return int(nz[-1]) if len(nz) else -1

    # ------------------------------------------------------------------ 1. yükseklik alanı
    def arazi(self):
        b = self.bolge & ~self.yur
        X, Z = self.X, self.Zm              # ayna: duvar boyları iki takım için aynı (görüş adaleti); malzeme ve süs aynasız
        n1 = fbm(X, Z, 7, 3, self.t + 1)
        n2 = fbm(X, Z, 26, 4, self.t + 2)
        n3 = fbm(X, Z, 11, 2, self.t + 3)
        d = self.dY
        jit = np.floor(ozet(self.t, 7, X, Z) * 3) - 1                                       # sütun başına −1..+1
        kenar = self.taban + KENAR_EN_AZ + ((n1 > 0.3) & (jit > 0))                         # dik yüz: +3, seyrek +4
        yuksel = np.clip((d - 1.5) * 0.45, 0, 1.6) * (0.5 + 0.5 * (n2 * 0.5 + 0.5))        # içe doğru hafif yükseliş
        tepe_ic = np.maximum(0, 1.6 * n2 + 0.8 * n1) * np.clip((d - 5) / 5, 0, 1)            # yalnız derin içte alçak tepe
        h = np.minimum(kenar + yuksel + tepe_ic, self.taban + KENAR_EN_AZ + 3)              # yola göre en çok +6
        # vadi yamacı: yalnız dış bölgede, yoldan 8 bloktan sonra yavaşça yükselir (koridor kenarı alçak kalır)
        h = h + np.where(self.dis, np.clip((d - 8) / 9.0, 0, 1) * (3.0 + 2.0 * (n2 * 0.5 + 0.5)), 0)
        # dağ kuşağı (Ar-Ge 21 görsel cila): harita karesinin son KUSAK_GENIS sütununda arazi tavana doğru yükselir; oyun
        # kamerasından ve göz hizasından görünen kenar boşluk (Vadi boyutu boşluk dünyası) yerine sırt olur. Yoldan uzakta
        # (d ≥ 7) başlar: koridor kenarı alçak kalır.
        e = np.minimum(np.minimum(self.R, self.n - 1 - self.R), np.minimum(self.C, self.n - 1 - self.C)).astype(float)
        e = e + 2.5 * fbm(X, Z, 9, 2, self.t + 11)                                         # sırt çizgisi düz değil
        kusak = np.clip((KUSAK_GENIS - e) / KUSAK_GENIS, 0, 1) ** 1.4 * np.clip((d - 6) / 7.0, 0, 1)
        h = h + np.where(self.dis, kusak * (KUSAK_YUKSEK + 3.0 * n1), 0)
        # teraslar: gürültüye göre 2'li basamağa yuvarla (cetvel düzlüğü yerine kırık sırtlar)
        teras = n3 > 0.05
        h = np.where(teras & (d > 4.0), np.floor(h / 2) * 2 + (n3 > 0.4), np.round(h))
        ust_sinir = UST - AGAC_PAYI
        h = np.clip(h, self.taban + KENAR_EN_AZ, ust_sinir).astype(int)
        h = np.where(d < 1.9, np.maximum(h, self.taban + KENAR_EN_AZ), h)
        # Ön sıra (yola komşu ya da çapraz komşu sütun): 1,5 / 2 / 3 blok karışık; kademe kenar boyunca birkaç blokluk
        # parçalar hâlinde değişir. 1,5 = tam blok + alt levha: zıplayarak (1,25) çıkılamaz. Hemen arkasındaki sıra (omurga)
        # en az KENAR_EN_AZ (3) blok: görüş duvarı kuralı (Ar-Ge 21 §10.3 B) ön sıra alçakken de korunur. Omurgası olmayan
        # ince duvarda (kalınlık ≤ 2) ön sıranın kendisi 3 bloktur.
        on = ~self.yur & (d < 1.5)
        omurga = ~self.yur & (d >= 1.5)
        kom = np.zeros_like(omurga)
        n = self.n
        for dr in (-1, 0, 1):
            for dc in (-1, 0, 1):
                kom[max(0, dr):n + min(0, dr), max(0, dc):n + min(0, dc)] |= omurga[max(0, -dr):n + min(0, -dr),
                                                                                  max(0, -dc):n + min(0, -dc)]
        nk = fbm(X, Z, 5, 2, self.t + 9)
        kademe = np.where(nk < ON_SIRA_ESIK[0], 1, np.where(nk < ON_SIRA_ESIK[1], 2, 3))
        # üs suru: mazgallı (2 / 3 dönüşümlü), levhalı 1,5 kademe yok
        self.us_on = on & (self.dUs < 1.5)
        kademe = np.where(self.us_on, np.where((X + Z) % 2 == 0, 3, 2), kademe)
        kademe = np.where(kom, kademe, 3)
        h = np.where(on, self.taban + kademe, h)
        self.levha_ust = b & on & (kademe == 1)          # üstüne alt levha gelen sütunlar (1,5 blok)
        self.on_sira = b & on
        self.tepe = np.where(b, h, self.tepe)
        self.arazi_tepe = self.tepe.copy()
        Z = self.Z
        self.n_yosun = fbm(X, Z, 9, 3, self.t + 4)
        self.n_toprak = fbm(X, Z, 13, 3, self.t + 5)
        self.n_bant = fbm(X, Z, 17, 3, self.t + 6)
        self.n_damar = fbm(X, Z, 3.5, 2, self.t + 8)

    def kayac(self, r, c, y):
        x, z = int(self.X[r, c]), int(self.Z[r, c])
        dam = self.n_damar[r, c]
        if dam > 0.35 and self.rnd(18, x, y, z) < 0.75:
            return "mossy_cobblestone" if self.rnd(19, x, y, z) < 0.5 else "cobblestone"   # kaba, yosunlu damar
        if dam < -0.45 and self.rnd(18, x, y, z) < 0.7:
            return "andesite" if self.rnd(19, x, y, z) < 0.6 else "polished_andesite"     # açık renkli kaya damarı
        kay = 1 if self.rnd(17, x, z) < 0.3 else 0
        bant = int(math.floor((y + kay + 3.2 * self.n_bant[r, c] + 0.15 * x) / 2.0))
        tur = secim(self.rnd(1, bant), KAYAC_BANTLARI)
        if tur.startswith("deepslate") or tur == "cobbled_deepslate":
            if y > ZEMIN + 3:
                tur = "stone"
        m = secim(self.rnd(2, x, y, z), KAYAC_DEGISKE[tur])
        k = self.rnd(3, x, y, z)
        if k < 0.014 and m in CEVHER:
            return CEVHER[m]
        if k > 0.997:
            return "raw_iron_block"
        return m

    def arazi_boya(self):
        """Yürünmez sütunları yeniden doldur: kayaç bantları, dipte taş örgü / yosunlu moloz, tepede toprak dudak ve bitki örtüsü."""
        P = self.pal
        for r, c in zip(*np.nonzero(self.bolge & ~self.yur)):
            T = int(self.tepe[r, c])
            x, z = int(self.X[r, c]), int(self.Z[r, c])
            col = np.zeros(UST + 1, np.int32)
            # komşu yürünür zemin (dip örgüsü için) ve en alçak komşu sütun tepesi (yüz yüksekliği)
            walk = -1
            kor = False
            kom_min = T
            for dr, dc in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                rr, cc = r + dr, c + dc
                if 0 <= rr < self.n and 0 <= cc < self.n:
                    if self.yur[rr, cc]:
                        walk = max(walk, int(self.ust[rr, cc]))
                        kor |= self.tur[rr, cc] in (HP.KORIDOR, HP.US)
                        kom_min = min(kom_min, int(self.ust[rr, cc]))
                    else:
                        kom_min = min(kom_min, int(self.tepe[rr, cc]))
            kor_yakin = kor or self.dKor[r, c] < 2.5
            dik = T - kom_min >= 3
            # toprak dudağı: sütun başına 0-1 blok (2 yalnız yumuşak tepede); her basamakta aynı şerit olmasın
            ku = self.rnd(15, x, z)
            basamak = 0 < T - kom_min <= 2 and walk < 0          # iç teras basamağı: üstü örtü, yüzü kaya
            toprak = 0 if (dik and self.n_toprak[r, c] < -0.25) or ku < 0.35 or (basamak and ku < 0.8) else                 (2 if self.n_toprak[r, c] > 0.5 and not dik else 1)
            yosun_boy = 0 if self.n_yosun[r, c] < 0.15 else int(1 + 3 * self.rnd(16, x, z) * (self.n_yosun[r, c] + 0.2))
            if walk >= 0:                              # yola bakan alçak yüz: 1 toprak, en çok 1 yosun (altı taş örgü / kaya kalsın)
                toprak, yosun_boy = min(toprak, 1), min(yosun_boy, 1)
                toprak = 0                             # alçak yüzde toprak şeridi yok: taşın üstünde doğrudan çimen
                if kor and self.n_yosun[r, c] < 0.1:
                    yosun_boy = 0                      # örülmüş set: tepeye kadar taş
            alcak = bool(self.on_sira[r, c]) and T - self.taban[r, c] <= 2      # 1,5 ya da 2 blokluk ön sıra
            if alcak:
                toprak = yosun_boy = 0
            tb = int(self.taban[r, c])
            sur = self.dUs[r, c] < 2.9                     # üs suru: iki sıra kalın örme duvar
            tk = TAKIM[self.takim(r, c)]
            ck = CUKUR_KAYA.get(self.cukur_ad[r, c])
            ck_olasilik = float(np.clip(1.5 - self.dCukur[r, c] / 4.0, 0, 1)) if ck else 0.0
            for y in range(0, T + 1):
                if sur and y > tb - 1:
                    if self.us_on[r, c] and y == tb + 2:
                        ad = tk["ana"] if (x + z) % 4 else "chiseled_stone_bricks"   # takım kuşağı
                    else:
                        ad = secim(self.rnd(13, x, y, z), US_ORGU)
                    col[y] = P(ad)
                    continue
                if y == T and self.levha_ust[r, c]:
                    ad = secim(self.rnd(13, x, y, z), ORGU) if kor_yakin else secim(self.rnd(13, x, y, z), ON_SIRA_KAYA)
                elif y == T and alcak and not kor_yakin and self.n_yosun[r, c] < -0.1:
                    ad = secim(self.rnd(13, x, y, z), ON_SIRA_KAYA)            # çıplak kaya set (çimensiz)
                elif alcak and y > self.taban[r, c] and y < T:
                    ad = secim(self.rnd(13, x, y, z), ORGU) if kor_yakin else secim(self.rnd(13, x, y, z), ON_SIRA_KAYA)
                elif y == T:
                    if kor and walk >= 0 and T <= walk + 4 and self.n_yosun[r, c] < 0.1:
                        ad = secim(self.rnd(13, x, y, z), ORGU)          # koridor seti: tepesi de taş örgü (örülmüş alçak duvar)
                    elif dik and self.n_toprak[r, c] < -0.25:
                        ad = "mossy_cobblestone" if self.n_yosun[r, c] > 0 else "stone"
                    else:
                        ad = secim(self.rnd(10, x, z) * 0.6 + 0.4 * (self.n_toprak[r, c] * 0.5 + 0.5), TEPE_TOPRAK)
                        if self.n_yosun[r, c] > 0.45:
                            ad = "moss_block"
                elif y >= T - toprak:
                    ad = "dirt" if self.rnd(11, x, y, z) > 0.25 else "coarse_dirt"
                elif y >= T - toprak - yosun_boy:
                    ad = "moss_block" if self.rnd(12, x, y, z) < 0.55 else "mossy_cobblestone"     # tepeden sarkan yosun (sütun başına boy)
                elif walk >= 0 and y <= walk + 2 and y > walk - 1:
                    if kor:
                        ad = secim(self.rnd(13, x, y, z), ORGU)                                   # koridor duvarı dibinde taş örgü
                    else:
                        ad = "mossy_cobblestone" if self.rnd(14, x, y, z) < 0.45 else self.kayac(r, c, y)
                else:
                    ad = self.kayac(r, c, y)
                if ck and ad in ck and self.rnd(9, x, y, z) < ck_olasilik:
                    ad = ck[ad]
                col[y] = P(ad)
            if self.levha_ust[r, c] and T + 1 <= UST:
                col[T + 1] = P(ON_SIRA_LEVHA.get(self.pal.ad(int(col[T])), "cobblestone_slab") + "[type=bottom]")
            self.V[r, c] = col

    # ------------------------------------------------------------------ 2. zemin paleti (yürünür)
    def zemin_boya(self):
        P = self.pal
        g = self.g
        X, Z = self.X, self.Z
        nk = fbm(X, Z, 14, 2, self.t + 20)
        ny = fbm(X, Z, 6, 2, self.t + 21)
        nkiyi = fbm(X, Z, 5, 2, self.t + 22)
        nkamp = fbm(X, Z, 4.5, 2, self.t + 23)
        nsu = fbm(X, self.Zm, 6, 2, self.t + 26)            # nehir camı öbekleri (aynalı)
        for r, c in zip(*np.nonzero(self.bolge & self.yur)):
            if (r, c) in g.gecit_cam:
                continue
            t = self.tur[r, c]
            y = int(self.ust[r, c])
            x, z = int(X[r, c]), int(Z[r, c])
            k = self.rnd(20, x, z)
            dd = self.dD[r, c]
            if t == HP.SU:
                # nehir: cam ve altındaki su aynen; taban malzemesi, deniz çayırı ve ışıldayan deniz turşusu
                taban = y - GK.SU_DERINLIK - 1
                self.V[r, c, taban] = P(secim(self.rnd(21, x, z), NEHIR_TABANI))
                su = y - GK.SU_DERINLIK
                kk = self.rnd(22, x, z)
                if kk < 0.035:
                    self.V[r, c, su] = P("sea_pickle[pickles=%d,waterlogged=true]" % (1 + int(self.rnd(23, x, z) * 4)))
                    self.isik_say["deniz turşusu"] = self.isik_say.get("deniz turşusu", 0) + 1
                elif kk < 0.16:
                    self.V[r, c, su] = P("seagrass")
                if NEHIR_RENKLI and self.V[r, c, y] == P("glass"):
                    # yürünen cam: öbek öbek açık mavi renkli cam (motor ve denetçi her camı nehir sayar; Yengecler.nehirMi
                    # IMPERMEABLE etiketine bakar). Desen z ↔ −1−z aynalı (denetçi kural 4 yüzey bloğunu karşılaştırır).
                    if nsu[r, c] + 0.25 * (self.rnd(26, x, min(z, -1 - z)) - 0.5) < NEHIR_RENKLI:
                        self.V[r, c, y] = P("light_blue_stained_glass")
                continue
            if g.p.cali[r, c] and not g.levha[r, c]:
                # çalı: yalnız planın çalı hücreleri; uzun çimen ile iri eğrelti karışık (ikisi de Cali.caliBlok)
                if self.V[r, c, y + 1] == P(GK.B["cali_alt"]) and self.rnd(24, x, z) < 0.22:
                    self.V[r, c, y + 1] = P("large_fern[half=lower]")
                    self.V[r, c, y + 2] = P("large_fern[half=upper]")
                self.V[r, c, y] = P("grass_block" if self.rnd(25, x, z) < 0.8 else "moss_block")
                continue
            isaret = g.isaret.get((r, c))
            kiyi = (self.dSu[r, c] < 3.2 + 1.2 * nkiyi[r, c]) and t != HP.CUKUR
            if isaret == "isaret_ray" and not RAY_DEKOR:
                isaret = None                         # ray dekoru kapalı: sıradan koridor zemini
            if isaret == "isaret_ray":
                ad = "gravel"                         # ray yatağı (ray ve traversler ray_dose'de)
            elif isaret == "isaret_hiz":
                # hız yolu: düz cilalı döşeme, iki kenarında bakır şerit (yolun sınırı okunur)
                ad = "polished_andesite"              # hız yolu: tek tip cilalı şerit (bakır kenar kaldırıldı: dağınık duruyordu)
            elif isaret == "isaret_firlatici":
                ad = None                             # fırlatıcı yuvası: isaretler()'de
                continue
            elif isaret is not None and isaret.startswith("isaret_"):
                continue                              # bilinmeyen yuva işareti: gri kutudaki gibi kalır
            elif t == HP.KORIDOR:
                if dd < 1.5:
                    ad = secim(k, KORIDOR_KENAR)
                elif dd < 2.6 + 0.8 * ny[r, c]:
                    ad = secim(k, KORIDOR_HAM if k < 0.5 else KORIDOR_KENAR)
                elif nk[r, c] > -0.3:
                    ad = secim(k, KORIDOR_DOSELI)
                else:
                    ad = secim(k, KORIDOR_HAM)
                if self.dSu[r, c] < 1.6 + 0.9 * nkiyi[r, c]:
                    ad = secim(self.rnd(26, x, z), [("gravel", 40), ("sand", 25), ("clay", 15), ("andesite", 20)])
            elif t == HP.KAMP:
                kn = int(self.kamp_no[r, c])
                kk_ = min(0.999, max(0.0, 0.5 + 0.85 * nkamp[r, c]) * 0.72 + 0.28 * k)      # öbekli: dama tahtası olmasın
                ad = secim(kk_, KAMP_ZEMINLERI.get(self.kamplar[kn]["tur"], KAMP_ZEMIN)) if kn >= 0 else secim(k, KAMP_ZEMIN)
            elif t == HP.CUKUR:
                ca = self.cukur_ad[r, c]
                ad = secim(k, CUKUR_ZEMINLERI.get(ca, CUKUR_ZEMIN))
                if ca in self._tanim.get("cukurlar", {}):
                    cm = self._tanim["cukurlar"][ca]
                    dc_ = math.hypot(x + 0.5 - cm["x"], z + 0.5 - cm["z"])
                    halka = {"ejder": "gilded_blackstone", "baron": "chiseled_deepslate", "gozcu": "waxed_oxidized_cut_copper"}.get(ca)
                    if halka and (dc_ < 1.2 or abs(dc_ - 4.5) < 0.5):
                        ad = "raw_iron_block" if ca == "baron" and dc_ < 1.2 else halka   # demir blok çok parlaktı (maç içi bakış)
                if dd < 1.5 and k < 0.4 and ca == "baron":
                    ad = "mossy_cobblestone"
            elif t == HP.US:
                tkm = self.takim(r, c)
                nx, nz = self.nexus[tkm]
                dn = math.hypot(x + 0.5 - nx, z + 0.5 - nz)
                aci = math.atan2(z + 0.5 - nz, x + 0.5 - nx) / (math.pi / 4)
                if dd < 1.5:
                    ad = secim(k, US_KENAR)
                elif abs(dn - 6.5) < 0.6:
                    ad = TAKIM[tkm]["ana"]
                elif min(abs(dn - q) for q in (13, 20, 27, 34)) < 0.55:
                    ad = "polished_deepslate"
                elif dn > 7.2 and abs(aci - round(aci)) * (math.pi / 4) * dn < 0.6:
                    ad = "polished_andesite"
                else:
                    ad = secim(k, US_ZEMIN)
            else:
                ad = secim(k, YOL_KENAR if dd < 1.5 + 0.7 * ny[r, c] else YOL_ORTA)
                if kiyi:
                    ad = secim(self.rnd(26, x, z), KIYI)
            if g.levha[r, c]:
                # rampa basamağı: alt levha kalır, malzemesi zemine uyar; altındaki blok zemin malzemesi
                lev = LEVHA_MALZEME.get(ad, LEVHA_VARSAYILAN.get(t, "mud_brick_slab"))
                if t == HP.KORIDOR:
                    lev, ad = "stone_brick_slab", "stone_bricks"      # koridor rampası: tek tip basamak
                self.V[r, c, y + 1] = P(lev + "[type=bottom]")
                if ad in ("sand", "gravel", "clay"):
                    ad = "coarse_dirt"
            self.V[r, c, y] = P(ad)
            self.V[r, c, y - 1] = P("dirt" if t in (HP.YOL, HP.KAMP) else "stone")
            if t == HP.US and dd < 1.5:
                continue                                  # sur dibi: taş, ot yok
            # duvar dibinde kısa ot / çiçek (geçilir; çalının 2 blok yakınında değil, levhada değil)
            if (not g.levha[r, c] and dd < 1.5 and self.dCali[r, c] > 2.5 and t in (HP.YOL, HP.KORIDOR, HP.KAMP)
                    and ad in ("grass_block", "moss_block", "coarse_dirt", "podzol", "rooted_dirt", "dirt")):
                kb = self.rnd(27, x, z)
                if kb < 0.30:
                    if ad != "grass_block":
                        self.V[r, c, y] = P("grass_block")
                    self.V[r, c, y + 1] = P(secim(kb / 0.30, [("short_grass", 70), ("fern", 16), (TAKIM[self.takim(r, c)]["cicek"], 5),
                                                              ("azure_bluet", 5), ("brown_mushroom", 4)]))

    # ------------------------------------------------------------------ 3. ray hattı, yuva işaretleri, kule kaidesi
    def ray_dose(self):
        """Ray yuvası (işlevi Faz 5): koridor kenarındaki işaret hücrelerine dekor ray + ahşap travers."""
        g, P = self.g, self.pal
        if not RAY_DEKOR:
            return
        hucre = {rc for rc, a in g.isaret.items() if a == "isaret_ray" and self.icinde(*rc) and not g.p.cali[rc]}
        # köşegen adımları 4-komşu yap (ray köşegen bağlanmaz): ara hücre yürünür ve levhasızsa eklenir
        ek = set()
        for r, c in hucre:
            for dr, dc in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
                if (r + dr, c + dc) in hucre and (r + dr, c) not in hucre and (r, c + dc) not in hucre:
                    for q in ((r + dr, c), (r, c + dc)):
                        if self.yur[q] and not g.levha[q] and self.ust[q] == self.ust[r, c] and not g.p.cali[q]:
                            ek.add(q)
                            break
        hucre |= ek
        for r, c in sorted(hucre):
            y = int(self.ust[r, c])
            if g.levha[r, c] or g.p.cali[r, c]:
                continue
            kom = {}
            for ad, (dr, dc) in (("north", (0, -1)), ("south", (0, 1)), ("east", (-1, 0)), ("west", (1, 0))):
                if (r + dr, c + dc) in hucre:   # dünya: north = −z (c−1), east = +x (r−1)
                    kom[ad] = int(self.ust[r + dr, c + dc]) - y
            yon = sorted(kom)
            sekil = "north_south"
            if len(yon) >= 2:
                a, b = yon[0], yon[1]
                if {a, b} == {"north", "south"}:
                    sekil = "north_south"
                elif {a, b} == {"east", "west"}:
                    sekil = "east_west"
                else:
                    ns = "north" if "north" in (a, b) else "south"
                    ew = "east" if "east" in (a, b) else "west"
                    sekil = ns + "_" + ew
            elif len(yon) == 1:
                sekil = "north_south" if yon[0] in ("north", "south") else "east_west"
            for ad, fark in kom.items():
                if fark == 1:
                    sekil = "ascending_" + ad
            eksen = "x" if sekil in ("north_south", "ascending_north", "ascending_south") else "z"
            x, z = int(self.X[r, c]), int(self.Z[r, c])
            travers = (x + z) % 2 == 0
            self.V[r, c, y] = P("gravel")
            if travers and sekil in ("north_south", "east_west"):
                self.V[r, c, y] = P("stripped_dark_oak_log[axis=%s]" % eksen)
            self.V[r, c, y + 1] = P("rail[shape=%s]" % sekil)
        if hucre:
            self.say("ray hattı (%d blok)" % len(hucre))

    def isaretler(self):
        """Yuva işaretlerinin sanat karşılığı (zemine gömülü, aynı yükseklikte)."""
        g, P = self.g, self.pal
        for y in g.p.yuvalar:
            if y["tur"] != "firlatici":
                continue
            x, z = g.nokta(y["u"], y["v"])
            r0, c0 = self.blok_hucre(int(math.floor(x)), int(math.floor(z)))
            if not self.icinde(r0, c0):
                continue
            for dr in range(-3, 4):
                for dc in range(-3, 4):
                    r, c = r0 + dr, c0 + dc
                    if not self.icinde(r, c) or not self.yur[r, c] or g.levha[r, c] or g.p.cali[r, c]:
                        continue
                    d = math.hypot(dr, dc)
                    yy = int(self.ust[r, c])
                    if d < 0.7:
                        self.V[r, c, yy] = P("lodestone")
                    elif d < 1.8:
                        self.V[r, c, yy] = P("polished_blackstone" if (dr + dc) % 2 else "chiseled_polished_blackstone")
                    elif d < 2.6:
                        self.V[r, c, yy] = P("polished_blackstone_bricks" if self.rnd(30, r, c) < 0.7
                                             else "cracked_polished_blackstone_bricks")
            self.say("fırlatıcı yuvası (zemin)")
        # diğer yuva işaretleri: işaretli her hücre, türünün en yakın merkezine göre desenlenir (yükseklik aynı, tam blok)
        merkez = {"isaret_gozetleme": [(g.nokta(u, v), "notr") for u, v in g.p.gozetleme]}
        for y in g.p.yuvalar:
            anahtar = GK.YUVA_ISARET.get(y["tur"], ("isaret_parali", 2))[0]
            merkez.setdefault(anahtar, []).append((g.nokta(y["u"], y["v"]), y.get("takim", "notr")))
        for tkm in ("mavi", "kirmizi"):
            merkez["isaret_" + tkm] = [(self.nexus[tkm], "nexus"), (self.cesme[tkm], "cesme")]
        sayac = {}
        for (r, c), anahtar in sorted(g.isaret.items()):
            if anahtar not in merkez or not self.icinde(r, c) or not self.yur[r, c] or self.tur[r, c] == HP.SU:
                continue
            if g.levha[r, c] or g.p.cali[r, c] or (r, c) in g.gecit_cam:
                continue
            x, z = self.X[r, c] + 0.5, self.Z[r, c] + 0.5
            (mx, mz), ek = min(merkez[anahtar], key=lambda m: math.hypot(x - m[0][0], z - m[0][1]))
            d = math.hypot(x - mx, z - mz)
            dama = (int(self.X[r, c]) + int(self.Z[r, c])) % 2 == 0
            eksen = abs(x - mx) < 0.6 or abs(z - mz) < 0.6
            k = self.rnd(32, r, c)
            if anahtar == "isaret_gozetleme":
                ad = "waxed_oxidized_chiseled_copper" if d < 0.9 else (("polished_tuff" if dama else "chiseled_tuff") if d < 1.9
                                                                       else "tuff_bricks")
            elif anahtar == "isaret_parali":
                ad = "raw_gold_block" if d < 0.9 else ("polished_blackstone" if d < 1.9 else
                                                       ("gilded_blackstone" if k < 0.3 else "polished_blackstone_bricks"))
            elif anahtar == "isaret_sifa":
                ad = "sea_lantern" if d < 0.9 or (eksen and 2.2 < d < 3.0) else (
                    "prismarine_bricks" if d < 2.0 else ("dark_prismarine" if d < 2.9 else "prismarine"))
            elif anahtar == "isaret_isinlayici":
                ad = "amethyst_block" if d < 0.9 else (("crying_obsidian" if dama else "obsidian") if d < 1.9 else
                                                       ("obsidian" if k < 0.5 else "polished_blackstone"))
            elif anahtar in ("isaret_mavi", "isaret_kirmizi"):
                tk = TAKIM[anahtar[7:]]
                if ek == "nexus":
                    ad = tk["vurgu"] if d < 1.0 else ("chiseled_stone_bricks" if d < 2.0 else tk["ana"])
                else:
                    ad = "waxed_copper_bulb[lit=true]" if d < 0.9 else (tk["acik"] if d < 1.9 else
                                                                        ("polished_andesite" if d < 2.9 else tk["ana"]))
            else:
                continue
            self.V[r, c, int(self.ust[r, c])] = P(ad)
            sayac[anahtar] = sayac.get(anahtar, 0) + 1
        for a, nn in sorted(sayac.items()):
            self.say("%s zemini (%d blok)" % (a[7:], nn))

    def kule_kaidesi(self):
        """Kule yeri: zemine gömülü kaide (koyu kayrak halka, demir göbek, dört kol). Kule varlığı ortada; yürünür yüzey
        yüksekliği değişmez, bu yüzden harita.json → yapiBloklari false kalır (kaide yıkılınca kalıntı denetimi yok)."""
        P = self.pal
        for yap in self._tanim["yapilar"]:
            r0, c0 = self.blok_hucre(int(math.floor(yap["x"])), int(math.floor(yap["z"])))
            if not self.icinde(r0, c0):
                continue
            R = 4.6 if yap["tur"] in ("dis", "ic", "inhibKule", "nexusKule") else 3.6
            for dr in range(-5, 6):
                for dc in range(-5, 6):
                    r, c = r0 + dr, c0 + dc
                    if not self.icinde(r, c) or not self.yur[r, c] or self.g.levha[r, c] or self.g.p.cali[r, c]:
                        continue
                    if self.g.isaret.get((r, c)) is not None:
                        continue
                    d = math.hypot(dr + 0.0, dc + 0.0)
                    y = int(self.ust[r, c])
                    if d > R:
                        continue
                    if d < 0.5:
                        ad = "iron_block"
                    elif d <= 1.5:
                        ad = "chiseled_stone_bricks"
                    elif d <= 2.5:
                        ad = "polished_andesite"
                    elif d <= R - 1.0:
                        ad = "deepslate_tiles" if self.rnd(31, r, c) < 0.85 else "cracked_deepslate_tiles"
                    else:
                        ad = "polished_deepslate"
                    self.V[r, c, y] = P(ad)
            self.say("kule kaidesi (%s)" % yap["tur"])

    def _yapi_koy(self, x, z, y, ad):
        """Yapı bloğu (yürünür sütunun üstüne de konur); zeminin içine girmez."""
        r, c = self.blok_hucre(x, z)
        if not self.icinde(r, c) or not 0 <= y <= UST or y <= int(self.ust[r, c]):
            return False
        self.V[r, c, y] = self.pal(ad)
        return True

    def _yapi_temizle(self, cx, cz, R):
        """Model izindeki sütunlarda zeminin üstünü boşalt (ot, çiçek, levha üstü süs) ve izi kaydet."""
        for dx in range(-int(R) - 1, int(R) + 2):
            for dz in range(-int(R) - 1, int(R) + 2):
                if math.hypot(dx, dz) > R:
                    continue                                 # yalnız modelin bastığı sütunlar (yanındaki çalıya dokunma)
                r, c = self.blok_hucre(cx + dx, cz + dz)
                if not self.icinde(r, c) or not self.yur[r, c]:
                    continue
                if self.g.p.cali[r, c]:
                    self.cali_kaybi = getattr(self, "cali_kaybi", 0) + 1
                y = int(self.ust[r, c])
                self.V[r, c, y + 1:] = self.HAVA
                if self.g.levha[r, c]:                       # rampa basamağı modelin altında kalıyorsa tam blok
                    self.V[r, c, y + 1] = self.V[r, c, y]

    def yapilar_kur(self):
        """Kule, inhibitör ve nexus blok modelleri. Motor yıkılan yapının bloklarını ortadaki sütundan başlayıp 6 yönde
        değen bloklar olarak bulur (yarıçap YAPI_YARICAP, zeminin üstü): model tek parça, duvara değmez, afişleri gövdeye bitişik."""
        P = self.pal
        ORGU_K = [("stone_bricks", 70), ("cracked_stone_bricks", 14), ("mossy_stone_bricks", 8), ("polished_andesite", 8)]
        self.yapi_merkez = []
        for yap in self._tanim["yapilar"]:
            cx, cz = int(math.floor(yap["x"])), int(math.floor(yap["z"]))
            r0, c0 = self.blok_hucre(cx, cz)
            if not self.icinde(r0, c0):
                continue
            tur = yap["tur"]
            tk = TAKIM[yap["takim"]]
            y0 = int(self.ust[r0, c0]) + 1
            buyuk = tur in ("dis", "ic")
            R = 1.5                                      # model tabanı 3×3
            self.yapi_merkez.append((cx, cz, YAPI_YARICAP[tur]))
            if self.dD[r0, c0] < (2.3 if tur != "inhibitor" else R) + 1.5:
                print("  UYARI: %s %s (%d,%d) duvara %.1f blok: model duvara değebilir" % (yap["takim"], tur, cx, cz, self.dD[r0, c0]))
            self._yapi_temizle(cx, cz, R)

            def kat(dy, yaricap, ad, ic=-1.0):
                for dx in range(-4, 5):
                    for dz in range(-4, 5):
                        d = math.hypot(dx, dz)
                        if ic < d <= yaricap:
                            a = ad(dx, dz) if callable(ad) else ad
                            if a:
                                self._yapi_koy(cx + dx, cz + dz, y0 + dy, a)
                                if dy == 0:                   # eğimli zeminde tabanı aşağı doğru doldur
                                    r, c = self.blok_hucre(cx + dx, cz + dz)
                                    for yy in range(int(self.ust[r, c]) + 1, y0):
                                        self._yapi_koy(cx + dx, cz + dz, yy, a)

            def orgu(dx, dz):
                return secim(self.rnd(95, cx + dx, cz + dz, dx * 7 + dz), ORGU_K)

            tepe_afis = "%s[rotation=%d]" % (tk["bayrak"], 0 if yap["takim"] == "mavi" else 8)
            if tur == "inhibitor":
                # alçak kaide + takım renginde kristal sütun, dört köşede fener (taban 3×3)
                kat(0, 1.5, lambda dx, dz: "polished_deepslate" if (dx or dz) else "deepslate_tiles")
                # kristal kalp (görsel cila): artı biçimli takım camı içinde deniz feneri; taban izi yine 3×3
                cam_i = "blue_stained_glass" if yap["takim"] == "mavi" else "red_stained_glass"
                kat(1, 1.0, lambda dx, dz: "chiseled_stone_bricks" if not (dx or dz) else tk["ana"])
                kat(2, 1.0, lambda dx, dz: "sea_lantern" if not (dx or dz) else cam_i)
                kat(3, 1.0, lambda dx, dz: "sea_lantern" if not (dx or dz) else cam_i)
                kat(4, 0.5, cam_i)
                kat(5, 0.5, "end_rod[facing=up]")
                for dx, dz in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
                    self._yapi_koy(cx + dx, cz + dz, y0 + 1, tk["fener"])
                self.say("yapı: inhibitör")
                continue
            # Kule: tabanı 3×3 (minyon rotası kule merkezinden 3,5 blok geçer; geniş taban ve yıkıntı bariyeri rotaya taşıyordu:
            # MinyonDengeTest'te alt koridorda 10 takılma). Afiş tepede (yan afiş sütunu da yıkıntı izine girer).
            # Gövde yukarıda açılır (Ar-Ge 21 görsel cila): zemin + 1 katı 3×3 kalır (yıkıntı bariyeri yalnız zemin ve bir üst
            # kattaki sütunlara konur: YapiYikimi.molozBirak), konsol halkası KULE_KONSOL katından başlar → minyon rotası değişmez.
            cam_t = "blue_stained_glass" if yap["takim"] == "mavi" else "red_stained_glass"

            def halka(dx, dz):                           # 5×5'in köşesiz dış halkası (12 sütun)
                return max(abs(dx), abs(dz)) == 2 and min(abs(dx), abs(dz)) <= 1

            def konsol(dx, dz):                          # ters basamak: alçak yarısı gövdeye bakar
                if not halka(dx, dz):
                    return None
                yon = ("west" if dx > 0 else "east") if abs(dx) == 2 else ("north" if dz > 0 else "south")
                return "stone_brick_stairs[facing=%s,half=top]" % yon

            def oda(pencere):
                def f(dx, dz):
                    if halka(dx, dz):
                        if pencere and (dx == 0 or dz == 0):
                            return cam_t                 # dört yanda takım renginde pencere
                        return orgu(dx, dz)
                    if pencere and (dx == 0) != (dz == 0) and max(abs(dx), abs(dz)) == 1:
                        return "sea_lantern"             # pencerenin arkası: cam takım renginde parlar (gece okunur)
                    return "stone_bricks" if max(abs(dx), abs(dz)) <= 1 else None
                return f

            def kusak(dx, dz):
                if halka(dx, dz):
                    return "polished_deepslate" if min(abs(dx), abs(dz)) == 1 else tk["ana"]
                return "stone_bricks" if max(abs(dx), abs(dz)) <= 1 else None

            def mazgal(dx, dz):                          # taç: halkada diş / alt levha dönüşümlü, ortada ışık
                if halka(dx, dz):
                    return "deepslate_bricks" if min(abs(dx), abs(dz)) == 1 else "polished_deepslate_slab"
                if dx == 0 and dz == 0:
                    return "sea_lantern"
                return "polished_deepslate" if max(abs(dx), abs(dz)) <= 1 else None

            def saft(dx, dz):                            # 3×3 gövde: köşeler koyu pilaster
                return "polished_deepslate" if dx and dz else orgu(dx, dz)

            kat(0, 1.5, lambda dx, dz: "polished_deepslate" if dx and dz else "deepslate_bricks")
            k0 = KULE_KONSOL[tur]
            # Rampadaki kulede halkanın altı yerden yüksek olabilir: halkanın her sütununda yürünen yüzeyden en az KONSOL_BOSLUK
            # blok boşluk (levha basamağı yarım blok yükseltir). MinyonDengeTest (orta inhibitör kulesi, üs rampası): halka 1,5-2
            # blok boşlukta kalınca 12 takılma.
            for dx in range(-2, 3):
                for dz in range(-2, 3):
                    if not halka(dx, dz):
                        continue
                    rr, cc = self.blok_hucre(cx + dx, cz + dz)
                    if self.icinde(rr, cc) and self.yur[rr, cc]:
                        yuz = int(self.ust[rr, cc]) + 1 + (1 if self.g.levha[rr, cc] else 0)
                        k0 = max(k0, yuz + KONSOL_BOSLUK - y0)
            for dy in range(1, k0):
                kat(dy, 1.5, (lambda dx, dz: "polished_deepslate" if dx and dz else tk["ana"]) if dy == k0 - 1 else saft)
            kat(k0, 2.3, lambda dx, dz: konsol(dx, dz) or ("stone_bricks" if max(abs(dx), abs(dz)) <= 1 else None))
            kat(k0 + 1, 2.3, oda(True))
            if buyuk:
                kat(k0 + 2, 2.3, oda(False))
            ust = k0 + (3 if buyuk else 2)
            kat(ust, 2.3, kusak)
            kat(ust + 1, 2.3, mazgal)
            for dx, dz in ((2, 1), (-2, -1), (1, -2), (-1, 2)):   # dört dişte takım feneri (fırıldak düzeni)
                self._yapi_koy(cx + dx, cz + dz, y0 + ust + 2, tk["fener"])
            kat(ust + 2, 0.5, cam_t)                     # takım kristali (altındaki deniz feneri aydınlatır)
            if buyuk:
                kat(ust + 3, 0.5, cam_t)
            kat(ust + (4 if buyuk else 3), 0.5, tepe_afis)
            self.say("yapı: kule (%s)" % tur)
        # nexus: basamaklı kaide + takım renginde kristal (bariyer halkasının içinde; oyuncu giremez)
        for tkm in ("mavi", "kirmizi"):
            nx, nz = self.nexus[tkm]
            cx, cz = int(math.floor(nx)), int(math.floor(nz))
            r0, c0 = self.blok_hucre(cx, cz)
            if not self.icinde(r0, c0):
                continue
            tk = TAKIM[tkm]
            y0 = int(self.ust[r0, c0]) + 1
            cam = "blue_stained_glass" if tkm == "mavi" else "red_stained_glass"
            self.yapi_merkez.append((cx, cz, NEXUS_YARICAP))
            self._yapi_temizle(cx, cz, 5.3)

            def disk(dy, yaricap, ad, ic=-1.0):
                for dx in range(-6, 7):
                    for dz in range(-6, 7):
                        d = math.hypot(dx, dz)
                        if ic < d <= yaricap:
                            a = ad(dx, dz) if callable(ad) else ad
                            if a:
                                self._yapi_koy(cx + dx, cz + dz, y0 + dy, a)

            disk(0, 5.3, lambda dx, dz: "polished_deepslate" if math.hypot(dx, dz) > 4.3 else "stone_bricks")
            disk(1, 3.6, lambda dx, dz: tk["ana"] if math.hypot(dx, dz) > 2.8 else "deepslate_tiles")
            disk(2, 2.3, "polished_andesite")
            for dy, rad in ((3, 1.5), (4, 2.3), (5, 2.3), (6, 1.5), (7, 1.0), (8, 0.5)):
                disk(dy, rad, lambda dx, dz: "sea_lantern" if math.hypot(dx, dz) < 0.9 else cam)
            disk(9, 0.5, "end_rod[facing=up]")
            for dx, dz in ((4, 0), (-4, 0), (0, 4), (0, -4)):      # dört direk + fener (kaide halkasının üstünde)
                for dy in (1, 2):
                    self._yapi_koy(cx + dx, cz + dz, y0 + dy, "stone_brick_wall")
                self._yapi_koy(cx + dx, cz + dz, y0 + 3, tk["fener"])
            self.say("yapı: nexus")
        if getattr(self, "cali_kaybi", 0):
            print("  UYARI: yapı modellerinin altında kalan çalı hücresi: %d" % self.cali_kaybi)

    def yapi_izinde(self, x, z, pay=0.0):
        return any(math.hypot(x - cx, z - cz) <= R + pay for cx, cz, R in getattr(self, "yapi_merkez", ()))

    # ------------------------------------------------------------------ 4. parçalar
    def agac(self, r, c, tur, boy):
        """Parametrik ağaç; tacı yürünür sütuna ve kenar sütununa taşmaz."""
        y0 = self.yer(r, c) + 1
        boy = min(boy, UST - y0 - 1)
        if boy < 4:
            return False
        x, z = int(self.X[r, c]), int(self.Z[r, c])
        rng = np.random.default_rng(int(ozet(self.t, 40, x, z) * 2 ** 31))
        yaprak_cam = "spruce_leaves[persistent=true]"
        if tur == "cam":
            kutuk = "spruce_log[axis=y]"
            for y in range(y0, y0 + boy):
                self.koy(r, c, y, kutuk, ez=True)
            yr = 2.6 if boy >= 8 else 2.0
            for y in range(y0 + 2, y0 + boy + 1):
                f = (y - y0 - 2) / max(1, boy - 2)
                rad = yr * (1 - f) ** 0.85 + 0.6
                if (y - y0) % 2 == 1:
                    rad *= 0.72
                for dr in range(-3, 4):
                    for dc in range(-3, 4):
                        dd = math.hypot(dr, dc)
                        if (dr or dc) and dd <= rad + rng.uniform(-0.25, 0.25) and rng.random() > 0.08:
                            self.koy(r + dr, c + dc, y, yaprak_cam, yaprak=True)
            self.koy(r, c, y0 + boy, yaprak_cam, ez=True, yaprak=True)
            self.koy(r, c, y0 + boy + 1, yaprak_cam, yaprak=True)
        elif tur in ("mese", "kara_mese"):
            kalin = tur == "kara_mese"
            gov = "dark_oak_log" if kalin else "oak_log"
            yap = "dark_oak_leaves[persistent=true]" if kalin else "oak_leaves[persistent=true]"
            gboy = boy - 2
            ayak = [(0, 0), (1, 0), (0, 1), (1, 1)] if kalin else [(0, 0)]
            for dr, dc in ayak:
                for y in range(y0 - 1, y0 + gboy):
                    if self.icinde(r + dr, c + dc) and not self.yur[r + dr, c + dc]:
                        self.koy(r + dr, c + dc, y, gov + "[axis=y]", ez=y >= self.ust_kati(r + dr, c + dc))
            uclar = [(r, c, y0 + gboy)]
            for _ in range(2 + int(rng.random() * 2)):
                a = rng.uniform(0, 2 * math.pi)
                yb = y0 + int(gboy * rng.uniform(0.45, 0.8))
                ln = 2 + int(rng.random() * 2)
                er, ec = r, c
                for i in range(1, ln + 1):
                    er = r + int(round(math.cos(a) * i))
                    ec = c + int(round(math.sin(a) * i))
                    eksen = "x" if abs(math.cos(a)) > abs(math.sin(a)) else "z"
                    self.koy(er, ec, yb + i // 2, gov + "[axis=%s]" % eksen)
                uclar.append((er, ec, yb + ln // 2 + 1))
            for ur, uc, uy in uclar:
                rx = rng.uniform(2.0, 3.2) if kalin else rng.uniform(1.8, 2.7)
                ry = rng.uniform(1.4, 2.0)
                for dr in range(-4, 5):
                    for dc in range(-4, 5):
                        for dy in range(-2, 3):
                            q = (dr / rx) ** 2 + (dc / rx) ** 2 + (dy / ry) ** 2
                            if q < 1 + rng.uniform(-0.3, 0.15):
                                self.koy(ur + dr, uc + dc, uy + dy, yap, yaprak=True)
        elif tur == "hus":
            for y in range(y0, y0 + boy):
                self.koy(r, c, y, "birch_log[axis=y]", ez=True)
            for y in range(y0 + boy - 4, y0 + boy + 1):
                rad = 1.6 if y < y0 + boy - 1 else 1.0
                for dr in range(-2, 3):
                    for dc in range(-2, 3):
                        if (dr or dc or y >= y0 + boy) and math.hypot(dr, dc) <= rad + rng.uniform(-0.3, 0.3):
                            self.koy(r + dr, c + dc, y, "birch_leaves[persistent=true]", yaprak=True)
        elif tur == "kuru":
            gov = "stripped_spruce_log" if rng.random() < 0.6 else "spruce_log"
            for y in range(y0, y0 + boy):
                self.koy(r, c, y, gov + "[axis=y]", ez=True)
            for _ in range(2):
                a = rng.uniform(0, 2 * math.pi)
                yb = y0 + int(boy * rng.uniform(0.5, 0.85))
                for i in range(1, 3):
                    eksen = "x" if abs(math.cos(a)) > abs(math.sin(a)) else "z"
                    self.koy(r + int(round(math.cos(a) * i)), c + int(round(math.sin(a) * i)), yb + i - 1,
                             gov + "[axis=%s]" % eksen)
        # ağaç dibi: yaprak döküntüsü / podzol
        for dr in range(-2, 3):
            for dc in range(-2, 3):
                rr, cc = r + dr, c + dc
                if not self.icinde(rr, cc) or self.yur[rr, cc] or (dr == 0 and dc == 0):
                    continue
                yy = self.ust_kati(rr, cc)
                if yy < 0 or yy > UST - 1:
                    continue
                ad = self.pal.ad(int(self.V[rr, cc, yy]))
                if ad in ("grass_block", "moss_block", "coarse_dirt") and rng.random() < 0.5:
                    self.V[rr, cc, yy] = self.pal("podzol" if tur == "cam" else "coarse_dirt")
                if tur != "cam" and ad in ("grass_block", "podzol", "coarse_dirt", "moss_block") and rng.random() < 0.35 \
                        and self.V[rr, cc, yy + 1] == self.HAVA:
                    self.koy(rr, cc, yy + 1, "leaf_litter[segment_amount=%d,facing=%s]" % (
                        1 + int(rng.random() * 4), ["north", "south", "east", "west"][int(rng.random() * 4)]))
        self.say("ağaç: " + tur)
        return True

    def kaya(self, r, c, buyuk, kenara=False):
        """Gürültülü elipsoit kaya; tepesi yosunlu. Yalnız yürünmez sütunlarda; kenar sütununa taşmaz (yola bakan duvar
        alçak kalsın), kenara=True değilse."""
        y0 = self.yer(r, c)
        x, z = int(self.X[r, c]), int(self.Z[r, c])
        rng = np.random.default_rng(int(ozet(self.t, 41, x, z) * 2 ** 31))
        rx, rz = buyuk * rng.uniform(0.8, 1.25), buyuk * rng.uniform(0.8, 1.25)
        ry = buyuk * rng.uniform(0.6, 0.95)
        malz = [("andesite", 40), ("stone", 30), ("cobblestone", 14), ("tuff", 16)]
        R = int(math.ceil(max(rx, rz))) + 1
        for dr in range(-R, R + 1):
            for dc in range(-R, R + 1):
                for dy in range(-1, int(ry) + 2):
                    q = (dr / rx) ** 2 + (dc / rz) ** 2 + (max(dy, 0) / ry) ** 2
                    if q < 1 + 0.35 * (ozet(self.t, 42, x + dr, dy, z + dc) - 0.5):
                        ust = q > 0.55 and dy >= ry * 0.5
                        ad = ("moss_block" if rng.random() < 0.55 else "mossy_cobblestone") if ust else secim(rng.random(), malz)
                        if rng.random() < 0.02:
                            ad = "iron_ore"
                        if not kenara and self.icinde(r + dr, c + dc) and self.dY[r + dr, c + dc] < 1.9:
                            continue
                        self.koy(r + dr, c + dc, y0 + 1 + dy, ad, ez=dy <= 0)
        self.say("kaya")

    def demir_kayasi(self, r, c):
        """İnce uzun, pas damarlı kaya iğnesi (kimlik parçası: siluette görünür)."""
        y0 = self.yer(r, c)
        x, z = int(self.X[r, c]), int(self.Z[r, c])
        rng = np.random.default_rng(int(ozet(self.t, 43, x, z) * 2 ** 31))
        boy = min(int(rng.integers(6, 10)), UST - y0)
        egim = rng.uniform(-0.35, 0.35, 2)
        for i in range(boy):
            rad = 1.9 * (1 - i / boy) ** 0.8 + 0.35
            cr, cc = r + egim[0] * i, c + egim[1] * i
            for dr in range(-2, 3):
                for dc in range(-2, 3):
                    if math.hypot(r + dr - cr, c + dc - cc) <= rad:
                        k = rng.random()
                        ad = "raw_iron_block" if k < 0.08 else ("iron_ore" if k < 0.22 else
                                                               ("terracotta" if k < 0.34 else secim(rng.random(),
                                                                [("stone", 40), ("andesite", 35), ("tuff", 25)])))
                        self.koy(r + dr, c + dc, y0 + 1 + i, ad, ez=i == 0)
        self.say("demir kayası")

    def kutuk(self, r, c):
        """Devrik kütük (yatay gövde, üstü yosun halısı)."""
        x, z = int(self.X[r, c]), int(self.Z[r, c])
        rng = np.random.default_rng(int(ozet(self.t, 44, x, z) * 2 ** 31))
        ln = int(rng.integers(3, 6))
        boyuna_r = rng.random() < 0.5
        hucreler = [(r + i, c) if boyuna_r else (r, c + i) for i in range(ln)]
        if any(not self.icinde(*h) or self.yur[h] or self.dY[h] < 1.9 for h in hucreler):
            return False
        ys = [self.yer(*h) for h in hucreler]
        if max(ys) - min(ys) > 1:
            return False
        y = max(ys) + 1
        eksen = "x" if boyuna_r else "z"
        gov = "oak_log" if rng.random() < 0.5 else "spruce_log"
        for h in hucreler:
            self.koy(h[0], h[1], y, gov + "[axis=%s]" % eksen)
            if rng.random() < 0.6:
                self.koy(h[0], h[1], y + 1, "moss_carpet")
        self.say("kütük")
        return True

    def calilik(self, r, c):
        x, z = int(self.X[r, c]), int(self.Z[r, c])
        rng = np.random.default_rng(int(ozet(self.t, 45, x, z) * 2 ** 31))
        y0 = self.yer(r, c) + 1
        for dr in range(-1, 2):
            for dc in range(-1, 2):
                for dy in range(0, 2):
                    if rng.random() < (0.85 if dy == 0 else 0.35) - 0.25 * (abs(dr) + abs(dc)) / 2:
                        ad = "flowering_azalea_leaves[persistent=true]" if rng.random() < 0.3 else "azalea_leaves[persistent=true]"
                        yy = self.yer(r + dr, c + dc) + 1 + dy if self.icinde(r + dr, c + dc) else y0 + dy
                        self.koy(r + dr, c + dc, yy, ad, yaprak=True)
        self.say("çalılık (açelya)")

    def harabe(self, r, c, yon):
        """Yıkık taş duvar: L biçimli, gürültüyle kırık tepe, demir parmaklıklı pencere, çevresinde moloz."""
        x, z = int(self.X[r, c]), int(self.Z[r, c])
        rng = np.random.default_rng(int(ozet(self.t, 46, x, z) * 2 ** 31))
        dr, dc = yon
        L1, L2 = int(rng.integers(5, 8)), int(rng.integers(3, 5))
        hucreler = [(r + dr * i, c + dc * i) for i in range(L1)] + [(r + dc * j, c - dr * j) for j in range(1, L2)]
        y0 = max(self.ust_kati(*h) for h in hucreler if self.icinde(*h))
        for i, (hr, hc) in enumerate(hucreler):
            if not self.icinde(hr, hc) or self.yur[hr, hc]:
                continue
            boy = int(round(2 + 3.2 * deger_gurultusu(np.array(i), np.array(0), 2.3, self.t + 47)))
            taban = self.ust_kati(hr, hc)
            for y in range(taban + 1, min(UST, y0 + boy) + 1):
                ad = secim(rng.random(), ORGU)
                if i == 3 and y == y0 + 2:
                    ad = "iron_bars"
                self.koy(hr, hc, y, ad, ez=True)
            if rng.random() < 0.5:
                self.koy(hr, hc, max(taban + 1, min(UST, y0 + boy)) + 1, "stone_brick_slab[type=bottom]")
        for _ in range(7):
            mr, mc = r + int(rng.integers(-3, 5)), c + int(rng.integers(-3, 5))
            if self.icinde(mr, mc) and not self.yur[mr, mc]:
                yy = self.ust_kati(mr, mc) + 1
                self.koy(mr, mc, yy, secim(rng.random(), [("cobblestone", 3), ("mossy_cobblestone", 3),
                                                         ("stone_brick_slab[type=bottom]", 2), ("cobblestone_stairs[facing=east]", 1)]))
        self.say("harabe")

    def maden_iskelesi(self, r, c):
        """Maden kuyusu iskelesi: dört direk, kiriş çerçeve, zincirde fener, yanında variller ve ray ucu."""
        x, z = int(self.X[r, c]), int(self.Z[r, c])
        ayak = [(r, c), (r + 3, c), (r, c + 3), (r + 3, c + 3)]
        if any(not self.icinde(*a) or self.yur[a] or self.dY[a] < 1.9 for a in ayak):
            return False
        tepe = max(self.ust_kati(*a) for a in ayak) + 6
        if tepe > UST:
            tepe = UST
        for a in ayak:
            for y in range(self.ust_kati(*a) + 1, tepe):
                self.koy(a[0], a[1], y, "stripped_dark_oak_log[axis=y]", ez=True)
        for i in range(4):
            self.koy(r + i, c, tepe, "dark_oak_log[axis=x]", ez=True)
            self.koy(r + i, c + 3, tepe, "dark_oak_log[axis=x]", ez=True)
            self.koy(r, c + i, tepe, "dark_oak_log[axis=z]", ez=True)
            self.koy(r + 3, c + i, tepe, "dark_oak_log[axis=z]", ez=True)
        # orta kiriş + makara + zincir + fener
        for i in range(1, 3):
            self.koy(r + i, c + 1, tepe, "dark_oak_slab[type=bottom]", ez=True)
            self.koy(r + i, c + 2, tepe, "dark_oak_slab[type=bottom]", ez=True)
        self.koy(r + 1, c + 1, tepe + 1, "grindstone[face=floor,facing=north]", ez=True)
        for y in range(tepe - 1, tepe - 4, -1):
            self.koy(r + 1, c + 2, y, "iron_chain[axis=y]")
        self.koy(r + 1, c + 2, tepe - 4, "lantern[hanging=true]")
        # kuyu ağzı: ortada koyu delik (kömür bloğu) + çevresi taş
        for rr in (r + 1, r + 2):
            for cc in (c + 1, c + 2):
                yy = self.ust_kati(rr, cc)
                if self.icinde(rr, cc) and not self.yur[rr, cc] and yy < tepe - 4:
                    self.V[rr, cc, yy] = self.pal("coal_block")
        # variller
        for i, (vr, vc) in enumerate(((r - 1, c + 1), (r - 1, c + 2), (r - 2, c + 1))):
            if self.icinde(vr, vc) and not self.yur[vr, vc] and self.dY[vr, vc] >= 1.9:
                self.koy(vr, vc, self.ust_kati(vr, vc) + 1, "barrel[facing=up]" if i != 1 else "barrel[facing=east]")
        self.isik_say["fener"] = self.isik_say.get("fener", 0) + 1
        self.say("maden iskelesi")
        return True

    def fener_diregi(self, r, c):
        y = self.yer(r, c) + 1
        if y + 3 > UST:
            return False
        if not self.koy(r, c, y, "cobblestone_wall"):
            return False
        self.koy(r, c, y + 1, "dark_oak_fence")
        self.koy(r, c, y + 2, "dark_oak_fence")
        self.koy(r, c, y + 3, "lantern")
        self.isik_say["fener direği"] = self.isik_say.get("fener direği", 0) + 1
        return True

    # ------------------------------------------------------------------ 5. serpme
    def serp(self):
        X, Z = self.X, self.Z
        yogun = fbm(X, Z, 15, 3, self.t + 50)          # orman öbekleri / açıklıklar
        cesit = fbm(X, Z, 22, 2, self.t + 51)          # tür bölgeleri
        b = self.bolge & ~self.yur
        # önce büyük parçalar: maden iskelesi (koridora 5-14 blok, düzce yer), harabe (kampa yakın), demir kayaları
        adaylar = []
        for r, c in zip(*np.nonzero(b & (self.dY >= 3) & (self.dKor < 14) & (self.dKor > 4))):
            hc = [(r + i, c + j) for i in range(4) for j in range(4)]
            if all(self.icinde(*h) and not self.yur[h] and self.dY[h] >= 1.9 for h in hc):
                ys = [self.ust_kati(*h) for h in hc]
                adaylar.append((max(ys) - min(ys), self.rnd(60, r, c), r, c))
        dolu = (self.dUs < 3.6) & ~self.yur             # üs surunun üstü: ağaç / kaya yok (mazgal ve sancak: us_susleri)
        yaka = np.tanh(X / 30.0) * 0.6 + cesit * 0.6     # > 0,15 maden yakası, altı koru yakası
        self.yaka = yaka
        # maden iskeleleri: 45 blokta bir, önce maden yakası; harabeler: kampa yakın, 40 blokta bir, önce koru yakası
        iskele = []
        for _, _, r, c in sorted((duz + (2 if yaka[r, c] < 0.15 else 0), k, r, c) for duz, k, r, c in adaylar):
            if len(iskele) >= 10:
                break
            if dolu[r, c] or any(math.hypot(r - a, c - bb) < 45 for a, bb in iskele):
                continue
            if self.maden_iskelesi(r, c):
                iskele.append((r, c))
                dolu[max(0, r - 3):r + 7, max(0, c - 3):c + 7] = True
        adaylar = sorted((self.rnd(61, r, c) + (0.5 if yaka[r, c] >= 0.15 else 0), r, c)
                         for r, c in zip(*np.nonzero(b & (self.dY >= 2.5) & (self.dKamp < 12) & ~dolu)))
        harabeler = []
        for _, r, c in adaylar:
            if len(harabeler) >= 10:
                break
            if dolu[r, c] or any(math.hypot(r - a, c - bb) < 40 for a, bb in harabeler):
                continue
            yon = (0, 1) if self.rnd(62, r, c) < 0.5 else (1, 0)
            self.harabe(r, c, yon)
            harabeler.append((r, c))
            dolu[max(0, r - 4):r + 9, max(0, c - 4):c + 9] = True
        # ızgara örnekleme (titreşimli): ağaç / kaya / kütük / çalılık
        A = 4
        for gx in range(int(X[b].min()) if b.any() else 0, int(X[b].max()) + 1 if b.any() else 0, A):
            for gz in range(int(Z[b].min()) if b.any() else 0, int(Z[b].max()) + 1 if b.any() else 0, A):
                x = gx + int(self.rnd(63, gx, gz) * A)
                z = gz + int(self.rnd(64, gx, gz) * A)
                r, c = self.blok_hucre(x, z)
                if not self.icinde(r, c) or self.yur[r, c] or dolu[r, c]:
                    continue
                d = self.dY[r, c]
                k = self.rnd(65, x, z)
                yo = yogun[r, c] * 0.5 + 0.5
                if d < 1.9:
                    continue                                                     # kenar sütunu: alçak set, üstü boş
                if d < 3.0:
                    if k < 0.30:
                        # kenara yakın küçük ağaç: tacı duvarın üstünde kalır (yaprak kuralı), yoldan yeşil siluet görünür
                        self.agac(r, c, "hus" if self.rnd(74, x, z) < 0.35 else "cam", int(4 + self.rnd(75, x, z) * 2.5))
                    elif k < 0.42:
                        self.calilik(r, c)
                    elif k < 0.55:
                        self.kaya(r, c, 1.4 + self.rnd(66, x, z) * 1.1)
                    elif k < 0.63:
                        self.kutuk(r, c)
                    continue
                if k < 0.02 + 0.05 * (yaka[r, c] > 0.15):
                    self.demir_kayasi(r, c)
                    continue
                if k > 0.25 + 0.6 * (1 - yo):
                    if k > 0.93:
                        self.kaya(r, c, 1.6 + self.rnd(66, x, z) * 1.4)
                    elif k > 0.85:
                        self.calilik(r, c)
                    continue
                maden = yaka[r, c] + 0.3 * (self.rnd(67, x, z) - 0.5) > 0.15
                tur = secim(self.rnd(68, x, z), MADEN_AGAC if maden else KORU_AGAC)
                if tur == "kara_mese" and d < 5:
                    tur = "mese"
                buyukluk = min(1.0, (d - 2.5) / 5)
                boy = int(4 + buyukluk * 4 + self.rnd(69, x, z) * 3)
                if tur == "mese" and d < 4.2:
                    tur = "cam" if maden else "hus"
                self.agac(r, c, tur, boy)
        # kenar dudağı boyunca seyrek kaya öbekleri (göz hizasından görülen tepe çizgisini kırar)
        dudak = []
        for r, c in sorted(zip(*np.nonzero(b & (self.dY >= 1.9) & (self.dY < 3.0) & ~dolu)), key=lambda q: self.rnd(71, *q)):
            if any(abs(r - a) + abs(c - bb) < 8 for a, bb in dudak) or self.rnd(72, r, c) > 0.5:
                continue
            dudak.append((r, c))
            self.kaya(r, c, 0.9 + self.rnd(73, r, c) * 0.7)
        # kenar ağaçları: yola 2,5-3,5 blok uzakta, 6-9 blokta bir; taçları duvarın üstünde, yoldan yeşil siluet
        kenar_agac = []
        for r, c in sorted(zip(*np.nonzero(b & (self.dY >= 2.4) & (self.dY < 3.5) & ~dolu)), key=lambda q: self.rnd(76, *q)):
            if any(abs(r - a) + abs(c - bb) < 8 for a, bb in kenar_agac) or self.rnd(77, r, c) > 0.6:
                continue
            x, z = int(X[r, c]), int(Z[r, c])
            hus_payi = 0.2 if self.yaka[r, c] > 0.15 else 0.65
            if self.agac(r, c, "hus" if self.rnd(74, x, z) < hus_payi else "cam", int(4 + self.rnd(75, x, z) * 2.5)):
                kenar_agac.append((r, c))
        # tepe bitki örtüsü (çalı değil: kısa ot, eğrelti, çiçek)
        for r, c in zip(*np.nonzero(b & (self.dY >= 1.9))):
            y = self.ust_kati(r, c)
            if y >= UST:
                continue
            ad = self.pal.ad(int(self.V[r, c, y]))
            if ad in ("grass_block", "moss_block", "podzol") and self.V[r, c, y + 1] == self.HAVA:
                k = self.rnd(70, r, c)
                if k < 0.28:
                    bitki = secim(k / 0.28, TEPE_BITKI)
                    if bitki == "cornflower":
                        bitki = TAKIM[self.takim(r, c)]["cicek"]
                    self.V[r, c, y + 1] = self.pal(bitki)

    def kenar_perdesi(self):
        """Harita karesinin son iki sırasında sık çam sırası (Ar-Ge 21 görsel cila): dağ kuşağına yer olmayan yerde (üssün
        arkası: sur ile kare kenarı arası 3 sütun) göz hizasından ve oyun kamerasından boşluk yerine orman görünür."""
        e = np.minimum(np.minimum(self.R, self.n - 1 - self.R), np.minimum(self.C, self.n - 1 - self.C))
        secilen = []
        for r, c in sorted(zip(*np.nonzero(self.bolge & ~self.yur & (e <= 1) & (self.dY >= 1.9))), key=lambda q: self.rnd(97, *q)):
            if any(abs(r - a) + abs(c - b) < 4 for a, b in secilen):
                continue
            x, z = int(self.X[r, c]), int(self.Z[r, c])
            if self.agac(r, c, "cam", int(6 + self.rnd(98, x, z) * 3)):
                secilen.append((r, c))
        self.say("kenar perdesi (%d çam)" % len(secilen))

    def kamp_susleri(self):
        """Kamp kimliği: kampa bakan duvarın tepesinde türüne göre birkaç süs (yürünmez sütunda, kenar sütununda değil)."""
        for kn, kamp in enumerate(self.kamplar):
            tur = kamp["tur"]
            aday = sorted(((self.rnd(90, r, c), r, c) for r, c in zip(*np.nonzero(
                self.bolge & ~self.yur & (self.kamp_no == kn) & (self.dY >= 1.9) & (self.dY < 3.4)))))
            secilen = []
            for _, r, c in aday:
                if len(secilen) >= 6:
                    break
                if any(abs(r - a) + abs(c - bb) < 3 for a, bb in secilen):
                    continue
                y = self.yer(r, c) + 1
                i = len(secilen)
                if self.V[r, c, y] != self.HAVA:
                    continue
                if tur == "kurtlar":
                    ok = self.koy(r, c, y, "bone_block[axis=%s]" % "xyz"[i % 3])
                elif tur == "mavi_bekci":
                    ok = self.koy(r, c, y, "cobblestone_wall") and self.koy(r, c, y + 1, "soul_lantern") if i < 2 else \
                        self.koy(r, c, y, "blue_ice" if i % 2 else "packed_ice")
                elif tur == "kizil_diken":
                    ok = self.koy(r, c, y, "sweet_berry_bush[age=3]" if i % 3 else "dead_bush") if \
                        self.pal.ad(int(self.V[r, c, y - 1])) in ("grass_block", "podzol", "coarse_dirt", "dirt", "moss_block") \
                        else self.koy(r, c, y, "red_terracotta")
                elif tur == "kayalar":
                    self.kaya(r, c, 1.1 + 0.5 * self.rnd(91, r, c))
                    ok = True
                elif tur == "yirticilar":
                    ok = self.koy(r, c, y, "hay_block[axis=%s]" % "xz"[i % 2])
                    if ok and i % 2 == 0:
                        self.koy(r, c, y + 1, "moss_carpet")
                else:                                   # kurbağa: bataklık
                    ok = self.koy(r, c, y, "azalea" if i % 3 == 0 else ("moss_carpet" if i % 3 == 1 else "mossy_cobblestone"))
                if ok:
                    secilen.append((r, c))
            if secilen:
                self.say("kamp süsü: " + tur)

    def us_susleri(self):
        """Üs suru: mazgal dişlerinde takım sancağı ve fener (yalnız sur sütunlarında)."""
        sancak, fener = [], []
        for r, c in sorted(zip(*np.nonzero(self.bolge & self.us_on)), key=lambda q: self.rnd(92, *q)):
            y = self.ust_kati(r, c)
            if y - int(self.taban[r, c]) < 3 or y + 2 > UST:
                continue                                 # yalnız dişlerde (3 blok)
            tk = TAKIM[self.takim(r, c)]
            if any(max(abs(self.X[r, c] - mx), abs(self.Z[r, c] - mz)) <= 12 for mx, mz, _ in self.yapi_merkez):
                continue                                 # yapıya yakın sancak yok (motor ve KuleMenzilTest yapının ±10 blok
                #                                          çevresindeki afişleri yapının parçası sayar)
            if not any(math.hypot(r - a, c - bb) < 9 for a, bb in sancak):
                nx, nz = self.nexus[self.takim(r, c)]
                rot = int(round(math.degrees(math.atan2(-(nx - self.X[r, c]), nz - self.Z[r, c])) / 22.5)) % 16
                if self.koy(r, c, y + 1, "%s[rotation=%d]" % (tk["bayrak"], rot)):
                    sancak.append((r, c))
                    continue
            if not any(math.hypot(r - a, c - bb) < 6 for a, bb in fener + sancak):
                if self.koy(r, c, y + 1, tk["fener"]):
                    fener.append((r, c))
        if sancak:
            self.say("sur sancağı (%d)" % len(sancak))
            self.isik_say["sur feneri"] = len(fener)

    # ------------------------------------------------------------------ 6. ışık
    def isiklar(self):
        """Koridor ve kamp kenarındaki duvara gömülü bakır lambalar, duvar tepesinde fener direkleri, kamp ateşleri."""
        P = self.pal
        secilen = []
        for r, c in sorted(zip(*np.nonzero(self.bolge & self.kenar)), key=lambda q: self.rnd(80, *q)):
            komsu = None
            for dr, dc in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                rr, cc = r + dr, c + dc
                if 0 <= rr < self.n and 0 <= cc < self.n and self.yur[rr, cc] and self.tur[rr, cc] in (HP.KORIDOR, HP.KAMP,
                                                                                                    HP.CUKUR, HP.YOL):
                    komsu = (rr, cc)
            if komsu is None or any(math.hypot(r - a, c - b) < 11 for a, b in secilen):
                continue
            y = int(self.ust[komsu]) + 2             # göz hizası (ayakta durulan y + 1)
            alcak = y + 1 > self.ust_kati(r, c)
            if alcak:
                y -= 1                               # alçak set (2 blok): lamba ayak hizasında, üstünde setin taşı
                if y + 1 > self.ust_kati(r, c) or self.levha_ust[r, c]:
                    continue
            secilen.append((r, c))
            self.V[r, c, y] = P("waxed_copper_bulb[lit=true]")
            self.V[r, c, y + 1] = P("polished_deepslate")
            if not alcak:
                self.V[r, c, y - 1] = P("polished_deepslate")
        self.isik_say["duvar lambası"] = len(secilen)
        # fener direkleri: koridora 2-3,5 blok uzaktaki duvar tepesinde, 12 blokta bir
        direk = []
        for r, c in sorted(zip(*np.nonzero(self.bolge & ~self.yur & (self.dY >= 1.9) & (self.dY < 3.6) & (self.dKor < 3.6))),
                           key=lambda q: self.rnd(81, *q)):
            if any(math.hypot(r - a, c - b) < 12 for a, b in direk):
                continue
            if self.fener_diregi(r, c):
                direk.append((r, c))
        # orman yolları (maç içi bakış + harita_isik_olc.py: gece yolların %81'i karanlıktı): yola 2-3,5 blok uzakta, 13 blokta bir
        dYol = mesafe(self.yur & (self.tur == HP.YOL), 8)
        for r, c in sorted(zip(*np.nonzero(self.bolge & ~self.yur & (self.dY >= 1.9) & (self.dY < 3.6) & (dYol < 3.6))),
                           key=lambda q: self.rnd(83, *q)):
            if any(math.hypot(r - a, c - b) < 13 for a, b in direk):
                continue
            if self.fener_diregi(r, c):
                direk.append((r, c))
        # kamp ateşleri: kampa bakan duvar tepesinde (duman = atmosfer)
        ates = []
        ates_kamp = set()
        for r, c in sorted(zip(*np.nonzero(self.bolge & ~self.yur & (self.dY >= 1.9) & (self.dY < 3.2) & (self.dKamp < 3.4))),
                           key=lambda q: self.rnd(82, *q)):
            kn = int(self.kamp_no[r, c])
            if kn < 0 or kn in ates_kamp or any(math.hypot(r - a, c - b) < 9 for a, b in ates):
                continue
            tur = self.kamplar[kn]["tur"]
            if tur == "kurbaga":
                continue                                  # bataklık kampı: ateş yok
            y = self.yer(r, c) + 1
            ad = "soul_campfire" if tur == "mavi_bekci" else "campfire"
            if self.V[r, c, y] == self.HAVA and self.koy(r, c, y, ad + "[lit=true,signal_fire=false,facing=north]"):
                ates.append((r, c))
                ates_kamp.add(kn)
        self.isik_say["kamp ateşi"] = len(ates)

    # ------------------------------------------------------------------ akış
    def uygula(self):
        self.arazi()
        self.arazi_boya()
        self.zemin_boya()
        self.ray_dose()
        self.isaretler()
        self.kule_kaidesi()
        self.yapilar_kur()
        self.serp()
        self.kenar_perdesi()
        self.kamp_susleri()
        self.us_susleri()
        self.isiklar()

    def denetle(self):
        """Hızlı iç denetim (asıl denetim paketten: harita_denetle.py)."""
        sorun = []
        g = self.g
        for r, c in zip(*np.nonzero(self.bolge & self.yur)):
            if self.yapi_izinde(int(self.X[r, c]), int(self.Z[r, c])):
                continue                                 # yapı modeli yürünür sütunun üstünde durur (denetçi de izi ayırır)
            y = int(self.ust[r, c])
            col = self.V[r, c]
            ust_kat = self.ust_kati(r, c)
            gec = {"air", "rail", "short_grass", "fern", "cornflower", "poppy", "azure_bluet", "brown_mushroom", "tall_grass",
                   "large_fern", "seagrass", "sea_pickle", "water"}
            for yy in range(y + 1, UST + 1):
                ad = self.pal.ad(int(col[yy]))
                if ad in gec or (g.levha[r, c] and yy == y + 1) or (r, c) in g.gecit_cam:
                    continue
                sorun.append("yürünür (%d,%d) y%d üstünde %s" % (self.X[r, c], self.Z[r, c], yy, ad))
                break
        for r, c in zip(*np.nonzero(self.bolge & self.kenar)):
            y = self.ust_kati(r, c)
            if self.pal.ad(int(self.V[r, c, y])).endswith("_leaves"):
                sorun.append("kenar (%d,%d) tepe yaprak" % (self.X[r, c], self.Z[r, c]))
        return sorun

    # ------------------------------------------------------------------ çıktı
    def yaz(self, klasor):
        os.makedirs(klasor, exist_ok=True)
        n, yari = self.n, self.g.yari
        x0, z0 = -yari, -yari
        govde = bytearray()
        adet = 0
        for x in range(x0, x0 + n):
            for z in range(z0, z0 + n):
                r, c = self.blok_hucre(x, z)
                col = self.V[r, c]
                kosu = []
                y = 0
                while y <= UST:
                    b = int(col[y])
                    if b == 0:
                        y += 1
                        continue
                    y1 = y
                    while y1 + 1 <= UST and col[y1 + 1] == b:
                        y1 += 1
                    kosu.append((y, y1 - y + 1, b))
                    adet += y1 - y + 1
                    y = y1 + 1
                govde += struct.pack(">B", len(kosu))
                for a, ln, b in kosu:
                    govde += struct.pack(">BBh", a, ln, b)
        with open(os.path.join(klasor, "sutunlar.bin"), "wb") as f:
            f.write(b"GKV1")
            f.write(struct.pack(">i", len(self.pal.adlar)))
            for a in self.pal.adlar:
                bb = a.encode("utf-8")
                f.write(struct.pack(">H", len(bb)) + bb)
            f.write(struct.pack(">iiii", x0, z0, n, n))
            f.write(govde)
        return adet

    def onizleme(self, yol):
        """Kuşbakışı renkli önizleme (bölge, 6 px / blok): üst bloğun kaba rengi + yükseklik gölgesi."""
        from PIL import Image
        renk = {"grass_block": (96, 140, 60), "moss_block": (90, 120, 50), "podzol": (110, 80, 40), "coarse_dirt": (120, 90, 60),
                "dirt": (130, 95, 65), "packed_mud": (140, 105, 75), "rooted_dirt": (130, 95, 70), "gravel": (130, 125, 120),
                "stone": (125, 125, 125), "andesite": (135, 135, 135), "cobblestone": (115, 115, 115), "tuff": (110, 110, 100),
                "stone_bricks": (150, 150, 150), "cracked_stone_bricks": (140, 140, 140), "polished_andesite": (160, 160, 160),
                "sand": (215, 205, 160), "clay": (160, 165, 175), "glass": (90, 140, 210), "spruce_leaves": (45, 75, 45),
                "oak_leaves": (70, 115, 40), "dark_oak_leaves": (50, 90, 30), "birch_leaves": (110, 150, 70)}
        xs, zs = self.X[self.bolge], self.Z[self.bolge]
        X0, X1, Z0, Z1 = int(xs.min()), int(xs.max()), int(zs.min()), int(zs.max())
        im = np.zeros((X1 - X0 + 1, Z1 - Z0 + 1, 3), np.uint8)
        for i, x in enumerate(range(X1, X0 - 1, -1)):
            for j, z in enumerate(range(Z0, Z1 + 1)):
                r, c = self.blok_hucre(x, z)
                y = self.ust_kati(r, c)
                ad = self.pal.ad(int(self.V[r, c, y]))
                if ad in ("short_grass", "fern", "rail", "leaf_litter", "moss_carpet") and y > 0:
                    ad = self.pal.ad(int(self.V[r, c, y - 1]))
                col = np.array(renk.get(ad, (150, 120, 150) if "copper" in ad or "lantern" in ad else (120, 120, 110)), float)
                im[i, j] = np.clip(col * (0.55 + 0.03 * (y - ZEMIN)), 0, 255)
        Image.fromarray(im).resize((im.shape[1] * 6, im.shape[0] * 6), Image.NEAREST).save(yol)


# ----------------------------------------------------------------------------------------------------------- bakışlar
HARITA_BAKISLARI = [
    ("01_mavi_us_goz", 0.5, -138.5, 0.0, 0.5, -110.0, 2),            # çeşmeden nexusa ve orta kapıya
    ("02_mavi_us_kamera", 0.5, -141.5, 9.0, 0.5, -118.0, 30),        # üs, oyun kamerası yüksekliği
    ("03_orta_ic_kule_goz", 8.5, -80.5, 0.0, 15.5, -62.5, 3),
    ("04_orta_dis_kule_goz", 13.5, -61.5, 0.0, 25.5, -28.5, 3),      # dilimin 1. karesi
    ("05_gol_kiyisi_goz", 31.5, -30.5, 0.0, 40.5, -8.5, 3),
    ("06_ust_koridor_goz", 116.5, -62.5, 0.0, 121.5, -43.5, 3),
    ("07_alt_koridor_goz", -99.5, -62.5, 0.0, -104.5, -44.5, 3),
    ("08_kolos_cukuru", 100.5, -7.5, 0.0, 100.5, 6.0, 4),
    ("09_ejder_cukuru", -77.5, -7.5, 0.0, -77.5, 6.0, 4),
    ("10_gozcu_cukuru", 59.5, -6.5, 0.0, 59.5, 5.0, 4),
    ("11_kurtlar_kampi", 40.5, -74.5, 0.0, 46.5, -81.5, 6),
    ("12_kizil_diken_kampi", -53.5, -57.5, 0.0, -59.5, -49.5, 6),
    ("13_kurbaga_kampi", -61.5, -80.5, 0.0, -67.5, -87.5, 6),
    ("14_kayalar_kampi", 64.5, -82.5, 0.0, 70.5, -89.5, 6),
    ("15_kirmizi_us_goz", 0.5, 138.5, 0.0, 0.5, 110.0, 2),
    ("16_sifa_isinlayici", 122.5, -9.5, 0.0, 130.0, 1.0, 12),
    ("17_parali_kamp", 90.5, -63.5, 0.0, 96.0, -70.0, 10),
    ("18_nehir_goz", 20.5, 0.5, 0.0, 50.5, 0.5, 3),
    ("19_ust_koridor_kamera", 110.5, -78.5, 9.0, 121.5, -43.5, 26),
    ("20_orman_yolu_goz", -45.5, -66.5, 0.0, -41.5, -79.5, 3),
    ("21_genel_mavi", 0.5, -140.5, 60.0, 0.5, -70.0, 38),
    ("22_genel_orta", 60.5, -70.5, 55.0, 30.5, 0.5, 42),
    ("23_kirmizi_orta_goz", 13.5, 61.5, 0.0, 25.5, 28.5, 3),          # 04'ün aynası (kırmızı yaka)
    ("24_yirticilar_kampi", -47.5, -72.5, 0.0, -41.5, -79.5, 6),
    ("25_mavi_bekci_kampi", 50.5, -37.5, 0.0, 63.5, -54.5, 4),        # dilimin 2. karesi
    ("26_sur_kamera", 14.5, -133.5, 5.0, 0.5, -121.0, 18),            # üs suru, sancaklar, nexus zemini
    ("27_inhibitor_goz", 2.5, -97.5, 0.0, 2.5, -106.5, -4),           # orta inhibitör + inhibitör kulesi
    ("28_nexus_goz", 0.5, -111.5, 0.0, 0.5, -123.5, -10),             # nexus kristali ve nexus kuleleri
    ("29_dis_kule_yakin", 20.5, -40.5, 1.0, 25.5, -28.5, -12),        # orta dış kule, yakından
    ("30_orta_kamera", 14.5, -66.5, 9.0, 24.5, -32.5, 26),            # orta koridor, oyun kamerası yüksekliği
]


# Maç içi bakış (MacBakisTest; botlu maç, kamplar / epikler / minyonlar sahada, gündüz + gece): mac_bakislari.txt.
# "kamera" = oyuncunun üçüncü şahıs / yüksek bakışı (~9 blok), "goz" = göz hizası. Satır sonundaki "hud": o kare HUD açık.
MAC_BAKISLARI = [
    ("m01_orta_kamera", 14.5, -44.5, 9.0, 25.5, -28.5, 30),
    ("m02_dis_kule_goz", 20.5, -40.5, 1.0, 25.5, -28.5, -12),
    ("m03_inhibitor_goz", 2.5, -97.5, 0.0, 2.5, -106.5, -4),
    ("m04_nexus_goz", 0.5, -111.5, 0.0, 0.5, -123.5, -10),
    ("m05_us_kamera", 0.5, -141.5, 9.0, 0.5, -118.0, 30),
    ("m06_ust_kamera", 110.5, -78.5, 9.0, 121.5, -43.5, 26),
    ("m07_alt_kamera", -92.5, -78.5, 9.0, -104.5, -44.5, 26),
    ("m08_kolos_kamera", 100.5, -15.5, 13.0, 100.5, 0.5, 32),
    ("m09_ejder_kamera", -77.5, -15.5, 13.0, -77.5, 0.5, 32),
    ("m10_gozcu_kamera", 59.5, -13.5, 12.0, 59.5, 0.5, 32),
    ("m11_kurtlar", 40.5, -74.5, 6.0, 46.5, -81.5, 30),
    ("m12_mavi_bekci", 56.5, -45.5, 6.0, 64.5, -53.5, 30),
    ("m13_kayalar", 64.5, -82.5, 6.0, 70.5, -89.5, 30),
    ("m14_yirticilar", -47.5, -72.5, 6.0, -41.5, -79.5, 30),
    ("m15_kizil_diken", -53.5, -57.5, 6.0, -59.5, -49.5, 30),
    ("m16_kurbaga", -61.5, -80.5, 6.0, -67.5, -87.5, 30),
    ("m17_nehir_goz", 20.5, 0.5, 0.0, 50.5, 0.5, 3),
    ("m18_gol_goz", 31.5, -30.5, 0.0, 40.5, -8.5, 3),
    ("m19_kenar_ust", 110.5, -30.5, 10.0, 170.0, -30.5, 14),
    ("m20_kenar_us", 0.5, -126.5, 10.0, 0.5, -180.0, 12),
    ("m21_kenar_alt", -96.5, -20.5, 10.0, -170.0, -20.5, 14),
    ("m22_genel_mavi", 0.5, -140.5, 60.0, 0.5, -70.0, 38),
    ("m23_genel_orta", 60.5, -70.5, 55.0, 30.5, 0.5, 42),
    ("m24_orta_hud", 14.5, -44.5, 9.0, 25.5, -28.5, 30, "hud"),
]


def bakislar(gk, hepsi=False, liste=None):
    """Sabit kameralar: ad, durulan nokta (x, z), yerden yükseklik, bakılan nokta (x, z), pitch[, "hud"]."""
    l = liste or HARITA_BAKISLARI if (liste or hepsi) else [
        ("1_koridor_goz", 13.5, -61.5, 0.0, 25.5, -28.5, 3),        # orta koridor, dış kuleye ve göle doğru (göz hizası)
        ("2_kamp_yolu_goz", 50.5, -37.5, 0.0, 63.5, -54.5, 4),      # orman yolundan mavi bekçi kampına (göz hizası)
        ("3_oyun_kamerasi", 10.5, -68.5, 7.0, 26.5, -30.5, 24),     # koridorun arkasından üçüncü şahıs yüksekliği
        ("4_kule_kaidesi_yakin", 18.5, -38.5, 2.0, 25.5, -28.5, 30),  # yakın ayrıntı: kule kaidesi, ray, duvar dibi
        ("5_kiyi_goz", 31.5, -30.5, 0.0, 40.5, -8.5, 3),           # orman yolundan göl kıyısına
        ("6_genel", -2.5, -76.5, 30.0, 38.5, -34.5, 32),            # dilimin üstünden genel bakış
        ("7_firlatici_goz", 52.5, -47.5, 0.0, 44.5, -14.5, 4),      # kamp yolundan fırlatıcıya, çalıya ve kıyıya
    ]
    satir = []
    dD = mesafe(~gk.yur)
    for ad, x, z, yuk, hx, hz, pitch, *ek in l:
        r, c = gk.blok_hucre(int(math.floor(x)), int(math.floor(z)))
        if yuk < 2:
            # göz hizası kamera duvar köşesine sıkışmasın: 5 blok çevrede duvardan en uzak yürünür sütun
            aday = [(-dD[r + dr, c + dc] + 0.08 * (dr * dr + dc * dc) ** 0.5, dr, dc) for dr in range(-5, 6)
                    for dc in range(-5, 6) if 0 <= r + dr < gk.n and 0 <= c + dc < gk.n and gk.yur[r + dr, c + dc]
                    and dr * dr + dc * dc <= 25]
            if not aday:
                raise SystemExit("bakış %s yürünür bir yerde değil (%.1f, %.1f)" % (ad, x, z))
            _, dr, dc = min(aday)
            r, c = r + dr, c + dc
            x, z = x - dr, z + dc
        taban = ZEMIN + 1 + int(gk.h[r, c]) if gk.yur[r, c] else int(gk.duvar_tepe[r, c]) + 1
        yaw = math.degrees(math.atan2(-(hx - x), hz - z))
        satir.append("%s %.1f %.1f %.1f %.1f %.1f" % (ad, x, taban + yuk, z, yaw, pitch) + "".join(" " + e for e in ek))
    return satir


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--duzen", default="aram")
    ap.add_argument("--duzen-dosyasi", default=None, help="düzen json'u (ör. icerik/lol/veri/harita/deneme/duzen_aram_genis.json)")
    ap.add_argument("--olcek", default="sr")
    ap.add_argument("--tohum", type=int, default=21)
    ap.add_argument("--bolge", default="dilim", help="dilim | hepsi | x0,x1,z0,z1")
    ap.add_argument("--bos", action="store_true", help="sanat yok (gri kutu, aynı bakışlarla)")
    ap.add_argument("--ad", default=None, help="çıktı klasörü adı (varsayılan: dilim / dilim_gri / hepsi)")
    ap.add_argument("--onizleme", action="store_true")
    ap.add_argument("--tanim-yaz", action="store_true", help="haritanın tanım dosyasını da yaz (yapiBloklari: true; yalnız --bolge hepsi)")
    a = ap.parse_args()
    bolge = DILIM if a.bolge == "dilim" else ("hepsi" if a.bolge == "hepsi" else tuple(int(v) for v in a.bolge.split(",")))
    ad = a.ad or ((a.bolge if a.bolge in ("dilim", "hepsi") else "bolge") + ("_gri" if a.bos else ""))
    yol = os.path.join(KOK, a.duzen_dosyasi or "icerik/lol/veri/harita/duzen_%s.json" % a.duzen)
    gk = GK.GriKutu(yol, a.olcek)
    s = Sanat(gk, a.tohum, bolge)
    if not a.bos:
        s.uygula()
        sorun = s.denetle()
        if sorun:
            print("İÇ DENETİM:", len(sorun), "sorun")
            for x in sorun[:20]:
                print("  ", x)
            raise SystemExit(1)
    klasor = os.path.join(KOK, "build/harita_sanat", ad)
    adet = s.yaz(klasor)
    tanim = gk.tanim()
    if a.bolge == "hepsi" and not a.bos:
        tanim["yapiBloklari"] = True                    # sanatlı tam haritada kule / inhibitör / nexus modelleri var
    GK.tanim_yaz(tanim, os.path.join(klasor, "harita.json"))
    if a.tanim_yaz:
        GK.tanim_yaz(tanim, GK.tanim_yolu(gk.kimlik))
    with open(os.path.join(klasor, "bakislar.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(bakislar(gk, a.bolge == "hepsi")) + "\n")
    if a.bolge == "hepsi":
        with open(os.path.join(klasor, "mac_bakislari.txt"), "w", encoding="utf-8", newline="\n") as f:
            f.write("\n".join(bakislar(gk, liste=MAC_BAKISLARI)) + "\n")
    if a.onizleme and not a.bos:
        s.onizleme(os.path.join(klasor, "onizleme.png"))
    print("%s: %d blok, palet %d -> %s" % (ad, adet, len(s.pal.adlar), klasor))
    if not a.bos:
        print("  parçalar:", ", ".join("%s %d" % kv for kv in sorted(s.parca_say.items())))
        print("  ışık:", ", ".join("%s %d" % kv for kv in sorted(s.isik_say.items())))


if __name__ == "__main__":
    main()

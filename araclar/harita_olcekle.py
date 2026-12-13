"""
Hazır ARAM haritasını (Howling Abyss, yapımcı ChaosCrafter; izinli, 11.12.2026) mod ölçeğine (56 LoL birimi = 1 blok) küçültür.

  python araclar/harita_olcekle.py            haritalar/howling_abyss -> haritalar/aram/region (+ build/harita-olcek/*.png)
  python araclar/harita_paketle.py --harita=aram   sonra paketle (aram.bin + maske_aram.bin)

Kaynak (Kanıtlanmış, 11.12.2026 ölçümü): 1.15.2 dünyası, oyun zemini y=186 (üstü), köprü z ekseninde, mavi z<0; harita
x=0 ve z=0 bloklarının ortasından ayna simetrik (nexus ±179, nexus kuleleri ±163, inhibitör kulesi ±102, dış kule ±51,
mavi fıskiye kulesi −227). LoL'ün ~1,6 katı: 5/8 ölçekte nexus ±112,5 (LoL 112,5), kuleler ±1 blok içinde.

Örnekleme (en yakın blok + ince parça koruması):
  - eksen başına hedef t -> kaynak s; x: s = işaret(t)·⌊1,6|t|+0,5⌋ (merkez blok tek), z: t>=0 için ⌊1,6t+0,5⌋, t<0 için
    ayna (−1−t) (orta sıra iki kez: harita z=0 çevresinde ayna kalır), y: zemin (186) sabit, hedefte ZEMIN_Y.
  - hiçbir hedefe düşmeyen kaynak sıra komşu hedefin "yedeği"dir; asıl örnek hava ise ve yedeklerden biri yüzey (üstü hava),
    ince (iki yanı hava: korkuluk, duvar) ya da ince türden (kar katmanı, levha, çit, fener...) ise o konur. Böylece kar
    desenleri, korkuluklar ve tek blok duvarlar kaybolmaz; dolu hacimler kalınlaşmaz.
  - iki bloklu bitki/kapı yarısı eşsiz kalırsa silinir. Varlıklar (köylü vb.) ve blok varlıkları (tabela yazısı) alınmaz.
Kaynaktan atılanlar: y>232 gök katmanı (başlık yazısı), kutunun dışı (doğal dünya), kırmızı uçtaki Nether geçidi; onun yerine
mavi fıskiye kulesinin aynası (renkler kırmızıya çevrilir).
Yalnız köprü (11.12.2026, kullanıcı isteği): ada_kes köprü + üslerin ayak izi dışındaki araziyi (karlı uçurum, köy, toprak küreler)
ve tabanın (y 75) altında ayaklara bağlı olmayan her şeyi siler (ayak dipleri y 32'de kesilir). dusme_noktalari üslerden yürüyerek
düşülen (6 bloktan derine inilen) hücreleri bulur; bariyer_ekle oralara 6 blok bariyer, izin dış halkasına tepeye kadar bariyer koyar
(liste build/harita-olcek/dusme.txt). Tanımın cerceve.kopru/ayak alanları gerçek dünyaya yerleşimde kullanılır (Insaci).
Çıktı 1.16 parça biçiminde (DataVersion 2586, SR paketi gibi; oyun okurken DataFixer çevirir, ışık ve yükseklik haritası yeniden hesaplanır).
"""
import gzip
import os
import struct
import sys
import zlib

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
from vadi_maskesi import nbt_oku  # noqa: E402

KOK = os.path.join(os.path.dirname(__file__), "..")
KAYNAK = os.path.join(KOK, "haritalar", "howling_abyss")
CIKTI = os.path.join(KOK, "haritalar", "aram")
ONIZLEME = os.path.join(KOK, "build", "harita-olcek")

K = 1.6                       # kaynak blok / hedef blok (5/8 ölçek)
SX0, SX1 = -250, 250          # kaynak kutusu (oyun alanı + uçurum süsü)
SZ0, SZ1 = -305, 305
SY0, SY1 = 58, 232            # 232 üstü gök katmanı (yazı); 58 altı doğal kaya
ZEMIN_KAYNAK = 186            # oyun zemininin üst bloğu (kaynak)
ZEMIN_Y = 80                  # hedefte aynı blok
MERKEZ_X = 1280               # hedefte kaynak x=0 bloğu (ARAM yerel alanı, Ar-Ge 26 §2.1)
DATA_VERSION = 2586           # 1.16.5 biçimi (SR paketiyle aynı; araçlar bu biçimi okur)
BIYOM = 127                   # the_void (1.15 sayısal kimliği)

HAVA = ("minecraft:air", "minecraft:cave_air", "minecraft:void_air")
INCE_ADLAR = ("snow", "carpet", "slab", "fence", "wall", "pane", "iron_bars", "rail", "torch", "lantern", "button",
              "pressure_plate", "sign", "banner", "chain", "end_rod", "ladder", "vine", "trapdoor", "stairs", "head", "skull",
              "flower", "grass", "fern", "lily", "mushroom", "sapling", "campfire", "rod", "candle", "bell", "glass")
# Uçurumun karlı arazisi (kullanıcı isteği 11.12.2026: yalnız köprü ve üsler kalsın): bu türler yapı sayılmaz
KAR_ARAZI = ("snow_block", "white_concrete_powder", "magenta_concrete_powder", "packed_ice", "blue_ice", "snow", "ice", "dirt",
             "grass_block", "water", "clay", "gravel", "purple_concrete", "white_terracotta", "coal_ore", "iron_ore", "granite",
             "diorite", "bubble_column", "seagrass", "tall_seagrass", "kelp", "kelp_plant")
ARAZI = KAR_ARAZI + ("stone", "andesite")  # köprü ayaklarında da var: ayaklar bağlılıkla ayrılır
TABAN = 75          # hedefte üslerin/güvertenin taban katmanı (oyun zemini 80'in 5 altı): bunun üstü olduğu gibi kalır
AYAK_DIP = 32       # köprü ayakları bu y'de kesilir (altı uçurum tabanına karışır)
BARIYER_BOY = 6     # düşme deliğine konan görünmez duvarın boyu (duran oyuncunun ayak hizasından)
DUSME = 6           # bundan derin boşluğa inen adım "düşme" sayılır
GECIRGEN = ("minecraft:snow", "carpet", "torch", "sign", "banner", "button", "pressure_plate", "vine", "rail", "minecraft:grass",
            "short_grass", "tall_grass", "fern", "flower", "tulip", "poppy", "dandelion", "orchid", "allium", "bluet", "daisy",
            "cornflower", "lily_of_the_valley", "sapling", "lily_pad", "dead_bush", "seagrass", "cobweb", "string", "tripwire")
YUKSEK = ("fence", "_wall", "pane", "iron_bars")  # 1,5 blok çarpışma: üstüne adım atılmaz
RENK_CEVIR = {"blue": "red", "light_blue": "orange"}
YON_AYNA_Z = {"north": "south", "south": "north"}
SEKIL_AYNA = {"inner_left": "inner_right", "inner_right": "inner_left", "outer_left": "outer_right", "outer_right": "outer_left"}


# --- Kaynak okuma -------------------------------------------------------------------------------------------------------

def coz(bs, n, yayilan):
    bit = max(4, (n - 1).bit_length())
    a = np.array(bs, dtype=np.uint64)
    if yayilan:
        bits = np.unpackbits(a.view(np.uint8).reshape(-1, 8)[:, ::-1], axis=1)[:, ::-1].reshape(-1)
        idx = bits[:4096 * bit].reshape(4096, bit).astype(np.int64)
        return (idx * (1 << np.arange(bit))).sum(axis=1)
    her = 64 // bit
    sh = np.arange(her, dtype=np.uint64) * np.uint64(bit)
    return ((a[:, None] >> sh[None, :]) & np.uint64((1 << bit) - 1)).reshape(-1)[:4096].astype(np.int64)


def parcalar(dunya):
    reg = os.path.join(dunya, "region")
    for ad in os.listdir(reg):
        _, rx, rz, _ = ad.split(".")
        rx, rz = int(rx), int(rz)
        with open(os.path.join(reg, ad), "rb") as f:
            bas = f.read(4096)
            for i in range(1024):
                yer = struct.unpack(">I", bas[i * 4:i * 4 + 4])[0]
                if yer >> 8 == 0:
                    continue
                f.seek((yer >> 8) * 4096)
                ln = struct.unpack(">I", f.read(4))[0]
                sik = f.read(1)[0]
                v = f.read(ln - 1)
                yield rx * 32 + (i & 31), rz * 32 + (i >> 5), nbt_oku(gzip.decompress(v) if sik == 1 else zlib.decompress(v))


class Palet:
    def __init__(self):
        self.durumlar = [("minecraft:air", ())]
        self.kod = {self.durumlar[0]: 0}

    def al(self, ad, ozellik):
        if ad in HAVA:
            return 0
        k = (ad, tuple(sorted((ozellik or {}).items())))
        if k not in self.kod:
            self.kod[k] = len(self.durumlar)
            self.durumlar.append(k)
        return self.kod[k]


def kaynak_oku(pal):
    A = np.zeros((SY1 - SY0 + 1, SZ1 - SZ0 + 1, SX1 - SX0 + 1), dtype=np.int32)
    for cx, cz, kok in parcalar(KAYNAK):
        if cx * 16 + 15 < SX0 or cx * 16 > SX1 or cz * 16 + 15 < SZ0 or cz * 16 > SZ1:
            continue
        for sec in kok["Level"].get("Sections", []):
            sy = sec["Y"] * 16
            if sy + 15 < SY0 or sy > SY1 or not sec.get("Palette") or sec.get("BlockStates") is None:
                continue
            yerel = np.array([pal.al(p["Name"], p.get("Properties")) for p in sec["Palette"]], dtype=np.int32)
            idx = yerel[coz(sec["BlockStates"], len(sec["Palette"]), True)].reshape(16, 16, 16)
            ya, yb = max(sy, SY0), min(sy + 15, SY1)
            za, zb = max(cz * 16, SZ0), min(cz * 16 + 15, SZ1)
            xa, xb = max(cx * 16, SX0), min(cx * 16 + 15, SX1)
            A[ya - SY0:yb - SY0 + 1, za - SZ0:zb - SZ0 + 1, xa - SX0:xb - SX0 + 1] = \
                idx[ya - sy:yb - sy + 1, za - cz * 16:zb - cz * 16 + 1, xa - cx * 16:xb - cx * 16 + 1]
    return A


# --- Kaynak düzeltmeleri ------------------------------------------------------------------------------------------------

def ayna_durum(pal, d, renk):
    ad, oz = pal.durumlar[d]
    oz = dict(oz)
    if renk:
        kisa = ad.split(":", 1)[1]
        for a in ("light_blue", "blue"):  # uzun önek önce
            if kisa.startswith(a + "_"):
                ad = "minecraft:" + RENK_CEVIR[a] + kisa[len(a):]
                break
    if "facing" in oz:
        oz["facing"] = YON_AYNA_Z.get(oz["facing"], oz["facing"])
    if "shape" in oz and oz["shape"] in SEKIL_AYNA:
        oz["shape"] = SEKIL_AYNA[oz["shape"]]
    if "north" in oz and "south" in oz:
        oz["north"], oz["south"] = oz["south"], oz["north"]
    if "rotation" in oz:  # tabela/bayrak: 0..15, z aynası r -> (8 - r) mod 16
        oz["rotation"] = str((8 - int(oz["rotation"])) % 16)
    return pal.al(ad, oz)


def kirmizi_ucu(A, pal):
    """Kırmızı uçtaki Nether geçidi yerine mavi fıskiye kulesinin aynası (zeminin üstü; x −14..14, z 216..240)."""
    xa, xb, za, zb = -14, 14, 216, 240
    y0 = ZEMIN_KAYNAK + 1 - SY0
    kutu = A[y0:, za - SZ0:zb - SZ0 + 1, xa - SX0:xb - SX0 + 1]
    mavi = A[y0:, -zb - SZ0:-za - SZ0 + 1, xa - SX0:xb - SX0 + 1][:, ::-1, :]
    cevir = {}
    for d in np.unique(mavi):
        cevir[int(d)] = ayna_durum(pal, int(d), True) if d else 0
    kutu[:] = np.vectorize(lambda d: cevir[d], otypes=[np.int32])(mavi)
    # kutunun dışında kalan geçit/obsidyen artıkları
    for ad in ("minecraft:nether_portal", "minecraft:obsidian"):
        for k, d in pal.kod.items():
            if k[0] == ad:
                bolge = A[:, 200 - SZ0:, :]
                bolge[bolge == d] = 0


# --- Örnekleme ----------------------------------------------------------------------------------------------------------

def eksen(hedefler, asil):
    """hedef dizini -> [asıl kaynak, yedek...] (yedekler: hiçbir hedefin asıl örneği olmayan komşu kaynak sıralar)."""
    asillar = [asil(t) for t in hedefler]
    kume = set(asillar)
    aday = [[s] for s in asillar]
    for i, s in enumerate(asillar):
        for ds in (-1, 1):
            k = s + ds
            if k in kume:
                continue
            # bu boş sıraya en yakın asıl örnek bu hedef mi (eşitlikte merkeze/zemine yakın olan)
            yakin = min(range(len(asillar)), key=lambda j: (abs(asillar[j] - k), abs(asillar[j])))
            if yakin == i:
                aday[i].append(k)
    return asillar, aday


def isaretli(t):
    return int(np.sign(t)) * int(np.floor(abs(t) * K + 0.5))


def z_asil(t):
    return int(np.floor(t * K + 0.5)) if t >= 0 else -int(np.floor((-1 - t) * K + 0.5))


def olcekle(A, pal):
    nx = int((SX1 - SX0 + 1) / K) // 2
    nz = int((SZ1 - SZ0 + 1) / K) // 2
    tx = list(range(-nx, nx + 1))
    tz = list(range(-nz, nz))
    ty = list(range(-int((ZEMIN_KAYNAK - SY0) / K), int((SY1 - ZEMIN_KAYNAK) / K) + 1))
    sxa, sxc = eksen(tx, isaretli)
    sza, szc = eksen(tz, z_asil)
    sya, syc = eksen(ty, lambda t: ZEMIN_KAYNAK + isaretli(t))
    gx = [[min(max(s - SX0, 0), A.shape[2] - 1) for s in l] for l in sxc]
    gz = [[min(max(s - SZ0, 0), A.shape[1] - 1) for s in l] for l in szc]
    gy = [[min(max(s - SY0, 0), A.shape[0] - 1) for s in l] for l in syc]

    def katman(k_y, k_x, k_z):
        iy = np.array([l[min(k_y, len(l) - 1)] for l in gy])
        iz = np.array([l[min(k_z, len(l) - 1)] for l in gz])
        ix = np.array([l[min(k_x, len(l) - 1)] for l in gx])
        return iy, iz, ix

    iy, iz, ix = katman(0, 0, 0)
    B = A[np.ix_(iy, iz, ix)].copy()

    # ince/yüzey bayrağı (kaynakta)
    dolu = A != 0
    yuzey = dolu.copy()
    yuzey[:-1] &= ~dolu[1:]
    incex = dolu.copy()
    incex[:, :, 1:-1] &= ~dolu[:, :, :-2] & ~dolu[:, :, 2:]
    incez = dolu.copy()
    incez[:, 1:-1, :] &= ~dolu[:, :-2, :] & ~dolu[:, 2:, :]
    ince_tur = np.array([d != 0 and any(p in pal.durumlar[d][0] for p in INCE_ADLAR) for d in range(len(pal.durumlar))])
    bayrak = yuzey | incex | incez | ince_tur[A]
    del yuzey, incex, incez

    en_cok = max(len(l) for l in gx + gy + gz)
    for ky in range(en_cok):
        for kz in range(en_cok):
            for kx in range(en_cok):
                if ky == kz == kx == 0:
                    continue
                bos = B == 0
                if not bos.any():
                    break
                iy, iz, ix = katman(ky, kx, kz)
                aday = A[np.ix_(iy, iz, ix)]
                uygun = bos & (aday != 0) & bayrak[np.ix_(iy, iz, ix)]
                B[uygun] = aday[uygun]
    return B, tx[0], tz[0], ZEMIN_Y + ty[0]


def yarim_temizle(B, pal):
    """Eşi kalmayan iki bloklu (half=upper/lower) blokları sil."""
    ust = np.zeros(len(pal.durumlar), bool)
    alt = np.zeros(len(pal.durumlar), bool)
    for d, (ad, oz) in enumerate(pal.durumlar):
        h = dict(oz).get("half")
        if h == "upper" and "stairs" not in ad and "trapdoor" not in ad:
            ust[d] = True
        if h == "lower" and "stairs" not in ad and "trapdoor" not in ad:
            alt[d] = True
    sil = 0
    for _ in range(2):
        U, L = ust[B], alt[B]
        yalniz_alt = L.copy()
        yalniz_alt[:-1] &= ~U[1:]
        yalniz_alt[-1] = L[-1]
        yalniz_ust = U.copy()
        yalniz_ust[1:] &= ~L[:-1]
        yalniz_ust[0] = U[0]
        m = yalniz_alt | yalniz_ust
        sil += int(m.sum())
        B[m] = 0
    return sil


# --- Yalnız köprü ve üsler + düşme bariyerleri ----------------------------------------------------------------------------

def genislet(m, n=1):
    for _ in range(n):
        r = m.copy()
        r[1:] |= m[:-1]
        r[:-1] |= m[1:]
        r[:, 1:] |= m[:, :-1]
        r[:, :-1] |= m[:, 1:]
        m = r
    return m


def daralt(m, n=1):
    return ~genislet(~m, n)


def delik_doldur(m):
    dis = np.zeros_like(m)
    dis[0, :] = dis[-1, :] = True
    dis[:, 0] = dis[:, -1] = True
    dis &= ~m
    while True:
        y = genislet(dis) & ~m
        if (y == dis).all():
            return ~dis
        dis = y


def tur_dizisi(pal, kosul):
    return np.array([d != 0 and kosul(pal.durumlar[d][0]) for d in range(len(pal.durumlar))])


def ada_kes(B, pal, y0):
    """Köprü + üsler kalır: ayak izi (zemin bandındaki yapı bloklarının kapanışı, delikleri dolu) dışı silinir; tabanın altında
    yalnız güverteye kar dışı bloklarla 6-bağlı olan (ayaklar, kafes, üslerin sarkan kuleleri) AYAK_DIP'e kadar kalır.
    @return ayak izi (z, x)"""
    arazi = tur_dizisi(pal, lambda a: a[10:] in ARAZI)
    kar = tur_dizisi(pal, lambda a: a[10:] in KAR_ARAZI)
    zi = ZEMIN_Y - y0
    yapi = (B != 0) & ~arazi[B]
    iz = delik_doldur(daralt(genislet(yapi[zi - 2:zi + 2].any(0), 2), 2))
    B[:, ~iz] = 0
    t = TABAN - y0
    gec = (B[:t] != 0) & ~kar[B[:t]]
    bag = np.zeros_like(gec)
    bag[t - 1] = gec[t - 1]
    while True:
        y = bag.copy()
        y[:-1] |= bag[1:]
        y[1:] |= bag[:-1]
        y[:, 1:] |= bag[:, :-1]
        y[:, :-1] |= bag[:, 1:]
        y[:, :, 1:] |= bag[:, :, :-1]
        y[:, :, :-1] |= bag[:, :, 1:]
        y &= gec
        if (y == bag).all():
            break
        bag = y
    alt = B[:t]
    alt[~bag] = 0
    B[:max(0, AYAK_DIP - y0)] = 0
    return iz


def dusme_noktalari(B, pal, y0, tohumlar):
    """Yürünebilir alan (tohumlardan 4 yönde: bir blok çıkış, DUSME'ye kadar iniş) ve kenarından girilip DUSME'den derine
    düşülen hücreler {(y, z, x)}: y = adım atılan (ayak) hizası."""
    gecirgen = tur_dizisi(pal, lambda a: any(g in a for g in GECIRGEN) and not a.endswith("_block"))
    yuksek = tur_dizisi(pal, lambda a: any(g in a for g in YUKSEK))
    dolu = (B != 0) & ~gecirgen[B]
    engel = dolu.copy()
    engel[1:] |= yuksek[B[:-1]]
    ny, nz, nx = B.shape

    def serbest(y, z, x):
        return 0 <= y < ny and not engel[y, z, x]

    def durulur(y, z, x):
        return 1 <= y < ny - 1 and dolu[y - 1, z, x] and not yuksek[B[y - 1, z, x]] and serbest(y, z, x) and serbest(y + 1, z, x)

    gorulen, dusme = set(), set()
    kuyruk = []
    for y, z, x in tohumlar:
        while y > 1 and not durulur(y, z, x):
            y -= 1
        gorulen.add((y, z, x))
        kuyruk.append((y, z, x))
    while kuyruk:
        y, z, x = kuyruk.pop()
        for dz, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            z2, x2 = z + dz, x + dx
            if not (0 <= z2 < nz and 0 <= x2 < nx):
                continue
            hedef = None
            if durulur(y + 1, z2, x2) and serbest(y + 2, z, x):  # bir blok çıkış
                hedef = (y + 1, z2, x2)
            elif serbest(y, z2, x2) and serbest(y + 1, z2, x2):  # yürü, gerekirse in
                yy = y
                while yy > 0 and yy > y - DUSME - 1 and not durulur(yy, z2, x2):
                    yy -= 1
                if durulur(yy, z2, x2) and yy >= y - DUSME:
                    hedef = (yy, z2, x2)
                else:
                    dusme.add((y, z2, x2))
            if hedef and hedef not in gorulen:
                gorulen.add(hedef)
                kuyruk.append(hedef)
    return gorulen, dusme


def bariyer_ekle(B, pal, y0, iz, dusme):
    """Düşme hücrelerine BARIYER_BOY boyunda görünmez duvar; ayak izinin dışındaki 8-komşu halkaya tabandan tepeye duvar
    (yetenekle duvar/kule üstüne çıkan da dışarı düşmesin). Yalnız havaya konur. @return konan blok sayısı"""
    b = pal.al("minecraft:barrier", None)
    n = 0
    for y, z, x in dusme:
        for yy in range(y, min(y + BARIYER_BOY, B.shape[0])):
            if B[yy, z, x] == 0:
                B[yy, z, x] = b
                n += 1
    r = genislet(iz) & ~iz
    r |= ((np.roll(np.roll(iz, 1, 0), 1, 1) | np.roll(np.roll(iz, 1, 0), -1, 1) | np.roll(np.roll(iz, -1, 0), 1, 1)
           | np.roll(np.roll(iz, -1, 0), -1, 1)) & ~iz)
    t = TABAN - y0
    kesit = B[t:, r]
    n += int((kesit == 0).sum())
    kesit[kesit == 0] = b
    B[t:, r] = kesit
    return n


# --- Yazma (1.15 parça NBT) ---------------------------------------------------------------------------------------------

def nbt_yaz(ad, deger, tur):
    out = bytearray([tur])
    b = ad.encode()
    out += struct.pack(">H", len(b)) + b
    out += yuk_yaz(deger, tur)
    return bytes(out)


def yuk_yaz(v, t):
    if t == 1:
        return struct.pack(">b", v)
    if t == 3:
        return struct.pack(">i", v)
    if t == 4:
        return struct.pack(">q", v)
    if t == 8:
        b = v.encode()
        return struct.pack(">H", len(b)) + b
    if t == 9:
        et, liste = v
        return bytes([et]) + struct.pack(">i", len(liste)) + b"".join(yuk_yaz(x, et) for x in liste)
    if t == 10:
        return b"".join(nbt_yaz(k, d, tt) for k, (d, tt) in v.items()) + b"\x00"
    if t == 11:
        return struct.pack(">i", len(v)) + struct.pack(">%di" % len(v), *v)
    if t == 12:
        return struct.pack(">i", len(v)) + np.asarray(v, dtype=">i8").tobytes()
    raise ValueError(t)


def paketle(idx, n):
    """1.16 BlockStates: değerler long sınırını aşmaz (long başına 64 // bit değer, düşük bitler önce)."""
    bit = max(4, (n - 1).bit_length())
    her = 64 // bit
    v = np.zeros(-(-4096 // her) * her, np.uint64)
    v[:4096] = idx.astype(np.uint64)
    sh = np.arange(her, dtype=np.uint64) * np.uint64(bit)
    u = np.bitwise_or.reduce(v.reshape(-1, her) << sh[None, :], axis=1)
    return u.view(np.int64)


def parca_nbt(cx, cz, bolumler, pal):
    sec_liste = []
    for sy, blok in bolumler:  # blok: (16 y, 16 z, 16 x) durum kodu
        kodlar, ters = np.unique(blok.reshape(-1), return_inverse=True)
        if kodlar.tolist() == [0]:
            continue
        palet = []
        for d in kodlar:
            ad, oz = pal.durumlar[int(d)]
            c = {"Name": (ad, 8)}
            if oz:
                c["Properties"] = ({k: (v, 8) for k, v in oz}, 10)
            palet.append(c)
        sec_liste.append({"Y": (sy, 1), "Palette": ((10, palet), 9),
                          "BlockStates": (paketle(ters, len(kodlar)), 12)})
    seviye = {
        "xPos": (cx, 3), "zPos": (cz, 3), "LastUpdate": (0, 4), "InhabitedTime": (0, 4), "Status": ("full", 8),
        "isLightOn": (0, 1), "Biomes": ([BIYOM] * 1024, 11), "Sections": ((10, sec_liste), 9),
        "Entities": ((10, []), 9), "TileEntities": ((10, []), 9),
    }
    return nbt_yaz("", {"DataVersion": (DATA_VERSION, 3), "Level": (seviye, 10)}, 10)


def bolge_yaz(parca_veri):
    os.makedirs(os.path.join(CIKTI, "region"), exist_ok=True)
    bolgeler = {}
    for (cx, cz), v in parca_veri.items():
        bolgeler.setdefault((cx >> 5, cz >> 5), {})[(cx & 31, cz & 31)] = v
    for (rx, rz), parcalar_ in bolgeler.items():
        bas = bytearray(8192)
        govde = bytearray()
        sektor = 2
        for (lx, lz), v in sorted(parcalar_.items()):
            sik = zlib.compress(v)
            kayit = struct.pack(">IB", len(sik) + 1, 2) + sik
            kayit += b"\x00" * ((-len(kayit)) % 4096)
            n = len(kayit) // 4096
            i = lx + lz * 32
            bas[i * 4:i * 4 + 4] = struct.pack(">I", (sektor << 8) | n)
            govde += kayit
            sektor += n
        with open(os.path.join(CIKTI, "region", f"r.{rx}.{rz}.mca"), "wb") as f:
            f.write(bas + govde)
    return len(bolgeler)


# --- Önizleme -----------------------------------------------------------------------------------------------------------

def onizleme(B, pal, ad):
    from PIL import Image
    import hashlib
    renk = np.zeros((len(pal.durumlar), 3), np.float32)
    for d, (a, _) in enumerate(pal.durumlar):
        h = hashlib.md5(a.encode()).digest()
        renk[d] = (80 + h[0] // 3, 80 + h[1] // 3, 80 + h[2] // 3)
    for a, c in {"white_concrete_powder": (236, 240, 244), "snow_block": (248, 250, 250), "snow": (248, 250, 250),
                 "stone_bricks": (118, 118, 118), "polished_diorite": (192, 193, 194), "smooth_stone": (162, 162, 162),
                 "magenta_concrete_powder": (196, 92, 186), "purple_concrete": (98, 34, 156), "white_concrete": (214, 220, 224),
                 "polished_andesite": (134, 137, 136), "stone": (112, 112, 112), "dirt": (120, 86, 58),
                 "blue_wool": (53, 57, 157), "red_wool": (160, 39, 34), "light_blue_wool": (58, 175, 217),
                 "orange_wool": (240, 118, 19)}.items():
        for d, (n, _) in enumerate(pal.durumlar):
            if n == "minecraft:" + a:
                renk[d] = c
    dolu = B != 0
    for d, (n, _) in enumerate(pal.durumlar):
        if n == "minecraft:barrier":
            dolu &= B != d  # görünmez
    ny = B.shape[0]
    ust = np.where(dolu.any(0), ny - 1 - np.argmax(dolu[::-1], axis=0), -1)
    ids = np.take_along_axis(B, np.clip(ust, 0, None)[None], 0)[0]
    c = renk[ids] * (0.45 + 0.55 * (np.clip(ust, 0, None) / max(1, ny - 1)))[..., None]
    c[ust < 0] = (18, 18, 26)
    os.makedirs(ONIZLEME, exist_ok=True)
    Image.fromarray(c.astype(np.uint8)).resize((B.shape[2] * 3, B.shape[1] * 3), Image.NEAREST).save(
        os.path.join(ONIZLEME, ad + "_ustten.png"))
    B = np.where(dolu, B, 0)
    on = np.argmax(dolu, axis=2)
    ids = np.take_along_axis(B, on[..., None], 2)[..., 0]
    c = renk[ids] * (1.0 - 0.5 * on / B.shape[2])[..., None]
    c[~dolu.any(2)] = (18, 18, 26)
    Image.fromarray(c[::-1].astype(np.uint8)).resize((B.shape[1] * 3, ny * 3), Image.NEAREST).save(
        os.path.join(ONIZLEME, ad + "_yandan.png"))


def main():
    pal = Palet()
    print("kaynak okunuyor...")
    A = kaynak_oku(pal)
    kirmizi_ucu(A, pal)
    print("ölçekleniyor...", A.shape)
    B, x0, z0, y0 = olcekle(A, pal)
    del A
    sil = yarim_temizle(B, pal)
    iz = ada_kes(B, pal, y0)
    sil += yarim_temizle(B, pal)
    tohum = []
    for uz in (-135, 135):  # üslerin doğma noktaları (harita_aram.json usler; yerel x 1280 = kaynak x 0)
        tohum.append((ZEMIN_Y + 3 - y0, (uz if uz < 0 else uz - 1) - z0, -x0))
    yurunen, dusme = dusme_noktalari(B, pal, y0, tohum)
    nb = bariyer_ekle(B, pal, y0, iz, dusme)
    print(f"ayak izi {int(iz.sum())} sütun; yürünen {len(yurunen)} hücre, düşme noktası {len(dusme)}, bariyer {nb} blok")
    os.makedirs(ONIZLEME, exist_ok=True)
    with open(os.path.join(ONIZLEME, "dusme.txt"), "w", encoding="utf-8") as f:  # bariyer konan düşme noktaları (dünya x y z)
        for y, z, x in sorted(dusme, key=lambda k: (k[1], k[2])):
            f.write(f"{MERKEZ_X + x0 + x} {y0 + y} {z0 + z}\n")
    print(f"hedef {B.shape} (y {y0}..{y0 + B.shape[0] - 1}, x {MERKEZ_X + x0}.., z {z0}..), dolu {int((B != 0).sum())}, "
          f"eşsiz yarım silindi {sil}")
    onizleme(B, pal, "aram")
    # dünya koordinatına yerleştir: (y, z, x) -> 16'lık bölümler
    wx0, wz0 = MERKEZ_X + x0, z0
    ny, nz, nx = B.shape
    cx0, cx1 = wx0 >> 4, (wx0 + nx - 1) >> 4
    cz0, cz1 = wz0 >> 4, (wz0 + nz - 1) >> 4
    parca_veri = {}
    for cx in range(cx0, cx1 + 1):
        for cz in range(cz0, cz1 + 1):
            bolumler = []
            for sy in range(0, 16):
                blok = np.zeros((16, 16, 16), np.int32)
                for yy in range(16):
                    y = sy * 16 + yy - y0
                    if not 0 <= y < ny:
                        continue
                    za, xa = cz * 16 - wz0, cx * 16 - wx0
                    zs = slice(max(za, 0), min(za + 16, nz))
                    xs = slice(max(xa, 0), min(xa + 16, nx))
                    if zs.start >= zs.stop or xs.start >= xs.stop:
                        continue
                    blok[yy, zs.start - za:zs.stop - za, xs.start - xa:xs.stop - xa] = B[y, zs, xs]
                if blok.any():
                    bolumler.append((sy, blok))
            if bolumler:
                parca_veri[(cx, cz)] = parca_nbt(cx, cz, bolumler, pal)
    n = bolge_yaz(parca_veri)
    print(f"{len(parca_veri)} parça, {n} bölge dosyası -> {CIKTI}; yerel alan x {wx0}..{wx0 + nx - 1}, z {wz0}..{wz0 + nz - 1}")


if __name__ == "__main__":
    main()

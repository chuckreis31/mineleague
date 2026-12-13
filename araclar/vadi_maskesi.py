"""
Vadi maskesi: hazir haritanin (sr.bin) gercek dunyaya kurulurken insa edilen / temizlenen / korunan sutunlari (Ar-Ge 13).

  python araclar/vadi_maskesi.py --icerik=lol            maske.bin + araclar/vadi_maskesi_onizleme.png
  python araclar/vadi_maskesi.py --icerik=lol --kontrol  yalniz uret ve karsilastir (dosya yazmaz; jar'daki maske guncel mi)
Paket, maske, yama, cerceve, usler ve nexuslar setin harita tanimindan (parcalar.harita_tanimi).

Olcum cercevesi (VadiYerlesimi.YEREL_ALAN, yerel x -56..232, z -76..212, 289x289) aynen kalir; maske onun icindeki
sutun kumesidir. Kare alan, haritanin bos iki kosesini (KD (232,-76), GB (-56,212)) de temizleyip Vadi'nin dis sus halkasini
koyuyordu (kullanici, 20 Kasim 2026: "haritayi cok gereksiz yere bozuyor"); maske haritanin gercek dis hattini izler.

Kurallar (sirayla; yamali harita uzerinde, bkz. vadi_haritasi/yama.json):
  1. Zemin: sutunun en ust dolu blogu (yaprak, kutuk, ot/cicek, hali sayilmaz).
  2. Icerik (zeminin en cok 3 blok altindan yukarisi; haritanin dibine gomulu gri yun / cam dolgulari sayilmaz):
     - temel: yol (toprak yol, cakil, kaba toprak), bariyer, su/lav;
     - yapi: hali, beton/beton tozu, pismis kil, yapi tasi (tugla, andezit, duz tas, duvar).
     Sus = cimen/toprak/tas tepeleri, yun ve tas levha kayaliklari, renkli cam, agaclar: icerik degil.
  2b. Kucuk temel kumeleri (birbirine KUME_YAKIN bloktan uzak, KUME_EN_AZ sutundan az) sus halkasindaki patikadir, atilir;
     usun kendisindeki (nexustan USUN_YARICAPI) kumeler kalir. Sonra olcum noktalari (VadiNoktalari) temel olur: iki usun
     dogma platformu (US_YARICAP), nexuslar (NEXUS_YARICAP), yamanin tasidigi yapilarin yeni yeri.
  3. Cekirdek: temelin kapanisi (CEKIRDEK blok genislet, disaridan tasma doldurmayla delikleri kapat, CEKIRDEK daralt):
     yollarin arasi, ormanlar, nehir.
  4. Govde: cekirdek + cekirdege YAKIN_YAPI bloktan yakin yapi sutunlari (alanin cevre duvari, kuleler; uzaktaki yapi
     kalintilari sus); KAPAMA ile kapatilip PAY blok pay birakilir.
  5. Yumusatma: YUMUSAK yaricapli daire ortalamasi >= 0.5; temel + EN_AZ_PAY yine icinde (garanti), delik doldurulur.
  6. Dis bosluk: haritanin adasini cevreleyen bosluk tabani (zemin <= BOSLUK_Y) disaridan ulasilabiliyorsa maskeden cikar
     (yerine dogal arazi; yoksa kenarda 9 blok derin cukur kalirdi). Uslerin cevresi (US_KORU: cesme ve kosedeki yay) haric.
  7. Agaclar: kutugu maskede olan agacin taci (kutugune en yakin yapraklar) maskeye eklenir (yarim agac kalmaz); kutugu
     disarida kalan agacin maskeye tasan yapraklari "budanir" (ikinci katman: bu sutunlarda zeminin ustundeki yaprak/kutuk
     konmaz, hava).
  8. Tek parca: tac eklemesinden kopuk kalan adaciklar atilir (dis hat tek halka). Sonuc YEREL_ALAN icinde (izgara o kutu).

Dosya (maske.bin, jar'a girer, commit edilir): "VMK1", int x0, int z0, int genislik, int derinlik, int katman sayisi,
sonra her katman icin genislik*derinlik bit (satir = z, sutun = x; bayt icinde dusuk bit once). Katman 0 = maske, katman 1 =
budama. Istemci ve sunucu ayni dosyayi okur (VadiMaskesi).
"""
import gzip
import io
import math
import os
import struct
import sys
import zlib

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import parcalar as P  # noqa: E402

KOK = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
TANIM = P.harita_tanimi()
PAKET = str(P.HARITA_KLASORU / TANIM["paket"])
# Okunan yükseklik bandı (SR ve gri kutu y 0..31; havada kurulan hazır ARAM haritasında zemin ve üstü: arac.maskeBandi)
BANT = tuple(TANIM.get("arac", {}).get("maskeBandi", [0, 31]))
CIKTI = str(P.HARITA_KLASORU / TANIM["maske"])
ONIZLEME = os.path.join(KOK, "araclar", "vadi_maskesi_onizleme.png")

# Harita tanımının çerçevesi (VadiYerlesimi.YEREL_ALAN; yerel, kapsayan)
AX0, AZ0, AX1, AZ1 = TANIM["cerceve"]["min"][0], TANIM["cerceve"]["min"][2], TANIM["cerceve"]["max"][0], TANIM["cerceve"]["max"][2]
W, H = AX1 - AX0 + 1, AZ1 - AZ0 + 1

CEKIRDEK = 20
YAKIN_YAPI = 12
KAPAMA = 8
PAY = 3
YUMUSAK = 4
BOSLUK_Y = 4
KUME_YAKIN = 8
KUME_EN_AZ = 1500
USUN_YARICAPI = 70
US_KORU = 28
EN_AZ_PAY = 2
US_YARICAP = 22
NEXUS_YARICAP = 10
# Harita tanımının üsleri ve nexusları (VadiNoktalari.vadiHaritasi(); yerel)
USLER = [(TANIM["usler"][t]["x"], TANIM["usler"][t]["z"]) for t in ("mavi", "kirmizi")]
NEXUSLAR = [(TANIM["nexuslar"][t]["x"], TANIM["nexuslar"][t]["z"]) for t in ("mavi", "kirmizi")]
AGAC_YARICAP = 6


# --- Paket okuma (1.16 NBT) ---------------------------------------------------------------------------------------------

def nbt_oku(b):
    s = io.BytesIO(b)
    rd = s.read

    def yuk(t):
        if t == 1: return struct.unpack(">b", rd(1))[0]
        if t == 2: return struct.unpack(">h", rd(2))[0]
        if t == 3: return struct.unpack(">i", rd(4))[0]
        if t == 4: return struct.unpack(">q", rd(8))[0]
        if t == 5: return struct.unpack(">f", rd(4))[0]
        if t == 6: return struct.unpack(">d", rd(8))[0]
        if t == 7:
            n = struct.unpack(">i", rd(4))[0]
            return rd(n)
        if t == 8:
            n = struct.unpack(">H", rd(2))[0]
            return rd(n).decode("utf-8", "replace")
        if t == 9:
            et = rd(1)[0]
            n = struct.unpack(">i", rd(4))[0]
            return [yuk(et) for _ in range(n)]
        if t == 10:
            d = {}
            while True:
                et = rd(1)[0]
                if et == 0:
                    return d
                n = struct.unpack(">H", rd(2))[0]
                ad = rd(n).decode("utf-8", "replace")
                d[ad] = yuk(et)
        if t == 11:
            n = struct.unpack(">i", rd(4))[0]
            return struct.unpack(">%di" % n, rd(4 * n))
        if t == 12:
            n = struct.unpack(">i", rd(4))[0]
            return struct.unpack(">%dQ" % n, rd(8 * n))
        raise ValueError("NBT turu %d" % t)

    t = rd(1)[0]
    n = struct.unpack(">H", rd(2))[0]
    rd(n)
    return yuk(t)


def palet_adi(p):
    """Bölüm paletindeki blok adı (ad alanısız). 1.16: {"Name", "Properties"}. 26.3: düz metin; karışık listede metin
    {"": metin} olarak sarılır, durumlu blok {"id", "properties"} (varsayılan durum yazılmaz)."""
    if isinstance(p, dict):
        p = p.get("Name") or p.get("id") or p.get("", "")
    return p.split("[", 1)[0].split(":", 1)[-1]


def paket_oku(yol=PAKET):
    """Yerel sutun (x, z) -> {y: blok adi} (yalniz hava olmayanlar, y BANT icinde; varsayilan 0..31)."""
    sutun = {}
    with open(yol, "rb") as f:
        if f.read(4) != b"SRV1":
            raise SystemExit("bozuk paket: " + yol)
        n = struct.unpack(">i", f.read(4))[0]
        for _ in range(n):
            cx, cz, sik, ln = struct.unpack(">iibi", f.read(13))
            veri = f.read(ln)
            ham = gzip.decompress(veri) if sik == 1 else zlib.decompress(veri) if sik == 2 else veri
            kok = nbt_oku(ham)
            if "Level" in kok:  # 1.16 (SR paketi)
                bolumler = [(sec["Y"], sec.get("Palette"), sec.get("BlockStates")) for sec in kok["Level"].get("Sections", [])]
            else:  # 26.3'ün kendi kaydettiği parça (Iron Vale gri kutusu, GriKutuInsaTest)
                bolumler = [(sec["Y"], sec.get("block_states", {}).get("palette"), sec.get("block_states", {}).get("data"))
                            for sec in kok.get("sections", [])]
            for y0, palet, bs in bolumler:
                if not palet or y0 < BANT[0] >> 4 or y0 > BANT[1] >> 4:
                    continue
                pal = [palet_adi(p) for p in palet]
                if bs is None:  # tek bloklu bölüm
                    if pal[0] in ("air", "cave_air", "void_air"):
                        continue
                    for i in range(4096):
                        x, z, y = i & 15, (i >> 4) & 15, (i >> 8) + y0 * 16
                        if not BANT[0] <= y <= BANT[1]:
                            continue
                        sutun.setdefault((cx * 16 + x, cz * 16 + z), {})[y] = pal[0]
                    continue
                bit = max(4, (len(pal) - 1).bit_length())
                her = 64 // bit
                m = (1 << bit) - 1
                for i in range(4096):
                    ad = pal[(bs[i // her] >> ((i % her) * bit)) & m]
                    if ad in ("air", "cave_air", "void_air"):
                        continue
                    x, z, y = i & 15, (i >> 4) & 15, (i >> 8) + y0 * 16
                    if not BANT[0] <= y <= BANT[1]:
                        continue
                    sutun.setdefault((cx * 16 + x, cz * 16 + z), {})[y] = ad
    return sutun


# --- Harita yamasi (vadi_haritasi/yama.json; Java'da VadiPaketi ayni kurali uygular) -----------------------------------

# Ek haritanin (Ar-Ge 26) yamasi yoksa SR'nin yama.json'u okunmamali: tanimda "yama" yoksa yama yok
YAMA = str(P.HARITA_KLASORU / TANIM["yama"]) if TANIM.get("yama") else ""


def yama_oku(anahtar="tasimalar"):
    import json
    if not os.path.exists(YAMA):
        return []
    with open(YAMA, encoding="utf-8") as f:
        return json.load(f).get(anahtar, [])


def yama_uygula(sutun):
    """Tasimalari sutun modeline uygular (yalniz blok adlari; durumlari Java tasir)."""
    for t in yama_oku():
        x0, y0, z0, x1, y1, z1 = t["kutu"]
        dx, dy, dz = t["oteleme"]
        adlar = {b.split(":", 1)[-1] for b in t["bloklar"]}
        kaldir = {b.split(":", 1)[-1] for b in t.get("hedefteKaldir", [])}
        tasinan = []
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                d = sutun.get((x, z), {})
                for y in range(y0, y1 + 1):
                    if d.get(y) in adlar:
                        tasinan.append((x, y, z, d.pop(y)))
        for x in range(x0 + dx, x1 + dx + 1):
            for z in range(z0 + dz, z1 + dz + 1):
                d = sutun.get((x, z), {})
                for y in range(y0 + dy, y1 + dy + 1):
                    if d.get(y) in kaldir:
                        del d[y]
        for x, y, z, a in tasinan:
            sutun.setdefault((x + dx, z + dz), {})[y + dy] = a
    # Dolgular: kutulardaki sutunlarda y0..y1 arasindaki hava -> blok (VadiPaketi.Dolgu)
    for d in yama_oku("dolgular"):
        ad = d["blok"].split(":", 1)[-1]
        y0, y1 = d["y"]
        for x0, z0, x1, z1 in d["kutular"]:
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    s = sutun.setdefault((x, z), {})
                    for y in range(y0, y1 + 1):
                        s.setdefault(y, ad)


def yama_noktalari():
    """Tasinan yapilarin yeni yeri maskede kalsin: (merkez, yaricap)."""
    l = []
    for t in yama_oku():
        x0, y0, z0, x1, y1, z1 = t["kutu"]
        dx, dy, dz = t["oteleme"]
        l.append((((x0 + x1 + 1) / 2 + dx, (z0 + z1 + 1) / 2 + dz), max(x1 - x0, z1 - z0) / 2 + 4))
    return l


# --- Blok siniflari ------------------------------------------------------------------------------------------------------

BITKI = {"tall_grass", "large_fern", "grass", "short_grass", "fern", "poppy", "allium", "dandelion", "cornflower", "blue_orchid",
         "oxeye_daisy", "azure_bluet", "orange_tulip", "red_tulip", "white_tulip", "pink_tulip", "brown_mushroom", "red_mushroom",
         "sweet_berry_bush", "dead_bush", "sea_pickle", "lily_pad", "vine", "snow"}


def agac(a):
    return a.endswith("_leaves") or a.endswith("_log") or a.endswith("_wood")


def kutuk(a):
    return a.endswith("_log") or a.endswith("_wood")


def zemin_sayilmaz(a):
    return agac(a) or a in BITKI or a.endswith("_carpet")


def icerik(a):
    if a in ("grass_path", "dirt_path", "gravel", "coarse_dirt", "barrier", "water", "lava"):
        return True
    if a.endswith("_carpet") or a.endswith("_concrete") or a.endswith("_concrete_powder") or a.endswith("terracotta"):
        return True
    if "brick" in a or "andesite" in a or "smooth_stone" in a or a.endswith("_wall"):
        return True
    return False


def temel_icerik(a):
    return a in ("grass_path", "dirt_path", "gravel", "coarse_dirt", "barrier", "water", "lava")


def zemin_y(d):
    for y in sorted(d, reverse=True):
        if not zemin_sayilmaz(d[y]):
            return y
    return -1


# --- Izgara yardimcilari (saf Python; numpy yok) ------------------------------------------------------------------------

def bos_izgara(v=False):
    return [[v] * W for _ in range(H)]


def edt_kare(izg):
    """Her hucrenin en yakin True hucreye kare Oklid uzakligi (Felzenszwalb-Huttenlocher; izgara disi True degil)."""
    INF = 10 ** 12
    g = [[0 if izg[z][x] else INF for x in range(W)] for z in range(H)]

    def bir_boyut(f):
        n = len(f)
        d = [0] * n
        v = [0] * n
        zz = [0.0] * (n + 1)
        k = 0
        v[0] = 0
        zz[0] = -float("inf")
        zz[1] = float("inf")
        for q in range(1, n):
            while True:
                p = v[k]
                s = ((f[q] + q * q) - (f[p] + p * p)) / (2 * q - 2 * p)
                if s <= zz[k]:
                    k -= 1
                    if k < 0:
                        k = 0
                        break
                    continue
                break
            k += 1
            v[k] = q
            zz[k] = s
            zz[k + 1] = float("inf")
        k = 0
        for q in range(n):
            while zz[k + 1] < q:
                k += 1
            d[q] = (q - v[k]) ** 2 + f[v[k]]
        return d

    # once sutunlar (z), sonra satirlar (x)
    for x in range(W):
        kol = [g[z][x] for z in range(H)]
        if all(c >= INF for c in kol):
            continue
        kol = bir_boyut(kol)
        for z in range(H):
            g[z][x] = kol[z]
    for z in range(H):
        if all(c >= INF for c in g[z]):
            continue
        g[z] = bir_boyut(g[z])
    return g


def genislet(izg, r):
    d = edt_kare(izg)
    r2 = r * r
    return [[d[z][x] <= r2 for x in range(W)] for z in range(H)]


def daralt(izg, r, kenar_disari=True):
    ters = [[not c for c in satir] for satir in izg]
    d = edt_kare(ters)
    r2 = r * r
    # kenar_disari: izgaranin disi "disari" sayilir (kenara r'den yakin hucre de daralir); kapatmada sayilmaz (genisletme
    # izgara disina tasamadigi icin kenar bos sanilirdi)
    return [[izg[z][x] and d[z][x] > r2 and (not kenar_disari or min(x, z, W - 1 - x, H - 1 - z) >= r) for x in range(W)]
            for z in range(H)]


def delik_doldur(izg):
    """Disaridan (izgara kenarindan) ulasilamayan bos hucreler doldurulur."""
    dis = bos_izgara(False)
    yigin = []
    for x in range(W):
        for z in (0, H - 1):
            if not izg[z][x] and not dis[z][x]:
                dis[z][x] = True
                yigin.append((x, z))
    for z in range(H):
        for x in (0, W - 1):
            if not izg[z][x] and not dis[z][x]:
                dis[z][x] = True
                yigin.append((x, z))
    while yigin:
        x, z = yigin.pop()
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            a, b = x + dx, z + dz
            if 0 <= a < W and 0 <= b < H and not izg[b][a] and not dis[b][a]:
                dis[b][a] = True
                yigin.append((a, b))
    return [[not dis[z][x] for x in range(W)] for z in range(H)]


def yumusat(izg, r):
    """r yaricapli daire icindeki True orani >= 0.5 (izgara disi False)."""
    ofs = [(dx, dz) for dx in range(-r, r + 1) for dz in range(-r, r + 1) if dx * dx + dz * dz <= r * r]
    n = len(ofs)
    # satir onekleri ile hizli: her dz icin yatay yarim genislik
    yari = {}
    for dz in range(-r, r + 1):
        yari[dz] = int(math.isqrt(r * r - dz * dz))
    onek = []
    for z in range(H):
        s = [0] * (W + 1)
        for x in range(W):
            s[x + 1] = s[x] + (1 if izg[z][x] else 0)
        onek.append(s)
    sonuc = bos_izgara(False)
    for z in range(H):
        for x in range(W):
            t = 0
            for dz in range(-r, r + 1):
                b = z + dz
                if b < 0 or b >= H:
                    continue
                h = yari[dz]
                a0, a1 = max(0, x - h), min(W - 1, x + h)
                t += onek[b][a1 + 1] - onek[b][a0]
            sonuc[z][x] = 2 * t >= n
    return sonuc


def birlesim(a, b):
    return [[a[z][x] or b[z][x] for x in range(W)] for z in range(H)]


# --- Maske ---------------------------------------------------------------------------------------------------------------

def maske_dolu(sutun):
    """Kural "dolu" (harita.json arac.maskeKurali; Iron Vale gri kutusu): dış süs halkası yok, haritanın her dolu sütunu
    maskede, budama yok. Paket zaten oyun alanının kendisidir (araclar/gri_kutu.py)."""
    zemin = {}
    m = bos_izgara(False)
    for z in range(H):
        for x in range(W):
            d = sutun.get((x + AX0, z + AZ0), {})
            zemin[(x, z)] = zemin_y(d)
            m[z][x] = bool(d)
    m = delik_doldur(m)  # köprü haritasında güverte ile yan kuleler arası boşluk da Vadi (ulti hattı orada bitmesin)
    return m, m, bos_izgara(False), zemin  # ic, maske, budama, zemin


def maske_uret(sutun):
    if TANIM.get("arac", {}).get("maskeKurali") == "dolu":
        return maske_dolu(sutun)
    zemin = {}
    temel = bos_izgara(False)
    yapi = bos_izgara(False)
    for z in range(H):
        for x in range(W):
            d = sutun.get((x + AX0, z + AZ0), {})
            zy = zemin_y(d)
            zemin[(x, z)] = zy
            for y, a in d.items():
                if y >= zy - 3 and icerik(a):
                    if temel_icerik(a):
                        temel[z][x] = True
                    else:
                        yapi[z][x] = True
    # 2b. alanin disinda kalan kucuk yol/su kumeleri (sus halkasindaki patikalar) temel sayilmaz
    temel = buyuk_kumeler(temel, KUME_YAKIN, KUME_EN_AZ, us_bolgesi)
    for (px, pz), r in [(p, US_YARICAP) for p in USLER] + [(p, NEXUS_YARICAP) for p in NEXUSLAR] + [(p, r) for p, r in yama_noktalari()]:
        for z in range(H):
            for x in range(W):
                if (x + AX0 + 0.5 - px) ** 2 + (z + AZ0 + 0.5 - pz) ** 2 <= r * r:
                    temel[z][x] = True
    # 3. cekirdek: temel icerigin kapanisi (yollarin arasi, ormanlar, nehir)
    cekirdek = daralt(delik_doldur(genislet(temel, CEKIRDEK)), CEKIRDEK, kenar_disari=False)
    # 4. cekirdege YAKIN_YAPI bloktan yakin yapi sutunlari (alanin cevre duvari, kuleler); uzaktakiler sus
    d = edt_kare(cekirdek)
    sinir = YAKIN_YAPI * YAKIN_YAPI
    govde = [[cekirdek[z][x] or (yapi[z][x] and d[z][x] <= sinir) for x in range(W)] for z in range(H)]
    m = daralt(delik_doldur(genislet(govde, KAPAMA)), KAPAMA - PAY, kenar_disari=False)
    # 5. yumusatma + garanti (temel icerik + EN_AZ_PAY) + delik
    m = yumusat(m, YUMUSAK)
    m = delik_doldur(birlesim(m, genislet(temel, EN_AZ_PAY)))
    # 6. dis bosluk: haritanin adasini cevreleyen bosluk tabani (zemin <= BOSLUK_Y, ustunde bir sey yok) disaridan ulasilabiliyorsa
    # maskeden cikar: yerine dogal arazi kalir (yoksa kenarda Vadi'nin 9 blok derin cukuru acilirdi)
    m = dis_boslugu_soy(m, zemin)
    m = delik_doldur(birlesim(yumusat(m, 2), dis_boslugu_soy(genislet(temel, EN_AZ_PAY), zemin)))
    m = dis_boslugu_soy(m, zemin)
    # 7. agaclar
    budama = agaclar(sutun, zemin, m)
    # 8. tek parca: tac eklemesinden kalan kopuk adacilar atilir (dis hat tek halka)
    m = en_buyuk_parca(m)
    budama = [[budama[z][x] and m[z][x] for x in range(W)] for z in range(H)]
    ic = [[temel[z][x] or yapi[z][x] for x in range(W)] for z in range(H)]
    return ic, m, budama, zemin


def us_ici(x, z):
    """Usun dogma platformu ve kosedeki yay (cesmenin boslugu dahil): dis bosluk soyulmaz."""
    return any((x + AX0 + 0.5 - px) ** 2 + (z + AZ0 + 0.5 - pz) ** 2 <= US_KORU * US_KORU for px, pz in USLER)


def us_bolgesi(x, z):
    """Usun kendisi (nexus cevresi, USUN_YARICAPI): oradaki kumeler kucuk de olsa kalir."""
    return any((x + AX0 + 0.5 - px) ** 2 + (z + AZ0 + 0.5 - pz) ** 2 <= USUN_YARICAPI ** 2 for px, pz in NEXUSLAR)


def buyuk_kumeler(izg, yakin, en_az, koru=None):
    """Birbirine 'yakin' bloktan yakin hucreler bir kume; en_az hucreden kucuk kumeler silinir (koru'ya degen kalir)."""
    g = genislet(izg, yakin)
    kume = [[-1] * W for _ in range(H)]
    boy = []
    for z0 in range(H):
        for x0 in range(W):
            if not g[z0][x0] or kume[z0][x0] >= 0:
                continue
            k = len(boy)
            n = 0
            korunur = False
            yigin = [(x0, z0)]
            kume[z0][x0] = k
            while yigin:
                x, z = yigin.pop()
                if izg[z][x]:
                    n += 1
                    if koru is not None and not korunur and koru(x, z):
                        korunur = True
                for dx in (-1, 0, 1):
                    for dz in (-1, 0, 1):
                        a, b = x + dx, z + dz
                        if 0 <= a < W and 0 <= b < H and g[b][a] and kume[b][a] < 0:
                            kume[b][a] = k
                            yigin.append((a, b))
            boy.append(en_az if korunur else n)
    return [[izg[z][x] and boy[kume[z][x]] >= en_az for x in range(W)] for z in range(H)]


def en_buyuk_parca(m):
    """Yalniz en buyuk 4-komsulu maske parcasi kalir."""
    etiket = [[-1] * W for _ in range(H)]
    boy = []
    for z0 in range(H):
        for x0 in range(W):
            if not m[z0][x0] or etiket[z0][x0] >= 0:
                continue
            k = len(boy)
            etiket[z0][x0] = k
            yigin = [(x0, z0)]
            n = 0
            while yigin:
                x, z = yigin.pop()
                n += 1
                for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    a, b = x + dx, z + dz
                    if 0 <= a < W and 0 <= b < H and m[b][a] and etiket[b][a] < 0:
                        etiket[b][a] = k
                        yigin.append((a, b))
            boy.append(n)
    if not boy:
        return m
    en = max(range(len(boy)), key=lambda i: boy[i])
    return [[etiket[z][x] == en for x in range(W)] for z in range(H)]


def dis_boslugu_soy(m, zemin):
    """Maskenin disindan, bosluk tabani sutunlari uzerinden ulasilan maske sutunlarini cikarir (us cevresi haric)."""
    bos = [[zemin[(x, z)] <= BOSLUK_Y and not us_ici(x, z) for x in range(W)] for z in range(H)]
    gorulen = bos_izgara(False)
    yigin = []
    for z in range(H):
        for x in range(W):
            kenarda = x == 0 or z == 0 or x == W - 1 or z == H - 1
            if not m[z][x] or (kenarda and bos[z][x]):
                gorulen[z][x] = True
                yigin.append((x, z))
    while yigin:
        x, z = yigin.pop()
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            a, b = x + dx, z + dz
            if 0 <= a < W and 0 <= b < H and not gorulen[b][a] and m[b][a] and bos[b][a]:
                gorulen[b][a] = True
                yigin.append((a, b))
    return [[m[z][x] and not (gorulen[z][x] and bos[z][x]) for x in range(W)] for z in range(H)]


def agaclar(sutun, zemin, m):
    """Kutugu maskede olan agacin tacini maskeye ekler; kutugu disaridakinin maskeye tasan yapraklarini budar."""
    kutukler = []  # (x, z) izgara
    for z in range(H):
        for x in range(W):
            d = sutun.get((x + AX0, z + AZ0), {})
            zy = zemin[(x, z)]
            if any(y > zy and kutuk(a) for y, a in d.items()):
                kutukler.append((x, z))
    kutuk_ici = {k: m[k[1]][k[0]] for k in kutukler}
    # kova: yakin kutuk aramasi
    kova = {}
    for k in kutukler:
        kova.setdefault((k[0] // 8, k[1] // 8), []).append(k)

    def en_yakin(x, z):
        en, ed = None, AGAC_YARICAP * AGAC_YARICAP + 1
        for bx in range(x // 8 - 1, x // 8 + 2):
            for bz in range(z // 8 - 1, z // 8 + 2):
                for k in kova.get((bx, bz), ()):
                    dd = (k[0] - x) ** 2 + (k[1] - z) ** 2
                    if dd < ed:
                        en, ed = k, dd
        return en

    ekle = []
    budama = bos_izgara(False)
    for z in range(H):
        for x in range(W):
            d = sutun.get((x + AX0, z + AZ0), {})
            zy = zemin[(x, z)]
            if not any(y > zy and agac(a) for y, a in d.items()):
                continue
            k = en_yakin(x, z)
            icte = kutuk_ici.get(k, m[z][x]) if k is not None else m[z][x]
            if icte and not m[z][x]:
                ekle.append((x, z))
            elif not icte and m[z][x]:
                budama[z][x] = True
    for x, z in ekle:
        m[z][x] = True
    return budama


# --- Dosya ----------------------------------------------------------------------------------------------------------------

def bitler(izg):
    b = bytearray((W * H + 7) // 8)
    for z in range(H):
        for x in range(W):
            if izg[z][x]:
                i = z * W + x
                b[i >> 3] |= 1 << (i & 7)
    return bytes(b)


def dosya_baytlari(m, budama):
    return b"VMK1" + struct.pack(">iiiii", AX0, AZ0, W, H, 2) + bitler(m) + bitler(budama)


def onizleme(sutun, ic, m, budama, zemin, yol):
    from PIL import Image, ImageDraw
    renk = {"grass_block": (96, 156, 64), "dirt": (121, 85, 58), "stone": (110, 110, 110), "grass_path": (190, 160, 90),
            "gray_wool": (140, 140, 140), "water": (50, 90, 220), "cyan_stained_glass": (60, 180, 190), "stone_slab": (150, 150, 150),
            "light_gray_carpet": (170, 170, 170), "green_carpet": (80, 120, 40), "brown_concrete_powder": (120, 85, 55)}
    O = 3
    sol = Image.new("RGB", (W, H))
    for z in range(H):
        for x in range(W):
            d = sutun.get((x + AX0, z + AZ0), {})
            if not d:
                c = (0, 0, 0)
            else:
                y = max(d)
                a = d[y]
                if a.endswith("_leaves"):
                    c = (34, 80, 40)
                elif a.endswith("_log") or a.endswith("_wood"):
                    c = (90, 60, 30)
                else:
                    c = renk.get(a, (160, 120, 160) if icerik(a) else (120, 140, 100))
                k = 0.6 + 0.4 * min(1.0, y / 24)
                c = tuple(int(v * k) for v in c)
            sol.putpixel((x, z), c)
    sag = sol.copy()
    for z in range(H):
        for x in range(W):
            c = sag.getpixel((x, z))
            if not m[z][x]:
                c = tuple(int(v * 0.25) for v in c)
            elif budama[z][x]:
                c = (min(255, c[0] + 120), c[1], c[2])
            if ic[z][x] and m[z][x]:
                pass
            sag.putpixel((x, z), c)
    # maske kenari
    for z in range(H):
        for x in range(W):
            if m[z][x] and any(not (0 <= x + dx < W and 0 <= z + dz < H) or not m[z + dz][x + dx]
                               for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                sag.putpixel((x, z), (255, 230, 0))
    img = Image.new("RGB", (W * 2 * O + 30, H * O + 40), (20, 20, 24))
    img.paste(sol.resize((W * O, H * O), Image.NEAREST), (10, 30))
    img.paste(sag.resize((W * O, H * O), Image.NEAREST), (W * O + 20, 30))
    dr = ImageDraw.Draw(img)
    n = sum(sum(1 for c in s if c) for s in m)
    dr.text((10, 8), "paket kusbakisi (YEREL_ALAN %dx%d)" % (W, H), fill=(255, 255, 255))
    dr.text((W * O + 20, 8), "maske: %d sutun = %%%.1f (sari kenar; karartilan dokunulmaz, kirmizi budama)" % (n, 100 * n / (W * H)),
            fill=(255, 255, 255))
    img.save(yol)


def main():
    kontrol = "--kontrol" in sys.argv
    sutun = paket_oku()
    yama_uygula(sutun)
    ic, m, budama, zemin = maske_uret(sutun)
    veri = dosya_baytlari(m, budama)
    n = sum(sum(1 for c in s if c) for s in m)
    nb = sum(sum(1 for c in s if c) for s in budama)
    # kenar zemin dagilimi (yamacin baslayacagi yukseklik)
    kenar = {}
    for z in range(H):
        for x in range(W):
            if m[z][x] and any(not (0 <= x + dx < W and 0 <= z + dz < H) or not m[z + dz][x + dx]
                               for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                kenar[zemin[(x, z)]] = kenar.get(zemin[(x, z)], 0) + 1
    print("maske %d / %d sutun (%%%.1f), budama %d sutun" % (n, W * H, 100 * n / (W * H), nb))
    print("kenar zemini:", sorted(kenar.items()))
    if kontrol:
        eski = open(CIKTI, "rb").read() if os.path.exists(CIKTI) else b""
        print("guncel" if eski == veri else "FARKLI: python araclar/vadi_maskesi.py")
        return 0 if eski == veri else 1
    with open(CIKTI, "wb") as f:
        f.write(veri)
    print("->", CIKTI, len(veri), "bayt")
    try:
        onizleme(sutun, ic, m, budama, zemin, ONIZLEME)
        print("->", ONIZLEME)
    except ImportError:
        print("Pillow yok: onizleme atlandi")
    return 0


if __name__ == "__main__":
    sys.exit(main())

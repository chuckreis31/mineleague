#!/usr/bin/env python3
"""Harita denetçisi (Ar-Ge 21 §9.4/7): paketlenmiş haritayı (ör. aram.bin) oyun planı maskesiyle karşılaştırır.

Ironvale deposundan kopyalandı (06.12.2026, kaynak commit e475f341; Ar-Ge 26 aşama 2). Uyarlamalar: --harita=<kimlik>
(parcalar), plan "ofset"i, kamp/çukuru olmayan haritada kural 5'in hedefleri yapılar ve yuvalar (sağlık paketi...).

  py araclar/harita_denetle.py --harita=aram          rapor + build/harita_denetim/<kimlik>.json, .png
  py araclar/harita_denetle.py --harita=aram --kati   kural ihlalinde çıkış kodu 1 (sanat adımında her turda)
  py araclar/harita_denetle.py --harita=aram --paket build/harita_sanat/dilim/aram.bin --kati   başka bir paket (aynı tanım)

Plan: harita.json → "duzen", "olcek" (araclar/harita_plani.py aynı düzeni aynı ölçekte yeniden çizer; maskeler bit bit aynı).
Bloklar: paketteki ad (durum yok; "_slab" = alt levha, yarım blok sayılır). Sanat hangi araçla yapılırsa yapılsın (kod,
WorldEdit, elle) oyunun bağlı olduğu kurallar şunlardır:

  1. Yürünen hücre: planda yürünür her sütunda ayakta durulan yüzeyin üstü 3 blok açık (hava/bitki), yüzey planın
     yüksekliğinde (ZEMIN + h, ±0,5 levha) ve yürünür komşusuyla en çok 1 blok fark (0,5'i aşan "zıplamalı" basamaklar ayrıca
     sayılır). Takım geçidi camı bilerek kapalıdır, sayılmaz.
  2. Çalı (uzun çimen / iri eğrelti, Cali.caliBlok) yalnız planın çalı hücrelerinde; planın çalısının kaçında var.
  3. Duvar: planda duvar olan ve yürünür hücreye komşu her sütun, komşusunun yüzeyinden en az TIRMANMA_DUVARI (1,5) blok
     yüksek (zıplayarak çıkılamaz) ve OMURGA_YAKIN blok çevresinde en az GORUS_DUVARI (3) blokluk bir duvar sütunu var (görüşü
     ve mermiyi keser); üst bloğu yaprak değil (Sis.duvarEngeli yaprağı yalnız çitte sayar).
  4. Oyun maskesi simetrik: her yürünür sütunun (yüzey y, geçilebilirlik) imzası simetri eşininkiyle aynı (renk farkı
     sayılmaz). Yürünmez (duvar) sütunun yalnız yürünmez olması karşılaştırılır: duvarın boyu sanatta serbesttir (Ar-Ge 21
     Adım 3: ağaç, kaya, tepe iki yanda farklı), alt sınırını kural 3 denetler.
  5. Yol: iki üssün çeşmesinden her kampa ve çukura blok dünyasında yürünerek (basamak ≤ 1, 3 blok açık, rakip geçidi
     kapalı) ulaşılıyor mu; iki üsten uzaklıklar (simetri eşine göre) eşit mi.
"""
import json
import math
import os
import sys
from collections import deque

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import parcalar as P  # noqa: E402
import vadi_maskesi as VM  # noqa: E402
import harita_plani as HP  # noqa: E402

KOK = HP.KOK
# --tanim <harita.json>: setin tanımı yerine başka bir tanım (deneme düzeni, ör. build/harita_sanat/dilim_genis/harita.json)
if "--tanim" in sys.argv:
    with open(sys.argv[sys.argv.index("--tanim") + 1], encoding="utf-8") as _f:
        TANIM = json.load(_f)
else:
    TANIM = P.harita_tanimi()
ZEMIN = TANIM["cerceve"]["zemin"]
ACIK = 3
TIRMANMA_DUVARI = 1.5   # yola bakan her duvar sütunu en az bu kadar: zıplayarak (1,25 blok) çıkılamaz (blok + alt levha)
GORUS_DUVARI = 3        # görüş omurgası: her kenar sütununun OMURGA_YAKIN blok çevresinde (kendisi dahil) en az bu boyda bir duvar
OMURGA_YAKIN = 2        # sütunu olmalı; 3 blok ayakta (göz 1,62) ve zıplarken (+1,25) görüşü keser (Ar-Ge 21 §10.3 B).
#                         Geçmiş: önce tek kural "≥ 5"; hazır SR haritasında ölçülen orman duvarı ortanca 2, koridor 3 blok
#                         (araclar/harita_duvar_olc.py), 5-7 blok "hapishane gibi" bulundu; kullanıcı kararı (27.11.2026):
#                         ön sıra 1,5 / 2 / 3 karışık, 1,5'in üstüne çıkılamasın.
GECILIR = {"air", "cave_air", "void_air", "light", "rail"} | VM.BITKI
CALI = {"tall_grass", "large_fern"}
GECIT_CAMI = ("_stained_glass",)
RENK_ESI = {"light_blue_stained_glass": "T", "orange_stained_glass": "T", "blue_concrete": "C", "red_concrete": "C"}


def gecilir(a):
    return a is None or a in GECILIR or a.endswith("_carpet")


def cam(a):
    return a is not None and (a == "glass" or a.endswith("_stained_glass") or a.endswith("glass_pane"))


def yuzey(d):
    """Sütunun ayakta durulan yüzeyi (y; levha yarım) ve yüzey bloğunun y'si; katı yoksa (None, 0). Üstü açık, en az 2 blok
    yüksek, katı zemine basan cam yığını takım geçidi sayılır, yüzey onun altıdır ({@code GECIT} kümesine eklenir)."""
    if not d:
        return None, 0
    ys = sorted(d)
    i = len(ys) - 1
    while i >= 0:
        y = ys[i]
        a = d[y]
        if gecilir(a) or a == "water" or a == "lava":
            i -= 1
            continue
        if cam(a):
            j = y
            while cam(d.get(j - 1)):
                j -= 1
            alt = d.get(j - 1)
            if y - j + 1 >= 2 and alt is not None and not gecilir(alt) and alt != "water":
                GECIT.add(id(d))
                return (j - 1 + (0.5 if alt.endswith("_slab") else 1.0)), j - 1
        return (y + (0.5 if a.endswith("_slab") else 1.0)), y
    return None, 0


GECIT = set()


def ac_mi(d, taban):
    """taban y'sinden (blok) başlayarak ACIK blok geçilebilir mi."""
    for y in range(taban, taban + ACIK):
        if not gecilir(d.get(y)):
            return False
    return True


def main():
    kati = "--kati" in sys.argv
    plan_ad, olcek = TANIM.get("duzen"), TANIM.get("olcek")
    if not plan_ad:
        raise SystemExit("harita.json'da 'duzen' yok: bu haritanın oyun planı yok (yalnız üretilen haritalar denetlenir)")
    duzen_yolu = os.path.join(KOK, TANIM.get("arac", {}).get("duzenDosyasi", "icerik/lol/veri/harita/duzen_%s.json" % plan_ad))
    with open(duzen_yolu, encoding="utf-8") as f:
        k = json.load(f).get("olcekler", {"sr": 1.0})[olcek]
    d = HP.Duzen(duzen_yolu, olcek, k)
    p = HP.Plan(d)
    n, yari = d.n, d.n // 2
    ox = int(d.ofset[0])                  # Ar-Ge 26: haritanın yerel dünyadaki merkezi x
    paket = sys.argv[sys.argv.index("--paket") + 1] if "--paket" in sys.argv else VM.PAKET
    sutun = VM.paket_oku(paket)

    def hucre(x, z):
        return yari - (x - ox) - 1, z + yari

    def blok(r, c):
        return yari - r - 1 + ox, c - yari

    # --- yüzeyler
    Y = np.full((n, n), np.nan)
    acik = np.zeros((n, n), bool)
    ust_ad = np.full((n, n), "", dtype=object)
    gecit_cami = np.zeros((n, n), bool)
    cali_blok = np.zeros((n, n), bool)
    for r in range(n):
        for c in range(n):
            x, z = blok(r, c)
            dd = sutun.get((x, z), {})
            yz, by = yuzey(dd)
            if yz is None:
                continue
            Y[r, c] = yz
            ust_ad[r, c] = dd[by]
            taban = int(math.ceil(yz))
            acik[r, c] = ac_mi(dd, taban)
            if id(dd) in GECIT:
                gecit_cami[r, c] = True
            if any(dd.get(y) in CALI for y in range(taban, taban + 2)):
                cali_blok[r, c] = True
    yur = p.yur
    rapor, ihlal = [], {}
    # Yapı izi (harita.json → yapiBloklari): kule / inhibitör / nexus modelleri yürünür sütunların üstünde durur. Motorun
    # yıkım yarıçapı (tür genişliği / 2 + 1,5; nexus 6,5) içindeki sütunlar yüzey kurallarından (1, 4) ayrılır; model kural 6'da.
    yapi_izi = np.zeros((n, n), bool)
    yapi_listesi = []
    if TANIM.get("yapiBloklari"):
        YARICAP = {"dis": 5.0, "ic": 5.0, "inhibKule": 4.0, "nexusKule": 4.0, "inhibitor": 4.0}
        yapi_listesi = [(y["takim"] + " " + y.get("koridor", "-") + " " + y["tur"], y["x"], y["z"], YARICAP[y["tur"]])
                        for y in TANIM["yapilar"]]
        yapi_listesi += [(t + " nexus", v["x"], v["z"], 6.5) for t, v in TANIM["nexuslar"].items()]
        for r in range(n):
            for c in range(n):
                x, z = blok(r, c)
                if any(math.hypot(x + 0.5 - yx, z + 0.5 - yz) <= R for _, yx, yz, R in yapi_listesi):
                    yapi_izi[r, c] = True

    def ekle(ad, sayi, ayrinti, kural=True):
        rapor.append("%-44s %s" % (ad, ayrinti))
        if kural and sayi:
            ihlal[ad] = sayi

    # 1. yürünen hücre
    yr = yur & ~gecit_cami & ~yapi_izi
    kapali = yr & ~acik
    ekle("1a yürünür sütunda 3 blok açık değil", int(kapali.sum()), "%d / %d" % (kapali.sum(), yr.sum()))
    beklenen = ZEMIN + 1 + p.y
    sapma = yr & (np.abs(np.nan_to_num(Y, nan=-99) - beklenen) > 0.5)
    ornek = ["(%d,%d) %s y=%.1f plan %d" % (*blok(r, c), ust_ad[r, c], Y[r, c], beklenen[r, c]) for r, c in zip(*np.nonzero(sapma))][:6]
    ekle("1b yüzey planın yüksekliğinde değil (±0,5)", int(sapma.sum()), "%d %s" % (sapma.sum(), "; ".join(ornek)))
    zipla, kopuk = 0, 0
    for dr, dc in ((1, 0), (0, 1)):
        a = yr[: n - dr, : n - dc] & yr[dr:, dc:]
        fark = np.abs(Y[: n - dr, : n - dc] - Y[dr:, dc:])
        kopuk += int((a & (fark > 1.0)).sum())
        zipla += int((a & (fark > 0.5) & (fark <= 1.0)).sum())
    ekle("1c komşu yürünür sütunla >1 blok fark", kopuk, "%d" % kopuk)
    ekle("1d zıplamalı basamak (0,5 < fark ≤ 1)", zipla, "%d (kural değil; yürüyen oyuncu zıplar)" % zipla, kural=False)
    # 2. çalı
    yanlis_cali = cali_blok & ~p.cali
    ekle("2a planın çalısı dışında çalı bloğu", int(yanlis_cali.sum()), "%d" % yanlis_cali.sum())
    ekle("2b planın çalı hücrelerinde çalı", 0, "%d / %d (%%%.0f; levha/geçit hücreleri boş kalır)" % (
        (cali_blok & p.cali).sum(), p.cali.sum(), 100 * (cali_blok & p.cali).sum() / max(1, p.cali.sum())), kural=False)
    # 3. duvar
    kenar = np.zeros((n, n), bool)
    komsu_y = np.full((n, n), -99.0)
    for dr, dc in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        kay_y = np.full((n, n), -99.0)
        kay_w = np.zeros((n, n), bool)
        sr = slice(max(0, dr), n + min(0, dr))
        hd = slice(max(0, -dr), n + min(0, -dr))
        sc = slice(max(0, dc), n + min(0, dc))
        hc = slice(max(0, -dc), n + min(0, -dc))
        kay_y[hd, hc] = np.nan_to_num(Y, nan=-99)[sr, sc]
        kay_w[hd, hc] = yur[sr, sc]
        kenar |= ~yur & kay_w
        komsu_y = np.maximum(komsu_y, np.where(kay_w, kay_y, -99))
    duvar_boy = np.nan_to_num(Y, nan=-99) - komsu_y
    alcak = kenar & (duvar_boy < TIRMANMA_DUVARI)
    # görüş omurgası: kenar sütununun çevresindeki duvar sütunlarının en yükseği (kendi komşu zeminine göre)
    Yd = np.where(~yur, np.nan_to_num(Y, nan=-99), -99.0)
    cevre = Yd.copy()
    for dr in range(-OMURGA_YAKIN, OMURGA_YAKIN + 1):
        for dc in range(-OMURGA_YAKIN, OMURGA_YAKIN + 1):
            if dr * dr + dc * dc > OMURGA_YAKIN * OMURGA_YAKIN + 1:
                continue
            kay = np.full((n, n), -99.0)
            kay[max(0, dr):n + min(0, dr), max(0, dc):n + min(0, dc)] = Yd[max(0, -dr):n + min(0, -dr), max(0, -dc):n + min(0, -dc)]
            cevre = np.maximum(cevre, kay)
    omurgasiz = kenar & (cevre - komsu_y < GORUS_DUVARI)
    yaprak = kenar & np.vectorize(lambda a: a.endswith("_leaves"))(ust_ad)
    en_az = float(duvar_boy[kenar].min()) if kenar.any() else 0
    ekle("3a yürünür alana bakan duvar < %.1f blok" % TIRMANMA_DUVARI, int(alcak.sum()),
         "%d / %d kenar sütunu (en alçak %.1f)" % (alcak.sum(), kenar.sum(), en_az))
    db = duvar_boy[kenar]
    ekle("3c görüş omurgası yok (%d blokta < %d)" % (OMURGA_YAKIN, GORUS_DUVARI), int(omurgasiz.sum()),
         "%d; ön sıra dağılımı: 1,5 blok %%%d, 2 blok %%%d, 3+ blok %%%d" % (
             omurgasiz.sum(), round(100 * (db < 1.75).mean()), round(100 * ((db >= 1.75) & (db < 2.75)).mean()),
             round(100 * (db >= 2.75).mean())) if kenar.any() else "0")
    ekle("3b duvarın üstü yaprak", int(yaprak.sum()), "%d" % yaprak.sum())
    # 4. simetri
    def es(r, c):
        return (r, n - 1 - c) if d.simetri == "ayna" else (n - 1 - r, n - 1 - c)

    def imza(r, c):
        if not yur[r, c]:
            return ("duvar",)
        if yapi_izi[r, c]:
            return ("yapi",)
        a = ust_ad[r, c]
        return (Y[r, c] if not np.isnan(Y[r, c]) else None, bool(acik[r, c]), RENK_ESI.get(a, "?") if a in RENK_ESI else "-")

    simetrisiz = 0
    for r in range(n):
        for c in range(n // 2):
            if imza(r, c) != imza(*es(r, c)):
                simetrisiz += 1
    ekle("4 oyun maskesi simetrisi bozuk sütun", simetrisiz, "%d / %d" % (simetrisiz, n * n // 2))
    # 6. yapı modelleri: ortadaki sütunda zeminin üstünde en az 3 blokluk yapı var; iz içinde duvar (yürünmez plan hücresi) yok
    #    (motor yıkımda ortadan başlayıp değen blokları siler: duvara değen model duvarı da götürür)
    if yapi_listesi:
        eksik, degen = [], []
        for ad, yx, yz, R in yapi_listesi:
            r, c = hucre(int(math.floor(yx)), int(math.floor(yz)))
            if np.isnan(Y[r, c]) or Y[r, c] - (ZEMIN + 1 + p.y[r, c]) < 3:
                eksik.append(ad)
            Rm = 5.3 if R > 6 else 1.5                                # modelin taban yarıçapı (harita_sanat.py: kule 3×3)
            for dr in range(-7, 8):
                for dc in range(-7, 8):
                    rr, cc = r + dr, c + dc
                    if 0 <= rr < n and 0 <= cc < n and not yur[rr, cc] and math.hypot(dr, dc) <= Rm + 1.0:
                        degen.append(ad)
        ekle("6a yapı modeli eksik (ortada < 3 blok)", len(eksik), "%d / %d %s" % (len(eksik), len(yapi_listesi), "; ".join(eksik[:6])))
        ekle("6b yapı modeli duvara değiyor", len(set(degen)), "%d %s" % (len(set(degen)), "; ".join(sorted(set(degen))[:6])))

    # 5. yol (blok dünyasında BFS, 4 komşu, adım = 1 blok)
    def gecer(takim):
        rakip_cam = gecit_cami & (p.takim == (2 if takim == "mavi" else 1))
        return yur & acik & ~rakip_cam | (yur & gecit_cami & (p.takim == (1 if takim == "mavi" else 2)))

    def bfs(bas, gec):
        D = np.full((n, n), -1, np.int32)
        r0, c0 = bas
        q = deque([(r0, c0)])
        D[r0, c0] = 0
        while q:
            r, c = q.popleft()
            for dr, dc in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                rr, cc = r + dr, c + dc
                if 0 <= rr < n and 0 <= cc < n and D[rr, cc] < 0 and gec[rr, cc] and abs(Y[rr, cc] - Y[r, c]) <= 1.0:
                    D[rr, cc] = D[r, c] + 1
                    q.append((rr, cc))
        return D

    def en_yakin(D, x, z, R=4):
        r0, c0 = hucre(int(math.floor(x)), int(math.floor(z)))
        en = None
        for dr in range(-R, R + 1):
            for dc in range(-R, R + 1):
                rr, cc = r0 + dr, c0 + dc
                if 0 <= rr < n and 0 <= cc < n and D[rr, cc] >= 0:
                    en = D[rr, cc] if en is None else min(en, D[rr, cc])
        return en

    hedefler = [("kamp " + k["tur"], k["x"], k["z"]) for k in TANIM.get("kamplar", [])]
    hedefler += [("çukur " + a, v["x"], v["z"]) for a, v in TANIM.get("cukurlar", {}).items()]
    if not hedefler:
        # kampsız/çukursuz harita (ARAM): yapılar, nexuslar ve yuvalar (sağlık paketi, kapı çıkışı...)
        hedefler = [("%s %s %s" % (y["takim"], y.get("koridor", "-"), y["tur"]), y["x"], y["z"]) for y in TANIM["yapilar"]]
        hedefler += [("%s nexus" % t, v["x"], v["z"]) for t, v in TANIM["nexuslar"].items()]
        hedefler += [("%s %s" % (y.get("takim", "notr"), y["tur"]), y["x"], y["z"]) for y in TANIM.get("yuvalar", [])
                     if y.get("x") is not None]
    uzak = {}
    for takim in ("mavi", "kirmizi"):
        u = TANIM["usler"][takim]
        D = bfs(hucre(int(math.floor(u["x"])), int(math.floor(u["z"]))), gecer(takim))
        for ad, x, z in hedefler:
            uzak[(takim, ad, x, z)] = en_yakin(D, x, z)
    yolsuz = [k for k, v in uzak.items() if v is None]
    ekle("5a üsten yolu olmayan hedef", len(yolsuz), "%d%s" % (len(yolsuz), (": " + ", ".join("%s→%s (%.0f,%.0f)" % (
        t, a, x, z) for t, a, x, z in yolsuz)) if yolsuz else ""))
    # eşitlik: mavinin X'e uzaklığı = kırmızının X'in simetri eşine uzaklığı
    fark_en = 0.0
    satirlar = []
    for (takim, ad, x, z), v in uzak.items():
        if takim != "mavi" or v is None:
            continue
        ez = -z if d.simetri == "ayna" else -z
        ex = x if d.simetri == "ayna" else 2 * ox - x
        es_ad = ad.replace("mavi", "kirmizi", 1) if ad.startswith("mavi") else ad   # takım adlı hedefin eşi rakibinki
        es_v = None
        for (t2, a2, x2, z2), v2 in uzak.items():
            if t2 == "kirmizi" and a2 == es_ad and abs(x2 - ex) < 1.5 and abs(z2 - ez) < 1.5:
                es_v = v2
        if es_v is not None:
            fark_en = max(fark_en, abs(v - es_v))
            satirlar.append("   %-26s (%6.1f,%6.1f) mavi %4d  kırmızı(eşi) %4d" % (ad, x, z, v, es_v))
    ekle("5b iki üsten uzaklık farkı (blok, eşine göre)", int(fark_en > 2), "en çok %.0f" % fark_en)

    # 5c. takım geçidi sızdırmaz mı: camın çevresinde (8 blok) camsız yürünür hücreler en az iki ayrı parçaya bölünmeli
    def parcalar(maske):
        etiket = np.zeros(maske.shape, np.int32)
        k = 0
        for r0, c0 in zip(*np.nonzero(maske)):
            if etiket[r0, c0]:
                continue
            k += 1
            q = deque([(r0, c0)])
            etiket[r0, c0] = k
            while q:
                r, c = q.popleft()
                for dr, dc in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    rr, cc = r + dr, c + dc
                    if 0 <= rr < maske.shape[0] and 0 <= cc < maske.shape[1] and maske[rr, cc] and not etiket[rr, cc]:
                        etiket[rr, cc] = k
                        q.append((rr, cc))
        return etiket, k

    cam_parca, cam_sayi = parcalar(gecit_cami)
    sizan = []
    for i in range(1, cam_sayi + 1):
        rr, cc = np.nonzero(cam_parca == i)
        r0, c0 = int(rr.mean()), int(cc.mean())
        sl = (slice(max(0, r0 - 8), r0 + 9), slice(max(0, c0 - 8), c0 + 9))
        pencere = (yur & acik & ~gecit_cami)[sl]
        et, _ = parcalar(pencere)
        cam_p = cam_parca[sl] == i
        komsu = set()
        for dr, dc in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            kay = np.roll(cam_p, (dr, dc), axis=(0, 1))
            komsu |= set(int(v) for v in et[kay & (et > 0)])
        if len(komsu) < 2:
            sizan.append("(%d,%d)" % blok(r0, c0))
    ekle("5c sızdıran takım geçidi", len(sizan), "%d / %d%s" % (len(sizan), cam_sayi, (": " + " ".join(sizan)) if sizan else ""))

    print("Harita denetimi: %s (düzen %s, ölçek %s, paket %s)" % (TANIM["kimlik"], plan_ad, olcek, os.path.relpath(paket, KOK)))
    for s in rapor:
        print("  " + s)
    for s in sorted(satirlar):
        print(s)
    print("SONUÇ:", "TEMİZ" if not ihlal else "İHLAL " + ", ".join("%s=%d" % kv for kv in ihlal.items()))
    klasor = os.path.join(KOK, "build/harita_denetim")
    os.makedirs(klasor, exist_ok=True)
    with open(os.path.join(klasor, TANIM["kimlik"] + ".json"), "w", encoding="utf-8") as f:
        json.dump({"ihlal": ihlal, "rapor": rapor, "uzakliklar": satirlar}, f, ensure_ascii=False, indent=1)
    try:
        from PIL import Image
        im = np.zeros((n, n, 3), np.uint8)
        im[yur] = (150, 150, 150)
        im[~yur] = (40, 60, 40)
        im[kapali] = (255, 0, 0)
        im[sapma] = (255, 140, 0)
        im[alcak | omurgasiz] = (255, 0, 255)
        im[yanlis_cali] = (255, 255, 0)
        im[gecit_cami] = (0, 200, 255)
        Image.fromarray(im).resize((n * 3, n * 3), Image.NEAREST).save(os.path.join(klasor, TANIM["kimlik"] + ".png"))
    except ImportError:
        pass
    return 1 if (kati and ihlal) else 0


if __name__ == "__main__":
    sys.exit(main())

#!/usr/bin/env python3
"""Harita duvar ölçümü (Ar-Ge 21 Adım 3): paketlenmiş bir haritada yürünen alana bakan duvarların boyu, malzemesi, yol genişliği.

  py araclar/harita_duvar_olc.py --icerik=lol --paket <sr.bin>          hazır SR haritası (paket depoda yok; yolu ver)
  (Iron Vale kullanımı Ironvale deposunda; bu depoda yalnız SR)

Yöntem (oyun planı gerekmez, yalnız paket + harita.json): mavi üsten blok dünyasında yürüyerek (basamak ≤ 1, üstü 3 blok açık;
bitki, ray, halı geçilir) ulaşılan sütunlar "yürünür"dür. Yürünür her sütunun 4 komşusundan yürünmeyen ve ayak hizasının hemen
üstünde (y+1 ya da y+2) dolu olanı "duvar"dır; boyu = ayak hizasından, kesintisiz dolu yığının tepesine. Paket y 0..31 taşır:
tepe 31'e dayanıyorsa boy alt sınırdır. Bölge: koridor çizgisine ≤ KORIDOR_YAKIN blok = koridor, gerisi orman.
"""
import json
import math
import os
import sys
from collections import Counter, deque

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import parcalar as P  # noqa: E402
import vadi_maskesi as VM  # noqa: E402

KOK = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
if "--tanim" in sys.argv:           # setin tanımı yerine başka bir harita.json (deneme düzeni)
    with open(sys.argv[sys.argv.index("--tanim") + 1], encoding="utf-8") as _f:
        TANIM = json.load(_f)
else:
    TANIM = P.harita_tanimi()
GECILIR = {"air", "cave_air", "void_air", "light", "rail", "torch", "wall_torch", "redstone_torch"} | VM.BITKI
KORIDOR_YAKIN = 9


def gecilir(a):
    return a is None or a in GECILIR or a.endswith("_carpet") or a.endswith("_button") or a.endswith("_pressure_plate")


def cam(a):
    return a is not None and (a.endswith("_stained_glass") or a.endswith("glass_pane"))


def zeminler(d):
    """Sütundaki durulabilir katlar: dolu blok + üstünde 3 geçilir (takım geçidi camı geçilir sayılır)."""
    l = []
    for y in sorted(d):
        a = d[y]
        if gecilir(a) or a in ("water", "lava") or cam(a):
            continue
        if all(gecilir(d.get(y + k)) or cam(d.get(y + k)) for k in (1, 2, 3)):
            l.append(y)
    return l


def tur(a):
    if a is None:
        return "hava"
    if a.endswith("_leaves"):
        return "yaprak"
    if a.endswith("_log") or a.endswith("_wood") or a.endswith("_planks") or a.endswith("_fence"):
        return "ahşap"
    if "glass" in a:
        return "cam"
    if a in ("grass_block", "dirt", "coarse_dirt", "podzol", "moss_block", "mycelium", "rooted_dirt"):
        return "toprak"
    return "taş"


def yurunur_bul(sutun):
    """Mavi üsten yürünerek ulaşılan sütunlar: (x, z) → ayak altındaki bloğun y'si."""
    Z = {k: zeminler(d) for k, d in sutun.items()}
    u = TANIM["usler"]["mavi"]
    bx, bz, by = int(math.floor(u["x"])), int(math.floor(u["z"])), u["y"]
    aday = [(abs(y + 1 - by) + abs(dx) + abs(dz), (bx + dx, bz + dz, y)) for dx in range(-3, 4) for dz in range(-3, 4)
            for y in Z.get((bx + dx, bz + dz), [])]
    if not aday:
        raise SystemExit("mavi üste durulacak sütun yok")
    bas = min(aday)[1]
    gorulen = {bas}
    q = deque([bas])
    while q:
        x, z, y = q.popleft()
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for yy in Z.get((x + dx, z + dz), ()):
                if abs(yy - y) <= 1 and (x + dx, z + dz, yy) not in gorulen:
                    gorulen.add((x + dx, z + dz, yy))
                    q.append((x + dx, z + dz, yy))
    yur = {}
    for x, z, y in gorulen:
        yur[(x, z)] = max(y, yur.get((x, z), -1))
    return yur


def main():
    arg = sys.argv[1:]
    paket = arg[arg.index("--paket") + 1] if "--paket" in arg else VM.PAKET
    bolge = [int(v) for v in arg[arg.index("--bolge") + 1].split(",")] if "--bolge" in arg else None
    sutun = VM.paket_oku(paket)
    yur = yurunur_bul(sutun)
    # koridor çizgisine uzaklık
    kor = []
    for l in TANIM["koridorlar"].values():
        for a, b in zip(l, l[1:]):
            n = max(1, int(math.hypot(b[0] - a[0], b[1] - a[1]) / 2))
            kor += [(a[0] + (b[0] - a[0]) * i / n, a[1] + (b[1] - a[1]) * i / n) for i in range(n + 1)]
    kor = np.array(kor)

    def koridorda(x, z):
        return float(np.min(np.hypot(kor[:, 0] - x, kor[:, 1] - z))) <= KORIDOR_YAKIN

    def bolgede(x, z):
        return bolge is None or (bolge[0] <= x < bolge[1] and bolge[2] <= z < bolge[3])

    def tepe(k, y):
        """Sütunun en üst dolu bloğu (ayak hizasına göre; ağaç tacı dahil)."""
        d = sutun.get(k, {})
        ys = [yy for yy, a in d.items() if not gecilir(a) and a != "water"]
        return (max(ys) - y) if ys else 0

    boy = {"koridor": [], "orman": []}
    sirt = {"koridor": [], "orman": []}
    malz = {"koridor": Counter(), "orman": Counter()}
    for (x, z), y in yur.items():
        if not bolgede(x, z):
            continue
        b = "koridor" if koridorda(x, z) else "orman"
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            k = (x + dx, z + dz)
            if k in yur:
                continue
            d = sutun.get(k, {})
            y0 = next((yy for yy in (y + 1, y + 2) if not gecilir(d.get(yy)) and d.get(yy) != "water"), None)
            if y0 is None:
                continue
            t = y0
            while t + 1 in d and not gecilir(d[t + 1]):
                t += 1
            boy[b].append(t - y - (0.5 if d[t].endswith("_slab") else 0))     # tepe alt levhaysa yarım blok
            # duvarın arkası: yüzün 2-4 blok gerisindeki yürünmeyen sütunların en yüksek tepesi (siluet; ağaç dahil)
            arka = [tepe((x + dx * i, z + dz * i), y) for i in (2, 3, 4) if (x + dx * i, z + dz * i) not in yur]
            if arka:
                sirt[b].append(max(arka))
            malz[b][tur(d.get(min(t, y + 2)))] += 1
    # yol genişliği: yürünür sütunun en yakın yürünmeyen sütuna uzaklığı (kaba, 8 yön taraması, en çok 12)
    def duvara(x, z):
        for r in range(1, 13):
            for dx in range(-r, r + 1):
                for dz in (-r, r):
                    if (x + dx, z + dz) not in yur or (x + dz, z + dx) not in yur:
                        return r
        return 12

    gen = {"koridor": [], "orman": []}
    for (x, z) in list(yur)[::3]:
        if bolgede(x, z):
            gen["koridor" if koridorda(x, z) else "orman"].append(duvara(x, z))
    print("Duvar ölçümü: %s, paket %s%s" % (TANIM["kimlik"], os.path.relpath(paket, KOK), " bölge %s" % bolge if bolge else ""))
    print("  yürünür sütun: %d" % len(yur))
    sonuc = {}
    for b in ("koridor", "orman"):
        a = np.array(boy[b])
        if not len(a):
            continue
        hist = Counter((min(v, 12) if v % 1 else int(min(v, 12))) for v in a.tolist())
        yuzde = {k: round(100 * hist[k] / len(a)) for k in sorted(hist)}
        g = np.array(gen[b]) if gen[b] else np.array([0])
        print("  %-8s duvar yüzü %5d: ortanca %g, ortalama %.1f, %%10-%%90 = %g-%g blok" % (
            b, len(a), np.median(a), a.mean(), np.percentile(a, 10), np.percentile(a, 90)))
        print("           dağılım (blok: %%) " + " ".join("%s:%d" % ("12+" if k == 12 else k, v) for k, v in yuzde.items()))
        print("           malzeme (göz hizası): " + ", ".join("%s %%%d" % (k, round(100 * v / len(a))) for k, v in malz[b].most_common()))
        sr_ = np.array(sirt[b]) if sirt[b] else np.array([0])
        print("           duvarın 2-4 blok gerisi (ağaç dahil en yüksek tepe): ortanca %d, %%10-%%90 = %d-%d blok" % (
            np.median(sr_), np.percentile(sr_, 10), np.percentile(sr_, 90)))
        print("           duvara uzaklık (yarı genişlik): ortanca %d, %%90 = %d blok" % (np.median(g), np.percentile(g, 90)))
        sonuc[b] = {"adet": int(len(a)), "ortanca": float(np.median(a)), "ortalama": float(a.mean()), "dagilim": yuzde,
                    "malzeme": dict(malz[b]), "yariGenislikOrtanca": float(np.median(g)), "yariGenislik90": float(np.percentile(g, 90))}
    klasor = os.path.join(KOK, "build/harita_denetim")
    os.makedirs(klasor, exist_ok=True)
    with open(os.path.join(klasor, "duvar_%s.json" % TANIM["kimlik"]), "w", encoding="utf-8") as f:
        json.dump(sonuc, f, ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()

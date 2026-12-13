"""Geri bildirim alıcısındaki (Cloudflare Worker) anonim maç verisinden haftalık denge raporu: kazanma oranı sapan şampiyonlar.

Kullanım:
  python araclar/mac_denge.py --gun 7                     alıcıdan son 7 günün maçlarını çeker (GET /mac/liste, sayfa sayfa)
  python araclar/mac_denge.py --dosya sayfa1.json ...     önceden kaydedilmiş /mac/liste çıktılarından
  ... --en-az 20 --json rapor.json

Alıcı adresi data/sampiyonlar/geribildirim.json içindeki "adres"ten okunur. Okuma anahtarı MINELEAGUE_OKUMA_ANAHTARI ortam
değişkeninde ise "Authorization: Bearer" başlığına konur; yoksa başlık eklenmez (ör. ağ geçidi başlığı kendisi ekliyorsa).
Anahtar hiçbir yere yazılmaz.

Hesap: her şampiyon için insan ve bot satırları ayrı sayılır (botlar dengeyi bozmasın). Kazanma oranının %95 Wilson aralığı
%50'yi dışarıda bırakıyorsa ve en az --en-az oyun varsa şampiyon "sapan" olarak işaretlenir. Az veride hiçbir şey işaretlenmez;
rapor bunu açıkça yazar.

Çıkış kodu: 0 = rapor yazıldı (sapan olsun olmasın), 2 = hata.
"""
import argparse
import json
import math
import os
import sys
import urllib.request
from collections import defaultdict
from datetime import datetime, timedelta, timezone
from pathlib import Path

KOK = Path(__file__).resolve().parent.parent
AYAR = KOK / "src" / "main" / "resources" / "data" / "sampiyonlar" / "geribildirim.json"


def wilson(k, n, z=1.96):
    if n == 0:
        return (0.0, 1.0)
    p = k / n
    payda = 1 + z * z / n
    merkez = (p + z * z / (2 * n)) / payda
    yari = z * math.sqrt(p * (1 - p) / n + z * z / (4 * n * n)) / payda
    return (max(0.0, merkez - yari), min(1.0, merkez + yari))


def cek(adres, esik_iso, sayfa=200, en_cok_sayfa=50):
    anahtar = os.environ.get("MINELEAGUE_OKUMA_ANAHTARI")
    basliklar = {"User-Agent": "MineLeague-mac-denge"}
    if anahtar:
        basliklar["Authorization"] = "Bearer " + anahtar
    kayitlar, once = [], None
    for _ in range(en_cok_sayfa):
        url = adres.rstrip("/") + f"/mac/liste?limit={sayfa}" + (f"&once={once}" if once else "")
        with urllib.request.urlopen(urllib.request.Request(url, headers=basliklar), timeout=60) as y:
            parca = json.loads(y.read())
        if not parca:
            break
        kayitlar += [k for k in parca if k["alinma"] >= esik_iso]
        if parca[-1]["alinma"] < esik_iso or len(parca) < sayfa:
            break
        once = parca[-1]["id"]
    return kayitlar


def hesapla(kayitlar, en_az):
    sayac = defaultdict(lambda: {"insan": [0, 0], "bot": [0, 0]})
    maclar, sunucular, surumler = 0, set(), defaultdict(int)
    for k in kayitlar:
        v = k.get("veri", k)
        maclar += 1
        sunucular.add(v.get("sunucu"))
        surumler[v.get("modSurumu", "?")] += 1
        for o in v.get("oyuncular", []):
            hucre = sayac[o.get("sampiyon", "?")]["bot" if o.get("bot") else "insan"]
            hucre[0] += 1
            hucre[1] += 1 if o.get("kazandi") else 0
    satirlar = []
    for ad, s in sayac.items():
        n, w = s["insan"]
        bn, bw = s["bot"]
        alt, ust = wilson(w, n)
        satirlar.append({
            "sampiyon": ad, "insanOyun": n, "insanKazanma": w, "insanOran": round(w / n, 3) if n else None,
            "aralik": [round(alt, 3), round(ust, 3)], "botOyun": bn, "botOran": round(bw / bn, 3) if bn else None,
            "sapan": n >= en_az and (alt > 0.5 or ust < 0.5),
        })
    satirlar.sort(key=lambda x: (-x["insanOyun"], x["sampiyon"]))
    return {"mac": maclar, "farkliSunucu": len(sunucular), "surumler": dict(surumler), "enAz": en_az, "sampiyonlar": satirlar}


def yuzde(x, basamak=1):
    return "—" if x is None else f"%{x * 100:.{basamak}f}"


def rapor(sonuc, gun):
    s = [f"# MineLeague denge raporu (son {gun} gün)", "",
         f"{sonuc['mac']} maç, {sonuc['farkliSunucu']} farklı sunucu. Sürümler: "
         + (", ".join(f"{k} ({v})" for k, v in sorted(sonuc["surumler"].items())) or "yok"), ""]
    sapan = [x for x in sonuc["sampiyonlar"] if x["sapan"]]
    yeterli = [x for x in sonuc["sampiyonlar"] if x["insanOyun"] >= sonuc["enAz"]]
    if not yeterli:
        s.append(f"Hiçbir şampiyon en az {sonuc['enAz']} insan oyununa ulaşmadı; bu hafta denge yorumu için veri yetersiz.")
    elif not sapan:
        s.append(f"{len(yeterli)} şampiyonun yeterli verisi var; hiçbirinin kazanma oranı %50'den anlamlı biçimde sapmıyor.")
    else:
        s += [f"## Sapanlar ({len(sapan)})", "", "| şampiyon | insan oyun | kazanma | %95 aralık | bot oyun | bot kazanma |", "|---|---|---|---|---|---|"]
        for x in sapan:
            s.append(f"| `{x['sampiyon']}` | {x['insanOyun']} | {yuzde(x['insanOran'])} | {yuzde(x['aralik'][0], 0)}–{yuzde(x['aralik'][1], 0)} "
                     f"| {x['botOyun']} | {yuzde(x['botOran'])} |")
    en_cok = sonuc["sampiyonlar"][:10]
    if en_cok:
        s += ["", "## En çok oynanan 10 (insan)", "", "| şampiyon | oyun | kazanma |", "|---|---|---|"]
        for x in en_cok:
            s.append(f"| `{x['sampiyon']}` | {x['insanOyun']} | {yuzde(x['insanOran'])} |")
    return "\n".join(s) + "\n"


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--gun", type=int, default=7)
    ap.add_argument("--dosya", type=Path, nargs="*")
    ap.add_argument("--en-az", type=int, default=20)
    ap.add_argument("--json", type=Path)
    a = ap.parse_args(argv)
    esik = (datetime.now(timezone.utc) - timedelta(days=a.gun)).strftime("%Y-%m-%dT%H:%M:%S.000Z")
    try:
        if a.dosya:
            kayitlar = [k for d in a.dosya for k in json.loads(d.read_text(encoding="utf-8")) if k.get("alinma", esik) >= esik]
        else:
            kayitlar = cek(json.loads(AYAR.read_text(encoding="utf-8"))["adres"], esik)
        sonuc = hesapla(kayitlar, a.en_az)
    except Exception as e:  # noqa: BLE001
        print(f"hata: {e}", file=sys.stderr)
        return 2
    sys.stdout.write(rapor(sonuc, a.gun))
    if a.json:
        a.json.write_text(json.dumps(sonuc, ensure_ascii=False, indent=2), encoding="utf-8")
    return 0


if __name__ == "__main__":
    sys.exit(main())

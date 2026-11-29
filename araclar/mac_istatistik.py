"""Maç kayıtlarından (dünya/mineleague/maclar/*.json, MacKaydi) şampiyon özeti: maç, kazanma oranı, KDA, hasar, altın, CS/dk.

Kullanım:
  python araclar/mac_istatistik.py <maclar klasörü ya da dünya klasörü> [--botsuz] [--surum 0.46] [--rol orta] [--csv cikti.csv]

  --botsuz   botları sayma (yalnız gerçek oyuncular; maçlar yine sayılır)
  --yalniz-insan  en az bir botun oynadığı maçları tümden atla
  --surum    yalnız bu mod sürümüyle başlayan maçlar
  --rol      yalnız bu rol (ust, orman, orta, alt, destek)
  --csv      tabloyu CSV olarak da yaz
"""
import argparse
import csv
import json
import sys
from collections import defaultdict
from pathlib import Path


def dosyalar(yol: Path):
    if (yol / "mineleague" / "maclar").is_dir():
        yol = yol / "mineleague" / "maclar"
    return sorted(yol.glob("*.json"))


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("klasor", type=Path)
    ap.add_argument("--botsuz", action="store_true")
    ap.add_argument("--yalniz-insan", action="store_true")
    ap.add_argument("--surum")
    ap.add_argument("--rol")
    ap.add_argument("--csv", type=Path)
    a = ap.parse_args()

    toplam = defaultdict(lambda: defaultdict(float))
    mac_sayisi, sureler, kazanan = 0, [], defaultdict(int)
    for d in dosyalar(a.klasor):
        try:
            m = json.loads(d.read_text(encoding="utf-8"))
        except (OSError, ValueError) as e:
            print(f"atlandı {d.name}: {e}", file=sys.stderr)
            continue
        if a.surum and not str(m.get("modSurumu", "")).startswith(a.surum):
            continue
        oyuncular = m.get("oyuncular", [])
        if a.yalniz_insan and any(o.get("bot") for o in oyuncular):
            continue
        mac_sayisi += 1
        dk = max(m.get("sureSn", 0), 1) / 60
        sureler.append(dk)
        kazanan[m.get("kazanan") or "yok"] += 1
        for o in oyuncular:
            if a.botsuz and o.get("bot"):
                continue
            if a.rol and o.get("rol") != a.rol:
                continue
            s = toplam[o.get("sampiyon") or "?"]
            s["mac"] += 1
            s["galibiyet"] += 1 if o.get("kazandi") else 0
            for alan in ("oldurme", "olum", "asist", "sampiyonHasari", "alinanHasar", "iyilestirme", "altin", "minyon"):
                s[alan] += o.get(alan, 0)
            s["dk"] += dk
            s["bot"] += 1 if o.get("bot") else 0

    if mac_sayisi == 0:
        print("Maç kaydı bulunamadı.")
        return
    print(f"{mac_sayisi} maç, ortalama süre {sum(sureler) / len(sureler):.1f} dk, kazanan: "
          + ", ".join(f"{k} {v}" for k, v in sorted(kazanan.items())))
    satirlar = []
    for ad, s in toplam.items():
        n = s["mac"]
        satirlar.append({
            "sampiyon": ad,
            "mac": int(n),
            "kazanma%": round(100 * s["galibiyet"] / n, 1),
            "KDA": round((s["oldurme"] + s["asist"]) / max(s["olum"], 1), 2),
            "O/Ö/A": f"{s['oldurme'] / n:.1f}/{s['olum'] / n:.1f}/{s['asist'] / n:.1f}",
            "hasar": round(s["sampiyonHasari"] / n),
            "alinan": round(s["alinanHasar"] / n),
            "iyilestirme": round(s["iyilestirme"] / n),
            "altin/dk": round(s["altin"] / max(s["dk"], 1e-9)),
            "CS/dk": round(s["minyon"] / max(s["dk"], 1e-9), 1),
            "bot%": round(100 * s["bot"] / n),
        })
    satirlar.sort(key=lambda r: (-r["mac"], -r["kazanma%"]))
    basliklar = list(satirlar[0].keys())
    gen = {b: max(len(b), *(len(str(r[b])) for r in satirlar)) for b in basliklar}
    print("  ".join(b.ljust(gen[b]) for b in basliklar))
    for r in satirlar:
        print("  ".join(str(r[b]).ljust(gen[b]) for b in basliklar))
    if any(r["mac"] < 10 for r in satirlar):
        print("\nNot: 10 maçtan az oynanan şampiyonların oranları güvenilir değil.")
    if a.csv:
        with a.csv.open("w", newline="", encoding="utf-8") as f:
            w = csv.DictWriter(f, fieldnames=basliklar)
            w.writeheader()
            w.writerows(satirlar)
        print(f"CSV: {a.csv}")


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    main()

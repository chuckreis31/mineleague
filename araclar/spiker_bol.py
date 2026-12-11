"""Tek parca spiker kaydini (satirlar arasi uzun sessizlik) satir dosyalarina boler.

Kullanim:
    py araclar/spiker_bol.py <girdi.mp3> <dil> [--esik -35] [--sure 0.9]

Sira: docs/arge/25_ekler/spiker_kayit_metni.md tablosu (41 satir).
Cikti: build/spiker/<dil>/<dosya>.ogg (mono Vorbis, loudnorm, bas/son 0,05 sn pay).
Parca sayisi satir sayisini tutmazsa hicbir sey yazmaz, bulunan araliklari listeler.
"""
import argparse
import re
import subprocess
import sys
from pathlib import Path

KOK = Path(__file__).resolve().parent.parent
METIN = KOK / "docs" / "arge" / "25_ekler" / "spiker_kayit_metni.md"
SATIR = re.compile(r"^\|\s*(\d+)\s*\|\s*`([a-z0-9_]+)`\s*\|")


def adlar():
    sonuc = []
    for s in METIN.read_text(encoding="utf-8").splitlines():
        m = SATIR.match(s)
        if m and m.group(2) not in sonuc:
            sonuc.append(m.group(2))
    return sonuc


def sessizlikler(girdi, esik, sure):
    cikti = subprocess.run(
        ["ffmpeg", "-hide_banner", "-i", str(girdi), "-af", f"silencedetect=noise={esik}dB:d={sure}", "-f", "null", "-"],
        capture_output=True, text=True, encoding="utf-8", errors="replace").stderr
    bas = [float(x) for x in re.findall(r"silence_start: ([\d.]+)", cikti)]
    son = [float(x) for x in re.findall(r"silence_end: ([\d.]+)", cikti)]
    toplam = float(re.search(r"Duration: (\d+):(\d+):([\d.]+)", cikti).group(3)) + \
        60 * float(re.search(r"Duration: (\d+):(\d+)", cikti).group(2))
    return bas, son, toplam


def main():
    a = argparse.ArgumentParser()
    a.add_argument("girdi")
    a.add_argument("dil")
    a.add_argument("--esik", type=float, default=-35)
    a.add_argument("--sure", type=float, default=0.9)
    g = a.parse_args()

    isimler = adlar()
    bas, son, toplam = sessizlikler(g.girdi, g.esik, g.sure)
    # konusma araliklari: [0 ya da onceki sessizlik sonu, sonraki sessizlik basi]
    araliklar, imlec = [], 0.0
    for b, e in zip(bas, son + [toplam] * (len(bas) - len(son))):
        if b - imlec > 0.15:
            araliklar.append((imlec, b))
        imlec = e
    if toplam - imlec > 0.15:
        araliklar.append((imlec, toplam))

    print(f"{len(araliklar)} parca bulundu, {len(isimler)} satir bekleniyor (sure {toplam:.1f} sn)")
    if len(araliklar) != len(isimler):
        for i, (x, y) in enumerate(araliklar, 1):
            print(f"  {i:2} {x:7.2f} - {y:7.2f}  ({y - x:.2f} sn)")
        sys.exit("HATA: sayi tutmadi, --esik / --sure ile tekrar dene")

    hedef = KOK / "build" / "spiker" / g.dil
    hedef.mkdir(parents=True, exist_ok=True)
    for ad, (x, y) in zip(isimler, araliklar):
        x, y = max(0.0, x - 0.05), min(toplam, y + 0.05)
        subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-i", str(g.girdi),
                        "-ss", f"{x:.3f}", "-to", f"{y:.3f}", "-ac", "1", "-ar", "44100",
                        "-af", "loudnorm=I=-16:TP=-1.5:LRA=11", "-c:a", "libvorbis", "-q:a", "4",
                        str(hedef / f"{ad}.ogg")], check=True)
        print(f"  {ad}: {y - x:.2f} sn")
    print(f"Bitti: {hedef}")


if __name__ == "__main__":
    main()

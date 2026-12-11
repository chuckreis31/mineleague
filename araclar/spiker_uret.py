"""Spiker satirlarini ElevenLabs ile uretir (Ar-Ge 25 P1, karar 11.12.2026).

Satirlar: docs/arge/25_ekler/spiker_kayit_metni.md tablosu (dosya adi, Turkce, English).
Cikti:    build/spiker/ham/<dil>/<dosya>.mp3  (var olan dosya yeniden URETILMEZ: kredi bosa gitmez)

Anahtar yalniz ortam degiskeninden okunur, hicbir yere yazilmaz:
    $env:ELEVENLABS_API_KEY = "..."      (PowerShell; anahtari sohbete yapistirma)

Kullanim:
    py araclar/spiker_uret.py --kuru                         satirlar + karakter sayisi, istek yok
    py araclar/spiker_uret.py --ses <voice_id> --deneme 3    ilk 3 satir, iki dil (ses secmek icin)
    py araclar/spiker_uret.py --ses <voice_id>               hepsi
    py araclar/spiker_uret.py --ses <id> --ses-en <id2>      Ingilizce baska sesle
    py araclar/spiker_uret.py --ses <id> --yalniz ilk_kan,ace --yeniden   belirli satirlari tekrar uret
"""
import argparse
import json
import os
import re
import sys
import urllib.error
import urllib.request
from pathlib import Path

KOK = Path(__file__).resolve().parent.parent
METIN = KOK / "docs" / "arge" / "25_ekler" / "spiker_kayit_metni.md"
CIKTI = KOK / "build" / "spiker" / "ham"
API = "https://api.elevenlabs.io/v1/text-to-speech/{ses}?output_format=mp3_44100_128"
SATIR = re.compile(r"^\|\s*(\d+)\s*\|\s*`([a-z0-9_]+)`\s*\|\s*([^|]+?)\s*\|\s*([^|]+?)\s*\|")


def satirlar():
    """(no, dosya, tr, en) listesi; ayni dosya adi bir kez."""
    sonuc, gorulen = [], set()
    for s in METIN.read_text(encoding="utf-8").splitlines():
        m = SATIR.match(s)
        if m and m.group(2) not in gorulen:
            gorulen.add(m.group(2))
            sonuc.append((int(m.group(1)), m.group(2), m.group(3), m.group(4)))
    if not sonuc:
        sys.exit(f"HATA: {METIN} icinde satir bulunamadi")
    return sonuc


def uret(anahtar, ses, model, metin, hedef, kararlilik):
    govde = {
        "text": metin,
        "model_id": model,
        "voice_settings": {"stability": kararlilik, "similarity_boost": 0.75, "style": 0.3,
                           "use_speaker_boost": True},
    }
    istek = urllib.request.Request(
        API.format(ses=ses), data=json.dumps(govde).encode("utf-8"), method="POST",
        headers={"xi-api-key": anahtar, "Content-Type": "application/json", "Accept": "audio/mpeg"})
    try:
        with urllib.request.urlopen(istek, timeout=120) as y:
            veri = y.read()
    except urllib.error.HTTPError as h:
        ayrinti = h.read().decode("utf-8", "replace")[:300]
        sys.exit(f"HATA {h.code}: {ayrinti}")
    hedef.parent.mkdir(parents=True, exist_ok=True)
    hedef.write_bytes(veri)


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--ses", help="ElevenLabs voice_id (Turkce; --ses-en yoksa Ingilizce de)")
    a.add_argument("--ses-en", help="Ingilizce icin ayri voice_id")
    a.add_argument("--model", default="eleven_multilingual_v2",
                   help="model_id (varsayilan eleven_multilingual_v2: Turkce destegi belgede acik)")
    a.add_argument("--dil", default="tr,en", help="tr,en | tr | en")
    a.add_argument("--deneme", type=int, help="yalniz ilk N satir")
    a.add_argument("--yalniz", help="virgulle dosya adlari")
    a.add_argument("--yeniden", action="store_true", help="var olan dosyanin uzerine uret")
    a.add_argument("--kararlilik", type=float, default=0.45, help="stability 0-1 (dusuk = daha canli)")
    a.add_argument("--kuru", action="store_true", help="istek gondermeden listele")
    g = a.parse_args()

    liste = satirlar()
    if g.yalniz:
        istenen = set(g.yalniz.split(","))
        liste = [s for s in liste if s[1] in istenen]
    if g.deneme:
        liste = liste[:g.deneme]
    diller = [d for d in g.dil.split(",") if d in ("tr", "en")]

    isler = []  # (dil, dosya, metin, hedef)
    for no, dosya, tr, en in liste:
        for dil in diller:
            hedef = CIKTI / dil / f"{dosya}.mp3"
            if hedef.exists() and not g.yeniden:
                continue
            isler.append((dil, dosya, tr if dil == "tr" else en, hedef))
    karakter = sum(len(m) for _, _, m, _ in isler)
    print(f"{len(isler)} istek, {karakter} karakter (Starter: ayda 30.000 kredi; multilingual v2 = karakter basi 1)")

    if g.kuru:
        for dil, dosya, metin, _ in isler:
            print(f"  [{dil}] {dosya}: {metin}")
        return
    if not g.ses:
        sys.exit("HATA: --ses <voice_id> gerekli (ya da --kuru)")
    anahtar = os.environ.get("ELEVENLABS_API_KEY")
    if not anahtar:
        sys.exit("HATA: ELEVENLABS_API_KEY ortam degiskeni yok")

    for i, (dil, dosya, metin, hedef) in enumerate(isler, 1):
        ses = g.ses_en if (dil == "en" and g.ses_en) else g.ses
        uret(anahtar, ses, g.model, metin, hedef, g.kararlilik)
        print(f"  {i}/{len(isler)} [{dil}] {dosya}")
    print(f"Bitti: {CIKTI}")


if __name__ == "__main__":
    main()

"""Savaş okunabilirliği sahnesinin (SavasOkunabilirlikTest) çıktısını ölçer ve özetler.

Kullanım:
  python araclar/savas_olcum.py                      son koşunun klasörünü işler (kapsam + temas sayfaları + ozet.txt)
  python araclar/savas_olcum.py --klasor <yol>       başka bir koşu klasörünü işler
  python araclar/savas_olcum.py --karsilastir <önceki klasör>
                                                     önce|sonra yan yana kareler + ölçüm farkı tablosu + piksel farkı
                                                     (aynı kodun iki koşusunda belirlenimlilik ölçüsü de budur)
  python araclar/savas_olcum.py --kaydet <hedef>     işlenmiş klasörü (kareler, olcum, temas sayfaları) hedefe kopyalar

Girdi: build/run/clientGameTest/savas-okunabilirlik/ (test yazar):
  <kadro>/<an>_<kamera>[_<katman>].png, gurultulu-stil/<şampiyon>_c-yan[_efektsiz].png, serbest-karisik/*.png,
  olcum.json (kare başına sayaçlar), olcum.txt.
Çıktı (aynı klasöre): kapsam.json, ozet.txt, temas_<kadro>.png, (karşılaştırmada) karsilastirma/.

Kapsam: bir katmanın ekranda kapladığı alan = "hepsi açık" kare ile "o katman kapalı" kare arasında, kanal farkı
ESIK'i aşan piksellerin oranı (oyun dondurulmuş, aynı an iki kez çizilir; PNG kayıpsız, eşik yalnız çizim
gürültüsüne karşı). "yalinmodel" = bütün mod katmanları + vanilya parçacıkları + HUD kapalı: toplam bindirme.
Merkez = ekranın ortadaki üçte biri (genişlik ve yükseklik).

Doygun beyaz (Ar-Ge 27 oturum A, beyaz perde): üç kanalı da >= BEYAZ_ESIK olan piksellerin oranı (tüm ekran / orta üçte bir).
"Efektin eklediği" = kare − aynı anın _efektsiz karesi (zeminin kendi beyazı çıkar). Yalnız PNG'den hesaplanır: eski taban
klasörleri de ölçülür (--karsilastir iki klasörü de hesaplar, tabana yazmaz).

Zemin renk kayması (Ar-Ge 27 tur 4/6, yer dolgusu zemini boyuyor mu): alt bölge ZEMIN_KUTU'da kare − aynı anın _efektsiz
karesi, piksel başına en büyük kanal farkı: ortalaması | farkı > 48 olan piksel % | kroma (en büyük − en küçük kanal) artışı.
"Tavansız" sütunu aynı karenin _tavansiz katmanı (yer dolgusu toplam tavanı kapalı); "işaretsiz" sütunu _isaretsiz
(mermi halkası ve ışın kenar şeridi kapalı, takım kenarı açık).
"""
from __future__ import annotations

import argparse
import json
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFont

KOK = Path(__file__).resolve().parent.parent
VARSAYILAN = KOK / "build" / "run" / "clientGameTest" / "savas-okunabilirlik"
ESIK = 12  # 0-255 kanal farkı; altı "aynı" sayılır
ANLAR = ["sakin", "carpisma", "yogun", "son"]
KAMERALAR = ["a-yakin", "a-geride", "b-arka", "c-yan", "d-kus"]
KATMAN_KAMERALARI = ["a-yakin", "a-geride", "c-yan"]
KATMANLAR = ["efektsiz", "parcaciksiz", "tozsuz", "cubuksuz", "yazisiz", "minyonsuz", "hudsuz", "yalinmodel", "tekrar", "tavansiz", "isaretsiz"]
# "tekrar" = aynı kare ikinci kez (hiçbir katman kapalı değil): kapsam ölçüsünün gürültü tabanı, ~0 olmalı
# "tavansiz" = yer dolgularının toplam opaklık tavanı kapalı (Ar-Ge 27 tur 6; aynı karede önce/sonra)
YOGUN = "yogun"
BEYAZ_ESIK = 240  # üç kanal da bu ve üstü = doygun beyaz


def yazi_tipi(boy: int):
    for ad in ("segoeui.ttf", "arial.ttf", "DejaVuSans.ttf"):
        try:
            return ImageFont.truetype(ad, boy)
        except OSError:
            continue
    return ImageFont.load_default(size=boy)


def fark_maskesi(a: Image.Image, b: Image.Image) -> Image.Image:
    """Kanal farkının en büyüğü ESIK'i aşan pikseller beyaz (L kipi)."""
    d = ImageChops.difference(a.convert("RGB"), b.convert("RGB"))
    r, g, bb = d.split()
    m = ImageChops.lighter(ImageChops.lighter(r, g), bb)
    return m.point(lambda v: 255 if v > ESIK else 0)


def oran(maske: Image.Image, kutu=None) -> float:
    if kutu:
        maske = maske.crop(kutu)
    h = maske.histogram()
    toplam = sum(h)
    return 100.0 * h[255] / toplam if toplam else 0.0


def merkez(boyut):
    w, h = boyut
    return (w // 3, h // 3, 2 * w // 3, 2 * h // 3)


def kapsam_hesapla(klasor: Path) -> dict:
    """{dosya: {"tum": %, "merkez": %}} — katman karesi ile aynı anın "hepsi" karesi arasında."""
    sonuc = {}
    for kadro_kl in sorted(p for p in klasor.iterdir() if p.is_dir()):
        for png in sorted(kadro_kl.glob("*.png")):
            ad = png.stem
            taban = None
            if kadro_kl.name.endswith("-stil") and ad.endswith("_efektsiz"):
                taban = kadro_kl / (ad[: -len("_efektsiz")] + ".png")
            else:
                for kat in KATMANLAR:
                    if ad.endswith("_" + kat):
                        taban = kadro_kl / (ad[: -len(kat) - 1] + ".png")
                        break
            if taban is None or not taban.exists():
                continue
            with Image.open(taban) as a, Image.open(png) as b:
                if a.size != b.size:
                    continue
                m = fark_maskesi(a, b)
                sonuc[f"{kadro_kl.name}/{png.name}"] = {"tum": round(oran(m), 2), "merkez": round(oran(m, merkez(a.size)), 2)}
    return sonuc


def doygun_beyaz(im: Image.Image, kutu=None) -> float:
    """Üç kanalı da BEYAZ_ESIK ve üstü olan piksellerin yüzdesi."""
    im = im.convert("RGB")
    if kutu:
        im = im.crop(kutu)
    r, g, b = im.split()
    m = ImageChops.darker(ImageChops.darker(r, g), b).point(lambda v: 255 if v >= BEYAZ_ESIK else 0)
    return oran(m)


def beyaz_hesapla(klasor: Path) -> dict:
    """{kare: {tum, merkez, [efektsizTum, efektsizMerkez, ekTum, ekMerkez]}}: yoğun an kareleri ve stil kareleri.
    ek* = efektin eklediği doygun beyaz (kare − _efektsiz), yüzde puanı."""
    sonuc = {}
    if not klasor.is_dir():
        return sonuc
    for kadro_kl in sorted(p for p in klasor.iterdir() if p.is_dir() and p.name != "karsilastirma"):
        for png in sorted(kadro_kl.glob("*.png")):
            ad = png.stem
            stil = kadro_kl.name.endswith("-stil")
            if not (ad.startswith(YOGUN + "_") or stil):
                continue
            if any(ad.endswith("_" + k) for k in KATMANLAR):
                continue
            with Image.open(png) as im:
                kutu = merkez(im.size)
                k = {"tum": round(doygun_beyaz(im), 2), "merkez": round(doygun_beyaz(im, kutu), 2)}
            es = kadro_kl / f"{ad}_efektsiz.png"
            if es.exists():
                with Image.open(es) as im:
                    k["efektsizTum"] = round(doygun_beyaz(im), 2)
                    k["efektsizMerkez"] = round(doygun_beyaz(im, merkez(im.size)), 2)
                k["ekTum"] = round(k["tum"] - k["efektsizTum"], 2)
                k["ekMerkez"] = round(k["merkez"] - k["efektsizMerkez"], 2)
            sonuc[f"{kadro_kl.name}/{png.name}"] = k
    return sonuc


def beyaz_tablosu(beyaz: dict, onceki: dict | None = None) -> list[str]:
    """Doygun beyaz tablosu (yoğun an + stil kareleri); önceki verilirse önce→sonra."""
    b = ["Doygun beyaz (üç kanal >= %d; %% tüm / %% orta üçte bir; ek = efektin eklediği, kare − _efektsiz):" % BEYAZ_ESIK]
    b.append(f"{'kare':<44} {'tüm':>15} {'orta':>15} {'ek tüm':>15} {'ek orta':>15}")

    def h(k, a):
        return "-" if not k or a not in k else f"{k[a]:.1f}"

    toplam = {"ekTum": [0.0, 0.0, 0], "ekMerkez": [0.0, 0.0, 0]}
    for ad in sorted(beyaz):
        k = beyaz[ad]
        o = (onceki or {}).get(ad)
        hucre = []
        for a in ("tum", "merkez", "ekTum", "ekMerkez"):
            hucre.append(f"{h(o, a)} → {h(k, a)}" if onceki is not None else h(k, a))
            if a in toplam and a in k and (onceki is None or (o and a in o)):
                toplam[a][1] += k[a]
                toplam[a][0] += o[a] if o else 0
                toplam[a][2] += 1
        b.append(f"{ad:<44} " + " ".join(f"{x:>15}" for x in hucre))
    for a, (t0, t1, n) in toplam.items():
        if n:
            b.append(f"  ortalama {a}: " + (f"{t0 / n:.2f} → {t1 / n:.2f}" if onceki is not None else f"{t1 / n:.2f}") + f"  ({n} kare)")
    return b


ZEMIN_KUTU = (0, 480, 1350, 840)  # 1706×960 karede alt bölge (HUD'un solu, ufkun altı)


def zemin_kaymasi(kare: Path, efektsiz: Path) -> tuple[float, float, float] | None:
    """(ortalama en büyük kanal farkı, % fark > 48, ortalama kroma artışı) — kare − _efektsiz, ZEMIN_KUTU içinde."""
    if not kare.exists() or not efektsiz.exists():
        return None
    with Image.open(kare) as a, Image.open(efektsiz) as b:
        if a.size != b.size:
            return None
        a, b = a.convert("RGB").crop(ZEMIN_KUTU), b.convert("RGB").crop(ZEMIN_KUTU)
        pa, pb = a.get_flattened_data(), b.get_flattened_data()
    n = top = buyuk = kroma = 0
    for x, y in zip(pa, pb):
        d = max(abs(x[0] - y[0]), abs(x[1] - y[1]), abs(x[2] - y[2]))
        top += d
        n += 1
        if d > 48:
            buyuk += 1
        kroma += (max(x) - min(x)) - (max(y) - min(y))
    return (top / n, 100 * buyuk / n, kroma / n) if n else None


def zemin_tablosu(klasor: Path, onceki: Path | None = None) -> list[str]:
    """Yoğun an × katman kameraları: zemin renk kayması (önceki verilirse önce → sonra) ve aynı karenin tavansız hâli."""
    b = ["Zemin renk kayması (alt bölge %s; kare − _efektsiz; ort. en büyük kanal farkı | %% fark>48 | kroma artışı):" % (ZEMIN_KUTU,)]
    if onceki is not None:
        b.append(f"  önce: {onceki.name}")
    for kadro_kl in sorted(p for p in klasor.iterdir() if p.is_dir() and not p.name.startswith("serbest") and p.name != "karsilastirma"
                           and not p.name.endswith("-stil")):
        for kam in KATMAN_KAMERALARI:
            ad = f"{YOGUN}_{kam}"
            v = zemin_kaymasi(kadro_kl / f"{ad}.png", kadro_kl / f"{ad}_efektsiz.png")
            if v is None:
                continue
            f = lambda t: f"{t[0]:6.1f} | {t[1]:5.1f} | {t[2]:5.1f}" if t else f"{'-':>22}"
            hucre = f(v)
            if onceki is not None:
                o = zemin_kaymasi(onceki / kadro_kl.name / f"{ad}.png", onceki / kadro_kl.name / f"{ad}_efektsiz.png")
                hucre = f"{f(o)}  →  {hucre}"
            t = zemin_kaymasi(kadro_kl / f"{ad}_tavansiz.png", kadro_kl / f"{ad}_efektsiz.png")
            i = zemin_kaymasi(kadro_kl / f"{ad}_isaretsiz.png", kadro_kl / f"{ad}_efektsiz.png")
            b.append(f"  {kadro_kl.name + '/' + ad:<28} {hucre}    (tavansız {f(t)})    (işaretsiz {f(i)})")
    return b


def olcum_oku(klasor: Path) -> dict:
    p = klasor / "olcum.json"
    if not p.exists():
        return {}
    return json.loads(p.read_text(encoding="utf-8"))


def kare_dizini(olcum: dict) -> dict:
    return {k["dosya"]: k for k in olcum.get("kareler", [])}


def kisa_olcum(k: dict | None) -> str:
    if not k:
        return ""
    return (f"ef {k.get('efekt', 0)} pç {k.get('parcacikCizilen', 0)} çb {k.get('cubuk', 0)}"
            f"/{k.get('cubukBinenCift', 0)} yz {k.get('yazi', 0)}")


def temas_sayfasi(klasor: Path, kadro: str, kareler: dict, kapsam: dict) -> Path | None:
    kl = klasor / kadro
    if not kl.is_dir():
        return None
    yt = yazi_tipi(15)
    yt_kucuk = yazi_tipi(13)
    yt_buyuk = yazi_tipi(22)
    # Üst bölüm: an × kamera (384×216), alt bölüm: yoğun an, katman × kamera (213×120)
    w1, h1, e1 = 384, 216, 40
    w2, h2, e2 = 213, 120, 36
    ust = len(ANLAR) * (h1 + e1)
    alt_sutun = 1 + len(KATMANLAR)
    alt = len(KATMAN_KAMERALARI) * (h2 + e2)
    genislik = max(len(KAMERALAR) * w1, alt_sutun * w2) + 10
    yukseklik = 50 + ust + 40 + alt + 10
    sayfa = Image.new("RGB", (genislik, yukseklik), (24, 24, 28))
    c = ImageDraw.Draw(sayfa)
    c.text((8, 10), f"Savaş okunabilirliği — {kadro}  (an × kamera; altta '{YOGUN}' anı katman katman, % = katmanın kapsamı)",
           font=yt_buyuk, fill=(235, 235, 235))

    def kutu(x, y, w, h, png: Path, etiket1: str, etiket2: str):
        if png.exists():
            with Image.open(png) as im:
                sayfa.paste(im.convert("RGB").resize((w, h), Image.LANCZOS), (x, y))
        else:
            c.rectangle((x, y, x + w - 1, y + h - 1), outline=(120, 40, 40))
            c.text((x + 6, y + 6), "yok", font=yt, fill=(200, 80, 80))
        c.text((x + 3, y + h + 2), etiket1, font=yt_kucuk, fill=(230, 230, 230))
        c.text((x + 3, y + h + 17), etiket2, font=yt_kucuk, fill=(170, 200, 230))

    y = 50
    for an in ANLAR:
        for i, kam in enumerate(KAMERALAR):
            ad = f"{an}_{kam}"
            kutu(i * w1, y, w1 - 4, h1, kl / f"{ad}.png", ad, kisa_olcum(kareler.get(f"{kadro}/{ad}.png")))
        y += h1 + e1
    y += 10
    c.text((8, y), f"'{YOGUN}' anı — katmanlar (kapsam %: tüm ekran / orta üçte bir)", font=yt_buyuk, fill=(235, 235, 235))
    y += 30
    for kam in KATMAN_KAMERALARI:
        ad = f"{YOGUN}_{kam}"
        kutu(0, y, w2 - 4, h2, kl / f"{ad}.png", f"{kam} hepsi", kisa_olcum(kareler.get(f"{kadro}/{ad}.png")))
        for j, kat in enumerate(KATMANLAR):
            k = kapsam.get(f"{kadro}/{ad}_{kat}.png")
            e2y = f"%{k['tum']:.1f} / %{k['merkez']:.1f}" if k else "-"
            kutu((j + 1) * w2, y, w2 - 4, h2, kl / f"{ad}_{kat}.png", kat, e2y)
        y += h2 + e2
    hedef = klasor / f"temas_{kadro}.png"
    sayfa.save(hedef)
    return hedef


def ozet(klasor: Path, olcum: dict, kapsam: dict) -> str:
    kareler = kare_dizini(olcum)
    meta = olcum.get("meta", {})
    b = []
    b.append("Savaş okunabilirliği — ölçüm özeti")
    b.append(f"çözünürlük {meta.get('cozunurluk')}  GUI {meta.get('guiOlcegi')}  FOV {meta.get('fov')}  "
             f"kare sınırı {meta.get('kareSiniri')}  görüş {meta.get('gorusMesafesi')}  süre {meta.get('sureSn')} sn")
    b.append("")
    b.append("Kadro × an (kamera a-yakın, hepsi açık): ef = canlı mod efekti, pç = çizilen vanilya parçacığı, "
             "çb = can çubuğu, binen/yakın = ekranda kesişen / 2 çubuk boyundan yakın çubuk çifti, yz = savaş yazısı, "
             "ms = kare süresi ort / en kötü %5 (an çevresi ±10 tick), kapsam = yoğun anda katmanın a-yakın kapsamı")
    b.append(f"{'kadro':<10} {'an':<9} {'ef':>4} {'pç':>6} {'toz':>5} {'çb':>4} {'binen':>5} {'yakın':>5} {'yz':>4} {'ms ort':>7} {'ms %5':>7}")
    kadrolar = olcum.get("kadrolar", {})
    for kadro, bilgi in kadrolar.items():
        if kadro.startswith("serbest"):
            continue
        anlar = bilgi.get("anlar", {})
        for an in ANLAR:
            k = kareler.get(f"{kadro}/{an}_a-yakin.png", {})
            a = anlar.get(an, {}) if isinstance(anlar.get(an), dict) else {}
            b.append(f"{kadro:<10} {an:<9} {k.get('efekt', '-'):>4} {k.get('parcacikCizilen', '-'):>6} {k.get('tozCizilen', '-'):>5} "
                     f"{k.get('cubuk', '-'):>4} {k.get('cubukBinenCift', '-'):>5} {k.get('cubukYakinCift', '-'):>5} {k.get('yazi', '-'):>4} "
                     f"{a.get('kareMsOrt', '-'):>7} {a.get('kareMsKotu5', '-'):>7}")
        b.append(f"{'':<10} yazı (sahne boyu en çok aynı anda): {anlar.get('yaziSahneBoyuEnCok', '-')}")
    b.append("")
    b.append("Katman kapsamı, yoğun an (% tüm ekran / % orta üçte bir):")
    b.append(f"{'kadro':<10} {'kamera':<9} " + " ".join(f"{k:>14}" for k in KATMANLAR))
    for kadro in kadrolar:
        if kadro.startswith("serbest"):
            continue
        for kam in KATMAN_KAMERALARI:
            hucre = []
            for kat in KATMANLAR:
                k = kapsam.get(f"{kadro}/{YOGUN}_{kam}_{kat}.png")
                hucre.append(f"{k['tum']:5.1f} / {k['merkez']:5.1f}" if k else f"{'-':>14}")
            b.append(f"{kadro:<10} {kam:<9} " + " ".join(f"{h:>14}" for h in hucre))
    b.append("")
    # Stil gürültüsü: ilkel sayısı (test) + şampiyon başına efekt kapsamı (gurultulu-stil çiftleri)
    stiller = olcum.get("stilGurultu", [])
    if stiller:
        b.append("Stil gürültüsü (gürültülü kadro, boş sahnede Q-W-E-R tek tek; ilkel = Ciz çağrısı / kare):")
        # yalnız atanın kendi stilleri (sahnedeki diğerlerinin sürekli görselleri sayılmaz) + ortak stiller
        sirali = sorted((o for o in stiller if o.get("kendi", True)), key=lambda o: (-o.get("ortIlkel", 0), -o.get("enCokIlkel", 0)))
        b.append(f"{'#':>2} {'stil':>6} {'sahip':<26} {'şampiyon':<16} {'ort ilkel':>9} {'en çok':>7} {'kare':>5}")
        for i, o in enumerate(sirali[:10], 1):
            b.append(f"{i:>2} {o['stil']:>6} {o.get('sahip', ''):<26} {o['sampiyon']:<16} {o.get('ortIlkel', 0):>9} "
                     f"{o.get('enCokIlkel', 0):>7} {o.get('kareSayisi', 0):>5}")
        b.append("")
        b.append("Şampiyon başına efekt kapsamı (Q+W+E+R'den 24 tick sonra, c-yan; % tüm / % orta; atış + = bekleme başladı):")
        satir = []
        for ad, k in kapsam.items():
            if "-stil/" in ad:
                sampiyon = ad.split("/", 1)[1].split("_c-yan")[0]
                satir.append((k["tum"], k["merkez"], sampiyon))
        for tum, mer, s in sorted(satir, reverse=True):
            b.append(f"   {s:<16} %{tum:5.1f} / %{mer:5.1f}   {olcum.get('stilAtis', {}).get(s, '')}")
        b.append("")
    seri = kadrolar.get("serbest-karisik", {}).get("seri", [])
    if seri:
        ms = sorted(x["ms"] for x in seri if x.get("ms", 0) > 0)
        if ms:
            n = max(1, len(ms) // 20)
            b.append(f"Serbest (karışık, bot zekâsı): kare ms ort {sum(ms) / len(ms):.2f}, en kötü %5 {sum(ms[-n:]) / n:.2f}, "
                     f"en çok efekt {max(x['efekt'] for x in seri)}, en çok yazı {max(x['yazi'] for x in seri)}")
    return "\n".join(b) + "\n"


def isle(klasor: Path) -> None:
    if not klasor.is_dir():
        sys.exit(f"klasör yok: {klasor}")
    olcum = olcum_oku(klasor)
    kapsam = kapsam_hesapla(klasor)
    (klasor / "kapsam.json").write_text(json.dumps(kapsam, ensure_ascii=False, indent=1), encoding="utf-8")
    kareler = kare_dizini(olcum)
    for kadro in olcum.get("kadrolar", {}):
        if kadro.startswith("serbest"):
            continue
        p = temas_sayfasi(klasor, kadro, kareler, kapsam)
        if p:
            print("temas sayfası:", p)
    beyaz = beyaz_hesapla(klasor)
    (klasor / "beyaz.json").write_text(json.dumps(beyaz, ensure_ascii=False, indent=1), encoding="utf-8")
    metin = ozet(klasor, olcum, kapsam) + "\n" + "\n".join(beyaz_tablosu(beyaz)) + "\n\n" + "\n".join(zemin_tablosu(klasor)) + "\n"
    (klasor / "ozet.txt").write_text(metin, encoding="utf-8")
    print(metin)


def karsilastir(onceki: Path, sonraki: Path) -> None:
    """Aynı adlı kareleri yan yana koyar, piksel farkını ve ölçüm farkını yazar."""
    hedef = sonraki / "karsilastirma"
    hedef.mkdir(exist_ok=True)
    yt = yazi_tipi(18)
    o1, o2 = kare_dizini(olcum_oku(onceki)), kare_dizini(olcum_oku(sonraki))
    alanlar = ["efekt", "yazi", "parcacikCizilen", "tozCizilen", "cubuk", "cubukBinenCift", "cubukYakinCift", "etiket", "ilkel"]
    satirlar = [f"{'kare':<42} {'piksel farkı %':>14} " + " ".join(f"{a[:10]:>11}" for a in alanlar)]
    farklar = []
    for png in sorted(sonraki.rglob("*.png")):
        goreli = png.relative_to(sonraki).as_posix()
        if goreli.startswith("karsilastirma/") or png.name.startswith("temas_"):
            continue
        eski = onceki / goreli
        if not eski.exists():
            continue
        with Image.open(eski) as a, Image.open(png) as b:
            a, b = a.convert("RGB"), b.convert("RGB")
            pf = oran(fark_maskesi(a, b)) if a.size == b.size else 100.0
            farklar.append(pf)
            w, h = a.size
            yan = Image.new("RGB", (w * 2 + 6, h + 30), (20, 20, 20))
            yan.paste(a, (0, 30))
            yan.paste(b.resize(a.size), (w + 6, 30))
            c = ImageDraw.Draw(yan)
            c.text((6, 4), f"önce: {onceki.name}", font=yt, fill=(230, 230, 230))
            c.text((w + 12, 4), f"sonra: {sonraki.name}   (piksel farkı %{pf:.2f})", font=yt, fill=(230, 230, 230))
            (hedef / goreli.replace("/", "__")).parent.mkdir(parents=True, exist_ok=True)
            yan.save(hedef / goreli.replace("/", "__"))
        k1, k2 = o1.get(goreli, {}), o2.get(goreli, {})
        hucre = []
        for a_ in alanlar:
            v1, v2 = k1.get(a_), k2.get(a_)
            hucre.append(f"{v1}->{v2}" if v1 != v2 else f"{v2}")
        satirlar.append(f"{goreli:<42} {pf:>14.2f} " + " ".join(f"{h:>11}" for h in hucre))
    if farklar:
        s = sorted(farklar)
        satirlar.insert(0, f"{len(s)} kare; piksel farkı % ort {sum(s) / len(s):.2f}, ortanca {s[len(s) // 2]:.2f}, en çok {s[-1]:.2f} "
                           f"(eşik {ESIK}/255)\n")
    satirlar.append("")
    satirlar.extend(beyaz_tablosu(beyaz_hesapla(sonraki), beyaz_hesapla(onceki)))
    satirlar.append("")
    satirlar.extend(zemin_tablosu(sonraki, onceki))
    metin = "\n".join(satirlar) + "\n"
    (hedef / "fark.txt").write_text(metin, encoding="utf-8")
    print(metin)
    print("yan yana kareler:", hedef)


def kaydet(kaynak: Path, hedef: Path) -> None:
    if hedef.exists() and any(hedef.iterdir()):
        sys.exit(f"hedef dolu, üzerine yazılmaz: {hedef}")
    shutil.copytree(kaynak, hedef, dirs_exist_ok=True)
    print("kaydedildi:", hedef)


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--klasor", type=Path, default=VARSAYILAN, help="koşu klasörü (varsayılan: son test çıktısı)")
    ap.add_argument("--karsilastir", type=Path, help="önceki koşu klasörü: önce|sonra")
    ap.add_argument("--kaydet", type=Path, help="işlenmiş klasörü bu yola kopyala")
    ap.add_argument("--yalniz-karsilastir", action="store_true", help="kapsam/temas üretmeden yalnız karşılaştır")
    a = ap.parse_args()
    if not a.yalniz_karsilastir:
        isle(a.klasor)
    if a.karsilastir:
        karsilastir(a.karsilastir, a.klasor)
    if a.kaydet:
        kaydet(a.klasor, a.kaydet)


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    main()

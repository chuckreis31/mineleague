"""3B şampiyon modeli kontak sayfası: ModelTest'i koşar, ekran görüntülerini şampiyon başına tek etiketli resimde birleştirir.

    python araclar/model_onizleme.py kral_muhafizi zehirli_izci     testi koş + sayfaları üret
    python araclar/model_onizleme.py                                modeli olan bütün şampiyonlar
    python araclar/model_onizleme.py --kitaplik kral_muhafizi       ortak klip kitaplığının bütün kliplerini de o modelde göster
    python araclar/model_onizleme.py --yalniz-birlestir [id ...]    testi koşma, eldeki ekran görüntülerinden üret
    python araclar/model_onizleme.py --cikti <klasör> [--onek ad-] ...   sayfaları başka klasöre de kopyala (ör. not klasörü;
                                                                    adı <onek><id>.png, varsayılan model-)

Çıktı: build/model-onizleme/<id>.png. Satırlar: dört açı (ön, çapraz = sağ ön, yan = sağ, arka; model başka bir oyuncuda)
· bağlanan her klibin üç karesi (%20, %40, %70 ya da bağlamanın onizleme(...) oranları; etikette yüzde) · --kitaplik ile
ortak klipler ve insanda hazır taşıma pozları · sol elli oyuncu (duruş, vuruş), yandan yürüme, 20 blok uzaktan oyun açısıyla, görünüş bayrağı açık hâl (k.gizle)
· kendi oyuncusunda yürüme, gizlenmiş (yarı saydam) hâl, birinci şahıs el/silah ve vuruş. Model kareleri boş oda karesinden
(0-bos-*) ayrılıp yakın kırpılır: minik model de hücreyi doldurur. Bakarken: kırık / havada duran parça, ters eksen, ters ya da kaymış doku, gövdeye giren silah, birinci şahısta
insan kolu (tam / minik modelde olmamalı).
"""
import os
import re
import shutil
import subprocess
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

KOK = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
EKRAN = os.path.join(KOK, "build", "run", "clientGameTest", "screenshots")
CIKTI = os.path.join(KOK, "build", "model-onizleme")
HUCRE = 250          # kare hücre (model boş oda karesinden ayrılıp yakın kırpılır; boş kare yoksa ortadan)
BOSLUK = 6
ETIKET = 18
ZEMIN = (34, 36, 40)
YAZI = (230, 230, 230)


def yazi_tipi(boy):
    for ad in ("segoeui.ttf", "arial.ttf", "DejaVuSans.ttf"):
        try:
            return ImageFont.truetype(ad, boy)
        except OSError:
            pass
    return ImageFont.load_default()


def goruntuler(kimlik):
    """{etiket: yol}: bu şampiyonun en yeni ekran görüntüleri (dosya adı NNNN_model-<id>-<etiket>.png)."""
    on_ek = "model-" + kimlik.replace("_", "-") + "-"
    bulunan = {}
    if not os.path.isdir(EKRAN):
        return bulunan
    for dosya in os.listdir(EKRAN):
        m = re.match(r"\d+_(.+)\.png$", dosya)
        if not m or not m.group(1).startswith(on_ek):
            continue
        etiket = m.group(1)[len(on_ek):]
        yol = os.path.join(EKRAN, dosya)
        if etiket not in bulunan or os.path.getmtime(yol) > os.path.getmtime(bulunan[etiket]):
            bulunan[etiket] = yol
    return bulunan


def kare(yol, bos=None):
    """Ekran görüntüsünden kare hücre. bos (aynı kamera yerinden boş oda karesi) varsa model farktan bulunup yakın kırpılır
    (minik model de hücreyi doldurur); yoksa ortadan kare kırpılır."""
    im = Image.open(yol).convert("RGB")
    w, h = im.size
    kutu = model_kutusu(im, bos) if bos else None
    if kutu:
        x0, y0, x1, y1 = kutu
        kenar = int(max(x1 - x0, y1 - y0) * 1.18) + 8
        kenar = max(kenar, h // 3)                      # çok küçük kırpma pikselleri şişirmesin
        cx, cy = (x0 + x1) // 2, (y0 + y1) // 2
        kenar = min(kenar, h, w)
        sol = max(0, min(w - kenar, cx - kenar // 2))
        ust = max(0, min(h - kenar, cy - kenar // 2))
        im = im.crop((sol, ust, sol + kenar, ust + kenar))
    else:
        kenar = min(w, h)
        im = im.crop(((w - kenar) // 2, 0, (w - kenar) // 2 + kenar, kenar))
    return im.resize((HUCRE, HUCRE), Image.LANCZOS)


def model_kutusu(im, bos_yol):
    """Boş oda karesinden farklı piksellerin sınır kutusu (gürültüye karşı eşik + küçük lekeler atlanır); bulunamazsa None."""
    try:
        bos = Image.open(bos_yol).convert("RGB")
    except OSError:
        return None
    if bos.size != im.size:
        return None
    fark = ImageChops.difference(im, bos).convert("L").point(lambda v: 255 if v > 16 else 0)  # gri zeminde gri çelik de girsin
    fark = fark.filter(ImageFilter.MinFilter(3))       # tek piksellik titreşimi at
    return fark.getbbox()


def genis(yol):
    """Birinci şahıs: bütün kare, hücre yüksekliğine küçültülmüş (el sağ altta)."""
    im = Image.open(yol).convert("RGB")
    w, h = im.size
    return im.resize((int(w * HUCRE / h), HUCRE), Image.LANCZOS)


def sayfa(kimlik):
    g = goruntuler(kimlik)
    if not g:
        print("ekran görüntüsü yok:", kimlik, "(" + EKRAN + ")")
        return None

    def bos(aci):
        return g.get("0-bos-" + aci)

    satirlar = []  # her satır: [(etiket, resim)]
    acilar = [(e, ad, a) for e, ad, a in (("1-on", "ön", "on"), ("2-capraz", "çapraz (sağ ön)", "capraz"), ("3-yan", "yan (sağ)", "yan"),
                                          ("4-arka", "arka", "arka")) if e in g]
    if acilar:
        satirlar.append([(ad, kare(g[e], bos(a))) for e, ad, a in acilar])
    # klipler: 5-klip-<tetik>-<klip>-<n>[-<yüzde>]; satır başına iki klip (6 kare)
    klipler = {}
    for etiket in g:
        m = re.match(r"5-klip-(.+?)-(\d)(?:-(\d+))?$", etiket)
        if m:
            klipler.setdefault(m.group(1), {})[int(m.group(2))] = (g[etiket], m.group(3))
    sira = {"vurus": 0, "q": 1, "w": 2, "e": 3, "r": 4, "geri": 5}
    adlar = sorted(klipler, key=lambda a: (sira.get(a.split("-")[0], 9), a))
    for i in range(0, len(adlar), 2):
        satir = []
        for ad in adlar[i:i + 2]:
            for n in sorted(klipler[ad]):
                yol, yuzde = klipler[ad][n]
                tetik, _, klip = ad.partition("-")
                ne = ("%%%s" % yuzde) if yuzde else "%d/3" % n
                satir.append(("%s: %s  %s" % (tetik.upper() if len(tetik) == 1 else tetik, klip, ne), kare(yol, bos("capraz"))))
        satirlar.append(satir)
    # -PmodelKitaplik ile çekilmiş ortak kitaplık klipleri: 9-kitaplik-<klip>-<n>
    kitaplik = {}
    for etiket in g:
        m = re.match(r"9-kitaplik-(.+)-(\d)$", etiket)
        if m:
            kitaplik.setdefault(m.group(1), {})[int(m.group(2))] = g[etiket]
    adlar = sorted(kitaplik)
    for i in range(0, len(adlar), 2):
        satir = []
        for ad in adlar[i:i + 2]:
            for n in sorted(kitaplik[ad]):
                satir.append(("kitaplık: %s  %d/3" % (ad, n), kare(kitaplik[ad][n], bos("capraz"))))
        satirlar.append(satir)
    pozlar = sorted(e for e in g if e.startswith("13-poz-"))
    if pozlar:
        satirlar.append([("taşıma pozu: " + e[len("13-poz-"):], kare(g[e], bos("capraz"))) for e in pozlar])
    ek = []
    for e, ad, a in (("12-solak", "sol elli", "solcapraz"), ("12-solak-vurus", "sol elli vuruş", "solcapraz"),
                     ("10-yandan-yurume-1", "yandan yürüme 1", "yanyurume"), ("10-yandan-yurume-2", "yandan yürüme 2", "yanyurume"),
                     ("11-uzak", "20 blok, oyun açısı", "uzak"),
                     ("14-bayrak-capraz", "görünüş bayrağı açık", "capraz"), ("14-bayrak-arka", "görünüş bayrağı açık (arka)", "arka")):
        if e in g:
            ek.append((ad, kare(g[e], bos(a))))
    if ek:
        satirlar.append(ek)
    son = []
    for e, ad, tur in (("6-yurume-1", "yürüme 1 (kendi)", kare), ("6-yurume-2", "yürüme 2", kare), ("7-hayalet", "gizlenmiş", kare),
                       ("8-birinci", "birinci şahıs", genis), ("8-birinci-vurus", "birinci şahıs vuruş", genis)):
        if e in g:
            son.append((ad, tur(g[e])))
    if son:
        satirlar.append(son)

    baslik_boy = 34
    en = max(sum(r.size[0] + BOSLUK for _, r in satir) for satir in satirlar) + BOSLUK
    boy = baslik_boy + len(satirlar) * (HUCRE + ETIKET + BOSLUK) + BOSLUK
    out = Image.new("RGB", (en, boy), ZEMIN)
    ciz = ImageDraw.Draw(out)
    ciz.text((BOSLUK, 6), kimlik, fill=(255, 214, 110), font=yazi_tipi(20))
    kucuk = yazi_tipi(13)
    y = baslik_boy
    for satir in satirlar:
        x = BOSLUK
        for etiket, resim in satir:
            out.paste(resim, (x, y))
            ciz.text((x + 2, y + HUCRE + 1), etiket, fill=YAZI, font=kucuk)
            x += resim.size[0] + BOSLUK
        y += HUCRE + ETIKET + BOSLUK
    os.makedirs(CIKTI, exist_ok=True)
    yol = os.path.join(CIKTI, kimlik + ".png")
    out.save(yol)
    return yol


def main():
    arg = sys.argv[1:]
    yalniz = "--yalniz-birlestir" in arg
    kopya = None
    if "--cikti" in arg:
        i = arg.index("--cikti")
        kopya = arg[i + 1]
        del arg[i:i + 2]
    onek = "model-"
    if "--onek" in arg:
        i = arg.index("--onek")
        onek = arg[i + 1]
        del arg[i:i + 2]
    kitaplik = "--kitaplik" in arg
    kimlikler = [a for a in arg if not a.startswith("--")]
    if not yalniz:
        komut = [os.path.join(KOK, "gradlew.bat" if os.name == "nt" else "gradlew"), "runClientGameTest", "-Ptest=ModelTest", "--console=plain"]
        if kimlikler:
            komut.append("-Pmodel=" + ",".join(kimlikler))
        if kitaplik:
            komut.append("-PmodelKitaplik")
        print("ModelTest koşuyor (1-3 dk)...", flush=True)
        log = os.path.join(KOK, "build", "model-onizleme.log")
        os.makedirs(os.path.dirname(log), exist_ok=True)
        with open(log, "w", encoding="utf-8", errors="replace") as f:
            kod = subprocess.call(komut, cwd=KOK, stdout=f, stderr=subprocess.STDOUT, shell=False)
        if kod != 0:
            print("ModelTest düştü (kod %d): %s ve build/run/clientGameTest/test-ozeti.txt" % (kod, log))
    if kimlikler:  # dönüşümlü şampiyonun ikinci biçimleri (ModelTest "<id>_<ek>" adıyla çeker): ayrı sayfa
        ekler = []
        for dosya in os.listdir(EKRAN) if os.path.isdir(EKRAN) else []:
            m = re.match(r"\d+_model-(.+)-1-on\.png$", dosya)
            if m:
                ad = m.group(1).replace("-", "_")
                if any(ad.startswith(k + "_") for k in kimlikler) and ad not in kimlikler and ad not in ekler:
                    ekler.append(ad)
        kimlikler = kimlikler + sorted(ekler)
    if not kimlikler:  # eldeki bütün model görüntüleri
        adlar = set()
        for dosya in os.listdir(EKRAN) if os.path.isdir(EKRAN) else []:
            m = re.match(r"\d+_model-(.+)-1-on\.png$", dosya)
            if m:
                adlar.add(m.group(1).replace("-", "_"))
        kimlikler = sorted(adlar)
    for kimlik in kimlikler:
        yol = sayfa(kimlik)
        if yol:
            print("kontak sayfası:", yol)
            if kopya:
                os.makedirs(kopya, exist_ok=True)
                shutil.copy(yol, os.path.join(kopya, onek + kimlik + ".png"))


if __name__ == "__main__":
    main()

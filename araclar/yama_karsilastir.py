"""LoL yamasının (Riot Data Dragon) sayılarını moddaki değerlerle karşılaştırır; yalnız rapor yazar, hiçbir dosyayı değiştirmez.

Kullanım:
  python araclar/yama_karsilastir.py --surum 16.25.1              Data Dragon'dan indirir (~/.sampiyonlar/ddragon/<sürüm>/)
  python araclar/yama_karsilastir.py --kaynak KLASOR              önceden indirilmiş championFull.json / item.json / summoner.json
  python araclar/yama_karsilastir.py --son-surum                  Data Dragon'daki en yeni sürümü yazar ve çıkar
  ... --json cikti.json                                           farkları makinece okunur biçimde de yaz

Karşılaştırılanlar (Data Dragon'da olanlar):
  - şampiyon temel değerleri: can, can yenileme, mana, mana yenileme, zırh, büyü direnci, saldırı gücü (+seviye başı),
    saldırı hızı, seviye başı saldırı hızı (%), menzil, hareket hızı
  - yetenek bekleme süreleri ve mana bedelleri (Q/W/E/R; yalnız modda düz dizi olarak duranlar)
  - eşya toplam altını ve düz statları (can, mana, zırh, büyü direnci, SG, YG, saldırı hızı, kritik, hareket, can çalma)
  - sihirdar büyüsü bekleme süreleri
Data Dragon yetenek hasarlarını ve rün sayılarını vermez: onlar yama notlarından elle okunur.

Eşleştirme: şampiyonlar `super("<kimlik>", "<LoL adı>")` satırından (icerik/lol/main/java/.../champions/*.java),
eşya ve büyüler İngilizce dil dosyasındaki adlarından (icerik/lol/veri/lang/en_us/esya.json, buyu.json). Eşleşmeyen
moddaki kayıtlar ve modda olmayan Data Dragon kayıtları ayrıca listelenir (yeni şampiyon/eşya adayları).

Çıkış kodu: 0 = fark yok, 1 = fark var, 2 = hata.
"""
import argparse
import json
import re
import sys
import urllib.request
from pathlib import Path

KOK = Path(__file__).resolve().parent.parent
ICERIK = KOK / "icerik" / "lol"
VERI = ICERIK / "veri" / "lol"
DIL = ICERIK / "veri" / "lang" / "en_us"
DDRAGON = "https://ddragon.leagueoflegends.com"
DOSYALAR = ("championFull.json", "item.json", "summoner.json")

# Data Dragon şampiyon statı -> (mod anahtarı, dizi indisi ya da None)
SAMPIYON_STAT = {
    "hp": ("can", 0), "hpperlevel": ("can", 1),
    "hpregen": ("canYenileme", 0), "hpregenperlevel": ("canYenileme", 1),
    "mp": ("mana", 0), "mpperlevel": ("mana", 1),
    "mpregen": ("manaYenileme", 0), "mpregenperlevel": ("manaYenileme", 1),
    "armor": ("zirh", 0), "armorperlevel": ("zirh", 1),
    "spellblock": ("buyuDirenci", 0), "spellblockperlevel": ("buyuDirenci", 1),
    "attackdamage": ("saldiriGucu", 0), "attackdamageperlevel": ("saldiriGucu", 1),
    "attackspeed": ("saldiriHizi", None), "attackspeedperlevel": ("saldiriHiziArtisi", None),
    "attackrange": ("menzil", None), "movespeed": ("hareketHizi", None),
}
# Data Dragon eşya statı -> mod anahtarı (ikisi de oran olarak: 0.25 = %25)
ESYA_STAT = {
    "FlatHPPoolMod": "can", "FlatMPPoolMod": "mana", "FlatArmorMod": "zirh", "FlatSpellBlockMod": "buyuDirenci",
    "FlatPhysicalDamageMod": "ad", "FlatMagicDamageMod": "ap", "PercentAttackSpeedMod": "saldiriHizi",
    "FlatCritChanceMod": "kritik", "PercentMovementSpeedMod": "hareket", "FlatMovementSpeedMod": "hareketDuz",
    "PercentLifeStealMod": "canCalma",
}
YETENEK_HARF = "QWER"


def ad_anahtari(ad):
    return re.sub(r"[^a-z0-9]", "", str(ad).lower())


def esit(a, b):
    try:
        return abs(float(a) - float(b)) < 1e-6
    except (TypeError, ValueError):
        return a == b


def json_oku(yol):
    return json.loads(Path(yol).read_text(encoding="utf-8"))


def indir(url):
    istek = urllib.request.Request(url, headers={"User-Agent": "MineLeague-yama-karsilastir"})
    with urllib.request.urlopen(istek, timeout=60) as y:
        return y.read()


def son_surum():
    return json.loads(indir(DDRAGON + "/api/versions.json"))[0]


def kaynak_hazirla(surum):
    klasor = Path.home() / ".sampiyonlar" / "ddragon" / surum
    klasor.mkdir(parents=True, exist_ok=True)
    for ad in DOSYALAR:
        hedef = klasor / ad
        if not hedef.exists():
            hedef.write_bytes(indir(f"{DDRAGON}/cdn/{surum}/data/en_US/{ad}"))
    return klasor


# ---- Moddaki veriyi okuma -----------------------------------------------------------------------------------------
def mod_sampiyon_adlari(java_kok=ICERIK / "main" / "java"):
    """{ mod kimliği: LoL adı } — şampiyon sınıflarındaki super("kimlik", "LoL adı") satırından."""
    desen = re.compile(r'super\(\s*"([a-z0-9_]+)"\s*,\s*"([^"]+)"')
    sonuc = {}
    for dosya in sorted(java_kok.rglob("*.java")):
        m = desen.search(dosya.read_text(encoding="utf-8"))
        if m:
            sonuc[m.group(1)] = m.group(2)
    return sonuc


def dil_adlari(dosya, onek):
    """{ mod kimliği: İngilizce ad } — "sampiyonlar.<onek>.<kimlik>" anahtarları (açıklamalar hariç)."""
    sonuc = {}
    for anahtar, deger in json_oku(dosya).items():
        parca = anahtar.split(".")
        if len(parca) == 3 and parca[0] == "sampiyonlar" and parca[1] == onek:
            sonuc[parca[2]] = deger
    return sonuc


# ---- Karşılaştırma ------------------------------------------------------------------------------------------------
def sampiyonlari_karsilastir(dd_full, adlar, veri_kok=VERI):
    dd = {}
    for kayit in dd_full["data"].values():
        dd[ad_anahtari(kayit["name"])] = kayit
        dd.setdefault(ad_anahtari(kayit["id"]), kayit)
    farklar, eslesmeyen, eslesen_idler = [], [], set()
    for kimlik, lol_adi in sorted(adlar.items()):
        dosya = veri_kok / "sampiyonlar" / f"{kimlik}.json"
        kayit = dd.get(ad_anahtari(lol_adi))
        if kayit is None or not dosya.exists():
            eslesmeyen.append({"kimlik": kimlik, "lolAdi": lol_adi, "neden": "veri dosyası yok" if kayit else "Data Dragon'da yok"})
            continue
        eslesen_idler.add(kayit["id"])
        mod = json_oku(dosya)
        for dd_anahtar, (mod_anahtar, indis) in SAMPIYON_STAT.items():
            if dd_anahtar not in kayit["stats"] or mod_anahtar not in mod:
                continue
            m = mod[mod_anahtar]
            if indis is not None:
                if not isinstance(m, list) or len(m) <= indis:
                    continue
                m = m[indis]
            yeni = kayit["stats"][dd_anahtar]
            if not esit(m, yeni):
                alan = mod_anahtar + (f"[{indis}]" if indis is not None else "")
                farklar.append({"tur": "sampiyon", "kimlik": kimlik, "lolAdi": lol_adi, "alan": alan, "mod": m, "yama": yeni})
        yetenekler = {y.get("ad"): y for y in mod.get("yetenekler", []) if isinstance(y, dict)}
        for i, buyu in enumerate(kayit.get("spells", [])[:4]):
            y = yetenekler.get(YETENEK_HARF[i])
            if y is None:
                continue
            ciftler = [("bekleme", buyu.get("cooldown"))]
            if mod.get("kaynak", "MANA") == "MANA" and buyu.get("costType", "").strip().lower() in ("", "{{ abilityresourcename }}", "mana"):
                ciftler.append(("mana", buyu.get("cost")))
            for mod_anahtar, yeni in ciftler:
                eski = y.get(mod_anahtar)
                if not isinstance(eski, list) or not isinstance(yeni, list) or len(eski) != len(yeni):
                    continue
                if not all(esit(a, b) for a, b in zip(eski, yeni)):
                    farklar.append({"tur": "yetenek", "kimlik": kimlik, "lolAdi": lol_adi,
                                    "alan": f"{YETENEK_HARF[i]}.{mod_anahtar}", "mod": eski, "yama": yeni})
    yeni_sampiyonlar = sorted(k["name"] for k in dd_full["data"].values() if k["id"] not in eslesen_idler)
    return farklar, eslesmeyen, yeni_sampiyonlar


def esyalari_karsilastir(dd_item, adlar, veri_kok=VERI):
    mod_esya = json_oku(veri_kok / "ekonomi" / "esyalar.json")
    dd = {}
    for kayit in dd_item["data"].values():
        if not kayit.get("maps", {}).get("11") or not kayit.get("gold", {}).get("purchasable", True):
            continue
        dd.setdefault(ad_anahtari(kayit["name"]), kayit)
    farklar, eslesmeyen, eslesen = [], [], set()
    for kimlik, ingilizce in sorted(adlar.items()):
        if kimlik not in mod_esya:
            continue
        kayit = dd.get(ad_anahtari(ingilizce))
        if kayit is None:
            eslesmeyen.append({"kimlik": kimlik, "lolAdi": ingilizce, "neden": "Data Dragon'da (Vadi, satılık) yok"})
            continue
        eslesen.add(ad_anahtari(ingilizce))
        mod = mod_esya[kimlik]
        if not esit(mod.get("altin"), kayit["gold"]["total"]):
            farklar.append({"tur": "esya", "kimlik": kimlik, "lolAdi": ingilizce, "alan": "altin", "mod": mod.get("altin"), "yama": kayit["gold"]["total"]})
        statlar = mod.get("statlar", {})
        for dd_anahtar, mod_anahtar in ESYA_STAT.items():
            yeni = kayit.get("stats", {}).get(dd_anahtar)
            eski = statlar.get(mod_anahtar)
            if yeni is None and eski is None:
                continue
            if not esit(eski or 0, yeni or 0):
                farklar.append({"tur": "esya", "kimlik": kimlik, "lolAdi": ingilizce, "alan": f"statlar.{mod_anahtar}", "mod": eski, "yama": yeni})
    yeni_esyalar = sorted(k["name"] for a, k in dd.items() if a not in eslesen and k.get("gold", {}).get("total", 0) >= 2000)
    return farklar, eslesmeyen, yeni_esyalar


def buyuleri_karsilastir(dd_summoner, adlar, veri_kok=VERI):
    mod_buyu = json_oku(veri_kok / "sihirdarBuyuleri.json").get("buyuler", {})
    dd = {ad_anahtari(k["name"]): k for k in dd_summoner["data"].values() if "CLASSIC" in k.get("modes", ["CLASSIC"])}
    farklar = []
    for kimlik, ingilizce in sorted(adlar.items()):
        kayit = dd.get(ad_anahtari(ingilizce))
        if kimlik not in mod_buyu or kayit is None or not kayit.get("cooldown"):
            continue
        eski, yeni = mod_buyu[kimlik].get("bekleme"), kayit["cooldown"][0]
        if eski is not None and not esit(eski, yeni):
            farklar.append({"tur": "buyu", "kimlik": kimlik, "lolAdi": ingilizce, "alan": "bekleme", "mod": eski, "yama": yeni})
    return farklar


def rapor(sonuc):
    s = [f"# Yama karşılaştırması: mod {sonuc['modYamasi']} ↔ Data Dragon {sonuc['ddSurum']}", ""]
    if not sonuc["farklar"]:
        s.append("Data Dragon'da görünen sayılarda fark yok.")
    basliklar = {"sampiyon": "Şampiyon temel değerleri", "yetenek": "Yetenek bekleme / mana", "esya": "Eşyalar", "buyu": "Sihirdar büyüleri"}
    for tur, baslik in basliklar.items():
        satirlar = [f for f in sonuc["farklar"] if f["tur"] == tur]
        if not satirlar:
            continue
        s += ["", f"## {baslik} ({len(satirlar)})", "", "| kimlik | LoL | alan | mod | yama |", "|---|---|---|---|---|"]
        for f in satirlar:
            s.append(f"| `{f['kimlik']}` | {f['lolAdi']} | {f['alan']} | {f['mod']} | {f['yama']} |")
    if sonuc["eslesmeyen"]:
        s += ["", "## Eşleşmeyen mod kayıtları", ""] + [f"- `{e['kimlik']}` ({e['lolAdi']}): {e['neden']}" for e in sonuc["eslesmeyen"]]
    if sonuc["yeniSampiyon"]:
        s += ["", f"## Modda olmayan şampiyonlar ({len(sonuc['yeniSampiyon'])})", "", ", ".join(sonuc["yeniSampiyon"])]
    if sonuc["yeniEsya"]:
        s += ["", f"## Modda olmayan 2000+ altınlık eşyalar ({len(sonuc['yeniEsya'])})", "", ", ".join(sonuc["yeniEsya"])]
    s += ["", "_Yetenek hasarları ve rünler Data Dragon'da yok; yama notlarından elle kontrol edilmeli._"]
    return "\n".join(s) + "\n"


def karsilastir(kaynak, veri_kok=VERI, dil_kok=DIL, java_kok=ICERIK / "main" / "java"):
    kaynak = Path(kaynak)
    full, item, summ = (json_oku(kaynak / ad) for ad in DOSYALAR)
    sf, se, sy = sampiyonlari_karsilastir(full, mod_sampiyon_adlari(java_kok), veri_kok)
    ef, ee, ey = esyalari_karsilastir(item, dil_adlari(dil_kok / "esya.json", "esya"), veri_kok)
    bf = buyuleri_karsilastir(summ, dil_adlari(dil_kok / "buyu.json", "buyu"), veri_kok)
    return {
        "modYamasi": json_oku(veri_kok / "kok.json").get("yama"),
        "ddSurum": full.get("version"),
        "farklar": sf + ef + bf,
        "eslesmeyen": se + ee,
        "yeniSampiyon": sy,
        "yeniEsya": ey,
    }


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    g = ap.add_mutually_exclusive_group(required=True)
    g.add_argument("--surum", help="Data Dragon sürümü, ör. 16.25.1")
    g.add_argument("--kaynak", type=Path, help="championFull.json, item.json, summoner.json içeren klasör")
    g.add_argument("--son-surum", action="store_true", help="en yeni Data Dragon sürümünü yaz ve çık")
    ap.add_argument("--json", type=Path, help="farkları JSON olarak da yaz")
    a = ap.parse_args(argv)
    try:
        if a.son_surum:
            print(son_surum())
            return 0
        kaynak = a.kaynak or kaynak_hazirla(a.surum)
        sonuc = karsilastir(kaynak)
    except Exception as e:  # noqa: BLE001 — betik, tek satır hata yeter
        print(f"hata: {e}", file=sys.stderr)
        return 2
    sys.stdout.write(rapor(sonuc))
    if a.json:
        a.json.write_text(json.dumps(sonuc, ensure_ascii=False, indent=2), encoding="utf-8")
    return 1 if sonuc["farklar"] else 0


if __name__ == "__main__":
    sys.exit(main())

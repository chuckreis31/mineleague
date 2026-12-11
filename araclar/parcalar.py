"""Parçalı veri dosyalarını okur/yazar (build.gradle'daki `veriBirlestir` görevinin Python eşi).

Paralel dallar aynı büyük dosyanın sonuna ekleyip çakışmasın diye LoL değerleri ve dil dosyaları depoda parça parça durur;
derleme bunları jar'daki tek `data/sampiyonlar/lol_degerleri.json` ve `assets/sampiyonlar/lang/<dil>.json` dosyalarına
birleştirir (jar içeriği bölmeden öncekiyle aynı).

Ortak motor src/ altında, içerik icerik/<set>/ altında (Ar-Ge 20). Bu depo yalnız MineLeague: tek set "lol" (özgün mod
Ironvale ayrı depoda, github.com/chuckreis31/ironvale). `--icerik=<ad>` argümanı ya da SAMPIYONLAR_ICERIK ortam değişkeni
(varsayılan "lol") yine okunur ki dizin düzeni ve araçlar iki depoda aynı kalsın; "lol" dışı değer hatayla durur.

LoL değerleri (içerik): icerik/<set>/veri/lol/
  kok.json                    kökteki tekil değerler (yama, birimBlok, tpTablosu...)
  <bolum>.json                kökte <bolum> nesnesi (ekonomi, orman, runler...)
  <bolum>/<alt>.json          <bolum> nesnesinin <alt> alanı (ör. ekonomi/esyalar.json, sampiyonlar/<id>.json)
  Bir düğümde önce kendi dosyasının alanları, sonra klasöründekiler ad sırasıyla gelir; aynı anahtar iki yerde = hata.

Dil: src/main/veri/lang/<dil>/ (motor) + icerik/<set>/veri/lang/<dil>/ (içerik: sampiyon/ ve ICERIK_BOLUMLERI)
  sampiyon/<id>.json          o şampiyonun bütün anahtarları (anahtarın bir parçası şampiyon kimliği)
  <bolum>.json                sampiyonlar.<bolum>.* (ör. mesaj.json, dukkan.json); mod dışı önekler (key.*, entity.*)
                              ilk parçaya göre (key.json); bölüm dosyalarında anahtarlar alfabetik
  Hangi anahtarın hangi dosyaya gittiği `dil_parcasi()` kuralıdır; ceviri_denetim.py denetler.
"""
import json
import os
import pathlib
import sys

KOK = pathlib.Path(__file__).resolve().parent.parent


def _icerik_adi():
    for i, a in enumerate(list(sys.argv)):
        if a.startswith("--icerik="):
            del sys.argv[i]
            return a.split("=", 1)[1]
        if a == "--icerik" and i + 1 < len(sys.argv):
            ad = sys.argv[i + 1]
            del sys.argv[i:i + 2]
            return ad
    return os.environ.get("SAMPIYONLAR_ICERIK", "lol")


ICERIK = _icerik_adi()
if ICERIK != "lol":
    raise SystemExit(f"Bu depo yalnız MineLeague (--icerik=lol); '{ICERIK}' seti burada yok. "
                     "Ironvale ayrı depoda: github.com/chuckreis31/ironvale")
ICERIK_KOK = KOK / "icerik" / ICERIK
if not ICERIK_KOK.is_dir():
    raise SystemExit(f"İçerik seti yok: {ICERIK_KOK}")
os.environ["SAMPIYONLAR_ICERIK"] = ICERIK  # alt süreçler de aynı seti görsün

VERI = KOK / "src/main/veri"                     # motor
ICERIK_VERI = ICERIK_KOK / "veri"
LOL = ICERIK_VERI / "lol"
LANG = VERI / "lang"                             # motor dil kökü
ICERIK_LANG = ICERIK_VERI / "lang"
ICERIK_BOLUMLERI = {"esya", "buyu", "ejder", "run", "run_agac", "run_parca", "run_hazir"}  # + sampiyon/
DILLER = ("tr_tr", "en_us")

# İçerik setinin diğer kökleri (araçların çıktı yerleri)
VARLIK = ICERIK_KOK / "main/resources/assets/sampiyonlar"          # portre, yetenek, eşya/rün ikonu, skin, model, silah
VERI_DATA = ICERIK_KOK / "main/resources/data/sampiyonlar"         # botlar.json
SAMPIYON_JAVA = ICERIK_KOK / "main/java/com/kuzencraft/sampiyonlar/champion/champions"
ICERIK_TEST = ICERIK_KOK / "gametest/java/com/kuzencraft/sampiyonlar/test"
ICERIK_ARACLAR = ICERIK_KOK / "araclar"                            # skin/<id>.py, model/<id>.py, lol_karsiligi.txt
HARITA_KLASORU = VERI_DATA / "vadi_haritasi"                       # hazır harita: harita.json, paket (sr.bin), maske.bin, yama.json
GUI_DOKULARI = VARLIK / "textures/gui"                             # minimap.png (hazır harita)


def _harita_adi():
    """Ek harita seçimi (Ar-Ge 26): `--harita=<kimlik>` argümanı ya da SAMPIYONLAR_HARITA; yoksa varsayılan harita (SR)."""
    for i, a in enumerate(list(sys.argv)):
        if a.startswith("--harita="):
            del sys.argv[i]
            return a.split("=", 1)[1] or None
        if a == "--harita" and i + 1 < len(sys.argv):
            ad = sys.argv[i + 1]
            del sys.argv[i:i + 2]
            return ad
    return os.environ.get("SAMPIYONLAR_HARITA") or None


HARITA = _harita_adi()
if HARITA:
    os.environ["SAMPIYONLAR_HARITA"] = HARITA  # alt süreçler (vadi_maskesi) de aynı haritayı görsün


def harita_dosyasi(kimlik=None):
    """Harita tanımının yolu: varsayılan (SR) `harita.json`, ek harita `harita_<kimlik>.json` (Java: HaritaTanimi.al)."""
    kimlik = kimlik or HARITA
    if not kimlik or kimlik == "sr":
        return HARITA_KLASORU / "harita.json"
    return HARITA_KLASORU / f"harita_{kimlik}.json"


def harita_tanimi(zorunlu=True, kimlik=None):
    """Setin hazır harita tanımı (Ar-Ge 21 §3.2; Java: mac/HaritaTanimi). Yoksa zorunluysa çıkar, değilse None.
    `kimlik` (ya da `--harita=<kimlik>`) ek haritayı seçer (Ar-Ge 26: ör. aram → harita_aram.json)."""
    yol = harita_dosyasi(kimlik)
    if not yol.exists():
        if zorunlu:
            raise SystemExit(f"'{ICERIK}' setinin hazır haritası yok ({yol}); SR için --icerik=lol, ek harita için --harita=<kimlik>")
        return None
    return json.loads(yol.read_text(encoding="utf-8"))


# Metninde içerik terimi geçen motor anahtarları: her set kendi terim/<bolum>.json parçasında tanımlar
ICERIK_ANAHTARLARI = {s.strip() for s in (VERI / "icerik_anahtarlari.txt").read_text(encoding="utf-8").splitlines()
                      if s.strip() and not s.startswith("#")}


def icerik_parcasi_mi(gorece):
    """Dil parçasının (göreli yol) içerik kökünde mi durduğu."""
    return gorece.startswith(("sampiyon/", "terim/")) or pathlib.PurePosixPath(gorece).stem in ICERIK_BOLUMLERI


def _dil_kok(dil, gorece):
    return (ICERIK_LANG if icerik_parcasi_mi(gorece) else LANG) / dil


# --- LoL değerleri ---------------------------------------------------------------------------------------------------

def _oku(yol):
    return json.loads(yol.read_text(encoding="utf-8"))


def _dugum(dosya, klasor, yol):
    m = _oku(dosya) if dosya is not None and dosya.exists() else {}
    if klasor is None or not klasor.is_dir():
        return m
    if not isinstance(m, dict):
        raise ValueError(f"{dosya}: klasörü de olan parça nesne olmalı")
    adlar = sorted({p.stem for p in klasor.glob("*.json")} | {p.name for p in klasor.iterdir() if p.is_dir()})
    for ad in adlar:
        if yol == () and ad == "kok":
            continue
        if ad in m:
            raise ValueError(f"lol: '{'.'.join(yol + (ad,))}' iki yerde tanımlı")
        m[ad] = _dugum(klasor / (ad + ".json"), klasor / ad, yol + (ad,))
    return m


def lol_oku():
    """Bütün LoL değerleri tek sözlükte (eski lol_degerleri.json'un kaynak hâli, _aciklama/_not dahil)."""
    return _dugum(LOL / "kok.json", LOL, ())


def lol_sampiyon_dosyasi(kimlik):
    return LOL / "sampiyonlar" / (kimlik + ".json")


def sampiyon_kimlikleri():
    return sorted(p.stem for p in (LOL / "sampiyonlar").glob("*.json"))


# --- Dil dosyaları ---------------------------------------------------------------------------------------------------

def _dil_dosyalari(dil):
    """{göreli yol: dosya} motor + içerik kökünden (derlemedeki sırayla aynı: göreli yol sırası)."""
    yollar = {}
    for kok in (LANG / dil, ICERIK_LANG / dil):
        if not kok.is_dir():
            continue
        for p in kok.rglob("*.json"):
            g = p.relative_to(kok).as_posix()
            if g in yollar:
                raise ValueError(f"lang/{dil}: '{g}' hem motorda hem içerikte")
            yollar[g] = p
    return dict(sorted(yollar.items()))


def dil_parcalari(dil):
    """{göreli yol (sampiyon/kasif.json): {anahtar: metin}} — dosya sırasıyla (motor + içerik)."""
    return {g: _oku(p) for g, p in _dil_dosyalari(dil).items()}


def dil_oku(dil):
    """Birleşik dil sözlüğü (derlemenin ürettiği <dil>.json ile aynı). Aynı anahtar iki parçada = hata."""
    birlesik = {}
    for yol, parca in dil_parcalari(dil).items():
        for k, v in parca.items():
            if k in birlesik:
                raise ValueError(f"lang/{dil}: '{k}' iki parçada ({yol})")
            birlesik[k] = v
    return birlesik


def dil_parcasi(anahtar, sampiyonlar=None):
    """Anahtarın gideceği parça dosyası (dil klasörüne göreli)."""
    sampiyonlar = set(sampiyon_kimlikleri()) if sampiyonlar is None else sampiyonlar
    if anahtar in ICERIK_ANAHTARLARI:
        p = anahtar.split(".")
        return "terim/" + (p[1] if p[0] == "sampiyonlar" and len(p) > 1 else p[0]) + ".json"
    parcalar = anahtar.split(".")
    for p in parcalar:
        if p in sampiyonlar:
            return f"sampiyon/{p}.json"
    if parcalar[0] == "sampiyonlar" and len(parcalar) > 1:
        return parcalar[1] + ".json"
    return parcalar[0] + ".json"


def json_metni(sozluk, girinti="\t"):
    """Parça dosyası biçimi: sekme girintili, her anahtar bir satırda."""
    if not sozluk:
        return "{}\n"
    satirlar = [f"{girinti}{json.dumps(k, ensure_ascii=False)}: {json.dumps(v, ensure_ascii=False)}" for k, v in sozluk.items()]
    return "{\n" + ",\n".join(satirlar) + "\n}\n"


def dil_yaz(dil, sozluk):
    """Birleşik sözlüğü kurala göre parçalara dağıtıp yazar (şampiyon dosyalarında verilen sıra, bölümlerde alfabetik).
    Değişmeyen dosyaya dokunmaz, boşalan parçayı siler. @return değişen dosya sayısı"""
    sampiyonlar = set(sampiyon_kimlikleri())
    gruplar = {}
    for k, v in sozluk.items():
        gruplar.setdefault(dil_parcasi(k, sampiyonlar), {})[k] = v
    degisen = 0
    for yol, g in gruplar.items():
        if not yol.startswith("sampiyon/"):
            g = dict(sorted(g.items()))
        hedef = _dil_kok(dil, yol) / yol
        metin = json_metni(g)
        if not hedef.exists() or hedef.read_text(encoding="utf-8") != metin:
            hedef.parent.mkdir(parents=True, exist_ok=True)
            hedef.write_text(metin, encoding="utf-8", newline="\n")
            degisen += 1
    for g, p in _dil_dosyalari(dil).items():
        if g not in gruplar:
            p.unlink()
            degisen += 1
    return degisen


# --- Şampiyon başına çizim modülleri ----------------------------------------------------------------------------------

def ek_moduller(klasor_adi):
    """icerik/<set>/araclar/<klasor_adi>/<id>.py modülleri, ad sırasıyla: [(id, modül)]. resimler.py ("resim": ikonlar() + portre())
    ve skinler.py ("skin": skin()) yeni şampiyonları buradan alır; büyük betiğe ekleme yapılmaz. Modül yardımcıları
    `from resimler import *` / `from skinler import *` ile kullanır. "_" ile başlayan dosya atlanır."""
    import importlib.util
    import sys
    araclar = pathlib.Path(__file__).resolve().parent
    if str(araclar) not in sys.path:
        sys.path.insert(0, str(araclar))
    # Klasörün "_" ile başlayan ortak yardımcıları (araclar/skin/_insan.py, araclar/model/_doku.py) modüllerden içe alınabilsin
    if str(araclar / klasor_adi) not in sys.path:
        sys.path.insert(0, str(araclar / klasor_adi))
    out = []
    for yol in sorted((ICERIK_ARACLAR / klasor_adi).glob("*.py")):
        if yol.stem.startswith("_"):
            continue
        spec = importlib.util.spec_from_file_location(f"{klasor_adi}_{yol.stem}", yol)
        modul = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(modul)
        out.append((yol.stem, modul))
    return out

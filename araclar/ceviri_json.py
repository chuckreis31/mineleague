"""LoL değerlerindeki (src/main/veri/lol) ve şampiyon sınıflarındaki görünen ad/açıklamaları Türkçe dil parçalarına
(src/main/veri/lang/tr_tr, bkz. parcalar.py) aktarır
(Türkçenin kaynağı json ve şampiyon sınıflarının ad()/rol()/yetenekAdlari()/yetenekAciklamalari()/pasif() metinleri).

Kullanım: python araclar/ceviri_json.py   (json'da ad/açıklama ya da şampiyon metni değişince, yeni eşya/şampiyon eklenince)
Anahtarlar (Java'da Ceviri sınıfı):
  sampiyonlar.sampiyon.<id>, .<id>.rol, .<id>.yetenek.<0-3>, .<id>.yetenek.<0-3>.aciklama, .<id>.pasif, .<id>.pasif.aciklama
  sampiyonlar.esya.<id>, sampiyonlar.esya.<id>.aciklama
  sampiyonlar.buyu.<id>, sampiyonlar.buyu.<id>.aciklama, sampiyonlar.buyu.<id>.serbest
  sampiyonlar.ejder.<tür>, sampiyonlar.ejder.<tür>.aciklama
  sampiyonlar.run.<id>(.aciklama), sampiyonlar.run_agac.<id>, sampiyonlar.run_parca.<id>(.aciklama)
İngilizceleri src/main/veri/lang/en_us altındaki aynı adlı parçaya elle yaz (şampiyon: sampiyon/<id>.json,
diğerleri <bölüm>.json; hangi dosya: parcalar.dil_parcasi); eksik olanları bu betik listeler (ceviri_denetim.py de denetler).
Metindeki % işareti dil dosyasına %% olarak yazılır (Minecraft biçimi).
"""
import pathlib
import re
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import parcalar  # noqa: E402

KOK = pathlib.Path(__file__).resolve().parent.parent
SAMPIYONLAR = parcalar.SAMPIYON_JAVA
_BS = chr(92)
_TOK = re.compile(r'"((?:\\.|[^"\\])*)"|(,)|(\})')


def kacir(metin):
    return metin.replace("%", "%%")


def json_metinleri():
    """{anahtar: Türkçe metin (%% kaçışlı)}"""
    d = parcalar.lol_oku()
    m = {}
    for id_, e in d["ekonomi"]["esyalar"].items():
        m[f"sampiyonlar.esya.{id_}"] = e["ad"]
        if "aciklama" in e:
            m[f"sampiyonlar.esya.{id_}.aciklama"] = e["aciklama"]
        if "aktif" in e and "ad" in e["aktif"]:
            m[f"sampiyonlar.esya.{id_}.aktif"] = e["aktif"]["ad"]
    for id_, b in d["sihirdarBuyuleri"]["buyuler"].items():
        m[f"sampiyonlar.buyu.{id_}"] = b["ad"]
        m[f"sampiyonlar.buyu.{id_}.aciklama"] = b["aciklama"]
        if "serbest" in b and "ad" in b["serbest"]:
            m[f"sampiyonlar.buyu.{id_}.serbest"] = b["serbest"]["ad"]
    for tur, t in d["epik"]["ejder"]["turler"].items():
        m[f"sampiyonlar.ejder.{tur}"] = t["ad"]
        m[f"sampiyonlar.ejder.{tur}.aciklama"] = t["aciklama"]
    r = d.get("runler", {})
    for id_, x in r.get("runler", {}).items():
        m[f"sampiyonlar.run.{id_}"] = x["ad"]
        m[f"sampiyonlar.run.{id_}.aciklama"] = x["aciklama"]
    for id_, x in r.get("agaclar", {}).items():
        m[f"sampiyonlar.run_agac.{id_}"] = x["ad"]
    for id_, x in r.get("parcalar", {}).items():
        m[f"sampiyonlar.run_parca.{id_}"] = x["ad"]
        m[f"sampiyonlar.run_parca.{id_}.aciklama"] = x["aciklama"]
    return {k: kacir(v) for k, v in m.items()}


def _govde(src, ad):
    """public String[] ad() { ... } gövdesi (yoksa None)."""
    m = re.search(r"public String(?:\[\])? " + ad + r"\(\)\s*\{", src)
    if not m:
        return None
    i = j = m.end()
    d = 1
    while d:
        c = src[j]
        if c == '"':
            j += 1
            while src[j] != '"':
                j += 2 if src[j] == _BS else 1
        elif c == "{":
            d += 1
        elif c == "}":
            d -= 1
        j += 1
    return src[i:j - 1]


def _literaller(govde):
    """Gövdedeki dizgi sabitleri; + ile birleştirilenler tek öğe, virgül yeni öğe."""
    out, cur = [], None
    for m in _TOK.finditer(govde):
        if m.group(1) is not None:
            s = m.group(1).replace(_BS + '"', '"').replace(_BS + _BS, _BS)
            cur = s if cur is None else cur + s
        elif cur is not None:
            out.append(cur)
            cur = None
    if cur is not None:
        out.append(cur)
    return out


def java_metinleri():
    """Şampiyon sınıflarındaki ad/rol/yetenek/pasif metinleri: {anahtar: Türkçe metin (%% kaçışlı)}"""
    m = {}
    for f in sorted(SAMPIYONLAR.glob("*.java")):
        src = f.read_text(encoding="utf-8")
        s = re.search(r'super\("([a-z_]+)",\s*"([^"]+)"\)', src)
        if not s:
            continue
        k = "sampiyonlar.sampiyon." + s.group(1)
        m[k] = s.group(2)
        rol = _literaller(_govde(src, "rol") or "")
        if rol:
            m[k + ".rol"] = rol[0]
        for i, v in enumerate(_literaller(_govde(src, "yetenekAdlari") or "")):
            m[f"{k}.yetenek.{i}"] = v
        for i, v in enumerate(_literaller(_govde(src, "yetenekAciklamalari") or "")):
            m[f"{k}.yetenek.{i}.aciklama"] = v
        p = _literaller(_govde(src, "pasif") or "")
        if len(p) == 2:
            m[k + ".pasif"], m[k + ".pasif.aciklama"] = p
    return {k: kacir(v) for k, v in m.items()}


ONEKLER = ("sampiyonlar.esya.", "sampiyonlar.buyu.", "sampiyonlar.ejder.", "sampiyonlar.sampiyon.")


def main():
    tr = parcalar.dil_oku("tr_tr")
    yeni = json_metinleri() | java_metinleri()
    # json'dan silinmiş anahtarları at, kalanları güncelle (şampiyon parçalarında sıra korunur, yeniler sona)
    for k in [k for k in tr if k.startswith(ONEKLER) and k not in yeni]:
        del tr[k]
    tr.update(yeni)
    degisen = parcalar.dil_yaz("tr_tr", tr)
    en = parcalar.dil_oku("en_us")
    degisen += parcalar.dil_yaz("en_us", en)  # elle eklenen İngilizceleri kuralına göre doğru parçaya/sıraya koyar
    eksik = [k for k in yeni if k not in en]
    for k in eksik:
        print(f"en_us'ta yok: {k} = {yeni[k]}  → en_us/{parcalar.dil_parcasi(k)}")
    print(f"tr_tr: {len(yeni)} json/şampiyon metni, {degisen} parça dosyası değişti; en_us'ta eksik: {len(eksik)}")


if __name__ == "__main__":
    main()

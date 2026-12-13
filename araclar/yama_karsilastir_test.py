"""yama_karsilastir.py için ağsız deneme: moddaki gerçek verilerden sahte bir Data Dragon klasörü kurar, birkaç değeri
bozar ve yalnız bozulanların rapora düştüğünü doğrular.

Kullanım: python araclar/yama_karsilastir_test.py
"""
import copy
import json
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import yama_karsilastir as yk  # noqa: E402

TERS_SAMPIYON = {v: k for k, v in yk.SAMPIYON_STAT.items()}


def sahte_sampiyon(kimlik, lol_adi):
    mod = yk.json_oku(yk.VERI / "sampiyonlar" / f"{kimlik}.json")
    stats = {}
    for dd_anahtar, (mod_anahtar, indis) in yk.SAMPIYON_STAT.items():
        if mod_anahtar in mod:
            d = mod[mod_anahtar]
            stats[dd_anahtar] = d[indis] if indis is not None else d
    yetenekler = {y["ad"]: y for y in mod["yetenekler"]}
    spells = []
    for harf in yk.YETENEK_HARF:
        y = yetenekler.get(harf, {})
        spells.append({"cooldown": y.get("bekleme", []), "cost": y.get("mana", []), "costType": " Mana"})
    return {"id": lol_adi.replace(" ", ""), "name": lol_adi, "stats": stats, "spells": spells}


def sahte_esya(kimlik, ingilizce, mod):
    stats = {dd: mod["statlar"][m] for dd, m in yk.ESYA_STAT.items() if m in mod["statlar"]}
    return {"name": ingilizce, "gold": {"total": mod["altin"], "purchasable": True}, "stats": stats, "maps": {"11": True}}


def main():
    adlar = yk.mod_sampiyon_adlari()
    assert len(adlar) >= 70, f"şampiyon adı bulunamadı: {len(adlar)}"
    esya_adlari = yk.dil_adlari(yk.DIL / "esya.json", "esya")
    mod_esya = yk.json_oku(yk.VERI / "ekonomi" / "esyalar.json")
    buyu_adlari = yk.dil_adlari(yk.DIL / "buyu.json", "buyu")
    mod_buyu = yk.json_oku(yk.VERI / "sihirdarBuyuleri.json")["buyuler"]

    full = {"version": "99.1.1", "data": {}}
    for kimlik, lol_adi in adlar.items():
        k = sahte_sampiyon(kimlik, lol_adi)
        full["data"][k["id"]] = k
    full["data"]["YeniSampiyon"] = {"id": "YeniSampiyon", "name": "Yeni Sampiyon", "stats": {}, "spells": []}
    item = {"data": {str(i): sahte_esya(k, esya_adlari[k], v) for i, (k, v) in enumerate(mod_esya.items()) if k in esya_adlari}}
    summoner = {"data": {k: {"name": buyu_adlari[k], "cooldown": [v["bekleme"]], "modes": ["CLASSIC"]}
                         for k, v in mod_buyu.items() if k in buyu_adlari and "bekleme" in v}}

    # Bozulmamış hâl: fark olmamalı.
    with tempfile.TemporaryDirectory() as t:
        for ad, veri in zip(yk.DOSYALAR, (full, item, summoner)):
            Path(t, ad).write_text(json.dumps(veri), encoding="utf-8")
        temiz = yk.karsilastir(t)
    assert temiz["farklar"] == [], temiz["farklar"][:5]
    assert "Yeni Sampiyon" in temiz["yeniSampiyon"]

    # Üç değeri boz: bir şampiyon canı, bir yetenek beklemesi, bir eşya altını.
    bozuk_full, bozuk_item = copy.deepcopy(full), copy.deepcopy(item)
    lux = next(k for k in bozuk_full["data"].values() if k["name"] == "Lux")
    lux["stats"]["hp"] += 10
    lux["spells"][0]["cooldown"] = [c + 1 for c in lux["spells"][0]["cooldown"]]
    ilk_esya = next(iter(bozuk_item["data"].values()))
    ilk_esya["gold"]["total"] += 100
    with tempfile.TemporaryDirectory() as t:
        for ad, veri in zip(yk.DOSYALAR, (bozuk_full, bozuk_item, summoner)):
            Path(t, ad).write_text(json.dumps(veri), encoding="utf-8")
        bozuk = yk.karsilastir(t)
    alanlar = sorted((f["tur"], f["alan"]) for f in bozuk["farklar"])
    assert alanlar == [("esya", "altin"), ("sampiyon", "can[0]"), ("yetenek", "Q.bekleme")], alanlar
    assert "Lux" in yk.rapor(bozuk)
    print(f"tamam: {len(adlar)} şampiyon, {len(item['data'])} eşya, {len(summoner['data'])} büyü eşleşti; 3 bozulma yakalandı")


if __name__ == "__main__":
    main()

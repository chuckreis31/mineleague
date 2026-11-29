"""Türkçe ve İngilizce dil parçalarını (src/main/veri/lang, bkz. parcalar.py) karşılaştırır: eksik anahtar, %s sayısı
uyuşmazlığı, iki parçada aynı anahtar, kuralına uymayan parça (anahtar parcalar.dil_parcasi'nın gösterdiği dosyada değil).

Kullanım: python araclar/ceviri_denetim.py   (hata varsa çıkış kodu 1)
Biçim: sunucuda üretilen mesajlar Component.translatable olduğu için yalnızca %s, %1$s ve %% kullan
(%d, %.1f gibi biçimler sunucu mesajında çalışmaz; sayıyı önceden String.format ile biçimle).
"""
import pathlib
import re
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import parcalar  # noqa: E402

YER = re.compile(r"%(?:(\d+)\$)?([A-Za-z%])")


def yer_tutucular(metin):
    """%% hariç yer tutucu sayısı ve geçersiz biçimler."""
    sayi, gecersiz = 0, []
    for m in YER.finditer(metin):
        if m.group(2) == "%":
            continue
        if m.group(2) != "s":
            gecersiz.append(m.group(0))
        sayi += 1
    return sayi, gecersiz


def main():
    hata = []
    sampiyonlar = set(parcalar.sampiyon_kimlikleri())
    for dil in parcalar.DILLER:
        gorulen = {}
        for yol, parca in parcalar.dil_parcalari(dil).items():
            for k in parca:
                if k in gorulen:
                    hata.append(f"{dil}: iki parçada: {k} ({gorulen[k]}, {yol})")
                gorulen[k] = yol
                dogru = parcalar.dil_parcasi(k, sampiyonlar)
                if yol != dogru:
                    hata.append(f"{dil}: yanlış parçada: {k} ({yol} → {dogru}; python araclar/ceviri_json.py düzeltir)")
    tr, en = {}, {}
    for yol, parca in parcalar.dil_parcalari("tr_tr").items():
        tr.update(parca)
    for yol, parca in parcalar.dil_parcalari("en_us").items():
        en.update(parca)
    for k in sorted(set(tr) - set(en)):
        hata.append(f"en_us'ta yok: {k}")
    for k in sorted(set(en) - set(tr)):
        hata.append(f"tr_tr'de yok: {k}")
    for k in sorted(set(tr) & set(en)):
        (st, gt), (se, ge) = yer_tutucular(tr[k]), yer_tutucular(en[k])
        if st != se:
            hata.append(f"%s sayısı farklı ({st} / {se}): {k}")
        for g in gt + ge:
            hata.append(f"geçersiz biçim {g}: {k}")
    # json'dan gelen Türkçe metinler güncel mi (json değişip ceviri_json.py çalıştırılmadıysa)
    import ceviri_json
    for k, v in (ceviri_json.json_metinleri() | ceviri_json.java_metinleri()).items():
        if tr.get(k) != v:
            hata.append(f"tr_tr json'la uyuşmuyor (python araclar/ceviri_json.py çalıştır): {k}")
    for h in hata:
        print(h)
    print(f"{len(tr)} anahtar, {len(hata)} sorun")
    sys.exit(1 if hata else 0)


if __name__ == "__main__":
    main()

"""İki mod jar'ının içeriğini karşılaştırır (yapı değişikliğinden sonra oyunun gördüğü veri aynı mı?).

Kullanım: python araclar/jar_karsilastir.py ONCE.jar SONRA.jar
  .json dosyaları ayrıştırılıp anahtar-değer olarak karşılaştırılır (anahtar sırası ayrıca raporlanır, oyun için önemsiz:
  LolVeri şampiyonları HashMap'e okur, Minecraft dil dosyasını sözlüğe okur); diğer dosyalar bayt bayt.
  .class dosyaları yalnız sayılır (kod değişikliği beklenir). Veri ya da kaynak dosyası farklıysa çıkış kodu 1.
"""
import json
import sys
import zipfile


def notsuz(o):
    """"_" ile başlayan not anahtarları olmadan (build.gradle bunları jar'dan siler)."""
    if isinstance(o, dict):
        return {k: notsuz(v) for k, v in o.items() if not k.startswith("_")}
    if isinstance(o, list):
        return [notsuz(v) for v in o]
    return o


def sira_farki(a, b, yol=""):
    """Aynı içerikli iki ağaçta anahtar sırası farklı olan nesnelerin yolları."""
    out = []
    if isinstance(a, dict):
        if list(a) != list(b):
            out.append(yol or "(kök)")
        for k in a:
            out += sira_farki(a[k], b[k], f"{yol}.{k}" if yol else k)
    elif isinstance(a, list):
        for i, (x, y) in enumerate(zip(a, b)):
            out += sira_farki(x, y, f"{yol}[{i}]")
    return out


def fark(a, b, yol=""):
    """İlk birkaç değer farkı."""
    if type(a) is not type(b):
        return [f"{yol}: tür {type(a).__name__} → {type(b).__name__}"]
    if isinstance(a, dict):
        out = [f"{yol}.{k}: yalnız önce" for k in a if k not in b] + [f"{yol}.{k}: yalnız sonra" for k in b if k not in a]
        for k in a:
            if k in b:
                out += fark(a[k], b[k], f"{yol}.{k}")
        return out
    if isinstance(a, list):
        if len(a) != len(b):
            return [f"{yol}: uzunluk {len(a)} → {len(b)}"]
        return [f for i, (x, y) in enumerate(zip(a, b)) for f in fark(x, y, f"{yol}[{i}]")]
    return [] if a == b else [f"{yol}: {a!r} → {b!r}"]


def main(once, sonra):
    a, b = zipfile.ZipFile(once), zipfile.ZipFile(sonra)
    ad_a = {n for n in a.namelist() if not n.endswith("/")}
    ad_b = {n for n in b.namelist() if not n.endswith("/")}
    sorun, sinif_farki = [], 0
    for n in sorted(ad_a - ad_b):
        (sorun if not n.endswith(".class") else []).append(f"yalnız öncekinde: {n}")
    for n in sorted(ad_b - ad_a):
        (sorun if not n.endswith(".class") else []).append(f"yalnız sonrakinde: {n}")
    for n in sorted(ad_a & ad_b):
        x, y = a.read(n), b.read(n)
        if x == y:
            continue
        if n.endswith(".class"):
            sinif_farki += 1
        elif n.endswith(".json"):
            jx, jy = json.loads(x), json.loads(y)
            if jx != jy and notsuz(jx) == notsuz(jy):
                print(f"yalnız \"_\" notları farklı (kod okumaz): {n}")
                jx, jy = notsuz(jx), notsuz(jy)
            if jx == jy:
                s = sira_farki(jx, jy)
                print(f"aynı içerik, farklı biçim: {n}" + (f" (anahtar sırası: {', '.join(s[:5])}{' ...' if len(s) > 5 else ''})" if s else ""))
            else:
                f = fark(jx, jy)
                sorun.append(f"içerik farklı: {n}: " + "; ".join(f[:8]) + (f" ... (+{len(f) - 8})" if len(f) > 8 else ""))
        elif n == "META-INF/MANIFEST.MF":
            continue
        else:
            sorun.append(f"bayt farklı: {n}")
    for s in sorun:
        print(s)
    print(f"{len(ad_a & ad_b)} ortak dosya, {sinif_farki} sınıf farklı (beklenir), {len(sorun)} veri/kaynak sorunu")
    return 1 if sorun else 0


if __name__ == "__main__":
    if len(sys.argv) != 3:
        print(__doc__)
        sys.exit(2)
    sys.exit(main(sys.argv[1], sys.argv[2]))

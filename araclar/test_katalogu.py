"""Test kataloğu: src/gametest altındaki *Test sınıflarının katmanı (@Katman) ve sınıf açıklamasının ilk cümlesi.

Kullanım: python araclar/test_katalogu.py [aranan]   (ör. "kukla" → adında ya da açıklamasında geçenler)
Liste elle tutulmaz (CLAUDE.md'ye yazılmaz): yeni test = yeni dosya + sınıf javadoc'u; bu betik ondan okur.
"""
import pathlib
import re
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import parcalar  # noqa: E402  (içerik seti: icerik/lol)

KLASORLER = (pathlib.Path(__file__).resolve().parent.parent / "src/gametest/java/com/kuzencraft/sampiyonlar/test", parcalar.ICERIK_TEST)
JAVADOC = re.compile(r"/\*\*(.*?)\*/\s*(?:@[\w.]+(?:\([^)]*\))?\s*)*public (?:final |abstract )?class (\w+)", re.S)
KATMAN = re.compile(r"@Katman\(Katman\.(\w+)\)")


def ilk_cumle(doc):
    metin = " ".join(s.strip().lstrip("*").strip() for s in doc.splitlines())
    metin = re.sub(r"\{@(?:code|link) ([^}]*)\}", r"\1", metin)
    metin = re.sub(r"<[^>]+>", "", metin).strip()
    m = re.match(r"(.{20,}?[^\d\s]\.)(\s|$)", metin)  # "10. parti" gibi sayılarda kesme
    s = m.group(1) if m else metin
    return s if len(s) <= 150 else s[:149] + "…"


def katalog():
    out = []
    for f in sorted((f for k in KLASORLER for f in k.glob("*Test.java")), key=lambda f: f.name):
        src = f.read_text(encoding="utf-8")
        m = [x for x in JAVADOC.finditer(src) if x.group(2) == f.stem]
        k = KATMAN.search(src)
        out.append((f.stem, k.group(1) if k else "ORTA", ilk_cumle(m[0].group(1)) if m else "(açıklama yok)"))
    return out


def main():
    aranan = sys.argv[1].lower() if len(sys.argv) > 1 else None
    satirlar = [s for s in katalog() if not aranan or aranan in (s[0] + s[2]).lower()]
    for ad, katman, aciklama in satirlar:
        print(f"{ad:<24} {katman:<7} {aciklama}")
    print(f"{len(satirlar)} test")


if __name__ == "__main__":
    main()

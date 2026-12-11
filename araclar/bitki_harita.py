"""Vadi bitkilerini kuşbakışı haritada işaretler (BitkiHaritaTest çıktısından).

Girdi: build/run/clientGameTest/bitki-tarama.png (setin minimap sınırları, SR: x -52..228, z -71..209, 1 blok = 1 piksel)
ve bitki-yerleri.txt. Set: --icerik=lol (sınırlar harita.json → minimap.sinir).
Çıktı: build/run/clientGameTest/bitki-harita.png (3 kat büyük; kırmızı = patlangaç, sarı = bal meyvesi, numara = satır).
İsteğe bağlı: python araclar/bitki_harita.py cikti.png  (başka ad)
Kuzey (z-) yukarıda; LoL haritasıyla karşılaştırmak için LoL'ün köşegen aynası: MC x = LoL y, MC z = LoL x
(docs/HARITA_DEGERLERI.md). Yan yana bakarken haritayı köşegene göre çevir: --lol (mavi üs sol altta).
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
import parcalar as P  # noqa: E402

KOK = Path(__file__).resolve().parent.parent / "build" / "run" / "clientGameTest"
X0, Z0 = (int(v) for v in P.harita_tanimi()["minimap"]["sinir"][:2])
K = 3


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    lol = "--lol" in sys.argv
    cikti = Path(args[0]) if args else KOK / "bitki-harita.png"
    im = Image.open(KOK / "bitki-tarama.png").convert("RGB")
    if lol:  # LoL yönü: köşegen aynası (x <-> z), sonra dikey çevir (LoL y yukarı)
        im = im.transpose(Image.TRANSPOSE).transpose(Image.FLIP_TOP_BOTTOM)
    H = im.height
    im = im.resize((im.width * K, im.height * K), Image.NEAREST)
    d = ImageDraw.Draw(im)
    for i, satir in enumerate((KOK / "bitki-yerleri.txt").read_text(encoding="utf-8").splitlines()):
        p = satir.split()
        tur, x, z = p[0], int(p[2]), int(p[4])
        cx, cz = (x - X0 + 0.5) * K, (z - Z0 + 0.5) * K
        if lol:
            cx, cz = (z - Z0 + 0.5) * K, (H - 1 - (x - X0) + 0.5) * K
        renk = (255, 40, 40) if tur == "PATLANGAC" else (40, 160, 255) if tur == "KESIF" else (255, 220, 0)
        d.ellipse([cx - 7, cz - 7, cx + 7, cz + 7], outline=(0, 0, 0), fill=renk, width=2)
        d.text((cx + 9, cz - 6), str(i), fill=(255, 255, 255), stroke_width=2, stroke_fill=(0, 0, 0))
    im.save(cikti)
    print(cikti)


if __name__ == "__main__":
    main()

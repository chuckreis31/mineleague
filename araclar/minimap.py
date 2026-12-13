r"""
Minimap dokusu: Sihirdar Vadisi haritasının kuşbakışı taramasından LoL düzeninde (mavi üs sol alt, kırmızı sağ üst).

1) Tarama:  .\gradlew.bat runClientGameTest -Picerik=lol -Pharita=haritalar/sr "-PharitaTara=-52,-71,228,209,1,0"
2) Bu araç: python araclar/minimap.py --icerik=lol
   (build/run/clientGameTest/harita-tarama.tsv -> icerik/<set>/.../textures/gui/minimap.png)
Sınırlar setin harita tanımında (harita.json → minimap.sinir; MinimapHud bunu okur); tarama da onları kapsamalı (araç
uymazsa durur). SR: (-52, -71, 228, 209), oynanabilir alan (dış koridorlar kenara yakın, LoL minimapi gibi).

Xaero minimapi gibi: blok başına bir piksel (yumuşatma yok), kuzeybatı ışığıyla kabartma gölgesi, derinliğe göre su
(dibi görünür), ağaç tepeleri koyu yeşil, yollar/taş/çimen ayrı tonlar.

Modun kendi kurduğu harita (VadiUretici) için (eski düz renkli tarama, sınırlar -75,-93,250,232):
1) .\gradlew.bat runClientGameTest -PvadiUret   (build/run/clientGameTest/vadi-minimap.png yazar)
2) python araclar/minimap.py vadi              (-> textures/gui/minimap_vadi.png)
"""
import os
import sys
from PIL import Image, ImageEnhance

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import parcalar as P  # noqa: E402

KOK = os.path.join(os.path.dirname(__file__), "..")
# Üreticinin dokusu (minimap_vadi.png) motorda; hazır haritanınki içerik setinde
DOKULAR = os.path.join(KOK, "src", "main", "resources", "assets", "sampiyonlar", "textures", "gui")
TARAMA = os.path.join(KOK, "build", "run", "clientGameTest")


def eski(girdi, cikti):
    """Düz renkli PNG taramasını (yükseklik tonu taramada) döndürüp kaydeder."""
    im = Image.open(os.path.join(TARAMA, girdi)).convert("RGB")
    # Tarama: sütun = x, satır = z. Minimap (MinimapHud.ekranX/ekranY): ekranda u = z, v = 1 - x (kuşbakışının 90° döndürülmüşü)
    im = im.transpose(Image.ROTATE_90)
    im = ImageEnhance.Brightness(im).enhance(0.9)
    im = ImageEnhance.Color(im).enhance(0.85)
    im.save(os.path.join(DOKULAR, cikti))
    print("tamam:", cikti)


if len(sys.argv) > 1 and sys.argv[1] == "vadi":
    eski("vadi-minimap.png", "minimap_vadi.png")
    sys.exit()

TANIM = P.harita_tanimi()
HAZIR_DOKU = str(P.VARLIK / TANIM["minimap"]["doku"])
if len(sys.argv) > 1 and sys.argv[1] == "hazir":
    DOKULAR = os.path.dirname(HAZIR_DOKU)
    eski("vadi-hazir.png", os.path.basename(HAZIR_DOKU))
    sys.exit()

# --- Hazır Vadi haritası: tsv dökümünden kabartmalı doku ---
# Sütunlar: x z y blok yuzeyY renk derinlik altRenk yuzeyBlok (HaritaTest.kusbakisi)
H, RENK, DER, ALT, BLOK = {}, {}, {}, {}, {}
with open(os.path.join(TARAMA, "harita-tarama.tsv"), encoding="utf-8") as f:
    baslik = f.readline().rstrip("\n").split("\t")
    if "renk" not in baslik:
        sys.exit("harita-tarama.tsv eski biçimde (renk sütunu yok): taramayı yeniden çalıştır")
    for satir in f:
        p = satir.rstrip("\n").split("\t")
        k = (int(p[0]), int(p[1]))
        H[k] = int(p[4])
        RENK[k] = int(p[5], 16)
        DER[k] = int(p[6])
        ALT[k] = int(p[7], 16)
        BLOK[k] = p[8]
xs = sorted({k[0] for k in H})
zs = sorted({k[1] for k in H})
X0, X1, Z0, Z1 = xs[0], xs[-1], zs[0], zs[-1]


def rgb(c):
    return (c >> 16) & 255, (c >> 8) & 255, c & 255


def karistir(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


SU = (44, 92, 150)
YAPRAK = (34, 78, 30)


def renk(k):
    blok = BLOK[k]
    c = rgb(RENK[k])
    if DER[k] > 0:  # su: dibin rengi derinlikle kaybolur
        dip = rgb(ALT[k])
        t = min(0.92, 0.55 + 0.09 * DER[k])
        return karistir(karistir(dip, (40, 60, 70), 0.3), SU, t)
    if blok == "glass" or blok.endswith("stained_glass") and c == (0, 0, 0):  # nehir camı (altı su): suyun rengi
        return karistir((60, 110, 120), SU, 0.75)
    if "leaves" in blok:
        return karistir(YAPRAK, c, 0.15)
    if blok in ("short_grass", "tall_grass", "fern", "large_fern"):  # çalı (Cali): biraz daha koyu, sarımsı
        return (70, 110, 40)
    if c == (127, 178, 56):  # çimen bloğu: vanilla harita yeşili fazla parlak
        return (86, 128, 52)
    return karistir(c, (90, 90, 90), 0.12)


DIP_Y = TANIM["minimap"].get("dipY")
W, Hh = X1 - X0 + 1, Z1 - Z0 + 1
im = Image.new("RGB", (W, Hh))
px = im.load()
for x in xs:
    for z in zs:
        k = (x, z)
        r, g, b = renk(k)
        # Kabartma: ışık sol üstten (son görüntüde yukarı = +x, sol = -z) — komşu daha alçaksa aydınlık, yüksekse gölge
        h = H[k]
        komsu = H.get((x + 1, z - 1), h)
        fark = h - komsu
        if DER[k] > 0:
            fark = 0
        f = 1 + max(-0.38, min(0.30, fark * 0.10))
        # genel yükseklik tonu (çukurlar biraz koyu)
        f *= max(0.82, min(1.12, 0.95 + (h - 12) * 0.008))
        # Uçurum haritası (minimap.dipY; ARAM Howling Abyss): oyun zemininin altında kalan sütunlar koyu ve soluk (LoL'deki gibi)
        if DIP_Y is not None and h < DIP_Y:
            r, g, b = karistir((r, g, b), (22, 28, 44), 0.72)
            f = 1.0
        # Son görüntü: u = z - Z0 (sağa), v = X1 - x (yukarı yüksek x)
        px[z - Z0, X1 - x] = (min(255, int(r * f)), min(255, int(g * f)), min(255, int(b * f)))
SX0, SZ0, SX1, SZ1 = TANIM["minimap"]["sinir"]
if (X0, Z0, X1 + 1, Z1 + 1) != (SX0, SZ0, SX1, SZ1) and (X0, Z0, X1, Z1) != (SX0, SZ0, SX1, SZ1):
    print("UYARI: tarama sınırları", (X0, Z0, X1, Z1), "harita.json minimap.sinir", (SX0, SZ0, SX1, SZ1), "ile aynı değil")
yol = HAZIR_DOKU
os.makedirs(os.path.dirname(yol), exist_ok=True)
im.save(yol)
print("tamam:", yol, im.size, "sinirlar x", X0, X1 + 1, "z", Z0, Z1 + 1)

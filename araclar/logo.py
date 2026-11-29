"""Mod logosu taslakları (özgün, piksel sanat).

Her taslak 64x64 piksel çizilir ve 512x512'ye (Modrinth simgesi) en yakın komşu ile büyütülür.
Çıktı: araclar/logo/logo_<ad>.png  +  araclar/logo/onizleme.png (üçü yan yana, 128 ve 32 boyutlarıyla).

    python araclar/logo.py

Riot'a ait hiçbir şekil kullanılmaz (altıgen "hextech" deseni, LoL logosu, şampiyon siluetleri yok).
Renkler: mavi / kırmızı = iki takım, altın = şampiyon.
"""
from pathlib import Path
from PIL import Image, ImageDraw

CIKTI = Path(__file__).parent / "logo"
N = 64          # çizim ızgarası
OLCEK = 8       # 64 * 8 = 512

MAVI = (52, 120, 230)
MAVI_K = (24, 60, 140)
KIRMIZI = (220, 58, 52)
KIRMIZI_K = (120, 24, 24)
ALTIN = (246, 196, 72)
ALTIN_K = (170, 112, 30)
ACIK = (255, 244, 210)
TAS = (120, 124, 136)
TAS_K = (72, 74, 84)
CIM = (70, 150, 70)
CIM_K = (40, 96, 46)
TOPRAK = (176, 140, 92)
GECE = (24, 22, 40)
SIYAH = (14, 12, 20)


def bos():
    return Image.new("RGBA", (N, N), (0, 0, 0, 0))


def kenarla(img, renk=SIYAH):
    """Saydam olmayan piksellerin çevresine 1 piksel kontur."""
    px = img.load()
    out = img.copy()
    op = out.load()
    for y in range(N):
        for x in range(N):
            if px[x, y][3] == 0:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    a, b = x + dx, y + dy
                    if 0 <= a < N and 0 <= b < N and px[a, b][3] > 0:
                        op[x, y] = renk + (255,)
                        break
    return out


def kalkan_maskesi():
    """Üstü düz, altı sivri kalkan şekli (True = içeride)."""
    m = [[False] * N for _ in range(N)]
    for y in range(6, 60):
        if y < 36:
            yari = 25
        else:
            yari = int(25 * (1 - ((y - 36) / 24) ** 1.6))
        for x in range(32 - yari, 32 + yari):
            m[y][x] = True
    return m


# --- Taslak A: İki takımın kalkanı, ortada kılıç ---------------------------------------------------------
def taslak_kalkan():
    img = bos()
    d = ImageDraw.Draw(img)
    m = kalkan_maskesi()
    px = img.load()
    for y in range(N):
        for x in range(N):
            if m[y][x]:
                sol = x < 32
                ic = all(m[y + dy][x + dx] for dx in (-3, 3) for dy in (-3, 3)
                         if 0 <= y + dy < N and 0 <= x + dx < N)
                if not ic:
                    px[x, y] = ALTIN_K + (255,) if (x + y) % 2 else ALTIN + (255,)
                else:
                    ana, koyu = (MAVI, MAVI_K) if sol else (KIRMIZI, KIRMIZI_K)
                    # çapraz ışık: üst sol açık, alt sağ koyu
                    px[x, y] = (koyu if (y > 40 and (x + y) % 3 == 0) else ana) + (255,)
    # kılıç (dikey, ortada)
    d.rectangle([30, 4, 33, 44], fill=ACIK)
    d.rectangle([32, 4, 33, 44], fill=(200, 200, 214))
    d.polygon([(30, 4), (33, 4), (31, 1), (32, 1)], fill=ACIK)
    d.rectangle([22, 45, 41, 48], fill=ALTIN)
    d.rectangle([22, 47, 41, 48], fill=ALTIN_K)
    d.rectangle([30, 49, 33, 56], fill=(110, 70, 40))
    d.rectangle([29, 57, 34, 60], fill=ALTIN)
    return kenarla(img)


# --- Taslak B: Kuşbakışı üç koridor, iki üs --------------------------------------------------------------
def taslak_koridor():
    img = bos()
    d = ImageDraw.Draw(img)
    # yuvarlatılmış kare zemin
    d.rounded_rectangle([3, 3, 60, 60], radius=8, fill=CIM)
    for y in range(4, 60):
        for x in range(4, 60):
            if (x * 7 + y * 13) % 11 == 0:
                img.putpixel((x, y), CIM_K + (255,))
    # nehir: sol üst → sağ alt köşegen (orta koridoru dik keser), kare içinde kalır
    for t in range(8, 53):
        d.rectangle([t - 2, t - 2, t + 2, t + 2], fill=(70, 130, 200))
        d.rectangle([t - 1, t - 1, t, t], fill=(120, 180, 240))
    # koridorlar: üst (sol kenar + üst kenar), orta (köşegen), alt (alt kenar + sağ kenar)
    yol = TOPRAK
    d.rectangle([8, 10, 12, 52], fill=yol)
    d.rectangle([8, 8, 54, 12], fill=yol)
    d.rectangle([12, 51, 56, 55], fill=yol)
    d.rectangle([51, 10, 55, 55], fill=yol)
    for t in range(0, 40):
        x, y = 13 + t, 50 - t
        d.rectangle([x - 2, y - 2, x + 2, y + 2], fill=yol)
    # üsler
    d.rectangle([5, 47, 16, 58], fill=MAVI_K)
    d.rectangle([6, 48, 15, 57], fill=MAVI)
    d.rectangle([47, 5, 58, 16], fill=KIRMIZI_K)
    d.rectangle([48, 6, 57, 15], fill=KIRMIZI)
    # kristaller (üs ortası)
    for (cx, cy) in ((10, 52), (52, 10)):
        d.polygon([(cx, cy - 4), (cx + 3, cy), (cx, cy + 4), (cx - 3, cy)], fill=ACIK)
    # kuleler (küçük taş kareler) her koridorda
    for (x, y) in ((10, 32), (24, 10), (25, 38), (38, 25), (32, 53), (53, 30)):
        d.rectangle([x - 2, y - 2, x + 2, y + 2], fill=TAS)
        d.rectangle([x - 1, y - 1, x + 1, y + 1], fill=TAS_K)
    # ortada altın yıldız (şampiyon)
    d.polygon([(32, 24), (34, 30), (40, 32), (34, 34), (32, 40), (30, 34), (24, 32), (30, 30)], fill=ALTIN)
    d.polygon([(32, 27), (33, 31), (37, 32), (33, 33), (32, 37), (31, 33), (27, 32), (31, 31)], fill=ACIK)
    return kenarla(img)


# --- Taslak C: Blok miğfer, iki renkli tüy, parlayan gözler ----------------------------------------------
def taslak_migfer():
    img = bos()
    d = ImageDraw.Draw(img)
    # arka daire (gece)
    d.ellipse([2, 2, 61, 61], fill=GECE)
    d.ellipse([4, 4, 59, 59], outline=ALTIN_K, width=2)
    # tüy: sol yarı mavi, sağ yarı kırmızı, yukarı doğru dalga
    for i in range(14):
        y = 6 + i
        w = 2 + i // 3
        d.rectangle([32 - w - (i % 2), y, 31, y], fill=MAVI if i % 3 else MAVI_K)
        d.rectangle([32, y, 32 + w + (i % 2), y], fill=KIRMIZI if i % 3 else KIRMIZI_K)
    # miğfer gövdesi (bloklu)
    d.rectangle([18, 20, 45, 50], fill=TAS)
    d.rectangle([16, 26, 47, 46], fill=TAS)
    d.rectangle([18, 20, 45, 23], fill=ALTIN)          # üst bant
    d.rectangle([30, 20, 33, 50], fill=ALTIN)          # orta sırt
    d.rectangle([40, 24, 45, 50], fill=TAS_K)          # gölge
    d.rectangle([16, 40, 47, 46], fill=TAS_K)
    # göz yarığı ve parlayan gözler
    d.rectangle([19, 31, 44, 35], fill=SIYAH)
    d.rectangle([22, 32, 27, 34], fill=(120, 220, 255))
    d.rectangle([36, 32, 41, 34], fill=(255, 150, 110))
    d.rectangle([23, 33, 24, 33], fill=(255, 255, 255))
    d.rectangle([37, 33, 38, 33], fill=(255, 255, 255))
    # yanak plakaları ve çene
    d.rectangle([16, 46, 26, 52], fill=TAS)
    d.rectangle([37, 46, 47, 52], fill=TAS_K)
    d.rectangle([27, 50, 36, 54], fill=ALTIN_K)
    return kenarla(img)


TASLAKLAR = {"kalkan": taslak_kalkan, "koridor": taslak_koridor, "migfer": taslak_migfer}


def main():
    CIKTI.mkdir(exist_ok=True)
    buyukler = []
    for ad, fn in TASLAKLAR.items():
        k = fn()
        b = k.resize((N * OLCEK, N * OLCEK), Image.NEAREST)
        b.save(CIKTI / f"logo_{ad}.png")
        buyukler.append(b)
    # önizleme: her taslak 256 + 64 + 32 (Modrinth listesi ve mod menüsü boyutları), açık ve koyu zemin
    G = 256 + 16 + 64 + 16 + 32 + 16
    on = Image.new("RGB", (G * len(buyukler), 2 * (256 + 16)), (240, 240, 240))
    on.paste((32, 34, 40), (0, 256 + 16, on.width, on.height))
    for i, b in enumerate(buyukler):
        for satir in range(2):
            y0 = satir * (256 + 16) + 8
            x = i * G + 8
            for boy in (256, 64, 32):
                kucuk = b.resize((boy, boy), Image.NEAREST if boy >= 64 else Image.LANCZOS)
                on.paste(kucuk, (x, y0), kucuk)
                x += boy + 16
    on.save(CIKTI / "onizleme.png")
    print("Yazıldı:", ", ".join(f"logo_{a}.png" for a in TASLAKLAR), "+ onizleme.png ->", CIKTI)


if __name__ == "__main__":
    main()

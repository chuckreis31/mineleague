"""
İçerik setinin etki ikonları (Ar-Ge 23 A2): orman güçleri, Baron Eli, Ejderha Yönü, ejderha yükleri ve ruhları; 16x16 özgün
piksel sanat (Riot görseli değil). Çizim yardımcıları motorun araclar/etki_ikonlari.py'sinden.

Çalıştır: python icerik/lol/araclar/etki_ikonlari.py
Çıktı: icerik/lol/main/resources/assets/sampiyonlar/textures/gui/etki/<ikon>.png, icerik/lol/araclar/etki_onizleme.png
"""
import math
import os
import sys

from PIL import ImageDraw

BURASI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(BURASI, "..", "..", "..", "araclar"))
import etki_ikonlari as m  # noqa: E402

CIKTI = os.path.join(BURASI, "..", "main", "resources", "assets", "sampiyonlar", "textures", "gui", "etki")
ONIZLEME = os.path.join(BURASI, "etki_onizleme.png")


def dalga(d, r):
    for y in (5, 9):
        for x in range(2, 14):
            d.point((x, y + round(1.5 * math.sin(x * 0.9))), fill=r)
            d.point((x, y + 1 + round(1.5 * math.sin(x * 0.9))), fill=m.ton(r, -0.3))


def dag(d, r):
    d.polygon([(1, 13), (6, 4), (9, 9), (11, 7), (15, 13)], fill=r)
    d.polygon([(5, 6), (6, 4), (7, 6)], fill=(240, 240, 240, 255))


def bulut(d, r):
    d.ellipse([2, 6, 8, 12], fill=r)
    d.ellipse([5, 3, 12, 10], fill=r)
    d.ellipse([8, 6, 14, 12], fill=r)
    d.rectangle([4, 9, 12, 12], fill=r)


def hex_(d, r):
    pts = [(8 + 6 * math.cos(math.pi / 3 * i + math.pi / 6), 8 + 6 * math.sin(math.pi / 3 * i + math.pi / 6)) for i in range(6)]
    d.polygon(pts, outline=r)
    d.ellipse([6, 6, 9, 9], fill=r)
    for i in range(6):
        a = math.pi / 3 * i
        d.point((7.5 + 4 * math.cos(a), 7.5 + 4 * math.sin(a)), fill=m.ton(r, 0.5))


def sise(d, r):
    d.rectangle([6, 2, 9, 6], fill=m.ton(r, 0.4))
    d.polygon([(6, 6), (9, 6), (13, 13), (2, 13)], fill=r)
    d.line([(4, 10), (11, 10)], fill=m.ton(r, 0.5))


def arma(d, r):
    """Orman arması: sivri uçlu baklava, ortada göz."""
    d.polygon([(8, 1), (14, 8), (8, 14), (2, 8)], fill=r)
    d.polygon([(8, 4), (11, 8), (8, 11), (5, 8)], fill=m.ton(r, 0.5))
    d.point([(8, 8), (7, 8)], fill=(20, 20, 30, 255))


def pence(d, r):
    for i, x in enumerate((3, 7, 11)):
        d.line([(x, 2 + (i == 1) * -1), (x + 2, 13)], fill=r, width=2)


def goz(d, r):
    d.ellipse([1, 4, 14, 11], fill=r)
    d.ellipse([6, 4, 9, 11], fill=(20, 10, 10, 255))
    d.line([(7, 5), (7, 10)], fill=m.ton(r, 0.6))


def element(renk, sekil, ruh=False):
    def f():
        im = m.zemin(renk)
        d = ImageDraw.Draw(im)
        sekil(d, m.ton(renk, 0.2))
        if ruh:  # ruh: altın çerçeve
            d.rectangle([0, 1, 0, 14], fill=(240, 200, 90, 255))
            d.rectangle([15, 1, 15, 14], fill=(240, 200, 90, 255))
            d.rectangle([1, 0, 14, 0], fill=(240, 200, 90, 255))
            d.rectangle([1, 15, 14, 15], fill=(240, 200, 90, 255))
        return im
    return f


ELEMENTLER = {
    "cehennem": ((230, 90, 40), lambda d, r: m.alev(d, r)),
    "okyanus": ((60, 160, 220), dalga),
    "dag": ((150, 120, 90), dag),
    "bulut": ((190, 220, 240), bulut),
    "hextech": ((70, 200, 230), hex_),
    "kimya": ((120, 200, 60), sise),
}

IKONLAR = {
    "orman_mavi": element((70, 120, 230), arma),
    "orman_kirmizi": element((220, 60, 40), arma),
    "baron_eli": element((150, 70, 200), pence),
    "ejderha_yonu": element((230, 170, 60), goz),
}
for ad, (renk, sekil) in ELEMENTLER.items():
    IKONLAR["ejder_" + ad] = element(renk, sekil)
    IKONLAR["ruh_" + ad] = element(renk, sekil, True)

if __name__ == "__main__":
    secili = sys.argv[1:]
    m.uret({k: v for k, v in IKONLAR.items() if not secili or k in secili}, CIKTI, ONIZLEME)

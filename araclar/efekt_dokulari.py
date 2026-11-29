"""
Yetenek efekt dokuları (textures/efekt/). İkonlardan farklı olarak yumuşak, parlayan görüntüler.

Çoğu doku BEYAZ ve gri tonludur: renk oyunda köşe rengiyle verilir (aynı doku mor da olur altın da).
Parlaklık hem RGB'de hem alfada saklanır: "katkı" (parlayan) modda RGB, "saydam" modda alfa kullanılır.

Çalıştırma (proje kökünden): python araclar/efekt_dokulari.py
"""
import math
import os
import random
from PIL import Image

KLASOR = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "sampiyonlar", "textures", "efekt")


def kaydet(im, ad):
    os.makedirs(KLASOR, exist_ok=True)
    im.save(os.path.join(KLASOR, ad + ".png"))


def yogunluk(boyut, f, genislik=None):
    """f(x, y) -> 0..1 parlaklık; beyaz, alfa = parlaklık."""
    g = genislik or boyut
    im = Image.new("RGBA", (g, boyut))
    px = im.load()
    for y in range(boyut):
        for x in range(g):
            v = max(0.0, min(1.0, f(x, y)))
            c = int(v * 255)
            px[x, y] = (c, c, c, c)
    return im


def merkez(boyut, x, y):
    m = (boyut - 1) / 2
    return (x - m) / m, (y - m) / m  # -1..1


def parilti():
    def f(x, y):
        u, v = merkez(64, x, y)
        r = math.hypot(u, v)
        return (max(0, 1 - r)) ** 1.3 * 0.85 + 0.5 * max(0, 1 - r * 2.5) ** 2
    return yogunluk(64, f)


def yildiz():
    def f(x, y):
        u, v = merkez(64, x, y)
        r = math.hypot(u, v)
        a = math.atan2(v, u)
        uzun = max(0, 1 - abs(u) * 12) * max(0, 1 - abs(v)) + max(0, 1 - abs(v) * 12) * max(0, 1 - abs(u))
        capraz = 0.45 * (max(0, 1 - abs(u - v) * 9) + max(0, 1 - abs(u + v) * 9)) * max(0, 1 - r * 1.4)
        cekirdek = max(0, 1 - r * 4) ** 1.5
        return uzun ** 1.5 + capraz + cekirdek + 0.25 * max(0, 1 - r) ** 3
    return yogunluk(64, f)


def halka(ic, dis, yumusak=0.06):
    def f(x, y):
        u, v = merkez(64, x, y)
        r = math.hypot(u, v)
        if r < ic - yumusak or r > dis + yumusak:
            return 0
        a = min(1, (r - (ic - yumusak)) / yumusak) if r < ic else 1
        b = min(1, ((dis + yumusak) - r) / yumusak) if r > dis else 1
        tepe = 1 - abs((r - (ic + dis) / 2) / ((dis - ic) / 2 + yumusak))
        return min(a, b) * (0.55 + 0.45 * max(0, tepe))
    return yogunluk(64, f)


def daire():
    def f(x, y):
        u, v = merkez(64, x, y)
        r = math.hypot(u, v)
        if r > 1:
            return 0
        return 0.75 + 0.25 * r ** 4 - max(0, (r - 0.94) / 0.06)
    return yogunluk(64, f)


def isin():
    """Işın şeridi: V boyunca ortada parlak, kenarlarda sönen; U boyunca hafif akış çizgileri (tekrarlanır)."""
    random.seed(7)
    cizgiler = [(random.random(), random.uniform(0.15, 0.4)) for _ in range(5)]
    def f(x, y):
        v = (y - 7.5) / 7.5
        govde = math.exp(-(v * v) / 0.18)
        u = x / 32
        akis = sum(a * max(0, math.cos((u - k) * math.tau)) ** 6 for k, a in cizgiler)
        return govde * (0.75 + 0.25 * min(1, akis)) + 0.5 * math.exp(-(v * v) / 0.01)
    return yogunluk(16, f, genislik=32)


def akis():
    """Tüp ışın duvarı: yüz boyunca dolu, U boyunca akan parlak çizgiler (tekrarlanır), 32x16."""
    random.seed(13)
    cizgiler = [(random.random(), random.uniform(0.3, 0.8)) for _ in range(6)]
    def f(x, y):
        u = x / 32
        akis_ = sum(a * max(0, math.cos((u - k) * math.tau)) ** 10 for k, a in cizgiler)
        v = (y - 7.5) / 7.5
        return 0.7 + 0.3 * min(1, akis_) - 0.15 * v * v
    return yogunluk(16, f, genislik=32)


def duvar():
    """Duvar: altta parlak, yukarı doğru söner; U boyunca dikey akan çizgiler (tekrarlanır)."""
    random.seed(11)
    dalgalar = [(random.random(), random.uniform(0.3, 1.0), random.choice([1, 2, 3])) for _ in range(6)]
    def f(x, y):
        h = 1 - y / 31  # 0 alt, 1 üst
        dikey = (1 - h) ** 1.6
        u = x / 32
        cizgi = sum(a * max(0, math.cos((u - k) * math.tau * n)) ** 8 for k, a, n in dalgalar)
        kenar = math.exp(-((1 - h) - 0.0) ** 2 / 0.004) * 0.6
        return dikey * (0.45 + 0.55 * min(1, cizgi)) + kenar * 0.0 + 0.25 * math.exp(-(h - 0.0) ** 2 / 0.01)
    return yogunluk(32, f, genislik=32)


def patlama():
    random.seed(3)
    isinlar = [(random.uniform(0, math.tau), random.uniform(0.5, 1.0), random.uniform(0.06, 0.14)) for _ in range(14)]
    def f(x, y):
        u, v = merkez(64, x, y)
        r = math.hypot(u, v)
        a = math.atan2(v, u)
        t = 0
        for aci, boy, gen in isinlar:
            fark = abs((a - aci + math.pi) % math.tau - math.pi)
            if r < boy:
                t = max(t, max(0, 1 - fark / gen) * (1 - r / boy))
        return t + max(0, 1 - r * 2.5) ** 1.5 + 0.2 * max(0, 1 - r) ** 2
    return yogunluk(64, f)


def simsek():
    """Yatay, zikzaklı şimşek çizgisi (64x16)."""
    random.seed(5)
    noktalar = [8.0]
    for _ in range(64):
        noktalar.append(max(4, min(11, noktalar[-1] + random.uniform(-1.1, 1.1))))
    def f(x, y):
        d = abs(y - noktalar[x])
        return max(0, 1 - d / 1.6) + 0.35 * max(0, 1 - d / 4)
    return yogunluk(16, f, genislik=64)


def gokkusagi():
    """Renkli gökkuşağı halkası (katkı modunda renkli parlar)."""
    im = Image.new("RGBA", (64, 64))
    px = im.load()
    ic, dis = 0.72, 0.95
    for y in range(64):
        for x in range(64):
            u, v = merkez(64, x, y)
            r = math.hypot(u, v)
            if r < ic - 0.05 or r > dis + 0.05:
                px[x, y] = (0, 0, 0, 0)
                continue
            t = (r - ic) / (dis - ic)
            yog = max(0, 1 - abs(t - 0.5) * 2.2) ** 0.7
            ton = (math.atan2(v, u) / math.tau + t * 0.35) % 1
            import colorsys
            rr, gg, bb = colorsys.hsv_to_rgb(ton, 0.7, 1.0)
            px[x, y] = (int(rr * 255 * yog), int(gg * 255 * yog), int(bb * 255 * yog), int(255 * yog))
    return im


def karanlik_kure():
    """Saydam mod: ortası siyah ve opak, kenarı parlak mor, dışı saydam (Kara Büyücü mermileri)."""
    im = Image.new("RGBA", (64, 64))
    px = im.load()
    for y in range(64):
        for x in range(64):
            u, v = merkez(64, x, y)
            r = math.hypot(u, v)
            if r > 0.98:
                px[x, y] = (0, 0, 0, 0)
            elif r < 0.55:
                k = int(18 + 30 * (r / 0.55) ** 3)
                px[x, y] = (k // 2, 0, k, 255)
            else:
                t = (r - 0.55) / 0.43
                parlak = max(0, 1 - abs(t - 0.35) * 2.2)
                a = int(255 * (1 - t ** 2))
                px[x, y] = (int(120 + 110 * parlak), int(40 + 60 * parlak), 255, a)
    return im


def diken():
    """Saydam mod: alttan yukarı daralan, hafif kıvrık koyu mor diken (16x64)."""
    im = Image.new("RGBA", (16, 64))
    px = im.load()
    for y in range(64):
        h = 1 - y / 63  # 1 tepe
        yari = 7.5 * (1 - h) ** 0.8 + 0.5
        orta = 7.5 + 2.5 * h ** 2  # hafif kıvrım
        for x in range(16):
            d = abs(x - orta)
            if d > yari:
                px[x, y] = (0, 0, 0, 0)
                continue
            kenar = d / max(0.5, yari)
            parlak = max(0, kenar - 0.6) / 0.4
            px[x, y] = (int(40 + 120 * parlak), int(10 + 40 * parlak), int(70 + 150 * parlak), 235)
    return im


def hilal():
    """Hilal (kılıç savurma izi / enerji dalgası): sağa doğru kalınlaşan yay, 64x64."""
    def f(x, y):
        u, v = merkez(64, x, y)
        r = math.hypot(u, v)
        a = math.atan2(v, u)  # -pi..pi
        if r < 0.55 or r > 1.0:
            return 0
        bant = max(0, 1 - abs(r - 0.8) / 0.2)
        # yay: -100°..+100°; uçlara doğru incelir
        kapsam = max(0, 1 - abs(a) / math.radians(100))
        return min(1, 1.7 * bant * kapsam ** 0.5 * (0.7 + 0.5 * max(0, 1 - abs(r - 0.88) / 0.06)))
    return yogunluk(64, f)


def catlak():
    """Yerde merkezden dışa yayılan çatlaklar, 64x64."""
    random.seed(21)
    kollar = []
    for i in range(9):
        aci = i * math.tau / 9 + random.uniform(-0.2, 0.2)
        nokta = [(0.0, 0.0)]
        for k in range(8):
            aci += random.uniform(-0.35, 0.35)
            r = (k + 1) / 8 * random.uniform(0.85, 1.0)
            nokta.append((math.cos(aci) * r, math.sin(aci) * r))
        kollar.append(nokta)
    def f(x, y):
        u, v = merkez(64, x, y)
        en = 1.0
        for kol in kollar:
            for (x1, y1), (x2, y2) in zip(kol, kol[1:]):
                dx, dy = x2 - x1, y2 - y1
                t = max(0, min(1, ((u - x1) * dx + (v - y1) * dy) / (dx * dx + dy * dy + 1e-9)))
                d = math.hypot(u - (x1 + t * dx), v - (y1 + t * dy))
                en = min(en, d)
        r = math.hypot(u, v)
        return min(1, 1.3 * max(0, 1 - en / 0.05) * max(0, 1 - r * 0.9) ** 0.4 + 0.5 * max(0, 1 - r * 4) ** 2)
    return yogunluk(64, f)


def kilic():
    """Saydam mod: aşağı bakan dev kılıç silüeti (16x64): altın kabza, parlak bıçak."""
    im = Image.new("RGBA", (16, 64))
    px = im.load()
    for y in range(64):
        for x in range(16):
            c = (0, 0, 0, 0)
            if y < 8 and 6 <= x <= 9:
                c = (120, 80, 40, 255)                      # kabza
            elif 8 <= y < 11 and 1 <= x <= 14:
                c = (255, 200, 70, 255)                     # siper
            elif y >= 11:
                yari = 4.5 if y < 54 else 4.5 * (63 - y) / 9  # uca doğru sivrilir
                d = abs(x - 7.5)
                if d <= yari:
                    parlak = 1 - d / max(0.5, yari)
                    c = (int(200 + 55 * parlak), int(215 + 40 * parlak), 255, 255)
            px[x, y] = c
    return im


def kanat():
    """Saydam mod: yarasa/şeytan kanadı biçimi (64x64), koyu mor, kenarı açık."""
    im = Image.new("RGBA", (64, 64))
    px = im.load()
    for y in range(64):
        for x in range(64):
            u, v = x / 63, 1 - y / 63  # u: 0 gövde tarafı -> 1 uç; v: 0 alt -> 1 üst
            ust = 0.35 + 0.6 * math.sin(u * math.pi * 0.9) ** 0.7
            # alt kenar: üç dalgalı tarak
            alt = 0.15 + 0.12 * abs(math.sin(u * math.pi * 3)) + 0.25 * u
            if alt <= v <= ust:
                kenar = min(v - alt, ust - v)
                parlak = max(0, 1 - kenar / 0.06)
                px[x, y] = (int(60 + 140 * parlak), int(15 + 40 * parlak), int(100 + 120 * parlak), 210)
            else:
                px[x, y] = (0, 0, 0, 0)
    return im


def tuy_kanat():
    """Saydam mod: beyaz tüylü melek kanadı (64x64; u: 0 gövde tarafı -> 1 uç), kenarı altın, tüy çizgili (Ak Melek)."""
    im = Image.new("RGBA", (64, 64))
    px = im.load()
    for y in range(64):
        for x in range(64):
            u, v = x / 63, 1 - y / 63
            ust = 0.45 + 0.5 * math.sin(u * math.pi * 0.85) ** 0.6
            alt = 0.1 + 0.1 * abs(math.sin(u * math.pi * 5)) + 0.35 * u
            if alt <= v <= ust:
                kenar = min(v - alt, ust - v)
                altin = max(0, 1 - kenar / 0.05)
                cizgi = 0.85 + 0.15 * abs(math.sin(u * math.pi * 9))
                r = int((235 * cizgi) * (1 - altin) + 255 * altin)
                g = int((240 * cizgi) * (1 - altin) + 210 * altin)
                b = int((255 * cizgi) * (1 - altin) + 90 * altin)
                px[x, y] = (r, g, b, 230)
            else:
                px[x, y] = (0, 0, 0, 0)
    return im


def ruzgar():
    """Rüzgar perdesi: yatay akan ince çizgiler, üst ve alta doğru söner (32x32, U tekrarlanır)."""
    random.seed(17)
    cizgiler = [(random.uniform(0.1, 0.9), random.uniform(0.02, 0.05), random.random(), random.uniform(0.4, 1.0)) for _ in range(14)]
    def f(x, y):
        u, v = x / 32, y / 31
        t = 0
        for yv, kal, faz, a in cizgiler:
            yatay = max(0, 1 - abs(v - yv) / kal)
            kesik = max(0, math.cos((u - faz) * math.tau)) ** 2
            t += a * yatay * (0.3 + 0.7 * kesik)
        return min(1, t) * (1 - abs(v - 0.5) * 1.4) + 0.18 * (1 - abs(v - 0.5) * 2)
    return yogunluk(32, f, genislik=32)


def serit():
    """Nişan göstergesi şeridi: hafif dolu iç, belirgin iki kenar çizgisi; U boyunca sabit (LoL çizgi göstergesi)."""
    def f(x, y):
        v = abs((y - 7.5) / 7.5)
        kenar = math.exp(-((v - 0.88) ** 2) / 0.004)
        return 0.28 + 0.72 * kenar
    return yogunluk(16, f, genislik=16)


def zincir():
    """Zincir şeridi (U boyunca tekrarlanır, 32x16): iki halka; biri yandan (oval), biri profilden (çubuk)."""
    def f(x, y):
        u = (x + 0.5) / 32.0
        v = (y - 7.5) / 7.5
        # Oval halka: merkez u=0.27, yarıçaplar 0.22 x 0.85
        du, dv = (u - 0.27) / 0.22, v / 0.85
        r = math.hypot(du, dv)
        oval = max(0, 1 - abs(r - 0.78) / 0.2)
        # Profil halka: ince yatay çubuk u=0.55..0.98
        cubuk = (1.0 if 0.52 < u < 0.99 else 0.0) * max(0, 1 - abs(v) / 0.22)
        return min(1, oval * 1.1 + cubuk * 0.95)
    return yogunluk(16, f, genislik=32)


def kaya():
    """Saydam mod: düzensiz kenarlı kaya topağı, açık-koyu taş benekleri ve çatlaklar (gri; renk çarpanla verilir)."""
    random.seed(21)
    tepeler = [(random.uniform(0, math.tau), random.uniform(0.75, 0.95)) for _ in range(9)]
    benek = [(random.uniform(-0.7, 0.7), random.uniform(-0.7, 0.7), random.uniform(0.12, 0.3)) for _ in range(14)]
    im = Image.new("RGBA", (64, 64))
    px = im.load()
    for y in range(64):
        for x in range(64):
            u, v = merkez(64, x, y)
            a = math.atan2(v, u)
            sinir = sum(rr * max(0, math.cos(a - t)) ** 6 for t, rr in tepeler)
            sinir = 0.62 + 0.3 * min(1, sinir)
            r = math.hypot(u, v)
            if r > sinir:
                px[x, y] = (0, 0, 0, 0)
                continue
            k = 150 - 70 * (r / sinir) ** 2 + 30 * (-u - v) * 0.5
            for bx, by, br in benek:
                if math.hypot(u - bx, v - by) < br:
                    k += 25 if (bx + by) > 0 else -30
            catlak = abs(math.sin(u * 7 + v * 3)) < 0.06 or abs(math.sin(v * 9 - u * 2)) < 0.05
            if catlak:
                k -= 60
            k = int(max(20, min(235, k)))
            px[x, y] = (k, k, k, 255)
    return im


def kalp():
    """Kalp şekli (pembe öpücük, büyülenme)."""
    def f(x, y):
        u, v = merkez(64, x, y)
        u, v = u * 1.25, -v * 1.25 + 0.15
        d = (u * u + v * v - 0.55) ** 3 - u * u * v ** 3
        ic = 1.0 if d < 0 else 0.0
        kenar = max(0, 1 - abs(d) * 40)
        r = math.hypot(u, v)
        return min(1, ic * (0.75 + 0.25 * max(0, 1 - r)) + kenar * 0.6 + 0.3 * max(0, 1 - r * 1.3) ** 2)
    return yogunluk(64, f)


def siluet():
    """Saydam/katkı mod: insan silüeti (32x64; baş, gövde, kollar, bacaklar). Gölge kopyaları için; kenarı yumuşak."""
    im = Image.new("RGBA", (32, 64))
    px = im.load()

    def icinde(x, y):
        if (x - 15.5) ** 2 + (y - 7.5) ** 2 <= 6.2 ** 2:
            return True                                            # baş
        if 13 <= x <= 18 and 12 <= y <= 16:
            return True                                            # boyun
        if 9 <= x <= 22 and 15 <= y <= 38:
            return True                                            # gövde
        for kx in (5.5, 25.5):                                     # kollar (aşağı doğru hafif açılır)
            ax = kx + (y - 16) * (0.08 if kx > 16 else -0.08)
            if 16 <= y <= 37 and abs(x - ax) <= 2.6:
                return True
        if 38 <= y <= 63 and (9.5 <= x <= 15 or 16.5 <= x <= 22):
            return True                                            # bacaklar
        return False

    for y in range(64):
        for x in range(32):
            # 3x3 örnekle yumuşak kenar
            n = sum(icinde(x + dx / 3, y + dy / 3) for dx in (-1, 0, 1) for dy in (-1, 0, 1))
            v = n / 9
            c = int(255 * v)
            px[x, y] = (255, 255, 255, c)
    return im


def beyaz():
    """Düz beyaz (can çubukları gibi düz renkli şekiller; renk çarpanla verilir)."""
    return Image.new("RGBA", (4, 4), (255, 255, 255, 255))


def main():
    dokular = {
        "parilti": parilti(), "yildiz": yildiz(), "halka_ince": halka(0.86, 0.93, 0.04), "halka_kalin": halka(0.62, 0.92, 0.07),
        "daire": daire(), "isin": isin(), "akis": akis(), "duvar": duvar(), "patlama": patlama(), "simsek": simsek(),
        "gokkusagi": gokkusagi(), "karanlik_kure": karanlik_kure(), "diken": diken(),
        "hilal": hilal(), "catlak": catlak(), "kilic": kilic(), "kanat": kanat(), "ruzgar": ruzgar(), "serit": serit(), "zincir": zincir(), "kaya": kaya(), "kalp": kalp(), "siluet": siluet(),
        "tuy_kanat": tuy_kanat(),  # Parti 14
        "beyaz": beyaz(),
    }
    for ad, im in dokular.items():
        kaydet(im, ad)
    # Önizleme: siyah zemin üstünde 4 kat büyütülmüş
    on = Image.new("RGBA", (6 * 136, 4 * 136), (12, 12, 16, 255))
    for i, (ad, im) in enumerate(dokular.items()):
        b = im.resize((min(256, im.width * 4), im.height * 4) if im.width != im.height else (128, 128), Image.BILINEAR)
        b = b.resize((128, 128))
        zemin = Image.new("RGBA", (128, 128), (12, 12, 16, 255))
        zemin.alpha_composite(b)
        on.paste(zemin, ((i % 6) * 136, (i // 6) * 136))
    yol = os.path.join(os.path.dirname(__file__), "efekt_onizleme.png")
    on.save(yol)
    print("tamam:", yol)


if __name__ == "__main__":
    main()

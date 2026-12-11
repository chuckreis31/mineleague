"""
Etki çubuğu ikonları (Ar-Ge 23 A2): güçlendirme/zayıflatma kareleri için 16x16 özgün piksel sanat (Riot görseli değil;
şekiller burada çizilir). Motorun etkileri (kitle kontrol, Ağır Yara, yanma, süreli stat bonusları) bu betikte; içerik setinin
etkileri (orman güçleri, Baron Eli, ejderhalar) icerik/lol/araclar/etki_ikonlari.py'de, aynı çizim yardımcılarıyla.

Çalıştır: python araclar/etki_ikonlari.py
Çıktı: src/main/resources/assets/sampiyonlar/textures/gui/etki/<ikon>.png (ikon adı = stat/EtkiListesi'deki ikon anahtarı,
       küçük harfle)
       araclar/etki_onizleme.png (8 kat büyük önizleme)
İkonu olmayan etki istemcide yedek çizimle görünür (client/EtkiIkonu); yeni etki = buraya tek satır.
"""
import math
import os
import sys

from PIL import Image, ImageDraw

KOK = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
CIKTI = os.path.join(KOK, "src", "main", "resources", "assets", "sampiyonlar", "textures", "gui", "etki")
ONIZLEME = os.path.join(os.path.dirname(os.path.abspath(__file__)), "etki_onizleme.png")
B = 16


def ton(renk, k):
    """Rengi k oranında açar (k>0) ya da koyulaştırır (k<0)."""
    r, g, b = renk[:3]
    if k >= 0:
        return (int(r + (255 - r) * k), int(g + (255 - g) * k), int(b + (255 - b) * k), 255)
    return (int(r * (1 + k)), int(g * (1 + k)), int(b * (1 + k)), 255)


def zemin(renk):
    """Koyu, köşeleri kırpık, ortası hafif aydınlık rozet zemini."""
    im = Image.new("RGBA", (B, B), (0, 0, 0, 0))
    px = im.load()
    for y in range(B):
        for x in range(B):
            if (x in (0, B - 1)) and (y in (0, B - 1)):
                continue
            d = math.hypot(x - 7.5, y - 7.5) / 10.6
            px[x, y] = ton(renk, -0.55 - 0.3 * d)
    return im


# --- Şekil yardımcıları (16x16 ızgara) -------------------------------------------------------------------------------

def alev(d, renk, x0=3, y0=2, s=1.0):
    def p(x, y):
        return (x0 + x * s, y0 + y * s)
    d.polygon([p(5, 0), p(9, 5), p(10, 9), p(8, 12), p(2, 12), p(0, 9), p(1, 6), p(3, 7)], fill=renk)
    d.polygon([p(5, 5), p(7, 8), p(6, 11), p(4, 11), p(3, 9)], fill=ton(renk, 0.55))


def damla(d, renk):
    d.polygon([(8, 2), (12, 9), (4, 9)], fill=renk)
    d.ellipse([4, 7, 12, 14], fill=renk)
    d.point([(6, 9), (6, 10), (7, 9)], fill=ton(renk, 0.6))


def yildiz(d, renk, cx, cy, r):
    pts = []
    for i in range(10):
        a = -math.pi / 2 + i * math.pi / 5
        rr = r if i % 2 == 0 else r * 0.45
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    d.polygon(pts, fill=renk)


def ok(d, renk, yukari=True, x=8):
    if yukari:
        d.polygon([(x, 2), (x + 5, 7), (x - 5, 7)], fill=renk)
        d.rectangle([x - 2, 7, x + 1, 13], fill=renk)
    else:
        d.polygon([(x, 13), (x + 5, 8), (x - 5, 8)], fill=renk)
        d.rectangle([x - 2, 2, x + 1, 8], fill=renk)


def kalkan(d, renk):
    d.polygon([(3, 3), (12, 3), (12, 8), (8, 13), (7, 13), (3, 8)], fill=renk)
    d.polygon([(7, 4), (11, 4), (11, 8), (8, 11), (7, 11)], fill=ton(renk, 0.4))


def kalp(d, renk):
    d.ellipse([2, 3, 8, 9], fill=renk)
    d.ellipse([7, 3, 13, 9], fill=renk)
    d.polygon([(2, 7), (13, 7), (8, 13), (7, 13)], fill=renk)
    d.point([(4, 5), (5, 5)], fill=ton(renk, 0.6))


def kilic(d, renk):
    d.line([(4, 11), (12, 3)], fill=ton(renk, 0.5), width=2)
    d.line([(3, 9), (6, 12)], fill=renk, width=1)
    d.line([(2, 13), (4, 11)], fill=ton(renk, -0.3), width=2)


def carpi(d, renk):
    d.line([(3, 3), (12, 12)], fill=renk, width=2)
    d.line([(12, 3), (3, 12)], fill=renk, width=2)


def simsek(d, renk):
    d.polygon([(9, 1), (4, 9), (8, 9), (6, 15), (12, 6), (8, 6)], fill=renk)


def zincir(d, renk):
    for i, (x, y) in enumerate([(2, 9), (6, 6), (10, 3)]):
        d.ellipse([x, y, x + 5, y + 5], outline=renk if i % 2 == 0 else ton(renk, 0.4))


def girdap(d, renk):
    for i in range(30):
        a = i * 0.45
        r = 1 + i * 0.2
        d.point((7.5 + r * math.cos(a), 7.5 + r * math.sin(a)), fill=renk)


def cizme(d, renk):
    d.polygon([(5, 2), (9, 2), (9, 10), (13, 11), (13, 13), (5, 13)], fill=renk)
    d.line([(5, 6), (9, 6)], fill=ton(renk, -0.4))


def kum_saati(d, renk):
    d.polygon([(4, 2), (11, 2), (8, 7), (7, 7)], fill=renk)
    d.polygon([(7, 8), (8, 8), (11, 13), (4, 13)], fill=ton(renk, 0.3))
    d.line([(3, 1), (12, 1)], fill=ton(renk, 0.6))
    d.line([(3, 14), (12, 14)], fill=ton(renk, 0.6))


def dis(d, renk):
    d.polygon([(3, 3), (6, 3), (5, 11)], fill=renk)
    d.polygon([(9, 3), (12, 3), (10, 11)], fill=renk)
    d.ellipse([4, 10, 11, 14], fill=(200, 30, 40, 255))


def menzil(d, renk):
    d.ellipse([2, 2, 13, 13], outline=renk)
    d.ellipse([6, 6, 9, 9], fill=renk)


def kafatasi(d, renk):
    d.ellipse([3, 2, 12, 10], fill=renk)
    d.rectangle([5, 9, 10, 13], fill=renk)
    d.rectangle([5, 5, 6, 6], fill=(10, 10, 14, 255))
    d.rectangle([9, 5, 10, 6], fill=(10, 10, 14, 255))
    d.line([(7, 12), (7, 13)], fill=(10, 10, 14, 255))


def hayvancik(d, renk):
    d.ellipse([3, 6, 12, 12], fill=renk)
    d.ellipse([9, 3, 13, 7], fill=renk)
    d.point([(11, 4)], fill=(10, 10, 14, 255))
    d.line([(5, 12), (5, 14)], fill=renk)
    d.line([(10, 12), (10, 14)], fill=renk)


def el(d, renk):
    """Aşağı bastıran el: avuç ve araları açık dört parmak, altında yere çizgi."""
    d.rectangle([4, 2, 11, 7], fill=renk)
    for x in (4, 6, 8, 10):
        d.rectangle([x, 8, x, 11 - (x in (4, 10))], fill=renk)
    d.rectangle([2, 4, 3, 6], fill=renk)  # başparmak
    d.line([(2, 13), (13, 13)], fill=ton(renk, 0.5))


def kitle(ad, renk, cizim):
    im = zemin(renk)
    cizim(ImageDraw.Draw(im), ton(renk, 0.15))
    return im


def stat_ikonu(sekil, renk, yukari):
    """Süreli stat bonusu: stat şekli + köşede ok (yukarı güçlendirme, aşağı zayıflatma)."""
    im = zemin(renk)
    d = ImageDraw.Draw(im)
    sekil(d, ton(renk, 0.2))
    oku = (110, 230, 120, 255) if yukari else (240, 70, 60, 255)
    if yukari:
        d.polygon([(12, 9), (15, 12), (9, 12)], fill=oku)
        d.rectangle([11, 12, 13, 14], fill=oku)
    else:
        d.polygon([(12, 14), (15, 11), (9, 11)], fill=oku)
        d.rectangle([11, 8, 13, 11], fill=oku)
    return im


MOR, KIRMIZI, TURUNCU, SARI, YESIL, MAVI, CELIK, BEYAZ, PEMBE = (
    (170, 90, 230), (210, 50, 50), (240, 130, 40), (240, 200, 60), (90, 200, 90), (80, 140, 240), (170, 180, 200),
    (230, 230, 230), (240, 110, 180))

IKONLAR = {
    # Kitle kontrol (zayıflatma çubuğunun başı)
    "kk_sersem": lambda: kitle("sersem", SARI, lambda d, r: (yildiz(d, r, 5, 6, 4), yildiz(d, r, 11, 10, 3))),
    "kk_kok": lambda: kitle("kok", (120, 160, 70), zincir),
    "kk_yavas": lambda: kitle("yavas", MAVI, lambda d, r: (cizme(d, r), d.line([(1, 8), (4, 8)], fill=r))),
    "kk_sustur": lambda: kitle("sustur", MOR, lambda d, r: (d.ellipse([3, 3, 12, 12], outline=r), d.line([(4, 11), (11, 4)], fill=r, width=2))),
    "kk_havada": lambda: kitle("havada", CELIK, lambda d, r: ok(d, r, True)),
    "kk_korku": lambda: kitle("korku", (120, 60, 160), kafatasi),
    "kk_buyu": lambda: kitle("buyu", PEMBE, kalp),
    "kk_donusum": lambda: kitle("donusum", (110, 200, 160), hayvancik),
    "kk_bastir": lambda: kitle("bastir", (150, 40, 60), el),
    # Süreli hasar ve iyileşme azaltma
    "yanma": lambda: kitle("yanma", TURUNCU, alev),
    "tutusturma": lambda: kitle("tutusturma", (230, 90, 30), lambda d, r: (alev(d, r), carpi(d, (255, 255, 255, 140)))),
    "kanama": lambda: kitle("kanama", KIRMIZI, damla),
    "zehir": lambda: kitle("zehir", (110, 190, 60), damla),
    "agir_yara": lambda: kitle("agir_yara", KIRMIZI, lambda d, r: (kalp(d, r), d.line([(3, 12), (12, 3)], fill=(20, 10, 10, 255), width=2))),
    "bitkinlik": lambda: kitle("bitkinlik", (150, 150, 110), lambda d, r: ok(d, r, False)),
    "arindirma": lambda: kitle("arindirma", (120, 220, 230), lambda d, r: (yildiz(d, r, 8, 8, 6), yildiz(d, ton(r, 0.6), 8, 8, 2))),
    "ofke": lambda: kitle("ofke", TURUNCU, simsek),
    # Antrenman modu (minyon dalgaları / kuleler durduruldu; mac/Antrenman.etkinMi)
    "antrenman": lambda: kitle("antrenman", CELIK, menzil),
    # Süreli stat bonusları (stat_<stat>)
    "stat_ad": lambda: stat_ikonu(kilic, TURUNCU, True),
    "stat_ap": lambda: stat_ikonu(lambda d, r: yildiz(d, r, 7, 7, 6), MOR, True),
    "stat_zirh": lambda: stat_ikonu(kalkan, (200, 150, 70), True),
    "stat_buyuDirenci": lambda: stat_ikonu(kalkan, MAVI, True),
    "stat_hareket": lambda: stat_ikonu(cizme, (200, 180, 140), True),
    "stat_hareketDuz": lambda: stat_ikonu(cizme, (200, 180, 140), True),
    "stat_saldiriHizi": lambda: stat_ikonu(simsek, SARI, True),
    "stat_saldiriHiziSiniri": lambda: stat_ikonu(simsek, SARI, True),
    "stat_yetenekHizi": lambda: stat_ikonu(kum_saati, (120, 210, 240), True),
    "stat_menzil": lambda: stat_ikonu(menzil, CELIK, True),
    "stat_can": lambda: stat_ikonu(kalp, YESIL, True),
    "stat_canYenilemeDuz": lambda: stat_ikonu(kalp, YESIL, True),
    "stat_iyilesmeGucu": lambda: stat_ikonu(kalp, YESIL, True),
    "stat_canCalma": lambda: stat_ikonu(dis, KIRMIZI, True),
    "stat_tumCanCalma": lambda: stat_ikonu(dis, MOR, True),
    "stat_sebat": lambda: stat_ikonu(zincir, (200, 200, 120), True),
    "stat_sebatB": lambda: stat_ikonu(zincir, (200, 200, 120), True),
    "stat_sebatC": lambda: stat_ikonu(zincir, (200, 200, 120), True),
    "stat_yavaslamaDirenci": lambda: stat_ikonu(cizme, MAVI, True),
    "stat_yuzdeZirhDelme": lambda: stat_ikonu(kilic, CELIK, True),
    "stat_yuzdeBuyuDelme": lambda: stat_ikonu(lambda d, r: yildiz(d, r, 7, 7, 6), MAVI, True),
    "stat_olumculluk": lambda: stat_ikonu(kilic, KIRMIZI, True),
    "stat_hasarAzaltma": lambda: stat_ikonu(kalkan, CELIK, True),
    "stat_tumSabitAzaltma": lambda: stat_ikonu(kalkan, CELIK, True),
    "stat_tumSabitAzaltmaSinir": lambda: stat_ikonu(kalkan, CELIK, True),
    "stat_zirhAzaltma": lambda: stat_ikonu(kalkan, (200, 150, 70), False),
    "stat_buyuDirenciAzaltma": lambda: stat_ikonu(kalkan, MAVI, False),
    "stat_saldiriHiziAzaltma": lambda: stat_ikonu(simsek, SARI, False),
    "stat_iyilesmeAzaltma": lambda: stat_ikonu(kalp, KIRMIZI, False),
    "stat_hasarCikisAzaltma": lambda: stat_ikonu(kilic, (150, 150, 110), False),
    "stat_manaBedeliArtis": lambda: stat_ikonu(damla, MAVI, False),
}


def uret(ikonlar, cikti, onizleme):
    os.makedirs(cikti, exist_ok=True)
    adlar = sorted(ikonlar)
    for ad in adlar:
        # Minecraft doku yolu küçük harf ister (stat_saldiriHizi -> stat_saldirihizi; client/EtkiIkonu da küçültür)
        ikonlar[ad]().save(os.path.join(cikti, ad.lower() + ".png"))
    sutun = 12
    satir = (len(adlar) + sutun - 1) // sutun
    o = Image.new("RGBA", (sutun * (B + 2) * 8, satir * (B + 2) * 8), (40, 40, 48, 255))
    for i, ad in enumerate(adlar):
        im = Image.open(os.path.join(cikti, ad.lower() + ".png")).resize((B * 8, B * 8), Image.NEAREST)
        o.paste(im, ((i % sutun) * (B + 2) * 8 + 8, (i // sutun) * (B + 2) * 8 + 8), im)
    o.save(onizleme)
    print(f"{len(adlar)} etki ikonu -> {cikti}")


if __name__ == "__main__":
    secili = sys.argv[1:]
    uret({k: v for k, v in IKONLAR.items() if not secili or k in secili}, CIKTI, ONIZLEME)

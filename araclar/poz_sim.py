"""Kaba poz simülasyonu (insan modeli + omuzluk + dik modellenmiş silah): kontak sayfasından önce taşıma pozu ve klip açısı
denemek için. Oyuncu kutuları, sağ / sol omuzluk ve silah ekseni önden ve yandan ortografik çizilir; silah namlusunun
(genişliğiyle) omuzluğa ve kafaya girdiği örnek sayısı ölçülür. Kral Muhafızı pilotunda taşıma pozu bununla 4 turda bulundu.

    python araclar/poz_sim.py ciz <ad> kolx koly kolz silx sily silz [solx soly solz]   build/poz-sim/<ad>.png + uç konumu
    python araclar/poz_sim.py olc kolx koly kolz silx sily silz                          çarpışma: (omuzluk, kafa) örnek sayısı
    python araclar/poz_sim.py pozlar                                                      TasimaPozu'nun hazır pozları: ölçüm + çizim
    python araclar/poz_sim.py tara                                                        MUHAFIZ çevresinde çarpışmasız açılar

Açılar Java'daki gibi derece (TasimaPozu / klip kareleri): kol x− öne / yukarı, sağ kol y+ dışa, z+ yana; silah x+ ucu
yukarı / geriye. Seçenekler: --tutus Y (eşya modelinin "thirdperson" translation y'si; kılıçta 7, TUTUS_DIK 5.5),
--uc Y (namlu ucunun eşya uzayındaki y'si; kılıç 28), --genislik G (namlunun yarı genişliği; 2.5), --omuz G (omuzluk
kubbesinin yarı genişliği; Kral 3.5, omuzluksuz 0), --kafa Y (miğfer / şapka tepesi; −11).
Ölçüm kabadır (dönüş sırası ZYX, vanilya el dönüşü, silah kemiği tutuş noktasında): son söz kontak sayfasının.
"""
import math
import os
import sys

from PIL import Image, ImageDraw

KOK = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
CIKTI = os.path.join(KOK, "build", "poz-sim")
D = math.pi / 180

# TasimaPozu.java ile aynı (ad: kol x, y, z, silah x, y, z, destek kolu ya da None)
POZLAR = {
    "muhafiz": ((-32, 4, 10), (60, 10, 0), None),
    "onde_dik": ((-48, -34, 4), (42, 10, 0), None),
    "yan_tek_el": ((-10, 0, 6), (-40, 0, 0), None),
    "iki_el": ((-40, -28, 4), (36, -30, 0), (-48, 30, 0)),
    "asa": ((-32, 38, -6), (60, -10, 0), None),
}

AYAR = {"tutus": 7.0, "uc": 28.0, "genislik": 2.5, "omuz": 3.5, "kafa": -11.0}


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return [[1, 0, 0], [0, c, -s], [0, s, c]]


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return [[c, 0, s], [0, 1, 0], [-s, 0, c]]


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return [[c, -s, 0], [s, c, 0], [0, 0, 1]]


def mm(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def mv(a, v):
    return [sum(a[i][k] * v[k] for k in range(3)) for i in range(3)]


def zyx(x, y, z):
    return mm(rz(z * D), mm(ry(y * D), rx(x * D)))


def silah_noktasi(kol, sil, y, xw=0.0):
    """Eşya uzayında (eksen x = z = 8) yüksekliği y, yandan xw olan silah noktası → model uzayı (sağ el)."""
    P = (-5, 2, 0)
    H = mm(zyx(*kol), mm(rx(-90 * D), ry(180 * D)))      # vanilya el: kol → eşya
    S = zyx(*sil)                                         # silah kemiği (tutuş noktasında)
    T = (1, 2, -10)
    q = mv(ry(90 * D), (xw, y - 8, 0))                    # display rotation [0, 90, 0]
    L = [T[i] + mv(S, [(0, AYAR["tutus"], 1.0)[j] + q[j] for j in range(3)])[i] for i in range(3)]
    A = mv(H, L)
    return tuple(P[i] + A[i] for i in range(3))


def olc(kol, sil, karsi=0.5):
    """(omuzluk, kafa) içindeki namlu örnekleri: omuzluk kolun pitch'inin `karsi` kadarını geri alır (InsanParcalari)."""
    Ro = mm(zyx(*kol), rx(-karsi * kol[0] * D))
    RoT = [[Ro[j][i] for j in range(3)] for i in range(3)]
    o = h = 0
    g, om = AYAR["genislik"], AYAR["omuz"]
    for y in range(6, int(AYAR["uc"])):
        for xw in (-g, -g / 2, 0, g / 2, g):
            p = silah_noktasi(kol, sil, y, xw)
            a = mv(RoT, [p[0] + 5, p[1] - 2, p[2]])
            if om and -1 - 2 * om <= a[0] <= 1 and -om <= a[1] <= 0.5 and -om <= a[2] <= om:
                o += 1
            if -5 <= p[0] <= 5 and AYAR["kafa"] <= p[1] <= 0 and -5 <= p[2] <= 5:
                h += 1
    return o, h


def ciz(ad, kol, sil, sol=(0, 0, -6)):
    im = Image.new("RGB", (900, 450), (40, 42, 46))
    d = ImageDraw.Draw(im)
    olcek = 8

    def prj(p, gor):
        x, y, z = p
        return (225 + x * olcek, 260 + y * olcek) if gor == "on" else (675 + z * olcek, 260 + y * olcek)

    def kutu(x0, y0, z0, w, h, dd, renk, gor, pivot=None, R=None):
        pts = [(x0 + i * w, y0 + j * h, z0 + k * dd) for i in (0, 1) for j in (0, 1) for k in (0, 1)]
        if R:
            pts = [tuple(pivot[i] + mv(R, p)[i] for i in range(3)) for p in pts]
        pp = sorted(set(prj(p, gor) for p in pts))

        def capraz(o, a, b):
            return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])
        alt, ust = [], []
        for p in pp:
            while len(alt) >= 2 and capraz(alt[-2], alt[-1], p) <= 0:
                alt.pop()
            alt.append(p)
        for p in reversed(pp):
            while len(ust) >= 2 and capraz(ust[-2], ust[-1], p) <= 0:
                ust.pop()
            ust.append(p)
        d.polygon(alt[:-1] + ust[:-1], outline=renk)

    Rk, Rs = zyx(*kol), zyx(*sol)
    om = AYAR["omuz"]
    for gor in ("on", "yan"):
        kutu(-4, -8, -4, 8, 8, 8, (200, 160, 130), gor)
        kutu(-5, AYAR["kafa"], -5, 10, -AYAR["kafa"] - 6.5, 10, (150, 150, 160), gor)
        kutu(-4, 0, -2, 8, 12, 4, (180, 180, 190), gor)
        kutu(-3.9, 12, -2, 4, 12, 4, (60, 80, 160), gor)
        kutu(0.1, 12, -2, 4, 12, 4, (60, 80, 160), gor)
        kutu(-3, -2, -2, 4, 12, 4, (220, 220, 230), gor, (-5, 2, 0), Rk)
        kutu(-1, -2, -2, 4, 12, 4, (200, 200, 210), gor, (5, 2, 0), Rs)
        if om:
            kutu(-1 - 2 * om, -om, -om, 2 * om, om + 0.5, 2 * om, (240, 200, 80), gor, (-5, 2, 0), Rk)
            kutu(-1, -om, -om, 2 * om, om + 0.5, 2 * om, (200, 170, 70), gor, (5, 2, 0), Rs)
        topuz, siper, uc = silah_noktasi(kol, sil, -5), silah_noktasi(kol, sil, 5), silah_noktasi(kol, sil, AYAR["uc"])
        d.line([prj(topuz, gor), prj(siper, gor)], fill=(80, 120, 240), width=4)
        d.line([prj(siper, gor), prj(uc, gor)], fill=(250, 250, 255), width=3)
    d.line([(0, 260 + 24 * olcek), (900, 260 + 24 * olcek)], fill=(90, 90, 90))
    d.text((10, 10), "%s  on (sag kol solda)  kol=%s silah=%s  carpisma (omuz, kafa)=%s" % (ad, kol, sil, olc(kol, sil)), fill=(255, 255, 255))
    d.text((460, 30), "yan (sagdan; on solda)", fill=(255, 255, 255))
    os.makedirs(CIKTI, exist_ok=True)
    yol = os.path.join(CIKTI, ad + ".png")
    im.save(yol)
    return yol, uc


def _sayilar(a, n):
    return tuple(float(x) for x in a[:n])


def main():
    arg = sys.argv[1:]
    for anahtar in list(AYAR):
        if "--" + anahtar in arg:
            i = arg.index("--" + anahtar)
            AYAR[anahtar] = float(arg[i + 1])
            del arg[i:i + 2]
    if not arg:
        print(__doc__)
        return
    if arg[0] == "olc":
        a = _sayilar(arg[1:], 6)
        print("carpisma (omuzluk, kafa):", olc(a[0:3], a[3:6]))
    elif arg[0] == "ciz":
        a = _sayilar(arg[2:], 9)
        yol, uc = ciz(arg[1], a[0:3], a[3:6], a[6:9] if len(a) >= 9 else (0, 0, -6))
        print(yol, "uc:", ["%.1f" % v for v in uc], "carpisma:", olc(a[0:3], a[3:6]))
    elif arg[0] == "pozlar":
        for ad, (kol, sil, destek) in POZLAR.items():
            yol, uc = ciz(ad, kol, sil, destek or (0, 0, -6))
            print("%-11s carpisma (omuzluk, kafa) %-8s uc %s  %s" % (ad, olc(kol, sil), ["%.1f" % v for v in uc], yol))
    elif arg[0] == "tara":
        for kx in (-26, -32, -38, -44):
            for ky in (-10, 0, 4, 10):
                for sx in (50, 60, 70, 80):
                    if olc((kx, ky, 10), (sx, 10, 0)) == (0, 0):
                        print((kx, ky, 10), (sx, 10, 0), "uc", ["%.1f" % v for v in silah_noktasi((kx, ky, 10), (sx, 10, 0), AYAR["uc"])])
    else:
        print(__doc__)


if __name__ == "__main__":
    main()

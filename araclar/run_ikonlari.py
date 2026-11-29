"""
Rün ikonları (32x32 piksel sanat, özgün): ağaç rengindeki yuvarlak bir taşın üstünde rüne özgü bir simge.
Ana rünler büyük ve altın çerçeveli, küçük rünler sade; stat parçaları küçük altıgen.

resimler.py çağırır (python araclar/resimler.py) ya da tek başına: python araclar/run_ikonlari.py
Çıktı: src/main/resources/assets/sampiyonlar/textures/gui/runler/<id>.png, agac_<id>.png, parca_<id>.png
"""
import json
import math
import os
import sys
from PIL import Image, ImageDraw

KOK = os.path.join(os.path.dirname(__file__), "..")
import sys as _sys, os as _os
_sys.path.insert(0, _os.path.dirname(_os.path.abspath(__file__)))
import parcalar  # noqa: E402  (içerik seti: icerik/lol)
CIKTI = str(parcalar.VARLIK / "textures" / "gui" / "runler")
B = 32


def renk(h, a=255):
    h = h.lstrip("#").replace("0x", "")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def karis(c1, c2, t):
    return tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(4))


BEYAZ, SIYAH, ALTIN, ALTIN_K = renk("ffffff"), renk("101018"), renk("f0d070"), renk("a07828")
KIRMIZI, MAVI, YESIL, MOR = renk("e04848"), renk("70a8ff"), renk("70d070"), renk("b070f0")
CELIK, CELIK_K, TURUNCU, BUZ = renk("dfe6ee"), renk("8f9bb0"), renk("ff9a30"), renk("bfefff")


def tas(agac_renk, ana):
    """Yuvarlak taş zemini: dıştan içe koyulaşan ağaç rengi; ana rünlerde altın çerçeve."""
    im = Image.new("RGBA", (B, B), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    r0 = 15.5 if ana else 13.5
    c = B / 2 - 0.5
    for i in range(int(r0 * 2), 0, -1):
        r = i / 2
        t = r / r0
        d.ellipse([c - r, c - r, c + r, c + r], fill=karis(karis(agac_renk, SIYAH, 0.75), karis(agac_renk, SIYAH, 0.35), t))
    if ana:
        d.ellipse([c - r0, c - r0, c + r0, c + r0], outline=ALTIN, width=2)
        d.arc([c - r0 + 2, c - r0 + 2, c + r0 - 2, c + r0 - 2], 200, 340, fill=renk("fff4c0", 160))
    else:
        d.ellipse([c - r0, c - r0, c + r0, c + r0], outline=karis(agac_renk, BEYAZ, 0.3), width=1)
    return im, d


# --- Simgeler (merkez 16,16) ------------------------------------------------------------------------------

def kilic(d, c=CELIK, egim=1):
    d.line([(9, 23), (23, 9)] if egim > 0 else [(9, 9), (23, 23)], fill=c, width=3)
    if egim > 0:
        d.line([(8, 19), (13, 24)], fill=ALTIN_K, width=2)
        d.line([(6, 26), (9, 23)], fill=renk("7a5230"), width=2)
    else:
        d.line([(8, 13), (13, 8)], fill=ALTIN_K, width=2)
        d.line([(6, 6), (9, 9)], fill=renk("7a5230"), width=2)


def iki_kilic(d):
    kilic(d, CELIK, 1)
    kilic(d, CELIK_K, -1)


def simsek(d, c=renk("fff060")):
    d.polygon([(18, 5), (10, 17), (15, 17), (12, 27), (22, 13), (17, 13), (20, 5)], fill=c, outline=renk("a08010"))


def kalkan(d, c=CELIK, k=CELIK_K):
    d.polygon([(9, 8), (16, 6), (23, 8), (22, 18), (16, 26), (10, 18)], fill=c, outline=k)
    d.line([(16, 8), (16, 24)], fill=k)


def kalp(d, c=KIRMIZI):
    d.ellipse([8, 9, 16, 17], fill=c)
    d.ellipse([16, 9, 24, 17], fill=c)
    d.polygon([(8, 14), (24, 14), (16, 24)], fill=c)
    d.point([(11, 11), (12, 11)], fill=renk("ffb0b0"))


def damla(d, c=KIRMIZI):
    d.polygon([(16, 6), (21, 16), (11, 16)], fill=c)
    d.ellipse([11, 12, 21, 23], fill=c)
    d.point([(14, 15), (14, 16)], fill=renk("ffd0d0"))


def yildiz(d, cx=16, cy=16, r1=9, r2=4, c=ALTIN):
    p = []
    for i in range(10):
        a = -math.pi / 2 + i * math.pi / 5
        r = r1 if i % 2 == 0 else r2
        p.append((cx + math.cos(a) * r, cy + math.sin(a) * r))
    d.polygon(p, fill=c, outline=ALTIN_K)


def kuyruklu(d):
    for i in range(6):
        d.line([(6 + i, 6 + i * 0), (18 - i, 18 - i)], fill=renk("a8c8ff", 120 + i * 20), width=1)
    d.line([(5, 7), (17, 17)], fill=renk("c8dcff"), width=2)
    d.ellipse([15, 15, 25, 25], fill=renk("9ab4ff"), outline=BEYAZ)


def kanat(d, c=renk("ffc0ec")):
    d.polygon([(16, 16), (6, 8), (7, 14), (4, 16), (9, 19)], fill=c, outline=renk("c070b0"))
    d.polygon([(16, 16), (26, 8), (25, 14), (28, 16), (23, 19)], fill=c, outline=renk("c070b0"))
    d.ellipse([13, 13, 19, 19], fill=renk("fff0fa"))


def alev(d, c1=TURUNCU, c2=renk("ffe060")):
    d.polygon([(16, 5), (22, 14), (23, 20), (19, 26), (13, 26), (9, 20), (10, 13), (13, 16)], fill=c1)
    d.polygon([(16, 13), (19, 19), (17, 25), (14, 25), (13, 20)], fill=c2)


def ruzgar(d, c=renk("d0f0ff")):
    for y, x1, x2 in [(10, 7, 22), (16, 5, 25), (22, 9, 20)]:
        d.line([(x1, y), (x2, y)], fill=c, width=2)
        d.arc([x2 - 3, y - 4, x2 + 3, y + 2], 270, 90, fill=c, width=2)


def el(d, c=renk("70d070")):
    d.rectangle([11, 13, 21, 23], fill=c, outline=renk("2a6a2a"))
    for x in (11, 14, 17, 20):
        d.rectangle([x, 7, x + 1, 13], fill=c)
    d.rectangle([7, 15, 11, 17], fill=c)


def dalga(d, c=renk("a0e080")):
    for r in (4, 8, 12):
        d.arc([16 - r, 16 - r, 16 + r, 16 + r], 200, 340, fill=c, width=2)
    d.ellipse([13, 13, 19, 19], fill=renk("e0ffd0"))


def kar(d, c=BUZ):
    for i in range(3):
        a = i * math.pi / 3
        dx, dy = math.cos(a) * 10, math.sin(a) * 10
        d.line([(16 - dx, 16 - dy), (16 + dx, 16 + dy)], fill=c, width=2)
    d.ellipse([14, 14, 18, 18], fill=BEYAZ)


def para(d):
    d.ellipse([9, 9, 23, 23], fill=ALTIN, outline=ALTIN_K)
    d.rectangle([15, 12, 17, 20], fill=ALTIN_K)


def goz(d, c=renk("e0c0ff")):
    d.polygon([(5, 16), (16, 9), (27, 16), (16, 23)], fill=c, outline=renk("6040a0"))
    d.ellipse([12, 12, 20, 20], fill=renk("6040a0"))
    d.ellipse([15, 15, 17, 17], fill=SIYAH)


def kafatasi(d, c=renk("e8e0d0")):
    d.ellipse([9, 7, 23, 20], fill=c)
    d.rectangle([12, 18, 20, 24], fill=c)
    d.ellipse([11, 12, 15, 16], fill=SIYAH)
    d.ellipse([17, 12, 21, 16], fill=SIYAH)
    d.line([(14, 22), (14, 24)], fill=SIYAH)
    d.line([(18, 22), (18, 24)], fill=SIYAH)


def ok(d, c=CELIK):
    d.line([(7, 25), (24, 8)], fill=c, width=2)
    d.polygon([(25, 7), (18, 9), (23, 14)], fill=c)
    d.line([(7, 25), (10, 26)], fill=KIRMIZI, width=2)
    d.line([(7, 25), (6, 22)], fill=KIRMIZI, width=2)


def nisan(d, c=KIRMIZI):
    d.ellipse([7, 7, 25, 25], outline=c, width=2)
    d.ellipse([12, 12, 20, 20], outline=c, width=2)
    d.point([(16, 16)], fill=c)


def saat(d, c=renk("c8f0ff")):
    d.ellipse([7, 7, 25, 25], fill=renk("203048"), outline=c, width=2)
    d.line([(16, 16), (16, 10)], fill=c, width=2)
    d.line([(16, 16), (21, 18)], fill=c, width=2)


def cizme(d, c=renk("a07040")):
    d.polygon([(11, 6), (18, 6), (18, 18), (25, 21), (25, 25), (11, 25)], fill=c, outline=renk("503010"))
    d.line([(12, 22), (24, 22)], fill=ALTIN)


def kitap(d, c=renk("8050c0")):
    d.rectangle([8, 9, 24, 24], fill=c, outline=renk("301850"))
    d.line([(16, 9), (16, 24)], fill=renk("301850"))
    d.rectangle([10, 11, 14, 13], fill=renk("e0d0ff"))


def doruk(d):
    """Doruk Büyüsü: dağ zirvesinde parlayan yıldız (ulti güçlenmesi)."""
    d.polygon([(5, 26), (13, 13), (17, 18), (21, 11), (27, 26)], fill=renk("5a5ab0"), outline=renk("2a2a60"))
    d.polygon([(13, 13), (11, 17), (15, 17)], fill=renk("e0e8ff"))
    d.polygon([(21, 11), (19, 15), (23, 15)], fill=renk("e0e8ff"))
    yildiz(d, 21, 7, 5, 2, renk("ffe070"))


def uc_iksir(d):
    """Üç İksir: üç küçük şişe (sarı açgözlülük, kırmızı güç, yeşil beceri)."""
    for x, c in ((5, renk("f0c040")), (12, renk("e04848")), (19, renk("60d080"))):
        d.rectangle([x + 2, 8, x + 5, 12], fill=renk("c0c8d0"))
        d.ellipse([x, 12, x + 7, 24], fill=c, outline=renk("ffffff", 160))
        d.point([(x + 2, 15)], fill=BEYAZ)


def iksir(d, c=renk("e04870")):
    d.rectangle([14, 6, 18, 11], fill=renk("c0c8d0"))
    d.ellipse([9, 11, 23, 25], fill=c, outline=renk("ffffff", 160))
    d.point([(13, 15), (13, 16)], fill=BEYAZ)


def yaprak(d, c=renk("60c060")):
    d.polygon([(8, 24), (10, 13), (17, 7), (25, 6), (23, 15), (17, 22)], fill=c, outline=renk("206020"))
    d.line([(9, 23), (21, 10)], fill=renk("206020"))


def kristal(d, c=renk("80e0ff")):
    d.polygon([(16, 5), (22, 13), (16, 27), (10, 13)], fill=c, outline=renk("2080a0"))
    d.line([(10, 13), (22, 13)], fill=renk("e0ffff"))


def kas(d, c=renk("d0a080")):
    d.ellipse([8, 10, 20, 22], fill=c)
    d.ellipse([16, 8, 24, 16], fill=c)
    d.rectangle([7, 18, 13, 25], fill=c)


def bulut(d, c=renk("e8f4ff")):
    d.ellipse([7, 12, 17, 22], fill=c)
    d.ellipse([13, 8, 25, 20], fill=c)
    d.rectangle([10, 16, 23, 22], fill=c)


def kemik(d, c=renk("efe6d0")):
    d.line([(10, 22), (22, 10)], fill=c, width=3)
    for x, y in [(8, 20), (10, 24), (20, 8), (24, 10)]:
        d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=c)


def kule(d, c=renk("b0b0c0")):
    d.rectangle([11, 10, 21, 25], fill=c, outline=renk("505060"))
    for x in (11, 15, 19):
        d.rectangle([x, 7, x + 2, 10], fill=c)
    d.line([(9, 24), (24, 13)], fill=renk("402020"), width=2)


def halka(d, c=MAVI):
    d.ellipse([7, 10, 25, 22], outline=c, width=2)
    d.ellipse([12, 6, 20, 14], fill=renk("6080ff"))


def ates_topu(d):
    alev(d, renk("4060ff"), renk("a0c0ff"))


def kum_saati(d, c=ALTIN):
    d.polygon([(9, 6), (23, 6), (16, 16)], fill=renk("e0c890"), outline=c)
    d.polygon([(9, 26), (23, 26), (16, 16)], fill=renk("e0c890"), outline=c)


def ok_yukari(d, c=YESIL):
    d.polygon([(16, 5), (25, 15), (20, 15), (20, 26), (12, 26), (12, 15), (7, 15)], fill=c, outline=renk("205020"))


def sis(d, c=renk("a080c0")):
    for y in (10, 15, 20):
        d.line([(7, y), (25, y)], fill=c, width=2)


def avci(d):
    nisan(d, ALTIN)
    yildiz(d, 16, 16, 5, 2, ALTIN)


SIMGE = {
    "seri_saldiri": lambda d: (iki_kilic(d)),
    "olumcul_tempo": lambda d: (kilic(d), ruzgar(d, renk("ffe0a0", 160))),
    "cevik_ayak": lambda d: (cizme(d, renk("e0c060")), simsek(d, renk("fff0a0", 200))),
    "fatih": lambda d: (kilic(d, ALTIN), kalkan(d, renk("c8aa6e", 160), ALTIN_K)),
    "can_emme": lambda d: damla(d),
    "zafer": lambda d: yildiz(d, 16, 15, 10, 4),
    "zihin": lambda d: halka(d),
    "efsane_cabukluk": lambda d: (kilic(d, renk("f0e0a0")), ruzgar(d, renk("ffffff", 120))),
    "efsane_hiz": lambda d: saat(d, ALTIN),
    "efsane_soy": lambda d: (damla(d, renk("c03030")), yildiz(d, 22, 22, 4, 2)),
    "olumcul_darbe": lambda d: kafatasi(d),
    "dev_avcisi": lambda d: (kas(d), kilic(d)),
    "son_direnis": lambda d: (kalkan(d, renk("806040"), renk("402010")), kalp(d, renk("ff6060"))),
    "elektrikleme": lambda d: simsek(d),
    "hasat": lambda d: (kafatasi(d, renk("d0c0ff")), sis(d, renk("6040a0", 140))),
    "kilic_yagmuru": lambda d: [d.line([(8 + i * 5, 5), (6 + i * 5, 26)], fill=CELIK, width=2) for i in range(4)],
    "ucuz_vurus": lambda d: (kilic(d, CELIK, -1), nisan(d, renk("ff6060", 180))),
    "kan_tadi": lambda d: (damla(d), kilic(d, CELIK_K)),
    "ani_darbe": lambda d: (simsek(d, renk("ff8080")), ok(d, renk("ffffff", 160))),
    "altinci_his": lambda d: goz(d),
    "urkutucu_hatiralar": lambda d: (kafatasi(d, renk("c0b8a0")), kemik(d, renk("ffffff", 120))),
    "derin_totem": lambda d: (goz(d, renk("a0c0a0")), sis(d, renk("306030", 160))),
    "hazine_avcisi": lambda d: para(d),
    "amansiz_avci": lambda d: (cizme(d), avci(d)),
    "nihai_avci": lambda d: (avci(d), saat(d, renk("ffd0a0", 140))),
    "peri": lambda d: kanat(d),
    "kuyruklu_yildiz": lambda d: kuyruklu(d),
    "firtina_akini": lambda d: (ruzgar(d), simsek(d, renk("c0d0ff", 160))),
    "olum_atesi": lambda d: alev(d, renk("a040d0"), renk("ff80c0")),
    "yok_eden_kure": lambda d: doruk(d),
    "mana_bandi": lambda d: (halka(d, renk("80a0ff")), damla(d, renk("4070ff"))),
    "bulut_pelerini": lambda d: bulut(d),
    "askinlik": lambda d: (ok_yukari(d, renk("b0a0ff")), yildiz(d, 16, 8, 4, 2)),
    "suratlilik": lambda d: (cizme(d, renk("a0b8ff")), ruzgar(d, renk("ffffff", 140))),
    "mutlak_odak": lambda d: (nisan(d, renk("b0c0ff")), kristal(d, renk("a0b0ff"))),
    "kavurma": lambda d: alev(d),
    "suda_yurume": lambda d: (sis(d, renk("60a0ff")), cizme(d, renk("80c0ff"))),
    "firtina_toplama": lambda d: (bulut(d, renk("c0c8e0")), simsek(d, renk("fff060", 200))),
    "olumsuz_kavrayis": lambda d: el(d),
    "artci_sarsinti": lambda d: dalga(d),
    "muhafiz": lambda d: kalkan(d, renk("a0e0b0"), renk("307040")),
    "yikim": lambda d: kule(d),
    "yasam_pinari": lambda d: (damla(d, renk("60d080")), kalp(d, renk("a0ffa0", 140))),
    "kalkan_darbesi": lambda d: (kalkan(d), simsek(d, renk("fff0a0", 180))),
    "kondisyon": lambda d: (kalkan(d, renk("9ab070"), renk("405020")), ok_yukari(d, renk("e0ffe0", 160))),
    "ikinci_nefes": lambda d: (ruzgar(d, renk("c0ffc0")), kalp(d, renk("60c060", 160))),
    "kemik_zirh": lambda d: (kalkan(d, renk("e8e0c8"), renk("807860")), kemik(d, renk("a09880"))),
    "asiri_buyume": lambda d: yaprak(d),
    "canlandirma": lambda d: (yaprak(d, renk("90e090")), kalp(d, renk("ffa0a0", 180))),
    "sarsilmaz": lambda d: (kas(d, renk("a0c080")), kalkan(d, renk("c0d0a0", 150), renk("506030"))),
    "buzul": lambda d: kar(d),
    "muhurlu_kitap": lambda d: kitap(d),
    "ilk_darbe": lambda d: (para(d), kilic(d, renk("ffffff", 200))),
    "hextech_cakma": lambda d: (kristal(d, renk("60e0e0")), simsek(d, renk("ffffff", 160))),
    "buyulu_ayakkabi": lambda d: (cizme(d, renk("60c0d0")), yildiz(d, 22, 9, 4, 2)),
    "geri_odeme": lambda d: (para(d), ok_yukari(d, renk("ffffff", 120))),
    "kusursuz_zamanlama": lambda d: uc_iksir(d),
    "zaman_tonigi": lambda d: (iksir(d, renk("40c0c0")), saat(d, renk("ffffff", 110))),
    "biskuvi": lambda d: (d.ellipse([8, 8, 24, 24], fill=renk("d0a060"), outline=renk("806030")), [d.point([(x, y)], fill=renk("603010")) for x, y in [(12, 13), (19, 12), (15, 19), (20, 19)]]),
    "kozmik_icgoru": lambda d: (yildiz(d, 12, 12, 6, 3, renk("a0ffff")), yildiz(d, 21, 20, 5, 2, renk("ffffff"))),
    "yaklasma_hizi": lambda d: (ok(d, renk("80e0e0")), nisan(d, renk("80e0e0", 160))),
    "her_ise_yarar": lambda d: [d.rectangle([7 + (i % 2) * 10, 7 + (i // 2) * 10, 15 + (i % 2) * 10, 15 + (i // 2) * 10],
                                             fill=[KIRMIZI, MAVI, YESIL, ALTIN][i]) for i in range(4)],
}

AGAC_SIMGE = {"kesinlik": lambda d: kilic(d, ALTIN), "hukmetme": lambda d: kafatasi(d, renk("ffb0b0")),
              "buyuculuk": lambda d: kuyruklu(d), "azim": lambda d: yaprak(d, renk("b0e090")), "ilham": lambda d: goz(d, renk("a0f0f0"))}

PARCA_SIMGE = {
    "adaptif": lambda d: (kilic(d, renk("ffc060")), kristal(d, renk("a0a0ff", 160))),
    "saldiri_hizi": lambda d: ruzgar(d, renk("ffe060")),
    "yetenek_hizi": lambda d: saat(d, renk("c0b0ff")),
    "hareket": lambda d: cizme(d, renk("c0e0ff")),
    "can_olcekli": lambda d: (kalp(d), ok_yukari(d, renk("ffffff", 140))),
    "can": lambda d: kalp(d),
    "sebat": lambda d: kas(d, renk("e0c0a0")),
}


def ciz(arka, ana, simge):
    im, d = tas(arka, ana)
    katman = Image.new("RGBA", (B, B), (0, 0, 0, 0))
    simge(ImageDraw.Draw(katman))
    if not ana:  # küçük rün simgesi taşa sığsın
        katman = katman.resize((26, 26), Image.LANCZOS)
        im.alpha_composite(katman, (3, 3))
    else:
        im.alpha_composite(katman)
    return im


def parca_ciz(simge):
    im = Image.new("RGBA", (B, B), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    p = [(16 + math.cos(math.pi / 6 + i * math.pi / 3) * 14, 16 + math.sin(math.pi / 6 + i * math.pi / 3) * 14) for i in range(6)]
    d.polygon(p, fill=renk("1c1c2a"), outline=renk("b8a070"))
    katman = Image.new("RGBA", (B, B), (0, 0, 0, 0))
    simge(ImageDraw.Draw(katman))
    im.alpha_composite(katman.resize((22, 22), Image.LANCZOS), (5, 5))
    return im


def main():
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import parcalar
    veri = parcalar.lol_oku()["runler"]
    os.makedirs(CIKTI, exist_ok=True)
    hepsi = []
    for id_, r in veri["runler"].items():
        arka = renk(veri["agaclar"][r["agac"]]["renk"])
        im = ciz(arka, r["satir"] == 0, SIMGE[id_])
        im.save(os.path.join(CIKTI, id_ + ".png"))
        hepsi.append(im)
    for id_, a in veri["agaclar"].items():
        im = ciz(renk(a["renk"]), True, AGAC_SIMGE[id_])
        im.save(os.path.join(CIKTI, "agac_" + id_ + ".png"))
        hepsi.append(im)
    for id_ in veri["parcalar"]:
        im = parca_ciz(PARCA_SIMGE[id_])
        im.save(os.path.join(CIKTI, "parca_" + id_ + ".png"))
        hepsi.append(im)
    # Önizleme (moda girmez)
    sutun = 10
    on = Image.new("RGBA", (sutun * 100, (len(hepsi) + sutun - 1) // sutun * 100), (30, 30, 30, 255))
    for i, im in enumerate(hepsi):
        on.paste(im.resize((96, 96), Image.NEAREST), ((i % sutun) * 100, (i // sutun) * 100), im.resize((96, 96), Image.NEAREST))
    yol = os.path.join(os.path.dirname(__file__), "run_onizleme.png")
    on.save(yol)
    print("rün ikonları:", len(hepsi), yol)


if __name__ == "__main__":
    main()

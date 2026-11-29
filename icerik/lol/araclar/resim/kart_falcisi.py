"""Kart Falcısı (Parti 17): mor, altın, krem; geniş kenarlı şapka ve yelpaze kartlar. 32x32 ikon, 64x64 portre."""
import math

from resimler import *  # noqa: F401,F403

KF = ("#3a1a5a", "#10061c", "#d0a0ff")
MOR, MOR_A, ALTIN, KREM = renk("#7040c0"), renk("#b080ff"), renk("#ffd040"), renk("#f4ecdc")
MAVI, KIRMIZI_, ALTIN_K = renk("#40a0ff"), renk("#ff3a30"), renk("#c09020")


def _kart(d, x, y, renk_, aci=0.0, b=7, h=10):
    """(x, y) merkezli, açıyla dönmüş kart (krem zemin, renkli iç)."""
    ca, sa = math.cos(aci), math.sin(aci)

    def nokta(px, py):
        return (x + px * ca - py * sa, y + px * sa + py * ca)
    d.polygon([nokta(-b / 2, -h / 2), nokta(b / 2, -h / 2), nokta(b / 2, h / 2), nokta(-b / 2, h / 2)], fill=KREM, outline=renk("#6a5030"))
    d.polygon([nokta(-b / 2 + 2, -h / 2 + 2), nokta(b / 2 - 2, -h / 2 + 2), nokta(b / 2 - 2, h / 2 - 2), nokta(-b / 2 + 2, h / 2 - 2)], fill=renk_)


def yelpaze_kartlar():
    im, d = zemin(32, *KF)
    for i, a in enumerate((-0.5, 0.0, 0.5)):
        _kart(d, 16 + math.sin(a) * 8, 18 - math.cos(a) * 6, MOR_A, a)
    d.point((16, 4), fill=ALTIN)
    return im


def uc_renk():
    im, d = zemin(32, *KF)
    _kart(d, 9, 18, MAVI, -0.35)
    _kart(d, 23, 18, KIRMIZI_, 0.35)
    _kart(d, 16, 15, ALTIN, 0.0, 9, 13)
    d.arc([3, 3, 29, 29], start=200, end=340, fill=MOR_A)
    return im


def hizli_el():
    im, d = zemin(32, *KF)
    # destede dört kart, sonuncusu parlak
    for i in range(4):
        _kart(d, 9 + i * 4, 20 - i * 2, MOR if i < 3 else ALTIN, 0.15 * i)
    for k in range(3):
        d.line([(24, 6 + k * 3), (29, 5 + k * 3)], fill=renk("#ffffff", 120))
    return im


def yol_fali():
    im, d = zemin(32, *KF)
    # göz ve halka kapı
    d.ellipse([4, 18, 28, 30], outline=MOR_A, width=2)
    d.ellipse([12, 21, 20, 27], fill=renk("#c090ff", 160))
    d.ellipse([6, 4, 26, 14], fill=KREM, outline=MOR)
    d.ellipse([12, 5, 20, 13], fill=MOR)
    d.ellipse([15, 8, 17, 10], fill=renk("#100020"))
    return im


def ikonlar():
    return {"kart_falcisi_0": yelpaze_kartlar(), "kart_falcisi_1": uc_renk(), "kart_falcisi_2": hizli_el(),
            "kart_falcisi_3": yol_fali()}


def portre():
    im, d = portre_zemin("#4a2470", "#10061c", "#d0a0ff")
    # omuzlar: mor yelek, kırmızı kuşak, krem gömlek
    d.polygon([(4, 63), (10, 46), (54, 46), (60, 63)], fill=renk("#3a1a5a"), outline=MOR_A)
    d.polygon([(26, 46), (32, 60), (38, 46)], fill=KREM)
    d.line([(26, 50), (38, 50)], fill=KIRMIZI_, width=2)
    # kafa (blok): bıyık, keçi sakal
    d.rectangle([18, 18, 46, 44], fill=TEN, outline=TEN_K)
    d.rectangle([22, 28, 27, 30], fill=renk("#1a0c20"))
    d.rectangle([37, 28, 42, 30], fill=renk("#1a0c20"))
    d.line([(24, 36), (40, 36)], fill=renk("#2a1a14"), width=2)  # bıyık
    d.rectangle([30, 39, 34, 44], fill=renk("#2a1a14"))           # keçi sakal
    # geniş kenarlı şapka
    d.ellipse([6, 14, 58, 24], fill=renk("#2a1240"), outline=MOR)
    d.polygon([(16, 18), (20, 2), (44, 2), (48, 18)], fill=renk("#2a1240"), outline=MOR)
    d.rectangle([18, 13, 46, 16], fill=ALTIN)
    # elde yelpaze kart
    for i, a in enumerate((-0.5, -0.15, 0.2)):
        _kart(d, 52 + i * 3, 52 - i, (MAVI, KIRMIZI_, ALTIN)[i], a, 9, 13)
    return im

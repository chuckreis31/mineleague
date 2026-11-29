"""Kum Bilgesi skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/kum_bilgesi.png). Eski skin
skinler.py → kum_bilgesi()'nde kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/kum_bilgesi.py) kukuletayı, alın bandını ve taşı, sakalı, yakayı, kemeri, cüppe eteğini,
pelerini, omuz örtüsünü ve yenleri çizer; skin aradaki yüzeyleri boyar: güneşte yanmış yaşlı yüz (alında iki kırışık, gür
beyaz kaşlar, parlayan mor gözler, göz altı torbası, beyaz bıyık ve sakal kökü), beyaz saç (kukuletanın altında), önünde
altın işleme şeridi olan kum rengi cüppe, yanlarda koyu kum kıvrımları, kum rengi kollar ve yaşlı eller, ayak bileğine
inen cüppe ve deri sandalet. Dış katmanlar boş.
"""
from _insan import insan_yuzu
from skinler import PARCALAR, Skin, hex_, temel

TEN = hex_("b88458")
TEN_K = hex_("8e623c")
SAKAL = hex_("f0ece0")
SAKAL_K = hex_("c8c2b0")
CUPPE = hex_("c8a060")
CUPPE_K = hex_("8a6a38")
CUPPE_A = hex_("e0c088")
ALTIN = hex_("e8c070")
MOR = hex_("c8a0ff")
DERI = hex_("5a3a18")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(42)
    temel(s, TEN, SAKAL, MOR, hex_("9a5cff"), CUPPE, CUPPE, TEN, CUPPE, DERI)
    insan_yuzu(s, TEN, TEN_K, SAKAL, kas=(SAKAL, SAKAL_K), ifade="kararli", agiz="duz", sakal=False, kas_satiri=2)
    # Alın kırışıkları, gür beyaz kaşlar (dışa sarkık), parlayan mor gözler, göz altı torbası
    s.satir("kafa", "on", 1, _kat(TEN, 0.92), 2, 6)
    for i in (0, 1, 2, 5, 6, 7):
        s.p("kafa", "on", i, 3, SAKAL if i in (1, 2, 5, 6) else SAKAL_K, 1)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, MOR if i in (2, 5) else hex_("e8d8ff"), 0)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 5, _kat(TEN_K, 1.0), 1)
    # Bıyık ve sakal kökü (3B sakalın arkasında da görünsün)
    for j in (5, 6, 7):
        for i in range(8):
            if j == 5 and i in (3, 4):
                continue
            s.p("kafa", "on", i, j, SAKAL if (i + j) % 3 else SAKAL_K, 2)
    for yz in ("sag", "sol"):
        for j in range(4, 8):
            s.satir("kafa", yz, j, SAKAL, 0, 8)
    s.yuz("kafa", "alt", SAKAL_K)
    # Gövde: kum cüppe, önde dikey altın işleme şeridi, yanlarda koyu kıvrım
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = CUPPE if (i + j // 3) % 4 else _kat(CUPPE, 0.88)
                if yz == "on" and i in (3, 4):
                    renk = ALTIN if j % 3 else hex_("9a5cff")
                if yz in ("sag", "sol") and i in (1, 2):
                    renk = CUPPE_K if (j % 2) else _kat(CUPPE, 0.85)
                s.nokta(x + i, y + j, renk, 3)
    s.yuz("govde", "ust", CUPPE_A)
    # Kollar: kum yen, bilekte altın şerit, yaşlı el
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 9:
                        renk = CUPPE if (i + j // 2) % 3 else CUPPE_K
                    elif j == 9:
                        renk = ALTIN
                    else:
                        renk = TEN if (i + j) % 3 else TEN_K
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", CUPPE_A)
        s.yuz(kol, "alt", TEN_K)
    # Bacaklar: cüppe ayak bileğine iner (kıvrımlı), altın etek kenarı, deri sandalet ve ayak
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 9:
                        renk = CUPPE if (i + j // 3) % 3 else CUPPE_K
                    elif j == 9:
                        renk = ALTIN
                    elif j == 10:
                        renk = TEN_K
                    else:
                        renk = DERI if (i % 2 == 0 or yz != "on") else TEN
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", _kat(DERI, 0.8))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

"""Gölge Ustası skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/golge_ustasi.png). Eski skin
skinler.py → golge_ustasi()'nda kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/golge_ustasi.py) kapüşonu, yüz siperini, göğüs plakasını, kemeri, pelerini, omuz plakalarını,
önkol kılıflarını ve bıçakları çizer; skin aradaki yüzeyleri boyar: siperin arkasında gölgede kalan yüz (kızıl göz parıltısı,
koyu metal), kara sıkı giysi ve göğüs yanlarında mor gölge çizgileri, kara kollar ve mor dikiş, kara metal eldiven, kara
pantolon, dizde kızıl bağ, kara metal çizme. Dış katmanlar boş.
"""
from skinler import PARCALAR, Skin, hex_, temel

KARA = hex_("16101e")
KARA_A = hex_("2a2236")
KIZIL = hex_("e8203a")
METAL = hex_("5a5a6a")
METAL_K = hex_("32323e")
MOR = hex_("5a2a96")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def skin():
    s = Skin(16)
    temel(s, METAL_K, KARA, KIZIL, KIZIL, KARA, KARA, METAL_K, KARA, hex_("0a0810"))
    # Yüz: siperin arkasında koyu metal maske, göz satırında kızıl parıltı, yanlar kapüşon gölgesi
    for j in range(8):
        for i in range(8):
            s.p("kafa", "on", i, j, METAL_K if (i + j) % 3 else _kat(METAL_K, 0.8), 2)
    s.satir("kafa", "on", 4, hex_("0a0408"))
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 4, KIZIL, 1)
    for yz in ("sag", "sol", "arka", "ust"):
        s.yuz("kafa", yz, KARA)
    s.yuz("kafa", "alt", KARA)
    # Gövde: kara sıkı giysi, yanlarda ve sırtta mor gölge çizgileri
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = MOR if ((i + j) % 6 == 0 and yz != "on") else (KARA_A if (i * 3 + j) % 7 == 0 else KARA)
                s.nokta(x + i, y + j, renk, 3)
    s.yuz("govde", "ust", KARA)
    # Kollar: kara, dikişte mor çizgi, önkol (kılıfın altı) ve el kara metal
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    if j < 4:
                        renk = MOR if i == 1 and yz == "arka" else KARA
                    else:
                        renk = _kat(METAL_K, 1.1 - 0.04 * (j - 4)) if (i + j) % 4 else METAL_K
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", KARA)
        s.yuz(kol, "alt", METAL_K)
    # Bacaklar: kara pantolon, dizde kızıl bağ, kara metal çizme
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    if j < 5:
                        renk = KARA_A if (i + j) % 5 == 0 else KARA
                    elif j == 5:
                        renk = KIZIL if yz != "arka" else hex_("8a1020")
                    else:
                        renk = _kat(METAL, 0.95 - 0.07 * (j - 6)) if yz == "on" and i in (1, 2) else _kat(METAL_K, 1.0 - 0.04 * (j - 6))
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", hex_("0a0810"))
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

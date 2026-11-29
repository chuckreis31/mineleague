"""İnsan şampiyon skinlerinde ortak yüz (64x64 klasik düzen, kafanın ön yüzü 8x8). araclar/skin/<id>.py:

    from skinler import Skin, hex_, temel
    from _insan import insan_yuzu

    def skin():
        s = Skin(4)
        temel(s, TEN, SAC, ...)                       # iskelet + varsayılan göz (satır 4)
        insan_yuzu(s, TEN, TEN_K, SAC, ifade="kizgin", agiz="somurtma", sakal=False)

Yüz satırları: 0-1 saç (miğfer / şapka bandı burayı örter), 2 kaş, 3 alın-göz arası, 4 göz (temel çizer), 5 göz altı ve
burun gölgesi, 6 ağız, 7 çene. 3B miğfer bandı kafanın 1,5 piksel altına iner: kaş 2. satırda kalırsa bandın hemen altında
görünür (Kral Muhafızı); başı açık şampiyonda kas_satiri=3 da olur.
"""

KAS_KOYU, KAS_ACIK = (58, 36, 24, 255), (90, 58, 38, 255)
DUDAK = (138, 80, 64, 255)


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


# Kaş: (sütun, satır farkı) dört piksel; iç uçlar (2, 5) koyu, dış uçlar (1, 6) açık
KASLAR = {
    "duz": ((1, 0), (2, 0), (5, 0), (6, 0)),
    "kizgin": ((1, 0), (2, 1), (5, 1), (6, 0)),     # iç uçlar aşağı
    "uzgun": ((1, 1), (2, 0), (5, 0), (6, 1)),      # iç uçlar yukarı
    "kararli": ((1, 1), (2, 1), (5, 1), (6, 1)),     # alçak düz (gözlere yakın)
}
# Ağız (6. satır, 2-5. sütun): her sütunun rengi ("d" dudak, "k" koyu ten, "t" ten); çene (7. satır) uçları ("a": aşağı kıvrık)
AGIZLAR = {
    "duz": "kddk",          # kapalı, düz
    "genis": "dddd",        # gülümseme / bağırma
    "somurtma": "kddk a",   # uçlar aşağı
    "ince": "tddt",
}


def insan_yuzu(s, ten, ten_k, sac, kas=(KAS_KOYU, KAS_ACIK), dudak=DUDAK, ifade="duz", agiz="duz", sakal=True,
               kas_satiri=2):
    """Yüz: saç çizgisi, ifadeye göre kaş, burun sırtı ve gölgesi, göz altı, ağız, çene (sakal gölgesi), yanlarda kulak,
    favori ve çene gölgesi, kafa altı. Gözleri temel() çizer (4. satır); bu işlev onları değiştirmez.
    ten_k: ten gölgesi; kas: (iç, dış) kaş rengi; sakal: çene satırı ten_k'den (sakal gölgesi) ya da tenden."""
    s.satir("kafa", "on", 1, sac, 0, 8)
    s.satir("kafa", "on", 2, ten, 1, 7)
    s.satir("kafa", "on", 3, ten, 0, 8)
    for i, dj in KASLAR[ifade]:
        s.p("kafa", "on", i, kas_satiri + dj, kas[0] if i in (2, 5) else kas[1], 1)
    s.p("kafa", "on", 3, 4, _kat(ten, 1.06), 1)          # burun sırtı
    s.p("kafa", "on", 4, 4, _kat(ten, 1.02), 1)
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 5, _kat(ten, 0.93), 2)      # göz altı
    s.p("kafa", "on", 3, 5, ten_k, 1)                    # burun gölgesi
    s.p("kafa", "on", 4, 5, ten_k, 1)
    for i in range(8):                                   # ağız satırı: yanak gölgesi
        s.p("kafa", "on", i, 6, _kat(ten, 0.88) if i in (0, 7) else ten, 2)
    tarif = AGIZLAR[agiz]
    for n, c in enumerate(tarif[:4]):
        renk = dudak if c == "d" else _kat(ten_k, 0.92) if c == "k" else ten
        s.p("kafa", "on", 2 + n, 6, renk, 1)
    cene = ten_k if sakal else ten
    for i in range(8):                                   # çene: sakal gölgesi, ortası biraz açık
        s.p("kafa", "on", i, 7, _kat(cene, 0.86 if i in (0, 7) else 0.95 if i in (3, 4) else 0.9), 3)
    if tarif.endswith("a"):                              # somurtma: ağız uçları aşağı
        s.p("kafa", "on", 2, 7, _kat(dudak, 0.9), 1)
        s.p("kafa", "on", 5, 7, _kat(dudak, 0.9), 1)
    for yz in ("sag", "sol"):                            # yanlar: kulak, favori, çene gölgesi
        on = 7 if yz == "sag" else 0
        s.p("kafa", yz, 3 if yz == "sag" else 4, 4, ten_k, 1)
        s.p("kafa", yz, 3 if yz == "sag" else 4, 5, ten_k, 1)
        for j in range(3, 7):
            s.p("kafa", yz, on, j, sac, 2)
        s.satir("kafa", yz, 7, _kat(ten_k, 0.92), 0, 8)
    s.yuz("kafa", "alt", ten_k)

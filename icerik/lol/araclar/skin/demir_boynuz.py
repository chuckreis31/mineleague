"""Demir Boynuz skini (64x64 klasik düzen; araclar/skinler.py çalıştırınca textures/skin/demir_boynuz.png). Eski skin
skinler.py → demir_boynuz()'da kalır; bu modül sonradan yüklenip onu ezer.

3B ek parçalar (araclar/model/demir_boynuz.py) boğa kafasını (kafatası oyuncu kafasını tümüyle sarar), boynuzları, kamburu,
zinciri, kemeri, peştamalı, kuyruğu, omuzluğu, prangayı, kürk tozluğu ve toynağı çizer; skin aradaki yüzeyleri boyar: kısa
koyu kahve post, açık kahve göğüs ve karın kasları (çizgili gölge), kollarda kas gölgesi ve koyu tırnaklı iri eller, bacakta
post. Kafa da boğa rengi (kafatasının içinde kalır; sisli uzaklıkta bile ten görünmesin). Dış katmanlar boş.
"""
from skinler import PARCALAR, Skin, hex_, temel

POST = hex_("70402a")
POST_A = hex_("8a5634")
POST_K = hex_("4a2818")
GOGUS = hex_("9c6a44")
GOGUS_K = hex_("7a4e30")
YELE = hex_("34201a")
TIRNAK = hex_("2a2020")


def _kat(renk, oran):
    return tuple(max(0, min(255, int(c * oran))) for c in renk[:3]) + (255,)


def _post(i, j, oran=1.0):
    """Kısa post: iki pikselde bir koyu tutam izi, satırla kayar."""
    if (i + j // 2) % 3 == 0:
        return _kat(POST_K, oran * 1.1)
    return _kat(POST if (i * 7 + j * 3) % 5 else POST_A, oran)


def skin():
    s = Skin(49)
    temel(s, POST, YELE, hex_("ffd050"), hex_("ffd050"), POST, POST, POST_K, POST_K, TIRNAK)
    # Kafa: boğa rengi (kafatası ek parçası örter)
    for yz in ("on", "arka", "sag", "sol", "ust", "alt"):
        x, y, w, h = PARCALAR["kafa"][yz]
        for j in range(h):
            for i in range(w):
                s.nokta(x + i, y + j, _post(i, j), 3)
    # Gövde: önde açık kahve göğüs (iki göğüs kası, altta karın dilimleri), yanlar ve arka post; sırtta yele çizgisi
    for yz in ("on", "arka", "sag", "sol"):
        x, y, w, h = PARCALAR["govde"][yz]
        for j in range(h):
            for i in range(w):
                renk = _post(i, j, 1.0 - 0.02 * j)
                if yz == "on":
                    if 1 <= j <= 4 and 1 <= i <= 6:
                        renk = _kat(GOGUS, 1.08 - 0.04 * j) if i not in (3, 4) else _kat(GOGUS_K, 1.0)
                        if j == 4:
                            renk = _kat(GOGUS_K, 0.9)            # göğüs kasının alt gölgesi
                    elif 5 <= j <= 7 and 2 <= i <= 5:
                        renk = _kat(GOGUS, 1.0) if j % 2 == 1 and i not in (3, 4) else _kat(GOGUS_K, 0.95)  # karın dilimleri
                if yz == "arka" and i in (3, 4) and j < 8:
                    renk = _kat(YELE, 1.0 + 0.1 * (j % 2))
                s.nokta(x + i, y + j, renk, 3)
    s.yuz("govde", "ust", POST_K)
    # Kollar: post, pazı ve önkol kası gölgesi; eller koyu, parmak eklemleri
    for kol in ("sag_kol", "sol_kol"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[kol][yz]
            for j in range(h):
                for i in range(w):
                    renk = _post(i, j, 1.04 - 0.02 * j)
                    if yz == "on" and j in (2, 3) and i in (1, 2):
                        renk = _kat(POST_A, 1.1)                  # pazı ışığı
                    if j == 4:
                        renk = _kat(POST_K, 0.95)                 # dirsek çizgisi
                    if j >= 10:
                        renk = _kat(POST_K, 0.85 - 0.08 * (j - 10))
                        if yz == "on" and j == 10 and i % 2 == 0:
                            renk = _kat(POST_A, 0.9)              # parmak eklemleri
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(kol, "ust", POST)
        s.yuz(kol, "alt", TIRNAK)
    # Bacaklar: post (uyluk ön ışık), dizde koyu çizgi
    for bacak in ("sag_bacak", "sol_bacak"):
        for yz in ("on", "arka", "sag", "sol"):
            x, y, w, h = PARCALAR[bacak][yz]
            for j in range(h):
                for i in range(w):
                    renk = _post(i, j, 0.92 - 0.02 * j)
                    if yz == "on" and j < 3 and i in (1, 2):
                        renk = _kat(POST_A, 0.95)
                    if j == 4:
                        renk = _kat(POST_K, 0.85)
                    if j >= 9:
                        renk = TIRNAK
                    s.nokta(x + i, y + j, renk, 3)
        s.yuz(bacak, "alt", TIRNAK)
    for katman in ("sapka", "ceket", "sag_kol_dis", "sol_kol_dis", "sag_bacak_dis", "sol_bacak_dis"):
        s.parca(katman, None)
    return s.im

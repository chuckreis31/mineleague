"""
Antrenman kuklası dokuları (64x64 insansı düzen, minyonlarla aynı zombi iskeleti). Özgün çizim: çuval kafa, saman dolgulu
gövde, göğüste hedef, tahta kazık bacaklar; takım rengi kuşak ve kol bandı.
İstemci, bakan oyuncuya göre seçer: kendi takımının kuklası "dost" (mavi), diğeri "dusman" (kırmızı).

Çalıştırma (proje kökünden): python araclar/kukla.py
Çıktı: src/main/resources/assets/sampiyonlar/textures/entity/kukla/{dost,dusman}.png (+ araclar/kukla_onizleme.png)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
from PIL import Image  # noqa: E402
from skinler import Skin, hex_  # noqa: E402

KLASOR = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "sampiyonlar", "textures", "entity", "kukla")

TAKIMLAR = {
    "dost": {"ana": hex_("2f6fd8"), "acik": hex_("8ec0ff"), "koyu": hex_("1a3a80")},
    "dusman": {"ana": hex_("c8352e"), "acik": hex_("ff9a80"), "koyu": hex_("6a1a18")},
}
CUVAL, CUVAL_A, CUVAL_K = hex_("b89a64"), hex_("d6bc86"), hex_("8a6f42")
SAMAN, SAMAN_A = hex_("d9b84a"), hex_("f0d878")
TAHTA, TAHTA_K = hex_("7a5432"), hex_("4f351e")
IP = hex_("5a4026")
BEYAZ, KIRMIZI_HEDEF = hex_("efe6d2"), hex_("b02a2a")


def kukla(t):
    s = Skin(707)
    # Çuval kafa: dikiş izleri, düğme gözler, dikişli ağız
    s.parca("kafa", CUVAL, doku=10)
    for yz in ("sag", "on", "sol", "arka"):
        s.satir("kafa", yz, 7, IP)  # boyundaki bağ
    s.satir("kafa", "on", 1, CUVAL_K, 1, 7)
    s.p("kafa", "on", 2, 3, IP)
    s.p("kafa", "on", 5, 3, IP)
    s.p("kafa", "on", 2, 2, CUVAL_K)
    s.p("kafa", "on", 5, 2, CUVAL_K)
    for i in range(2, 6):
        s.p("kafa", "on", i, 5, IP)
    for i in (2, 4):
        s.p("kafa", "on", i, 6, CUVAL_K)
    # Tepede saman perçemi (şapka katmanı)
    for i in range(1, 7, 2):
        s.p("sapka", "ust", i, 3, SAMAN_A)
        s.p("sapka", "ust", i + 1, 4, SAMAN)

    # Gövde: çuval, önde hedef halkaları, takım rengi çapraz kuşak
    s.parca("govde", CUVAL, doku=10)
    hedef = [(3, 4), (4, 4), (3, 5), (4, 5)]
    for j in range(2, 8):
        for i in range(1, 7):
            d = max(abs(i - 3.5), abs(j - 4.5))
            renk = KIRMIZI_HEDEF if d >= 2.5 else BEYAZ if d >= 1.5 else KIRMIZI_HEDEF
            s.p("govde", "on", i, j, renk)
    for i, j in hedef:
        s.p("govde", "on", i, j, KIRMIZI_HEDEF)
    for k in range(8):
        s.p("govde", "on", k, min(11, 11 - k // 1 if k > 3 else 8 + k // 2), t["ana"])
    for yz in ("sag", "on", "sol", "arka"):
        s.satir("govde", yz, 0, t["ana"])
        s.satir("govde", yz, 1, t["acik"])
        s.satir("govde", yz, 11, IP)

    # Kollar: saman dolgulu çuval, bileklerden saman taşar; takım rengi kol bandı
    for k in ("sag_kol", "sol_kol"):
        s.parca(k, CUVAL, doku=10)
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 3, t["ana"])
            s.satir(k, yz, 4, t["koyu"])
            s.satir(k, yz, 10, SAMAN)
            s.satir(k, yz, 11, SAMAN_A)
        s.yuz(k, "alt", SAMAN_A)

    # Bacaklar: tahta kazık
    for k in ("sag_bacak", "sol_bacak"):
        s.parca(k, TAHTA, doku=8)
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(0, 12, 3):
                s.satir(k, yz, j, TAHTA_K)
            s.satir(k, yz, 0, IP)
        s.yuz(k, "alt", TAHTA_K)
    return s.im


def main():
    os.makedirs(KLASOR, exist_ok=True)
    on = Image.new("RGBA", (2 * 136, 136), (40, 40, 48, 255))
    for n, (ad, t) in enumerate(TAKIMLAR.items()):
        im = kukla(t)
        im.save(os.path.join(KLASOR, ad + ".png"))
        on.alpha_composite(im.resize((128, 128), Image.NEAREST), (n * 136 + 4, 4))
    yol = os.path.join(os.path.dirname(__file__), "kukla_onizleme.png")
    on.save(yol)
    print("tamam:", yol)


if __name__ == "__main__":
    main()

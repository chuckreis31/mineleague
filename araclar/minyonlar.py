"""
Minyon dokuları (64x64 insansı düzen; model zombi iskeleti: kafa + şapka katmanı, gövde, kollar, bacaklar).
Özgün çizim: küçük zırhlı vadi askerleri; takım rengi (mavi/kırmızı) zırh ve parlayan vizörde.

Çalıştırma (proje kökünden): python araclar/minyonlar.py
Çıktı: src/main/resources/assets/sampiyonlar/textures/entity/minyon/<takim>_<tur>.png (+ araclar/minyon_onizleme.png)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
from PIL import Image  # noqa: E402
from skinler import Skin, hex_  # noqa: E402

KLASOR = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "sampiyonlar", "textures", "entity", "minyon")

TAKIMLAR = {
    "mavi": {"ana": hex_("2f5fbf"), "acik": hex_("7fb4ff"), "koyu": hex_("1a3473"), "parilti": hex_("bfe4ff")},
    "kirmizi": {"ana": hex_("b8322e"), "acik": hex_("ff8a72"), "koyu": hex_("62191a"), "parilti": hex_("ffd9b0")},
}
METAL, METAL_A, METAL_K = hex_("8d939e"), hex_("c3c8d0"), hex_("4b505a")
DERI, KOMUR = hex_("5a3d2a"), hex_("23232b")


def govde_iskelet(s, t, zirh, kol, bacak, ayak):
    for yz in ("ust", "alt", "sag", "on", "sol", "arka"):
        s.yuz("kafa", yz, METAL_K)
    s.parca("govde", zirh)
    for k in ("sag_kol", "sol_kol"):
        s.parca(k, kol)
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(9, 12):
                s.satir(k, yz, j, KOMUR)
        s.yuz(k, "alt", KOMUR)
    for k in ("sag_bacak", "sol_bacak"):
        s.parca(k, bacak)
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(9, 12):
                s.satir(k, yz, j, ayak)
        s.yuz(k, "alt", ayak)


def vizor(s, t, satir=4, genis=True):
    """Kaskın önünde parlayan yarık (takım renginde)."""
    for i in range(1 if genis else 2, 7 if genis else 6):
        s.p("kafa", "on", i, satir, t["parilti"], 1)
        s.p("kafa", "on", i, satir - 1, t["acik"], 2)


def yakin(t):
    s = Skin(101)
    govde_iskelet(s, t, t["ana"], METAL, METAL_K, KOMUR)
    # kask: metal, üstte takım renkli tepelik
    for yz in ("ust", "sag", "sol", "arka", "on"):
        s.yuz("kafa", yz, METAL)
    for j in range(2):
        s.satir("kafa", "on", j, METAL_A)
    vizor(s, t)
    s.sutun("kafa", "on", 3, METAL_K, 5, 8)
    s.sutun("kafa", "on", 4, METAL_K, 5, 8)
    s.yuz("sapka", "ust", t["ana"])
    for yz in ("on", "arka"):
        s.sutun("sapka", yz, 3, t["acik"], 0, 2)
        s.sutun("sapka", yz, 4, t["acik"], 0, 2)
    # göğüs plakası ve kemer
    for j in range(1, 7):
        s.satir("govde", "on", j, t["acik"] if j == 1 else t["ana"], 1, 7)
    s.sutun("govde", "on", 3, t["koyu"], 2, 7)
    s.sutun("govde", "on", 4, t["koyu"], 2, 7)
    s.satir("govde", "on", 8, DERI)
    s.satir("govde", "arka", 8, DERI)
    # omuzluklar
    for k in ("sag_kol", "sol_kol"):
        s.yuz(k, "ust", t["ana"])
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 0, t["ana"])
            s.satir(k, yz, 1, t["acik"])
    return s.im


def buyucu(t):
    s = Skin(202)
    govde_iskelet(s, t, t["ana"], t["ana"], t["koyu"], KOMUR)
    # kukuleta (kafanın tamamı takım rengi, önde karanlık boşluk + iki parlak göz)
    for yz in ("ust", "sag", "sol", "arka"):
        s.yuz("kafa", yz, t["ana"])
    s.yuz("kafa", "on", KOMUR)
    s.satir("kafa", "on", 0, t["ana"])
    s.satir("kafa", "on", 1, t["koyu"])
    s.sutun("kafa", "on", 0, t["ana"], 0, 8)
    s.sutun("kafa", "on", 7, t["ana"], 0, 8)
    for i in (2, 5):
        s.p("kafa", "on", i, 4, t["parilti"], 0)
    s.parca("sapka", t["koyu"], yuzler=("ust", "sag", "sol", "arka"))
    s.satir("sapka", "on", 0, t["koyu"])
    # cübbe: açık renkli kenar şeridi ve rün
    for j in range(12):
        s.p("govde", "on", 3, j, t["acik"], 2)
        s.p("govde", "on", 4, j, t["acik"], 2)
    for i in range(8):
        s.p("govde", "on", i, 11, t["acik"], 2)
    s.p("govde", "on", 2, 4, t["parilti"], 1)
    s.p("govde", "on", 5, 4, t["parilti"], 1)
    for k in ("sag_bacak", "sol_bacak"):
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(0, 6):
                s.satir(k, yz, j, t["ana"])
    return s.im


def kusatma(t):
    s = Skin(303)
    govde_iskelet(s, t, METAL_K, METAL_K, METAL_K, KOMUR)
    for yz in ("ust", "sag", "sol", "arka", "on"):
        s.yuz("kafa", yz, METAL_K)
    # büyük gözlük
    for i in (1, 2, 5, 6):
        s.p("kafa", "on", i, 3, METAL_A, 2)
        s.p("kafa", "on", i, 4, t["parilti"], 1)
    s.satir("kafa", "on", 6, METAL, 1, 7)
    s.parca("sapka", None, yuzler=("on",))
    s.yuz("sapka", "ust", t["ana"])
    for yz in ("sag", "sol", "arka"):
        s.satir("sapka", yz, 0, t["ana"])
        s.satir("sapka", yz, 1, t["koyu"])
    # ağır zırh: perçinli plakalar ve takım şeritleri
    for j in range(12):
        s.satir("govde", "on", j, METAL if j % 4 else METAL_A, 0, 8)
    for j in (2, 6, 10):
        s.satir("govde", "on", j, t["ana"], 1, 7)
    for i in (1, 6):
        for j in (0, 4, 8):
            s.p("govde", "on", i, j, METAL_A, 1)
    s.yuz("govde", "arka", METAL)
    s.satir("govde", "arka", 3, t["ana"])
    for k in ("sag_kol", "sol_kol", "sag_bacak", "sol_bacak"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 2, t["ana"])
            s.satir(k, yz, 5, METAL)
    return s.im


def super_(t):
    s = Skin(404)
    govde_iskelet(s, t, KOMUR, KOMUR, KOMUR, KOMUR)
    for yz in ("ust", "sag", "sol", "arka", "on"):
        s.yuz("kafa", yz, KOMUR)
    vizor(s, t, 4, genis=True)
    s.satir("kafa", "on", 5, t["ana"], 1, 7)
    # boynuzlu tepelik (şapka katmanı)
    s.yuz("sapka", "ust", t["ana"])
    for yz in ("sag", "sol"):
        s.sutun("sapka", yz, 3, t["acik"], 0, 3)
        s.sutun("sapka", yz, 4, t["acik"], 0, 2)
    # göğüste parlayan çekirdek, takım renkli plakalar
    for j in range(12):
        s.satir("govde", "on", j, t["koyu"] if j % 3 else t["ana"], 0, 8)
    for j in range(3, 7):
        for i in range(2, 6):
            s.p("govde", "on", i, j, t["parilti"] if 3 < j < 6 and 2 < i < 5 else t["acik"], 1)
    for k in ("sag_kol", "sol_kol"):
        s.yuz(k, "ust", t["ana"])
        for yz in ("sag", "on", "sol", "arka"):
            for j in range(0, 3):
                s.satir(k, yz, j, t["ana"] if j < 2 else t["acik"])
            s.satir(k, yz, 6, t["acik"])
    for k in ("sag_bacak", "sol_bacak"):
        for yz in ("sag", "on", "sol", "arka"):
            s.satir(k, yz, 3, t["ana"])
    return s.im


def main():
    os.makedirs(KLASOR, exist_ok=True)
    cizimler = {"yakin": yakin, "buyucu": buyucu, "kusatma": kusatma, "super": super_}
    hepsi = []
    for takim, t in TAKIMLAR.items():
        for tur, f in cizimler.items():
            im = f(t)
            im.save(os.path.join(KLASOR, takim + "_" + tur + ".png"))
            hepsi.append(im)
    on = Image.new("RGBA", (4 * 136, 2 * 136), (40, 40, 48, 255))
    for i, im in enumerate(hepsi):
        on.alpha_composite(im.resize((128, 128), Image.NEAREST), ((i % 4) * 136 + 4, (i // 4) * 136 + 4))
    yol = os.path.join(os.path.dirname(__file__), "minyon_onizleme.png")
    on.save(yol)
    print("tamam:", yol)


if __name__ == "__main__":
    main()

"""
İstatistik kutusu ikonları (Ar-Ge 17 A1): alt paneldeki istatistik kutusunun 8 küçük ikonu, 9x9 özgün piksel sanat
(LoL'ün sırası: saldırı gücü, yetenek gücü, zırh, büyü direnci, saldırı hızı, yetenek hızı, kritik şansı, hareket hızı;
Riot görseli değil, kendi çizimimiz).

Çalıştır: python araclar/istatistik_ikonlari.py
Çıktı: src/main/resources/assets/sampiyonlar/textures/gui/istatistik.png (72x9 şerit; sıra client/IstatistikHud ile aynı)
       araclar/istatistik_onizleme.png (8 kat büyük önizleme)
"""
import os
from PIL import Image

KOK = os.path.join(os.path.dirname(__file__), "..")
CIKTI = os.path.join(KOK, "src", "main", "resources", "assets", "sampiyonlar", "textures", "gui", "istatistik.png")
ONIZLEME = os.path.join(os.path.dirname(__file__), "istatistik_onizleme.png")
B = 9

# Palet: harf -> RGBA ("." saydam)
P = {
    ".": (0, 0, 0, 0),
    "k": (16, 16, 24, 255),      # koyu kontur
    "c": (232, 236, 242, 255),   # çelik açık
    "C": (140, 152, 172, 255),   # çelik koyu
    "t": (226, 140, 60, 255),    # turuncu (saldırı)
    "T": (150, 80, 30, 255),     # koyu turuncu / sap
    "m": (188, 120, 255, 255),   # mor (yetenek gücü)
    "M": (110, 60, 190, 255),    # koyu mor
    "p": (255, 220, 255, 255),   # pembe-beyaz parıltı
    "z": (226, 170, 80, 255),    # zırh altın
    "Z": (140, 96, 40, 255),     # zırh koyu
    "b": (110, 170, 255, 255),   # büyü direnci mavi
    "B": (50, 90, 190, 255),     # koyu mavi
    "s": (250, 214, 90, 255),    # sarı (saldırı hızı)
    "S": (170, 130, 30, 255),    # koyu sarı
    "y": (150, 230, 255, 255),   # buz mavisi (yetenek hızı)
    "Y": (60, 140, 190, 255),    # koyu buz
    "r": (255, 90, 60, 255),     # kırmızı (kritik)
    "R": (160, 30, 20, 255),     # koyu kırmızı
    "o": (255, 200, 120, 255),   # kritik orta
    "h": (220, 210, 180, 255),   # çizme açık
    "H": (130, 110, 80, 255),    # çizme koyu
    "w": (255, 255, 255, 255),   # beyaz
}

# Sıra client/IstatistikHud.IKON ile aynı
IKONLAR = {
    # Saldırı gücü: çapraz kılıç (çelik ağız, turuncu sap)
    "saldiri_gucu": [
        ".......cc",
        "......ccC",
        ".....ccC.",
        "....ccC..",
        ".t.ccC...",
        "..tcC....",
        "..Tt.....",
        ".T..t....",
        "T........",
    ],
    # Yetenek gücü: mor alev / büyü kıvılcımı
    "yetenek_gucu": [
        "....p....",
        "...mm....",
        "...mpm...",
        "..mmpm.m.",
        ".mMmpmmm.",
        ".mMpppmM.",
        ".MmpppmM.",
        "..MmmmM..",
        "...MMM...",
    ],
    # Zırh: altın kalkan
    "zirh": [
        ".ZZZZZZZ.",
        "ZzzzzzzzZ",
        "ZzZzzzZzZ",
        "ZzzZzZzzZ",
        "ZzzzZzzzZ",
        ".ZzzZzzZ.",
        ".ZzzzzzZ.",
        "..ZzzzZ..",
        "...ZZZ...",
    ],
    # Büyü direnci: mavi kalkan, ortasında yıldız
    "buyu_direnci": [
        ".BBBBBBB.",
        "BbbbbbbbB",
        "BbbbwbbbB",
        "BbbwwwbbB",
        "BbbbwbbbB",
        ".BbbbbbB.",
        ".BbbbbbB.",
        "..BbbbB..",
        "...BBB...",
    ],
    # Saldırı hızı: sarı çift ok (hız)
    "saldiri_hizi": [
        ".........",
        "ss...ss..",
        ".ss...ss.",
        "..ss...ss",
        "...SS...S",
        "..ss...ss",
        ".ss...ss.",
        "ss...ss..",
        ".........",
    ],
    # Yetenek hızı: kum saati
    "yetenek_hizi": [
        "YYYYYYYYY",
        ".YyyyyyY.",
        "..YyyyY..",
        "...YyY...",
        "....Y....",
        "...Y.Y...",
        "..YyyyY..",
        ".YyyyyyY.",
        "YYYYYYYYY",
    ],
    # Kritik şansı: kırmızı patlama yıldızı
    "kritik": [
        "....r....",
        ".r..r..r.",
        "..rror...",
        "..rowor..",
        "rrowwwor.",
        "..rowor..",
        "..rrorr..",
        ".r..r..r.",
        "....r....",
    ],
    # Hareket hızı: çizme
    "hareket_hizi": [
        "...HHHH..",
        "...Hhhh..",
        "...Hhhh..",
        "...Hhhh..",
        "...HhhhH.",
        "..HhhhhhH",
        ".Hhhhhhhh",
        "HhhhhhhhH",
        "HHHHHHHHH",
    ],
}


def ciz(desen):
    im = Image.new("RGBA", (B, B), (0, 0, 0, 0))
    for y, satir in enumerate(desen):
        assert len(satir) == B and len(desen) == B, (desen, y, satir)
        for x, h in enumerate(satir):
            im.putpixel((x, y), P[h])
    return im


def main():
    serit = Image.new("RGBA", (B * len(IKONLAR), B), (0, 0, 0, 0))
    for i, desen in enumerate(IKONLAR.values()):
        serit.paste(ciz(desen), (i * B, 0))
    os.makedirs(os.path.dirname(CIKTI), exist_ok=True)
    serit.save(CIKTI)
    olcek = 8
    on = Image.new("RGBA", (serit.width * olcek + (len(IKONLAR) + 1) * 8, B * olcek + 16), (24, 30, 38, 255))
    for i in range(len(IKONLAR)):
        parca = serit.crop((i * B, 0, (i + 1) * B, B)).resize((B * olcek, B * olcek), Image.NEAREST)
        on.paste(parca, (8 + i * (B * olcek + 8), 8), parca)
    on.save(ONIZLEME)
    print("yazildi:", os.path.relpath(CIKTI, KOK), "+", os.path.relpath(ONIZLEME, KOK))


if __name__ == "__main__":
    main()

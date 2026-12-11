"""
Icerik setinin hazir haritasini (lol: indirilen haritalar/sr) moda gomulecek tek bir pakete cevirir.

  python araclar/harita_paketle.py --icerik=lol
  python araclar/harita_paketle.py --harita=aram       ek harita (Ar-Ge 26): harita_aram.json -> aram.bin + maske_aram.bin

Girdi klasoru, paket alani ve cikti adi setin harita tanimindan (icerik/<set>/main/resources/data/sampiyonlar/vadi_haritasi/
harita.json -> "arac", "paket"). lol ciktisi: icerik/lol/.../vadi_haritasi/sr.bin (gitignore'da; harita ucuncu kisinin eseri).
Bicim: "SRV1", int sayi, sonra her parca icin: int cx, int cz, byte sikistirma (region dosyasindaki gibi: 1 gzip,
2 zlib), int uzunluk, veri (NBT, 1.16.1 bicimi; oyun okurken DataFixer ile 26.3'e cevirir).

Harita: "Re League of Legend Summoner's Rift" (Planet Minecraft). Yapimcinin izinleri icin README / docs/YAYIN.md.
"""
import os
import struct

import parcalar as P

KOK = os.path.join(os.path.dirname(__file__), "..")
TANIM = P.harita_tanimi()
REGION = os.path.join(KOK, TANIM["arac"]["kaynakKlasor"], "region")
CIKTI = str(P.HARITA_KLASORU / TANIM["paket"])

# Oyun alani (SR: x -75..250, z -93..232, ureticinin minimap siniri); kenarda PAY parca pay
X0, Z0, X1, Z1 = TANIM["arac"]["paketAlani"]
PAY = TANIM["arac"]["paketPayi"]
CX0, CZ0 = (X0 >> 4) - PAY, (Z0 >> 4) - PAY
CX1, CZ1 = (X1 >> 4) + PAY, (Z1 >> 4) + PAY


def parcalar():
    for cx in range(CX0, CX1 + 1):
        for cz in range(CZ0, CZ1 + 1):
            rx, rz = cx >> 5, cz >> 5
            yol = os.path.join(REGION, f"r.{rx}.{rz}.mca")
            if not os.path.exists(yol):
                continue
            with open(yol, "rb") as f:
                i = (cx & 31) + (cz & 31) * 32
                f.seek(i * 4)
                yer = struct.unpack(">I", f.read(4))[0]
                ofs, sektor = yer >> 8, yer & 0xFF
                if ofs == 0 or sektor == 0:
                    continue
                f.seek(ofs * 4096)
                uzunluk = struct.unpack(">I", f.read(4))[0]
                sik = f.read(1)[0]
                veri = f.read(uzunluk - 1)
                if sik & 0x80:  # harici .mcc dosyasi (cok buyuk parca) - bu haritada yok
                    raise SystemExit(f"harici parca desteklenmiyor: {cx},{cz}")
                yield cx, cz, sik, veri


def main():
    # --kaynak <dunya klasoru> --cikti <paket>: setin paketine dokunmadan baska bir kurulumu paketle (Ar-Ge 21 harita sanati);
    # bu durumda Vadi maskesi uretilmez
    global REGION, CIKTI
    import sys
    arg = sys.argv[1:]
    ayri = "--cikti" in arg
    if "--kaynak" in arg:
        REGION = os.path.join(arg[arg.index("--kaynak") + 1], "region")
    if ayri:
        CIKTI = arg[arg.index("--cikti") + 1]
    liste = list(parcalar())
    os.makedirs(os.path.dirname(CIKTI), exist_ok=True)
    with open(CIKTI, "wb") as f:
        f.write(b"SRV1")
        f.write(struct.pack(">i", len(liste)))
        for cx, cz, sik, veri in liste:
            f.write(struct.pack(">iibi", cx, cz, sik, len(veri)))
            f.write(veri)
    print(f"{len(liste)} parca, alan {CX0}..{CX1} x {CZ0}..{CZ1}, {os.path.getsize(CIKTI) / 1e6:.1f} MB -> {CIKTI}")
    # Vadi maskesi (gercek dunyaya kurulumda insa edilen sutunlar) paketten uretilir: paket degisince o da guncellenir
    if not ayri:
        import vadi_maskesi
        vadi_maskesi.main()


if __name__ == "__main__":
    main()

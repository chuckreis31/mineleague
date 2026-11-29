"""Paralel istemci testi: testleri önceki sürelerine göre N parçaya böler, her parçayı kendi klasöründe aynı anda koşar.

Kullanım:
  python araclar/paralel_test.py @hizli            (varsayılan 3 parça; seçim -Ptest ile aynı: @orta, @gece, ad listesi, -Ad)
  python araclar/paralel_test.py @orta --parca 2
  python araclar/paralel_test.py "@gece,-BotTest" --xmx 4G

Ne yapar:
  1. gradlew testKomutu: derler, oyunu başlatma komutunu build/test-komutu.json'a yazar (runClientGameTest'in aynısı).
  2. Seçimi TumTestler gibi çözer (@Katman notlarından), testleri araclar/test_sureleri.txt'teki sürelere göre
     parçalara dağıtır (en uzun önce, en boş parçaya). Bilinmeyen test 60 sn sayılır.
  3. Her parça build/run/parca-<i> klasöründe ayrı bir Minecraft olarak başlar (-Dsampiyonlar.test=<o parçanın adları>).
     Ekran görüntüleri ve günlük o klasörde: screenshots/, kosu.log, test-ozeti.txt.
  4. Paralel yükte düşen testler sonda bir kez tek başına koşar: geçerse KARARSIZ (hata sayılmaz), yine düşerse DÜŞTÜ.
  5. Bitince özetleri birleştirir: build/run/clientGameTest/test-ozeti.txt (tek koşudaki yerle aynı) ve süreleri günceller.
     KARARSIZ/DÜŞTÜ sonuçlar araclar/kararsiz_testler.txt'e eklenir (geçmiş; --kararsizlar sayar).
Başlamadan makine geneli test kilidini alır (araclar/test_kilidi.py; gradlew runClientGameTest de alır): başka bir
worktree/oturum test koşuyorsa bitene dek bekler ve kimin tuttuğunu yazar.

Neden 3 parça: 6 çekirdekte her Minecraft (istemci + içindeki sunucu) ~2 çekirdek ister; 4 ve üstünde zamanlamaya duyarlı
testler (Rüzgar Kılıcı EQ, bot ölçümleri) yük yüzünden kararsızlaşır. Ayrılmış sunucu açan testlerin portları farklı
(25591-25599; doluysa TestTabani.port boş bir port seçer), aynı anda koşabilirler.
"""
import argparse
import atexit
import json
import os
import pathlib
import re
import shutil
import subprocess
import sys
import time

KOK = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(KOK / "araclar"))
from test_katalogu import katalog  # noqa: E402
import test_kilidi  # noqa: E402
import parcalar  # noqa: E402,F401  (--icerik=lol: SAMPIYONLAR_ICERIK ortam değişkenine yazar)

ETIKET = {"KARARSIZ": "kararsız", "GEÇTİ": "geçti", "DÜŞTÜ": "düştü", "ATLANDI": "atlandı", "ATLANDI!": "atlandı (hata)", "KOŞMADI": "koşmadı"}
SURELER = KOK / "araclar" / "test_sureleri.txt"
KATMANLAR = ["HIZLI", "ORTA", "GECE", "ELLE", "DENEME"]
OZET_SATIRI = re.compile(r"^(GEÇTİ|DÜŞTÜ|ATLANDI!?|KOŞMADI)\s+(\S+)\s+(\S+)\s+(\S+)\s+(\d+:\d\d)\s*(.*)$")


def katmanda(testin, istenen):
    if istenen == "HIZLI":
        return testin == "HIZLI"
    if istenen == "ORTA":
        return testin in ("HIZLI", "ORTA")
    if istenen == "GECE":
        return testin not in ("ELLE", "DENEME")
    return testin == istenen


def sec(secim):
    """TumTestler.sec ile aynı kural (sıra: katman, sonra ad)."""
    testler = {ad: katman for ad, katman, _ in katalog()}
    sirali = sorted(testler, key=lambda a: (KATMANLAR.index(testler[a]), a))
    sonuc, cikar, bilinmeyen = [], set(), []
    for parca in (secim or "@gece").split(","):
        p = parca.strip()
        if not p:
            continue
        eksi = p.startswith("-")
        if eksi:
            p = p[1:].strip()
        if p.startswith("@"):
            k = p[1:].upper()
            if k == "HEPSI":
                k = "GECE"
            if k not in KATMANLAR:
                bilinmeyen.append(p)
                continue
            bunlar = [a for a in sirali if katmanda(testler[a], k)]
        else:
            ad = p if p in testler else p + "Test"
            if ad not in testler:
                bilinmeyen.append(p)
                continue
            bunlar = [ad]
        if eksi:
            cikar.update(bunlar)
        else:
            sonuc += [a for a in bunlar if a not in sonuc]
    if bilinmeyen:
        sys.exit(f"Bilinmeyen test/katman: {bilinmeyen}")
    return [a for a in sonuc if a not in cikar]


def sureleri_oku():
    s = {}
    if SURELER.exists():
        for satir in SURELER.read_text(encoding="utf-8").splitlines():
            p = satir.split()
            if len(p) == 2 and not satir.startswith("#"):
                s[p[0]] = int(p[1])
    return s


def sureleri_yaz(sureler):
    satirlar = ["# Test süreleri (sn, son koşu): araclar/paralel_test.py parçaları buna göre böler, her koşudan sonra günceller."]
    satirlar += [f"{ad} {sn}" for ad, sn in sorted(sureler.items())]
    SURELER.write_text("\n".join(satirlar) + "\n", encoding="utf-8")


def bol(testler, sureler, n):
    """En uzun önce, o an en az yüklü parçaya (LPT); parça içinde seçim sırası korunur."""
    parcalar = [[] for _ in range(n)]
    yuk = [0] * n
    for ad in sorted(testler, key=lambda a: -sureler.get(a, 60)):
        i = yuk.index(min(yuk))
        parcalar[i].append(ad)
        yuk[i] += sureler.get(ad, 60)
    sira = {a: i for i, a in enumerate(testler)}
    return [sorted(p, key=sira.get) for p in parcalar if p], [y for y in yuk if y]


def sn_yazi(sn):
    return f"{sn // 60}:{sn % 60:02d}"


KARARSIZLAR = KOK / "araclar" / "kararsiz_testler.txt"


def kararsiz_yaz(secim, satirlar):
    """KARARSIZ ve DÜŞTÜ sonuçlarını araclar/kararsiz_testler.txt'e ekler (geçmiş; merge=union). Satır (sekmeyle):
    tarih, durum, test, seçim, not. @return kararsiz_say()"""
    yeni = [f"{time.strftime('%Y-%m-%d %H:%M')}\t{durum}\t{ad}\t{secim}\t{re.sub(r'\s+', ' ', not_).strip()[:200]}"
            for durum, ad, not_ in satirlar]
    if yeni:
        bas = "" if KARARSIZLAR.exists() else (
            "# Paralel testte KARARSIZ (yükte düştü, tek başına geçti) ve DÜŞTÜ sonuçlarının geçmişi; araclar/paralel_test.py\n"
            "# yazar (merge=union). Sütunlar (sekme): tarih, durum, test, seçim, not. Sayım: paralel_test.py --kararsizlar\n")
        with open(KARARSIZLAR, "a", encoding="utf-8", newline="\n") as f:
            f.write(bas + "\n".join(yeni) + "\n")
    return kararsiz_say()


def kararsiz_say():
    """test → (KARARSIZ sayısı, DÜŞTÜ sayısı, son tarih)"""
    say = {}
    if KARARSIZLAR.exists():
        for satir in KARARSIZLAR.read_text(encoding="utf-8").splitlines():
            p = satir.split("\t")
            if len(p) >= 3 and not satir.startswith("#"):
                k, d, son = say.get(p[2], (0, 0, ""))
                say[p[2]] = (k + (p[1] == "KARARSIZ"), d + (p[1] == "DÜŞTÜ"), max(son, p[0]))
    return say


def main():
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("secim", nargs="?", default="@gece")
    ap.add_argument("--parca", type=int, default=3)
    ap.add_argument("--xmx", default="4G", help="parça başına en çok bellek (varsayılan 4G)")
    ap.add_argument("--tekrar-yok", action="store_true", help="düşenleri tek başına yeniden koşma")
    ap.add_argument("--derleme-yok", action="store_true", help="testKomutu'nu atla (az önce derlendiyse)")
    ap.add_argument("--kararsizlar", action="store_true", help="araclar/kararsiz_testler.txt sayımını yaz ve çık")
    a = ap.parse_args()
    if a.kararsizlar:
        for ad, (k, d, son) in sorted(kararsiz_say().items(), key=lambda x: -(x[1][0] + x[1][1])):
            print(f"{ad:<24} {k:>3} kararsız {d:>3} düştü  (son {son})")
        return
    testler = sec(a.secim)
    if not testler:
        sys.exit("Seçimde test yok.")
    # Makine geneli kilit (F7, yuvalı): parça başına bir yuva, makinede toplam en çok test_kilidi.yuva_sayisi() Minecraft;
    # doluysa bekler (gradlew runClientGameTest de bir yuva alır). Eski worktree başına kilit iki koşunun aynı
    # build/run/parca-N'yi silmesini önlüyordu; bu onu da kapsar.
    n_parca = max(1, min(a.parca, len(testler), test_kilidi.yuva_sayisi()))
    test_kilidi.al(KOK, a.secim, adet=n_parca)
    atexit.register(test_kilidi.birak)

    sureler = sureleri_oku()
    parcalar, yukler = bol(testler, sureler, n_parca)
    print(f"{len(testler)} test, {len(parcalar)} parça (tahmini süre {sn_yazi(max(yukler))}):")
    for i, (p, y) in enumerate(zip(parcalar, yukler), 1):
        print(f"  parça {i} (~{sn_yazi(y)}): {', '.join(p)}")

    if not a.derleme_yok:
        print("Derleniyor (gradlew testKomutu)...", flush=True)
        r = subprocess.run([str(KOK / "gradlew.bat"), "testKomutu", "-q", "--console=plain", "--no-configuration-cache",
                            "-Picerik=" + os.environ.get("SAMPIYONLAR_ICERIK", "lol")], cwd=KOK)
        if r.returncode != 0:
            sys.exit("Derleme başarısız.")
    komut = json.loads((KOK / "build/test-komutu.json").read_text(encoding="utf-8"))
    eula = KOK / "build/run/clientGameTest/eula.txt"

    def baslat(i, p):
        klasor = KOK / "build/run" / f"parca-{i}"
        if klasor.exists():
            shutil.rmtree(klasor, ignore_errors=True)
        klasor.mkdir(parents=True, exist_ok=True)
        (klasor / "eula.txt").write_text(eula.read_text() if eula.exists() else "eula=true\n")
        arg = [komut["java"], f"-Xmx{a.xmx}", *komut["jvm"], "-Dsampiyonlar.test=" + ",".join(p), komut["ana"], *komut["args"]]
        log = open(klasor / "kosu.log", "w", encoding="utf-8", errors="replace")
        # Her parça kendi süreç grubunda, konsolsuz: ortak konsola gelen kapatma sinyali (Ctrl+C/kapanış) bir Minecraft'ı
        # açılırken "Stopping!" ile kapatıyordu (parçalardan biri hiç test koşmadan çıkıyordu)
        bayrak = (subprocess.CREATE_NEW_PROCESS_GROUP | subprocess.CREATE_NO_WINDOW) if sys.platform == "win32" else 0
        proc = subprocess.Popen(arg, cwd=klasor, stdout=log, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL,
                                creationflags=bayrak)
        print(f"parça {i} başladı → {klasor.relative_to(KOK)}", flush=True)
        return [i, klasor, proc, log, p]

    surecler = []
    basla = time.time()
    for i, p in enumerate(parcalar, 1):
        surecler.append(baslat(i, p))
        time.sleep(8)  # açılışlar üst üste binmesin (en ağır an)

    def bekle(surecler):
        yeniden = set()
        bekleyen = list(surecler)
        while bekleyen:
            time.sleep(2)
            for s in list(bekleyen):
                i, klasor, proc, log, p = s
                if proc.poll() is None:
                    continue
                log.close()
                bekleyen.remove(s)
                print(f"parça {i} bitti (çıkış {proc.returncode}, {sn_yazi(int(time.time() - basla))})", flush=True)
                if not (klasor / "test-ozeti.txt").exists() and i not in yeniden:  # hiç test koşmadan kapandı
                    yeniden.add(i)
                    print(f"parça {i} test koşmadan kapandı, yeniden başlıyor", flush=True)
                    yeni = baslat(i, p)
                    surecler[surecler.index(s)] = yeni
                    bekleyen.append(yeni)

    def sonuclar(surecler):
        """ad → (durum, satır); özetsiz parçanın testleri yok sayılır (sonra KOŞMADI)."""
        r = {}
        for i, klasor, _, _, _ in surecler:
            ozet = klasor / "test-ozeti.txt"
            if not ozet.exists():
                continue
            for s in ozet.read_text(encoding="utf-8").splitlines():
                m = OZET_SATIRI.match(s)
                if m:
                    r[m.group(2)] = (m.group(1), s.rstrip() + f"  [p{i}]", m.group(5))
        return r

    bekle(surecler)
    sonuc = sonuclar(surecler)
    for ad, (durum, _, sure) in sonuc.items():
        if durum in ("GEÇTİ", "DÜŞTÜ"):
            dk, sn = sure.split(":")
            sureler[ad] = int(dk) * 60 + int(sn)

    # Yük altında düşenler bir kez tek başına: geçerse KARARSIZ (zamanlamaya duyarlı), yine düşerse gerçek hata
    dusen = [ad for ad in testler if ad in sonuc and sonuc[ad][0] == "DÜŞTÜ"]
    if dusen and not a.tekrar_yok:
        print(f"Tek başına yeniden: {', '.join(dusen)}", flush=True)
        tekrar = [baslat("tekrar", dusen)]
        bekle(tekrar)
        ikinci = sonuclar(tekrar)
        for ad in dusen:
            if ad in ikinci and ikinci[ad][0] == "GEÇTİ":
                not_ = re.sub(r"\s+", " ", sonuc[ad][1][sonuc[ad][1].index(sonuc[ad][2]) + len(sonuc[ad][2]):]).strip()
                satir = ikinci[ad][1].replace("GEÇTİ    ", "KARARSIZ ", 1).rstrip()
                sonuc[ad] = ("KARARSIZ", f"{satir}  (paralelde düştü: {not_[:160]})", ikinci[ad][2])
            elif ad in ikinci:
                sonuc[ad] = (ikinci[ad][0], ikinci[ad][1] + "  (tek başına da düştü)", ikinci[ad][2])

    satirlar, sayac = [], {}
    for ad in testler:
        if ad in sonuc:
            durum, satir, _ = sonuc[ad]
        else:
            durum, satir = "KOŞMADI", f"{'KOŞMADI':<9} {ad:<22} (parçası açılmadı: build/run/parca-<n>/kosu.log)"
        satirlar.append(satir)
        sayac[durum] = sayac.get(durum, 0) + 1
    toplam = sn_yazi(int(time.time() - basla))
    gecmis = kararsiz_yaz(a.secim, [(sonuc[ad][0], ad, " ".join(sonuc[ad][1].split()[2:])) for ad in testler
                                     if ad in sonuc and sonuc[ad][0] in ("KARARSIZ", "DÜŞTÜ")])
    gecmis_satir = [f"  geçmiş: {ad} {gecmis[ad][0]} kez kararsız, {gecmis[ad][1]} kez düştü (araclar/kararsiz_testler.txt)"
                    for ad in testler if ad in gecmis and sonuc.get(ad, ("",))[0] in ("KARARSIZ", "DÜŞTÜ")]
    baslik = (f"Test özeti (paralel, {len(parcalar)} parça) — {time.strftime('%Y-%m-%d %H:%M')}, seçim: {a.secim}, "
              f"{len(sonuc)}/{len(testler)} test, {toplam}")
    metin = "\n".join([baslik, f"{'DURUM':<9} {'TEST':<22} {'KATMAN':<7} {'ÖLÇÜM +/-':>10} {'SÜRE':>7}  NOT", *satirlar,
                       "Toplam: " + ", ".join(f"{v} {ETIKET.get(k, k)}" for k, v in sayac.items()),
                       "KARARSIZ = paralel yükte düştü, tek başına geçti (zamanlamaya duyarlı; hata sayılmaz).",
                       *gecmis_satir,
                       "Parça klasörleri (ekran görüntüleri, kosu.log): build/run/parca-<n>, parca-tekrar"]) + "\n"
    hedef = KOK / "build/run/clientGameTest"
    hedef.mkdir(parents=True, exist_ok=True)
    (hedef / "test-ozeti.txt").write_text(metin, encoding="utf-8")
    sureleri_yaz(sureler)
    print(metin)
    kirmizi = sum(v for k, v in sayac.items() if k not in ("GEÇTİ", "ATLANDI", "KARARSIZ"))
    sys.exit(1 if kirmizi else 0)


if __name__ == "__main__":
    main()

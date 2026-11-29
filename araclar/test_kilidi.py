"""Makine geneli test kilidi (Ar-Ge 15 F7; 22 Kasım 2026: 3 yuva): bilgisayarda aynı anda en çok YUVA_SAYISI Minecraft.

Her worktree'nin kendi kilidi vardı; iki oturum aynı anda 3'er Minecraft açınca (6 pencere) yük altında testler düşüyordu
("paralelde düştü, tek başına geçti"). Önce tek koşuya indirildi (paralel oturumlar sıraya girip yavaşladı); şimdi
yuva_sayisi() (varsayılan 3, SAMPIYONLAR_TEST_YUVA ortam değişkeniyle değişir) yuva var: `gradlew runClientGameTest`
(build.gradle → TestKilidi) boş bir yuva alır (tek Minecraft), `araclar/paralel_test.py` parça sayısı kadar yuvayı sırayla
(0, 1, 2...) alır. Sıralı alım kilitlenmeyi önler (iki paralel koşu 0. yuvada sıraya girer); toplam pencere sınırı aşmaz.

Kilit dosyası kullanıcı klasöründe (~/.sampiyonlar/test.kilit; SAMPIYONLAR_TEST_KILIDI ile değişir). Yuva i = dosyada
KILIT_YERI + i baytının işletim sistemi kilidi (Windows LockFileEx): süreç ölünce (Ctrl+C, çökme) kendiliğinden düşer,
bayat kilit kalmaz. 0. yuva eski tek kilidin yeri: henüz güncellenmemiş worktree'lerdeki koşular 0. yuvayı tutar, uyum
bozulmaz. Bilgi (pid, klasör, komut, saat) yuva başına `test.kilit.<i>.json`; 0. yuva eski okuyucular için kilit dosyasına
da yazar. Kilitsiz bir yuvanın bilgisi eskidir, yok sayılır.

    python araclar/test_kilidi.py        yuvaları kim tutuyor ("boş" ya da bilgi)
"""
import json
import os
import pathlib
import sys
import time

# Java tarafı (build.gradle TestKilidi) aynı yerleri kilitler: ikisi de değişirse birlikte
KILIT_YERI = 1 << 30


def yuva_sayisi():
    try:
        return max(1, int(os.environ.get("SAMPIYONLAR_TEST_YUVA", "3")))
    except ValueError:
        return 3


def kilit_dosyasi():
    yol = os.environ.get("SAMPIYONLAR_TEST_KILIDI")
    return pathlib.Path(yol) if yol else pathlib.Path.home() / ".sampiyonlar" / "test.kilit"


def bilgi_dosyasi(yuva):
    k = kilit_dosyasi()
    return k.with_name(f"{k.name}.{yuva}.json")


def _dene(fd, yuva=0):
    """Yuvayı almayı bir kez dener (beklemeden). @return alındı mı"""
    os.lseek(fd, KILIT_YERI + yuva, os.SEEK_SET)
    try:
        if sys.platform == "win32":
            import msvcrt
            msvcrt.locking(fd, msvcrt.LK_NBLCK, 1)
        else:
            import fcntl
            fcntl.lockf(fd, fcntl.LOCK_EX | fcntl.LOCK_NB, 1, KILIT_YERI + yuva)
        return True
    except OSError:
        return False


def _bilgi_oku(yuva):
    adaylar = [bilgi_dosyasi(yuva)] + ([kilit_dosyasi()] if yuva == 0 else [])  # 0: eski sürüm bilgisi kilit dosyasında
    for p in adaylar:
        try:
            t = p.read_text(encoding="utf-8")
            if t.strip():
                return json.loads(t)
        except (OSError, ValueError):
            continue
    return {"?": "bilgi yok"}


def tutanlar():
    """Yuva → tutanın bilgisi (dict) ya da None (boş)."""
    yol = kilit_dosyasi()
    if not yol.exists():
        return {i: None for i in range(yuva_sayisi())}
    sonuc = {}
    for i in range(yuva_sayisi()):
        fd = os.open(yol, os.O_RDWR | os.O_CREAT)
        try:
            sonuc[i] = None if _dene(fd, i) else _bilgi_oku(i)
        finally:
            os.close(fd)  # aldıysak bırakılır
    return sonuc


def tutan():
    """Geriye uyum: ilk dolu yuvanın bilgisi ya da None (hepsi boş)."""
    for b in tutanlar().values():
        if b:
            return b
    return None


def yazi(bilgi):
    if not bilgi:
        return "boş"
    if "?" in bilgi:
        return f"bilgi okunamadı ({bilgi['?']})"
    return (f"pid {bilgi.get('pid')}, {bilgi.get('arac', '?')}, {bilgi.get('baslangic', '?')} başladı, "
            f"klasör {bilgi.get('klasor', '?')}" + (f", {bilgi['secim']}" if bilgi.get("secim") else ""))


_TUTULAN = []  # (fd, yuva): süreç boyunca açık kalır (kapanırsa yuva düşer)


def _yaz(fd, yuva, bilgi):
    veri = json.dumps(bilgi, ensure_ascii=False)
    try:
        bilgi_dosyasi(yuva).write_text(veri, encoding="utf-8")
    except OSError:
        pass
    if yuva == 0:  # eski sürüm okuyucuları (tek kilit) için
        os.lseek(fd, 0, os.SEEK_SET)
        os.ftruncate(fd, 0)
        os.write(fd, veri.encode("utf-8"))


def _birak_bir(fd, yuva):
    try:
        bilgi_dosyasi(yuva).write_text("", encoding="utf-8")
        if yuva == 0:
            os.lseek(fd, 0, os.SEEK_SET)
            os.ftruncate(fd, 0)
    except OSError:
        pass
    os.close(fd)


def al(klasor, secim="", arac="paralel_test.py", bekle=True, yazdir=print, adet=1):
    """adet yuva alır: adet == 1 ise ilk boş yuva, fazlaysa 0..adet-1 sırayla (kilitlenme olmasın). Doluysa bekler (her 2
    dakikada bir kimin tuttuğunu yazar). @return True; bekle=False ve yer yoksa False (alınanlar bırakılır)"""
    yol = kilit_dosyasi()
    yol.parent.mkdir(parents=True, exist_ok=True)
    n = yuva_sayisi()
    adet = max(1, min(adet, n))
    bilgi = {"pid": os.getpid(), "arac": arac, "klasor": str(klasor), "secim": secim,
             "baslangic": time.strftime("%Y-%m-%d %H:%M:%S")}
    basla = time.time()
    son_yazi = -1e9
    alinan = []
    while len(alinan) < adet:
        adaylar = [len(alinan)] if adet > 1 else range(n)
        tuttu = False
        for y in adaylar:
            fd = os.open(yol, os.O_RDWR | os.O_CREAT)
            if _dene(fd, y):
                _yaz(fd, y, bilgi)
                alinan.append((fd, y))
                tuttu = True
                break
            os.close(fd)
        if tuttu:
            continue
        if not bekle:
            for fd, y in alinan:
                _birak_bir(fd, y)
            return False
        if time.time() - son_yazi >= 120:
            dolu = "; ".join(f"yuva {i}: {yazi(b)}" for i, b in tutanlar().items() if b)
            gecen = int(time.time() - basla)
            yazdir(f"Test kilidi dolu ({len(alinan)}/{adet} yuva alındı; {dolu}). Bekleniyor ({gecen // 60} dk)...")
            son_yazi = time.time()
        time.sleep(5)
    if time.time() - basla > 5:
        yazdir(f"Test kilidi alındı: {adet} yuva ({int(time.time() - basla) // 60} dk beklendi).")
    _TUTULAN.extend(alinan)
    return True


def birak():
    while _TUTULAN:
        fd, yuva = _TUTULAN.pop()
        _birak_bir(fd, yuva)


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    print(f"{kilit_dosyasi()} ({yuva_sayisi()} yuva):")
    for i, b in tutanlar().items():
        print(f"  yuva {i}: {yazi(b)}")

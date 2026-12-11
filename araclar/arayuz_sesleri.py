"""
Arayüz sesleri (Ar-Ge 25 P2): dükkân, altın, seviye, yetenek, ping, kule uyarısı, menzil dışı.

Her ses bu betikte matematikle (sinüs/FM/gürültü sentezi) sıfırdan üretilir: dış ses dosyası, örnek kütüphanesi,
yapay zekâ ya da Riot sesi YOK. Çıktı bizimdir (lisans: modun lisansı). Aynı tohumla her çalıştırmada aynı dalga çıkar.

Kullanım (proje kökünden):
    py araclar/arayuz_sesleri.py            -> src/main/resources/assets/sampiyonlar/sounds/arayuz/*.ogg
                                               + build/ses-onizleme/arayuz_hepsi.ogg (hepsi arka arkaya, aralarında sessizlik)
    py araclar/arayuz_sesleri.py dukkan_al  -> yalnız o ses (+ build/ses-onizleme/<ad>.ogg)

Gerekli: Python 3 (yalnız standart kütüphane) + ffmpeg (libvorbis). Çıktı mono Ogg Vorbis, 44,1 kHz, q4.
Yeni ses: SESLER sözlüğüne bir işlev ekle, ModSesleri'ye alanı, sounds.json'a satırı ekle (SesTest üçünü karşılaştırır).
"""
import math
import os
import random
import shutil
import struct
import subprocess
import sys
import tempfile
import wave

ORNEK = 44100
KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CIKTI = os.path.join(KOK, "src", "main", "resources", "assets", "sampiyonlar", "sounds", "arayuz")
ONIZLEME = os.path.join(KOK, "build", "ses-onizleme")


# --- Yapı taşları --------------------------------------------------------------------------------------------------

def bos(sure):
    return [0.0] * int(sure * ORNEK)


def ekle(hedef, kaynak, bas=0.0, duzey=1.0):
    """kaynak'ı hedef'e bas saniyesinden itibaren karıştır (hedef gerekirse uzar)."""
    i0 = int(bas * ORNEK)
    if len(hedef) < i0 + len(kaynak):
        hedef.extend([0.0] * (i0 + len(kaynak) - len(hedef)))
    for i, v in enumerate(kaynak):
        hedef[i0 + i] += v * duzey
    return hedef


def zarf(n, atak=0.004, sonum=0.2, tut=0.0):
    """Hızlı atak + üstel sönüm (sonum = genliğin 1/e'ye indiği süre, sn)."""
    a = max(1, int(atak * ORNEK))
    t0 = int(tut * ORNEK)
    out = []
    for i in range(n):
        if i < a:
            out.append(i / a)
        elif i < a + t0:
            out.append(1.0)
        else:
            out.append(math.exp(-(i - a - t0) / (sonum * ORNEK)))
    # sonda tıklama olmasın: son 5 ms yumuşak kapanış
    k = min(n, int(0.005 * ORNEK))
    for j in range(k):
        out[n - 1 - j] *= j / k
    return out


def ton(frekans, sure, dalga="sin", atak=0.004, sonum=0.2, tut=0.0, kayma=None, titresim=0.0, titresim_hz=6.0):
    """Tek ton. kayma=(bitiş frekansı) verilirse frekans üstel kayar. dalga: sin, ucgen, kare, testere."""
    n = int(sure * ORNEK)
    z = zarf(n, atak, sonum, tut)
    faz = 0.0
    out = []
    for i in range(n):
        t = i / n
        f = frekans * ((kayma / frekans) ** t) if kayma else frekans
        if titresim:
            f *= 1.0 + titresim * math.sin(2 * math.pi * titresim_hz * i / ORNEK)
        faz += 2 * math.pi * f / ORNEK
        p = (faz / (2 * math.pi)) % 1.0
        if dalga == "sin":
            v = math.sin(faz)
        elif dalga == "ucgen":
            v = 4 * abs(p - 0.5) - 1
        elif dalga == "kare":
            # yumuşatılmış kare (ilk üç tek harmonik): sert dijital vızıltı olmasın
            v = (math.sin(faz) + math.sin(3 * faz) / 3 + math.sin(5 * faz) / 5) * 0.9
        else:  # testere, ilk dört harmonik
            v = sum(math.sin(k * faz) / k for k in range(1, 5)) * 0.6
        out.append(v * z[i])
    return out


def can(frekans, sure, oran=3.5, indeks=2.5, sonum=0.25, parlaklik_sonum=0.08):
    """FM çan/metal: taşıyıcı frekans, modülatör frekans*oran; indeks zamanla söner (vuruşta parlak, sonra yumuşak)."""
    n = int(sure * ORNEK)
    z = zarf(n, 0.002, sonum)
    out = []
    for i in range(n):
        t = i / ORNEK
        ind = indeks * math.exp(-t / parlaklik_sonum)
        out.append(math.sin(2 * math.pi * frekans * t + ind * math.sin(2 * math.pi * frekans * oran * t)) * z[i])
    return out


def gurultu(sure, sonum=0.02, renk=0.5, tohum=1):
    """Kısa gürültü patlaması (vuruş/tık). renk 0..1: büyüdükçe daha koyu (alçak geçiren)."""
    r = random.Random(tohum)
    n = int(sure * ORNEK)
    z = zarf(n, 0.001, sonum)
    out, onceki = [], 0.0
    for i in range(n):
        onceki = onceki * renk + r.uniform(-1, 1) * (1 - renk)
        out.append(onceki * z[i])
    return out


def alcak(x, kesim):
    """Tek kutuplu alçak geçiren süzgeç."""
    a = math.exp(-2 * math.pi * kesim / ORNEK)
    y, onceki = [], 0.0
    for v in x:
        onceki = (1 - a) * v + a * onceki
        y.append(onceki)
    return y


def duzle(x, tepe=0.89):
    """Tepe genliği sabitle (-1 dBFS) ki bütün dosyalar benzer düzeyde olsun; asıl düzey sounds.json/çağrıda."""
    m = max(1e-9, max(abs(v) for v in x))
    return [v * tepe / m for v in x]


def nota(ad):
    """'A4' gibi nota adı -> Hz (eşit tamperaman)."""
    sira = {"C": -9, "C#": -8, "D": -7, "D#": -6, "E": -5, "F": -4, "F#": -3, "G": -2, "G#": -1, "A": 0, "A#": 1, "B": 2}
    return 440.0 * 2 ** ((sira[ad[:-1]] + (int(ad[-1]) - 4) * 12) / 12)


# --- Sesler --------------------------------------------------------------------------------------------------------
# Tını ailesi: alım/altın/ödül = parlak metal (FM çan), uyarılar = alçak ve kare, bilgi = yumuşak sinüs.

def dukkan_al():
    """Satın alma: iki parlak para tınısı yükselir + hafif tık."""
    x = bos(0.45)
    ekle(x, gurultu(0.03, 0.006, 0.2, 11), 0.0, 0.25)
    ekle(x, can(nota("E6"), 0.30, 3.01, 2.0, 0.10), 0.0, 0.8)
    ekle(x, can(nota("B6"), 0.40, 3.01, 2.2, 0.14), 0.07, 0.9)
    ekle(x, ton(nota("B5"), 0.35, "sin", sonum=0.12), 0.07, 0.25)
    return x


def dukkan_sat():
    """Satma: aynı metal tını iki nota aşağı iner, daha mat."""
    x = bos(0.42)
    ekle(x, gurultu(0.03, 0.006, 0.4, 12), 0.0, 0.2)
    ekle(x, can(nota("G6"), 0.25, 2.0, 1.6, 0.08), 0.0, 0.8)
    ekle(x, can(nota("D6"), 0.35, 2.0, 1.4, 0.12), 0.08, 0.9)
    return alcak(x, 6000)


def dukkan_geri_al():
    """Geri alma: kısa "geri sar" hışırtısı (aşağı kayan ton) + yumuşak tık."""
    x = bos(0.32)
    ekle(x, ton(1400, 0.22, "ucgen", atak=0.01, sonum=0.10, kayma=500), 0.0, 0.7)
    ekle(x, alcak(gurultu(0.18, 0.06, 0.3, 13), 3000), 0.0, 0.35)
    ekle(x, can(nota("A5"), 0.12, 1.0, 0.8, 0.04), 0.20, 0.6)
    return x


def esya_donustu():
    """Eşya dönüşümü (efsanevi eşya uyandı): ışıltılı yükselen arpej."""
    x = bos(0.9)
    for i, n in enumerate(["C6", "E6", "G6", "C7"]):
        ekle(x, can(nota(n), 0.6, 2.0, 1.2, 0.25, 0.15), i * 0.07, 0.55)
    ekle(x, ton(nota("C5"), 0.8, "sin", atak=0.05, sonum=0.35), 0.0, 0.3)
    return x


def altin():
    """Son vuruş altını: tek küçük metal tıngırtı (sık çalar: kısa ve sakin)."""
    x = bos(0.22)
    ekle(x, can(nota("A6"), 0.20, 3.01, 1.5, 0.06, 0.03), 0.0, 1.0)
    ekle(x, can(nota("E7"), 0.12, 3.01, 1.0, 0.03, 0.02), 0.025, 0.4)
    return x


def oldurme_odulu():
    """Öldürme ödülü: dökülen paralar (rastgele ama tohumlu) + altta tok bir akor."""
    r = random.Random(25)
    x = bos(0.75)
    for i in range(7):
        f = nota("D6") * 2 ** (r.uniform(0, 14) / 12)
        ekle(x, can(f, 0.25, 3.01, 1.8, 0.07, 0.03), 0.03 + i * 0.055 + r.uniform(0, 0.02), 0.45)
    for n in ["D5", "A5", "F#5"]:
        ekle(x, ton(nota(n), 0.6, "sin", atak=0.01, sonum=0.25), 0.0, 0.22)
    return x


def seviye_atla():
    """Seviye atlama: majör arpej + altta yumuşak dolgu + parıltı."""
    x = bos(1.0)
    for i, n in enumerate(["G4", "B4", "D5", "G5"]):
        ekle(x, ton(nota(n), 0.55, "ucgen", atak=0.006, sonum=0.22), i * 0.06, 0.45)
    ekle(x, ton(nota("G3"), 0.9, "sin", atak=0.08, sonum=0.4, tut=0.1), 0.0, 0.35)
    ekle(x, can(nota("D7"), 0.5, 2.0, 1.0, 0.18, 0.1), 0.24, 0.3)
    return alcak(x, 7000)


def yetenek_yukselt():
    """Yetenek derecesi: kısa yukarı süpürme + tık."""
    x = bos(0.36)
    ekle(x, alcak(ton(330, 0.22, "testere", atak=0.01, sonum=0.12, kayma=990), 2500), 0.0, 0.6)
    ekle(x, can(nota("E6"), 0.2, 1.0, 0.6, 0.07), 0.15, 0.6)
    return x


def hazir_degil():
    """Bekleme dolmadan basma: alçak, kısa, tok "olmaz" (çok sık çalabilir, rahatsız etmesin)."""
    x = bos(0.2)
    ekle(x, ton(196, 0.09, "ucgen", sonum=0.035), 0.0, 0.8)
    ekle(x, ton(165, 0.11, "ucgen", sonum=0.04), 0.075, 0.8)
    return alcak(x, 1800)


def ping_genel():
    """Genel/bilgi pingi (geliyorum, yardım, totem...): yumuşak iki notalı yukarı."""
    x = bos(0.32)
    ekle(x, ton(nota("A5"), 0.16, "sin", sonum=0.06), 0.0, 0.8)
    ekle(x, ton(nota("E6"), 0.25, "sin", sonum=0.09), 0.08, 0.8)
    return x


def ping_tehlike():
    """Tehlike / geri çekil: alçalan iki uyarı notası, hafif kare tını."""
    x = bos(0.42)
    ekle(x, alcak(ton(nota("E5"), 0.18, "kare", sonum=0.08, tut=0.04), 3000), 0.0, 0.7)
    ekle(x, alcak(ton(nota("A4"), 0.26, "kare", sonum=0.11, tut=0.05), 3000), 0.13, 0.7)
    return x


def ping_saldir():
    """Saldır / hepsi girsin: üç kısa sert vuruş (testere + tok tık)."""
    x = bos(0.34)
    for i in range(3):
        ekle(x, alcak(ton(nota("F#5"), 0.07, "testere", sonum=0.025), 3500), i * 0.085, 0.7)
        ekle(x, gurultu(0.03, 0.008, 0.6, 20 + i), i * 0.085, 0.3)
    return x


def ping_kayip():
    """Kayıp (rakip görünmüyor) / görüş yok: soru gibi yükselen kayma."""
    x = bos(0.42)
    ekle(x, ton(520, 0.38, "sin", atak=0.02, sonum=0.18, kayma=830, titresim=0.012), 0.0, 0.8)
    ekle(x, ton(1040, 0.38, "sin", atak=0.02, sonum=0.12, kayma=1660), 0.0, 0.15)
    return x


def kule_hedef():
    """Kule seni hedef aldı: iki hızlı tiz alarm darbesi (dikkat çekmeli ama kısa)."""
    x = bos(0.42)
    for i in range(2):
        ekle(x, alcak(ton(1245, 0.11, "kare", atak=0.002, sonum=0.05, tut=0.03), 5000), i * 0.14, 0.6)
        ekle(x, ton(622, 0.11, "sin", atak=0.002, sonum=0.05, tut=0.03), i * 0.14, 0.4)
    return x


def menzil_disi():
    """Menzil dışı: boğuk küçük "tık-puf"."""
    x = bos(0.14)
    ekle(x, alcak(gurultu(0.1, 0.02, 0.5, 31), 1500), 0.0, 1.0)
    ekle(x, ton(140, 0.08, "sin", sonum=0.025), 0.0, 0.7)
    return x


SESLER = {
    "dukkan_al": dukkan_al,
    "dukkan_sat": dukkan_sat,
    "dukkan_geri_al": dukkan_geri_al,
    "esya_donustu": esya_donustu,
    "altin": altin,
    "oldurme_odulu": oldurme_odulu,
    "seviye_atla": seviye_atla,
    "yetenek_yukselt": yetenek_yukselt,
    "hazir_degil": hazir_degil,
    "ping_genel": ping_genel,
    "ping_tehlike": ping_tehlike,
    "ping_saldir": ping_saldir,
    "ping_kayip": ping_kayip,
    "kule_hedef": kule_hedef,
    "menzil_disi": menzil_disi,
}


# --- Yazma ---------------------------------------------------------------------------------------------------------

def wav_yaz(yol, x):
    with wave.open(yol, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(ORNEK)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1.0, min(1.0, v)) * 32767)) for v in x))


def ogg_yap(wav, ogg):
    subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-i", wav, "-ac", "1", "-c:a", "libvorbis",
                    "-q:a", "4", "-map_metadata", "-1", "-fflags", "+bitexact", ogg], check=True)


def main(adlar):
    if not shutil.which("ffmpeg"):
        sys.exit("ffmpeg bulunamadı (PATH).")
    bilinmeyen = [a for a in adlar if a not in SESLER]
    if bilinmeyen:
        sys.exit("Bilinmeyen ses: " + ", ".join(bilinmeyen) + "\nVar olanlar: " + ", ".join(SESLER))
    os.makedirs(CIKTI, exist_ok=True)
    os.makedirs(ONIZLEME, exist_ok=True)
    secili = adlar or list(SESLER)
    hepsi = []
    toplam = 0
    with tempfile.TemporaryDirectory() as gecici:
        for ad in secili:
            x = duzle(SESLER[ad]())
            wav = os.path.join(gecici, ad + ".wav")
            wav_yaz(wav, x)
            ogg = os.path.join(CIKTI, ad + ".ogg")
            ogg_yap(wav, ogg)
            boyut = os.path.getsize(ogg)
            toplam += boyut
            print(f"{ad:18s} {len(x) / ORNEK:5.2f} sn  {boyut / 1024:5.1f} KB")
            hepsi.extend(x)
            hepsi.extend([0.0] * int(0.6 * ORNEK))
        onizleme_ad = "arayuz_hepsi" if not adlar else "_".join(adlar)
        wav = os.path.join(gecici, "onizleme.wav")
        wav_yaz(wav, hepsi)
        ogg_yap(wav, os.path.join(ONIZLEME, onizleme_ad + ".ogg"))
    print(f"Toplam {len(secili)} ses, {toplam / 1024:.1f} KB -> {CIKTI}")
    print(f"Önizleme: {os.path.join(ONIZLEME, onizleme_ad + '.ogg')} (sıra: {', '.join(secili)})")


if __name__ == "__main__":
    main(sys.argv[1:])

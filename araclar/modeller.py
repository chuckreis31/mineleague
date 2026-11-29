"""3B şampiyon modellerinin dokularını ve elde silahlarını üretir. Çizim şampiyon başına ayrı dosyada:
araclar/model/<id>.py → uret() (yardımcılar araclar/model/_ortak.py). Bu betiğe ekleme yapılmaz (paralel dallar çakışmasın).

    python araclar/modeller.py              hepsi
    python araclar/modeller.py kral_muhafizi zehirli_izci    yalnız bunlar
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "model"))

import parcalar


def main():
    istenen = set(sys.argv[1:])
    moduller = parcalar.ek_moduller("model")
    bilinmeyen = istenen - {ad for ad, _ in moduller}
    if bilinmeyen:
        sys.exit("araclar/model altında yok: " + ", ".join(sorted(bilinmeyen)))
    for ad, m in moduller:
        if istenen and ad not in istenen:
            continue
        m.uret()
        print("tamam:", ad)


if __name__ == "__main__":
    main()

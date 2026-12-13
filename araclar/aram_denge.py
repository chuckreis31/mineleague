"""
ARAM şampiyon dengesi (Ar-Ge 26 aşama 4c): LoL wiki'nin şampiyon verisindeki "aram" çarpanlarını
icerik/lol/veri/lol/aram/denge.json'a yazar (jar'da lol_degerleri.json → aram.denge). Her yeni yamada çalıştır.

  python araclar/aram_denge.py            # indir (önbellek: build/aram_denge/) + yaz
  python araclar/aram_denge.py --yenile   # önbelleği atla, yeniden indir
  python araclar/aram_denge.py --denetle  # yazmadan karşılaştır (dosya güncel değilse çıkış kodu 1)

Kaynak: https://wiki.leagueoflegends.com/en-us/Module:ChampionData/data (?action=raw, Lua tablosu). Her şampiyonun
["stats"]["aram"] bloğu (dmg_dealt, dmg_taken, healing, shielding, tenacity, ability_haste, ...) olduğu gibi alınır;
tahmin yok: kaynakta olmayan şampiyonun çarpanı yazılmaz (oyunda 1 = değişiklik yok). Mod kimliği → LoL veri adı
icerik/lol/araclar/lol_karsiligi.txt (wiki'deki "apiname" ile aynı).
"""
import json
import os
import re
import sys
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import parcalar  # noqa: E402
from lol_denetim import lol_karsiligi  # noqa: E402

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
KAYNAK = 'https://wiki.leagueoflegends.com/en-us/Module:ChampionData/data'
UA = {'User-Agent': 'sampiyonlar-mod-denetim'}
ONBELLEK = os.path.join(KOK, 'build', 'aram_denge', 'ChampionData.lua')
HEDEF = os.path.join(KOK, 'icerik', 'lol', 'veri', 'lol', 'aram', 'denge.json')

# wiki anahtarı → json anahtarı (oyunun okuduğu ad). Listede olmayan anahtar da yazılır (adı aynen), betik uyarır.
ANAHTARLAR = {
    'dmg_dealt': 'verilenHasar', 'dmg_taken': 'alinanHasar', 'healing': 'iyilestirme', 'shielding': 'kalkan',
    'tenacity': 'sebat', 'ability_haste': 'yetenekHizlandirma', 'energyregen_mod': 'enerjiYenilenme',
    'ms_mod': 'hareketHizi', 'total_as': 'saldiriHizi', 'as_lvl': 'saldiriHiziSeviye', 'crit_mod': 'kritikHasari',
    'hp_lvl': 'canSeviye', 'hp_base': 'canTaban', 'arm_lvl': 'zirhSeviye', 'dam_lvl': 'adSeviye',
}


def indir(yenile):
    if yenile or not os.path.exists(ONBELLEK):
        os.makedirs(os.path.dirname(ONBELLEK), exist_ok=True)
        with urllib.request.urlopen(urllib.request.Request(KAYNAK + '?action=raw', headers=UA), timeout=60) as r:
            veri = r.read()
        with open(ONBELLEK, 'wb') as f:
            f.write(veri)
    with open(ONBELLEK, encoding='utf-8') as f:
        return f.read()


def blok(metin, bas):
    """metin[bas]'taki '{' ile eşleşen '}' konumu (Lua dizgeleri içindeki süslü parantez bu dosyada yok)."""
    derin = 0
    for i in range(bas, len(metin)):
        c = metin[i]
        if c == '{':
            derin += 1
        elif c == '}':
            derin -= 1
            if derin == 0:
                return i
    raise ValueError('kapanmayan blok')


def ayristir(metin):
    """apiname → {'aram': {anahtar: sayı}, 'yama': 'V26.24'}."""
    sonuc = {}
    for m in re.finditer(r'^  \["([^"]+)"\] = \{', metin, re.M):
        bas = m.end() - 1
        son = blok(metin, bas)
        govde = metin[bas:son]
        api = re.search(r'\["apiname"\]\s*=\s*"([^"]+)"', govde)
        if not api:
            continue
        aram = {}
        a = re.search(r'\["aram"\]\s*=\s*\{', govde)
        if a:
            ab = a.end() - 1
            ic = govde[ab:blok(govde, ab)]
            for k, v in re.findall(r'\["([a-z_]+)"\]\s*=\s*(-?[0-9.]+)', ic):
                aram[k] = float(v)
        yama = re.search(r'\["changes"\]\s*=\s*"([^"]+)"', govde)
        sonuc[api.group(1)] = {'aram': aram, 'yama': yama.group(1) if yama else None}
    return sonuc


def sayi(v):
    return int(v) if v == int(v) else round(v, 4)


def uret(veri):
    karsilik = lol_karsiligi()
    sampiyonlar, eksik, bilinmeyen = {}, [], set()
    for kimlik in sorted(karsilik):
        api = karsilik[kimlik]
        if api not in veri:
            eksik.append(f'{kimlik} ({api})')
            continue
        carpan = {}
        for k, v in sorted(veri[api]['aram'].items()):
            if k not in ANAHTARLAR:
                bilinmeyen.add(k)
            carpan[ANAHTARLAR.get(k, k)] = sayi(v)
        if carpan:
            sampiyonlar[kimlik] = dict(sorted(carpan.items()))
    yamalar = sorted({v['yama'] for v in veri.values() if v['yama']}, key=lambda s: [int(x) for x in re.findall(r'\d+', s)])
    return {
        '_not': 'araclar/aram_denge.py üretir; elle düzenleme. Kaynak: ' + KAYNAK + ' (["stats"]["aram"]). '
                'Çarpan 1 = değişiklik yok; şampiyon listede yoksa ARAM ayarı yok. Anahtarlar: ' +
                ', '.join(f'{v} = {k}' for k, v in ANAHTARLAR.items()) + '.',
        'yama': yamalar[-1] if yamalar else None,
        'sampiyonlar': sampiyonlar,
    }, eksik, bilinmeyen


def main():
    veri = ayristir(indir('--yenile' in sys.argv))
    j, eksik, bilinmeyen = uret(veri)
    metin = json.dumps(j, ensure_ascii=False, indent='\t') + '\n'
    print(f'{len(veri)} LoL şampiyonu okundu; {len(j["sampiyonlar"])} mod şampiyonunda ARAM ayarı var (yama {j["yama"]}).')
    if eksik:
        print('Kaynakta bulunmayan:', ', '.join(eksik))
    if bilinmeyen:
        print('Adı eşlenmemiş anahtar (aynen yazıldı, oyun okumaz):', ', '.join(sorted(bilinmeyen)))
    eski = open(HEDEF, encoding='utf-8').read() if os.path.exists(HEDEF) else None
    if '--denetle' in sys.argv:
        print('güncel' if eski == metin else 'GÜNCEL DEĞİL: python araclar/aram_denge.py')
        sys.exit(0 if eski == metin else 1)
    if eski != metin:
        os.makedirs(os.path.dirname(HEDEF), exist_ok=True)
        with open(HEDEF, 'w', encoding='utf-8', newline='\n') as f:
            f.write(metin)
        print('yazıldı:', os.path.relpath(HEDEF, KOK))
    else:
        print('değişiklik yok')


if __name__ == '__main__':
    main()

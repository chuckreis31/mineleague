# MineLeague — Sunucu kurulumu

Bir Fabric sunucusunda MineLeague maçı açmak için adım adım rehber. (Short English summary at the end.)

> MineLeague **hem sunucuda hem her oyuncuda** kurulu olmalı. Oyunculara modları otomatik dağıtmak istersen
> sunucuyu kurduktan sonra [AUTOMODPACK.md](AUTOMODPACK.md)'ye bak.

## Gerekenler

| Parça | Sürüm |
|---|---|
| Minecraft (sunucu) | **26.3** (başka sürümde çalışmaz) |
| Java | **25** |
| Fabric Loader | 0.19.5 veya üstü |
| Fabric API | 26.3 için olan sürüm (geliştirmede 0.165.0+26.3) |
| MineLeague | `MineLeague-<sürüm>+mc26.3.jar` |

Performans (otomatik ölçüm, `PerformansTest`): hazır haritada 10 oyunculu, 20. dakikadaki bir maç sunucu tick'inde
ortalama 5-8 ms, en kötü %5'te 10-12 ms sürüyor (sınır 50 ms). Sıradan bir ev bilgisayarı ya da küçük bir sunucu yeter;
sunucuya en az 4 GB bellek vermek iyi bir başlangıçtır (öneri, ölçülmedi).

## 1. Fabric sunucusunu kur

1. <https://fabricmc.net/use/server/> → Minecraft **26.3**, Loader **0.19.5+** seç, sunucu başlatıcısını indir
   (ör. `fabric-server-launch.jar`), boş bir klasöre koy.
2. Klasörde bir kez çalıştır: `java -Xmx4G -jar fabric-server-launch.jar nogui`. Sunucu `eula.txt` oluşturup kapanır.
3. `eula.txt` içinde `eula=true` yap (Minecraft EULA'sını kabul etmiş olursun).

## 2. Modları koy

Sunucu klasöründeki `mods/` klasörüne:
- **Fabric API** (<https://modrinth.com/mod/fabric-api>, 26.3 sürümü)
- **MineLeague** jar'ı

Başka mod gerekmez. Sunucuyu yeniden başlat; günlükte `sampiyonlar` modunun yüklendiği görünür.

## 3. Vadi haritasını kur (bir kez)

1. Kendini op yap: sunucu konsolunda `op <oyuncu-adın>`.
2. Oyuna gir ve yaz: **`/vadi kur onay`**. Hazır harita ayrı bir boyuta (`sampiyonlar:vadi`) birkaç saniyede kurulur;
   normal dünyana dokunulmaz. Modun kendi ürettiği harita için `/vadi kur ozgun onay`.
3. `/vadi git` (op) ile haritaya geç, `/vadi don` ile dön. Oyuncular `/vadi katil` ile maça girince Vadi'ye ışınlanır.

Harita korumalıdır: yalnız **yaratıcı moddaki op** blok kırıp koyabilir. Her maç başında harita paketteki hâline döner;
elle onarmak için `/vadi onar`.

## 4. Maç açma

| Komut | Kim | Ne yapar |
|---|---|---|
| `/vadi katil [mavi\|kirmizi]` | herkes | Maça katıl (takım yazmazsan mod seçer) |
| `/vadi ayril` | herkes | Maçtan çık |
| `/vadi bot doldur` | op | Boş yerleri bot şampiyonlarla 5v5'e tamamla (`/vadi bot ekle`, `temizle`, `liste`) |
| `/vadi baslat` | op | Yasaklama → seçim → maç |
| `/vadi bitir` | op | Maçı bitir |
| `/vadi skor` | herkes | Skor |
| `/ff` · `/remake` | maçtaki oyuncu | Teslim olma · yeniden başlatma oylaması |

Maç dışında denemek için: `/sampiyon` (seçim ekranı), `/sampiyon kukla dusman` (antrenman kuklası).
Bütün komutlar: **`/mineleague`** (kısaca `/ml`). Her komutun İngilizce adı da var (`/vadi kur onay` = `/rift setup confirm`).

## 5. Oyuncular

Her oyuncu kendi Minecraft 26.3 + Fabric kurulumuna **Fabric API + MineLeague**'i (sunucudakiyle **aynı sürüm**) koyar.
Sürümler farklıysa bağlanırken hata alır. Tuşlar: yetenekler 1-4, geliştir Ctrl + tuş, eşyalar 5-0, totem `"`,
sihirdar büyüleri F / G, dükkân P, geri çağır B, ping orta tık, menzil halkası K. Oyun dili Türkçe ya da İngilizce olabilir.

## Sık sorunlar

- **"Incompatible mod set" / bağlanamıyorum:** oyuncudaki MineLeague ya da Fabric API sürümü sunucudakiyle aynı değil.
- **`/vadi kur` "boyut yüklenmemiş" diyor:** sunucuyu modla birlikte en az bir kez yeniden başlat.
- **Moonrise gibi performans modlarıyla:** 0.42.1'de girişteki ışınlanma sorunu giderildi; başka bir uyumsuzluk görürsen
  günlüğü (`logs/latest.log`) sakla.
- **Yedek:** haritanın asıl kopyası moddadır; dünya klasöründeki `dimensions/sampiyonlar/vadi` silinirse `/vadi kur onay`
  ile yeniden kurulur. Vadi noktaları (üsler, koridorlar) dünya klasöründe json olarak tutulur.

---

## English (short)

1. Install a **Fabric server for Minecraft 26.3** (Loader 0.19.5+, Java 25), accept the EULA.
2. Put **Fabric API** and **MineLeague** in `mods/`. Every player needs the **same** two jars.
3. As an op, run `/rift setup confirm` once: the ready-made map is built in its own dimension. `/rift go` (op) /
   `/rift back` to go there and back.
4. Players `/rift join`; an op can `/rift bot fill` to fill empty slots with bots and `/rift start` to start.
5. The map is protected (only creative ops can edit) and is restored at the start of every match (`/rift repair` by hand).
6. `/mineleague` (or `/ml`) lists every command in the player's language. Every command also has a Turkish name
   (`/vadi kur onay` = `/rift setup confirm`).

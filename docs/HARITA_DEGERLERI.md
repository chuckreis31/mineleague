# Vadi haritası değerleri: LoL ile karşılaştırma (14 Kasım 2026)

Kullanıcının verdiği hayran sitesinden **hiçbir veri alınmadı** (kullanıcı kararı). Kaynaklar:

- **Kule / inhibitör koordinatları:** Riot API'nin kullandığı resmî bina konumları
  ([hextechdocs.dev/map-data](https://hextechdocs.dev/map-data/); harita sınırı -120..14870 × -120..14980).
- **Zamanlayıcılar:** LoL wiki (json'da zaten V26 değerleri var).
- **Kamp ve çukur merkezleri:** Riot bunları yayımlamıyor; tablodaki LoL değerleri topluluk araçlarının (minimap kamp
  sayaçları) kullandığı **yaklaşık** konumlar, ±200 birim. Doğrulanmış kaynak bulunamadı.

## Ölçek ve dönüşüm

24 kule/inhibitör noktasına en küçük kareler ile benzerlik dönüşümü oturtuldu (`VadiNoktalari.vadiYapilari` ↔ Riot):

| | Kaynak | Bizde | Fark | Öneri |
|---|---|---|---|---|
| Ölçek | — (ölçüldü) | json `birimBlok` 56 | en iyi uyum **55,86 birim/blok** (%0,25) | Değiştirme. Fark 1 bloğun altında. |
| Yön | LoL (x, y) | MC (x, z) | **MC x = LoL y, MC z = LoL x** (köşegene göre ayna, açı 89,96°) | Yalnız not. "LoL y → MC z" değil, eksenler yer değiştirmiş. Kod hiçbir yerde LoL→MC çevirmediği için etkisi yok. |
| Ortalama sapma | — | — | **2,9 blok** (RMS), en kötü 6,4 blok | Harita elle çizilmiş; beklenen düzeyde. |
| Harita sınırı | -120..14870 × -120..14980 | MC x -48..222, z -65..203 | — | Bilgi. |
| Koridor adları | LoL alt koridor (y≈1000) | kod `alt` (x≈-26 hattı) | aynı | Doğru (0.34.3 düzeltmesi tutuyor; ejderha da bu koridorun yanında). |

Formül: `LoL ≈ ((z + 63,09) × 55,86, (x + 46,08) × 55,86)` (küçük açı payı hariç).

## Kuleler ve inhibitörler

Bizim koordinat → LoL birimi (yukarıdaki dönüşümle). Fark birim ve blok olarak.

| Yapı | Kaynak (Riot) | Bizde (LoL birimi) | Fark | Öneri |
|---|---|---|---|---|
| Mavi alt dış | 10504, 1029 | 10535, 918 | 115 (2,1 blok) | Tamam |
| Mavi alt iç | 6919, 1483 | 7240, 1535 | 325 (5,8) | Harita bloğu; kod değil |
| Mavi alt inhibitör kulesi | 4281, 1253 | 4335, 1202 | 74 (1,3) | Tamam |
| Mavi alt inhibitör | 3452, 1236 | 3413, 1203 | 51 (0,9) | Tamam |
| Mavi orta dış | 5846, 6396 | 6015, 6564 | 238 (4,3) | Harita bloğu |
| Mavi orta iç | 5048, 4812 | 5120, 4833 | 75 (1,3) | Tamam |
| Mavi orta inhibitör kulesi | 3651, 3696 | 3723, 3772 | 105 (1,9) | Tamam |
| Mavi orta inhibitör | 3203, 3208 | 3220, 3270 | 64 (1,1) | Tamam |
| Mavi üst dış | 981, 10441 | 963, 10478 | 41 (0,7) | Tamam |
| Mavi üst iç | 1512, 6699 | 1491, 6958 | 260 (4,7) | Harita bloğu |
| Mavi üst inhibitör kulesi | 1169, 4287 | 1153, 4333 | 48 (0,9) | Tamam |
| Mavi üst inhibitör | 1171, 3571 | 1153, 3495 | 78 (1,4) | Tamam |
| Kırmızı alt dış | 13866, 4505 | 13890, 4323 | 183 (3,3) | Tamam |
| Kırmızı alt iç | 13327, 8226 | 13334, 7954 | 272 (4,9) | Harita bloğu |
| Kırmızı alt inhibitör kulesi | 13624, 10572 | 13615, 10524 | 49 (0,9) | Tamam |
| Kırmızı alt inhibitör | 13604, 11316 | 13644, 11418 | 109 (2,0) | Tamam |
| Kırmızı orta dış | 8955, 8510 | 8809, 8377 | 197 (3,5) | Harita bloğu |
| Kırmızı orta iç | 9767, 10113 | 9705, 10080 | 71 (1,3) | Tamam |
| Kırmızı orta inhibitör kulesi | 11134, 11207 | 10990, 11140 | 159 (2,8) | Tamam |
| Kırmızı orta inhibitör | 11598, 11667 | 11577, 11643 | 32 (0,6) | Tamam |
| Kırmızı üst dış | 4318, 13875 | 4401, 13994 | 145 (2,6) | Tamam |
| Kırmızı üst iç | 7943, 13411 | 7584, 13377 | 360 (6,4) | Harita bloğu |
| Kırmızı üst inhibitör kulesi | 10481, 13650 | 10378, 13710 | 120 (2,1) | Tamam |
| Kırmızı üst inhibitör | 11261, 13676 | 11327, 13738 | 91 (1,6) | Tamam |
| Mavi nexus kuleleri | 1748, 2270 / 2177, 1807 | 1599, 2210 / 2157, 1651 | 160 / 157 (~3) | Tamam |
| Kırmızı nexus kuleleri | 12611, 13084 / 13052, 12612 | 12556, 13262 / 13114, 12703 | 186 / 110 (~3) | Tamam |

Kod koordinatları kulelerin haritadaki taş yapılarının merkezinden ölçülmüş; büyük farklar (iç kuleler, orta dış
kuleler) haritayı çizenin yerleşiminden. Koordinatı LoL'e çekmek kuleyi taş yapının dışına çıkarırdı → **değiştirilmedi.**

## Koridor aralıkları

| Ölçü | Kaynak (LoL) | Bizde (blok × 56) | Fark | Öneri |
|---|---|---|---|---|
| Orta: dış kule ↔ dış kule | 3760 | 3340 (59,6 blok) | **-420 (%11)** | Haritada orta dış kuleler birbirine ~7,5 blok yakın. Değiştirilemez; orta koridor çatışmaları biraz daha kule dibinde olur. |
| Orta: iç ↔ iç | 7097 | 6985 | -112 | Tamam |
| Orta: inhibitör kulesi ↔ inhibitör kulesi | 10602 | 10375 | -227 | Tamam |
| Üst: dış ↔ dış | 4788 | 4930 | +142 | Tamam |
| Üst: iç ↔ iç | 9296 | 8873 | -423 (%5) | İç kuleler koridora ~3,7 blok fazla ileride (harita) |
| Üst: inhibitör kulesi ↔ inhibitör kulesi | 13205 | 13187 | -18 | Tamam |
| Alt: dış ↔ dış | 4836 | 4792 | -44 | Tamam |
| Alt: iç ↔ iç | 9302 | 8873 | -429 (%5) | Üst ile aynı |
| Alt: inhibitör kulesi ↔ inhibitör kulesi | 13196 | 13186 | -10 | Tamam |
| Nexus ↔ nexus (düz) | wiki: "yaklaşık 20500" | 16711 | — | Wiki'nin bilgi notu neyi ölçtüğünü söylemiyor (Riot bina konumlarından karşılıklı nexus kuleleri arası ~15300, düz çizgide 20500 olamaz; muhtemelen yürüme yolu). Esas alınmadı. |

## Üs, kamplar, çukurlar

Kaynak sütunu **yaklaşık** (topluluk verisi, doğrulanamadı). Kod değerleri kullanıcının oyunda ölçtüğü çukur/kamp
merkezleri (0.27.2).

| Nokta | Kaynak (yaklaşık) | Bizde (LoL birimi) | Fark | Öneri |
|---|---|---|---|---|
| Mavi fıskiye (doğma) | ~400, 460 | 480, 535 | ~110 | Tamam |
| Kırmızı fıskiye | ~14340, 14390 | 14233, 14378 | ~110 | Tamam |
| Mavi nexus | — | 1431, 1595 | — | Riot yayımlamıyor |
| Kırmızı nexus | — | 13282, 13317 | — | Riot yayımlamıyor |
| Ejderha çukuru | ~9866, 4414 | 9756, 4159 | ~280 (5 blok) | Haritadaki taş çukurun merkezi; değiştirme |
| Baron çukuru | ~5007, 10471 | 5125, 10754 | ~305 (5,5 blok) | Aynı |
| Mavi taraf Kızıl Dikenli | ~7772, 4028 | 7912, 4104 | ~160 | Tamam |
| Mavi taraf Kayalar | ~8400, 2700 | 8526, 2707 | ~125 | Tamam |
| Mavi taraf Yırtıcılar | ~7000, 5400 | 7076, 5501 | ~125 | Tamam |
| Mavi taraf Kurtlar | ~3800, 6500 | 3948, 6677 | ~230 | Tamam |
| Mavi taraf Mavi Bekçi | ~3872, 7900 | 3726, 8074 | ~230 | Tamam |
| Mavi taraf Kurbağa | ~2090, 8427 | 2162, 8522 | ~120 | Tamam |
| Kırmızı taraf Kızıl Dikenli | ~7101, 10900 | 7024, 10864 | ~85 | Tamam |
| Kırmızı taraf Kayalar | ~6317, 12146 | 6355, 12149 | ~40 | Tamam |
| Kırmızı taraf Yırtıcılar | ~7852, 9471 | 7693, 9467 | ~160 | Tamam |
| Kırmızı taraf Kurtlar | ~11008, 8387 | 10932, 8347 | ~85 | Tamam |
| Kırmızı taraf Mavi Bekçi | ~10931, 6990 | 10987, 6727 | ~270 | Tamam |
| Kırmızı taraf Kurbağa | ~12703, 6444 | 12718, 6335 | ~110 | Tamam |

Bütün kamplar kaynaktan 1-5 blok içinde ve kamp tasması (650 birim = 11,6 blok) bunun çok üstünde. Kamp eşleri
doğru tarafta (eski sürümde karışan mavi/kırmızı güçlendirme ve kurbağa/kaya yerleri 0.27.2'den beri doğru).

## Menziller ve süreler (json `lol_degerleri.json`)

| Değer | LoL wiki (güncel) | Bizde | Öneri |
|---|---|---|---|
| Kule menzili | 750 | `yapilar.menzil` 750; dış/iç kuleler koridor şeridinde 16-18 blok (~900-1000) | Bilinçli harita uyarlaması (kuleler koridorun kenarında; 0.35.0). Şerit dışında 750. Dokunulmadı (Kule oturumu). |
| Kamp tasması | wiki sayı vermiyor | 650 | Tamam |
| Ejderha tasması | wiki sayı vermiyor | 1200 (TAHMİN) | Tamam |
| Şampiyon / minyon / kule görüşü | 1350 / 1100 / 1350 | minimap 1350 / 1100 / 1350 | Tamam |
| Totem görüşü | 900 | 900 | Tamam |
| Kule sayısı | 11/takım | 11/takım | Tamam |
| Minyon dalgası | 30 sn (14:00'te 25, 30:00'da 20) | aynı | Tamam |
| İnhibitör yeniden doğma | 5:00 | 300 sn | Tamam |
| Ejderha ilk / yeniden | 5:00 / 5:00 | 300 / 300 | Tamam |
| Baron ilk / yeniden | 20:00 / 6:00 | 1200 / 360 | Tamam |
| Boşluk larvaları | 8:00, tek sefer 3 adet (V25.09) | 480 sn, 3 | Tamam |
| Çukur Gözcüsü | 15:00, tek sefer | 900 sn | Tamam |
| Atakhan | V26.01'de kaldırıldı | yok | Tamam |
| Nehir yengeci ilk / yeniden | 2:55 / 2:30 | 175 / 150 sn | Tamam |
| Kamplar ilk | 0:55 (kurbağa, kayalar 1:07) | 55 / 67 sn | Tamam |
| Küçük kamplar yeniden | 2:15 | 135 sn | Tamam |
| Güçlendirmeler yeniden | 5:00 | 300 sn | Tamam |
| Ejderha yükleri (Cehennem vb.) | V13.20: +%3 ... | wiki değerleri | Tamam |

## Sonuç

- Haritanın ölçeği ve yapı yerleşimi LoL'e çok yakın (ortalama 3 blok sapma). json'daki 56 birim/blok doğru.
- Kodda kaynağa göre açık bir hata yok; **hiçbir kod değeri değiştirilmedi.** Büyük farkların hepsi haritadaki
  blokların yerinden (orta dış kuleler, iç kuleler, çukurlar ~5 blok) ve kod bilinçli olarak bloklara uyuyor.
- Zamanlayıcılar ve menziller LoL wiki ile aynı.
- Dönüşüm notu: harita LoL'ün köşegene göre aynası (MC x = LoL y, MC z = LoL x). İleride LoL koordinatından bir şey
  yerleştirilecekse yukarıdaki formül kullanılabilir.

## Bitkiler (16 Kasım 2026)

Kullanıcı gerçek maçta bitkilerin çok yanlış yerde olduğunu gördü (eski yerler kamplara/çukurlara göre tahmindi; ikisi
kurt kampının çukurunun ortasındaydı). Yeni yerler LoL'ün kendi harita verisinden:

- **Konum kaynağı:** CommunityDragon `latest/game/data/maps/mapgeometry/map11/base_srx.materials.bin.json` →
  `Maps/MapGeometry/Map11/Chunks/Plants` → 60 `PlantLoc*` + 10 `PlantLocLateBloom*` (`MapLocator`, LoL x/z birimi).
  Veride tür yazmıyor; tür, LoL wiki
  [Jungle_Plants_Map.jpg](https://wiki.leagueoflegends.com/en-us/File:Jungle_Plants_Map.jpg) (kırmızı patlangaç,
  yeşil bal meyvesi, mavi Kâhin Çiçeği) ve [Plant](https://wiki.leagueoflegends.com/en-us/Plant) sayfasındaki kurallarla
  ayrıldı: tek noktalardan çeyrek başına ikişer olan ve wiki görselindeki kırmızılarla örtüşen 8'i patlangaç
  (PlantLoc1, 5, 57, 59, 60, 61, 62, 63), nehirdeki 4'lü öbekler bal meyvesi (PlantLoc8-55), kalan tekler Kâhin Çiçeği
  (0, 2, 4, 6, 56, 58; 3 ve 7 V26.01'de kaldırılmış), `LateBloom` 15:00 Kâhin Çiçekleri (V26.01).
- **Sayı ve zaman (wiki):** patlangaç çeyrek başına 2 (8), iç ilk 1:15-1:25 / yeniden 5-7 dk, dış ilk 9:00-9:30 / yeniden
  5,5-6,5 dk; bal meyvesi nehir duvarları boyunca, ilk 6:00-6:30, yeniden 5,5-7 dk, yarıda en çok 2, çukur yanından başlayıp
  zamanla koridorlara yaklaşır. Kâhin Çiçeği (eklenmedi): çeyrek başına 2, nehir rampalarına yakın, ilk 3:00-3:30.
- **Dönüşüm:** yukarıdaki formül + en yakın 5 kule/kamp/çukur noktasının (kaynak ↔ bizde) farkıyla ters uzaklık ağırlıklı
  yerel düzeltme (en çok ~3 blok). Bütün noktalar haritada beklenen yere düştü: bal meyveleri nehir kıyısında, Kâhin
  Çiçekleri rampa ağızlarında, LateBloom'lar üs kayalarında / iç kulelerin arkasında.
- **Arazi kontrolü:** `BitkiHaritaTest` yükseklik dökümü (`bitki-tarama.tsv`) üzerinde savurma yayı benzetildi
  (koddaki yay: 900 birim = 16 blok yatay, dikey hız 1.0). Patlangaçların hepsi LoL noktasından en çok 3 blok, yürünebilir
  zeminde ve en az bir yönde 2-5 bloklık duvarı aşıp iniyor. Ejderha ve Baron yanındaki iki patlangaç (PlantLoc57, 59)
  duvara 2-3 blok yakın düştüğünden yay çukur duvarına çarpıyordu; 2-3 blok geri alındı, şimdi çukura atıyor.
  İç/dış: çeyrekteki iki patlangaçtan nehre uzak olan iç sayıldı (TAHMİN).

| Bitki | LoL (x, y) | Bizde (x, y, z) | Not |
|---|---|---|---|
| Patlangaç iç (mavi, Mavi Bekçi çeyreği) | 4386, 7245 | 86, 11, 15 | |
| Patlangaç dış (mavi, Mavi Bekçi çeyreği) | 3215, 9392 | 124, 11, -7 | |
| Patlangaç iç (mavi, Kızıl Dikenli çeyreği) | 6141, 3402 | 15, 11, 49 | |
| Patlangaç dış (mavi, Kızıl Dikenli çeyreği) | 8848, 3669 | 17, 11, 94 | Ejderha çukuruna atar (2,7 blok kaydı) |
| Patlangaç iç (kırmızı, Mavi Bekçi çeyreği) | 10373, 7628 | 86, 11, 122 | |
| Patlangaç dış (kırmızı, Mavi Bekçi çeyreği) | 11862, 5289 | 46, 11, 149 | |
| Patlangaç iç (kırmızı, Kızıl Dikenli çeyreği) | 8659, 11535 | 160, 11, 88 | |
| Patlangaç dış (kırmızı, Kızıl Dikenli çeyreği) | 5991, 11123 | 156, 11, 47 | Baron çukuruna atar (3 blok kaydı) |
| Bal meyvesi, Baron yarısı (6) | öbek merkezleri 3260,11490 / 3841,10370 / 3514,10178 / 4390,9258 / 5295,9500 / 5696,8481 | 162,-4 / 143,7 / 139,0 / 123,16 / 127,32 / 109,39 (en yakın nehir bloğu) | |
| Bal meyvesi, Ejderha yarısı (6) | 11623,3525 / 11175,4292 / 11406,4795 / 10488,5546 / 9328,5376 / 9246,6381 | 14,145 / 27,136 / 36,141 / 50,124 / 48,104 / 66,102 | |

Görsel karşılaştırma: `python araclar/bitki_harita.py --lol` (BitkiHaritaTest çıktısını LoL yönünde, bitkiler işaretli çizer).

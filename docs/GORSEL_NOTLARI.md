# Yetenek görselleri — video notları

Kaynak: leagueoflegends.com şampiyon sayfalarındaki resmi yetenek videoları
(`lol.dyn.riotcdn.net/x/videos/champion-abilities/<id>/ability_<id>_<Q1|W1|E1|R1>.mp4`), 12 Kasım 2026'da
uygulama içi tarayıcıda kare kare (yakınlaştırılmış) incelendi.

**Amaç kopyalamak değil, ilham almak:** şekil, renk, zamanlama ve katman fikrini alıyoruz; dokuları ve efektleri
kendimiz, Minecraft'ın piksel tarzına uygun çiziyoruz. Riot'un dosyalarından hiçbir şey kullanılmıyor.

Yapı taşları (yol haritası 1.3b): **Küre** (kameraya dönük parlayan doku), **Işın** (iki nokta arası kalın akan şerit),
**Yer** (yere yatay çizilen doku), **Duvar** (dikey silindir/şerit), **İz** (solan kuyruk), **Patlama** (kısa animasyonlu
sprite), **Sütun** (gökten inen dikey ışık).

Genel gözlemler:
- LoL efektleri **katmanlı**: parlak, beyaza yakın bir **çekirdek** + doygun renkli bir **hale** + koyu/duman bir **kenar**.
  Minecraft parçacıklarında eksik olan tam bu: tek renk, katmansız.
- **Üç evre** neredeyse her yetenekte var: *atış anı* (kısa flaş), *uçuş/bekleme* (okunaklı şekil), *çarpma* (büyük, kısa
  patlama + yerde kalan iz). Çarpma efekti uçuş efektinden belirgin şekilde büyük.
- **Uyarı (telegraph)** her gecikmeli yetenekte var: önce ince bir çizgi/halka, sonra asıl efekt.
- Renk paleti şampiyon başına 2-3 renkle sınırlı ve tutarlı.

---

## Kara Büyücü (Kara Büyücü, 0045) — mor / siyah / altın

| Yetenek | Videoda | Bizde yapılacak |
|---|---|---|
| **Z Kötücül Darbe** | Atışta asanın ucunda sarı-beyaz + mor yıldız flaşı. Mermi: **siyah çekirdekli, parlak mor kenarlı küre** (oyuncu boyuna yakın), arkasında koyu dumanlı iz. Çarpmada mor patlama. | Küre (siyah merkez → mor hale, hafif nabız) + koyu mor İz + atışta sarı-mor Patlama + çarpmada mor Patlama |
| **X Karanlık Madde** | Bekleme boyunca yerde **ince mavi-mor halka**, içi yavaş yavaş **koyu mora dolar**; gökten koyu zerreler iner. Çarpma: **dev parlak eflatun kubbe, kenarı altın-turuncu**, içinde şimşek çatlakları, yukarıdan altın kıvılcımlar. Sonra yerde **koyu yanık daire** kısa süre kalır. | Yer: halka + içten dolan koyu daire (1,2 sn) → Patlama: eflatun yarım küre (Küre, büyüyüp sönen) + altın kenar halkası → Yer: koyu leke (1 sn solar) |
| **C Olay Ufku** | Önce **ince, kıvrılan mor bir halka**, kalınlaşıp **koyu mor duman halkası** olur. Kafes: yerde **kalın parlayan mor bant**, kenarda **6 koyu mor, hafif kıvrık diken/sütun**, her birinin **ucunda küçük turuncu-altın ışık**. | Gecikmede Yer (dönen ince halka) → kafes: Yer (kalın parlak bant) + Duvar (alçak, yarı saydam mor) + 6 diken (dikey dokulu şerit) + uçlarda turuncu Küre |
| **V İlkel Patlama** | Atışta **büyük mor patlama + beyaz şimşekler**. Mermi: Z'den **büyük, siyah çekirdek + beyaz-mor parlak hale**, etrafında **çıtırdayan elektrik arkları**, arkasında ince koyu çizgi. Çarpma: **mavi-mor şok kubbesi**, koyu zerreler saçılır. | Büyük Küre (siyah merkez, beyaz-mor hale) + titreyen Işın parçaları (şimşek) + İz → çarpmada büyük Patlama + Yer şok halkası |

## Işık Büyücüsü (Işık Büyücüsü, 0099) — beyaz / altın / gökkuşağı

| Yetenek | Videoda | Bizde yapılacak |
|---|---|---|
| **Z Işık Bağı** | Mermi: **küçük parlak beyaz-sarı yıldız**, arkasında **gökkuşağı parıltılı iz**. Köklenen hedefin etrafında **üst üste iki parlayan gökkuşağı halka** (pembe, yeşil, mavi, sarı), kökleme boyunca durur. | Küçük beyaz Küre + gökkuşağı İz → hedefte 2 dikey kayan Halka (gökkuşağı gradyan doku, yavaş döner) süre boyunca hedefi takip eder |
| **X Prizma Kalkanı** | Asa **dönerek** gider-gelir, **iki ucunda beyaz-mavi yıldız**. Kalkan alan herkesin etrafında **altın-turuncu kenarlı, gökkuşağı yansımalı saydam baloncuk**. | Dönen asa: iki uçlu Küre çifti (dönerek) → kalkanlı varlıkta saydam Küre (baloncuk), kalkan bitene kadar |
| **C Işık Kıvılcımı** | Mermi: küçük beyaz-mavi yıldız. Alan: yerde **ince parlak mavi çember** + içinde **yumuşak, dönen beyaz ışık**. Patlama: **pembe-eflatun ve beyaz yıldız patlaması**, sivri ışınlar çemberi doldurur. | Küçük Küre → Yer: ince mavi çember + dönen beyaz ışık dokusu → Patlama: pembe-beyaz yıldız sprite'ı (çember boyunda) |
| **V Son Kıvılcım** | Şarj: asada **beyaz halka** + yol boyunca **ince altın hedef çizgisi**, sonra ince gökkuşağı çizgiler. Ateş: **çok kalın ışın — beyaz çekirdek, bir kenarı sarı-turuncu, diğer kenarı camgöbeği**. Hızla söner, yerde hafif parıltı kalır. | Şarjda: asa ucunda büyüyen Küre + ince altın Işın (uyarı) → kalın Işın (beyaz çekirdek + iki renkli kenar dokusu), 0,4 sn'de genişleyip daralır → Yer: hafif iz |

## Güneş Muhafızı (Güneş Muhafızı, 0089) — altın / turuncu / mavi

| Yetenek | Videoda | Bizde yapılacak |
|---|---|---|
| **X Tutulma** | Etrafında **kalın altın-turuncu güneş halkası (tutulma tacı)**, süre boyunca. | Kahramanın etrafında dikey/yatay parlak altın Halka (Küre değil, halka dokusu), bitince dışa doğru Patlama |
| **C Zirve Kılıcı** | **İnce altın kılıç çizgisi** uçar, hedefte flaş, atılırken altın parıltı. | İnce altın Işın parçası (uçan kılıç) + İz → çarpmada altın Patlama |
| **V Güneş Patlaması** | Gökten **geniş altın-beyaz ışık sütunu**, çarpmada yerde **mavi-mor şok halkası**, sonra soluk mavi daire (yavaşlatma alanı). | Uyarı Yer (altın halka) → Sütun (geniş, altın-beyaz) + Yer şok halkası (mavi-mor, dışa genişler) → soluk mavi Yer |

## Gece Avcısı (Gece Avcısı, 0067) — koyu mor / kırmızı / beyaz

| Yetenek | Videoda | Bizde yapılacak |
|---|---|---|
| **Z Takla** | Yuvarlanırken **küçük koyu duman**; güçlü vuruşta beyaz-mor flaş. | (takla animasyonu var) + koyu duman İz + vuruşta beyaz-mor Patlama |
| **C Kınama** | **Kırmızı-kızıl ok**, kızıl iz; çarpmada beyaz yıldız flaşı; duvara çivilenince **dikey beyaz diken** + hedefin altında pembe-mor halka. | Kızıl ince Işın parçası (ok) + kızıl İz → beyaz Patlama → duvarda dikey beyaz şerit + Yer pembe halka |
| **V Son Saat** | Etrafında **koyu mor aura, kanat gibi gölge**. | Kahramanın arkasında yarı saydam mor kanat dokusu (Duvar, iki parça) + mor hale |

## Kral Muhafızı (Kral Muhafızı, 0086) — altın / mavi

| Yetenek | Videoda | Bizde yapılacak |
|---|---|---|
| **Z Kesin Zafer** | Kılıçta **altın ışık izi**, vuruşta altın patlama. | Kılıç ucunda altın İz (süre boyunca) + vuruşta altın Patlama |
| **C Yargı** | Etrafında dönen **altın-turuncu hilal** (kılıç savurma izi). | Kahramanın etrafında dönen yatay hilal dokusu (Yer'in dikey açılı hâli), 2 tur/sn |
| **V Kralın Adaleti** | Gökten **dev altın kılıç ışığı**, yerde **altın çatlaklar** dışa yayılır. | Sütun (kılıç biçimli doku) + Yer: altın çatlak dokusu (büyüyüp solar) |

## Rüzgar Kılıcı (Rüzgar Kılıcı, 0157) — beyaz / camgöbeği / altın

| Yetenek | Videoda | Bizde yapılacak |
|---|---|---|
| **Z Çelik Fırtına** | İnce beyaz-mavi saplama çizgisi; 3.de kasırga. | İnce beyaz Işın (0,15 sn) ; kasırga: dönen huni Duvar (camgöbeği, akan doku) |
| **X Rüzgar Duvarı** | **Uzun, kıvrık, saydam beyaz-camgöbeği rüzgar perdesi**, altında **altın çizgi**, içinde akan çizgiler. | Duvar (kıvrık şerit, akan rüzgar dokusu, yarı saydam) + altta altın Işın çizgisi |
| **V Son Nefes** | Havadaki hedeflerin etrafında **mavi-beyaz rüzgar baloncukları**, sonra çok sayıda kesik. | Hedef başına saydam Küre (rüzgar) + çapraz beyaz Işın kesikleri (hızlı, çoklu) |

## Kaşif (Kaşif, 0081) — altın / camgöbeği / mor

| Yetenek | Videoda | Bizde yapılacak |
|---|---|---|
| **Z Gizemli Atış** | **Uzun, parlak camgöbeği damla biçimli mermi**. | Uzatılmış Küre (hız yönünde gerilmiş) camgöbeği + kısa İz |
| **X Büyü Akışı** | Altın küre; işaretli hedefin etrafında **sarı-yeşil halka**. | Altın Küre → hedefte Yer halka (sarı-yeşil, süre boyunca) |
| **V Gizemli Ok** | **Dev altın hilal dalga**, arkasında altın kıvılcımlar. | Geniş hilal dokulu Duvar (yatay, harekete dik) + altın parçacık izi |

**İncelenmedi:** Güneş Muhafızı Q, Rüzgar Kılıcı E, Kaşif E, Gece Avcısı W (pasif) — basit efektler, motor hazır olunca bakılabilir.

## Parti 8 — Buz Okçusu, Alev Lordu, Derin Dalgıç

Resmi videolar bu partide incelenmedi (yalnız yetenek açıklamalarından tasarlandı); renkler özgün.

| Yetenek | Bizde |
|---|---|
| **Buz Okçusu** pasif / normal vuruş | Beyaz uçlu mavi buz oku (`STIL_BO_OK`); yavaşlayan hedefin ayağında buz dikenleri (`STIL_BO_BUZ`) |
| Korucu Odağı | Gövdede ters dönen iki mavi rüzgar halkası (`STIL_BO_ODAK`), sağanakta oklar büyür |
| Ok Yağmuru | Koni hâlinde 7-11 buz oku; isabette kristal kırığı (`STIL_BO_PATLAMA`) |
| Şahin Atışı | Kanat çırpan mavi ışık şahini (`STIL_BO_SAHIN`), varışta yerde soluk göz halkası (`STIL_BO_GOZ`) |
| Büyülü Kristal Ok | Dev kristal, akan buz izi, çevresinde dönen kar taneleri (`STIL_BO_KRISTAL`); hedef buz kabuğuna girer (`STIL_BO_DONMUS`) |
| **Alev Lordu** Kavurma | Kuyruklu ateş topu (`STIL_AL_KAVURMA`) |
| Alev (yanma) / 3 yığın | Gövdede yığın sayısı kadar alev dili (`STIL_AL_YANMA`); 3 yığında daralan alev halkası (`STIL_AL_HALKA`) |
| Alev Sütunu | Yerde kızaran rün halkası (`STIL_AL_UYARI`), ardından yükselen ateş sütunu (`STIL_AL_SUTUN`) |
| Yangın | Elden hedefe kısa alev tüpü (`STIL_AL_ISIN`) + yayılma yarıçapında patlama |
| Alevler Fırtınası | İki ters dönen halkalı ateş küresi (`STIL_AL_SEKME`) |
| **Derin Dalgıç** Tarama Halatı | Dönen demir çapa + zincir izi (`STIL_DD_CAPA`), isabette çapa zinciri (`STIL_DD_ZINCIR`) |
| Sarsan Darbe | Ayakta zincirli halka (`STIL_DD_KOK`) |
| Titanın Gazabı | Gövdede dönen su kabuğu (`STIL_DD_KALKAN`), vuruşta su sıçraması |
| Girdap | Yerden fışkıran üç su halkası (`STIL_DD_DALGA`) |
| Derinlik Bombası | Yerde ilerleyen kabarcık + çatlak (`STIL_DD_SOK`), patlamada su gayzeri (`STIL_DD_PATLAMA`) |

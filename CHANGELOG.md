# Sürüm Notları / Changelog

Biçim: [Keep a Changelog](https://keepachangelog.com/tr/1.1.0/) benzeri; sürümler `gradle.properties` → `version`.
0.19.0 ve sonrası git geçmişinden, öncekiler [yol haritasından](docs/YOL_HARITASI.md) derlendi (tarihleri kayıtlı değil).
Yayın sürümleri `-alpha` ekiyle yüklenir (ör. `0.35.0-alpha`).

## [Yayımlanmamış]

## [0.74.0] — 2026-12-13
### Eklendi
- **Mermi göstergesi (Jhin, Graves):** yetenek sırasının üstünde kalan mermiler simgeyle görünür; şarjör dolarken
  "Yenileniyor N sn" yazısı ve dolan bir çubuk çıkar. Jhin'in dördüncü (kritik) mermisi sıradayken ekranın iki yanında hafif
  kırmızı bir uyarı belirir (görünüm ayarlarından kapatılır: "Son mermi uyarısı", varsayılan açık). Jhin'in ultisinde
  (Büyük Final) atışlar sol tıkla yapılır.
- **Son vuruş göstergesi:** bir düz vuruşunla ölecek kadar canı kalan rakip minyonun can çubuğu beyaz olur (LoL'deki gibi;
  minyon zırhı, ölümcüllük, eşyaların kalıcı isabet hasarı ve destek eşyasının infazı hesaba girer, kritik ve geçici
  güçlendirmeler girmez). Süper minyonda ve orman canavarlarında yok. Yalnız sende görünür; görünüm ayarlarından kapatılır
  ("Son vuruş göstergesi", varsayılan açık).
- **ARAM botları paket toplar, Kar Topu atar:** ARAM'da canı azalan bot yakındaki hazır sağlık paketine gider (paket rakip
  kulesinin altındaysa, yolda rakip varsa ya da canı yerindeyse gitmez). Botlar Sıçrama + Tuttur alır, rakibe Kar Topu atar;
  isabetten sonra yalnız canı yerindeyse, hedef kule altında değilse ve sayıca az değilse ona atılır. Ölünce alışveriş yapar,
  ARAM'da işe yaramayan orman ve totem eşyalarını almaz.
- **Yeni şampiyon: Sylas (75.):** zincirlerini silaha çeviren büyücü. Kırbaç Zincir (kesişen iki zincir, ardından patlama),
  Kral Katili (hedefe atılıp vurur, yaralıyken daha çok iyileşir), Firar / Kaçır (atılma; tekrar basınca zincirle düşmana
  çekilip havaya kaldırır), pasifte her yetenekten sonra zincir savuran güçlü vuruşlar. Ultisi Gasp rakip bir şampiyonun
  ultisini çalar: 90 sn içinde bir kez, Sylas'ın kendi gücüyle kullanılır. 3B model, ikonlar ve skin özgün.
- **Mermi ve ışında takım işareti (Ar-Ge 27, altıncı tur):** yön atışı mermilerinin çevresinde ince bir halka, ışınların iki
  yanında ince bir şerit kimin olduğunu gösterir: dostunki mavi ve düz, rakibinki kırmızı ve kesikli (renk körü ayarında turuncu).
  Normal vuruşta ve hedefe kilitli mermide işaret yok. Uzayan ışında şerit ışınla birlikte uzar. Görünüm ayarlarında kendi
  aç/kapa satırı var ("Mermi ve ışında takım işareti", varsayılan açık); "takım renkli alan kenarı" ayarı yalnız yer alanının
  kenarını yönetir (onu daha önce kapatan oyuncu işaretleri yeniden görür, istemezse yeni satırdan kapatır).
- **Nexusun baş üstünde can çubuğu:** kule ve inhibitördeki gibi, takım renginde ve can azaldıkça kısalır; nişangâh
  çubuktayken tıklayınca Nexus'a vurulur.
### Düzeltildi
- **Üst üste binen yetenek alanları zemini boyuyor:** aynı yere binen birkaç alan yeteneğinin toplam koyuluğuna tavan kondu;
  kalabalık savaşta zemin artık tek renge boyanmıyor. Rakibin alanı dostunkinden daha az solar, takım kenarı hiç solmaz.
- **Saydam dostun silahı:** kameraya çok yakın dost yarı saydam çizilirken elindeki silah katı kalıyordu; silah da artık
  gövdeyle aynı saydamlıkta.
- **ARAM'da Sihirdar Vadisi adı:** Uluyan Uçurum'a girişte, alan uyarılarında, `/vadi durum` ve `/vadi git` mesajlarında,
  kurulumda ve yerleştirme kalıbında artık haritanın kendi adı ("Uluyan Uçurum" / "the Howling Abyss") yazıyor.
- **ARAM kuleleri LoL'deki gibi güçlenir:** kulelerin zırhı ve büyü direnci ilk 8 dakikada artar (dış ve nexus kulesi 60 → 81,
  inhibitör kulesi 63 → 84; dış kule 12:00'de yine 40'a iner). İnhibitör ve nexus kulesinin saldırı gücü dakikada +15 yerine
  +12 artar, en yükseğe 15:00'te ulaşır.
- **ARAM ödülleri LoL'deki gibi:** şampiyon ödülü 180'den başlar, öldürme ve asist altınıyla birikir (en çok +600), ölünce
  sıfırlanmaz, adım adım düşer; asist her zaman 90 altın getirir (asistçilere bölünür); ilk kan ödülü %50 artırır; oyunun ilk
  dakikalarında bütün ödüller yarıdan başlar, 3:30'da tama çıkar. Minyon deneyimi (64/32/94/100) ve süper minyon altını (45)
  ARAM değerlerinde.
- **ARAM'da totem yok:** LoL'deki gibi totem yuvası boş başlar; Gizli Totem, Kâhin Merceği, Uzak Görüş ve Kontrol Totemi
  dükkânda alınamaz.
- **ARAM dükkânı ayrılmış sunucuda:** sunucuya bağlı oyuncunun dükkânı ve eşya listesi ARAM maçında ARAM verisini gösterir
  (önce yalnız tek oyunculu dünyada doğruydu).

## [0.73.0] — 2026-12-13
### Eklendi
- **Can çubuğuna bakarak nişan, uzun menzil:** elinde 40 bloktan uzun menzilli hedefli bir yetenek hazırsa (ör. Caitlyn'in
  Kozunu Oyna'sı, 62 blok) rakip şampiyonların adı ve can çubuğu o menzile dek görünür ve çubuğa bakarak yetenek atılabilir.
  Menzil dışındaki rakibe yine atılamaz.
- **Duvar arkasındaki rakibe hedefli yetenek:** takımının gördüğü ama arada duvar olduğu için senin göremediğin rakip, menzili
  ona yeten hedefli yeteneğin hazırken soluk bir ad/can çubuğuyla belirir; ona bakarak hedefli yetenek ve sihirdar büyüsü
  atılır (LoL'deki gibi: görüş varsa duvar engel değil). Sisteki, çalıdaki ya da görünmez rakip hiç belirmez, hedef alınamaz.
  Normal vuruş duvar arkasına gitmez; çizgi yetenekler soluk çubuğa bakarken baktığın yöne gider (duvara gömülmez).
### Düzeltildi
- **Çubuk nişanında rakip önceliği:** nişangâhın altında dostun ve rakibin çubuğu üst üsteyken normal vuruş artık rakibi seçer
  (öndeki dost minyonun çubuğu yüzünden tık boşa gitmez); minyon, canavar ve kule çubuklarında hedefli yetenek de önce rakibi alır.
- **Eşya etkinlerinde çubuk nişanı:** hedefli eşya etkinleri (Kıvılcım Kılıcı'nın Şimşek'i, Arındırıcı Lütuf, Şövalye Andı)
  nişangâh hedefin can çubuğundayken de onu seçer.

## [0.72.0] — 2026-12-13
### Eklendi
- **Can çubuğuna bakarak nişan:** nişangâh bir şampiyonun baş üstü yazısının / can çubuğunun üstündeyken hedefli yetenekler,
  sihirdar büyüleri ve normal vuruş o şampiyonu seçer; rakibin çubuğuna bakarken atılan çizgi yetenek başının üstünden geçmez,
  gövdesine gider. Nişangâhta bir gövde varsa öncelik yine ondadır. Yalnız görülen şampiyonda çalışır (sis kuralı aynı).
- **Minyon, canavar ve kule çubuğuna bakarak nişan:** nişangâh bir minyonun, orman canavarının (epikler dahil), çağrılan
  birimin ya da kule / inhibitörün can çubuğundayken tıklayınca ona vurulur (son vuruş kolaylaşır); Çarp gibi hedefli büyü ve
  yetenekler de onu seçer. Şampiyonun adı/çubuğu her zaman önce gelir. Bu çubuklarda çizgi yetenek yön değiştirmez: minyon
  dalgasının arkasındaki şampiyona atılan yetenek minyona sapmaz.
- **Caitlyn, Kafadan Vuruş nişanı:** Yordle Kapanı'na basan ya da 90 Kalibre Ağ'a yakalanan hedefin başında altın bir nişangâh
  belirir (yalnız Caitlyn görür): uzaktan, yük harcamadan Kafadan Vuruş atılabilecek süre boyunca durur, vurunca kalkar.

### Düzeltildi
- **Sihirdar Vadisi: üs ağzındaki kuleler koridoru kapatıyor (Ar-Ge 27, dördüncü tur):** alt koridorun iki inhibitör kulesiyle
  mavinin üst inhibitör kulesinin menzili, kule ile üs duvarının ucu arasında 1-2,5 blokluk bir boşluk bırakıyordu: koridordan
  kuleye vurulmadan inhibitörün yanına yürünüyordu. Bu üç kulenin menzili koridor boyunca biraz uzatıldı (diğer yönlerde LoL'ün
  750 birimi kalır; menzil göstergesi de aynı şekli çizer). Diğer bütün koridor kuleleri ölçüldü, kendi koridorlarını zaten kapatıyor.
- **Savaşta efektler daha okunur (Ar-Ge 27, dördüncü tur):** kameranın dibindeki takım tozu artık kameraya yaklaştıkça
  seyrelir ve küçülür, uzaktaki toz aynı kalır. Kameranın içinde ya da hemen yanında durduğu büyük yer alanları (Kayle'nin
  kalkanı, Ziggs'in ultisi gibi) ekranı kaplayınca dolgusu incelir; alanın takım renkli kenarı yerinde ve net kalır. Gökyüzüne
  yükselen ışık sütunları (Viktor'un yıldırımı gibi) artık bembeyaz değil, kendi renginde görünür. Ayarlar
  `gorunum.json → efektOkunurlugu`.
- **Baş üstü yazılar sağa sola kaymıyor (Ar-Ge 27, ikinci tur):** şampiyonun adı ve can çubuğu artık kendi sütununda kalır
  (yalnız yukarı çıkar), yerini ancak gerçekten çakışınca değiştirir ve yeni yerine yumuşakça geçer. Eskiden her karede
  yeniden yerleşiyor, kalabalıkta sürekli yana sıçrıyordu.
- **Can çubuğu yazıyla aynı hizada:** çubuk, seviye kutusu ve kitle kontrolü çubuğu ekrana hizalı çizilir; yukarıdan bakınca
  ya da ekranın kenarında çubuk çapraz dönmez. Şampiyon adı çubuğa yapışmaz (arada boşluk). Kule/inhibitör çubukları da öyle.
- **ARAM'da ikinci kule köprüyü kapatıyor:** inhibitör kulesi dış kule gibi köprüye göre ayarlı menzil aldı (17,4 blok; LoL'ün
  750 birimi düz dairede köprünün kenarından yürüyen kulenin yalnız 6 blok önünde vuruluyordu, şimdi 12,8 blok).


## [0.71.0] — 2026-12-12
### Değişti
- **Savaş okunabilirliği (Ar-Ge 27, birinci tur):** kalabalık savaşta ekran artık beyaza boğulmuyor. Efekt parlaklığına ekran
  genelinde tavan geldi; büyük yer alanları dolu parlak disk yerine soluk dolgu + belirgin kenarla çiziliyor (yetenek biçimleri aynı).
- **Alan kimin:** yer alanlarının kenarı takım rengiyle çizilir: dostunki ince mavi, rakibinki kalın kesikli kırmızı. Dost efektleri
  varsayılan olarak kısılmaz.
- **Can çubukları ve adlar:** baş üstü çubuk, ad ve kitle kontrolü yazısının ekrandaki boyu sınırlı (yakında dev, uzakta okunmaz
  olmuyor); kalabalıkta çubuklar üst üste binmeden yerleşir (önce rakip şampiyonlar); çubuğun üstünde yalnız şampiyon adı yazar;
  minyon çubukları küçük ve ince; rakip çubuğu köşe işaretiyle de ayrışır.
- **Yakındaki dost yarı saydam:** birinci şahısta çok yakındaki dost şampiyon ve dost minyon görüşü kapatmaz; rakip hep katıdır.
- **Hasar sayıları:** aynı hedefe art arda gelen vuruşlar tek sayıda toplanır, ekranda aynı anda en çok 12 sayı kalır.
- **Arayüz:** ARAM'da harita kutusu köprünün oranında ince şerit; kule hedef uyarısı tam ekran kırmızı kenar yerine amber köşeler;
  ölüm duyurusu ekranın üstünde küçük şerit.
### Eklendi
- **Kendi durum uyarıları:** hasar alınca kısa kırmızı kenar parlaması, can %30'un altındayken atan kenar, kitle kontrolü altındayken
  nişangâhın altında ikonlu ve süreli gösterge, hasarın geldiği yönü gösteren yay (yalnız görebildiğin kaynaklar için; sisteki ya da
  görünmez rakibin yönü gösterilmez).
- **Görünüm ayar ekranı** (`/mineleague gorunum`, İngilizcede `/mineleague display`; nişan ayar ekranındaki düğmeden de açılır):
  efekt yoğunluğu, dost efekt yoğunluğu, alan kenarında takım rengi, yakın dost saydamlığı, çubuk üstü ad, hasar sayıları, kenar
  uyarıları, hasar yönü ve renk körü paleti (rakip turuncu).

## [0.70.0] — 2026-12-11
### Eklendi
- **Yeni şampiyon Viego (Parti 24, 3B modelli, kaynaksız):** katılım aldığı rakip şampiyonun hortlağını sarıp bedenine giren Kralın Hükmü
  (10 sn boyunca hedefin Q/W/E'si, normal vuruşu ve eşyaları; kendi Kederli Yürek'i bedelsiz, kullanınca bedenden çıkar), saplayıp
  işaretleyen ve işaretli hedefe iki kez vuran Mahvolmuş Kralın Kılıcı, basılı tutup atılan sersemletici Hortlağın Dişleri, duvarın
  çevresine yayılan siste kamuflaj + hız veren Ecel Yolu, ışınlanıp en yaralı rakibe eksik canına göre vuran Kederli Yürek.
- **Ortak ödünç kit yapısı (`champion/KitOdunc`, `Kalinti`):** bir şampiyon başka şampiyonun kitini süreli kullanabilir; bitince ya da
  ölünce ödünç kitin bütün durumu (yük, form, çağrılan birim, kanal) temizlenir. Bütün şampiyonlarla taranır (Parti24ViegoTest).
- **Viego LoL ile birebir:** Ecel Yolu'nun sisi çarptığı duvarı sarar (çarpma noktasından iki yöne duvar boyunca yayılır, köşeyi
  döner, arazi parçasının arkasında buluşur; duvarın içinden geçmez); Q'nun sarma süresi saldırı hızıyla kısalır; Q pasifinin can
  yüzdesi vuruştan önceki candan; ikinci vuruş kritik vurabilir ve ele geçirmede isabet etkisi tetiklemeyen ek hasara döner;
  ele geçirme bitince ödünç şampiyonun yeteneklerinden gelen süreli bonuslar hemen düşer (kalkan kalır); ölüm özetinde ele
  geçirmedeki hasar Viego'nun adına, satırlar kullanılan yeteneğin kendi adıyla yazılır.
- Ortak `champion/HucreAlani`: duvarı izleyen, zamanla yayılan hücre kümesi alanı (sis, duvar boyu etkiler).
- Antrenman kuklası artık varsayılan olarak hortlak bırakmaz (LoL); deneme için `config/sampiyonlar.json` → `kuklaOlumPasifleri`.

## [0.69.1] — 2026-12-11
### Eklendi
- **Sesli spiker (Ar-Ge 25 P1):** maç duyuruları (öldürme, idam, ilk kan, çoklu öldürme, seriler, seri kesme, katliam, kule,
  inhibitör, ejder, Kadim Ejderha, Baron) artık spiker tarafından okunur; oyun Türkçeyse Türkçe, değilse İngilizce. Yeni sesli
  anonslar: Sihirdar Vadisi'ne hoş geldin, minyonlara 30 saniye, minyonlar harekete geçti, ilk kule, inhibitör yeniden doğdu ve
  maç sonunda **Zafer! / Bozgun.** Seçenekler → Müzik ve Sesler → Arayüz ile kısılır. Sesler yapay zekâ ile üretildi (ElevenLabs).

## [0.69.0] — 2026-12-11
### Eklendi
- **Yeni şampiyon Ekko (Parti 23, 3B modelli):** üçüncü vuruşta patlayıp Ekko'yu hızlandıran Z-Kapsülü Rezonansı, gidip yavaşlatan
  alana açılan ve geri dönen Kurmalı Kapan, 3 sn sonra açılan, içine girince sersemletip kalkan veren Paralel Yakınsama
  (pasifi: canı azalan hedefe kayıp cana göre ek hasar), atılıp sonraki vuruşta hedefin yanına ışınlanan Zaman Sıçraması ve 4 sn
  önceki yerine dönüp çevresine hasar veren, kaybedilen cana göre iyileştiren Kronokırılma (geçmiş yerini yalnız Ekko görür).
- Ortak `ZamanKaydi`: birimin son birkaç saniyelik konum/can kaydı (geri sarma yetenekleri için).

- **Yeni şampiyon Akali (Parti 23, 3B modelli, enerji):** Suikastçının Damgası (yetenek isabetinde halka; dışına çıkınca güçlü kama vuruşu), ucu yavaşlatan Beş Nokta Saldırısı, içinde görünmez olunan ve enerji veren Alacakaranlık Perdesi (saldırı ve alınan hasar kısa süre açığa çıkarır, rakip kulesi görür), geri taklalı işaretleyen Çevik Silah + işarete ikinci atılma, iki aşamalı Kusursuz İnfaz (ikincisi eksik cana göre artar).
- Görünmez rakip artık rakip kulesinin menzilinde nişanla seçilebilir ve otomatik saldırıya açıktır (kule gerçek görüşü yalnız sisi değil hedef seçimini de bozar).

- **Yeni şampiyon Rengar (Parti 23, 3B modelli):** çalıdan ya da Av Heyecanı kamuflajından hedefe sıçrayan Görünmez Yırtıcı ve
  her yetenekte biriken Vahşet (4 yükte Q/W/E güçlenir), ilk vuruşu ek hasarlı Yabani, gri canı iyileştiren Savaş Kükremesi,
  yavaşlatan (güçlüsü kökleyen) Bola Atışı, kamuflaj verip en yakın rakibi açığa çıkaran Av Heyecanı.
- Ortak `SicramaVurusu`: normal vuruş yerine hedefe sıçrayıp değince vuran saldırı.

## [0.68.0] — 2026-12-11
### Eklendi
- **Yeni şampiyon Pantheon (Parti 22, 3B modelli):** Fani Dirayeti (5 yükte güçlenen sonraki yetenek), dokununca saplanan / tutunca fırlatılan Meteor Mızrağı (infaz), hedefe atılıp sersemleten Kalkan Hücumu, baktığı yönden gelen hasarı engelleyen Siperli Saldırı, haritadan seçilen yere inen Gökkubbenin Çöküşü.
- **Özgün arayüz sesleri (Ar-Ge 25 P2):** dükkân al / sat / geri al, eşya dönüşümü, son vuruş altını, öldürme ödülü, seviye
  atlama, yetenek yükseltme, "hazır değil", 4 ping ailesi, kule seni hedef aldı ve menzil dışı artık modun kendi seslerini
  çalar (bilgisayarla sıfırdan sentezlendi, dış kaynak yok). Hepsi Seçenekler → Müzik ve Sesler → **Arayüz** kaydırıcısıyla
  kısılır; seviye atlama sesini artık yalnız atlayan duyar.

### Düzeltildi
- **Tibbers (Annie R) LoL'e çekildi:** öfkeli 5 vuruşun saldırı hızı artık sırayla söner (hepsi en hızlıyla atılıyordu), intikam öfkesinde ayı 4 kat hızla koşmuyor, minyonu sersemletmek ayıyı öfkelendirmiyor; ayı her çağrılışta öfkelenir ve Annie ölünce kaybolmaz. Can 1275-4000 (+%150 bonus can), pençe 30/50/70, aura saniyede 10/15/20 (LoL 16.24).
- **Çağrılan birimlerin can çubuğu:** Tibbers, Elise'in örümcekleri, Malzahar'ın Hiçlik yaratıkları, Heimerdinger taretleri ve
  Zyra bitkileri artık başlarında takım renginde (dost mavi, rakip kırmızı) can çubuğuyla görünür; sisteki rakip yoldaş gizlenir.
- **Çağrılan birim sesleri:** Elise'in örümcekleri artık ayı sesi çıkarmaz; ses birime göre (örümcek, ayı, Hiçlik yaratığı,
  taret metal sesi, bitki yaprak sesi).

## [0.67.0] — 2026-12-06
### Eklendi
- **Yeni şampiyon Sett (Parti 22, 3B modelli):** sol / sağ yumruk sırası ve eksik cana bağlı yenilenme, iki güçlü vuruş, İnat
  biriktirip kalkan + orta çizgisi gerçek hasarlı dev yumruk, iki yandakileri çarpıştıran çekiş (sersem / yavaş), şampiyonu
  kavrayıp taşıyarak yere çarpan ulti.
- **Yeni şampiyon Vi (Parti 22, ormancı, 3B modelli):** basılı tutup yüklenen Duvar Delen atılması, üçüncü vuruşta azami
  canın yüzdesini vuran Ezici Darbeler, iki yüklü Yılmaz Güç konisi, hedefe kilitlenip havaya kaldıran Son Uyarı; isabette
  Patlama Kalkanı.
- **Yeni şampiyon Malzahar (Parti 22, 3B modelli):** Hiçlik'in Çağrısı (iki geçit arası susturan dalga), Hiçlik Sürüsü (yetenek atışlarıyla biriken yüklere göre 1-3 Hiçlik Haşeresi), Lanetli Kehanet (ölünce sıçrayan süreli hasar), Ölümün Pençesi (bastırma + negatif enerji alanı), Hiçlik Geçişi pasifi (%90 hasar azaltma + KK bağışıklığı); 3B model ve asa.
- **Etki çubuğu:** Orta görevi (+%8 bonus SG/YG), Orman görevi hızı ve antrenman modu artık güçlendirme olarak görünür.
### Kaldırıldı
- Kullanılmayan "Güçlendirilmiş Geri Çağırma" etkisi ve eski seçim süresi ayarları (`macSecimSuresi`, `mcBotSecimSuresi`).
### Düzeltildi
- Eşya aramasında eksik LoL adları (ör. World Atlas) eklendi.

## [0.66.0] — 2026-11-30
### Değişti
- **Adlar LoL'deki gibi:** şampiyon, yetenek, pasif, eşya ve rün adları iki dilde resmî LoL adları (iç kimlikler, dünyalar ve kayıtlar aynı).
### Düzeltildi
- Gerçek hasar artık zırh/büyü direnci ya da hasar azaltmalarıyla azalmıyor.
- Büyü kalkanı kontrolü yan etkisiz; kendini yavaşlatan beş şampiyon (ör. dönerken yavaşlayanlar) bu yavaşlamadan dolayı kalkanını harcamıyor.
- Ölü (izleyici) oyuncuda süren eşya, rün ve ejderha ruhu etkileri duruyor; yanma ve bastırma ölünce siliniyor.
- Öldürücü darbede ölüm özetindeki hasar 0 görünmüyor.
### İç yapı
- Kitle kontrol öznitelikleri yalnız değer değişince yeniden yazılır (daha az ağ trafiği); sis ışını duvar ve çalıyı tek geçişte tarar.

## [0.65.1] — 2026-11-30
### Eklendi
- **Dükkânda tanıdık adla arama (yalnız kendi sunucumuzun jar'ında):** eşyalar alışılmış adı ve kısaltmasıyla da bulunur; ekranda
  özgün ad görünür. Seçim ekranında 15 yeni şampiyonun bu araması eksikti, eklendi. Herkese açık sürümde arama özgün adlarla çalışır.

## [0.65.0] — 2026-11-30
### Eklendi (yalnız LoL kopyası, `lol` seti; Ironvale'e girmez)
- **On beş yeni şampiyon (Parti 17-21), hepsi 3B modelli:**
  - Parti 17: Dört Kurşun (4 kurşunluk şarjör, kanallı koni ulti), Saçma Haydut (saçma konisi atan ormancı),
    Kart Falcısı (üç renkli kart, seçilen yere ışınlanma).
  - Parti 18: Rüzgar Perisi (dolan hortum, kalkan, iyileştiren kasırga), Mantra Bilgesi (ultisiyle güçlenen küre / bağ /
    kalkan), Yeminli Mızrak (vuruş sonrası atılma, saplanan mızrakları sökme, yeminli dostu fırlatma).
  - Parti 19: Diken Bahçıvan (tohumları savaşan bitkilere çeviren bahçıvan), Dişli Profesör (taret kuran, roket ve şimşek
    bombası atan mucit), Fener Ustası (normal vuruşlardan kaçınan fenerli usta).
  - Parti 20: Boşluk Avcısı (yalnız hedefe ağır pençe, görünmezlik; 6/11/16'da seçilen evrimler), Boşluk Gezgini (plazma
    yükü, füze yağmuru; bonus stat eşiğiyle kendiliğinden evrim), Demir Mucit (parçayla evrilen savaş büyücüsü,
    yönlendirilebilir fırtına). Evrim seçim ekranı: Y. Boşluk Avcısı / Gezgini evrimleri görünüşü değiştirir.
  - Parti 21 (dönüşüm): Vahşi Cadı (mızrak, kapan ve iyileştirme ↔ puma), Örümcek Kraliçe (zehir, koza ve patlayan yavru ↔
    yavrularıyla örümcek), Çekiç Mucit (çekiç ↔ top). R formu değiştirir; HUD öbür formun beklemelerini de gösterir.
- Botlar yeni şampiyonları kendi kurallarıyla oynar (Dört Kurşun ultiyi yalnız rakip görünce açar, Kart Falcısı kartı
  duruma göre seçer ve ışınlanır, dönüşümlüler formu duruma göre değiştirir).
### İç yapı
- Yeni ortak parçalar: normal vuruş şarjörü (`Cephane`), uzak yere ışınlanma (`UzakIsinlanma`), iki birim arası ip (`Bag`),
  yerleşik birim (`YerlesikBirim`: hareketsiz, süreli, sayılı taret / bitki), kalıcı yetenek güçlenmesi (`YetenekEvrimi`),
  iki form (`Donusum`), şampiyona özel bot kuralı kancası (`BotKurali`), `Hedefleme.yalnizMi`; ultisi 1. seviyede başlayan
  şampiyon için json `ultiSeviyeleri`.
- MineLeague artık ayrı depoda (Ironvale'den ayrıldı); bu sürüm yalnız LoL setinden derlenir.

## [0.64.0] — 2026-11-26
### Değişti (Ironvale terimleri ve adları)
- **Harita ve canavarlar yeni adlarla:** Demir Vadisi / Iron Vale (eski Sihirdar Vadisi); Kolos / Colossus (Baron),
  Sentinel (İngilizcede Herald; Türkçesi Gözcü), Larva, River Crab, Kara Kıymık; Ateş / Fırtına / Zehir Ejderhası
  (Fire / Storm / Venom Drake), Ancient Dragon. İngilizce harita komutu artık `/vale` (Türkçe `/vadi` aynı).
- **Rün ağaçlarının Türkçe adları:** İncelik, Egemenlik, Büyü Sanatı, Metanet, Sezgi.
- **Altı şampiyonun adı değişti:** Alacakaranlık Avcısı / Dusk Stalker, Örtülü Keşiş / Veiled Monk, Kış Yayı / Winterbow,
  Fener Gardiyanı / Lantern Jailer, Piston Yumruk / Pistonfist, Gezgin / Wayfarer. Yetenekleri ve sayıları aynı.
- Oynanış 0.63.0 ile aynı; dünyalar, kayıtlar ve ayarlar aynen çalışır.

## [0.63.0] — 2026-11-26
### Değişti (ad: Ironvale)
- **Modun yeni adı Ironvale** (eski adı MineLeague). Mod listesinde, sürüm uyarılarında, gizlilik ve geri bildirim
  metinlerinde yeni ad görünür. Yardım komutu artık **`/ironvale`** (kısaca `/iv`); `/mineleague` ve `/ml` kalktı.
- Sayfalar: modrinth.com/mod/ironvale, curseforge.com/minecraft/mc-mods/ironvale, github.com/chuckreis31/ironvale.
- Dünyalar, maç kayıtları ve ayarlar aynen çalışır (iç adlar değişmedi).
### İç yapı
- Ortak motor + içerik setleri (`icerik/ozgun`, `icerik/lol`; Ar-Ge 20). Bu sürüm özgün setten derlendi; oyun içeriği
  0.62.0 ile aynı. LoL adıyla şampiyon arama kalktı (yalnız özgün adlar).
- Yıkılan kule/inhibitör/Nexus patlaması ortak bir görselle çizilir (görünüm aynı).

## [0.62.0] — 2026-11-25
### Değişti (adlar)
- **Yetenek, eşya ve rün adları özgün:** 51 şampiyonun 255 yetenek/pasif adı, 209 eşya ve 62 rün iki dilde de yeni adlar aldı
  (ör. Acemi Kılıcı / Recruit Blade, Servet İksiri / Elixir of Fortune). Açıklamalarda ve mesajlarda geçen eski adlar da değişti.
- **Açıklamalardaki Riot terimleri:** eşya/rün pasiflerinin LoL'e özgü adları (Spellblade, Grievous Wounds, Noxian...) özgün karşılıklarıyla değişti.
- Sayılar ve mekanikler aynı; şampiyon adları ve Nexus/Baron/Sihirdar Vadisi gibi oyun terimleri değişmedi.

## [0.61.0] — 2026-11-22
### Düzeltildi (botlar)
- **Bot Ağıt Hortlağı ultisini atıyor:** güvendeyken haritanın her yerinde görünen, ölecek rakibe (ya da birkaç az canlı
  rakibe); hortlakken kaçmaya çalışmaz, ultisini hemen atar. Kanal boyunca yerinde durur, yakın dövüşte kanala girmez.
### Değişti (Birlik Halinde hedef seçimi)
- **Hızlı atışta (N) ekransız:** Birlik Halinde nişanındaki dost şampiyona gider; nişanda kimse yoksa hedefi oyun seçmez,
  dost portreleri açılır.
- **Göstergeli modda harita yerine portreler:** dünya görünürken yalnız takım arkadaşlarının portreleri ve canları gelir;
  tıkla seç, sağ tık / Esc vazgeç.

## [0.60.0] — 2026-11-22
### Değişti (harita boyu ultiler)
- **Kristal Ok ve Gizemli Ok haritayı boydan boya geçer:** menzil 120 → 416 blok (haritanın uçtan uca 405 blok ölçüsü + 10).
- **Harita boyu ultiler haritadan çıkmaz:** Kristal Ok, Gizemli Ok, Mega Roket ve Şafak Gölgesi dış görünmez duvarda biter,
  minimapteki yol da orada kesilir. Haritanın içindeki bariyerlerde sönmezler.
- **Uzun mermi yolunun üstündeki uzak oyuncuya da görünür** (eskiden atış noktasına 96 bloktan uzaktaysa hiç görünmüyordu);
  minimapte ulti yolu haritanın en ucunda dururken de çizilir.
- **Sis:** takımsız izleyiciye, sisten atılıp harita alanının dışına çıkan merminin görseli gitmez (atanın yerini veriyordu).
### Düzeltildi (Işınlanma ve evrensel yetenekler)
- **Evrensel hedefi artık sen seçiyorsun:** maçta Işınlanma, Birlik Halinde (Denge Bekçisi R), Mega Cehennem Bombası,
  Şahin ve Kurtuluş haritayı açar; oyun hedefi kendi seçmez, vazgeçersen bekleme ve bedel harcanmaz.
- **Botlar Işınlanma kullanıyor:** üste işi biten bot koridorunun en öndeki güvenli dost kulesine (10:00'dan sonra
  minyonuna da) ışınlanır.
- **Minimapte ulti yolu:** Mega Roket, Kristal Ok, Gizemli Ok ve Şafak Gölgesi nişan alınırken gidecekleri yol ve menzil
  sonu minimapte görünür. Bu mermiler yatay gider ve tepedeki / nehirdeki hedefe de değer; Şafak Gölgesi kayada sönmez.
### Düzeltildi (takım paneli)
- **Ölü şampiyonun portresi tanınıyor:** gri ama yüzü seçiliyor, yeniden doğma sayacı portrenin alt kenarında.
- **Tab tablosu kapanmıyor:** Tab açıkken takım portreleri gizlenir, dar ekranda minimap da tablonun altında kalır.
### Düzeltildi (Vadi alanı, Ar-Ge 18 F)
- **Vadi'de iskelet at ve başka yaratık yok:** fırtına tuzağı, olay ve dönüşümle alanda yaratık doğmaz (maç yokken de);
  maç başında kalanlar ve sonradan girenler dışarı taşınır ya da silinir, maçta yetenek ve normal vuruşla hedef alınamaz.
### Değişti (botlar, Ar-Ge 18 G)
- **Botlar role/şampiyona göre sihirdar büyüsü alır** (eskiden hepsi Sıçrama+Tutuştur): Üst Sıçrama+Işınlan, Orman Sıçrama+Çarpma, Orta Sıçrama+Tutuştur, Alt Sıçrama+Şifa, Destek Sıçrama+Tutuştur; şampiyon istisnaları `botlar.json → buyuSecimi`. Botlar canı azken Şifa/Bariyer/Hayalet, yakında zayıf rakibe Bitkinlik de kullanır (Arındır botlarca henüz kullanılmaz).
### Düzeltildi (sis, Ar-Ge 18 H)
- **Tab'da rakip son görüldüğü hâliyle:** rakibin eşyaları, seviyesi ve CS'i takımın onu son gördüğü andaki gibi görünür
  (LoL); görüşe girince yenilenir. KDA, skor, ölüm sayacı ve büyü seçimi açık kalır.
### Değişti
- Takım paneli yatay: kendi takım minimapin hemen üstünde yan yana, ölü rakipler bir üst sırada (Ar-Ge 18 I).

## [0.59.0] — 2026-11-22
### Eklendi (arayüz, Ar-Ge 17 A)
- **İstatistik kutusu** (LoL'deki gibi): maçta alt paneldeki portrenin solunda saldırı gücü, yetenek gücü, zırh, büyü
  direnci, saldırı hızı, yetenek hızı, kritik şansı, hareket hızı (özgün ikonlar). Nişangahtaki şampiyonun / minyonun /
  canavarın değerleri sol üstte (rakipse yalnız görülürken). Sohbet panelin üstüne kalkar.
### Düzeltildi (arayüz)
- **Kaynak çubukları doğru türde:** mana mavi, enerji sarı, akış beyaz (Rüzgar Kılıcı; dolunca parlar = kalkan hazır),
  Öfke kırmızı (Ölmez Savaşçı); kaynaksız ve can bedelli şampiyonda çubuk yok. Alt panelde ve başın üstünde aynı.
### Değişti (arayüz, 22 Kasım istekleri B)
- **Takım paneli LoL gibi:** minimapin üstünde takım arkadaşlarının yuvarlak portreleri, altında can çubuğu, sağ üstte ulti
  rozeti (hazırsa parlak "R", beklemedeyse sönük + kalan saniye), ölüyse portre kararır + yeniden doğma sayacı. Üstünde
  yalnız ÖLÜ rakipler (sayaçla; yaşayan rakip, canı/ultisi/konumu gösterilmez).
### Eklendi (arayüz, 22 Kasım istekleri C)
- **Tab ekranı:** her oyuncunun sihirdar büyüleri (rakibinki de, bekleme yok), her takımın aldığı ejderhalar türüyle/sırasıyla,
  ruh ve süren Kadim/Baron süresi; **objektif zamanlayıcıları** (ejderha sıradaki türüyle, Baron, larva, Gözcü: doğunca "Canlı",
  kesilince sayaç; süreler `epik.json`'dan) Tab'da ve üst çubukta Nexus çubuklarının altında.
### Düzeltildi (görüş ve sihirdar büyüsü, Ar-Ge 17 D)
- **Geri çağırma halkası/sesi görmeyene gitmez**: görünmez (Zehirli İzci), sisteki ya da çalıdaki rakibin geri çağırma halkası,
  beyaz halkası, ışınlanma kıvılcımı ve sesi o oyuncuya hiç gönderilmez; görünür olunca yeniden gelir, kendi takımın hep görür.
- **Sıçrama (Flash) nişanı**: F/G'ye basılı tutunca yetenekler gibi nişan göstergesi (duvar arkasında duvar camlaşır, iniş
  işaretlenir), bırakınca atılır, sağ tık iptal; hızlı atış (N) modunda hemen atılır. Duvar aşma kuralı değişmedi.
### Eklendi
- **Boş yasak ("Yasak yok")**: yasaklama aşamasında seçim ekranında "Yasak yok" düğmesi; kimseyi yasaklamadan kilitler (LoL'deki boş yasak). Süre dolunca yasak atmamış oyuncu zaten boş sayılıyordu.

## [0.58.0] — 2026-11-22
### Düzeltildi (şampiyonlar)
- **Kara Büyücü'nün ultisi yalnız şampiyonlara atılır** (LoL Veigar R): minyona, canavara atılmıyor; ışın önündeki minyonun
  içinden geçip arkasındaki şampiyonu buluyor, nişangahta şampiyon yoksa harcanmıyor.
### Düzeltildi (epik canavarlar, 21 Kasım maçı)
- **Ejderha artık uçmuyor:** yükselip duvarların üstünden geçiyordu. Yerde yürüyor (yakın dövüşçü vurabilir), çukurundan
  çıkmıyor, duvara çarpıyor; hedefine yürüyemezse 3 sn sonra kampına dönüyor.
- **Ejder çukurunun arkasındaki uçurum:** botlar düşüp yalnız geri çağırmayla çıkabiliyordu. Uçurum görünmez bariyerle
  dolduruldu (harita yaması; görüntüsü aynı).
- **Baron hedef seçimi:** değerleri LoL ile birebir aynı; ama ilk vurana kilitli kalıyordu (arkadaki nişancı bütün vuruşları
  ve Baron'un Bakışı'nı yiyordu). Artık LoL'deki gibi her vuruşta en yakın birimi seçiyor.
- **Baron çukurunun mor zemini kalıcı kalıyordu:** biçim değişikliği (Her Gören tüneli / Bölgeci duvarı) Baron ölünce geri
  konuyor; sunucu çökerse açılışta dosyadan geri yükleniyor.
### Değişti (görüş ve can çubuğu, 21 Kasım maçı)
- **Şampiyon can çubuğu LoL'deki gibi:** soldaki portrenin yerinde seviye kutusu, can çubuğunun altında mana / enerji
  çubuğu (kaynaksız ve can bedelli şampiyonda yok). Seviye ve kaynak yalnız görülen şampiyonlar için gelir; sisteki rakibinki
  istemciye hiç gitmez.
- **Sisteki rakibin yetenek efektleri onu ele vermiyor:** görünmeyen şampiyonun alan/ışın efekti kenarı görüşe değse de
  gelmez (Sancak Prensi'nin bayrak alanı sisteki yerini gösteriyordu); görülen noktaya düşen efekt ve mermi görünür.
### Eklendi (dükkân)
- **Hedef eşya:** dükkânda bir eşyaya sağ çift tık onu hedef yapar (yeniden sağ çift tık kaldırır). Hedef seçiliyken dükkânda
  öne çıkan düğme ya da **H** tuşu (Kontroller'den değişir; üsteyken ya da ölüyken, dükkân kapalıyken de) parası yeten
  sıradaki parçayı alır; otomatik almaz. Eşya tamamlanınca hedef kalkar. Hedef, altının solunda küçük simgeyle görünür.
- **Karışımlar (500 altın, 9. seviyeden):** Sağlamlık Karışımı (+300 can, %25 sebat, dostlara hız veren iz), Büyücülük
  Karışımı (+50 YG, %15 mana yenilenmesi, şampiyona/kuleye +25 gerçek hasar), Hiddet Karışımı (+30 SG, fiziksel hasarın
  %12'si kadar iyileşme). 3 dakika; aynı anda tek karışım; ölüyken de içilir.
### Düzeltildi (dükkân)
- Tarif ağacındaki parçaya (ör. Haşmetli Hydra'nın Tiamat'ı) sağ tıkla alınca görünüm artık parçaya geçmiyor, üst eşyada kalıyor.
- Aynı parçadan iki tane isteyen tariflerde (ör. Çelikyürek: iki Dev Kemeri) elde bir tane varken ikisine birden tik
  geliyordu; artık eldeki sayı kadar parçaya tik geliyor.
### Değişti (şampiyon seçimi ve lobi)
- **Botlar insanın şampiyonunu kapmıyor:** botlar, takımlarındaki insanların hepsi kilitledikten sonra seçer. Süre dolarken
  insan seçmediyse LoL'deki gibi ön seçimi (yoksa rastgele bir şampiyon) kilitlenir, botlara 8 sn ek süre kalır.
- **Rol lobide seçilir:** takım ekranında "Rolün:" çubuğu (Orman yine Çarpma verir); satırlarda herkesin rolü görünür,
  botlar boşalan role geçer. Rol koridoru belirler; her rolden şampiyon seçmek serbest.
- **Seçim ekranındaki rol düğmeleri yalnız filtre:** "Hepsi" ya da bir rol; o rolde oynanan şampiyonlar gösterilir, rolün
  değişmez.
### Düzeltildi (Vadi kalkanı, gerçek dünyadaki Vadi)
- **Combat Roll'un takla tuşu (R) maçta çalışmıyor:** takla istemcide yapıldığı için sunucunun ağ duvarı durduramıyordu.
  Maçta artık başka modların bütün tuşları susuyor (vanilya tuşları, sesli sohbet, emote ve görüntü modları hariç; sunucu
  sahibi `config/sampiyonlar-kalkan.json` → `tusIzinEki` ile ekleyebilir).
- **Maç yokken Vadi alanı gerçek saati ve havayı gösteriyor:** üstünden uçarken gece birden gündüze dönmüyor. Gündüz ve açık
  hava yalnız maç sürerken (ekranda; dünyanın saati değişmez).
- **Başka modlarla basamağa oturup duvara çıkma:** maçta yalnız MineLeague'in kendi varlıklarına binilir (başka modun
  oturağına, ata, tekneye binilemez; binmişse iner) ve başka modların sağ tık blok etkileşimleri çalışmaz (vanilya ve
  MineLeague etkileşimleri sürer). Yeni kalkan katmanları `binme`, `blokEtkilesimi`.
- **Üste doğunca / geri bağlanınca yerin içine girme:** oyuncu artık bütün kutusu boş, ayağı yerde bir yüksekliğe konur
  (blok sınırındaki doğma noktasında komşu blok; bağlantısı kopanın bedeni yürürken basamağın içinden geçip oyuncu oraya
  konuyordu).
- **Doğal giriş:** gerçek dünyadaki Vadi'nin sınır halkasında doğal geçidin olduğu 15 sütun (yerel x 213–214, z 140–152)
  bariyersiz kalır; eski kurulumdaki bariyerleri maç başı onarımı kaldırır. Maçta kadro yine dışarı çıkamaz, yabancı giremez.
### Geliştirme
- `araclar/geribildirim_cek.py`: geri bildirim havuzundan yeni kayıtları çeker, gruplu yazar, depo dışında arşivler (`--ozet`).
### Eklendi
- **Vadi giriş kapısı:** `/vadi kapi ekle <köşe> <köşe>` (op) kutudaki bariyerleri kapı yapar: maç yokken açılır (oradan
  girilir), maç başlayınca yeniden bariyerle dolar. `/vadi kapi liste`, `/vadi kapi temizle`.

## [0.57.0] — 2026-11-21
### Geliştirme
- Herkese açık yayın jar'ı gerçek şampiyon adlı arama takma adları dosyasını içermez (arkadaş sunucusu jar'ında kalır).
- Maç verisi alıcısı maçın alınma anını güne yuvarlar (gizlilik metniyle aynı: saat yok).
- `araclar/yedekle.py`: depo her gün Google Drive'a yedeklenir (git bundle + harita).
### Değişti (LoL uyumu: maç kuralları, Ar-Ge 15 İ3)
- **Yeniden doğma süresi LoL'deki gibi:** şampiyon seviyesine göre 10 sn (1. seviye) ile 52,5 sn (18. seviye) arası,
  15. dakikadan sonra oyun süresiyle uzar (30. dakikada 18. seviye ≈ 59 sn, en çok 78,75 sn). Eskiden en çok 25 sn'ydi.
- **Nexus saniyede 20 can yeniler ve 20 zırhı var** (LoL wiki Nexus); minyon vuruşlarına da zırh işler.
- **Üs fıskiyesi LoL hızında:** her 0,25 sn'de canın %2'si, mananın %2,5'i (enerji: 50 + %3).
- **Maçta bağlantısı kopan oyuncunun şampiyonu sahada kalır:** oyuncunun görünüşünde bir beden hasar almadan, hedef
  alınmadan kendi üssüne yürür ve orada bekler. Oyuncu geri gelince bedenin olduğu yerden devam eder.
### Değişti (botlar: üs savunması)
- **Botlar üssünü minyon dalgasına karşı da savunuyor:** inhibitör kulesine, inhibitöre, nexus kulesine ya da Nexus'a gelen
  rakip minyonlar ve şampiyonlar tehdit puanı veriyor; bütün takım değil, tehdit kadar en yakın bot geri dönüyor (6 minyona 2 bot),
  savunucu dalgayı son vuruş beklemeden temizliyor. Tehdit bitince savunma birkaç saniye daha sürüyor (bir minyon ölünce bırakıp
  dönmüyorlar). Grup kuşatması dağılınca yeniden toplanıyor, uzun süre toplanamazsa hedefini yeniden seçiyor.
- Bot, seçim ekranında takım arkadaşının (insan) ön seçtiği şampiyonu artık almıyor.
### Düzeltildi (Vadi yerleşimi sağlamlığı)
- **Yerleşimde varlıklar silinmiyor:** Vadi gerçek dünyaya yerleştirilirken alandaki hayvanlar, köylüler, evcil ve adlandırılmış
  yaratıklar artık silinmiyor, alanın dışında güvenli bir zemine taşınıyor. Eşya çerçevesi, tablo, zırh askısı, kayık ve
  vagonlar yedeğe alınıyor, `/vadi yerlesim kaldir` ile yerlerine dönüyor. Yalnız yerdeki eşyalar ve adsız düşmanlar siliniyor;
  onay metni bunu açıkça söylüyor.
- **Vadi alanındaki adlı düşman:** adlandırılmış ya da kalıcı düşman yaratık (başka modun patronu dahil) alandan silinmek
  yerine dışarı taşınıyor.
- **Yarıda kalan yerleşim:** sunucu inşa ya da kaldırma sürerken kapanırsa açılışta konsola ve yetkili oyunculara tıklanır
  bir [Kaldır] satırıyla bildiriliyor. Yedek dosyaları yarım yazılamıyor; okunamayan bir yedek dosyası kaldırmayı durdurmuyor
  (atlanıp ayrı klasörde saklanıyor).

## [0.56.1] — 2026-11-21
### Düzeltildi
- **Vadi kalkanında eşya kaybı riski:** maça girerken başka bir modun kodu (Trinkets/Accessories yuvası, etki ya da stat
  kancası) hata atarsa eşyalar kaybolabiliyordu. Kasa artık her eşyayı yuvasından almadan önce kaydediyor; hata atan aşama
  atlanıyor, eşya ya kasada ya yerinde kalıyor, maç sürüyor ve konsola hatanın geldiği mod bir kez yazılıyor. Maç sonunda da
  bir eşya kasadan ancak yerine, envantere ya da taşan listesine (`/vadi kasa`) konduktan sonra siliniyor.

### Düzeltildi (LoL uyumu: görünürlük ve kök kapısı)
- **Çalıdaki / sisteki / görünmez rakibe hedefli yetenek kilitlenmiyor:** nişangahtaki hedefi seçen ortak yol artık takımın
  görmediği birimi hiç aday saymıyor (normal vuruştaki kapının aynısı; değiştirilmiş istemciyle de). LoL: "All effects that use
  unit-targeting require sight of the target".
- **Köklü ya da yere bağlıyken atılma / ışınlanma / sıçrama yeteneği kullanılamıyor** (Sıçrama'da olduğu gibi): yetenek hiç
  çalışmaz, bekleme ve mana harcanmaz, ekranda sebebi yazar. Süren atılma kökle ya da yere bağlanmakla kesilmez (LoL). İstisnalar
  LoL'deki gibi: Sancak Prensi'nin Q'su sancağa yine çeker, Kurt Avcı'nın Q'sunun normal basışı çalışır (basılı tutma çalışmaz).
- **Sarsılmaz Duruş** rakibin her cast'te yalnız bir atılmasını keser; durdurulamaz atılmayı (Taş Dev R, Ölümsüz Komutan R)
  kesmez, yalnız hasar verir. Taş Dev'in Durdurulamaz Güç'ü atılma boyunca durdurulamaz; varamazsa durduğu yerde patlar, ölünce iptal.
- Kesilen atılma artık yeteneğe bildiriliyor (varış etkisi boşa gitmiyor ya da bayrak takılı kalmıyor); birime atılmada hedef yana
  kaçınca birim, yolda olmayan bir duvarın ardına ışınlanmıyor. Hilal Mızrak'ın R itmesi rakibe "kendi atılması" sayılmıyor
  (Ani Darbe vermiyor, atılma kesiciye takılmıyor).

### Geliştirme
- Test altyapısı: makine geneli test kilidi (iki koşu aynı anda başlamaz, bekleyen kimin tuttuğunu yazar), açılışta asılı kalan
  test sürecini kapatan bekçi, kararsız test geçmişi (`araclar/kararsiz_testler.txt`), şampiyon kodundaki her json anahtarını
  denetleyen `VeriAnahtarTest`; sekiz kararsız testin kök nedeni giderildi (sızan op listesi, ölçüm zamanlamaları).

## [0.56.0] — 2026-11-21
### Eklendi
- **Vadi'yi kendi dünyana kur:** Sihirdar Vadisi artık ayrı boyut yerine istenirse sunucunun kendi dünyasına da kurulabilir.
  Op `/vadi yerlestir` yazınca karşında Vadi'nin kaplayacağı alan (haritanın kendi hattı, ≈289×289 blokluk kare içinde) bir kalıp olarak görünür: üsler, koridorlar,
  kuleler ve çukurlar işaretli; bakışla kayar, tekerlekle zemin yüksekliği ayarlanır, Enter/sağ tık onaylar. Onaylanınca alanın
  eski hâli yedeklenir, üstteki ağaç ve dağlar silinir, alttaki boşluklar doldurulur, Vadi kurulur ve kenarı araziye doğal bir
  yamaçla bağlanır (birkaç dakika, ilerleme çubuğuyla). `/vadi yerlesim kaldir` yeri eski hâline döndürür. Alanda mob doğmaz,
  dışarıdan su/lav/piston alana etki etmez, alandaki oyuncu ekranında hep gündüz görür (dünya saati değişmez). Maç dışında alana
  giren oyuncuya maça katılma isteği gelir; maç sürerken kadroda olmayan kenara itilir ve izlemesi önerilir. Ayrı boyut kurulumu
  (`/vadi kur onay`) eskisi gibi durur. Alanın kenarını görünmez bir bariyer halkası kapatır; maç sürerken kadrodaki oyuncu
  alandan çıkamaz. Kendi dünyaya kurulmuş Vadi'de şampiyon yalnız Vadi'de geçerlidir: alandan çıkınca ve maç bitince bırakılır.
- **Anonim maç verisi (varsayılan AÇIK, kolayca kapatılır):** nexus yıkılarak biten ve en az 5 dakika süren bir maçta sunucu,
  maçın oyun içi istatistiklerini (şampiyonlar, rol, seviye, K/Ö/A, minyon, altın, hasar, eşya/rün/büyü kimlikleri, süre, sonuç,
  yapı/epik/öldürme zaman çizelgesi) geliştiriciye bir kez gönderir. **Oyuncu adı, UUID ya da ondan türetilen bir kimlik, sohbet,
  sunucu adı/adresi gönderilmez**; yarıda kalan ve insansız maçlar gönderilmez. Oyuncuya ilk maçında bir kez bildirilir
  ([Tamam] / [Kapat] / [Gizlilik]); sonradan `/mineleague veri [ac|kapat]` ya da maç sonu ekranındaki "Veri paylaşımı" düğmesi
  (kapatanın satırı gitmez, seçim bütün sunucularda geçerli). Sunucu sahibi `config/sampiyonlar-veri.json` → `"macVerisi": false`
  ya da `/mineleague veri sunucu kapat` ile kapatır; sunucu ilk açılışta konsola ne gönderildiğini yazar. Tanım: docs/GIZLILIK.md.
- **Vadi kalkanı (başka modlarla adil maç):** maç kadrosundaki oyuncu maç boyunca başka modlardan olabildiğince az etkilenir;
  her şey maç bitince eski hâline döner. Eşyalar (Trinkets/Accessories yuvaları dahil) kalıcı bir kasaya alınır, başka modların
  stat değiştiricileri ve etkileri kaldırılır, istemciden gelen başka mod paketleri (özel saldırı, takla, büyü atma...) yok
  sayılır, modun tuşlarıyla çakışan başka mod tuşları susar, harita modlarına (Xaero) radar kapalı kodu gönderilir. Vadi takımındaki
  oyuncuyu başka bir mod kendi takımına alamaz. İzin verilen modlar ve katmanlar `config/sampiyonlar-kalkan.json`'dan ayarlanır
  (sesli sohbet ve emote modları varsayılan izinli).
- **Iris uyumu:** gölgelendirici paketi açıkken modun efektleri ve Vadi kalıbı artık görünür.
### Değişti
- **Botlar her maç farklı şampiyon seçer:** her şampiyonun rolleri artık LoL'deki gerçek pozisyonları (ör. Rüzgar Kılıcı orta/üst/alt,
  Işık Büyücüsü destek/orta); bot rolünün havuzundan rastgele seçer, ana rolünde daha sık gelir. Bot önceki maçtaki şampiyonunu
  yeniden kilitlemez; aynı takım ve rolde son maçlarda oynanan şampiyonlar seyrek gelir (sunucu açık kaldıkça hatırlanır).
  `/vadi bot ekle <şampiyon>` ile istenen şampiyon eskisi gibi korunur.
### Düzeltildi
- **Maçta T sohbet açmıyor, sohbet Enter ile açılıyor (LoL'deki gibi):** savaşta yanlışlıkla T'ye basınca sohbet açılıp dövüş
  bozuluyordu. Maçta vanilya sohbet tuşu yutulur; yeni "Sohbet" tuşu (varsayılan Enter, Kontroller'den değişir) sohbeti açar.
  Maç dışında hiçbir şey değişmez; "/" komut tuşu hep çalışır. Mesajı Enter ile gönderip tuşu basılı tutmak sohbeti yeniden açmaz.
- **Orman yavrusu son evrimde tüketiliyor (LoL):** yavru eşyası 35 ödülde (tam büyüyünce) envanterden kalkar, yuvası boşalır;
  İlkel Çarpma ve yavrunun son gücü kalıcı sürer, ikinci yavru yine alınamaz. Yavrunun ödül sayısı eşya yuvasında yeşil
  görünür (dükkânda ipucunda "Yavru ödülü: x / 15"). Satmaya çalışınca artık nedeni söylenir (yavrular LoL'de satılamaz).
- **Zehirli İzci'nin mantarları minyonlarla da patlıyor (LoL):** eskiden minyonlar tuzağı tetiklemiyordu. Rakip şampiyon, minyon,
  kukla ve canavar tetikler; Nehir Yengeci yalnız saldırı altındayken; gerçek dünyadaki Vadi'nin vanilya yaratıkları tetiklemez.
- **Minik Topçu – Roket Zıplayışı (W):** artık yerde kaymaz, yay çizerek sıçrar ve LoL'deki gibi duvarların üstünden aşar (duvara
  bakınca nişan duvarın ardına düşer, basılı tutunca duvar saydamlaşır ve iniş altın halkayla görünür; rakip üs geçidi ve bariyer
  aşılmaz). Sıçrarken bütün yetenekler ve büyüler kullanılabilir.
- **Şampiyon skini önce gelir:** Quick Skin, Skin Layers 3D gibi skin modları şampiyonun skinini ve pelerinini artık ezmez.
- Botların kendi Nexus'larına takılıp kalması; maç bitince botlar artık oyundan otomatik çıkar.
- Tectonic gibi arazi modlarıyla Vadi'yi dünyaya kurarken paketin okunamaması (eksik paketle inşa artık hiç başlamaz).
- Atılma sırasında Sıçrama (Flash) ya da başka bir ışınlanma kullanınca oyuncunun eski hedefe geri çekilmesi (ör. Roket
  Zıplayışı): LoL'deki gibi ışınlanma atılmayı keser.
- Yükseltilmiş üsten aşağı atılan şampiyonun havada asılı kalması ve atılmanın varış etkisinin (iniş hasarı) kaybolması; Sıçrama
  yükseltinin kenarından ötesine havada değil zeminde iner.
- Minik Topçu'nun Patlayıcı Yük'ü (E) kulede patlayınca sesin gelmemesi ve patlamanın kulenin ortasında havada görünmesi: patlama
  artık kulenin sana bakan yüzünde, yerde; bomba da kulenin yüzünde, yere yakın çizilir.

## [0.55.0] — 2026-11-20
### Eklendi
- **3B şampiyon modelleri:** 51 şampiyonun hepsi artık kendi özgün 3B modeliyle görünür. Yaratıklar (Doymaz Canavar, Nehir Oburu,
  Fırtına Ayısı...) tamamen kendi gövdeleriyle, minikler (Zehirli İzci, Minik Topçu, Küçük Çekiç...) kısa gövde ve iri kafayla,
  insanlar zırh, pelerin, miğfer gibi ek parçalarla çizilir. Uzaktan kim olduğu bir bakışta anlaşılır.
- **Elde silah:** silah taşıyan şampiyonlar artık yumruk yerine kendi silahını tutar (kılıç, balta, mızrak, yay, tabanca, asa, top...);
  birinci şahısta da görünür. Silah yalnız görüntüdür, envantere eşya girmez.
- **Yeni animasyonlar:** düz vuruş (çoğu şampiyonda sırayla 2-3 farklı hareket), dört yetenek ve geri çağırma için ayrı animasyonlar;
  vuruş anı yeteneğin etki anına denk gelir, düz vuruş saldırı hızıyla hızlanır. Başka oyuncuların ve botların animasyonları da görünür
  (sisteki rakibinki gönderilmez).
- **Biçim değişiklikleri modelde:** büyüyen şampiyonlar modelce de büyür; dikilen sancak, fırlatılan kalkan, açılan kanatlar gibi
  durumlar modelde görünür.
### Değişti
- Kral Muhafızı ölünce dönerek kesmesi (E) biter; eskiden dirilince kalan dönüşler sürüyordu.
### Düzeltildi
- Şampiyon değiştirirken eski şampiyonun animasyonu sürüyorsa istemcinin çökmesi.

## [0.54.0] — 2026-11-19
### Eklendi
- **Eşya ikonları:** 199 eşyanın hepsine özgün, Minecraft tarzı 16x16 piksel sanat ikon (dükkân, eşya çubuğu, tarif ağacı,
  skor tablosu). Eskiden eşyalar Minecraft'ın kendi eşya görselleriyle gösteriliyordu.
### Değişti
- **Eşyaların Türkçe adları LoL'ün resmî Türkçe adları** (182 ad: Mahvolmuş Kralın Kılıcı, Randuin'in Alameti, Donmuş Yürek...);
  eşya ve rün açıklamalarındaki eşya adları da buna göre. İngilizce adlar zaten LoL'ün İngilizce adlarıydı.

## [0.53.0] — 2026-11-19
### Eklendi
- **106 yeni eşya** (93 → 199): dizilimlerde kullanılan nişancı, suikastçı, dövüşçü, tank, büyücü ve destek eşyaları, ara eşyaları
  ve yeni başlangıç eşyaları (Acemi Yayı, Acemi Miğferi, Kara Mühür, Doldurulabilir İksir); değerler güncel LoL yamasından.
  Tuşla kullanılan yeni etkinler (kitle kontrolünden arınma, dosta bağlanma, atılma, hız dalgası...) eşya tuşlarıyla (5-0).
- **Yeni dükkân ekranı:** "Önerilen" (şampiyona ve role göre bloklar) ve "Tüm Eşyalar" sekmeleri, arama (Ctrl+L), stat ve tür
  süzgeçleri, ızgara/liste görünümü, sağda "Şuna dönüşür", tarif ağacı, ayrıntı ve Satın al düğmesi.
- **Rün sayfaları:** 10'a kadar adlandırılmış kayıtlı sayfa, hazır sayfalar, koleksiyon ekranı, rün adı ve açıklaması görünen
  düzenleme ekranı, şampiyon seçiminde sayfa seçici; `/sampiyon runler`.
- **Eksik dokuz rün** çalışır durumda (güncel yamaya göre; iki rün yamadaki karşılığıyla değişti: Doruk Büyüsü, Üç İksir).
- **Şampiyona özel öneriler:** 51 şampiyon için eşya dizilimi ve rün sayfası önerisi (botlar da aynı dizilimi alır).
### Değişti
- **Dükkânda tek tık seçer; çift tık ya da sağ tık satın alır.**
- **LoL eşya sınırı:** her efsanevi eşyadan tek adet; aynı gruptan (ör. iki zırh delme, iki Hayat Çizgisi, iki Hydra) tek eşya.
- Veren şampiyonun iyileştirme ve kalkan gücü bütün iyileştirme ve kalkanlara uygulanır.
### Düzeltildi
- Botlar üs yapısını savunurken kendilerine vuran şampiyona karşılık verir; geri çekilirken saldırganın menzilinden gerçekten çıkar.
- Rün düzenleme ekranında görünmeyen bir düğmeye tıklanıp ekranın kaydetmeden kapanması.

## [0.52.0] — 2026-11-18
### Eklendi
- **Maç sonu geri bildirimi:** maç sonu ekranındaki "Geri bildirim ver" düğmesi (ve maç bitince sohbete düşen satır) bir pencere
  açar: 1-5 puan, konu (Genel / Denge / Hata / Öneri) ve 1000 karakterlik metin. Pencere kendiliğinden açılmaz. Argümansız
  `/geribildirim` de aynı pencereyi açar.
- **Geri bildirim geliştiriciye ulaşır:** oyuncu Gönder'e basınca metin, puan, konu, şampiyon, dil, mod sürümü ve maç kimliği
  MineLeague geliştiricisine iletilir. Oyuncu adı, UUID, sunucu adı/adresi gönderilmez; maç verisi gönderilmez. Sunucu sahibi
  `config/sampiyonlar-veri.json` → `"gelistiriciyeGeribildirim": false` ile kapatır.
- **Mod içi gizlilik bildirimi:** geri bildirim penceresindeki "Gizlilik" düğmesi ne gönderildiğini, kimin gördüğünü, saklama
  süresini ve silme isteğinin nasıl yapılacağını gösterir.

## [0.51.0] — 2026-11-18
### Eklendi
- **Takım seçme ekranı (lobi):** `/vadi baslat` artık herkese lobi ekranını açar: Mavi takım, Kırmızı takım (5'er yuva) ve
  İzleyiciler. Boş yuvaya tıklayıp katılma, "İzleyici ol", dolu takımlar arasında yer değiştirme isteği (karşıdaki kabul
  eder; bot hemen). Yönetici ekrandan bot ekler/çıkarır/doldurur, oyuncu taşır, maçı başlatır. Ekran `/vadi lobi` ile
  yeniden açılır; lobisiz başlatma `/vadi baslat hemen`.
- **Maç izleme:** kadroda olmayan oyuncu maçı izleyici olarak izler (`/vadi izle`, lobide İzleyiciler'de kalanlar oyun
  başlayınca kendiliğinden): maç şeridi, Tab tablosu, minimap ve maç sonu ekranı izleyiciye de gelir. Maç bitince ya da
  `/vadi don` ile eski yerine ve oyun moduna döner.
### Değişti
- **Maç kadrosu `/vadi baslat` anında kilitlenir:** sonradan takıma giren ya da eski takımı kalmış oyuncu süren maça
  karışamaz; takım başına en çok 5 kişi. Maç kuruluyken kadro dışı oyuncu ile maçın birimleri arasında hasar, kitle
  kontrol, iyileştirme, hedef alma, altın/TP yoktur.
- **Komut önerileri oyuncunun dilinde:** Türkçe oyunda yalnız Türkçe adlar (`/vadi baslat`), İngilizcede yalnız İngilizce
  adlar (`/rift start`) önerilir; öbür dilin adı yazılırsa yine çalışır.
- **Normal dünyada sessiz mod:** maç ve şampiyon yokken mod tuşları, HUD'u ve ses kuralları devreye girmez; Ctrl+1-4 yalnız
  yetenek puanı varken derece artırır; maç şeridi ve Tab tablosu yalnız kadroya ve maçın dünyasındaki izleyiciye gider.
- Maçta vanilya konum çubuğu kapalı, maç bitince sunucunun kendi ayarına döner; maç bölgesi parçaları kalıcı zorlanmaz.
### Düzeltildi
- Ölüm akışı: 10 şampiyonun ölüm pasifi maçta çalışır; ölünce süren yetenek durumları temizlenir; bir yetenekteki hata
  oyuncuyu sunucudan düşürmez, yalnız o yeteneği iptal eder.
- Geçersiz (NaN) hasar/iyileştirme değerleri canı kalıcı bozmaz; sürüm denetimine cevap vermeyen istemci beklemede kalmaz.

## [0.50.0] — 2026-11-17
### Değişti
- **Birime atılan atılmalar ince duvarı aşar** (LoL'deki gibi): hedefe giden yol duvarla kesiliyorsa şampiyon duvarın
  ardına geçer (Güneş Muhafızı E, Kör Keşiş Q/W, Zincir Bekçisi Q ve feneri, Lanetli Mumya Q, Rüzgar Kılıcı E, Kurt Avcı Q,
  Koca Yürek W...). Bariyer ve rakip üs geçidi aşılmaz.
- **Botlar açılmış Nexus'a saldırır:** takım, Nexus açılınca onu her hedefin önüne alır ve dalga beklemeden yanına yürür;
  grup kuşatması nexus kulelerini de hedefler.
- İç düzen: görsel efekt çizimleri ve stil kimlikleri şampiyon başına dosyalara bölündü (görüntü aynı).

## [0.49.0] — 2026-11-17
### Eklendi
- **Bot takım oyunu:** botlar evreye göre koridordan ortaya geçer; dalga itme ve grup hâlinde kule kuşatma, ortak hedef,
  takım savaşına katılma ya da sayıca azken çekilme, üs savunması; ejderha, Gözcü ve Baron'a toplanma (Çarpma ile).
- Hile önlemleri: sersemken/köklüyken istemciden yürüme sunucuda geri alınır; maçta takımsız oyuncu sisin ardını göremez
  (yalnız op + izleyici/yaratıcı tam görür); sis paketi yalnız görülmüş birimleri içerir.
### Değişti
- Minyon ve kule kuralları güncel LoL yamasına göre: kule plakası eşikleri, Siper yükleri ayrı süreli, orta koridor
  kuşatma minyonu kulelere daha hızlı vurur, süper minyon güç alanı ve can yenilenmesi, kulenin süper minyona hasarı.
- Takım rengi toz efektleri tek pakette gönderilir: oyuncu başına ağ trafiği ~25 KB/sn → ~7 KB/sn.
- Minecraft uyarlama sabitleri (atılma hızları, süreler, çeşme, satış oranı...) veri dosyasına taşındı (değerler aynı).
### Düzeltildi
- Gecikmeli yetenek etkileri ölünce ve şampiyon bırakılınca iptal olur (diriliş sonrası patlama yok).
- Yere bağlanan şampiyon kendi yeteneğiyle ışınlanamaz (Gölge Ustası R, Rüzgar Kılıcı R, Hançer Dansçı vb.).
- Başka modlarla çakışma riski olan iki mixin daha güvenli yönteme çevrildi.

## [0.48.0] — 2026-11-17
### Eklendi
- Şampiyonları tanımak kolaylaştı: isim etiketinde şampiyonun lakabı, can çubuğunda portre ve şampiyona özgü renk şeridi.
- Hile önlemleri: çalıdaki/sisteki/görünmez rakibe istemciden saldırı reddedilir; maç sırasında takıma sonradan katılma
  kapalı; sersemken/havadayken eşya kullanılamaz; istemci paketlerinde hız sınırı; sürüm uyuşmazlığında anlaşılır mesaj.
### Değişti
- Botlar daha saldırgan: koridorda baskı, kule altı kuralları, Taş Dev ultisini zamanında kullanır, başta iki iksir alır.
- Oyuncusuz maçlar artık hep aynı sonuçlanmaz (minyonlarda küçük rastgelelik).
- Sunucu performansı: minyon/canavar hesapları hafifledi, düzenli paketler yalnız değişince gönderilir.
### Düzeltildi
- Bir şampiyonun yeteneğinde hata çıkarsa maç artık çökmez (o oyuncu sıfırlanır, log'a yazılır).
- Maç bittikten sonra ölüm olmaz; 350 altınlık eşya 245'e satılır.
- Seçim ekranında düşüp maçta dönen oyuncu doğru seviye, altın ve üste başlar; dünya değişince ekranda asılı can
  çubuğu kalmaz; basılı tutulan tuş tek kez işlenir.
- İngilizcede "the The ..." çift sözcüğü.
- Maçlar ve dünyalar arasında eski durum (sayaçlar, efektler) taşınmaz.

## [0.47.0] — 2026-11-17
### Eklendi
- **Duvar aşan atılmalar:** Sıçrama ve duvar aşabilen atılma yetenekleri ince duvarların öbür yanına geçer; tuşu basılı
  tutunca duvar arkasındaki varış yeri önizlenir (sisteki rakip önizlemede görünmez). Kırılmaz bloklar aşılmaz.
- Minimapte kule, inhibitör ve nexusun canı simgesinin içinde dolgu olarak görünür.
- Botlar koridorda takas yapar, karşılık verir ve geri çekilir; ormancı bot puanlı baskın seçer, yol ağıyla yürür,
  altınına göre üsse döner, Tutuşturma ve Sıçrama kullanır.
### Değişti
- Ak Melek: seviye 6/11/16 menzil artışları, E menzili, Q hattaki herkese çarpar; ultisi altındaki rakipler (bütün
  ölümsüzlük etkileri gibi) sarı can çubuğuyla görünür.
- Vadi bitkileri haritadaki asıl yerlerine taşındı.
- Tab tablosu ve yan takım listesi rol sırasında; rolsüz oyuncu ilk boş rolde görünür.
- Sesler: konumlu sesler en çok 24 bloktan duyulur, minyon sesleri kısık ve seyrek, kişisel sesler (dükkân, altın)
  yalnız o oyuncuya.
### Düzeltildi
- Minyonlar çalıdaki oyuncuyu artık görmez (savaş sisi kuralı).
- Başka bir dünyaya geçince ses ve sis sayaçları sıfırlanır.

## [0.46.0] — 2026-11-16
### Eklendi
- Vadi bitkileri (standart harita): **Patlangaç** (8 yer; iç olanlar 1:15'te, dış olanlar 9:00'da) vurulunca çevresindekileri
  16 blok, duvarların üstünden savurur; rakibin patlattığı savurma havaya kaldırma sayılır. Nehirde **bal meyvesi**
  (6:00'da; nehrin her yarısında en çok 2): 5 meyve düşürür, yiyen iyileşir, mana kazanır, kısa süre yavaşlar.
  Kimya bölgesinde bal meyvesi yavaşlatma yerine kalkan verir, patlangacın yarıçapı iki katı.
- Botlarda **zor** zorluk; koridor ve yetenek kullanımı temelleri yenilendi.
- Seçim ekranında şampiyonlar alfabetik sırada ve **arama** kutusu (LoL esin adıyla da bulunur).
- Dükkânda **Geri al**.
- Minimapte orman kampları (savaş sisi kuralıyla).
- Maç kaydı (yerel JSON) ve **/geribildirim**; uzak veri gönderici varsayılan olarak kapalı, gömülü adres yok.
### Değişti
- Seçim ekranı kapanınca `/sampiyon` ile yeniden açılabileceği yazılır.
- Yıkık kule kalıntısının çevresi bariyerle kapalı.
### Düzeltildi
- Minyon itme hatası: bir takım boşken güçlendirme kapalı.

## [0.45.0] — 2026-11-16
### Eklendi
- 22 yeni şampiyon (toplam 51): Zehirli İzci, Ölmez Savaşçı, Buz Trolü, Fitil Cini, Ağıt Hortlağı, Ak Melek, Bulut Maymunu,
  Hilal Mızrak, Fırtına Ayısı, Denge Bekçisi, Ölümsüz Komutan, Küçük Çekiç, Kum Bilgesi, Doymaz Canavar, Deli Hekim,
  Korsan Kraliçe, Minik Topçu, Çifte Tabanca, Nehir Oburu, Sis Nişancısı, Buhar Golemi, Demir Boynuz.
- Yeni ortak parçalar: Korluk, GizliTuzak, OlumEsigi, Alay, Durdurulamaz, AtilmaEngeli, VurusEngeli, OlumErteleme,
  Kamuflaj, Yutma, CanEsigi, KalkanKirma.

## [0.44.0] — 2026-11-16
### Eklendi
- **Komutlar İngilizce adlarıyla da çalışır** (`/rift setup confirm`, `/champion pick`, `/rift bot fill`...); Türkçe adlar
  her zaman geçerli. Dil eşlemesi `data/sampiyonlar/komutlar.json`: yeni dil = yeni blok.
- **`/mineleague`** (kısaca `/ml`): bütün komutlar oyuncunun dilinde, yetkisine göre, açıklamalı ve tıklanabilir.
### Değişti
- İngilizce oyun içi mesajlar komutları İngilizce adlarıyla gösterir.

## [0.43.0] — 2026-11-16
### Eklendi
- Yerde otomatik saldırı menzili halkası; **K** tuşuyla açılır/kapanır.
### Değişti
- Ölüm özetinde şampiyon olmayan birimler türüne göre tek satırda toplanır ("Minyonlar ×4").
- Nexus: çukuru ve çevresi bariyerle kapalı, tepesine çıkılmaz; yakın dövüşçüler duvarına vurunca da isabet sayılır.
### Düzeltildi
- Hasar koşuyu kesmiyor: minyon, yanma ve kanama hasarı artık oyuncuyu yavaşlatmıyor ve itmiyor.
- Savaş sisi ve minimap: otomatik saldırı saldıranı bütün rakip takıma göstermiyor; yalnız çalıdan saldırınca o çalının
  gizlemesi kalkar.
- Tilki Büyücü R: yüksek gecikmede (ör. VPN) üst üste gelen atılma paketleri oyuncuyu geri ışınlamıyor.
- Bağlantı kesilince istemcideki maç eşya durumu sıfırlanır (E envanteri kapalı kalmaz).

## [0.42.1] — 2026-11-15
### Değişti
- Tab tablosu oyuncuları rol sırasıyla dizer, orman kesmelerini de CS'e sayar; rakibin altını istemciye gönderilmez.
### Düzeltildi
- Girişte Vadi'den dönüş ışınlaması oyuncu dünyaya yerleştikten sonra yapılır (Moonrise ile "Entity is already
  tracked" hatası ve etrafın yüklenmemesi).

## [0.42.0] — 2026-11-15
### Eklendi
- Botlar rol dağılımıyla gelir; ormancı bot kamp rotası izler ve Çarpma kullanır.
### Değişti
- Maç içi arayüz yeni düzende: alt panel (portre, yetenekler, statlar, eşyalar), Tab tablosu, sağ üst skor şeridi,
  dükkân plakaları, birimlerin üstünde ad.
- **Sihirdar büyüleri G/H yerine F/G**; eski tuş atamaları kendiliğinden taşınır, şampiyon oynarken F el değiştirmez.
  Maçta E ile envanter açılmaz (yaratıcı hariç).
- Pasif yuvası derece alabilen şampiyonlarda (Gece Avcısı'nın Gümüş Okları) HUD'da çentik ve Ctrl ile geliştirme.
- Botlar koridorda önce son vuruşa bakar, kısa takaslar yapar.

## [0.41.0] — 2026-11-15
### Eklendi
- **Parti 9:** Sancak Prensi, Kurmalı Bebek, Koca Yürek (**29 şampiyon**). Ortak parçalar: süreli geçici duvar
  (maç başında geri alınır, kırılamaz), önden hasar azaltan yönlü kalkan.
- **Bot şampiyonlar:** `/vadi bot ekle|doldur|temizle|liste`; botlar gerçek oyuncu gibi maça girer (koridor, son vuruş,
  yetenek, kaçış/geri çağırma, dükkân). Ayarlar `data/sampiyonlar/botlar.json`.
- **Rünler:** rün sayfası (seçim ekranında "Rünler"), 16 ana rün, küçük rünler ve stat parçaları, hazır sayfalar;
  74 özgün rün ikonu, HUD'da ana rün göstergesi.
- **Ping sistemi:** orta tık, radyal menü, yalnız takıma görünür.
- **Ölüm özeti:** son 10 saniyede kimin ne vurduğu ölüm ekranında panel olarak.
- **Duyurucu:** çoklu öldürme, seri, kapatma, Ace, yapı ve epik canavar başlıkları (üst ortada, portreler ve sesle).
- **Teslim olma ve yeniden başlatma oylaması:** `/ff`, `/teslim`, `/remake`.
- **Maç sonu ekranı:** Özet ve Hasar grafiği sekmeleri.
- **Kâhin Merceği:** gizli totemleri ve görünmez rakipleri açığa çıkaran tuş eşyası; tuş eşyası dükkânda değiştirilebilir.
- Performans ölçümü (`PerformansTest`: 10 oyunculu 20. dakika maçı).
### Değişti
- Görünmezlik sunucu tarafında: görünmez rakibin konumu istemciye gönderilmez; kule alanı gerçek görüş verir.
- Minimap verisi sıkıştırıldı (oyuncu başına yaklaşık 6,6 → 2,9 KB/sn); yol bulamayan minyon ve yengeç daha seyrek dener.
- Botlar: kaçış can dolunca biter, uzaktan dürter, basılı tutulan yeteneği bırakır.
### Düzeltildi
- Görüş ışını yüklenmemiş bölgeye bakınca sunucunun donması.
- Ölüm özeti kayıtları maç başında ve sunucu kapanırken temizlenir.

## [0.40.1] — 2026-11-15
### Değişti
- Kazanılan altın yazısı ölen birimin başında çıkar (minyon, canavar, yengeç, şampiyon, totem).

## [0.40.0] — 2026-11-15
### Değişti
- Kaplama altını: minyon kırsa da 1200 birim içindeki rakip şampiyonlar bölüşür.
- Vadinin Alameti sürüşü: gerçek binme, çarpmadan sonra koridorda ilerleme, kule yıkılınca yeniden binme.
- Hız türbesi ejderha/Baron çukurunun önündeki nehirde, Gözcü Gözü çukurun ortasında.
- Kule yıkılınca bayrakları da kalkar; bütün kule türlerinin menzil çemberi keskin çizgi.

## [0.39.0] — 2026-11-15
### Eklendi
- Vadi haritası koruması: haritayı yalnız yaratıcı moddaki op düzenleyebilir; maç başında harita paketteki hâline
  döner, `/vadi onar` ile elle onarılır.
### Değişti
- Minimap oynanabilir alana kırpık, kabartmalı doku ve okunaklı simgelerle.
- Maç başında ve sonunda maç öncesinden kalan şampiyon izleri temizlenir.

## [0.38.1] — 2026-11-15
### Eklendi
- Parti 8 şampiyonlarının İngilizce metinleri.

## [0.38.0] — 2026-11-15
### Eklendi
- **Parti 8:** Buz Okçusu, Alev Lordu, Derin Dalgıç (26 şampiyon).
- **İngilizce dil desteği:** HUD, maç mesajları, dükkân, seçim/büyü/ışınlanma ekranları, şampiyon ve yetenek metinleri
  (oyunun diline göre Türkçe ya da İngilizce).
### Değişti
- Rüzgar Kılıcı: E sırasında basılan Q göstergeli atış modunda da EQ olur.
- Görüş: sonradan görüşe giren süren efektler ve kule sesi doğru gösterilir.
- Kör Keşiş saldırı hızı oranı güncel yamaya göre (0.651).

## [0.37.0] — 2026-11-15
### Eklendi
- Üs geçitleri: hazır haritadaki cam geçitlerden kendi takımı, minyonu ve mermisi geçer; rakip geçemez.
- Maçta bağlantısı kopup geri gelen oyuncu durumunu (can oranı, altın, HUD) korur; ölüyken izleme kamerası kapalı.
- Gözcü Gözü totem yuvasına geçer (" tuşu): çağrıldığı yerde Çukur Gözcüsü doğar; süre dolunca kendiliğinden.
### Düzeltildi
- Çukur Gözcüsü sürülürken sunucudan atılma.
- Can çubukları can azalınca kararmıyor; büyük birimlerde modelin üstünde duruyor.
- Güneş Muhafızı E: minyona nişan alınca kılıç toprağa gömülmüyor.

## [0.36.1] — 2026-11-15
### Düzeltildi
- Kara Melek: W zıplatmıyor, E bütün kitle kontrollerine bağışık, R zinciri yeşil-mor.
- Kor Kız'ın ayısı vurduğu düşmanı zıplatmıyor.

## [0.36.0] — 2026-11-14
### Eklendi
- Vuruş hissi: otomatik saldırıda nişangah işareti, kıvılcım, yapıya çarpma sesi; menzil dışı / korunuyor uyarısı.
- Kule hedef uyarısı (ses, ekran kenarı, kırmızı çizgi); kaplama altını sohbette yazılır.
- README (TR/EN), lisanslar (kod LGPL-3.0, görseller CC BY-NC-SA 4.0), `NOTICE.md` (Riot uyarısı, harita atfı),
  mod simgesi, `gradlew yayin` paketleme görevi, yayın rehberi (`docs/YAYIN.md`).
### Değişti
- Mod adı **MineLeague** (mod kimliği `sampiyonlar` aynı; dünyalar ve ayarlar bozulmaz).
- Veri dosyası jar'a kaynak notları (`_aciklama`/`_not`) ve LoL karakter eşlemesi (`lol` alanı) olmadan girer.
- Çalıda totemle görülen rakibin modeli çimenin önünde çizilir.
### Düzeltildi
- Yakın dövüşte kuleye/nexusa vuruş (yapının taşı nişanı yutuyordu).
- Yer hedefli yetenekler yarım blok, patika ve halıda yerin altına gömülmüyor; mermiler zeminde kayıyor.

## [0.35.0] — 2026-11-14
### Değişti
- Kule menzili koridor boyunca uzun, arkada 750 birim; kule duvar ardına vurmaz.
- Ejderha çukurdan çıkıp saldırganı kovalar; tasmayı aşınca 3 sn sabırdan sonra döner.
- Görüş: alçak yaprak süsü ve ağaç tacı görüşü kesmez, yaprak çiti duvar sayılır.
- Kule can çubuğu yakından da doğru çizilir.
### Düzeltildi
- Vadi kurulumu eski yaratık kayıtlarını da siler; haritayla gelen vanilla yaratıklar kaldırılır.

## [0.34.6] — 2026-11-14
### Değişti
- Kule çubuğu ayrı parçalar; orta koridor köşegende; minimap blok başına 1 piksel ve daha büyük.
- Dükkân: eşya açıklaması baloncuk yerine sağ panelde.

## [0.34.5] — 2026-11-14
### Düzeltildi
- Fare tuşları başka modlarla çakışmadan okunur (dükkânda yanlış satın alma).

## [0.34.4] — 2026-11-14
### Eklendi
- Dükkân tıklamaları ve satın alma istekleri günlüğe yazılır (hata ayıklama).

## [0.34.3] — 2026-11-14
### Değişti
- Minimap MOBA düzeninde, üst/alt koridor adlarıyla; kule çubuğu göz hizasında; çalıdaki oyuncu kendine yarı saydam;
  nehir yengeci nehirde kalır; dükkânda çift tıkla satın alma kaldırıldı.

## [0.34.2] — 2026-11-14
### Düzeltildi
- Vadi'de vanilla yaratık doğması ve komut blokları kapalı; yapılar doğru yükseklikte; tuş ayarları yeni düzene taşınır.

## [0.34.1] — 2026-11-14
### Düzeltildi
- Moonrise ile Vadi kurulumunda çökme.

## [0.34.0] — 2026-11-14
### Eklendi
- `/vadi kur onay`: hazır Sihirdar Vadisi haritasını (Planet Minecraft, yapımcısına atıfla) ayrı Vadi boyutuna saniyeler içinde kurar.
  Modun kendi ürettiği harita `/vadi kur ozgun` ile kalır.

## [0.33.0] — 2026-11-14
### Eklendi
- **Parti 7:** Şerif Nişancı, Kör Keşiş, Kor Kız, Kara Melek (23 şampiyon).
- Epik ve orman tamamlama: Baron kiti, binilen Çukur Gözcüsü, Boşluk yengeci, kutsanmış kamplar, Kimya bitkileri.
- Işınlanma büyüsünde haritadan hedef seçimi.
### Değişti
- Şampiyonların bütün sayıları veri dosyasına taşındı.
### Düzeltildi
- Sisteki sesler, parçacıklar, mermiler ve yetenek efektleri görmeyen takıma gitmez.
- Eşya/ekonomi açıkları (Ruh Kılıcı hızı, Yakma infazı, ölüyken Kurtuluş, HUD beklemesi, ödül bastırma).

## [0.32.0] — 2026-11-14
### Eklendi
- **Parti 6:** Kanlı Balta ve Peri Cadısı.
- Epik canavar eksikleri: Baron kiti, Baron Eli minyonları, ejderha bölgesi, Mor Larvalar, Çukur Gözcüsü.
- Sihirdar büyüsü eksikleri: Işınlanma, sebat, büyü hızı.
- Ödül (bounty), itme güçlendirmesi, orman TP cezası, eşya dönüşümleri.
### Değişti
- Hilesiz savaş sisi (sunucu göndermez), çalı arkası gizlenme, minimapte totemler.
- Vadi haritası ayrı boyutta (`sampiyonlar:vadi`): normal dünyaya dokunulmaz.

## [0.31.0] — 2026-11-14
### Eklendi
- Modun kendi Vadi haritası: `/vadi kur` (sonradan `/vadi kur ozgun`), çalılar ve üs süsleri.
- Çalıdan/sisten normal saldırı 2 sn açığa çıkarır.
- Minyon TP telafisi, süper minyon durması, kaplama asisti, kuşatma SG'si.
### Değişti
- Kılıç Ustası ve Roketçi ince ayarları.

## [0.30.0] — 2026-11-14
### Eklendi
- **Gölge Ustası** ve **Kurt Avcı**.
- Maçta yasaklama (ban) aşaması.
- Savaş sisi aşama 3: totemler, çalılar ve duvarlar görüşü keser.
### Değişti
- Tuş düzeni: yetenekler 1-4, Ctrl+tuş geliştirme, eşyalar 5-0, totem `"`.

## [0.29.0] — 2026-11-14
### Eklendi
- **Hançer Dansçısı** (suikastçı): yere düşen hançerler ve Doymazlık pasifi, Seken Bıçak, Hazırlık, hançere/hedefe
  ışınlanma, dönen bıçak ultisi; öldürme/asistte bekleme iadesi.
- **Lanetli Mumya** (tank): 2 yüklü sargı atışı, aç/kapa umutsuzluk aurası, Öfke Nöbeti (sabit fiziksel hasar
  azaltma), alan sersemleten ulti.
- Ortak parçalar: `Lanet` (lanetli hedefe büyü hasarının bir kısmı gerçek hasar), sabit fiziksel hasar azaltma.
### Değişti
- Antrenman kuklası geri tepme almaz.

## [0.28.1] — 2026-11-14
### Eklendi
- **Savaş sisi:** sunucu takım görüşünü hesaplar; görüş dışındaki rakip şampiyon, minyon ve canavarlar çizilmez.
  Şampiyon can çubukları; duvar arkasındaki rakibin adı ve çubuğu gizli.
- **Göreli takım renkleri:** herkes kendi takımını mavi, rakibi kırmızı görür (minyonlar, çubuklar, minimap, skor,
  tablo, parçacıklar, duyurular).
- **Antrenman kuklası:** `/sampiyon kukla dusman|dost|temizle`.
### Değişti
- Şampiyon seçimi 60 sn; karta tıklamak ön seçim, "Kilitle" kesinleştirir; takım paneli.
- Dükkân: sol tık gösterir, sağ tık alır/satar (panelde ve envanterde).
- Rüzgar duvarı artık minyon atışlarını, menzilli normal vuruşları ve diğer şampiyonların atılma/mermi yeteneklerini
  de durdurur; kasırga-atılma birleşiminde varış noktasında dairesel darbe.

## [0.28.0]
### Eklendi
- Görüşün ilk iki aşaması (şampiyon can çubukları, sunucu takım görüşü); 0.28.1 ile birlikte yayımlandı.

## [0.27.3] — 2026-11-14
### Düzeltildi
- Minyon hedef önceliği her bakışta yeniden hesaplanır; yardım çağrısı bitince şampiyonu bırakıp minyonlara döner.
### Eklendi
- Yıkılan kule/inhibitörün taş yapısı yukarıdan aşağı silinir, yerde moloz kalır; yeniden doğunca, maç sonunda,
  kapanışta ve çökme sonrası açılışta harita geri yüklenir.
- Dükkânda "Üst eşyalar" bölümü ve ipucunda "Dönüşür:" satırı.
### Değişti
- Maçta vanilla konum çubuğu kapatılır.

## [0.27.2] — 2026-11-13
### Eklendi
- **Orman yavruları** (Rüzgâr Yavrusu, Yosun Fidanı, Kor Yavrusu), Çarpma evrimi, Canavar Avcısı.
- **Roller** (Üst/Orman/Orta/Nişancı/Destek): Tab tablosunda ve minimapte; Orman rolü Çarpma'yı verir.
### Değişti
- Çarpma epik canavarlara da vurur. Büyü seçim ekranı iki adımlı (önce değiştirilecek büyü, sonra yenisi).
- Orman kampları ve epik çukurlar ölçülen koordinatlarda.

## [0.27.1] — 2026-11-13
### Eklendi
- **Minimap** (sağ alt): vadi dokusu, yapılar, minyonlar, portreler, takım arkadaşlarının canı ve ulti durumu.
- Kristal büyümesi (1:40'ta kuleyi ilk vuran şampiyona gerçek hasar).
### Değişti
- Kulelerin erken koruması kaldırıldı; kuleye vuruş %100 SG + %60 YG; aşınma -10 zırh / -15 büyü direnci;
  arka kapı 3 sn gecikmeli.
- Yan koridor minyonları 2. dalgadan 14:00'e kadar daha hızlı; hız basamakları yaşayan minyonlara da işler.
- Şampiyon seçiliyken hasar alınca kamera sarsılmaz.

## [0.27.0] — 2026-11-13
### Eklendi
- **Roketçi** (nişancı): silah değiştirme, yüklemeli elektrik atışı, tuzaklar, küresel roket, Heyecan pasifi.
- **Kılıç Ustası** (dövüşçü): hedef alınamaz sekme saldırısı, meditasyon, gerçek hasarlı vuruşlar, hız ultisi,
  Çifte Vuruş pasifi.
- Ortak: otomatik saldırı kancaları, ek vuruş, öldürme/asist bildirimi (`Katilim`), hedef alınamazlık.
### Düzeltildi
- Aksiyon çubuğu mesajı yetenek çubuğunun üstüne binmiyor.

## [0.26.2] — 2026-11-13
### Değişti
- Maç HUD'u: vanilla hotbar gizli; can/mana, yetenekler, büyüler, eşya ızgarası ve altın altta tek düzende.
- Minyonlar şampiyon menzilden kaçınca ya da koridordan çok uzaklaşınca koridora döner.
### Eklendi
- **U** tuşu: maç dışında sihirdar büyüsü seçim ekranı.

## [0.26.1] — 2026-11-13
### Değişti
- **Değer denetimi:** şampiyon, eşya, büyü, minyon ve canavar değerleri canlı yamayla karşılaştırıldı ve
  düzeltildi; `araclar/lol_denetim.py` her yamada yeniden karşılaştırır.
- Dükkân: sol tık tarif panelini kilitler, panelden parça ve "Satın al", sağ/çift tık alır; ret sebebi ekranda.
- Orman kampları çukur merkezlerine taşındı (`/vadi kamp` ile oyunda ayarlanabilir); kule menzilleri haritaya uyarlandı.

## [0.26.0] — 2026-11-13
### Eklendi
- Kule kaplaması (5 dilim, kırana altın), Siper (yakındaki düşman sayısına göre direnç yükü), dış kule aşınması.
- Can çubuğunda kaplama çentikleri ve Siper şeridi.
### Değişti
- Kule saldırı gücü dakikaya göre basamaklı.

## [0.25.0] — 2026-11-13
### Eklendi
- 30 efsanevi eşya ve 13 yeni ara parça (özgün adlar), eşya pasifleri ve etkinleri (genel tipler: isabet, kalkan,
  yanma, aura, durağanlık…), kritik vuruş, yüzde büyü delme, sebat, yavaşlama direnci.
- Dükkân: Temel / Efsanevi sekmeleri, role göre satırlar, tarif ağacı paneli.
### Düzeltildi
- Eski eşyaların eksik pasifleri tamamlandı.

## [0.24.0] — 2026-11-13
### Eklendi
- **Nehir yengeci** (her nehirde bir, halka yolda dolaşır, vurulunca kaçar) ve öldüren takıma **hız türbesi**.
### Düzeltildi
- Ruh bekleme süreleri oyun saati geri alınınca takılı kalmıyor.

## [0.23.0] — 2026-11-13
### Eklendi
- **Ejderha ruhu** (4. ejderhada haritanın türünde, 6 tür) ve
  **Kadim Ejderha** (yakma ve %20 altında infaz).
### Düzeltildi
- Ejderha yönü yanmasındaki sunucu çökmesi.

## [0.22.0] — 2026-11-13
### Eklendi
- 6 ejderha türü (takıma kalıcı yükler) ve 20:00'de vadinin büyük canavarı (takıma güç, hızlı geri çağırma, güçlü
  minyonlar).

## [0.21.0] — 2026-11-13
### Eklendi
- **Sihirdar büyüleri** (G/H): Sıçrama, Çarpma, Tutuşturma, İyileştirme, Bariyer, Hayalet, Bitkinlik, Arındırma;
  kalıcı seçim (seçim ekranı ya da `/sampiyon buyu`).
- İyileşme azaltma ve verilen hasar azaltma istatistikleri.

## [0.20.0] — 2026-11-13
### Eklendi
- **Orman:** takım başı 6 kamp, tasma ve sıfırlanma, kaya bölünmesi, yeniden doğma; mavi ve kırmızı güçlendirme.
### Değişti
- Minyon ve canavarlar çevreden hasar almaz; maçta şampiyonlara düşme hasarı yok.

## [0.19.0] — 2026-11-13
### Eklendi
- **Ekonomi ve dükkân** (P): başlangıç altını, pasif altın, öldürme/asist/ilk kan ödülü; 41 eşya, tarif, 6 yuva,
  iksir, satış; eşya kullanımı (1-6).
- Yeni istatistikler: mana, yenilenme, yetenek hızı, can çalma, büyü delme…
### Düzeltildi
- Vanilla doğal can yenilenmesi kapatıldı; şampiyon değişince eski kalkan taşınmıyor.

## [0.18.0]
### Eklendi
- **Geri çağırma** (B): 8 sn kanal, üsse ışınlanma; hareket/hasar/yetenek keser.
### Düzeltildi
- Taş Dev'in pasif kalkanı seçimin ilk anında yanlış hesaplanıyordu.

## [0.17.1]
### Değişti
- Yan koridor köşeleri yolu izliyor; otomatik saldırılar geri tepme yapmıyor, minyonlar oyuncuyu itmiyor.

## [0.17.0]
### Eklendi
- **Kuleler ve inhibitörler:** yıkım sırası, hedef önceliği, ısınma, arka kapı koruması, yenilenme, yeniden doğma,
  küresel altın, süper minyonlar; yerde menzil çemberi.
### Değişti
- Minyonlar şampiyonun yarısı boyunda.

## [0.16.0]
### Eklendi
- **Minyon dalgaları:** zamanlama, kuşatma minyonu, yükseltmeler, 6 kademeli hedef önceliği, son vuruş altını ve
  deneyim; özgün piksel dokular.

## [0.15.1]
### Düzeltildi
- Zamanla deneyim kazanımı kaldırıldı; deneyim yalnız öldürme ve minyonlardan.

## [0.15.0]
### Eklendi
- **MOBA istatistik sistemi:** tek veri dosyasından can/mana/zırh/büyü direnci/saldırı; fiziksel/büyü/gerçek hasar;
  normal saldırı; seviye 1-18, deneyim, yetenek geliştirme; can/mana HUD'u.

## [0.14.0]
### Eklendi
- **Nexus:** rakip nexus yıkılınca maç biter; yetenekler yapılara hasar vermez.

## [0.13.1]
### Eklendi
- Tab skor tablosu (portre, seviye, ulti durumu, eşyalar, Ö/Ö/A, minyon, altın).

## [0.13.0]
### Eklendi
- **Vadi maçı:** `/vadi`, takımlar, şampiyon seçim aşaması, ölüm ve doğma, öldürme/asist, fıskiye, maç HUD'u.

## [0.12.0]
### Eklendi
- Zincir Bekçisi, Tilki Büyücü, Yıldız Şifacısı, Taş Dev.

## [0.11.0]
### Eklendi
- Yetenek göstergesi (basılı tut-bırak, N ile hızlı atış), `config/sampiyonlar.json` ayarları, ayrılmış sunucu desteği.

## [0.10.0] / [0.10.1]
### Eklendi
- Şampiyonlara özgün skinler (herkes görür), birinci şahıs büyü animasyonları; seçiliyken pelerin gizlenir.

## [0.8.0] / [0.9.0]
### Eklendi
- İstemci efekt motoru (küre, ışın, yer çıkartması, silindir duvar, iz, patlama) ve 7 şampiyonun yeni görselleri.

## [0.7.0]
### Eklendi
- Kral Muhafızı, Işık Büyücüsü, Rüzgar Kılıcı, Kaşif.

## [0.6.0]
### Eklendi
- Takım sistemi ve ortak yetenek kütüphanesi (atılma, ışınlanma, kalkan, iyileştirme, susturma, havaya kaldırma,
  alanlar, geri dönen mermi).

## [0.1.0 – 0.5.x]
### Eklendi
- Temel: şampiyon çerçevesi, 4 yuvalı yetenekler, HUD, seçim ekranı, kitle kontrol, mermiler, otomatik testler.
- İlk şampiyonlar: Gece Avcısı, Güneş Muhafızı, Kara Büyücü.

# Kod yapısı (dizin ve sınıf haritası)

`CLAUDE.md`'den ayrıldı (05.12.2026): her oturuma yüklenmesin diye burada durur. Bir sistemin yerini ararken
tamamını okuma; ilgili satırı ara (`Grep` ile sınıf ya da konu adı). Yeni sistem/sınıf eklenince satırı buraya yaz.

```
src/main/java/com/kuzencraft/sampiyonlar/
  Sampiyonlar.java            giriş noktası, SECILI_SAMPIYON attachment
  SampiyonKomutu.java         /sampiyon [liste|sec <ad>|birak|sifirla]; argümansız = seçim ekranı (maçın seçim süresinde de; ekran seçmeden kapanınca sohbete tıklanabilir /sampiyon)
  KomutDili.java              komut adlarının dilleri (komutlar.json → takma adlar: /vadi = /rift...) + /mineleague (/ml) yardım
  mac/                        Mac (maç durumu, ölüm/doğma, skor), VadiKomutu (/vadi; /vadi kur onay = hazır harita VadiHaritasi → Vadi boyutu,
                              paket araclar/harita_paketle.py, gitignore'da; /vadi kur ozgun = VadiUretici; /vadi kamp = en yakın orman kampını oyuncunun yerine taşı),
                              HaritaKoruma (Vadi boyutunda yalnız yaratıcı op blok kırar/koyar/kullanır; patlama/ateş/mermi mixin'leri),
                              HaritaOnarim (maç başında kirli bölümler, sunucu açılınca ilk maçta tam tarama, /vadi onar: paketteki hâline döner;
                              yeni blok koyan yetenek/sistem setBlock kullanır, onarım maç başında geri alır), VadiNoktalari (üsler + koridorlar,
                              dünya klasöründe json; harita başına ayrı dosya: VadiNoktalari.dosyaAdi), HaritaTanimi (harita.json = varsayılan SR,
                              ek haritalar harita_<kimlik>.json; hazir() = seçili harita) + HaritaSecimi (/vadi harita <kimlik>, sampiyonlar_harita.json;
                              Ar-Ge 26 §2, CokHaritaTest; gerçek dünyaya yerleşim seçili haritayla, bir anda tek: VadiYerlesimi.harita;
                              köprü haritası (cerceve.kopru, ARAM) altını doldurmaz, yamaç yok, ayakları zemine uzatır: Insaci.ayakSutunu, AramYerlesimTest),
                              ARAM (Ar-Ge 26 §5): MacModu (KLASIK|ARAM, lol/aram.json katmanı), AramBuyuleri (Tuttur, Berrak Zihin; istemcide
                              MacModuPayload → BuyuSecimEkrani süzer), SaglikPaketleri, UsKapisi, AramSecimi (kartlar + takım kulübesi; SecimEkrani ARAM görünümü),
                              stat/AramDengesi (harita aurası + aram/denge.json şampiyon çarpanları); lobide harita/mod düğmeleri (LobiIslemPayload HARITA/MOD), Nexus, Minyon (yapay zekâ), Minyonlar (dalgalar, ödül, parça yükleme),
                              VadiYapisi → Kule / Inhibitor, Yapilar (yıkım sırası, koruma, yenilenme, altın; Kule: kaplama, Siper, aşınma; YapiYikimi: kalıntının taban izi 3 blok bariyer, minyon dolaşır),
                              GeriCagir (B), YenidenBaglanma (seçimde düşüp maçta dönen: Mac.gecKatil = seviye 1, başlangıç altını, şampiyon, üs; maçta düşüp gelen: durum UUID ile saklanır, can oranı/HUD geri gelir; ölüyken izleme kamerası OluKameraMixin ile kapalı), Odul (bounty: altına göre birikim, kapatma altını), Dukkan (altın, eşya, tarif, geri al = LoL Undo: GECMIS yığını, dükkândan çıkma/savaş/eşya kullanma siler; istemcide DukkanEkrani P, EsyaHud 1-6),
                              Minimap (görüşe göre birimler → istemcide MinimapHud sağ alt; doku araclar/minimap.py; orman/epik kampları KampBilgisi → KampPayload:
                              takım başına, sis kuralıyla, yalnız değişince),
                              Sis (savaş sisi: takım görüşü → SisPayload; istemcide Gorus: sisteki ve duvar arkasındaki
                              rakip çizilmez; renkler istemcide TakimRengi: herkes kendi takımını mavi görür),
                              Sesler (ses kuralları, data/sampiyonlar/sesler.json: konumlu ses en çok "mesafe" blok — mixin/SesMesafeMixin düzeyi
                              mesafe/16'ya kısar; minyon sesi Sesler.minyon: kısık, oyuncu başına sınırlı; yalnız oyuncunun duyacağı ses
                              Sesler.kisisel; sisteki ses SisSesMixin'de süzülür; SesTest),
                              ModSesleri (modun kendi ses olayları, assets/sampiyonlar/sounds.json + sounds/arayuz/*.ogg; P2 arayüz
                              sesleri araclar/arayuz_sesleri.py ile sentez; sunucudan kişisel arayüz sesi Sesler.arayuz = UI kategorisi; ArayuzSesTest),
                              Cali (çalı = uzun çimen/iri eğrelti kümesi), Gecitler (üs geçitleri: hazır haritadaki 4 cam duvar kutusu; kendi takımı/minyonu/mermisi geçer, rakip geçemez;
                              mixin/GecitMixin çarpışma şeklini iki tarafta aynı karar verir), Totem + Totemler (ward: 4 tuşu gizli totem, eşyalar 1-3/5-7,
                              dükkânda kontrol totemi; istemcide TotemRenderer), Sis duvar ışını + çalı + totem görüşü,
                              OrmanYavrusu (orman eşyaları, Çarpma evrimi, Canavar Avcısı), Roller (rol seçimi; Orman → Çarpma),
                              Orman + OrmanCanavari (kamplar, güçlendirmeler; istemcide CanavarRenderer),
                              Yengecler + NehirYengeci (nehir yengeci, hız türbesi), VadiBitkileri (patlangaç, nehirde bal meyvesi; yer arama uygunYer; BitkiTest, BitkiHaritaTest)
                              champion/SihirdarBuyuleri (F/G; istemcide BuyuHud, BuyuSecimEkrani),
                              Lobi (takım seçme lobisi: /vadi baslat açar, "hemen" lobisiz; BEKLEME içinde bayrak, Mac.baslat'ı çağırır; istemcide LobiEkrani; LobiTest)
                              Botlar + Bot + BotZeka (/vadi bot ekle|doldur|temizle|liste: Bot = FakePlayer, oyuncu listesine eklenir → Mac/Tab/minimap/sis
                              gerçek oyuncu gibi işler; zekâ: koridor, son vuruş, yetenek, kaçış/geri çağırma, dükkân; BotTakas: bana vuran rakibe karşılık/içeri gir/geri çekil, öldürme menzili, son vuruşa çıkanı cezalandırma; ayarlar data/sampiyonlar/botlar.json; BotTest, BotTakasTest),
                              BotZeka = sıralı Davranis zinciri; parçalar BotAlgi, BotHareket, BotSavas, BotYetenek, BotOrman, BotDukkan, BotTakim (takım beyni),
                              BotTakim (takım beyni: evre koridor→orta, görev koridor/it/toplan/hedef/savun, ortak odak, epik toplanma, grup kuşatması, üs savunması; botlar.json → takim; ölçüm BotOlcumTest -Dsampiyonlar.botOlcumGercekDk)
                              BotAram (yalnız ARAM: sağlık paketine yürüme, Tuttur atışı/atılma kararı, orman/totem süzgeci; botlar.json → aram, buyuSecimi.aram; AramBotDavranisTest)
                              Epikler + EpikCanavar (ejderha, Kadim, Baron; istemcide EpikRenderer), EjderRuhu (ruh ve Ejderha Yönü etkileri)
  stat/                       LoL sistemi: LolVeri (json), Statlar (seviye/mana/bonus), Hasar (hat + ×30 ölçek),
                              StatMotoru (öznitelik/yenilenme/TP), OtomatikSaldiri, Deneyim (TP kuralları),
                              EsyaPasifleri (eşya pasifleri/etkinleri: json "pasifler"/"aktif" tipleri, kritik; yeni eşya
                              pasifi = json + gerekirse yeni tip, şampiyon sınıfına değil; ek hasar için Hasar.procHasar);
                              minyon gibi LoL ölçekli oyuncu-dışı birimler champion/LolBirimi'yi uygular
                              Runler (LoL rünleri: json "runler", sayfa = Sampiyonlar.RUN_SAYFASI attachment; eşya pasifleri gibi
                              kancalı; yeni rün = json + Runler'de kanca, "uygulandi": false olanlar seçilemez; istemcide
                              RunSecimEkrani (seçim ekranındaki "Rünler"), RunHud; ikonlar araclar/run_ikonlari.py)
                              RunSayfalari (kayıtlı sayfalar + etkin sayfa: RUN_SAYFALARI, sınır runler/sayfalar.json; etkin değişince Runler.sec;
                              istemcide RunSayfalariEkrani koleksiyon (/sampiyon runler), RunSecimEkrani düzenleme, RunSayfaListesi seçimdeki açılır liste)
  mixin/                      LivingEntityHasarMixin (vanilla ölçek), RangedAttributeErisim (1024 can sınırı)
  champion/                   Champion (temel sınıf), AbilityManager, PlayerState, ChampionRegistry
                              ortak kütüphane: KitleKontrol, Hedefleme, Mermi, Hareket, Destek, Alan,
                              Gorsel, Takimlar, Lanet, efekt/CanCubugu (bütün birimlerin can çubuğu: üst üste binmeyen parçalar, her zaman önde) (lanetli hedefe büyü hasarının %'si gerçek hasar)
                              Yoldas (çağrılmış birim; YerlesikBirim = taret/bitki): sesi Yoldas.Ses (tür / Tanim.ses), çubuğu
                              efekt/MinyonGorseli (takım rengi CanCubugu.takimRengi), sisi Sis.gizlenebilirler (YoldasCubukTest)
                              efekt/GostergeYerlesimi (Ar-Ge 27): baş üstü çubuk/ad/KK yazısının ekran boyu sınırı (gorunum.json gosterge mc*) ve
                              şampiyon bloklarının ekran yerleşimi (rakip önce; SampiyonGorseli.hazirla minyonlardan önce); SavasYazilari birleştirir (BirimGostergeTest)
                              efekt/CubukNisani (Ar-Ge 27 tur 3): nişangâhın altındaki baş üstü bloğunun sahibi → yetenek/büyü paketi (cubukHedef) ve normal vuruş;
                              sunucuda champion/Hedefleme.cubukBaslat + mixin/NisanBakisMixin (rakibin bloğunda bakış gövdeye kilitlenir) (CubukNisanTest)
                              tur 4: adayları çizenler verir (CubukNisani.aday: SampiyonGorseli, MinyonGorseli minyon/canavar/yoldaş/kukla, KuleGorseli yapı);
                              şampiyon sınıfı önce, sınıf içinde en yakın; bakış kilidi yalnız şampiyonda (Katilim.sampiyonMu)
                              tur 5: efekt/UzakNisan (elimdeki hazır hedefli yeteneğin menzili: 40 bloktan uzak rakip bloğu ve duvar arkasındaki
                              rakibin soluk bloğu; gorunum.json gosterge mcUzakBlok*/mcDuvarArkasi*); duvar arkası aday normal vuruşa girmez,
                              bakış kilidi yalnız görüş hattı varken; sunucu sınırı Hedefleme.cubukSiniri (UzakNisanTest)
                              son vuruş göstergesi (LoL Last Hit Assist): sunucu stat/SonVurus (düz vuruş hasarım = SonVurus.duzVurus →
                              Hasar.sonMiktar; görülen rakip minyonlar, süper yok; destek infazı DestekGorevi.minyonInfazEsigi; SonVurusPayload,
                              değişince; gorunum.json sonVurus) → efekt/SonVurusGostergesi canla karşılaştırır, MinyonGorseli çubuğu beyaz
                              çizer; ayar GorunumAyari.sonVurusGostergesi (SonVurusTest)
                              Golgeler (gölge kopyaları: kayar, taklit eder, yer değiştirir), OlumIsareti (süredeki hasarı
                              biriktirip patlar), KanKokusu (düşük canlı düşman, yönelme); KitleKontrol.bastir (arınmaz) /
                              korkut; enerji kaynağı: json "kaynak": "ENERJI" (bedel "mana" anahtarında, eşyadan artmaz)
                              Kukla (antrenman kuklası, /sampiyon kukla dusman|dost|temizle; şampiyon sayılır;
                              yeni yetenek testlerinde zombi yerine bunu kullan — KuklaTest örnek)
                              GeciciDuvar (süreli gerçek blok arazi: Kıyamet halkası; maç başı geri alınır),
                              YonluKalkan (önden hasar azaltma + mermi durdurma: Kırılmaz)
                              KaymaKalkani (süreli % hasar azaltma + ilk KK'yı engelleme, minyon hariç: Hiçlik Geçişi)
                              CanEsigi (hasar öncesi eşik kancası: Mana Bariyeri), KalkanKirma, Kamuflaj (yakındaki rakip açığa
                              çıkarır: Kara Sis Laneti), Yutma (yutulan taşınır, hedef alınamaz, görünmez: Nehir Oburu)
                              GorunmezlikAlani (sahibini içindeyken gizleyen alan; saldırı/yetenek kilidi, hasarla açığa çıkma:
                              Alacakaranlık Perdesi), Gorunmezlik.gizliMi (rakip kulesinin gerçek görüşü gizliliği bozar;
                              Hedefleme.secilebilir + OtomatikSaldiri.hedefOlabilir), enerjide "maksEnerji" bonusu (Statlar.maxMana)
                              KaliciYuk (maç boyu kalıcı yük: Emici Darbe, Ziyafet; maç başında sıfır), CanBedeli (json "kaynak": "CAN",
                              yetenekte "canBedeli"/"canBedeliOran"), KkSavma (hareketsizleştirmeyi bir kez savuşturma kancası)
                              HedefliAtis (hedefe kilitli mermi: rüzgar duvarına takılır, yapılara da atılır; Parti 15)
                              DuvarAsimi (duvar aşan atılma/ışınlanma: Hareket.atilDuvarAsar / isinlanDuvarAsar, Nisan.duvarAsan();
                              istemcide DuvarOnizleme: basılı tutunca duvar yalnız istemcide cam, iniş halkası; DuvarAtilmaTest)
                              Alay (taunt), Durdurulamaz, AtilmaEngeli (atılma kesme/yere bağlama; Hareket.atil kancası),
                              VurusEngeli (normal vuruş boşa: Ruh Sığınağı), OlumErteleme (ölümü erteleyen pasifler, Mac'tan önce)
                              VurusDurumu (şarjör + sol tık yuvası istemciye: Champion.cephane/sonMermiOzel/solTikYuvasi →
                              VurusDurumuPayload, yalnız değişince; client/CephaneHud)
                              UzakBagisiklik (dairenin dışındaki şampiyonların hasarı işlemez: Hilal Muhafız),
                              KuleKapatma (düşman kulelerini süreli susturur + yapıya yetenek hasarı: Fırtına Getiren)
                              SicramaVurusu (normal vuruş yerine hedefe sıçrayıp değince vuruş isabeti: Rengar çalı/kamuflaj sıçraması)
                              KitOdunc (başka şampiyonun kitini ödünç alma: asıl durum + misafir durum, statlar çatal (Statlar.catalla);
                              tam kip = Viego ele geçirmesi (görünüm, eşya takası, serbest yuva), yuva maskesi = tek yetenek ödüncü;
                              AbilityManager.durum = etkin kit, asilDurum = asıl şampiyon, yuvaDurumu(slot); bitişte misafir kit
                              temizlenir; network/OduncPayload, client/OduncHud; Parti24ViegoTest bütün şampiyonları tarar;
                              misafir kodunun verdiği süreli bonus işaretlenir (Statlar.misafirEtiketi), bitişte asıl statlara geçmez)
                              tek yuva kipi (Ayar.tekYuva, Sylas Gasp): misafir yalnız o yuvada, statlar canlı ayna (Statlar.yansima:
                              okuma/yazma asıl statlara gider; YG'siz yetenekte SG → YG çevirisi); durum = asıl, misafir kitin kodu
                              KitOdunc.kapsamda çalışır; yuva atılınca Oduncu.oduncYuvasiKullanildi; tekrar basılamıyorsa
                              kullanimEnAz sonra biter, atılmış ultinin süren işleri ARTCI'da (tick + kapsam) kullanimSonrasi'na dek yaşar (Parti25SylasTest)
                              HucreAlani (1×1 zemin hücrelerinden alan: düz yol şeridi + çarpılan arazi parçasını iki koldan saran,
                              zamanla yayılan şerit; atılırken bir kez hesaplanır, içinde(p, şimdi) ve karolar() aynı kümeyi okur;
                              Viego E sisi. Duvar = basamaktan yüksek zemin farkı ya da baş hizası dolu sütun; Vadi dışı sütun duvar)
                              Kalinti (ölen şampiyonun bıraktığı, yalnız sahibinin normal vuruşla hedef aldığı görünmez varlık:
                              Viego hortlağı; çizimi stil efekti, istemcide yalnız sahibine seçilebilir)
                              Mermi.ENGELLER / Mermi.engellendi: rüzgar duvarı; yeni mermi yeteneği Mermi kullanmıyorsa
                              yolunu Mermi.engellendi ile kontrol etsin (KuklaTest'teki DURUMLAR listesine ekle)
  champion/champions/         (icerik/lol/main/java altında) şampiyon sınıfları (her biri @KayitSirasi(n); ChampionRegistry paketi tarar, liste yok)
                              ortak: Dokunulmazlik (hedef alınamaz), Katilim (öldürme/asist kancası), Champion'daki
                              otomatik saldırı kancaları (saldiriyaIzin/Carpani/Gorseli/Isabet), OtomatikSaldiri.ekVurus
                              ZamanKaydi (birim başına son N tick konum/bakış/can halkası: once, kayip; geri sarma: Ekko R)
  network/                    YetenekKullan, Durum, Efekt, Secim, EkranAc, Gorsel payload'ları
src/client/java/.../client/model/  3B şampiyon modelleri (docs/MODEL_REHBERI.md): Modeller (paket taraması, liste yok) ← sampiyon/<Ad>Modeli
                              (@ModelSahibi, ModelTanimi.kur(ModelKurucu)); üç tür: ek (EkModel: oyuncu modeli üstüne parça), tam
                              (VarlikModeli: oyuncu modeli gizli, mixin/PlayerModelMixin), minik (MinikIskelet + MinikModel);
                              ModelKatmani çizer, ModelCizimi çizim durumuna yazar (model, klip, elde silah, etiket boyu);
                              YakinDost (Ar-Ge 27): birinci şahısta kameraya çok yakın dost şampiyon/minyon saydam (ModelKatmani, MinyonRenderer)
                              anim/ (Klip, Klipler = ortak kitaplık, AnimasyonDurumu; sunucu champion/ModelAnimasyon →
                              EfektPayload.ANIMASYON); elde silah = istemcide ITEM_MODEL'li sahte yığın (envantere girmez)
src/client/java/.../client/   SampiyonlarClient (tuşlar: yetenekler 1/2/3/4, Ctrl+tuş derece artırma, eşyalar 5-0, totem " (KEY_GRAVE), F/G sihirdar büyüleri (şampiyon oynarken F el değiştirmez), U büyü seçimi, B geri çağır, P dükkan (maçta E envanter kapalı, yaratıcı hariç), N atış modu; maçta hotbar gizli, LoL HUD altta), YetenekHud, SecimEkrani (alfabetik + arama kutusu; LoL adlarıyla arama assets/sampiyonlar/arama_takma_adlari.json ← araclar/arama_takma_adlari.py, silinebilir), EfektDurumu,
                              VurusHissi (otomatik saldırı sonucu VurusPayload → nişangah işareti, kıvılcım, yapıya çarpma sesi;
                              nişan ışını yapının taşına çarpsa da yapıyı hedefler), Dokular, mixin/ (takla animasyonu, görünmezlik)
  GorunumAyari                görünüm tercihleri (config/sampiyonlar-gorunum.json; Ar-Ge 27): efekt yoğunluğu, ad gösterimi, yakın dost
                              saydamlığı, kenar uyarıları, renk körü; çizim kodu get().alan ile okur (docs/arge/27_..._teshis.md §4)
  KendiDurumHud               kendi durumum (Ar-Ge 27 C): hasar parlaması + hasar yönü yayı (sunucu stat/HasarYonu → HasarYonuPayload,
                              yön yalnız görünen kaynaktan), düşük can nabzı, ortada sert KK göstergesi (EtkiHud'un etki listesi; "Stunned!"
                              eylem çubuğu yazısını susturur); kenar katmanları tek yerde, tavanlı; ölçüler data/sampiyonlar/kendi_durum.json
  CephaneHud                  mermi göstergesi: yetenek sırasının üstünde şarjör simgeleri (dolu/boş, özel son mermi kırmızı uçlu),
                              dolumda "Yenileniyor N sn" + dolan çubuk; veri champion/VurusDurumu → VurusDurumuPayload (değişince);
                              aynı paketin solTikYuva'sı sol tıkı yeteneğe çevirir (SampiyonlarClient.saldiriTick); son mermi
                              sıradayken KendiDurumHud yan kızarması (GorunumAyari.sonMermiUyarisi) (CephaneHudTest)
  GorunumAyarEkrani           GorunumAyari'nın tek ekranı (X ekranındaki "Görünüm" düğmesi, /mineleague gorunum → GorunumEkraniPayload)
  efekt/KatmanAnahtari        savaş okunabilirliği ölçümü: yalnız testin açtığı çizim katmanı anahtarları (efekt, vanilya parçacığı
                              ← mixin/KatmanParcacikMixin, toz, can çubuğu, savaş yazısı, minyon) + salt okunur sayaçlar (Ciz ilkeli,
                              stil başına ilkel, çubuk dikdörtgenleri); varsayılan hepsi açık (SavasOkunabilirlikTest)
  efekt/Ciz (efekt bağlamı)   Ar-Ge 27 beyaz perde + sahiplik: EfektMotoru her yetenek efektini Ciz.baglamAc ile çizer; katki/saydam
                              dokulu ilkeller tek yerde ayarlanır (büyük yer dolgusu saydam, kare boyu katkı tavanı, büyük yüzeyin
                              gri/beyaz bileşeni ekran payıyla kısılır, efektYogunlugu/dostEfektYogunlugu); Ciz.takimKenari = yer/kafes/
                              sütun alanının takım kenarı (dost mavi düz, rakip kırmızı kesikli); paket GorselPayload.sahip (takım + kendi
                              biti; GorselEfekt.gonder/mermi merkezde ekler, varlık kimliği yok) (EfektSahiplikTest)
                              Ar-Ge 27 tur 4 (gorunum.json efektOkunurlugu): kamera içindeyken/ekranı kaplayan büyük yer dolgusu
                              incelir (Ciz.icDolgu, açısal ekran payı zeminPayi; geniş bantlı halka kenar sayılmaz, varlık alanına
                              otomatik takım kenarı), dikey sütun/ışın (dikeyBoy ≥ mcSutunBoy) saydam + renk tavanı; TakimTozu yakın toz seyrek/küçük
                              Ar-Ge 27 tur 6: yön atışı mermisine kameraya dönük takım halkası (Ciz.mermiSahipligi ← Efektler.Mermi.yonAtisi),
                              ışına iki yan kenar şeridi (Ciz.isinSahipligi: yalnız stilin eksende çizdiği aralık, Ciz.isinIzleBasla/isinIzKaydet); yer dolgusu toplam opaklık tavanı (Ciz.ZeminPayi kayıtları,
                              kare sonunda Ciz.zeminTavani; rakip payı); sayaçlar KatmanAnahtari.SAHIPLIK / zeminOzeti, test anahtarı zeminTavaniKapali
src/gametest/                 TumTestler (tek giriş: *Test sınıflarını kendi bulur; test listesi yok), @Katman (HIZLI/ORTA/GECE/ELLE/DENEME;
                              notsuz = ORTA), TestSifirla (testler arası statik kancalar), TestAtlandi; yeni test = yeni dosya, başka kayıt yok
                              katalog: `python araclar/test_katalogu.py [aranan]` (sınıf javadoc'u + @Katman); buraya test satırı yazma
src/main/veri/                lang/<dil>/ motor dil parçaları (+ icerik/lol/veri: lol/ ve içerik dili) → derlemede tek dosya
icerik/lol/                   içerik seti (tek set): main/java, client/java, main/resources, gametest/java, veri, araclar
icerik/lol/main/resources/assets/sampiyonlar/textures/gui/{yetenek,portre,esya,runler}/   araclar/resimler.py vb. üretir
araclar/resimler.py           piksel sanat ikon/portre üretici (Pillow; yeni şampiyon icerik/lol/araclar/resim/<id>.py); skinler.py
                              (yeni: icerik/lol/araclar/skin/<id>.py), minyonlar.py, efekt_dokulari.py (motor)
araclar/parcalar.py           parçalı veriyi okur/yazar (lol_oku, dil_oku, dil_yaz, dil_parcasi; gradle veriBirlestir'in eşi)
araclar/kaynak_ac.sh          MC kaynaklarını build/mcsrc altına açar (grep için)
araclar/savas_olcum.py        SavasOkunabilirlikTest çıktısı: katman kapsamı, kadro başına temas sayfası, ozet.txt;
                              --karsilastir <önceki> (önce|sonra + ölçüm farkı + piksel farkı), --kaydet <hedef>
araclar/minimap.py            kuşbakışı taramadan (-PharitaTara="-52,-71,228,209,1,0"; kırpık, kabartmalı) minimap dokusu
araclar/harita_plani.py       özgün harita oyun planı (düzen icerik/lol/veri/harita/duzen_<ad>.json → docs/arge/26_ekler/duzen_*.png, ölçümler);
                              gri_kutu.py (plan → sutunlar.bin + harita_<kimlik>.json; oyunda GriKutuInsaTest -PgriKutu=build/gri_kutu/aram_sr),
                              harita_denetle.py (paket ↔ plan kuralları, --harita=aram --kati), harita_sanat.py (aşama 3; hâlâ Iron Vale teması).
                              Ironvale'den kopya (Ar-Ge 26 aşama 2); ek harita araçlara --harita=<kimlik> ile (parcalar.harita_tanimi). ARAM: AramHaritaTest
araclar/harita_olcekle.py     Howling Abyss → haritalar/aram (5/8 ölçek; köprü dışı arazi kesilir, düşme noktalarına + dış halkaya bariyer;
                              build/harita-olcek/dusme.txt), sonra harita_paketle.py --harita=aram
```

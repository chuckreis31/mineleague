# Maç içi arayüz notları (LoL'den esinlenme)

Kaynak: interfaceingame.com'daki League of Legends ekran görüntüleri (Scoreboard, Buy items, Victory, In game; 15 Kasım 2026).
Görüntüler yalnızca tarayıcıda incelendi; hiçbir Riot görseli (doku, ikon, çerçeve, yazı tipi, logo) indirilmedi,
kopyalanmadı ya da izi çıkarılmadı. **Alınan: yerleşim, oran, bilgi düzeni, renk mantığı, davranış. Bizim: bütün
çizimler** (kod içi dolgu/çizgi, `araclar/` ile üretilen özgün dokular, Minecraft yazı tipi ve eşya simgeleri).
Riot'la yazışma sürüyor (bkz. CLAUDE.md); izin gelmeden Riot varlığı eklenmez.

## Karşılaştırma

| Parça | LoL'de | Bizde (önce) | Yapılan / yapılacak |
|---|---|---|---|
| Alt orta HUD düzeni | Tek blok: solda yuvarlak portre + seviye rozeti (TP halkası), ortada pasif + Q W E R + D F, altında can ve mana çubukları, sağda ayrı plakada 3×2 eşya + totem + geri çağırma, altında altın | Parçalar dağınık: yetenekler ortada, seviye kutusu solda ayrı, büyüler ve eşyalar sağda başka hizada, altın eşyaların üstünde | **Yapıldı**: `AltPanel` ortak yerleşim; portre (kare, iki tonlu çerçeve), seviye rozeti, TP portrenin altında; ana plaka (rün + 4 yetenek + 2 büyü + çubuklar), eşya plakası (3×2 + totem + geri çağırma + altın) |
| Yetenek bekleme | İkon kararır, saat yönünde açılan gölge, ortada büyük beyaz saniye (1 sn altında ondalık) | Yukarıdan aşağı karartma + küçük sayı | **Yapıldı**: saat yönünde gölge (`AltPanel.saatKarartmasi`), ortada saniye; büyü, rün, eşya ve totem de aynı |
| Yetenek derecesi | İkonun altında küçük noktalar | Altta çentik çizgisi | **Yapıldı**: altın/koyu noktalar |
| Seviye atlama | Yeteneklerin üstünde "LEVEL UP! +1" ve geliştirilebilenlerin üstünde altın ok kutuları | Seviye kutusunda "+N", ikon köşesinde "+" | **Yapıldı** ("SEVİYE ATLADIN! +N" / "LEVEL UP! +N" + özgün ok kutusu) |
| Mana yetersiz / öğrenilmemiş | Mavi örtü / gri | Aynı mantık | Korundu |
| Tuş harfi | İkonun sol altında küçük | Sağ altta | **Yapıldı** (sol alt) |
| Can / mana | Yeşil (düşükte değişmez), 100 canlık çentikler, ortada "can / en çok", sağda yenilenme; mana mavi | Düz renk | **Yapıldı**: degrade dolgu, çentikler, düşük canda kırmızı, kalkan beyaz. Yenilenme sayısı **yapılmadı** (StatPayload'da yok) |
| Eşyalar | 3×2 + totem, tuş numarası köşede, etkin eşyada saat gölgesi; altında sikke + altın | 3×2 ızgara, altın üstte yazıyla | **Yapıldı** (geri çağırma yuvası totemin altında, B) |
| Ölü iken | Ekran grileşir, portrede büyük doğma sayacı | Ortada büyük kırmızı "Yeniden doğma: N" | **Yapıldı**: gri örtü + portrede sayaç. Sunucunun "ÖLDÜN" başlığı (vanilla title) duruyor — LoL'de yok, **yapılacak** (sunucu tarafı, `Mac`) |
| Sağ üst | "30 vs 7 · ⚔ K/D/A · CS · süre", altında FPS/ping | Üst ortada skor şeridi, sağ üstte K/Ö/A | **Yapıldı**: tek şerit sağ üstte (dost mavi, rakip kırmızı) |
| Üst orta | Yapı/ejder sayaçları (moda göre) | Nexus çubukları | Nexus çubukları inceltildi (bizde Nexus canı oyun bilgisi olarak kalıyor) |
| Tab tablosu | İki takım **yan yana**; satır: büyüler+rün, yuvarlak portre + seviye, CS, K/D/A, 6 eşya + totem; ölü satır kırmızı + doğma sayacı; başlıkta ortada takım öldürmeleri, yanlarda kule/ejder | Alt alta iki takım, geniş satırlar, sütun başlıkları | **Yapıldı**: geniş ekranda yan yana, dar ekranda alt alta, sığmazsa ölçeklenir; ölü satır kırmızı + sayaç, ulti noktası, kendi satırın altın çerçeve; başlıkta ortada öldürmeler, yanlarda altın + Nexus. Satırda sihirdar büyüleri ve rün **yapılmadı** (TabloPayload'da yok); kule/ejder sayıları **yapılmadı** (MacPayload'da yok) |
| Dükkân | Solda sekmeler + arama + eşya listesi (kart: simge, ad, kısa açıklama, fiyat), sağda "dönüşür" satırı, tarif ağacı, seçili eşya + SATIN AL; altta envanter + altın + geri al/sat | Aynı bilgi düzeni (ızgara liste, sağda tarif ağacı + satın al + açıklama, altta envanter) | **Yapıldı**: iki özgün plaka, altın envanterin yanında sikkeyle. Arama kutusu ve "geri al" **yapılmadı** |
| Maç sonu | Büyük ZAFER/BOZGUN afişi, sonra istatistik ekranı | Üstte küçük yazı; istatistik ekranı (MacSonuEkrani) zaten LoL düzeninde | **Yapıldı**: ortada büyük ZAFER / BOZGUN afişi; MacSonuEkrani korunuyor |
| Ölüm özeti | Alt ortada ölüm özeti paneli | Ortanın altında | Panelin üstüne taşmayacak şekilde sınırlandı |
| Xaero minimap adları | — | Ham anahtar ("entity.sampiyonlar.kule") | **Yapıldı**: bütün mod varlıklarına `entity.sampiyonlar.<id>` (tr/en); DilTest denetler |

## Ölçek ve pencere

- Alt panel ölçeklenir: önce minimapla çakışmayacak kadar küçülür (en az %75), yetmezse minimap panelin üstüne çıkar.
- Tab tablosu: genişlik iki sütuna yetiyorsa yan yana, yoksa alt alta; ekrana sığmazsa bütün tablo küçülür.
- Maç dışında (şampiyon seçili, maç yok) panel vanilla hotbarın üstünde durur, eşya plakası çizilmez.
- Test görüntüleri: `MacTest` 1920×1080'de GUI ölçeği 2 ve 3 için `arayuz-hud-olcek*`, `arayuz-tab-olcek*`.

## Sonra yapılabilecekler

- Can/mana yenilenme sayıları (StatPayload'a alan).
- Tab satırında sihirdar büyüleri + ana rün; başlıkta kule/ejder sayıları (TabloPayload/MacPayload'a alan).
- Dükkânda arama kutusu ve "geri al".
- Sunucunun ölüm başlığını kaldırıp yalnız gri ekran + portre sayacı.
- Portre için yuvarlak çerçeve dokusu (`araclar/resimler.py` ile özgün).

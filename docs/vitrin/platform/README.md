# Modrinth / CurseForge görselleri (0.43.0)

Yüklemeye hazır. Hepsi 1920×1080 PNG (bant 1920×480, simge 512×512), her biri 10 MB'ın altında.

| Dosya | Nereye | Galeri başlığı (EN) | Açıklama (EN) |
|---|---|---|---|
| `simge-512.png` | Modrinth **Icon**, CurseForge **Logo** | — | — |
| `01-kapak.png` | Galeride **Featured** (ilk) | MineLeague | Promotional illustration (not an in-game screenshot). |
| `02-sampiyon-secimi.png` | Galeri | Champion select | Pick by role, lock in, choose summoner spells and runes. |
| `03-kadro.png` | Galeri | 29 original champions | Every champion has its own skin, passive and four abilities. |
| `04-harita.png` | Galeri | The map | Three lanes, jungle and river. Map: "Re League of Legend Summoner's Rift" by its creator on Planet Minecraft. |
| `05-yetenek-dalga.png` | Galeri | Abilities | Ground indicators and effects for every ability. |
| `06-yetenek-ates.png` | Galeri | Abilities | Training dummy: `/sampiyon kukla dusman`. |
| `07-yetenek-buz.png` | Galeri | Abilities | — |
| `08-dukkan.png` | Galeri | Shop | 90+ items with recipes (P). |
| `09-epik-canavarlar.png` | Galeri | Epic monsters | Voidgrubs, Herald and Baron. |
| `10-menzil-halkasi.png` | Galeri | Attack range ring | New in 0.43.0 — toggle with K. |
| `11-tab-tablosu.png` | Galeri | Scoreboard | Tab: K/D/A, CS, gold and items by role. |
| `12-mac-sonu.png` | Galeri | Post-game | Overview and damage graph. |
| `bant-1920x480.png` | Açıklamanın en üstü (Markdown resmi) | — | Promotional illustration. |

## Kaynak
- **Kapak ve bant:** Codex (ChatGPT görsel üretimi) ile 16 Kasım 2026'da üretildi; referans olarak modun logosu, kadro ve
  harita ekran görüntüleri verildi, Riot/LoL öğesi kullanılmaması istendi. Bunlar **tanıtım çizimi**, oyun içi görüntü değil;
  galeride açıklamaya "Promotional illustration" yaz (platformlar yanıltıcı görsel istemez).
- **Diğerleri:** gerçek oyun içi ekran görüntüleri, `.\gradlew.bat runClientGameTest -Ptest=VitrinTest` (pencere 1920×1080,
  GUI ölçeği 3; çıktı `build/run/clientGameTest/screenshots`). `04-harita.png` 854×480'den büyütüldü (VadiHaritasiTest hazır
  haritayı ayrı açıyor); daha keskini için oyunda elle çekilebilir.
- Seçim ekranının arkasındaki bulanık sohbette "Summoner's Rift" yazısı var ama okunmuyor.
- Harita görüntüsü üçüncü kişinin haritası: galeri açıklamasında atfı tut.

Riot konusu: [../../YAYIN_DURUMU.md](../../YAYIN_DURUMU.md).

## Yükleme durumu (16 Kasım 2026)
- **Modrinth:** `modrinth.com/mod/mineleague` taslak; simge, 12 galeri görseli, açıklama, LGPL-3.0-only, etiketler
  (Game Mechanics, Minigame, Adventure öne çıkan; Equipment, Magic, Mobs), sürüm `0.43.0-alpha+mc26.3` (Alpha, Fabric,
  26.3, istemci+sunucu gerekli, Fabric API gerekli) + kaynak jar'ı (kullanıcı kararı: ham hâliyle). Para kazanma kapalı.
  İçerik bildirimleri: yapay zekâ (kod, görsel, metin) ve türev içerik (hazır harita). 16 Kasım 2026: incelemeye gönderildi (Under review).
- **Modrinth, 22 Kasım 2026:** yapay zekâ kapağı (`01-kapak`) galeriden silindi (içerik kuralı 6.2: sayfada yapay zekâ görseli
  yasak, simge ve bant dahil; yeniden yükleme). Kaynak jar'ı silinemedi: LGPL'de Modrinth ya depo bağlantısı ya da her
  sürümde kaynak dosyası istiyor (inceleme sırasında eksiltmeyi reddediyor). Proje hâlâ incelemede, sürüm 0.43.0.
  Aynı gün iki beyan düzeltildi (kullanıcı onayı): yapay zekâ (sayfa metni, modeller, simge betiği eklendi) ve türev içerik
  ("geri kalanı özgün" çıktı; kitler, sayılar, eşya adları, terimler LoL'den). Özet, açıklama, galeri yazıları eski.
- **Modrinth, 25 Kasım 2026 (0.62.0):** açıklamada (EN + TR) ve türev beyanında "eşya adları LoL'den" kalktı; yeni ifade: kitler, sayılar ve
  terimler LoL'den, şampiyon/yetenek/eşya/rün adları özgün. CurseForge açıklamasında bu iddia yoktu.
- **CurseForge:** proje 1809014 oluşturuldu (moderatör onayına girdi); Adventure and RPG + Magic, Armor/Tools/Weapons,
  Mobs; LGPLv3; üçüncü taraf dağıtım açık; dosya `MineLeague 0.43.0-alpha (MC 26.3)` (Alpha, Fabric, 26.3, Java 25,
  istemci+sunucu, Fabric API gerekli); 12 görsel. CurseForge görsel sınırı 2 MB olduğu için `curseforge/` altındaki JPG
  kopyaları yüklendi. Not: Alpha dosyalar CurseForge uygulamasında görünmez, yalnız proje bağlantısıyla iner.

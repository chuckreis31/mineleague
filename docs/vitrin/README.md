# Vitrin görselleri (taslak)

`runClientGameTest` ekran görüntülerinden derlendi (16 Kasım 2026, 0.42.1; 10, 13, 14: 0.43.0). 854×480, çoğu düz test dünyasında;
platform galerisi için yeterli ama **asıl vitrin için gerçek bir maçta 1920×1080 elle çekim önerilir**
(liste ve ipuçları: [../YAYIN.md](../YAYIN.md#görseller)).

| Dosya | Kaynak test | İçerik |
|---|---|---|
| 01-kadro-29-sampiyon.png | KadroTest | 29 şampiyonun skinleri yan yana |
| 02-vadi-mavi-us.png | VadiHaritasiTest | Hazır harita: mavi üs * |
| 03-vadi-kusbakisi.png | VadiHaritasiTest | Hazır harita: koridorlar ve nehir * |
| 04-vadi-kirmizi-us.png | VadiHaritasiTest | Hazır harita: kırmızı üs * |
| 05-mac-hud-minimap.png | VadiHaritasiTest | Maçta HUD, minimap ve üs * |
| 06-dukkan.png | DukkanTest | Dükkân (P) |
| 07-yetenek-isik-buyucusu-r.png | GorselEfektTest | Işık Büyücüsü R ışını |
| 08-yetenek-sancak-prensi-r.png | GorselEfektTest | Sancak Prensi R halkası |
| 09-epik-canavarlar.png | GorselEfektTest | Larvalar, Gözcü, Baron |
| 10-tab-tablosu.png | MacTest | Tab skor tablosu (0.43.0: rol sırası, GUI ölçeği 3) |
| 11-mac-sonu-ozet.png | MacSonuTest | Maç sonu özeti |
| 12-mac-sonu-hasar-grafigi.png | MacSonuTest | Maç sonu hasar grafiği |
| 13-menzil-halkasi-yakin.png | MenzilHalkasiTest | 0.43.0: yerde saldırı menzili halkası (K), yakın dövüşçü |
| 14-menzil-halkasi-menzilli.png | MenzilHalkasiTest | 0.43.0: menzil halkası, menzilli şampiyon |

\* Haritanın görüntüsü: Planet Minecraft "Re League of Legend Summoner's Rift" haritası, bütün hakları yapımcısına ait
(bkz. [../../NOTICE.md](../../NOTICE.md)). Galeride kullanırken atfı açıklamada tut.

Yeniden üretmek: `.\gradlew.bat runClientGameTest -Ptest=KadroTest,GorselEfektTest,MacTest,DukkanTest,MacSonuTest,VadiHaritasiTest,MenzilHalkasiTest`
→ `build/run/clientGameTest/screenshots/`.

Nexus'un yeni bariyerli hâli için görsel yok: düz test dünyasındaki `mac-nexus` görüntüsü bir şey göstermiyor; hazır
haritada maç içinde elle çekilmeli.

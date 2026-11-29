# AutoModpack ile modları arkadaşlara otomatik dağıtma

Amaç: modun yeni sürümünü (ve diğer modları) yalnızca **sunucuya** koymak; arkadaşların sunucuya girince eksik ya da eski
modları kendiliğinden indirsin. Kaynak: AutoModpack belgeleri (moddedmc.wiki/en/project/automodpack), 14 Kasım 2026.

- Sürüm: **AutoModpack 5.0.0-rc.7** (Modrinth, 24 Ekim 2026). 26.3 + Fabric destekli. "rc" = sürüm adayı, tam kararlı değil.
- Tek bir jar bütün Minecraft sürümleri ve yükleyiciler için. Hem **sunucuda** hem **her oyuncuda** olmalı.
- Varsayılan bağlantı modu (`HOLEPUNCH`) modları **Minecraft portunun üstünden** gönderir: **ek port açmak gerekmez.**

> ⚠️ AutoModpack, bağlandığın sunucunun bilgisayarına program dosyası (mod) indirmesine izin verir. Arkadaşların bunu
> yalnızca **senin** sunucun için kullansın.
>
> ⚠️ Bizim modun içinde indirilen Sihirdar Vadisi haritası gömülü. Harita sayfası dağıtımı yasaklıyor; kullanıcı
> yapımcının izin verdiğini bildirdi (14 Kasım 2026; yazılı mı, henüz kayıtlı değil). Atıf ve bağlantı korunmalı.
> Herkese açık sunucu için ayrıca Riot konusuna bak: [YAYIN_DURUMU.md](YAYIN_DURUMU.md).

---

## 1. Sunucu (bir kez)

1. **Sunucu klasörünü yedekle.**
2. [Modrinth'ten AutoModpack](https://modrinth.com/mod/automodpack) indir (5.0.0-rc.7 ya da daha yenisi).
3. Jar'ı sunucunun `mods/` klasörüne koy (yanında `fabric-api` ve `sampiyonlar-0.x.x.jar` zaten olmalı).
4. Sunucuyu **bir kez başlat**. AutoModpack şunları oluşturur:
   - `automodpack/` klasörü, içinde `server.conf`
   - `automodpack/host-modpack/main/` (oyunculara gidecek ek dosyalar buraya; içinde `resourcepacks/`, `shaderpacks/`)
5. **Sunucunun `mods/` klasöründeki her jar otomatik olarak pakete girer** (`from-server: mods/*.jar`). Yalnız sunucuda
   çalışan modlar mümkün olduğunca otomatik ayıklanır.
6. **Yalnız oyuncuda çalışan modları** (sunucuda olmayanlar) şuraya koy: `automodpack/host-modpack/main/mods/`.
   Senin "Sihirdar Vadisi Test" kurulumundan bunlar:
   - `sodium-fabric-…jar`, `ImmediatelyFast-Fabric-…jar`, `entityculling-fabric-…jar`, `dynamic-fps-…jar`,
     `xaerominimap-fabric-…jar`, `modmenu-…jar`
   - (`voicechat` ve `DistantHorizons` iki tarafta da çalışır: sunucunun `mods/` klasöründe varsa otomatik gider,
     yoksa bunları da buraya koy.)
   - İstersen hazır ayarlar için `automodpack/host-modpack/main/options.txt` (tuş atamaları dahil) da koyabilirsin.
7. Değişikliği yayınla: sunucu konsolunda ya da oyunda (op) **`/automodpack generate`**. (Sunucu her açılışta da kendiliğinden
   yeniler.)
8. **Doğrulama adresi** (arkadaşların "bu gerçekten senin sunucun mu" ekranıyla uğraşmasın): sunucu konsolunda
   **`/automodpack host fingerprint share <sunucu-adresin>`** çalıştır; yazdığı adresi arkadaşlarına ver, onlar
   sunucuyu Minecraft'ta **bu adresle** eklesin. (Alternatif: `/automodpack host fingerprint` ile parmak izini
   paylaşmak; ilk girişte yapıştırırlar.)

`automodpack/server.conf`'u değiştirmen gerekmez. İşine yarayabilecek birkaç ayar:
- `require-modpack = true` (varsayılan): AutoModpack'i olmayan oyuncu sunucudan atılır, ona indirme bağlantısı gösterilir.
- `bandwidth-limit = 0`: yükleme hızı sınırı (Mbps). Ev internetinde yavaşlarsa örneğin `20` yap.
- Değişiklikten sonra `/automodpack config reload`.

## 2. Her arkadaş (bir kez)

1. Prism Launcher'da **yeni, temiz bir kurulum** oluştur: Minecraft **26.3**, yükleyici **Fabric**.
2. O kurulumun `mods/` klasörüne **yalnızca** AutoModpack jar'ını koy (sunucudakiyle **aynı sürüm**).
3. Oyunu aç, sunucuya **senin verdiğin adresle** gir.
4. Ekranda kaç dosya indirileceği yazar. Modrinth'te bulunamayan jar'lar (bizim `sampiyonlar` modu bunlardan biri) ayrıca
   listelenir; **bunları indirmeyi kabul et** (yoksa mod gelmez).
5. İstediğinde **oyunu yeniden başlat**. Bundan sonra güncellemeler açılışta kendiliğinden iner.

## 3. Yeni sürüm çıkınca (her seferinde)

1. Sunucuyu kapat ya da açıkken: sunucunun `mods/` klasöründeki eski `sampiyonlar-*.jar`'ı sil, yenisini koy.
2. Sunucuyu başlat (ya da açıksa `/automodpack generate` + modu yüklemek için yeniden başlat).
3. Arkadaşların oyunu açıp girdiğinde yeni jar'ı kendileri alır; mod değiştiği için bir kez yeniden başlatmaları istenir.

**Artık kimseye jar atmana gerek yok.**

## Sık sorunlar

- **"AutoModpack yok" diye atıldım:** oyuncunun kurulumunda AutoModpack jar'ı eksik ya da sürümü farklı.
- **Mod gelmedi:** ilk girişte Modrinth dışı dosyaları (bizim mod) kabul etmemiş olabilir; kurulumu sil, tekrar gir.
- **Sunucu bir panelde / proxy arkasında:** varsayılan mod yine Minecraft portunu kullanır; sorun çıkarsa belgelerin
  "Hosting and connections" ve "Proxies" sayfalarına bak.
- Ayrıntılı belge: https://moddedmc.wiki/en/project/automodpack/docs

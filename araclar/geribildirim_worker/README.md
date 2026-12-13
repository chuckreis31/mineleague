# MineLeague geri bildirim alıcısı (Cloudflare Worker + D1)

Oyuncu maç sonunda geri bildirim penceresinde **Gönder**'e basınca, mod (Minecraft sunucusu) küçük bir JSON'u internetteki
bu adrese yollar. Ayrıca her maç bitince sunucu, kimlik içermeyen **maç verisini** aynı adrese bir kez yollar (varsayılan açık,
kapatılabilir; kesin tanım: `docs/arge/12_mac_verisi_toplama.md`). Bu klasör o adresin arkasındaki küçük programı içerir.
Jar'a girmez; yalnız bir kez kurulur.

> **Bu kurulumu sen yapacaksın.** Hesap açmak, anahtar üretmek ve yayına almak kullanıcının işi; kod yalnız hazırlandı.
> Aşağıdaki Cloudflare ekran adları zamanla değişebilir. Bir menü bulamazsan Cloudflare'in "Workers" ve "D1" belgelerine bak
> (developers.cloudflare.com). Benim doğrulayamadığım yerleri **[doğrula]** diye işaretledim.

## Ne yapar?

| Adres | Kim çağırır | Ne olur |
|---|---|---|
| `POST /` | mod (Minecraft sunucusu) | Gövdedeki `tur`a göre: `geribildirim` (en çok 4 KB) ya da `mac` (en çok 32 KB). Doğrular, veritabanına yazar. Yalnız `application/json`. |
| `GET /` | herkes | Tek satırlık bilgi metni. Veri göstermez. |
| `GET /liste`, `GET /ozet`, `DELETE /kayit/<id>` | **yalnız sen** (gizli anahtarla) | Geri bildirim: okuma, özet, silme. |
| aynı okuma uçları (silme hariç) | rapor ajanı (`RAPOR_ANAHTARI` ile, isteğe bağlı) | Yalnız okuma. |
| `GET /mac/ozet`, `GET /mac/liste` | **yalnız sen** (gizli anahtarla) | Maç verisi: özet, liste. |

Kayıt altına şunlar yazılır: alınma zamanı, metin, puan, konu, şampiyon, dil, mod sürümü, maç kimliği, kaynak.
**IP adresi, kullanıcı adı, UUID, User-Agent ve ülke bilgisi yazılmaz.** IP yalnız hız sınırı için, her gün değişen gizli
bir tuzla özetlenip sayılır ve ertesi gün silinir (ham IP hiçbir yerde durmaz).

Maç kaydına yalnız sözleşmedeki (`docs/arge/12_mac_verisi_toplama.md` §6) alanlar yazılır: sürümler, gün, süre, kazanan,
insan/bot sayısı, rastgele sunucu numarası, takım sayıları, şampiyon satırları (kimlik yok) ve olay çizelgesi. Sözleşmede
olmayan tek bir alan bile gelirse kayıt **reddedilir** (400 `bilinmeyen_alan`); UUID'ye benzeyen değer de reddedilir
(`kimlik_benzeri`). Aynı maç iki kez gelirse (aynı sunucu + gün + süre + oyuncu satırları) bir kez kaydedilir.

Sınırlar `src/mantik.js` dosyasının başındaki `SINIRLAR` bölümünde. Geri bildirim: IP başına saatte 20 / günde 100 kabul,
bütün dünyadan günde 5000 kabul. Maç (ayrı sayaçlar): IP başına saatte 6 / günde 60, aynı sunucu numarası saatte 6, bütün
dünyadan günde 10000. Kayıtlar 365 gün sonra silinir. Sayıları oradan değiştirebilirsin.

## Önce: bilgisayarında dene (Cloudflare gerekmez)

Node.js gerekir (sürüm 22.13 ya da üstü; https://nodejs.org adresinden LTS indir). Sonra bu klasörde:

```bash
npm test
```

58 testin hepsi `✔` olmalı. (Testler ağa çıkmaz; veritabanı yerine bellekte gerçek SQLite kullanır.)

## Kurulum, adım adım

### 1. Cloudflare hesabı (ücretsiz)

1. https://dash.cloudflare.com/sign-up adresinden hesap aç (e-posta + parola; e-postayı doğrula).
   Kredi kartı **istenmemeli**; istiyorsa dur ve bana sor. **[doğrula]**
2. Giriş yaptıktan sonra sol menüden **Workers & Pages** bölümüne gir. İlk seferde bir `*.workers.dev` alt alan adı
   seçmen istenebilir (ör. `mineleague`). Adresin `https://mineleague-geribildirim.<senin-alt-alanın>.workers.dev`
   biçiminde çıkacak. Alt alan adında kişisel bir bilgin (adın, e-postan) **olmasın**, çünkü adres modda herkese görünür.

### 2. Araçları kur (wrangler)

`wrangler`, Cloudflare'in komut satırı aracıdır. Ayrıca bir şey kurmana gerek yok, `npx` ile çalışır. Bu klasörde:

```bash
npx wrangler login
```

Tarayıcı açılır, Cloudflare'e "izin ver" dersin. (Bu adım hesabına bağlanır; yalnız kendi bilgisayarında yap.)

### 3. Ayar dosyasını hazırla

```bash
copy wrangler.toml.ornek wrangler.toml
```

(Mac/Linux'ta `copy` yerine `cp`.) `wrangler.toml` dosyasını bir yazı düzenleyicide aç. Henüz doldurmayacağın iki yer tutucu var:
`<CLOUDFLARE_HESAP_KIMLIGI>` ve `<VERITABANI_KIMLIGI>`. Hesap kimliğini bulmak için:

```bash
npx wrangler whoami
```

çıktıdaki "Account ID" (32 karakterlik değer) olur. `wrangler.toml` depoya girmez (`.gitignore`).

### 4. Veritabanını (D1) oluştur

```bash
npx wrangler d1 create mineleague-geribildirim
```

Çıktıda `database_id = "xxxxxxxx-xxxx-..."` satırı çıkar. Bu değeri `wrangler.toml` içindeki `<VERITABANI_KIMLIGI>`
yerine yaz. (Araç "ayar dosyasına ekleyeyim mi?" diye sorarsa **hayır** de; zaten ekledik.) **[doğrula: çıktının biçimi sürüme göre değişebilir]**

### 5. Tabloları oluştur

```bash
npx wrangler d1 execute mineleague-geribildirim --remote --file=schema.sql
```

`--remote` önemli: bu, internetteki gerçek veritabanına yazar (olmazsa yalnız bilgisayarındaki deneme kopyasına yazar).
Birden çok kez çalıştırmak zararsızdır.

### 6. İki gizli değeri üret ve gir

İki ayrı, uzun, rastgele değer gerekir. **Bunları bir yere (depoya, sohbete, ekran görüntüsüne) yazma**; yalnız
parola yöneticine kaydet.

- `TUZ`: IP özeti için günlük tuz. Kullanıcıya hiç gösterilmez; kaybedersen yenisini üretmen yeter.
- `OKUMA_ANAHTARI`: geri bildirimleri okuma/silme parolan. Kaybetme; kaybedersen yenisini üretip yeniden girersin.

Rastgele değer üretmek için (her seferinde bir tane; çıktıyı kopyala):

```bash
node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"
```

Sonra her biri için:

```bash
npx wrangler secret put TUZ
npx wrangler secret put OKUMA_ANAHTARI
```

Araç değeri sorar; yapıştırıp Enter'a bas (yazarken ekranda görünmez). Bu değerler Cloudflare'de şifreli durur,
`wrangler.toml`'a yazılmaz. **[doğrula: Worker henüz yoksa bu komut "oluşturayım mı?" diye sorabilir; evet de.
Sorun çıkarsa önce 7. adımı yap, sonra gizli değerleri gir.]**

### 7. Yayına al (deploy)

```bash
npx wrangler deploy
```

Çıktının sonunda adres görünür: `https://mineleague-geribildirim.<alt-alan>.workers.dev`. Zamanlanmış temizlik de
(`[triggers] crons` satırı) bu komutla kurulur.

> **Wrangler yerine panelden yapıştırmak istersen** (önerilmez, 4-6. adımları yine de panelden elle yapman gerekir):
> `npm run tek-dosya` komutu `dist/worker.tek.js` üretir; onu Cloudflare panelinde Worker'ın "Edit code" ekranına
> yapıştırabilirsin. D1'i "Settings → Bindings" altında `DB` adıyla bağlaman, `TUZ` ve `OKUMA_ANAHTARI`'yı
> "Variables and Secrets" altında **Secret** olarak girmen ve "Triggers → Cron" altında günlük bir tetikleyici
> eklemen gerekir. **[doğrula: panel menüleri değişebilir]**

### 8. Adresi moda yazdır

Çıkan adresi yönetim oturumuna ver. Moddaki ayar dosyası `src/main/resources/data/sampiyonlar/geribildirim.json` içinde
`adres` alanıdır; bunu yönetim oturumu doldurur (sen dokunma). Adres `https://` ile başlamalı, sonunda `/` ile bitmeli
ya da bitmemeli fark etmez.

## Maç verisi için güncelleme (Worker zaten kuruluysa, bir kez)

Geri bildirim alıcısını daha önce kurduysan veritabanında `mac` tablosu yoktur. Bu klasörde sırayla:

```bash
npm test
npx wrangler d1 execute mineleague-geribildirim --remote --file=goc/002_mac.sql
npx wrangler deploy
```

1. `npm test`: 58 testin hepsi `✔` olmalı.
2. Göç: `mac` tablosunu ekler (var olan geri bildirimlere dokunmaz; iki kez çalıştırmak zararsızdır). Önce bunu yap: tablo
   yokken yeni kod maçları 500 ile reddeder (geri bildirim yine çalışır).
3. Yayına alma: yeni kodu yükler. Gizli değerler (`TUZ`, `OKUMA_ANAHTARI`), adres ve zamanlanmış temizlik aynı kalır.

Sonra aşağıdaki "Deneme" bölümündeki maç denemesini yap. Yeni kurulumda bu bölüm gerekmez (`schema.sql` tabloyu da içerir).

## Deneme

Önce `ADRES` ve `ANAHTAR` için kendi değerlerini koy. Windows PowerShell'de `curl` yerine **`curl.exe`** yaz.

**Kök sayfa** (bilgi metni gelmeli):

```bash
curl.exe https://ADRES/
```

**Deneme kaydı gönder** (bu klasördeki `ornek/deneme.json` dosyası; `-A` mod gibi davranır, `-A` olmadan 403 gelir):

```bash
curl.exe -i -X POST https://ADRES/ -H "Content-Type: application/json" -A "MineLeague/0.0.0-deneme" --data-binary "@ornek/deneme.json"
```

`HTTP/1.1 201` görmelisin. Aynı komutu 21 kez tekrarlarsan `429` gelir (saatte 20 sınırı).

**Bilerek hatalı gönder** (`400` gelmeli, kaydedilmemeli):

```bash
curl.exe -i -X POST https://ADRES/ -H "Content-Type: application/json" -A "MineLeague/0.0.0-deneme" --data-binary "@ornek/hatali.json"
```

**Maç verisi gönder** (`ornek/mac.json`: 10 oyunculu geçerli bir maç):

```bash
curl.exe -i -X POST https://ADRES/ -H "Content-Type: application/json" -A "MineLeague/0.0.0-deneme" --data-binary "@ornek/mac.json"
```

İlk seferde `HTTP/1.1 201` ve `{"ok":true,"id":1}` görmelisin. Aynı komutu tekrarlarsan `200` ve **aynı** `id` gelir (aynı maç
bir kez kaydedilir). Denemeden sonra örnek maçı sil ki istatistiğe karışmasın (örnekteki sunucu numarası `3f2a9c41d07be865`):

```bash
npx wrangler d1 execute mineleague-geribildirim --remote --command="DELETE FROM mac WHERE sunucu = '3f2a9c41d07be865'"
```

## Geri bildirimleri okuma

**Kolay yol:** `python araclar/geribildirim_cek.py` yalnız yeni kayıtları çeker, konuya göre yazar ve depo dışında
(`~/.sampiyonlar/`) arşivler; `--ozet` geri bildirim + maç verisi özeti. Anahtarı bir kez kullanıcı ortam değişkenine kaydet
(betiğin başındaki açıklamaya bak). Betiği yerelde denemek: `python araclar/geribildirim_cek_test.py` (`betik/yerel_sunucu.js`
worker mantığını bellekte çalıştırır). Elle okumak istersen:

Anahtarın `Authorization: Bearer ...` başlığında gider. Anahtarsız ya da yanlışsa `401` gelir.

```bash
curl.exe -H "Authorization: Bearer ANAHTAR" "https://ADRES/ozet"
curl.exe -H "Authorization: Bearer ANAHTAR" "https://ADRES/liste?limit=50"
curl.exe -H "Authorization: Bearer ANAHTAR" "https://ADRES/liste?sonra=2026-11-18T00:00:00Z&limit=200"
curl.exe -H "Authorization: Bearer ANAHTAR" "https://ADRES/liste?sonraId=120&limit=100"
```

- `/ozet`: toplam, ortalama puan, konu / puan / sürüm / şampiyon başına sayılar.
- `/liste`: kayıtlar, eskiden yeniye. `limit` en çok 500. `sonra=<ISO zaman>` o andan sonrakileri, `sonraId=<sayı>` o
  kayıttan sonrakileri getirir. Sayfa sayfa okumak için son kaydın `id` değerini `sonraId`'ye ver (aynı milisaniyedeki
  kayıtlar kaçmasın).

Anahtarı komutun geçmişinde bırakmak istemezsen PowerShell'de önce `$a = "ANAHTAR"` yazıp
`-H "Authorization: Bearer $a"` kullan, sonra pencereyi kapat.

## Maç verisini okuma

```bash
curl.exe -H "Authorization: Bearer ANAHTAR" "https://ADRES/mac/ozet"
curl.exe -H "Authorization: Bearer ANAHTAR" "https://ADRES/mac/liste?limit=20"
curl.exe -H "Authorization: Bearer ANAHTAR" "https://ADRES/mac/liste?limit=20&once=120"
```

- `/mac/ozet`: `toplamMac`, `farkliSunucu`, `insanliMac` (paylaşan en az bir insan satırı olan), `botsuzMac`,
  `son30Gun` (maç ve farklı sunucu), `ortalamaSureSn`, `ortalamaInsan`, `enEski`/`enYeni` ve `sampiyon`: her şampiyon için
  `oynanma`, `kazanma`, `kazanmaOrani`, `insanOynanma`, `insanKazanma` (botlar dengeyi bozmasın diye insanlar ayrıca).
- `/mac/liste`: en yeniler önce; her öğe `{id, alinma, veri}` (`veri` = gönderilen maç). `limit` en çok 200 (varsayılan 50).
  Sonraki sayfa için son öğenin `id`'sini `once`'ye ver.

## Bir kaydı silme (silme isteği)

Biri kaydının silinmesini isterse (bkz. `docs/GIZLILIK.md`), önce `/liste` ile metnini bul, sonra:

```bash
curl.exe -X DELETE -H "Authorization: Bearer ANAHTAR" "https://ADRES/kayit/42"
```

`200` = silindi, `404` = böyle bir kayıt yok. (Kaydı gönderen kişiyi sistem bilmez; kişi silme isteğinde kaydını
tarif edecek: yaklaşık zaman, metnin bir kısmı.)

**Maç verisi:** kişiye göre silme gerekmez (kimlik yok). Bir sunucu sahibi kendi sunucusunun maçlarının silinmesini isterse
(geri bildirim penceresinden, `config/sampiyonlar-veri.json` içindeki `sunucuNo` değeriyle):

```bash
npx wrangler d1 execute mineleague-geribildirim --remote --command="DELETE FROM mac WHERE sunucu = '<16 haneli numara>'"
```

## Eski kayıtlar

Her gün bir kez (saat 03:17 UTC) zamanlanmış görev 365 günden eski geri bildirimleri, maçları ve eski hız sayaçlarını siler.
Panelde "Workers & Pages → mineleague-geribildirim → Triggers" altında görebilirsin. **[doğrula]**

## Ücretsiz katman

Ücretsiz plan sınırlarını (günlük istek sayısı, D1 satır okuma/yazma ve depolama sınırı) **ezberden yazmıyorum**:
Cloudflare'in güncel sayfalarından doğrula: **"Workers → Platform → Pricing"** ve **"D1 → Platform → Pricing" ile
"D1 → Platform → Limits"** (developers.cloudflare.com altında). Kıyas için bizim yükümüz: kabul edilen her geri bildirim
yaklaşık 4 satır yazar (1 kayıt + 3 sayaç) ve günlük toplam kabul 5000 ile sınırlı, yani en çok yaklaşık 20 bin satır
yazma/gün. Kabul edilen her maç en çok 5 satır yazar (1 kayıt + 4 sayaç); günlük maç sınırı 10000, yani en çok
50 bin satır yazma/gün (gerçekte çok daha az). Bu sayıları yukarıdaki sayfadaki "rows written" sınırıyla karşılaştır. Sınır aşılırsa Cloudflare istekleri
reddeder; mod yalnız "gönderilemedi" diye günlüğe yazar, oyun etkilenmez.

## Güvenlik notları (kısa)

- Adres herkese açıktır; kötü niyetli biri sahte kayıt gönderebilir. Önlemler: katı şema, 4 KB (maçta 32 KB) sınırı, IP başına saatlik
  ve günlük sınır, genel günlük üst sınır. `MineLeague/<sürüm>` User-Agent denetimi **güvenlik değildir**, yalnız
  rastgele tarayıcı/bot gürültüsünü süzer (taklit etmek kolay).
- Tarayıcıdan çağrılamaz (CORS izni verilmez); okuma uçları yalnız anahtarla açılır.
- Okuma anahtarını yanlış deneyenler için ayrı bir deneme sınırı yok; anahtar 64 karakter rastgele olduğundan tahmin
  edilemez. Daha fazlası gerekirse Cloudflare panelinden bir "rate limiting rule" eklenebilir **[doğrula]**.
- İstek günlükleri kapalıdır (`[observability] enabled = false`). Cloudflare kendi altyapısında trafiği yine işler;
  bu `docs/GIZLILIK.md` içinde belirtilir.
- Anahtarlar sızarsa: `npx wrangler secret put OKUMA_ANAHTARI` ile yenisini gir (eskisi hemen geçersiz olur).
- **Yalnız okuyan anahtar (isteğe bağlı):** zamanlanmış bir rapor ajanına (ör. her sabah geri bildirim özeti, haftalık denge
  raporu) asıl anahtarı verme. Ayrı bir rastgele değer üretip `npx wrangler secret put RAPOR_ANAHTARI` ile gir ve onu ver:
  `/liste`, `/ozet`, `/mac/liste`, `/mac/ozet` uçlarını okur, `DELETE /kayit/<id>` ile **silemez**. Tanımlamazsan hiçbir
  şey değişmez. Sızarsa aynı komutla yenisini gir.

## Dosyalar

| Dosya | Ne |
|---|---|
| `src/worker.js` | Cloudflare'in çağırdığı giriş (iki satırlık bağlayıcı) |
| `src/mantik.js` | Bütün iş mantığı: doğrulama, temizleme, hız sınırı, yetki, sorgular |
| `schema.sql` | Veritabanı tabloları (yeni kurulum) |
| `goc/002_mac.sql` | Mevcut kuruluma maç tablosunu ekleyen göç |
| `wrangler.toml.ornek` | Ayar örneği (kopyala → `wrangler.toml`) |
| `test/*.test.js`, `yardim/` | `npm test` ile koşan testler ve bellek içi D1 sahtesi |
| `betik/tek-dosya.js` | İsteğe bağlı: tek dosya paketi |
| `ornek/deneme.json`, `ornek/mac.json` | `curl` denemesi için örnek gövdeler (geri bildirim, maç) |

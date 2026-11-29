# MineLeague — Gizlilik / Privacy

> **Türkçe:** Bu metin hukuki danışmanlık değildir; küçük, ticari olmayan bir modun geri bildirim ve anonim maç verisi
> özelliklerini yalın dille anlatır. Yayından önce gerekirse bir uzmana danış.
> **English:** This text is not legal advice. It explains in plain words the feedback and anonymous match data features of a
> small, non-commercial mod.

---

## Türkçe

### Kısaca
MineLeague iki şey gönderebilir:

1. **Geri bildirim** — maç sonunda **isteyen** oyuncunun yazdığı metin. Kendiliğinden gitmez; **Gönder**'e basmazsan
   gönderilmez.
2. **Anonim maç verisi** — nexus yıkılarak biten bir maçın oyun içi istatistikleri, maç başına bir kez. **Varsayılan
   açık**, kolayca kapatılır (aşağıda [Maç verisi](#maç-verisi)). İçinde oyuncu adı, UUID ya da başka bir oyuncu kimliği
   yoktur.

İkisinde de adını, UUID'ni ya da IP adresini yollamayız ve saklamayız.

## Geri bildirim

### Ne toplanıyor
Yalnız senin Gönder'e basarak yolladığın geri bildirim:

- yazdığın metin (en çok 1000 karakter),
- verdiğin puan (0-5) ve seçtiğin konu (genel / denge / hata / öneri),
- oynadığın şampiyonun kimliği (varsa),
- oyun dilin (ör. `tr_tr`), mod sürümü,
- maç kimliği (maçın tarih-saatinden oluşan bir ad; seni tanıtmaz),
- geri bildirimin pencereden mi komuttan mı geldiği,
- alınma zamanı.

### Ne toplanmıyor
Kullanıcı adın, UUID'n, sohbet mesajların, IP adresin, konumun, cihaz bilgin. (Maçın oyun içi istatistikleri ayrıca, anonim
olarak gider: [Maç verisi](#maç-verisi).) Alıcı sunucu isteğin
hangi IP'den geldiğini teknik olarak görür (bu, oyuncunun değil **Minecraft sunucusunun** IP'sidir); bu adres kayda
**yazılmaz**. Yalnız kötüye kullanımı (art arda sahte istek) sınırlamak için, her gün değişen gizli bir tuzla özetlenip
sayılır ve bir gün sonra silinir; özetten IP geri çıkarılamaz.

### Ne zaman gider
Yalnız sen geri bildirim penceresinde **Gönder**'e bastığında (ya da geri bildirim komutunu yazdığında). Pencereyi
kapatırsan ya da boş geçersen hiçbir şey gitmez.

### Kim görür, nerede durur
Geri bildirimleri yalnız geliştirici okur. Kayıtlar, geliştiricinin Cloudflare hesabındaki bir veritabanında (Cloudflare
Workers + D1) durur; Cloudflare bu hizmetin altyapı sağlayıcısıdır ve istekleri kendi sistemlerinde işler. Geri
bildirimleri kimseye satmayız, reklam için kullanmayız; yalnız modu iyileştirmek (denge, hata düzeltme) için okuruz.
Ayrıca oyunu oynadığın **sunucunun sahibi**, mod üzerinden geçen metni kendi sunucusunda görebilir (ör. yerel kayıt
dosyaları); bu bizim denetimimizde değildir.

### Ne kadar saklanır
**1 yıl.** Süresi dolan kayıtlar otomatik silinir.

### Sunucu sahibi bunu nasıl kapatır
Sunucuda `config/sampiyonlar-veri.json` dosyasını aç ve şunu yaz:

```json
"gelistiriciyeGeribildirim": false
```

Sunucuyu yeniden başlatınca geri bildirim penceresi geliştiriciye hiçbir şey göndermez.

### Silme isteği
Gönderdiğin bir geri bildirimin silinmesini istersen aynı geri bildirim penceresinden (ya da `/geribildirim` ile) bir
silme isteği yaz: yaklaşık gönderim zamanını ve silinmesini istediğin metinden bir parçayı ekle. Kaydı kimin gönderdiğini
bilmediğimiz için onu ancak bu bilgiyle bulabiliriz. Hem o kaydı hem silme isteğini sileriz.

### Yaş
Geri bildirim göndermek tamamen isteğe bağlıdır. 13 yaşın (bulunduğun ülkede daha yüksekse, ör. bazı ülkelerde 16) altındaysan
göndermeden önce bir ebeveynine ya da velinle konuş. Bu özellik hesap, e-posta ya da kimlik istemez.

### Lütfen metne kişisel bilgi yazma
Serbest metin kutusuna **adını, soyadını, e-postanı, telefonunu, adresini, Discord/oyun adını ya da başkasının bilgisini
yazma.** Yanlışlıkla yazarsan silme isteği yoluyla kaldırtabilirsin.

## Maç verisi

Kesin tanım geliştirici belgesindedir (`docs/arge/12_mac_verisi_toplama.md`); orada olmayan hiçbir alan gönderilmez.

### Ne zaman, ne gider
Bir maç **nexus yıkılarak** bitince oyun sunucusu, maçın oyun içi istatistiklerini geliştiriciye **bir kez** gönderir:

- **Maç:** mod ve Minecraft sürümü, maçın **günü** (saat yok), süresi, kazanan takım, insan ve bot sayısı, bot zorluğu,
  takım skorları (öldürme, kule, inhibitör, ejder, Baron), yapı/epik canavar/öldürme zaman çizelgesi (öldürmelerde yalnız
  **şampiyon kimlikleri**, ör. `kilic_ustasi`) ve sunucu kurulunca üretilen **rastgele** 16 haneli bir sayı (yalnız "kaç
  farklı sunucu" saymak için; sunucunun adı, adresi ya da IP'si değildir).
- **Her şampiyon için** (botlar dahil): bot mu, takım, kazandı mı, şampiyon, rol, seviye, öldürme/ölüm/asist, minyon, altın,
  verilen ve alınan hasar, iyileştirme, dikilen/kırılan totem, eşya/rün/büyü kimlikleri, maç sonunda bağlı mı.

### Ne gitmez
- Oyuncu **adı**, **UUID**, UUID'den türetilmiş bir özet ya da başka bir oyuncu kimliği. Aynı oyuncunun iki maçı
  **eşleştirilemez**.
- Sunucunun adı, adresi, MOTD'si, dünya adı, tohumu; koordinatlar; sohbet; komutlar; diğer modların listesi.
- IP adresi: alıcı isteğin geldiği (oyun sunucusunun) IP'sini teknik olarak görür ama **saklamaz**; yalnız hız sınırı için
  günlük tuzlu özeti bir gün sayılır, sonra silinir.
- **5 dakikadan kısa**, **yarıda kalan** (sunucu kapandı, maç iptal edildi ya da komutla bitirildi; teslimle biten maç normal biten sayılır) ve **hiç insan
  olmayan** maçlar gönderilmez.
- Sunucunun kendi yerel maç kaydı (adlarla birlikte) yalnız sunucuda kalır.

Bu tanımla gönderilen kayıt kişiyi tanıtmaz; 13 yaş altı oyuncular için de risk düşüktür. Bu bir hukuki görüş değildir.

### Kim görür, ne kadar saklanır
Yalnız geliştirici, oyun dengesi ve "mod gerçekten kaç sunucuda oynanıyor" sorusu için okur. Kayıtlar geri bildirimle aynı
yerde (Cloudflare Workers + D1) durur, **1 yıl** sonra kendiliğinden silinir. Satış, reklam ya da paylaşım yoktur.

### Nasıl kapatılır
- **Oyuncu** (seçim senin bilgisayarında saklanır, bütün sunucularda geçerli): ilk maçında çıkan bildirimde **Kapat**,
  sonradan `/mineleague veri kapat` (açmak: `/mineleague veri ac`; durum: `/mineleague veri`) ya da maç sonu ekranındaki
  **Veri paylaşımı** düğmesi. Kapatırsan senin satırın gönderilmez; maçta yalnız "insan sayısı"nda sayılırsın. Paylaşan hiç
  insan yoksa maç hiç gönderilmez.
- **Sunucu sahibi:** `config/sampiyonlar-veri.json` içinde `"macVerisi": false` ya da oyunda op olarak
  `/mineleague veri sunucu kapat`. O sunucudan hiçbir maç gönderilmez. Sunucu ilk açılışta konsola ne gönderildiğini ve nasıl
  kapatılacağını yazar.

### Silme
Kayıtlarda kişi kimliği olmadığı için kişiye göre silme gerekmez (ve mümkün değildir). Sunucu sahibi, sunucunun rastgele
numarasıyla (`config/sampiyonlar-veri.json` → `sunucuNo`) geri bildirim penceresinden o sunucunun kayıtlarının silinmesini
isteyebilir.

### Değişiklikler
Bu metin değişirse yeni sürümü projenin CurseForge ve Modrinth sayfalarından ve bu dosyadan yayımlarız.

---

## English

### In short
MineLeague can send two things:

1. **Feedback** — text written by a player who **chooses to** after a match. Nothing is sent on its own: if you do not
   press **Send**, it is not sent.
2. **Anonymous match data** — the in-game statistics of a match that ends with a destroyed Nexus, once per match. **On by
   default**, easy to turn off (see [Match data](#match-data)). It contains no player name, UUID or any other player id.

In neither case do we send or store your name, UUID or IP address.

## Feedback

### What is collected
Only the feedback you send by pressing Send:

- the text you wrote (up to 1000 characters),
- your rating (0-5) and topic (general / balance / bug / suggestion),
- the id of the champion you played (if any),
- your game language (e.g. `tr_tr`) and the mod version,
- a match id (a name made from the match's date and time; it does not identify you),
- whether it came from the window or from a command,
- the time it was received.

### What is not collected
Your username, UUID, chat messages, IP address, location or device information. (The match's in-game statistics are sent
separately and anonymously: [Match data](#match-data).) The receiving server
technically sees the address the request comes from (this is the IP of the **Minecraft server**, not of the player); it is
**not written** to the record. To limit abuse (floods of fake requests) it is only counted after being hashed with a secret
salt that changes every day, and the counter is deleted a day later; the IP cannot be recovered from the hash.

### When it is sent
Only when you press **Send** in the feedback window (or run the feedback command). If you close the window or leave it
empty, nothing is sent.

### Who sees it, where it is kept
Only the developer reads the feedback. Records are kept in a database in the developer's Cloudflare account (Cloudflare
Workers + D1); Cloudflare is the infrastructure provider of this service and processes the requests on its own systems.
We do not sell feedback or use it for advertising; we read it only to improve the mod (balance, bug fixes). Also note that
the **owner of the game server** you play on can see text passing through the mod on their own server (for example local
log files); that is outside our control.

### Retention
**1 year.** Records past that are deleted automatically.

### How a server owner turns it off
Open `config/sampiyonlar-veri.json` on the server and set:

```json
"gelistiriciyeGeribildirim": false
```

After a restart the feedback window sends nothing to the developer.

### Deletion requests
To have a feedback you sent deleted, send a deletion request through the same feedback window (or `/feedback`): include
the approximate time you sent it and a fragment of the text you want removed. We do not know who sent which record, so
this is the only way we can find it. We delete both that record and the deletion request.

### Age
Sending feedback is entirely optional. If you are under 13 (or under the age required in your country, which can be higher,
for example 16 in some places), talk to a parent or guardian first. This feature asks for no account, e-mail or identity.

### Please do not put personal information in the text
**Do not write your name, e-mail, phone number, address, Discord/game name or anyone else's information** in the free-text
box. If you do by mistake, you can have it removed with a deletion request.

## Match data

The exact definition is in the developer document (`docs/arge/12_mac_verisi_toplama.md`); no field outside it is ever sent.

### When, and what is sent
When a match ends with a **destroyed Nexus**, the game server sends the match's in-game statistics to the developer **once**:

- **Match:** mod and Minecraft version, the **day** of the match (no time), its length, the winning team, the number of humans
  and bots, bot difficulty, team scores (kills, towers, inhibitors, dragons, Baron), a structure/epic monster/kill timeline
  (kills carry **champion ids only**, e.g. `kilic_ustasi`) and a **random** 16-digit number created when the server is set up
  (only to count "how many different servers"; it is not the server's name, address or IP).
- **For each champion** (bots included): bot or not, team, won or not, champion, role, level, kills/deaths/assists, minions,
  gold, damage dealt and taken, healing, wards placed/destroyed, item/rune/spell ids, still connected at the end.

### What is not sent
- Player **names**, **UUIDs**, a hash derived from a UUID or any other player id. Two matches of the same player **cannot be
  linked**.
- The server's name, address, MOTD, world name or seed; coordinates; chat; commands; the list of other mods.
- IP addresses: the receiver technically sees the IP the request comes from (the game server's) but does **not store** it;
  only a daily salted hash is counted for one day for rate limiting, then deleted.
- Matches **shorter than 5 minutes**, **unfinished** matches (server stopped, match cancelled or ended by command; a
  surrendered match counts as finished) and matches **without any human** are not sent.
- The server's own local match log (with names) stays on the server.

Defined this way, the record does not identify anyone; the risk is low for players under 13 as well. This is not legal advice.

### Who sees it, retention
Only the developer, for game balance and to learn how many servers really play the mod. Records are kept in the same place as
feedback (Cloudflare Workers + D1) and deleted automatically after **1 year**. No selling, ads or sharing.

### How to turn it off
- **Player** (stored on your computer, applies on every server): **Turn off** in the notice shown at your first match, later
  `/mineleague data off` (on: `/mineleague data on`; status: `/mineleague data`) or the **Data sharing** button on the
  end-of-match screen. If you turn it off your row is not sent; you are only counted in the "number of humans". If no human
  shares, the match is not sent at all.
- **Server owner:** set `"macVerisi": false` in `config/sampiyonlar-veri.json`, or as an op run `/mineleague data server off`.
  No match is sent from that server. The server writes what is sent and how to turn it off to the console on first start.

### Deletion
The records contain no personal id, so deletion per person is neither needed nor possible. A server owner can ask for that
server's records to be deleted through the feedback window, quoting the server's random number
(`config/sampiyonlar-veri.json` → `sunucuNo`).

### Changes
If this text changes, we publish the new version on the project's CurseForge and Modrinth pages and in this file.

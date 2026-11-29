package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Kimlik;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * Uzak maç verisi / geri bildirim göndericisi. İki ayrı hedef:
 * <ul>
 * <li><b>Sunucu sahibinin adresi — varsayılan KAPALI, izinli (opt-in).</b> Yalnız sunucu sahibi
 * {@code config/sampiyonlar-veri.json} dosyasında {@code "etkin": true} yapar ve {@code "adres"}e bir hedef yazarsa çalışır;
 * maç özeti ve geri bildirim gider. Gönderilen veri anonimdir: oyuncu adı yok, UUID yerine sunucuya özgü rastgele tuzla
 * SHA-256 özeti (16 hane; tuz sunucudan çıkmaz). Açıkken her oyuncuya girişte bir kez bildirilir.</li>
 * <li><b>Geliştiricinin gömülü adresi</b> ({@code data/sampiyonlar/geribildirim.json → adres}): (1) oyuncunun kendi
 * isteğiyle yazıp gönderdiği geri bildirim (pencere ya da komut); sunucu sahibi {@code "gelistiriciyeGeribildirim": false}
 * ile kapatır. (2) <b>Anonim maç verisi — varsayılan AÇIK</b> (Ar-Ge 12, kullanıcı onayı 20 Kasım 2026): nexus yıkılarak
 * biten, en az 5 dk süren, paylaşan en az bir insanın olduğu maçta bir kez {@link MacVerisi} gövdesi (ad, UUID, UUID özeti
 * yok); sunucu sahibi {@code "macVerisi": false} ya da {@code /mineleague veri sunucu kapat} ile, oyuncu istemci ayarıyla
 * kapatır. Adres boşken hiçbir ağ çağrısı yok. Gövdeler alıcıyla sözleşmedir ({@link #geribildirimGovdesi},
 * {@code docs/arge/12_mac_verisi_toplama.md} §6).</li>
 * </ul>
 * Adres kuralı ikisinde de aynı: https; http yalnız localhost'a (testler). Ayrıntı: docs/arge/6_mac_verisi_ve_geri_bildirim.md.
 */
public final class UzakGonderici {
	/** Yapılandırma dosyası (gson ile okunur/yazılır). */
	public static final class Ayar {
		String _aciklama = ACIKLAMA;
		public boolean etkin = false;
		public String adres = "";
		/** Maç verisi: geliştiriciye anonim maç verisi (varsayılan açık) ve — etkinse — sahibinin adresine maç özeti. */
		public boolean macVerisi = true;
		public boolean geribildirim = true;
		/** Oyuncunun kendi isteğiyle gönderdiği geri bildirim mod geliştiricisinin gömülü adresine gitsin mi (maç verisi asla). */
		public boolean gelistiriciyeGeribildirim = true;
		/** UUID özeti için sunucuya özgü rastgele tuz (ilk açılışta üretilir, gönderilmez). */
		public String tuz = "";
		/** Maç verisindeki rastgele sunucu numarası (16 hane, SecureRandom; ad/adres/IP değil, yalnız "kaç farklı sunucu"). */
		public String sunucuNo = "";
		/** Konsola maç verisinin ayrıntılı açıklaması bir kez yazıldı mı (sonra kısa satır). */
		public boolean macVerisiBildirildi = false;
	}

	/** Ayar dosyasının açıklaması (TR + EN); eski dosya okununca güncellenir. */
	static final String ACIKLAMA = (Kimlik.modAdi() + " uzak veri gonderimi. (1) 'macVerisi' (varsayilan true): nexus yikilarak biten, en az 5 dk ")
			+ "suren maclarin ANONIM istatistikleri (sampiyonlar, K/O/A, esyalar, runler, sure, sonuc; oyuncu adi, UUID ve sunucu adi/adresi YOK; "
			+ ("'sunucuNo' rastgele bir sayidir) " + Kimlik.modAdi() + " gelistiricisine bir kez gonderilir. Kapatmak icin false yap ya da oyunda op olarak ")
			+ ("/" + Kimlik.komut() + " veri sunucu kapat yaz. Oyuncular kendi satirlarini " + "/" + Kimlik.komut() + " veri kapat ile cikarir. Tanim: docs/GIZLILIK.md. ")
			+ "(2) 'gelistiriciyeGeribildirim' (varsayilan true): oyuncunun mac sonu penceresinden ya da /geribildirim ile KENDI ISTEGIYLE "
			+ "gonderdigi geri bildirim (metin, puan, konu, sampiyon, dil, mod surumu; ad, UUID, sunucu adresi YOK) gelistiriciye iletilir; "
			+ "false yaparsan yalniz bu sunucuya kaydedilir. (3) Varsayilan KAPALI: 'etkin': true ve 'adres' (https://...) yazilirsa mac sonu "
			+ "ozetleri (anonim: ad yok, UUID yerine tuzlu ozet) ve geri bildirimler SENIN adresine de JSON POST edilir; oyunculara giriste "
			+ ("bildirilir. / " + Kimlik.modAdi() + " remote data. (1) 'macVerisi' (match data, default true): ANONYMOUS statistics of matches that end with ")
			+ "a destroyed Nexus and last at least 5 minutes (champions, K/D/A, items, runes, duration, result; no player name, UUID or server "
			+ ("name/address; 'sunucuNo' is a random number) are sent once to the " + Kimlik.modAdi() + " developer. Set false, or as an op run ")
			+ ("/" + Kimlik.komut() + " data server off, to turn it off. Players remove their own row with " + "/" + Kimlik.komut() + " data off. Definition: docs/GIZLILIK.md. ")
			+ "(2) 'gelistiriciyeGeribildirim' (send feedback to developer, default true): feedback a player CHOOSES to send from the post-match "
			+ "window or /feedback (text, rating, topic, champion, language, mod version; no name, UUID or server address) goes to the developer; "
			+ "set false to keep it on this server only. (3) OFF by default: set 'etkin' (enabled) true and 'adres' (address, https) to also "
			+ "POST anonymous match summaries and feedback to YOUR address; players are told when they join.";
	private static final String DOSYA = "sampiyonlar-veri.json";
	/** Mod içindeki geliştirici adresi (yalnız geri bildirim; boşsa gönderim yok). */
	private static final String GOMULU_DOSYA = "/data/sampiyonlar/geribildirim.json";
	private static final String GOMULU = gomuluOku();
	/**
	 * Testler: gömülü adresin yerine (null = jar'daki; "" = yok). Test kancası her testten önce "" yapar: otomatik testler
	 * gerçek geliştirici adresine ASLA istek atmaz, yalnız kendi verdikleri localhost adresine.
	 */
	private static String gomuluTest;
	private static Ayar ayar = new Ayar();
	/** Yapılan ağ çağrısı sayısı (testler: kapalıyken 0 kalmalı). */
	public static final AtomicInteger DENEME = new AtomicInteger();
	/** Başarılı (2xx) yanıt sayısı. */
	public static final AtomicInteger BASARILI = new AtomicInteger();
	private static HttpClient istemci;
	/** Gönderim biçimi: sıkışık, HTML kaçışsız ({@code <} 6 bayt olmasın; alıcı gövdeyi en çok {@link #GOVDE_SINIRI} bayt kabul eder). */
	private static final com.google.gson.Gson GOVDE_GSON = new com.google.gson.GsonBuilder().disableHtmlEscaping().create();
	/** Geliştirici alıcısının gövde sınırı (araclar/geribildirim_worker: SINIRLAR.govdeBayt). */
	static final int GOVDE_SINIRI = 4096;
	/** Maç verisi biçimi: null alanlar da yazılır (sözleşme: {@code "takim": null}, {@code "botZorluk": null}). */
	private static final com.google.gson.Gson MAC_GSON = new com.google.gson.GsonBuilder().disableHtmlEscaping().serializeNulls().create();
	/** Son maç verisi kararı (testler: neden gönderilmedi; gönderildiyse veri). Hiç hesaplanmadıysa null. */
	public static volatile MacVerisi.Sonuc sonMacVerisi;
	/** Geliştirici adresine maç verisi gönderim denemesi (testler: kapalıyken artmamalı). */
	public static final AtomicInteger MAC_DENEME = new AtomicInteger();

	private UzakGonderici() {}

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTING.register(s -> yukle());
		ServerPlayConnectionEvents.JOIN.register((h, gonderici, server) -> {
			if (acik() && !Botlar.botMu(h.player)) {
				h.player.sendSystemMessage(Component.translatable("sampiyonlar.veri.bildirim").withStyle(ChatFormatting.GRAY));
			}
		});
	}

	private static Path dosya() {
		return FabricLoader.getInstance().getConfigDir().resolve(DOSYA);
	}

	/** Ayarı okur; dosya yoksa kapalı varsayılanı (tuzla) yazar. Bozuksa kapalı kalır. */
	public static void yukle() {
		Path d = dosya();
		Ayar a = new Ayar();
		try {
			boolean yaz = true;
			if (Files.exists(d)) {
				String metin = Files.readString(d, StandardCharsets.UTF_8);
				Ayar okunan = MacKaydi.gson().fromJson(metin, Ayar.class);
				if (okunan != null) a = okunan;
				// Eski dosya: yeni alan yok (gson'da alanın varsayılanı true kalır) ya da açıklama eski → açıklamayla yeniden yaz
				JsonObject ham = JsonParser.parseString(metin).getAsJsonObject();
				yaz = !ham.has("gelistiriciyeGeribildirim") || !ham.has("macVerisi") || !ACIKLAMA.equals(a._aciklama);
			}
			a._aciklama = ACIKLAMA;
			if (a.tuz == null || a.tuz.isBlank()) {
				a.tuz = rastgele(16);
				yaz = true;
			}
			if (a.sunucuNo == null || !a.sunucuNo.matches("^[0-9a-f]{16}$")) {
				a.sunucuNo = rastgele(8);
				yaz = true;
			}
			if (a.macVerisi && !a.macVerisiBildirildi) {
				macVerisiAciklamasi(); // ilk açılış: ayrıntılı; sonra kısa satır
				a.macVerisiBildirildi = true;
				yaz = true;
			} else {
				Sampiyonlar.LOGGER.info(a.macVerisi
						? (Kimlik.modAdi() + " anonim maç verisi AÇIK / anonymous match data ON (kapat/off: config/{} -> \"macVerisi\": false, " + "/" + Kimlik.komut() + " data server off)")
						: (Kimlik.modAdi() + " anonim maç verisi KAPALI / anonymous match data OFF ({})"), DOSYA);
			}
			if (yaz) {
				Files.createDirectories(d.getParent());
				Files.writeString(d, MacKaydi.gson().toJson(a), StandardCharsets.UTF_8);
			}
		} catch (IOException | RuntimeException e) {
			// Bozuk dosya: sahibi kapatmak istemiş olabilir → maç verisi de kapalı
			Sampiyonlar.LOGGER.warn("{} okunamadı; uzak gönderim ve maç verisi kapalı", DOSYA, e);
			a = new Ayar();
			a.tuz = ayar.tuz;
			a.sunucuNo = ayar.sunucuNo;
			a.macVerisi = false;
		}
		ayar = a;
		if (acik()) Sampiyonlar.LOGGER.info("Uzak veri gönderimi AÇIK: {}", hedef());
	}

	private static String rastgele(int bayt) {
		byte[] b = new byte[bayt];
		new SecureRandom().nextBytes(b);
		return HexFormat.of().formatHex(b);
	}

	/** İlk açılışta konsola: ne gönderilir, ne gönderilmez, nasıl kapatılır (TR + EN). */
	private static void macVerisiAciklamasi() {
		String[] satirlar = {
				("================ " + Kimlik.modAdi() + ": anonim mac verisi / anonymous match data ================"),
				("[TR] Bu sunucu, nexus yikilarak biten ve en az 5 dk suren her macin oyun ici istatistiklerini " + Kimlik.modAdi() + " gelistiricisine"),
				"     BIR KEZ gonderir (varsayilan acik): sampiyonlar, rol, seviye, K/O/A, minyon, altin, hasar, totem, esya/run/buyu kimlikleri,",
				"     mac suresi, gun, kazanan, insan/bot sayisi, yapi/epik/oldurme zaman cizelgesi (yalniz sampiyon kimlikleri), mod surumu",
				"     ve rastgele bir sunucu numarasi. GONDERILMEZ: oyuncu adi, UUID ya da ondan turetilen kimlik, sunucu adi/adresi, dunya,",
				"     koordinat, sohbet. Kapatmayi secen oyuncunun satiri gitmez. Kayitlar 1 yil sonra silinir.",
				"     KAPATMAK: config/" + DOSYA + (" -> \"macVerisi\": false (ya da oyunda op: " + "/" + Kimlik.komut() + " veri sunucu kapat)."),
				"[EN] For every match that ends with a destroyed Nexus and lasts at least 5 minutes, this server sends the in-game",
				("     statistics ONCE to the " + Kimlik.modAdi() + " developer (on by default): champions, role, level, K/D/A, minions, gold, damage, wards,"),
				"     item/rune/spell ids, duration, day, winner, human/bot counts, structure/epic/kill timeline (champion ids only), mod",
				"     version and a random server number. NOT SENT: player names, UUIDs or anything derived from them, server name/address,",
				"     world, coordinates, chat. Players who opt out are left out. Records are deleted after 1 year.",
				"     TURN OFF: config/" + DOSYA + (" -> \"macVerisi\": false (or in game as op: " + "/" + Kimlik.komut() + " data server off)."),
				("     Ayrintilar / details: docs/GIZLILIK.md; oyunda / in game: " + "/" + Kimlik.komut() + " veri (" + "/" + Kimlik.komut() + " data)"),
				"======================================================================================"};
		for (String s : satirlar) Sampiyonlar.LOGGER.info(s);
	}

	/** Sunucu ayarı: geliştiriciye maç verisi gönderilsin mi (adres ayrıca: gömülü adres). */
	public static boolean macVerisiAcik() {
		return ayar.macVerisi;
	}

	/** Op komutu ({@code /mineleague veri sunucu ac|kapat}): ayarı değiştirir ve dosyaya yazar. */
	static void macVerisiAyarla(boolean acik) {
		ayar.macVerisi = acik;
		ayar.macVerisiBildirildi = true; // komutla seçen sahibi zaten biliyor
		try {
			Path d = dosya();
			Files.createDirectories(d.getParent());
			Files.writeString(d, MacKaydi.gson().toJson(ayar), StandardCharsets.UTF_8);
		} catch (IOException | RuntimeException e) {
			Sampiyonlar.LOGGER.warn("{} yazılamadı (maç verisi ayarı yalnız bu oturumda)", DOSYA, e);
		}
		Sampiyonlar.LOGGER.info((Kimlik.modAdi() + " anonim maç verisi {} / anonymous match data {}"), acik ? "AÇIK" : "KAPALI", acik ? "ON" : "OFF");
	}

	/** Testler için: dosyaya yazmadan ayarı değiştirir. */
	public static void testAyari(boolean etkin, String adres) {
		ayar.etkin = etkin;
		ayar.adres = adres;
		if (ayar.tuz == null || ayar.tuz.isBlank()) ayar.tuz = "test";
	}

	/** Testler: sunucu sahibinin "gelistiriciyeGeribildirim" ayarı (dosyaya yazmadan). */
	public static void testGelistiriciye(boolean acik) {
		ayar.gelistiriciyeGeribildirim = acik;
	}

	/** Testler: gömülü geliştirici adresinin yerine (null = jar'daki). */
	public static void testGomuluAdres(String adres) {
		gomuluTest = adres;
	}

	/** Jar'daki gömülü adres (testler: boş olmalı, yayına alınana kadar). */
	public static String gomuluAdres() {
		return GOMULU;
	}

	private static String gomuluOku() {
		try (java.io.InputStream in = UzakGonderici.class.getResourceAsStream(GOMULU_DOSYA)) {
			if (in == null) return "";
			JsonObject o = JsonParser.parseReader(new java.io.InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			return o.has("adres") ? o.get("adres").getAsString() : "";
		} catch (IOException | RuntimeException e) {
			Sampiyonlar.LOGGER.warn("{} okunamadı; geliştiriciye geri bildirim kapalı", GOMULU_DOSYA, e);
			return "";
		}
	}

	/** Sunucu sahibinin gönderimi açık mı: sahibi açtı ve geçerli bir adres var. */
	public static boolean acik() {
		return ayar.etkin && hedef() != null;
	}

	/** Geri bildirim sunucu sahibinin adresine gidiyor mu. */
	public static boolean geribildirimAcik() {
		return acik() && ayar.geribildirim;
	}

	/** Geri bildirim geliştiricinin gömülü adresine gidiyor mu (adres dolu + sunucu sahibi kapatmadı). */
	public static boolean gelistiriciyeAcik() {
		return ayar.gelistiriciyeGeribildirim && gomuluHedef() != null;
	}

	/** Geri bildirimin gideceği yerler (bit): geliştirici, sunucu sahibi; 0 = yalnız bu sunucunun dosyası. */
	public static final int HEDEF_GELISTIRICI = 1, HEDEF_SAHIP = 2;

	public static int geribildirimHedefi() {
		return (gelistiriciyeAcik() ? HEDEF_GELISTIRICI : 0) | (geribildirimAcik() ? HEDEF_SAHIP : 0);
	}

	/** Sunucu sahibinin hedefi (geçerli değilse null). */
	static URI hedef() {
		return gecerliHedef(ayar.adres);
	}

	/** Geliştiricinin gömülü hedefi (boş ya da geçerli değilse null). */
	static URI gomuluHedef() {
		return gecerliHedef(gomuluTest != null ? gomuluTest : GOMULU);
	}

	/** Geçerli hedef: https, ya da yalnız yerel makineye http (sahte sunucuyla deneme). Değilse null. */
	static URI gecerliHedef(String adres) {
		String a = adres == null ? "" : adres.trim();
		if (a.isEmpty()) return null;
		try {
			URI u = new URI(a);
			String sema = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
			String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
			if (sema.equals("https") && !host.isEmpty()) return u;
			if (sema.equals("http") && (host.equals("localhost") || host.equals("127.0.0.1") || host.equals("[::1]"))) return u;
		} catch (java.net.URISyntaxException e) {
			// geçersiz: gönderim yok
		}
		return null;
	}

	/** UUID'nin sunucuya özgü tuzlu özeti (geri çevrilemez; aynı oyuncu aynı sunucuda hep aynı). */
	static String ozet(UUID u) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			md.update(ayar.tuz.getBytes(StandardCharsets.UTF_8));
			md.update(u.toString().getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(md.digest()).substring(0, 16);
		} catch (NoSuchAlgorithmException e) {
			return "?";
		}
	}

	/**
	 * Maç bitti: (1) sahibinin gönderimi açıksa eski anonim maç özeti sahibinin adresine (değişmedi); (2) geliştiricinin
	 * gömülü adresine Ar-Ge 12 §6 maç verisi ({@link #macVerisi}).
	 */
	public static void mac(MinecraftServer server) {
		sahibeMac(server);
		macVerisi(server);
	}

	/** Geliştiriciye maç verisi: sunucu ayarı açık, gömülü adres var ve {@link MacVerisi} kuralları uygunsa tek deneme. */
	static void macVerisi(MinecraftServer server) {
		if (!ayar.macVerisi) return; // sunucu kapattı: hiçbir şey hesaplanmaz, ağ çağrısı yok
		URI u = gomuluHedef();
		if (u == null) return;
		MacVerisi.Sonuc s = MacVerisi.olustur(server, ayar.sunucuNo);
		sonMacVerisi = s;
		if (s.veri() == null) {
			Sampiyonlar.LOGGER.info("Maç verisi gönderilmedi: {}", s.neden());
			return;
		}
		MAC_DENEME.incrementAndGet();
		gonder(u, MacVerisi.govde(s.veri()), MAC_GSON);
	}

	/** Maç gövdesinin gönderilecek UTF-8 bayt uzunluğu (null'lar yazılır). */
	static int macBayt(JsonObject govde) {
		return MAC_GSON.toJson(govde).getBytes(StandardCharsets.UTF_8).length;
	}

	/** Sunucu sahibinin kendi adresine eski anonim maç özeti (tuzlu UUID özetiyle) — YALNIZ sahibinin adresine. */
	private static void sahibeMac(MinecraftServer server) {
		if (!acik() || !ayar.macVerisi) return;
		JsonObject govde = new JsonObject();
		govde.addProperty("tur", "mac");
		JsonObject veri = MacKaydi.olustur(server, UzakGonderici::ozet, false);
		if (MacKaydi.sonMacId() != null) veri.addProperty("macId", MacKaydi.sonMacId());
		govde.add("veri", veri);
		if (ayar.etkin) gonder(hedef(), govde); // iki kez denetlenir: kapalıyken asla ağ çağrısı yok
	}

	/**
	 * Geri bildirim gövdesi (alıcıyla sözleşme; alan ekleme/çıkarma alıcı tarafıyla birlikte):
	 * {@code {"tur":"geribildirim","veri":{metin, puan, konu, sampiyon, dil, modSurumu, macId?, kaynak}}}. Oyuncu kimliği yok.
	 */
	static JsonObject geribildirimGovdesi(String metin, int puan, String konu, String sampiyon, String dil, String macId, String kaynak) {
		JsonObject veri = new JsonObject();
		veri.addProperty("metin", metin);
		veri.addProperty("puan", puan);
		veri.addProperty("konu", konu);
		veri.addProperty("sampiyon", sampiyon == null ? "" : sampiyon);
		veri.addProperty("dil", dil == null ? "" : dil);
		veri.addProperty("modSurumu", MacKaydi.modSurumu());
		if (macId != null) veri.addProperty("macId", macId);
		veri.addProperty("kaynak", kaynak);
		JsonObject govde = new JsonObject();
		govde.addProperty("tur", "geribildirim");
		govde.add("veri", veri);
		return govde;
	}

	/** Geri bildirim: açık olan hedeflere (geliştirici ve/veya sunucu sahibi) aynı anonim gövde; ikisi aynı adresse bir kez. */
	static void geribildirim(JsonObject govde) {
		// 1000 karakter UTF-8'de en çok ~3000 bayt; yine de sınırı aşarsa metin kısaltılır (alıcı reddetmesin)
		JsonObject veri = govde.getAsJsonObject("veri");
		while (bayt(govde) > GOVDE_SINIRI && veri.get("metin").getAsString().length() > 0) {
			String m = veri.get("metin").getAsString();
			int son = Math.max(0, m.length() - 50);
			if (son > 0 && Character.isHighSurrogate(m.charAt(son - 1))) son--;
			veri.addProperty("metin", m.substring(0, son));
		}
		URI gel = gelistiriciyeAcik() ? gomuluHedef() : null;
		URI sahip = geribildirimAcik() && ayar.etkin ? hedef() : null;
		if (gel != null) gonder(gel, govde);
		if (sahip != null && !sahip.equals(gel)) gonder(sahip, govde);
	}

	private static void gonder(URI u, JsonObject govde) {
		gonder(u, govde, GOVDE_GSON);
	}

	/** Tek deneme, ayrı iş parçacığında (HttpClient); hata sessiz (konsola tek satır), oyun beklemez. */
	private static void gonder(URI u, JsonObject govde, com.google.gson.Gson gson) {
		if (u == null) return;
		if (istemci == null) istemci = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
		HttpRequest istek = HttpRequest.newBuilder(u).timeout(Duration.ofSeconds(15))
				.header("Content-Type", "application/json; charset=utf-8")
				.header("User-Agent", "MineLeague/" + MacKaydi.modSurumu())
				.POST(HttpRequest.BodyPublishers.ofString(gson.toJson(govde), StandardCharsets.UTF_8)).build();
		DENEME.incrementAndGet();
		istemci.sendAsync(istek, HttpResponse.BodyHandlers.discarding()).whenComplete((y, e) -> {
			if (e != null) Sampiyonlar.LOGGER.warn("Uzak veri gönderilemedi: {}", e.toString());
			else if (y.statusCode() / 100 != 2) Sampiyonlar.LOGGER.warn("Uzak veri reddedildi: HTTP {}", y.statusCode());
			else BASARILI.incrementAndGet();
		});
	}

	/** Gövdenin gönderilecek UTF-8 bayt uzunluğu. */
	static int bayt(JsonObject govde) {
		return GOVDE_GSON.toJson(govde).getBytes(StandardCharsets.UTF_8).length;
	}

	/** Testler için: gövdeyi JSON olarak çözümler. */
	public static JsonObject coz(String s) {
		return JsonParser.parseString(s).getAsJsonObject();
	}

	static { // test ayarları ve sayaçları (testler ağ çağrısını sıfırdan sayar)
		MacDurumu.kanca("UzakGonderici.gelistiriciye", () -> {
			gomuluTest = ""; // testlerde jar'daki gerçek adres kapalı (gerçek alıcıya deneme verisi gitmesin)
			ayar.gelistiriciyeGeribildirim = true;
			ayar.macVerisi = true; // varsayılan açık (op komutunu deneyen test kapatmış olabilir)
			sonMacVerisi = null;
			MAC_DENEME.set(0);
			DENEME.set(0);
			BASARILI.set(0);
		});
	}
}

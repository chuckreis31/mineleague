package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.stat.Runler;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Dengeleme için yerel maç kaydı: her maç bitince ({@link MacSonu#bitti}) maç sonu ekranındaki her şey + şampiyon, rol, rün,
 * büyü, bot işareti ve yapı/epik/öldürme zaman çizelgesi dünya klasörüne JSON olarak yazılır:
 * {@code <dünya>/mineleague/maclar/2026-11-16_2104.json}. Özet: {@code python araclar/mac_istatistik.py <klasör>}.
 * <p>
 * Uzak gönderim {@link UzakGonderici} (varsayılan kapalı, anonim) aynı JSON'dan ad ve UUID'siz bir kopya üretir.
 */
public final class MacKaydi {
	/** Dosya biçiminin sürümü (alan eklenirse artar; betik eski dosyaları da okur). */
	public static final int BICIM = 1;
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final DateTimeFormatter AD = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm");

	/** Bu maçın zaman çizelgesi (yapı, epik, öldürme); maç sıfırlanınca boşalır. */
	private static final List<JsonObject> OLAYLAR = new ArrayList<>();
	/** Son yazılan maçın kimliği (dosya adı, uzantısız; geri bildirime eklenir). Sunucu açıldığından beri yoksa null. */
	private static String sonMacId;
	/** Son yazılan dosya (testler için). */
	private static Path sonDosya;

	private MacKaydi() {}

	static void sifirla() {
		OLAYLAR.clear();
	}

	public static String sonMacId() {
		return sonMacId;
	}

	public static Path sonDosya() {
		return sonDosya;
	}

	public static String modSurumu() {
		return FabricLoader.getInstance().getModContainer(Sampiyonlar.MOD_ID).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
	}

	/** {@code <dünya>/mineleague} klasörü. */
	public static Path klasor(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).resolve("mineleague");
	}

	// --- Zaman çizelgesi ---------------------------------------------------------------------------

	private static JsonObject olay(String tur, String takim) {
		JsonObject o = new JsonObject();
		o.addProperty("sn", Mac.oyunSuresi() / 20);
		o.addProperty("tur", tur);
		if (takim != null) o.addProperty("takim", takim);
		OLAYLAR.add(o);
		return o;
	}

	/** Kule ya da inhibitör yıkıldı ({@code kiranTakim} kazandı); {@code kiran} son vuran şampiyon (yoksa null). */
	static void yapi(String kiranTakim, VadiYapisi y, ServerPlayer kiran) {
		JsonObject o = olay(y.tur() == VadiYapisi.Tur.INHIBITOR ? "inhibitor" : "kule", kiranTakim);
		o.addProperty("yapi", y.tur().name().toLowerCase(java.util.Locale.ROOT));
		if (y.koridor != null) o.addProperty("koridor", y.koridor);
		if (kiran != null) o.addProperty("kiran", kiran.getUUID().toString());
	}

	/** Epik canavar (ejder:element, kadim, baron, larva...) öldü. */
	static void epik(String takim, String tur, ServerPlayer olduren) {
		JsonObject o = olay("epik", takim);
		o.addProperty("canavar", tur);
		if (olduren != null) o.addProperty("olduren", olduren.getUUID().toString());
	}

	/** Şampiyon öldü ({@code olduren} null = yürütme: minyon, kule, canavar). */
	static void oldurme(ServerPlayer olen, ServerPlayer olduren, int asist) {
		if (Mac.asama() != Mac.Asama.OYUN) return;
		JsonObject o = olay("oldurme", olduren == null ? null : com.kuzencraft.sampiyonlar.champion.Takimlar.takimi(olduren));
		o.addProperty("olen", olen.getUUID().toString());
		if (olduren != null) o.addProperty("olduren", olduren.getUUID().toString());
		o.addProperty("asist", asist);
	}

	// --- Maç sonu ----------------------------------------------------------------------------------

	/** Maç bitti: kaydı yazar, uzak göndericiye (açıksa) anonim kopyayı verir. Hata maçı bozmaz. */
	static void bitti(MinecraftServer server) {
		try {
			JsonObject kayit = olustur(server, UUID::toString, true);
			Path klasor = klasor(server).resolve("maclar");
			Files.createDirectories(klasor);
			String ad = LocalDateTime.now().format(AD);
			Path dosya = klasor.resolve(ad + ".json");
			for (int i = 2; Files.exists(dosya); i++) dosya = klasor.resolve(ad + "_" + i + ".json");
			String id = dosya.getFileName().toString().replace(".json", "");
			kayit.addProperty("macId", id);
			Files.writeString(dosya, GSON.toJson(kayit), StandardCharsets.UTF_8);
			sonMacId = id;
			sonDosya = dosya;
			Sampiyonlar.LOGGER.info("Maç kaydı yazıldı: {}", dosya);
		} catch (IOException | RuntimeException e) {
			Sampiyonlar.LOGGER.warn("Maç kaydı yazılamadı", e);
		}
		try {
			UzakGonderici.mac(server);
		} catch (RuntimeException e) {
			Sampiyonlar.LOGGER.warn("Maç verisi gönderilemedi", e);
		}
	}

	/**
	 * Maçın JSON'u. {@code kimlik} UUID'yi dosyaya yazılacak hâle çevirir (yerelde aynen, uzakta tuzlu özet); {@code adlar}
	 * false ise oyuncu adları yazılmaz.
	 */
	/** Testler: şimdiki maçın kaydı (UUID'ler metin, adsız). */
	public static JsonObject testKaydi(MinecraftServer server) {
		return olustur(server, UUID::toString, false);
	}

	static JsonObject olustur(MinecraftServer server, Function<UUID, String> kimlik, boolean adlar) {
		var tablo = MacSonu.tablo(server); // seviyeyi de günceller
		JsonObject k = new JsonObject();
		k.addProperty("bicim", BICIM);
		k.addProperty("modSurumu", modSurumu());
		if (MacModu.aram()) k.addProperty("mod", MacModu.ARAM.kimlik); // klasik maçta alan yok (eski kayıtlarla aynı)
		k.addProperty("mcSurumu", SharedConstants.getCurrentVersion().name());
		Instant bitis = Instant.now();
		k.addProperty("baslangic", bitis.minusSeconds(Mac.oyunSuresi() / 20).toString());
		k.addProperty("bitis", bitis.toString());
		k.addProperty("sureSn", tablo.sureSn());
		String kazanan = Mac.kazanan();
		k.addProperty("kazanan", kazanan);

		JsonObject takimlar = new JsonObject();
		takimlar.add("mavi", takim(tablo.mavi()));
		takimlar.add("kirmizi", takim(tablo.kirmizi()));
		k.add("takimlar", takimlar);

		JsonArray oyuncular = new JsonArray();
		for (Map.Entry<UUID, Mac.Istatistik> en : Mac.istatistikGirdileri()) {
			Mac.Istatistik s = en.getValue();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			JsonObject o = new JsonObject();
			o.addProperty("uuid", kimlik.apply(en.getKey()));
			if (adlar) o.addProperty("ad", s.ad);
			o.addProperty("bot", p != null && Botlar.botMu(p));
			if (p instanceof Bot b) o.addProperty("botZorluk", b.zeka().zorluk.id);
			o.addProperty("cevrimici", p != null);
			o.addProperty("takim", s.takim);
			o.addProperty("kazandi", s.takim != null && s.takim.equals(kazanan));
			String sampiyon = p != null && p.getAttached(Sampiyonlar.SECILI_SAMPIYON) != null ? p.getAttached(Sampiyonlar.SECILI_SAMPIYON) : s.onSecim;
			o.addProperty("sampiyon", sampiyon == null ? "" : sampiyon);
			o.addProperty("rol", s.rol);
			o.addProperty("seviye", s.seviye);
			o.addProperty("oldurme", s.oldurme);
			o.addProperty("olum", s.olum);
			o.addProperty("asist", s.asist);
			o.addProperty("minyon", s.minyon);
			o.addProperty("altin", s.altin);
			o.addProperty("sampiyonHasari", Math.round(s.sampiyonHasari));
			o.addProperty("alinanHasar", Math.round(s.alinanHasar));
			o.addProperty("iyilestirme", Math.round(s.iyilestirme));
			o.addProperty("totemKoyulan", s.totemKoyulan);
			o.addProperty("totemKirilan", s.totemKirilan);
			JsonArray esyalar = new JsonArray();
			s.esyalar.forEach(esyalar::add);
			o.add("esyalar", esyalar);
			if (p != null) {
				Runler.Sayfa r = Runler.coz(p.getAttached(Sampiyonlar.RUN_SAYFASI));
				boolean secti = r != null;
				if (r == null) r = Runler.oneri(sampiyon, s.rol);
				if (r != null) o.addProperty("runler", r.dize());
				o.addProperty("runOneri", !secti);
				JsonArray buyuler = new JsonArray();
				for (String b : SihirdarBuyuleri.secili(p)) buyuler.add(b);
				o.add("buyuler", buyuler);
			}
			oyuncular.add(o);
		}
		k.add("oyuncular", oyuncular);

		JsonArray olaylar = new JsonArray();
		for (JsonObject o : OLAYLAR) {
			JsonObject c = o.deepCopy();
			for (String alan : new String[] {"kiran", "olduren", "olen"}) {
				if (c.has(alan)) c.addProperty(alan, kimlik.apply(UUID.fromString(c.get(alan).getAsString())));
			}
			olaylar.add(c);
		}
		k.add("olaylar", olaylar);
		return k;
	}

	private static JsonObject takim(com.kuzencraft.sampiyonlar.network.MacSonuPayload.Takim t) {
		JsonObject o = new JsonObject();
		o.addProperty("oldurme", t.oldurme());
		o.addProperty("kule", t.kule());
		o.addProperty("inhibitor", t.inhibitor());
		o.addProperty("ejder", t.ejder());
		o.addProperty("baron", t.baron());
		return o;
	}

	static Gson gson() {
		return GSON;
	}
}

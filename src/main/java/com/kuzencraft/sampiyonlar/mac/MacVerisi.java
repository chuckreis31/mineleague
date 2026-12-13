package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.kuzencraft.sampiyonlar.KomutDili;
import com.kuzencraft.sampiyonlar.network.VeriTercihiPayload;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Geliştiriciye giden anonim maç verisi (Ar-Ge 12: {@code docs/arge/12_mac_verisi_toplama.md}; kullanıcı onayı 20 Kasım 2026).
 * Varsayılan açık, kolay kapanır, kimlik yok. Belgedeki sözleşme (§6) kesindir: <b>orada olmayan alan gönderilmez</b>.
 * <ul>
 * <li>Gövde {@link #donustur}: yerel maç kaydından ({@link MacKaydi#olustur}) ad/UUID'siz kopya; olaylardaki UUID'ler şampiyon
 * kimliğine çevrilir, paylaşmayan oyuncunun satırı çıkar ({@code insanSayisi} onu da sayar). Ağ yok, saf işlev (testler).</li>
 * <li>Kurallar: maç nexus yıkılarak bitti ({@link Mac#nexusIleBitti}), en az {@link #EN_AZ_SN} sn, paylaşan en az bir insan;
 * sunucu ayarı ({@code macVerisi}) ve gönderim {@link UzakGonderici#mac}'te.</li>
 * <li>Oyuncu seçimi istemci ayarıdır; istemci girişte ve değişince {@link VeriTercihiPayload} ile bildirir. Bilinmeyen oyuncu
 * <b>açık</b> sayılır.</li>
 * <li>Komutlar: {@code /mineleague veri [ac|kapat]} (oyuncu), {@code /mineleague veri sunucu ac|kapat} (op).</li>
 * </ul>
 */
public final class MacVerisi {
	private MacVerisi() {}

	/** Sözleşmenin biçim sürümü (§6 {@code bicim}). */
	public static final int BICIM = 1;
	public static final int EN_AZ_SN = 300, EN_COK_SN = 14400, EN_COK_OLAY = 400, EN_COK_OYUNCU = 20;
	/** Alıcının maç gövdesi sınırı (bayt). */
	public static final int GOVDE_SINIRI = 32768;

	/** Gönderim sonucu: {@code veri} null ise {@code neden} (yarida, kisa, insansiz, paylasan_yok, gecersiz:..., buyuk). */
	public record Sonuc(JsonObject veri, String neden) {}

	// --- Sözleşme alanları (§6) -------------------------------------------------------------------------------

	public static final Set<String> VERI_ALANLARI = Set.of("bicim", "modSurumu", "mcSurumu", "gun", "sureSn", "kazanan", "insanSayisi",
			"botSayisi", "botZorluk", "sunucu", "takimlar", "oyuncular", "olaylar");
	/** İsteğe bağlı alan (§6, Ar-Ge 26 aşama 4): yalnız ARAM maçında {@code "mod": "aram"}; klasik maçta hiç yazılmaz. */
	public static final String MOD_ALANI = "mod";
	public static final Set<String> TAKIM_ALANLARI = Set.of("oldurme", "kule", "inhibitor", "ejder", "baron");
	public static final Set<String> OYUNCU_ALANLARI = Set.of("bot", "takim", "kazandi", "sampiyon", "rol", "seviye", "oldurme", "olum", "asist",
			"minyon", "altin", "sampiyonHasari", "alinanHasar", "iyilestirme", "totemKoyulan", "totemKirilan", "esyalar", "runler", "runOneri",
			"buyuler", "cevrimici");

	private static final Pattern MOD_SURUMU = Pattern.compile("^\\d+\\.\\d+\\.\\d+([-+.][0-9A-Za-z.-]{1,20})?$");
	private static final Pattern MC_SURUMU = Pattern.compile("^[0-9A-Za-z.+-]{1,16}$");
	private static final Pattern GUN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
	private static final Pattern ZORLUK = Pattern.compile("^[a-z_]{1,16}$");
	private static final Pattern SUNUCU = Pattern.compile("^[0-9a-f]{16}$");
	private static final Pattern SAMPIYON = Pattern.compile("^[a-z0-9_]{1,32}$");
	private static final Pattern ROL = Pattern.compile("^[a-z_]{0,16}$");
	private static final Pattern ESYA = Pattern.compile("^[a-z0-9_]{1,40}$");
	private static final Pattern RUNLER = Pattern.compile("^[a-z0-9_,;:|-]{0,200}$");
	private static final Pattern YAPI = Pattern.compile("^[a-z_]{1,24}$");
	private static final Pattern KORIDOR = Pattern.compile("^[a-z_]{0,16}$");
	private static final Pattern CANAVAR = Pattern.compile("^[a-z_]{1,32}$");
	/** Alıcının ek güvenlik ağı (§2): UUID'ye benzeyen değer (32 onaltılık hane ya da tireli UUID) hiçbir metinde olmaz. */
	private static final Pattern KIMLIK_BENZERI = Pattern.compile("[0-9a-f]{32}|[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}",
			Pattern.CASE_INSENSITIVE);

	// --- Oyuncu seçimi -------------------------------------------------------------------------------------------

	/** Oyuncunun istemcide seçtiği paylaşım (yalnız bu oturum; istemci her girişte yeniden bildirir). */
	private static final Map<UUID, Boolean> TERCIH = new HashMap<>();

	/** İstemciden gelen seçim (PaketSiniri.al). */
	public static void tercihAl(VeriTercihiPayload p, ServerPlayer o) {
		TERCIH.put(o.getUUID(), p.paylas());
	}

	/** Bu oyuncu maç verisini paylaşıyor mu (bilinmiyorsa açık: varsayılan açık, Ar-Ge 12 §6). */
	public static boolean paylasiyor(UUID u) {
		return TERCIH.getOrDefault(u, true);
	}

	/** Komut: seçimi değiştirir ve istemci ayarına yazdırır (istemcide mod yoksa yalnız bu oturumda). */
	static void tercihAyarla(ServerPlayer p, boolean paylas) {
		TERCIH.put(p.getUUID(), paylas);
		if (ServerPlayNetworking.canSend(p, VeriTercihiPayload.TYPE)) ServerPlayNetworking.send(p, new VeriTercihiPayload(paylas));
	}

	// --- Gövde ------------------------------------------------------------------------------------------------------

	/** Maç bitti: §6 gövdesinin {@code veri}'si ya da gönderilmeme nedeni. Ağ yok. */
	static Sonuc olustur(MinecraftServer server, String sunucuNo) {
		if (!Mac.nexusIleBitti()) return new Sonuc(null, "yarida"); // kayıt hiç hesaplanmaz
		JsonObject kayit = MacKaydi.olustur(server, UUID::toString, false);
		// Çevrimdışı bot (yerel kayıt yalnız çevrimiçi botu işaretler)
		for (JsonElement e : kayit.getAsJsonArray("oyuncular")) {
			JsonObject o = e.getAsJsonObject();
			if (!o.get("bot").getAsBoolean() && !o.get("cevrimici").getAsBoolean() && Botlar.botUuidMu(UUID.fromString(o.get("uuid").getAsString()))) {
				o.addProperty("bot", true);
			}
		}
		return donustur(kayit, u -> paylasiyor(UUID.fromString(u)), true, sunucuNo, LocalDate.now(ZoneOffset.UTC));
	}

	/**
	 * Yerel maç kaydından ({@link MacKaydi#olustur} {@code UUID::toString} ve adsız) sözleşme gövdesinin {@code veri}'si.
	 * @param paylasiyor yerel kayıttaki {@code uuid} → bu insan paylaşıyor mu (botlar her zaman gider)
	 * @param gun        UTC gün (saat yok)
	 */
	public static Sonuc donustur(JsonObject kayit, Predicate<String> paylasiyor, boolean nexusIleBitti, String sunucuNo, LocalDate gun) {
		if (!nexusIleBitti) return new Sonuc(null, "yarida");
		int sure = (int) sinir(tam(kayit, "sureSn"), 0, Integer.MAX_VALUE);
		if (sure < EN_AZ_SN) return new Sonuc(null, "kisa");
		JsonArray satirlar = kayit.getAsJsonArray("oyuncular");
		int insan = 0, bot = 0, paylasan = 0;
		Map<String, String> sampiyonu = new HashMap<>(); // uuid -> şampiyon kimliği (olaylar için; paylaşmayanınki de)
		Map<String, Integer> zorluklar = new LinkedHashMap<>();
		JsonArray oyuncular = new JsonArray();
		for (JsonElement e : satirlar) {
			JsonObject s = e.getAsJsonObject();
			boolean b = bool(s, "bot");
			String sampiyon = metin(s, "sampiyon");
			String uuid = metin(s, "uuid");
			if (SAMPIYON.matcher(sampiyon).matches()) sampiyonu.put(uuid, sampiyon);
			if (b) {
				bot++;
				String z = metin(s, "botZorluk");
				if (ZORLUK.matcher(z).matches()) zorluklar.merge(z, 1, Integer::sum);
			} else {
				insan++;
				if (!paylasiyor.test(uuid)) continue; // paylaşmayanın satırı yok (Ar-Ge 12 §5.2)
				paylasan++;
			}
			JsonObject o = oyuncu(s, sampiyon);
			if (o != null) oyuncular.add(o);
		}
		if (insan == 0) return new Sonuc(null, "insansiz");
		if (paylasan == 0) return new Sonuc(null, "paylasan_yok");

		JsonObject v = new JsonObject();
		v.addProperty("bicim", BICIM);
		v.addProperty("modSurumu", metin(kayit, "modSurumu"));
		v.addProperty("mcSurumu", metin(kayit, "mcSurumu"));
		v.addProperty("gun", gun.toString());
		v.addProperty("sureSn", sure);
		v.addProperty("kazanan", metin(kayit, "kazanan"));
		v.addProperty("insanSayisi", insan);
		v.addProperty("botSayisi", bot);
		String zorluk = null;
		int enCok = 0;
		for (Map.Entry<String, Integer> z : zorluklar.entrySet()) {
			if (z.getValue() > enCok) {
				enCok = z.getValue();
				zorluk = z.getKey();
			}
		}
		if (zorluk == null && bot > 0) zorluk = "bilinmiyor"; // bot var ama zorluğu okunamadı (ör. hepsi çevrimdışı): maç yine gitsin
		v.add("botZorluk", zorluk == null ? JsonNull.INSTANCE : new JsonPrimitive(zorluk));
		v.addProperty("sunucu", sunucuNo);
		if ("aram".equals(metin(kayit, "mod"))) v.addProperty(MOD_ALANI, "aram");
		JsonObject takimlar = new JsonObject();
		JsonObject kt = kayit.has("takimlar") ? kayit.getAsJsonObject("takimlar") : new JsonObject();
		for (String t : List.of(Takim.MAVI, Takim.KIRMIZI)) {
			JsonObject k = kt.has(t) ? kt.getAsJsonObject(t) : new JsonObject();
			JsonObject o = new JsonObject();
			for (String alan : List.of("oldurme", "kule", "inhibitor", "ejder", "baron")) o.addProperty(alan, sinir(tam(k, alan), 0, 999));
			takimlar.add(t, o);
		}
		v.add("takimlar", takimlar);
		v.add("oyuncular", oyuncular);
		JsonArray olaylar = new JsonArray();
		if (kayit.has("olaylar")) {
			for (JsonElement e : kayit.getAsJsonArray("olaylar")) {
				JsonObject o = olay(e.getAsJsonObject(), sampiyonu);
				if (o != null) olaylar.add(o);
			}
		}
		kirp(olaylar, EN_COK_OLAY);
		v.add("olaylar", olaylar);

		String hata = dogrula(v);
		if (hata != null) return new Sonuc(null, "gecersiz:" + hata);
		// Boyut: önce öldürme olayları sondan, sonra bütün olaylar
		while (bayt(v) > GOVDE_SINIRI && !olaylar.isEmpty()) {
			if (!kirp(olaylar, olaylar.size() - 1)) olaylar.remove(olaylar.size() - 1);
		}
		if (bayt(v) > GOVDE_SINIRI) return new Sonuc(null, "buyuk");
		return new Sonuc(v, null);
	}

	/** Takım adları (Takimlar ile aynı; burada sözleşmenin değerleri). */
	private static final class Takim {
		static final String MAVI = "mavi", KIRMIZI = "kirmizi";
	}

	/** Bir oyuncu satırı (§6; hepsi zorunlu). Takımı ya da şampiyonu geçersizse null. */
	private static JsonObject oyuncu(JsonObject s, String sampiyon) {
		String takim = metin(s, "takim");
		if (!takimMi(takim) || !SAMPIYON.matcher(sampiyon).matches()) return null;
		JsonObject o = new JsonObject();
		o.addProperty("bot", bool(s, "bot"));
		o.addProperty("takim", takim);
		o.addProperty("kazandi", bool(s, "kazandi"));
		o.addProperty("sampiyon", sampiyon);
		String rol = metin(s, "rol").toLowerCase(Locale.ROOT);
		o.addProperty("rol", ROL.matcher(rol).matches() ? rol : "");
		o.addProperty("seviye", sinir(tam(s, "seviye"), 1, 30));
		for (String alan : List.of("oldurme", "olum", "asist", "minyon")) o.addProperty(alan, sinir(tam(s, alan), 0, 9999));
		o.addProperty("altin", sinir(tam(s, "altin"), 0, 999999));
		for (String alan : List.of("sampiyonHasari", "alinanHasar", "iyilestirme")) o.addProperty(alan, sinir(tam(s, alan), 0, 99999999));
		for (String alan : List.of("totemKoyulan", "totemKirilan")) o.addProperty(alan, sinir(tam(s, alan), 0, 9999));
		JsonArray esyalar = new JsonArray();
		if (s.has("esyalar")) {
			for (JsonElement e : s.getAsJsonArray("esyalar")) {
				String id = kimlik(e.isJsonNull() ? "" : e.getAsString());
				if (esyalar.size() < 8 && ESYA.matcher(id).matches()) esyalar.add(id);
			}
		}
		o.add("esyalar", esyalar);
		String run = metin(s, "runler");
		o.addProperty("runler", RUNLER.matcher(run).matches() ? run : "");
		o.addProperty("runOneri", bool(s, "runOneri"));
		JsonArray buyuler = new JsonArray();
		if (s.has("buyuler")) {
			for (JsonElement e : s.getAsJsonArray("buyuler")) {
				String id = kimlik(e.isJsonNull() ? "" : e.getAsString());
				if (buyuler.size() < 2 && SAMPIYON.matcher(id).matches()) buyuler.add(id);
			}
		}
		o.add("buyuler", buyuler);
		o.addProperty("cevrimici", bool(s, "cevrimici"));
		return o;
	}

	/** Bir olay (§6): yalnız sözleşmedeki alanlar; UUID'ler şampiyon kimliğine. Çevrilemezse null (gönderilmez). */
	private static JsonObject olay(JsonObject e, Map<String, String> sampiyonu) {
		String tur = metin(e, "tur");
		JsonObject o = new JsonObject();
		o.addProperty("sn", sinir(tam(e, "sn"), 0, EN_COK_SN));
		o.addProperty("tur", tur);
		String takim = metin(e, "takim");
		o.add("takim", takimMi(takim) ? new JsonPrimitive(takim) : JsonNull.INSTANCE);
		switch (tur) {
			case "kule", "inhibitor" -> {
				String yapi = metin(e, "yapi");
				if (!YAPI.matcher(yapi).matches()) return null;
				o.addProperty("yapi", yapi);
				String koridor = metin(e, "koridor");
				o.add("koridor", e.has("koridor") && KORIDOR.matcher(koridor).matches() ? new JsonPrimitive(koridor) : JsonNull.INSTANCE);
			}
			case "epik" -> {
				String canavar = metin(e, "canavar").toLowerCase(Locale.ROOT).replaceAll("[^a-z_]", "_"); // ejder:alev → ejder_alev
				if (canavar.length() > 32) canavar = canavar.substring(0, 32);
				if (!CANAVAR.matcher(canavar).matches()) return null;
				o.addProperty("canavar", canavar);
			}
			case "oldurme" -> {
				String olen = sampiyonu.get(metin(e, "olen"));
				if (olen == null) return null;
				o.addProperty("olen", olen);
				String olduren = sampiyonu.get(metin(e, "olduren"));
				o.add("olduren", olduren == null ? JsonNull.INSTANCE : new JsonPrimitive(olduren));
				o.addProperty("asist", sinir(tam(e, "asist"), 0, 9));
			}
			default -> {
				return null;
			}
		}
		return o;
	}

	/** Olayları {@code enCok}'a indirir: önce sondaki öldürme olayları (yapı/epik zaman çizelgesi kalsın). @return bir şey silindi mi */
	private static boolean kirp(JsonArray olaylar, int enCok) {
		boolean sildi = false;
		for (int i = olaylar.size() - 1; i >= 0 && olaylar.size() > enCok; i--) {
			if ("oldurme".equals(olaylar.get(i).getAsJsonObject().get("tur").getAsString())) {
				olaylar.remove(i);
				sildi = true;
			}
		}
		while (olaylar.size() > enCok) {
			olaylar.remove(olaylar.size() - 1);
			sildi = true;
		}
		return sildi;
	}

	/**
	 * Sözleşme doğrulayıcısı (§6; alıcının kuralları): alan kümesi tam, türler ve aralıklar doğru mu.
	 * @return ilk hatalı alan ya da geçerliyse null
	 */
	public static String dogrula(JsonObject v) {
		if (v.has(MOD_ALANI)) {
			if (!v.get(MOD_ALANI).isJsonPrimitive() || !"aram".equals(v.get(MOD_ALANI).getAsString())) return MOD_ALANI;
			Set<String> anahtar = new java.util.HashSet<>(v.keySet());
			anahtar.remove(MOD_ALANI);
			if (!anahtar.equals(VERI_ALANLARI)) return "veri";
		} else if (!v.keySet().equals(VERI_ALANLARI)) return "veri";
		if (!tamMi(v.get("bicim"), BICIM, BICIM)) return "bicim";
		if (!uyar(v.get("modSurumu"), MOD_SURUMU)) return "modSurumu";
		if (!uyar(v.get("mcSurumu"), MC_SURUMU)) return "mcSurumu";
		if (!uyar(v.get("gun"), GUN)) return "gun";
		if (!tamMi(v.get("sureSn"), EN_AZ_SN, EN_COK_SN)) return "sureSn";
		if (!takimMi(v.get("kazanan"))) return "kazanan";
		if (!tamMi(v.get("insanSayisi"), 1, 20)) return "insanSayisi";
		if (!tamMi(v.get("botSayisi"), 0, 20)) return "botSayisi";
		JsonElement z = v.get("botZorluk");
		int botlar = v.get("botSayisi").getAsInt();
		if (botlar == 0 ? !z.isJsonNull() : !uyar(z, ZORLUK)) return "botZorluk"; // bot yoksa null, varsa dolu (alıcı tersini reddeder)
		if (!uyar(v.get("sunucu"), SUNUCU)) return "sunucu";
		if (!v.get("takimlar").isJsonObject() || !v.getAsJsonObject("takimlar").keySet().equals(Set.of(Takim.MAVI, Takim.KIRMIZI))) return "takimlar";
		for (String t : List.of(Takim.MAVI, Takim.KIRMIZI)) {
			JsonElement te = v.getAsJsonObject("takimlar").get(t);
			if (!te.isJsonObject() || !te.getAsJsonObject().keySet().equals(TAKIM_ALANLARI)) return "takimlar." + t;
			for (String alan : TAKIM_ALANLARI) if (!tamMi(te.getAsJsonObject().get(alan), 0, 999)) return "takimlar." + t + "." + alan;
		}
		if (!v.get("oyuncular").isJsonArray()) return "oyuncular";
		JsonArray oy = v.getAsJsonArray("oyuncular");
		if (oy.isEmpty() || oy.size() > EN_COK_OYUNCU) return "oyuncular";
		for (JsonElement e : oy) {
			String h = oyuncuHatasi(e);
			if (h != null) return "oyuncular." + h;
		}
		if (!v.get("olaylar").isJsonArray() || v.getAsJsonArray("olaylar").size() > EN_COK_OLAY) return "olaylar";
		for (JsonElement e : v.getAsJsonArray("olaylar")) {
			String h = olayHatasi(e);
			if (h != null) return "olaylar." + h;
		}
		return null;
	}

	private static String oyuncuHatasi(JsonElement e) {
		if (!e.isJsonObject() || !e.getAsJsonObject().keySet().equals(OYUNCU_ALANLARI)) return "alanlar";
		JsonObject o = e.getAsJsonObject();
		for (String alan : List.of("bot", "kazandi", "runOneri", "cevrimici")) if (!boolMu(o.get(alan))) return alan;
		if (!takimMi(o.get("takim"))) return "takim";
		if (!uyar(o.get("sampiyon"), SAMPIYON)) return "sampiyon";
		if (!uyar(o.get("rol"), ROL)) return "rol";
		if (!tamMi(o.get("seviye"), 1, 30)) return "seviye";
		for (String alan : List.of("oldurme", "olum", "asist", "minyon", "totemKoyulan", "totemKirilan")) if (!tamMi(o.get(alan), 0, 9999)) return alan;
		if (!tamMi(o.get("altin"), 0, 999999)) return "altin";
		for (String alan : List.of("sampiyonHasari", "alinanHasar", "iyilestirme")) if (!tamMi(o.get(alan), 0, 99999999)) return alan;
		if (!dizi(o.get("esyalar"), 8, ESYA)) return "esyalar";
		if (!uyar(o.get("runler"), RUNLER)) return "runler";
		if (!dizi(o.get("buyuler"), 2, SAMPIYON)) return "buyuler";
		return null;
	}

	private static String olayHatasi(JsonElement e) {
		if (!e.isJsonObject()) return "olay";
		JsonObject o = e.getAsJsonObject();
		if (!tamMi(o.get("sn"), 0, EN_COK_SN)) return "sn";
		JsonElement t = o.get("takim");
		if (t == null || !(t.isJsonNull() || takimMi(t))) return "takim";
		String tur = o.has("tur") && o.get("tur").isJsonPrimitive() ? o.get("tur").getAsString() : "";
		switch (tur) {
			case "kule", "inhibitor" -> {
				if (!o.keySet().equals(Set.of("sn", "tur", "takim", "yapi", "koridor"))) return "alanlar";
				if (!uyar(o.get("yapi"), YAPI)) return "yapi";
				if (!(o.get("koridor").isJsonNull() || uyar(o.get("koridor"), KORIDOR))) return "koridor";
			}
			case "epik" -> {
				if (!o.keySet().equals(Set.of("sn", "tur", "takim", "canavar"))) return "alanlar";
				if (!uyar(o.get("canavar"), CANAVAR)) return "canavar";
			}
			case "oldurme" -> {
				if (!o.keySet().equals(Set.of("sn", "tur", "takim", "olen", "olduren", "asist"))) return "alanlar";
				if (!uyar(o.get("olen"), SAMPIYON)) return "olen";
				if (!(o.get("olduren").isJsonNull() || uyar(o.get("olduren"), SAMPIYON))) return "olduren";
				if (!tamMi(o.get("asist"), 0, 9)) return "asist";
			}
			default -> {
				return "tur";
			}
		}
		return null;
	}

	// --- Yardımcılar ---------------------------------------------------------------------------------------------

	private static boolean takimMi(String t) {
		return Takim.MAVI.equals(t) || Takim.KIRMIZI.equals(t);
	}

	private static boolean takimMi(JsonElement e) {
		return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() && takimMi(e.getAsString());
	}

	private static boolean uyar(JsonElement e, Pattern p) {
		return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() && p.matcher(e.getAsString()).matches()
				&& !KIMLIK_BENZERI.matcher(e.getAsString()).find();
	}

	private static boolean boolMu(JsonElement e) {
		return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean();
	}

	private static boolean tamMi(JsonElement e, long enAz, long enCok) {
		if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return false;
		double d = e.getAsDouble();
		return d == Math.rint(d) && d >= enAz && d <= enCok;
	}

	private static boolean dizi(JsonElement e, int enCok, Pattern p) {
		if (e == null || !e.isJsonArray() || e.getAsJsonArray().size() > enCok) return false;
		for (JsonElement x : e.getAsJsonArray()) if (!uyar(x, p)) return false;
		return true;
	}

	private static String metin(JsonObject o, String alan) {
		JsonElement e = o.get(alan);
		return e == null || e.isJsonNull() || !e.isJsonPrimitive() ? "" : e.getAsString();
	}

	private static boolean bool(JsonObject o, String alan) {
		JsonElement e = o.get(alan);
		return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() && e.getAsBoolean();
	}

	private static long tam(JsonObject o, String alan) {
		JsonElement e = o.get(alan);
		if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return 0;
		return Math.round(e.getAsDouble());
	}

	private static long sinir(long v, long enAz, long enCok) {
		return Math.max(enAz, Math.min(enCok, v));
	}

	/** Ad alanlı kimlikten yalnız yol ({@code minecraft:elmas} → {@code elmas}). */
	private static String kimlik(String id) {
		return id.substring(id.indexOf(':') + 1).toLowerCase(Locale.ROOT);
	}

	/** {@code {"tur":"mac","veri":v}} gövdesinin bayt uzunluğu (null'lar yazılır). */
	static int bayt(JsonObject veri) {
		return UzakGonderici.macBayt(govde(veri));
	}

	/** Gönderilecek gövde. */
	static JsonObject govde(JsonObject veri) {
		JsonObject g = new JsonObject();
		g.addProperty("tur", "mac");
		g.add("veri", veri);
		return g;
	}

	// --- Komutlar -----------------------------------------------------------------------------------------------

	/** {@code /mineleague veri [ac|kapat]} ve op için {@code /mineleague veri sunucu ac|kapat} (her kök için yeni ağaç). */
	public static LiteralArgumentBuilder<CommandSourceStack> komut() {
		return Commands.literal("veri").executes(ctx -> durum(ctx.getSource()))
				.then(Commands.literal("ac").executes(ctx -> oyuncuAyarla(ctx.getSource(), true)))
				.then(Commands.literal("kapat").executes(ctx -> oyuncuAyarla(ctx.getSource(), false)))
				.then(Commands.literal("sunucu").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.executes(ctx -> durum(ctx.getSource()))
						.then(Commands.literal("ac").executes(ctx -> sunucuAyarla(ctx.getSource(), true)))
						.then(Commands.literal("kapat").executes(ctx -> sunucuAyarla(ctx.getSource(), false))));
	}

	/** Durum: oyuncunun seçimi + sunucunun ayarı; tıklanır aç/kapat (oyuncunun dilinde komut). */
	private static int durum(CommandSourceStack src) {
		String dil = KomutDili.dil(src);
		ServerPlayer p = src.getPlayer();
		MutableComponent m = Component.translatable("sampiyonlar.veri.durum_baslik").withStyle(ChatFormatting.GOLD);
		if (p != null) {
			boolean acik = paylasiyor(p.getUUID());
			m.append(Component.literal("\n")).append(Component.translatable("sampiyonlar.veri.durum_oyuncu", acikKapali(acik)).withStyle(ChatFormatting.GRAY))
					.append(Component.literal(" ")).append(tiklanir(dil, acik ? "mineleague veri kapat" : "mineleague veri ac",
							acik ? "sampiyonlar.veri.kapat_dugme" : "sampiyonlar.veri.ac_dugme"));
		}
		m.append(Component.literal("\n")).append(Component.translatable("sampiyonlar.veri.durum_sunucu", acikKapali(UzakGonderici.macVerisiAcik()))
				.withStyle(ChatFormatting.GRAY));
		m.append(Component.literal("\n")).append(Component.translatable("sampiyonlar.veri.durum_ozet").withStyle(ChatFormatting.DARK_GRAY));
		src.sendSuccess(() -> m, false);
		return 1;
	}

	private static Component acikKapali(boolean acik) {
		return Component.translatable(acik ? "sampiyonlar.veri.acik" : "sampiyonlar.veri.kapali").withStyle(acik ? ChatFormatting.GREEN : ChatFormatting.RED);
	}

	private static Component tiklanir(String dil, String turkceYol, String etiket) {
		return Component.translatable(etiket).withStyle(Style.EMPTY.withColor(ChatFormatting.YELLOW).withUnderlined(true)
				.withClickEvent(new ClickEvent.RunCommand("/" + KomutDili.yol(dil, turkceYol)))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("/" + KomutDili.yol(dil, turkceYol)))));
	}

	private static int oyuncuAyarla(CommandSourceStack src, boolean paylas) {
		ServerPlayer p = src.getPlayer();
		if (p == null) {
			src.sendFailure(Component.translatable("sampiyonlar.veri.yalniz_oyuncu", "/" + KomutDili.yol(KomutDili.dil(src), "mineleague veri sunucu")));
			return 0;
		}
		tercihAyarla(p, paylas);
		src.sendSuccess(() -> Component.translatable(paylas ? "sampiyonlar.veri.oyuncu_acildi" : "sampiyonlar.veri.oyuncu_kapandi")
				.withStyle(paylas ? ChatFormatting.GREEN : ChatFormatting.YELLOW), false);
		return 1;
	}

	private static int sunucuAyarla(CommandSourceStack src, boolean acik) {
		UzakGonderici.macVerisiAyarla(acik);
		src.sendSuccess(() -> Component.translatable(acik ? "sampiyonlar.veri.sunucu_acildi" : "sampiyonlar.veri.sunucu_kapandi")
				.withStyle(acik ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
		return 1;
	}

	static { MacDurumu.sunucuDurunca("MacVerisi", TERCIH::clear); } // sıfırlama defteri: seçimler yalnız bu sunucu oturumunda (istemci girişte yeniden bildirir)
}

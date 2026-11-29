package com.kuzencraft.sampiyonlar.mac.kalkan;

import com.kuzencraft.sampiyonlar.Kimlik;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

/**
 * Vadi kalkanının ayarları (Ar-Ge 14 §7): varsayılanlar modun içindeki {@code data/sampiyonlar/kalkan.json}, sunucu sahibinin
 * ekleri {@code config/sampiyonlar-kalkan.json} (yoksa açıklamalı oluşturulur). İki dosyada da bilinmeyen alanlar ve
 * {@code _} ile başlayan açıklama alanları yok sayılır; {@code sunucu} nesnesi olduğu gibi saklanır (öbür katmanların ayarları).
 * Sunucu açılırken okunur; değer nesnesi değişmez (ağ iş parçacığı da okur).
 *
 * <p>Katman adları: {@link #AG}, {@link #TUSLAR}, {@link #HARITA}, {@link #ESYA}, {@link #EK_YUVALAR}, {@link #STATLAR},
 * {@link #ETKILER}, {@link #BINME}, {@link #BLOK_ETKILESIMI}; yazılmayan katman açıktır (yeni katman ayarsız da çalışır).
 */
public final class KalkanAyari {
	public static final String AG = "ag", TUSLAR = "tuslar", HARITA = "harita";
	/** Sunucu durumu katmanları (K1). */
	public static final String ESYA = "esya", EK_YUVALAR = "ekYuvalar", STATLAR = "statlar", ETKILER = "etkiler";
	/** Etkileşim katmanları (21 Kasım geri bildirimi G3-7): başka modların binme/oturma ve blok etkileşimleri maçta susar. */
	public static final String BINME = "binme", BLOK_ETKILESIMI = "blokEtkilesimi";
	/** Kodda sabit izinli ad alanları: olmadan oyun (vanilya, ortak etiketler, Fabric API) ya da mod çalışmaz. */
	public static final List<String> TEMEL_IZINLI = List.of("minecraft", "c", "fabric", "fabric-*", Sampiyonlar.MOD_ID);
	static final String DOSYA = "sampiyonlar-kalkan.json";

	/** Katman → açık mı (yalnız yazılanlar). */
	private final Map<String, Boolean> katmanlar;
	/** İzinli ad alanı kalıpları: tam ad ya da sonu {@code *} olan önek. */
	private final List<String> izinli;
	/** Yalnız tuş katmanında izinli ek kalıplar (istemci modları: paketi yok, tuşu maçta zararsız). */
	private final List<String> tusIzinli;
	private final List<String> haritaBaslangic, haritaBitis;
	/** Config'teki {@code sunucu} nesnesi (yoksa boş): öbür katmanların ayarları. */
	private final JsonObject sunucu;

	private KalkanAyari(Map<String, Boolean> katmanlar, List<String> izinli, List<String> tusIzinli, List<String> haritaBaslangic,
			List<String> haritaBitis, JsonObject sunucu) {
		this.katmanlar = Map.copyOf(katmanlar);
		this.izinli = List.copyOf(izinli);
		this.tusIzinli = List.copyOf(tusIzinli);
		this.haritaBaslangic = List.copyOf(haritaBaslangic);
		this.haritaBitis = List.copyOf(haritaBitis);
		this.sunucu = sunucu;
	}

	private static volatile KalkanAyari aktif = oku(varsayilanJson(), null);

	public static KalkanAyari aktif() {
		return aktif;
	}

	/** Kısa yol: etkin ayarda bu katman açık mı. */
	public static boolean katman(String ad) {
		return aktif.katmanAcik(ad);
	}

	public boolean katmanAcik(String ad) {
		return katmanlar.getOrDefault(ad, true);
	}

	/** Bu ad alanından gelen istemci paketi kalkan altında da geçer mi. */
	public boolean izinli(String adAlani) {
		for (String k : TEMEL_IZINLI) if (eslesir(k, adAlani)) return true;
		for (String k : izinli) if (eslesir(k, adAlani)) return true;
		return false;
	}

	private static boolean eslesir(String kalip, String ad) {
		return kalip.endsWith("*") ? ad.startsWith(kalip.substring(0, kalip.length() - 1)) : kalip.equals(ad);
	}

	/** Ek izinli kalıplar (temel liste hariç; kalkan.json + config). */
	public List<String> izinListesi() {
		return izinli;
	}

	/**
	 * Tuş katmanında maçta da çalışan mod kalıpları (istemciye gider): {@code sampiyonlar} + ağ izinleri (sesli sohbet...) + tuş
	 * izinleri ({@code tuslar.izinli} + config {@code tusIzinEki}). Vanilya tuşları ayrıca hep serbest (istemcide).
	 */
	public List<String> tusIzinleri() {
		List<String> l = new ArrayList<>();
		l.add(Sampiyonlar.MOD_ID);
		for (String k : izinli) if (!l.contains(k)) l.add(k);
		for (String k : tusIzinli) if (!l.contains(k)) l.add(k);
		return l;
	}

	public List<String> haritaBaslangic() {
		return haritaBaslangic;
	}

	public List<String> haritaBitis() {
		return haritaBitis;
	}

	/** {@code sunucu} nesnesinin kopyası: kalkan.json'daki varsayılan, config'teki alanlar üstüne yazılmış ({@link KalkanAyarlari} okur). */
	public JsonObject sunucu() {
		return sunucu.deepCopy();
	}

	// --- Okuma ---------------------------------------------------------------------------------------------------------

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTING.register(sv -> yukle());
	}

	/** Config dosyasını (yoksa oluşturup) okur ve etkin yapar. @return hata mesajı ya da null */
	public static @Nullable String yukle() {
		return yukle(FabricLoader.getInstance().getConfigDir().resolve(DOSYA));
	}

	public static @Nullable String yukle(Path dosya) {
		try {
			if (Files.notExists(dosya)) {
				Files.createDirectories(dosya.getParent());
				try (Writer w = Files.newBufferedWriter(dosya, StandardCharsets.UTF_8)) {
					GSON.toJson(ornekConfig(), w);
				}
			}
			JsonObject config;
			try (Reader r = Files.newBufferedReader(dosya, StandardCharsets.UTF_8)) {
				JsonElement e = JsonParser.parseReader(r);
				config = e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
			}
			aktif = oku(varsayilanJson(), config);
			Sampiyonlar.LOGGER.info("[Vadi kalkanı] Ayarlar okundu: katmanlar {} (yazılmayan açık), ağ izinleri {} + {}", aktif.katmanlar,
					TEMEL_IZINLI, aktif.izinli);
			return null;
		} catch (IOException | RuntimeException e) {
			Sampiyonlar.LOGGER.error("config/{} okunamadı; Vadi kalkanı varsayılanlarla çalışıyor", DOSYA, e);
			aktif = oku(varsayilanJson(), null);
			return e.getMessage();
		}
	}

	/** Testler: ayarı doğrudan etkin yap (null = varsayılan). */
	public static void ayarla(@Nullable KalkanAyari a) {
		aktif = a != null ? a : oku(varsayilanJson(), null);
	}

	/**
	 * Varsayılan + config birleşimi. Config'te: {@code katmanlar} (ad → bool) varsayılanı ezer; {@code agIzinEki} (dizi) izin
	 * listesine eklenir; {@code tusIzinEki} (dizi) tuş izinlerine; {@code harita.baslangic/bitis} (dizi) kodlara eklenir; {@code sunucu} varsayılanın üstüne alan alan yazılır. Yanlış tipte alan
	 * atlanır (dosyanın geri kalanı yine okunur).
	 */
	public static KalkanAyari oku(JsonObject varsayilan, @Nullable JsonObject config) {
		Map<String, Boolean> katmanlar = new LinkedHashMap<>();
		List<String> izinli = new ArrayList<>(), tus = new ArrayList<>(), bas = new ArrayList<>(), bit = new ArrayList<>();
		katmanlariOku(nesne(varsayilan, "katmanlar"), katmanlar);
		diziOku(nesne(varsayilan, "ag").get("izinli"), izinli);
		diziOku(nesne(varsayilan, "tuslar").get("izinli"), tus);
		JsonObject harita = nesne(varsayilan, "harita");
		diziOku(harita.get("baslangic"), bas);
		diziOku(harita.get("bitis"), bit);
		JsonObject sunucu = nesne(varsayilan, "sunucu").deepCopy();
		if (config != null) {
			katmanlariOku(nesne(config, "katmanlar"), katmanlar);
			diziOku(config.get("agIzinEki"), izinli);
			diziOku(config.get("tusIzinEki"), tus);
			JsonObject h = nesne(config, "harita");
			diziOku(h.get("baslangic"), bas);
			diziOku(h.get("bitis"), bit);
			if (config.get("sunucu") instanceof JsonObject s) s.entrySet().forEach(g -> sunucu.add(g.getKey(), g.getValue().deepCopy())); // alan alan ezer
		}
		return new KalkanAyari(katmanlar, izinli, tus, bas, bit, sunucu);
	}

	private static JsonObject nesne(JsonObject o, @Nullable String ad) {
		if (ad == null) return o;
		return o.get(ad) instanceof JsonObject n ? n : new JsonObject();
	}

	private static void katmanlariOku(JsonObject o, Map<String, Boolean> hedef) {
		for (var g : o.entrySet()) {
			if (g.getKey().startsWith("_")) continue;
			JsonElement e = g.getValue();
			if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean()) hedef.put(g.getKey(), e.getAsBoolean());
		}
	}

	private static void diziOku(@Nullable JsonElement e, List<String> hedef) {
		if (!(e instanceof JsonArray d)) return;
		for (JsonElement x : d) {
			if (x.isJsonPrimitive() && x.getAsJsonPrimitive().isString()) {
				String s = x.getAsString().trim();
				if (!s.isEmpty() && !hedef.contains(s)) hedef.add(s);
			}
		}
	}

	static JsonObject varsayilanJson() {
		try (InputStream in = KalkanAyari.class.getResourceAsStream("/data/sampiyonlar/kalkan.json")) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (Exception e) {
			Sampiyonlar.LOGGER.error("kalkan.json okunamadı; Vadi kalkanı yalnız temel izinlerle çalışıyor", e);
			return new JsonObject();
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	/** İlk açılışta yazılan config: bütün katmanlar açık, ekler boş, her alanın yanında açıklama. */
	static JsonObject ornekConfig() {
		JsonObject o = new JsonObject();
		o.addProperty("_aciklama", ("Vadi kalkanı (" + Kimlik.modAdi() + "): maç kadrosundaki oyuncu seçimden maç sonuna kadar başka modların etkisinden")
				+ " olabildiğince korunur. Varsayılanlar modun içindeki data/sampiyonlar/kalkan.json'da; burada yazdığın değer onları ezer"
				+ " ya da onlara eklenir. Değişiklik sunucu yeniden açılınca geçerli olur. Bilinmeyen alanlar yok sayılır.");
		JsonObject k = new JsonObject();
		k.addProperty("_aciklama", "false = katman kapalı. ag: oyuncunun istemcisinden gelen başka mod paketleri maçta susar (sesli sohbet"
				+ " gibi izinliler hariç). tuslar: maçta başka modların tuşları susar (takla gibi istemcide çalışan hareketler; sesli"
				+ " sohbet gibi izinliler ve vanilya tuşları hariç). harita: Xaero gibi harita"
				+ " modlarına adil oyun (radar/mağara kapalı) kodu gider. esya: maçta eşyalar kasada, maç sonunda geri. ekYuvalar: Trinkets/"
				+ "Accessories yuvaları da kasaya. statlar: başka modların öznitelik değiştiricileri saklanıp kalkar, maçta eklenemez. etkiler:"
				+ " başka modların etkileri kalkar, maçta uygulanamaz. Yazılmayan katman açıktır.");
		k.addProperty(AG, true);
		k.addProperty(TUSLAR, true);
		k.addProperty(HARITA, true);
		k.addProperty(ESYA, true);
		k.addProperty(EK_YUVALAR, true);
		k.addProperty(STATLAR, true);
		k.addProperty(ETKILER, true);
		k.addProperty(BINME, true);
		k.addProperty(BLOK_ETKILESIMI, true);
		o.add("katmanlar", k);
		o.addProperty("_agIzinEki", "Maçta da geçmesine izin verilen ek ad alanları (paket kimliğinin ':' öncesi; sonu '*' = önek,"
				+ " ör. \"plasmo*\"). Hangi ad alanının susturulduğu maç sırasında konsola bir kez yazılır. Varsayılan liste kalkan.json'da"
				+ " (voicechat, emotecraft).");
		o.add("agIzinEki", new JsonArray());
		o.addProperty("_tusIzinEki", "Maçta tuşu yine çalışan ek modlar (yalnız istemcide çalışan, oyunu etkilemeyen: ör. \"iris\" gölgelendirici"
				+ " tuşları). Tuş atamasının kategorisinin ya da adının parçası olarak aranır (\"key.iris.reload\" → iris). agIzinEki'ndekiler"
				+ " ve vanilya tuşları zaten çalışır. Varsayılan liste kalkan.json → tuslar.");
		o.add("tusIzinEki", new JsonArray());
		JsonObject h = new JsonObject();
		h.addProperty("_aciklama", "Kalkan başlayınca (baslangic) ve bitince (bitis) bilgi satırına eklenen ek harita modu kodları (§ biçim"
				+ " kodları). Ör. Xaero minimapini maçta tümden gizlemek için baslangic'a \"§n§o§m§i§n§i§m§a§p\".");
		h.add("baslangic", new JsonArray());
		h.add("bitis", new JsonArray());
		o.add("harita", h);
		JsonObject sv = new JsonObject();
		sv.addProperty("_aciklama", "Kalkan altında da serbest olan mod ad alanları (öznitelik değiştiricisi ve etki; ör. \"origins\")."
				+ " Varsayılan liste ve maçta silinmeyen vanilya etkileri kalkan.json → sunucu'da; burada yazılan alan onu ezer.");
		sv.add("izinliAdAlanlari", new JsonArray());
		o.add("sunucu", sv);
		return o;
	}

	// Testler ayarı doğrudan değiştirir (ayarla): her testten önce varsayılana (dünya açılınca config yeniden okunur)
	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("KalkanAyari.aktif", () -> ayarla(null)); }
}

package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * LoL değerleri ({@code data/sampiyonlar/lol_degerleri.json}): şampiyon temel istatistikleri, seviye büyümesi ve
 * yetenek sayıları. Hem sunucu hem istemci okur (aynı jar). Yeni yamada sadece JSON güncellenir.
 * Depoda parça parça durur ({@code src/main/veri/lol/}: {@code kok.json}, {@code <bolum>.json},
 * {@code sampiyonlar/<id>.json}, {@code ekonomi/esyalar.json}); derleme ({@code veriBirlestir}) bu tek dosyayı üretir.
 * Javadoc'lardaki "lol_degerleri.json → a.b" yolu parça dosyasıdır: {@code veri/lol/a/b.json} ya da {@code a.json} içinde b.
 */
public final class LolVeri {
	/** Kaynak türü. Enerji: sabit en fazla değer ve yenilenme,
	 * eşyalardan mana/mana yenilenmesi almaz; bedel {@code "mana"} anahtarıyla yazılır. Can: bedel candan
	 * ({@code "canBedeli"}/{@code "canBedeliOran"}, bkz. {@code champion/CanBedeli}), mana çubuğu yok. Her tür HUD'da
	 * hangi çubukla gösterileceğini bildirir ({@link KaynakCubugu}; çubuksuz türde şampiyonun pasif yükü çizilebilir). */
	public enum Kaynak {
		MANA(KaynakCubugu.Tur.MANA), YOK(KaynakCubugu.Tur.YOK), AKIS(KaynakCubugu.Tur.AKIS), ENERJI(KaynakCubugu.Tur.ENERJI),
		CAN(KaynakCubugu.Tur.YOK);

		/** HUD'daki çubuk türü. */
		public final KaynakCubugu.Tur cubuk;

		Kaynak(KaynakCubugu.Tur cubuk) {
			this.cubuk = cubuk;
		}

		/** Yetenekler bu kaynaktan bedel öder mi? */
		public boolean bedelli() {
			return this == MANA || this == ENERJI;
		}
	}

	private static final Map<String, Sampiyon> SAMPIYONLAR = new HashMap<>();
	private static int[] tpTablosu = new int[0];
	private static int seviyeTavani;
	private static double birimBlok = 56;
	private static JsonObject deneyim = new JsonObject();
	private static JsonObject minyonlar = new JsonObject();
	private static JsonObject yapilar = new JsonObject();
	private static JsonObject minimap = new JsonObject();
	private static JsonObject kukla = new JsonObject();
	private static JsonObject gorus = new JsonObject();
	private static JsonObject geriCagirma = new JsonObject();
	private static JsonObject ekonomi = new JsonObject();
	private static JsonObject orman = new JsonObject();
	private static JsonObject sihirdarBuyuleri = new JsonObject();
	private static JsonObject runler = new JsonObject();
	private static JsonObject epik = new JsonObject();
	private static JsonObject teslim = new JsonObject();
	private static JsonObject mac = new JsonObject();
	private static JsonObject animasyon = new JsonObject();
	private static JsonObject imza = new JsonObject();

	private LolVeri() {}

	public static void yukle() {
		try (InputStream in = LolVeri.class.getResourceAsStream("/data/sampiyonlar/lol_degerleri.json")) {
			if (in == null) throw new IllegalStateException("lol_degerleri.json bulunamadı");
			JsonObject kok = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			birimBlok = kok.get("birimBlok").getAsDouble();
			JsonArray tp = kok.getAsJsonArray("tpTablosu");
			tpTablosu = new int[tp.size()];
			for (int i = 0; i < tp.size(); i++) tpTablosu[i] = tp.get(i).getAsInt();
			seviyeTavani = kok.get("seviyeTavani").getAsInt();
			deneyim = kok.has("deneyim") ? kok.getAsJsonObject("deneyim") : new JsonObject();
			minyonlar = kok.has("minyonlar") ? kok.getAsJsonObject("minyonlar") : new JsonObject();
			yapilar = kok.has("yapilar") ? kok.getAsJsonObject("yapilar") : new JsonObject();
			minimap = kok.has("minimap") ? kok.getAsJsonObject("minimap") : new JsonObject();
			kukla = kok.has("kukla") ? kok.getAsJsonObject("kukla") : new JsonObject();
			gorus = kok.has("gorus") ? kok.getAsJsonObject("gorus") : new JsonObject();
			geriCagirma = kok.has("geriCagirma") ? kok.getAsJsonObject("geriCagirma") : new JsonObject();
			ekonomi = kok.has("ekonomi") ? kok.getAsJsonObject("ekonomi") : new JsonObject();
			orman = kok.has("orman") ? kok.getAsJsonObject("orman") : new JsonObject();
			sihirdarBuyuleri = kok.has("sihirdarBuyuleri") ? kok.getAsJsonObject("sihirdarBuyuleri") : new JsonObject();
			runler = kok.has("runler") ? kok.getAsJsonObject("runler") : new JsonObject();
			epik = kok.has("epik") ? kok.getAsJsonObject("epik") : new JsonObject();
			teslim = kok.has("teslim") ? kok.getAsJsonObject("teslim") : new JsonObject();
			mac = kok.has("mac") ? kok.getAsJsonObject("mac") : new JsonObject();
			animasyon = kok.has("animasyon") ? kok.getAsJsonObject("animasyon") : new JsonObject();
			imza = kok.has("imza") ? kok.getAsJsonObject("imza") : new JsonObject();
			SAMPIYONLAR.clear();
			for (Map.Entry<String, JsonElement> en : kok.getAsJsonObject("sampiyonlar").entrySet()) {
				SAMPIYONLAR.put(en.getKey(), new Sampiyon(en.getValue().getAsJsonObject()));
			}
		} catch (Exception e) {
			Sampiyonlar.LOGGER.error("LoL değerleri okunamadı", e);
		}
	}

	public static Sampiyon get(String id) {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return id == null ? null : SAMPIYONLAR.get(id);
	}

	/** LoL birimini bloğa çevirir (1 blok = 56 birim). */
	/** 1 blok kaç LoL birimi. */
	public static double birimBlok() {
		return birimBlok;
	}

	public static double blok(double birim) {
		return birim / birimBlok;
	}

	/** Olağan seviye sınırı (json {@code seviyeTavani}, LoL 18; Üst rol görevi {@code mac.rolGorevi.ust.seviyeTavani} ile 20). */
	public static int seviyeTavani() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return seviyeTavani;
	}

	/** {@code seviye}'den bir sonrakine geçmek için gereken TP (olağan seviye sınırında 0). */
	public static int sonrakiTp(int seviye) {
		return sonrakiTp(seviye, seviyeTavani());
	}

	/** {@code tavan} seviye sınırıyla bir sonraki seviye için gereken TP (Üst rol görevi tavanı 20). */
	public static int sonrakiTp(int seviye, int tavan) {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return seviye >= tavan || seviye < 1 || seviye - 1 >= tpTablosu.length ? 0 : tpTablosu[seviye - 1];
	}

	/** {@code deneyim} bloğundan sayı; iç içe değerler noktalı yolla ({@code "minyon.yakin"}). */
	public static double deneyim(String yol) {
		if (SAMPIYONLAR.isEmpty()) yukle();
		JsonObject o = deneyim;
		String[] parca = yol.split("\\.");
		for (int i = 0; i < parca.length - 1; i++) o = o.getAsJsonObject(parca[i]);
		return o.get(parca[parca.length - 1]).getAsDouble();
	}

	/** {@code deneyim} bloğundaki iki elemanlı dizinin {@code i}. elemanı (ör. sampiyonTek [sv1, sv18]). */
	public static double deneyimDizi(String ad, int i) {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return deneyim.getAsJsonArray(ad).get(i).getAsDouble();
	}

	/** {@code minyonlar} bloğu (dalga zamanlaması ve minyon türlerinin değerleri). */
	public static JsonObject minyonlar() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return minyonlar;
	}

	/** {@code mac} bloğu (asist penceresi, fıskiye, maç sonu bekleme). */
	public static JsonObject mac() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return mac;
	}

	/** {@code mac} bloğundan bir sayı. */
	public static double mac(String anahtar) {
		return mac().get(anahtar).getAsDouble();
	}

	/** {@code epik} bloğu (ejderha, Baron). */
	public static JsonObject epik() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return epik;
	}

	/** {@code sihirdarBuyuleri} bloğu (G/H büyüleri). */
	public static JsonObject sihirdarBuyuleri() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return sihirdarBuyuleri;
	}

	/** {@code runler} bloğu (rün ağaçları, rünler, stat parçaları, hazır sayfalar; stat/Runler). */
	public static JsonObject runler() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return runler;
	}

	/** {@code orman} bloğu (kamplar, canavarlar, güçlendirmeler). */
	public static JsonObject orman() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return orman;
	}

	/** {@code ekonomi} bloğu (altın kuralları ve eşyalar). */
	public static JsonObject ekonomi() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return ekonomi;
	}

	/** Bir eşyanın tanımı (yoksa null). */
	public static JsonObject esya(String id) {
		if (id == null || id.isEmpty()) return null;
		JsonObject e = ekonomi().getAsJsonObject("esyalar");
		return e != null && e.has(id) ? e.getAsJsonObject(id) : null;
	}

	/** {@code teslim} bloğu (teslim olma ve yeniden başlatma oylaması). */
	public static JsonObject teslim() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return teslim;
	}

	/** {@code animasyon} bloğu (3B model kliplerinin süreleri; istemcide {@code client/model/anim}). */
	public static JsonObject animasyon() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return animasyon;
	}

	/** {@code geriCagirma} bloğu (B, üsse dönüş). */
	public static JsonObject geriCagirma() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return geriCagirma;
	}

	/** {@code yapilar} bloğu (kuleler, inhibitör). */
	/** Minimap: görüş menzilleri. */
	/** Antrenman kuklası değerleri. */
	public static JsonObject kukla() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return kukla;
	}

	/**
	 * Haritanın imza mekaniklerinden birinin sayıları ({@code imza.<ad>}: "gozetleme", "hizYolu"; Ar-Ge 21 §14). Sette yoksa
	 * null: o mekanik kapalı (LoL kopyası).
	 */
	public static JsonObject imza(String ad) {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return imza.has(ad) ? imza.getAsJsonObject(ad) : null;
	}

	/** Savaş sisi aşama 3: totemler, çalılar, duvar. */
	public static JsonObject gorus() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return gorus;
	}

	/** {@code gorus} bloğundan bir sayı. */
	public static double gorus(String anahtar) {
		return gorus().get(anahtar).getAsDouble();
	}

	public static JsonObject minimap() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return minimap;
	}

	public static JsonObject yapilar() {
		if (SAMPIYONLAR.isEmpty()) yukle();
		return yapilar;
	}

	/** [[başlangıç sn, değer], ...] tablosundan {@code sn} anındaki değer (son geçilen satır). */
	public static double zamanTablosu(JsonArray tablo, double sn) {
		double deger = tablo.get(0).getAsJsonArray().get(1).getAsDouble();
		for (JsonElement e : tablo) {
			JsonArray satir = e.getAsJsonArray();
			if (sn >= satir.get(0).getAsDouble()) deger = satir.get(1).getAsDouble();
		}
		return deger;
	}

	/** LoL büyüme formülü: taban + artış × (sv-1) × (0.7025 + 0.0175 × (sv-1)). */
	public static double buyume(double taban, double artis, int seviye) {
		int n = seviye - 1;
		return taban + artis * n * (0.7025 + 0.0175 * n);
	}

	/** Seviye 1 → 18 arası doğrusal (pasif hasarları gibi "seviyeye göre X–Y" değerler). */
	/** LoL'ün stat büyüme eğrisiyle 1. seviyeden 18. seviyeye (Rüzgar Kılıcı kalkanı gibi "stat ilerlemesiyle" ölçeklenen değerler). */
	public static double buyumeArasi(double sv1, double sv18, int seviye) {
		return buyume(sv1, (sv18 - sv1) / 17.0, Math.max(1, Math.min(18, seviye)));
	}

	/**
	 * Kırılma noktalı seviye değeri: 1. seviyede {@code sv1}; her {@code [seviye, artış]} çifti o seviyeden (dahil) sonraki
	 * her seviye için artışı belirler (Kral Muhafızı'nın Azim'i: 2-6 +0.2, 7-13 +0.8, 14-18 +0.4 puan).
	 */
	public static double kirilmali(double sv1, JsonArray artislar, int seviye) {
		double v = sv1;
		for (int s = 2; s <= Math.max(1, Math.min(18, seviye)); s++) {
			double artis = 0;
			for (JsonElement e : artislar) if (s >= e.getAsJsonArray().get(0).getAsInt()) artis = e.getAsJsonArray().get(1).getAsDouble();
			v += artis;
		}
		return v;
	}

	public static double seviyeArasi(double sv1, double sv18, int seviye) {
		return sv1 + (sv18 - sv1) * (Math.max(1, Math.min(18, seviye)) - 1) / 17.0;
	}

	/** Bir şampiyonun LoL verisi. */
	public static final class Sampiyon {
		public final Kaynak kaynak;
		private final JsonObject j;
		/** 0-3 = Q W E R; dönüşümlü şampiyonda 4-6 = ikinci formun Q W E (Parti 21, {@code champion/Donusum}). */
		private final Yetenek[] yetenekler;
		public final Yetenek pasif;

		Sampiyon(JsonObject j) {
			this.j = j;
			this.kaynak = Kaynak.valueOf(j.get("kaynak").getAsString());
			JsonArray y = j.getAsJsonArray("yetenekler");
			this.yetenekler = new Yetenek[Math.max(4, y.size())];
			for (int i = 0; i < y.size(); i++) yetenekler[i] = new Yetenek(y.get(i).getAsJsonObject());
			this.pasif = new Yetenek(j.has("pasif") ? j.getAsJsonObject("pasif") : new JsonObject());
		}

		/** Seviyeye göre istatistik (can, canYenileme, mana, manaYenileme, zirh, buyuDirenci, saldiriGucu). */
		public double stat(String ad, int seviye) {
			JsonArray a = j.getAsJsonArray(ad);
			return buyume(a.get(0).getAsDouble(), a.get(1).getAsDouble(), seviye);
		}

		public double sayi(String ad) {
			return j.get(ad).getAsDouble();
		}

		/** Şampiyon kaydındaki iç nesne (ör. {@code "mcKlipSuresi"}); yoksa null. */
		public JsonObject nesne(String ad) {
			return j.has(ad) && j.get(ad).isJsonObject() ? j.getAsJsonObject(ad) : null;
		}

		/**
		 * LoL pozisyonları ({@code "roller"}: ust/orman/orta/alt/destek; ilki ana rol). Kaynak LoL wiki "List of
		 * champions/Position" (Riot'un atadığı pozisyonlar). Yoksa boş liste.
		 */
		public java.util.List<String> roller() {
			java.util.List<String> l = new java.util.ArrayList<>();
			if (j.has("roller") && j.get("roller").isJsonArray()) for (var e : j.getAsJsonArray("roller")) l.add(e.getAsString());
			return l;
		}

		/** Şampiyon kaydında bu anahtar var mı (isteğe bağlı alanlar: "kritikCarpani" gibi). */
		public boolean var(String ad) {
			return j.has(ad);
		}

		/** Şampiyon kaydındaki dizi (ör. {@code "ultiSeviyeleri"}). */
		public JsonArray dizi(String ad) {
			return j.getAsJsonArray(ad);
		}

		public Yetenek yetenek(int slot) {
			return yetenekler[slot];
		}

		/** Yetenek kaydı sayısı (4; dönüşümlüde 7). */
		public int yetenekSayisi() {
			return yetenekler.length;
		}

		/** Yakın dövüş mü (menzil ≤ 250 birim)? */
		public boolean yakin() {
			return sayi("menzil") <= 250;
		}
	}

	/** Bir yeteneğin sayıları: dizi ise dereceye göre, tek sayı ise her derecede aynı. */
	public static final class Yetenek {
		private final JsonObject j;

		Yetenek(JsonObject j) {
			this.j = j;
		}

		public boolean var(String anahtar) {
			return j.has(anahtar);
		}

		public boolean pasif() {
			return j.has("pasif") && j.get("pasif").getAsBoolean();
		}

		/** @param derece 1'den başlar; 0 ya da fazlası sınırlanır */
		public double d(String anahtar, int derece) {
			JsonElement e = j.get(anahtar);
			if (e == null) return 0;
			if (e.isJsonArray()) {
				JsonArray a = e.getAsJsonArray();
				int i = Math.max(0, Math.min(a.size() - 1, derece - 1));
				return a.get(i).getAsDouble();
			}
			return e.getAsDouble();
		}

		public double d(String anahtar) {
			return d(anahtar, 1);
		}

		/** Alt nesne (ör. bitki vuruş puanları); yoksa null. */
		public JsonObject nesne(String anahtar) {
			return j.has(anahtar) && j.get(anahtar).isJsonObject() ? j.getAsJsonObject(anahtar) : null;
		}

		/** Dizi değeri (ör. kırılma noktaları). */
		public JsonArray dizi(String anahtar) {
			return j.getAsJsonArray(anahtar);
		}

		/** Mesafe değeri, bloğa çevrilmiş. */
		public double blok(String anahtar, int derece) {
			return LolVeri.blok(d(anahtar, derece));
		}

		public double mana(int derece) {
			return d("mana", derece);
		}

		public double bekleme(int derece) {
			return d("bekleme", derece);
		}

		public int enFazlaDerece() {
			JsonElement e = j.get("bekleme");
			if (e != null && e.isJsonArray()) return e.getAsJsonArray().size();
			return j.has("yuzde") ? 5 : 5;
		}
	}
}

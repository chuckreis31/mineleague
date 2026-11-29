package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.Gson;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * İçerik setinin hazır haritasının tanımı (Ar-Ge 21 §3.2), salt okunur. Kaynak: setin
 * {@code data/sampiyonlar/vadi_haritasi/harita.json} dosyası ({@code icerik/<set>/main/resources}). Motor hiçbir harita ölçüsü
 * tutmaz: üsler, nexuslar, koridorlar, yapılar (menzil şeritleriyle), kamplar, çukurlar, türbeler, geçit kutuları, nexus
 * bariyerleri, bitki yerleri, yerleşim çerçevesi ve minimap buradan okunur. Bütün koordinatlar <b>yerel</b>dir (paketteki
 * hâli; dünyaya {@link VadiNoktalari} / yerleşim çevirir).
 * <p>
 * Setin hazır haritası yoksa (ör. {@code ozgun}, Iron Vale gelene kadar) {@link #var()} false döner ve bütün listeler boştur:
 * {@code /vadi kur onay} "hazır harita yok" der, haritaya bağlı kurallar (onarım, geçitler, nexus bariyeri...) işlemez.
 * Dosya jar'a derlemede girer.
 */
public final class HaritaTanimi {
	public static final String KLASOR = "/data/sampiyonlar/vadi_haritasi/";
	public static final String DOSYA = KLASOR + "harita.json";

	/** Bir nokta (üs, nexus, çukur, türbe): yerel konum ve bakış. */
	public static final class Nokta {
		public double x, y, z;
		public float yaw;
	}

	public static final class Kaynak {
		public String ad, adres;
	}

	public static final class Cerceve {
		public int[] min, max;
		public int zemin;
	}

	/** Minimap dokusu: kapsadığı yerel alan {x0, z0, x1, z1}, doku yolu ({@code sampiyonlar:} altında), dönüşüm adı. */
	public static final class MinimapTanimi {
		public double[] sinir;
		public String doku;
		/** "z_x": ekran x = dünya z, ekran y = 1 − dünya x (mavi sol altta). Başka dönüşüm henüz yok. */
		public String donusum;
	}

	public static final class Yapi {
		public String takim, koridor, tur;
		public double x, z;
		/** Haritaya özgü kule menzili (blok); yoksa LoL'ün 750'si. */
		public Double menzilBlok;
		/** Koridor şeridi {açı (derece), alt, üst (blok)}; bkz. {@link VadiNoktalari.YapiNoktasi#serit}. */
		public double[] serit;
	}

	public static final class Kamp {
		public String tur;
		public double x, z;
		public Double y;
	}

	public static final class Gecit {
		public String takim;
		public int[] min, max;
	}

	public static final class NexusBariyeri {
		public double x, z;
		public int zemin, tepe;
	}

	public static final class Patlangac {
		public int x, y, z;
		public boolean ic;
	}

	public static final class Bitkiler {
		public List<Patlangac> patlangac;
		/** Bal meyvesi öbeklerinin yüksekliği (nehir tabanı) ve nehir yarısı ("ust"/"alt") → [x, z] öbek merkezleri. */
		public int balY;
		public Map<String, List<double[]>> bal;
	}

	/**
	 * Haritadaki özellik yuvası (Ar-Ge 21 §10.4): {@code tur} "gozetleme" (x, z), "hizYolu" (koridor + nexustan {@code bas..son}
	 * blok arası, {@code genislik}), ya da işlevi henüz olmayan yuvalar (paraliKamp, sifaHavuzu, firlatici, isinlayici, ray).
	 */
	public static final class Yuva {
		public String tur, takim, koridor;
		public Double x, z, bas, son, genislik;
	}

	// json alanları (Gson doldurur)
	private String kimlik, paket, maske, yama;
	private Kaynak kaynak;
	private Cerceve cerceve;
	private MinimapTanimi minimap;
	private Map<String, Nokta> usler, nexuslar, cukurlar, turbeler;
	private Map<String, List<double[]>> koridorlar;
	private List<Yapi> yapilar;
	private List<Kamp> kamplar;
	private List<Gecit> gecitler;
	private List<NexusBariyeri> nexusBariyerleri;
	private List<Yuva> yuvalar;
	private Bitkiler bitkiler;
	/** Kule/inhibitör yerlerinde haritanın kendi blok yapısı (kaide) var mı; yoksa (gri kutu) yalnız varlıklar. Varsayılan evet. */
	private Boolean yapiBloklari;
	/** Yengeç yolunun çizgisi: nehir ("ust"/"alt") → [baş, son]. Yoksa (SR) çukur → iki çukurun ortası. */
	private Map<String, List<Nokta>> yengecYollari;
	/** Gerçek dünyaya kurulan Vadi'nin sınır halkasındaki kalıcı açıklıklar: yerel {x0, z0, x1, z1} (dahil). Yoksa açıklık yok. */
	private List<int[]> dogalGirisler;

	private transient boolean var;
	private transient BoundingBox cerceveKutusu;

	private static HaritaTanimi hazir;

	private HaritaTanimi() {}

	/** Setin hazır haritasının tanımı (yoksa boş tanım, {@link #var()} false). İlk çağrıda jar'dan okunur. */
	public static HaritaTanimi hazir() {
		if (hazir == null) hazir = oku();
		return hazir;
	}

	/** Setin hazır haritası var mı (tanım dosyası jar'da)? Paket dosyası ayrıca {@code VadiHaritasi.var()}. */
	public static boolean tanimli() {
		return hazir().var;
	}

	private static HaritaTanimi oku() {
		try (InputStream in = HaritaTanimi.class.getResourceAsStream(DOSYA)) {
			if (in != null) {
				HaritaTanimi t = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), HaritaTanimi.class);
				if (t != null && t.kimlik != null) {
					t.var = true;
					t.tamamla();
					return t;
				}
			}
		} catch (IOException | RuntimeException e) {
			Sampiyonlar.LOGGER.error("{} okunamadı; hazır harita yok sayılıyor", DOSYA, e);
		}
		HaritaTanimi bos = new HaritaTanimi();
		bos.tamamla();
		return bos;
	}

	/** Eksik isteğe bağlı alanları boş yapar, çerçeve kutusunu kurar. */
	private void tamamla() {
		if (usler == null) usler = Map.of();
		if (nexuslar == null) nexuslar = Map.of();
		if (cukurlar == null) cukurlar = Map.of();
		if (turbeler == null) turbeler = Map.of();
		if (koridorlar == null) koridorlar = Map.of();
		if (yapilar == null) yapilar = List.of();
		if (kamplar == null) kamplar = List.of();
		if (gecitler == null) gecitler = List.of();
		if (nexusBariyerleri == null) nexusBariyerleri = List.of();
		if (dogalGirisler == null) dogalGirisler = List.of();
		if (yuvalar == null) yuvalar = List.of();
		if (cerceve == null || cerceve.min == null || cerceve.max == null) {
			cerceveKutusu = new BoundingBox(0, 0, 0, 0, 0, 0);
		} else {
			cerceveKutusu = new BoundingBox(cerceve.min[0], cerceve.min[1], cerceve.min[2], cerceve.max[0], cerceve.max[1], cerceve.max[2]);
		}
		if (minimap != null && minimap.donusum != null && !"z_x".equals(minimap.donusum)) {
			Sampiyonlar.LOGGER.warn("harita.json: bilinmeyen minimap dönüşümü '{}', z_x kullanılıyor", minimap.donusum);
		}
	}

	public boolean var() {
		return var;
	}

	/** Haritanın kimliği ("sr"); dünyadaki {@code sampiyonlar_vadi.json → harita} ile karşılaştırılır. Tanım yoksa null. */
	public String kimlik() {
		return kimlik;
	}

	/** Paket dosyasının jar yolu ({@code /data/sampiyonlar/vadi_haritasi/sr.bin}); tanım yoksa null. */
	public String paketYolu() {
		return paket == null ? null : KLASOR + paket;
	}

	public String maskeYolu() {
		return maske == null ? null : KLASOR + maske;
	}

	/** Harita yamasının jar yolu (yoksa null). */
	public String yamaYolu() {
		return yama == null ? null : KLASOR + yama;
	}

	/** Haritanın yapımcısı/adı (atıf); yoksa null. */
	public String kaynakAdi() {
		return kaynak == null ? null : kaynak.ad;
	}

	public String kaynakAdres() {
		return kaynak == null ? null : kaynak.adres;
	}

	/** Yerleşim çerçevesi (gerçek dünyaya kurulan alanın yerel kutusu; eski {@code VadiYerlesimi.YEREL_ALAN}). */
	public BoundingBox cerceve() {
		return cerceveKutusu;
	}

	/** Paketin zemin yüksekliği (yerel y; eski {@code VadiYerlesimi.YEREL_ZEMIN}). */
	public int zemin() {
		return cerceve == null ? 0 : cerceve.zemin;
	}

	/** Minimap dokusunun kapsadığı yerel alan {x0, z0, x1, z1}; yoksa null. */
	public double[] minimapSiniri() {
		return minimap == null ? null : minimap.sinir;
	}

	/** Minimap dokusu ({@code sampiyonlar:} altında yol); yoksa null. */
	public String minimapDoku() {
		return minimap == null ? null : minimap.doku;
	}

	/** Takımın üssü ("mavi"/"kirmizi"); yoksa null. */
	public Nokta us(String takim) {
		return usler.get(takim);
	}

	public Nokta nexus(String takim) {
		return nexuslar.get(takim);
	}

	/** Çukur: "ejder", "baron", isteğe bağlı "gozcu"; yoksa null. */
	public Nokta cukur(String ad) {
		return cukurlar.get(ad);
	}

	/** Hız türbesi: "ejder" / "baron"; yoksa null. */
	public Nokta turbe(String ad) {
		return turbeler.get(ad);
	}

	/** Koridor ad → maviden kırmızıya [x, z] noktaları (değiştirilmemeli). */
	public Map<String, List<double[]>> koridorlar() {
		return Collections.unmodifiableMap(koridorlar);
	}

	public List<Yapi> yapilar() {
		return Collections.unmodifiableList(yapilar);
	}

	public List<Kamp> kamplar() {
		return Collections.unmodifiableList(kamplar);
	}

	public List<Gecit> gecitler() {
		return Collections.unmodifiableList(gecitler);
	}

	public List<NexusBariyeri> nexusBariyerleri() {
		return Collections.unmodifiableList(nexusBariyerleri);
	}

	/**
	 * Sınır halkasının doğal giriş dikdörtgenleri, yerel {x0, z0, x1, z1} (dahil); yoksa boş. Kural {@code VadiSiniri#girisSutunu}
	 * (eski motor sabiti {@code VadiSiniri.GIRIS_SUTUNLARI}: SR'nin ölçüsüydü, başka haritada anlamı yok).
	 */
	public List<int[]> dogalGirisler() {
		return Collections.unmodifiableList(dogalGirisler);
	}

	/** Bu türdeki özellik yuvaları (yerel; tanımda yoksa boş: özellik o haritada kapalı). */
	public List<Yuva> yuvalar(String tur) {
		List<Yuva> l = new ArrayList<>();
		for (Yuva y : yuvalar) if (tur.equals(y.tur)) l.add(y);
		return l;
	}

	/** Yengeç yolunun çizgisi (yerel; [baş, son]); tanımda yoksa null. */
	public List<Nokta> yengecYolu(String nehir) {
		return yengecYollari == null ? null : yengecYollari.get(nehir);
	}

	/** Kule/inhibitör yerlerinde haritanın blok yapısı var mı (SR evet; Iron Vale gri kutusu hayır: yalnız kule varlıkları). */
	public boolean yapiBloklari() {
		return yapiBloklari == null || yapiBloklari;
	}

	/** Bitki yerleri (isteğe bağlı; yoksa null: bitkiler kamplardan ve çukurlardan hesaplanır). */
	public Bitkiler bitkiler() {
		return bitkiler;
	}

	/** Koridor noktalarının kopyası (çağıran değiştirebilir). */
	public Map<String, List<double[]>> koridorKopyasi() {
		Map<String, List<double[]>> m = new LinkedHashMap<>();
		for (var e : koridorlar.entrySet()) {
			List<double[]> l = new ArrayList<>(e.getValue().size());
			for (double[] p : e.getValue()) l.add(p.clone());
			m.put(e.getKey(), l);
		}
		return m;
	}
}

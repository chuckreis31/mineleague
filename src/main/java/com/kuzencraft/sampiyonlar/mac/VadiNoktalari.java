package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlaniSunucu;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/**
 * Takım üslerinin (doğma noktası + fıskiye) konumları. Haritaya özel olduğu için dünya klasöründe
 * {@code sampiyonlar_vadi.json} dosyasında tutulur. {@code /vadi nokta ...} ile ayarlanır.
 * <p>
 * <b>Yerel / dünya (Ar-Ge 13 §1):</b> alanlar ({@link #mavi}, {@link #yapilar}, {@link #kamplar}...) ve hazır haritanın
 * tanımı ({@link HaritaTanimi}, {@link #vadiHaritasi()}) <b>yereldir</b> (haritanın Vadi boyutundaki koordinatı). Konum veren
 * erişiciler ({@link #us}, {@link #nexus}, {@link #yapilar()}, {@link #kamplar()}, {@link #koridor}, çukurlar ve türbeler)
 * etkin yerleşimin ({@link #yerlesim()}) kökeniyle <b>dünyaya</b> çevrilmiş kopya döndürür. Ayrı boyut kurulumunda köken 0:
 * aynı nesneler döner, davranış eskisiyle bit bit aynı. Dünyadaki bir konumu alana yazmadan önce {@link #yerele} /
 * {@code yerlesim().yerele(...)}.
 */
public final class VadiNoktalari {
	/** Bir üs: konum ve doğunca bakılan yön. */
	public static final class Us {
		public double x, y, z;
		public float yaw;

		public Us() {}

		public Us(double x, double y, double z, float yaw) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.yaw = yaw;
		}

		public Vec3 konum() {
			return new Vec3(x, y, z);
		}
	}

	public Us mavi;
	public Us kirmizi;
	/** Nexus konumları (yoksa üsten karşı üsse doğru 12 blok ileride). */
	public Us maviNexus;
	public Us kirmiziNexus;
	/** Haritayı mod kurduysa üreticinin kimliği ({@link VadiUretici#KIMLIK}); indirilen/elle kurulan haritada null. */
	public String uretici;
	/**
	 * Kurulu hazır haritanın kimliği ({@link HaritaTanimi#kimlik()}, ör. "sr"; Ar-Ge 21 §3.2). {@link #vadiMi()} bunu setin
	 * hazır haritasıyla karşılaştırır. Eski json'larda yok (null): o zaman üsler setin hazır haritasının üsleriyle
	 * karşılaştırılır (eski dünyalar bozulmasın).
	 */
	public String harita;
	/**
	 * Haritanın kurulu olduğu boyut ({@code /vadi kur}: {@link VadiBoyutu#ANAHTAR}). null = ana dünya (indirilen
	 * {@code haritalar/sr} ya da eski sürümlerde ana dünyaya kurulmuş harita). Maç sistemi her şeyi {@link #seviye} üzerinde yapar.
	 */
	public String boyut;
	/**
	 * Yerleşimin kökeni: yerel (0,0,0)'ın dünyadaki yeri ({@link VadiYerlesimi}). Eski json'larda yok = 0 (ayrı boyut ve elle
	 * işaretlenmiş eski haritalar). {@link #yerlesimAyarla} yazar.
	 */
	public int kx, ky, kz;
	/**
	 * Vadi gerçek dünyaya yerleştirildi mi (Ar-Ge 13): öyleyse {@link #boyut} + köken bir alan kutusu tanımlar
	 * ({@link VadiAlani}). false: ayrı Vadi boyutu (boyutun tamamı alan) ya da eski elle işaretli harita (alan yok).
	 */
	public boolean yerlestirildi;
	/**
	 * Koridorlar: ad (ust, orta, alt) → maviden kırmızıya [x, z] yol noktaları (ilk ve son nokta nexuslar).
	 * Yoksa: ölçülmüş vadi haritasıysa onun koridorları, değilse nexuslar arasında genel bir L/düz düzen.
	 */
	public Map<String, List<double[]>> koridorlar;

	public static final String[] KORIDOR_ADLARI = {"ust", "orta", "alt"};

	/** Haritadaki bir yapı (kule ya da inhibitör). tur: dis, ic, inhibKule, inhibitor, nexusKule (koridoru yok). */
	public static final class YapiNoktasi {
		public String takim, koridor, tur;
		public double x, z;
		/** Haritaya özgü kule menzili (LoL birimi); yoksa json'daki 750. */
		public Double menzil;
		/**
		 * Koridor şeridi {doğrultu açısı (derece), alt, üst (blok)}: haritaya özgü menzil yalnız bu bandın içinde, dışında
		 * LoL'ün 750'si ({@link Kule#menzilSiniri}). Yoksa menzil düz daire.
		 */
		public double[] serit;

		public YapiNoktasi() {}

		public YapiNoktasi(String takim, String koridor, String tur, double x, double z) {
			this.takim = takim;
			this.koridor = koridor;
			this.tur = tur;
			this.x = x;
			this.z = z;
		}
	}

	/**
	 * Ejderha, Baron (Kolos) ve Gözcü çukurlarının merkezi (zemin yüksekliğiyle). Yoksa: setin hazır haritasıysa tanımdaki
	 * çukurlar ({@link HaritaTanimi#cukur}). Gözcü çukuru yoksa Baron çukuru (SR'de ortak çukur; eski dünyalar).
	 */
	public Us ejderCukuru, baronCukuru, gozcuCukuru;

	public Us ejderCukuru() {
		if (ejderCukuru != null) return dunyaya(ejderCukuru);
		return tanimNoktasi(tanim().cukur("ejder"));
	}

	public Us baronCukuru() {
		if (baronCukuru != null) return dunyaya(baronCukuru);
		return tanimNoktasi(tanim().cukur("baron"));
	}

	/** Gözcü ve Larvaların çukuru: ayrı ölçülmediyse Baron çukuru (SR ve eski dünyalar bugünkü gibi). */
	public Us gozcuCukuru() {
		if (gozcuCukuru != null) return dunyaya(gozcuCukuru);
		Us t = tanimNoktasi(tanim().cukur("gozcu"));
		return t != null ? t : baronCukuru();
	}

	/** Hazır haritaysa tanımdaki yerel noktanın dünya kopyası, değilse null. */
	private Us tanimNoktasi(HaritaTanimi.Nokta p) {
		return p != null && hazirHarita() ? dunyaya(us(p)) : null;
	}

	private static Us us(HaritaTanimi.Nokta p) {
		return new Us(p.x, p.y, p.z, p.yaw);
	}

	/**
	 * Nehir yengecinin hız türbesi: kesildiği nehir tarafında, çukurun önünde (nehirde). Yoksa: vadi haritasıysa ölçülmüş yer,
	 * o da yoksa {@link Yengecler} çukur→orta çizgisinden hesaplar (üretilen harita, düz test dünyası).
	 */
	public Us ejderTurbesi, baronTurbesi;

	public Us ejderTurbesi() {
		if (ejderTurbesi != null) return dunyaya(ejderTurbesi);
		return tanimNoktasi(tanim().turbe("ejder"));
	}

	public Us baronTurbesi() {
		if (baronTurbesi != null) return dunyaya(baronTurbesi);
		return tanimNoktasi(tanim().turbe("baron"));
	}

	/**
	 * Yengeç yolunun çizgisi (dünya; [baş, son]): {@link Yengecler} halkayı bu çizginin üstüne kurar. Tanımda yoksa null (SR,
	 * üretilen harita): çukur → iki çukurun ortası. Iron Vale'de nehirde üç çukur var; çizgi Gözcü çukurunun dışında kalır.
	 */
	public Us[] yengecYolu(String nehir) {
		var l = tanim().yengecYolu(nehir);
		if (l == null || l.size() < 2 || !hazirHarita()) return null;
		return new Us[] {dunyaya(us(l.get(0))), dunyaya(us(l.get(1)))};
	}

	/** Orman kampı: tür (json orman.kamplar anahtarı) ve merkez. */
	public static final class KampNoktasi {
		public String tur;
		public double x, z;
		/** Elle yerleştirilen kampta oyuncunun durduğu yükseklik (yoksa yükseklik haritasından bulunur). */
		public Double y;

		public KampNoktasi() {}

		public KampNoktasi(String tur, double x, double z) {
			this.tur = tur;
			this.x = x;
			this.z = z;
		}

		public KampNoktasi(String tur, double x, double y, double z) {
			this(tur, x, z);
			this.y = y;
		}
	}

	/** Orman kampları. Yoksa: vadi haritasıysa ölçülmüş kamplar, değilse orman yok. */
	public List<KampNoktasi> kamplar;

	/** Orman kampları (dünya koordinatı; köken 0'da alandaki liste olduğu gibi). */
	public List<KampNoktasi> kamplar() {
		List<KampNoktasi> l = kamplar != null ? kamplar : hazirHarita() ? vadiKamplari(tanim()) : List.of();
		if (kokenSifir()) return l;
		List<KampNoktasi> d = new ArrayList<>(l.size());
		for (KampNoktasi k : l) {
			KampNoktasi c = new KampNoktasi(k.tur, k.x + kx, k.z + kz);
			if (k.y != null) c.y = k.y + ky;
			d.add(c);
		}
		return d;
	}

	/** Setin hazır haritasının orman kampları ({@link HaritaTanimi#kamplar}; her çağrıda yeni nesneler). */
	static List<KampNoktasi> vadiKamplari(HaritaTanimi harita) {
		List<KampNoktasi> l = new ArrayList<>();
		for (HaritaTanimi.Kamp k : harita.kamplar()) {
			KampNoktasi c = new KampNoktasi(k.tur, k.x, k.z);
			c.y = k.y;
			l.add(c);
		}
		return List.copyOf(l);
	}

	/** Kuleler ve inhibitörler. Yoksa: vadi haritasıysa ölçülmüş yapılar, değilse hiç yapı yok (sadece nexus). */
	public List<YapiNoktasi> yapilar;

	/** Kuleler ve inhibitörler (dünya koordinatı; dönüşsüz yerleşimde menzil şeridinin açısı aynı). */
	public List<YapiNoktasi> yapilar() {
		List<YapiNoktasi> l = yapilar != null ? yapilar : hazirHarita() ? vadiYapilari(tanim()) : List.of();
		if (kokenSifir()) return l;
		List<YapiNoktasi> d = new ArrayList<>(l.size());
		for (YapiNoktasi y : l) {
			YapiNoktasi c = new YapiNoktasi(y.takim, y.koridor, y.tur, y.x + kx, y.z + kz);
			c.menzil = y.menzil;
			c.serit = y.serit;
			d.add(c);
		}
		return d;
	}

	/**
	 * Setin hazır haritasındaki yapılar ({@link HaritaTanimi#yapilar}; her çağrıda yeni nesneler). Haritaya özgü menzil json'da
	 * blok cinsinden ({@code menzilBlok}), burada LoL birimine çevrilir.
	 */
	static List<YapiNoktasi> vadiYapilari(HaritaTanimi harita) {
		List<YapiNoktasi> l = new ArrayList<>();
		for (HaritaTanimi.Yapi y : harita.yapilar()) {
			YapiNoktasi a = new YapiNoktasi(y.takim, y.koridor, y.tur, y.x, y.z);
			if (y.menzilBlok != null) a.menzil = y.menzilBlok / com.kuzencraft.sampiyonlar.stat.LolVeri.blok(1);
			a.serit = y.serit;
			l.add(a);
		}
		return l;
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static VadiNoktalari aktif;
	/**
	 * Gözetleme noktaları ({@link Gozetleme}), yerel; y = yaklaşık zemin (gerçeği maç başında aranır). Dünya dosyasında
	 * yoksa hazır haritanın "gozetleme" yuvaları (y = yakın çukurun, o da yoksa zeminin yüksekliği); o da yoksa boş: özellik kapalı.
	 */
	public List<Us> gozetleme;

	public List<Us> gozetlemeler() {
		List<Us> l = new ArrayList<>();
		if (gozetleme != null) {
			for (Us u : gozetleme) l.add(dunyaya(u));
		} else if (hazirHarita()) {
			HaritaTanimi t = tanim();
			for (HaritaTanimi.Yuva y : t.yuvalar("gozetleme")) {
				if (y.x == null || y.z == null) continue;
				double yy = t.zemin();
				double enD = Double.MAX_VALUE;
				for (String ad : new String[] {"ejder", "baron", "gozcu"}) {
					HaritaTanimi.Nokta c = t.cukur(ad);
					if (c == null) continue;
					double d = (c.x - y.x) * (c.x - y.x) + (c.z - y.z) * (c.z - y.z);
					if (d < enD) {
						enD = d;
						yy = c.y;
					}
				}
				l.add(dunyaya(new Us(y.x, yy, y.z, 0)));
			}
		}
		return l;
	}

	/** Hazır haritanın bir özellik yuvası, dünyada ({@link #yuvaNoktalari}). */
	public record YuvaNoktasi(String takim, int no, Us us) {}

	/**
	 * Hazır haritanın bu türdeki yuvaları dünyada (y = tanımın zemini; gerçek zemini kullanan arar). Dünya dosyasında karşılığı
	 * yok; hazır harita değilse boş (özellik kapalı). ARAM sağlık paketi ve üs kapısı kullanır.
	 */
	public List<YuvaNoktasi> yuvaNoktalari(String tur) {
		List<YuvaNoktasi> l = new ArrayList<>();
		if (!hazirHarita()) return l;
		HaritaTanimi t = tanim();
		for (HaritaTanimi.Yuva y : t.yuvalar(tur)) {
			if (y.x == null || y.z == null) continue;
			l.add(new YuvaNoktasi(y.takim, y.no == null ? 0 : y.no, dunyaya(new Us(y.x, t.zemin(), y.z, 0))));
		}
		return l;
	}

	/** Hız yolu şeridi ({@link HizYolu}): koridorun iki ucunda, nexustan {@code bas..son} blok arası, {@code genislik} blok. */
	public static final class Serit {
		public String koridor;
		public double bas, son, genislik;

		public Serit() {}

		public Serit(String koridor, double bas, double son, double genislik) {
			this.koridor = koridor;
			this.bas = bas;
			this.son = son;
			this.genislik = genislik;
		}
	}

	/** Hız yolu şeritleri. Dünya dosyasında yoksa hazır haritanın "hizYolu" yuvaları; o da yoksa boş: özellik kapalı. */
	public List<Serit> hizYolu;

	public List<Serit> hizYollari() {
		if (hizYolu != null) return hizYolu;
		List<Serit> l = new ArrayList<>();
		if (hazirHarita()) {
			for (HaritaTanimi.Yuva y : tanim().yuvalar("hizYolu")) {
				if (y.koridor != null && y.bas != null && y.son != null && y.genislik != null) l.add(new Serit(y.koridor, y.bas, y.son, y.genislik));
			}
		}
		return l;
	}

	private static Path aktifDosya;

	/**
	 * Setin hazır haritasının üsleri ve nexusları ({@link HaritaTanimi}), {@link #harita} kimliğiyle. Koridorlar, yapılar ve
	 * kamplar kaydedilmez: erişiciler her zaman tanımdan okur. Setin hazır haritası yoksa {@link IllegalStateException}
	 * (çağıran önce {@link HaritaTanimi#tanimli()}).
	 */
	public static VadiNoktalari vadiHaritasi() {
		return vadiHaritasi(HaritaTanimi.hazir());
	}

	/** {@link #vadiHaritasi()}, verilen haritanın tanımından (seçili harita değil). */
	public static VadiNoktalari vadiHaritasi(HaritaTanimi t) {
		if (!t.var()) throw new IllegalStateException("bu içerik setinin hazır haritası yok");
		VadiNoktalari n = new VadiNoktalari();
		n.harita = t.kimlik();
		n.mavi = us(t.us(com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI));
		n.kirmizi = us(t.us(com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI));
		n.maviNexus = us(t.nexus(com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI));
		n.kirmiziNexus = us(t.nexus(com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI));
		return n;
	}

	/**
	 * Bu koridor haritada var mı? Hazır haritanın tanımı koridorları sayıyorsa yalnız onlar (ARAM: yalnız "orta", Ar-Ge 26);
	 * kayıtta elle yazılmış koridor ve tanımsız (üretilen) haritada hepsi var. {@link #koridor} yoksa da genel düzeni uydurur:
	 * minyon doğuşu bunu sorar.
	 */
	public boolean koridorVar(String ad) {
		if (koridorlar != null && koridorlar.containsKey(ad)) return true;
		if (!hazirHarita()) return true;
		Map<String, List<double[]>> t = tanim().koridorlar();
		return t.isEmpty() || t.containsKey(ad);
	}

	/** Bir koridorun maviden kırmızıya yol noktaları (dünya x, z; y = NaN, arazi yüksekliği yürürken bulunur). */
	public List<Vec3> koridor(String ad) {
		List<Vec3> l = koridorYerel(ad);
		if (kokenSifir()) return l;
		List<Vec3> d = new ArrayList<>(l.size());
		for (Vec3 p : l) d.add(new Vec3(p.x + kx, Double.NaN, p.z + kz));
		return d;
	}

	/** {@link #koridor}, yerel koordinatta. */
	public List<Vec3> koridorYerel(String ad) {
		List<double[]> ham = koridorlar != null ? koridorlar.get(ad) : null;
		if (ham == null && hazirHarita()) ham = tanim().koridorlar().get(ad);
		List<Vec3> l = new ArrayList<>();
		if (ham != null) {
			for (double[] p : ham) l.add(new Vec3(p[0], Double.NaN, p[1]));
			return l;
		}
		// Genel düzen: orta düz çizgi, üst/alt nexusların köşesinden L (vadi haritasının yönünde)
		Us a = nexusYerel(com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI), b = nexusYerel(com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI);
		Vec3 m = new Vec3(a.x, Double.NaN, a.z), k = new Vec3(b.x, Double.NaN, b.z);
		Vec3 kose = switch (ad) {
			case "ust" -> new Vec3(a.x, Double.NaN, b.z);
			case "alt" -> new Vec3(b.x, Double.NaN, a.z);
			default -> null;
		};
		int parca = 6;
		List<Vec3> duraklar = kose == null ? List.of(m, k) : List.of(m, kose, k);
		l.add(m);
		for (int i = 0; i + 1 < duraklar.size(); i++) {
			Vec3 s = duraklar.get(i), e = duraklar.get(i + 1);
			for (int j = 1; j <= parca; j++) {
				double t = (double) j / parca;
				l.add(new Vec3(s.x + (e.x - s.x) * t, Double.NaN, s.z + (e.z - s.z) * t));
			}
		}
		return l;
	}

	/**
	 * Bu dünya setin hazır haritası mı (minimap dokusu, onarım, ulti sınırı bu haritanın tanımına göre)? Üreticinin kurduğu
	 * harita değil ve {@link #hazirHarita()}.
	 */
	public boolean vadiMi() {
		return uretici == null && hazirHarita();
	}

	/**
	 * Bu kaydın haritasının tanımı: {@link #harita} kimliğiyle ({@link HaritaTanimi#al}); kimlik yazılmamış eski json'da
	 * varsayılan harita (Ar-Ge 26 §2: kayıt kendi haritasını bilir, seçili haritaya bakmaz).
	 */
	public HaritaTanimi tanim() {
		return harita == null ? HaritaTanimi.varsayilan() : HaritaTanimi.al(harita);
	}

	/**
	 * Haritanın noktaları bir hazır haritadan mı gelir: {@link #harita} kimliğinin tanımı jar'da var; kimlik yazılmamış eski
	 * json'da üsler varsayılan haritanın üslerine 3 bloktan yakın. Tanım yoksa hayır.
	 */
	public boolean hazirHarita() {
		HaritaTanimi t = tanim();
		if (!t.var()) return false;
		if (harita != null) return true;
		HaritaTanimi.Nokta m = t.us(com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI), k = t.us(com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI);
		return mavi != null && kirmizi != null && m != null && k != null && Math.abs(mavi.x - m.x) < 3 && Math.abs(mavi.z - m.z) < 3
				&& Math.abs(kirmizi.x - k.x) < 3 && Math.abs(kirmizi.z - k.z) < 3;
	}

	public static ServerLevel seviye(MinecraftServer server) {
		String b = get(server).boyut;
		if (b == null) return server.overworld();
		net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(b);
		ServerLevel l = id == null ? null
				: server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, id));
		if (l != null) return l;
		if (!boyutUyarisi) {
			boyutUyarisi = true;
			Sampiyonlar.LOGGER.warn("sampiyonlar_vadi.json boyutu '{}' yok; ana dünya kullanılıyor", b);
		}
		return server.overworld();
	}

	private static boolean boyutUyarisi;

	/**
	 * Haritanın dünya klasöründeki kurulum kaydı: varsayılan harita (SR) {@code sampiyonlar_vadi.json} (eski dünyalarla aynı),
	 * ek harita {@code sampiyonlar_vadi_<kimlik>.json} (Ar-Ge 26 §2).
	 */
	public static String dosyaAdi(HaritaTanimi t) {
		return t == HaritaTanimi.varsayilan() || t.kimlik() == null ? "sampiyonlar_vadi.json" : "sampiyonlar_vadi_" + t.kimlik() + ".json";
	}

	/** Seçili haritanın ({@link HaritaSecimi}) kurulum kaydı. */
	public static VadiNoktalari get(MinecraftServer server) {
		HaritaSecimi.yukle(server);
		Path dosya = server.getWorldPath(LevelResource.ROOT).resolve(dosyaAdi(HaritaTanimi.hazir()));
		if (aktif == null || !dosya.equals(aktifDosya)) {
			aktifDosya = dosya;
			aktif = oku(dosya);
			VadiAlani.sunucuAyarla(server, alanKaydi(server, aktif).alanYerlesimi());
		}
		return aktif;
	}

	private static VadiNoktalari oku(Path dosya) {
		VadiNoktalari n = new VadiNoktalari();
		if (Files.exists(dosya)) {
			try (Reader r = Files.newBufferedReader(dosya, StandardCharsets.UTF_8)) {
				VadiNoktalari okunan = GSON.fromJson(r, VadiNoktalari.class);
				if (okunan != null) n = okunan;
				// Hazır haritada eski sürümün kaydettiği koridorlar (üst/alt adları ters) yerine koddaki ölçüm
				if (n.uretici == null && n.hazirHarita()) n.koridorlar = null;
			} catch (IOException | RuntimeException e) {
				Sampiyonlar.LOGGER.error("{} okunamadı", dosya.getFileName(), e);
			}
		}
		return n;
	}

	/**
	 * Vadi alanını ({@link VadiAlani}) tanımlayan kayıt: gerçek dünyaya yerleştirilmiş harita (bir anda tek yerleşim:
	 * {@code Yerlesim}; önce seçili harita, sonra öbürleri; seçim değişse de alanı korunur); yoksa seçili haritanın kaydı
	 * (ayrı boyut: boyutun tamamı Vadi).
	 */
	private static VadiNoktalari alanKaydi(MinecraftServer server, VadiNoktalari secili) {
		if (secili.yerlestirildi) return secili;
		Path kok = server.getWorldPath(LevelResource.ROOT);
		for (String k : HaritaTanimi.kimlikler()) {
			HaritaTanimi t = HaritaTanimi.al(k);
			if (t == HaritaTanimi.hazir() || !Files.exists(kok.resolve(dosyaAdi(t)))) continue;
			VadiNoktalari o = oku(kok.resolve(dosyaAdi(t)));
			if (o.yerlestirildi) return o;
		}
		return secili;
	}

	/** Sunucunun Vadi alanını tanımlayan yerleşim ({@link VadiAlani}; bkz. {@link #alanKaydi}). */
	public static VadiYerlesimi alanYerlesimi(MinecraftServer server) {
		return alanKaydi(server, get(server)).alanYerlesimi();
	}

	/** Seçili haritanın kurulum kaydını yazar. */
	public static void kaydet(MinecraftServer server, VadiNoktalari n) {
		HaritaSecimi.yukle(server);
		aktif = n;
		aktifDosya = server.getWorldPath(LevelResource.ROOT).resolve(dosyaAdi(HaritaTanimi.hazir()));
		try (Writer w = Files.newBufferedWriter(aktifDosya, StandardCharsets.UTF_8)) {
			GSON.toJson(n, w);
		} catch (IOException e) {
			Sampiyonlar.LOGGER.error("{} yazılamadı", aktifDosya.getFileName(), e);
		}
		VadiAlani.sunucuAyarla(server, alanKaydi(server, n).alanYerlesimi());
		VadiAlaniSunucu.degisti(server);
	}

	// --- Yerleşim (Ar-Ge 13) ---------------------------------------------------------------------------------------------

	/** Haritanın dünyadaki yeri: {@link #boyut} (null = ana dünya) ve köken. Hiç yerleştirilmemiş haritada köken 0. */
	public VadiYerlesimi yerlesim() {
		return new VadiYerlesimi(boyut == null ? Level.OVERWORLD.identifier().toString() : boyut, kx, ky, kz, harita);
	}

	/**
	 * Vadi alanını tanımlayan yerleşim: ayrı Vadi boyutu (boyutun tamamı) ya da gerçek dünyaya yerleştirilmiş harita (alan
	 * kutusu). Eski, elle ana dünyaya işaretlenmiş haritada null: alan yok, eskisi gibi hiçbir alan kuralı işlemez.
	 */
	public VadiYerlesimi alanYerlesimi() {
		if (yerlestirildi) return yerlesim();
		return VadiYerlesimi.AYRI_BOYUT.dunya().equals(boyut) ? yerlesim() : null;
	}

	/**
	 * Haritayı bu yerleşime bağlar (inşacı): boyut + köken yazılır; ayrı boyut değilse {@link #yerlestirildi}. Kaydetmek
	 * çağıranın işi ({@link #kaydet}; kaydet {@link VadiAlani}'yi ve istemcilerin alan paketini de günceller).
	 */
	public void yerlesimAyarla(VadiYerlesimi y) {
		boyut = y.dunya();
		kx = y.kx();
		ky = y.ky();
		kz = y.kz();
		yerlestirildi = !y.ayriBoyut();
	}

	/** Köken 0 mı (ayrı boyut, eski haritalar): erişiciler yerel nesneleri olduğu gibi döndürür. */
	private boolean kokenSifir() {
		return kx == 0 && ky == 0 && kz == 0;
	}

	/** Yerel nokta → dünya (köken 0'da aynı nesne). */
	public Us dunyaya(Us u) {
		if (u == null || kokenSifir()) return u;
		return new Us(u.x + kx, u.y + ky, u.z + kz, u.yaw);
	}

	/** Dünyadaki nokta → yerel, alana yazmadan önce ({@code /vadi nokta}; köken 0'da aynı nesne). */
	public Us yerele(Us u) {
		if (u == null || kokenSifir()) return u;
		return new Us(u.x - kx, u.y - ky, u.z - kz, u.yaw);
	}

	public boolean hazir() {
		return mavi != null && kirmizi != null;
	}

	/** Takımın üssü (dünya koordinatı). */
	public Us us(String takim) {
		return dunyaya(com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI.equals(takim) ? mavi : kirmizi);
	}

	/** Takımın nexusu (dünya koordinatı). */
	public Us nexus(String takim) {
		return dunyaya(nexusYerel(takim));
	}

	/** Takımın nexusu, yerel (ayarlı değilse üsten karşı üsse 12 blok). */
	public Us nexusYerel(String takim) {
		boolean m = com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI.equals(takim);
		Us n = m ? maviNexus : kirmiziNexus;
		if (n != null) return n;
		Us kendi = m ? mavi : kirmizi, karsi = m ? kirmizi : mavi;
		Vec3 yon = karsi.konum().subtract(kendi.konum());
		yon = new Vec3(yon.x, 0, yon.z).normalize().scale(12);
		return new Us(kendi.x + yon.x, kendi.y, kendi.z + yon.z, kendi.yaw);
	}

	/**
	 * Yükseklik haritası, parçayı gerekirse yükleyerek. {@code Level.getHeight} yüklü olmayan parçada dünya tabanını döndürür;
	 * maç başında uzak kuleler, kamplar ve çukurlar bu yüzden yerin altına (Vadi boyutunda y=0) yerleşiyordu (0.34.1).
	 */
	public static int yukseklik(ServerLevel level, net.minecraft.world.level.levelgen.Heightmap.Types tur, int x, int z) {
		level.getChunk(x >> 4, z >> 4);
		return level.getHeight(tur, x, z);
	}

	/** Verilen noktadan yukarı doğru ilk güvenli duruş yüksekliği (ayak altı dolu, iki blok boş). */
	public static double guvenliY(ServerLevel level, double x, double y, double z) {
		BlockPos.MutableBlockPos p = BlockPos.containing(x, y, z).mutable();
		for (int i = 0; i < 40; i++) {
			boolean bos = level.getBlockState(p).getCollisionShape(level, p).isEmpty()
					&& level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty();
			BlockPos alt = p.below();
			boolean zemin = !level.getBlockState(alt).getCollisionShape(level, alt).isEmpty();
			if (bos && zemin) return p.getY();
			p.move(0, 1, 0);
		}
		return y;
	}

	/**
	 * Oyuncunun konacağı güvenli yükseklik (21 Kasım geri bildirimi G3-8, "spawn olduğumuzda yerin içine girdik"): verilen
	 * yükseklikte ya da yukarı doğru ilk {@code y} ki oyuncunun <b>bütün kutusu</b> (0,6 × 1,8; iki sütuna taşsa da) hiçbir
	 * blokla çakışmaz ve kutunun bir blok altında basılacak bir şey var. {@link #guvenliY} yalnız merkezdeki sütuna bakar:
	 * blok sınırındaki noktada komşu sütundaki duvar/basamak/halı kutuya girebiliyordu. Bulunamazsa {@code y} (havadaysa düşer).
	 * Doğma, bot doğuşu, geri gelen oyuncunun bedeninin yerine konması ve bedenin üsse varışı bunu kullanır.
	 */
	public static double oyuncuY(ServerLevel level, double x, double y, double z) {
		net.minecraft.world.phys.AABB kutu = net.minecraft.world.entity.EntityTypes.PLAYER.getDimensions().makeBoundingBox(x, 0, z);
		// Çarpışma sorusu yüklü olmayan parçayı boş sayar: kutunun değdiği parçalar önce yüklenir
		for (int cx = net.minecraft.util.Mth.floor(kutu.minX) >> 4; cx <= net.minecraft.util.Mth.floor(kutu.maxX) >> 4; cx++) {
			for (int cz = net.minecraft.util.Mth.floor(kutu.minZ) >> 4; cz <= net.minecraft.util.Mth.floor(kutu.maxZ) >> 4; cz++) level.getChunk(cx, cz);
		}
		if (durulur(level, kutu, y)) return y;
		int y0 = net.minecraft.util.Mth.floor(y);
		for (int i = 0; i <= 40; i++) if (durulur(level, kutu, y0 + i)) return y0 + i;
		return y;
	}

	/** Kutu bu yükseklikte boş ve en çok bir blok altında basılacak çarpışma var mı? */
	private static boolean durulur(ServerLevel level, net.minecraft.world.phys.AABB kutu0, double y) {
		net.minecraft.world.phys.AABB k = kutu0.move(0, y, 0).deflate(1.0E-4);
		if (!level.noBlockCollision(null, k)) return false;
		return !level.noBlockCollision(null, new net.minecraft.world.phys.AABB(k.minX, y - 1, k.minZ, k.maxX, y - 1.0E-3, k.maxZ));
	}

	/** Testler ve harita değişimi için önbelleği unut. */
	public static void unut() {
		aktif = null;
		aktifDosya = null;
		VadiAlani.sunucuUnut();
	}
}

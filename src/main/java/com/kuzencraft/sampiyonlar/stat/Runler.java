package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.HataKalkani;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.network.RunDurumPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * LoL rünleri. Bir rün sayfası: ana ağaçtan bir ana rün + her satırdan bir küçük rün, ikincil ağaçtan farklı satırlardan iki
 * rün ve üç stat parçası. Sayfa oyuncuya kalıcı yazılır ({@link Sampiyonlar#RUN_SAYFASI}, dize "ana,k1,k2,k3,i1,i2,p1,p2,p3");
 * seçilmemişse şampiyona/role göre önerilen hazır sayfa kullanılır. Bütün sayılar {@code lol_degerleri.json → runler}.
 * <p>
 * Eşya pasifleri ({@link EsyaPasifleri}) gibi veri tiplidir ve şampiyon sınıflarından habersizdir. Kancalar:
 * <ul>
 *   <li>{@link Hasar}: {@link #cikisCarpani}, {@link #gelenHasar}, {@link #hasarVerildi}, {@link #hasarAlindi}.</li>
 *   <li>{@link EsyaPasifleri#isabetEtkileri} → {@link #isabet} (normal vuruş isabeti; kuleye vuruş dahil).</li>
 *   <li>{@link Katilim} → {@link #katilim} (öldürme/asist), {@code KitleKontrol} → {@link #kitleKontrol}, {@code Hareket} →
 *       {@link #atildi}, {@code Destek} → {@link #iyilestirmeCarpani} / {@link #kalkanVerildi} / {@link #iyilestirildi},
 *       {@code SihirdarBuyuleri} → {@link #buyuKullanildi}, {@code Dukkan} → {@link #satinAlindi} / {@link #iksirAnlik},
 *       {@code Totemler} → {@link #totemDolumu}.</li>
 *   <li>{@code AbilityManager}: yetenek kodu çalışırken {@link #baglam} (kitle kontrolün/kalkanın kimden geldiği).</li>
 * </ul>
 * Rünlerden gelen statlar her 5 tick'te {@code "run_*"} anahtarlarıyla yeniden yazılır (durum yenilense de geri gelir).
 */
public final class Runler {
	/** Sayfa: ana rün, 3 küçük, 2 ikincil, 3 parça. */
	public record Sayfa(String ana, List<String> kucuk, List<String> ikincil, List<String> parca) {
		public String dize() {
			List<String> l = new ArrayList<>();
			l.add(ana);
			l.addAll(kucuk);
			l.addAll(ikincil);
			l.addAll(parca);
			return String.join(",", l);
		}

		public String anaAgac() {
			return agac(ana);
		}

		public String ikincilAgac() {
			return agac(ikincil.get(0));
		}

		/** Bu sayfada bu rün var mı (ana, küçük ya da ikincil)? */
		public boolean var(String id) {
			return ana.equals(id) || kucuk.contains(id) || ikincil.contains(id);
		}
	}

	/** Oyuncu başına rün durumu (testler okuyabilsin diye açık). */
	public static final class Durum {
		public long anaHazir;
		public int anaToplam;
		public int yuk;
		public long sonSavas = -100000;
		// Seri Saldırı
		final Map<Integer, long[]> seri = new HashMap<>();
		final Map<Integer, Long> aciklik = new HashMap<>();
		// Ölümcül Tempo
		public int tempo;
		long tempoBitis;
		// Çevik Ayak
		public double enerji;
		Vec3 sonKonum;
		// Fatih
		public int fatih;
		long fatihBitis, fatihYetenek = -100;

		/** Okuma (Ar-Ge 23 A1, {@code stat/EtkiListesi}): Fatih yüklerinin bittiği oyun zamanı. */
		public long fatihBitisi() {
			return fatihBitis;
		}
		// Elektrikleme
		final Map<Integer, List<long[]>> elektrik = new HashMap<>();
		// Karanlık Hasat
		public int ruh;
		// Kılıç Yağmuru
		public int yagmur;
		long yagmurSon;
		// Peri
		long periDonus;
		// Fırtına Akını
		final Map<Integer, List<double[]>> akin = new HashMap<>();
		// Ölümsüzün Kavrayışı
		public int kavrayisSayac;
		public boolean kavrayisDolu;
		public double kaliciCan;
		// Muhafız
		final Map<UUID, List<double[]>> muhafiz = new HashMap<>();
		// İlk Darbe
		long ilkDarbeBitis;
		double ilkDarbeAltin;
		// Küçük rünler
		final Map<String, Long> bekleme = new HashMap<>();
		long atilma = -100000;
		public double manaBandi;
		long manaBandiSonraki;
		public int efsanePuani;
		public final Set<UUID> odulAvcisi = new HashSet<>();
		public int hatira;
		public int buyumeOlum;
		long kalkanDarbeBitis;
		double kalkanDarbeMiktar;
		long ikinciNefesBitis;
		double ikinciNefesTik;
		long kemikBitis;
		int kemikKalan;
		UUID kemikKimden;
		long sarsilmazBitis;
		final Map<Integer, Long> kendiKk = new HashMap<>();
		long kavurmaHazir;
		int kuleSayac;
		long kuleSon;
		int kuleId;
		/** Bu sayfanın stat bonusları kuruldu mu (sayfa değişince yeniden). */
		String kurulu = "";
		// Altıncı His: bir sonraki tarama
		long altinciTarama;
		// Doruk Büyüsü: ultinin bu tick'te vurduğu hedefler (aynı tick'te ikinci hedef = alan) ve öğrenilen alan bilgisi
		long ultiTik = -1;
		final Set<Integer> ultiHedefler = new HashSet<>();
		public boolean ultiAlan;
		// Suda Yürüme: nehirden çıkış zamanı (hız 1 sn'de azalır)
		long nehirCikis = -100000;
		public boolean nehirde;
		// Büyülü Ayakkabı
		public int ayakkabiKatilim;
		public boolean ayakkabiVerildi;
		// Üç İksir ve Bisküvi: verilmiş haklar; envanter doluyken bekleyen eşyalar
		public int tonikVerilen, biskuviVerilen;
		public final List<String> bekleyenEsya = new ArrayList<>();
		public long acgozBitis = -1, gucBitis = -1;
		/** Bisküviden kalıcı azami can. */
		public double biskuviCan;
		/** Bisküvi iyileşmeleri: {başlangıç tick, bitiş tick, tick başına can}; art arda yenen sıraya girer. */
		public final List<double[]> biskuviIyilesme = new ArrayList<>();
		// Mühürsüz Büyü Kitabı: bir sonraki değişim, seçilen farklı büyüler, son seçimler
		public long kitapHazir;
		public final Set<String> kitapFarkli = new HashSet<>();
		public final java.util.ArrayDeque<String> kitapSon = new java.util.ArrayDeque<>();
		/** Kitapla yapılan değişim sayısı ve kitapla seçilen Çarpma'nın hasarı (seçildiği andaki sıraya göre; 0 = yok). */
		public int kitapDegisim;
		public double kitapCarpma;
	}

	private record Bekleyen(UUID kaynak, LivingEntity hedef, long zaman, int tur, double miktar, Vec3 konum) {}

	private record Yanma(UUID kaynak, LivingEntity hedef, long baslangic, long bitis) {}

	private record Bolge(UUID sahip, ServerLevel level, Vec3 a, Vec3 b, long bitis, double oran) {}

	private record Kk(long zaman, int sure, boolean hareketsiz) {}

	private static final int PERI_HASAR = 0, PERI_KALKAN = 1, KUYRUKLU = 2, KAVURMA = 3, ARTCI = 4;

	private static final Map<UUID, Durum> DURUMLAR = new HashMap<>();
	private static final List<Bekleyen> BEKLEYENLER = new ArrayList<>();
	private static final List<Yanma> YANMALAR = new ArrayList<>();
	private static final List<Bolge> BOLGELER = new ArrayList<>();
	/** Bu tick'te ölüm ateşi tutuşturacak yetenek isabetleri (aynı tick'te çok hedef = alan). */
	private static final List<Object[]> ATES_ISABET = new ArrayList<>();
	/** Sahibi bilinmeyen kitle kontroller: hedef → kayıt (hemen ardından gelen hasar sahibini belli eder). */
	private static final Map<LivingEntity, Kk> SAHIPSIZ_KK = new HashMap<>();
	/** Hedef → {son vuran oyuncu, tick} (kitle kontrolün sahibini bulmak için). */
	private static final Map<LivingEntity, Object[]> SON_VURAN = new HashMap<>();

	/** Yetenek kodu çalışırken o oyuncu ({@code AbilityManager}); kitle kontrol ve kalkanların sahibi. */
	private static ServerPlayer baglam;
	/** Rünün kendi kitle kontrolü/kalkanı başka rünleri tetiklemesin. */
	private static int sessiz;

	private Runler() {}

	// --- Veri (istemci de kullanır) -------------------------------------------------------------------

	public static JsonObject veri() {
		return LolVeri.runler();
	}

	public static JsonObject run(String id) {
		JsonObject r = veri().getAsJsonObject("runler");
		return r != null && id != null && r.has(id) ? r.getAsJsonObject(id) : null;
	}

	public static JsonObject agacVerisi(String id) {
		JsonObject a = veri().getAsJsonObject("agaclar");
		return a != null && id != null && a.has(id) ? a.getAsJsonObject(id) : null;
	}

	public static JsonObject parca(String id) {
		JsonObject a = veri().getAsJsonObject("parcalar");
		return a != null && id != null && a.has(id) ? a.getAsJsonObject(id) : null;
	}

	/** Bu rün oyunda çalışıyor mu? (json "uygulandi": false olan seçilemez; şu an bütün rünler çalışıyor) */
	public static boolean uygulandi(String id) {
		JsonObject r = run(id);
		return r != null && (!r.has("uygulandi") || r.get("uygulandi").getAsBoolean());
	}

	public static String agac(String id) {
		JsonObject r = run(id);
		return r == null ? "" : r.get("agac").getAsString();
	}

	public static int satir(String id) {
		JsonObject r = run(id);
		return r == null ? -1 : r.get("satir").getAsInt();
	}

	public static List<String> agaclar() {
		return new ArrayList<>(veri().getAsJsonObject("agaclar").keySet());
	}

	/** Bir ağacın bir satırındaki rünler (0 = ana rünler). */
	public static List<String> satirRunleri(String agac, int satir) {
		List<String> l = new ArrayList<>();
		for (JsonElement e : agacVerisi(agac).getAsJsonArray("satirlar").get(satir).getAsJsonArray()) l.add(e.getAsString());
		return l;
	}

	/** Stat parçası satırındaki seçenekler (0..2). */
	public static List<String> parcaSatiri(int satir) {
		List<String> l = new ArrayList<>();
		for (JsonElement e : veri().getAsJsonArray("parcaSatirlari").get(satir).getAsJsonArray()) l.add(e.getAsString());
		return l;
	}

	public static int agacRengi(String agac) {
		JsonObject a = agacVerisi(agac);
		return a == null ? 0xFFFFFF : Integer.decode(a.get("renk").getAsString());
	}

	/** Yalnız geçerli sayfalar önbelleğe girer (sınırlı: istemciden gelen rastgele dizeler büyütmesin). */
	private static final Map<String, Sayfa> ONBELLEK = new java.util.concurrent.ConcurrentHashMap<>();
	private static final int ENFAZLA_DIZE = 256, ENFAZLA_ONBELLEK = 4096;

	/** Dizeyi sayfaya çevirir (geçersizse null). */
	public static Sayfa coz(String dize) {
		if (dize == null || dize.length() > ENFAZLA_DIZE) return null;
		Sayfa s = ONBELLEK.get(dize);
		if (s != null) return s;
		s = cozHam(dize);
		if (s != null && ONBELLEK.size() < ENFAZLA_ONBELLEK) ONBELLEK.put(dize, s);
		return s;
	}

	private static Sayfa cozHam(String dize) {
		String[] a = dize.split(",");
		if (a.length != 9) return null;
		Sayfa s = new Sayfa(a[0], List.of(a[1], a[2], a[3]), List.of(a[4], a[5]), List.of(a[6], a[7], a[8]));
		return hata(s) == null ? s : null;
	}

	/** Sayfa kurallara uyuyor mu? @return hata kodu ({@link Ceviri#kod}) ya da null */
	public static String hata(Sayfa s) {
		if (run(s.ana) == null || satir(s.ana) != 0) return Ceviri.kod("sampiyonlar.run_mesaj.gecersiz");
		String ana = agac(s.ana);
		for (int i = 0; i < 3; i++) {
			String k = s.kucuk.get(i);
			if (run(k) == null || !agac(k).equals(ana) || satir(k) != i + 1) return Ceviri.kod("sampiyonlar.run_mesaj.gecersiz");
		}
		String a = s.ikincil.get(0), b = s.ikincil.get(1);
		if (run(a) == null || run(b) == null) return Ceviri.kod("sampiyonlar.run_mesaj.gecersiz");
		if (!agac(a).equals(agac(b)) || agac(a).equals(ana) || satir(a) == satir(b) || satir(a) < 1 || satir(b) < 1) {
			return Ceviri.kod("sampiyonlar.run_mesaj.gecersiz");
		}
		for (int i = 0; i < 3; i++) if (!parcaSatiri(i).contains(s.parca.get(i))) return Ceviri.kod("sampiyonlar.run_mesaj.gecersiz");
		List<String> hepsi = new ArrayList<>(s.kucuk);
		hepsi.add(s.ana);
		hepsi.addAll(s.ikincil);
		for (String r : hepsi) if (!uygulandi(r)) return Ceviri.kod("sampiyonlar.run_mesaj.uygulanmadi", Ceviri.ref("sampiyonlar.run." + r));
		return null;
	}

	/** Hazır sayfanın dizesi (yoksa null). */
	public static String hazir(String ad) {
		JsonObject h = veri().getAsJsonObject("hazirSayfalar");
		return h != null && h.has(ad) ? h.get(ad).getAsString() : null;
	}

	public static List<String> hazirAdlari() {
		return new ArrayList<>(veri().getAsJsonObject("hazirSayfalar").keySet());
	}

	/** Şampiyona (yoksa role) göre önerilen hazır sayfanın adı. */
	public static String oneriAdi(String sampiyon, String rol) {
		JsonObject s = veri().getAsJsonObject("sampiyonOnerisi");
		if (sampiyon != null && s.has(sampiyon)) return s.get(sampiyon).getAsString();
		JsonObject r = veri().getAsJsonObject("rolOnerisi");
		if (rol != null && r.has(rol)) return r.get(rol).getAsString();
		return veri().get("varsayilan").getAsString();
	}

	public static Sayfa oneri(String sampiyon, String rol) {
		return coz(hazir(oneriAdi(sampiyon, rol)));
	}

	// --- Seçim ---------------------------------------------------------------------------------------------

	/**
	 * Testler (-Dsampiyonlar.runOneriKapali=true, build.gradle): sayfa seçmemiş oyuncuya önerilen sayfa uygulanmaz; böylece
	 * şampiyon ölçümleri rünsüz kalır. RunTest kendi içinde açar.
	 */
	public static boolean oneriKapali = Boolean.getBoolean("sampiyonlar.runOneriKapali");

	/** Oyuncunun sayfası: kendi seçtiği ya da öneri (testlerde {@link #oneriKapali} ise null). */
	public static Sayfa sayfa(ServerPlayer p) {
		Sayfa s = coz(p.getAttached(Sampiyonlar.RUN_SAYFASI));
		if (s != null || oneriKapali) return s;
		return s != null ? s : oneri(p.getAttached(Sampiyonlar.SECILI_SAMPIYON), p.getAttached(Sampiyonlar.ROL));
	}

	/** Bu oyuncunun sayfasında bu rün var mı? (şampiyonu yoksa hayır) */
	public static boolean var(LivingEntity e, String id) {
		if (!(e instanceof ServerPlayer p) || Hasar.statlar(p) == null) return false;
		Sayfa s = sayfa(p);
		return s != null && s.var(id);
	}

	/** Sayfa seç ("" = öneriye dön). @return hata kodu ya da null */
	public static String sec(ServerPlayer p, String dize) {
		if (com.kuzencraft.sampiyonlar.mac.Mac.asama() == com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN
				&& com.kuzencraft.sampiyonlar.mac.Mac.katilimciMi(p)) {
			return Ceviri.kod("sampiyonlar.run_mesaj.macta_degismez");
		}
		if (dize == null || dize.isEmpty()) {
			p.removeAttached(Sampiyonlar.RUN_SAYFASI);
		} else {
			if (dize.length() > ENFAZLA_DIZE) return Ceviri.kod("sampiyonlar.run_mesaj.gecersiz");
			String[] a = dize.split(",");
			if (a.length != 9) return Ceviri.kod("sampiyonlar.run_mesaj.gecersiz");
			Sayfa yeni = new Sayfa(a[0], List.of(a[1], a[2], a[3]), List.of(a[4], a[5]), List.of(a[6], a[7], a[8]));
			String h = hata(yeni);
			if (h != null) return h;
			p.setAttached(Sampiyonlar.RUN_SAYFASI, yeni.dize()); // kanonik dize (doğrulanmış kimliklerden)
		}
		DURUMLAR.remove(p.getUUID());
		Statlar st = Hasar.statlar(p);
		if (st != null) {
			for (String k : SURELI) st.geciciKaldir(k); // eski sayfanın süreli bonusları kalmasın
			statGuncelle(p, st, durum(p));
		}
		return null;
	}

	// --- Durum ----------------------------------------------------------------------------------------------

	public static Durum durum(ServerPlayer p) {
		return DURUMLAR.computeIfAbsent(p.getUUID(), u -> new Durum());
	}

	private static double d(String id, String k) {
		JsonObject r = run(id);
		return r != null && r.has(k) ? r.get(k).getAsDouble() : 0;
	}

	private static int tick(String id, String k) {
		return (int) Math.round(d(id, k) * 20);
	}

	private static double sv(String id, String k, int seviye) {
		return LolVeri.seviyeArasi(d(id, k + "Sv1"), d(id, k + "Sv18"), seviye);
	}

	private static boolean hazirMi(Durum d, String id, long simdi) {
		Long h = d.bekleme.get(id);
		return h == null || simdi >= h;
	}

	private static void beklet(Durum d, String id, long simdi, double saniye) {
		d.bekleme.put(id, simdi + Math.round(saniye * 20));
	}

	private static void anaBeklet(Durum d, long simdi, double saniye) {
		d.anaToplam = (int) Math.round(saniye * 20);
		d.anaHazir = simdi + d.anaToplam;
	}

	private static boolean anaHazir(Durum d, long simdi) {
		return simdi >= d.anaHazir;
	}

	/** Şampiyon mu (oyuncu ya da antrenman kuklası). */
	private static boolean sampiyon(LivingEntity e) {
		return e instanceof ServerPlayer && Hasar.statlar(e) != null || e instanceof com.kuzencraft.sampiyonlar.champion.Kukla;
	}

	private static boolean dusmanSampiyon(ServerPlayer p, LivingEntity e) {
		return e != p && sampiyon(e) && KitleKontrol.dusmanMi(p, e);
	}

	private static double blokToLol(double blok) {
		return blok * LolVeri.birimBlok();
	}

	private static boolean savasta(Durum d, long simdi) {
		return simdi - d.sonSavas <= LolVeri.ekonomi().get("sampiyonSavasiSure").getAsDouble() * 20;
	}

	/** Uyarlanır: bonus SG ≥ YG ise fiziksel (eşitse şampiyonun türü). */
	public static Hasar.Tur uyarlanir(ServerPlayer p) {
		Statlar st = Hasar.statlar(p);
		if (st == null) return Hasar.Tur.FIZIKSEL;
		double ad = st.bonusAd(), ap = st.ap();
		if (Math.abs(ad - ap) < 1e-6) return buyucuMu(p) ? Hasar.Tur.BUYU : Hasar.Tur.FIZIKSEL;
		return ad > ap ? Hasar.Tur.FIZIKSEL : Hasar.Tur.BUYU;
	}

	/** Eşitlikte uyarlanır tür: rolü Büyücü/Destek olan şampiyonlar YG. */
	private static boolean buyucuMu(ServerPlayer p) {
		Champion c = ChampionRegistry.get(p.getAttached(Sampiyonlar.SECILI_SAMPIYON));
		if (c == null) return false;
		String r = c.rol();
		return r.startsWith("Büyücü") || r.startsWith("Destek");
	}

	/** Kitle kontrolü altında mı (hareketi ya da eylemi kısıtlı)? */
	public static boolean kisitliMi(LivingEntity e) {
		return KitleKontrol.yavaslamaOrani(e) > 0 || KitleKontrol.sersemMi(e) || KitleKontrol.kokluMu(e) || KitleKontrol.havadaMi(e)
				|| KitleKontrol.buyuluMu(e) || KitleKontrol.korkuMu(e) || KitleKontrol.bastirildiMi(e) || KitleKontrol.susturulduMu(e)
				|| KitleKontrol.donustuMu(e);
	}

	// --- Yaşam döngüsü --------------------------------------------------------------------------------------

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Runler::tick);
		// Aşırı Büyüme: yakında ölen canavar/düşman minyonu
		ServerLivingEntityEvents.AFTER_DEATH.register((olen, kaynak) -> buyumeOlumu(olen));
	}

	/** Maç başı/sonu temizliği ({@link com.kuzencraft.sampiyonlar.champion.MacTemizligi}): rün yükleri, beklemeler, bölgeler. */
	public static void hepsiniTemizle() {
		DURUMLAR.clear();
		BEKLEYENLER.clear();
		YANMALAR.clear();
		BOLGELER.clear();
		ATES_ISABET.clear();
		SAHIPSIZ_KK.clear();
		SON_VURAN.clear();
		IZLENEN.clear();
		SEZILEN_ACIK.clear();
	}

	/**
	 * Oyuncunun şampiyonu değişti / bırakıldı ({@code AbilityManager}): rün durumu (yükler, beklemeler) ve ondan kaynaklanan
	 * süreli kayıtlar (yanma, bölge, bekleyen etki) silinir; yeni şampiyon temiz başlar, eski kayıtlar şampiyonsuz kaynakla
	 * hesaplanmaz.
	 */
	public static void oyuncuTemizle(UUID oyuncu) {
		DURUMLAR.remove(oyuncu);
		BEKLEYENLER.removeIf(b -> b.kaynak.equals(oyuncu));
		YANMALAR.removeIf(y -> y.kaynak.equals(oyuncu));
		BOLGELER.removeIf(b -> b.sahip.equals(oyuncu));
		ATES_ISABET.removeIf(o -> ((ServerPlayer) o[0]).getUUID().equals(oyuncu));
	}

	/** Yetenek kodunu bu oyuncunun bağlamında çalıştırır (kalkan/kitle kontrol sahibini bilmek için). */
	public static void baglamla(ServerPlayer p, Runnable r) {
		ServerPlayer once = baglam;
		baglam = p;
		try {
			r.run();
		} finally {
			baglam = once;
		}
	}

	/** Şu an yetenek kodu çalışan oyuncu (yoksa null); testler ve tanı için. */
	public static ServerPlayer baglamdaki() {
		return baglam;
	}

	private static void sessizce(Runnable r) {
		sessiz++;
		try {
			r.run();
		} finally {
			sessiz--;
		}
	}

	// --- Hasar hattı ------------------------------------------------------------------------------------------

	/** Çıkan hasar çarpanı: açıklık (Seri Saldırı), Öldürücü Darbe, Dev Avcısı, Son Direniş, İlk Darbe, Buzul bölgesi. */
	public static double cikisCarpani(ServerPlayer kaynak, LivingEntity hedef, Hasar.Tur tur) {
		double c = 1;
		// Buzul: donmuş bölgedeki düşman, bölge sahibinin dostlarına %15 az vurur (sahibine değil)
		if (!BOLGELER.isEmpty() && hedef instanceof ServerPlayer hp) {
			for (Bolge b : BOLGELER) {
				if (b.sahip.equals(hp.getUUID()) || b.level != kaynak.level()) continue;
				ServerPlayer sahip = kaynak.level().getServer().getPlayerList().getPlayer(b.sahip);
				if (sahip == null || !KitleKontrol.dostMu(sahip, hp) || !KitleKontrol.dusmanMi(sahip, kaynak)) continue;
				if (icinde(b, kaynak.position())) {
					c *= 1 - d("buzul", "hasarAzaltma");
					break;
				}
			}
		}
		if (Hasar.statlar(kaynak) == null || !dusmanSampiyon(kaynak, hedef)) return c;
		Sayfa s = sayfa(kaynak);
		if (s == null) return c;
		Durum d = durum(kaynak);
		long simdi = kaynak.level().getGameTime();
		double oran = hedef.getHealth() / Math.max(1e-6, hedef.getMaxHealth());
		if (s.var("seri_saldiri")) {
			Long a = d.aciklik.get(hedef.getId());
			if (a != null && simdi <= a) c *= 1 + d("seri_saldiri", "carpan");
		}
		if (s.var("olumcul_darbe") && oran < d("olumcul_darbe", "esik")) c *= 1 + d("olumcul_darbe", "carpan");
		if (s.var("dev_avcisi") && oran > d("dev_avcisi", "esik")) c *= 1 + d("dev_avcisi", "carpan");
		if (s.var("son_direnis")) {
			double kendi = kaynak.getHealth() / kaynak.getMaxHealth();
			if (kendi < d("son_direnis", "esik")) {
				double t = Math.min(1, (d("son_direnis", "esik") - kendi) / (d("son_direnis", "esik") - d("son_direnis", "tamEsik")));
				c *= 1 + d("son_direnis", "enAz") + (d("son_direnis", "enFazla") - d("son_direnis", "enAz")) * t;
			}
		}
		if (s.var("ilk_darbe") && simdi <= d.ilkDarbeBitis) c *= 1 + d("ilk_darbe", "carpan");
		return c;
	}

	/**
	 * Doruk Büyüsü (LoL Axiom Arcanist): ulti hasarı %12 (alan %8) fazla. {@link Hasar#ver} {@code sonMiktar}'dan sonra çarpar.
	 * Ulti hasarı = son kullanılan yetenek R (mcPencere içinde; gecikmeli mermi dahil, ölüm özetiyle aynı kural), normal vuruş
	 * ve ek hasar değil. Aynı tick'te ikinci bir hedefe vuran ulti alan sayılır ve o şampiyonla öyle kalır.
	 * @param otomatikYaDaEk normal vuruş ya da ek (proc) hasar mı
	 */
	public static double ultiCarpani(ServerPlayer kaynak, LivingEntity hedef, boolean otomatikYaDaEk) {
		if (otomatikYaDaEk || hedef == kaynak || !var(kaynak, "yok_eden_kure") || !ultiBaglami(kaynak)) return 1;
		Durum d = durum(kaynak);
		long simdi = kaynak.level().getGameTime();
		if (d.ultiTik != simdi) {
			d.ultiTik = simdi;
			d.ultiHedefler.clear();
		}
		d.ultiHedefler.add(hedef.getId());
		if (d.ultiHedefler.size() > 1) d.ultiAlan = true;
		return 1 + d("yok_eden_kure", d.ultiAlan ? "alanCarpan" : "carpan");
	}

	/** Şu an bu oyuncunun ultisi mi işliyor (son kullanılan yetenek R, pencere içinde)? */
	private static boolean ultiBaglami(ServerPlayer p) {
		return com.kuzencraft.sampiyonlar.mac.OlumOzeti.sonYetenek(p, tick("yok_eden_kure", "mcPencere")) == 3;
	}

	/**
	 * İlk Darbe: şampiyon savaşına girerken (savaşta değilken şampiyona hasar) etkinleşir; bu vuruş da güçlenir. {@link Hasar#ver}
	 * hasarı hesaplamadan önce çağırır (ek hasarlar değil).
	 */
	public static void ilkDarbeBasla(ServerPlayer kaynak, LivingEntity hedef) {
		if (Hasar.procAktif() || Hasar.statlar(kaynak) == null || !dusmanSampiyon(kaynak, hedef) || !var(kaynak, "ilk_darbe")) return;
		Durum d = durum(kaynak);
		long simdi = kaynak.level().getGameTime();
		if (simdi <= d.ilkDarbeBitis || savasta(d, simdi) || !anaHazir(d, simdi)) return;
		d.ilkDarbeBitis = simdi + tick("ilk_darbe", "sure");
		anaBeklet(d, simdi, sv("ilk_darbe", "bekleme", seviye(kaynak)));
		com.kuzencraft.sampiyonlar.mac.Dukkan.altinVer(kaynak, (int) d("ilk_darbe", "altin"));
		kaynak.level().sendParticles(ParticleTypes.WAX_ON, hedef.getX(), hedef.getY(0.7), hedef.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
	}

	/** Gelen hasar (azaltmalar sonrası, LoL ölçeğinde): Kemik Zırh. */
	public static double gelenHasar(LivingEntity hedef, ServerPlayer kaynak, double son) {
		if (!(hedef instanceof ServerPlayer p) || son <= 0) return son;
		Durum d = DURUMLAR.get(p.getUUID());
		if (d == null || d.kemikKalan <= 0 || kaynak == null || !kaynak.getUUID().equals(d.kemikKimden)) return son;
		long simdi = p.level().getGameTime();
		if (simdi > d.kemikBitis) {
			d.kemikKalan = 0;
			return son;
		}
		d.kemikKalan--;
		p.level().sendParticles(new DustParticleOptions(0xE8E0C8, 1.0F), p.getX(), p.getY(0.6), p.getZ(), 6, 0.3, 0.4, 0.3, 0);
		return Math.max(0, son - sv("kemik_zirh", "azaltma", seviye(p)));
	}

	/** Bir şampiyon hasar verdi (bizim hattımız; kalkan dahil kaybedilen can). */
	public static void hasarVerildi(ServerPlayer p, LivingEntity hedef, float kayip, Hasar.Tur tur, boolean otomatik, boolean proc) {
		if (kayip <= 0 || hedef == p) return;
		Statlar st = Hasar.statlar(p);
		if (st == null) return;
		long simdi = p.level().getGameTime();
		if (!proc) {
			SON_VURAN.put(hedef, new Object[] {p.getUUID(), simdi});
			Kk kk = SAHIPSIZ_KK.remove(hedef);
			if (kk != null && simdi - kk.zaman <= 2) kkUygula(p, hedef, kk.sure, kk.hareketsiz);
		}
		if (!dusmanSampiyon(p, hedef)) return;
		Sayfa s = sayfa(p);
		if (s == null) return;
		Durum d = durum(p);
		savasaGir(p, s, d, simdi);
		int sv = st.seviye;
		boolean yakin = st.yakin();
		double lolKayip = Hasar.lolCan(hedef, kayip);
		// Seri Saldırı açıklığı savaş sürdükçe yenilenir
		if (s.var("seri_saldiri") && d.aciklik.containsKey(hedef.getId()) && simdi <= d.aciklik.get(hedef.getId())) {
			d.aciklik.put(hedef.getId(), simdi + tick("seri_saldiri", "aciklikSure"));
		}
		// Fatih: yükler ve tam yükte iyileşme
		if (s.var("fatih")) {
			if (simdi > d.fatihBitis) d.fatih = 0;
			if (d.fatih >= d("fatih", "enFazla")) {
				Destek.iyilestir(p, (float) (lolKayip * (yakin ? d("fatih", "iyilesmeYakin") : d("fatih", "iyilesmeUzak"))));
			}
			if (!proc) {
				int ek = 0;
				if (otomatik) ek = (int) (yakin ? d("fatih", "yukYakin") : d("fatih", "yukUzak"));
				else if (simdi - d.fatihYetenek >= tick("fatih", "yetenekAraligi")) {
					ek = (int) d("fatih", "yukYetenek");
					d.fatihYetenek = simdi;
				}
				d.fatih = (int) Math.min(d("fatih", "enFazla"), d.fatih + ek);
			}
			d.fatihBitis = simdi + tick("fatih", "sure");
			d.yuk = d.fatih;
		}
		// Fırtına Akını: 3 sn'de azami canın %25'i
		if (s.var("firtina_akini") && anaHazir(d, simdi)) {
			List<double[]> l = d.akin.computeIfAbsent(hedef.getId(), k -> new ArrayList<>());
			l.add(new double[] {simdi, lolKayip});
			l.removeIf(x -> simdi - x[0] > tick("firtina_akini", "pencere"));
			double t = 0;
			for (double[] x : l) t += x[0] >= 0 ? x[1] : 0;
			if (t >= d("firtina_akini", "esik") * Hasar.lolCan(hedef, hedef.getMaxHealth())) {
				l.clear();
				int sure = tick("firtina_akini", "sure");
				st.geciciEkle("hareket", "run_akin", d("firtina_akini", "hiz") * (yakin ? 1 : d("firtina_akini", "uzakCarpani")), sure, simdi);
				st.geciciEkle("yavaslamaDirenci", "run_akin_direnc", d("firtina_akini", "yavaslamaDirenci"), sure, simdi);
				anaBeklet(d, simdi, sv("firtina_akini", "bekleme", sv));
				p.level().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(0.3), p.getZ(), 14, 0.4, 0.2, 0.4, 0.05);
				p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
			}
		}
		if (proc) return;
		// --- Aşağısı yalnız yetenek/normal vuruş hasarı (ek hasarlar tetiklemez) ---
		// Elektrikleme: 3 sn içinde 3 ayrı isabet (yetenek isabetleri tick başına bir)
		if (s.var("elektrikleme")) {
			List<long[]> l = d.elektrik.computeIfAbsent(hedef.getId(), k -> new ArrayList<>());
			l.removeIf(x -> simdi - x[0] > tick("elektrikleme", "pencere"));
			boolean ayni = !otomatik && l.stream().anyMatch(x -> x[0] == simdi && x[1] == 0);
			if (!ayni) l.add(new long[] {simdi, otomatik ? 1 : 0});
			d.yuk = l.size();
			if (l.size() >= d("elektrikleme", "isabet") && anaHazir(d, simdi)) {
				l.clear();
				d.yuk = 0;
				anaBeklet(d, simdi, d("elektrikleme", "bekleme"));
				double h = sv("elektrikleme", "hasar", sv) + d("elektrikleme", "bonusAdOrani") * st.bonusAd() + d("elektrikleme", "apOrani") * st.ap();
				Hasar.procHasar(p, hedef, h, uyarlanir(p));
				for (int i = 0; i < 8; i++) {
					p.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, hedef.getX(), hedef.getY() + 3 - i * 0.4, hedef.getZ(), 4, 0.15, 0.1, 0.15, 0.05);
				}
				p.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.5F, 1.6F);
			}
		}
		// Karanlık Hasat: canı %50'nin altındaki şampiyon
		if (s.var("hasat") && anaHazir(d, simdi) && hedef.isAlive() && hedef.getHealth() < hedef.getMaxHealth() * d("hasat", "canEsik")) {
			anaBeklet(d, simdi, d("hasat", "bekleme"));
			double h = d("hasat", "taban") + d("hasat", "ruhBasi") * d.ruh + d("hasat", "bonusAdOrani") * st.bonusAd() + d("hasat", "apOrani") * st.ap();
			d.ruh++;
			d.yuk = d.ruh;
			Hasar.procHasar(p, hedef, h, uyarlanir(p));
			p.level().sendParticles(ParticleTypes.SCULK_SOUL, hedef.getX(), hedef.getY(0.7), hedef.getZ(), 12, 0.3, 0.4, 0.3, 0.03);
			p.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
		}
		// Peri: saldırı ya da yetenekle şampiyona hasar → peri uçar
		if (s.var("peri") && simdi >= d.periDonus) periGonder(p, d, hedef, PERI_HASAR, simdi);
		// Kuyruklu yıldız: yetenek hasarı
		if (s.var("kuyruklu_yildiz") && !otomatik && anaHazir(d, simdi)) {
			anaBeklet(d, simdi, sv("kuyruklu_yildiz", "bekleme", sv));
			double mesafe = blokToLol(p.position().distanceTo(hedef.position()));
			double h = sv("kuyruklu_yildiz", "hasar", sv) + d("kuyruklu_yildiz", "apOrani") * st.ap() + d("kuyruklu_yildiz", "bonusAdOrani") * st.bonusAd();
			h *= 1 + Math.min(1, mesafe / d("kuyruklu_yildiz", "tamMesafe"));
			BEKLEYENLER.add(new Bekleyen(p.getUUID(), hedef, simdi + tick("kuyruklu_yildiz", "gecikme"), KUYRUKLU, h, hedef.position()));
		}
		// Ölüm Ateşi: yetenek isabeti (tick sonunda tek/alan kararı)
		if (s.var("olum_atesi") && !otomatik) ATES_ISABET.add(new Object[] {p, hedef, simdi});
		// Küçük rünler
		if (s.var("ucuz_vurus") && hazirMi(d, "ucuz_vurus", simdi) && kisitliMi(hedef)) {
			beklet(d, "ucuz_vurus", simdi, d("ucuz_vurus", "bekleme"));
			Hasar.procHasar(p, hedef, sv("ucuz_vurus", "hasar", sv), Hasar.Tur.GERCEK);
		}
		if (s.var("kan_tadi") && hazirMi(d, "kan_tadi", simdi)) {
			beklet(d, "kan_tadi", simdi, d("kan_tadi", "bekleme"));
			Destek.iyilestir(p, (float) (sv("kan_tadi", "iyilesme", sv) + d("kan_tadi", "bonusAdOrani") * st.bonusAd() + d("kan_tadi", "apOrani") * st.ap()));
		}
		if (s.var("ani_darbe") && hazirMi(d, "ani_darbe", simdi) && simdi - d.atilma <= tick("ani_darbe", "sure")) {
			beklet(d, "ani_darbe", simdi, d("ani_darbe", "bekleme"));
			Hasar.procHasar(p, hedef, sv("ani_darbe", "hasar", sv), Hasar.Tur.GERCEK);
			p.level().sendParticles(ParticleTypes.SMOKE, hedef.getX(), hedef.getY(0.6), hedef.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
		}
		if (s.var("zihin") && hazirMi(d, "zihin", simdi) && st.veri.kaynak.bedelli()) {
			beklet(d, "zihin", simdi, d("zihin", "bekleme"));
			double m = st.veri.kaynak == LolVeri.Kaynak.ENERJI ? d("zihin", "enerji") : sv("zihin", "mana", sv) * (yakin ? 1 : d("zihin", "uzakCarpani"));
			st.mana = Math.min(st.maxMana(), st.mana + m);
		}
		if (!otomatik && s.var("mana_bandi") && hazirMi(d, "mana_bandi", simdi) && d.manaBandi < d("mana_bandi", "enFazla")) {
			beklet(d, "mana_bandi", simdi, d("mana_bandi", "bekleme"));
			d.manaBandi = Math.min(d("mana_bandi", "enFazla"), d.manaBandi + d("mana_bandi", "mana"));
		}
		if (!otomatik && s.var("kavurma") && simdi >= d.kavurmaHazir) {
			d.kavurmaHazir = simdi + tick("kavurma", "bekleme");
			BEKLEYENLER.add(new Bekleyen(p.getUUID(), hedef, simdi + tick("kavurma", "gecikme"), KAVURMA, sv("kavurma", "hasar", sv), hedef.position()));
			p.level().sendParticles(ParticleTypes.FLAME, hedef.getX(), hedef.getY(0.6), hedef.getZ(), 8, 0.25, 0.4, 0.25, 0.01);
		}
	}

	/** Şampiyon savaşı (verilen ya da alınan şampiyon hasarı); savaşa yeni giriliyorsa Hexflash 10 sn beklemeye girer. */
	private static void savasaGir(ServerPlayer p, Sayfa s, Durum d, long simdi) {
		boolean girdi = !savasta(d, simdi);
		d.sonSavas = simdi;
		if (girdi && s.var("hextech_cakma")) com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.hexflashSavas(p);
	}

	/** Bir şampiyon oyuncu hasar aldı. */
	public static void hasarAlindi(ServerPlayer p, LivingEntity saldiran, float kayip, Hasar.Tur tur, boolean otomatik) {
		if (kayip <= 0 || Hasar.statlar(p) == null) return;
		long simdi = p.level().getGameTime();
		// Muhafız: korunan dostların aldığı hasar (koruyan başka oyuncu olabilir)
		if (saldiran != null && saldiran != p) muhafizHasar(p, kayip, simdi);
		// Hexflash: hasar kanalı keser
		if (saldiran != p && var(p, "hextech_cakma")) com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.hexflashKes(p);
		if (saldiran == null || saldiran == p || !sampiyon(saldiran) || !(saldiran instanceof ServerPlayer sp) || !KitleKontrol.dusmanMi(p, sp)) return;
		Sayfa s = sayfa(p);
		if (s == null) return;
		Durum d = durum(p);
		savasaGir(p, s, d, simdi);
		int sv = seviye(p);
		if (s.var("ikinci_nefes")) {
			double eksik = p.getMaxHealth() - p.getHealth();
			d.ikinciNefesBitis = simdi + tick("ikinci_nefes", "sure");
			d.ikinciNefesTik = eksik * d("ikinci_nefes", "eksikCanOrani") / Math.max(1, d("ikinci_nefes", "sure"));
		}
		if (s.var("kemik_zirh") && hazirMi(d, "kemik_zirh", simdi)) {
			beklet(d, "kemik_zirh", simdi, d("kemik_zirh", "bekleme"));
			d.kemikKalan = (int) d("kemik_zirh", "vurus");
			d.kemikBitis = simdi + tick("kemik_zirh", "sure");
			d.kemikKimden = sp.getUUID();
		}
	}

	// --- Normal vuruş isabeti ---------------------------------------------------------------------------------

	/** Normal vuruş (ya da isabet etkisi uygulayan yetenek) isabet etti. @param vurus gerçek normal vuruş mu */
	public static void isabet(ServerPlayer p, LivingEntity hedef, boolean vurus) {
		Statlar st = Hasar.statlar(p);
		if (st == null || !vurus || !hedef.isAlive()) return;
		Sayfa s = sayfa(p);
		if (s == null) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		int sv = st.seviye;
		boolean yakin = st.yakin();
		if (hedef instanceof Yapi y) {
			if (y.kuleMi() && s.var("yikim")) yikim(p, st, d, hedef, simdi);
			return;
		}
		// Açgözlülük İksiri (Üç İksir): minyona normal vuruş +5 gerçek hasar
		if (simdi <= d.acgozBitis && hedef instanceof com.kuzencraft.sampiyonlar.mac.Minyon) {
			Hasar.procHasar(p, hedef, iksir("acgozluluk_iksiri", "isabet"), Hasar.Tur.GERCEK);
		}
		boolean samp = dusmanSampiyon(p, hedef);
		Hasar.proc(() -> {
			// Çevik Ayak: enerji ve dolu vuruş
			if (s.var("cevik_ayak")) {
				if (d.enerji >= d("cevik_ayak", "enFazla")) {
					d.enerji = 0;
					double iy = sv("cevik_ayak", "iyilesme", sv) + d("cevik_ayak", "bonusAdOrani") * st.bonusAd() + d("cevik_ayak", "apOrani") * st.ap();
					if (!yakin) iy *= d("cevik_ayak", "uzakIyilesme");
					if (hedef instanceof com.kuzencraft.sampiyonlar.mac.Minyon) iy *= d("cevik_ayak", "minyonCarpani");
					Destek.iyilestir(p, (float) iy);
					st.geciciEkle("hareket", "run_cevik", d("cevik_ayak", "hiz") * (yakin ? 1 : d("cevik_ayak", "uzakHiz")), tick("cevik_ayak", "hizSure"), simdi);
					p.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY(0.5), p.getZ(), 12, 0.3, 0.5, 0.3, 0.1);
				} else {
					d.enerji = Math.min(d("cevik_ayak", "enFazla"), d.enerji + d("cevik_ayak", "vurusYuk"));
				}
				d.yuk = (int) d.enerji;
			}
			// Ölümcül Tempo
			if (s.var("olumcul_tempo")) {
				if (simdi > d.tempoBitis) d.tempo = 0;
				if (d.tempo >= d("olumcul_tempo", "enFazla")) {
					double h = yakin ? sv("olumcul_tempo", "hasarYakin", sv) : sv("olumcul_tempo", "hasarUzak", sv);
					h *= 1 + Math.max(0, st.bonus("saldiriHizi"));
					Hasar.procHasar(p, hedef, h, uyarlanir(p));
				}
				if (samp) {
					d.tempo = (int) Math.min(d("olumcul_tempo", "enFazla"), d.tempo + 1);
					d.tempoBitis = simdi + tick("olumcul_tempo", "sure");
					st.geciciEkle("saldiriHizi", "run_tempo", d.tempo * (yakin ? d("olumcul_tempo", "hizYakin") : d("olumcul_tempo", "hizUzak")),
							tick("olumcul_tempo", "sure"), simdi);
				}
				d.yuk = d.tempo;
			}
			if (!samp) return;
			// Seri Saldırı
			if (s.var("seri_saldiri")) {
				Long a = d.aciklik.get(hedef.getId());
				if (a == null || simdi > a) {
					long[] u = d.seri.computeIfAbsent(hedef.getId(), k -> new long[2]);
					if (simdi - u[1] > tick("seri_saldiri", "yukSure")) u[0] = 0;
					u[0]++;
					u[1] = simdi;
					d.yuk = (int) u[0];
					if (u[0] >= d("seri_saldiri", "vurus")) {
						u[0] = 0;
						d.yuk = 0;
						Hasar.procHasar(p, hedef, sv("seri_saldiri", "hasar", sv), uyarlanir(p));
						d.aciklik.put(hedef.getId(), simdi + tick("seri_saldiri", "aciklikSure"));
						p.level().sendParticles(ParticleTypes.CRIT, hedef.getX(), hedef.getY(1.1), hedef.getZ(), 16, 0.3, 0.2, 0.3, 0.2);
						p.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.5F, 1.5F);
					}
				}
			}
			// Kılıç Yağmuru
			if (s.var("kilic_yagmuru")) {
				if (d.yagmur > 0 && simdi - d.yagmurSon > tick("kilic_yagmuru", "pencere")) yagmurBitir(st, d);
				if (d.yagmur == 0 && anaHazir(d, simdi)) {
					d.yagmur = (int) d("kilic_yagmuru", "vurus");
					anaBeklet(d, simdi, d("kilic_yagmuru", "bekleme"));
					int sure = tick("kilic_yagmuru", "pencere") * d.yagmur;
					st.geciciEkle("saldiriHizi", "run_yagmur", yakin ? d("kilic_yagmuru", "hizYakin") : d("kilic_yagmuru", "hizUzak"), sure, simdi);
					st.geciciEkle("saldiriHiziSiniri", "run_yagmur_sinir", d("kilic_yagmuru", "hizSiniri"), sure, simdi);
					st.sonrakiSaldiri = Math.min(st.sonrakiSaldiri, simdi + Math.max(4, Math.round(20 / st.saldiriHizi())));
				}
				if (d.yagmur > 0) {
					d.yagmurSon = simdi;
					d.yagmur--;
					double h = sv("kilic_yagmuru", "hasar", sv) + d("kilic_yagmuru", "bonusAdOrani") * st.bonusAd() + d("kilic_yagmuru", "apOrani") * st.ap();
					Hasar.procHasar(p, hedef, h, Hasar.Tur.GERCEK);
					p.level().sendParticles(ParticleTypes.SWEEP_ATTACK, hedef.getX(), hedef.getY(0.6), hedef.getZ(), 1, 0, 0, 0, 0);
					if (d.yagmur == 0) yagmurBitir(st, d);
				}
				d.yuk = d.yagmur;
			}
			// Ölümsüzün Kavrayışı
			if (s.var("olumsuz_kavrayis") && d.kavrayisDolu) {
				d.kavrayisDolu = false;
				d.kavrayisSayac = 0;
				double etki = yakin ? 1 : d("olumsuz_kavrayis", "uzakCarpani");
				Hasar.procHasar(p, hedef, p.getMaxHealth() * d("olumsuz_kavrayis", "maxCanHasar") * etki, Hasar.Tur.BUYU);
				Destek.iyilestir(p, (float) (p.getMaxHealth() * d("olumsuz_kavrayis", "maxCanIyilesme") * etki));
				d.kaliciCan += d("olumsuz_kavrayis", "kaliciCan") * etki;
				p.level().sendParticles(new DustParticleOptions(0x60D070, 1.2F), hedef.getX(), hedef.getY(0.6), hedef.getZ(), 14, 0.35, 0.4, 0.35, 0);
			}
			// Kalkan Darbesi
			if (s.var("kalkan_darbesi") && simdi <= d.kalkanDarbeBitis) {
				d.kalkanDarbeBitis = 0;
				double h = sv("kalkan_darbesi", "hasar", sv) + d("kalkan_darbesi", "bonusCanOrani") * st.bonusCan()
						+ d("kalkan_darbesi", "kalkanOrani") * d.kalkanDarbeMiktar;
				Hasar.procHasar(p, hedef, h, uyarlanir(p));
				p.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8F, 0.7F);
			}
		});
	}

	private static void yagmurBitir(Statlar st, Durum d) {
		d.yagmur = 0;
		st.geciciKaldir("run_yagmur");
		st.geciciKaldir("run_yagmur_sinir");
	}

	private static void yikim(ServerPlayer p, Statlar st, Durum d, LivingEntity kule, long simdi) {
		if (d.kuleId != kule.getId() || simdi - d.kuleSon > tick("yikim", "pencere")) d.kuleSayac = 0;
		d.kuleId = kule.getId();
		d.kuleSon = simdi;
		if (++d.kuleSayac < d("yikim", "vurus") || !hazirMi(d, "yikim", simdi)) return;
		d.kuleSayac = 0;
		beklet(d, "yikim", simdi, d("yikim", "bekleme"));
		boolean yakin = st.yakin();
		double h = yakin ? d("yikim", "yakinTaban") + d("yikim", "yakinCanOrani") * p.getMaxHealth()
				: d("yikim", "uzakTaban") + d("yikim", "uzakCanOrani") * p.getMaxHealth();
		Hasar.ver(p, kule, h, Hasar.Tur.FIZIKSEL, true);
		p.level().sendParticles(ParticleTypes.EXPLOSION, kule.getX(), kule.getY(0.5), kule.getZ(), 1, 0, 0, 0, 0);
	}

	// --- Katılım ve ölümler ---------------------------------------------------------------------------------

	/** Bir birimin ölümüne katıldı ({@link Katilim}). @param olduren son vuruşu bu oyuncu mu yaptı */
	public static void katilim(ServerPlayer p, LivingEntity olen, boolean olduren) {
		Statlar st = Hasar.statlar(p);
		if (st == null) return;
		Sayfa s = sayfa(p);
		if (s == null) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		int sv = st.seviye;
		// Ölü birim dusmanMi'den geçmez (canlı değil): takımla bak
		boolean samp = olen != p && sampiyon(olen) && !p.isAlliedTo(olen);
		boolean epik = olen instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar;
		boolean buyuk = olen instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || olen instanceof com.kuzencraft.sampiyonlar.mac.NehirYengeci;
		boolean minyon = olen instanceof com.kuzencraft.sampiyonlar.mac.Minyon;
		if (olduren && s.var("can_emme")) Destek.iyilestir(p, (float) sv("can_emme", "iyilesme", sv));
		// Efsane puanı
		JsonObject ep = veri().getAsJsonObject("efsanePuani");
		int puan = samp ? ep.get("sampiyon").getAsInt() : epik ? ep.get("epik").getAsInt()
				: olduren && buyuk ? ep.get("buyukCanavar").getAsInt() : olduren && minyon ? ep.get("minyon").getAsInt() : 0;
		d.efsanePuani += puan;
		if (!samp) return;
		if (s.var("zafer")) {
			Destek.iyilestir(p, (float) ((p.getMaxHealth() - p.getHealth()) * d("zafer", "eksikCanOrani") + p.getMaxHealth() * d("zafer", "maxCanOrani")));
			com.kuzencraft.sampiyonlar.mac.Dukkan.altinVer(p, (int) d("zafer", "altin"));
		}
		if (s.var("zihin") && st.veri.kaynak.bedelli()) st.mana = Math.min(st.maxMana(), st.mana + st.maxMana() * d("zihin", "katilimOrani"));
		// Doruk Büyüsü: ultinin kalan beklemesi %7 azalır
		if (s.var("yok_eden_kure")) {
			PlayerState ps = AbilityManager.durum(p);
			if (ps != null) ps.sayaclar[3] = (int) Math.round(ps.sayaclar[3] * (1 - d("yok_eden_kure", "iade")));
		}
		if (s.var("buyulu_ayakkabi")) d.ayakkabiKatilim++;
		if (s.var("hasat")) d.anaHazir = Math.min(d.anaHazir, simdi + tick("hasat", "katilimBekleme"));
		if (s.var("urkutucu_hatiralar")) d.hatira = (int) Math.min(d("urkutucu_hatiralar", "enFazla"), d.hatira + 1);
		if (s.var("askinlik") && sv >= d("askinlik", "katilimSeviye")) {
			PlayerState ps = AbilityManager.durum(p);
			if (ps != null) for (int i = 0; i < 3; i++) ps.sayaclar[i] = (int) Math.round(ps.sayaclar[i] * (1 - d("askinlik", "katilimOrani")));
		}
		// Ödül Avcısı yükü: her düşman şampiyona ilk katılım
		if (d.odulAvcisi.add(olen.getUUID()) && s.var("hazine_avcisi")) {
			int n = d.odulAvcisi.size();
			int altin = (int) Math.min(d("hazine_avcisi", "enFazla"), d("hazine_avcisi", "ilk") + d("hazine_avcisi", "artis") * (n - 1));
			com.kuzencraft.sampiyonlar.mac.Dukkan.altinVer(p, altin);
		}
	}

	private static void buyumeOlumu(LivingEntity olen) {
		if (DURUMLAR.isEmpty() || !(olen.level() instanceof ServerLevel level)) return;
		boolean canavar = olen instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || olen instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar
				|| olen instanceof com.kuzencraft.sampiyonlar.mac.NehirYengeci;
		boolean minyon = olen instanceof com.kuzencraft.sampiyonlar.mac.Minyon;
		if (!canavar && !minyon) return;
		double r = LolVeri.blok(d("asiri_buyume", "yaricap"));
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(olen) > r * r || !var(p, "asiri_buyume")) continue;
			if (minyon && p.isAlliedTo(olen)) continue; // ölü birim dusmanMi'den geçmez
			Durum d = durum(p);
			d.buyumeOlum++;
		}
	}

	// --- Kitle kontrol ------------------------------------------------------------------------------------------

	/** Bir canlıya kitle kontrol uygulandı ({@code KitleKontrol}). @param kaynak biliniyorsa (büyüleme, korku) uygulayan */
	public static void kitleKontrol(LivingEntity e, Entity kaynak, int tick, boolean hareketsiz) {
		if (sessiz > 0) return;
		// Sarsılmaz: kitle kontrol altındaki rün sahibi
		if (e instanceof ServerPlayer hp && var(hp, "sarsilmaz")) durum(hp).sarsilmazBitis = hp.level().getGameTime() + tick + tick("sarsilmaz", "sure");
		ServerPlayer sahip = kaynak instanceof ServerPlayer sp ? sp : baglam;
		long simdi = e.level().getGameTime();
		if (sahip == null) {
			Object[] son = SON_VURAN.get(e);
			if (son != null && (long) son[1] == simdi && e.level().getServer() != null) sahip = e.level().getServer().getPlayerList().getPlayer((UUID) son[0]);
		}
		if (sahip == null) {
			SAHIPSIZ_KK.put(e, new Kk(simdi, tick, hareketsiz));
			return;
		}
		kkUygula(sahip, e, tick, hareketsiz);
	}

	private static void kkUygula(ServerPlayer p, LivingEntity e, int sure, boolean hareketsiz) {
		Statlar st = Hasar.statlar(p);
		if (st == null || !dusmanSampiyon(p, e)) return;
		Sayfa s = sayfa(p);
		if (s == null) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		int sv = st.seviye;
		d.kendiKk.put(e.getId(), simdi + sure);
		if (s.var("yasam_pinari") && hazirMi(d, "yasam_pinari", simdi)) {
			beklet(d, "yasam_pinari", simdi, d("yasam_pinari", "bekleme"));
			double iy = sv("yasam_pinari", "iyilesme", sv) * (st.yakin() ? 1 : d("yasam_pinari", "uzakCarpani"));
			Destek.iyilestir(p, (float) iy);
			LivingEntity en = null;
			for (LivingEntity a : KitleKontrol.alandakiDostlar(p, p.position(), LolVeri.blok(d("yasam_pinari", "menzil")), 6)) {
				if (a == p || !sampiyon(a)) continue;
				if (en == null || a.getHealth() / a.getMaxHealth() < en.getHealth() / en.getMaxHealth()) en = a;
			}
			if (en != null) Destek.iyilestir(en, (float) iy);
		}
		if (!hareketsiz) return;
		if (s.var("artci_sarsinti") && anaHazir(d, simdi)) {
			anaBeklet(d, simdi, d("artci_sarsinti", "bekleme"));
			double sinir = sv("artci_sarsinti", "sinir", sv);
			int t = tick("artci_sarsinti", "sure");
			st.geciciEkle("zirh", "run_artci", Math.min(sinir, d("artci_sarsinti", "direncTaban") + d("artci_sarsinti", "bonusDirencOrani") * st.bonus("zirh")), t, simdi);
			st.geciciEkle("buyuDirenci", "run_artci_bd",
					Math.min(sinir, d("artci_sarsinti", "direncTaban") + d("artci_sarsinti", "bonusDirencOrani") * st.bonus("buyuDirenci")), t, simdi);
			double h = sv("artci_sarsinti", "hasar", sv) + d("artci_sarsinti", "bonusCanOrani") * st.bonusCan();
			BEKLEYENLER.add(new Bekleyen(p.getUUID(), p, simdi + t, ARTCI, h, p.position()));
			p.level().sendParticles(new DustParticleOptions(0x9AD86A, 1.4F), p.getX(), p.getY(0.5), p.getZ(), 20, 0.5, 0.6, 0.5, 0);
		}
		if (s.var("buzul") && anaHazir(d, simdi)) {
			anaBeklet(d, simdi, d("buzul", "bekleme"));
			double oran = d("buzul", "yavas") + d("buzul", "apYavas") * st.ap() / 100 + d("buzul", "adYavas") * st.bonusAd() / 100
					+ d("buzul", "gucYavas") * st.bonus("iyilestirmeGucu");
			long bitis = simdi + tick("buzul", "sure") + sure;
			List<LivingEntity> dostlar = new ArrayList<>();
			dostlar.add(p);
			for (LivingEntity a : KitleKontrol.alandakiDostlar(p, e.position(), LolVeri.blok(d("buzul", "menzil")), 6)) {
				if (a != p && sampiyon(a) && dostlar.size() < d("buzul", "isin")) dostlar.add(a);
			}
			for (LivingEntity a : dostlar) BOLGELER.add(new Bolge(p.getUUID(), p.level(), e.position(), a.position(), bitis, oran));
			p.level().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8F, 1.4F);
		}
	}

	// --- Diğer kancalar ---------------------------------------------------------------------------------------

	/** Atılma/sıçrama/ışınlanma (Ani Darbe). */
	public static void atildi(LivingEntity kim) {
		if (kim instanceof ServerPlayer p && var(p, "ani_darbe")) durum(p).atilma = p.level().getGameTime();
	}

	/** Sihirdar büyüsü kullanıldı (Bulut Pelerini). @param bekleme büyünün taban beklemesi (sn) */
	public static void buyuKullanildi(ServerPlayer p, double bekleme) {
		if (!var(p, "bulut_pelerini")) return;
		Statlar st = Hasar.statlar(p);
		double t = Math.min(1, bekleme / d("bulut_pelerini", "tamBekleme"));
		double oran = d("bulut_pelerini", "hizEnAz") + (d("bulut_pelerini", "hizEnFazla") - d("bulut_pelerini", "hizEnAz")) * t;
		st.geciciEkle("hareket", "run_bulut", oran, tick("bulut_pelerini", "sure"), p.level().getGameTime());
		p.level().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(0.2), p.getZ(), 10, 0.4, 0.1, 0.4, 0.02);
	}

	/** İyileştirme çarpanı (Canlandırma, Doruk Büyüsü): veren (yetenek bağlamı) ve alan tarafı. */
	public static double iyilestirmeCarpani(LivingEntity hedef) {
		return iyilestirmeCarpani(hedef, false);
	}

	/**
	 * Kalkan/iyileştirme çarpanı: Canlandırma (veren ve alan tarafı), Doruk Büyüsü (ultinin iyileştirmesi ve kalkanı %12; kendi
	 * kendini iyileştirme büyümez). @param kalkan kalkan mı
	 */
	public static double iyilestirmeCarpani(LivingEntity hedef, boolean kalkan) {
		double c = 1;
		boolean dusuk = hedef.getHealth() < hedef.getMaxHealth() * d("canlandirma", "dusukCanEsik");
		if (baglam != null && var(baglam, "canlandirma")) c *= 1 + d("canlandirma", "guc") + (dusuk ? d("canlandirma", "dusukCanEk") : 0);
		else if (baglam != hedef && var(hedef, "canlandirma") && dusuk) c *= 1 + d("canlandirma", "dusukCanEk");
		if (baglam != null && (kalkan || baglam != hedef) && var(baglam, "yok_eden_kure") && ultiBaglami(baglam)) c *= 1 + d("yok_eden_kure", "carpan");
		c *= AramDengesi.destekCarpani(com.kuzencraft.sampiyonlar.champion.Destek.verici, hedef, kalkan); // ARAM: denge + aura (klasikte 1)
		return c;
	}

	/** Bir canlı kalkan kazandı (Kalkan Darbesi; yetenekle dosta verildiyse Peri). @param miktar hedefin ölçeğinde */
	public static void kalkanVerildi(LivingEntity e, float miktar) {
		if (sessiz > 0) return;
		if (e instanceof ServerPlayer p && var(p, "kalkan_darbesi")) {
			Durum d = durum(p);
			d.kalkanDarbeBitis = p.level().getGameTime() + tick("kalkan_darbesi", "pencere");
			d.kalkanDarbeMiktar = miktar;
		}
		dostaPeri(e);
	}

	/** Bir canlı iyileştirildi (yetenekle dosta verildiyse Peri). */
	public static void iyilestirildi(LivingEntity e) {
		if (sessiz > 0) return;
		dostaPeri(e);
	}

	private static void dostaPeri(LivingEntity e) {
		ServerPlayer p = baglam;
		if (p == null || e == p || !sampiyon(e) || !KitleKontrol.dostMu(p, e) || !var(p, "peri")) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (simdi >= d.periDonus) periGonder(p, d, e, PERI_KALKAN, simdi);
	}

	private static void periGonder(ServerPlayer p, Durum d, LivingEntity hedef, int tur, long simdi) {
		Statlar st = Hasar.statlar(p);
		double mesafe = blokToLol(p.position().distanceTo(hedef.position()));
		int yol = (int) Math.max(1, Math.round(mesafe / d("peri", "hiz") * 20));
		d.periDonus = simdi + 2L * yol;
		d.anaHazir = d.periDonus;
		d.anaToplam = 2 * yol;
		int sv = st.seviye;
		double ek = d("peri", "apOrani") * st.ap() + d("peri", "bonusAdOrani") * st.bonusAd();
		double m = tur == PERI_HASAR ? sv("peri", "hasar", sv) + ek : sv("peri", "kalkan", sv) + ek;
		BEKLEYENLER.add(new Bekleyen(p.getUUID(), hedef, simdi + yol, tur, m, p.position()));
	}

	/** Dükkândan eşya alındı (Geri Ödeme). */
	public static void satinAlindi(ServerPlayer p, JsonObject esya) {
		if (!var(p, "geri_odeme") || !esya.has("tur") || !"efsanevi".equals(esya.get("tur").getAsString())) return;
		int geri = (int) Math.round(esya.get("altin").getAsInt() * d("geri_odeme", "oran"));
		com.kuzencraft.sampiyonlar.mac.Dukkan.altinVer(p, geri);
	}

	/** İksir içildi: hemen gelen oran (Zaman Büken Tonik; yoksa 0). */
	public static double iksirAnlik(ServerPlayer p) {
		return var(p, "zaman_tonigi") ? d("zaman_tonigi", "anlik") : 0;
	}

	/** Totem dolum süresi (Ürkütücü Hatıralar: hatıra başına totem hızı). */
	public static int totemDolumu(ServerPlayer p, int tick) {
		if (!var(p, "urkutucu_hatiralar")) return tick;
		double hiz = durum(p).hatira * d("urkutucu_hatiralar", "totemHizi");
		return (int) Math.round(tick * 100 / (100 + hiz));
	}

	// --- Totemler: Altıncı His, Derin Totem --------------------------------------------------------------------

	/** Altıncı His: takım → izlenen rakip totemler (varlık kimliği). */
	private static final Map<String, Set<Integer>> IZLENEN = new HashMap<>();
	/** Altıncı His (sv11): totem kimliği → {açıldığı takımın kodu, bitiş tick'i}. */
	private static final Map<Integer, Object[]> SEZILEN_ACIK = new HashMap<>();

	/**
	 * Derin Totem: diktiğin gizli totem rakip ormanındaysa (sv9'dan sonra nehirde de) +1 can ve ortalama seviyeye göre 45-150 sn
	 * ek ömür ({@code Totemler.koy} çağırır). @return totem derin mi
	 */
	public static boolean totemDikildi(ServerPlayer p, com.kuzencraft.sampiyonlar.mac.Totem t, int omur) {
		if (t.kontrol() || !var(p, "derin_totem")) return false;
		String takim = com.kuzencraft.sampiyonlar.champion.Takimlar.takimi(p);
		if (takim == null) return false;
		String rakip = com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI.equals(takim) ? com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI
				: com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI;
		ServerLevel l = p.level();
		boolean derin = com.kuzencraft.sampiyonlar.mac.VadiBolgesi.ormaninda(l.getServer(), l, t.position(), rakip, d("derin_totem", "mcKoridorYari"),
				d("derin_totem", "mcUsYaricap"))
				|| seviye(p) >= d("derin_totem", "nehirSeviye") && com.kuzencraft.sampiyonlar.mac.VadiBolgesi.nehirde(l, t.position());
		if (!derin) return false;
		double ort = com.kuzencraft.sampiyonlar.mac.Totemler.ortalamaSeviye(l.getServer());
		double ek = LolVeri.seviyeArasi(d("derin_totem", "ekSureSv1"), d("derin_totem", "ekSureSv18"), (int) Math.round(ort));
		com.kuzencraft.sampiyonlar.mac.Totemler.derinlestir(t, (int) d("derin_totem", "can"), omur + (int) Math.round(ek * 20));
		l.sendParticles(new DustParticleOptions(0x306030, 1.0F), t.getX(), t.getY() + 0.5, t.getZ(), 10, 0.2, 0.3, 0.2, 0);
		return true;
	}

	/** Altıncı His: menzildeki görünmeyen, takımın izlemediği rakip gizli totemi sez (takıma ping; sv11 sonrası 10 sn açığa). */
	private static void altinciHis(ServerPlayer p, Durum d, long simdi) {
		String takim = com.kuzencraft.sampiyonlar.mac.Mac.katilimciTakimi(p);
		if (takim == null || !hazirMi(d, "altinci_his", simdi)) return;
		double r = LolVeri.blok(d("altinci_his", "menzil"));
		Set<Integer> izlenen = IZLENEN.computeIfAbsent(takim, k -> new HashSet<>());
		com.kuzencraft.sampiyonlar.mac.Totem en = null;
		for (com.kuzencraft.sampiyonlar.mac.Totem t : com.kuzencraft.sampiyonlar.mac.Totemler.canli()) {
			if (t.kontrol() || takim.equals(t.takim()) || t.level() != p.level() || izlenen.contains(t.getId())) continue;
			if (com.kuzencraft.sampiyonlar.mac.Totemler.aciga(t, takim)) continue; // görülüyor: sezilecek bir şey yok
			if (t.distanceToSqr(p) > r * r || en != null && t.distanceToSqr(p) >= en.distanceToSqr(p)) continue;
			en = t;
		}
		if (en == null) return;
		beklet(d, "altinci_his", simdi, d("altinci_his", "bekleme"));
		izlenen.add(en.getId());
		if (seviye(p) >= d("altinci_his", "aciklamaSeviye")) {
			SEZILEN_ACIK.put(en.getId(), new Object[] {takim, simdi + tick("altinci_his", "aciklamaSure")});
		}
		// Takıma işaret: totem pingi (dünyada ve minimapte simge) + sohbet satırı; rakip bir şey almaz
		Component satir = Component.translatable("sampiyonlar.run_mesaj.altinci_his", p.getName()).withStyle(ChatFormatting.AQUA);
		for (ServerPlayer o : com.kuzencraft.sampiyonlar.mac.Pingler.alicilar(p.level().getServer(), takim)) {
			com.kuzencraft.sampiyonlar.champion.GorselEfekt.ping(o, en.position(), com.kuzencraft.sampiyonlar.mac.Pingler.TOTEM, -1, p.getId());
			o.sendSystemMessage(satir);
		}
	}

	/** Altıncı His (sv11): bu gizli totem bu takıma sezilip açılmış mı (10 sn)? ({@code Totemler.aciga}) */
	public static boolean sezildi(com.kuzencraft.sampiyonlar.mac.Totem t, String takim) {
		Object[] a = SEZILEN_ACIK.get(t.getId());
		return a != null && takim.equals(a[0]) && t.level().getGameTime() <= (long) a[1];
	}

	/** Testler: bu takım bu totemi izliyor mu (Altıncı His)? */
	public static boolean izleniyor(com.kuzencraft.sampiyonlar.mac.Totem t, String takim) {
		Set<Integer> s = IZLENEN.get(takim);
		return s != null && s.contains(t.getId());
	}

	// --- Dükkân: Büyülü Ayakkabı, Bisküvi, Üç İksir --------------------------------------------------------------

	/** Eşyanın rün tüketimi sayısı ({@code ekonomi/esyalar.json → <id>.iksir}). */
	private static double iksir(String esya, String k) {
		JsonObject e = LolVeri.esya(esya);
		JsonObject i = e == null ? null : e.getAsJsonObject("iksir");
		return i != null && i.has(k) ? i.get(k).getAsDouble() : 0;
	}

	/** Büyülü Ayakkabı: bedava çizmenin geleceği oyun tick'i (12:00, her katılım 45 sn erken). */
	public static int ayakkabiZamani(Durum d) {
		return (int) Math.round((d("buyulu_ayakkabi", "dakika") * 60 - d("buyulu_ayakkabi", "katilimSaniye") * d.ayakkabiKatilim) * 20);
	}

	/** Büyülü Ayakkabı: bedava çizme gelmeden çizme alınamaz. @return hata kodu ya da null ({@code Dukkan}) */
	public static String cizmeEngeli(ServerPlayer p) {
		if (!var(p, "buyulu_ayakkabi")) return null;
		Durum d = durum(p);
		if (d.ayakkabiVerildi) return null;
		int kalan = Math.max(0, ayakkabiZamani(d) - com.kuzencraft.sampiyonlar.mac.Mac.oyunSuresi()) / 20;
		return Ceviri.kod("sampiyonlar.run_mesaj.ayakkabi_bekle", String.format("%d:%02d", kalan / 60, kalan % 60));
	}

	private static boolean cizmesiVar(ServerPlayer p) {
		var ist = com.kuzencraft.sampiyonlar.mac.Mac.istatistik(p);
		if (ist == null) return false;
		for (String id : ist.esyalar) {
			JsonObject e = id == null || id.isEmpty() ? null : LolVeri.esya(id);
			if (e != null && "cizme".equals(e.get("tur").getAsString())) return true;
		}
		return false;
	}

	/** Maçta rünlerin verdiği eşyalar: hakların açılması, envanter doluyken bekletme, iksir süreleri. Ölüyken de işler. */
	private static void macEsyalari(ServerPlayer p, Statlar st, Durum d, Sayfa s, long simdi) {
		if (com.kuzencraft.sampiyonlar.mac.Mac.asama() != com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN || com.kuzencraft.sampiyonlar.mac.Mac.istatistik(p) == null
				|| simdi % 10 != 0) {
			return;
		}
		int t = com.kuzencraft.sampiyonlar.mac.Mac.oyunSuresi();
		if (s.var("biskuvi")) {
			int hak = (int) Math.min(d("biskuvi", "son") / d("biskuvi", "aralik"), t / (d("biskuvi", "aralik") * 20));
			while (d.biskuviVerilen < hak) {
				d.biskuviVerilen++;
				d.bekleyenEsya.add(run("biskuvi").get("esya").getAsString());
			}
		}
		if (s.var("kusursuz_zamanlama")) {
			var sv = run("kusursuz_zamanlama").getAsJsonArray("seviyeler");
			var es = run("kusursuz_zamanlama").getAsJsonArray("esyalar");
			while (d.tonikVerilen < sv.size() && st.seviye >= sv.get(d.tonikVerilen).getAsInt()) {
				d.bekleyenEsya.add(es.get(d.tonikVerilen).getAsString());
				d.tonikVerilen++;
			}
		}
		if (s.var("buyulu_ayakkabi") && !d.ayakkabiVerildi && t >= ayakkabiZamani(d)) {
			d.ayakkabiVerildi = true;
			d.bekleyenEsya.add(run("buyulu_ayakkabi").get("esya").getAsString());
		}
		for (Iterator<String> it = d.bekleyenEsya.iterator(); it.hasNext();) {
			String e = it.next();
			if (com.kuzencraft.sampiyonlar.mac.Dukkan.bedavaVer(p, e)) {
				it.remove();
			} else if (iksir(e, "puan") > 0) { // Beceri İksiri: envanter doluysa kendiliğinden içilir (wiki V25.11)
				it.remove();
				esyaKullan(p, e);
			}
		}
		// Açgözlülük İksiri bitti: altın
		if (d.acgozBitis >= 0 && simdi > d.acgozBitis) {
			d.acgozBitis = -1;
			com.kuzencraft.sampiyonlar.mac.Dukkan.altinVer(p, (int) iksir("acgozluluk_iksiri", "altin"));
		}
	}

	/** Rünlerin verdiği tüketimi kullan (Bisküvi, iksirler; {@code Dukkan.kullan}). @return hata kodu ya da null (kullanıldı) */
	public static String esyaKullan(ServerPlayer p, String id) {
		Statlar st = Hasar.statlar(p);
		if (st == null) return Ceviri.kod("sampiyonlar.dukkan.alinmaz");
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (iksir(id, "kaliciCan") > 0) { // Bisküvi: 5 sn iyileşme (eksik cana göre artar), kalıcı +30 azami can
			double oran = p.getHealth() / Math.max(1e-6, p.getMaxHealth());
			double artis = iksir(id, "enFazlaArtis") * Math.max(0, Math.min(1, (1 - oran) / (1 - iksir(id, "esik"))));
			double toplam = (iksir(id, "sabit") + iksir(id, "azamiCanOrani") * p.getMaxHealth()) * (1 + artis);
			int sure = (int) Math.round(iksir(id, "sure") * 20);
			double bas = simdi;
			for (double[] b : d.biskuviIyilesme) bas = Math.max(bas, b[1]); // sıradaki bisküvi öncekinin ardından
			d.biskuviIyilesme.add(new double[] {bas, bas + sure, toplam / sure});
			biskuviCani(p, st, d, iksir(id, "kaliciCan"));
			return null;
		}
		if (iksir(id, "isabet") > 0) {
			d.acgozBitis = simdi + Math.round(iksir(id, "sure") * 20);
			return null;
		}
		if (iksir(id, "guc") > 0) {
			d.gucBitis = simdi + Math.round(iksir(id, "sure") * 20);
			statGuncelle(p, st, d);
			return null;
		}
		if (iksir(id, "puan") > 0) {
			for (int i = 0; i < (int) iksir(id, "puan"); i++) st.puanVer(); // seviyeyi artırmaz, toplam derece sayısını aşmaz
			return null;
		}
		return Ceviri.kod("sampiyonlar.dukkan.alinmaz");
	}

	/** Satışı kalıcı rün etkisi veren eşya mı (Bisküvi)? Dükkân bu satışı geri alınamaz yapar. */
	public static boolean kaliciSatis(String id) {
		return id != null && !id.isEmpty() && iksir(id, "kaliciCan") > 0;
	}

	/** Dükkânda eşya satıldı: Bisküvi satınca da kalıcı +30 azami can. */
	public static void esyaSatildi(ServerPlayer p, String id) {
		if (iksir(id, "kaliciCan") <= 0 || Hasar.statlar(p) == null) return;
		biskuviCani(p, Hasar.statlar(p), durum(p), iksir(id, "kaliciCan"));
	}

	/** Bisküvinin kalıcı azami canı: mevcut can artmaz (wiki; eşya canında artar: {@link StatMotoru#uygula}). */
	private static void biskuviCani(ServerPlayer p, Statlar st, Durum d, double can) {
		float once = p.getHealth();
		d.biskuviCan += can;
		statGuncelle(p, st, d);
		StatMotoru.uygula(p, st);
		p.setHealth(Math.min(p.getMaxHealth(), once));
	}

	private static void biskuviTick(ServerPlayer p, Durum d, long simdi) {
		if (d.biskuviIyilesme.isEmpty()) return;
		for (Iterator<double[]> it = d.biskuviIyilesme.iterator(); it.hasNext();) {
			double[] b = it.next();
			if (simdi >= b[1]) {
				it.remove();
			} else if (simdi >= b[0]) {
				p.heal((float) b[2]);
			}
		}
	}

	// --- Mühürsüz Büyü Kitabı ----------------------------------------------------------------------------------

	/** Mühürsüz Büyü Kitabı: ilk değişimin oyun tick'i (6:00) ya da sonraki değişime kalan (tick); hazırsa 0. */
	public static long kitapKalan(ServerPlayer p) {
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		long ilk = Math.round(d("muhurlu_kitap", "ilk") * 20) - com.kuzencraft.sampiyonlar.mac.Mac.oyunSuresi();
		return Math.max(0, Math.max(ilk, d.kitapHazir - simdi));
	}

	/** Şu anki değişim beklemesi (sn): 270 − 25 × farklı büyü (en çok 6 kez). */
	public static double kitapBeklemesi(Durum d) {
		return d("muhurlu_kitap", "bekleme") - d("muhurlu_kitap", "azalma") * Math.min(d.kitapFarkli.size(), d("muhurlu_kitap", "enFazlaAzalma"));
	}

	/**
	 * Mühürsüz Büyü Kitabı: maçta U ekranından gelen büyü seçimi ({@code SihirdarBuyuleri.sec}). 6:00'dan sonra, savaş dışında
	 * (5 sn), Işınlanma kanalı yokken; takılı büyü ve son 3 seçim seçilemez. @return hata kodu ya da null (değişti)
	 */
	public static String kitapDegistir(ServerPlayer p, int yuva, String id) {
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		long kalan = kitapKalan(p);
		if (kalan > 0) return Ceviri.kod("sampiyonlar.run_mesaj.kitap_bekleme", String.format("%d:%02d", (kalan + 19) / 20 / 60, (kalan + 19) / 20 % 60));
		if (simdi - d.sonSavas < tick("muhurlu_kitap", "savasDisi") || com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.isinlaniyor(p)) {
			return Ceviri.kod("sampiyonlar.run_mesaj.kitap_savasta");
		}
		String[] takili = com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.takili(p);
		if (id.equals(takili[0]) || id.equals(takili[1])) return Ceviri.kod("sampiyonlar.run_mesaj.kitap_takili", Ceviri.ref("sampiyonlar.buyu." + id));
		if (d.kitapSon.contains(id)) return Ceviri.kod("sampiyonlar.run_mesaj.kitap_tekrar", Ceviri.ref("sampiyonlar.buyu." + id), (int) d("muhurlu_kitap", "tekrar"));
		com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.kitapTak(p, yuva, id, tick("muhurlu_kitap", "secimBekleme"));
		d.kitapSon.addLast(id);
		while (d.kitapSon.size() > d("muhurlu_kitap", "tekrar")) d.kitapSon.removeFirst();
		d.kitapFarkli.add(id);
		d.kitapDegisim++;
		if (id.equals("carpma")) { // Çarpma asıl büyülerde değil (takılıysa seçilemez): hasarı değişim sırasına göre
			var h = run("muhurlu_kitap").getAsJsonArray("carpmaHasari");
			d.kitapCarpma = h.get(Math.min(h.size(), d.kitapDegisim) - 1).getAsDouble();
		}
		d.kitapHazir = simdi + Math.round(kitapBeklemesi(d) * 20);
		d.anaHazir = d.kitapHazir;
		d.anaToplam = (int) (d.kitapHazir - simdi);
		d.yuk = d.kitapFarkli.size();
		p.sendOverlayMessage(Component.translatable("sampiyonlar.run_mesaj.kitap_degisti", Ceviri.buyuAdi(id)).withStyle(ChatFormatting.LIGHT_PURPLE));
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);
		return null;
	}

	/** Mühürsüz Büyü Kitabı: Çarpma asıl büyülerde yoksa hasarı değişim sayısına göre (600/600/1000); yoksa {@code varsayilan}. */
	public static double kitapCarpmaHasari(ServerPlayer p, double varsayilan) {
		Durum d = DURUMLAR.get(p.getUUID());
		return d != null && d.kitapCarpma > 0 && var(p, "muhurlu_kitap") ? d.kitapCarpma : varsayilan;
	}

	// --- Muhafız -------------------------------------------------------------------------------------------------

	private static void muhafizHasar(ServerPlayer hedef, float kayip, long simdi) {
		double r = LolVeri.blok(d("muhafiz", "yaricap"));
		for (ServerPlayer m : hedef.level().players()) {
			if (m.distanceToSqr(hedef) > r * r || !var(m, "muhafiz") || !(m == hedef || KitleKontrol.dostMu(m, hedef))) continue;
			Durum d = durum(m);
			if (!anaHazir(d, simdi)) continue;
			List<double[]> l = d.muhafiz.computeIfAbsent(hedef.getUUID(), k -> new ArrayList<>());
			l.add(new double[] {simdi, kayip});
			l.removeIf(x -> simdi - x[0] > tick("muhafiz", "pencere"));
			double t = 0;
			for (double[] x : l) t += x[1];
			int sv = seviye(m);
			if (t < sv("muhafiz", "esik", sv)) continue;
			l.clear();
			anaBeklet(d, simdi, sv("muhafiz", "bekleme", sv));
			Statlar st = Hasar.statlar(m);
			double k = sv("muhafiz", "kalkan", sv) + d("muhafiz", "apOrani") * st.ap() + d("muhafiz", "bonusCanOrani") * st.bonusCan();
			int sure = tick("muhafiz", "kalkanSure");
			Destek.kalkan(m, (float) k, sure, "run_muhafiz");
			if (hedef != m) Destek.kalkan(hedef, (float) k, sure, "run_muhafiz");
			m.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.0F, 1.4F);
			m.level().sendParticles(new DustParticleOptions(0x8ADCFF, 1.2F), hedef.getX(), hedef.getY(0.6), hedef.getZ(), 16, 0.4, 0.5, 0.4, 0);
		}
	}

	// --- Tick ---------------------------------------------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		// Korumasız END_SERVER_TICK: buradan çıkan istisna sunucuyu durdurur (Ar-Ge 9 Ç1/Ç3). Bir oyuncunun hatası
		// ötekileri, bir süreli kayıt döngüsünün hatası ötekileri durdurmaz.
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			HataKalkani.calistir("rün tick (" + p.getScoreboardName() + ")", () -> oyuncuDongusu(p));
		}
		korumali("rün: bekleyen etkiler", () -> bekleyenTick(server), BEKLEYENLER);
		korumali("rün: ölüm ateşi tutuşması", () -> ateslemeTick(server), ATES_ISABET);
		korumali("rün: ölüm ateşi yanması", () -> yanmaTick(server), YANMALAR);
		korumali("rün: buzul bölgeleri", () -> bolgeTick(server), BOLGELER);
		if (server.getTickCount() % 200 == 0) {
			SAHIPSIZ_KK.keySet().removeIf(e -> !e.isAlive());
			SON_VURAN.keySet().removeIf(e -> !e.isAlive());
		}
	}

	/** Süreli kayıt döngüsü: hata verirse loglanır ve liste boşaltılır (bozuk kayıt her tick yeniden patlamasın). */
	private static void korumali(String yer, Runnable is, java.util.Collection<?> kayitlar) {
		if (!HataKalkani.calistir(yer, is)) kayitlar.clear();
	}

	private static void oyuncuDongusu(ServerPlayer p) {
		Statlar st = Hasar.statlar(p);
		if (st == null) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		Sayfa s = sayfa(p);
		String dize = s == null ? "" : s.dize();
		if (!d.kurulu.equals(dize) || simdi % 5 == 0) {
			d.kurulu = dize;
			statGuncelle(p, st, d); // sayfa yoksa rün statları sıfırlanır
		}
		if (s == null) return;
		macEsyalari(p, st, d, s, simdi); // ölüyken de: bisküvi, iksir, bedava çizme
		if (s.ana.equals("muhurlu_kitap") && com.kuzencraft.sampiyonlar.mac.Mac.asama() == com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN) {
			long kalan = kitapKalan(p); // HUD: ilk değişime (6:00) ya da sonrakine kalan
			if (kalan > 0 && d.anaHazir - simdi != kalan) {
				if (d.kitapFarkli.isEmpty()) d.anaToplam = (int) Math.round(d("muhurlu_kitap", "ilk") * 20);
				d.anaHazir = simdi + kalan;
			}
		}
		if (!p.isAlive() || p.isSpectator()) return;
		oyuncuTick(p, st, d, s, simdi);
		if (simdi % 5 == 0) gonder(p, s, d, simdi);
	}

	private static void oyuncuTick(ServerPlayer p, Statlar st, Durum d, Sayfa s, long simdi) {
		// Çevik Ayak: yürümek enerji verir (24 birimde 1)
		if (s.var("cevik_ayak")) {
			Vec3 k = p.position();
			if (d.sonKonum != null && d.enerji < d("cevik_ayak", "enFazla")) {
				double yol = blokToLol(Math.hypot(k.x - d.sonKonum.x, k.z - d.sonKonum.z));
				if (yol < 200) d.enerji = Math.min(d("cevik_ayak", "enFazla"), d.enerji + yol / d("cevik_ayak", "hareketBirim"));
			}
			d.sonKonum = k;
			d.yuk = (int) d.enerji;
		}
		if (s.var("fatih") && simdi > d.fatihBitis && d.fatih > 0) d.fatih = d.yuk = 0;
		if (s.var("olumcul_tempo") && simdi > d.tempoBitis && d.tempo > 0) d.tempo = d.yuk = 0;
		if (s.var("kilic_yagmuru") && d.yagmur > 0 && simdi - d.yagmurSon > tick("kilic_yagmuru", "pencere")) {
			yagmurBitir(st, d);
			d.yuk = 0;
		}
		if (s.var("olumsuz_kavrayis") && !d.kavrayisDolu && savasta(d, simdi) && ++d.kavrayisSayac >= tick("olumsuz_kavrayis", "aralik")) {
			d.kavrayisDolu = true;
			p.level().sendParticles(new DustParticleOptions(0x60D070, 0.9F), p.getX(), p.getY(0.3), p.getZ(), 6, 0.3, 0.2, 0.3, 0);
		}
		if (s.var("olumsuz_kavrayis")) d.yuk = d.kavrayisDolu ? 1 : 0;
		if (s.var("hasat")) d.yuk = d.ruh;
		// Suda Yürüme: nehirde mi (çıkınca hız 1 sn'de azalır)
		if (s.var("suda_yurume")) {
			boolean n = com.kuzencraft.sampiyonlar.mac.VadiBolgesi.nehirde(p);
			if (d.nehirde && !n) d.nehirCikis = simdi;
			if (d.nehirde != n) {
				d.nehirde = n;
				statGuncelle(p, st, d);
			}
		}
		// Altıncı His: yakındaki görünmeyen rakip totem
		if (s.var("altinci_his") && simdi >= d.altinciTarama) {
			d.altinciTarama = simdi + Math.max(1, tick("altinci_his", "mcTarama"));
			altinciHis(p, d, simdi);
		}
		biskuviTick(p, d, simdi);
		// İkinci Nefes
		if (simdi <= d.ikinciNefesBitis && simdi % 20 == 0 && d.ikinciNefesTik > 0) p.heal((float) d.ikinciNefesTik);
		// Mana Akış Bandı: tam yükte 5 sn'de bir eksik mananın %1'i
		if (s.var("mana_bandi") && d.manaBandi >= d("mana_bandi", "enFazla") && simdi >= d.manaBandiSonraki) {
			d.manaBandiSonraki = simdi + tick("mana_bandi", "aralik");
			st.mana = Math.min(st.maxMana(), st.mana + (st.maxMana() - st.mana) * d("mana_bandi", "yenileme"));
		}
		// İlk Darbe: süre bitince biriken altın
		if (d.ilkDarbeAltin >= 1 && simdi > d.ilkDarbeBitis) {
			com.kuzencraft.sampiyonlar.mac.Dukkan.altinVer(p, (int) d.ilkDarbeAltin);
			d.ilkDarbeAltin = 0;
		}
		// Seri Saldırı açıklıkları: süresi geçenler
		if (simdi % 40 == 0) {
			d.aciklik.values().removeIf(t -> simdi > t);
			d.kendiKk.values().removeIf(t -> simdi > t);
		}
	}

	/** İlk Darbe: güçlenmiş hasarın altına dönen kısmı ({@code Hasar} çağırır). */
	public static void ilkDarbeHasari(ServerPlayer p, LivingEntity hedef, float kayip) {
		Durum d = DURUMLAR.get(p.getUUID());
		if (d == null || kayip <= 0 || p.level().getGameTime() > d.ilkDarbeBitis || !dusmanSampiyon(p, hedef) || !var(p, "ilk_darbe")) return;
		Statlar st = Hasar.statlar(p);
		double ek = Hasar.lolCan(hedef, kayip) * d("ilk_darbe", "carpan") / (1 + d("ilk_darbe", "carpan"));
		d.ilkDarbeAltin += ek * (st.yakin() ? d("ilk_darbe", "altinYakin") : d("ilk_darbe", "altinUzak"));
	}

	private static int seviye(LivingEntity e) {
		Statlar st = Hasar.statlar(e);
		return st == null ? 1 : st.seviye;
	}

	private static void bekleyenTick(MinecraftServer server) {
		if (BEKLEYENLER.isEmpty()) return;
		List<Bekleyen> vakti = new ArrayList<>();
		for (Iterator<Bekleyen> it = BEKLEYENLER.iterator(); it.hasNext();) {
			Bekleyen b = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(b.kaynak);
			if (p == null) {
				it.remove();
				continue;
			}
			long simdi = p.level().getGameTime();
			if (b.tur == PERI_HASAR || b.tur == PERI_KALKAN) {
				// Peri: kaynaktan hedefe uçan pembe iz
				double t = 1 - Math.max(0, b.zaman - simdi) / (double) Math.max(1, durum(p).anaToplam / 2);
				Vec3 a = b.konum.add(0, 1.6, 0), h = b.hedef.position().add(0, b.hedef.getBbHeight() * 0.7, 0);
				Vec3 n = a.lerp(h, Math.min(1, Math.max(0, t)));
				p.level().sendParticles(new DustParticleOptions(0xFFA0E0, 0.8F), n.x, n.y, n.z, 2, 0.05, 0.05, 0.05, 0);
			} else if (b.tur == KUYRUKLU && simdi < b.zaman) {
				double y = b.konum.y + (b.zaman - simdi) * 0.5;
				p.level().sendParticles(ParticleTypes.END_ROD, b.konum.x, y, b.konum.z, 2, 0.1, 0.1, 0.1, 0.01);
			}
			if (simdi >= b.zaman) {
				vakti.add(b);
				it.remove();
			}
		}
		for (Bekleyen b : vakti) {
			ServerPlayer p = server.getPlayerList().getPlayer(b.kaynak);
			ServerLevel level = p.level();
			switch (b.tur) {
				case PERI_HASAR -> {
					if (com.kuzencraft.sampiyonlar.mac.Mac.canliMi(b.hedef)) Hasar.procHasar(p, b.hedef, b.miktar, uyarlanir(p));
					level.sendParticles(new DustParticleOptions(0xFFA0E0, 1.2F), b.hedef.getX(), b.hedef.getY(0.7), b.hedef.getZ(), 10, 0.3, 0.3, 0.3, 0);
				}
				case PERI_KALKAN -> {
					if (com.kuzencraft.sampiyonlar.mac.Mac.canliMi(b.hedef)) sessizce(() -> Destek.kalkan(b.hedef, (float) b.miktar, tick("peri", "kalkanSure"), "run_peri"));
				}
				case KUYRUKLU -> {
					double r = LolVeri.blok(d("kuyruklu_yildiz", "yaricap")) + 0.4;
					for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, b.konum, r, 3)) {
						if (sampiyon(e)) Hasar.procHasar(p, e, b.miktar, uyarlanir(p));
					}
					level.sendParticles(ParticleTypes.FIREWORK, b.konum.x, b.konum.y + 0.3, b.konum.z, 25, 0.4, 0.2, 0.4, 0.15);
					level.playSound(null, b.konum.x, b.konum.y, b.konum.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.0F, 0.8F);
				}
				case KAVURMA -> {
					if (com.kuzencraft.sampiyonlar.mac.Mac.canliMi(b.hedef)) Hasar.procHasar(p, b.hedef, b.miktar, Hasar.Tur.BUYU);
					level.sendParticles(ParticleTypes.FLAME, b.hedef.getX(), b.hedef.getY(0.6), b.hedef.getZ(), 12, 0.3, 0.4, 0.3, 0.03);
				}
				case ARTCI -> {
					double r = LolVeri.blok(d("artci_sarsinti", "yaricap"));
					List<LivingEntity> l = KitleKontrol.alandakiDusmanlar(p, p.position(), r, 3);
					Hasar.proc(() -> {
						for (LivingEntity e : l) if (!(e instanceof Yapi)) Hasar.procHasar(p, e, b.miktar, Hasar.Tur.BUYU);
					});
					for (int i = 0; i < 20; i++) {
						double a = i * Math.PI / 10;
						level.sendParticles(ParticleTypes.EXPLOSION, p.getX() + Math.cos(a) * r * 0.7, p.getY() + 0.2, p.getZ() + Math.sin(a) * r * 0.7, 1, 0, 0, 0, 0);
					}
					level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.2F);
				}
				default -> {}
			}
		}
	}

	/** Ölüm Ateşi: bu tick'te yetenekle vurulanlar; aynı kaynaktan birden çok hedef = alan (kısa yanma). */
	private static void ateslemeTick(MinecraftServer server) {
		if (ATES_ISABET.isEmpty()) return;
		Map<ServerPlayer, List<LivingEntity>> gruplu = new HashMap<>();
		for (Object[] o : ATES_ISABET) {
			List<LivingEntity> l = gruplu.computeIfAbsent((ServerPlayer) o[0], k -> new ArrayList<>());
			if (!l.contains((LivingEntity) o[1])) l.add((LivingEntity) o[1]);
		}
		ATES_ISABET.clear();
		for (Map.Entry<ServerPlayer, List<LivingEntity>> en : gruplu.entrySet()) {
			ServerPlayer p = en.getKey();
			long simdi = p.level().getGameTime();
			int sure = en.getValue().size() > 1 ? tick("olum_atesi", "alanSure") : tick("olum_atesi", "tekSure");
			for (LivingEntity h : en.getValue()) {
				long bas = simdi;
				for (Iterator<Yanma> it = YANMALAR.iterator(); it.hasNext();) {
					Yanma y = it.next();
					if (y.hedef == h && y.kaynak.equals(p.getUUID())) {
						if (simdi <= y.bitis) bas = y.baslangic; // sürüyorsa artış süresi korunur
						it.remove();
					}
				}
				YANMALAR.add(new Yanma(p.getUUID(), h, bas, simdi + sure));
			}
		}
	}

	private static void yanmaTick(MinecraftServer server) {
		if (YANMALAR.isEmpty()) return;
		List<Runnable> isler = new ArrayList<>();
		for (Iterator<Yanma> it = YANMALAR.iterator(); it.hasNext();) {
			Yanma y = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(y.kaynak);
			long simdi = y.hedef.level().getGameTime();
			if (p == null || !com.kuzencraft.sampiyonlar.mac.Mac.canliMi(y.hedef) || simdi > y.bitis) {
				it.remove();
				continue;
			}
			if (y.hedef.level() instanceof ServerLevel level && simdi % 4 == 0) {
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, y.hedef.getX(), y.hedef.getY(0.5), y.hedef.getZ(), 2, 0.25, 0.4, 0.25, 0.01);
			}
			if (simdi == y.baslangic || (simdi - y.baslangic) % 20 != 0) continue;
			Statlar st = Hasar.statlar(p);
			if (st == null) { // kaynak çevrimiçi ama artık şampiyonsuz (şampiyonu bıraktı): yanma düşer
				it.remove();
				continue;
			}
			double h = sv("olum_atesi", "tik", st.seviye) + d("olum_atesi", "apOrani") * st.ap() + d("olum_atesi", "bonusAdOrani") * st.bonusAd();
			if (simdi - y.baslangic > tick("olum_atesi", "artisSonra")) h *= 1 + d("olum_atesi", "artis");
			double hh = h;
			isler.add(() -> Hasar.procHasar(p, y.hedef, hh, Hasar.Tur.BUYU));
		}
		isler.forEach(Runnable::run);
	}

	private static boolean icinde(Bolge b, Vec3 n) {
		Vec3 ab = b.b.subtract(b.a);
		double uz = ab.lengthSqr();
		double t = uz < 1e-6 ? 0 : Math.max(0, Math.min(1, n.subtract(b.a).dot(ab) / uz));
		Vec3 en = b.a.add(ab.scale(t));
		return Math.hypot(n.x - en.x, n.z - en.z) <= d("buzul", "genislik") && Math.abs(n.y - en.y) < 3;
	}

	private static void bolgeTick(MinecraftServer server) {
		if (BOLGELER.isEmpty()) return;
		for (Iterator<Bolge> it = BOLGELER.iterator(); it.hasNext();) {
			Bolge b = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(b.sahip);
			long simdi = b.level.getGameTime();
			if (p == null || simdi > b.bitis) {
				it.remove();
				continue;
			}
			if (simdi % 4 == 0) {
				double uz = b.a.distanceTo(b.b);
				for (double t = 0; t <= uz; t += 0.8) {
					Vec3 n = b.a.lerp(b.b, uz < 1e-6 ? 0 : t / uz);
					b.level.sendParticles(ParticleTypes.SNOWFLAKE, n.x, n.y + 0.15, n.z, 1, 0.3, 0.02, 0.3, 0);
				}
			}
			if (simdi % 5 != 0) continue;
			Vec3 orta = b.a.lerp(b.b, 0.5);
			double r = b.a.distanceTo(b.b) / 2 + d("buzul", "genislik") + 1;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, orta, r, 3)) {
				if (!icinde(b, e.position())) continue;
				sessizce(() -> KitleKontrol.yavaslat(e, 10, b.oran));
			}
		}
	}

	// --- Statlar ---------------------------------------------------------------------------------------------

	/** Rünlerin süreli bonus anahtarları (sayfa değişince silinir). */
	private static final String[] SURELI = {"run_tempo", "run_yagmur", "run_yagmur_sinir", "run_cevik", "run_akin", "run_akin_direnc", "run_bulut",
			"run_artci", "run_artci_bd"};

	private static final String[] ANAHTAR_STATLAR = {"ad", "ap", "saldiriHizi", "yetenekHizi", "temelYetenekHizi", "ultiYetenekHizi", "hareket",
			"hareketDuz", "can", "sebatC", "yavaslamaDirenci", "canCalma", "zirh", "buyuDirenci", "iyilestirmeGucu", "sihirdarBuyuHizi", "mana"};

	/** Rün sayfasından gelen kalıcı statlar ("run" anahtarıyla); her 5 tick'te yeniden. */
	static void statGuncelle(ServerPlayer p, Statlar st, Durum d) {
		for (String k : ANAHTAR_STATLAR) st.kaliciAyarla(k, "run", 0);
		Sayfa s = sayfa(p);
		if (s == null) return;
		Map<String, Double> m = new HashMap<>();
		double guc = 0;
		int sv = st.seviye;
		long simdi = p.level().getGameTime();
		// Stat parçaları
		for (String id : s.parca) {
			JsonObject x = parca(id);
			if (x == null) continue;
			if (x.has("guc")) guc += x.get("guc").getAsDouble();
			if (x.has("saldiriHizi")) m.merge("saldiriHizi", x.get("saldiriHizi").getAsDouble(), Double::sum);
			if (x.has("yetenekHizi")) m.merge("yetenekHizi", x.get("yetenekHizi").getAsDouble(), Double::sum);
			if (x.has("hareket")) m.merge("hareket", x.get("hareket").getAsDouble(), Double::sum);
			if (x.has("can")) m.merge("can", x.get("can").getAsDouble(), Double::sum);
			if (x.has("canSv1")) m.merge("can", LolVeri.seviyeArasi(x.get("canSv1").getAsDouble(), x.get("canSv18").getAsDouble(), sv), Double::sum);
			if (x.has("sebat")) m.merge("sebatC", x.get("sebat").getAsDouble(), Double::sum);
			if (x.has("yavaslamaDirenci")) m.merge("yavaslamaDirenci", x.get("yavaslamaDirenci").getAsDouble(), Double::sum);
		}
		// Efsane yükleri
		int efsane = d.efsanePuani / veri().getAsJsonObject("efsanePuani").get("yuk").getAsInt();
		if (s.var("efsane_cabukluk")) {
			int y = (int) Math.min(d("efsane_cabukluk", "enFazla"), efsane);
			m.merge("saldiriHizi", d("efsane_cabukluk", "taban") + d("efsane_cabukluk", "yukBasi") * y, Double::sum);
		}
		if (s.var("efsane_hiz")) m.merge("temelYetenekHizi", d("efsane_hiz", "yukBasi") * Math.min(d("efsane_hiz", "enFazla"), efsane), Double::sum);
		if (s.var("efsane_soy")) {
			int y = (int) Math.min(d("efsane_soy", "enFazla"), efsane);
			m.merge("canCalma", d("efsane_soy", "yukBasi") * y, Double::sum);
			if (y >= d("efsane_soy", "enFazla")) m.merge("can", d("efsane_soy", "tamCan"), Double::sum);
		}
		// Fatih yükleri (doğrudan SG/YG)
		double fatihAd = 0, fatihAp = 0;
		if (s.var("fatih") && d.fatih > 0 && simdi <= d.fatihBitis) {
			fatihAd = d.fatih * sv("fatih", "ad", sv);
			fatihAp = d.fatih * sv("fatih", "ap", sv);
		}
		if (s.var("mutlak_odak") && p.getHealth() > p.getMaxHealth() * d("mutlak_odak", "canEsik")) guc += sv("mutlak_odak", "ap", sv);
		if (s.var("firtina_toplama") && com.kuzencraft.sampiyonlar.mac.Mac.asama() == com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN) {
			int n = (int) (com.kuzencraft.sampiyonlar.mac.Mac.oyunSuresi() / 20.0 / d("firtina_toplama", "aralik"));
			guc += d("firtina_toplama", "birim") * n * (n + 1) / 2.0;
		}
		if (s.var("askinlik")) {
			if (sv >= 5) m.merge("yetenekHizi", d("askinlik", "sv5"), Double::sum);
			if (sv >= 8) m.merge("yetenekHizi", d("askinlik", "sv8"), Double::sum);
		}
		if (s.var("her_ise_yarar")) {
			int farkli = farkliStatSayisi(p);
			m.merge("yetenekHizi", d("her_ise_yarar", "yukBasi") * farkli, Double::sum);
			if (farkli >= d("her_ise_yarar", "esik2")) guc += d("her_ise_yarar", "guc2");
			else if (farkli >= d("her_ise_yarar", "esik1")) guc += d("her_ise_yarar", "guc1");
		}
		int avci = d.odulAvcisi.size();
		if (s.var("nihai_avci")) m.merge("ultiYetenekHizi", d("nihai_avci", "taban") + d("nihai_avci", "yukBasi") * avci, Double::sum);
		if (s.var("amansiz_avci") && !savasta(d, simdi)) m.merge("hareketDuz", d("amansiz_avci", "yukBasi") * avci, Double::sum);
		if (s.var("kozmik_icgoru")) m.merge("sihirdarBuyuHizi", d("kozmik_icgoru", "buyuHizi"), Double::sum);
		// Suda Yürüme: nehirde +10 hareket hızı (çıkınca 1 sn'de azalır) ve 13-30 uyarlanır güç
		if (s.var("suda_yurume")) {
			double azal = d.nehirde ? 1 : Math.max(0, 1 - (simdi - d.nehirCikis) / (d("suda_yurume", "azalma") * 20));
			if (azal > 0) m.merge("hareketDuz", d("suda_yurume", "hareket") * azal, Double::sum);
			if (d.nehirde) guc += sv("suda_yurume", "guc", sv);
		}
		// Büyülü Ayakkabı: çizmelerin +10 hareket hızı
		if (s.var("buyulu_ayakkabi") && cizmesiVar(p)) m.merge("hareketDuz", d("buyulu_ayakkabi", "hareket"), Double::sum);
		// Bisküvi: kalıcı azami can; Güç İksiri: 25 uyarlanır güç
		if (d.biskuviCan > 0) m.merge("can", d.biskuviCan, Double::sum);
		if (simdi <= d.gucBitis) guc += iksir("guc_iksiri", "guc");
		if (s.var("canlandirma")) m.merge("iyilestirmeGucu", d("canlandirma", "guc"), Double::sum);
		if (s.var("mana_bandi")) m.merge("mana", d.manaBandi, Double::sum);
		if (s.var("olumsuz_kavrayis")) m.merge("can", d.kaliciCan, Double::sum);
		if (s.var("asiri_buyume")) m.merge("can", d("asiri_buyume", "can") * Math.floor(Math.min(d.buyumeOlum, d("asiri_buyume", "tam")) / d("asiri_buyume", "olum")), Double::sum);
		if (s.var("sarsilmaz") && (simdi <= d.sarsilmazBitis || kisitliMi(p))) {
			m.merge("zirh", d("sarsilmaz", "zirh"), Double::sum);
			m.merge("buyuDirenci", d("sarsilmaz", "buyuDirenci"), Double::sum);
		}
		// Yaklaşma Hızı: kısıtlı düşman şampiyona doğru
		if (s.var("yaklasma_hizi")) {
			double hiz = yaklasma(p, d, simdi);
			if (hiz > 0) m.merge("hareket", hiz, Double::sum);
		}
		for (Map.Entry<String, Double> e : m.entrySet()) st.kaliciAyarla(e.getKey(), "run", e.getValue());
		// Uyarlanır güç: rün katkısı olmadan bonus SG ≥ YG ise SG (1 güç = 0.6 SG)
		boolean sg;
		double ad0 = st.bonusAd(), ap0 = st.ap();
		if (Math.abs(ad0 - ap0) < 1e-6) sg = !buyucuMu(p);
		else sg = ad0 > ap0;
		if (sg) st.kaliciAyarla("ad", "run", guc * veri().get("uyarlanirSg").getAsDouble() + fatihAd);
		else st.kaliciAyarla("ap", "run", guc + fatihAp);
		// Oranlı olanlar en son (diğer bonuslar üstüne)
		if (s.var("suratlilik")) {
			double digerleri = st.bonus("hareket");
			st.kaliciAyarla("hareket", "run", m.getOrDefault("hareket", 0.0) + d("suratlilik", "hareket") + d("suratlilik", "etkinlik") * digerleri);
		}
		if (s.var("asiri_buyume") && d.buyumeOlum >= d("asiri_buyume", "tam")) {
			st.kaliciAyarla("can", "run", m.getOrDefault("can", 0.0) + d("asiri_buyume", "tamOran") * st.maxCan());
		}
		if (s.var("kondisyon") && com.kuzencraft.sampiyonlar.mac.Mac.asama() == com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN
				&& com.kuzencraft.sampiyonlar.mac.Mac.oyunSuresi() >= d("kondisyon", "dakika") * 60 * 20) {
			double z = m.getOrDefault("zirh", 0.0) + d("kondisyon", "zirh");
			double b = m.getOrDefault("buyuDirenci", 0.0) + d("kondisyon", "buyuDirenci");
			st.kaliciAyarla("zirh", "run", z);
			st.kaliciAyarla("buyuDirenci", "run", b);
			st.kaliciAyarla("zirh", "run", z + d("kondisyon", "yuzde") * st.zirh());
			st.kaliciAyarla("buyuDirenci", "run", b + d("kondisyon", "yuzde") * st.buyuDirenci());
		}
	}

	private static double yaklasma(ServerPlayer p, Durum d, long simdi) {
		Vec3 hiz = p.getDeltaMovement();
		if (hiz.horizontalDistanceSqr() < 1e-4) return 0;
		double en = 0;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, p.position(), LolVeri.blok(d("yaklasma_hizi", "menzil")), 6)) {
			if (!sampiyon(e) || !kisitliMi(e)) continue;
			Vec3 yon = e.position().subtract(p.position());
			if (yon.x * hiz.x + yon.z * hiz.z <= 0) continue;
			Long k = d.kendiKk.get(e.getId());
			en = Math.max(en, k != null && simdi <= k ? d("yaklasma_hizi", "kendiHiz") : d("yaklasma_hizi", "hiz"));
		}
		return en;
	}

	private static int farkliStatSayisi(ServerPlayer p) {
		var ist = com.kuzencraft.sampiyonlar.mac.Mac.istatistik(p);
		if (ist == null) return 0;
		Set<String> statlar = new HashSet<>();
		for (String id : ist.esyalar) {
			JsonObject e = id == null || id.isEmpty() ? null : LolVeri.esya(id);
			if (e != null && e.has("statlar")) statlar.addAll(e.getAsJsonObject("statlar").keySet());
		}
		return statlar.size();
	}

	// --- HUD -------------------------------------------------------------------------------------------------

	private static void gonder(ServerPlayer p, Sayfa s, Durum d, long simdi) {
		if (!ServerPlayNetworking.canSend(p, RunDurumPayload.TYPE)) return;
		int kalan = (int) Math.max(0, d.anaHazir - simdi);
		boolean aktif = s.ana.equals("ilk_darbe") && simdi <= d.ilkDarbeBitis
				|| s.ana.equals("kilic_yagmuru") && d.yagmur > 0
				|| s.ana.equals("olumsuz_kavrayis") && d.kavrayisDolu
				|| s.ana.equals("cevik_ayak") && d.enerji >= d("cevik_ayak", "enFazla")
				|| s.ana.equals("fatih") && d.fatih >= d("fatih", "enFazla")
				|| s.ana.equals("muhurlu_kitap") && com.kuzencraft.sampiyonlar.mac.Mac.asama() == com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN && kalan == 0
						&& simdi - d.sonSavas >= tick("muhurlu_kitap", "savasDisi");
		ServerPlayNetworking.send(p, new RunDurumPayload(s.ana, s.ikincilAgac(), kalan, Math.max(1, d.anaToplam), d.yuk, aktif));
	}

	/** Seçim değişince oyuncuya bilgi. */
	public static void bildir(ServerPlayer p) {
		Sayfa s = sayfa(p);
		if (s == null) return;
		p.sendSystemMessage(Component.translatable("sampiyonlar.run_mesaj.secili", Ceviri.runAdi(s.ana), Ceviri.runAgaciAdi(s.ikincilAgac()))
				.withStyle(ChatFormatting.AQUA));
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Runler", Runler::hepsiniTemizle); com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("Runler.oneriKapali", () -> oneriKapali = Boolean.getBoolean("sampiyonlar.runOneriKapali")); } // sıfırlama defteri
}

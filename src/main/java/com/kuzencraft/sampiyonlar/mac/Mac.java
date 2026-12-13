package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Ayarlar;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Gorsel;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.MacModuPayload;
import com.kuzencraft.sampiyonlar.network.MacPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.TabloPayload;
import com.kuzencraft.sampiyonlar.network.SecimDurumPayload;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.stat.Deneyim;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Sihirdar Vadisi maçı (Faz 3A): takımlar, şampiyon seçimi, ölüm/yeniden doğma, skor, zafer.
 * <p>
 * Aşamalar: BEKLEME → ({@code /vadi baslat}) SECIM (önce yasaklama, sonra seçim) → OYUN → (bir takım hedef öldürmeye ulaşınca) BITTI → BEKLEME.
 * Katılımcılar: mavi ya da kırmızı takımdaki çevrimiçi oyuncular. Bir sunucuda aynı anda tek maç olur.
 */
public final class Mac {
	public enum Asama { BEKLEME, SECIM, OYUN, BITTI }

	/** Oyuncu başı maç istatistiği. */
	public static final class Istatistik {
		public String takim;
		public String ad;
		public int oldurme, olum, asist;
		/** Ölüyse yeniden doğmaya kalan tick (0 = canlı). */
		public int oluSure;
		/** Faz 3D (ekonomi) dolduracak: seviye, minyon (son vuruş), altın, eşyalar. */
		public int seviye = 1, minyon, altin;
		/** Pasif altının küsuratı (yarım saniyede 1.02). */
		public double altinKesir;
		/** Canavar CS'inin küsuratı ({@link Mac#canavarCs}: küçük yırtıcı 0.4, küçük kaya 0.25). */
		public double canavarCsKesir;
		/** Son bilinen rol ({@link Roller}; "" = yok): Tab sırası çevrimdışıyken de korunur. */
		public String rol = "";
		/** Ödül birikimi ({@link Odul}): artıysa 100 tampon + kapatma altını, eksiyse tabandan düşülen. */
		public double odulBirikim, odulBekleyen;
		public int sonSampiyonSavasi = Integer.MIN_VALUE / 2;
		/** Eşya yuvalarındaki adet (iksir yığını). */
		public final int[] adetler = new int[TabloPayload.ESYA_YUVASI];
		public final List<String> esyalar = new ArrayList<>(Collections.nCopies(TabloPayload.ESYA_YUVASI, ""));
		/** Görev yuvası açık mı (Alt rol görevi tamamlandı: çizme {@link TabloPayload#GOREV_YUVASI} dizininde durur; {@link Dukkan#gorevYuvasiAc}). */
		public boolean gorevYuvasi;
		/** Şampiyon seçimi: karta tıklanan (takım görür) ve "Kilitle"ye basıldı mı. */
		public String onSecim = "";
		public boolean kilitli;
		/** Yasaklama aşaması: karta tıklanan (ön yasak) ve kilitlenen yasak. */
		public String yasak = "";
		public boolean yasakKilitli;
		/** Maç sonu ekranı ({@link MacSonu}): şampiyonlara verilen / alınan hasar ve iyileştirme + kalkan (LoL birimi). */
		public double sampiyonHasari, alinanHasar, iyilestirme;
		public int totemKoyulan, totemKirilan;
		/**
		 * Seçimde düşmüş, maç onsuz başladı: girişte şampiyon (kilitlediği, ön seçimi ya da rastgele), seviye 1, hazırlık ve
		 * üsse ışınlanma ({@link Mac#gecKatil}). Başlangıç altını maç başında verildi.
		 */
		public boolean gecGelecek;
	}


	private static Asama asama = Asama.BEKLEME;
	private static int sayac;
	private static int oyunSuresi;
	private static int maviSkor, kirmiziSkor;
	private static String kazanan;
	/** Maç nexus yıkılarak mı bitti (teslim de nexus'u yıkar, sayılır; {@code /vadi bitir} ve iptal sayılmaz): maç verisi yalnız böyle biten maçta gider ({@link MacVerisi}). */
	private static boolean nexusIleBitti;
	private static final Map<UUID, Istatistik> ISTAT = new LinkedHashMap<>();
	/** kurban → (saldıran → son hasar tick'i) */
	private static final Map<UUID, Map<UUID, Integer>> HASAR = new HashMap<>();
	private static final Map<UUID, GameType> ESKI_MOD = new HashMap<>();
	/**
	 * Maç öncesi oyun modunun kalıcı kopyası (oyuncu verisine yazılır; {@link VadiBoyutu#DONUS} gibi). {@link #ESKI_MOD} bellekte:
	 * sunucu maç sürerken kapanırsa kaybolur ve oyuncu ADVENTURE/SPECTATOR kalırdı (M4). Maç sonunda silinir; kalmışsa girişte
	 * {@link #oncekiModaDon}.
	 */
	public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<GameType> ONCEKI_MOD =
			net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.<GameType>builder()
					.persistent(GameType.CODEC)
					.copyOnDeath()
					.buildAndRegister(Sampiyonlar.id("mac_oncesi_mod"));
	/** Maçın kapattığı konum çubuğu oyun kuralının maçtan önceki değeri (null = maç dokunmadı). */
	private static Boolean eskiKonumCubugu;
	/** Bu maçta "maç yok" durumu bir kez gönderilmiş maç dışı oyuncular (U5; nesneye bağlı: yeniden bağlanan yeniden alır). */
	private static final Set<ServerPlayer> MAC_DISI = Collections.newSetFromMap(new java.util.WeakHashMap<>());
	private static boolean bosHudGonder;
	private static Nexus maviNexus, kirmiziNexus;
	private static int maviUyari = -1000, kirmiziUyari = -1000;
	/**
	 * LoL seçimli maç: seçimden önce her oyuncu bir şampiyon yasaklar (iki takıma da kapanır). Yasaklama aşaması
	 * {@code macYasakSuresi} > 0 ve katılımcı sayısı {@code macYasakEnAzOyuncu}'dan az değilse olur.
	 */
	private static boolean yasakAsamasi;
	private static final Set<String> YASAKLI = new java.util.LinkedHashSet<>();
	/**
	 * Sıralı seçim (Ar-Ge 23 A12, LoL Draft Pick 1-2-2-2-2-1): seçim turları; her tur aynı anda seçen kadro üyeleri
	 * ({@code mac.json → secimSirasi}, mavi önce; takım içinde insanlar önce, sonra botlar). {@link #tur} şimdiki turun sırası.
	 */
	private static final List<List<UUID>> TURLAR = new ArrayList<>();
	private static int tur = -1;
	/** Seçim turları bitti, LoL "Finalization" (son hazırlık): rün/büyü düzeni ve takım içi takas. */
	private static boolean sonlandirma;
	/** Testler ({@link #secimSayaci}): süre dolunca kalan bütün turlar hemen kilitlenir, son hazırlık atlanır. */
	private static boolean hizliBitir;
	/** Kilitlenme sırası (kadro UUID'leri; testler turların sırasını bununla doğrular). */
	private static final List<UUID> KILIT_SIRASI = new ArrayList<>();
	/** Testler: true iken botlar sırası gelse de kendiliğinden seçmez (süre dolunca yine otomatik kilitlenir). */
	public static boolean testBotlarBekler;

	private Mac() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Mac::tick);
		ServerLivingEntityEvents.ALLOW_DEATH.register(Mac::olumIzni);
		YapiYikimi.init();
		EjderBolgesi.init(); // ejderha bölgesi / Baron çukuru blokları: çökmeden sonra açılışta geri
		VadiBoyutu.init();
		HaritaKoruma.init();
		HaritaOnarim.init();
		NexusEngeli.init();
		com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlaniSunucu.init(); // Vadi alanı paketi ve mob kuralı (Ar-Ge 13)
		YenidenBaglanma.init();
		com.kuzencraft.sampiyonlar.mac.kalkan.Kalkan.init(); // Vadi kalkanı (Ar-Ge 14): kadronun eşya kasası, stat/etki arındırma
		com.kuzencraft.sampiyonlar.mac.kalkan.BinmeKalkani.init(); // maçta yalnız modun varlıklarına binilir (G3-7)
		com.kuzencraft.sampiyonlar.mac.kalkan.BlokEtkilesimi.init(); // maçta başka modların blok etkileşimleri susar (G3-7)
		Izleyiciler.init(); // maç sürerken kadro dışı oyuncu yalnız izler
		Minyonlar.init(); // maç bölgesi bileti (kayıt defteri donmadan) + eski sürümden kalan zorlanmış parçalar
		Dukkan.init();
		SecimTakasi.init(); // A14: seçimin son hazırlığında takım içi şampiyon takası
		// Sıfırlama defteri (H13): maç başı/sonu ve sunucu duruşunda bütün kayıtlı statik durumlar (MacDurumu)
		MacDurumu.init();
		MacDurumu.kaydet("Mac", MacDurumu.DUNYA, null, null, b -> {
			sifirlaVeri();
			konumCubugunuGeriYaz(b.server()); // maç sürerken kapanan sunucu: kural dünyaya "kapalı" yazılmasın
		});
		MacDurumu.kaydet("Mac.objektif", OBJEKTIF_GIDEN::temizle);
		MacDurumu.kanca("Mac.testBotlarBekler", () -> testBotlarBekler = false);
		com.kuzencraft.sampiyonlar.champion.MacTemizligi.kaydet(); // şampiyon izleri (oyuncu durumları, yoldaşlar)
	}

	// --- Sorgular ------------------------------------------------------------------------------

	/** Maçın başından beri geçen tick (minyon zamanlaması ve saldırı kaydı için). */
	public static int oyunSuresi() {
		return oyunSuresi;
	}

	/** Testler için: oyun saatini ileri al (dalga/yükseltme zamanlamasını denemek). */
	public static void oyunSuresiAyarla(int tick) {
		oyunSuresi = tick;
	}

	public static Asama asama() {
		return asama;
	}

	/**
	 * Lobi: oyuncu mavi ya da kırmızı takımda mı (scoreboard takımı)? Takımlar maç bitince silinmez (arka arkaya maçlar aynı
	 * takımlarla kurulur), bu yüzden bu <b>maçın kadrosu değildir</b>: yalnız kadroyu kuran yer ({@link #baslat}) ve takıma
	 * katılma sorar. Oyun kuralları {@link #katilimciMi} sorar.
	 */
	public static boolean takimdaMi(ServerPlayer p) {
		String t = Takimlar.takimi(p);
		return Takimlar.MAVI.equals(t) || Takimlar.KIRMIZI.equals(t);
	}

	/** Lobide takımı olan çevrimiçi oyuncular ({@link #takimdaMi}). */
	public static List<ServerPlayer> takimdakiler(MinecraftServer server) {
		List<ServerPlayer> l = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (takimdaMi(p)) l.add(p);
		}
		return l;
	}

	/**
	 * Oyun kurallarının sorduğu tek yüklem: bu oyuncu savaşan taraflardan birinde mi (hedef alınır, yapıya vurur, altın/TP
	 * alır, takımının sisini görür...)? Maç yokken (kum havuzu) takımdaki her oyuncu; maç kurulunca (seçimden maç sonuna
	 * kadar) yalnız {@code /vadi baslat} anında kilitlenen kadrodakiler ({@code ISTAT}). Önceki maçtan takımı kalmış ya da
	 * sonradan takıma eklenmiş oyuncu süren maçta katılımcı değildir (M1): takımsız izleyici gibi davranılır.
	 * <p>{@link #mactaMi} daha dardır (maç sürüyor ve kadroda): "şu an bir maçın içinde mi" soran komutlar ve yeniden bağlanma içindir.
	 */
	public static boolean katilimciMi(ServerPlayer p) {
		return takimdaMi(p) && (asama == Asama.BEKLEME || ISTAT.containsKey(p.getUUID()));
	}

	public static List<ServerPlayer> katilimcilar(MinecraftServer server) {
		List<ServerPlayer> l = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (katilimciMi(p)) l.add(p);
		}
		return l;
	}

	/** Savaşan tarafın takımı: {@link #katilimciMi} ise mavi/kırmızı, değilse null (takımı olsa da bu maçın oyuncusu değil). */
	public static String katilimciTakimi(ServerPlayer p) {
		return katilimciMi(p) ? Takimlar.takimi(p) : null;
	}

	/**
	 * Maç paketlerinin (HUD, Tab, maç sonu ekranı) alıcısı mı: bu maçın kadrosunda ya da maçın oynandığı dünyada (izleyici).
	 * Başka dünyadaki maç dışı oyuncuya maç durumu gitmez (U5); harita ana dünyadaysa oradaki herkes izleyici sayılır.
	 */
	public static boolean macIlgilisi(ServerPlayer p) {
		return ISTAT.containsKey(p.getUUID()) || com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.macAlaninda(p);
	}

	public static int skor(String takim) {
		return Takimlar.MAVI.equals(takim) ? maviSkor : kirmiziSkor;
	}

	public static Istatistik istatistik(ServerPlayer p) {
		return ISTAT.get(p.getUUID());
	}

	/**
	 * Canavar kesmek CS'e eklenir (LoL wiki: her canavarın "CS" ödülü; json {@code cs}). Büyükler 4 (Mavi/Kızıl, Kurbağa,
	 * yengeç, ejderha, Kadim, Baron, Gözcü), kamp üyeleri kesirli (kamp toplamı 4: kızıl yırtıcı 2 + 5×0.4, büyük kurt 2 +
	 * 2×1, kadim kaya 2 + kaya 0.5 + küçük kayalar 0.25), larva 2. Küsurat birikir, tabloda tam kısmı görünür.
	 */
	public static void canavarCs(ServerPlayer p, com.google.gson.JsonObject veri) {
		Istatistik s = p == null || veri == null || !veri.has("cs") ? null : istatistik(p);
		if (s == null) return;
		s.canavarCsKesir += veri.get("cs").getAsDouble();
		int tam = (int) Math.floor(s.canavarCsKesir + 1e-6);
		s.minyon += tam;
		s.canavarCsKesir -= tam;
	}

	/** Maçtaki bütün oyuncuların istatistikleri (çevrimdışı olanlar dahil; pasif altın onlara da işler). */
	static java.util.Collection<Istatistik> istatistikler() {
		return ISTAT.values();
	}

	/** Maç katılımcıları UUID ile (çevrimdışılar dahil; salt okunur). Teslim oylaması seçmenleri buradan bulur. */
	static Map<UUID, Istatistik> kayitlar() {
		return Collections.unmodifiableMap(ISTAT);
	}

	/** Maçtaki oyuncular UUID'leriyle (maç sonu tablosu). */
	static java.util.Collection<Map.Entry<UUID, Istatistik>> istatistikGirdileri() {
		return ISTAT.entrySet();
	}

	/** Çevrimdışı oyuncunun istatistiği de (yeniden bağlanma). */
	public static Istatistik istatistikUuid(UUID u) {
		return ISTAT.get(u);
	}

	public static String kazanan() {
		return kazanan;
	}

	/** Son maç nexus yıkılarak mı bitti (maç bitip sıfırlanana kadar). */
	public static boolean nexusIleBitti() {
		return nexusIleBitti;
	}

	/**
	 * Bu oyuncu süren (ya da yeni biten) bir maçın kadrosunda mı? (Vadiye giriş/çıkış komutları, yeniden bağlanma, teslim.)
	 * Seçim aşaması {@link #secimde}; oyun kuralları (hedef, hasar, ödül) maç dışında da çalıştığı için {@link #katilimciMi} sorar.
	 */
	public static boolean mactaMi(ServerPlayer p) {
		return (asama == Asama.OYUN || asama == Asama.BITTI) && ISTAT.containsKey(p.getUUID());
	}

	public static boolean oluMu(ServerPlayer p) {
		Istatistik s = ISTAT.get(p.getUUID());
		return asama == Asama.OYUN && s != null && s.oluSure > 0;
	}

	/** Ölü oyuncunun yeniden doğmasına kalan saniye (yukarı yuvarlı; ölü değilse 0). */
	public static int dogmaSaniye(ServerPlayer p) {
		Istatistik s = ISTAT.get(p.getUUID());
		return asama == Asama.OYUN && s != null && s.oluSure > 0 ? (s.oluSure + 19) / 20 : 0;
	}

	/**
	 * Şampiyon seçimi / bırakma / takım değişikliği maç kurallarına uyuyor mu?
	 * @param c seçilecek şampiyon (null = bırakma)
	 * @return hata mesajı ya da izin varsa null
	 */
	public static String secimKontrol(ServerPlayer p, Champion c) {
		if (!katilimciMi(p)) return null;
		if (asama == Asama.OYUN || asama == Asama.BITTI) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.secim_mesaj.macta_degismez");
		Istatistik ist = ISTAT.get(p.getUUID());
		if (asama == Asama.SECIM && ist != null && AramSecimi.etkin()) return AramSecimi.kontrol(p, c); // ARAM: kart / kulübe kuralı
		if (asama == Asama.SECIM && ist != null && ist.kilitli) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.secim_mesaj.kilitledin_bekle");
		if (yasakAsamasinda() && ist != null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.secim_mesaj.once_yasak");
		if (asama == Asama.SECIM && c != null && YASAKLI.contains(c.id())) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.secim_mesaj.yasakli", com.kuzencraft.sampiyonlar.Ceviri.sampiyon(c));
		if (asama == Asama.SECIM && c != null) {
			for (ServerPlayer d : katilimcilar(p.level().getServer())) {
				if (d != p && Takimlar.takimi(d).equals(Takimlar.takimi(p)) && c.id().equals(d.getAttached(Sampiyonlar.SECILI_SAMPIYON))) {
					return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.secim_mesaj.secildi", com.kuzencraft.sampiyonlar.Ceviri.sampiyon(c), d.getScoreboardName());
				}
			}
			// A13: LoL Draft Pick'te bir şampiyon maçta bir kez (rakibin kilitlediği de alınamaz)
			if (rakipKilitledi(p, c.id())) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.secim.rakip_secti", com.kuzencraft.sampiyonlar.Ceviri.sampiyon(c));
			// A12: kilitleme yalnız sırası gelene (ön seçim her zaman serbest)
			if (ISTAT.containsKey(p.getUUID()) && !siradaMi(p)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.secim.sira_degil");
		}
		return null;
	}

	// --- Sıralı seçim (Ar-Ge 23 A12-A13) ----------------------------------------------------------------

	/** Sırası gelmiş mi (seçim turlarında ve şimdiki turun üyesi)? */
	public static boolean siradaMi(ServerPlayer p) {
		return asama == Asama.SECIM && !yasakAsamasi && !sonlandirma && tur >= 0 && tur < TURLAR.size() && TURLAR.get(tur).contains(p.getUUID());
	}

	/** Seçim turları bitti, son hazırlıkta mı (LoL Finalization)? */
	public static boolean sonlandirmada() {
		return asama == Asama.SECIM && sonlandirma;
	}

	/** Bu şampiyonu rakip takımdan biri kilitledi mi? */
	public static boolean rakipKilitledi(ServerPlayer p, String id) {
		String takim = Takimlar.takimi(p);
		for (Map.Entry<UUID, Istatistik> en : ISTAT.entrySet()) {
			Istatistik s = en.getValue();
			if (en.getKey().equals(p.getUUID()) || !s.kilitli || Objects.equals(takim, s.takim)) continue;
			if (id.equals(s.onSecim)) return true;
		}
		return false;
	}

	/** Maçta kimsenin alamayacağı şampiyonlar: yasaklılar + kilitlenmiş bütün şampiyonlar (iki takım; {@code haric} hariç). */
	public static Set<String> kapaliSampiyonlar(ServerPlayer haric) {
		Set<String> l = new HashSet<>(YASAKLI);
		for (Map.Entry<UUID, Istatistik> en : ISTAT.entrySet()) {
			if (haric != null && en.getKey().equals(haric.getUUID())) continue;
			if (en.getValue().kilitli && !en.getValue().onSecim.isEmpty()) l.add(en.getValue().onSecim);
		}
		return l;
	}

	/**
	 * Botun seçemeyeceği şampiyonlar: {@link #kapaliSampiyonlar} + insanların (iki takım) ön seçimleri. Bot, insanın oynamak
	 * istediğini kapmasın (F32 ve 21 Kasım geri bildirimi 14; LoL'de bot yok, insan rakip ön seçimi görmez: bu yalnız bot nezaketi).
	 */
	public static Set<String> botKapali(ServerPlayer bot) {
		Set<String> l = kapaliSampiyonlar(bot);
		for (Map.Entry<UUID, Istatistik> en : ISTAT.entrySet()) {
			ServerPlayer p = bot.level().getServer().getPlayerList().getPlayer(en.getKey());
			if (p != null && !(p instanceof Bot) && !en.getValue().onSecim.isEmpty()) l.add(en.getValue().onSecim);
		}
		return l;
	}

	/** Seçim turları: her tur, aynı anda seçenlerin takımı ve kadro sırası (testler; boş = tur yok). */
	public static List<List<UUID>> turlar() {
		List<List<UUID>> l = new ArrayList<>();
		for (List<UUID> t : TURLAR) l.add(List.copyOf(t));
		return l;
	}

	/** Şimdiki turun sırası (0'dan; tur yoksa -1). */
	public static int tur() {
		return tur;
	}

	/** Kilitlenme sırası (testler). */
	public static List<UUID> kilitSirasi() {
		return List.copyOf(KILIT_SIRASI);
	}

	/** Oyuncunun seçim sırası (1..10, iki takım birlikte; LoL'deki seçim numarası); turlarda yoksa 0. */
	private static int secimNumarasi(UUID u) {
		int n = 0;
		for (List<UUID> t : TURLAR) {
			for (UUID v : t) {
				n++;
				if (v.equals(u)) return n;
			}
		}
		return 0;
	}

	/**
	 * Turları kurar: {@code secimSirasi} (LoL 1-2-2-2-2-1) mavi takımdan başlayıp takımlar arasında gidip gelir; takım içinde
	 * kadro sırası, insanlar önce (botlar insanın istediğini kapmasın: 21 Kasım geri bildirimi 14). Eksik takımda boş kalan
	 * tur atlanır; düzen yetmezse artanlar sonda birer tur.
	 */
	private static void turlariKur(MinecraftServer server) {
		TURLAR.clear();
		KILIT_SIRASI.clear();
		tur = -1;
		Map<String, List<UUID>> takim = new HashMap<>();
		for (String t : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			List<UUID> insan = new ArrayList<>(), bot = new ArrayList<>();
			for (Map.Entry<UUID, Istatistik> en : ISTAT.entrySet()) {
				if (!t.equals(en.getValue().takim)) continue;
				(server.getPlayerList().getPlayer(en.getKey()) instanceof Bot ? bot : insan).add(en.getKey());
			}
			insan.addAll(bot);
			takim.put(t, insan);
		}
		int[] sira = {0, 0};
		int taraf = 0; // 0 = mavi (LoL: mavi takım ilk seçer)
		String[] adlar = {Takimlar.MAVI, Takimlar.KIRMIZI};
		for (com.google.gson.JsonElement e : LolVeri.mac().getAsJsonArray("secimSirasi")) {
			List<UUID> l = takim.get(adlar[taraf]);
			List<UUID> t = new ArrayList<>();
			for (int k = 0; k < e.getAsInt() && sira[taraf] < l.size(); k++) t.add(l.get(sira[taraf]++));
			if (!t.isEmpty()) TURLAR.add(t);
			taraf = 1 - taraf;
		}
		for (int i = 0; i < 2; i++) {
			List<UUID> l = takim.get(adlar[i]);
			while (sira[i] < l.size()) TURLAR.add(new ArrayList<>(List.of(l.get(sira[i]++))));
		}
	}

	/** Bir sonraki tura geçer (kimsesi kalmayan / herkesi kilitli turları atlar); turlar bittiyse son hazırlık başlar. */
	private static void turaGec(MinecraftServer server) {
		while (++tur < TURLAR.size() && turTamam(server, tur)) {}
		if (tur >= TURLAR.size()) {
			sonlandirmaBaslat(server);
			return;
		}
		sayac = Math.max(1, (int) Math.round(LolVeri.mac("secimTuruSuresi") * 20));
		secimDurumGonder(server);
	}

	/** Turdaki çevrimiçi herkes kilitledi mi (çevrimdışı olan beklenmez: girişte {@link #gecKatil} şampiyon verir)? */
	private static boolean turTamam(MinecraftServer server, int i) {
		for (UUID u : TURLAR.get(i)) {
			ServerPlayer p = server.getPlayerList().getPlayer(u);
			Istatistik s = ISTAT.get(u);
			if (p != null && s != null && (!s.kilitli || p.getAttached(Sampiyonlar.SECILI_SAMPIYON) == null)) return false;
		}
		return true;
	}

	/**
	 * Son hazırlık (LoL Finalization, {@code sonlandirmaSuresi}): takas yalnız burada. Takas edebilecek kimse yoksa (hiçbir
	 * takımda insan + en az iki kişi yok) yalnız {@code mcSonBekleme} sn (son seçimi görsünler).
	 */
	private static void sonlandirmaBaslat(MinecraftServer server) {
		sonlandirma = true;
		if (hizliBitir) { // testler (secimSayaci): son hazırlık atlanır
			sayac = 1;
			return;
		}
		boolean takasOlur = false;
		for (String t : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			int kisi = 0;
			boolean insan = false;
			for (ServerPlayer p : katilimcilar(server)) {
				if (!t.equals(Takimlar.takimi(p))) continue;
				kisi++;
				insan |= !(p instanceof Bot);
			}
			takasOlur |= insan && kisi >= 2;
		}
		double sn = takasOlur ? LolVeri.mac("sonlandirmaSuresi") : LolVeri.mac("mcSonBekleme");
		sayac = Math.max(1, (int) Math.round(sn * 20));
		if (takasOlur) duyur(server, Component.translatable("sampiyonlar.secim.sonlandirma_basladi", (int) Math.round(sn)).withStyle(ChatFormatting.GOLD));
		secimDurumGonder(server);
	}

	/** Seçim aşamasının yasaklama bölümünde mi? */
	public static boolean yasakAsamasinda() {
		return asama == Asama.SECIM && yasakAsamasi;
	}

	/** Bu maçta yasaklanan şampiyonlar (iki takım). */
	public static Set<String> yasaklilar() {
		return java.util.Collections.unmodifiableSet(YASAKLI);
	}

	/** Bu katılımcı yasaklama yapıyor mu? (Seçim ekranındaki tıklama / kilit yasaklamaya gider.) */
	public static boolean yasakta(ServerPlayer p) {
		return yasakAsamasinda() && ISTAT.containsKey(p.getUUID());
	}

	/** Yasaklama: karta tıklama (kilit = false) ön yasak, Kilitle (kilit = true) kesin yasak. @return hata mesajı ya da null */
	public static String yasakla(ServerPlayer p, String id, boolean kilit) {
		Istatistik s = ISTAT.get(p.getUUID());
		if (!yasakAsamasinda() || s == null) return null;
		if (s.yasakKilitli) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.secim_mesaj.yasak_kilitli");
		Champion c = id.isEmpty() ? null : ChampionRegistry.get(id);
		if (c != null) {
			for (ServerPlayer d : katilimcilar(p.level().getServer())) {
				Istatistik ds = ISTAT.get(d.getUUID());
				if (d != p && ds != null && ds.yasakKilitli && c.id().equals(ds.yasak) && Takimlar.takimi(d).equals(Takimlar.takimi(p))) {
					return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.secim_mesaj.zaten_yasakli", com.kuzencraft.sampiyonlar.Ceviri.sampiyon(c), d.getScoreboardName());
				}
			}
		}
		s.yasak = c == null ? "" : c.id();
		if (kilit) {
			s.yasakKilitli = true;
			p.sendSystemMessage((c == null ? Component.translatable("sampiyonlar.mac.yasak_yok") : Component.translatable("sampiyonlar.mac.yasaklandi", com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(c)))
					.withStyle(ChatFormatting.RED));
		}
		secimDurumGonder(p.level().getServer());
		return null;
	}

	/**
	 * Bot şampiyonunu seçebilir mi: yalnız sırası gelince (A12, LoL sıralı seçim). İnsan önce kuralı (21 Kasım geri
	 * bildirimi 14) turların kuruluşunda: takım içinde insanlar önce seçer ({@link #turlariKur}).
	 */
	public static boolean botSecebilir(ServerPlayer bot) {
		return !testBotlarBekler && siradaMi(bot);
	}

	/** Maçın şampiyon seçimindeki bir katılımcı mı? (Seçim ekranında ön seçim / kilitleme ayrımı burada geçerli.) */
	public static boolean secimde(ServerPlayer p) {
		return asama == Asama.SECIM && ISTAT.containsKey(p.getUUID());
	}

	/** Karta tıklama: ön seçim (takım arkadaşları görür, şampiyon verilmez). @return hata mesajı ya da null */
	public static String onSecimYap(ServerPlayer p, String id) {
		Istatistik s = ISTAT.get(p.getUUID());
		if (asama != Asama.SECIM || s == null) return null;
		if (AramSecimi.etkin()) { // ARAM: karta tıklamak şampiyonu alır (ön seçim yok)
			com.kuzencraft.sampiyonlar.network.ModNetworking.sec(p, id);
			return null;
		}
		if (s.kilitli) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.secim_mesaj.kilitledin");
		if (yasakAsamasi) return yasakla(p, id, false);
		Champion c = id.isEmpty() ? null : ChampionRegistry.get(id);
		if (c != null && YASAKLI.contains(c.id())) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.secim_mesaj.yasakli", com.kuzencraft.sampiyonlar.Ceviri.sampiyon(c));
		if (c != null && rakipKilitledi(p, c.id())) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.secim.rakip_secti", com.kuzencraft.sampiyonlar.Ceviri.sampiyon(c));
		String kilitleyen = c == null ? null : kilitleyen(p, c.id());
		if (kilitleyen != null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.secim_mesaj.kilitlendi", com.kuzencraft.sampiyonlar.Ceviri.sampiyon(c), kilitleyen);
		s.onSecim = c == null ? "" : c.id();
		secimDurumGonder(p.level().getServer());
		return null;
	}

	/** Kilitle: şampiyon verildi ({@code ModNetworking.sec}); seçim bitene kadar değişmez. */
	public static void kilitlendi(ServerPlayer p, String id) {
		Istatistik s = ISTAT.get(p.getUUID());
		if (asama != Asama.SECIM || s == null) return;
		if (AramSecimi.etkin()) AramSecimi.secildi(p, id); // ARAM: kalan kartlar / eski şampiyon kulübeye
		if (!s.kilitli) KILIT_SIRASI.add(p.getUUID());
		s.kilitli = true;
		s.onSecim = id;
		secimDurumGonder(p.level().getServer());
	}

	/** Bu şampiyonu kilitleyen takım arkadaşının adı (yoksa null). */
	private static String kilitleyen(ServerPlayer p, String id) {
		for (ServerPlayer d : katilimcilar(p.level().getServer())) {
			if (d != p && Takimlar.takimi(d).equals(Takimlar.takimi(p)) && id.equals(d.getAttached(Sampiyonlar.SECILI_SAMPIYON))) {
				return d.getScoreboardName();
			}
		}
		return null;
	}

	/** Seçim aşamasında şimdiki bölümün (tur / son hazırlık / yasak) kalan süresi (tick; seçimde değilse 0). */
	public static int secimKalanTick() {
		if (asama == Asama.SECIM && AramSecimi.etkin()) return AramSecimi.kalanTick();
		return asama == Asama.SECIM ? sayac : 0;
	}

	/** Seçim durumunu hemen yollar ({@link SecimTakasi}: takas olunca). */
	public static void secimDurumuGonder(MinecraftServer server) {
		if (asama == Asama.SECIM) secimDurumGonder(server);
	}

	/** Seçimdeki herkese iki takımın seçim durumunu (rakibinkini süzerek) ve kalan süreyi yollar. */
	private static void secimDurumGonder(MinecraftServer server) {
		for (ServerPlayer p : katilimcilar(server)) {
			if (ServerPlayNetworking.canSend(p, SecimDurumPayload.TYPE)) ServerPlayNetworking.send(p, secimDurumu(p));
		}
	}

	/**
	 * Bir katılımcının göreceği seçim durumu. Kendi takımı: ön seçim / kilitli şampiyon ve yasaklar. Rakip (A13): yalnız
	 * kilitlediği şampiyon ve LoL'deki gibi sırası gelmişken üzerinde durduğu şampiyon (wiki Team drafting: "During a player's
	 * turn to pick, their selections are visible to the enemy team as well."); sırası gelmemişken ön seçimi ve yasak aşamasında
	 * yasakları gitmez. Satırlar seçim sırasıyla.
	 */
	public static SecimDurumPayload secimDurumu(ServerPlayer p) {
		MinecraftServer server = p.level().getServer();
		List<ServerPlayer> oyuncular = new ArrayList<>(katilimcilar(server));
		oyuncular.sort(java.util.Comparator.comparingInt(d -> {
			int n = secimNumarasi(d.getUUID());
			return n == 0 ? Integer.MAX_VALUE : n;
		}));
		int kalan = (secimKalanTick() + 19) / 20;
		boolean aram = AramSecimi.etkin();
		String benim = Takimlar.takimi(p);
		List<SecimDurumPayload.Satir> satirlar = new ArrayList<>(), rakipler = new ArrayList<>();
		for (ServerPlayer d : oyuncular) {
			Istatistik s = ISTAT.get(d.getUUID());
			if (s == null) continue;
			boolean dost = Objects.equals(Takimlar.takimi(d), benim);
			String secili = d.getAttached(Sampiyonlar.SECILI_SAMPIYON);
			int no = secimNumarasi(d.getUUID());
			boolean sirada = siradaMi(d);
			if (yasakAsamasi) {
				if (dost) satirlar.add(new SecimDurumPayload.Satir(d.getScoreboardName(), s.yasak, s.yasakKilitli, no, false));
				else rakipler.add(new SecimDurumPayload.Satir(d.getScoreboardName(), "", false, no, false));
				continue;
			}
			String sampiyon = s.kilitli && secili != null ? secili : s.onSecim;
			if (aram && !dost) { // ARAM: rakibin seçimi görünmez
				rakipler.add(new SecimDurumPayload.Satir(d.getScoreboardName(), "", false, 0, false));
				continue;
			}
			if (dost) satirlar.add(new SecimDurumPayload.Satir(d.getScoreboardName(), sampiyon, s.kilitli, no, sirada));
			else rakipler.add(new SecimDurumPayload.Satir(d.getScoreboardName(), s.kilitli || sirada ? sampiyon : "", s.kilitli, no, sirada));
		}
		// A14: yalnız kendi takas istekleri (rakip ve takım arkadaşları görmez)
		Object[] gelen = SecimTakasi.gelen(p), giden = SecimTakasi.giden(p);
		int takasKalan = !((String) gelen[0]).isEmpty() ? (int) gelen[1] : (int) giden[1];
		if (aram) {
			return new SecimDurumPayload(kalan, satirlar, false, List.of(), rakipler, AramSecimi.evre() == AramSecimi.Evre.SONLANDIRMA, "", "", 0,
					true, AramSecimi.kartlar(p.getUUID()), AramSecimi.kulubeDurumu(p), AramSecimi.beklemeSn(p));
		}
		return new SecimDurumPayload(kalan, satirlar, yasakAsamasi, List.copyOf(YASAKLI), rakipler, sonlandirma, (String) gelen[0], (String) giden[0], takasKalan,
				false, List.of(), List.of(), 0);
	}

	/**
	 * Testler için: seçimin bitmesine kalan süreyi ayarlar (tick). Seçim turlarındaysa süre dolunca kalan bütün turlar
	 * hemen kilitlenir (ön seçim ya da rastgele) ve son hazırlık atlanır; yasakta ve son hazırlıkta yalnız o bölümü bitirir.
	 */
	public static void secimSayaci(int tick) {
		if (asama != Asama.SECIM) return;
		if (AramSecimi.etkin()) {
			AramSecimi.testSayaci(tick);
			return;
		}
		if (!yasakAsamasi && !sonlandirma) hizliBitir = true;
		sayac = tick;
	}

	/** Testler için: yalnız şimdiki seçim turunun (ya da son hazırlığın) kalan süresini ayarlar (tick). */
	public static void turSayaci(int tick) {
		if (asama == Asama.SECIM) sayac = tick;
	}

	/** Takıma katılma / ayrılma serbest mi? */
	public static String takimKontrol() {
		return asama == Asama.BEKLEME ? null : com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.mac.takim_degismez");
	}

	// --- Başlat / bitir --------------------------------------------------------------------------

	/** @return hata mesajı ya da null */
	public static String baslat(MinecraftServer server) {
		if (asama != Asama.BEKLEME) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.mac.zaten_suruyor", asama);
		VadiNoktalari n = VadiNoktalari.get(server);
		if (!n.hazir()) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.mac.us_yok");
		// Kadro burada kilitlenir (M1): şu an takımda olan çevrimiçi oyuncular. Sonradan giren, eski takımı kalmış oyuncu eklenmez.
		List<ServerPlayer> oyuncular = takimdakiler(server);
		if (oyuncular.size() < Math.max(1, Ayarlar.get().macEnAzOyuncu)) {
			return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.mac.oyuncu_yok", oyuncular.size(), Ayarlar.get().macEnAzOyuncu);
		}
		for (String t : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			// /vadi katil sınırı çevrimiçi oyuncuları sayar; eski takımıyla sonradan giren 6. oyuncu burada yakalanır
			int kisi = Botlar.takimdakiler(server, t).size();
			if (kisi > Botlar.TAKIM_BOYU) {
				return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.mac.takim_kalabalik", com.kuzencraft.sampiyonlar.Ceviri.ref("sampiyonlar.takim." + t), kisi, Botlar.TAKIM_BOYU);
			}
		}
		sifirlaVeri();
		MacModu.macaBasla(); // maç modu (klasik / ARAM) burada kilitlenir; ARAM katmanı sayıları değiştirir (Ar-Ge 26 aşama 4)
		// Vanilla konum çubuğu (oyuncuları hotbarın altında yuvarlak gösterir) LoL'de yok ve görüşü bozar: maçta kapalı,
		// maç bitince sunucunun kendi ayarına döner (M4)
		var kurallar = server.getGameRules();
		if (eskiKonumCubugu == null) eskiKonumCubugu = kurallar.get(net.minecraft.world.level.gamerules.GameRules.LOCATOR_BAR);
		kurallar.set(net.minecraft.world.level.gamerules.GameRules.LOCATOR_BAR, false, server);
		asama = Asama.SECIM;
		HaritaOnarim.macBasi(server); // seçim süresince harita paketteki hâline döner
		// ARAM'da yasak yok (wiki ARAM: "All random, blind, no bans")
		yasakAsamasi = !MacModu.aram() && Ayarlar.get().macYasakSuresi > 0 && oyuncular.size() >= Math.max(1, Ayarlar.get().macYasakEnAzOyuncu);
		sayac = Ayarlar.get().macYasakSuresi * 20;
		for (ServerPlayer p : oyuncular) {
			Istatistik s = new Istatistik();
			s.takim = Takimlar.takimi(p);
			s.ad = p.getScoreboardName();
			ISTAT.put(p.getUUID(), s);
			ESKI_MOD.put(p.getUUID(), p.gameMode());
			p.setAttached(ONCEKI_MOD, p.gameMode()); // sunucu maçta kapanırsa girişte geri verilir (oncekiModaDon)
			AbilityManager.sampiyonSec(p, null);
			ModNetworking.ekranAc(p);
		}
		com.kuzencraft.sampiyonlar.mac.kalkan.Kalkan.kadroyaGir(oyuncular); // kadro kilitlendi: eşyalar kasaya, yabancı stat/etki kalkar
		if (MacModu.aram()) {
			// Ar-Ge 26 aşama 4d: rastgele kartlar + takım kulübesi (sıra yok)
			TURLAR.clear();
			AramSecimi.basla(server, oyuncular);
			duyur(server, Component.translatable("sampiyonlar.aram.secim.basladi", (int) Math.round(AramSecimi.kalanTick() / 20.0)).withStyle(ChatFormatting.GOLD));
			secimDurumGonder(server);
			hudGonder(server);
			tabloGonder(server);
			return null;
		}
		turlariKur(server);
		if (yasakAsamasi) {
			duyur(server, Component.translatable("sampiyonlar.mac.yasak_basladi", Ayarlar.get().macYasakSuresi).withStyle(ChatFormatting.RED));
		} else {
			duyur(server, Component.translatable("sampiyonlar.secim.sirali_basladi_vadi", (int) Math.round(LolVeri.mac("secimTuruSuresi"))).withStyle(ChatFormatting.GOLD));
			turaGec(server);
		}
		hudGonder(server); // HUD hemen güncellensin
		tabloGonder(server);
		return null;
	}

	/** Maçı hemen iptal eder (kazanan yok). */
	public static void iptal(MinecraftServer server) {
		if (asama == Asama.BEKLEME) return;
		duyur(server, Component.translatable("sampiyonlar.mac.iptal").withStyle(ChatFormatting.GRAY));
		sifirla(server);
	}

	/** Öldürmede asist sayılan son hasar penceresi (tick; LoL 10 sn). */
	private static int asistPenceresi() {
		return (int) Math.round(LolVeri.mac("asistPenceresi") * 20);
	}

	/** Bir takımı kazanan ilan eder. */
	public static void bitir(MinecraftServer server, String kazananTakim) {
		if (asama != Asama.OYUN && asama != Asama.SECIM) return;
		asama = Asama.BITTI;
		kazanan = kazananTakim;
		sayac = (int) Math.round(LolVeri.mac("bitisBekleme") * 20);
		boolean mavi = Takimlar.MAVI.equals(kazananTakim);
		Takimlar.duyurGoreli(server, kazananTakim, dost -> Component.translatable(dost ? "sampiyonlar.mac.kazandi_dost" : "sampiyonlar.mac.kazandi_rakip", maviSkor, kirmiziSkor).withStyle(dost ? ChatFormatting.BLUE : ChatFormatting.RED, ChatFormatting.BOLD));
		skorTablosu(server).forEach(satir -> duyur(server, satir));
		for (ServerPlayer p : katilimcilar(server)) {
			boolean kazandi = kazananTakim.equals(Takimlar.takimi(p));
			baslik(p, Component.translatable(kazandi ? "sampiyonlar.mac.zafer" : "sampiyonlar.mac.bozgun").withStyle(kazandi ? ChatFormatting.GOLD : ChatFormatting.DARK_RED,
					ChatFormatting.BOLD), Component.literal(maviSkor + " - " + kirmiziSkor));
		}
		Duyurular.spiker(server, kazananTakim, "mac_sonu"); // spiker: kazanana "Zafer!", öbür takıma "Bozgun." 
		MacSonu.bitti(server); // maç sonu ekranı (istatistik tablosu) herkese
	}

	private static void sifirla(MinecraftServer server) {
		for (Nexus x : new Nexus[] {maviNexus, kirmiziNexus}) {
			if (x != null) {
				server.getScoreboard().removePlayerFromTeam(x.getScoreboardName());
				x.discard();
			}
		}
		maviNexus = kirmiziNexus = null;
		// Sıfırlama defteri: Minimap, Sis, Minyonlar, Yapilar, GeriCagir, Dukkan, Duyurular, Orman, Epikler... ve şampiyon izleri
		MacDurumu.macSonu(server, server.getPlayerList().getPlayers().stream().filter(p -> ISTAT.containsKey(p.getUUID())).toList());
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			Istatistik s = ISTAT.get(p.getUUID());
			if (s == null) continue;
			// Maç ayrı boyuttaysa oyuncu maçtan önceki yerine döner (aşağıda); yoksa ölü/izleyici olan üsse
			if (!p.hasAttached(VadiBoyutu.DONUS) && (s.oluSure > 0 || p.isSpectator())) usseIsinla(p);
			PlayerState ps = AbilityManager.durum(p);
			com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.macSonu(p);
			if (ps != null && ps.statlar != null) {
				ps.statlar.kumHavuzu(); // maç dışı: seviye 18
				Dukkan.bonuslariTemizle(ps.statlar);
			}
			GameType eski = ESKI_MOD.getOrDefault(p.getUUID(), GameType.SURVIVAL);
			p.setGameMode(eski == GameType.SPECTATOR ? GameType.SURVIVAL : eski);
			p.removeAttached(ONCEKI_MOD);
			com.kuzencraft.sampiyonlar.mac.kalkan.Kalkan.cik(p); // kasa ve saklanan statlar geri (can üst sınırı da: setHealth'ten önce)
			p.setHealth(p.getMaxHealth());
			VadiBoyutu.don(p); // oyun modu da maç öncesine döner
		}
		// Maç biterken çevrimdışı olanlar: saklanan maç durumu atılır, girişte maç dışına dönerler
		for (Map.Entry<UUID, Istatistik> en : ISTAT.entrySet()) {
			if (server.getPlayerList().getPlayer(en.getKey()) == null) {
				YenidenBaglanma.macBittiCevrimdisi(en.getKey(), ESKI_MOD.getOrDefault(en.getKey(), GameType.SURVIVAL));
			}
		}
		sifirlaVeri();
		konumCubugunuGeriYaz(server);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) Dukkan.gonder(p); // boş envanter: eşya çubuğu kapansın
		bosHudGonder = true;
		// Botlar maçla gelir, maçla gider (kullanıcı, 20 Kasım 2026: "/vadi bitir dedim, botlar Vadi'de kaldı"): her bitişte
		// (nexus, teslim, /vadi bitir, iptal, sahipsiz botlu maç) oyundan ve oyuncu listesinden çıkar. Eskiden kalıyorlardı ki
		// aynı kadroyla yeniden başlatılabilsin; yeni maçın botları lobiden / /vadi bot ile eklenir. Kalkan ve maç kaydı
		// yukarıda geri verildi; ISTAT temizlendiği için çıkan bot "çevrimdışı oyuncu" sayılmaz.
		Botlar.temizle(server);
	}

	/** Maç sonu, iptal ve sunucu duruşu: konum çubuğu oyun kuralı maçtan önceki değerine döner (M4). */
	private static void konumCubugunuGeriYaz(MinecraftServer server) {
		if (eskiKonumCubugu == null) return;
		if (server != null) server.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.LOCATOR_BAR, eskiKonumCubugu, server);
		eskiKonumCubugu = null;
	}

	/**
	 * Girişte: maçta değilken üzerinde maç öncesi oyun modu kalmışsa (sunucu maç sürerken kapandı; harita ana dünyadaysa
	 * {@link VadiBoyutu#DONUS} da yoktur) ADVENTURE/SPECTATOR'da kalmasın (M4). {@link YenidenBaglanma} çağırır.
	 * @return oyun modu geri verildiyse true
	 */
	static boolean oncekiModaDon(ServerPlayer p) {
		GameType eski = p.getAttached(ONCEKI_MOD);
		if (eski == null || ISTAT.containsKey(p.getUUID())) return false;
		p.removeAttached(ONCEKI_MOD);
		p.setGameMode(eski == GameType.SPECTATOR ? GameType.SURVIVAL : eski);
		return true;
	}

	private static void sifirlaVeri() {
		maviNexus = kirmiziNexus = null; // sunucu duruşunda da: eski dünyanın varlığı bir sonraki dünyaya taşınmasın (M4)
		MAC_DISI.clear();
		asama = Asama.BEKLEME;
		sayac = 0;
		oyunSuresi = 0;
		maviSkor = kirmiziSkor = 0;
		kazanan = null;
		nexusIleBitti = false;
		maviUyari = kirmiziUyari = -1000; // "Nexus saldırı altında" uyarısı yeni maçta ilk vuruşta gelsin
		yasakAsamasi = false;
		TURLAR.clear();
		KILIT_SIRASI.clear();
		tur = -1;
		sonlandirma = false;
		hizliBitir = false;
		YASAKLI.clear();
		AramSecimi.sifirla();
		ISTAT.clear();
		HASAR.clear();
		ESKI_MOD.clear();
		MacModu.macBitti();
	}

	// --- Tick ------------------------------------------------------------------------------------

	/** Büyü seçiminin modu istemcilere (Ar-Ge 26 aşama 4d; yalnız değişince, {@link MacModuPayload}). */
	private static final com.kuzencraft.sampiyonlar.network.DegisinceGonder MOD_GONDER = new com.kuzencraft.sampiyonlar.network.DegisinceGonder();

	static void modGonder(MinecraftServer server) {
		MacModuPayload m = new MacModuPayload(AramBuyuleri.secimModu().kimlik);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!ServerPlayNetworking.canSend(p, MacModuPayload.TYPE)) continue;
			if (MOD_GONDER.gerekli(p, m, server.getTickCount())) ServerPlayNetworking.send(p, m);
		}
	}

	private static void tick(MinecraftServer server) {
		switch (asama) {
			case SECIM -> secimTick(server);
			case OYUN -> oyunTick(server);
			case BITTI -> {
				if (--sayac <= 0) sifirla(server);
			}
			default -> {}
		}
		if (server.getTickCount() % 10 == 0) hudGonder(server);
		if (server.getTickCount() % 20 == 7) modGonder(server);
		if (asama == Asama.OYUN && server.getTickCount() % 10 == 3) Minimap.gonder(server);
		if (asama == Asama.OYUN && server.getTickCount() % 5 == 1) Sis.gonder(server);
		if (server.getTickCount() % 20 == 5) {
			tabloGonder(server);
			objektifGonder(server);
		}
	}

	/** Yasaklama aşaması: herkes kilitleyince 2 sn sonra (ya da süre dolunca) yasaklar uygulanır, seçim başlar. */
	private static void yasakTick(MinecraftServer server) {
		List<ServerPlayer> oyuncular = katilimcilar(server);
		boolean herkes = !oyuncular.isEmpty();
		for (ServerPlayer p : oyuncular) {
			Istatistik s = ISTAT.get(p.getUUID());
			if (s == null || !s.yasakKilitli) herkes = false;
		}
		if (herkes && sayac > 40) sayac = 40;
		if (sayac % 10 == 0) secimDurumGonder(server);
		if (--sayac > 0) return;
		// LoL: süre dolunca ön yasak (karta tıklanan) kilitlenir; hiçbir şey seçmeyen yasak kullanmaz
		for (ServerPlayer p : oyuncular) {
			Istatistik s = ISTAT.get(p.getUUID());
			if (s != null && !s.yasak.isEmpty() && ChampionRegistry.get(s.yasak) != null) YASAKLI.add(s.yasak);
		}
		yasakAsamasi = false;
		MutableComponent adlar = Component.empty();
		for (String id : YASAKLI) {
			if (!adlar.getSiblings().isEmpty()) adlar.append(", ");
			adlar.append(com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(id));
		}
		duyur(server, Component.translatable("sampiyonlar.mac.yasaklananlar", YASAKLI.isEmpty() ? Component.translatable("sampiyonlar.mac.yok") : adlar).withStyle(ChatFormatting.RED));
		duyur(server, Component.translatable("sampiyonlar.secim.sirali_basladi", (int) Math.round(LolVeri.mac("secimTuruSuresi"))).withStyle(ChatFormatting.GOLD));
		turaGec(server);
	}

	private static void secimTick(MinecraftServer server) {
		if (AramSecimi.etkin()) {
			if (server.getTickCount() % 10 == 0) secimDurumGonder(server);
			if (!AramSecimi.tick(server)) return;
			List<ServerPlayer> oyuncular = katilimcilar(server);
			for (ServerPlayer p : oyuncular) sureDoldu(p, ISTAT.get(p.getUUID()), oyuncular); // güvence: şampiyonsuz kalan olmasın
			AramSecimi.sifirla();
			oyunuBaslat(server, oyuncular);
			return;
		}
		if (yasakAsamasi) {
			yasakTick(server);
			return;
		}
		List<ServerPlayer> oyuncular = katilimcilar(server);
		if (sonlandirma) {
			SecimTakasi.tick(server);
			if (sayac % 10 == 0) secimDurumGonder(server);
			if (--sayac > 0) return;
			for (ServerPlayer p : oyuncular) sureDoldu(p, ISTAT.get(p.getUUID()), oyuncular); // güvence: kilitsiz kalan olmasın
			oyunuBaslat(server, oyuncular);
			return;
		}
		// A12: turdaki herkes kilitleyince sıra hemen sonraki tura geçer (LoL)
		if (tur >= 0 && tur < TURLAR.size() && turTamam(server, tur)) {
			turaGec(server);
			return;
		}
		if (sayac % 10 == 0) secimDurumGonder(server);
		if (--sayac > 0) return;
		if (hizliBitir) {
			// Testler: kalan turlar sırayla hemen kilitlenir, son hazırlık yok
			for (int i = Math.max(0, tur); i < TURLAR.size(); i++) turuKilitle(server, i, oyuncular);
			for (ServerPlayer p : oyuncular) sureDoldu(p, ISTAT.get(p.getUUID()), oyuncular);
			oyunuBaslat(server, oyuncular);
			return;
		}
		// LoL'de süresi dolan seçim maçı dağıtır; burada (Minecraft uyarlaması) ön seçim, yoksa rastgele şampiyon kilitlenir
		if (tur >= 0 && tur < TURLAR.size()) turuKilitle(server, tur, oyuncular);
		turaGec(server);
	}

	/** Turun kilitlemeyen çevrimiçi üyelerine ön seçimi (yoksa rastgele) verip kilitler. */
	private static void turuKilitle(MinecraftServer server, int i, List<ServerPlayer> oyuncular) {
		for (UUID u : TURLAR.get(i)) {
			ServerPlayer p = server.getPlayerList().getPlayer(u);
			if (p != null && ISTAT.containsKey(u)) sureDoldu(p, ISTAT.get(u), oyuncular);
		}
	}

	/** Seçim süresi doldu: kilitlemediyse ön seçimi ya da rastgele bir şampiyon verilir ve kilitlenir. */
	private static void sureDoldu(ServerPlayer p, Istatistik s, List<ServerPlayer> oyuncular) {
		String secili = p.getAttached(Sampiyonlar.SECILI_SAMPIYON);
		if (s != null && s.kilitli && secili != null && !YASAKLI.contains(secili) && kilitleyen(p, secili) == null) return;
		// LoL: süre dolunca ön seçim (karta tıklanan; takım arkadaşı ya da rakip kilitlemediyse) kilitlenir, yoksa rastgele
		Champion on = s == null || s.onSecim.isEmpty() ? null : ChampionRegistry.get(s.onSecim);
		Set<String> kapali = kapaliSampiyonlar(p);
		if (on != null && kilitleyen(p, on.id()) == null && !kapali.contains(on.id())) {
			AbilityManager.sampiyonSec(p, on);
			p.sendSystemMessage(Component.translatable("sampiyonlar.mac.sure_doldu_on", com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(on)).withStyle(ChatFormatting.YELLOW));
		} else if (p instanceof Bot b) {
			// Bot süreyi kaçırdıysa (test ya da çok kısa süre) yine rol havuzundan
			String takim = Takimlar.takimi(b);
			Champion t = b.zeka.tercih == null ? null : ChampionRegistry.get(b.zeka.tercih);
			if (t == null || kapali.contains(t.id()) || kilitleyen(b, t.id()) != null) t = Botlar.rastgeleSampiyon(takim, Botlar.takimdakiler(b.level().getServer(), takim), b.zeka.rol, botKapali(b));
			AbilityManager.sampiyonSec(b, t);
		} else {
			rastgeleSec(p, oyuncular);
		}
		if (s != null) {
			if (!s.kilitli) KILIT_SIRASI.add(p.getUUID());
			s.kilitli = true;
			String verilen = p.getAttached(Sampiyonlar.SECILI_SAMPIYON);
			if (verilen != null) s.onSecim = verilen;
		}
	}

	private static void rastgeleSec(ServerPlayer p, List<ServerPlayer> oyuncular) {
		Set<String> alinan = new HashSet<>();
		for (ServerPlayer d : oyuncular) {
			if (Takimlar.takimi(d).equals(Takimlar.takimi(p))) {
				String id = d.getAttached(Sampiyonlar.SECILI_SAMPIYON);
				if (id != null) alinan.add(id);
			}
		}
		alinan.addAll(kapaliSampiyonlar(p)); // A13: rakibin kilitledikleri de
		List<Champion> uygun = new ArrayList<>();
		for (Champion c : ChampionRegistry.all()) {
			if (!alinan.contains(c.id()) && !YASAKLI.contains(c.id())) uygun.add(c);
		}
		if (uygun.isEmpty()) uygun.addAll(ChampionRegistry.all());
		Collections.shuffle(uygun);
		Champion c = uygun.getFirst();
		AbilityManager.sampiyonSec(p, c);
		p.sendSystemMessage(Component.translatable("sampiyonlar.mac.sure_doldu_rastgele", com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(c)).withStyle(ChatFormatting.YELLOW));
	}

	private static void oyunuBaslat(MinecraftServer server, List<ServerPlayer> oyuncular) {
		asama = Asama.OYUN;
		oyunSuresi = 0;
		HaritaOnarim.hemenBitir(); // yapılar ve birimler onarılmış zemine konsun
		MacDurumu.macBasi(server, oyuncular); // sıfırlama defteri: şampiyon izleri, totemler, minyonlar...
		VadiNoktalari noktalar = VadiNoktalari.get(server);
		maviNexus = nexusKoy(server, noktalar, Takimlar.MAVI);
		kirmiziNexus = nexusKoy(server, noktalar, Takimlar.KIRMIZI);
		Minyonlar.bolgeyiYukle(server);
		Yapilar.kur(server);
		if (HaritaTanimi.hazir() == HaritaTanimi.varsayilan()) Duyurular.spiker(server, null, "hos_geldin"); // yalnız Sihirdar Vadisi
		Orman.kur(server);
		Epikler.kur(server);
		Yengecler.kur(server);
		Gozetleme.kur(server); // haritanın imza mekanikleri (yuva ya da sayı yoksa kapalı)
		HizYolu.kur(server);
		VadiBitkileri.kur(server);
		for (ServerPlayer p : oyuncular) {
			// oyuncular = kadronun çevrimiçi olanları (katilimcilar); kadro /vadi baslat'ta kilitlendi, burada kimse eklenmez (M1)
			Dukkan.macBasi(ISTAT.get(p.getUUID()));
			com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.macBasi(p);
			PlayerState ps = AbilityManager.durum(p);
			if (ps != null && ps.statlar != null) {
				ps.statlar.macBasi();
				baslangicSeviyesi(ps.statlar);
				Dukkan.bonuslariTemizle(ps.statlar);
				com.kuzencraft.sampiyonlar.stat.StatMotoru.uygula(p, ps.statlar);
			}
			VadiBoyutu.girisKaydet(p, VadiNoktalari.seviye(server)); // maç bitince buraya (ve bu oyun moduna) döner
			hazirla(p);
			usseIsinla(p);
			UsKorumasi.baslat(p);
			baslik(p, Component.translatable("sampiyonlar.mac.basladi_baslik").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
					Component.translatable("sampiyonlar.mac.basladi_alt"));
		}
		// Seçimde düşenler: maç onları bekler (başlangıç altını şimdi; pasif altın çevrimdışıyken de işler), girişte gecKatil
		for (Map.Entry<UUID, Istatistik> en : ISTAT.entrySet()) {
			if (server.getPlayerList().getPlayer(en.getKey()) != null) continue;
			Dukkan.macBasi(en.getValue());
			en.getValue().gecGelecek = true;
		}
		duyur(server, Component.translatable("sampiyonlar.mac.basladi").withStyle(ChatFormatting.GOLD));
	}

	/**
	 * Seçimde düşüp maç başladıktan sonra gelen oyuncu (H2): yoksa durumu maç dışı (seviye 18) kalıyor, ışınlanmıyor,
	 * şampiyonsuz kalabiliyordu. Maç başındaki hazırlığın aynısı: şampiyon, seviye 1, büyüler, hazırlık, üs.
	 * @return oyuncu geç katıldıysa true ({@link YenidenBaglanma} başka iş yapmaz)
	 */
	static boolean gecKatil(ServerPlayer p) {
		Istatistik s = ISTAT.get(p.getUUID());
		if (asama != Asama.OYUN || s == null || !s.gecGelecek) return false;
		s.gecGelecek = false;
		MinecraftServer server = p.level().getServer();
		if (!s.takim.equals(Takimlar.takimi(p))) Takimlar.katil(p, s.takim);
		sureDoldu(p, s, katilimcilar(server));
		com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.macBasi(p);
		PlayerState ps = AbilityManager.durum(p);
		if (ps != null && ps.statlar != null) {
			ps.statlar.macBasi();
			baslangicSeviyesi(ps.statlar);
			Dukkan.bonuslariTemizle(ps.statlar);
			com.kuzencraft.sampiyonlar.stat.StatMotoru.uygula(p, ps.statlar);
		}
		VadiBoyutu.girisKaydet(p, VadiNoktalari.seviye(server));
		hazirla(p);
		usseIsinla(p);
		UsKorumasi.baslat(p);
		Dukkan.gonder(p);
		com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.gonder(p);
		baslik(p, Component.translatable("sampiyonlar.mac.basladi_baslik").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				Component.translatable("sampiyonlar.mac.basladi_alt"));
		return true;
	}

	/**
	 * ARAM: şampiyonlar 3. seviyede başlar ({@code aram.baslangicSeviyesi}): eksik seviyelerin TP'si verilir (yetenek puanları da
	 * gelir). Klasikte dokunmaz.
	 */
	static void baslangicSeviyesi(com.kuzencraft.sampiyonlar.stat.Statlar st) {
		if (!MacModu.aram() || !LolVeri.aram().has("baslangicSeviyesi")) return;
		int hedef = LolVeri.aram().get("baslangicSeviyesi").getAsInt(), tp = 0;
		for (int sv = st.seviye; sv < hedef; sv++) tp += LolVeri.sonrakiTp(sv);
		if (tp > 0) st.tpEkle(tp);
	}

	/** ARAM: saniyede {@code aram.pasifTp} TP (Howling Abyss aurası); ölüler de alır. Klasikte yok. */
	private static void pasifTp(MinecraftServer server) {
		if (!MacModu.aram() || oyunSuresi % 20 != 0 || !LolVeri.aram().has("pasifTp")) return;
		int tp = LolVeri.aram().get("pasifTp").getAsInt();
		for (ServerPlayer p : katilimcilar(server)) {
			PlayerState ps = AbilityManager.durum(p);
			if (ps != null && ps.statlar != null) com.kuzencraft.sampiyonlar.stat.StatMotoru.tpVerSabit(p, ps.statlar, tp);
		}
	}

	private static void oyunTick(MinecraftServer server) {
		oyunSuresi++;
		pasifTp(server);
		SaglikPaketleri.tick(server); // ARAM (yuvası olmayan haritada boş)
		UsKapisi.tick(server);
		Minyonlar.tick(server, oyunSuresi);
		Yapilar.tick(server, oyunSuresi);
		Dukkan.tick(server, oyunSuresi);
		for (Istatistik is : ISTAT.values()) Odul.tick(is, oyunSuresi);
		Orman.tick(server, oyunSuresi);
		OrmanYavrusu.tick(server, oyunSuresi);
		Epikler.tick(server, oyunSuresi);
		Yengecler.tick(server, oyunSuresi);
		Gozetleme.tick(server, oyunSuresi);
		HizYolu.tick(server, oyunSuresi);
		UsKorumasi.tick(server, oyunSuresi);
		RolGorevi.tick(server, oyunSuresi);
		HedefOdulu.tick(server, oyunSuresi);
		VadiBitkileri.tick(server, oyunSuresi);
		GeriCagir.tick(server);
		Teslim.tick(server, oyunSuresi);
		if (asama != Asama.OYUN) return; // teslim/yeniden başlatma maçı bitirdi
		DusenBeden.tick(server); // bağlantısı kopan katılımcının bedeni üsse yürür (F23)
		if (oyunSuresi % 20 == 0) {
			for (Nexus x : new Nexus[] {maviNexus, kirmiziNexus}) if (x != null && x.yenile()) nexusAdi(x); // LoL: 20 can/sn
		}
		// Çevrimdışı ölü: yeniden doğma süresi işlemeye devam eder (LoL); süre dolmuşsa girişte üste doğar
		for (Map.Entry<UUID, Istatistik> en : ISTAT.entrySet()) {
			if (en.getValue().oluSure > 0 && server.getPlayerList().getPlayer(en.getKey()) == null) en.getValue().oluSure--;
		}
		VadiNoktalari n = VadiNoktalari.get(server);
		Ayarlar a = Ayarlar.get();
		for (ServerPlayer p : katilimcilar(server)) {
			Istatistik s = ISTAT.get(p.getUUID()); // katilimcilar = kadro: maç sırasında takıma eklenen burada yok (seyirci)
			if (s == null) continue;
			if (s.oluSure > 0) {
				if (--s.oluSure == 0) dogur(p);
				else if (s.oluSure % 20 == 0) p.sendOverlayMessage(Component.translatable("sampiyonlar.mac.yeniden_dogma", s.oluSure / 20));
				continue;
			}
			if (p.isSpectator()) {
				// Ölü değil ama izleyicide kaldı (ör. çıkıp girdi): geri getir
				dogur(p);
				continue;
			}
			int fiskiyeAralik = (int) Math.round(LolVeri.mac("fiskiyeAralik") * 20);
			if (oyunSuresi % fiskiyeAralik != 0 || !n.hazir()) continue;
			// Fıskiye: kendi üssünde hızlı iyileşme, düşman üssünde ağır hasar (üs kampını önler)
			VadiNoktalari.Us kendi = n.us(s.takim);
			VadiNoktalari.Us dusman = n.us(Takimlar.MAVI.equals(s.takim) ? Takimlar.KIRMIZI : Takimlar.MAVI);
			if (yatayMesafe(p.position(), kendi.konum()) < a.macFiskiyeYaricap) {
				p.heal(p.getMaxHealth() * (float) LolVeri.mac("fiskiyeCanOrani"));
				PlayerState ps = AbilityManager.durum(p);
				if (ps != null && ps.statlar != null) {
					// LoL Spawn: mana %2,5; enerji 50 + %3 (her 0,25 sn)
					boolean enerji = ps.statlar.veri.kaynak == LolVeri.Kaynak.ENERJI;
					double ek = enerji ? LolVeri.mac("fiskiyeEnerji") + ps.statlar.maxMana() * LolVeri.mac("fiskiyeEnerjiOrani")
							: ps.statlar.maxMana() * LolVeri.mac("fiskiyeManaOrani");
					ps.statlar.mana = Math.min(ps.statlar.maxMana(), ps.statlar.mana + ek);
				}
			} else if (yatayMesafe(p.position(), dusman.konum()) < a.macFiskiyeYaricap) {
				p.hurtServer(p.level(), p.level().damageSources().magic(), (float) LolVeri.mac("mcDusmanFiskiyeHasari"));
			}
		}
		// Fıskiye halkaları
		if (oyunSuresi % 20 == 0 && n.hazir()) {
			ServerLevel level = VadiNoktalari.seviye(server);
			Gorsel.halka(level, n.us(Takimlar.MAVI).konum().add(0, 0.2, 0), a.macFiskiyeYaricap, 32, new DustParticleOptions(0x3A7AFF, 1.4F));
			Gorsel.halka(level, n.us(Takimlar.KIRMIZI).konum().add(0, 0.2, 0), a.macFiskiyeYaricap, 32, new DustParticleOptions(0xFF3A3A, 1.4F));
		}
	}

	private static double yatayMesafe(Vec3 a, Vec3 b) {
		double dx = a.x - b.x, dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	// --- Nexus ------------------------------------------------------------------------------------

	private static Nexus nexusKoy(MinecraftServer server, VadiNoktalari n, String takim) {
		ServerLevel level = VadiNoktalari.seviye(server);
		VadiNoktalari.Us u = n.nexus(takim);
		boolean ayarli = Takimlar.MAVI.equals(takim) ? n.maviNexus != null : n.kirmiziNexus != null;
		double y = ayarli ? u.y : VadiNoktalari.guvenliY(level, u.x, u.y, u.z);
		Nexus x = Sampiyonlar.NEXUS.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
		// Hazır haritada gövde kristal yapının ortasına, zeminden tepesine oturur ve yapıyı kaplar: yakın dövüşçü yapının
		// duvarına (bariyer halkasının dibinden) vurur, menzil yapının kenarından ölçülür (LoL: hedefin yarıçapı)
		NexusEngeli.Yapi yapi = HaritaOnarim.uygun(server) ? NexusEngeli.yakin(level, u.x, u.z) : null; // dünya koordinatı
		if (yapi != null) {
			x.snapTo(yapi.x(), yapi.zemin(), yapi.z(), 0, 0);
			x.govdeAyarla(NexusEngeli.GOVDE_GENISLIK, yapi.tepe() - yapi.zemin() + 0.3F);
		} else x.snapTo(u.x, y, u.z, 0, 0);
		x.canAyarla(Nexus.veri().get("can").getAsDouble());
		x.setCustomNameVisible(true);
		level.addFreshEntity(x);
		server.getScoreboard().addPlayerToTeam(x.getScoreboardName(), Takimlar.takim(server.getScoreboard(), takim));
		nexusAdi(x);
		return x;
	}

	private static void nexusAdi(Nexus x) {
		boolean mavi = x == maviNexus || (maviNexus == null && Takimlar.MAVI.equals(x.getTeam() == null ? null : x.getTeam().getName()));
		// Renk bakana göre değişir (istemcide NexusGorseli); ad tarafsız
		x.setCustomName(Component.translatable("sampiyonlar.mac.nexus_adi", (int) Math.ceil(x.getHealth()), (int) x.getMaxHealth()));
	}

	/** Bu oyuncu bu nexusa vurabilir mi? (maç sürüyor, oyuncu rakip takımda, canlı) */
	public static boolean nexusaVurabilir(ServerPlayer p, Nexus x) {
		if (asama != Asama.OYUN || !katilimciMi(p) || oluMu(p)) return false;
		return x.getTeam() != null && !x.getTeam().getName().equals(Takimlar.takimi(p)) && Yapilar.nexusAcik(x.getTeam().getName());
	}

	/** Bu minyon bu nexusa vurabilir mi? (maç sürüyor, rakip takımın nexusu) */
	public static boolean nexusaVurabilir(Minyon m, Nexus x) {
		return asama == Asama.OYUN && x.getTeam() != null && !x.getTeam().getName().equals(m.takim()) && Yapilar.nexusAcik(x.getTeam().getName());
	}

	public static void nexusVuruldu(Nexus x, ServerPlayer saldiran) {
		nexusAdi(x);
		boolean mavi = x == maviNexus;
		int son = mavi ? maviUyari : kirmiziUyari;
		if (oyunSuresi - son < 100) return;
		if (mavi) maviUyari = oyunSuresi;
		else kirmiziUyari = oyunSuresi;
		String takim = mavi ? Takimlar.MAVI : Takimlar.KIRMIZI;
		for (ServerPlayer p : katilimcilar(x.level().getServer())) {
			if (takim.equals(Takimlar.takimi(p))) {
				p.sendSystemMessage(Component.translatable("sampiyonlar.mac.nexus_saldiri", (int) Math.ceil(x.getHealth()))
						.withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
			}
		}
	}

	public static void nexusYikildi(Nexus x) {
		if (asama != Asama.OYUN) return;
		MinecraftServer server = x.level().getServer();
		boolean mavi = x == maviNexus;
		ServerLevel level = (ServerLevel) x.level();
		level.playSound(null, x.getX(), x.getY(), x.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.0F, 0.5F);
		com.kuzencraft.sampiyonlar.champion.GorselEfekt.patlama(level, com.kuzencraft.sampiyonlar.champion.GorselEfekt.STIL_YAPI_PATLAMA,
				x.position(), 4.0, 30);
		Takimlar.duyurGoreli(server, mavi ? Takimlar.MAVI : Takimlar.KIRMIZI, dost -> Component.translatable(dost ? "sampiyonlar.mac.nexus_yikildi_dost" : "sampiyonlar.mac.nexus_yikildi_rakip").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		nexusIleBitti = true; // bitir maç kaydını yazar: maç verisi bu bayrağa bakar
		bitir(server, mavi ? Takimlar.KIRMIZI : Takimlar.MAVI);
	}

	private static int yuzde(Nexus x) {
		if (x == null) return 0;
		if (!x.isAlive()) return 0;
		return (int) Math.ceil(100 * x.getHealth() / x.getMaxHealth());
	}

	// --- Ölüm ve doğma -------------------------------------------------------------------------------

	/** Saldırgan → kurban hasarını kaydeder (asist ve son vuran için). AbilityManager çağırır. */
	public static void hasarKaydi(LivingEntity kurban, DamageSource kaynak) {
		Minyonlar.hasarKaydi(kurban, kaynak);
		Epikler.savasKaydi(kurban, kaynak);
		Yengecler.hasarKaydi(kurban, kaynak);
		// Çalıdan saldıran şampiyon kısa süre açığa çıkar (savaş sisi)
		if (asama == Asama.OYUN && kaynak.getEntity() instanceof ServerPlayer sa && sa != kurban && !sa.isAlliedTo(kurban)) Sis.saldiri(sa);
		if (asama != Asama.OYUN || !(kurban instanceof ServerPlayer k) || !(kaynak.getEntity() instanceof ServerPlayer s) || k == s) return;
		if (!katilimciMi(k) || !katilimciMi(s) || k.isAlliedTo(s)) return;
		HASAR.computeIfAbsent(k.getUUID(), u -> new HashMap<>()).put(s.getUUID(), oyunSuresi);
		Istatistik ki = ISTAT.get(k.getUUID()), si = ISTAT.get(s.getUUID());
		if (ki != null) Odul.savas(ki, oyunSuresi);
		if (si != null) Odul.savas(si, oyunSuresi);
	}

	/** Maçtaki oyuncu ölmez: izleyici olur, süre dolunca üste doğar. */
	private static boolean olumIzni(LivingEntity e, DamageSource kaynak, float miktar) {
		Yengecler.hasarKaydi(e, kaynak); // öldüren vuruş AFTER_DAMAGE'a düşmez; türbe için "son 5 sn hasar verdi" sayılsın
		if ((asama != Asama.OYUN && asama != Asama.BITTI) || !(e instanceof ServerPlayer p)) return true;
		Istatistik s = ISTAT.get(p.getUUID());
		if (s == null || !katilimciMi(p)) return true;
		if (asama == Asama.BITTI) { // maç bitti (10 sn'lik pencere): minyon/yanma hasarı sürse de gerçek (vanilya) ölüm yok, skor değişmez
			p.setHealth(p.getMaxHealth());
			return false;
		}
		MinecraftServer server = p.level().getServer();

		// Öldüren: doğrudan vuran düşman oyuncu, yoksa son 10 sn'de en son hasar veren düşman
		Map<UUID, Integer> kayit = HASAR.getOrDefault(p.getUUID(), Map.of());
		ServerPlayer olduren = kaynak.getEntity() instanceof ServerPlayer k && k != p && !k.isAlliedTo(p) && katilimciMi(k) ? k : null;
		if (olduren == null) {
			UUID son = null;
			int sonTick = Integer.MIN_VALUE;
			for (Map.Entry<UUID, Integer> en : kayit.entrySet()) {
				if (oyunSuresi - en.getValue() <= asistPenceresi() && en.getValue() > sonTick) {
					son = en.getKey();
					sonTick = en.getValue();
				}
			}
			olduren = son == null ? null : server.getPlayerList().getPlayer(son);
		}
		List<String> asistler = new ArrayList<>();
		for (Map.Entry<UUID, Integer> en : kayit.entrySet()) {
			if (oyunSuresi - en.getValue() > asistPenceresi() || (olduren != null && en.getKey().equals(olduren.getUUID()))) continue;
			Istatistik a = ISTAT.get(en.getKey());
			if (a != null) {
				a.asist++;
				asistler.add(a.ad);
			}
		}
		HASAR.remove(p.getUUID());
		OlumOzeti.oldu(p); // ölüm özeti (son 10 sn'de kim ne vurdu) yalnız ölene
		AbilityManager.olumBildir(p, kaynak); // katılım pasifleri (Heyecan, Dağlı) + Champion.oldu + ölenin kanal/atılma/işleri (maçta AFTER_DEATH gelmez)
		oldurmeTp(server, p, olduren, kayit);
		Orman.olum(p, olduren); // güçlendirmeler öldürene geçer, öldüren şampiyon yoksa kaybolur
		Epikler.olum(p); // Baron Eli ölünce biter

		s.olum++;
		MacKaydi.oldurme(p, olduren, asistler.size());
		MutableComponent mesaj;
		if (olduren != null && ISTAT.get(olduren.getUUID()) != null) {
			Istatistik o = ISTAT.get(olduren.getUUID());
			o.oldurme++;
			if (Takimlar.MAVI.equals(o.takim)) maviSkor++;
			else kirmiziSkor++;
			mesaj = isim(o).append(Component.literal(" ⚔ ").withStyle(ChatFormatting.WHITE)).append(isim(s));
			if (!asistler.isEmpty()) mesaj.append(Component.translatable("sampiyonlar.mac.asist", String.join(", ", asistler)).withStyle(ChatFormatting.GRAY));
			Sesler.arayuz(olduren, ModSesleri.OLDURME_ODULU, 0.7F, 1.0F); // öldürme: yalnız öldüren duyar
		} else {
			mesaj = isim(s).append(Component.translatable("sampiyonlar.mac.oldu").withStyle(ChatFormatting.GRAY));
		}
		duyur(server, mesaj);

		// İzleyici olarak bekle
		p.setHealth(p.getMaxHealth());
		p.removeAllEffects();
		KitleKontrol.olumTemizle(p);
		p.setGameMode(GameType.SPECTATOR);
		p.setCamera(p); // izleyicide başka varlığı izlemesin (OluKameraMixin)
		s.oluSure = dogmaSuresi(p);
		Duyurular.olum(server, p, olduren != null && ISTAT.get(olduren.getUUID()) != null ? olduren : null); // LoL duyurucusu: başlık + Ace

		int hedef = Ayarlar.get().macHedefOldurme;
		if (hedef > 0 && maviSkor >= hedef) bitir(server, Takimlar.MAVI);
		else if (hedef > 0 && kirmiziSkor >= hedef) bitir(server, Takimlar.KIRMIZI);
		return false;
	}

	/** Şampiyon öldürme TP'si: öldüren + asistçiler + yakındaki yaşayan takım arkadaşları ({@link Deneyim}). */
	private static void oldurmeTp(MinecraftServer server, ServerPlayer kurban, ServerPlayer olduren, Map<UUID, Integer> kayit) {
		if (olduren == null) return;
		List<ServerPlayer> asistciler = new ArrayList<>();
		for (Map.Entry<UUID, Integer> en : kayit.entrySet()) {
			if (oyunSuresi - en.getValue() > asistPenceresi() || en.getKey().equals(olduren.getUUID())) continue;
			ServerPlayer a = server.getPlayerList().getPlayer(en.getKey());
			if (a != null) asistciler.add(a);
		}
		Deneyim.sampiyonOldu(kurban, olduren, asistciler, yasayanDostlar(server, Takimlar.takimi(olduren)));
		Dukkan.oldurme(kurban, olduren, asistciler);
	}

	/** Bir takımın maçta yaşayan şampiyonları (TP paylaşımı için). */
	public static List<ServerPlayer> yasayanDostlar(MinecraftServer server, String takim) {
		List<ServerPlayer> l = new ArrayList<>();
		for (ServerPlayer p : katilimcilar(server)) {
			if (takim != null && takim.equals(Takimlar.takimi(p)) && !oluMu(p) && !p.isSpectator()) l.add(p);
		}
		return l;
	}

	/**
	 * Maç başı/sonu: maç öncesinden (kum havuzu, seçim aşaması) ya da maçtan kalan şampiyon kaynaklı her şey kalkar
	 * (yoldaşlar, alanlar, tuzaklar, kalkanlar, kitle kontrol, yükler...; liste {@link com.kuzencraft.sampiyonlar.champion.MacTemizligi})
	 * ve dikilmiş totemler.
	 */

	/** Oyuncunun şu anki yeniden doğma süresi (tick): şampiyon seviyesine ve oyun süresine göre ({@link #dogmaSuresi(int, int)}). */
	public static int dogmaSuresi(ServerPlayer p) {
		PlayerState ps = AbilityManager.durum(p);
		return dogmaSuresi(ps != null && ps.statlar != null ? ps.statlar.seviye : 1, oyunSuresi);
	}

	/**
	 * LoL yeniden doğma süresi (tick; wiki Death, {@code lol/mac.json → dogma}): seviyenin temel bekleyişi (BRW) × (1 + TIF).
	 * TIF 15:00'e kadar 0, sonra her yarım dakikada dilimin artışı kadar büyür (dilim sonunda durur), en çok {@code tifEnFazla}.
	 */
	public static int dogmaSuresi(int seviye, int oyunTick) {
		com.google.gson.JsonObject d = LolVeri.mac().getAsJsonObject("dogma");
		com.google.gson.JsonArray brw = d.getAsJsonArray("brw");
		double temel = brw.get(Math.max(0, Math.min(brw.size() - 1, seviye - 1))).getAsDouble();
		double dk = oyunTick / 1200.0, tif = 0;
		for (com.google.gson.JsonElement e : d.getAsJsonArray("tifDilimleri")) {
			com.google.gson.JsonArray dilim = e.getAsJsonArray();
			double bas = dilim.get(0).getAsDouble(), bit = dilim.get(1).getAsDouble();
			if (dk <= bas) continue;
			// Yarım dakikalık artış sayısı: tavan(2 × geçen dakika) (wiki "ceil"), dilimin kendi artış sayısıyla sınırlı
			double sayi = Math.min(Math.ceil(2 * (dk - bas) - 1.0E-9), Math.round(2 * (bit - bas)));
			tif += sayi * dilim.get(2).getAsDouble();
		}
		tif = Math.min(tif, d.get("tifEnFazla").getAsDouble());
		return (int) Math.round(temel * (1 + tif) * 20);
	}

	private static void dogur(ServerPlayer p) {
		hazirla(p);
		usseIsinla(p);
		UsKorumasi.baslat(p);
		p.sendOverlayMessage(Component.translatable("sampiyonlar.mac.yeniden_dogdun").withStyle(ChatFormatting.GREEN));
	}

	private static void hazirla(ServerPlayer p) {
		p.setGameMode(GameType.ADVENTURE); // haritayı kıramasınlar
		PlayerState ps = AbilityManager.durum(p);
		if (ps != null && ps.statlar != null) ps.statlar.mana = ps.statlar.maxMana();
		p.setHealth(p.getMaxHealth());
		p.getFoodData().eat(20, 1.0F);
		p.removeAllEffects();
		KitleKontrol.olumTemizle(p);
		AbilityManager.sayaclariSifirla(p);
	}

	/** Oyuncuyu takımının üssüne (fıskiye) ışınlar. Doğma ve geri çağırma kullanır. */
	public static void usseIsinla(ServerPlayer p) {
		VadiNoktalari n = VadiNoktalari.get(p.level().getServer());
		Istatistik s = ISTAT.get(p.getUUID());
		String takim = s != null ? s.takim : Takimlar.takimi(p);
		if (!n.hazir() || takim == null) return;
		VadiNoktalari.Us us = n.us(takim);
		ServerLevel level = VadiNoktalari.seviye(p.level().getServer());
		// Aynı takım üst üste doğmasın: üs çevresinde küçük dağılım
		double a = (p.getId() % 8) * Math.PI / 4;
		double x = us.x + Math.cos(a) * 1.5, z = us.z + Math.sin(a) * 1.5;
		double y = VadiNoktalari.oyuncuY(level, x, us.y, z); // bütün oyuncu kutusu boş, altı dolu (G3-8)
		p.teleportTo(level, x, y, z, Set.of(), us.yaw, 0, true);
		p.resetFallDistance();
	}

	// --- Mesajlar ve HUD -----------------------------------------------------------------------

	private static MutableComponent isim(Istatistik s) {
		return Component.literal(s.ad).withStyle(Takimlar.MAVI.equals(s.takim) ? ChatFormatting.BLUE : ChatFormatting.RED);
	}

	/** Takım başına K/Ö/A satırları. */
	public static List<Component> skorTablosu(MinecraftServer server) {
		List<Component> l = new ArrayList<>();
		l.add(Component.translatable("sampiyonlar.mac.skor", maviSkor, kirmiziSkor).withStyle(ChatFormatting.GOLD));
		for (String takim : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			for (Istatistik s : ISTAT.values()) {
				if (!takim.equals(s.takim)) continue;
				ServerPlayer p = server.getPlayerList().getPlayerByName(s.ad);
				Component sampiyon = p == null ? Component.literal("-") : adi(p.getAttached(Sampiyonlar.SECILI_SAMPIYON));
				l.add(isim(s).append(Component.literal("  ").append(sampiyon).append("  " + s.oldurme + " / " + s.olum + " / " + s.asist)
						.withStyle(ChatFormatting.WHITE)));
			}
		}
		return l;
	}

	private static Component adi(String id) {
		Champion c = ChampionRegistry.get(id);
		return c == null ? Component.literal("-") : com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(c);
	}

	private static void duyur(MinecraftServer server, Component c) {
		server.getPlayerList().broadcastSystemMessage(c, false);
	}

	private static void baslik(ServerPlayer p, Component ust, Component alt) {
		p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 50, 15));
		p.connection.send(new ClientboundSetSubtitleTextPacket(alt));
		p.connection.send(new ClientboundSetTitleTextPacket(ust));
	}

	/**
	 * Tab skor tablosu: her alıcıya ayrı. Düşmanın ulti durumu ve altını (LoL'deki gibi; hile olmasın diye hiç gönderilmez,
	 * -1) gizli; seviyesi, CS'i ve eşyaları son görüldüğü hâliyle ({@link SonGorulen}); maç bitince ve tam görüşlü
	 * izleyiciye herkesinki açık ve güncel. Satırlar takım, sonra rol sırasıyla (Üst, Orman,
	 * Orta, Nişancı, Destek; rolsüzler sonda).
	 */
	private static void tabloGonder(MinecraftServer server) {
		if (asama == Asama.BEKLEME) return;
		for (ServerPlayer alici : server.getPlayerList().getPlayers()) {
			// Yalnız kadro ve maçın dünyasındaki izleyiciler (U5); diğerlerine boş tablo hudGonder'de bir kez gider
			if (!macIlgilisi(alici) || !ServerPlayNetworking.canSend(alici, TabloPayload.TYPE)) continue;
			ServerPlayNetworking.send(alici, new TabloPayload(tabloSatirlari(server, alici)));
		}
	}

	private static final com.kuzencraft.sampiyonlar.network.DegisinceGonder OBJEKTIF_GIDEN = new com.kuzencraft.sampiyonlar.network.DegisinceGonder();

	/** Objektif zamanlayıcıları ve takımların ejderhaları: herkese açık, aynı paket; yalnız değişince (zamanlar mutlak saniye). */
	private static void objektifGonder(MinecraftServer server) {
		if (asama != Asama.OYUN && asama != Asama.BITTI) return;
		var durum = Epikler.objektifDurumu(server);
		for (ServerPlayer alici : server.getPlayerList().getPlayers()) {
			if (!macIlgilisi(alici) || !ServerPlayNetworking.canSend(alici, com.kuzencraft.sampiyonlar.network.ObjektifPayload.TYPE)) continue;
			if (OBJEKTIF_GIDEN.gerekli(alici, durum, server.getTickCount())) ServerPlayNetworking.send(alici, durum);
		}
	}

	/**
	 * {@link #tabloGonder} için bir alıcının göreceği satırlar (testler de doğrudan bakar). Kadroda olmayan alıcı (izleyici)
	 * için iki takım da "rakip"tir: altın ve ulti süresi yalnız tam görüşlü izleyiciye ({@link Sis#serbestGorur}: op +
	 * izleyici/yaratıcı) gider (M5); yoksa izleyen arkadaşına rakibin ultisini/altınını haber verebilirdi. Seviye, CS ve
	 * eşya da aynı kurala bağlı: diğer izleyici iki takımın da en son gördüğü hâli alır ({@link SonGorulen}).
	 */
	public static List<TabloPayload.Satir> tabloSatirlari(MinecraftServer server, ServerPlayer alici) {
		Istatistik a = ISTAT.get(alici.getUUID());
		boolean hepsiAcik = a == null && Sis.serbestGorur(alici);
		List<TabloPayload.Satir> satirlar = new ArrayList<>();
		for (Map.Entry<UUID, Istatistik> en : ISTAT.entrySet()) {
			Istatistik s = en.getValue();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			String sampiyon = p == null ? "" : String.valueOf(p.getAttached(Sampiyonlar.SECILI_SAMPIYON) == null ? ""
					: p.getAttached(Sampiyonlar.SECILI_SAMPIYON));
			boolean dost = hepsiAcik || a != null && Objects.equals(a.takim, s.takim);
			int ulti = -1;
			if (p != null && dost) {
				PlayerState ps = AbilityManager.durum(p);
				ulti = ps == null ? -1 : (ps.sayaclar[3] + 19) / 20;
			}
			if (p != null) seviyeGuncelle(p, s);
			if (p != null) s.rol = Roller.rol(p); // çevrimdışıyken son bilinen rolüyle yerinde kalır
			// Sihirdar büyüleri herkese açık (LoL: rakibinki de görünür); bekleme süresi gönderilmez
			String[] buyuler = p == null ? null : com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.takili(p);
			String buyu1 = buyuler == null ? "" : buyuler[0], buyu2 = buyuler == null ? "" : buyuler[1];
			boolean acik = dost || asama == Asama.BITTI; // değilse altın gizli; seviye, CS, eşya son görüldüğü hâliyle
			SonGorulen.Kayit bilgi = acik ? new SonGorulen.Kayit(s.seviye, s.minyon, Dukkan.ikonlar(s.esyalar))
					: SonGorulen.bilinen(en.getKey());
			satirlar.add(new TabloPayload.Satir(s.ad, Takimlar.MAVI.equals(s.takim) ? 0 : 1, sampiyon, bilgi.seviye(), s.oldurme,
					s.olum, s.asist, bilgi.minyon(), acik ? s.altin : -1, (s.oluSure + 19) / 20, ulti, bilgi.esyalar(),
					s.rol, Odul.tabloOdulu(s), buyu1, buyu2));
		}
		// Rolsüz oyuncu (seçili role tekrar tıklayıp kaldıran) takımında kimsenin almadığı ilk rolün yerine konur; eskiden
		// hep en alta düşüyordu. Rolü olmayanlar da yine boş kalan roller sırasıyla yerleşir, boş rol kalmazsa sona.
		Map<TabloPayload.Satir, Integer> sira = new java.util.IdentityHashMap<>();
		for (int takim = 0; takim < 2; takim++) {
			java.util.Set<String> alinan = new java.util.HashSet<>();
			for (TabloPayload.Satir s : satirlar) if (s.takim() == takim) alinan.add(s.rol());
			java.util.ArrayDeque<Integer> bos = new java.util.ArrayDeque<>();
			for (Roller.Rol r : Roller.HEPSI) if (!alinan.contains(r.id())) bos.add(Roller.sira(r.id()));
			for (TabloPayload.Satir s : satirlar) {
				if (s.takim() != takim) continue;
				int i = Roller.sira(s.rol());
				sira.put(s, i < Roller.HEPSI.size() ? i : bos.isEmpty() ? Roller.HEPSI.size() : bos.poll());
			}
		}
		satirlar.sort(java.util.Comparator.comparingInt(TabloPayload.Satir::takim).thenComparingInt(sira::get));
		return satirlar;
	}

	/** Satırdaki seviyeyi şampiyonun güncel seviyesine eşitle. */
	static void seviyeGuncelle(ServerPlayer p, Istatistik s) {
		PlayerState ps = AbilityManager.durum(p);
		if (ps != null && ps.statlar != null) s.seviye = ps.statlar.seviye;
	}

	/** Yalnız testler için: maça çevrimdışı bir oyuncu satırı ekler (Tab sırası/gizliliği ölçmek için); null = siler. */
	public static Istatistik testSatiri(UUID u, String takim, String ad, String rol) {
		if (takim == null) {
			ISTAT.remove(u);
			return null;
		}
		Istatistik s = new Istatistik();
		s.takim = takim;
		s.ad = ad;
		s.rol = rol;
		ISTAT.put(u, s);
		return s;
	}

	/** Gerçekten hayatta ve sahada mı? (Maçta ölünce izleyici olan oyuncuda isAlive() hâlâ true'dur.) */
	public static boolean canliMi(LivingEntity e) {
		return e != null && e.isAlive() && !e.isRemoved()
				&& !(e instanceof ServerPlayer p && (p.isSpectator() || oluMu(p)));
	}

	/** Takımın nexusu (yoksa null). */
	public static Nexus nexus(String takim) {
		return Takimlar.MAVI.equals(takim) ? maviNexus : kirmiziNexus;
	}

	private static void hudGonder(MinecraftServer server) {
		if (asama == Asama.BEKLEME && !bosHudGonder) return;
		bosHudGonder = false;
		int kalan = switch (asama) {
			case SECIM -> (secimKalanTick() + 19) / 20;
			case BITTI -> (sayac + 19) / 20;
			default -> 0;
		};
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!ServerPlayNetworking.canSend(p, MacPayload.TYPE)) continue;
			// U5: maç durumu yalnız kadroya ve maçın dünyasındaki izleyicilere. Başka dünyadaki maç dışı oyuncuya "maç yok"
			// bir kez gider (maç başlarken ve Vadi'den çıkınca: istemcide eski durum asılı kalmasın), sonra hiçbir şey.
			if (asama != Asama.BEKLEME && !macIlgilisi(p)) {
				if (MAC_DISI.add(p)) {
					ServerPlayNetworking.send(p, MacPayload.BOS);
					if (ServerPlayNetworking.canSend(p, TabloPayload.TYPE)) ServerPlayNetworking.send(p, TabloPayload.BOS);
					if (ServerPlayNetworking.canSend(p, com.kuzencraft.sampiyonlar.network.ObjektifPayload.TYPE)) ServerPlayNetworking.send(p, com.kuzencraft.sampiyonlar.network.ObjektifPayload.BOS);
				}
				continue;
			}
			MAC_DISI.remove(p);
			Istatistik s = ISTAT.get(p.getUUID());
			int takim = s == null ? -1 : Takimlar.MAVI.equals(s.takim) ? 0 : 1;
			ServerPlayNetworking.send(p, new MacPayload(asama.ordinal(), kalan, oyunSuresi / 20, maviSkor, kirmiziSkor,
					Ayarlar.get().macHedefOldurme, takim, s == null ? 0 : s.oldurme, s == null ? 0 : s.olum, s == null ? 0 : s.asist,
					s == null ? 0 : (s.oluSure + 19) / 20, kazanan == null ? -1 : Takimlar.MAVI.equals(kazanan) ? 0 : 1,
					yuzde(maviNexus), yuzde(kirmiziNexus)));
		}
	}
}

package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Bir botun kararları (basit ama inandırıcı LoL davranışı). Her tick hareket girdisi (WASD gibi {@code xxa/zza}, zıplama)
 * verilir; kararlar zorluğa göre birkaç tick'te bir alınır. Karar, sıralı bir {@link Davranis} listesidir: ilk iş bulan
 * davranış kararı bitirir ({@link #karar}). Sıra:
 * <ol>
 *   <li>Seçimde: yasak kullanmaz; takımındaki insanlar kilitledikten sonra ({@link Mac#botSecebilir}) tercih ettiği (yoksa rolüne
 *       uygun rastgele) şampiyonu kilitler.</li>
 *   <li>Rakip kulesi kendisine vuruyorsa menzilden çıkar.</li>
 *   <li>Canı eşiğin altındaysa geri çekilir; güvendeyse geri çağırır; üste canı dolana kadar bekler (ve alışveriş yapar).</li>
 *   <li>Üste işi bittiyse koridora Işınlanma ({@link BotYetenek#isinlanmaDene}).</li>
 *   <li>Takım savaşı ({@link BotTakim}): yakında dostlar dövüşüyorsa gel, ortak odağa yüklen; sayıca azsa çekil.</li>
 *   <li>Koridor takası tepkisi ({@link BotTakas}; takım görevi koridordayken).</li>
 *   <li>Rakip şampiyon ({@link BotSavas}): son vuruş önce gelir; ölmek üzere olan rakip kovalanır; yoksa yalnız fırsatta
 *       kısa takas, sonra dalganın arkasına çekilme. Eşikler zorluğa göre ({@code botlar.json}).</li>
 *   <li>Üs savunması (görev SAVUN): savunulan yapıya dön.</li>
 *   <li>Epik amaç (görev TOPLAN/HEDEF epik): çukura toplan, ekip gelince saldır, ormancı Çarpma.</li>
 *   <li>Orman rolü ({@link BotOrman}): kampları rota sırasıyla keser, büyük canavara Çarpma; baskın. Koridora gitmez
 *       (grup kuşatması / savunma görevinde koridorcu gibi davranır).</li>
 *   <li>Altınla geri dönüş ({@link BotDukkan}).</li>
 *   <li>Kule kuşatması: kule dost minyona vururken ve son vuruş yokken kuleye vurur.</li>
 *   <li>Minyon: son vuruş (orta) / en zayıfa vuruş (kolay); minyonu korumayan rakip yapıya vurur.</li>
 *   <li>Yoksa görevin koridorunda, kendi minyon dalgasının biraz arkasında durur ({@link BotHareket#koridordaDur};
 *       savunmada yapının yanında).</li>
 * </ol>
 * Parçalar: algı kaydı {@link BotAlgi} (karar başına bir kez), yürüme/koridor {@link BotHareket}, şampiyon/minyon
 * dövüşü {@link BotSavas}, yetenek/büyü/eşya {@link BotYetenek}, orman/baskın {@link BotOrman}, alışveriş/altınla dönüş
 * {@link BotDukkan}, takım görevi {@link BotTakim}. Savaş sisine uyar: kendi takımından gizli birimi ({@link Sis#gizliMi})
 * görmez, hedeflemez.
 */
public final class BotZeka {
	public enum Zorluk {
		KOLAY("kolay"), ORTA("orta"), ZOR("zor");

		public final String id;

		Zorluk(String id) {
			this.id = id;
		}

		JsonObject ayar() {
			return Botlar.veri().getAsJsonObject("zorluk").getAsJsonObject(id);
		}

		public static Zorluk bul(String id) {
			for (Zorluk z : values()) if (z.id.equals(id)) return z;
			return ORTA;
		}
	}

	/** Karar zincirinin bir halkası: bu kararda iş bulduysa true (zincir durur). */
	@FunctionalInterface
	interface Davranis {
		boolean dene(BotAlgi a);
	}

	final Bot bot;
	final Zorluk zorluk;
	/** Komutla istenen şampiyon (seçimde önce o denenir); null = role göre. */
	final String tercih;
	/** Rol (ust/orman/orta/alt/destek); koridoru belirler. */
	String rol = "orta";
	final RandomSource rastgele = RandomSource.create();

	/** Koridor takası tepkisi (bana vuran rakip, öldürme menzili, cezalandırma). */
	final BotTakas takas;
	final BotHareket hareket;
	final BotSavas savas;
	final BotYetenek yetenek;
	final BotOrman orman;
	final BotDukkan dukkan;
	/** Şampiyona özel kurallar (Dört Kurşun, Kart Falcısı; {@link BotOzel}). */
	final BotOzel ozel;
	/** ARAM'a özel davranışlar (sağlık paketi, Tuttur; {@link BotAram}). */
	final BotAram aram;

	// --- Durum ---
	int sayac;
	private int secimBekleme = -1;
	boolean geriCekil;
	int sonHasar = -1000;
	private float sonCan = -1;
	/** Yürüme hedefi ve orada durma mesafesi (null = dur). */
	Vec3 hedefNokta;
	double durma = 1;
	/** Bu karar aralığında bakılan / saldırılan birim. */
	LivingEntity bakis, saldiriHedefi;
	/** Destek: yanında durduğu (son vuruşunu çalmadığı) dost. */
	ServerPlayer ortak;
	/** Bu kararda dalgayı itmek serbest mi (yakında görünen rakip şampiyon yok, {@code itmeDakika} geçti ya da takım görevi itme)? */
	boolean itmeSerbest;
	/** Takım görevinin koridoru ({@link BotTakim}; null = rolün koridoru): {@link BotHareket#koridor} bunu izler. */
	String gorevKoridoru;
	/** Bu kararda grup kuşatması var (son vuruş beklemeden dalgayı it; {@link BotSavas#minyonSec}). */
	boolean hizliItme;
	/** Bu kararda üs savunması görevi var (son vuruş beklemeden yapıya gelen dalgayı temizle). */
	boolean savunmada;
	/** Bu kararda dalga arkada kalınca geri yürümez, olduğu yerde (rakip kulesi menzili dışında) bekler ({@link BotHareket#koridordaDur}). */
	boolean dalgaBekle;
	/**
	 * Bu kararda dalga beklenmeden koridor boyunca yanına yürünecek yapı: grup kuşatmasının hedefi minyonsuz vurulabiliyorsa
	 * (açılmış nexus, {@link MacYapisi#minyonsuzVurulur}) o; yoksa null ({@link BotHareket#koridordaDur}).
	 */
	LivingEntity dalgasizHedef;

	/**
	 * Testler / hata ayıklama: son karar ("koridor", "son_vurus", "minyon", "takas", "oldur", "durt", "cekil", "kacis",
	 * "geri_cagir", "usde", "kule", "yapi", "orman", "orman_bekle", "gank"). Yalnız yazılır; karar bunu okumaz.
	 */
	public String durum = "";
	/** Testler: kullandığı yetenek sayısı. */
	public int yetenekSayisi;
	/** Testler: başlattığı takas sayısı (öldürme girişimleri hariç) ve Çarpma kullanımı. */
	public int takasSayisi, carpmaSayisi;
	/** Testler: dosta kullanılan yetenek, içilen iksir ve kullanılan eşya etkini sayısı. */
	public int dostYetenekSayisi, iksirSayisi, esyaSayisi;
	/** Testler: başlatılan baskın, altınla geri çağırma, sihirdar büyüsü (Sıçrama/Tutuşturma) sayısı. */
	public int baskinSayisi, altinDonusSayisi, buyuSayisi;
	/** Testler: son baskın değerlendirmesinin en iyi puanı (-1000 = aday yok). */
	public double sonBaskinPuani = -1000;
	/** Testler: baskın değerlendirme sayısı, aday bulunanların puan toplamı ve en yükseği. */
	public int baskinDegerlendirme;
	public double baskinPuanToplam, baskinEnIyi = -1000;

	/** Karar zinciri (sıra önemli: B1 türü hatalar sıradan doğar). */
	private final List<Davranis> davranislar = List.of(
			this::kuleKacisi, this::evrenselUlti, this::saglikPaketi, this::geriCekilme, this::isinlanma, this::takimSavasi, this::takasTepkisi, this::sampiyon, this::savunma,
			this::epikGorevi, this::ormanRolu, this::altinDonusu, this::takasSonrasiCekil, this::kusatma, this::minyonlar,
			this::yapilar, this::koridor);

	BotZeka(Bot bot, Zorluk zorluk, String tercih) {
		this.bot = bot;
		this.zorluk = zorluk;
		this.tercih = tercih;
		this.takas = new BotTakas(this);
		this.hareket = new BotHareket(this);
		this.savas = new BotSavas(this);
		this.yetenek = new BotYetenek(this);
		this.orman = new BotOrman(this);
		this.dukkan = new BotDukkan(this);
		this.ozel = new BotOzel(this);
		this.aram = new BotAram(this);
		// Aynı tick'te eklenen botlar aynı tick'te karar vermesin (B7): karar evresini sırayla kaydır
		this.sayac = siraSayaci++ % 20;
	}

	/** Eklenen bot sırası (karar evresini kaydırmak için). */
	private static int siraSayaci;

	public Zorluk zorluk() {
		return zorluk;
	}

	public String rol() {
		return rol;
	}

	/**
	 * Ormancı gibi mi davranır (kamp, gank, minyonsuz dövüş)? ARAM'da orman yok (Ar-Ge 26): rolü yanlışlıkla "orman" kalsa da
	 * koridorcu gibi davranır ({@link Botlar#rolSirasi} ARAM'da ormanı zaten vermez).
	 */
	boolean ormanci() {
		return "orman".equals(rol) && !MacModu.aram();
	}

	/** Testler: şampiyona özel bot kuralları ({@link BotOzel}). */
	public BotOzel ozel() {
		return ozel;
	}

	/** Testler: koridorunda kendi nexusundan ilerlemesi (blok). */
	public double koridorIlerlemesi() {
		return BotHareket.ilerleme(hareket.koridorYolu(), bot.position());
	}

	/** Testler: geri çekiliyor mu (can eşiğin altına indi, üste dönüyor)? */
	public boolean geriCekiliyor() {
		return geriCekil;
	}

	/** Testler: şu an otomatik saldırdığı birim (yoksa null). */
	public LivingEntity saldiriHedefi() {
		return saldiriHedefi;
	}

	/** Testler: yürüme hedefi (null = dur). */
	public Vec3 hedefNokta() {
		return hedefNokta;
	}

	/** Testler: gerçekte yürünen hedef (kendi nexusunun yapısının içindeki hedef halkanın dışına taşınmış; {@link BotHareket#kendiNexusunDisinda}). */
	public Vec3 yuruyusHedefi() {
		return hareket.kendiNexusunDisinda(hedefNokta, bot.position());
	}

	/** Testler: hedefte durma mesafesi. */
	public double durma() {
		return durma;
	}

	/** Testler: takılma sayacı (saniyede bir artar; yerinden oynayınca 0). */
	public int takilma() {
		return hareket.takilma;
	}

	/** Testler: gerçekleşen takılma kurtarma ışınlanması sayısı ({@link BotHareket}). */
	public int kurtarma() {
		return hareket.kurtarma;
	}

	/** Testler: son kurtarma ışınlanmasının yeri, durumu, hedefi. */
	public String sonKurtarma() {
		return hareket.sonKurtarma;
	}

	/** Testler: takılınca kapatılan yol ağı düğümü sayısı ve sonuncusu. */
	public int dugumKapatma() {
		return hareket.dugumKapatma;
	}

	public String sonDugumKapatma() {
		return hareket.sonDugumKapatma;
	}

	int ayarInt(String a) {
		return zorluk.ayar().get(a).getAsInt();
	}

	double ayar(String a) {
		return zorluk.ayar().get(a).getAsDouble();
	}

	/** Hareketi bırakır (bu tick hiç girdi yok). */
	void dur() {
		hedefNokta = null;
		saldiriHedefi = null;
		bakis = null;
		bot.xxa = 0;
		bot.zza = 0;
		bot.setJumping(false);
	}

	void tick() {
		sayac++;
		Mac.Asama asama = Mac.asama();
		if (asama == Mac.Asama.SECIM) {
			secim();
			dur();
			return;
		}
		if (asama != Mac.Asama.OYUN || Mac.istatistik(bot) == null) {
			geriCekil = false;
			dur();
			return;
		}
		if (Mac.oluMu(bot) || bot.isSpectator() || !bot.isAlive()) {
			// Ölüyken de alışveriş (LoL); doğunca temiz başlasın
			if (dukkan.alisverisBekleme-- <= 0 && Dukkan.dukkanda(bot)) dukkan.alisveris();
			geriCekil = false;
			hareket.yol = null;
			// Ölünce baskın ve takas biter (doğunca eski hedefin peşine düşmesin)
			if (orman.gankHedefi != null) orman.gankBitir();
			if (savas.takasHedefi != null) savas.takasBitir();
			dur();
			return;
		}
		ozel.tick(); // kart seçimi, Yol Falı ikinci basışı (karar aralığından bağımsız, her tick)
		if (elle) {
			hareket.hareket(); // testler: kararı test verir (elleYuru), zekâ yalnız yürütür
			return;
		}
		oyun();
		hareket.hareket();
	}

	/** Testler: son ARAM sağlık paketi kararının gerekçesi ("git", "can", "kule", "yol", "uzak", "ileri", "hazir_degil"). */
	public String paketGerekcesi() {
		return aram.paketGerekcesi;
	}

	/**
	 * Testler: bu konumdaki (hazır sayılan) pakete şimdi gidilir mi (null) ya da neden gidilmez ({@link BotAram#paketEngeli}).
	 * @param paketTakimi paket yuvasının tarafı (null = rakip tarafı)
	 */
	public String paketEngeli(Vec3 konum, String paketTakimi) {
		return aram.paketEngeli(konum, paketTakimi, true, bot.getHealth() / Math.max(1, bot.getMaxHealth()), Takimlar.takimi(bot), hareket.koridorYolu());
	}

	/** Testler: son Tuttur atılma kararının gerekçesi ("atil", "can", "kule", "sayi", "sampiyon_degil"). */
	public String karTopuGerekcesi() {
		return aram.karTopuGerekcesi;
	}

	/** Testler: Tuttur atış / atılma sayısı. */
	public int karTopuAtis() {
		return aram.karTopuAtis;
	}

	public int karTopuAtilma() {
		return aram.karTopuAtilma;
	}

	/** Testler: işaretli {@code h}'ye şimdi atılır mı (null) ya da neden atılmaz ({@link BotAram#atilmaEngeli}). */
	public String karTopuAtilmaEngeli(LivingEntity h) {
		return aram.atilmaEngeli(h, bot.getHealth() / Math.max(1, bot.getMaxHealth()), Takimlar.takimi(bot));
	}

	/** Testler: koridor takası tepkisi ({@link BotTakas}) kapalı (önce/sonra karşılaştırması, BotTakasTest). */
	public static boolean takasKapali;

	/** Testler: koridor takası tepkisinin son gerekçesi ({@link BotTakas}). */
	public String takasGerekcesi() {
		return takas.sonGerekce;
	}

	/** Testler: elle sürülen bot (maçta karar vermez; {@link #elleYuru} ile yürür, saldırıyı test yapar). */
	public boolean elle;

	/** Testler (elle sürülen bot): {@code nokta}'ya yürü (null = dur), {@code bakilan}'a bak. */
	public void elleYuru(Vec3 nokta, double durma, LivingEntity bakilan) {
		hedefNokta = nokta;
		this.durma = durma;
		bakis = bakilan;
	}

	// --- Seçim ---------------------------------------------------------------------------------------------

	private void secim() {
		if (secimBekleme < 0) secimBekleme = 20 + rastgele.nextInt(60); // insan gibi biraz düşünsün
		if (--secimBekleme > 0) return;
		secimBekleme = 20;
		Mac.Istatistik s = Mac.istatistik(bot);
		if (s == null) return;
		if (Mac.yasakta(bot)) {
			if (!s.yasakKilitli) Mac.yasakla(bot, "", true);
			return;
		}
		if (s.kilitli) return;
		// İnsan önce: takımdaki insanların hepsi kilitlemeden (ya da süre dolup botların ek süresi başlamadan) seçme;
		// yoksa insanın oynamak istediği şampiyonu kapabilir (insanın ön seçimini zaten almaz: Botlar.rastgeleSampiyon)
		if (!Mac.botSecebilir(bot)) return;
		// Komutla istenen şampiyon önce; yoksa her maç rol havuzundan yeniden rastgele (bekleme aşamasındaki şampiyon
		// tekrar denenmez: her el aynı şampiyonlar gelmesin, Botlar.rastgeleSampiyon son maçları da seyrekleştirir)
		if (tercih != null) {
			Champion t = ChampionRegistry.get(tercih);
			if (t != null && Mac.secimKontrol(bot, t) == null) {
				ModNetworking.sec(bot, tercih);
				if (s.kilitli) return;
			}
		}
		String takim = Takimlar.takimi(bot);
		Champion c = Botlar.rastgeleSampiyon(takim, Botlar.takimdakiler(bot.level().getServer(), takim), rol, Mac.botKapali(bot)); // A13: rakibin kilitledikleri ve insanların ön seçimi de
		ModNetworking.sec(bot, c.id());
	}

	// --- Oyun ----------------------------------------------------------------------------------------------

	private void oyun() {
		PlayerState ps = AbilityManager.durum(bot);
		if (ps == null || ps.statlar == null) {
			dur();
			return;
		}
		Statlar st = ps.statlar;
		yetenek.dereceArtir(ps, st);
		if (Dukkan.dukkanda(bot)) {
			if (dukkan.alisverisBekleme-- <= 0) dukkan.alisveris();
		} else {
			dukkan.alisverisBekleme = 0;
		}
		float can = bot.getHealth();
		if (sonCan >= 0 && can < sonCan - 0.01F) sonHasar = sayac;
		sonCan = can;
		if (GeriCagir.kanalda(bot)) {
			durum = "geri_cagir";
			dur();
			return;
		}
		if (com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.isinlaniyor(bot)) { // kanal + atılma
			durum = "isinlanma";
			dur();
			return;
		}
		if (yetenek.evrenselKanalda() || ozel.kanalda()) {
			durum = "ulti_kanal";
			dur();
			return;
		}
		if (KitleKontrol.sersemMi(bot) || KitleKontrol.havadaMi(bot) || KitleKontrol.bastirildiMi(bot) || KitleKontrol.korkuMu(bot)) {
			dur();
			return;
		}
		// Karar aralığında saldırı hedefine vurmayı sürdür (saldırı hızı karar sıklığından bağımsız)
		if (sayac % ayarInt("karar") != 0) {
			if (saldiriHedefi != null && saldiriHedefi.isAlive() && kenarMesafe(saldiriHedefi) <= menzil(st) + 0.3) {
				bak(saldiriHedefi, false);
				OtomatikSaldiri.dene(bot, saldiriHedefi);
			}
			return;
		}
		saldiriHedefi = null;
		bakis = null;
		karar(ps, st);
	}

	/** Algıyı toplar, kararı bozmayan hazırlıkları yapar, sonra davranış zincirini sırayla dener. */
	private void karar(PlayerState ps, Statlar st) {
		BotAlgi a = BotAlgi.topla(this, ps, st);
		if (com.kuzencraft.sampiyonlar.champion.OlumErtele.aktif(bot)) {
			hortlak(a);
			return;
		}
		ortak = yetenek.destekOrtagi(a.yol);
		ozel.karar(a); // Yol Falı, tuzak, altın kartla karşılık (kararı bozmaz)
		aram.karTopu(a); // ARAM: Tuttur atışı / işaretliye atılma (kararı bozmaz)
		// Eşya etkinleri / iksir ve dosta yetenek (kararı bozmaz; üste gerek yok)
		if (!Dukkan.dukkanda(bot)) {
			yetenek.esyaKullan(a.oran, a.rakipler);
			yetenek.dostYetenekDene(ps, st, a.rakipler);
		}
		// Dalga itme serbest mi (B2): yakında görünen rakip şampiyon yok ya da maç ilerledi
		savunmada = a.gorev.tur() == BotTakim.GorevTuru.SAVUN;
		itmeSerbest = a.rakipler.isEmpty() || Mac.oyunSuresi() > ayar("itmeDakika") * 1200 || itmeGorevi(a.gorev) || savunmada;
		hizliItme = a.gorev.tur() == BotTakim.GorevTuru.HEDEF && !a.gorev.epik();
		dalgaBekle = hizliItme || a.gorev.tur() == BotTakim.GorevTuru.IT && a.rakipler.isEmpty();
		dalgasizHedef = hizliItme && a.gorev.hedef() instanceof MacYapisi y && y.minyonsuzVurulur() ? a.gorev.hedef() : null;
		for (Davranis d : davranislar) if (d.dene(a)) return;
	}

	// --- Davranış zinciri ----------------------------------------------------------------------------------

	/** 1) Kule bana vuruyor: menzilden çık (tek vuruşluk rakibi / baskında ölmek üzere olanı bitirirken değil). */
	private boolean kuleKacisi(BotAlgi a) {
		for (Kule k : a.rakipKule) {
			if (k.hedef() == bot && !savas.kuleDalisi(a.st)) {
				durum = "kule";
				hareket.geriGit(a.yol, k.menzil() + 3, k);
				return true;
			}
		}
		return false;
	}

	/**
	 * Ertelenmiş ölüm (hortlak): can 1 ama hasar almaz, yürüyemez. Kaçmaz: önce evrensel ulti, sonra menzildeki en yakın
	 * rakibe yetenek.
	 */
	private void hortlak(BotAlgi a) {
		durum = "hortlak";
		dur();
		if (yetenek.evrenselDene(a, true)) return;
		ServerPlayer en = null;
		for (ServerPlayer p : a.rakipler) if (en == null || p.distanceToSqr(bot) < en.distanceToSqr(bot)) en = p;
		if (en != null) yetenek.yetenekDene(en, a.ps, a.st);
	}

	/** 1b) Güvendeyken haritadaki öldürülecek rakibe evrensel ulti (az canla kaçarken de). */
	private boolean evrenselUlti(BotAlgi a) {
		if (!yetenek.evrenselDene(a, false)) return false;
		durum = "evrensel_ulti";
		return true;
	}

	/** 1c) ARAM: canım düşükse uygun hazır sağlık paketine yürü ({@link BotAram#paket}; klasikte hiç). */
	private boolean saglikPaketi(BotAlgi a) {
		return aram.paket(a);
	}

	/** 2) Geri çekil / geri çağır / üste iyileş; mana bitti ve can yarıya yakınsa üsse dön. */
	private boolean geriCekilme(BotAlgi a) {
		if (a.oran < ayar("geriCekil") + tehlikePayi(a)) geriCekil = true;
		// Kaçarken can yeniden doldu (iksir, destek iyileştirmesi, yenilenme): kaçış biter, geri çağırma sürüyorsa bozulmaz
		else if (geriCekil && a.oran >= 0.9 && !GeriCagir.kanalda(bot)) geriCekil = false;
		// ARAM: fıskiye yenilemez, geri çağırma yok (Ar-Ge 26): üsse kadar kaçıp orada can beklemek botu maç boyu üste
		// kilitliyordu. Tehlike geçince (hasar yok, yakında rakip/minyon/kule yok) kaçış biter, bot koridora döner.
		if (geriCekil && MacModu.aram() && !hareket.tehlikede(a.rakipler, a.rakipMinyon, a.rakipKule)) geriCekil = false;
		if (geriCekil) {
			hareket.kac(a.yol, a.oran, a.rakipler, a.rakipMinyon, a.rakipKule, a.ps, a.st);
			return true;
		}
		if (Dukkan.dukkanda(bot) && a.oran < 0.75 && !MacModu.aram()) {
			durum = "usde";
			dur();
			return true;
		}
		// Mana bitti, can da yarıya yakın: koridorda kalmak boşuna (LoL'de olduğu gibi üsse dön)
		Statlar st = a.st;
		if (!MacModu.aram() && st.veri.kaynak == com.kuzencraft.sampiyonlar.stat.LolVeri.Kaynak.MANA && st.maxMana() > 0 && st.mana < st.maxMana() * 0.12 && a.oran < 0.6) {
			geriCekil = true;
			hareket.kac(a.yol, a.oran, a.rakipler, a.rakipMinyon, a.rakipKule, a.ps, a.st);
			return true;
		}
		return false;
	}

	/**
	 * Geri çekilme eşiğine ek (İ7, hayatta kalma): {@code tehlikeMesafe} blokta görünen rakip şampiyon, benimle birlikte
	 * oradaki dostlardan fazlaysa fark başına {@code tehlikePay} (en çok iki kişilik), oradaki bir rakibin can oranı benimkinden
	 * {@code canFark} kadar fazlaysa {@code canFarkPay}, rakip kulesi bana vuruyorsa {@code kulePay}. Sayıca az, güçlü rakibin
	 * karşısında ya da kule altında kalan bot canı tükenmeden çekilir (ölçümde ölümlerin çoğu geç başlayan kaçıştaydı).
	 */
	double tehlikePayi(BotAlgi a) {
		double pay = 0;
		double r = ayar("tehlikeMesafe");
		int rakip = 0;
		boolean guclu = false;
		for (ServerPlayer p : a.rakipler) {
			if (p.distanceTo(bot) >= r) continue;
			rakip++;
			if (p.getHealth() / Math.max(1, p.getMaxHealth()) >= a.oran + ayar("canFark")) guclu = true;
		}
		if (guclu) pay += ayar("canFarkPay");
		if (rakip > 0) {
			int dost = 1;
			for (ServerPlayer p : bot.level().getEntitiesOfClass(ServerPlayer.class, bot.getBoundingBox().inflate(r, 6, r))) {
				if (p != bot && Mac.katilimciMi(p) && !Mac.oluMu(p) && !p.isSpectator() && a.takim.equals(Takimlar.takimi(p))) dost++;
			}
			if (rakip > dost) pay += Math.min(2, rakip - dost) * ayar("tehlikePay");
		}
		for (Kule k : a.rakipKule) {
			if (k.hedef() == bot) {
				pay += ayar("kulePay");
				break;
			}
		}
		return pay;
	}

	/** 2b) Koridor takası tepkisi (BotTakas): öldürme menzili, bana vuran rakibe karşılık / içeri gir / geri çekil, cezalandır. */
	private boolean takasTepkisi(BotAlgi a) {
		// Epik görevde koridor takası tepkisi yok (geri çekilme koridor yolunu izler, çukur koridorda değil). Üs savunmasında
		// var: savunulan yapı koridorda (görev koridoru onun koridoru, geri çekilme kendi üssüne doğru) ve savunmanın işi yapıya
		// gelen şampiyona karşılık vermek; yoksa bot yapının yanında durup karşılıksız dövülüyordu (BotTakasTest tur 2)
		if (a.gorev.epik()) return false;
		BotSavas.MinyonSecimi sv = ormanci() || ortak != null ? null : savas.minyonSec(a.rakipMinyon, a.dostMinyon, a.st, a.menzil);
		Minyon sonVurusMinyonu = sv == null ? null : sv.minyon();
		boolean sonVurusVar = sv != null && sv.sonVurus() && kenarMesafe(sonVurusMinyonu) <= a.menzil + 0.3;
		BotTakas.Tepki tepki = takasKapali ? BotTakas.Tepki.YOK : takas.karar(sayac, sayac < savas.takasBekleme, a.st, a.oran, a.menzil,
				yetenek.yetenekMenzili(a.ps, a.st), a.rakipler, a.rakipMinyon, a.dostMinyon, a.rakipKule);
		switch (tepki.tur()) {
			case OLDUR -> savas.takasBaslat(tepki.hedef(), true, a.oran);
			case KARSILIK, ICERI, CEZA -> {
				if (savas.takasHedefi != tepki.hedef() && !(savas.takasOldur && savas.takasHedefi != null)) {
					savas.takasBaslat(tepki.hedef(), false, a.oran);
					takasSayisi++;
				}
			}
			case GERI -> {
				if (savas.takasHedefi != null && !savas.takasOldur) savas.takasBitir();
				if (savas.takasHedefi == null) {
					durum = "geri";
					// Menzilimde son vuruş varsa al (yürümeden), yoksa vuranın menzilinden çık
					if (sonVurusVar) savas.saldir(sonVurusMinyonu, a.st);
					else hareket.geriGit(a.yol, tepki.geriMesafe(), tepki.hedef());
					return true;
				}
			}
			case YOK -> {}
		}
		return false;
	}

	/**
	 * 3) Rakip şampiyon. Koridor evresi (LoL): şimdi alınabilecek son vuruş önce gelir; rakibe yalnız fırsatta kısa takas
	 * (yetenek + birkaç vuruş), sonra dalganın arkasına çekilir; ölmek üzere olan rakip kovalanır. Destek ortağının
	 * yanındayken son vuruş yapmaz (altın nişancının).
	 */
	private boolean sampiyon(BotAlgi a) {
		a.minyonsuz = ormanci() && !ormanDisi(a.gorev) || ortak != null;
		a.minyonSecimi = a.minyonsuz ? null : savas.minyonSec(a.rakipMinyon, a.dostMinyon, a.st, a.menzil);
		Minyon minyon = a.minyonSecimi == null ? null : a.minyonSecimi.minyon();
		a.sonVurus = minyon != null && a.minyonSecimi.sonVurus() && !kuleAltinda(minyon, a.rakipKule, a.dostMinyon);
		if (savas.sampiyonKarari(a)) {
			if (ormanci() && orman.gankHedefi != null) durum = "gank_vur";
			return true;
		}
		return false;
	}

	/** 4) Orman rolü: koridora gitmez. */
	private boolean ormanRolu(BotAlgi a) {
		if (!ormanci() || ormanDisi(a.gorev)) return false;
		orman.orman(a.ps, a.st, a.oran, a.rakipKule, a.rakipler);
		return true;
	}

	/** Altın biriktiyse ve an uygunsa (yakında rakip minyon yok: dalga itildi ya da arada) geri çağır. */
	private boolean altinDonusu(BotAlgi a) {
		boolean itildi = true;
		for (Minyon m : a.rakipMinyon) if (m.distanceTo(bot) < 16) itildi = false;
		// B1: vurulabilir rakip yapı varken (dalga itildi, kule dost minyonla uğraşıyor) "an uygun" sayılmaz: önce yapıya vur
		a.yapi = savas.yapiHedefi(a.rakipMinyon, a.rakipYapi, a.dostMinyon, a.menzil);
		return dukkan.geriDon(a.oran, a.st, a.rakipler, a.rakipKule, itildi && a.yapi == null);
	}

	/** Üste işi bitti: koridora yürümek yerine Işınlanma ({@link BotYetenek#isinlanmaDene}). */
	private boolean isinlanma(BotAlgi a) {
		if (!yetenek.isinlanmaDene(a)) return false;
		durum = "isinlanma";
		dur();
		return true;
	}

	/** Takastan sonra kısa süre geri çekil (son vuruş yine alınır). */
	private boolean takasSonrasiCekil(BotAlgi a) {
		if (sayac < savas.cekilBitis && !a.sonVurus) {
			durum = "cekil";
			hareket.koridordaDur(a.yol, a.dostMinyon, a.menzil, 4);
			return true;
		}
		return false;
	}

	/** 5) Minyonlar. */
	private boolean minyonlar(BotAlgi a) {
		if (a.minyonSecimi == null && !a.minyonsuz) {
			a.minyonSecimi = savas.minyonSec(a.rakipMinyon, a.dostMinyon, a.st, a.menzil);
		}
		Minyon minyon = a.minyonSecimi == null ? null : a.minyonSecimi.minyon();
		if (minyon != null && !kuleAltinda(minyon, a.rakipKule, a.dostMinyon)) {
			durum = a.minyonSecimi.sonVurus() ? "son_vurus" : "minyon";
			savas.saldir(minyon, a.st);
			return true;
		}
		return false;
	}

	/** 6) Yapı: yakında rakip minyon yoksa ve kule başkasıyla (dost minyonla) uğraşıyorsa / kule değilse. */
	private boolean yapilar(BotAlgi a) {
		if (a.yapi == null) return false;
		durum = "yapi";
		savas.saldir(a.yapi, a.st);
		return true;
	}

	/** 7) Koridorda dalganın arkasında dur (savunmada savunulan yapının yanında; grup toplanırken biraz geride). */
	private boolean koridor(BotAlgi a) {
		BotTakim.Gorev g = a.gorev;
		if (g.tur() == BotTakim.GorevTuru.SAVUN && g.nokta() != null) {
			durum = "savun";
			hedefNokta = g.nokta();
			durma = 5;
			return true;
		}
		boolean toplan = g.tur() == BotTakim.GorevTuru.TOPLAN && !g.epik();
		hareket.koridordaDur(a.yol, a.dostMinyon, a.menzil, toplan ? 3 : 0);
		if (toplan) durum = "grup_toplan";
		else if (g.tur() == BotTakim.GorevTuru.HEDEF) durum = "grup_it";
		else if (g.tur() == BotTakim.GorevTuru.IT) durum = "it";
		return true;
	}

	// --- Takım görevleri (BotTakim) -------------------------------------------------------------------------

	/** Görev dalgayı itmeyi istiyor mu (itme ya da grup kuşatması)? */
	private static boolean itmeGorevi(BotTakim.Gorev g) {
		return g.tur() == BotTakim.GorevTuru.IT || g.tur() == BotTakim.GorevTuru.HEDEF && !g.epik();
	}

	/** Ormancı bu kararda ormanı bırakıyor mu (grup kuşatması ya da savunma; epikte ormanRolu'ndan önce gelir)? */
	private static boolean ormanDisi(BotTakim.Gorev g) {
		return g.tur() == BotTakim.GorevTuru.SAVUN || !g.epik() && (g.tur() == BotTakim.GorevTuru.TOPLAN || g.tur() == BotTakim.GorevTuru.HEDEF);
	}

	/**
	 * 2a) Takım savaşı (Ar-Ge 4, 3.2): {@code katilimMesafe} içinde dostlar rakiple dövüşüyorsa ({@link BotTakim.Savas}).
	 * Sayıca {@code sayiFarki}'ndan fazla azsak içindeysem çekil, dışındaysam gelme. Değilse (canım {@code katilimCan}
	 * üstünde) gel ve ortak odağa ({@link BotTakim#odak}, yoksa savaştaki en yakın rakip) öldürme takasıyla yüklen. Koridor
	 * evresinde 4 kişiden küçük, içinde olduğum dövüş koridor takasıdır ({@link BotTakas}); karışmaz.
	 */
	private boolean takimSavasi(BotAlgi a) {
		if (orman.gankHedefi != null) return false;
		BotTakim t = BotTakim.get(a.takim);
		BotTakim.Savas s = t.enYakinSavas(bot.position(), ayar("katilimMesafe"));
		if (s == null) return false;
		// Üs savunmasına giderken yoldaki uzak dövüşe sapma (savunulan yapının yanındaki dövüş savunmanın kendisi)
		if (a.gorev.tur() == BotTakim.GorevTuru.SAVUN && a.gorev.nokta() != null
				&& BotAlgi.yatay(s.merkez(), a.gorev.nokta()) > BotTakim.savunmaAyar().get("savasSapma").getAsDouble()) return false;
		double d = BotAlgi.yatay(bot.position(), s.merkez());
		boolean icinde = d < 15;
		int kisi = s.dost() + s.rakip();
		boolean kalabalik = kisi >= 4 || t.evre == BotTakim.Evre.ORTA && kisi >= 3;
		if (icinde && !kalabalik) return false;
		int dost = s.dost() + (icinde ? 0 : 1);
		ServerPlayer yakin = null;
		for (ServerPlayer p : a.rakipler) if (yakin == null || p.distanceTo(bot) < yakin.distanceTo(bot)) yakin = p;
		if (s.rakip() > dost + ayar("sayiFarki")) {
			if (!icinde || yakin == null) return false;
			// Sayıca azız: savaştan çekil (koridor boyunca üsse doğru)
			durum = "savas_cekil";
			if (savas.takasHedefi != null) savas.takasBitir();
			hareket.geriGit(ormanci() ? hareket.enYakinKoridor() : a.yol, 14, yakin);
			return true;
		}
		if (a.oran < ayar("katilimCan")) return false;
		// Savaş rakip kulesinin altındaysa (dostu minyonu yoksa) gelme
		if (!icinde && kuleMenzilinde(s.merkez(), a.takim)) return false;
		double savasMenzil = Math.max(a.menzil, yetenek.yetenekMenzili(a.ps, a.st)) + ayar("savasMenzili");
		ServerPlayer h = null;
		if (t.odak != null && a.rakipler.contains(t.odak) && kenarMesafe(t.odak) <= savasMenzil + 4 && !kuleAltinda(t.odak, a.rakipKule, a.dostMinyon)) h = t.odak;
		if (h == null) {
			for (ServerPlayer p : a.rakipler) {
				if (BotAlgi.yatay(p.position(), s.merkez()) > 15 || kuleAltinda(p, a.rakipKule, a.dostMinyon)) continue;
				if (h == null || kenarMesafe(p) < kenarMesafe(h)) h = p;
			}
		}
		if (h == null) {
			if (icinde) return false;
			durum = "savasa_kos";
			hedefNokta = s.merkez();
			durma = 3;
			return true;
		}
		if (kenarMesafe(h) > savasMenzil) {
			durum = "savasa_kos";
			bakis = h;
			hedefNokta = h.position();
			durma = Math.max(0.5, a.menzil * 0.8);
			return true;
		}
		durum = "takim_savasi";
		savas.takasBaslat(h, true, a.oran);
		yetenek.buyuDene(h, a.st);
		yetenek.yetenekDene(h, a.ps, a.st);
		savas.saldir(h, a.st);
		return true;
	}

	/** Nokta, dost minyonu altında olmayan bir rakip kulesinin menzilinde mi? */
	private static boolean kuleMenzilinde(Vec3 p, String takim) {
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (!(y instanceof Kule k) || !k.isAlive() || takim.equals(k.takim()) || !k.sekilIcinde(p.x, p.z, 1)) continue;
			boolean dost = false;
			for (Minyon m : Minyonlar.canli()) if (m.isAlive() && takim.equals(m.takim()) && k.sekilIcinde(m.getX(), m.getZ(), 0.5)) dost = true;
			if (!dost) return true;
		}
		return false;
	}

	/** 3b) Üs savunması: savunulan yapıdan uzaktaysam oraya dön (yakınken minyon / şampiyon halkaları iş görür). */
	private boolean savunma(BotAlgi a) {
		BotTakim.Gorev g = a.gorev;
		if (g.tur() != BotTakim.GorevTuru.SAVUN || g.nokta() == null || BotAlgi.yatay(bot.position(), g.nokta()) < 14) return false;
		durum = "savun";
		hedefNokta = g.nokta();
		durma = 5;
		return true;
	}

	/** 3c) Epik amaç (ejderha / Gözcü / Baron): çukura toplan, ekip gelince saldır; ormancı Çarpma ile bitirir. */
	private boolean epikGorevi(BotAlgi a) {
		BotTakim.Gorev g = a.gorev;
		if (!g.epik() || !(g.hedef() instanceof EpikCanavar e) || !e.isAlive()) return false;
		bakis = e;
		if (g.tur() == BotTakim.GorevTuru.TOPLAN) {
			durum = "epik_toplan";
			hedefNokta = e.position();
			durma = 7;
			return true;
		}
		durum = "epik";
		if (ormanci()) orman.carpmaEpik(e);
		if (kenarMesafe(e) <= a.menzil + 2) yetenek.yetenekDene(e, a.ps, a.st);
		savas.saldir(e, a.st);
		return true;
	}

	/** 5a) Kule kuşatması: kule dost minyona vururken ve alınacak son vuruş yokken kuleye vur. */
	private boolean kusatma(BotAlgi a) {
		if (a.sonVurus) return false;
		Kule k = savas.kusatmaKulesi(a);
		if (k == null) return false;
		durum = "kusatma";
		savas.saldir(k, a.st);
		return true;
	}


	// --- Ortak yardımcılar ---------------------------------------------------------------------------------

	/** Birim, dost minyonu altında olmayan bir rakip kulesinin menzilinde mi? */
	boolean kuleAltinda(LivingEntity e, List<Kule> rakipKule, List<Minyon> dostMinyon) {
		for (Kule k : rakipKule) {
			if (k.sekilIcinde(e.getX(), e.getZ(), 1) && !BotAlgi.dostAltinda(k, dostMinyon)) return true;
		}
		return false;
	}

	/** Gerçek saldırı menzili: sunucu doğrulamasıyla aynı (şampiyonun her hedefe geçerli ek menzili dahil: Ak Melek 6/16. seviye). */
	double menzil(Statlar st) {
		PlayerState ps = AbilityManager.durum(bot);
		double ek = ps != null && ps.sampiyon != null && ps.statlar == st ? ps.sampiyon.surekliEkSaldiriMenzili(bot, ps) : 0;
		return OtomatikSaldiri.temelMenzil(st) + ek;
	}

	/** Gözden hedefin kutusuna en kısa mesafe ({@link OtomatikSaldiri} menzil ölçüsü). */
	double kenarMesafe(LivingEntity e) {
		return BotAlgi.kenarMesafe(bot, e);
	}

	/** Bakışı birime çevirir (gövde ortası; {@code ayak} = zemin nişanı). */
	void bak(LivingEntity e, boolean ayak) {
		Vec3 g = bot.getEyePosition();
		Vec3 h = ayak ? e.position() : e.getBoundingBox().getCenter();
		double dx = h.x - g.x, dy = h.y - g.y, dz = h.z - g.z;
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		bot.setYRot(yaw);
		bot.setYHeadRot(yaw);
		bot.setYBodyRot(yaw);
		bot.setXRot(pitch);
	}

	static float aciYaw(Vec3 yon) {
		return (float) Math.toDegrees(Math.atan2(-yon.x, yon.z));
	}
	static { MacDurumu.kanca("BotZeka.takasKapali", () -> takasKapali = false); } // sıfırlama defteri
}

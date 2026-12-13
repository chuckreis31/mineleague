package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.Deneyim;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Minyon dalgaları (LoL 26.1+): ilk dalga 0:30, sonra 30 sn (14:00'ten sonra 25, 30:00'dan sonra 20). Her dalgada
 * 3 yakın, (kuşatma), 3 büyücü; aralarında 0.792 sn. Kuşatma 3. dalgada başlar: 14 dk'ya kadar 3 dalgada bir, sonra
 * 2'de bir, 25 dk'dan sonra her dalga. Minyonlar 0:30'dan itibaren 90 sn'de bir güçlenir (yükseltme).
 * Süper minyon inhibitör gerektirir (henüz yok). Sayılar {@code lol_degerleri.json → minyonlar}.
 */
public final class Minyonlar {
	/** Aynı anda en fazla bu kadar minyon (sunucuyu korumak için; LoL'de dolu bir harita ~100). */
	public static final int EN_FAZLA = 180;
	/**
	 * Yaratık hızı özniteliğin KARESİYLE orantılı: {@code Mob.setSpeed} hem hızı hem ileri girdiyi (zza) aynı sayıya
	 * koyar, ivme = girdi × hız. Oyuncuda 0.1 → 4.317 blok/sn (girdi 0.98) → yaratıkta blok/sn = 44.05 × öznitelik²
	 * (zombi 0.23 → 2.33 blok/sn; MinyonTest 0.145 → 0.92 ölçtü).
	 */
	public static final double HIZ_SABITI = 4.317 / 0.1 / 0.98;

	private record Bekleyen(int tick, String takim, String koridor, Minyon.Tur tur) {}

	private record Saldiri(UUID kurban, int tick) {}

	private static final List<Minyon> CANLI = new ArrayList<>();
	private static final Deque<Bekleyen> SIRA = new ArrayDeque<>();
	private static final net.minecraft.util.RandomSource RASTGELE = net.minecraft.util.RandomSource.create();
	/** saldıran → son saldırdığı (minyon öncelik kuralı için) */
	private static final Map<UUID, Saldiri> SALDIRILAR = new HashMap<>();
	private static int sonrakiDalga = -1;
	private static int dalgaNo;
	private static int sonKusatmaDalgasi;
	/** Maç boyunca açık tutulan (bizim biletlediğimiz) parçalar; maç sonunda bırakılır. */
	private static final it.unimi.dsi.fastutil.longs.LongSet ZORLANAN = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
	private static ServerLevel zorlananDunya;
	/**
	 * Maç bölgesi bileti (M3): {@code /forceload} bileti ({@code FORCED}) gibi parçayı yükler ve çalıştırır ama <b>dünyaya
	 * kaydedilmez</b> (kalıcılık bayrağı yok). Eskiden {@code setChunkForced} kullanılıyordu: maç ortasında çöken sunucuda
	 * ~324 parça kalıcı yüklü kalıyordu (liste bellekteydi, bırakacak kimse kalmıyordu).
	 */
	public static final net.minecraft.server.level.TicketType MAC_BILETI = net.minecraft.core.Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.TICKET_TYPE, Sampiyonlar.id("mac_bolgesi"),
			new net.minecraft.server.level.TicketType(net.minecraft.server.level.TicketType.NO_TIMEOUT,
					net.minecraft.server.level.TicketType.FLAG_LOADING | net.minecraft.server.level.TicketType.FLAG_SIMULATION
							| net.minecraft.server.level.TicketType.FLAG_KEEP_DIMENSION_ACTIVE));
	/** Bilet yarıçapı: parçanın kendisi varlık çalıştırma düzeyinde olsun ({@code /forceload} ile aynı düzey). */
	private static final int BILET_YARICAPI = net.minecraft.server.level.ChunkLevel.byStatus(net.minecraft.server.level.FullChunkStatus.FULL)
			- net.minecraft.server.level.ChunkLevel.byStatus(net.minecraft.server.level.FullChunkStatus.ENTITY_TICKING);
	/** Dünya klasöründe ({@link MacKaydi#klasor}): eski sürümden kalan zorlanmış parçalar bir kez bırakıldı. */
	public static final String ESKI_PARCA_ISARETI = "eski_parcalar_birakildi";
	/** Testler için: dalgalar kapalı. */
	public static boolean dalgalarKapali;

	private Minyonlar() {}

	/** LoL hareket hızını (birim/sn) Minecraft hareket hızı özniteliğine çevirir. */
	public static double hizOzniteligi(double lolHiz) {
		return Math.sqrt(LolVeri.blok(lolHiz) / HIZ_SABITI);
	}

	/**
	 * LoL: üst ve alt koridor minyonları 2. dalgadan 14:00'e kadar doğunca ek hız alır: 2. dalgada +111, sonraki her dalga
	 * 4,5 az. (Orta koridor ve ilk dalga almaz.)
	 */
	public static double yanKoridorHizi(String koridor, int dalga, double sn) {
		JsonObject y = LolVeri.minyonlar().getAsJsonObject("yanKoridorHizi");
		if ("orta".equals(koridor) || dalga < 2 || sn >= y.get("sonSn").getAsDouble()) return 0;
		return Math.max(0, y.get("ikinciDalga").getAsDouble() - (dalga - 2) * y.get("dalgaBasiAzalma").getAsDouble());
	}

	/** Oyun saniyesinde kaçıncı yükseltme (0:30'da 1). */
	public static int yukseltme(double sn) {
		JsonObject v = LolVeri.minyonlar();
		double bas = v.get("yukseltmeBaslangic").getAsDouble(), ara = v.get("yukseltmeAraligi").getAsDouble();
		return sn < bas ? 0 : (int) Math.floor((sn - bas) / ara) + 1;
	}

	/** Mac.init çağırır: bilet türü kayıt defteri donmadan kaydolsun (sınıf yüklenir) + açılışta eski sürüm temizliği. */
	static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(Minyonlar::eskiZorlananlariBirak);
	}

	/** Koridorların geçtiği parça dikdörtgeni {cx0, cz0, cx1, cz1} (uçlar dahil; 24 blok payla); üsler ayarlı değilse null. */
	private static int[] bolge(VadiNoktalari n) {
		if (!n.hazir()) return null;
		double x0 = Double.MAX_VALUE, z0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, z1 = -Double.MAX_VALUE;
		for (String k : VadiNoktalari.KORIDOR_ADLARI) {
			for (Vec3 p : n.koridor(k)) {
				x0 = Math.min(x0, p.x);
				z0 = Math.min(z0, p.z);
				x1 = Math.max(x1, p.x);
				z1 = Math.max(z1, p.z);
			}
		}
		if (x0 > x1) return null;
		int pay = 24;
		return new int[] {((int) Math.floor(x0) - pay) >> 4, ((int) Math.floor(z0) - pay) >> 4, ((int) Math.floor(x1) + pay) >> 4, ((int) Math.floor(z1) + pay) >> 4};
	}

	/**
	 * Koridorların geçtiği bütün parçaları maç boyunca yüklü ve canlı tut. Minecraft yalnızca oyunculara yakın bölgeleri
	 * çalıştırır; vadi ~250 blok olduğundan oyuncular bir üsteyken öbür üsten çıkan minyonlar donup kalıyordu.
	 * Kalıcı olmayan biletle ({@link #MAC_BILETI}): {@code /forceload} listesine girmez, dünyaya yazılmaz.
	 */
	public static void bolgeyiYukle(MinecraftServer server) {
		birak();
		ServerLevel level = VadiNoktalari.seviye(server);
		int[] b = bolge(VadiNoktalari.get(server));
		if (b == null) return;
		for (int cx = b[0]; cx <= b[2]; cx++) {
			for (int cz = b[1]; cz <= b[3]; cz++) {
				net.minecraft.world.level.ChunkPos pos = new net.minecraft.world.level.ChunkPos(cx, cz);
				level.getChunkSource().addTicketWithRadius(MAC_BILETI, pos, BILET_YARICAPI);
				level.getChunk(cx, cz); // hemen yüklensin (setChunkForced gibi): yapılar ve yükseklik haritası aynı tick'te okunur
				ZORLANAN.add(pos.pack());
			}
		}
		zorlananDunya = level;
	}

	private static void birak() {
		if (zorlananDunya != null) {
			for (long a : ZORLANAN) {
				zorlananDunya.getChunkSource().removeTicketWithRadius(MAC_BILETI, net.minecraft.world.level.ChunkPos.unpack(a), BILET_YARICAPI);
			}
		}
		ZORLANAN.clear();
		zorlananDunya = null;
	}

	/**
	 * Sunucu açılışında, dünya başına bir kez: 0.50.0'a kadarki sürümler koridor parçalarını {@code setChunkForced} ile
	 * (kalıcı) zorluyordu; maç ortasında çökmüş bir sunucuda bunlar hâlâ yüklü durur. Açılışta maç olamayacağı için koridor
	 * dikdörtgenindeki zorlanmış parçalar bırakılır ve dünya klasörüne işaret yazılır (sonraki açılışlarda dokunulmaz:
	 * kullanıcının kendi {@code /forceload}'u güvende). Üsler ayarlı değilse (Vadi kurulmamış dünya) hiçbir şey yapılmaz.
	 * @return bırakılan parça sayısı
	 */
	public static int eskiZorlananlariBirak(MinecraftServer server) {
		java.nio.file.Path isaret = MacKaydi.klasor(server).resolve(ESKI_PARCA_ISARETI);
		if (java.nio.file.Files.exists(isaret)) return 0;
		int[] b = bolge(VadiNoktalari.get(server));
		if (b == null) return 0;
		ServerLevel level = VadiNoktalari.seviye(server);
		int sayi = 0;
		for (long a : new it.unimi.dsi.fastutil.longs.LongArrayList(level.getForceLoadedChunks())) {
			var c = net.minecraft.world.level.ChunkPos.unpack(a);
			if (c.x() < b[0] || c.x() > b[2] || c.z() < b[1] || c.z() > b[3]) continue;
			level.setChunkForced(c.x(), c.z(), false);
			sayi++;
		}
		try {
			java.nio.file.Files.createDirectories(isaret.getParent());
			java.nio.file.Files.writeString(isaret, "Eski sürümden (<= 0.50.0) kalan zorlanmış koridor parçaları bırakıldı: " + sayi + "\n");
		} catch (java.io.IOException e) {
			Sampiyonlar.LOGGER.warn("Parça temizliği işareti yazılamadı ({}); sonraki açılışta yeniden denenecek", isaret, e);
		}
		if (sayi > 0) {
			Sampiyonlar.LOGGER.info("Vadi: eski sürümden kalan {} zorlanmış koridor parçası bırakıldı (bu dünyada bir kez). "
					+ "Bu bölgede bilerek /forceload yaptıysan yeniden yaz.", sayi);
		}
		return sayi;
	}

	/** Zorla yüklenen parça sayısı (test). */
	public static int yukluParca() {
		return ZORLANAN.size();
	}

	/** Maç başı / sonu: minyonları kaldır, zorla yüklenen parçaları bırak. */
	public static void sifirla() {
		birak();
		for (Minyon m : CANLI) m.discard();
		CANLI.clear();
		SIRA.clear();
		seviyeFarki = 0;
		SALDIRILAR.clear();
		sonrakiDalga = -1;
		dalgaNo = 0;
		sonKusatmaDalgasi = 0;
	}

	public static List<Minyon> canli() {
		CANLI.removeIf(m -> !m.isAlive());
		return Collections.unmodifiableList(CANLI);
	}

	public static int dalgaNo() {
		return dalgaNo;
	}

	/** Mac.oyunTick her tick çağırır. */
	public static void tick(MinecraftServer server, int oyunTick) {
		JsonObject v = LolVeri.minyonlar();
		if (sonrakiDalga < 0) sonrakiDalga = (int) Math.round(v.get("ilkDalga").getAsDouble() * 20);
		// Spiker: ilk dalgadan 30 sn önce (hoş geldin anonsu bitmeden değil: en erken 3. saniye) ve ilk dalgada
		int ilk = (int) Math.round(v.get("ilkDalga").getAsDouble() * 20);
		if (!dalgalarKapali && ilk > 100 && oyunTick == Math.max(60, ilk - 600)) Duyurular.spiker(server, null, "minyon_30");
		if (!dalgalarKapali && oyunTick == ilk) Duyurular.spiker(server, null, "minyon_hareket");
		if (!dalgalarKapali && oyunTick >= sonrakiDalga) {
			double sn = oyunTick / 20.0;
			dalgaPlanla(oyunTick, sn);
			sonrakiDalga = oyunTick + dalgaAraligiTick(sn);
		}
		while (!SIRA.isEmpty() && SIRA.peekFirst().tick() <= oyunTick) {
			Bekleyen b = SIRA.pollFirst();
			dogur(server, b.takim(), b.koridor(), b.tur(), oyunTick);
		}
		if (oyunTick % 20 == 0) itmeGuncelle(server, oyunTick);
		if (oyunTick % 100 == 0) {
			CANLI.removeIf(m -> !m.isAlive());
			SALDIRILAR.values().removeIf(s -> oyunTick - s.tick() > 100);
		}
	}

	/** Bir dalganın bileşimi (sıra: yakınlar, kuşatma, büyücüler). */
	public static List<Minyon.Tur> bilesim(int dalga, double sn, boolean kusatma) {
		JsonObject v = LolVeri.minyonlar();
		int yakin = 3, buyucu = 3;
		if (kusatma && sn >= v.get("eksikYakinSonra").getAsDouble()) yakin--;
		if (sn >= v.get("eksikBuyucuSonra").getAsDouble()) {
			yakin = Math.min(yakin, 2);
			buyucu--;
		}
		List<Minyon.Tur> l = new ArrayList<>();
		for (int i = 0; i < yakin; i++) l.add(Minyon.Tur.YAKIN);
		if (kusatma) l.add(Minyon.Tur.KUSATMA);
		for (int i = 0; i < buyucu; i++) l.add(Minyon.Tur.BUYUCU);
		return l;
	}

	/**
	 * LoL: rakibin inhibitörü yıkık koridorda süper minyon(lar) dalganın önünde çıkar ve kuşatma minyonunun yerini alır
	 * (rakibin üç inhibitörü de yıkıksa iki tane).
	 */
	public static List<Minyon.Tur> superEkle(List<Minyon.Tur> dalga, int adet) {
		if (adet <= 0) return dalga;
		List<Minyon.Tur> l = new ArrayList<>();
		for (int i = 0; i < adet; i++) l.add(Minyon.Tur.SUPER);
		for (Minyon.Tur t : dalga) if (t != Minyon.Tur.KUSATMA) l.add(t);
		return l;
	}

	/** Bu dalgada kuşatma minyonu var mı? (sayaç ilerler; dalga başına bir kez çağır) */
	public static boolean kusatmaVarMi(int dalga, double sn) {
		JsonObject v = LolVeri.minyonlar();
		int ilk = v.get("kusatmaIlkDalga").getAsInt();
		int siklik = (int) LolVeri.zamanTablosu(v.getAsJsonArray("kusatmaSikligi"), sn);
		boolean var = sonKusatmaDalgasi == 0 ? dalga >= ilk : dalga - sonKusatmaDalgasi >= siklik;
		if (var) sonKusatmaDalgasi = dalga;
		return var;
	}

	/** Bu andaki dalga aralığı (tick). */
	public static int dalgaAraligiTick(double sn) {
		return (int) Math.round(LolVeri.zamanTablosu(LolVeri.minyonlar().getAsJsonArray("dalgaAraligi"), sn) * 20);
	}

	private static void dalgaPlanla(int oyunTick, double sn) {
		dalgaNo++;
		List<Minyon.Tur> b = bilesim(dalgaNo, sn, kusatmaVarMi(dalgaNo, sn));
		int ara = (int) Math.round(LolVeri.minyonlar().get("dogmaArasi").getAsDouble() * 20);
		List<Bekleyen> yeni = new ArrayList<>();
		// Aynı tick'te doğanlarda önce hangi takımın doğacağı dalga başına rastgele (mavi hep önce olmasın, B8)
		String[] takimlar = RASTGELE.nextBoolean() ? new String[] {Takimlar.MAVI, Takimlar.KIRMIZI} : new String[] {Takimlar.KIRMIZI, Takimlar.MAVI};
		for (String takim : takimlar) {
			for (String k : VadiNoktalari.KORIDOR_ADLARI) {
				List<Minyon.Tur> d = superEkle(b, Yapilar.superMinyon(takim, k, oyunTick, dalgaAraligiTick(sn)));
				for (int i = 0; i < d.size(); i++) yeni.add(new Bekleyen(oyunTick + i * ara, takim, k, d.get(i)));
			}
		}
		yeni.sort(java.util.Comparator.comparingInt(Bekleyen::tick));
		SIRA.addAll(yeni);
	}

	/** Bir minyon doğurur (testler de kullanır). @return minyon ya da sınır dolduysa null */
	public static Minyon dogur(MinecraftServer server, String takim, String koridor, Minyon.Tur tur, int oyunTick) {
		if (canli().size() >= EN_FAZLA) return null;
		VadiNoktalari n = VadiNoktalari.get(server);
		if (!n.koridorVar(koridor)) return null; // haritada olmayan koridor (ARAM: yalnız orta; Ar-Ge 26)
		List<Vec3> yol = new ArrayList<>(n.koridor(koridor));
		if (yol.size() < 2) return null;
		if (Takimlar.KIRMIZI.equals(takim)) Collections.reverse(yol);
		ServerLevel level = VadiNoktalari.seviye(server);
		Minyon m = Sampiyonlar.MINYON.create(level, EntitySpawnReason.EVENT);
		if (m == null) return null;
		Vec3 d = yol.get(1);
		double y = VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(d.x), (int) Math.floor(d.z));
		Vec3 sonraki = yol.get(Math.min(2, yol.size() - 1));
		float yaw = (float) Math.toDegrees(Math.atan2(-(sonraki.x - d.x), sonraki.z - d.z));
		m.snapTo(d.x, y, d.z, yaw, 0);
		m.kur(tur, takim, yol, yukseltme(oyunTick / 20.0), oyunTick / 20.0);
		m.koridor = koridor;
		m.seviyeAyarla(takimSeviyesi(server, takim));
		m.yanHizAyarla(yanKoridorHizi(koridor, dalgaNo, oyunTick / 20.0));
		level.addFreshEntity(m);
		server.getScoreboard().addPlayerToTeam(m.getScoreboardName(), Takimlar.takim(server.getScoreboard(), takim));
		CANLI.add(m);
		return m;
	}

	// --- İtme güçlendirmesi (wiki Minion "Minion pushing buff") -------------------------------------------

	/** Mavi − kırmızı ortalama şampiyon seviyesi (3:30'dan önce 0); saniyede bir güncellenir. */
	private static double seviyeFarki;

	private static void itmeGuncelle(MinecraftServer server, int oyunTick) {
		JsonObject v = LolVeri.minyonlar().getAsJsonObject("itme");
		if (oyunTick < v.get("baslangic").getAsDouble() * 20) {
			seviyeFarki = 0;
			return;
		}
		// Takımlardan birinde hiç katılımcı (oyuncu ya da bot) yoksa güçlendirme yok: LoL'de olamayacak durum; boş takım
		// seviye 1 sayılınca öbür takımın minyonları maç boyu en yüksek güçlendirmeyi alıp tek koridordan oyunu bitiriyordu (Ar-Ge 5)
		if (katilimciSayisi(server, Takimlar.MAVI) == 0 || katilimciSayisi(server, Takimlar.KIRMIZI) == 0) {
			seviyeFarki = 0;
			return;
		}
		seviyeFarki = ortalamaSeviye(server, Takimlar.MAVI) - ortalamaSeviye(server, Takimlar.KIRMIZI);
	}

	private static int katilimciSayisi(MinecraftServer server, String takim) {
		int n = 0;
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (takim.equals(Takimlar.takimi(p)) && com.kuzencraft.sampiyonlar.stat.Hasar.statlar(p) != null) n++;
		}
		return n;
	}

	/** Takımın şampiyonlarının (tam sayı) seviyelerinin ondalıklı ortalaması (şampiyon yoksa 1). */
	public static double ortalamaSeviye(MinecraftServer server, String takim) {
		int toplam = 0, n = 0;
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (!takim.equals(Takimlar.takimi(p))) continue;
			var st = com.kuzencraft.sampiyonlar.stat.Hasar.statlar(p);
			if (st == null) continue;
			toplam += st.seviye;
			n++;
		}
		return n == 0 ? 1 : (double) toplam / n;
	}

	/** Takımın ortalama seviye üstünlüğü (en fazla 3; geride ya da eşitse 0). */
	public static double seviyeUstunlugu(String takim) {
		double f = Takimlar.MAVI.equals(takim) ? seviyeFarki : -seviyeFarki;
		return Math.min(LolVeri.minyonlar().getAsJsonObject("itme").get("seviyeSiniri").getAsDouble(), Math.max(0, f));
	}

	/** Koridordaki kule üstünlüğü: rakibin o koridorda yıkılan kulesi − kendi yıkılan kulesi (nexus kuleleri sayılmaz, en az 0). */
	public static int kuleUstunlugu(String takim, String koridor) {
		if (koridor == null || koridor.isEmpty()) return 0;
		int kendi = 0, rakip = 0;
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (!y.isAlive() || !koridor.equals(y.koridor)) continue;
			var t = y.tur();
			if (t != VadiYapisi.Tur.DIS && t != VadiYapisi.Tur.IC && t != VadiYapisi.Tur.INHIB_KULE) continue;
			if (takim.equals(y.takim())) kendi++;
			else rakip++;
		}
		// Her takımın koridorda aynı sayıda kulesi var: ayakta kalan farkı = yıkılan farkı
		return Math.max(0, kendi - rakip);
	}

	/**
	 * Minyonun rakip minyona vuruşu: üstün takımın minyonu (5% + 5% × kule üstünlüğü) × seviye üstünlüğü fazla vurur,
	 * üstün takımın minyonu rakip minyondan 1 + kule üstünlüğü × seviye üstünlüğü daha az hasar alır.
	 */
	public static double itmeHasari(Minyon saldiran, Minyon kurban, double hasar) {
		JsonObject v = LolVeri.minyonlar().getAsJsonObject("itme");
		double s = seviyeUstunlugu(saldiran.takim());
		if (s > 0) {
			int k = kuleUstunlugu(saldiran.takim(), saldiran.koridor);
			hasar *= 1 + (v.get("ekHasar").getAsDouble() + v.get("kuleBasinaEkHasar").getAsDouble() * k) * s;
		}
		double ks = seviyeUstunlugu(kurban.takim());
		if (ks > 0) {
			int k = kuleUstunlugu(kurban.takim(), kurban.koridor);
			hasar = Math.max(0, hasar - (v.get("azaltma").getAsDouble() + k * ks));
		}
		return hasar;
	}

	/** Testler için: itme güçlendirmesini {@code oyunTick} anına göre hemen yeniden hesaplar. */
	public static void testItmeGuncelle(MinecraftServer server, int oyunTick) {
		itmeGuncelle(server, oyunTick);
	}

	/** Testler için: seviye farkını elle ayarla (mavi − kırmızı). */
	public static void testSeviyeFarki(double f) {
		seviyeFarki = f;
	}

	/**
	 * LoL minyon seviyesi: takımın şampiyonlarının (tam sayı) seviyelerinin ortalaması, aşağı yuvarlanır
	 * (wiki Minion: 15, 13, 18, 15, 10 → 14). Takımda şampiyon yoksa 1.
	 */
	public static int takimSeviyesi(MinecraftServer server, String takim) {
		int toplam = 0, n = 0;
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (!takim.equals(Takimlar.takimi(p))) continue;
			var st = com.kuzencraft.sampiyonlar.stat.Hasar.statlar(p);
			if (st == null) continue;
			toplam += st.seviye;
			n++;
		}
		return n == 0 ? 1 : Math.max(1, toplam / n);
	}

	// --- Saldırı kaydı (öncelik kuralı) ---------------------------------------------------------------

	public static void saldiriKaydi(LivingEntity saldiran, LivingEntity kurban) {
		if (saldiran == null || kurban == null || saldiran == kurban) return;
		SALDIRILAR.put(saldiran.getUUID(), new Saldiri(kurban.getUUID(), Mac.oyunSuresi()));
	}

	/** Hasar olayından: oyuncu ya da minyon saldırısını kaydeder. */
	public static void hasarKaydi(LivingEntity kurban, DamageSource kaynak) {
		if (Mac.asama() != Mac.Asama.OYUN) return;
		Entity s = kaynak.getEntity();
		if (s instanceof ServerPlayer p) saldiriKaydi(p, kurban);
	}

	/** {@code saldiran}'ın son 2 sn içinde saldırdığı varlık (yoksa null). */
	static LivingEntity sonKurban(LivingEntity saldiran, int simdi) {
		Saldiri s = SALDIRILAR.get(saldiran.getUUID());
		if (s == null || simdi - s.tick() > 40) return null;
		Entity e = ((ServerLevel) saldiran.level()).getEntity(s.kurban());
		return e instanceof LivingEntity le ? le : null;
	}

	// --- Ölüm: altın, son vuruş, TP -------------------------------------------------------------------

	static void oldu(Minyon m, DamageSource kaynak) {
		CANLI.remove(m);
		MinecraftServer server = ((ServerLevel) m.level()).getServer();
		m.level().getServer().getScoreboard().removePlayerFromTeam(m.getScoreboardName());
		if (Mac.asama() != Mac.Asama.OYUN) return;
		String dusmanTakim = m.mavi() ? Takimlar.KIRMIZI : Takimlar.MAVI;
		ServerPlayer olduren = kaynak.getEntity() instanceof ServerPlayer p && dusmanTakim.equals(Takimlar.takimi(p)) ? p : null;
		if (olduren != null) {
			RolGorevi.minyonOldu(olduren);
			JsonObject t = LolVeri.minyonlar().getAsJsonObject("turler").getAsJsonObject(m.tur().id);
			int altin = (int) Math.round(t.get("altin").getAsDouble() + t.get("altinArtisi").getAsDouble() * m.yukseltme());
			if (!DestekGorevi.minyonOldu(olduren, m, altin)) {
				altin = OrmanYavrusu.minyonAltini(olduren, altin); // Canavar Avcısı cezası
				altin += com.kuzencraft.sampiyonlar.stat.EsyaPasifleriNisanci.minyonAltini(olduren); // Orak: Hasat
				Mac.Istatistik ist = Mac.istatistik(olduren);
				if (ist != null) ist.minyon++;
				Dukkan.gvAltinVer(olduren, altin, RolGorevi.minyonEkAltin(olduren), m); // + Alt rol görevi ek altını (birikime girmez)
			}
			Sesler.arayuz(olduren, ModSesleri.ALTIN, 0.5F, 1.0F); // son vuruş altını: yalnız alan duyar
		}
		Deneyim.minyonOldu(m.position(), m.tur().id, m.seviye(), olduren, Mac.yasayanDostlar(server, dusmanTakim));
		com.kuzencraft.sampiyonlar.stat.AramDengesi.minyonOldu(server, m, dusmanTakim, olduren); // ARAM aurası: yakındakilere 6 altın
	}

	static { MacDurumu.kaydet("Minyonlar", MacDurumu.DUNYA, b -> sifirla(), b -> sifirla(), b -> sifirla()); MacDurumu.kanca("Minyonlar.dalgalarKapali", () -> dalgalarKapali = false); } // sıfırlama defteri
}

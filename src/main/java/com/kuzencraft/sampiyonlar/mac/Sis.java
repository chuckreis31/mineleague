package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.EfektPayload;
import com.kuzencraft.sampiyonlar.network.SisPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Savaş sisi (fog of war). Her takım sadece görüş kaynaklarının gördüğü rakip ve tarafsız birimleri görür; görüş dışındaki
 * rakip şampiyonlar, minyonlar, totemler, kuklalar ve orman canavarları o takımın istemcilerine <b>hiç gönderilmez</b>
 * (hilesiz: {@code EntityTakipMixin} → {@link #istemcidenGizle}; sunucu varlığı o oyuncunun takip listesinden çıkarır,
 * görünür olunca hemen yeniden gönderir). {@link SisPayload} yedek olarak istemcide çizimi de keser.
 * Yapılar (kule, inhibitör, nexus) LoL'deki gibi her zaman görünür. Minimap de aynı sonucu kullanır.
 * <ul>
 *   <li><b>Menzil</b> ({@code lol_degerleri.json → minimap}): şampiyon 1350, minyon 1100, yapı 1350; totem 900 ({@code gorus}).</li>
 *   <li><b>Duvarlar</b> ({@link #duvarEngeli}): kaynağın gözünden ({@code gorus.goz} blok) hedefin gövdesine/başına ışın
 *       atılır; görsel şekli olan bloklar (taş, basamak; cam hariç) ve yerden yükselip göz hizasını aşan yaprak çitleri
 *       görüşü keser; alçak süs çalısı ve ağaç tacı kesmez. Yapılar duvardan etkilenmez (taş kulenin içindedirler).
 *       Işın yalnız menzildeki aday çiftlere atılır, ilk gören kaynakta durulur.</li>
 *   <li><b>Çalılar</b> ({@link Cali}): çalıdaki birimi, o çalının içinde görüş kaynağı (şampiyon, minyon, totem) olmayan takım
 *       göremez; çalının içinden dışarısı normal görülür. Görüşü açılmamış çalının arkası da görülmez (ışın kapalı çalıdan
 *       geçemez). Çalıdan saldıran şampiyon {@code caliAciklanmaSure} sn açığa çıkar.</li>
 *   <li><b>Totemler</b> ({@link Totemler}): görüş kaynağıdır; gizli totem rakibe görünmez (rakip kontrol totemi yakında değilse),
 *       rakip kontrol totemi menzilindeki gizli totem görüş vermez.</li>
 *   <li><b>Takımsız oyuncu</b> (Ar-Ge 8 G7; {@code data/sampiyonlar/guvenlik.json → sis.takimsiz}): maç sürerken Vadi'deki
 *       takımsız oyuncu varsayılan olarak <b>ortak sise</b> tabidir: yalnız iki takımın da gördüğünü alır (birim, ses, efekt).
 *       Tam görüş yalnız izleyici/yaratıcı modundaki op'a ({@link #serbestGorur}). Böylece maçı izleyen takımsız biri
 *       arkadaşına sisteki rakibi haber veremez.</li>
 *   <li>{@link SisPayload} takıma yalnız <b>bir kez görmüş olduğu</b> birimlerin gizli kimliklerini yollar
 *       ({@link #GORULEN}): hiç görülmemiş birimin (sisle dikilen totem, yeni minyon) varlığı kimlik listesinden sızmaz.</li>
 * </ul>
 */
public final class Sis {
	private Sis() {}

	/** Takım → o takımdan gizli varlık kimlikleri (son hesap). {@link #ORTAK} anahtarı: iki takımdan birinden gizli olanlar. */
	private static final Map<String, Set<Integer>> GIZLI = new HashMap<>();
	/** Takımsız oyuncunun sis anahtarı (ortak sis: iki takımın ikisinin de gördüğü görünür). Takım adı olamaz. */
	private static final String ORTAK = "*ortak";
	/**
	 * İzleyici yayınının "iki takım" görüşü (Ar-Ge 23 A15; LoL izleyicisindeki iki takımın birleşik görüşü): iki takımdan
	 * en az birinin gördüğü görünür. Yalnız tam görüşlü izleyici seçebilir ({@link IzleyiciYayini#gorusAnahtari}).
	 */
	public static final String BIRLESIK = "*birlesik";
	/**
	 * Anahtar (takım / {@link #ORTAK}) → o tarafın en az bir hesapta gördüğü (gizli olmayan) bilinen birimler. {@link SisPayload}
	 * yalnız bunların gizli kimliklerini taşır; bilinenlerden çıkan (ölen, silinen) düşer.
	 */
	private static final Map<String, Set<Integer>> GORULEN = new HashMap<>();
	/** Maçın sürdüğü boyut (son hesap): takımsız oyuncu yalnız buradaysa ortak sise tabidir. */
	private static ServerLevel VADI;
	/** Son hesapta tam görüşlü (sise tabi olmayan) takımsız oyuncular ({@link #serbestGorur}). */
	private static final Set<java.util.UUID> SERBEST = new HashSet<>();
	/** Takımsız oyuncu ayarı ({@code guvenlik.json → sis.takimsiz}): "yetkili" (varsayılan), "hic" ya da "herkes". */
	public static final String TAKIMSIZ;

	static {
		String ayar = "yetkili";
		try (java.io.InputStream in = Sis.class.getResourceAsStream("/data/sampiyonlar/guvenlik.json")) {
			ayar = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
					.getAsJsonObject().getAsJsonObject("sis").get("takimsiz").getAsString();
		} catch (Exception e) {
			com.kuzencraft.sampiyonlar.Sampiyonlar.LOGGER.error("guvenlik.json (sis) okunamadı; takımsız oyuncu için 'yetkili' kullanılıyor", e);
		}
		if (!ayar.equals("yetkili") && !ayar.equals("hic") && !ayar.equals("herkes")) {
			com.kuzencraft.sampiyonlar.Sampiyonlar.LOGGER.warn("guvenlik.json sis.takimsiz '{}' bilinmiyor; 'yetkili' kullanılıyor", ayar);
			ayar = "yetkili";
		}
		TAKIMSIZ = ayar;
	}
	/** Çalıdan saldırdığı için açığa çıkan varlık → bitiş tick'i. */
	private static final Map<Integer, Integer> ACIKLANAN = new HashMap<>();
	/** Son hesapta değerlendirilen (gizlenebilir) varlıklar. Bunun dışındaki yeni rakip birim ilk hesaba kadar gönderilmez. */
	private static Set<Integer> BILINEN = Set.of();
	/** Sisin geçerli olduğu sunucu (maç sürerken); maç dışında null. */
	private static MinecraftServer AKTIF;
	/** Son hesabın tick'i (eskiyse — maç düzgün kapanmadıysa — sis uygulanmaz). */
	private static int sonHesap;
	/** Oyuncunun son hesaptaki takımı: takım değişince (ya da maçtan ayrılınca) takip listesi hemen yenilenir. */
	private static final Map<java.util.UUID, String> SON_TAKIM = new HashMap<>();
	/** Canavar/kukla aranan alan (son hesap); bunun dışındakiler hesaplanmaz, gizlenmez. */
	private static AABB ALAN;

	/** Görüş kaynağı. @param cali içinde durduğu çalı (0 = çalıda değil) @param duvarGecer yapılar: ışın atılmaz */
	private record Kaynak(Vec3 goz, double yaricap, long cali, boolean duvarGecer) {}

	/** Takım → son hesaptaki görüş kaynakları (anahtar varsa takım sis kuralına tabidir; nokta görüşü {@link #GUNCEL}'i kullanır). */
	private static final Map<String, List<Kaynak>> KAYNAKLAR = new HashMap<>();
	/** Nokta görüşü önbelleği: takım → blok konumu → görülüyor mu (her tick boşalır; bir halka parçacığı tek ışın atar). */
	private static final Map<String, Map<Long, Boolean>> NOKTA = new HashMap<>();
	/**
	 * Nokta görüşünün bu tick'teki güncel kaynakları (takım başına, ilk sorguda toplanır): {@link #hesapla} 5 tick'te bir
	 * çalışır, sesler/efektler ise her tick sorulur; kaynak toplamak ışın atmadan yalnız birim listesi gezdiği için ucuzdur
	 * (ölçüm {@link #kaynakYenileNs}).
	 */
	private static final Map<String, List<Kaynak>> GUNCEL = new HashMap<>();
	private static final Map<String, Set<Long>> GUNCEL_ACIK = new HashMap<>();
	private static int noktaTick = -1;
	/** Nokta görüşü için kaynak toplama süresi toplamı (ns) ve sayısı (testler: maliyet ölçümü). */
	public static long kaynakYenileNs;
	public static int kaynakYenileSayisi;

	/** Oyuncuya son giden gizli liste: değişmediyse yeniden gönderilmez (Ar-Ge 8 P4). */
	private static final com.kuzencraft.sampiyonlar.network.DegisinceGonder GONDERILEN = new com.kuzencraft.sampiyonlar.network.DegisinceGonder();

	/**
	 * Maçta 5 tick'te bir: görüşü hesapla ve her oyuncuya tarafının gizli listesini yolla (değiştiyse). Liste yalnız tarafın
	 * daha önce gördüğü birimleri içerir ({@link #GORULEN}); sise tabi olmayan oyuncu boş liste alır.
	 */
	public static void gonder(MinecraftServer server) {
		hesapla(server);
		int simdi = server.getTickCount();
		Map<String, Set<Integer>> liste = new HashMap<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!ServerPlayNetworking.canSend(p, SisPayload.TYPE)) continue;
			String t = sisTakimi(p);
			Set<Integer> gizli = t == null ? Set.of() : liste.computeIfAbsent(t, k -> {
				Set<Integer> l = new HashSet<>(GIZLI.getOrDefault(k, Set.of()));
				l.retainAll(GORULEN.getOrDefault(k, Set.of()));
				return l;
			});
			if (!GONDERILEN.gerekli(p, gizli, simdi)) continue;
			ServerPlayNetworking.send(p, new SisPayload(new ArrayList<>(gizli)));
		}
	}

	/** Testler: bu tarafın ({@code "mavi"}, {@code "kirmizi"}; takımsız ortak sis için null) bir kez gördüğü birim kimlikleri. */
	public static Set<Integer> gorulenler(String takim) {
		return GORULEN.getOrDefault(takim == null ? ORTAK : takim, Set.of());
	}

	/** Maç bitti: herkes her şeyi görür (gizlenen varlıklar istemcilere yeniden gönderilir). */
	public static void temizle(MinecraftServer server) {
		GIZLI.clear();
		GORULEN.clear();
		SERBEST.clear();
		VADI = null;
		KAYNAKLAR.clear();
		GUNCEL.clear();
		GUNCEL_ACIK.clear();
		NOKTA.clear();
		ACIKLANAN.clear();
		BILINEN = Set.of();
		SON_TAKIM.clear();
		GONDERILEN.temizle();
		AKTIF = null;
		ALAN = null;
		Cali.temizle();
		YAPRAK_TEPE.clear();
		yaprakSeviye = null;
		yaprakTick = Long.MIN_VALUE;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			takipGuncelle(p);
			if (ServerPlayNetworking.canSend(p, SisPayload.TYPE)) ServerPlayNetworking.send(p, new SisPayload(List.of()));
		}
	}

	/**
	 * Hilesiz sis ({@code EntityTakipMixin} → {@code Entity.broadcastToPlayer}): bu varlık bu oyuncunun istemcisine
	 * gönderilmesin mi? Yalnız maçta: takımlı izleyici kendi takımının sisine, Vadi'deki takımsız izleyici ortak sise tabidir
	 * (iki takımdan birinden gizli olan gizlenir; tam görüşlü op hariç, {@link #serbestGorur}); maç dışı değişmez.
	 * Son hesapta gizli olanlar ve henüz hesaplanmamış yeni rakip birimler (minyon, totem; alandaki canavar/kukla) gizlenir.
	 */
	public static boolean istemcidenGizle(ServerPlayer izleyen, Entity e) {
		if (AKTIF == null || e == izleyen || !(e instanceof LivingEntity le)) return false;
		String t = sisTakimi(izleyen);
		if (t == null) return false;
		if (ORTAK.equals(t)) return takimdanGizli(Takimlar.MAVI, le) || takimdanGizli(Takimlar.KIRMIZI, le);
		if (BIRLESIK.equals(t)) return takimdanGizli(Takimlar.MAVI, le) && takimdanGizli(Takimlar.KIRMIZI, le);
		return takimdanGizli(t, le);
	}

	private static boolean takimdanGizli(String t, LivingEntity e) {
		Set<Integer> g = GIZLI.get(t);
		if (g != null && g.contains(e.getId())) return true;
		if (BILINEN.contains(e.getId())) return false;
		if (e instanceof Minyon m) return !t.equals(m.takim());
		if (e instanceof Totem to) return !t.equals(to.takim());
		if (e instanceof com.kuzencraft.sampiyonlar.champion.GizliTuzak gt) return !t.equals(gt.takim());
		if (e instanceof DusenBeden b) return !t.equals(b.takim());
		if (e instanceof com.kuzencraft.sampiyonlar.champion.YerlesikBirim yb) return !t.equals(yb.takim());
		if (e instanceof ServerPlayer p) { // yeniden bağlanan / maça geç giren rakip (yeni kimlik): seviyesi sızmasın
			String pt = Mac.katilimciTakimi(p);
			return pt != null && !t.equals(pt);
		}
		if (e instanceof OrmanCanavari || e instanceof EpikCanavar || e instanceof Kukla) {
			AABB a = ALAN;
			return !t.equals(birimTakimi(e)) && a != null && a.contains(e.position());
		}
		return false;
	}

	// --- Sesler ve efektler (LoL: sisteki birimin VFX/SFX'i görülmez/duyulmaz; mermi görüşe girince görünür) ------------

	/**
	 * Bu izleyici sis kuralına tabi mi? Takımı (mavi/kırmızı); Vadi'deki takımsız oyuncu için {@link #ORTAK} (ayar ve
	 * {@link #serbestGorur}'e göre); değilse null (maç dışı, tam görüşlü takımsız, başka boyutta, hesap eski).
	 */
	private static String sisTakimi(ServerPlayer izleyen) {
		MinecraftServer sv = AKTIF;
		if (sv == null || izleyen.level().getServer() != sv || sv.getTickCount() - sonHesap > 40) return null;
		// Takımının görüşü yalnız maçın kadrosundakine (M1): eski takımı kalmış maç dışı oyuncu takımsız izleyici sayılır
		String t = Mac.katilimciTakimi(izleyen);
		if (t != null) return t;
		if (izleyen.level() != VADI) return null;
		// Tam görüşlü izleyici yayında bir görüş seçtiyse (mavi / kırmızı / iki takım) o görüşe tabi; seçmediyse tam görüş
		if (TAKIMSIZ.equals("herkes") || SERBEST.contains(izleyen.getUUID())) return IzleyiciYayini.gorusAnahtari(izleyen);
		return ORTAK;
	}

	/**
	 * Takımsız oyuncu maçta sisin dışında mı (her şeyi görür)? Ayar "yetkili" ise yalnız op (oyun yöneticisi) olup izleyici ya da
	 * yaratıcı modundaysa (hakem, yayıncı); "hic" ise kimse; "herkes" ise herkes. Takımlı oyuncuya sorulmaz.
	 */
	public static boolean serbestGorur(ServerPlayer p) {
		return switch (TAKIMSIZ) {
			case "herkes" -> true;
			case "hic" -> false;
			default -> (p.isSpectator() || p.isCreative())
					&& p.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
		};
	}

	/**
	 * Bu noktada olan bir şey (ses, parçacık, yetenek efekti) bu oyuncuya gönderilsin mi? Maç dışı / tam görüşlü takımsız oyuncu
	 * her şeyi alır; takımlı oyuncu yalnız takımının gördüğü noktaları, ortak sisteki takımsız iki takımın da gördüklerini. Oyuncunun tam kendi konumu (dükkân, geri çağırma sesi; ölüyken
	 * de) her zaman geçer.
	 */
	public static boolean izleyenAlir(ServerPlayer izleyen, Vec3 p) {
		String t = sisTakimi(izleyen);
		if (t == null || YAPIDAN || izleyen.position().distanceToSqr(p) < 1) return true;
		return noktaGoruyor(t, izleyen.level(), p);
	}

	/**
	 * Ortak sisteki izleyici için nokta sis alanının dışında mı? Orası açık sayılır ({@link #noktaGoruyor}), ama içeriden gelen
	 * merminin "ilk görüldüğü nokta" olamaz: kenar noktası ve kalan menzil sisteki atanın yerini verir.
	 */
	public static boolean ortakAlanDisi(String takim, Vec3 p) {
		AABB a = ALAN;
		return (ORTAK.equals(takim) || BIRLESIK.equals(takim)) && a != null && !a.contains(p);
	}

	/** Son birim görüşü hesabının tick'i (testler: nokta görüşünün o hesaptan bağımsız güncel olduğunu ölçmek için). */
	public static int sonHesapTick() {
		return sonHesap;
	}

	/** Sis şu an uygulanıyor mu (maç sürüyor, hesap taze)? */
	public static boolean aktif() {
		MinecraftServer sv = AKTIF;
		return sv != null && sv.getTickCount() - sonHesap <= 40;
	}

	/** {@link #yapidan} sürerken true: çalan ses / gönderilen efekt bir yapının kendisinden. */
	private static boolean YAPIDAN;

	/**
	 * Yapı (kule, inhibitör, nexus) kaynaklı ses/parçacık/efekt: yapılar LoL'deki gibi her zaman görünür, görülen kulenin atış
	 * sesi, kaplama/kristal kırılması ve yıkım patlaması çevresi sisteyken de gelir. Muafiyet konuma değil kaynağa bağlı:
	 * kulenin dibinde sisteki rakibin kendi sesleri yine süzülür. Yalnız sunucu iş parçacığında çağrılır.
	 */
	public static void yapidan(Runnable r) {
		boolean once = YAPIDAN;
		YAPIDAN = true;
		try {
			r.run();
		} finally {
			YAPIDAN = once;
		}
	}

	/** Sis yüzünden gönderilmeyen konumlu ses / dünya olayı sayısı (testler için). */
	public static int engellenenSes;

	/** {@code SisSesMixin}: konumlu ses bu oyuncuya gitsin mi? (gitmeyeni sayar) */
	public static boolean sesAlir(ServerPlayer izleyen, Vec3 p) {
		if (izleyenAlir(izleyen, p)) return true;
		engellenenSes++;
		return false;
	}

	/**
	 * Bu varlığa bağlı efekt (varlık halkası, bağ) bu oyuncuya gönderilsin mi? Varlık bu oyuncunun istemcisine gönderiliyorsa
	 * evet ({@link #istemcidenGizle}: son hesapta gizli ya da henüz hesaplanmamış yeni rakip birim değilse).
	 */
	public static boolean izleyenAlir(ServerPlayer izleyen, Entity e) {
		String t = sisTakimi(izleyen);
		if (t == null || e == null || e == izleyen) return true;
		return !istemcidenGizle(izleyen, e);
	}

	/** Sis kuralına tabi izleyici için takımı; tabi değilse null (efekt kodu yol hesabı için). */
	public static String izleyenTakimi(ServerPlayer izleyen) {
		return sisTakimi(izleyen);
	}

	/**
	 * Takım bu noktayı görüyor mu? Bu tick'in görüş kaynaklarıyla ({@link #GUNCEL}; birim görüşü 5 tick'te bir hesaplanır,
	 * nokta görüşü her tick güncel konumlarla): menzil, duvar ışını (nokta ayak ve göğüs hizasından denenir), kapalı çalı
	 * (nokta kapalı bir çalının içindeyse ya da ışın kapalı çalıdan geçiyorsa görülmez).
	 */
	public static boolean noktaGoruyor(String takim, Level level, Vec3 p) {
		if (ORTAK.equals(takim)) {
			// Ortak sis: haritanın dışında gizlenecek bir şey yok; içinde iki takımın da gördüğü nokta
			AABB a = ALAN;
			return a == null || !a.contains(p) || noktaGoruyor(Takimlar.MAVI, level, p) && noktaGoruyor(Takimlar.KIRMIZI, level, p);
		}
		if (BIRLESIK.equals(takim)) return noktaGoruyor(Takimlar.MAVI, level, p) || noktaGoruyor(Takimlar.KIRMIZI, level, p);
		MinecraftServer sv = AKTIF;
		if (!KAYNAKLAR.containsKey(takim) || sv == null) return true;
		if (noktaTick != sv.getTickCount()) {
			NOKTA.clear();
			GUNCEL.clear();
			GUNCEL_ACIK.clear();
			noktaTick = sv.getTickCount();
		}
		net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(p);
		Map<Long, Boolean> onbellek = NOKTA.computeIfAbsent(takim, k -> new HashMap<>());
		Boolean b = onbellek.get(bp.asLong());
		if (b != null) return b;
		List<Kaynak> kaynaklar = GUNCEL.get(takim);
		if (kaynaklar == null) {
			long t0 = System.nanoTime();
			kaynaklar = kaynaklar(sv, takim);
			GUNCEL.put(takim, kaynaklar);
			GUNCEL_ACIK.put(takim, aciCalilar(kaynaklar));
			kaynakYenileNs += System.nanoTime() - t0;
			kaynakYenileSayisi++;
		}
		boolean sonuc = noktaHesapla(level, p, bp, kaynaklar, GUNCEL_ACIK.get(takim));
		onbellek.put(bp.asLong(), sonuc);
		return sonuc;
	}

	private static boolean noktaHesapla(Level level, Vec3 p, net.minecraft.core.BlockPos bp, List<Kaynak> kaynaklar, Set<Long> acik) {
		long cali = 0;
		if (level.isLoaded(bp) && Cali.caliBlok(level.getBlockState(bp))) {
			cali = Cali.kimlik(level, bp);
			if (!acik.contains(cali)) return false;
		}
		Vec3 ayak = new Vec3(bp.getX() + 0.5, p.y + 0.25, bp.getZ() + 0.5), gogus = ayak.add(0, 1, 0);
		for (Kaynak k : kaynaklar) {
			if (yatayUzaklikKare(k.goz(), p) > k.yaricap() * k.yaricap()) continue;
			if (k.duvarGecer()) return true;
			for (Vec3 h : new Vec3[] {ayak, gogus}) {
				if (!engelVar(level, k.goz(), h, acik, cali)) return true;
			}
		}
		return false;
	}

	/** Oyuncunun takip ettiği varlıkları sise göre yeniden değerlendir (gizlenen gider, görünen gelir). */
	private static void takipGuncelle(ServerPlayer p) {
		if (p.level() instanceof ServerLevel l && !p.isRemoved()) l.getChunkSource().move(p);
	}

	/** Son hesapta bu şampiyonu karşı takım görüyor muydu (hesaba girmemiş şampiyon görülmemiş sayılır)? */
	static boolean rakipGordu(String takim, ServerPlayer p) {
		return BILINEN.contains(p.getId()) && !gizliMi(Takimlar.MAVI.equals(takim) ? Takimlar.KIRMIZI : Takimlar.MAVI, p);
	}

	/**
	 * "Görüldün" (Ar-Ge 23 A11): şampiyon normalde gizlenmiş olmalıyken (çalıda, görünmez, kamuflajlı) karşı takım onu
	 * görüyor mu (totem, Kâhin Merceği, Kontrol Totemi, yetenek, çalıya giren rakip...). Sis uygulanmıyorsa false.
	 */
	public static boolean goruldu(ServerPlayer p) {
		if (!aktif()) return false;
		String t = Mac.katilimciTakimi(p);
		if (t == null) return false;
		boolean gizlenmeli = Cali.icinde(p) || com.kuzencraft.sampiyonlar.champion.Gorunmezlik.aktif(p)
				|| com.kuzencraft.sampiyonlar.champion.Kamuflaj.aktif(p);
		return gizlenmeli && rakipGordu(t, p);
	}

	/** Bu birim bu takımdan gizli mi (son hesaba göre)? */
	public static boolean gizliMi(String takim, LivingEntity e) {
		Set<Integer> s = GIZLI.get(takim);
		return s != null && s.contains(e.getId());
	}

	/** Çalıdan saldıran şampiyon kısa süre açığa çıkar ({@link Mac#hasarKaydi}). */
	public static void saldiri(LivingEntity saldiran) {
		if (!Cali.icinde(saldiran)) return;
		ACIKLANAN.put(saldiran.getId(), saldiran.level().getServer().getTickCount() + (int) Math.round(LolVeri.gorus("caliAciklanmaSure") * 20));
	}

	/**
	 * Temel saldırı yapıldı (LoL wiki Brush): çalıdan saldıran birimin çalı gizlemesi {@code caliAciklanmaSure} sn kalkar;
	 * rakip yine yalnız görüş alanı (menzil + duvarsız ışın) onu kapsıyorsa görür. Sisten saldırmak açığa çıkarmaz: uzakta
	 * kampa vuran şampiyon minimapte belirmez. ({@link #saldiri} hasar kaydından gelir; bu, minyonları da kapsar.)
	 */
	public static void saldirdi(LivingEntity saldiran) {
		if (saldiran.level().getServer() == null) return;
		ACIKLANAN.put(saldiran.getId(), saldiran.level().getServer().getTickCount() + (int) Math.round(LolVeri.gorus("caliAciklanmaSure") * 20));
	}

	/** Birim bir çalının içinde mi ({@link Cali#icinde})? */
	public static boolean caliMi(LivingEntity e) {
		return Cali.icinde(e);
	}

	/** Bu takım şu an bu birimi görüyor mu? (Anlık hesap; testler için.) */
	public static boolean goruyor(MinecraftServer server, String takim, LivingEntity e) {
		if (takim.equals(birimTakimi(e))) return true;
		List<Kaynak> k = kaynaklar(server, takim);
		return gorur(server, takim, e, k, aciCalilar(k));
	}

	public static void hesapla(MinecraftServer server) {
		int simdi = server.getTickCount();
		if (AKTIF != server) ACIKLANAN.clear(); // başka sunucu/dünya: tick sayacı baştan, eski bitiş tick'leri hiç dolmaz
		ACIKLANAN.values().removeIf(t -> t < simdi);
		ALAN = alan(server);
		List<LivingEntity> gizlenebilir = gizlenebilirler(server);
		Set<Integer> bilinen = new HashSet<>();
		for (LivingEntity e : gizlenebilir) bilinen.add(e.getId());
		boolean yeniBilinen = !bilinen.equals(BILINEN) || AKTIF != server;
		Map<String, Boolean> degisti = new HashMap<>();
		for (String takim : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			List<Kaynak> kaynaklar = kaynaklar(server, takim);
			Set<Long> acik = aciCalilar(kaynaklar);
			Set<Integer> gizli = new HashSet<>();
			for (LivingEntity e : gizlenebilir) {
				if (takim.equals(birimTakimi(e))) continue;
				if (!gorur(server, takim, e, kaynaklar, acik)) gizli.add(e.getId());
			}
			acigaGonder(server, takim, gizli, gizlenebilir);
			KAYNAKLAR.put(takim, kaynaklar);
			Set<Integer> eski = GIZLI.put(takim, gizli);
			degisti.put(takim, yeniBilinen || !gizli.equals(eski));
		}
		// Ortak sis (takımsız oyuncu): iki takımdan birinden gizli olan
		Set<Integer> ortak = new HashSet<>(GIZLI.get(Takimlar.MAVI));
		ortak.addAll(GIZLI.get(Takimlar.KIRMIZI));
		Set<Integer> eskiOrtak = GIZLI.put(ORTAK, ortak);
		degisti.put(ORTAK, yeniBilinen || !ortak.equals(eskiOrtak));
		// İzleyici yayınının iki takım görüşü: iki takımdan da gizli olan (A15)
		Set<Integer> birlesik = new HashSet<>(GIZLI.get(Takimlar.MAVI));
		birlesik.retainAll(GIZLI.get(Takimlar.KIRMIZI));
		Set<Integer> eskiBirlesik = GIZLI.put(BIRLESIK, birlesik);
		degisti.put(BIRLESIK, yeniBilinen || !birlesik.equals(eskiBirlesik));
		// Görülenler: bir kez görülmüş (gizli olmayan) bilinen birimler; sis paketi yalnız bunları taşır
		for (String k : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI, ORTAK, BIRLESIK}) {
			Set<Integer> gor = GORULEN.computeIfAbsent(k, x -> new HashSet<>());
			gor.retainAll(bilinen);
			Set<Integer> gizli = GIZLI.get(k);
			for (Integer id : bilinen) if (!gizli.contains(id)) gor.add(id);
		}
		VADI = VadiNoktalari.seviye(server);
		SERBEST.clear();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!Mac.katilimciMi(p) && serbestGorur(p)) SERBEST.add(p.getUUID());
		}
		BILINEN = bilinen;
		AKTIF = server;
		sonHesap = simdi;
		NOKTA.clear();
		GUNCEL.clear();
		GUNCEL_ACIK.clear();
		noktaTick = -1;
		SonGorulen.guncelle(server); // Tab: rakibin son görülen seviye/CS/eşyası
		// Görünürlüğü değişen takımın oyuncularında takip listesini hemen güncelle (vanilla yalnız hareket edince bakar)
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			String t = sisTakimi(p); // takımsız: ortak sis ya da serbest (op izleyiciye geçince de takip yenilenir)
			boolean takimDegisti = !java.util.Objects.equals(SON_TAKIM.put(p.getUUID(), t), t);
			if (takimDegisti || t != null && degisti.getOrDefault(t, false)) takipGuncelle(p);
		}
	}

	/** İçinde görüş kaynağı olan çalılar (o takıma açık). */
	private static Set<Long> aciCalilar(List<Kaynak> kaynaklar) {
		Set<Long> s = new HashSet<>();
		for (Kaynak k : kaynaklar) if (k.cali() != 0) s.add(k.cali());
		return s;
	}

	private static boolean gorur(MinecraftServer server, String takim, LivingEntity e, List<Kaynak> kaynaklar, Set<Long> acikCalilar) {
		// Gizli totem: görünmezlik (kontrol totemi ya da dikildikten sonraki birkaç saniye hariç)
		if (e instanceof Totem t && !Totemler.aciga(t, takim)) return false;
		if (e instanceof com.kuzencraft.sampiyonlar.champion.GizliTuzak gt && !gt.aciga(takim)) return false; // görünmez tuzak
		// Görünmez birim (LoL Invisibility): yalnız gerçek görüş açar; çalıdan saldırma açığa çıkarması da sayılmaz
		if (com.kuzencraft.sampiyonlar.champion.Gorunmezlik.aktif(e)) return gercekGorus(takim, e);
		if (com.kuzencraft.sampiyonlar.stat.EsyaPasifleriBuyucu.aciga(takim, e)) return true; // Uzak Atış işareti (Ufuk Merceği)
		// Çalıdan saldıran: yalnız çalının gizlemesi kalkar (LoL Brush); yine görüş alanında ve duvarsız ışında olmalı.
		// Eskiden burada doğrudan true dönülüyordu: uzakta kampa/minyona vuran rakip haritanın öbür ucundan görünüyordu.
		Integer ac = ACIKLANAN.get(e.getId());
		boolean aciklandi = ac != null && ac >= server.getTickCount();
		long cali = Cali.kimlik(e);
		if (cali != 0 && !aciklandi && !acikCalilar.contains(cali)) return false;
		for (Kaynak k : kaynaklar) {
			if (yatayUzaklikKare(k.goz(), e.position()) > k.yaricap() * k.yaricap()) continue;
			if (k.duvarGecer() || gorusHatti(e.level(), k.goz(), e, acikCalilar, cali)) return true;
		}
		return false;
	}

	/** Gerçek görüş (LoL True Sight): takımın kulelerinin alanı (saldırı menzili). Görünmez birimi açığa çıkarır. */
	public static boolean gercekGorus(String takim, LivingEntity e) {
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y instanceof Kule k && k.isAlive() && takim.equals(k.takim()) && k.menzilde(e)) return true;
		}
		return false;
	}

	/** Görünmez rakibi gerçek görüşle gören takımın istemcilerine: çizilsin ({@link EfektPayload#ACIGA}, sonraki hesaba kadar). */
	private static void acigaGonder(MinecraftServer server, String takim, Set<Integer> gizli, List<LivingEntity> gizlenebilir) {
		for (LivingEntity e : gizlenebilir) {
			if (takim.equals(birimTakimi(e)) || gizli.contains(e.getId()) || !com.kuzencraft.sampiyonlar.champion.Gorunmezlik.aktif(e)) continue;
			EfektPayload ef = new EfektPayload(EfektPayload.ACIGA, e.getId(), 0, 0, 8);
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if (takim.equals(Mac.katilimciTakimi(p)) && ServerPlayNetworking.canSend(p, EfektPayload.TYPE)) ServerPlayNetworking.send(p, ef);
			}
		}
	}

	/** Gözden hedefin gövdesine ya da başına blok engeli olmadan ulaşılıyor mu? (cam gibi görsel şekli olmayanlar geçer) */
	public static boolean gorusHatti(Level level, Vec3 goz, LivingEntity e) {
		return gorusHatti(level, goz, e, null, 0);
	}

	/**
	 * Duvar ve çalı engeli: ışın, görüşü açılmamış bir çalının içinden geçerse çalının ötesi görülmez (LoL brush).
	 * @param acikCalilar takımın içinde görüş kaynağı olan çalılar (null = çalıya bakma) @param hedefCali hedefin kendi çalısı
	 */
	private static boolean gorusHatti(Level level, Vec3 goz, LivingEntity e, Set<Long> acikCalilar, long hedefCali) {
		double h = e.getBbHeight();
		for (double y : new double[] {h * 0.85, h * 0.45}) {
			Vec3 hedef = e.position().add(0, y, 0);
			if (!engelVar(level, goz, hedef, acikCalilar, hedefCali)) return true;
		}
		return false;
	}

	/** Tek ışın geçişiyle duvar, yaprak çiti ve (varsa) kapalı çalı engeli denetimi. */
	private static boolean engelVar(Level level, Vec3 goz, Vec3 hedef, Set<Long> acikCalilar, long hedefCali) {
		if (!makulIsin(goz, hedef)) return true;
		double ust = Math.max(goz.y, hedef.y) + 0.5;
		return BlockGetter.traverseBlocks(goz, hedef, level, (lv, pos) -> {
			if (!yuklu(lv, pos)) return null;
			var st = lv.getBlockState(pos);
			if (st.isAir() || st.is(net.minecraft.world.level.block.Blocks.BARRIER)) return null;
			if (acikCalilar != null && Cali.caliBlok(st)) {
				long k = Cali.kimlik(lv, pos);
				if (k != hedefCali && !acikCalilar.contains(k)) return Boolean.TRUE;
			}
			if (st.is(BlockTags.LEAVES) && !yaprakDuvar(lv, pos, ust)) return null;
			var sekil = st.getVisualShape(lv, pos, CollisionContext.empty());
			if (sekil.isEmpty()) return null;
			return sekil.clip(goz, hedef, pos) != null ? Boolean.TRUE : null;
		}, lv -> Boolean.FALSE);
	}

	/**
	 * Gözden hedefe giden çizgiyi bir duvar kesiyor mu? Görsel şekli olan bloklar (taş, basamak, toprak...) keser, cam
	 * kesmez (görsel şekli yok). <b>Yapraklar</b> yalnız yerden yükselen ve ışının üstüne çıkan bir çit/duvarsa keser
	 * (bu haritada orman duvarlarının bir kısmı yaprak çitidir); üstünden bakılabilen alçak süs çalısı (1-2 blok) ve havada
	 * asılı ağaç tacı kesmez — LoL'de ağaç ve süs bitkileri görüşü kesmez, yalnız arazi duvarları (ve çalılar, {@link Cali}).
	 * İstemcideki ad/can çubuğu görüşü ({@code client.Gorus}) de bunu kullanır.
	 */
	public static boolean duvarEngeli(BlockGetter level, Vec3 goz, Vec3 hedef) {
		if (!makulIsin(goz, hedef)) return true;
		double ust = Math.max(goz.y, hedef.y) + 0.5;
		return BlockGetter.traverseBlocks(goz, hedef, level, (lv, pos) -> {
			if (!yuklu(lv, pos)) return null;
			var st = lv.getBlockState(pos);
			if (st.isAir() || st.is(net.minecraft.world.level.block.Blocks.BARRIER)) return null; // görünmez engel (nexus halkası) görüşü kesmez
			if (st.is(BlockTags.LEAVES) && !yaprakDuvar(lv, pos, ust)) return null;
			var sekil = st.getVisualShape(lv, pos, CollisionContext.empty());
			if (sekil.isEmpty()) return null;
			return sekil.clip(goz, hedef, pos) != null ? Boolean.TRUE : null;
		}, lv -> Boolean.FALSE);
	}

	/** Görüş ışınının en uzun boyu (blok): en geniş görüş yarıçapının çok üstü; daha uzun ışın hiç gerekmez. */
	private static final double EN_UZUN_ISIN = 256;
	private static boolean uyarildi;

	/**
	 * Işın sonlu ve makul boyda mı? NaN/sonsuz bir uç ya da yüzlerce bloklık bir ışın {@code traverseBlocks}'u sunucu iş
	 * parçacığında (neredeyse) bitmeyen bir döngüye sokar (PerformansTest'te sunucu bunda dondu); öyle bir ışın görmez sayılır.
	 */
	private static boolean makulIsin(Vec3 a, Vec3 b) {
		boolean tamam = Double.isFinite(a.x) && Double.isFinite(a.y) && Double.isFinite(a.z) && Double.isFinite(b.x)
				&& Double.isFinite(b.y) && Double.isFinite(b.z) && a.distanceToSqr(b) <= EN_UZUN_ISIN * EN_UZUN_ISIN;
		if (!tamam && !uyarildi) {
			uyarildi = true;
			com.kuzencraft.sampiyonlar.Sampiyonlar.LOGGER.warn("Sis: gecersiz gorus isini atlandi: {} -> {}", a, b);
		}
		return tamam;
	}

	/**
	 * Sunucuda ışın yalnız yüklü chunk'lara bakar: yüklenmemiş chunk'ın bloğunu sormak sunucu iş parçacığında chunk'ı
	 * eşzamanlı yükler (uzak bir mermi/parçacık için büyük takılma; PerformansTest'te sunucu bunda dondu). Yüklü olmayan
	 * blok engel sayılmaz (istemcideki gibi: orada da yüklenmemiş blok havadır).
	 */
	private static boolean yuklu(BlockGetter lv, BlockPos pos) {
		return !(lv instanceof Level l) || l.isClientSide() || l.isLoaded(pos);
	}

	/** Sunucuda bu tick içindeki yaprak sütunu yüksekliği önbelleği (pos -> tepe + 1, zemine oturmuyorsa MIN_VALUE). */
	private static final Map<Long, Integer> YAPRAK_TEPE = new HashMap<>();
	private static long yaprakTick = Long.MIN_VALUE;
	private static ServerLevel yaprakSeviye;

	/**
	 * Bu yaprak bloğu bir yaprak çiti/duvarı mı? Yaprak sütunu yere (yaprak olmayan dolu bloğa) oturuyor ve tepesi
	 * {@code ust} yüksekliğinin (ışının en yüksek ucu + 0.5) üstüne çıkıyorsa evet.
	 */
	private static boolean yaprakDuvar(BlockGetter lv, BlockPos pos, double ust) {
		if (!yuklu(lv, pos)) return false;
		ServerLevel sl = lv instanceof ServerLevel s ? s : null;
		if (sl != null) {
			long simdi = sl.getGameTime();
			if (sl != yaprakSeviye || simdi != yaprakTick || YAPRAK_TEPE.size() > 16384) {
				YAPRAK_TEPE.clear();
				yaprakSeviye = sl;
				yaprakTick = simdi;
			}
			Integer on = YAPRAK_TEPE.get(pos.asLong());
			if (on != null) return on > ust;
		}
		BlockPos.MutableBlockPos m = pos.mutable();
		int alt = pos.getY();
		for (int i = 0; i < 24 && lv.getBlockState(m.setY(alt - 1)).is(BlockTags.LEAVES); i++) alt--;
		var altindaki = lv.getBlockState(m.setY(alt - 1));
		boolean zemin = !altindaki.isAir() && !altindaki.getCollisionShape(lv, m).isEmpty();
		int tepe = pos.getY();
		for (int i = 0; i < 24 && lv.getBlockState(m.setY(tepe + 1)).is(BlockTags.LEAVES); i++) tepe++;
		int sonuc = zemin ? tepe + 1 : Integer.MIN_VALUE;
		if (sl != null) {
			int x = pos.getX(), z = pos.getZ();
			for (int y = alt; y <= tepe; y++) YAPRAK_TEPE.put(BlockPos.asLong(x, y, z), sonuc);
		}
		return sonuc > ust;
	}

	/** Gözden hedefe giden çizgi, bu takıma kapalı (içinde görüş kaynağı olmayan) bir çalı bloğundan geçiyor mu? */
	static boolean caliEngeli(Level level, Vec3 goz, Vec3 hedef, Set<Long> acikCalilar, long hedefCali) {
		if (!makulIsin(goz, hedef)) return true;
		return BlockGetter.traverseBlocks(goz, hedef, level, (lv, pos) -> {
			if (!yuklu(lv, pos) || !Cali.caliBlok(lv.getBlockState(pos))) return null;
			long k = Cali.kimlik(lv, pos);
			return k == hedefCali || acikCalilar.contains(k) ? null : Boolean.TRUE;
		}, lv -> Boolean.FALSE);
	}

	/** Sisle gizlenebilecek birimler: maçtaki şampiyonlar, minyonlar, totemler, kuklalar, çağrılmış birimler ve orman / epik canavarlar. */
	private static List<LivingEntity> gizlenebilirler(MinecraftServer server) {
		List<LivingEntity> l = new ArrayList<>();
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (Takimlar.takimi(p) != null) l.add(p);
		}
		for (Minyon m : Minyonlar.canli()) {
			if (m.isAlive()) l.add(m);
		}
		l.addAll(Totemler.canli());
		l.addAll(com.kuzencraft.sampiyonlar.champion.GizliTuzak.canli());
		l.addAll(DusenBeden.canli()); // bağlantısı kopan katılımcının üsse yürüyen bedeni
		l.addAll(com.kuzencraft.sampiyonlar.champion.YerlesikBirim.canli()); // taret / bitki
		AABB alan = alan(server);
		if (alan != null) {
			l.addAll(VadiNoktalari.seviye(server).getEntitiesOfClass(LivingEntity.class, alan,
					e -> e.isAlive() && (e instanceof OrmanCanavari || e instanceof EpikCanavar || e instanceof Kukla
							// yürüyen yoldaş (Tibbers, örümcek, Hiçlik yaratığı); yerleşik birim yukarıda
							|| e instanceof com.kuzencraft.sampiyonlar.champion.Yoldas && !(e instanceof com.kuzencraft.sampiyonlar.champion.YerlesikBirim))));
		}
		return l;
	}

	/** Bir takımın görüş kaynakları: canlı şampiyonları, minyonları, totemleri, yapıları. */
	private static List<Kaynak> kaynaklar(MinecraftServer server, String takim) {
		JsonObject g = LolVeri.minimap();
		double rS = LolVeri.blok(g.get("gorusSampiyon").getAsDouble()), rM = LolVeri.blok(g.get("gorusMinyon").getAsDouble()),
				rY = LolVeri.blok(g.get("gorusYapi").getAsDouble());
		double goz = LolVeri.gorus("goz");
		List<Kaynak> l = new ArrayList<>();
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (takim.equals(Takimlar.takimi(p)) && !Mac.oluMu(p) && p.isAlive() && !p.isSpectator()) {
				l.add(new Kaynak(p.getEyePosition(), rS, Cali.kimlik(p), false));
			}
		}
		for (Minyon m : Minyonlar.canli()) {
			if (m.isAlive() && takim.equals(m.takim())) l.add(new Kaynak(m.position().add(0, goz, 0), rM, Cali.kimlik(m), false));
		}
		for (DusenBeden b : DusenBeden.canli()) { // kopan şampiyon da görür (LoL)
			if (takim.equals(b.takim())) l.add(new Kaynak(b.getEyePosition(), rS, Cali.kimlik(b), false));
		}
		for (Totem t : Totemler.canli()) {
			if (t.isAlive() && takim.equals(t.takim()) && !Totemler.kapali(t)) {
				l.add(new Kaynak(t.position().add(0, goz, 0), Totemler.gorus(t), Cali.kimlik(t), false));
			}
		}
		for (var b : com.kuzencraft.sampiyonlar.champion.YerlesikBirim.canli()) { // taret / bitki görüşü
			if (b.gorusBlok() > 0 && takim.equals(b.takim())) l.add(new Kaynak(b.position().add(0, goz, 0), b.gorusBlok(), Cali.kimlik(b), false));
		}
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y.isAlive() && takim.equals(y.takim())) l.add(new Kaynak(y.position(), rY, 0, true));
		}
		Nexus x = Mac.nexus(takim);
		if (x != null && x.isAlive()) l.add(new Kaynak(x.position(), rY, 0, true));
		// Orman/nehir görüşü: hız türbesi, Boşluk yengeci, görüş çiçeği (EkGorus)
		for (EkGorus.Kaynak k : EkGorus.kaynaklar(server, takim)) l.add(new Kaynak(k.goz(), k.yaricap(), k.cali(), k.duvarGecer()));
		return l;
	}

	/** Şampiyon / minyon / totem / kukla takımı; tarafsız canavarlar için null. */
	private static String birimTakimi(LivingEntity e) {
		if (e instanceof ServerPlayer p) return Takimlar.takimi(p);
		if (e instanceof Minyon m) return m.takim();
		if (e instanceof Totem t) return t.takim();
		if (e instanceof com.kuzencraft.sampiyonlar.champion.GizliTuzak gt) return gt.takim();
		if (e instanceof Kukla && e.getTeam() != null) return e.getTeam().getName();
		if (e instanceof DusenBeden b) return b.takim();
		if (e instanceof com.kuzencraft.sampiyonlar.champion.YerlesikBirim yb) return yb.takim();
		if (e instanceof com.kuzencraft.sampiyonlar.champion.Yoldas && e.getTeam() != null) return e.getTeam().getName();
		return null;
	}

	/** İki üssü kapsayan alan (orman canavarlarını aramak için). */
	private static AABB alan(MinecraftServer server) {
		VadiNoktalari n = VadiNoktalari.get(server);
		if (n.mavi == null || n.kirmizi == null) return null;
		VadiNoktalari.Us m = n.us(Takimlar.MAVI), k = n.us(Takimlar.KIRMIZI); // dünya koordinatı (yerleşim kökeniyle)
		return new AABB(Math.min(m.x, k.x), -64, Math.min(m.z, k.z), Math.max(m.x, k.x), 320, Math.max(m.z, k.z)).inflate(120, 0, 120);
	}

	private static double yatayUzaklikKare(Vec3 a, Vec3 b) {
		double dx = a.x - b.x, dz = a.z - b.z;
		return dx * dx + dz * dz;
	}

	static { MacDurumu.kaydet("Sis", MacDurumu.DUNYA, null, b -> temizle(b.server()), b -> temizle(b.server())); } // sıfırlama defteri: + Cali
}

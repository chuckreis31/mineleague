package com.kuzencraft.sampiyonlar.mac.yerlesim;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.HaritaOnarim;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/**
 * Vadi'yi gerçek dünyaya kuran ve kaldıran iş (Ar-Ge 13 §2). Sunucu donmasın diye tick'lere yayılır: tick başına en çok
 * {@link #BUTCE_MS} ms iş (parça yükleme arka planda). Parçalar iş boyunca kendi biletimizle ({@link #BILET}: yükler, çalıştırmaz,
 * kaydedilmez) yüklü kalır, iş bitince bırakılır. İlerleme bossbar'da, sonuç sohbette.
 * <p>
 * <b>Alan = maske</b> ({@link VadiYerlesimi#maskede}, {@link VadiMaskesi}): ölçüm kutusunun ({@link VadiYerlesimi#YEREL_ALAN})
 * içinde haritanın gerçek dış hattını izleyen sütunlar; boş köşeler ve süs halkası doğal arazi olarak kalır (kullanıcı, 20 Kasım
 * 2026: "mümkün olduğunca az bozalım"). Yamaç maskenin kenarından uzaklığa göre.
 * <p>
 * <b>Kurma</b>, parça parça (maske + çevresindeki kenar yamacı):
 * <ol>
 *   <li><b>Plan + yedek:</b> her sütun için değişecek y aralığı hesaplanır, o aralık ({@link Yedek}) parça değişmeden önce
 *       diske yazılır. Değişecek sütunlardaki varlıklar {@link AlanVarliklari}'nın kuralıyla: canlılar alanın dışında güvenli
 *       zemine taşınır, süs varlıkları (çerçeve, tablo, zırh askısı, araç) yedeğe yazılıp kaldırınca geri konur, geçici
 *       varlıklar ve adsız düşmanlar silinir (oyuncular {@link #kenaraTasi} ile alanın dışına). Taşıma, hedef parçası
 *       biletle yüklendikçe tick'lere yayılır; parçanın blokları taşıma bitmeden değişmez.</li>
 *   <li><b>Alan sütunu:</b> altındaki boşluk (mağara, vadi, su; en çok {@link #DOLGU_SINIRI}) taşla dolar, paketin y aralığı
 *       ({@link VadiPaketi}, {@link VadiPaketi#dunyaya}) yazılır, üstü (ağaç, dağ, yapı) tavana kadar hava.</li>
 *   <li><b>Kenar yamacı</b> (kullanıcı kararı 2): maskenin dışında en çok 8-12 blok ({@link #genislik}, kenar boyunca dalgalı)
 *       Vadi'nin kenar zemininden ({@link #kenarYuksekligi}: oyun alanının zemin hizasına sıkıştırılmış; haritanın çevresindeki
 *       boşluk tabanı yamaca inmez) arazinin zeminine yumuşak (smoothstep) eğim. Genişlik yükseklik farkıyla daralır
 *       ({@link #yamacGenisligi}): arazi Vadi'yle aynı hizadaysa hiç dokunulmaz. Arazi yüksekse eğim kazılır (üstü hava, yüzey
 *       arazinin kendi malzemesi), alçaksa dolgu (arazinin malzemesiyle; üstündeki ağaç yerinde kalır). Dış şeritte sıvı
 *       (deniz, göl, lav) varsa yamaç sıvının yüzeyine kadar yükselir: set olur, akış Vadi'ye inmez.</li>
 *   <li><b>Sınır halkası</b> ({@link VadiSiniri}): maskenin hemen dışındaki sütunlarda, yamaçtan sonra, yerel y
 *       {@link VadiSiniri#HALKA_ALT}…{@link VadiSiniri#HALKA_UST} aralığının boş hücrelerine görünmez bariyer (yedeğe girer).</li>
 * </ol>
 * <b>Köprü haritası</b> ({@link VadiYerlesimi#kopru}, ARAM): paket yalnız çerçevenin tabanından ({@code cerceve.min} y) yazılır,
 * her sütunda yapının dibinden ({@link VadiPaketi#yapiDibi}) başlayarak; altındaki arazi olduğu gibi kalır (dolgu yok), kenar yamacı
 * yok. Köprü ayağı sütunları ({@link #ayakSutunu}: paketteki ayak {@code cerceve.ayak} hizasına iniyor) aşağıdaki ilk zemine
 * kadar uzar ({@link #AYAK_SINIRI}; paketin altında ayağın son {@link #AYAK_DESENI} bloğu tekrarlanır); zemin tabanın hemen
 * altındaysa ayak yazılmaz. Düşmeyi paketteki bariyerler önler.
 * <p>
 * Bloklar komşu güncellemesiz konur ({@code UPDATE_SKIP_ALL_SIDEEFFECTS}: kum düşmez, su akmaz, sandık dökülmez); ışık
 * motoru değişen her bloğu kendisi yeniden hesaplar. <b>Kaldırma</b> yedeği aynı yoldan geri yazar.
 */
public final class Insaci {
	/** Tick başına iş süresi (ms). */
	public static final long BUTCE_MS = 10;
	/** "Uzun tick" eşiği (bütçenin katı): ölçümde sayılır ({@link Olcum#uzunTick}). */
	public static final double UZUN_KAT = 2.5;
	/** Önden yükletilen parça sayısı. */
	private static final int PENCERE = 12;
	/** Kenar yamacının genişliği (blok). */
	public static final int YAMAC_EN_AZ = 8, YAMAC_EN_COK = 12;
	/** Alanın altında doldurulan boşluğun en çok derinliği. */
	public static final int DOLGU_SINIRI = 64;
	/** Alanın hemen altındaki bu kadar blokta her boşluk dolar (altında yalnız yukarıdan bağlı boşluk). */
	public static final int DOLGU_KABUK = 8;
	/** Köprü ayağı tabandan en çok bu kadar aşağı uzar (daha derin vadide ayak havada biter). */
	public static final int AYAK_SINIRI = 96;
	/** Paketteki ayağın dibinin altında tekrarlanan desen boyu (blok). */
	public static final int AYAK_DESENI = 8;
	/** Parçanın varlıkları yüklenene kadar en çok bu kadar beklenir (tick). */
	private static final int VARLIK_BEKLEME = 60;
	private static final int BAYRAK = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;

	/**
	 * Yerleşim bileti: parçayı yükler (FULL) ama çalıştırmaz ve dünyaya kaydetmez (sunucu çökerse yüklü kalmaz). Kayıt donmadan
	 * önce yapılmalı: {@link Yerlesim#init} mod açılışında bu sınıfı yükler.
	 */
	public static final TicketType BILET = Registry.register(BuiltInRegistries.TICKET_TYPE, Sampiyonlar.id("yerlesim"),
			new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

	/**
	 * Varlık konan parçanın bileti (taşıma hedefi, kaldırmada geri konan varlıklar): yükler ve <b>çalıştırır</b> (varlık tick'i;
	 * yalnız yükleyen bilette parçaya konan varlık gizli bölüme girip kayboluyordu), kaydedilmez; iş bitince bırakılır.
	 */
	public static final TicketType VARLIK_BILETI = Registry.register(BuiltInRegistries.TICKET_TYPE, Sampiyonlar.id("yerlesim_varlik"),
			new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));
	/**
	 * Kurulu Vadi'den dışarı taşınan tek tük düşmanın hedef parçası için süreli bilet ({@link VadiAlaniSunucu}; 5 sn, her
	 * denemede yenilenir). Kayıt {@link #BILET} gibi açılışta.
	 */
	public static final TicketType TASIMA_BILETI = Registry.register(BuiltInRegistries.TICKET_TYPE, Sampiyonlar.id("yerlesim_tasima"),
			new TicketType(100L, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

	public enum Tur { KUR, KALDIR }

	/** Kaldırmada okunamayan yedek dosyalarının saklandığı klasör (yerleşim klasöründe). */
	public static final String OKUNAMAYAN = "yedek_okunamayan";

	/**
	 * Son işin ölçümü (testler ve {@code /vadi yerlesim durum}). {@code uzunTick}: iş süresi {@link #UZUN_KAT} × bütçeyi aşan
	 * tick sayısı (duvar saati; tek tük olanı işletim sisteminin iş parçacığını bekletmesi, her parçada tekrarlayanı bölünmemiş iş).
	 */
	public record Olcum(Tur tur, int parca, long blok, long sureMs, long islemMs, double enUzunTickMs, int tick, long yedekBayt, int uzunTick) {}

	public static volatile Olcum sonOlcum;
	/** Son işin varlık sayıları (testler): taşınan, yedeğe alınan (kaldırmada geri konan), silinen, okunamayan yedek. */
	public static volatile int[] sonVarliklar = new int[4];
	/** Son kaldırmada geri konan varlıklar (testler). */
	public static volatile List<Entity> sonGeriKonan = List.of();

	private static final byte YOK = 0, ALAN = 1, YAMAC = 2;

	/** Bir parçanın işi: plan (sütun başına) ve sıradaki sütun. */
	private static final class ParcaIsi {
		final int cx, cz;
		int bekleme;
		boolean planli;
		int sutun;
		final byte[] tip = new byte[256];
		/** Sınır halkası sütunu ({@link VadiSiniri}): yamaçtan sonra boş hücrelerine bariyer. */
		final boolean[] halka = new boolean[256];
		/** Yamacın kendi y aralığı (yedeğin aralığı halka için genişler; yamaç yine yalnız bunu işler). */
		final int[] yamacAlt = new int[256], yamacUst = new int[256];
		final int[] alt = new int[256], ust = new int[256], hedef = new int[256], zemin = new int[256];
		final BlockState[] ustMalzeme = new BlockState[256], altMalzeme = new BlockState[256];
		/** Kaldırma: okunan yedek ve sütunların bloklar dizisindeki başlangıcı. */
		Yedek.Parca yedek;
		final int[] baslangic = new int[256];
		/** Kurma: yedek dosyasının yazılması (bitmeden parça değişmez). */
		CompletableFuture<Long> yazma;
		/** Kurma: yedeğe yazılan varlıklar; yedek diske indikten sonra silinir. */
		final List<Entity> silinecek = new ArrayList<>();

		ParcaIsi(int cx, int cz) {
			this.cx = cx;
			this.cz = cz;
		}
	}

	private static final class Is {
		final Tur tur;
		final ServerLevel level;
		final VadiYerlesimi yer;
		final CommandSourceStack kaynak;
		final Path klasor;
		final List<ChunkPos> parcalar;
		/** Kaldırma: önden okunan yedek dosyaları. */
		final Map<Long, CompletableFuture<Yedek.Parca>> okuma = new HashMap<>();
		final ServerBossEvent bar;
		final long baslangic = System.currentTimeMillis();
		int istenen, sira, tick, uzunTick;
		ParcaIsi simdi;
		long blok, islemNs, enUzunNs, yedekBayt;
		String enUzunYer = "";
		/** Bitiş tick'i ölçüldü (son() içinde): tick() yeniden saymasın. */
		boolean olculdu;
		/** Kurma: alanın dışına taşınacak varlıklar ve hedefleri için alınan ek biletler. */
		final java.util.ArrayDeque<AlanVarliklari.Tasinan> tasinacak = new java.util.ArrayDeque<>();
		final java.util.Set<Long> ekBilet = new java.util.HashSet<>();
		/** Kurma: bitişte geç yüklenen varlıklar tarandı mı. */
		boolean sonTarandi;
		/** Varlık sayıları (taşınan, yedeğe alınan / geri konan, silinen) ve okunamadığı için atlanan yedek dosyaları. */
		int tasinan, yedeklenen, silinen, atlanan;
		/** Kaldırma: geri konan varlıklar (bitişte denetlenir). */
		final List<Entity> geriKonan = new ArrayList<>();

		Is(Tur tur, ServerLevel level, VadiYerlesimi yer, CommandSourceStack kaynak, Path klasor, List<ChunkPos> parcalar) {
			this.tur = tur;
			this.level = level;
			this.yer = yer;
			this.kaynak = kaynak;
			this.klasor = klasor;
			this.parcalar = parcalar;
			this.bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
		}
	}

	private static Is is;
	private static boolean tickKayitli;

	private Insaci() {}

	/** İnşa ya da kaldırma sürüyor mu? (Onarım ve harita kirli işaretleri bu sırada beklemede.) */
	public static boolean calisiyor() {
		return is != null;
	}

	/** Süren işin ilerlemesi (0-1; iş yoksa -1). */
	public static float ilerleme() {
		Is j = is;
		return j == null ? -1 : j.parcalar.isEmpty() ? 1 : (float) j.sira / j.parcalar.size();
	}

	private static void tickKaydet() {
		if (tickKayitli) return;
		tickKayitli = true;
		ServerTickEvents.END_SERVER_TICK.register(Insaci::tick);
	}

	// --- Başlatma ----------------------------------------------------------------------------------------------------------

	/** Kurmayı başlatır (doğrulama {@link Yerlesim}'de yapıldı). */
	static void kur(CommandSourceStack kaynak, ServerLevel level, VadiYerlesimi yer, Path klasor) {
		BoundingBox a = yer.alan().inflatedBy(YAMAC_EN_COK + 1, 0, YAMAC_EN_COK + 1);
		List<ChunkPos> l = new ArrayList<>();
		for (int cz = a.minZ() >> 4; cz <= a.maxZ() >> 4; cz++)
			for (int cx = a.minX() >> 4; cx <= a.maxX() >> 4; cx++) if (dokunur(yer, cx, cz)) l.add(new ChunkPos(cx, cz));
		baslat(new Is(Tur.KUR, level, yer, kaynak, klasor, l));
	}

	/** Parçanın (dünya) bir sütunu maskede ya da yamaçta olabilir mi? (Maskeden uzak köşe parçaları hiç yüklenmez.) */
	private static boolean dokunur(VadiYerlesimi yer, int cx, int cz) {
		for (int z = cz << 4; z < (cz << 4) + 16; z++)
			for (int x = cx << 4; x < (cx << 4) + 16; x++) if (tip(yer, x - yer.kx(), z - yer.kz()) != YOK) return true;
		return false;
	}

	/** Kaldırmayı başlatır: yedek klasöründeki her parça dosyası geri yazılır. */
	static void kaldir(CommandSourceStack kaynak, ServerLevel level, VadiYerlesimi yer, Path klasor) throws IOException {
		List<ChunkPos> l = new ArrayList<>();
		for (Path f : Yedek.dosyalar(klasor)) {
			String[] p = f.getFileName().toString().split("\\.");
			if (p.length != 4 || !p[0].equals("c")) continue;
			try {
				l.add(new ChunkPos(Integer.parseInt(p[1]), Integer.parseInt(p[2])));
			} catch (NumberFormatException e) {
				Sampiyonlar.LOGGER.warn("Insaci: yedek klasöründe tanınmayan dosya: {}", f.getFileName());
			}
		}
		baslat(new Is(Tur.KALDIR, level, yer, kaynak, klasor, l));
	}

	private static void baslat(Is j) {
		tickKaydet();
		is = j;
		j.bar.setName(cubukAdi(j));
		j.bar.setProgress(0);
		if (j.kaynak.getEntity() instanceof ServerPlayer p) j.bar.addPlayer(p);
		for (ServerPlayer p : j.level.getServer().getPlayerList().getPlayers()) {
			if (Yerlesim.yetkili(p)) j.bar.addPlayer(p);
		}
		oyunculariTasi(j);
		Sampiyonlar.LOGGER.info("Insaci: {} başladı, {} parça, köken {} {} {} ({})", j.tur, j.parcalar.size(), j.yer.kx(), j.yer.ky(), j.yer.kz(), j.yer.dunya());
	}

	// --- Tick --------------------------------------------------------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		Is j = is;
		if (j == null) return;
		long t0 = System.nanoTime(), gc0 = gcSuresi();
		try {
			adim(j, t0);
		} catch (Exception e) {
			Sampiyonlar.LOGGER.error("Insaci: iş durdu", e);
			birak(j);
			if (is == j) is = null;
			j.bar.removeAllPlayers();
			j.kaynak.sendFailure(Component.translatable("sampiyonlar.yerlesim.hata", String.valueOf(e.getMessage())));
			return;
		}
		long ns = System.nanoTime() - t0;
		if (ns > 2 * BUTCE_MS * 1_000_000L) {
			long gc = gcSuresi() - gc0;
			Sampiyonlar.LOGGER.info("Insaci: uzun tick {} ms (çöp toplayıcı {} ms), parça {} sütun {}", ns / 1_000_000, gc, j.sira,
					j.simdi == null ? -1 : j.simdi.sutun);
			if (gc * 1_000_000L >= ns / 2) ns -= gc * 1_000_000L; // JVM duraklaması işin süresi değil (ölçümde ayrı yazılır)
		}
		olc(j, ns);
	}

	/** JVM'in çöp toplayıcıda geçirdiği toplam süre (ms). */
	private static long gcSuresi() {
		long t = 0;
		for (var b : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) t += Math.max(0, b.getCollectionTime());
		return t;
	}

	/** Bir tick'in iş süresini sayar (bitiş tick'i {@link #son} içinden de sayılır, ölçüm ondan önce yazılsın diye). */
	private static void olc(Is j, long ns) {
		if (j.olculdu) return;
		j.islemNs += ns;
		if (ns > UZUN_KAT * BUTCE_MS * 1_000_000L) j.uzunTick++;
		if (ns > j.enUzunNs) {
			j.enUzunNs = ns;
			j.enUzunYer = j.sira >= j.parcalar.size() ? "bitis" : "parca " + j.sira + (j.simdi == null ? "" : " sutun " + j.simdi.sutun);
		}
		j.tick++;
	}

	private static boolean sureDoldu(long t0) {
		return System.nanoTime() - t0 >= BUTCE_MS * 1_000_000L;
	}

	private static void adim(Is j, long t0) throws IOException {
		if (j.tur == Tur.KUR) {
			var h = VadiPaketi.hazirla(j.level.getServer());
			if (!h.isDone()) return;
			if (h.isCompletedExceptionally()) throw new IOException("harita paketi okunamadı");
		}
		ServerLevel level = j.level;
		// Önden yüklet
		while (j.istenen < j.parcalar.size() && j.istenen < j.sira + PENCERE) {
			ChunkPos p = j.parcalar.get(j.istenen++);
			// Ucuz bilet: mesafe yöneticisi bir sonraki parça tick'inde günceller (addTicketAndLoadWithRadius her çağrıda hemen günceller; ilk tick 28 ms sürüyordu)
			level.getChunkSource().addTicketWithRadius(BILET, p, 0);
			if (j.tur == Tur.KALDIR) { // yedek dosyası arka planda okunur (disk/virüs tarayıcısı takılması tick'e düşmesin)
				Path f = Yedek.dosya(j.klasor, p.x(), p.z());
				j.okuma.put(p.pack(), CompletableFuture.supplyAsync(() -> {
					try {
						return Yedek.oku(level, f);
					} catch (IOException e) {
						throw new java.util.concurrent.CompletionException(e);
					}
				}, net.minecraft.util.Util.ioPool()));
			}
		}
		if (j.tick % 20 == 0) {
			oyunculariTasi(j);
			j.bar.setName(cubukAdi(j));
			j.bar.setProgress(j.parcalar.isEmpty() ? 1 : (float) j.sira / j.parcalar.size());
		}
		while (!sureDoldu(t0)) {
			if (j.sira >= j.parcalar.size()) {
				if (j.tur == Tur.KUR && !j.sonTarandi) { // geç yüklenen varlıklar (taşınacaklar kuyruğa)
					if (System.nanoTime() - t0 > BUTCE_MS * 500_000L) return;
					sonTara(j);
					j.sonTarandi = true;
					continue;
				}
				if (!tasimaIsle(j, t0)) return;
				if (System.nanoTime() - t0 > BUTCE_MS * 500_000L) return; // bitiş (kayıt) yeni tick'te
				son(j, t0);
				return;
			}
			if (j.simdi == null) {
				ChunkPos p = j.parcalar.get(j.sira);
				if (level.getChunkSource().getChunkNow(p.x(), p.z()) == null) return; // yükleniyor
				CompletableFuture<Yedek.Parca> o = j.okuma.get(p.pack());
				if (o != null && !o.isDone()) return; // yedek okunuyor
				j.simdi = new ParcaIsi(p.x(), p.z());
			}
			ParcaIsi pi = j.simdi;
			LevelChunk ch = level.getChunkSource().getChunkNow(pi.cx, pi.cz);
			if (ch == null) {
				if (++pi.bekleme > 20 * 30) throw new IOException("parça yüklenemedi: " + pi.cx + "," + pi.cz);
				return;
			}
			if (!pi.planli) {
				// Planlama (sütun taraması + yedeğin okunması) bölünmez: bütçenin ilk yarısında başlasın, tick'i aşmasın
				if (System.nanoTime() - t0 > BUTCE_MS * 500_000L) return;
				if (j.tur == Tur.KUR && !level.areEntitiesLoaded(ChunkPos.pack(pi.cx, pi.cz)) && pi.bekleme++ < VARLIK_BEKLEME) return;
				if (j.tur == Tur.KUR) planla(j, pi, ch);
				else yedekOku(j, pi);
				pi.planli = true;
				continue; // bütçe denetimi
			}
			if (!tasimaIsle(j, t0)) return; // canlılar dışarıda olmadan parça değişmez
			if (pi.yazma != null) { // yedek diske inmeden parça değişmez; bütçenin kalanı kadar beklenir
				long kalan = BUTCE_MS * 1_000_000L - (System.nanoTime() - t0);
				try {
					if (!pi.yazma.isDone()) {
						if (kalan <= 0) return;
						pi.yazma.get(kalan, java.util.concurrent.TimeUnit.NANOSECONDS);
					}
					j.yedekBayt += pi.yazma.join();
				} catch (java.util.concurrent.TimeoutException e) {
					return;
				} catch (java.util.concurrent.ExecutionException | java.util.concurrent.CompletionException | InterruptedException e) {
					throw new IOException("yedek yazılamadı: " + pi.cx + "," + pi.cz, e.getCause() != null ? e.getCause() : e);
				}
				pi.yazma = null;
				for (Entity e : pi.silinecek) e.discard(); // yedekte
				pi.silinecek.clear();
			}
			if (j.tur == Tur.KALDIR && pi.yedek == null) pi.sutun = 256; // okunamayan yedek: parça atlanır
			while (pi.sutun < 256) {
				if (j.tur == Tur.KUR) sutunKur(j, pi, ch, pi.sutun);
				else {
					sutunGeriYaz(j, pi, ch, pi.sutun);
					halkaTemizle(j, pi, ch, pi.sutun);
				}
				pi.sutun++;
				if (sureDoldu(t0)) return;
			}
			if (j.tur == Tur.KALDIR && pi.yedek != null) {
				// Yedekteki dünya varlıkları ancak parça varlık konmaya hazırken konur (AlanVarliklari.hazir; ek bilet iş bitince kalkar)
				if (!pi.yedek.dunyaVarliklari().isEmpty() && !AlanVarliklari.hazir(level, pi.cx, pi.cz)) {
					biletIste(j, pi.cx, pi.cz);
					if (++pi.bekleme > 20 * 30) throw new IOException("parçanın varlıkları yüklenemedi: " + pi.cx + "," + pi.cz);
					return;
				}
				varliklariGeriYaz(j, pi);
			}
			j.sira++;
			j.simdi = null;
		}
	}

	private static Component cubukAdi(Is j) {
		int yuzde = j.parcalar.isEmpty() ? 100 : (int) (100L * j.sira / j.parcalar.size());
		return Component.translatable(j.tur == Tur.KUR ? "sampiyonlar.yerlesim.cubuk_kur" : "sampiyonlar.yerlesim.cubuk_kaldir",
				yuzde, j.sira, j.parcalar.size());
	}

	// --- Kurma ---------------------------------------------------------------------------------------------------------

	/** Sıvı, hava, bitki, yaprak, kütük: dolgunun yerine geçeceği "boşluk". */
	public static boolean bos(BlockState s) {
		return s.isAir() || !s.getFluidState().isEmpty() || s.canBeReplaced() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || !s.isSolid();
	}

	/** Vadi'nin altında doldurulacak mı: boşluk ya da düşebilen blok (kum, çakıl: altı oyulursa sonra düşmesin). */
	private static boolean altiDoldur(BlockState s) {
		return bos(s) || s.getBlock() instanceof net.minecraft.world.level.block.FallingBlock;
	}

	/** Arazinin zemini sayılır mı (ağaç, bitki, sıvı değil)? */
	private static boolean zeminMi(BlockState s) {
		return !bos(s);
	}

	/**
	 * Kenar yamacının genişliği (8-12 blok): Vadi'nin merkezinden bakılan açıya göre iki dalganın toplamı (köken tohum olur;
	 * aynı yere iki kez kurulursa aynı yamaç).
	 */
	public static double genislik(VadiYerlesimi yer, double lx, double lz) {
		BoundingBox a = yer.yerelAlan();
		double mx = (a.minX() + a.maxX()) / 2.0, mz = (a.minZ() + a.maxZ()) / 2.0;
		double aci = Math.atan2(lz - mz, lx - mx);
		long tohum = (yer.kx() * 73856093L) ^ (yer.kz() * 19349663L);
		double f1 = Math.floorMod(tohum, 628) / 100.0, f2 = Math.floorMod(tohum >> 10, 628) / 100.0;
		double n = 0.6 * Math.sin(5 * aci + f1) + 0.4 * Math.sin(11 * aci + f2); // [-1, 1]
		return (YAMAC_EN_AZ + YAMAC_EN_COK) / 2.0 + (YAMAC_EN_COK - YAMAC_EN_AZ) / 2.0 * n;
	}

	/** Yerel sütunun varsayılan haritanın maskesine uzaklığı (maskede 0; {@link VadiMaskesi#uzaklik}). */
	public static double uzaklik(int lx, int lz) {
		return VadiMaskesi.uzaklik(lx, lz);
	}

	/** Yerel sütunun yerleşimin haritasının maskesine uzaklığı. */
	public static double uzaklik(VadiYerlesimi yer, int lx, int lz) {
		return VadiMaskesi.uzaklik(yer.tanim(), lx, lz);
	}

	/** Sütunun türü: alan (maske), yamaç (en geniş hâliyle; köprü haritasında yok) ya da dokunulmaz. */
	static byte tip(VadiYerlesimi yer, int lx, int lz) {
		if (yer.maskedeYerel(lx, lz)) return ALAN;
		if (yer.kopru()) return YOK;
		return uzaklik(yer, lx, lz) <= genislik(yer, lx, lz) ? YAMAC : YOK;
	}

	/**
	 * Köprü ayağı sütunu mu: paketteki yapı çerçevenin {@code ayak} hizasına ({@code harita.json → cerceve.ayak}; ayakların
	 * paketteki dibi) {@link #AYAK_DESENI} blok içinde iniyor. Tanımda ayak yoksa hiçbir sütun.
	 */
	public static boolean ayakSutunu(VadiYerlesimi yer, int lx, int lz) {
		int a = yer.tanim().ayak();
		if (a < 0) return false;
		for (int y = a; y < a + AYAK_DESENI; y++) if (!VadiPaketi.blok(lx, y, lz).isAir()) return true;
		return false;
	}

	/** Ayağın yerel y'deki bloğu: paketteki ayak, onun dibinin altında son {@link #AYAK_DESENI} bloğun tekrarı. */
	public static BlockState ayakBlogu(VadiYerlesimi yer, int lx, int yl, int lz) {
		int a = yer.tanim().ayak();
		int y = yl >= a ? yl : a + Math.floorMod(yl - a, AYAK_DESENI);
		return VadiPaketi.dunyaya(VadiPaketi.blok(lx, y, lz));
	}

	/**
	 * Yamacın başladığı yükseklik (yerel): en yakın maske sütununun zemini, oyun alanının zemin hizasına sıkıştırılmış
	 * ({@code YEREL_ZEMIN - 1 … YEREL_ZEMIN + 2}). Haritanın kenarında boşluk tabanı (y 1) ya da yüksek kaya olabilir; yamaç
	 * onlardan değil oyun alanının hizasından başlar (eskiden kenarda 8-12 blokluk taş hendek açılıyordu).
	 */
	public static int kenarYuksekligi(int lx, int lz) {
		return kenarYuksekligi(new VadiYerlesimi(VadiYerlesimi.AYRI_BOYUT.dunya(), 0, 0, 0), lx, lz);
	}

	/** {@link #kenarYuksekligi(int, int)}, yerleşimin haritasıyla. */
	public static int kenarYuksekligi(VadiYerlesimi yer, int lx, int lz) {
		int[] e = VadiMaskesi.enYakin(yer.tanim(), lx, lz);
		int zemin = yer.zemin();
		int z = e == null ? zemin : VadiPaketi.zeminY(e[0], e[1]);
		return Math.clamp(z, zemin - 1, zemin + 2);
	}

	/**
	 * Yamacın bu sütundaki genişliği: yükseklik farkıyla daralır (fark × 1.5 + 2, en az 3), en çok {@link #genislik}. Fark
	 * yoksa yamaç da yok: arazi olduğu gibi kalır.
	 */
	public static double yamacGenisligi(VadiYerlesimi yer, int lx, int lz, int fark) {
		return Math.min(genislik(yer, lx, lz), Math.max(3, Math.abs(fark) * 1.5 + 2));
	}

	private static void planla(Is j, ParcaIsi pi, LevelChunk ch) throws IOException {
		ServerLevel level = j.level;
		VadiYerlesimi yer = j.yer;
		int kx = yer.kx(), ky = yer.ky(), kz = yer.kz();
		int minY = level.getMinY(), maxY = level.getMaxY();
		int paketUst = ky + yer.yerelAlan().maxY(), taban = yer.yerelAlan().minY();
		boolean kopru = yer.kopru();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int i = 0; i < 256; i++) {
			int wx = (pi.cx << 4) + (i & 15), wz = (pi.cz << 4) + (i >> 4);
			int lx = wx - kx, lz = wz - kz;
			byte t = tip(yer, lx, lz);
			pi.tip[i] = t;
			pi.halka[i] = VadiSiniri.bariyerSutunu(yer.tanim(), lx, lz); // doğal giriş sütunlarına bariyer konmaz
			pi.alt[i] = 1;
			pi.ust[i] = 0;
			if (t == YOK) continue;
			int tepe = ch.getHeight(Heightmap.Types.WORLD_SURFACE, wx & 15, wz & 15); // en üst dolu blok (yoksa minY-1)
			if (t == ALAN && kopru) {
				// Köprü: yapının dibinden yazılır (boş sütunda oyun zemininin üstü temizlenir), altı arazi; ayak zemine uzar
				boolean ayak = ayakSutunu(yer, lx, lz);
				int dip = ayak ? taban : VadiPaketi.yapiDibi(lx, lz, taban);
				if (dip < 0) dip = yer.zemin() + 1;
				int alt = ky + dip;
				if (ayak) {
					int y = ky + taban - 1, sinir = Math.max(minY, ky + taban - AYAK_SINIRI);
					while (y >= sinir && !zeminMi(ch.getBlockState(p.set(wx, y, wz)))) y--;
					alt = y + 1;
				}
				pi.hedef[i] = ky + dip; // paketin yazıldığı ilk y (altı ayak)
				pi.alt[i] = alt;
				pi.ust[i] = Math.max(paketUst, tepe);
				continue;
			}
			if (t == ALAN) {
				// Altındaki boşluk: üst DOLGU_KABUK blokta her boşluk (ince tavanlı mağara da), altında yukarıdan inen boşluk dizisi
				int sinir = Math.max(minY, ky - DOLGU_SINIRI), en = ky;
				for (int y = ky - 1; y >= sinir; y--) {
					boolean doldur = altiDoldur(ch.getBlockState(p.set(wx, y, wz)));
					if (doldur) en = y;
					else if (y < ky - DOLGU_KABUK) break;
				}
				pi.alt[i] = en;
				pi.ust[i] = Math.max(paketUst, tepe);
				continue;
			}
			// Yamaç: arazinin zemini (ağaç ve sıvı hariç) ve üstündeki sıvının yüzeyi
			int zemin = minY, sivi = Integer.MIN_VALUE;
			for (int y = tepe; y >= minY; y--) {
				BlockState s = ch.getBlockState(p.set(wx, y, wz));
				if (sivi == Integer.MIN_VALUE && !s.getFluidState().isEmpty()) sivi = y;
				if (zeminMi(s)) {
					zemin = y;
					break;
				}
			}
			int kenar = ky + kenarYuksekligi(yer, lx, lz);
			boolean siviVar = sivi > zemin;
			double w = siviVar ? genislik(yer, lx, lz) : yamacGenisligi(yer, lx, lz, zemin - kenar);
			double d = uzaklik(yer, lx, lz);
			if (d > w) { // yamacın dışında: dokunulmaz
				pi.tip[i] = YOK;
				continue;
			}
			double tt = Math.min(1, d / w);
			double s = tt * tt * (3 - 2 * tt);
			int hedef = (int) Math.round(kenar + (zemin - kenar) * s);
			if (siviVar && tt >= 0.7) hedef = Math.max(hedef, sivi); // dış şerit sıvıya set olur
			hedef = Math.clamp(hedef, minY + 1, maxY - 1);
			if (hedef == zemin && !siviVar) { // arazi zaten bu hizada: hiç dokunma (ağaç, bitki yerinde)
				pi.tip[i] = YOK;
				continue;
			}
			int altSinir = Math.max(minY, Math.min(hedef, zemin) - 8);
			int en = hedef;
			for (int y = hedef - 1; y >= altSinir; y--) {
				if (y > zemin || bos(ch.getBlockState(p.set(wx, y, wz)))) en = y;
				else break;
			}
			pi.alt[i] = en;
			// Kazıda üstü (ağaç, tepe) tavana kadar boşalır; dolguda dolgunun kendisi ve üstündeki sıvı (ağaç yerinde kalır)
			pi.ust[i] = hedef < zemin ? Math.max(tepe, hedef) : siviVar ? Math.max(hedef, sivi) : hedef;
			pi.hedef[i] = hedef;
			pi.zemin[i] = zemin;
			BlockState zb = ch.getBlockState(p.set(wx, zemin, wz));
			pi.ustMalzeme[i] = yuzey(zb);
			pi.altMalzeme[i] = altKatman(pi.ustMalzeme[i]);
		}
		// Sınır halkası: yedeğin aralığı halkanın aralığını da kapsar (kaldırınca bariyerler gider)
		int[] ha = VadiSiniri.aralik(level, yer);
		for (int i = 0; i < 256; i++) {
			pi.yamacAlt[i] = pi.alt[i];
			pi.yamacUst[i] = pi.ust[i];
			if (!pi.halka[i]) continue;
			if (pi.alt[i] > pi.ust[i]) {
				pi.alt[i] = ha[0];
				pi.ust[i] = ha[1];
			} else {
				pi.alt[i] = Math.min(pi.alt[i], ha[0]);
				pi.ust[i] = Math.max(pi.ust[i], ha[1]);
			}
		}
		// Yedek: bloklar şimdi okunur, dosya arka planda yazılır; parça yazma bitmeden değişmez (adim bekler)
		CompoundTag yedek = Yedek.etiket(level, ch, pi.alt, pi.ust);
		// Değişecek sütunlardaki varlıklar (oyuncular kenara taşındı): taşınır / yedeğe / silinir (AlanVarliklari)
		net.minecraft.nbt.ListTag dunyaVarliklari = new net.minecraft.nbt.ListTag();
		AABB kutu = new AABB(pi.cx << 4, minY, pi.cz << 4, (pi.cx << 4) + 16, maxY + 1, (pi.cz << 4) + 16);
		for (Entity e : level.getEntities((Entity) null, kutu, e -> !(e instanceof Player))) {
			int i = ((e.getBlockZ() & 15) << 4) | (e.getBlockX() & 15);
			if (pi.alt[i] > pi.ust[i]) continue; // sütun değişmiyor
			int y = e.getBlockY();
			if (y < pi.alt[i] || pi.tip[i] != ALAN && y > pi.ust[i]) continue; // değişen aralığın dışında (alanın üstü de temizlenir)
			varlikIsle(j, e, dunyaVarliklari, pi.silinecek);
		}
		if (!dunyaVarliklari.isEmpty()) yedek.put(Yedek.DUNYA_VARLIKLARI, dunyaVarliklari);
		Path klasor = j.klasor;
		pi.yazma = CompletableFuture.supplyAsync(() -> {
			try {
				return Yedek.yaz(klasor, yedek);
			} catch (IOException e) {
				throw new java.util.concurrent.CompletionException(e);
			}
		}, net.minecraft.util.Util.ioPool());
	}

	/**
	 * Bir varlığın işi ({@link AlanVarliklari#islem}): sil, taşıma kuyruğuna al (hedef parçasının bileti hemen istenir) ya da
	 * yedek listesine yaz ({@code silinecek}: yedek diske inince silinir).
	 */
	private static void varlikIsle(Is j, Entity e, net.minecraft.nbt.ListTag yedekListe, List<Entity> silinecek) {
		if (e.isRemoved()) return;
		switch (AlanVarliklari.islem(e)) {
			case DOKUNMA -> {}
			case SIL -> {
				e.ejectPassengers();
				e.discard();
				j.silinen++;
			}
			case TASI -> {
				AlanVarliklari.Tasinan t = new AlanVarliklari.Tasinan(e);
				j.tasinacak.add(t);
				int[] h = t.ilkHedef(j.level, j.yer);
				biletIste(j, h[0] >> 4, h[1] >> 4);
			}
			case YEDEKLE -> {
				CompoundTag t = AlanVarliklari.kaydet(e);
				if (t != null) {
					yedekListe.add(t);
					silinecek.add(e);
					j.yedeklenen++;
				} else {
					e.discard();
					j.silinen++;
				}
			}
		}
	}

	/** Taşıma hedefinin parçası için bilet (iş bitince bırakılır). */
	private static void biletIste(Is j, int cx, int cz) {
		if (j.ekBilet.add(ChunkPos.pack(cx, cz))) j.level.getChunkSource().addTicketWithRadius(VARLIK_BILETI, new ChunkPos(cx, cz), AlanVarliklari.BILET_YARICAPI);
	}

	/**
	 * Taşıma kuyruğunu bütçe içinde işler: hedef parçası yüklü değilse beklenir (en çok 30 sn), güvenli yer yoksa hedef
	 * dışarı kaydırılır, son denemede yüzeyin en üstüne konur. @return kuyruk bitti mi
	 */
	private static boolean tasimaIsle(Is j, long t0) throws IOException {
		while (!j.tasinacak.isEmpty()) {
			if (sureDoldu(t0)) return false;
			AlanVarliklari.Tasinan t = j.tasinacak.peek();
			switch (AlanVarliklari.dene(j.level, j.yer, t, (cx, cz) -> biletIste(j, cx, cz))) {
				case BEKLE -> {
					if (t.bekleme > 20 * 30) throw new IOException("taşıma hedefinin parçası yüklenemedi (" + t.e.getType() + ")");
					return false;
				}
				case TASINDI -> {
					j.tasinan++;
					j.tasinacak.poll();
				}
				case GITTI -> j.tasinacak.poll();
			}
		}
		return true;
	}

	/**
	 * Bitişte geç yüklenen varlıklar (maskede kalan): aynı kural; yedeğe alınanlar parçanın yedek dosyasına eklenir
	 * ({@link Yedek#varlikEkle}, seyrek). Yamaçtakiler planlamada ele alındı; dokunulmayan arazidekiler kalır.
	 */
	private static void sonTara(Is j) throws IOException {
		ServerLevel level = j.level;
		BoundingBox a = j.yer.alan().inflatedBy(YAMAC_EN_COK, 0, YAMAC_EN_COK);
		AABB kutu = new AABB(a.minX(), level.getMinY(), a.minZ(), a.maxX() + 1, level.getMaxY() + 1, a.maxZ() + 1);
		Map<Long, net.minecraft.nbt.ListTag> yedek = new HashMap<>();
		Map<Long, List<Entity>> silinecek = new HashMap<>();
		for (Entity e : level.getEntities((Entity) null, kutu, e -> !(e instanceof Player))) {
			if (tip(j.yer, e.getBlockX() - j.yer.kx(), e.getBlockZ() - j.yer.kz()) != ALAN) continue;
			long k = ChunkPos.pack(e.getBlockX() >> 4, e.getBlockZ() >> 4);
			varlikIsle(j, e, yedek.computeIfAbsent(k, x -> new net.minecraft.nbt.ListTag()), silinecek.computeIfAbsent(k, x -> new ArrayList<>()));
		}
		for (var g : yedek.entrySet()) {
			if (g.getValue().isEmpty()) continue;
			List<CompoundTag> l = new ArrayList<>();
			for (var v : g.getValue()) if (v instanceof CompoundTag c) l.add(c);
			Yedek.varlikEkle(j.klasor, ChunkPos.getX(g.getKey()), ChunkPos.getZ(g.getKey()), l);
			for (Entity e : silinecek.get(g.getKey())) e.discard();
		}
	}

	/** Yamacın yüzey bloğu: arazinin zemini doğal toprak/kum/taşsa o, değilse çimen. */
	private static BlockState yuzey(BlockState zemin) {
		if (zemin.is(Blocks.DIRT) || zemin.is(Blocks.FARMLAND) || zemin.is(Blocks.DIRT_PATH)) return Blocks.GRASS_BLOCK.defaultBlockState();
		if (zemin.is(Blocks.GRASS_BLOCK) || zemin.is(Blocks.PODZOL) || zemin.is(Blocks.MYCELIUM) || zemin.is(Blocks.COARSE_DIRT)
				|| zemin.is(Blocks.MOSS_BLOCK) || zemin.is(Blocks.SAND) || zemin.is(Blocks.RED_SAND) || zemin.is(Blocks.GRAVEL)
				|| zemin.is(Blocks.SNOW_BLOCK) || zemin.is(Blocks.MUD) || zemin.is(Blocks.CLAY) || zemin.is(BlockTags.BASE_STONE_OVERWORLD)
				|| zemin.is(BlockTags.TERRACOTTA)) return zemin.getBlock().defaultBlockState();
		return Blocks.GRASS_BLOCK.defaultBlockState();
	}

	/** Yüzeyin altındaki 3 blok. */
	private static BlockState altKatman(BlockState yuzey) {
		if (yuzey.is(Blocks.SAND)) return Blocks.SANDSTONE.defaultBlockState();
		if (yuzey.is(Blocks.RED_SAND)) return Blocks.RED_SANDSTONE.defaultBlockState();
		if (yuzey.is(BlockTags.BASE_STONE_OVERWORLD) || yuzey.is(BlockTags.TERRACOTTA) || yuzey.is(Blocks.GRAVEL) || yuzey.is(Blocks.CLAY)) return yuzey;
		return Blocks.DIRT.defaultBlockState();
	}

	private static void koy(Is j, LevelChunk ch, BlockPos.MutableBlockPos p, BlockState s) {
		if (ch.getBlockState(p) == s) return;
		j.level.setBlock(p, s, BAYRAK);
		j.blok++;
	}

	private static void sutunKur(Is j, ParcaIsi pi, LevelChunk ch, int i) {
		zeminKur(j, pi, ch, i);
		if (pi.halka[i]) j.blok += VadiSiniri.sutunDoldur(j.level, ch, (pi.cx << 4) + (i & 15), (pi.cz << 4) + (i >> 4), j.yer);
	}

	/** Sütunun alanı ya da yamacı (halka ondan sonra). */
	private static void zeminKur(Is j, ParcaIsi pi, LevelChunk ch, int i) {
		byte t = pi.tip[i];
		if (t == YOK) return;
		int wx = (pi.cx << 4) + (i & 15), wz = (pi.cz << 4) + (i >> 4);
		int kx = j.yer.kx(), ky = j.yer.ky(), kz = j.yer.kz();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		BlockState hava = Blocks.AIR.defaultBlockState(), tas = Blocks.STONE.defaultBlockState();
		if (t == ALAN) {
			int lx = wx - kx, lz = wz - kz;
			int bas = ky + j.yer.yerelAlan().minY();
			if (j.yer.kopru()) {
				bas = pi.hedef[i];
				for (int y = pi.alt[i]; y < bas; y++) { // ayak (paketteki havası yazılmaz: arazi/ağaç yerinde)
					BlockState s = ayakBlogu(j.yer, lx, y - ky, lz);
					if (!s.isAir()) koy(j, ch, p.set(wx, y, wz), s);
				}
			} else {
				for (int y = pi.alt[i]; y < bas; y++) {
					if (altiDoldur(ch.getBlockState(p.set(wx, y, wz)))) koy(j, ch, p, tas); // arazinin kendi taşı/cevheri kalır
				}
			}
			int paketUst = ky + j.yer.yerelAlan().maxY();
			int budama = VadiPaketi.budamaZemini(lx, lz);
			for (int y = bas; y <= paketUst; y++) {
				BlockState paketteki = VadiPaketi.blok(lx, y - ky, lz);
				BlockState s = VadiPaketi.yerlesimBlogu(lx, y - ky, lz, budama);
				koy(j, ch, p.set(wx, y, wz), s);
				CompoundTag v = s == paketteki ? VadiPaketi.varlik(lx, y - ky, lz) : null;
				if (v != null) {
					CompoundTag kopya = v.copy();
					kopya.putInt("x", wx);
					kopya.putInt("y", y);
					kopya.putInt("z", wz);
					BlockEntity be = BlockEntity.loadStatic(p.immutable(), s, kopya, j.level.registryAccess());
					if (be != null) j.level.setBlockEntity(be);
				}
			}
			for (int y = paketUst + 1; y <= pi.ust[i]; y++) {
				if (!ch.getBlockState(p.set(wx, y, wz)).isAir()) koy(j, ch, p, hava);
			}
			return;
		}
		int hedef = pi.hedef[i], zemin = pi.zemin[i];
		for (int y = pi.yamacAlt[i]; y <= pi.yamacUst[i]; y++) {
			p.set(wx, y, wz);
			if (y > hedef) { // kazıda üstü boşalır; dolguda yalnız sıvı (iç şerit kuru), ağaç ve bitki yerinde kalır
				BlockState st = ch.getBlockState(p);
				if (!st.isAir() && (hedef < zemin || !st.getFluidState().isEmpty())) koy(j, ch, p, hava);
				continue;
			}
			if (y < hedef && y <= zemin && !bos(ch.getBlockState(p))) continue; // arazinin kendi zemini kalır
			BlockState s = y == hedef ? pi.ustMalzeme[i] : hedef - y <= 3 ? pi.altMalzeme[i] : tas;
			koy(j, ch, p, s);
		}
	}

	// --- Kaldırma --------------------------------------------------------------------------------------------------------

	private static void yedekOku(Is j, ParcaIsi pi) throws IOException {
		CompletableFuture<Yedek.Parca> o = j.okuma.remove(ChunkPos.pack(pi.cx, pi.cz));
		Path f = Yedek.dosya(j.klasor, pi.cx, pi.cz);
		try {
			pi.yedek = o != null ? o.join() : Yedek.oku(j.level, f);
		} catch (IOException | RuntimeException e) { // RuntimeException: CompletionException (arka planda okuma) dahil
			// Bozuk dosya (F15): iş durmaz; parça atlanır, dosya ayrı klasörde saklanır (kaldırma bitince yedek klasörü silinir)
			Throwable neden = e instanceof java.util.concurrent.CompletionException && e.getCause() != null ? e.getCause() : e;
			Sampiyonlar.LOGGER.error("Insaci: yedek okunamadı, parça {} {} atlanıyor", pi.cx, pi.cz, neden);
			j.atlanan++;
			pi.yedek = null;
			try {
				Path hedef = j.klasor.resolveSibling(OKUNAMAYAN);
				java.nio.file.Files.createDirectories(hedef);
				java.nio.file.Files.copy(f, hedef.resolve(f.getFileName()), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException | RuntimeException k) {
				Sampiyonlar.LOGGER.error("Insaci: okunamayan yedek saklanamadı", k);
			}
			return;
		}
		j.yedekBayt += pi.yedek.bayt();
		int k = 0;
		for (int i = 0; i < 256; i++) {
			pi.baslangic[i] = k;
			if (pi.yedek.alt()[i] <= pi.yedek.ust()[i]) k += pi.yedek.ust()[i] - pi.yedek.alt()[i] + 1;
		}
	}

	private static void sutunGeriYaz(Is j, ParcaIsi pi, LevelChunk ch, int i) {
		Yedek.Parca y = pi.yedek;
		int alt = y.alt()[i], ust = y.ust()[i];
		if (alt > ust) return;
		int wx = (pi.cx << 4) + (i & 15), wz = (pi.cz << 4) + (i >> 4);
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int k = pi.baslangic[i];
		for (int yy = alt; yy <= ust; yy++) koy(j, ch, p.set(wx, yy, wz), y.palet()[y.bloklar()[k++]]);
	}

	/** Halka sütununda yedeğin dışında kalan bariyerler (yedeksiz eklenmiş halka: eski yerleşime maç başı onarımı koydu). */
	private static void halkaTemizle(Is j, ParcaIsi pi, LevelChunk ch, int i) {
		int wx = (pi.cx << 4) + (i & 15), wz = (pi.cz << 4) + (i >> 4);
		if (!VadiMaskesi.halkada(j.yer.tanim(), wx - j.yer.kx(), wz - j.yer.kz())) return;
		j.blok += VadiSiniri.sutunTemizle(j.level, ch, wx, wz, j.yer, pi.yedek.alt()[i], pi.yedek.ust()[i]);
	}

	private static void varliklariGeriYaz(Is j, ParcaIsi pi) {
		for (CompoundTag v : pi.yedek.varliklar()) {
			BlockPos pos = new BlockPos(v.getIntOr("x", 0), v.getIntOr("y", 0), v.getIntOr("z", 0));
			BlockEntity be = BlockEntity.loadStatic(pos, j.level.getBlockState(pos), v.copy(), j.level.registryAccess());
			if (be != null) j.level.setBlockEntity(be);
		}
		// Yedeğe alınan dünya varlıkları (çerçeve, tablo, zırh askısı, araç...): bloklarından sonra eski yerlerine
		for (CompoundTag v : pi.yedek.dunyaVarliklari()) {
			Entity e = AlanVarliklari.geriKoy(j.level, v);
			if (e != null) {
				j.yedeklenen++;
				j.geriKonan.add(e);
			}
		}
	}

	// --- Bitiş ------------------------------------------------------------------------------------------------------------

	private static void son(Is j, long t0) {
		ServerLevel level = j.level;
		sonGeriKonan = List.copyOf(j.geriKonan);
		for (Entity e : j.geriKonan) if (e.isRemoved()) Sampiyonlar.LOGGER.warn("Insaci: geri konan {} bitişte yok ({})", e.getType(), e.getRemovalReason());
		birak(j);
		if (is == j) is = null;
		j.bar.removeAllPlayers();
		HaritaOnarim.yerlesimDegisti();
		if (j.tur == Tur.KUR) {
			Yerlesim.kurmaBitti(level.getServer(), j.yer, j.yedekBayt);
		} else {
			Yerlesim.kaldirmaBitti(level.getServer());
		}
		olc(j, System.nanoTime() - t0); // bitiş tick'i de bütçeye sayılır
		j.olculdu = true;
		long sureMs = System.currentTimeMillis() - j.baslangic;
		Olcum o = new Olcum(j.tur, j.parcalar.size(), j.blok, sureMs, j.islemNs / 1_000_000, j.enUzunNs / 1e6, j.tick + 1, j.yedekBayt, j.uzunTick);
		sonOlcum = o;
		sonVarliklar = new int[] {j.tasinan, j.yedeklenen, j.silinen, j.atlanan};
		Sampiyonlar.LOGGER.info("Insaci: {} bitti: {} parça, {} blok, {} ms (işlem {} ms, en uzun tick {} ms: {}, {} tick, {} uzun), yedek {} bayt;"
				+ " varlık: {} taşındı, {} yedek, {} silindi; {} yedek okunamadı",
				o.tur(), o.parca(), o.blok(), o.sureMs(), o.islemMs(), String.format(Locale.ROOT, "%.1f", o.enUzunTickMs()), j.enUzunYer, o.tick(),
				o.uzunTick(), o.yedekBayt(), j.tasinan, j.yedeklenen, j.silinen, j.atlanan);
		String sn = String.valueOf(sureMs / 1000);
		if (j.tur == Tur.KUR) {
			j.kaynak.sendSuccess(() -> Component.translatable("sampiyonlar.yerlesim.kuruldu", o.parca(), o.blok(), sn, Yerlesim.boyutYazi(o.yedekBayt()))
					.append(" ").append(Component.translatable("sampiyonlar.yerlesim.varliklar", j.tasinan, j.yedeklenen, j.silinen)), true);
		} else {
			j.kaynak.sendSuccess(() -> Component.translatable("sampiyonlar.yerlesim.kaldirildi", o.parca(), o.blok(), sn)
					.append(" ").append(Component.translatable("sampiyonlar.yerlesim.geri_konan", j.yedeklenen)), true);
			if (j.atlanan > 0) j.kaynak.sendFailure(Component.translatable("sampiyonlar.yerlesim.okunamayan", j.atlanan,
					j.klasor.resolveSibling(OKUNAMAYAN).toString()));
		}
	}

	/** Biletleri bırakır. */
	private static void birak(Is j) {
		for (ChunkPos p : j.parcalar.subList(0, j.istenen)) j.level.getChunkSource().removeTicketWithRadius(BILET, p, 0);
		for (long k : j.ekBilet) j.level.getChunkSource().removeTicketWithRadius(VARLIK_BILETI, new ChunkPos(ChunkPos.getX(k), ChunkPos.getZ(k)), AlanVarliklari.BILET_YARICAPI);
		j.ekBilet.clear();
		j.okuma.clear();
	}

	// --- Oyuncular ---------------------------------------------------------------------------------------------------------

	private static void oyunculariTasi(Is j) {
		for (ServerPlayer p : List.copyOf(j.level.players())) {
			if (!p.isSpectator()) kenaraTasi(j.level, j.yer, p);
		}
	}

	/**
	 * Oyuncu maskenin ya da yamacının yakınındaysa ({@link #YAMAC_EN_COK} + 4) kutunun en yakın kenarının dışına taşır
	 * (dışarıdaki arazi değişmez; maskeden uzak köşedeki oyuncu yerinde kalır). @return taşındı mı
	 */
	public static boolean kenaraTasi(ServerLevel level, VadiYerlesimi yer, ServerPlayer p) {
		BoundingBox a = yer.alan();
		int pay = YAMAC_EN_COK + 4;
		double x0 = a.minX() - pay, x1 = a.maxX() + 1 + pay, z0 = a.minZ() - pay, z1 = a.maxZ() + 1 + pay;
		double x = p.getX(), z = p.getZ();
		if (x < x0 || x > x1 || z < z0 || z > z1) return false;
		if (uzaklik(yer, net.minecraft.util.Mth.floor(x) - yer.kx(), net.minecraft.util.Mth.floor(z) - yer.kz()) > pay) return false;
		double sol = x - x0, sag = x1 - x, on = z - z0, arka = z1 - z;
		double m = Math.min(Math.min(sol, sag), Math.min(on, arka));
		if (m == sol) x = x0 - 2;
		else if (m == sag) x = x1 + 2;
		else if (m == on) z = z0 - 2;
		else z = z1 + 2;
		int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
		level.getChunk(bx >> 4, bz >> 4);
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
		p.teleportTo(level, x, y, z, Set.of(), p.getYRot(), p.getXRot(), true);
		p.sendSystemMessage(Component.translatable("sampiyonlar.yerlesim.kenara"));
		return true;
	}

	static {
		MacDurumu.sunucuDurunca("Insaci", () -> {
			Is j = is;
			is = null;
			if (j != null) {
				j.bar.removeAllPlayers();
				// Yarıda kalan iş (F15): kayıt "insa"/"kaldirma" durumunda kalır, açılışta Yerlesim bildirir
				Sampiyonlar.LOGGER.warn("Insaci: {} sunucu kapanırken yarıda kaldı ({}/{} parça); açılışta /vadi yerlesim kaldir ile geri alınabilir",
						j.tur, j.sira, j.parcalar.size());
			}
		});
	}
}

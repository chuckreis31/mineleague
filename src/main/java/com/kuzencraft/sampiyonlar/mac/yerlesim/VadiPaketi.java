package com.kuzencraft.sampiyonlar.mac.yerlesim;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.HaritaOnarim;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;

/**
 * Harita paketinin ({@link VadiHaritasi}, {@code sr.bin}) okunmuş hâli, <b>yerel</b> koordinatta (Ar-Ge 13 §2 "Okuma"). Paketteki
 * parçalar (1.16.1 NBT) arka planda oyunun DataFixer'ıyla güncel sürüme çevrilir, bölüm paletleri ve blok varlıkları bellekte
 * kalır (bir kez; ~730 parça × 2 bölüm). Hem {@link HaritaOnarim} (referans) hem inşacı ({@link Insaci}) buradan okur.
 * <p>
 * Çeviri bağlamı hep Vadi boyutunun kimliğiyle yapılır: ana dünyaya özgü 1.18 yükseklik genişletmesi (y &lt; 0'a ek bölümler,
 * "below_zero_retrogen") pakete uygulanmasın, bölümler yerel y 0…31'de kalsın. Bölüm dizini = yerel bölüm y'si (Vadi boyutunun
 * {@code min_y} 0'ı ile aynı).
 * <p>
 * Gerçek dünyaya yerleştirmede bazı bloklar değişir ({@link #dunyaya}): anakaya taşa (dünyanın ortasında kırılmaz katman
 * kalmasın), komut blokları toprağa (paketteki iki komut bloğu çalı görünmezliği içindi; mod kendi çalı sistemini kullanır).
 */
public final class VadiPaketi {
	/** Bir paket parçası: bölümler (dizin = yerel bölüm y'si; null = hava) ve blok varlıkları (yerel BlockPos.asLong). */
	public record Parca(LevelChunkSection[] bolumler, Map<Long, CompoundTag> varliklar) {}

	/** Yerel yükseklik: Vadi boyutuyla aynı (min_y 0, 256 blok). */
	public static final LevelHeightAccessor YUKSEKLIK = LevelHeightAccessor.create(0, 256);

	private static final Map<Long, Parca> PARCALAR = new ConcurrentHashMap<>();
	private static CompletableFuture<Void> hazirlik;
	/** {@link #unut} her çağrıda artar: yarıda kalan eski hazırlık yeni haritanın parçalarına karışmasın. */
	private static volatile int nesil;
	/** Paketin parça sınırları (yerel parça koordinatı). */
	private static volatile int cx0, cz0, cx1, cz1;

	private VadiPaketi() {}

	/** Paketi arka planda çevirir (bir kez; sunucu durunca unutulur). Vadi boyutu yoksa nexus engelleri eklenmez. */
	public static synchronized CompletableFuture<Void> hazirla(MinecraftServer server) {
		if (hazirlik != null) return hazirlik;
		ServerLevel vadi = VadiBoyutu.seviye(server);
		ServerLevel herhangi = vadi != null ? vadi : server.overworld();
		ChunkMap depo = herhangi.getChunkSource().chunkMap;
		Optional<net.minecraft.resources.Identifier> uretec = vadi != null ? vadi.getChunkSource().getGenerator().getTypeNameForDataFixer() : Optional.empty();
		CompoundTag baglam = ChunkMap.getChunkDataFixContextTag(VadiBoyutu.ANAHTAR, uretec);
		int surum = SharedConstants.getCurrentVersion().dataVersion().version();
		var fabrika = herhangi.palettedContainerFactory();
		int benim = nesil;
		hazirlik = CompletableFuture.runAsync(() -> {
			long t0 = System.currentTimeMillis();
			List<VadiHaritasi.Parca> parcalar;
			try {
				parcalar = VadiHaritasi.oku();
			} catch (java.io.IOException e) {
				throw new CompletionException(e);
			}
			int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
			int hatali = 0;
			for (VadiHaritasi.Parca p : parcalar) {
				if (nesil != benim) throw new CompletionException(new java.io.IOException("harita değişti"));
				try {
					CompoundTag t = depo.upgradeChunkTag(VadiHaritasi.nbt(p), -1, baglam.copy(), surum);
					// Gerçek bir Level ver (Vadi boyutu, yüksekliği YUKSEKLIK ile aynı: 0…256): bazı modlar parse'a mixin'le girip
					// argümanı Level sanıyor (Tectonic: LevelHeightAccessor$1 → Level ClassCastException; KuzenCraft denemesi, 20 Kasım 2026)
					SerializableChunkData veri = SerializableChunkData.parse(vadi != null ? vadi : YUKSEKLIK, fabrika, t);
					if (veri == null) continue;
					LevelChunkSection[] bolumler = new LevelChunkSection[YUKSEKLIK.getSectionsCount()];
					for (SerializableChunkData.SectionData b : veri.sectionData()) {
						int i = YUKSEKLIK.getSectionIndexFromSectionY(b.y());
						if (i >= 0 && i < bolumler.length && b.chunkSection() != null && !b.chunkSection().hasOnlyAir()) bolumler[i] = b.chunkSection();
					}
					if (vadi != null) HaritaOnarim.nexusEngeliUygula(vadi, p.cx(), p.cz(), bolumler); // nexus bariyerleri paketin parçası
					Map<Long, CompoundTag> varliklar = new HashMap<>();
					for (CompoundTag v : veri.blockEntities()) varliklar.put(BlockPos.asLong(v.getIntOr("x", 0), v.getIntOr("y", 0), v.getIntOr("z", 0)), v);
					PARCALAR.put(ChunkPos.pack(p.cx(), p.cz()), new Parca(bolumler, varliklar));
				} catch (Exception e) {
					hatali++;
					if (hatali <= 3) Sampiyonlar.LOGGER.error("VadiPaketi: parça {},{} çevrilemedi", p.cx(), p.cz(), e);
				}
				x0 = Math.min(x0, p.cx());
				z0 = Math.min(z0, p.cz());
				x1 = Math.max(x1, p.cx());
				z1 = Math.max(z1, p.cz());
			}
			if (hatali > 0 || PARCALAR.isEmpty()) {
				// Eksik paketle inşa etmek alanı temizleyip Vadi'nin yerine boşluk bırakırdı (KuzenCraft denemesi, 20 Kasım 2026):
				// paket "hazır" sayılmaz, inşacı hiçbir bloğa dokunmadan durur.
				PARCALAR.clear();
				throw new CompletionException(new java.io.IOException(hatali + "/" + parcalar.size() + " parça çevrilemedi"));
			}
			cx0 = x0;
			cz0 = z0;
			cx1 = x1;
			cz1 = z1;
			int yama = yamaUygula(fabrika);
			VadiMaskesi.hazirla();
			Sampiyonlar.LOGGER.info("VadiPaketi: {} parça hazır, yama {} blok ({} ms)", PARCALAR.size(), yama, System.currentTimeMillis() - t0);
		}, Util.backgroundExecutor());
		hazirlik.exceptionally(e -> {
			Sampiyonlar.LOGGER.error("VadiPaketi: paket hazırlanamadı", e);
			return null;
		});
		return hazirlik;
	}

	/** Paket hazır mı (hata vermeden bitti mi)? */
	public static boolean hazir() {
		CompletableFuture<Void> h = hazirlik;
		return h != null && h.isDone() && !h.isCompletedExceptionally();
	}

	/** Bütün parçalar (yerel parça anahtarı → parça). Hazır değilse boş. */
	public static Map<Long, Parca> parcalar() {
		return PARCALAR;
	}

	public static Parca parca(int cx, int cz) {
		return PARCALAR.get(ChunkPos.pack(cx, cz));
	}

	/** Paketin parça sınırları {x0, z0, x1, z1} (yerel parça koordinatı). */
	public static int[] sinirlar() {
		return new int[] {cx0, cz0, cx1, cz1};
	}

	/** Paketteki blok (yerel; paketin dışı ya da boş bölüm = hava), olduğu gibi. */
	public static BlockState blok(int x, int y, int z) {
		if (y < 0 || y >= YUKSEKLIK.getHeight()) return Blocks.AIR.defaultBlockState();
		Parca p = PARCALAR.get(ChunkPos.pack(x >> 4, z >> 4));
		if (p == null) return Blocks.AIR.defaultBlockState();
		LevelChunkSection b = p.bolumler()[y >> 4];
		return b == null ? Blocks.AIR.defaultBlockState() : b.getBlockState(x & 15, y & 15, z & 15);
	}

	/** Paketteki blok varlığı (yerel konum; yoksa null). Kopyası değil: değiştirme. */
	public static CompoundTag varlik(int x, int y, int z) {
		Parca p = PARCALAR.get(ChunkPos.pack(x >> 4, z >> 4));
		return p == null ? null : p.varliklar().get(BlockPos.asLong(x, y, z));
	}

	/** Gerçek dünyaya konacak hâli: anakaya → taş, komut/yapı blokları → toprak (bkz. sınıf açıklaması). */
	public static BlockState dunyaya(BlockState s) {
		if (s.is(Blocks.BEDROCK)) return Blocks.STONE.defaultBlockState();
		if (s.is(Blocks.COMMAND_BLOCK) || s.is(Blocks.CHAIN_COMMAND_BLOCK) || s.is(Blocks.REPEATING_COMMAND_BLOCK)
				|| s.is(Blocks.STRUCTURE_BLOCK) || s.is(Blocks.JIGSAW)) return Blocks.DIRT.defaultBlockState();
		return s;
	}

	/**
	 * Yerleşimde (gerçek dünya) bu yerel konuma konacak blok: {@link #dunyaya} + budama ({@link VadiMaskesi#budanir}: kütüğü
	 * maskenin dışında kalan ağacın maskeye taşan yaprağı/kütüğü havaya). {@code budamaZemini} = {@link #budamaZemini}.
	 */
	public static BlockState yerlesimBlogu(int x, int y, int z, int budamaZemini) {
		BlockState s = dunyaya(blok(x, y, z));
		if (y > budamaZemini && (s.is(net.minecraft.tags.BlockTags.LEAVES) || s.is(net.minecraft.tags.BlockTags.LOGS))) {
			return Blocks.AIR.defaultBlockState();
		}
		return s;
	}

	/** Sütun budanıyorsa zemini ({@link #zeminY}), budanmıyorsa {@link Integer#MAX_VALUE}. */
	public static int budamaZemini(int x, int z) {
		return VadiMaskesi.budanir(com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir(), x, z) ? zeminY(x, z) : Integer.MAX_VALUE;
	}

	// --- Harita yaması -------------------------------------------------------------------------------------------------

	/**
	 * Seçili haritanın yaması: SR'de {@code vadi_haritasi/yama.json} (küçük düzeltmeler; {@code araclar/vadi_maskesi.py} de okur).
	 * Tanımında yama yoksa olmayan dosya (yama boş).
	 */
	public static String yama() {
		var t = com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir();
		if (t.yamaYolu() != null) return t.yamaYolu();
		return t == com.kuzencraft.sampiyonlar.mac.HaritaTanimi.varsayilan() ? com.kuzencraft.sampiyonlar.mac.HaritaTanimi.KLASOR + "yama.json"
				: com.kuzencraft.sampiyonlar.mac.HaritaTanimi.KLASOR + "yama_" + t.kimlik() + ".json";
	}

	/** Bir taşıma: kutu (yerel, kapsayan), taşınan bloklar, öteleme, hedefte önce kaldırılanlar. */
	public record Tasima(String ad, net.minecraft.world.level.levelgen.structure.BoundingBox kutu, java.util.Set<net.minecraft.world.level.block.Block> bloklar,
			BlockPos oteleme, java.util.Set<net.minecraft.world.level.block.Block> hedefteKaldir) {
		/** Hedef kutu (kutu + öteleme). */
		public net.minecraft.world.level.levelgen.structure.BoundingBox hedef() {
			return kutu.moved(oteleme.getX(), oteleme.getY(), oteleme.getZ());
		}
	}

	private static volatile List<Tasima> tasimalar;

	/** Yamadaki taşımalar (bir kez okunur; dosya yoksa boş). */
	public static List<Tasima> tasimalar() {
		List<Tasima> l = tasimalar;
		if (l != null) return l;
		List<Tasima> y = new java.util.ArrayList<>();
		try (java.io.InputStream in = VadiPaketi.class.getResourceAsStream(yama())) {
			if (in != null) {
				var kok = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
				for (var e : kok.getAsJsonArray("tasimalar")) {
					var o = e.getAsJsonObject();
					var k = o.getAsJsonArray("kutu");
					var t = o.getAsJsonArray("oteleme");
					y.add(new Tasima(o.has("ad") ? o.get("ad").getAsString() : "",
							new net.minecraft.world.level.levelgen.structure.BoundingBox(k.get(0).getAsInt(), k.get(1).getAsInt(), k.get(2).getAsInt(),
									k.get(3).getAsInt(), k.get(4).getAsInt(), k.get(5).getAsInt()),
							bloklar(o.getAsJsonArray("bloklar")), new BlockPos(t.get(0).getAsInt(), t.get(1).getAsInt(), t.get(2).getAsInt()),
							bloklar(o.getAsJsonArray("hedefteKaldir"))));
				}
			}
		} catch (Exception e) {
			Sampiyonlar.LOGGER.error("VadiPaketi: harita yaması okunamadı", e);
		}
		tasimalar = List.copyOf(y);
		return tasimalar;
	}

	/**
	 * Bir dolgu: yerel {@code kutular} ({x0, z0, x1, z1}) sütunlarında {@code y0..y1} arasındaki havaya {@code blok} konur. Ejder
	 * çukurunun arkasındaki dekoratif uçurum (4-5 blok derin, tırmanılacak basamak yok; botlar düşüp yalnız geri çağırmayla
	 * çıkıyordu) görünmez bariyerle doldurulur (21 Kasım maçı, Ar-Ge 16 G1-2).
	 */
	public record Dolgu(String ad, net.minecraft.world.level.block.state.BlockState blok, int y0, int y1, List<int[]> kutular) {
		public net.minecraft.world.level.levelgen.structure.BoundingBox kapsayan() {
			int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
			for (int[] k : kutular) {
				x0 = Math.min(x0, k[0]);
				z0 = Math.min(z0, k[1]);
				x1 = Math.max(x1, k[2]);
				z1 = Math.max(z1, k[3]);
			}
			return new net.minecraft.world.level.levelgen.structure.BoundingBox(x0, y0, z0, x1, y1, z1);
		}
	}

	private static volatile List<Dolgu> dolgular;

	/** Yamadaki dolgular (bir kez okunur; dosya yoksa boş). */
	public static List<Dolgu> dolgular() {
		List<Dolgu> l = dolgular;
		if (l != null) return l;
		List<Dolgu> y = new java.util.ArrayList<>();
		try (java.io.InputStream in = VadiPaketi.class.getResourceAsStream(yama())) {
			if (in != null) {
				var kok = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
				if (kok.has("dolgular")) {
					for (var e : kok.getAsJsonArray("dolgular")) {
						var o = e.getAsJsonObject();
						var b = bloklar(arrayOf(o.get("blok").getAsString()));
						if (b.isEmpty()) continue;
						var yy = o.getAsJsonArray("y");
						List<int[]> k = new java.util.ArrayList<>();
						for (var ke : o.getAsJsonArray("kutular")) {
							var a = ke.getAsJsonArray();
							k.add(new int[] {a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(), a.get(3).getAsInt()});
						}
						y.add(new Dolgu(o.has("ad") ? o.get("ad").getAsString() : "", b.iterator().next().defaultBlockState(),
								yy.get(0).getAsInt(), yy.get(1).getAsInt(), List.copyOf(k)));
					}
				}
			}
		} catch (Exception e) {
			Sampiyonlar.LOGGER.error("VadiPaketi: harita yaması (dolgular) okunamadı", e);
		}
		dolgular = List.copyOf(y);
		return dolgular;
	}

	private static com.google.gson.JsonArray arrayOf(String s) {
		com.google.gson.JsonArray a = new com.google.gson.JsonArray();
		a.add(s);
		return a;
	}

	private static java.util.Set<net.minecraft.world.level.block.Block> bloklar(com.google.gson.JsonArray a) {
		java.util.Set<net.minecraft.world.level.block.Block> s = new java.util.HashSet<>();
		if (a == null) return s;
		for (var e : a) {
			net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(e.getAsString());
			if (id == null) continue;
			net.minecraft.world.level.block.Block b = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(id);
			if (b != Blocks.AIR) s.add(b);
		}
		return s;
	}

	/** Yamanın değiştirdiği yerel kutular (kaynak + hedef): ayrı boyut kurulumunda onarım bu bölümlere bakar. */
	public static List<net.minecraft.world.level.levelgen.structure.BoundingBox> yamaKutulari() {
		List<net.minecraft.world.level.levelgen.structure.BoundingBox> l = new java.util.ArrayList<>();
		for (Tasima t : tasimalar()) {
			l.add(t.kutu());
			l.add(t.hedef());
		}
		for (Dolgu d : dolgular()) l.add(d.kapsayan());
		return l;
	}

	/** Taşımaları bellekteki parçalara uygular (durumlarıyla). @return değişen blok sayısı */
	private static int yamaUygula(net.minecraft.world.level.chunk.PalettedContainerFactory fabrika) {
		int n = 0;
		for (Tasima t : tasimalar()) {
			var k = t.kutu();
			List<Object[]> tasinan = new java.util.ArrayList<>();
			for (int x = k.minX(); x <= k.maxX(); x++)
				for (int y = k.minY(); y <= k.maxY(); y++)
					for (int z = k.minZ(); z <= k.maxZ(); z++) {
						BlockState s = blok(x, y, z);
						if (!t.bloklar().contains(s.getBlock())) continue;
						tasinan.add(new Object[] {new BlockPos(x, y, z), s});
						koy(fabrika, x, y, z, Blocks.AIR.defaultBlockState());
						n++;
					}
			var h = t.hedef();
			for (int x = h.minX(); x <= h.maxX(); x++)
				for (int y = h.minY(); y <= h.maxY(); y++)
					for (int z = h.minZ(); z <= h.maxZ(); z++) {
						if (t.hedefteKaldir().contains(blok(x, y, z).getBlock())) {
							koy(fabrika, x, y, z, Blocks.AIR.defaultBlockState());
							n++;
						}
					}
			for (Object[] o : tasinan) {
				BlockPos p = ((BlockPos) o[0]).offset(t.oteleme());
				koy(fabrika, p.getX(), p.getY(), p.getZ(), (BlockState) o[1]);
				n++;
			}
			if (tasinan.isEmpty()) Sampiyonlar.LOGGER.warn("VadiPaketi: yama '{}' kutusunda taşınacak blok yok", t.ad());
		}
		for (Dolgu d : dolgular()) {
			for (int[] k : d.kutular())
				for (int x = k[0]; x <= k[2]; x++)
					for (int z = k[1]; z <= k[3]; z++)
						for (int y = d.y0(); y <= d.y1(); y++) {
							if (!blok(x, y, z).isAir()) continue;
							koy(fabrika, x, y, z, d.blok());
							n++;
						}
		}
		return n;
	}

	/** Bellekteki pakete blok yazar (boş bölümse oluşturur). */
	private static void koy(net.minecraft.world.level.chunk.PalettedContainerFactory fabrika, int x, int y, int z, BlockState s) {
		Parca p = PARCALAR.get(ChunkPos.pack(x >> 4, z >> 4));
		if (p == null || y < 0 || y >= YUKSEKLIK.getHeight()) return;
		LevelChunkSection b = p.bolumler()[y >> 4];
		if (b == null) {
			if (s.isAir()) return;
			b = new LevelChunkSection(fabrika);
			p.bolumler()[y >> 4] = b;
		}
		b.setBlockState(x & 15, y & 15, z & 15, s, false);
	}

	/** Gerçek dünyada bu bloğun varlığı konmaz mı (komut bloğu → toprak)? */
	public static boolean varlikAtlanir(BlockState paketteki) {
		return dunyaya(paketteki) != paketteki;
	}

	/** Yerel sütunun en üst dolu bloğunun y'si (yaprak ve kütük sayılmaz; yoksa en üst dolu; hiç yoksa -1). */
	public static int zeminY(int x, int z) {
		int enUst = -1;
		for (int y = ust(); y >= 0; y--) {
			BlockState s = blok(x, y, z);
			if (s.isAir()) continue;
			if (enUst < 0) enUst = y;
			if (!s.is(net.minecraft.tags.BlockTags.LEAVES) && !s.is(net.minecraft.tags.BlockTags.LOGS) && s.isSolid()) return y;
		}
		return enUst;
	}

	/** Varsayılan haritanın (SR) paketinin en üst yerel y'si (bölüm 0-1). */
	public static final int YEREL_UST = 31;

	/** Okunan paketin (seçili harita) en üst yerel y'si: haritanın çerçevesinin tepesi (SR 31, ARAM 108). */
	public static int ust() {
		var c = com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir().cerceve();
		return c == null || c.maxY() <= 0 ? YEREL_UST : c.maxY();
	}

	/**
	 * Köprü haritasında yerel sütunun yapısının dibi: {@code taban}…{@link #ust()} arasında en alttaki dolu blok (bariyer de);
	 * sütun boşsa -1.
	 */
	public static int yapiDibi(int x, int z, int taban) {
		for (int y = Math.max(0, taban); y <= ust(); y++) if (!blok(x, y, z).isAir()) return y;
		return -1;
	}

	/** Okunmuş paketi ve yamayı unutur (sunucu durunca ve seçili harita değişince: {@code HaritaSecimi}). */
	public static synchronized void unut() {
		nesil++;
		PARCALAR.clear();
		hazirlik = null;
		tasimalar = null;
		dolgular = null;
	}

	static {
		MacDurumu.sunucuDurunca("VadiPaketi", VadiPaketi::unut);
	}
}

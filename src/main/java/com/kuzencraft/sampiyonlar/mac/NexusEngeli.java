package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Hazır Vadi haritasındaki iki Nexus yapısının görünmez engelleri (kullanıcı, 16 Kasım 2026: "Nexus'ların altına
 * düşebiliyorsun, aralarında boşluklar var"; "Nexus'un üstüne çıkılmasın"):
 * <ul>
 *   <li>Yapının altındaki çukur (kristalin altındaki halka, zeminin 6 blok altına kadar) bariyerle dolar: taşların
 *       arasındaki boşluklardan düşülmez.</li>
 *   <li>Yapının çevresinde 3 blok yüksek bariyer halkası: merdivenlerden yürüyerek tırmanılmaz (Nexus'a dışarıdan vurulur;
 *       Nexus gövdesi yapıyı kaplayacak kadar geniş, bkz. {@link Mac#nexus}).</li>
 *   <li>Atılma / sıçrama / ışınlanmayla yapının üstüne ya da içine düşen oyuncu halkanın dışına itilir ({@link #tick}).</li>
 * </ul>
 * Bariyerler paketin bir parçası sayılır: {@link HaritaOnarim} referansına da eklenir (onarım silmez, kırılırsa geri koyar),
 * kurulum bitince ve sunucu açılınca dünyaya da yazılır. Yalnız hazır harita ({@link HaritaOnarim#uygun}); özgün haritada yok.
 * <p>
 * {@link #yapilar()} yerel (paket) koordinatı; dünyaya Vadi yerleşimiyle ({@link VadiAlani#yerlesim}) çevrilir. Onarım referansı
 * ({@link #referansaUygula}) paketin kendi (yerel) parça koordinatıyla çalışır.
 */
public final class NexusEngeli {
	/** Paketteki kristal yapı: merkez (blok ortası), oyuncunun bastığı zemin (halı), en üst taşın üstü. */
	public record Yapi(double x, double z, int zemin, int tepe) {
		/** Yerel → dünya. */
		Yapi dunyaya(VadiYerlesimi y) {
			return y == null ? this : new Yapi(x + y.kx(), z + y.kz(), zemin + y.ky(), tepe + y.ky());
		}
	}

	/**
	 * Setin hazır haritasındaki nexus yapıları ({@link HaritaTanimi#nexusBariyerleri}; SR'de 16 Kasım 2026'da bölge dosyasının
	 * döküm taramasıyla ölçüldü): mavi ve kırmızı nexus. Hazır harita yoksa boş.
	 */
	public static List<Yapi> yapilar() {
		HaritaTanimi t = HaritaTanimi.hazir();
		List<Yapi> l = yapilar;
		if (l == null || yapiTanimi != t) {
			l = t.nexusBariyerleri().stream().map(b -> new Yapi(b.x, b.z, b.zemin, b.tepe)).toList();
			yapilar = l;
			yapiTanimi = t;
		}
		return l;
	}

	/** {@link #yapilar()} önbelleği ve hangi tanımdan kurulduğu (seçili harita değişince yeniden kurulur). */
	private static volatile List<Yapi> yapilar;
	private static volatile HaritaTanimi yapiTanimi;
	/** Yapının kendisi (en dıştaki merdiven ~6,4) ve altındaki çukur bu yarıçapın içinde. */
	public static final double YAPI_YARICAP = 6.5;
	/** Bariyer halkası [YAPI_YARICAP, DUVAR_YARICAP); dışına itilen oyuncu biraz daha uzağa konur. */
	public static final double DUVAR_YARICAP = 7.5;
	private static final int DUVAR_BOY = 3, CUKUR_DERINLIK = 8;
	/** Hazır haritada nexus gövdesinin genişliği (blok): yapıyı kaplar, halkanın dibinden yakın dövüşle erişilir. */
	public static final float GOVDE_GENISLIK = 11;

	private static final BlockState BARIYER = Blocks.BARRIER.defaultBlockState();
	private static boolean uygun;
	/** Ölçüm (testler, BotCikisTest): halkanın dışına itilen oyuncu sayısı (artarak; fark okunur) ve sonuncusu. */
	public static int itmeSayisi;
	public static String sonItme = "-";

	private NexusEngeli() {}

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			uygun = HaritaOnarim.uygun(server);
			if (uygun) dunyayaUygula(VadiAlani.sunucuSeviyesi(server)); // eski kurulumlar: ilk maçın onarımını beklemesin
		});
		ServerTickEvents.END_SERVER_TICK.register(NexusEngeli::tick);
	}

	/** Bir blok okuyup yazan yer (dünya ya da onarım referansı). */
	private interface Yer {
		BlockState al(int x, int y, int z);

		void koy(int x, int y, int z, BlockState s);
	}

	/** Engelleri [x0, x1] × [z0, z1] blok alanına uygular (yalnız havaya bariyer). Koordinatlar {@code yer}'in koordinatı. */
	private static int uygula(Yer yer, List<Yapi> yapilar, int x0, int z0, int x1, int z1) {
		int n = 0;
		for (Yapi y : yapilar) {
			int ax = Math.max(x0, (int) Math.floor(y.x - DUVAR_YARICAP)), bx = Math.min(x1, (int) Math.ceil(y.x + DUVAR_YARICAP));
			int az = Math.max(z0, (int) Math.floor(y.z - DUVAR_YARICAP)), bz = Math.min(z1, (int) Math.ceil(y.z + DUVAR_YARICAP));
			for (int x = ax; x <= bx; x++) {
				for (int z = az; z <= bz; z++) {
					double d = Math.hypot(x + 0.5 - y.x, z + 0.5 - y.z);
					int alt, ust;
					if (d < YAPI_YARICAP) {
						alt = y.zemin - CUKUR_DERINLIK;
						ust = y.zemin - 1;
					} else if (d < DUVAR_YARICAP) {
						alt = y.zemin;
						ust = y.zemin + DUVAR_BOY - 1;
					} else continue;
					for (int by = alt; by <= ust; by++) {
						if (yer.al(x, by, z).isAir()) {
							yer.koy(x, by, z, BARIYER);
							n++;
						}
					}
				}
			}
		}
		return n;
	}

	/**
	 * {@link HaritaOnarim} referansı: paketteki parçanın bölümlerine engelleri ekler (onarım bariyerleri silmesin). Paketin
	 * yalnız havadan oluşan bölümü yoktur (null): halka oraya düşüyorsa (Iron Vale: nexus platosu y 15, halka 15-17 → bölüm 1)
	 * bölüm oluşturulur; yoksa onarım referansta hava görüp dünyadaki bariyeri silerdi. Dizinin dışı (paketin yüksekliği) dokunulmaz.
	 */
	static void referansaUygula(ServerLevel level, int cx, int cz, LevelChunkSection[] bolumler) {
		uygula(new Yer() {
			private int dizin(int y) {
				int i = level.getSectionIndex(y);
				return i >= 0 && i < bolumler.length ? i : -1;
			}

			@Override
			public BlockState al(int x, int y, int z) {
				int i = dizin(y);
				if (i < 0) return Blocks.STONE.defaultBlockState(); // paketin dışı: dokunma
				return bolumler[i] == null ? Blocks.AIR.defaultBlockState() : bolumler[i].getBlockState(x & 15, y & 15, z & 15);
			}

			@Override
			public void koy(int x, int y, int z, BlockState s) {
				int i = dizin(y);
				if (i < 0) return;
				if (bolumler[i] == null) bolumler[i] = new LevelChunkSection(level.palettedContainerFactory());
				bolumler[i].setBlockState(x & 15, y & 15, z & 15, s, false);
			}
		}, yapilar(), cx << 4, cz << 4, (cx << 4) + 15, (cz << 4) + 15);
	}

	/** Yapılar dünya koordinatında (bu dünyadaki Vadi yerleşimiyle; Vadi dışında yerel). */
	public static List<Yapi> dunyadaki(Level level) {
		VadiYerlesimi y = VadiAlani.yerlesim(level);
		if (y == null || y.kx() == 0 && y.ky() == 0 && y.kz() == 0) return yapilar();
		return yapilar().stream().map(a -> a.dunyaya(y)).toList();
	}

	/** Dünyadaki haritaya engelleri yazar (kurulum bitince, sunucu açılınca). @return konan bariyer */
	public static int dunyayaUygula(ServerLevel level) {
		if (level == null) return 0;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		return uygula(new Yer() {
			@Override
			public BlockState al(int x, int y, int z) {
				return level.getBlockState(p.set(x, y, z));
			}

			@Override
			public void koy(int x, int y, int z, BlockState s) {
				level.setBlock(p.set(x, y, z), s, Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
			}
		}, dunyadaki(level), Integer.MIN_VALUE / 2, Integer.MIN_VALUE / 2, Integer.MAX_VALUE / 2, Integer.MAX_VALUE / 2);
	}

	/** Bu (yerel) noktaya en yakın paket nexus yapısı (4 blok içinde; yoksa null). */
	public static Yapi yakin(double x, double z) {
		for (Yapi y : yapilar()) if (Math.hypot(x - y.x, z - y.z) < 4) return y;
		return null;
	}

	/** Bu dünyadaki noktaya en yakın nexus yapısı, dünya koordinatında (4 blok içinde; yoksa null). */
	public static Yapi yakin(Level level, double x, double z) {
		for (Yapi y : dunyadaki(level)) if (Math.hypot(x - y.x, z - y.z) < 4) return y;
		return null;
	}

	/** Kurulum bitti / harita değişti: tick denetimi açılsın mı. */
	static void yenile(MinecraftServer server) {
		uygun = HaritaOnarim.uygun(server);
	}

	/** Yapının üstüne ya da içine düşen oyuncuyu halkanın dışına iter (yaratıcı ve izleyici hariç). */
	private static void tick(MinecraftServer server) {
		if (!uygun) return;
		if (server.getTickCount() % 200 == 0) uygun = HaritaOnarim.uygun(server);
		ServerLevel level = VadiAlani.sunucuSeviyesi(server);
		if (level == null) return;
		List<Yapi> yapilar = dunyadaki(level);
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || p.isCreative() || !p.isAlive()) continue;
			for (Yapi y : yapilar) {
				double dx = p.getX() - y.x, dz = p.getZ() - y.z, d = Math.hypot(dx, dz);
				if (d >= DUVAR_YARICAP || p.getY() > y.tepe + 20 || p.getY() < y.zemin - 20) continue;
				// Halkanın blok köşelerinde zemine basan oyuncu (merkeze 7,5'ten yakın olabilir) itilmez: yalnız yapının içi,
				// halkanın / yapının üstü ve çukur
				boolean zeminde = p.getY() <= y.zemin + 0.6 && p.getY() >= y.zemin - 0.5;
				if (zeminde && d >= YAPI_YARICAP) continue;
				it(p, level, y, dx, dz, d);
				break;
			}
		}
	}

	private static void it(ServerPlayer p, ServerLevel level, Yapi y, double dx, double dz, double d) {
		itmeSayisi++;
		sonItme = String.format(java.util.Locale.ROOT, "%s d=%.1f dy=%.1f", p.getScoreboardName(), d, p.getY() - y.zemin);
		Vec3 yon = d < 0.01 ? new Vec3(1, 0, 0) : new Vec3(dx / d, 0, dz / d);
		double r = DUVAR_YARICAP + 0.8;
		double hx = y.x + yon.x * r, hz = y.z + yon.z * r;
		int bx = (int) Math.floor(hx), bz = (int) Math.floor(hz);
		level.getChunk(bx >> 4, bz >> 4);
		double hy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
		p.teleportTo(level, hx, hy, hz, Set.of(), p.getYRot(), p.getXRot(), false);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
	}

	static {
		MacDurumu.kanca("NexusEngeli.itmeSayisi", () -> { // sıfırlama defteri (test ölçümü)
			itmeSayisi = 0;
			sonItme = "-";
		});
	}
}

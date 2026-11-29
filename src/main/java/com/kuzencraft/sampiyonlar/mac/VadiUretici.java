package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Modun kendi Sihirdar Vadisi haritası: {@code /vadi kur onay [y]} ayrı, düz vadi boyutuna ({@link VadiBoyutu}; normal dünyaya dokunmaz) özgün bloklarla ("yeşil vadi"
 * teması) LoL düzeninde bir harita kurar ve {@link VadiNoktalari} verisini (üsler, nexuslar, koridorlar, kuleler, kamplar,
 * ejderha/Baron çukurları) kendisi yazar. İndirilen haritadan blok alınmaz; yalnızca ölçülmüş koordinatların göreli düzeni
 * (üs, kule ve kamp aralıkları) ölçü olarak kullanıldı, böylece LoL değerlerine göre ayarlanmış menziller aynı kalır.
 *
 * <p>Düzen: harita (87.5, 68.5) etrafında 180° döndürmeye göre simetrik (iki takım eşit). Mavi üs (-36.5, -54.5) köşesinde,
 * kırmızı karşı köşede. Bütün yürünen zemin tek seviyede (y = zemin + 1): koridor, orman yolu, nehir (camın altında su),
 * çukur ve kamplar aynı yükseklikte, böylece minyon ve canavar yolları basamak görmez. Aradaki her şey 4-6 blok yüksek,
 * üstü ağaçlı orman duvarı (görüşü keser, savaş sisi için gerekli).
 *
 * <p>Kurulum birkaç saniye sürer: iş, sunucu tick'lerine bölünerek parça parça (chunk) yapılır.
 */
public final class VadiUretici {
	private VadiUretici() {}

	/** VadiNoktalari'ne yazılan üretici kimliği (minimap dokusunu seçer). */
	public static final String KIMLIK = "yesil-vadi-1";

	// --- Düzen ------------------------------------------------------------------------------------------------------------

	/** Simetri merkezi: (x, z) → (2·CX − x, 2·CZ − z). */
	public static final double CX = 87.5, CZ = 68.5;
	/** Blok aynası: blok (bx, bz) → (AX − bx, AZ − bz). */
	static final int AX = 174, AZ = 136;
	/** Açık (oynanır) alanın blok sınırları; dışında kalın sınır duvarı. */
	static final int AC_X0 = -60, AC_Z0 = -70, AC_X1 = AX + 60, AC_Z1 = AZ + 70;
	static final int SINIR = 8;
	public static final int X0 = AC_X0 - SINIR, Z0 = AC_Z0 - SINIR, X1 = AC_X1 + SINIR, Z1 = AC_Z1 + SINIR;
	/** Zeminden bu kadar yukarısı temizlenir (ağaçlar dahil). */
	static final int TEMIZLE = 28;

	static final double KORIDOR_YARI = 7, NEHIR_YARI = 8, YOL_YARI = 3, KAMP_YARI = 6.5, CUKUR_YARI = 11, NEHIR_UC = 146;
	/** Nehir yönü (u) ve ona dik yön (v; mavi taraf −v). Ölçülmüş iki çukuru birleştiren doğru. */
	static final double UX = 118 / Math.hypot(118, 83), UZ = -83 / Math.hypot(118, 83), VX = -UZ, VZ = UX;

	static final double MAVI_DOGMA_X = -36.5, MAVI_DOGMA_Z = -54.5;
	public static final double[] MAVI_DOGMA = {MAVI_DOGMA_X, MAVI_DOGMA_Z}, MAVI_NEXUS = {-17.5, -37.5};
	public static final float MAVI_YAW = -45;

	/** Alt koridor, maviden kırmızıya. Üst koridor bunun aynasıdır; orta düz. */
	static final double[][] ALT = {{-17.5, -37.5}, {-5, -44}, {155, -44}, {181, -40}, {197, -24}, {201, -3}, {201, 150}, {192.5, 174.5}};
	static final double[][] UST = tersAyna(ALT);
	static final double[][] ORTA = {{-17.5, -37.5}, {192.5, 174.5}};

	/** Ejderha ve Baron çukurlarının merkezi: nehrin üstünde, merkezden 73 blok, 5 blok yana kaymış. */
	public static final double[] EJDER = {CX - 73 * UX + 5 * VX, CZ - 73 * UZ + 5 * VZ}, BARON = ayna(EJDER);

	/** Mavi taraf kampları (kırmızı = ayna). Türler json orman.kamplar anahtarları. */
	static final String[] KAMP_TUR = {"kizil_diken", "kayalar", "yirticilar", "kurtlar", "mavi_bekci", "kurbaga"};
	static final double[][] KAMP = {{27.5, 78.5}, {2.5, 89.5}, {52.5, 63.5}, {73.5, 7.5}, {98.5, 3.5}, {106.5, -24.5}};

	/** Mavi taraf orman yolları (kırmızı = ayna): kampları koridorlara, nehre ve üsse bağlar. */
	static final double[][][] YOLLAR = {
			{{-20, 72}, {2.5, 89.5}, {27.5, 78.5}, {52.5, 63.5}, {61, 43}},  // üst orman: koridor → kayalar → kızıl → yırtıcı → orta
			{{27.5, 78.5}, {42.5, 100.1}},                                   // kızıl → nehir
			{{52.5, 63.5}, {63, 85.8}},                                      // yırtıcı → nehir
			{{-8, 18}, {8, 48}, {27.5, 78.5}},                               // üs → kızıl
			{{32, -8}, {50, 0}, {73.5, 7.5}, {98.5, 3.5}, {106.5, -24.5}, {122, -40}}, // alt orman: üs → kurt → bekçi → kurbağa → koridor
			{{73.5, 7.5}, {52, 29}},                                         // kurt → orta
			{{98.5, 3.5}, {112, 24}, {125.5, 41.8}}};                        // bekçi → nehir

	/**
	 * Çalı öbekleri (mavi taraf; kırmızı = ayna): {x, z, yarıçap}. Yalnızca koridor ve orman yolu hücrelerine uzun ot olarak
	 * konur; içindeki birim savaş sisinde gizlenir ({@link Sis#caliMi}). Orta koridorun nehre yakın iki yanı, yan koridorların
	 * dış kenarı, nehre açılan orman yollarının ağzı ve kamplar arası yollar.
	 */
	static final double[][] CALILAR = {{77.6, 51.4, 2.5}, {70.4, 58.4, 2.5}, {-30.5, 118, 2.6}, {130, -48.5, 2.6},
			{37, 92, 3}, {120, 34, 3}, {40, 71, 2.5}, {86, 5.5, 2.5}};

	/** Üs süsü: fıskiyenin çevresinde fenerli kuvars sütunlar (mavi; kırmızı = ayna). */
	static final double[][] DIREKLER = {{MAVI_DOGMA_X + 6.4, MAVI_DOGMA_Z + 6.4}, {MAVI_DOGMA_X - 6.4, MAVI_DOGMA_Z + 6.4},
			{MAVI_DOGMA_X + 6.4, MAVI_DOGMA_Z - 6.4}, {MAVI_DOGMA_X - 6.4, MAVI_DOGMA_Z - 6.4}};

	/** Kule yerleri: kendi nexusundan koridor boyunca uzaklık (ölçülmüş haritadan) [inhibitor, inhibKule, ic, dis]. */
	static final double[] YAN_ARALIK = {36, 51, 100, 160}, ORTA_ARALIK = {44, 57, 88, 121};
	static final String[] KULE_TUR = {"inhibitor", "inhibKule", "ic", "dis"};
	/** Kuleler koridor ortasından bu kadar sola kayık (geçiş payı; menzil yine bütün koridoru kaplar). */
	static final double KULE_KAYMA = 3.5;
	/** Nexus kuleleri: nexusa göre (ölçülmüş). */
	static final double[][] NEXUS_KULE = {{11, 3}, {1, 13}};

	// --- Hücre türleri ----------------------------------------------------------------------------------------------------

	static final byte DUVAR = 0, SINIR_DUVARI = 1, US_MAVI = 2, US_KIRMIZI = 3, KORIDOR = 4, NEHIR = 5, CUKUR_EJDER = 6,
			CUKUR_BARON = 7, KAMP_ALANI = 8, ORMAN_YOLU = 9;

	static boolean acik(byte t) {
		return t >= US_MAVI;
	}

	static double[] ayna(double[] p) {
		return new double[] {2 * CX - p[0], 2 * CZ - p[1]};
	}

	static double[][] tersAyna(double[][] l) {
		double[][] r = new double[l.length][];
		for (int i = 0; i < l.length; i++) r[i] = ayna(l[l.length - 1 - i]);
		return r;
	}

	static boolean usMu(double x, double z) {
		return x >= AC_X0 && z >= AC_Z0 && x <= 36 && z <= 20 && x + z <= 30;
	}

	static double cizgiUzaklik(double[][] l, double x, double z) {
		double en = Double.MAX_VALUE;
		for (int i = 0; i + 1 < l.length; i++) {
			double ax = l[i][0], az = l[i][1], bx = l[i + 1][0] - ax, bz = l[i + 1][1] - az;
			double uz = bx * bx + bz * bz;
			double t = uz < 1e-9 ? 0 : Math.max(0, Math.min(1, ((x - ax) * bx + (z - az) * bz) / uz));
			double dx = ax + bx * t - x, dz = az + bz * t - z;
			en = Math.min(en, dx * dx + dz * dz);
		}
		return Math.sqrt(en);
	}

	static double koridorUzaklik(double x, double z) {
		return Math.min(cizgiUzaklik(ALT, x, z), Math.min(cizgiUzaklik(UST, x, z), cizgiUzaklik(ORTA, x, z)));
	}

	/** Yarım harita için (aynası da denenir) en yakın kamp merkezi uzaklığı. */
	static double kampUzaklik(double x, double z) {
		double en = Double.MAX_VALUE;
		double[] a = ayna(new double[] {x, z});
		for (double[] k : KAMP) {
			en = Math.min(en, Math.hypot(k[0] - x, k[1] - z));
			en = Math.min(en, Math.hypot(k[0] - a[0], k[1] - a[1]));
		}
		return en;
	}

	static double yolUzaklik(double x, double z) {
		double en = Double.MAX_VALUE;
		double[] a = ayna(new double[] {x, z});
		for (double[][] y : YOLLAR) en = Math.min(en, Math.min(cizgiUzaklik(y, x, z), cizgiUzaklik(y, a[0], a[1])));
		return en;
	}

	/** Bir noktanın (blok merkezi) türü. Bütün özellikler aynasıyla birlikte tanımlı; sonuç simetrik. */
	static byte siniflandir(double x, double z) {
		if (x < AC_X0 || z < AC_Z0 || x > AC_X1 + 1 || z > AC_Z1 + 1) return SINIR_DUVARI;
		if (usMu(x, z)) return US_MAVI;
		double[] a = ayna(new double[] {x, z});
		if (usMu(a[0], a[1])) return US_KIRMIZI;
		if (Math.hypot(x - EJDER[0], z - EJDER[1]) <= CUKUR_YARI) return CUKUR_EJDER;
		if (Math.hypot(x - BARON[0], z - BARON[1]) <= CUKUR_YARI) return CUKUR_BARON;
		double s = (x - CX) * UX + (z - CZ) * UZ, p = (x - CX) * VX + (z - CZ) * VZ;
		if (Math.abs(p) <= NEHIR_YARI && Math.abs(s) <= NEHIR_UC) return NEHIR;
		if (koridorUzaklik(x, z) <= KORIDOR_YARI) return KORIDOR;
		if (kampUzaklik(x, z) <= KAMP_YARI) return KAMP_ALANI;
		if (yolUzaklik(x, z) <= YOL_YARI) return ORMAN_YOLU;
		return DUVAR;
	}

	// --- Rastgelelik (simetrik, tohumsuz: aynı harita her seferinde) -----------------------------------------------------

	static double rnd(int bx, int bz, int tohum) {
		if (bx > AX - bx || (bx == AX - bx && bz > AZ - bz)) {
			bx = AX - bx;
			bz = AZ - bz;
		}
		long h = bx * 0x9E3779B97F4A7C15L + bz * 0xC2B2AE3D27D4EB4FL + tohum * 0x165667B19E3779F9L;
		h ^= h >>> 33;
		h *= 0xFF51AFD7ED558CCDL;
		h ^= h >>> 33;
		h *= 0xC4CEB9FE1A85EC53L;
		h ^= h >>> 33;
		return (h >>> 11) * 0x1.0p-53;
	}

	private static double kafes(int ix, int iz, int tohum) {
		long h = ix * 0x9E3779B97F4A7C15L + iz * 0xC2B2AE3D27D4EB4FL + tohum * 0x2545F4914F6CDD1DL;
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 29;
		return (h >>> 11) * 0x1.0p-53;
	}

	private static double degerGurultu(double x, double z, double olcek, int tohum) {
		x /= olcek;
		z /= olcek;
		int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
		double fx = x - ix, fz = z - iz;
		fx = fx * fx * (3 - 2 * fx);
		fz = fz * fz * (3 - 2 * fz);
		double a = kafes(ix, iz, tohum), b = kafes(ix + 1, iz, tohum), c = kafes(ix, iz + 1, tohum), d = kafes(ix + 1, iz + 1, tohum);
		return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fz;
	}

	/** 0..1 yumuşak gürültü, aynaya göre simetrik. */
	static double gurultu(int bx, int bz, double olcek, int tohum) {
		return 0.5 * (degerGurultu(bx, bz, olcek, tohum) + degerGurultu(AX - bx, AZ - bz, olcek, tohum));
	}

	// --- Bloklar ----------------------------------------------------------------------------------------------------------

	private static final Map<String, BlockState> BLOK = new java.util.HashMap<>();

	static BlockState b(String ad) {
		return BLOK.computeIfAbsent(ad, k -> {
			Block blok = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(k));
			if (blok == Blocks.AIR && !k.equals("air")) Sampiyonlar.LOGGER.warn("VadiUretici: blok bulunamadı: {}", k);
			BlockState s = blok.defaultBlockState();
			if (s.hasProperty(LeavesBlock.PERSISTENT)) s = s.setValue(LeavesBlock.PERSISTENT, true);
			return s;
		});
	}

	private static BlockState sec(double r, Object... secenekler) {
		double t = 0;
		for (int i = 0; i + 1 < secenekler.length; i += 2) {
			t += (Double) secenekler[i + 1];
			if (r < t) return b((String) secenekler[i]);
		}
		return b((String) secenekler[secenekler.length - 2]);
	}

	// --- Harita ızgarası --------------------------------------------------------------------------------------------------

	static final int W = X1 - X0 + 1, H = Z1 - Z0 + 1;

	/** Bütün haritanın hücre türleri ve duvarların açık alana uzaklığı (Chebyshev, en çok 9). */
	static final class Izgara {
		final byte[] tur = new byte[W * H];
		final byte[] uzak = new byte[W * H];

		Izgara() {
			for (int i = 0; i < W; i++) {
				for (int j = 0; j < H; j++) {
					int bx = X0 + i, bz = Z0 + j;
					// Kesin simetri için hep "kanonik" yarıdan hesapla, öbür yarıda takımları/çukurları değiştir
					boolean ters = bx > AX - bx || (bx == AX - bx && bz > AZ - bz);
					int kx = ters ? AX - bx : bx, kz = ters ? AZ - bz : bz;
					byte t = siniflandir(kx + 0.5, kz + 0.5);
					if (ters) t = switch (t) {
						case US_MAVI -> US_KIRMIZI;
						case US_KIRMIZI -> US_MAVI;
						case CUKUR_EJDER -> CUKUR_BARON;
						case CUKUR_BARON -> CUKUR_EJDER;
						default -> t;
					};
					tur[i + j * W] = t;
				}
			}
			// Açık hücrelerden başlayan çok kaynaklı BFS (8 komşu)
			int[] kuyruk = new int[W * H];
			int bas = 0, son = 0;
			java.util.Arrays.fill(uzak, (byte) 9);
			for (int k = 0; k < W * H; k++) {
				if (acik(tur[k])) {
					uzak[k] = 0;
					kuyruk[son++] = k;
				}
			}
			while (bas < son) {
				int k = kuyruk[bas++];
				int i = k % W, j = k / W;
				if (uzak[k] >= 8) continue;
				for (int di = -1; di <= 1; di++) {
					for (int dj = -1; dj <= 1; dj++) {
						int ni = i + di, nj = j + dj;
						if (ni < 0 || nj < 0 || ni >= W || nj >= H) continue;
						int n = ni + nj * W;
						if (uzak[n] > uzak[k] + 1) {
							uzak[n] = (byte) (uzak[k] + 1);
							kuyruk[son++] = n;
						}
					}
				}
			}
		}

		byte tur(int bx, int bz) {
			int i = bx - X0, j = bz - Z0;
			if (i < 0 || j < 0 || i >= W || j >= H) return SINIR_DUVARI;
			return tur[i + j * W];
		}

		int uzak(int bx, int bz) {
			int i = bx - X0, j = bz - Z0;
			if (i < 0 || j < 0 || i >= W || j >= H) return 9;
			return uzak[i + j * W];
		}
	}

	/** Blok ya da aynası listedeki bir dairenin içinde mi ({x, z, r}; r yoksa blok o noktayı içeriyor mu)? */
	static boolean listede(double[][] l, int bx, int bz) {
		for (int ayna = 0; ayna < 2; ayna++) {
			int x = ayna == 0 ? bx : AX - bx, z = ayna == 0 ? bz : AZ - bz;
			for (double[] n : l) {
				if (n.length > 2 ? Math.hypot(x + 0.5 - n[0], z + 0.5 - n[1]) <= n[2] : (int) Math.floor(n[0]) == x && (int) Math.floor(n[1]) == z) return true;
			}
		}
		return false;
	}

	static boolean caliMi(Izgara iz, int bx, int bz) {
		byte t = iz.tur(bx, bz);
		return (t == KORIDOR || t == ORMAN_YOLU) && listede(CALILAR, bx, bz);
	}

	static boolean direkMi(Izgara iz, int bx, int bz) {
		byte t = iz.tur(bx, bz);
		return (t == US_MAVI || t == US_KIRMIZI) && listede(DIREKLER, bx, bz);
	}

	/** Duvar yüksekliği (zeminin üstünde kaç blok). */
	static int duvarYuk(Izgara iz, int bx, int bz) {
		byte t = iz.tur(bx, bz);
		if (t == SINIR_DUVARI) return 8;
		return 4 + Math.min(2, (int) (gurultu(bx, bz, 9, 1) * 3.2));
	}

	static boolean agacMi(Izgara iz, int bx, int bz) {
		byte t = iz.tur(bx, bz);
		return (t == DUVAR || t == SINIR_DUVARI) && iz.uzak(bx, bz) >= 3 && rnd(bx, bz, 11) < 0.035;
	}

	/** Açık bir hücrenin zemin bloğu (y = zemin). */
	static BlockState zemin(Izgara iz, int bx, int bz) {
		byte t = iz.tur(bx, bz);
		double x = bx + 0.5, z = bz + 0.5, r = rnd(bx, bz, 3);
		if (caliMi(iz, bx, bz)) return b("grass_block");
		switch (t) {
			case US_MAVI, US_KIRMIZI -> {
				boolean mavi = t == US_MAVI;
				double[] k = mavi ? new double[] {x, z} : ayna(new double[] {x, z});
				double fiskiye = Math.hypot(k[0] - MAVI_DOGMA[0], k[1] - MAVI_DOGMA[1]);
				if (fiskiye <= 1.2) return b("sea_lantern");
				if (fiskiye <= 6) return b("prismarine_bricks");
				if (fiskiye <= 7.2) return b("dark_prismarine");
				double nexus = Math.hypot(k[0] - MAVI_NEXUS[0], k[1] - MAVI_NEXUS[1]);
				if (nexus <= 1.6) return b("chiseled_quartz_block");
				if (nexus <= 5) return b(mavi ? "lapis_block" : "red_nether_bricks");
				if (nexus > 11.4 && nexus <= 12.6) return b(mavi ? "light_blue_concrete" : "pink_concrete");
				if (nexus > 5 && nexus <= 6) return b("chiseled_quartz_block");
				// Üs sınırı: takım rengi şerit
				for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
					if (iz.tur(bx + d[0], bz + d[1]) != t) return b(mavi ? "blue_concrete" : "red_concrete");
				}
				if (koridorUzaklik(x, z) <= 3.5) return b("smooth_stone");
				int gx = (int) Math.floor(k[0] - MAVI_NEXUS[0]), gz = (int) Math.floor(k[1] - MAVI_NEXUS[1]);
				return Math.floorMod(gx, 8) == 0 || Math.floorMod(gz, 8) == 0 ? b("quartz_bricks") : b("smooth_quartz");
			}
			case KORIDOR -> {
				if (koridorUzaklik(x, z) > KORIDOR_YARI - 1.2)
					return sec(r, "stone_bricks", 0.5, "mossy_stone_bricks", 0.32, "cracked_stone_bricks", 0.18);
				return sec(r, "packed_mud", 0.4, "coarse_dirt", 0.35, "rooted_dirt", 0.15, "gravel", 0.1);
			}
			case NEHIR -> {
				double p = Math.abs((x - CX) * VX + (z - CZ) * VZ);
				return p > NEHIR_YARI - 1 ? b("sand") : b("light_blue_stained_glass");
			}
			case CUKUR_EJDER, CUKUR_BARON -> {
				boolean ejder = t == CUKUR_EJDER;
				double[] m = ejder ? EJDER : BARON;
				double d = Math.hypot(x - m[0], z - m[1]);
				if (d <= 2.5) return b(ejder ? "chiseled_deepslate" : "amethyst_block");
				if (d > 8 && d <= 9.2) return b(ejder ? "deepslate_tiles" : "purpur_pillar");
				return ejder ? sec(r, "polished_deepslate", 0.85, "cracked_deepslate_tiles", 0.15) : sec(r, "purpur_block", 0.85, "polished_blackstone", 0.15);
			}
			case KAMP_ALANI -> {
				return kampUzaklik(x, z) > KAMP_YARI - 1.5 ? b("mossy_stone_bricks") : sec(r, "moss_block", 0.8, "mossy_cobblestone", 0.2);
			}
			default -> {
				return sec(r, "grass_block", 0.75, "moss_block", 0.15, "coarse_dirt", 0.1);
			}
		}
	}

	/** Duvarın yan yüzü (açık alana bakan) bloğu. */
	static BlockState duvarYuzu(Izgara iz, int bx, int bz, int y) {
		double r = rnd(bx, bz, 100 + y);
		double x = bx + 0.5, z = bz + 0.5;
		if (Math.hypot(x - EJDER[0], z - EJDER[1]) <= CUKUR_YARI + 4) return sec(r, "deepslate_bricks", 0.7, "cracked_deepslate_bricks", 0.3);
		if (Math.hypot(x - BARON[0], z - BARON[1]) <= CUKUR_YARI + 4)
			return sec(r, "polished_blackstone_bricks", 0.7, "cracked_polished_blackstone_bricks", 0.3);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				byte n = iz.tur(bx + dx, bz + dz);
				if (n == US_MAVI || n == US_KIRMIZI) {
					if (y == 0) return b(n == US_MAVI ? "blue_concrete" : "red_concrete");
					return sec(r, "quartz_bricks", 0.75, "chiseled_quartz_block", 0.25);
				}
			}
		}
		if (iz.tur(bx, bz) == SINIR_DUVARI) return sec(r, "stone_bricks", 0.55, "mossy_stone_bricks", 0.3, "cracked_stone_bricks", 0.15);
		return sec(r, "mossy_cobblestone", 0.3, "cobblestone", 0.15, "stone", 0.25, "mossy_stone_bricks", 0.15, "andesite", 0.15);
	}

	/** Bir sütunun zemin + 1'den zemin + TEMIZLE'ye kadar içeriği (null = hava). Duvar, çalı ve komşu ağaçlar dahil. */
	static BlockState[] ustIcerik(Izgara iz, int bx, int bz) {
		BlockState[] u = new BlockState[TEMIZLE + 1];
		byte t = iz.tur(bx, bz);
		if (!acik(t)) {
			int h = duvarYuk(iz, bx, bz);
			boolean yuz = iz.uzak(bx, bz) == 1;
			for (int y = 0; y < h; y++) u[y] = yuz ? duvarYuzu(iz, bx, bz, y) : (y < h - 2 ? b("stone") : b("dirt"));
			u[h] = b("grass_block");
			// Çalılık: duvar tepesinde yaprak öbekleri
			double g = gurultu(bx, bz, 6, 2);
			if (iz.uzak(bx, bz) >= 2 && g > 0.5) {
				BlockState yaprak = gurultu(bx, bz, 14, 4) > 0.5 ? b("dark_oak_leaves") : b("oak_leaves");
				if (rnd(bx, bz, 5) < 0.12) yaprak = b("flowering_azalea_leaves");
				u[h + 1] = yaprak;
				if (g > 0.66) u[h + 2] = yaprak;
			}
		}
		if (caliMi(iz, bx, bz)) {
			u[0] = b("tall_grass");
			u[1] = b("tall_grass").setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF,
					net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
		}
		if (direkMi(iz, bx, bz)) {
			for (int y = 0; y < 3; y++) u[y] = b("quartz_pillar");
			u[3] = b("lantern");
		}
		// Ağaçlar (yaprak tacı komşu sütunlara taşar)
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				int tx = bx + dx, tz = bz + dz;
				if (!agacMi(iz, tx, tz)) continue;
				int ta = duvarYuk(iz, tx, tz);
				boolean koyu = rnd(tx, tz, 12) < 0.5;
				BlockState yaprak = b(koyu ? "dark_oak_leaves" : "oak_leaves");
				int adx = Math.abs(dx), adz = Math.abs(dz);
				for (int k = 3; k <= 6; k++) {
					int y = ta + k;
					if (y > TEMIZLE) break;
					boolean icinde = switch (k) {
						case 3, 4 -> !(adx == 2 && adz == 2);
						case 5 -> adx <= 1 && adz <= 1;
						default -> adx + adz <= 1;
					};
					if (icinde && (u[y] == null || u[y].is(Blocks.AIR) || u[y].getBlock() instanceof LeavesBlock)) u[y] = yaprak;
				}
				if (dx == 0 && dz == 0) {
					for (int k = 1; k <= 5 && ta + k <= TEMIZLE; k++) u[ta + k] = b(koyu ? "dark_oak_log" : "oak_log");
				}
			}
		}
		return u;
	}

	// --- VadiNoktalari ----------------------------------------------------------------------------------------------------

	/** Bir çoklu çizgide baştan {@code uzunluk} kadar ilerideki nokta ve o andaki yön: {x, z, dx, dz}. */
	static double[] ilerle(double[][] l, double uzunluk) {
		for (int i = 0; i + 1 < l.length; i++) {
			double dx = l[i + 1][0] - l[i][0], dz = l[i + 1][1] - l[i][1], d = Math.hypot(dx, dz);
			if (uzunluk <= d || i + 2 == l.length) {
				double t = Math.min(1, uzunluk / d);
				return new double[] {l[i][0] + dx * t, l[i][1] + dz * t, dx / d, dz / d};
			}
			uzunluk -= d;
		}
		return new double[] {l[0][0], l[0][1], 1, 0};
	}

	/** Yol noktaları: köşeler + her 12 blokta bir ara nokta (minyonlar 2.5 blok yaklaşınca sonrakine geçer). */
	static List<double[]> yolNoktalari(double[][] l) {
		List<double[]> r = new ArrayList<>();
		r.add(new double[] {l[0][0], l[0][1]});
		for (int i = 0; i + 1 < l.length; i++) {
			double dx = l[i + 1][0] - l[i][0], dz = l[i + 1][1] - l[i][1];
			int n = Math.max(1, (int) Math.ceil(Math.hypot(dx, dz) / 12));
			for (int k = 1; k <= n; k++) r.add(new double[] {l[i][0] + dx * k / n, l[i][1] + dz * k / n});
		}
		return r;
	}

	static double[][] koridorCizgisi(String ad) {
		return switch (ad) {
			case "ust" -> UST;
			case "alt" -> ALT;
			default -> ORTA;
		};
	}

	/** Bu düzenin bütün oyun verisi (üretilen haritanın zemin yüksekliği {@code g}). */
	public static VadiNoktalari noktalar(int g) {
		VadiNoktalari n = new VadiNoktalari();
		n.uretici = KIMLIK;
		n.boyut = VadiBoyutu.ANAHTAR.identifier().toString();
		double y = g + 1;
		double[] kd = ayna(MAVI_DOGMA), kn = ayna(MAVI_NEXUS);
		n.mavi = new VadiNoktalari.Us(MAVI_DOGMA[0], y, MAVI_DOGMA[1], MAVI_YAW);
		n.kirmizi = new VadiNoktalari.Us(kd[0], y, kd[1], MAVI_YAW + 180);
		n.maviNexus = new VadiNoktalari.Us(MAVI_NEXUS[0], y, MAVI_NEXUS[1], 0);
		n.kirmiziNexus = new VadiNoktalari.Us(kn[0], y, kn[1], 0);
		n.koridorlar = new LinkedHashMap<>();
		for (String ad : VadiNoktalari.KORIDOR_ADLARI) n.koridorlar.put(ad, yolNoktalari(koridorCizgisi(ad)));
		n.yapilar = new ArrayList<>();
		for (String ad : VadiNoktalari.KORIDOR_ADLARI) {
			double[][] l = koridorCizgisi(ad);
			double[] aralik = ad.equals("orta") ? ORTA_ARALIK : YAN_ARALIK;
			for (int i = 0; i < 4; i++) {
				double[] p = ilerle(l, aralik[i]);
				// Sola kaydır (gidiş yönüne göre); kırmızınınki aynası olduğundan simetrik
				double x = p[0] + p[3] * KULE_KAYMA, z = p[1] - p[2] * KULE_KAYMA;
				n.yapilar.add(new VadiNoktalari.YapiNoktasi(Takimlar.MAVI, ad, KULE_TUR[i], x, z));
				double[] a = ayna(new double[] {x, z});
				// Kırmızının aynı adlı koridoru, mavinin öbür yan koridorunun aynası
				String kAd = switch (ad) {
					case "ust" -> "alt";
					case "alt" -> "ust";
					default -> "orta";
				};
				n.yapilar.add(new VadiNoktalari.YapiNoktasi(Takimlar.KIRMIZI, kAd, KULE_TUR[i], a[0], a[1]));
			}
		}
		for (double[] d : NEXUS_KULE) {
			double[] m = {MAVI_NEXUS[0] + d[0], MAVI_NEXUS[1] + d[1]};
			n.yapilar.add(new VadiNoktalari.YapiNoktasi(Takimlar.MAVI, null, "nexusKule", m[0], m[1]));
			double[] a = ayna(m);
			n.yapilar.add(new VadiNoktalari.YapiNoktasi(Takimlar.KIRMIZI, null, "nexusKule", a[0], a[1]));
		}
		n.kamplar = new ArrayList<>();
		for (int i = 0; i < KAMP.length; i++) {
			double[] a = ayna(KAMP[i]);
			n.kamplar.add(new VadiNoktalari.KampNoktasi(KAMP_TUR[i], KAMP[i][0], y, KAMP[i][1]));
			n.kamplar.add(new VadiNoktalari.KampNoktasi(KAMP_TUR[i], a[0], y, a[1]));
		}
		n.ejderCukuru = new VadiNoktalari.Us(EJDER[0], y, EJDER[1], 0);
		n.baronCukuru = new VadiNoktalari.Us(BARON[0], y, BARON[1], 0);
		return n;
	}

	// --- Kurulum işi ------------------------------------------------------------------------------------------------------

	private static final class Is {
		final ServerLevel level;
		final int g, altY;
		final CommandSourceStack kaynak;
		final Izgara iz;
		final List<long[]> parcalar = new ArrayList<>();
		int sira, sonYuzde = -1;
		long blok;
		final long baslangic = System.currentTimeMillis();

		Is(ServerLevel level, int g, CommandSourceStack kaynak) {
			this.level = level;
			this.g = g;
			this.altY = Math.max(level.getMinY(), g - 4);
			this.kaynak = kaynak;
			this.iz = new Izgara();
			for (int cx = X0 >> 4; cx <= X1 >> 4; cx++) for (int cz = Z0 >> 4; cz <= Z1 >> 4; cz++) parcalar.add(new long[] {cx, cz});
		}
	}

	private static Is is;
	private static boolean tickKayitli;
	private static final int BAYRAK = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	public static boolean calisiyor() {
		return is != null;
	}

	/** Kurulum için varsayılan zemin yüksekliği: haritanın merkezindeki en üst blok (boş dünyada 64). */
	public static int varsayilanZemin(ServerLevel level) {
		int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, (int) Math.floor(CX), (int) Math.floor(CZ)) - 1;
		return y <= level.getMinY() ? 64 : y;
	}

	/** Kurulumu başlatır; hata varsa açıklamasını döndürür. */
	public static String baslat(ServerLevel level, Integer zemin, CommandSourceStack kaynak) {
		if (is != null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.vadi.zaten_kuruluyor");
		if (Mac.asama() != Mac.Asama.BEKLEME) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.vadi.macta_kurulmaz");
		int g = zemin != null ? zemin : varsayilanZemin(level);
		if (g - 1 < level.getMinY() || g + TEMIZLE >= level.getMaxY()) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.vadi.zemin_disinda", g);
		is = new Is(level, g, kaynak);
		if (!tickKayitli) {
			tickKayitli = true;
			ServerTickEvents.END_SERVER_TICK.register(VadiUretici::tick);
		}
		Sampiyonlar.LOGGER.info("VadiUretici: kurulum başladı, zemin y={}, {} parça", g, is.parcalar.size());
		return null;
	}

	private static void tick(MinecraftServer server) {
		Is j = is;
		if (j == null) return;
		long bitis = System.nanoTime() + 30_000_000L;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		while (j.sira < j.parcalar.size() && System.nanoTime() < bitis) {
			long[] c = j.parcalar.get(j.sira++);
			int cx = (int) c[0], cz = (int) c[1];
			for (int bx = Math.max(X0, cx * 16); bx <= Math.min(X1, cx * 16 + 15); bx++) {
				for (int bz = Math.max(Z0, cz * 16); bz <= Math.min(Z1, cz * 16 + 15); bz++) sutun(j, bx, bz, p);
			}
		}
		int yuzde = j.sira * 100 / j.parcalar.size();
		if (yuzde / 25 != j.sonYuzde / 25 && yuzde < 100) {
			j.sonYuzde = yuzde;
			j.kaynak.sendSuccess(() -> Component.translatable("sampiyonlar.vadi.yuzde", yuzde), false);
		}
		if (j.sira >= j.parcalar.size()) bitir(server, j);
	}

	private static void koy(Is j, BlockPos.MutableBlockPos p, int x, int y, int z, BlockState s) {
		p.set(x, y, z);
		if (j.level.getBlockState(p) != s) {
			j.level.setBlock(p, s, BAYRAK);
			j.blok++;
		}
	}

	private static void sutun(Is j, int bx, int bz, BlockPos.MutableBlockPos p) {
		byte t = j.iz.tur(bx, bz);
		int g = j.g;
		boolean nehir = t == NEHIR && zemin(j.iz, bx, bz).is(Blocks.SAND) == false;
		for (int y = j.altY; y <= g - 2; y++) koy(j, p, bx, y, bz, y == g - 2 && nehir ? b("sand") : b("stone"));
		if (g - 1 >= j.altY) {
			BlockState alt = nehir ? b("water") : t == US_MAVI || t == US_KIRMIZI ? b("stone") : b("dirt");
			koy(j, p, bx, g - 1, bz, alt);
		}
		BlockState[] ust = ustIcerik(j.iz, bx, bz);
		if (acik(t)) koy(j, p, bx, g, bz, zemin(j.iz, bx, bz));
		else koy(j, p, bx, g, bz, b("stone"));
		for (int k = 0; k <= TEMIZLE; k++) koy(j, p, bx, g + 1 + k, bz, ust[k] == null ? b("air") : ust[k]);
	}

	private static void bitir(MinecraftServer server, Is j) {
		is = null;
		VadiNoktalari n = noktalar(j.g);
		VadiNoktalari.kaydet(server, n);
		long sn = (System.currentTimeMillis() - j.baslangic) / 1000;
		Sampiyonlar.LOGGER.info("VadiUretici: bitti, {} blok, {} sn", j.blok, sn);
		j.kaynak.sendSuccess(() -> Component.translatable("sampiyonlar.vadi.kuruldu_ozgun", j.blok, sn), true);
		// Kuranı mavi üsse götür (geldiği yer kaydedilir: /vadi don ile döner)
		if (j.kaynak.getEntity() instanceof ServerPlayer oyuncu && !Mac.mactaMi(oyuncu)) {
			VadiBoyutu.girisKaydet(oyuncu, j.level);
			oyuncu.teleportTo(j.level, n.mavi.x, n.mavi.y, n.mavi.z, java.util.Set.of(), n.mavi.yaw, 0, true);
		}
	}

	/** {@code /vadi kur}: ne yapacağını anlatır. */
	public static int bilgi(CommandSourceStack kaynak) {
		ServerLevel level = VadiBoyutu.seviye(kaynak.getServer());
		if (level == null) return boyutYok(kaynak);
		int g = varsayilanZemin(level);
		kaynak.sendSuccess(() -> Component.translatable("sampiyonlar.vadi.ozgun_bilgi", X0, X1, Z0, Z1, g), false);
		return 1;
	}

	private static int boyutYok(CommandSourceStack kaynak) {
		kaynak.sendFailure(Component.translatable("sampiyonlar.vadi.boyut_yok"));
		return 0;
	}

	public static int komut(CommandSourceStack kaynak, Integer zemin) {
		ServerLevel level = VadiBoyutu.seviye(kaynak.getServer());
		if (level == null) return boyutYok(kaynak);
		String hata = baslat(level, zemin, kaynak);
		if (hata != null) {
			kaynak.sendFailure(com.kuzencraft.sampiyonlar.Ceviri.coz(hata));
			return 0;
		}
		kaynak.sendSuccess(() -> Component.translatable("sampiyonlar.vadi.kuruluyor"), true);
		return 1;
	}
}

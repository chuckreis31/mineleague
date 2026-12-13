package com.kuzencraft.sampiyonlar.client.kalip;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.FluidState;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;

/**
 * Kalıbın altındaki arazinin kaba ölçümü, <b>yalnız istemcinin yüklü yükseklik haritasından</b> (Ar-Ge 13 §3): alan
 * {@link #ADIM} blokta bir sütunla örneklenir (≈ 60×60 sütun). Yüklü olmayan parçalar sayılmaz, oranı ayrıca bildirilir.
 * <ul>
 *   <li>ortanca zemin: kalıbın varsayılan zemini (ayak hizası: yaprak/kütük/bitki sayılmaz, su yüzeyi sayılır)</li>
 *   <li>kaldırılacak: zeminin üstündeki dolu bloklar ({@code WORLD_SURFACE} − zemin; ağaç, tepe, yapı)</li>
 *   <li>doldurulacak: zeminin altındaki boşluk ve su (zemin − suyun altındaki katı yer)</li>
 *   <li>su oranı: yüzeyi su olan sütunlar</li>
 * </ul>
 * Mağara ve çıkıntı sayılmaz: sayılar yalnız ölçek fikri verir; asıl iş sunucuda blok blok yapılır.
 */
public final class KalipOlcumu {
	/** Örnek aralığı (blok). */
	static final int ADIM = 5;
	/** Su altındaki yeri ararken en çok bu kadar iner. */
	private static final int SU_DERINLIGI = 96;
	/** Yüzeyi ararken ağaç/bitki için en çok bu kadar iner. */
	private static final int AGAC = 48;

	/** Örnek sütunlar: [yüzey (ayak hizası), en üst dolu blok + 1, katı yer + 1, su mu (1/0)]; yüklü değilse null. */
	private final int[][] sutunlar;
	/** Yüklü sütunların ortanca zemini; hiç yüklü yoksa {@link Integer#MIN_VALUE}. */
	public final int ortancaZemin;
	public final int yuklu, toplam;
	private final int su;

	private KalipOlcumu(int[][] sutunlar) {
		this.sutunlar = sutunlar;
		toplam = sutunlar.length;
		int[] yuzeyler = new int[toplam];
		int n = 0, s = 0;
		for (int[] c : sutunlar) {
			if (c == null) continue;
			yuzeyler[n++] = c[0];
			s += c[3];
		}
		yuklu = n;
		su = s;
		if (n == 0) {
			ortancaZemin = Integer.MIN_VALUE;
		} else {
			int[] sirali = Arrays.copyOf(yuzeyler, n);
			Arrays.sort(sirali);
			ortancaZemin = sirali[n / 2];
		}
	}

	/** {@code alan} (dünya kutusu) içindeki bütün sütunları ölçer. */
	public static KalipOlcumu olc(Level level, BoundingBox alan) {
		return olc(level, alan, null);
	}

	/**
	 * {@code alan} (dünya kutusu) içinde, {@code koken} verildiyse yalnız Vadi maskesindeki sütunları ölçer
	 * ({@link VadiYerlesimi#maskede}: kurulumun dokunacağı yer; boş köşeler tahmine girmez).
	 */
	public static KalipOlcumu olc(Level level, BoundingBox alan, BlockPos koken) {
		int nx = (alan.getXSpan() + ADIM - 1) / ADIM, nz = (alan.getZSpan() + ADIM - 1) / ADIM;
		java.util.List<int[]> s = new java.util.ArrayList<>(nx * nz);
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int a = 0; a < nx; a++) {
			int x = alan.minX() + a * ADIM + ADIM / 2;
			for (int b = 0; b < nz; b++) {
				int z = alan.minZ() + b * ADIM + ADIM / 2;
				if (koken != null && !com.kuzencraft.sampiyonlar.mac.yerlesim.VadiMaskesi.icinde(KalipModu.tanim(), x - koken.getX(), z - koken.getZ())) continue;
				if (!yuklu(level, SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) {
					s.add(null);
					continue;
				}
				int ust = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
				int yuzey = yuzey(level, p, x, z, ust);
				int yer = yuzey, suMu = 0;
				FluidState f = level.getFluidState(p.set(x, yuzey - 1, z));
				if (!f.isEmpty()) {
					suMu = 1;
					int y = yuzey - 1, dip = Math.max(level.getMinY(), yuzey - SU_DERINLIGI);
					while (y > dip && !level.getFluidState(p.set(x, y, z)).isEmpty()) y--;
					yer = y + 1;
				}
				s.add(new int[] {yuzey, ust, yer, suMu});
			}
		}
		return new KalipOlcumu(s.toArray(int[][]::new));
	}

	/** Parça istemcide gerçekten yüklü mü ({@code ClientLevel.hasChunk} her zaman true döner; parça kaynağına sorulur). */
	static boolean yuklu(Level level, int cx, int cz) {
		return level.getChunkSource().hasChunk(cx, cz);
	}

	/** Sütunun yüklü olup olmadığına bakmadan yüzeyi (ayak hizası) bulur; yüklü değilse {@link Integer#MIN_VALUE}. */
	public static int yuzey(Level level, int x, int z) {
		if (!yuklu(level, SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) return Integer.MIN_VALUE;
		return yuzey(level, new BlockPos.MutableBlockPos(), x, z, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z));
	}

	/**
	 * Yüzey: en üst dolu bloktan aşağı yaprak, kütük, ot/çiçek ve kar katmanı geçilir; ilk katı blok ya da sıvı yüzeyi
	 * (istemcide {@code MOTION_BLOCKING_NO_LEAVES} yükseklik haritası hep dünyanın dibini veriyordu: kullanılmıyor).
	 */
	private static int yuzey(Level level, BlockPos.MutableBlockPos p, int x, int z, int ust) {
		int y = ust - 1, dip = Math.max(level.getMinY(), ust - AGAC);
		while (y > dip) {
			BlockState st = level.getBlockState(p.set(x, y, z));
			if (!st.getFluidState().isEmpty()) break;
			if (st.isSolid() && !st.is(BlockTags.LEAVES) && !st.is(BlockTags.LOGS)) break;
			y--;
		}
		return y + 1;
	}

	/** Zeminin üstünde kalıp kaldırılacak dolu blok sayısı (tahmin). */
	public long kaldirilacak(int zemin) {
		long t = 0;
		for (int[] c : sutunlar) if (c != null && c[1] > zemin) t += c[1] - zemin;
		return t * ADIM * ADIM;
	}

	/** Zeminin altında doldurulacak boşluk/su (tahmin). */
	public long doldurulacak(int zemin) {
		long t = 0;
		for (int[] c : sutunlar) if (c != null && c[2] < zemin) t += zemin - c[2];
		return t * ADIM * ADIM;
	}

	/** Yüklü sütunlarda su oranı (0..1). */
	public double suOrani() {
		return yuklu == 0 ? 0 : (double) su / yuklu;
	}

	/** Yüklü olmayan sütun oranı (0..1). */
	public double yukluDegilOrani() {
		return toplam == 0 ? 1 : 1 - (double) yuklu / toplam;
	}
}

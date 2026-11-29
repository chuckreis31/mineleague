package com.kuzencraft.sampiyonlar.mac;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Botların kaba yol ağı (Ar-Ge 4, 2.1): Vadi'nin üstüne {@link #ADIM} blokluk ızgara. Düğüm = sütunun yüksekliği (yaprak
 * hariç), kenar = iki düğüm arasındaki düz çizgide her blokta en fazla 1 blok çıkış ve {@link #DUSUS} blok iniş (duvar,
 * kaya, ağaç gövdesi kenarı keser). Vanilya yol bulucu en fazla ~48 blok bakar; uzak hedefe yarım yol bulup kayalık
 * kenarına takılıyordu (ormancılar 12 dk'da 10-12 kez, hep aynı 6 noktada). Bot uzak hedefe ve takılınca bu ağda A* ile
 * rota çıkarır, yakındaki bir ara noktaya yürür (yol bulucu yalnız o kısa parçayı çözer).
 * Ağ harita (VadiNoktalari örneği) değişince yeniden kurulur; kurulum bir kez, birkaç on ms.
 */
public final class YolAgi {
	static final int ADIM = 6;
	/** Bir blokta en fazla iniş (düşme). */
	static final int DUSUS = 4;
	private static final int[] DX = {1, 1, 0, -1, -1, -1, 0, 1};
	private static final int[] DZ = {0, 1, 1, 1, 0, -1, -1, -1};

	private static YolAgi aktif;
	private static Object aktifAnahtar;

	private final ServerLevel level;
	private final int x0, z0, gx, gz;
	/** Düğümün zemin yüksekliği (Integer.MIN_VALUE = kullanılmaz). */
	private final int[] y;
	/** Düğümden 8 yöne kenar (bit i = DX/DZ[i] yönü yürünebilir). */
	private final byte[] kenar;

	/** Haritanın ağı (yoksa / harita değiştiyse kurar); koridor yoksa null. */
	public static YolAgi get(ServerLevel level) {
		VadiNoktalari n = VadiNoktalari.get(level.getServer());
		if (aktif != null && aktifAnahtar == n && aktif.level == level) return aktif;
		aktifAnahtar = n;
		aktif = kur(level, n);
		return aktif;
	}

	private static YolAgi kur(ServerLevel level, VadiNoktalari n) {
		double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
		int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
		for (String k : new String[] {"ust", "orta", "alt"}) {
			for (Vec3 p : n.koridor(k)) {
				minX = Math.min(minX, p.x);
				maxX = Math.max(maxX, p.x);
				minZ = Math.min(minZ, p.z);
				maxZ = Math.max(maxZ, p.z);
				int h = VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(p.x), (int) Math.floor(p.z));
				minY = Math.min(minY, h);
				maxY = Math.max(maxY, h);
			}
		}
		if (minX == Double.MAX_VALUE) return null;
		int pay = 16;
		return new YolAgi(level, (int) minX - pay, (int) minZ - pay, (int) maxX + pay, (int) maxZ + pay, minY - 6, maxY + 6);
	}

	private YolAgi(ServerLevel level, int ax, int az, int bx, int bz, int altY, int ustY) {
		this.level = level;
		this.x0 = ax;
		this.z0 = az;
		this.gx = (bx - ax) / ADIM + 1;
		this.gz = (bz - az) / ADIM + 1;
		this.y = new int[gx * gz];
		this.kenar = new byte[gx * gz];
		for (int i = 0; i < gx; i++) {
			for (int j = 0; j < gz; j++) {
				int h = h(x0 + i * ADIM, z0 + j * ADIM);
				y[i * gz + j] = h >= altY && h <= ustY ? h : Integer.MIN_VALUE;
			}
		}
		for (int i = 0; i < gx; i++) {
			for (int j = 0; j < gz; j++) {
				int a = i * gz + j;
				if (y[a] == Integer.MIN_VALUE) continue;
				int b = 0;
				for (int d = 0; d < 8; d++) {
					int ni = i + DX[d], nj = j + DZ[d];
					if (ni < 0 || nj < 0 || ni >= gx || nj >= gz || y[ni * gz + nj] == Integer.MIN_VALUE) continue;
					if (duz(x0 + i * ADIM + 0.5, z0 + j * ADIM + 0.5, x0 + ni * ADIM + 0.5, z0 + nj * ADIM + 0.5)) b |= 1 << d;
				}
				kenar[a] = (byte) b;
			}
		}
	}

	/**
	 * Sütunun yürüme yüksekliği (yaprak hariç zemin); zeminde ya da bir üstünde (gövde hizası) çarpışan blok varsa
	 * (alçak yaprak, çit üstü vb.: yükseklik haritası yaprakları saymaz) +100 = geçilmez.
	 */
	private int h(int x, int z) {
		int y = VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
		if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return y + 100;
		p.setY(y + 1);
		if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return y + 100;
		return y;
	}

	/** A'dan B'ye düz çizgi yürünebilir mi (her blokta en fazla 1 çıkış, {@link #DUSUS} iniş)? */
	public boolean duz(double ax, double az, double bx, double bz) {
		double dx = bx - ax, dz = bz - az, uz = Math.sqrt(dx * dx + dz * dz);
		int adim = Math.max(1, (int) Math.ceil(uz * 1.5));
		int once = h((int) Math.floor(ax), (int) Math.floor(az));
		for (int s = 1; s <= adim; s++) {
			double t = (double) s / adim;
			int simdi = h((int) Math.floor(ax + dx * t), (int) Math.floor(az + dz * t));
			if (simdi - once > 1 || once - simdi > DUSUS) return false;
			once = simdi;
		}
		return true;
	}

	/** Engellenen düğüm sayısı (takılma kurtarma; sınırlı ki birimlerin yolu tıkaması ağı bozmasın). */
	private int engellenen;

	/**
	 * Bot bu ara noktaya giderken uzun süre takıldı: noktaya en yakın düğüm bu harita için kullanılmaz (ağın göremediği
	 * engel). En fazla 40 düğüm.
	 */
	public void engelle(Vec3 p) {
		if (engellenen >= 40) return;
		int i = (int) Math.round((p.x - x0) / ADIM), j = (int) Math.round((p.z - z0) / ADIM);
		if (i < 0 || j < 0 || i >= gx || j >= gz) return;
		int a = i * gz + j;
		if (y[a] == Integer.MIN_VALUE) return;
		y[a] = Integer.MIN_VALUE;
		kenar[a] = 0;
		engellenen++;
	}

	private Vec3 merkez(int a) {
		return new Vec3(x0 + (a / gz) * ADIM + 0.5, y[a], z0 + (a % gz) * ADIM + 0.5);
	}

	/** Noktaya en yakın, oradan düz yürünebilen düğüm (yakındaki 3×3... 5×5 düğüm arasında); yoksa -1. */
	private int dugum(Vec3 p) {
		int ci = (int) Math.round((p.x - x0) / ADIM), cj = (int) Math.round((p.z - z0) / ADIM);
		int en = -1;
		double enD = Double.MAX_VALUE;
		for (int r = 0; r <= 2 && en < 0; r++) {
			for (int i = ci - r; i <= ci + r; i++) {
				for (int j = cj - r; j <= cj + r; j++) {
					if (i < 0 || j < 0 || i >= gx || j >= gz) continue;
					int a = i * gz + j;
					if (y[a] == Integer.MIN_VALUE) continue;
					Vec3 m = merkez(a);
					double d = (m.x - p.x) * (m.x - p.x) + (m.z - p.z) * (m.z - p.z);
					if (d >= enD) continue;
					if (!duz(p.x, p.z, m.x, m.z) && !duz(m.x, m.z, p.x, p.z)) continue;
					enD = d;
					en = a;
				}
			}
		}
		return en;
	}

	/** Baştan hedefe ağdaki rota (düğüm merkezleri, sonuncusu hedefin kendisi); bulunamazsa null. */
	public List<Vec3> rota(Vec3 bas, Vec3 hedef) {
		int s = dugum(bas), g = dugum(hedef);
		if (s < 0 || g < 0) return null;
		int n = y.length;
		double[] maliyet = new double[n];
		int[] onceki = new int[n];
		Arrays.fill(maliyet, Double.MAX_VALUE);
		Arrays.fill(onceki, -1);
		Vec3 gm = merkez(g);
		PriorityQueue<double[]> sira = new PriorityQueue<>((p, q) -> Double.compare(p[0], q[0]));
		maliyet[s] = 0;
		sira.add(new double[] {0, s});
		boolean bulundu = false;
		int acilan = 0;
		while (!sira.isEmpty() && acilan++ < n) {
			double[] e = sira.poll();
			int a = (int) e[1];
			if (a == g) {
				bulundu = true;
				break;
			}
			int i = a / gz, j = a % gz;
			int b = kenar[a];
			for (int d = 0; d < 8; d++) {
				if ((b & (1 << d)) == 0) continue;
				int c = (i + DX[d]) * gz + (j + DZ[d]);
				if (y[c] == Integer.MIN_VALUE) continue; // engellendi
				double m = maliyet[a] + ((d & 1) == 1 ? ADIM * 1.4142 : ADIM) + Math.abs(y[c] - y[a]) * 0.5;
				if (m >= maliyet[c]) continue;
				maliyet[c] = m;
				onceki[c] = a;
				Vec3 cm = merkez(c);
				double kalan = Math.hypot(cm.x - gm.x, cm.z - gm.z);
				sira.add(new double[] {m + kalan, c});
			}
		}
		if (!bulundu) return null;
		List<Vec3> l = new ArrayList<>();
		l.add(hedef);
		for (int a = g; a >= 0; a = onceki[a]) {
			l.add(merkez(a));
			if (a == s) break;
		}
		Collections.reverse(l);
		return l;
	}
}

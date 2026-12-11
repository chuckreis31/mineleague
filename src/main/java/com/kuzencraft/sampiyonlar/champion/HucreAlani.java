package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * <b>Hücre kümesi olarak zemin alanı</b> (Parti 24; LoL: Viego'nun Ecel Yolu sisi): daire / dikdörtgenle anlatılamayan,
 * arazinin şeklini izleyen alanlar için. Alan, yürünebilir zemin sütunlarının (1×1 blok hücre) kümesidir; her hücrenin
 * zemin yüksekliği, başladığı ve bittiği an vardır (alan zamanla yayılabilir). Hesap <b>bir kez</b>, alan kurulurken
 * yapılır; "içinde mi" sorusu ({@link #icinde}) ve görsel ({@link #karolar}) aynı kümeyi okur.
 *
 * <h2>Yapı taşları</h2>
 * <ul>
 *   <li>{@link #yol}: bir noktadan bir yöne zeminde yürüyen çizgi; yürünemeyen sütuna (duvar, uçurum) çarpınca durur.</li>
 *   <li>{@link #koridor}: yolun iki yanına belli genişlikte şerit; yalnız yoldan yürüyerek ulaşılan hücreler (duvarın
 *       öbür yüzüne geçmez).</li>
 *   <li>{@link #sar}: yolun çarptığı <b>arazi parçasının</b> çevresi. Çarpma noktasından iki yöne, duvara bitişik
 *       hücreler boyunca (köşe ve girintileri izleyerek) yayılır; iki kol parçanın arkasında buluşunca durur (LoL
 *       {@code WallFollowMovement}: {@code mStopHalfwayAround}). Kollar duvarın içinden geçmez: arka yüze ancak
 *       çevresinden dolaşarak, yol uzunluğu kadar sonra ulaşır.</li>
 * </ul>
 * "Duvar" = bu hesap için yürünemeyen sütun: komşusunun zemininden {@code basamak} bloktan fazla yüksek / alçak ya da
 * üstünde durulacak boşluk yok. Vadi gerçek dünyaya kuruluysa alanın dışındaki sütun da duvardır. Vadi maskesi yalnız
 * haritanın dış hattını bilir (içerideki duvarları bilmez), o yüzden içerisi bloklardan okunur.
 */
public final class HucreAlani {
	/** Görsel karosu: {@link #karolar} hücreleri böyle öbekler; {@code bas} / {@code bitis} oyun zamanı (tick). */
	public record Karo(Vec3 merkez, double yaricap, long bas, long bitis) {}

	/**
	 * {@link #yol} sonucu.
	 * @param hucreler sırayla geçilen hücreler: {x, z, zemin y, baştan uzaklık (blok)}
	 * @param boy      gidilen yol (blok): çarptıysa çarpmaya kadar, yoksa menzil
	 * @param duvar    çarpılan duvar sütunu {x, z}; çarpmadıysa null
	 */
	public record Yol(Vec3 bas, double dx, double dz, List<double[]> hucreler, double boy, int[] duvar) {
		public boolean carpti() {
			return duvar != null;
		}

		/** Yolun bittiği nokta (çarpma noktası ya da menzil sonu), son hücrenin zemininde. */
		public Vec3 son() {
			double y = hucreler.isEmpty() ? bas.y : hucreler.get(hucreler.size() - 1)[2];
			return new Vec3(bas.x + dx * boy, y, bas.z + dz * boy);
		}
	}

	/** Yol taramasının adımı (blok): hücre atlamayacak kadar küçük. */
	private static final double ADIM = 0.25;
	private static final double CAPRAZ = Math.sqrt(2);
	private static final int[][] KOMSU8 = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

	private final ServerLevel level;
	private final double basamak;
	/** Hücre → {zemin y, başlangıç, bitiş}. */
	private final Map<Long, double[]> hucreler = new HashMap<>();
	/** Hesap boyunca sütun → zemin y (NaN = duvar): her sütun bir kez, ilk yaklaşılan yükseklikten ölçülür. */
	private final Map<Long, Double> zeminler = new HashMap<>();
	private boolean vadide;
	private long sonBitis;

	/** @param basamak yürünebilir sayılan en büyük zemin farkı (blok; komşu sütuna bundan fazla çıkılmaz / inilmez) */
	public HucreAlani(ServerLevel level, double basamak) {
		this.level = level;
		this.basamak = basamak;
	}

	public static long anahtar(int x, int z) {
		return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
	}

	// --- Zemin ---------------------------------------------------------------------------------------------------------------

	/** Sütunun yürünebilir zemini ({@code yRef}'e en çok basamak uzaklıkta, üstü oyuncu boyunca boş); yoksa NaN (duvar). */
	private double zemin(int x, int z, double yRef) {
		long k = anahtar(x, z);
		Double onceki = zeminler.get(k);
		if (onceki != null) return onceki;
		double y = Double.NaN;
		if (!vadide || com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.yatayIcinde(level, x + 0.5, z + 0.5)) {
			Vec3 yuzey = Hedefleme.zemin(level, new Vec3(x + 0.5, yRef, z + 0.5), basamak, basamak);
			if (yuzey != null && !Hedefleme.icinde(level, yuzey.add(0, 1.0, 0)) && !Hedefleme.icinde(level, yuzey.add(0, 1.7, 0))) y = yuzey.y;
		}
		zeminler.put(k, y);
		return y;
	}

	private boolean duvar(int x, int z, double yRef) {
		return Double.isNaN(zemin(x, z, yRef));
	}

	/** Çapraz adım iki duvarın köşesinden sızmasın: iki dik komşudan en az biri yürünebilir olmalı. */
	private boolean kosedenSizar(int x, int z, int ax, int az, double y) {
		return ax != 0 && az != 0 && duvar(x + ax, z, y) && duvar(x, z + az, y);
	}

	// --- Kurulum -------------------------------------------------------------------------------------------------------------

	/** {@code bas}'tan yatay {@code yon}'e doğru zeminde en çok {@code menzil} blok giden yol; duvara çarpınca durur. */
	public Yol yol(Vec3 bas, Vec3 yon, double menzil) {
		double n = Math.sqrt(yon.x * yon.x + yon.z * yon.z);
		double dx = n < 1.0E-6 ? 0 : yon.x / n, dz = n < 1.0E-6 ? 1 : yon.z / n;
		vadide = com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.yatayIcinde(level, bas.x, bas.z);
		Vec3 ayak = Hedefleme.zemin(level, bas.add(0, 0.2, 0), 0.5, 4.0); // zıplarken atıldıysa altındaki zemin
		double y = ayak != null ? ayak.y : bas.y;
		int cx = Mth.floor(bas.x), cz = Mth.floor(bas.z);
		zeminler.put(anahtar(cx, cz), y);
		List<double[]> gecilen = new ArrayList<>();
		gecilen.add(new double[] {cx, cz, y, 0});
		double boy = menzil;
		int[] carpilan = null;
		for (double t = ADIM; t <= menzil; t += ADIM) {
			int x = Mth.floor(bas.x + dx * t), z = Mth.floor(bas.z + dz * t);
			if (x == cx && z == cz) continue;
			double f = zemin(x, z, y);
			if (Double.isNaN(f)) {
				boy = t;
				carpilan = new int[] {x, z};
				break;
			}
			cx = x;
			cz = z;
			y = f;
			gecilen.add(new double[] {x, z, f, t});
		}
		return new Yol(bas, dx, dz, gecilen, boy, carpilan);
	}

	/**
	 * Yolun iki yanına {@code yari} blok şerit. Hücre, merkezi yol doğrusuna {@code yari}'dan yakınsa ve yoldan
	 * yürünerek ulaşılıyorsa alana girer; yol üstündeki konumuna göre {@code t0 + uzaklık / hiz} anında başlar.
	 * @param hiz  yolun ilerleme hızı (blok/tick)
	 * @param sure her hücrenin ömrü (tick)
	 */
	public void koridor(Yol yol, double yari, long t0, double hiz, int sure) {
		ArrayDeque<double[]> kuyruk = new ArrayDeque<>(yol.hucreler);
		Set<Long> gorulen = new HashSet<>();
		for (double[] h : yol.hucreler) gorulen.add(anahtar((int) h[0], (int) h[1]));
		while (!kuyruk.isEmpty()) {
			double[] c = kuyruk.poll();
			int x = (int) c[0], z = (int) c[1];
			double px = x + 0.5 - yol.bas.x, pz = z + 0.5 - yol.bas.z;
			double t = Math.max(0, Math.min(yol.boy, px * yol.dx + pz * yol.dz));
			double ux = px - yol.dx * t, uz = pz - yol.dz * t;
			if (c.length < 4 && ux * ux + uz * uz > yari * yari) continue; // yolun kendi hücreleri (4 alanlı) hep içeride
			long bas = t0 + Math.round(t / Math.max(1.0E-3, hiz));
			ekle(x, z, c[2], bas, bas + sure);
			for (int i = 0; i < 4; i++) {
				int nx = x + KOMSU8[i][0], nz = z + KOMSU8[i][1];
				if (!gorulen.add(anahtar(nx, nz))) continue;
				double f = zemin(nx, nz, c[2]);
				if (!Double.isNaN(f)) kuyruk.add(new double[] {nx, nz, f});
			}
		}
	}

	/**
	 * Yolun çarptığı arazi parçasının çevresini sarar (çarpmadıysa etkisiz). Çarpma noktasından iki kol çıkar: yola göre
	 * soldaki en çok {@code solUzunluk}, sağdaki {@code sagUzunluk} blok, duvara bitişik hücreleri izleyerek gider; ikisi
	 * buluşunca durur. Her bitişik hücreden duvardan dışarı {@code serit} blok genişliğinde şerit açılır. Hücre,
	 * {@code tCarpma + (çarpmadan duvar boyunca uzaklık) / hiz} anında başlar.
	 * @param hiz  kolların duvar boyunca hızı (blok/tick)
	 * @param sure her hücrenin ömrü (tick)
	 */
	public void sar(Yol yol, double serit, double solUzunluk, double sagUzunluk, long tCarpma, double hiz, int sure) {
		if (yol.duvar == null || yol.hucreler.isEmpty()) return;
		double[] son = yol.hucreler.get(yol.hucreler.size() - 1);
		Set<Long> parca = new HashSet<>(), aday = new HashSet<>();
		parca.add(anahtar(yol.duvar[0], yol.duvar[1]));
		// 1) Duvara bitişik hücreler boyunca, çarpmadan uzaklığa göre: {x, z, y, uzaklık, taraf (-1 sol, +1 sağ, 0 başlangıç)}
		PriorityQueue<double[]> sira = new PriorityQueue<>(Comparator.comparingDouble((double[] a) -> a[3]));
		Map<Long, double[]> bitisik = new HashMap<>();
		sira.add(new double[] {son[0], son[1], son[2], 0, 0});
		while (!sira.isEmpty()) {
			double[] c = sira.poll();
			int x = (int) c[0], z = (int) c[1];
			if (bitisik.putIfAbsent(anahtar(x, z), c) != null) continue;
			for (int[] k : KOMSU8) {
				int nx = x + k[0], nz = z + k[1];
				if (bitisik.containsKey(anahtar(nx, nz))) continue;
				double f = zemin(nx, nz, c[2]);
				if (Double.isNaN(f) || kosedenSizar(x, z, k[0], k[1], c[2]) || !parcayaBitisik(nx, nz, f, parca, aday)) continue;
				double taraf = c[4] != 0 ? c[4] : (-yol.dz * k[0] + yol.dx * k[1]) < 0 ? -1 : 1;
				double uzak = c[3] + (k[0] != 0 && k[1] != 0 ? CAPRAZ : 1);
				if (uzak > (taraf < 0 ? solUzunluk : sagUzunluk)) continue;
				sira.add(new double[] {nx, nz, f, uzak, taraf});
			}
		}
		// 2) Bitişik hücrelerden dışarı şerit: {x, z, y, duvardan uzaklık, çarpmadan uzaklık}
		PriorityQueue<double[]> disari = new PriorityQueue<>(Comparator.comparingDouble((double[] a) -> a[3]));
		for (double[] b : bitisik.values()) disari.add(new double[] {b[0], b[1], b[2], 0.5, b[3]});
		Set<Long> yerlesen = new HashSet<>();
		while (!disari.isEmpty()) {
			double[] c = disari.poll();
			int x = (int) c[0], z = (int) c[1];
			if (!yerlesen.add(anahtar(x, z))) continue;
			long bas = tCarpma + Math.round(c[4] / Math.max(1.0E-3, hiz));
			ekle(x, z, c[2], bas, bas + sure);
			for (int[] k : KOMSU8) {
				int nx = x + k[0], nz = z + k[1];
				if (yerlesen.contains(anahtar(nx, nz))) continue;
				double uzak = c[3] + (k[0] != 0 && k[1] != 0 ? CAPRAZ : 1);
				if (uzak > serit) continue;
				double f = zemin(nx, nz, c[2]);
				if (Double.isNaN(f) || kosedenSizar(x, z, k[0], k[1], c[2])) continue;
				disari.add(new double[] {nx, nz, f, uzak, c[4]});
			}
		}
	}

	/**
	 * (x, z) hücresi çarpılan arazi parçasına bitişik mi? Komşu duvar sütunu parçadaysa ya da parçaya değiyorsa (o zaman
	 * parçaya katılır) evet. Başka bir arazi parçasının duvarı aday olarak beklerken parça ona ulaşırsa sonradan katılır.
	 */
	private boolean parcayaBitisik(int x, int z, double y, Set<Long> parca, Set<Long> aday) {
		boolean bitisik = false;
		for (int[] k : KOMSU8) {
			int wx = x + k[0], wz = z + k[1];
			if (!duvar(wx, wz, y)) continue;
			long a = anahtar(wx, wz);
			if (parca.contains(a)) {
				bitisik = true;
			} else if (parcayaDeger(wx, wz, parca)) {
				parcayaKat(wx, wz, parca, aday);
				bitisik = true;
			} else {
				aday.add(a);
			}
		}
		return bitisik;
	}

	private static boolean parcayaDeger(int x, int z, Set<Long> parca) {
		for (int[] k : KOMSU8) if (parca.contains(anahtar(x + k[0], z + k[1]))) return true;
		return false;
	}

	private static void parcayaKat(int x, int z, Set<Long> parca, Set<Long> aday) {
		ArrayDeque<int[]> yigin = new ArrayDeque<>();
		yigin.push(new int[] {x, z});
		while (!yigin.isEmpty()) {
			int[] w = yigin.pop();
			long a = anahtar(w[0], w[1]);
			aday.remove(a);
			if (!parca.add(a)) continue;
			for (int[] k : KOMSU8) {
				if (aday.contains(anahtar(w[0] + k[0], w[1] + k[1]))) yigin.push(new int[] {w[0] + k[0], w[1] + k[1]});
			}
		}
	}

	private void ekle(int x, int z, double y, long bas, long bitis) {
		double[] h = hucreler.get(anahtar(x, z));
		if (h == null) {
			hucreler.put(anahtar(x, z), new double[] {y, bas, bitis});
		} else { // iki parça üst üste: erken başlayan, geç biten
			h[1] = Math.min(h[1], bas);
			h[2] = Math.max(h[2], bitis);
		}
		sonBitis = Math.max(sonBitis, bitis);
	}

	// --- Sorular -------------------------------------------------------------------------------------------------------------

	/** Nokta şu an alanın içinde mi: hücresi kümede, süresi işliyor ve zemine dikeyde {@code dikey} bloktan yakın. */
	public boolean icinde(Vec3 p, long simdi, double dikey) {
		double[] h = hucreler.get(anahtar(Mth.floor(p.x), Mth.floor(p.z)));
		return h != null && simdi >= h[1] && simdi < h[2] && Math.abs(p.y - h[0]) <= dikey;
	}

	/** Hücre kümede mi (zamandan bağımsız)? */
	public boolean hucreVar(int x, int z) {
		return hucreler.containsKey(anahtar(x, z));
	}

	public int boyut() {
		return hucreler.size();
	}

	/** Son hücrenin bittiği an (tick). */
	public long sonBitis() {
		return sonBitis;
	}

	/**
	 * Görsel için hücreleri {@code kenar}×{@code kenar} blokluk karolara öbekler: her karo, içindeki hücrelerin ortasında,
	 * hepsini örten bir dairedir; en erken hücresiyle başlar, en geç hücresiyle biter. Başlangıca göre sıralı döner.
	 */
	public List<Karo> karolar(int kenar) {
		int k = Math.max(1, kenar);
		Map<Long, List<long[]>> obek = new HashMap<>();
		for (long a : hucreler.keySet()) {
			int x = (int) (a >> 32), z = (int) a;
			obek.computeIfAbsent(anahtar(Math.floorDiv(x, k), Math.floorDiv(z, k)), b -> new ArrayList<>()).add(new long[] {x, z});
		}
		List<Karo> sonuc = new ArrayList<>();
		for (List<long[]> uyeler : obek.values()) {
			double mx = 0, mz = 0, my = 0;
			long bas = Long.MAX_VALUE, bitis = 0;
			for (long[] u : uyeler) {
				double[] h = hucreler.get(anahtar((int) u[0], (int) u[1]));
				mx += u[0] + 0.5;
				mz += u[1] + 0.5;
				my += h[0];
				bas = Math.min(bas, (long) h[1]);
				bitis = Math.max(bitis, (long) h[2]);
			}
			mx /= uyeler.size();
			mz /= uyeler.size();
			my /= uyeler.size();
			double r2 = 0;
			for (long[] u : uyeler) r2 = Math.max(r2, (u[0] + 0.5 - mx) * (u[0] + 0.5 - mx) + (u[1] + 0.5 - mz) * (u[1] + 0.5 - mz));
			sonuc.add(new Karo(new Vec3(mx, my, mz), Math.sqrt(r2) + 0.75, bas, bitis));
		}
		sonuc.sort(Comparator.comparingLong(Karo::bas));
		return sonuc;
	}
}

package com.kuzencraft.sampiyonlar.mac.yerlesim;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.kuzencraft.sampiyonlar.mac.HaritaTanimi;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Vadi maskesi (Ar-Ge 13, kullanıcı isteği 20 Kasım 2026: "haritayı mümkün olduğunca az bozalım"): gerçek dünyaya kurulan
 * Vadi'nin inşa edilen / temizlenen / korunan sütunları, <b>yerel</b> koordinatta. Ölçüm çerçevesi ({@link VadiYerlesimi#YEREL_ALAN},
 * yerel koordinatlar, {@code VadiNoktalari}) aynen kalır; maske onun içindeki, haritanın gerçek dış hattını izleyen sütun
 * kümesidir (boş iki köşe ve dış süs halkası dışarıda).
 * <p>
 * Kaynak: setin {@code data/sampiyonlar/vadi_haritasi/maske.bin}'i (harita tanımı), {@code araclar/vadi_maskesi.py} paketten bir kez üretir (kurallar
 * orada). İstemci ve sunucu aynı dosyayı okur. İki katman: 0 = maske, 1 = budama (kütüğü maskenin dışında kalan ağacın maskeye
 * taşan yaprakları: o sütunlarda zeminin üstündeki yaprak/kütük konmaz). Dosya yoksa maske = bütün kutu (eski davranış).
 * <p>
 * Ayrı Vadi boyutunda alan soruları maskeyi kullanmaz (boyutun tamamı Vadi); yalnız harita boyu ulti yolu
 * ({@link #yolBoyu}) orada da maskenin hattında biter.
 */
public final class VadiMaskesi {
	/**
	 * Varsayılan haritanın maskesi ({@link com.kuzencraft.sampiyonlar.mac.HaritaTanimi#maskeYolu}); tanım yoksa olmayan dosya.
	 * Haritasız sorular bu maskeyi kullanır; her sorunun haritalı hâli ({@code HaritaTanimi} ilk argüman) o haritanın maskesine
	 * bakar (gerçek dünyaya yerleşim: {@link VadiYerlesimi#tanim}; ulti yolu: seçili harita).
	 */
	public static final String KAYNAK = java.util.Objects.requireNonNullElse(com.kuzencraft.sampiyonlar.mac.HaritaTanimi.varsayilan().maskeYolu(),
			com.kuzencraft.sampiyonlar.mac.HaritaTanimi.KLASOR + "maske.bin");
	/** Uzaklık tablosunun kutunun dışına taştığı pay (kenar yamacından geniş). */
	public static final int PAY = 16;

	private static final class Veri {
		int x0, z0, w, h;
		boolean[] maske, budama;
		/** Genişletilmiş ızgarada (kutu + PAY) maskeye uzaklık ve en yakın maske sütunu (yoksa -1). */
		float[] uzaklik;
		int[] enYakin;
		int ex0, ez0, ew, eh;
		/** Dış hat halkaları (yerel blok köşeleri, sadeleştirilmiş). */
		List<double[][]> hat;
		int sayi;
		/** Genişletilmiş ızgarada sınır halkası ({@link #halkada}) ve halka sütunları (yerel {x, z} çiftleri, sıralı). */
		boolean[] halka;
		int[] halkaListesi;
	}

	private static volatile Veri veri;
	/** Ek haritaların maskeleri (kimlik → veri). Jar değişmez: sıfırlanmaz. */
	private static final java.util.Map<String, Veri> EKLER = new java.util.concurrent.ConcurrentHashMap<>();

	private VadiMaskesi() {}

	private static Veri veri() {
		Veri v = veri;
		if (v != null) return v;
		synchronized (VadiMaskesi.class) {
			if (veri == null) veri = yukle(KAYNAK, VadiYerlesimi.YEREL_ALAN);
			return veri;
		}
	}

	private static Veri veri(HaritaTanimi t) {
		if (t == null || t == HaritaTanimi.varsayilan()) return veri();
		return EKLER.computeIfAbsent(String.valueOf(t.kimlik()), k -> yukle(t.maskeYolu() == null ? "" : t.maskeYolu(), t.cerceve()));
	}

	/** Arka planda ısıtır (uzaklık tablosu ~onlarca ms). */
	public static void hazirla() {
		veri();
	}

	/** Haritanın maskesini ısıtır. */
	public static void hazirla(HaritaTanimi t) {
		veri(t);
	}

	// --- Sorular ---------------------------------------------------------------------------------------------------------

	/** Yerel sütun maskede mi (Vadi'nin parçası)? Kutunun dışı hayır. */
	public static boolean icinde(int lx, int lz) {
		return icinde(HaritaTanimi.varsayilan(), lx, lz);
	}

	/** {@link #icinde(int, int)}, verilen haritanın maskesiyle. */
	public static boolean icinde(HaritaTanimi t, int lx, int lz) {
		Veri v = veri(t);
		int x = lx - v.x0, z = lz - v.z0;
		return x >= 0 && z >= 0 && x < v.w && z < v.h && v.maske[z * v.w + x];
	}

	/**
	 * Harita boyu ultinin yolu: yerel (lx, lz)'den (dx, dz) yönünde giden çizgi maskeden ilk çıktığı yere (görünmez duvarın
	 * sütunu) kadar kaç blok gider? Maskenin dışında başlayan çizgi önce içeri girer, sonra çıkışta biter.
	 * Haritanın içindeki bariyerler (nexus halkası, yıkıntı, uçurum, kapı) sınır değildir.
	 *
	 * @return en çok {@code menzil}
	 */
	public static double yolBoyu(double lx, double lz, double dx, double dz, double menzil) {
		return yolBoyu(com.kuzencraft.sampiyonlar.mac.HaritaTanimi.varsayilan(), lx, lz, dx, dz, menzil);
	}

	/** {@link #yolBoyu(double, double, double, double, double)}, verilen haritanın maskesiyle (maçta: seçili harita). */
	public static double yolBoyu(HaritaTanimi harita, double lx, double lz, double dx, double dz, double menzil) {
		Veri v = veri(harita);
		boolean girdi = false;
		for (double t = 0; t < menzil; t += 0.4) {
			int x = (int) Math.floor(lx + dx * t) - v.x0, z = (int) Math.floor(lz + dz * t) - v.z0;
			if (x >= 0 && z >= 0 && x < v.w && z < v.h && v.maske[z * v.w + x]) girdi = true;
			else if (girdi) return t;
		}
		return menzil;
	}

	/** Bu maske sütununda zeminin üstündeki yaprak/kütük budanır mı? */
	public static boolean budanir(int lx, int lz) {
		return budanir(HaritaTanimi.varsayilan(), lx, lz);
	}

	public static boolean budanir(HaritaTanimi t, int lx, int lz) {
		Veri v = veri(t);
		int x = lx - v.x0, z = lz - v.z0;
		return x >= 0 && z >= 0 && x < v.w && z < v.h && v.budama[z * v.w + x];
	}

	/** Yerel sütunun maskeye uzaklığı (sütun merkezleri arası; maskede 0; tablonun dışında {@link Double#MAX_VALUE}). */
	public static double uzaklik(int lx, int lz) {
		return uzaklik(HaritaTanimi.varsayilan(), lx, lz);
	}

	public static double uzaklik(HaritaTanimi t, int lx, int lz) {
		Veri v = veri(t);
		int x = lx - v.ex0, z = lz - v.ez0;
		if (x < 0 || z < 0 || x >= v.ew || z >= v.eh) return Double.MAX_VALUE;
		float d = v.uzaklik[z * v.ew + x];
		return d == Float.MAX_VALUE ? Double.MAX_VALUE : d;
	}

	/** En yakın maske sütunu {lx, lz} (maskedeyse kendisi; {@link #PAY}'dan uzaksa null). */
	public static int[] enYakin(int lx, int lz) {
		return enYakin(HaritaTanimi.varsayilan(), lx, lz);
	}

	public static int[] enYakin(HaritaTanimi t, int lx, int lz) {
		Veri v = veri(t);
		int x = lx - v.ex0, z = lz - v.ez0;
		if (x < 0 || z < 0 || x >= v.ew || z >= v.eh) return null;
		int i = v.enYakin[z * v.ew + x];
		return i < 0 ? null : new int[] {v.ex0 + i % v.ew, v.ez0 + i / v.ew};
	}

	/**
	 * Sınır halkası sütunu mu: maskenin dışında, maskeye 8-komşu (köşeden de değen) ve dışarıyla bağlı (maskenin içinde
	 * kapalı kalan delik değil). Gerçek dünyaya kurulumda bu sütunlara görünmez bariyer konur ({@link VadiSiniri}): 8-komşuluk
	 * çapraz geçişi de kapatır, halka tek parça ve deliksizdir.
	 */
	public static boolean halkada(int lx, int lz) {
		return halkada(HaritaTanimi.varsayilan(), lx, lz);
	}

	public static boolean halkada(HaritaTanimi t, int lx, int lz) {
		Veri v = veri(t);
		int x = lx - v.ex0, z = lz - v.ez0;
		return x >= 0 && z >= 0 && x < v.ew && z < v.eh && v.halka[z * v.ew + x];
	}

	/** Halka sütunları, yerel {@code {x0, z0, x1, z1, ...}} (z sonra x sırasıyla). Paylaşılan dizi: değiştirme. */
	public static int[] halkaSutunlari() {
		return veri().halkaListesi;
	}

	public static int[] halkaSutunlari(HaritaTanimi t) {
		return veri(t).halkaListesi;
	}

	/** Maskedeki sütun sayısı. */
	public static int sutunSayisi() {
		return veri().sayi;
	}

	public static int sutunSayisi(HaritaTanimi t) {
		return veri(t).sayi;
	}

	/** Maskenin dış hattı: kapalı halkalar, yerel blok köşeleri {x, z} (çizim için sadeleştirilmiş, ≤ 1 blok sapma). */
	public static List<double[][]> disHat() {
		return veri().hat;
	}

	public static List<double[][]> disHat(HaritaTanimi t) {
		return veri(t).hat;
	}

	// --- Yükleme ----------------------------------------------------------------------------------------------------------

	private static Veri yukle(String kaynak, BoundingBox a) {
		long t0 = System.nanoTime();
		Veri v = new Veri();
		if (!maskeOku(v, kaynak)) tamKutu(v, a);
		for (boolean b : v.maske) if (b) v.sayi++;
		uzakliklar(v);
		halka(v);
		v.hat = hat(v);
		Sampiyonlar.LOGGER.info("VadiMaskesi ({}): {} sütun, {} halka, sınır halkası {} sütun ({} ms)", kaynak, v.sayi, v.hat.size(), v.halkaListesi.length / 2,
				(System.nanoTime() - t0) / 1_000_000);
		return v;
	}

	/** Maske dosyasını okur (maske + budama katmanı); okunamazsa false (log'a yazar). */
	private static boolean maskeOku(Veri v, String kaynak) {
		try (InputStream ham = VadiMaskesi.class.getResourceAsStream(kaynak)) {
			if (ham == null) throw new IOException("maske yok: " + kaynak);
			DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(ham));
			byte[] imza = new byte[4];
			in.readFully(imza);
			if (!"VMK1".equals(new String(imza, java.nio.charset.StandardCharsets.US_ASCII))) throw new IOException("bozuk maske");
			v.x0 = in.readInt();
			v.z0 = in.readInt();
			v.w = in.readInt();
			v.h = in.readInt();
			int katman = in.readInt();
			v.maske = bitler(in, v.w * v.h);
			v.budama = katman > 1 ? bitler(in, v.w * v.h) : new boolean[v.w * v.h];
			return true;
		} catch (IOException e) {
			Sampiyonlar.LOGGER.error("VadiMaskesi: {} okunamadı, bütün kutu kullanılıyor", kaynak, e);
			return false;
		}
	}

	/** Maske = bütün kutu (dosya yoksa; eski davranış). */
	private static void tamKutu(Veri v, BoundingBox a) {
		v.x0 = a.minX();
		v.z0 = a.minZ();
		v.w = a.getXSpan();
		v.h = a.getZSpan();
		v.maske = new boolean[v.w * v.h];
		Arrays.fill(v.maske, true);
		v.budama = new boolean[v.w * v.h];
	}

	private static boolean[] bitler(DataInputStream in, int n) throws IOException {
		byte[] b = new byte[(n + 7) / 8];
		in.readFully(b);
		boolean[] s = new boolean[n];
		for (int i = 0; i < n; i++) s[i] = (b[i >> 3] >> (i & 7) & 1) != 0;
		return s;
	}

	/** Kutu + PAY ızgarasında her sütunun maskeye uzaklığı ve en yakın maske sütunu (yakından uzağa sıralı ofsetlerle). */
	private static void uzakliklar(Veri v) {
		v.ex0 = v.x0 - PAY;
		v.ez0 = v.z0 - PAY;
		v.ew = v.w + 2 * PAY;
		v.eh = v.h + 2 * PAY;
		int n = v.ew * v.eh;
		v.uzaklik = new float[n];
		v.enYakin = new int[n];
		List<int[]> ofs = new ArrayList<>();
		for (int dz = -PAY; dz <= PAY; dz++)
			for (int dx = -PAY; dx <= PAY; dx++) if (dx * dx + dz * dz <= PAY * PAY) ofs.add(new int[] {dx, dz, dx * dx + dz * dz});
		ofs.sort((p, q) -> Integer.compare(p[2], q[2]));
		for (int z = 0; z < v.eh; z++) {
			for (int x = 0; x < v.ew; x++) {
				int i = z * v.ew + x;
				v.uzaklik[i] = Float.MAX_VALUE;
				v.enYakin[i] = -1;
				int lx = v.ex0 + x, lz = v.ez0 + z;
				for (int[] o : ofs) {
					int mx = lx + o[0] - v.x0, mz = lz + o[1] - v.z0;
					if (mx < 0 || mz < 0 || mx >= v.w || mz >= v.h || !v.maske[mz * v.w + mx]) continue;
					v.uzaklik[i] = (float) Math.sqrt(o[2]);
					v.enYakin[i] = (mz + v.z0 - v.ez0) * v.ew + (mx + v.x0 - v.ex0);
					break;
				}
			}
		}
	}

	/** Genişletilmiş ızgara hücresi (ex, ez) maskede mi? */
	private static boolean maskeE(Veri v, int ex, int ez) {
		return dolu(v, ex + v.ex0 - v.x0, ez + v.ez0 - v.z0);
	}

	/**
	 * Sınır halkası: genişletilmiş ızgaranın kenarından maskeye değmeden (8 yönde) ulaşılan dış sütunlardan maskeye 8-komşu
	 * olanlar. Maskenin içinde kalan delikler (dışarıyla bağı yok) halkaya girmez: oyun alanının ortasına bariyer konmaz.
	 */
	private static void halka(Veri v) {
		int n = v.ew * v.eh;
		boolean[] dis = new boolean[n];
		java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
		for (int z = 0; z < v.eh; z++) {
			for (int x = 0; x < v.ew; x++) {
				if ((x == 0 || z == 0 || x == v.ew - 1 || z == v.eh - 1) && !maskeE(v, x, z)) {
					dis[z * v.ew + x] = true;
					q.add(z * v.ew + x);
				}
			}
		}
		while (!q.isEmpty()) {
			int i = q.poll(), x = i % v.ew, z = i / v.ew;
			for (int dz = -1; dz <= 1; dz++) {
				for (int dx = -1; dx <= 1; dx++) {
					int nx = x + dx, nz = z + dz;
					if (nx < 0 || nz < 0 || nx >= v.ew || nz >= v.eh) continue;
					int k = nz * v.ew + nx;
					if (dis[k] || maskeE(v, nx, nz)) continue;
					dis[k] = true;
					q.add(k);
				}
			}
		}
		v.halka = new boolean[n];
		List<Integer> l = new ArrayList<>();
		for (int z = 0; z < v.eh; z++) {
			for (int x = 0; x < v.ew; x++) {
				if (!dis[z * v.ew + x]) continue;
				boolean komsu = false;
				for (int dz = -1; dz <= 1 && !komsu; dz++)
					for (int dx = -1; dx <= 1 && !komsu; dx++) komsu = maskeE(v, x + dx, z + dz);
				if (!komsu) continue;
				v.halka[z * v.ew + x] = true;
				l.add(v.ex0 + x);
				l.add(v.ez0 + z);
			}
		}
		v.halkaListesi = l.stream().mapToInt(Integer::intValue).toArray();
	}

	/**
	 * Dış hat: maske sütunlarının dışa bakan kenarları yönlü (içerisi solda) zincirlenir, halkalar Douglas-Peucker ile
	 * sadeleştirilir. Köşeleri blok sınırlarında (yerel).
	 */
	private static List<double[][]> hat(Veri v) {
		// Yönlü kenarlar: başlangıç köşesi → bitiş köşeleri (köşe anahtarı = x * 100003 + z)
		Map<Long, List<long[]>> kenar = new HashMap<>();
		for (int z = 0; z < v.h; z++) {
			for (int x = 0; x < v.w; x++) {
				if (!v.maske[z * v.w + x]) continue;
				int bx = v.x0 + x, bz = v.z0 + z;
				// Tek sütunun çevresi KD→KB→GB→GD→KD; her dış kenar aynı yönde (zincirler kapanır)
				if (!dolu(v, x, z - 1)) ekle(kenar, bx + 1, bz, bx, bz);
				if (!dolu(v, x - 1, z)) ekle(kenar, bx, bz, bx, bz + 1);
				if (!dolu(v, x, z + 1)) ekle(kenar, bx, bz + 1, bx + 1, bz + 1);
				if (!dolu(v, x + 1, z)) ekle(kenar, bx + 1, bz + 1, bx + 1, bz);
			}
		}
		List<double[][]> halkalar = new ArrayList<>();
		while (!kenar.isEmpty()) {
			long bas = kenar.keySet().iterator().next();
			List<double[]> l = new ArrayList<>();
			long k = bas;
			int guvenlik = 0;
			while (guvenlik++ < 1_000_000) {
				List<long[]> c = kenar.get(k);
				if (c == null || c.isEmpty()) break;
				long[] e = c.remove(c.size() - 1);
				if (c.isEmpty()) kenar.remove(k);
				l.add(new double[] {e[0], e[1]});
				k = anahtar((int) e[2], (int) e[3]);
				if (k == bas) break;
			}
			if (l.size() >= 3) halkalar.add(sadelestir(l, 1.0));
		}
		halkalar.sort((p, q) -> Integer.compare(q.length, p.length));
		return halkalar;
	}

	private static boolean dolu(Veri v, int x, int z) {
		return x >= 0 && z >= 0 && x < v.w && z < v.h && v.maske[z * v.w + x];
	}

	private static long anahtar(int x, int z) {
		return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
	}

	private static void ekle(Map<Long, List<long[]>> m, int x0, int z0, int x1, int z1) {
		m.computeIfAbsent(anahtar(x0, z0), k -> new ArrayList<>(1)).add(new long[] {x0, z0, x1, z1});
	}

	/** Kapalı halkayı sadeleştirir (Douglas-Peucker; halka iki uzak noktadan ikiye bölünür). */
	private static double[][] sadelestir(List<double[]> l, double eps) {
		int n = l.size();
		int uzak = 0;
		double enUzak = -1;
		for (int i = 0; i < n; i++) {
			double dx = l.get(i)[0] - l.get(0)[0], dz = l.get(i)[1] - l.get(0)[1];
			if (dx * dx + dz * dz > enUzak) {
				enUzak = dx * dx + dz * dz;
				uzak = i;
			}
		}
		boolean[] tut = new boolean[n + 1];
		List<double[]> kapali = new ArrayList<>(l);
		kapali.add(l.get(0));
		tut[0] = tut[uzak] = tut[n] = true;
		dp(kapali, 0, uzak, eps, tut);
		dp(kapali, uzak, n, eps, tut);
		List<double[]> s = new ArrayList<>();
		for (int i = 0; i < n; i++) if (tut[i]) s.add(kapali.get(i));
		return s.toArray(double[][]::new);
	}

	private static void dp(List<double[]> l, int a, int b, double eps, boolean[] tut) {
		if (b <= a + 1) return;
		double[] p = l.get(a), q = l.get(b);
		double dx = q[0] - p[0], dz = q[1] - p[1], boy = Math.hypot(dx, dz);
		int en = -1;
		double enD = eps;
		for (int i = a + 1; i < b; i++) {
			double[] r = l.get(i);
			double d = boy < 1e-9 ? Math.hypot(r[0] - p[0], r[1] - p[1]) : Math.abs(dx * (r[1] - p[1]) - dz * (r[0] - p[0])) / boy;
			if (d > enD) {
				enD = d;
				en = i;
			}
		}
		if (en < 0) return;
		tut[en] = true;
		dp(l, a, en, eps, tut);
		dp(l, en, b, eps, tut);
	}
}

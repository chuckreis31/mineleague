package com.kuzencraft.sampiyonlar.champion;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Görsel stil kimliklerinin ({@code STIL_*}) denetimi: şampiyon sınıfları sabitlerini kendi içinde, {@link StilAraligi}
 * ile bildirdikleri aralıkta tanımlar; ortak liste olmadığı için çakışmayı burası yakalar. {@link ChampionRegistry}
 * açılışta {@link #denetle} çağırır; kural bozulursa oyun (ve her test) açılmaz.
 * <ul>
 *   <li>{@code STIL_*} sabiti olan şampiyon sınıfı {@code @StilAraligi} taşır; sabitleri o aralıktadır.</li>
 *   <li>İki şampiyonun aralığı kesişmez; aralık {@link #ORTAK_SON}'dan sonra başlar.</li>
 *   <li>Hiçbir kimlik iki sabitte kullanılmaz.</li>
 *   <li>{@link GorselEfekt}'teki ortak stiller 1-{@link #ORTAK_SON} arasındadır ({@link #TARIHSEL_ORTAK} hariç): bunu
 *       {@link #ortakSorunlari} ölçer, {@code StilTest} koşar (açılışta bakılmaz: {@code GorselEfekt} sınıfını erken
 *       başlatıp tick dinleyicilerinin sırasını değiştirmesin).</li>
 * </ul>
 */
public final class StilDenetimi {
	private StilDenetimi() {}

	/** Ortak (şampiyona ait olmayan) stillerin son kimliği. */
	public static final int ORTAK_SON = 99;
	/** Aralık kuralından önce verilmiş, bir şampiyon aralığının içinde kalan ortak kimlikler (sayıları değişmesin diye yerinde). */
	private static final java.util.Set<Integer> TARIHSEL_ORTAK = java.util.Set.of(GorselEfekt.STIL_KULE_KAPALI);

	/** Bir şampiyonun stil aralığı (iki uç dahil). */
	public record Aralik(int bas, int son, Class<?> sahip) {
		public boolean icinde(int stil) {
			return stil >= bas && stil <= son;
		}
	}

	/** Sınıfın {@code @StilAraligi}'si; yoksa null. */
	public static Aralik aralik(Class<?> c) {
		StilAraligi a = c.getAnnotation(StilAraligi.class);
		return a == null ? null : new Aralik(a.value(), a.value() + a.boyut() - 1, c);
	}

	/** Sınıfın kendi tanımladığı {@code STIL_*} sabitleri (ad → kimlik). */
	public static Map<String, Integer> sabitler(Class<?> c) {
		Map<String, Integer> out = new java.util.LinkedHashMap<>();
		for (Field f : c.getDeclaredFields()) {
			if (!f.getName().startsWith("STIL_") || !Modifier.isStatic(f.getModifiers()) || f.getType() != int.class) continue;
			try {
				f.setAccessible(true);
				out.put(f.getName(), f.getInt(null));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("Stil sabiti okunamadı: " + c.getSimpleName() + "." + f.getName(), e);
			}
		}
		return out;
	}

	/**
	 * Kuralları denetler; bozuksa bütün sorunları sayan {@link IllegalStateException} atar.
	 * @return şampiyon aralıkları
	 */
	public static List<Aralik> denetle(Collection<? extends Class<?>> sampiyonSiniflari) {
		List<String> sorun = new ArrayList<>();
		Map<Integer, String> kimlikler = new HashMap<>();
		for (int d : TARIHSEL_ORTAK) kimlikler.put(d, "GorselEfekt (ortak stil)");
		List<Aralik> araliklar = new ArrayList<>();
		for (Class<?> c : sampiyonSiniflari) {
			Map<String, Integer> s = sabitler(c);
			Aralik a = aralik(c);
			String ad = c.getSimpleName();
			if (a == null) {
				if (!s.isEmpty()) sorun.add(ad + ": STIL_* sabiti var ama @StilAraligi yok");
				continue;
			}
			if (a.bas() <= ORTAK_SON || a.son() < a.bas()) {
				sorun.add(ad + ": @StilAraligi " + a.bas() + "-" + a.son() + " geçersiz (1-" + ORTAK_SON + " ortak stillere ayrılmıştır)");
			}
			for (Aralik o : araliklar) {
				if (a.bas() <= o.son() && o.bas() <= a.son()) {
					sorun.add(ad + " (" + a.bas() + "-" + a.son() + ") ile " + o.sahip().getSimpleName() + " (" + o.bas() + "-" + o.son()
							+ ") stil aralıkları çakışıyor");
				}
			}
			araliklar.add(a);
			for (Map.Entry<String, Integer> e : s.entrySet()) {
				if (!a.icinde(e.getValue())) {
					sorun.add(ad + "." + e.getKey() + " = " + e.getValue() + ": sınıfın aralığı (" + a.bas() + "-" + a.son() + ") dışında");
				}
				kimlikEkle(kimlikler, e.getValue(), ad + "." + e.getKey(), sorun);
			}
		}
		if (!sorun.isEmpty()) throw new IllegalStateException("Görsel stil kimlikleri hatalı (bkz. StilAraligi): " + String.join("; ", sorun));
		return araliklar;
	}

	/** {@link GorselEfekt}'teki ortak stillerin kural dışı olanları (boşsa sorun yok). {@code GorselEfekt} sınıfını başlatır. */
	public static List<String> ortakSorunlari() {
		List<String> sorun = new ArrayList<>();
		Map<Integer, String> kimlikler = new HashMap<>();
		for (Map.Entry<String, Integer> e : sabitler(GorselEfekt.class).entrySet()) {
			int d = e.getValue();
			if ((d < 1 || d > ORTAK_SON) && !TARIHSEL_ORTAK.contains(d)) {
				sorun.add("GorselEfekt." + e.getKey() + " = " + d + ": ortak stiller 1-" + ORTAK_SON
						+ " arasında olmalı (şampiyon stili şampiyon sınıfında tanımlanır)");
			}
			kimlikEkle(kimlikler, d, "GorselEfekt." + e.getKey(), sorun);
		}
		return sorun;
	}

	private static void kimlikEkle(Map<Integer, String> kimlikler, int kimlik, String ad, List<String> sorun) {
		String onceki = kimlikler.putIfAbsent(kimlik, ad);
		if (onceki != null) sorun.add("stil kimliği " + kimlik + " iki sabitte: " + onceki + " ve " + ad);
	}
}

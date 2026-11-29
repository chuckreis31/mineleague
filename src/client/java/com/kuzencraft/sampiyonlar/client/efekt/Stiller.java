package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.PaketTarama;
import com.kuzencraft.sampiyonlar.champion.StilDenetimi;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * Stil kimliği → çizici kaydı. Liste dosyası yok (paralel dallar çakışmasın, Ar-Ge 8 D4): {@code client/efekt/stil/}
 * paketindeki her {@link StilCizici} açılışta bulunur ve {@link StilSahibi} ile bildirdiği şampiyonun kimlik aralığına
 * ({@code @StilAraligi}) kaydedilir. Yeni şampiyonun görselleri = o pakette yeni bir sınıf; başka dosyaya dokunulmaz.
 * Hiçbir aralığa düşmeyen kimlik (ortak stiller, 1-99) {@link #ORTAK} ile çizilir.
 */
public final class Stiller {
	private static final String PAKET = "com.kuzencraft.sampiyonlar.client.efekt.stil";
	/** Şampiyona ait olmayan stiller ve varsayılan görünümler ({@link Efektler}'deki {@code ortak} yöntemleri). */
	public static final StilCizici ORTAK = new StilCizici();

	private record Kayit(StilDenetimi.Aralik aralik, StilCizici cizici) {}

	private static List<Kayit> kayitlar = List.of();

	private Stiller() {}

	public static void init() {
		List<Kayit> yeni = new ArrayList<>();
		for (Class<?> c : PaketTarama.siniflar(PAKET, Stiller.class.getClassLoader())) {
			if (!StilCizici.class.isAssignableFrom(c) || Modifier.isAbstract(c.getModifiers())) continue;
			StilSahibi sahip = c.getAnnotation(StilSahibi.class);
			if (sahip == null || sahip.value().length == 0) {
				throw new IllegalStateException(c.getSimpleName() + ": @StilSahibi yok (hangi şampiyonun stillerini çiziyor?)");
			}
			StilCizici cizici;
			try {
				cizici = (StilCizici) c.getDeclaredConstructor().newInstance();
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("Stil çizicisi oluşturulamadı: " + c.getName(), e);
			}
			for (Class<? extends Champion> s : sahip.value()) {
				StilDenetimi.Aralik a = StilDenetimi.aralik(s);
				if (a == null) throw new IllegalStateException(c.getSimpleName() + ": " + s.getSimpleName() + " sınıfında @StilAraligi yok");
				for (Kayit k : yeni) {
					if (a.bas() <= k.aralik().son() && k.aralik().bas() <= a.son()) {
						throw new IllegalStateException("Aynı stil aralığını iki çizici çiziyor (" + a.bas() + "-" + a.son() + "): "
								+ k.cizici().getClass().getSimpleName() + " ve " + c.getSimpleName());
					}
				}
				yeni.add(new Kayit(a, cizici));
			}
		}
		if (yeni.isEmpty()) throw new IllegalStateException("Hiç stil çizicisi bulunamadı (" + PAKET + ")");
		kayitlar = List.copyOf(yeni);
	}

	/** Bu stil kimliğini çizen çizici; şampiyon aralığında değilse {@link #ORTAK}. Efekt oluşurken bir kez sorulur. */
	public static StilCizici bul(int stil) {
		for (Kayit k : kayitlar) {
			if (k.aralik().icinde(stil)) return k.cizici();
		}
		return ORTAK;
	}

	/** Kayıtlı çizici (aralık) sayısı (testler için). */
	public static int sayi() {
		return kayitlar.size();
	}
}

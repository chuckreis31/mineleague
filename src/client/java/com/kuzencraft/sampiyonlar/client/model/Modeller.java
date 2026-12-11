package com.kuzencraft.sampiyonlar.client.model;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.PaketTarama;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Şampiyon kimliği → 3B model kaydı. Liste dosyası yok (paralel dallar çakışmasın, Ar-Ge 8 D4): {@code client/model/sampiyon/}
 * paketindeki her {@link ModelTanimi} açılışta bulunur, {@link ModelSahibi} ile bildirdiği şampiyona kaydedilir. Yeni
 * şampiyonun modeli = o pakette yeni bir sınıf + {@code araclar/model/<id>.py}; başka dosyaya dokunulmaz.
 * <p>Modeli olmayan şampiyon düz oyuncu modeli + skinle çizilir (eski davranış).
 */
public final class Modeller {
	private static final String PAKET = "com.kuzencraft.sampiyonlar.client.model.sampiyon";

	private static Map<String, ModelKaydi> kayitlar = Map.of();
	/** Ölçüm (ModelOlcumTest) için: true iken hiçbir şampiyonun modeli yokmuş gibi çizilir. Oyunda hep false. */
	public static volatile boolean kapali;

	private Modeller() {}

	/** İstemci açılışında bir kez ({@code SampiyonlarClient}); {@code ChampionRegistry} dolu olmalı. */
	public static void init() {
		// Ortak kitaplığın süreleri veride mi (kimse bağlamamış olsa da yazım hatası açılışta çıksın)
		for (Klip k : Klipler.HEPSI) Baglama.klipSuresi("ortak", null, k);
		Map<String, ModelKaydi> yeni = new HashMap<>();
		for (Class<?> c : PaketTarama.siniflar(PAKET, Modeller.class.getClassLoader())) {
			if (!ModelTanimi.class.isAssignableFrom(c) || Modifier.isAbstract(c.getModifiers())) continue;
			ModelSahibi sahip = c.getAnnotation(ModelSahibi.class);
			if (sahip == null) throw new IllegalStateException(c.getSimpleName() + ": @ModelSahibi yok (hangi şampiyonun modeli?)");
			String id = kimlik(sahip.value());
			if (id == null) throw new IllegalStateException(c.getSimpleName() + ": " + sahip.value().getSimpleName() + " kayıtlı bir şampiyon değil");
			if (yeni.containsKey(id)) throw new IllegalStateException("Aynı şampiyona iki model: " + id + " (" + c.getSimpleName() + ")");
			ModelKurucu k = new ModelKurucu(id);
			try {
				((ModelTanimi) c.getDeclaredConstructor().newInstance()).kur(k);
				yeni.put(id, k.bitir());
			} catch (ReflectiveOperationException | RuntimeException e) {
				throw new IllegalStateException("Şampiyon modeli kurulamadı: " + c.getSimpleName() + " (" + e.getMessage() + ")", e);
			}
		}
		kayitlar = Map.copyOf(yeni);
		Sampiyonlar.LOGGER.info("3B şampiyon modelleri: {}", kayitlar.size());
	}

	private static @Nullable String kimlik(Class<? extends Champion> sinif) {
		for (Champion c : ChampionRegistry.all()) {
			if (c.getClass() == sinif) return c.id();
		}
		return null;
	}

	public static @Nullable ModelKaydi get(@Nullable String sampiyon) {
		return sampiyon == null || kapali ? null : kayitlar.get(sampiyon);
	}

	/** Bu varlığın (oyuncu / bot) seçili şampiyonunun modeli (görünüş bayrağına göre biçimi); yoksa null. */
	public static @Nullable ModelKaydi get(Entity e) {
		ModelKaydi k = get(com.kuzencraft.sampiyonlar.champion.KitOdunc.gorunum(e)); // ödünç kit: ele geçirilen şampiyonun bedeni
		return k == null ? null : k.bicim(com.kuzencraft.sampiyonlar.champion.ModelBayraklari.deger(e)); // dönüşümlü: ikinci form
	}

	/** Görünen modelin boyu (blok, ölçeksiz); modeli yoksa ya da oyuncu boyundaysa 0. */
	public static float boy(Entity e) {
		ModelKaydi k = get(e);
		return k == null ? 0 : k.boy;
	}

	/** Modeli olan şampiyonlar (önizleme, testler). */
	public static Collection<String> kimlikler() {
		return Collections.unmodifiableSet(kayitlar.keySet());
	}

	public static int sayi() {
		return kayitlar.size();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("Modeller.kapali", () -> kapali = false); } // sıfırlama defteri
}

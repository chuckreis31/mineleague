package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Şampiyon kaydı. Liste dosyası yok (paralel dallar çakışmasın diye): {@code champion/champions/} paketindeki her somut
 * {@link Champion} alt sınıfı açılışta bulunur ve {@link KayitSirasi} numarasına (eşitse kimliğe) göre sıralanır.
 * Yeni şampiyon = o pakette {@code @KayitSirasi(n)} taşıyan yeni sınıf; başka dosyaya dokunulmaz.
 */
public final class ChampionRegistry {
	public record Dinleyici(Champion sampiyon, String etiket) {}

	private static final String PAKET = "com.kuzencraft.sampiyonlar.champion.champions";
	private static final Map<String, Champion> SAMPIYONLAR = new LinkedHashMap<>();
	private static final List<Dinleyici> HERHANGI_HASAR = new ArrayList<>();
	private static final List<Dinleyici> OLDU = new ArrayList<>();

	private ChampionRegistry() {}

	public static void init() {
		List<Champion> bulunan = new ArrayList<>();
		List<Class<?>> siniflar = siniflariBul();
		for (Class<?> c : siniflar) {
			try {
				bulunan.add((Champion) c.getDeclaredConstructor().newInstance());
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("Şampiyon oluşturulamadı: " + c.getName(), e);
			}
		}
		StilDenetimi.denetle(siniflar); // görsel stil kimlikleri: aralık dışı / çakışan sabit varsa açılma
		bulunan.sort(Comparator.comparingInt(ChampionRegistry::sira).thenComparing(Champion::id));
		SAMPIYONLAR.clear();
		for (Champion c : bulunan) {
			if (SAMPIYONLAR.containsKey(c.id())) throw new IllegalStateException("Aynı şampiyon kimliği iki sınıfta: " + c.id());
			kaydet(c);
		}
		if (SAMPIYONLAR.isEmpty()) throw new IllegalStateException("Hiç şampiyon bulunamadı (" + PAKET + ")");
		dinleyicileriYenile();
	}

	private static int sira(Champion c) {
		KayitSirasi k = c.getClass().getAnnotation(KayitSirasi.class);
		if (k == null) {
			Sampiyonlar.LOGGER.warn("{}: @KayitSirasi yok, listenin sonuna kondu", c.getClass().getSimpleName());
			return Integer.MAX_VALUE;
		}
		return k.value();
	}

	/** Paketteki somut şampiyon sınıfları ({@link PaketTarama}). */
	private static List<Class<?>> siniflariBul() {
		List<Class<?>> out = new ArrayList<>();
		for (Class<?> c : PaketTarama.siniflar(PAKET, ChampionRegistry.class.getClassLoader())) {
			if (Champion.class.isAssignableFrom(c) && !Modifier.isAbstract(c.getModifiers())) out.add(c);
		}
		return out;
	}

	private static void kaydet(Champion c) {
		SAMPIYONLAR.put(c.id(), c);
	}

	/** Yalnız testler için: sahte şampiyon ekler (SaglamlikTest); {@link #testKaldir} ile çıkarılmalı. */
	public static void testKaydet(Champion c) {
		kaydet(c);
		dinleyicileriYenile();
	}

	public static void testKaldir(String id) {
		SAMPIYONLAR.remove(id);
		dinleyicileriYenile();
	}

	public static Champion get(String id) {
		return id == null ? null : SAMPIYONLAR.get(id);
	}

	public static Collection<Champion> all() {
		return SAMPIYONLAR.values();
	}

	/** {@link Champion#herhangiHasar} metodunu ezen şampiyonlar (önceden hesaplı {@code HataKalkani} etiketiyle). */
	public static List<Dinleyici> herhangiHasarDinleyicileri() {
		return Collections.unmodifiableList(HERHANGI_HASAR);
	}

	/** {@link Champion#oldu} metodunu ezen şampiyonlar (önceden hesaplı {@code HataKalkani} etiketiyle). */
	public static List<Dinleyici> olduDinleyicileri() {
		return Collections.unmodifiableList(OLDU);
	}

	private static void dinleyicileriYenile() {
		try {
			Champion.class.getMethod("herhangiHasar", LivingEntity.class, DamageSource.class, float.class);
			Champion.class.getMethod("oldu", LivingEntity.class, DamageSource.class);
		} catch (NoSuchMethodException e) {
			throw new IllegalStateException("Champion dinleyici imzaları değişti", e);
		}
		HERHANGI_HASAR.clear();
		OLDU.clear();
		for (Champion c : SAMPIYONLAR.values()) {
			try {
				if (c.getClass().getMethod("herhangiHasar", LivingEntity.class, DamageSource.class, float.class).getDeclaringClass() != Champion.class) {
					HERHANGI_HASAR.add(new Dinleyici(c, c.id() + ".herhangiHasar"));
				}
				if (c.getClass().getMethod("oldu", LivingEntity.class, DamageSource.class).getDeclaringClass() != Champion.class) {
					OLDU.add(new Dinleyici(c, c.id() + ".oldu"));
				}
			} catch (NoSuchMethodException e) {
				throw new IllegalStateException("Şampiyon dinleyicisi denetlenemedi: " + c.id(), e);
			}
		}
	}
}

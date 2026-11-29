package com.kuzencraft.sampiyonlar.mac.kalkan;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/**
 * Vadi kalkanı §1: ek yuva modlarının (takı/aksesuar yuvaları) içerikleri de kasaya. <b>Yumuşak bağımlılık:</b> derleme
 * bağımlılığı yok; kaynak sınıfları yalnız mod yüklüyse oluşturulur ({@code FabricLoader.isModLoaded}) ve modun herkese açık
 * API'sine yansımayla (reflection) erişir. Böylece mod yoksa hiçbir sınıfı yüklenmez, sürümü değişince de derleme bozulmaz;
 * API bulunamazsa kaynak bir kez uyarıp kapanır (eşyalar o zaman ek yuvada kalır).
 * <ul>
 *   <li>{@link TrinketsYuvalari}: Trinkets ({@code dev.emi.trinkets}) ve 26.x'teki devamı Trinkets Updated
 *       ({@code eu.pb4.trinkets}; mod kimliği {@code trinkets_updated}, {@code trinkets}'i sağlar), kozmetik yuvalar dahil.</li>
 *   <li>{@link AccessoriesYuvalari}: Accessories ({@code io.wispforest.accessories}), kozmetik yuvalar dahil.</li>
 * </ul>
 * Yeni bir yuva modu = yeni {@link Kaynak} + {@link #KAYNAKLAR}'a mod kimliğiyle bir satır.
 */
public final class EkYuvalar {
	private EkYuvalar() {}

	/** Bir yuva grubu (kap): boyut, oku, yaz. */
	public interface Kap {
		int boyut();

		ItemStack al(int i);

		void koy(int i, ItemStack s);
	}

	/** Bir ek yuva modu. Anahtarlar kalıcıdır (kasaya yazılır): aynı yuva her seferinde aynı anahtarı almalı. */
	interface Kaynak {
		String ad();

		Map<String, Kap> kaplar(ServerPlayer p) throws ReflectiveOperationException;
	}

	private static final List<Kaynak> KAYNAKLAR = new ArrayList<>();
	private static boolean kuruldu;

	/** Sahte ek yuva modunun adı (test kancası {@link #testKaynagi}). */
	public static final String TEST_KAYNAK = "hatali_mod";
	/**
	 * Test kancası: sahte ek yuva modu (KalkanTest "hata atan kap": okurken/yazarken hata atan kaplar), {@link #TEST_KAYNAK}
	 * adıyla gerçek kaynakların ardına eklenir. Oyunda hep null.
	 */
	public static Function<ServerPlayer, Map<String, Kap>> testKaynagi;

	private static synchronized List<Kaynak> kaynaklar() {
		if (!kuruldu) {
			kuruldu = true;
			FabricLoader l = FabricLoader.getInstance();
			if (l.isModLoaded("trinkets")) kur("trinkets", TrinketsYuvalari::new);
			if (l.isModLoaded("accessories")) kur("accessories", AccessoriesYuvalari::new);
		}
		return KAYNAKLAR;
	}

	@FunctionalInterface
	private interface Kurucu {
		Kaynak kur() throws ReflectiveOperationException;
	}

	private static void kur(String mod, Kurucu k) {
		try {
			KAYNAKLAR.add(k.kur());
			Sampiyonlar.LOGGER.info("Vadi kalkanı: {} yuvaları kasaya alınacak", mod);
		} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
			Sampiyonlar.LOGGER.warn("Vadi kalkanı: {} yüklü ama API'si tanınmadı, yuvaları kasaya alınmayacak ({})", mod, e.toString());
		}
	}

	/** Yüklü ek yuva modlarının bütün kapları: {@code <kaynak>/<anahtar>} → kap. Hata veren kaynak atlanır. */
	public static Map<String, Kap> hepsi(ServerPlayer p) {
		if (!KalkanAyarlari.ekYuvalar()) return Map.of();
		Map<String, Kap> m = new LinkedHashMap<>();
		for (Kaynak k : kaynaklar()) {
			try {
				k.kaplar(p).forEach((anahtar, kap) -> m.put(k.ad() + "/" + anahtar, kap));
			} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
				KalkanHatasi.bildir(p, "ek yuva okuma", k.ad(), e);
			}
		}
		Function<ServerPlayer, Map<String, Kap>> test = testKaynagi;
		if (test != null) {
			try {
				test.apply(p).forEach((anahtar, kap) -> m.put(TEST_KAYNAK + "/" + anahtar, kap));
			} catch (RuntimeException e) {
				KalkanHatasi.bildir(p, "ek yuva okuma", TEST_KAYNAK, e);
			}
		}
		return m;
	}

	/** {@code <kaynak>/<anahtar>} anahtarının kaynak (mod) adı: hata logu için. */
	static String kaynakAdi(String anahtar) {
		int i = anahtar.indexOf('/');
		return i > 0 ? anahtar.substring(0, i) : anahtar;
	}

	/** Yüklü (API'si tanınmış) ek yuva kaynaklarının adları (rapor, test). */
	public static List<String> kaynakAdlari() {
		return kaynaklar().stream().map(Kaynak::ad).toList();
	}

	// --- Yansıma yardımcıları --------------------------------------------------------------------------------------------

	/** Herkese açık metot (arayüzden gelen de; sınıf herkese açık değilse erişim açılır). */
	static Object cagir(Object o, String ad, Object... arg) throws ReflectiveOperationException {
		for (Method m : o.getClass().getMethods()) {
			if (m.getName().equals(ad) && m.getParameterCount() == arg.length) {
				try {
					m.setAccessible(true);
				} catch (RuntimeException ignored) {
					// modül kısıtı: herkese açık arayüz metodu yine çağrılabilir
				}
				return m.invoke(o, arg);
			}
		}
		throw new NoSuchMethodException(o.getClass().getName() + "." + ad);
	}

	static boolean metotVar(Object o, String ad, int parametre) {
		for (Method m : o.getClass().getMethods()) {
			if (m.getName().equals(ad) && m.getParameterCount() == parametre) return true;
		}
		return false;
	}

	/** Vanilya {@link Container} kabı (ek yuva modlarının yuvaları Container uygular). */
	static Kap kap(Container c) {
		return new Kap() {
			@Override
			public int boyut() {
				return c.getContainerSize();
			}

			@Override
			public ItemStack al(int i) {
				return c.getItem(i);
			}

			@Override
			public void koy(int i, ItemStack s) {
				c.setItem(i, s);
				c.setChanged();
			}
		};
	}

	/** Trinkets / Trinkets Updated: grup → yuva → {@code TrinketInventory} (Container). */
	static final class TrinketsYuvalari implements Kaynak {
		private final Method erisim;
		private final boolean secenekli;

		TrinketsYuvalari() throws ReflectiveOperationException {
			Method m;
			boolean opt;
			try {
				m = Class.forName("eu.pb4.trinkets.api.TrinketsApi").getMethod("getAttachment", net.minecraft.world.entity.LivingEntity.class);
				opt = false;
			} catch (ClassNotFoundException e) {
				m = Class.forName("dev.emi.trinkets.api.TrinketsApi").getMethod("getTrinketComponent", net.minecraft.world.entity.LivingEntity.class);
				opt = true;
			}
			erisim = m;
			secenekli = opt;
		}

		@Override
		public String ad() {
			return "trinkets";
		}

		@Override
		public Map<String, Kap> kaplar(ServerPlayer p) throws ReflectiveOperationException {
			Object bilesen = erisim.invoke(null, p);
			if (secenekli) bilesen = bilesen instanceof java.util.Optional<?> o ? o.orElse(null) : null;
			if (bilesen == null) return Map.of();
			Map<String, Kap> m = new LinkedHashMap<>();
			for (Map.Entry<?, ?> grup : ((Map<?, ?>) cagir(bilesen, "getInventory")).entrySet()) {
				for (Map.Entry<?, ?> yuva : ((Map<?, ?>) grup.getValue()).entrySet()) {
					if (!(yuva.getValue() instanceof Container c)) continue;
					String anahtar = grup.getKey() + "/" + yuva.getKey();
					m.put(anahtar, kap(c));
					// Trinkets Updated: kozmetik yuvalar aynı envanterde ayrı dizi
					if (metotVar(c, "getCosmeticItem", 1) && metotVar(c, "setCosmeticItem", 2)) m.put(anahtar + "#kozmetik", kozmetik(c));
				}
			}
			return m;
		}

		private static Kap kozmetik(Container c) {
			return new Kap() {
				@Override
				public int boyut() {
					return c.getContainerSize();
				}

				@Override
				public ItemStack al(int i) {
					try {
						return (ItemStack) cagir(c, "getCosmeticItem", i);
					} catch (ReflectiveOperationException e) {
						return ItemStack.EMPTY;
					}
				}

				@Override
				public void koy(int i, ItemStack s) {
					try {
						cagir(c, "setCosmeticItem", i, s);
					} catch (ReflectiveOperationException e) {
						throw new IllegalStateException(e);
					}
				}
			};
		}
	}

	/** Accessories: yuva adı → {@code AccessoriesContainer} → asıl ve kozmetik kap (Container). */
	static final class AccessoriesYuvalari implements Kaynak {
		private final Method erisim;

		AccessoriesYuvalari() throws ReflectiveOperationException {
			erisim = Class.forName("io.wispforest.accessories.api.AccessoriesCapability").getMethod("get", net.minecraft.world.entity.LivingEntity.class);
		}

		@Override
		public String ad() {
			return "accessories";
		}

		@Override
		public Map<String, Kap> kaplar(ServerPlayer p) throws ReflectiveOperationException {
			Object yetenek = erisim.invoke(null, p);
			if (yetenek == null) return Map.of();
			Map<String, Kap> m = new LinkedHashMap<>();
			for (Map.Entry<?, ?> en : ((Map<?, ?>) cagir(yetenek, "getContainers")).entrySet()) {
				Object kap = en.getValue();
				if (cagir(kap, "getAccessories") instanceof Container a) m.put(String.valueOf(en.getKey()), kap(a));
				if (metotVar(kap, "getCosmeticAccessories", 0) && cagir(kap, "getCosmeticAccessories") instanceof Container k) {
					m.put(en.getKey() + "#kozmetik", kap(k));
				}
			}
			return Collections.unmodifiableMap(m);
		}
	}

	static {
		MacDurumu.kanca("EkYuvalar.testKaynagi", () -> testKaynagi = null); // sıfırlama defteri (test kancası)
	}
}

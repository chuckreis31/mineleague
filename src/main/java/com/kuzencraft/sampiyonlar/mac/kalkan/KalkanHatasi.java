package com.kuzencraft.sampiyonlar.mac.kalkan;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Vadi kalkanının hata yalıtımı (Ar-Ge 15 F1): kalkana giriş/çıkış aşamaları başka modların koduna dokunur (ek yuva modu,
 * etki kaldırma kancası, öznitelik mixin'i). Oradan çıkan hata aşamayı yarıda keser ama eşyaları kaybettirmez (kasa her adımdan
 * önce yazılır, {@link Kalkan.Kayit}) ve maçı durdurmaz. Hata <b>bir kez</b> loglanır (aşama + mod + hata türü), suçlu mod
 * yığın izinden bulunur: ilk yabancı sınıfın modu ya da vanilya sınıfına eklenmiş mixin metodunun adındaki mod kimliği.
 */
public final class KalkanHatasi {
	private KalkanHatasi() {}

	/** Bir kez loglananlar: {@code aşama|mod|hata sınıfı}. */
	private static final Set<String> LOGLANAN = ConcurrentHashMap.newKeySet();
	/** Sınıf adı → mod kimliği (yığın izinde bulunan; yalnız hata yolunda dolar). */
	private static final Map<String, Optional<String>> SINIF_MODU = new ConcurrentHashMap<>();
	/** Testler için: yakalanan hata sayısı. */
	public static int yakalanan;
	/**
	 * Test kancası: adı geçen aşamada (virgülle: {@code "etki,stat"}; eşya kasasının ortası {@code "esya-orta"}) yapay hata
	 * atılır. Sunucunun aşama ortasında düşmesinin benzetimi (KalkanTest). Oyunda hep null.
	 */
	public static String testHatasi;

	/** Test kancası açıksa bu aşamada hata atar. */
	static void testNoktasi(String asama) {
		String h = testHatasi;
		if (h != null && Set.of(h.split(",")).contains(asama)) throw new IllegalStateException("Vadi kalkanı test hatası: " + asama);
	}

	/** Bu modun paketi: yığın izinde buna varılırsa hata bizimdir. */
	private static final String KENDI = "com.kuzencraft.sampiyonlar.";
	/** Minecraft, JDK ve yükleyici: suçlu aranırken atlanır (vanilya sınıfında mixin metodu adına bakılır). */
	private static final String[] ATLANAN = {"java.", "jdk.", "sun.", "com.sun.", "net.minecraft.", "com.mojang.", "net.fabricmc.",
			"org.spongepowered.", "com.llamalad7."};
	private static final Set<String> ATLANAN_MOD = Set.of("minecraft", "java", "fabricloader", "mixinextras", Sampiyonlar.MOD_ID);

	/** İşi çalıştırır; hata olursa loglar ({@link #bildir}) ve false döner. Kalkan işi sürer. */
	public static boolean calistir(ServerPlayer p, String asama, Runnable is) {
		try {
			is.run();
			return true;
		} catch (RuntimeException | LinkageError | StackOverflowError e) {
			bildir(p, asama, null, e);
			return false;
		}
	}

	/** @param kaynak hatanın kaynağı biliniyorsa (ek yuva modu adı), yoksa null: yığın izinden bulunur */
	static void bildir(ServerPlayer p, String asama, String kaynak, Throwable e) {
		yakalanan++;
		String mod = kaynak != null ? kaynak : modAdi(e);
		String oyuncu = p != null ? p.getScoreboardName() : "?";
		if (LOGLANAN.add(asama + "|" + mod + "|" + e.getClass().getName())) {
			Sampiyonlar.LOGGER.error("Vadi kalkanı: {} aşamasında hata (oyuncu {}, kaynak mod: {}). Eşyalar kasada ya da yerinde kaldı, maç sürüyor;"
					+ " aynı hata bir daha loglanmaz", asama, oyuncu, mod, e);
		} else {
			Sampiyonlar.LOGGER.debug("Vadi kalkanı: {} aşamasında yine hata ({}, {}): {}", asama, oyuncu, mod, e.toString());
		}
	}

	/** Testler için: bu kaynak modla bir hata loglandı mı? */
	public static boolean bildirildi(String mod) {
		return LOGLANAN.stream().anyMatch(a -> a.contains("|" + mod + "|"));
	}

	/**
	 * Hatanın çıktığı mod: kök nedenin yığın izinde atıldığı yerden aşağı ilk yabancı mod sınıfı ya da vanilya sınıfındaki mixin
	 * metodu. Önce kendi kodumuza varılırsa hata bizimdir ({@code sampiyonlar}; aşağıdaki çağıranlar suçlu değil). Bulunamazsa
	 * "bilinmiyor".
	 */
	static String modAdi(Throwable e) {
		Throwable kok = e;
		for (int i = 0; i < 20 && kok.getCause() != null && kok.getCause() != kok; i++) kok = kok.getCause();
		for (StackTraceElement f : kok.getStackTrace()) {
			String sinif = f.getClassName();
			if (sinif.startsWith(KENDI)) return Sampiyonlar.MOD_ID;
			if (atlanir(sinif)) {
				String m = mixinModu(f.getMethodName());
				if (m != null) return m;
				continue;
			}
			Optional<String> m = SINIF_MODU.computeIfAbsent(sinif, KalkanHatasi::siniftanMod);
			if (m.isPresent()) return m.get();
		}
		return "bilinmiyor";
	}

	private static boolean atlanir(String sinif) {
		for (String a : ATLANAN) if (sinif.startsWith(a)) return true;
		return false;
	}

	/** Fabric mixin'i vanilya sınıfına eklediği metodun adına mod kimliğini yazar: {@code handler$zza000$modkimligi$metot}. */
	private static String mixinModu(String metot) {
		if (metot.indexOf('$') < 0) return null;
		String[] parca = metot.split("\\$");
		for (int i = 1; i < parca.length; i++) {
			String id = parca[i];
			if (!id.isEmpty() && !ATLANAN_MOD.contains(id) && FabricLoader.getInstance().isModLoaded(id)) return id;
		}
		return null;
	}

	private static Optional<String> siniftanMod(String sinif) {
		String yol = sinif.replace('.', '/') + ".class";
		try {
			for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
				String id = mod.getMetadata().getId();
				if (ATLANAN_MOD.contains(id)) continue;
				if (mod.findPath(yol).isPresent()) return Optional.of(id);
			}
		} catch (RuntimeException ignored) {
			// mod dosya sistemi okunamadı: bilinmiyor
		}
		return Optional.empty();
	}

	static {
		MacDurumu.kanca("KalkanHatasi.yakalanan", () -> yakalanan = 0); // sıfırlama defteri (test kancası)
		MacDurumu.kanca("KalkanHatasi.testHatasi", () -> testHatasi = null);
		MacDurumu.sunucuDurunca("KalkanHatasi", LOGLANAN::clear); // dünya değişince aynı hata yine bir kez loglanır
	}
}

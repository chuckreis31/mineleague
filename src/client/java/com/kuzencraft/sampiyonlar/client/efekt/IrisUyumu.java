package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Iris (gölgelendirici) uyumu: modun kendi çizim boruları ({@link Ciz}, kalıp önizlemesi) Iris'e hangi gölgelendirici
 * programıyla çizileceği bildirilerek tanıtılır. Bildirilmezse gölgelendirici paketi açıkken Iris "Missing program ... in
 * override list" der ve bu çizimler görünmez (KuzenCraft denemesi, 20 Kasım 2026: kalıbın çerçevesi Complementary ile
 * hiç görünmedi). Yumuşak bağımlılık: Iris yüklü değilse hiçbir şey yapılmaz; API yansımayla çağrılır (derleme bağımlılığı yok).
 */
public final class IrisUyumu {
	private IrisUyumu() {}

	/** Program adları {@code net.irisshaders.iris.api.v0.IrisProgram} sabitleri. */
	public static final String PARLAK = "BEACON_BEAM", OPAK = "EMISSIVE_ENTITIES", SAYDAM = "ENTITIES_TRANSLUCENT";

	private static boolean denendi;
	private static Object api;
	private static Method ata;
	private static Class<? extends Enum> program;

	/** Boruyu Iris'e bildirir (Iris yoksa ya da API tanınmazsa sessizce geçer). */
	@SuppressWarnings({"unchecked", "rawtypes"})
	public static synchronized void bildir(RenderPipeline boru, String programAdi) {
		if (!denendi) {
			denendi = true;
			if (!FabricLoader.getInstance().isModLoaded("iris")) return;
			try {
				Class<?> apiSinifi = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				program = (Class<? extends Enum>) Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
				api = apiSinifi.getMethod("getInstance").invoke(null);
				ata = apiSinifi.getMethod("assignPipeline", RenderPipeline.class, program);
			} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
				Sampiyonlar.LOGGER.warn("Iris uyumu: API tanınmadı, modun efektleri gölgelendiriciyle görünmeyebilir ({})", e.toString());
				api = null;
			}
		}
		if (api == null) return;
		try {
			ata.invoke(api, boru, Enum.valueOf(program, programAdi));
			Sampiyonlar.LOGGER.debug("Iris uyumu: {} → {}", boru.getLocation(), programAdi);
		} catch (ReflectiveOperationException | RuntimeException e) {
			Sampiyonlar.LOGGER.warn("Iris uyumu: {} bildirilemedi ({})", boru.getLocation(), e.toString());
		}
	}
}

package com.kuzencraft.sampiyonlar.mac.kalkan;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.util.Optional;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Vadi kalkanı, blok etkileşimi katmanı ({@link KalkanAyari#BLOK_ETKILESIMI}; 21 Kasım geri bildirimi G3-7): maçta başka
 * modların sağ tık blok etkileşimleri çalışmaz, vanilya ve {@code sampiyonlar} etkileşimleri sürer. Genel kural, mod adına
 * özel kod yok:
 * <ul>
 *   <li><b>Yabancı dinleyiciler:</b> Fabric'in {@link UseBlockCallback} olayına kaydedilen her dinleyicinin sahibi kayıt anında
 *       bulunur ({@link #sar}, {@code mixin/KalkanOlayMixin}: kaydı yapan sınıfın dosyası hangi modun içinde). Sahibi
 *       vanilya / Fabric / {@code sampiyonlar} olmayan dinleyici sarılır: kalkan altındaki oyuncu için atlanır (PASS), olay
 *       vanilyanın kendi etkileşimine ve öbür dinleyicilere devam eder. Basamağa oturtma modları böyle çalışır.</li>
 *   <li><b>Yabancı bloklar:</b> ad alanı {@code minecraft} / {@code sampiyonlar} / {@code sunucu.izinliAdAlanlari} dışındaki
 *       bloğa kalkan altında sağ tıklanmaz (blok kendi davranışını vanilya yolundan çalıştırırdı).</li>
 * </ul>
 * Sahibi bulunamayan dinleyici (hiçbir modun dosyası değil) yabancı sayılır. Kayıtta karar yalnız sabit listeyle verilir
 * (sınıf ağır başka sınıf yüklemesin: başka modların başlatılması sırasında çağrılır); config izni çağrı anında sorulur.
 */
public final class BlokEtkilesimi {
	private BlokEtkilesimi() {}

	/** Kendi kaydedicisi: {@link #sar} başka modların başlatılması sırasında çağrılır, {@code Sampiyonlar} sınıfı yüklenmesin. */
	private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(Sampiyonlar.MOD_ID);

	/** Yabancı bloklar için olayın ilk aşaması (varsayılandan önce): yabancı dinleyiciler ve vanilya çalışmadan durdurur. */
	private static final Identifier ILK_ASAMA = Identifier.fromNamespaceAndPath(Sampiyonlar.MOD_ID, "kalkan_blok_etkilesimi");

	public static void init() {
		UseBlockCallback.EVENT.addPhaseOrdering(ILK_ASAMA, Event.DEFAULT_PHASE);
		UseBlockCallback.EVENT.register(ILK_ASAMA, (oyuncu, level, el, isabet) -> {
			if (!kalkanda(oyuncu)) return InteractionResult.PASS;
			Identifier blok = BuiltInRegistries.BLOCK.getKey(level.getBlockState(isabet.getBlockPos()).getBlock());
			String ad = blok.getNamespace();
			if (Identifier.DEFAULT_NAMESPACE.equals(ad) || KalkanAyarlari.modSerbest(ad)) return InteractionResult.PASS;
			Kalkan.engellendi(Kalkan.ENGELLENEN_ETKILESIM, ad, "blok etkileşimi: " + blok);
			return InteractionResult.FAIL;
		});
	}

	/** Bu oyuncu için yabancı blok etkileşimleri kapalı mı (kalkan altında, katman açık; yalnız sunucu)? */
	static boolean kalkanda(Player oyuncu) {
		return oyuncu instanceof ServerPlayer sp && KalkanAyari.katman(KalkanAyari.BLOK_ETKILESIMI) && Kalkan.kalkanda(sp);
	}

	/**
	 * Mixin kapısı (olaya kayıt anı): {@link UseBlockCallback} dinleyicisinin sahibi yabancı bir modsa kalkanlı sarmalayıcı
	 * döner, değilse dinleyicinin kendisi. Başka her olay türü dokunulmadan geçer.
	 */
	public static Object sar(Object dinleyici) {
		if (!(dinleyici instanceof UseBlockCallback asil)) return dinleyici;
		Class<?> kaydeden = kaydeden();
		String mod = kaydeden == null ? null : modu(kaydeden);
		if (guvenilir(mod)) return dinleyici;
		String sahip = mod != null ? mod : "?";
		String kimlik = sahip + " (" + (kaydeden == null ? "?" : kaydeden.getName()) + ")";
		LOG.info("[Vadi kalkanı] Yabancı blok etkileşimi dinleyicisi: {}; maçta kalkan altındaki oyuncu için atlanır", kimlik);
		return (UseBlockCallback) (oyuncu, level, el, isabet) -> {
			if (kalkanda(oyuncu) && !KalkanAyarlari.modSerbest(sahip)) {
				Kalkan.engellendi(Kalkan.ENGELLENEN_ETKILESIM, sahip, "blok etkileşimi dinleyicisi: " + kimlik);
				return InteractionResult.PASS;
			}
			return asil.interact(oyuncu, level, el, isabet);
		};
	}

	/** Olaya kaydı yapan sınıf: yığında olay sınıflarından (ve bu sınıftan) sonraki ilk çerçeve. */
	private static @Nullable Class<?> kaydeden() {
		return StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(s -> s.map(StackWalker.StackFrame::getDeclaringClass)
				.filter(c -> c != BlokEtkilesimi.class && !Event.class.isAssignableFrom(c) && !c.getName().startsWith("net.fabricmc.fabric.impl.base.event."))
				.findFirst().orElse(null));
	}

	/** Sınıf dosyası hangi modun içinde (yoksa null). İç içe (jar içinde jar) modlar da sayılır. */
	static @Nullable String modu(Class<?> c) {
		String yol = c.getName().replace('.', '/') + ".class";
		for (ModContainer m : FabricLoader.getInstance().getAllMods()) {
			try {
				Optional<?> p = m.findPath(yol);
				if (p.isPresent()) return m.getMetadata().getId();
			} catch (RuntimeException e) {
				// kökü okunamayan mod: atla
			}
		}
		return null;
	}

	/** Oyunun kendisi, Fabric ve bu mod: dinleyicileri hep çalışır. */
	static boolean guvenilir(@Nullable String mod) {
		if (mod == null) return false;
		return mod.equals("minecraft") || mod.equals("java") || mod.equals("fabricloader") || mod.equals("mixinextras")
				|| mod.equals(Sampiyonlar.MOD_ID) || mod.equals("fabric-api") || mod.startsWith("fabric-");
	}
}

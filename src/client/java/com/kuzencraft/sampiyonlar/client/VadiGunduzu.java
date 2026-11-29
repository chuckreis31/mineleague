package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Vadi alanında maçta gündüz (Ar-Ge 13 karar 4; kullanıcı, 21 Kasım 2026: maç yokken alan dünyanın gerçek saatini ve havasını
 * gösterir, üstünden uçarken gece birden gündüze dönmez): Vadi normal dünyaya kuruluyken <b>maç sürerken</b> ({@link Gorus#macta})
 * kamerası alanın içindeki oyuncunun <b>ekranında</b> gökyüzü, güneş/ay, yıldızlar ve ışık öğlen gibi çizilir; yağmur/kar/fırtına
 * görünmez ve duyulmaz. Dünya saati ve havası değişmez (sunucuya hiçbir şey gitmez), sunucudaki öbür oyuncular etkilenmez;
 * alandan çıkınca ya da maç bitince gerçek saat.
 * <p>Çizim düzeyinde iki kanca ({@code client/mixin}): {@code VadiGunduzSaatiMixin} istemcinin dünya saatini okuyan
 * {@code ClientClockManager.ClientClockInstance.totalTicks()}'i aynı günün öğlenine çevirir (gökyüzü, ışık, ay evresi hepsi
 * bu saatten zaman çizelgesiyle türer: tek kaynak); {@code VadiGunduzHavaMixin} istemci dünyasının yağmur düzeyini 0 yapar
 * (yağış, bulut/gök rengi, yağmur sesi). Saatin kendisi (sayaç) ilerlemeye devam eder.
 * <p>Alan bilgisi soyut: {@link #alan} (Aşama A istemci alan paketiyle bağlar; ayrı Vadi boyutunda false döner). Bağlanana dek
 * hiçbir yerde etkin değil (sessiz mod).
 */
public final class VadiGunduzu {
	private VadiGunduzu() {}

	/** "Bu dünyada bu konum, Vadi'nin normal dünyadaki alanında mı?" (istemci). */
	@FunctionalInterface
	public interface AlanBilgisi {
		boolean gunduzAlani(ClientLevel level, Vec3 konum);
	}

	public static final AlanBilgisi YOK = (level, konum) -> false;

	/** Gerçek alan bilgisi: istemcideki {@code VadiAlani} (sunucunun alan paketi); ayrı Vadi boyutunda false. */
	public static final AlanBilgisi GERCEK = (level, konum) -> !com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.ayriBoyut(level)
			&& com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.yatayIcinde(level, konum.x, konum.z);

	public static AlanBilgisi alan = GERCEK;
	/** Test kancası: null = {@link #alan}. */
	public static AlanBilgisi testAlani;

	/** Bir gün (tick) ve öğlen. */
	public static final long GUN = 24000, OGLE = 6000;

	private static boolean etkin;

	/** Bu tick gündüz görünümü açık mı (maçta ve kamera alanda)? */
	public static boolean etkin() {
		return etkin;
	}

	/** Gerçek saati aynı günün öğlenine çevirir (gün sayısı, ay evresi kaymaz). */
	public static long gunduz(long gercek) {
		return Math.floorDiv(gercek, GUN) * GUN + OGLE;
	}

	static void init() {
		ClientTickEvents.START_CLIENT_TICK.register(VadiGunduzu::tick);
	}

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		Entity kamera = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
		if (level == null || kamera == null) {
			etkin = false;
			return;
		}
		AlanBilgisi a = testAlani != null ? testAlani : alan;
		etkin = Gorus.macta() && a.gunduzAlani(level, kamera.position());
	}

	/** {@link IstemciDurumu#sifirla}: bağlantı değişince. */
	public static void sifirla() {
		etkin = false;
	}

	static {
		MacDurumu.kanca("VadiGunduzu.testAlani", () -> {
			testAlani = null;
			etkin = false;
		});
	}
}

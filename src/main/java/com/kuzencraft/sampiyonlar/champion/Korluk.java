package com.kuzencraft.sampiyonlar.champion;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;

/**
 * Körlük (LoL Blind): kör birimin normal vuruşları ıskalar (hasar ve isabet etkisi yok; saldırı zamanlayıcısı yine işler).
 * Yeteneklerini kullanabilir, hareket edebilir. Arındırma ({@link KitleKontrol#arindir}) kaldırmaz: LoL'de körlük
 * arındırılabilir bir kitle kontrol değil, ama sebat (tenacity) süresini kısaltır ({@link KitleKontrol#sebatli}).
 * <p>Iskalama oyuncuların (ve botların) normal vuruşunda {@code stat/OtomatikSaldiri.dene} içinde uygulanır.
 * Örnek: Zehirli İzci'nin Kör Eden Dart'ı.
 */
public final class Korluk {
	private static final Map<UUID, Long> BITIS = new ConcurrentHashMap<>();

	private Korluk() {}

	/** {@code tick} süre kör eder (sebat süreyi kısaltır; varsa daha uzun olan kalır). */
	public static void ver(LivingEntity e, int tick) {
		if (!e.isAlive() || tick <= 0) return;
		int sure = KitleKontrol.sebatli(e, tick);
		BITIS.merge(e.getUUID(), e.level().getGameTime() + sure, Math::max);
	}

	/** Şu an kör mü? */
	public static boolean korMu(LivingEntity e) {
		Long b = BITIS.get(e.getUUID());
		if (b == null) return false;
		if (e.level().getGameTime() >= b || !e.isAlive()) {
			BITIS.remove(e.getUUID());
			return false;
		}
		return true;
	}

	/** Kalan süre (tick; kör değilse 0). */
	public static int kalan(LivingEntity e) {
		Long b = BITIS.get(e.getUUID());
		return b == null ? 0 : (int) Math.max(0, b - e.level().getGameTime());
	}

	public static void kaldir(LivingEntity e) {
		BITIS.remove(e.getUUID());
	}

	/** Maç başı/sonu temizliği. */
	public static void hepsiniTemizle() {
		BITIS.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Korluk", Korluk::hepsiniTemizle); } // sıfırlama defteri
}

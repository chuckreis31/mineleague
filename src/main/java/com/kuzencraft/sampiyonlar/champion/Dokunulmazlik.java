package com.kuzencraft.sampiyonlar.champion;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;

/**
 * LoL "hedef alınamaz" durumu (Alfa Saldırısı sırasında Kılıç Ustası gibi): bu süre boyunca birim hiçbir hasar almaz,
 * otomatik saldırılara ve yeteneklere hedef olmaz ({@link KitleKontrol#dusmanMi} false döner), minyon ve kuleler vuramaz.
 */
public final class Dokunulmazlik {
	private static final Map<UUID, Long> BITIS = new ConcurrentHashMap<>();

	private Dokunulmazlik() {}

	/** @param tick süre (oyun tiki) */
	public static void ver(LivingEntity e, int tick) {
		long bitis = e.level().getGameTime() + tick;
		BITIS.merge(e.getUUID(), bitis, Math::max);
	}

	public static void kaldir(LivingEntity e) {
		BITIS.remove(e.getUUID());
	}

	public static boolean aktif(LivingEntity e) {
		Long b = BITIS.get(e.getUUID());
		if (b == null) return false;
		if (e.level().getGameTime() >= b) {
			BITIS.remove(e.getUUID());
			return false;
		}
		return true;
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}): bütün dokunulmazlıklar biter. */
	public static void hepsiniTemizle() {
		BITIS.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Dokunulmazlik", Dokunulmazlik::hepsiniTemizle); } // sıfırlama defteri
}

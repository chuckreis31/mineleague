package com.kuzencraft.sampiyonlar.champion;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;

/**
 * LoL "durdurulamaz" (unstoppable): süre boyunca kitle kontrol ve zorla yer değiştirme işlemez
 * ({@link KitleKontrol#bagisikMi} buraya sorar). Verilirken süren kitle kontroller de kalkar. Atılma kesen etkiler
 * ({@link AtilmaEngeli}, Küçük Çekiç'in Sarsılmaz Duruşu) durdurulamaz atılmayı durdurmaz (wiki Dash: knockdown kitle
 * kontrole bağışık birimi durdurmaz; wiki Küçük Çekiç: Malphite'ın Unstoppable Force'u durmaz, hasarı alır).
 * <p>İlk kullanan: Ölümsüz Komutan'ın Durdurulamaz Saldırı'sı. Temizlik {@link KitleKontrol#hepsiniTemizle} üzerinden.
 */
public final class Durdurulamaz {
	private Durdurulamaz() {}

	private static final Map<UUID, Long> BITIS = new ConcurrentHashMap<>();

	/** @param tick süre (oyun tiki) */
	public static void ver(LivingEntity e, int tick) {
		KitleKontrol.arindir(e);
		BITIS.put(e.getUUID(), e.level().getGameTime() + tick);
	}

	public static void kaldir(LivingEntity e) {
		BITIS.remove(e.getUUID());
	}

	public static boolean aktif(LivingEntity e) {
		Long b = BITIS.get(e.getUUID());
		if (b == null) return false;
		if (b <= e.level().getGameTime()) {
			BITIS.remove(e.getUUID());
			return false;
		}
		return true;
	}

	public static void hepsiniTemizle() {
		BITIS.clear();
	}
}

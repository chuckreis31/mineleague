package com.kuzencraft.sampiyonlar.champion;

import net.minecraft.world.entity.LivingEntity;

/**
 * LoL "kalkanları yok eder" (Buhar Golemi'nin Statik Alanı): birimdeki bütün kalkanlar ({@link Destek} kalkanları, emilim,
 * {@link BuyuKalkani}) hemen kalkar. {@link Destek} kendi kayıtlarını bir sonraki tick'te emilime göre küçültüp siler.
 */
public final class KalkanKirma {
	private KalkanKirma() {}

	/** @return kırılan kalkan var mıydı */
	public static boolean kir(LivingEntity e) {
		boolean vardi = e.getAbsorptionAmount() > 0 || BuyuKalkani.aktif(e);
		e.setAbsorptionAmount(0);
		BuyuKalkani.kaldir(e);
		return vardi;
	}
}

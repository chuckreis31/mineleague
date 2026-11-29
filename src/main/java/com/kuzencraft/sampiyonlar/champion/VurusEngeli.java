package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Normal vuruşları boşa çıkaran etkiler (LoL "kaçınma"/"dodge": Denge Bekçisi'nin Ruh Sığınağı). Şampiyonların otomatik
 * saldırıları ({@code OtomatikSaldiri}: yakın dövüş vurunca, uzak menzil mermi varınca; isabet etkileri de işlemez) ve
 * LoL birimlerinin vuruşları ({@code Hasar.birimden}, kuleler hariç) buraya sorar. Yetenek hasarı etkilenmez.
 * <p>Yeni engel: {@code VurusEngeli.ENGELLER.add((saldiran, hedef) -> ...)} (true = vuruş boşa).
 */
public final class VurusEngeli {
	private VurusEngeli() {}

	public interface Engel {
		boolean engeller(Entity saldiran, LivingEntity hedef);
	}

	public static final List<Engel> ENGELLER = new ArrayList<>();

	public static boolean engellendi(Entity saldiran, LivingEntity hedef) {
		for (Engel e : ENGELLER) {
			if (e.engeller(saldiran, hedef)) return true;
		}
		return false;
	}
}

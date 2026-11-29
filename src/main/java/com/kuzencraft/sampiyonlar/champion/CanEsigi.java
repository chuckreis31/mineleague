package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;

/**
 * Hasar uygulanmadan hemen önce çağrılan kancalar (LoL "hasar canı %X'in altına indirecekse..." pasifleri: Buhar Golemi'nin
 * Mana Bariyeri). {@code Hasar.ver} ve {@code Hasar.birimden} son miktarı hesapladıktan sonra, hasar uygulanmadan önce
 * {@link #uygula} çağırır; kanca hedefe kalkan verirse o kalkan bu hasarı da emer (Hayat Çizgisi eşya pasifi gibi).
 * <p>Yeni bir eşik pasifi: {@code CanEsigi.KANCALAR.add((hedef, son) -> ...)} (şampiyonun static başlatıcısında ya da
 * yapıcısında bir kez).
 */
public final class CanEsigi {
	/** @see #uygula */
	public interface Kanca {
		/** @param son hedefin ölçeğinde, uygulanmak üzere olan hasar (kalkanlar düşülmeden) */
		void hasarGeliyor(LivingEntity hedef, double son);
	}

	public static final List<Kanca> KANCALAR = new ArrayList<>();

	private CanEsigi() {}

	/** Hasar uygulanmadan önce bütün kancalar. */
	public static void uygula(LivingEntity hedef, double son) {
		if (son <= 0 || !hedef.isAlive()) return;
		for (Kanca k : KANCALAR) k.hasarGeliyor(hedef, son);
	}

	/** Bu hasar canı (kalkan düşülerek) azami canın {@code esik} oranının altına indirecek mi? */
	public static boolean esikAltina(LivingEntity hedef, double son, double esik) {
		return hedef.getHealth() + hedef.getAbsorptionAmount() - son < hedef.getMaxHealth() * esik;
	}
}

package com.kuzencraft.sampiyonlar.champion;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/**
 * Lanet (Lanetli Mumya'nın pasifi gibi): lanetli hedef, herhangi bir kaynaktan aldığı büyü hasarının (direnç öncesi)
 * belli bir yüzdesi kadar ek gerçek hasar alır. {@link com.kuzencraft.sampiyonlar.stat.Hasar#ver} bunu uygular.
 */
public final class Lanet {
	private Lanet() {}

	private record Kayit(long bitis, double oran) {}

	private static final Map<UUID, Kayit> LANETLI = new HashMap<>();

	/** {@code tick} boyunca lanetle (yenilenir). @param oran büyü hasarının ek gerçek hasar yüzdesi (0,1 = %10) */
	public static void lanetle(LivingEntity e, int tick, double oran) {
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.baglamEngeller(e)) return; // kadro dışı oyuncu maçın birimini lanetleyemez
		LANETLI.put(e.getUUID(), new Kayit(e.level().getGameTime() + tick, oran));
		if (e.level() instanceof ServerLevel l) {
			l.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0x6A8A3A, 1.0F), e.getX(), e.getY(0.6), e.getZ(), 6, 0.3, 0.4, 0.3, 0);
		}
	}

	/** Lanetliyse ek gerçek hasar oranı, değilse 0. */
	public static double oran(LivingEntity e) {
		Kayit k = LANETLI.get(e.getUUID());
		if (k == null) return 0;
		if (!e.isAlive() || e.level().getGameTime() >= k.bitis()) {
			LANETLI.remove(e.getUUID());
			return 0;
		}
		return k.oran();
	}

	public static boolean lanetliMi(LivingEntity e) {
		return oran(e) > 0;
	}

	public static void kaldir(LivingEntity e) {
		LANETLI.remove(e.getUUID());
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}): bütün lanetler kalkar. */
	public static void hepsiniTemizle() {
		LANETLI.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Lanet", Lanet::hepsiniTemizle); } // sıfırlama defteri
}

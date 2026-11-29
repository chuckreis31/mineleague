package com.kuzencraft.sampiyonlar.champion;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Parçacık çizim yardımcıları: halka, çizgi, sütun. */
public final class Gorsel {
	private Gorsel() {}

	/** Yatay halka. */
	public static void halka(ServerLevel level, Vec3 merkez, double yaricap, int nokta, ParticleOptions p) {
		for (int i = 0; i < nokta; i++) {
			double a = i * Math.PI * 2 / nokta;
			level.sendParticles(p, merkez.x + Math.cos(a) * yaricap, merkez.y, merkez.z + Math.sin(a) * yaricap, 1, 0, 0, 0, 0);
		}
	}

	/** İki nokta arasında çizgi (ışın, kanca zinciri). @param aralik parçacıklar arası blok */
	public static void cizgi(ServerLevel level, Vec3 a, Vec3 b, double aralik, ParticleOptions p) {
		Vec3 fark = b.subtract(a);
		double uzunluk = fark.length();
		if (uzunluk < 1.0E-4) return;
		Vec3 adim = fark.scale(aralik / uzunluk);
		Vec3 nokta = a;
		for (double d = 0; d <= uzunluk; d += aralik) {
			level.sendParticles(p, nokta.x, nokta.y, nokta.z, 1, 0, 0, 0, 0);
			nokta = nokta.add(adim);
		}
	}

	/** Dikey sütun (gökten inen ışın). */
	public static void sutun(ServerLevel level, Vec3 taban, double yukseklik, ParticleOptions p, double yayilma) {
		for (double y = 0; y < yukseklik; y += 0.5) {
			level.sendParticles(p, taban.x, taban.y + y, taban.z, 1, yayilma, 0.1, yayilma, 0);
		}
	}
}

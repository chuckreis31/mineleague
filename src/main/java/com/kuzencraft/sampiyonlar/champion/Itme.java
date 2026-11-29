package com.kuzencraft.sampiyonlar.champion;

import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Çarpışmalı itme (LoL Kör Keşiş'in Ejder Öfkesi gibi): hedef {@code yon} doğrultusunda {@code mesafe} blok savrulur,
 * savrulurken yolundaki ({@code carpismaYaricap} içindeki) {@code kaynak}'ın düşmanlarına çarpar ve her biri için bir kez
 * {@code carpinca} çağrılır (havaya kaldırma, hasar). Savrulan hedef bu süre boyunca sersemletilmiş sayılır.
 * Duvara gelince durur. Ortak {@link Hareket#atil} motorunu kullanır (sersemletmeye üstün gelir).
 */
public final class Itme {
	private Itme() {}

	/**
	 * @param hiz      blok/tick
	 * @param bitince  savrulma bitince (null olabilir)
	 */
	public static void it(ServerPlayer kaynak, LivingEntity hedef, Vec3 yon, double mesafe, double hiz, double carpismaYaricap,
			BiConsumer<LivingEntity, Vec3> carpinca, Consumer<LivingEntity> bitince) {
		Vec3 duz = new Vec3(yon.x, 0, yon.z);
		if (duz.lengthSqr() < 1.0E-4) duz = new Vec3(1, 0, 0);
		duz = duz.normalize();
		Vec3 son = hedef.position().add(duz.scale(mesafe));
		int sure = (int) Math.ceil(mesafe / Math.max(0.05, hiz)) + 6;
		KitleKontrol.sersemlet(hedef, sure);
		Set<LivingEntity> carpilan = new HashSet<>();
		carpilan.add(hedef);
		Hareket.surukle(hedef, son, hiz, sure, bitince, konum -> {
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(kaynak, konum, carpismaYaricap + hedef.getBbWidth() / 2, 2.5)) {
				if (carpilan.add(e) && carpinca != null) carpinca.accept(e, konum);
			}
		});
	}
}

package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.mac.Cali;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Çalıdaki (ya da çalının arkasındaki) görünür birimi çalının <b>önünde</b> çizer.
 * <p>Sorun: sunucu bir birimi istemciye gönderdiyse takımım onu görüyordur (totem, çalıdaki dost, saldırı); can çubuğu
 * çizilir ama 2 blok boyundaki uzun çimen modeli tamamen örter. LoL'de görülen birim çalıda da tam görünür.
 * <p>Çözüm (blok çizimine dokunmadan — Sodium/Iris ile uyumlu): model kameraya doğru {@code s = (d - Δ) / d} oranında
 * yaklaştırılıp aynı oranda küçültülür. Perspektifte ekrandaki görüntü birebir aynı kalır, ama derinlikte çalının
 * önüne geçer, çimen onu örtmez. Δ, birimden kameraya giden ışının çalı bloklarından çıktığı mesafedir; arada dolu
 * blok (duvar, yer) varsa onun önüne geçilmez (duvar arkası görünmez kalır).
 * <p>Görünmeyen rakip istemciye hiç gelmediği için (hilesiz sis) bu yalnız zaten görülmesi gereken birimlere uygulanır.
 */
public final class CaliOnu {
	private CaliOnu() {}

	/** Işının çalıda arandığı en uzun mesafe (blok). */
	private static final double EN_UZAK = 12;
	/** Modelin yarı genişliği + çimen yaprağı payı. */
	private static final double PAY = 0.7;
	/** Model kameraya bundan fazla yaklaşmaz (yakın kırpma düzlemi). */
	private static final double EN_YAKIN = 0.6;

	/**
	 * Bu birim kameraya kaç blok yaklaştırılarak çizilmeli? 0 = normal çizim.
	 * Çizim karesi başına bir kez, yalnız maçta ve çalı yakınındaki canlılar için ışın yürütülür.
	 */
	public static float yaklasma(Entity e, float partialTicks) {
		if (!(e instanceof LivingEntity) || !Gorus.macta()) return 0;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || e.level() != mc.level) return 0;
		Vec3 kamera = mc.gameRenderer.mainCamera().position();
		Vec3 merkez = e.getPosition(partialTicks).add(0, e.getBbHeight() * 0.5, 0);
		Vec3 fark = kamera.subtract(merkez);
		double d = fark.length();
		if (d < EN_YAKIN + 0.2 || d > 128) return 0;
		Vec3 yon = fark.scale(1 / d);
		Level l = mc.level;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		double son = -1; // ışının son çalı noktası (birimden uzaklık)
		double sinir = Math.min(d - EN_YAKIN, EN_UZAK);
		for (double t = 0; t <= sinir; t += 0.1) {
			m.set(merkez.x + yon.x * t, merkez.y + yon.y * t, merkez.z + yon.z * t);
			BlockState s = l.getBlockState(m);
			if (Cali.caliBlok(s)) {
				son = t;
			} else if (!s.isAir() && !s.getCollisionShape(l, m).isEmpty()) {
				// Dolu blok: onun önüne geçme (duvar arkası, yer)
				sinir = Math.max(0, t - 0.1);
				break;
			}
		}
		if (son < 0) return 0;
		return (float) Math.min(son + PAY, Math.min(sinir, d - EN_YAKIN));
	}
}

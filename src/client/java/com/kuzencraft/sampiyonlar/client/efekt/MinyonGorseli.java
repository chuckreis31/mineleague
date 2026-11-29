package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Minyon can çubukları (LoL'deki gibi başın üstünde, takım renginde; son vuruşu görebilmek için şart).
 * Kameraya dönük; 28 bloktan uzaktakiler çizilmez.
 */
final class MinyonGorseli {
	private static final double MENZIL = 28;

	private MinyonGorseli() {}

	static void ciz(Ciz c) {
		var level = Minecraft.getInstance().level;
		if (level == null) return;
		for (Entity e : level.entitiesForRendering()) {
			boolean epik = e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar;
			boolean canavar = e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || epik;
			boolean kukla = e instanceof com.kuzencraft.sampiyonlar.champion.Kukla;
			if (!(e instanceof Minyon || canavar || kukla) || !((net.minecraft.world.entity.LivingEntity) e).isAlive()) continue;
			if (com.kuzencraft.sampiyonlar.client.Gorus.sisde(e)) continue;
			net.minecraft.world.entity.LivingEntity m = (net.minecraft.world.entity.LivingEntity) e;
			Vec3 p = m.getPosition(c.kesir);
			if (p.distanceToSqr(c.kamera) > MENZIL * MENZIL) continue;
			float oran = Math.max(0, Math.min(1, m.getHealth() / Math.max(1, m.getMaxHealth())));
			// Kukla (şampiyon gibi): isim etiketinin altında kalsın, üst üste binmesin
			Vec3 tepe = CanCubugu.yer(c, m, p, kukla ? 0.12 : epik ? 0.5 : 0.35);
			float uzun = kukla ? 1.3F : epik ? 3.0F : canavar ? (m.getBbWidth() > 1 ? 1.6F : 0.9F)
					: ((Minyon) m).tur() == Minyon.Tur.KUSATMA || ((Minyon) m).tur() == Minyon.Tur.SUPER ? 1.1F : 0.8F;
			int rgb = kukla ? (e.getTeam() != null && Minecraft.getInstance().player != null && e.getTeam() == Minecraft.getInstance().player.getTeam()
					? CanCubugu.DOST : CanCubugu.RAKIP) : epik ? ((EpikCanavar) m).renk() & 0xFFFFFF : canavar ? 0xFFB040
					: com.kuzencraft.sampiyonlar.client.TakimRengi.renk(((Minyon) m).mavi(), CanCubugu.DOST, CanCubugu.RAKIP);
			// Kukla şampiyon yerine geçer: şampiyon çubuğuyla aynı (kalın, 100 canda bir çentik)
			float kalin = kukla ? 0.13F : epik ? 0.16F : 0.1F;
			CanCubugu.ciz(c, tepe, uzun, kalin, oran, CanCubugu.cubukRengi(m, rgb), kukla ? (int) (m.getMaxHealth() / 100) : 0);
		}
	}

}

package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Minyon, canavar, kukla ve çağrılmış birim ({@code Yoldas}) can çubukları (LoL'deki gibi başın üstünde, takım renginde;
 * son vuruşu görebilmek için şart).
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
			// Çağrılmış birimler (Tibbers, örümcek yavrusu, Hiçlik yaratığı, taret, bitki): minyon gibi takım renginde
			boolean yoldas = e instanceof com.kuzencraft.sampiyonlar.champion.Yoldas;
			if (!(e instanceof Minyon || canavar || kukla || yoldas) || !((net.minecraft.world.entity.LivingEntity) e).isAlive()) continue;
			if (com.kuzencraft.sampiyonlar.client.Gorus.sisde(e)) continue;
			net.minecraft.world.entity.LivingEntity m = (net.minecraft.world.entity.LivingEntity) e;
			Vec3 p = m.getPosition(c.kesir);
			if (p.distanceToSqr(c.kamera) > MENZIL * MENZIL) continue;
			float oran = Math.max(0, Math.min(1, m.getHealth() / Math.max(1, m.getMaxHealth())));
			// Kukla (şampiyon gibi): isim etiketinin altında kalsın, üst üste binmesin
			Vec3 tepe = CanCubugu.yer(c, m, p, kukla ? 0.12 : epik ? 0.5 : 0.35);
			float uzun = yoldas ? (m.getBbWidth() > 1 ? 1.1F : 0.7F) : kukla ? 1.3F : epik ? 3.0F : canavar ? (m.getBbWidth() > 1 ? 1.6F : 0.9F)
					: ((Minyon) m).tur() == Minyon.Tur.KUSATMA || ((Minyon) m).tur() == Minyon.Tur.SUPER ? 1.1F : 0.8F;
			int rgb = yoldas ? CanCubugu.takimRengi(e) : kukla ? (e.getTeam() != null && Minecraft.getInstance().player != null && e.getTeam() == Minecraft.getInstance().player.getTeam()
					? CanCubugu.DOST : CanCubugu.RAKIP) : epik ? ((EpikCanavar) m).renk() & 0xFFFFFF : canavar ? 0xFFB040
					: com.kuzencraft.sampiyonlar.client.TakimRengi.renk(((Minyon) m).mavi(), CanCubugu.DOST, CanCubugu.RAKIP);
			// Kukla şampiyon yerine geçer: şampiyon çubuğuyla aynı (kalın, 100 canda bir çentik)
			float kalin = kukla ? 0.13F : epik ? 0.16F : 0.1F;
			// Ar-Ge 23 A6: eriyen iz, kalkan, infaz çizgisi, Ağır Yara, KK çubuğu (görünüm verisi gelen birimde)
			CanCubugu.birimCiz(c, m, tepe, uzun, kalin, oran, CanCubugu.cubukRengi(m, rgb), kukla ? (int) (m.getMaxHealth() / 100) : 0, false);
			if (yoldas) CanCubugu.yoldasCizilen++;
			if (m instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari oc) Halkalar.sabir(c, oc, tepe, uzun, kalin);
		}
	}
}

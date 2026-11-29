package com.kuzencraft.sampiyonlar.client.efekt;

import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Nexus;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Nexus kristali: takım renginde süzülen, dönen halkalı büyük kristal ışığı. Vurulunca beyaz parlar,
 * canı azaldıkça titrer. Haritadaki kristal yapının üstüne biner; düz dünyada nexusun yerini gösterir.
 */
final class NexusGorseli {
	private NexusGorseli() {}

	static void ciz(Ciz c) {
		var level = Minecraft.getInstance().level;
		if (level == null) return;
		for (Entity e : level.entitiesForRendering()) {
			if (!(e instanceof Nexus x) || !x.isAlive()) continue;
			boolean mavi = com.kuzencraft.sampiyonlar.client.TakimRengi.dost(x.getTeam() != null && Takimlar.MAVI.equals(x.getTeam().getName()));
			int rgb = mavi ? 0x4A9AFF : 0xFF4A4A, acik = mavi ? 0xB0E0FF : 0xFFC0B0;
			float can = x.getHealth() / Math.max(1, x.getMaxHealth());
			float t = c.zaman;
			float titreme = can < 0.3F ? 0.75F + 0.25F * Mth.sin(t * 1.3F) : 1;
			float vurulma = x.hurtTime > 0 ? x.hurtTime / 10F : 0;
			Vec3 taban = x.getPosition(c.kesir);
			Vec3 m = taban.add(0, x.getBbHeight() * 0.55 + 0.15 * Mth.sin(t * 0.08F), 0);

			c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 2.6F, t * 0.01F, renk(rgb, 0.6F * titreme, true));
			c.yatay(katki("yildiz"), taban.add(0, 0.07, 0), 3.2F, -t * 0.006F, renk(acik, 0.35F * titreme, true));
			c.kure(katki("parilti"), m, 3.4F, 0, renk(rgb, 0.55F * titreme, true));
			c.kure(katki("halka_ince"), m, 2.4F, t * 0.03F, renk(acik, 0.8F * titreme, true));
			c.kure(katki("halka_kalin"), m, 1.8F, -t * 0.05F, renk(rgb, 0.7F * titreme, true));
			c.kure(katki("yildiz"), m, 1.4F, t * 0.02F, renk(0xFFFFFF, 0.9F * titreme, true));
			c.silindir(katki("duvar"), taban, 1.4F, x.getBbHeight() * can, 16, renk(rgb, 0.3F * titreme, true), 4, -t * 0.03F);
			if (vurulma > 0) c.kure(katki("patlama"), m, 2.6F + vurulma, t * 0.2F, renk(0xFFFFFF, vurulma, true));
		}
	}
}

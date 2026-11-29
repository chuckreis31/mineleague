package com.kuzencraft.sampiyonlar.client.efekt;

import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;

import com.kuzencraft.sampiyonlar.client.KuleUyari;
import com.kuzencraft.sampiyonlar.mac.Kule;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Kule seni hedef aldıkça kulenin tepesinden ayaklarına kırmızı çizgi (LoL'deki kule hedef çizgisi). Kilitlenmeden sonraki
 * ilk saniye kalın ve parlak, sonra ince ve hafifçe nabız atan. Yalnız hedef alınan oyuncu görür (sunucu ona yollar).
 */
final class KuleUyariGorseli {
	private KuleUyariGorseli() {}

	static void ciz(Ciz c) {
		Minecraft mc = Minecraft.getInstance();
		int id = KuleUyari.kule();
		if (id < 0 || mc.level == null || mc.player == null) return;
		if (!(mc.level.getEntity(id) instanceof Kule k) || !k.isAlive()) return;
		Vec3 tepe = k.getPosition(c.kesir).add(0, Math.min(k.getBbHeight(), 9.0), 0);
		Vec3 ayak = mc.player.getPosition(c.kesir).add(0, 0.15, 0);
		float t = KuleUyari.gecen(c.kesir);
		float ilk = Math.max(0, 1 - t / 20F);
		float nabiz = 0.5F + 0.15F * Mth.sin(c.zaman * 0.5F);
		float genislik = 0.14F + 0.22F * ilk;
		c.serit(katki("serit"), tepe, ayak, genislik, renk(0xFF2020, Math.min(1, nabiz + ilk), true), -c.zaman * 0.08F, 1, 0);
		c.serit(katki("serit"), tepe, ayak, genislik * 0.4F, renk(0xFFC0C0, 0.6F * Math.min(1, nabiz + ilk), true), -c.zaman * 0.08F, 1, 0);
	}
}

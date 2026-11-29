package com.kuzencraft.sampiyonlar.client.efekt;

import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;

import com.kuzencraft.sampiyonlar.client.PingIstemci;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Takımdan gelen ping'in dünyadaki simgesi (sunucu yalnız takıma yollar, bkz. {@code mac.Pingler}): yerde genişleyip oturan
 * türün renginde halka, yukarı uzanan ince ışık ve üstünde duvar arkasından da görünen simge. Birime atılan ping birimi izler
 * (halka ayağında, simge başının üstünde). Sonda söner.
 */
final class PingGorseli extends EfektMotoru.Efekt {
	private final Vec3 p;
	private final int tur, hedef;

	PingGorseli(Vec3 p, int tur, int hedef) {
		super(0, PingIstemci.SURE);
		this.p = p;
		this.tur = tur < 0 || tur >= PingIstemci.SIMGE.length ? 0 : tur;
		this.hedef = hedef;
	}

	@Override
	void ciz(Ciz c) {
		Minecraft mc = Minecraft.getInstance();
		Vec3 taban = p;
		double boy = 0;
		Entity e = hedef >= 0 && mc.level != null ? mc.level.getEntity(hedef) : null;
		if (e != null && e.isAlive()) {
			taban = e.getPosition(c.kesir);
			boy = e.getBbHeight();
		}
		float t = t(c), o = oran(c);
		float sonme = o < 0.8F ? 1 : 1 - (o - 0.8F) / 0.2F;
		int rgb = PingIstemci.RENK[tur];
		// yerde: ilk 8 tick'te büyüyerek oturan halka + ince dış dalga
		float buyu = Math.min(1, t / 8F);
		float yaricap = e != null ? Math.max(0.8F, e.getBbWidth() * 0.9F) : 0.9F;
		c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), yaricap * (0.4F + 0.6F * buyu), t * 0.04F, renk(rgb, 0.9F * sonme, true));
		if (t < 20) {
			float d = t / 20F;
			c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), yaricap * (1 + 1.6F * d), 0, renk(rgb, (1 - d) * sonme, true));
		}
		// ışık ve simge
		double ust = boy > 0 ? boy + 0.9 : 1.5;
		c.serit(katki("isin"), taban.add(0, 0.1, 0), taban.add(0, ust - 0.3, 0), 0.12F, renk(rgb, 0.7F * sonme, true), -t * 0.05F, 1, 0);
		float zipla = t < 8 ? 0.4F * (1 - t / 8F) : 0;
		int alfa = Math.round(255 * sonme);
		if (alfa >= 10) c.yazi(taban.add(0, ust + zipla, 0), PingIstemci.SIMGE[tur], alfa << 24 | rgb, 2.2F);
	}
}

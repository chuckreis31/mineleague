package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.CekicMucit.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.CekicMucit;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Çekiç Mucit görselleri (STIL_CM_*; kimlikler 21300-21399, sabitler {@link CekicMucit} sınıfında). Renk dili: çekiçte
 * mavi-beyaz kıvılcım (yıldırım), topta camgöbeği-altın enerji; kemer iki uç arası parlayan altın şerit.
 */
@StilSahibi(CekicMucit.class)
public final class CekicMucitEfektleri extends StilCizici {
	private static final int MAVI = 0x4FA8FF, BEYAZ = 0xE8F6FF, CAMGOBEGI = 0x40F0E0, ALTIN = 0xFFC850, MOR = 0x8060FF;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		switch (ef.stil) {
			case STIL_CM_GULLE, STIL_CM_GULLE_G -> {
				boolean g = ef.stil == STIL_CM_GULLE_G;
				ef.izCiz(c, p, g ? ALTIN : CAMGOBEGI, ef.boyut * 0.55F, "akis");
				c.kure(katki("patlama"), p, ef.boyut * (g ? 1.8F : 1.3F), t * 0.4F, renk(g ? ALTIN : CAMGOBEGI, 0.75F * gorunur, true));
				c.kure(katki("parilti"), p, ef.boyut * 0.7F, 0, renk(BEYAZ, gorunur, true));
				if (g) c.kure(katki("halka_ince"), p, ef.boyut * 2.4F, t * 0.3F, renk(ALTIN, 0.8F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float b = ef.boyut;
		switch (ef.stil) {
			case STIL_CM_INIS -> {
				// Çekiç yere iner: yerde genişleyen yıldırım halkası, ortada beyaz parlama
				c.yatay(katki("halka_kalin"), p, b * buyu, t * 0.1F, renk(MAVI, 0.85F * sonme, true));
				c.yatay(katki("yildiz"), p.add(0, 0.02, 0), b * buyu * 0.8F, -t * 0.1F, renk(BEYAZ, 0.6F * sonme, true));
				c.kure(katki("patlama"), p.add(0, 0.4, 0), b * buyu * 0.4F, t * 0.2F, renk(BEYAZ, 0.8F * sonme, true));
			}
			case STIL_CM_SARSINTI -> {
				c.kure(katki("patlama"), p, b * buyu, t * 0.3F, renk(MAVI, 0.8F * sonme, true));
				c.kure(katki("parilti"), p, b * buyu * 0.5F, 0, renk(BEYAZ, sonme, true));
				c.yatay(katki("halka_ince"), p, b * buyu * 1.3F, t * 0.2F, renk(MOR, 0.6F * sonme, true));
			}
			case STIL_CM_PATLAMA -> {
				c.kure(katki("patlama"), p, b * buyu, t * 0.2F, renk(CAMGOBEGI, 0.85F * sonme, true));
				c.kure(katki("parilti"), p, b * buyu * 0.55F, 0, renk(BEYAZ, sonme, true));
				c.yatay(katki("halka_kalin"), p.add(0, -0.3, 0), b * buyu * 1.1F, t * 0.1F, renk(ALTIN, 0.7F * sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		if (ef.stil == STIL_CM_KEMER) {
			// Hız Kemeri: iki uçta dikilen direk, arada yerden yükselen altın şerit
			float s = solma(o, 0.06F, 0.08F);
			for (Vec3 u : new Vec3[] {ef.a, ef.b}) {
				c.serit(katki("isin"), u, u.add(0, 2.4, 0), 0.3F, renk(CAMGOBEGI, 0.9F * s, true), 0, 1, 0);
				c.kure(katki("parilti"), u.add(0, 2.4, 0), 0.45F, 0, renk(BEYAZ, s, true));
			}
			for (int k = 0; k < 3; k++) {
				Vec3 y = new Vec3(0, 0.4 + k * 0.7 + 0.15 * Math.sin(t * 0.2 + k), 0);
				c.serit(katki(k == 1 ? "simsek" : "akis"), ef.a.add(y), ef.b.add(y), 0.22F, renk(k == 1 ? ALTIN : CAMGOBEGI, 0.75F * s, true), -t * 0.15F, 3, 0);
			}
			return;
		}
		super.isin(c, ef, o, t, uzunluk);
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_CM_HALE -> {
				// Kıvılcım Halesi: ayakta dönen mavi halka, çevrede gezen kıvılcımlar
				float r = ef.boyut;
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), r, t * 0.12F, renk(MAVI, 0.55F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.08, 0), r * 0.92F, -t * 0.2F, renk(BEYAZ, 0.5F * s, true));
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 + t * 0.09;
					Vec3 u = taban.add(Math.cos(a) * r * 0.8, 0.3 + 0.5 * Math.abs(Math.sin(t * 0.3 + k)), Math.sin(a) * r * 0.8);
					c.kure(katki("parilti"), u, 0.28F, 0, renk(BEYAZ, 0.8F * s, true));
				}
				if (!Ciz.kendiGozunden(e)) c.kure(katki("patlama"), taban.add(0, h * 0.6, 0), 0.5F, t * 0.3F, renk(MAVI, 0.3F * s, true));
			}
			case STIL_CM_DEVIR -> {
				// Aşırı Devir: elde dönen camgöbeği halkalar
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_ince"), taban.add(0, 0.1, 0), 0.8F, t * 0.3F, renk(CAMGOBEGI, 0.5F * s, true));
					return;
				}
				double a = Math.toRadians(-e.getYRot());
				Vec3 el = taban.add(Math.cos(a) * -0.4, h * 0.55, -Math.sin(a) * -0.4);
				c.kure(katki("halka_ince"), el, 0.55F, t * 0.5F, renk(CAMGOBEGI, 0.85F * s, true));
				c.kure(katki("parilti"), el, 0.3F, 0, renk(BEYAZ, s, true));
			}
			case STIL_CM_DONUSUM -> {
				// Dönüşüm: gövdeyi saran halka yukarı kayar (top: camgöbeği, çekiç: mavi)
				int rk = ef.boyut >= 1 ? CAMGOBEGI : MAVI;
				float y = h * Math.min(1, o * 1.4F);
				c.yatay(katki("halka_kalin"), taban.add(0, y, 0), 0.8F, t * 0.3F, renk(rk, 0.8F * (1 - o), true));
				c.yatay(katki("halka_ince"), taban.add(0, y * 0.5, 0), 0.65F, -t * 0.3F, renk(BEYAZ, 0.6F * (1 - o), true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

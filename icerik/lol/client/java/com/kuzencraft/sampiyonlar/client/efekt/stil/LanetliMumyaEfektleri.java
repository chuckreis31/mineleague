package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.LanetliMumya.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.LanetliMumya;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Lanetli Mumya görselleri (STIL_LM_*; kimlikler 1500-1599,
 * sabitler {@link LanetliMumya} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(LanetliMumya.class)
public final class LanetliMumyaEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_LM_BANDAJ -> {
				ef.izCiz(c, p, 0xE8DCC0, 0.45F * boyut, "serit");
				c.kure(saydam("parilti"), p, boyut * 1.1F, t * 0.4F, renk(0xD8C8A0, gorunur, false));
				c.kure(katki("parilti"), p, boyut * 1.5F, 0, renk(0x9AE05A, 0.45F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_LM_OFKE -> {
				c.yatay(katki("halka_kalin"), p.add(0, -0.5, 0), boyut * buyu, t * 0.05F, renk(0x8AC84A, sonme, true));
				c.yatay(katki("catlak"), p.add(0, -0.52, 0), boyut * 0.9F, 0.3F, renk(0x6A5030, sonme, true));
				c.kure(katki("patlama"), p, boyut * buyu * 0.5F, t * 0.1F, renk(0xC8E07A, sonme * 0.8F, true));
			}
			case STIL_LM_LANET -> {
				c.yatay(katki("halka_kalin"), p.add(0, -0.4, 0), boyut * buyu, t * 0.03F, renk(0x5AE07A, sonme, true));
				c.yatay(katki("yildiz"), p.add(0, -0.38, 0), boyut * buyu * 1.1F, -t * 0.02F, renk(0x2A8A5A, sonme * 0.8F, true));
				c.yatay(katki("catlak"), p.add(0, -0.42, 0), boyut * 0.8F, 1.1F, renk(0x9AF0A0, sonme, true));
				c.kure(katki("patlama"), p.add(0, 0.6, 0), boyut * buyu * 0.45F, t * 0.1F, renk(0x7AFFAA, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_LM_UMUTSUZLUK -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut, t * 0.02F, renk(0x5AC83A, 0.55F * s, true));
				c.yatay(saydam("daire"), taban.add(0, 0.05, 0), boyut, 0, renk(0x1A3A10, 0.35F * s, false));
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 + t * 0.03;
					double r = boyut * (0.4 + 0.5 * ((k * 37 + (int) (t * 0.5)) % 10) / 10.0);
					Vec3 q = taban.add(Math.cos(a) * r, (t * 0.03 + k * 0.17) % 1 * 1.2, Math.sin(a) * r);
					c.kure(katki("parilti"), q, 0.35F, 0, renk(0x9AFF6A, 0.7F * s, true));
				}
			}
			case STIL_LM_SARGI -> {
				// Gövdeye sarılan bandaj halkaları (sersemken)
				for (int k = 0; k < 3; k++) {
					c.yatay(katki("halka_ince"), taban.add(0, h * (0.25 + 0.25 * k), 0), boyut * 0.9F, t * 0.2F * (k % 2 == 0 ? 1 : -1), renk(0xE8DCC0, s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

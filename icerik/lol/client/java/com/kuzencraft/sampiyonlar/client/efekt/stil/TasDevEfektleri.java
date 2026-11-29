package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.TasDev.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.TasDev;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Taş Dev görselleri (STIL_TD_*; kimlikler 1100-1199,
 * sabitler {@link TasDev} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(TasDev.class)
public final class TasDevEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_TD_PARCA -> {
				ef.izCiz(c, p, 0xC09060, 0.4F * boyut, "isin");
				c.kure(katki("parilti"), p, boyut * 1.8F, 0, renk(0xFF8A30, 0.4F * gorunur, true));
				c.kure(saydam("kaya"), p, boyut * 1.3F, t * 0.5F, renk(0xB08A68, gorunur, false));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		int id = ef.id;
		switch (ef.stil) {
			case STIL_TD_SOK -> {
				c.yatay(katki("halka_kalin"), p, boyut * buyu, t * 0.05F, renk(0xFF8A30, sonme, true));
				c.kure(katki("patlama"), p, boyut * buyu * 0.6F, t * 0.1F, renk(0xFFC060, sonme, true));
			}
			case STIL_TD_HUCUM -> c.kure(saydam("parilti"), p, boyut * (0.6F + o), (float) id, renk(0x5A4636, 0.6F * sonme, false));
			case STIL_TD_CARPMA -> {
				c.yatay(katki("catlak"), p.add(0, 0.08, 0), boyut * 1.6F, 0.4F, renk(0xFF7A20, sonme, true));
				c.yatay(katki("halka_kalin"), p.add(0, 0.1, 0), boyut * buyu * 1.4F, t * 0.03F, renk(0xFFB060, sonme, true));
				c.kure(katki("patlama"), p.add(0, 0.8, 0), boyut * buyu * 1.3F, t * 0.1F, renk(0xFFA040, sonme, true));
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 + id;
					Vec3 q = p.add(Math.cos(a) * boyut * buyu, 0.3 + 6.4 * o * (1 - o), Math.sin(a) * boyut * buyu);
					c.kure(saydam("kaya"), q, 0.7F, (float) a + t * 0.3F, renk(0xA08060, sonme, false));
				}
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_TD_DARBE -> {
				float s = solma(o, 0.02F, 0.5F), buyu = Math.min(1, o * 8);
				c.yatay(katki("catlak"), p, r * buyu, 1.1F, renk(0xFF7A20, s, true));
				c.yatay(saydam("daire"), p.add(0, -0.01, 0), r * buyu, 0, renk(0x3A2A1A, 0.5F * s, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.01, 0), r * buyu, 0, renk(0xC09060, 0.6F * s * (1 - o), true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_TD_KALKAN -> {
				// Gövdeyi saran, yerden yükselip kaybolan taş halka
				float o2 = Math.min(1, t / 10F);
				// Birinci şahısta kendi taş halkan kamerayı sarmasın: sadece ayaktaki halka
				if (!Ciz.kendiGozunden(e)) c.silindir(saydam("kaya"), taban, boyut, h * o2, 12, renk(0xA08A70, 0.85F * s, false), 3, 0);
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), boyut * 1.1F, 0, renk(0xFFB060, 0.5F * s, true));
			}
			case STIL_TD_GOK -> {
				// Birinci şahısta bel hizası kameraya çok yakın: halkayı ayağa indir
				double y = Ciz.kendiGozunden(e) ? 0.06 : h * 0.5;
				c.yatay(katki("halka_kalin"), taban.add(0, y, 0), boyut, t * 0.2F, renk(0xFF8A30, 0.7F * s, true));
				c.yatay(katki("simsek"), taban.add(0, y, 0), boyut * 1.2F, -t * 0.3F, renk(0xFFD080, 0.6F * s, true));
			}
			case STIL_TD_HIZ -> c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), boyut, t * 0.2F, renk(0xFF9A40, 0.7F * s, true));
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

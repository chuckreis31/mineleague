package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.BoslukGezgini.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.BoslukGezgini;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Boşluk Gezgini görselleri (STIL_BG_*; kimlikler 20200-20299, sabitler {@link BoslukGezgini} sınıfında). Renk dili plazma
 * mor-pembesi ve camgöbeği çekirdek; füzeler kısa, parlak izli.
 */
@StilSahibi(BoslukGezgini.class)
public final class BoslukGezginiEfektleri extends StilCizici {
	private static final int PEMBE = 0xFF5ADC, MOR = 0x8A40FF, CAMGOBEGI = 0x60F0FF, AK = 0xF4E8FF;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		switch (ef.stil) {
			case STIL_BG_FUZE -> {
				ef.izCiz(c, p, PEMBE, ef.boyut * 0.5F, "akis");
				c.kure(katki("parilti"), p, ef.boyut * 1.2F, 0, renk(AK, gorunur, true));
				c.kure(katki("patlama"), p, ef.boyut * 1.8F, t * 0.5F, renk(MOR, 0.6F * gorunur, true));
			}
			case STIL_BG_ISIN -> {
				ef.izCiz(c, p, CAMGOBEGI, ef.boyut * 0.7F, "isin");
				c.kure(katki("yildiz"), p, ef.boyut * 1.8F, t * 0.4F, renk(PEMBE, 0.9F * gorunur, true));
				c.kure(katki("parilti"), p, ef.boyut, 0, renk(AK, gorunur, true));
			}
			case STIL_BG_VURUS -> {
				ef.izCiz(c, p, MOR, ef.boyut * 0.4F, "akis");
				c.kure(katki("parilti"), p, ef.boyut * 1.1F, 0, renk(PEMBE, 0.9F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		if (ef.stil == STIL_BG_PLAZMA) {
			Vec3 p = ef.p;
			float b = ef.boyut;
			c.kure(katki("patlama"), p, b * buyu, t * 0.3F, renk(PEMBE, 0.8F * sonme, true));
			c.kure(katki("parilti"), p, b * 0.55F * buyu, 0, renk(CAMGOBEGI, 0.8F * sonme, true));
			if (b > 1) c.yatay(katki("halka_kalin"), p.add(0, -0.5, 0), b * buyu, t * 0.1F, renk(MOR, 0.7F * sonme, true));
			return;
		}
		super.patlama(c, ef, o, t, buyu, sonme);
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_BG_DOLUM -> {
				// Güç Taşkını: ayakta dönen pembe halka, sırtta yükselen camgöbeği kıvılcımlar (doldukça artar)
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 0.8F + 0.3F * o, t * 0.25F, renk(PEMBE, 0.75F * s, true));
				if (Ciz.kendiGozunden(e)) return;
				int n = 2 + (int) (o * 6);
				for (int k = 0; k < n; k++) {
					double a = k * TAM / n + t * 0.15;
					c.kure(katki("parilti"), taban.add(Math.cos(a) * 0.5, h * (0.3 + 0.6 * ((t * 0.05 + k * 0.17) % 1)), Math.sin(a) * 0.5), 0.18F, 0,
							renk(CAMGOBEGI, 0.8F * s, true));
				}
			}
			case STIL_BG_ATILIM -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), 0.9F, t * 0.2F, renk(MOR, 0.5F * s, true));
					return;
				}
				c.kure(katki("parilti"), taban.add(0, h * 0.55, 0), h * 0.7F, 0, renk(MOR, 0.22F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, h * 0.5, 0), 0.85F, t * 0.25F, renk(PEMBE, 0.75F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, h * 0.85, 0), 0.6F, -t * 0.3F, renk(CAMGOBEGI, 0.6F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

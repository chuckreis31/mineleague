package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.GunesMuhafizi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.GunesMuhafizi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Güneş Muhafızı görselleri (STIL_GM_*; kimlikler 300-399,
 * sabitler {@link GunesMuhafizi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(GunesMuhafizi.class)
public final class GunesMuhafiziEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		Vec3 hizVek = ef.hizVek;
		switch (ef.stil) {
			case STIL_GM_KILIC -> {
				// İnce altın kılıç: hız yönünde gerilmiş parlak şerit + kısa iz
				Vec3 yon = hizVek.normalize();
				c.serit(katki("isin"), p.subtract(yon.scale(boyut * 1.6)), p.add(yon.scale(boyut * 0.4)), 0.35F * boyut,
						renk(0xFFD040, gorunur, true), 0, 1, 0);
				c.serit(katki("isin"), p.subtract(yon.scale(boyut * 1.2)), p.add(yon.scale(boyut * 0.3)), 0.12F * boyut,
						renk(0xFFFFFF, gorunur, true), 0, 1, 0);
				c.kure(katki("parilti"), p, boyut * 1.2F, 0, renk(0xFFB040, 0.8F * gorunur, true));
				ef.izCiz(c, p, 0xFF9A30, 0.3F * boyut, "isin");
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_GM_ALTIN_PATLAMA -> {
				c.kure(katki("patlama"), p, boyut * buyu * 1.3F, t * 0.1F, renk(0xFFD040, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.6F, 0, renk(0xFFA020, sonme * 0.8F, true));
			}
			case STIL_GM_TUTULMA_PATLAMA -> {
				c.yatay(katki("halka_kalin"), p.add(0, 0.08, 0), boyut * buyu, t * 0.05F, renk(0xFFB040, sonme, true));
				c.yatay(katki("patlama"), p.add(0, 0.1, 0), boyut * buyu * 0.9F, 0, renk(0xFFE080, sonme * 0.7F, true));
				c.kure(katki("parilti"), p.add(0, 1, 0), boyut * buyu * 0.8F, 0, renk(0xFFD060, sonme, true));
			}
			case STIL_GM_SOK -> {
				c.yatay(katki("halka_kalin"), p.add(0, 0.08, 0), boyut * buyu * 1.1F, t * 0.04F, renk(0x6A7AFF, sonme, true));
				c.yatay(katki("halka_ince"), p.add(0, 0.09, 0), boyut * buyu * 1.3F, 0, renk(0xB0A0FF, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_GM_UYARI -> {
				float s = solma(o, 0.15F, 0.0F), nabiz = 0.6F + 0.4F * Mth.sin(t * 0.8F);
				c.yatay(katki("halka_kalin"), p, r * 1.05F, t * 0.03F, renk(0xFFC040, s * nabiz, true));
				c.yatay(katki("halka_ince"), p.add(0, 0.01, 0), r * 0.4F, -t * 0.05F, renk(0xFFE8A0, s, true));
				c.yatay(katki("daire"), p.add(0, -0.01, 0), r * o, 0, renk(0xFFB040, 0.25F * s, true));
			}
			case STIL_GM_YAVAS -> c.yatay(katki("daire"), p, r, 0, renk(0x6A8AFF, 0.25F * (1 - o), true));
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		int stil = ef.stil;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_GM_KALKAN -> {
				int rgb = stil == STIL_GM_KALKAN ? 0xFFC040 : 0xFFE070;
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), boyut, t * 0.1F, renk(rgb, 0.9F * s, true));
				c.yatay(katki("yildiz"), taban.add(0, 0.07, 0), boyut * 0.8F, -t * 0.05F, renk(rgb, 0.6F * s, true));
				if (!Ciz.kendiGozunden(e)) c.kure(katki("parilti"), taban.add(0, h * 0.55, 0), boyut * 0.9F, 0, renk(rgb, 0.35F * s, true));
			}
			case STIL_GM_TUTULMA -> {
				// Kalın altın-turuncu güneş tacı: belde dönen halka + (başkaları için) arkada taç
				c.yatay(katki("halka_kalin"), taban.add(0, h * 0.5, 0), boyut, t * 0.06F, renk(0xFFB040, s, true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), boyut * 1.2F, -t * 0.04F, renk(0xFFE080, 0.7F * s, true));
				if (!Ciz.kendiGozunden(e)) c.kure(katki("halka_kalin"), taban.add(0, h * 0.55, 0), boyut * 1.5F, t * 0.03F,
						renk(0xFF9A30, 0.55F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

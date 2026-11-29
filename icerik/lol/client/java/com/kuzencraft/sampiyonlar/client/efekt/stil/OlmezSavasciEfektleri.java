package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.OlmezSavasci.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;

import com.kuzencraft.sampiyonlar.champion.champions.OlmezSavasci;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Ölmez Savaşçı görselleri (STIL_OS_*; kimlikler 10010-10019,
 * sabitler {@link OlmezSavasci} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(OlmezSavasci.class)
public final class OlmezSavasciEfektleri extends StilCizici {
	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_OS_KUKREME -> {
				// Alaycı Kükreme: kızıl şok halkası, kısa kızıl duvar
				Vec3 yer = p.add(0, 0.06, 0);
				c.yatay(katki("halka_kalin"), yer, boyut * buyu, t * 0.05F, renk(0xFF2A1A, sonme, true));
				c.yatay(katki("ruzgar"), yer.add(0, 0.01, 0), boyut * buyu * 0.9F, -t * 0.1F, renk(0xFF8060, 0.7F * sonme, true));
				c.silindir(katki("duvar"), yer, boyut * buyu, 1.4F * (1 - o), 28, renk(0xD01010, sonme * 0.5F, true), 6, t * 0.05F);
			}
			case STIL_OS_ISABET -> {
				c.kure(katki("kilic"), p, boyut * buyu * 1.2F, t * 0.5F, renk(0xFF4030, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.5F, 0, renk(0xB01010, sonme * 0.8F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_OS_KAN -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.0F, t * 0.1F, renk(0xE01828, 0.8F * s, true));
					return;
				}
				// Kan Hırsı: gövdede yükselen kızıl girdap
				c.silindir(katki("ruzgar"), taban, e.getBbWidth() * 0.8F + 0.3F, h, 14, renk(0xE01828, 0.6F * s, true), 3, t * 0.08F);
				c.kure(katki("parilti"), taban.add(0, h * 0.55, 0), 1.6F, 0, renk(0xFF3040, 0.35F * s, true));
			}
			case STIL_OS_LANET -> {
				// Kükreme laneti: başın üstünde kızıl işaret
				Vec3 ust = taban.add(0, h + 0.45, 0);
				c.kure(katki("yildiz"), ust, 0.55F, t * 0.15F, renk(0xFF3020, s, true));
				c.kure(katki("parilti"), ust, 0.9F, 0, renk(0x901010, 0.6F * s, true));
			}
			case STIL_OS_DONEN -> {
				// Dönen Kesik: çevresinde dönen kılıç izi (boyut = yarıçap)
				Vec3 m = taban.add(0, Ciz.kendiGozunden(e) ? 0.4 : h * 0.55, 0);
				c.yatay(katki("hilal"), m, boyut, t * 0.9F, renk(0xFFE0E0, 0.9F * s, true));
				c.yatay(katki("ruzgar"), m.add(0, 0.05, 0), boyut * 0.9F, t * 0.7F, renk(0xFF4030, 0.7F * s, true));
			}
			case STIL_OS_OFKE -> {
				// Ölümsüz Öfke: kızıl alev aurası
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), e.getBbWidth() * 0.9F + 0.5F, t * 0.1F, renk(0xFF2010, 0.9F * s, true));
				if (Ciz.kendiGozunden(e)) return;
				c.silindir(katki("duvar"), taban, e.getBbWidth() * 0.8F + 0.25F, h * 1.15F, 16, renk(0xFF3010, 0.55F * s, true), 4, -t * 0.1F);
				c.kure(katki("parilti"), taban.add(0, h * 0.6, 0), 1.9F, 0, renk(0xFF2000, 0.3F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

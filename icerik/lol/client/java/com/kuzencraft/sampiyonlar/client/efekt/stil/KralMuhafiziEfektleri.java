package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.GunesMuhafizi.STIL_GM_KALKAN;
import static com.kuzencraft.sampiyonlar.champion.champions.KralMuhafizi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.KralMuhafizi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Kral Muhafızı görselleri (STIL_KM_*; kimlikler 500-599,
 * sabitler {@link KralMuhafizi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(KralMuhafizi.class)
public final class KralMuhafiziEfektleri extends StilCizici {
	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KM_VURUS -> {
				c.kure(katki("patlama"), p, boyut * buyu * 1.3F, t * 0.1F, renk(0xFFD040, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.6F, 0, renk(0xFFA020, sonme * 0.8F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_KM_CATLAK -> {
				float s = solma(o, 0.02F, 0.5F), buyu = Math.min(1, o * 6);
				c.yatay(katki("catlak"), p, r * buyu, 0.3F, renk(0xFFD040, s, true));
				c.yatay(katki("daire"), p.add(0, -0.01, 0), r * 0.6F * buyu, 0, renk(0xFFA020, 0.3F * s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void sutun(Ciz c, Efektler.Sutun ef, float o, float t, float s) {
		Vec3 p = ef.p;
		float r = ef.r;
		float h = ef.h;
		switch (ef.stil) {
			case STIL_KM_KILIC -> {
				// Gökten hızla inen dev kılıç: ilk 4 tick'te iner, sonra saplı kalıp solar
				float inis = Math.min(1, t / 4F);
				float yuk = h * (1 - inis);
				Vec3 uc = p.add(0, yuk - 0.6, 0);
				float boy = r * 6;
				c.dikey(saydam("kilic"), uc, r * 1.4F, boy, 0.6F, 0, renk(0xFFFFFF, s, false));
				c.dikey(saydam("kilic"), uc, r * 1.4F, boy, 0.6F + (float) Math.PI / 2, 0, renk(0xFFFFFF, s, false));
				c.silindir(katki("duvar"), uc.add(0, boy * 0.2, 0), r * 0.8F, boy, 10, renk(0xFFE080, 0.5F * s, true), 2, -t * 0.1F);
				if (inis >= 1) c.kure(katki("parilti"), p.add(0, 0.5, 0), r * 3F, 0, renk(0xFFD040, s, true));
				return;
			}
			default -> super.sutun(c, ef, o, t, s);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		int stil = ef.stil;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KM_ZAFER -> {
				int rgb = stil == STIL_GM_KALKAN ? 0xFFC040 : 0xFFE070;
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), boyut, t * 0.1F, renk(rgb, 0.9F * s, true));
				c.yatay(katki("yildiz"), taban.add(0, 0.07, 0), boyut * 0.8F, -t * 0.05F, renk(rgb, 0.6F * s, true));
				if (!Ciz.kendiGozunden(e)) c.kure(katki("parilti"), taban.add(0, h * 0.55, 0), boyut * 0.9F, 0, renk(rgb, 0.35F * s, true));
			}
			case STIL_KM_CESARET -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut, t * 0.05F, renk(0x3A6FD8, s, true));
				c.silindir(katki("duvar"), taban, boyut * 0.95F, h * 0.7F, 16, renk(0x5A8AE8, 0.35F * s, true), 4, -t * 0.05F);
				c.yatay(katki("halka_ince"), taban.add(0, h * 0.7, 0), boyut * 0.95F, -t * 0.05F, renk(0xFFD060, 0.8F * s, true));
			}
			case STIL_KM_YARGI -> {
				// Bel hizasında hızla dönen altın hilaller (kılıç savurma izi)
				c.yatay(katki("hilal"), taban.add(0, h * 0.5, 0), boyut, t * 0.9F, renk(0xFFC040, s, true));
				c.yatay(katki("hilal"), taban.add(0, h * 0.5 + 0.08, 0), boyut * 0.92F, t * 0.9F + 3.14F, renk(0xFF8A20, 0.8F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), boyut, 0, renk(0xFFD060, 0.4F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

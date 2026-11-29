package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.Kasif.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;

import com.kuzencraft.sampiyonlar.champion.champions.Kasif;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Kaşif görselleri (STIL_KS_*; kimlikler 700-799,
 * sabitler {@link Kasif} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(Kasif.class)
public final class KasifEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		Vec3 hizVek = ef.hizVek;
		switch (ef.stil) {
			case STIL_KS_ATIS -> {
				// Uzun, damla biçimli camgöbeği mermi
				Vec3 yon = hizVek.normalize();
				c.serit(katki("isin"), p.subtract(yon.scale(2.2)), p, 0.5F, renk(0x40D8FF, gorunur, true), 0, 1, 0);
				c.serit(katki("isin"), p.subtract(yon.scale(1.6)), p, 0.2F, renk(0xFFFFFF, gorunur, true), 0, 1, 0);
				c.kure(katki("parilti"), p, 1.0F, 0, renk(0x9FF0FF, gorunur, true));
			}
			case STIL_KS_KURE -> {
				ef.izCiz(c, p, 0xB07CFF, 0.4F * boyut, "isin");
				c.kure(katki("parilti"), p, boyut * 1.8F, 0, renk(0xFFC040, 0.85F * gorunur, true));
				c.kure(katki("halka_ince"), p, boyut * 1.2F, t * 0.3F, renk(0xB07CFF, gorunur, true));
				c.kure(katki("yildiz"), p, boyut, -t * 0.2F, renk(0xFFF0C0, gorunur, true));
			}
			case STIL_KS_OK -> {
				ef.izCiz(c, p, 0x7FD4FF, 0.18F, "isin");
				c.kure(katki("parilti"), p, 0.7F, 0, renk(0xBFEFFF, gorunur, true));
			}
			case STIL_KS_DALGA -> {
				// Dev altın hilal dalga: harekete dik, dikey hilal + parıltı izi
				Vec3 yon = hizVek.normalize();
				Vec3 yan = yon.cross(new Vec3(0, 1, 0));
				if (yan.lengthSqr() < 1.0E-4) yan = new Vec3(1, 0, 0);
				yan = yan.normalize().scale(boyut);
				for (int k = 0; k < 3; k++) {
					Vec3 q = p.subtract(yon.scale(k * 0.6));
					float a = (1 - k * 0.3F) * gorunur;
					c.serit(katki("hilal"), q.subtract(yan), q.add(yan), boyut * 1.4F, renk(k == 0 ? 0xFFE080 : 0xFFB030, a, true), 0, 1, 0);
				}
				c.kure(katki("parilti"), p, boyut * 2.2F, 0, renk(0xFFC040, 0.5F * gorunur, true));
				ef.izCiz(c, p, 0xFFB030, boyut * 0.8F, "isin");
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KS_PATLAMA -> {
				c.kure(katki("patlama"), p, boyut * buyu * 1.4F, t * 0.1F, renk(0xFFC040, sonme, true));
				c.kure(katki("halka_kalin"), p, boyut * buyu * 1.2F, 0, renk(0xB07CFF, sonme, true));
			}
			case STIL_KS_GOC -> {
				c.kure(katki("parilti"), p, boyut * buyu * 1.5F, 0, renk(0xFFD040, sonme, true));
				c.kure(katki("yildiz"), p, boyut * buyu, t * 0.3F, renk(0xFFFFFF, sonme, true));
				c.yatay(katki("halka_ince"), p.add(0, -0.85, 0), boyut * buyu * 0.8F, 0, renk(0xFFD040, sonme, true));
			}
			case STIL_KS_SARJ -> {
				float g = 0.3F + 1.1F * o;
				c.kure(katki("parilti"), p, boyut * g * 1.6F, 0, renk(0xFFD040, 0.9F, true));
				c.kure(katki("hilal"), p, boyut * g * 1.4F, t * 0.4F, renk(0xFFE080, 0.8F, true));
				c.kure(katki("yildiz"), p, boyut * g, -t * 0.2F, renk(0xFFFFFF, 1, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KS_ISARET -> {
				c.yatay(katki("halka_kalin"), taban.add(0, h * 0.55, 0), boyut, t * 0.08F, renk(0xC8F040, 0.85F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, h * 0.55, 0), boyut * 1.15F, -t * 0.1F, renk(0xFFE060, 0.6F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

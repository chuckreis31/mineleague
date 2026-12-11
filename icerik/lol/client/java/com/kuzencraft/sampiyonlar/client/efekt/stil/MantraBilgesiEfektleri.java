package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.MantraBilgesi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.MantraBilgesi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Mantra Bilgesi görselleri (STIL_MB_*; kimlikler 18200-18299, sabitler {@link MantraBilgesi} sınıfında). Renk dili pembe-mor
 * ruh ateşi ve altın; güçlü yetenekler altın halkayla ayrılır. Bağ ortak {@link Efektler.Bag#ip} ipi kendi renginde.
 */
@StilSahibi(MantraBilgesi.class)
public final class MantraBilgesiEfektleri extends StilCizici {
	private static final int PEMBE = 0xFF4FA8, MOR = 0xB050FF, ALTIN = 0xFFC860, KREM = 0xFFE8F4;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		switch (ef.stil) {
			case STIL_MB_KURE, STIL_MB_KURE_G -> {
				boolean g = ef.stil == STIL_MB_KURE_G;
				ef.izCiz(c, p, g ? ALTIN : PEMBE, ef.boyut * 0.6F, "akis");
				c.kure(katki("patlama"), p, ef.boyut * 1.4F, t * 0.3F, renk(PEMBE, 0.75F * gorunur, true));
				c.kure(katki("parilti"), p, ef.boyut * 0.8F, 0, renk(KREM, gorunur, true));
				if (g) c.kure(katki("halka_ince"), p, ef.boyut * 2F, t * 0.2F, renk(ALTIN, 0.8F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float b = ef.boyut;
		switch (ef.stil) {
			case STIL_MB_PATLAMA -> {
				c.kure(katki("patlama"), p, b * buyu, t * 0.2F, renk(PEMBE, 0.85F * sonme, true));
				c.kure(katki("parilti"), p, b * buyu * 0.6F, 0, renk(KREM, sonme, true));
				c.yatay(katki("halka_kalin"), p.add(0, -0.3, 0), b * buyu * 1.1F, t * 0.1F, renk(MOR, 0.7F * sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		switch (ef.stil) {
			case STIL_MB_ALAN -> {
				// Güçlü kürenin alanı: daralan altın halka (patlama anı), içinde yanan pembe zemin
				float s = solma(o, 0.08F, 0.05F);
				Vec3 p = ef.p.add(0, 0.04, 0);
				c.yatay(katki("halka_kalin"), p, ef.r, t * 0.06F, renk(PEMBE, 0.7F * s, true));
				c.yatay(katki("yildiz"), p.add(0, 0.01, 0), ef.r * 0.9F, -t * 0.04F, renk(MOR, 0.35F * s, true));
				c.yatay(katki("halka_ince"), p.add(0, 0.02, 0), ef.r * (1 - o * 0.85F), 0, renk(ALTIN, 0.9F * s, true));
				for (int k = 0; k < 5; k++) {
					double a = k * TAM / 5 + t * 0.05;
					Vec3 u = p.add(Math.cos(a) * ef.r * 0.6, 0.2 + 0.3 * Math.sin(t * 0.2 + k), Math.sin(a) * ef.r * 0.6);
					c.kure(katki("parilti"), u, 0.3F, 0, renk(PEMBE, 0.6F * s, true));
				}
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_MB_KOK -> {
				// Kök: ayakta iki dönen mühür halkası
				c.yatay(katki("halka_kalin"), taban.add(0, 0.05, 0), 0.9F, t * 0.1F, renk(PEMBE, 0.8F * s, true));
				c.yatay(katki("yildiz"), taban.add(0, 0.07, 0), 0.7F, -t * 0.08F, renk(ALTIN, 0.6F * s, true));
			}
			case STIL_MB_KALKAN -> {
				float b = ef.boyut;
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.1, 0), 0.9F * b, t * 0.1F, renk(PEMBE, 0.5F * s, true));
					return;
				}
				c.kure(katki("parilti"), taban.add(0, h * 0.55, 0), h * 0.75F * b, 0, renk(PEMBE, 0.22F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, h * 0.5, 0), 0.8F * b, t * 0.2F, renk(b > 1.2F ? ALTIN : KREM, 0.7F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, h * 0.9, 0), 0.6F * b, -t * 0.25F, renk(MOR, 0.6F * s, true));
			}
			case STIL_MB_MANTRA -> {
				// Sözün Gücü: başın üstünde altın hale, iki elin hizasında yanan pembe kor
				if (Ciz.kendiGozunden(e)) return;
				c.yatay(katki("halka_kalin"), taban.add(0, h + 0.25, 0), 0.45F, t * 0.15F, renk(ALTIN, 0.8F * s, true));
				double a = Math.toRadians(-e.getYRot());
				for (int i = -1; i <= 1; i += 2) {
					Vec3 el = taban.add(Math.cos(a) * 0.45 * i, h * 0.45, -Math.sin(a) * 0.45 * i);
					c.kure(katki("patlama"), el, 0.35F + 0.05F * (float) Math.sin(t * 0.4F), t * 0.3F, renk(PEMBE, 0.8F * s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		if (ef.stil == STIL_MB_BAG) {
			Efektler.Bag.ip(c, a, b, t, s, uz, ef.kalinlik, PEMBE, KREM);
			return;
		}
		super.bag(c, ef, a, b, o, t, s, uz);
	}
}

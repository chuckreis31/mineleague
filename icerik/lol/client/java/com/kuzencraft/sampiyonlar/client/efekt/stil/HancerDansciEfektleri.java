package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.HancerDansci.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.HancerDansci;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Hançer Dansçısı görselleri (STIL_HD_*; kimlikler 1400-1499,
 * sabitler {@link HancerDansci} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(HancerDansci.class)
public final class HancerDansciEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_HD_HANCER -> {
				ef.izCiz(c, p, 0xC82838, 0.35F * boyut, "isin");
				c.kure(katki("kilic"), p, boyut * 1.5F, t * 1.2F, renk(0xE8E8F0, gorunur, true));
				c.kure(katki("parilti"), p, boyut * 1.4F, 0, renk(0xFF3A4A, 0.7F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_HD_DONUS -> {
				// Dönen kızıl kesik: yatay hilaller hızla döner, ince beyaz halka genişler
				for (int k = 0; k < 3; k++) {
					c.yatay(katki("hilal"), p.add(0, (k - 1) * 0.25, 0), boyut * buyu, t * 0.9F + k * TAM / 3, renk(k == 1 ? 0xFFFFFF : 0xE8283A, sonme, true));
				}
				c.yatay(katki("halka_ince"), p.add(0, -0.8, 0), boyut * (0.3F + o), 0, renk(0xFF6A7A, sonme, true));
			}
			case STIL_HD_SUNPO -> {
				c.kure(katki("parilti"), p, boyut * buyu * 1.4F, 0, renk(0xFF2A44, sonme, true));
				c.kure(katki("yildiz"), p, boyut * buyu, t * 0.4F, renk(0xFFFFFF, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_HD_UYARI -> {
				// Hançerin düşeceği yer: halka içe doğru daralır, düşünce kapanır
				c.yatay(katki("halka_ince"), p, r * (1.6F - o * 0.6F), t * 0.1F, renk(0xFF3A4A, 0.5F + 0.5F * o, true));
				c.yatay(saydam("daire"), p.add(0, -0.01, 0), r * o, 0, renk(0x400810, 0.5F * o, false));
			}
			case STIL_HD_YERDE -> {
				float s = solma(o, 0.05F, 0.1F);
				float nabiz = 0.85F + 0.15F * Mth.sin(t * 0.4F);
				c.yatay(katki("halka_kalin"), p, r * nabiz, t * 0.05F, renk(0xE8283A, 0.8F * s, true));
				c.kure(katki("kilic"), p.add(0, 0.55, 0), 0.9F, 0.8F, renk(0xF0F0FF, s, true));
				c.kure(katki("parilti"), p.add(0, 0.5, 0), 1.0F, 0, renk(0xFF3A4A, 0.5F * s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_HD_HAZIRLIK -> {
				c.yatay(katki("ruzgar"), taban.add(0, 0.08, 0), boyut, t * 0.4F, renk(0xFF3A4A, 0.8F * s * (1 - o), true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), boyut * 0.7F, -t * 0.3F, renk(0xFFFFFF, 0.6F * s * (1 - o), true));
			}
			case STIL_HD_LOTUS -> {
				// Çevrede dönen bıçaklar: iki kat, ters yönde; yerde kızıl çember
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut * 4, t * 0.1F, renk(0xC82838, 0.6F * s, true));
				for (int k = 0; k < 8; k++) {
					double a = k * TAM / 8 + t * 0.5 * (k % 2 == 0 ? 1 : -1);
					double r = boyut * (k % 2 == 0 ? 1.0 : 1.6);
					Vec3 q = taban.add(Math.cos(a) * r, h * (0.45 + 0.1 * (k % 2)), Math.sin(a) * r);
					c.kure(katki("kilic"), q, 0.7F, (float) a * 2, renk(0xF0E8F0, s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

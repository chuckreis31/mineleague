package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.DisliProfesor.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.DisliProfesor;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Dişli Profesör görselleri (STIL_DP_*; kimlikler 19200-19299, sabitler {@link DisliProfesor} sınıfında). Renk dili: bakır,
 * pirinç ve elektrik mavisi; üstün taret turuncu. Yöntemlerin bağlamı: {@link StilCizici}.
 */
@StilSahibi(DisliProfesor.class)
public final class DisliProfesorEfektleri extends StilCizici {
	private static final int MAVI = 0x50C8FF, BEYAZ = 0xE8F8FF, BAKIR = 0xC87A3A, PIRINC = 0xE8C060, TURUNCU = 0xFF8A30;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		switch (ef.stil) {
			case STIL_DP_ATIS, STIL_DP_USTUN_ATIS -> {
				int rgb = ef.stil == STIL_DP_ATIS ? MAVI : TURUNCU;
				ef.izCiz(c, p, rgb, ef.boyut * 0.5F, "isin");
				c.kure(katki("parilti"), p, ef.boyut * 1.6F, 0, renk(rgb, 0.8F * gorunur, true));
				c.kure(katki("parilti"), p, ef.boyut * 0.7F, 0, renk(BEYAZ, gorunur, true));
			}
			case STIL_DP_ROKET -> {
				// Mikro roket: pirinç gövde, arkasında gri duman ve turuncu alev
				Vec3 yon = ef.hizVek == null || ef.hizVek.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : ef.hizVek.normalize();
				ef.izCiz(c, p, 0xB0B0B0, 0.25F, "ruzgar");
				c.tup(saydam("beyaz"), p.subtract(yon.scale(0.35)), p, 0.07F, 6, renk(PIRINC, gorunur, false), 0, 1, 0);
				c.kure(katki("parilti"), p.subtract(yon.scale(0.45)), 0.3F, t, renk(TURUNCU, 0.9F * gorunur, true));
			}
			case STIL_DP_BOMBA -> {
				// Fırtına bombası: dönen bakır küre, çevresinde mavi kıvılcımlar
				c.kure(saydam("daire"), p, 0.32F, t * 0.3F, renk(BAKIR, gorunur, false));
				c.kure(katki("simsek"), p, 0.7F, t * 0.6F, renk(MAVI, 0.8F * gorunur, true));
				ef.izCiz(c, p, MAVI, 0.12F, "isin");
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		switch (ef.stil) {
			case STIL_DP_ISIN, STIL_DP_USTUN_ISIN -> {
				int rgb = ef.stil == STIL_DP_ISIN ? MAVI : TURUNCU;
				float s = 1 - o;
				float w = Math.max(0.08F, ef.genislik * Mth.sin((float) Math.PI * Math.min(1, o * 2 + 0.15F)));
				c.tup(katki("isin"), ef.a, ef.b, w, 8, renk(rgb, 0.8F * s, true), -t * 0.8F, uzunluk / 4, 0);
				c.tup(katki("simsek"), ef.a, ef.b, w * 0.45F, 6, renk(BEYAZ, s, true), -t * 1.2F, uzunluk / 3, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_DP_ROKET_PATLAMA -> {
				c.kure(katki("patlama"), p, boyut * buyu * 1.4F, t * 0.2F, renk(TURUNCU, sonme, true));
				c.kure(saydam("daire"), p, boyut * buyu, 0, renk(0x606060, 0.5F * sonme, false));
			}
			case STIL_DP_FIRTINA -> {
				c.yatay(katki("halka_kalin"), p, boyut * buyu, t * 0.1F, renk(MAVI, 0.9F * sonme, true));
				c.yatay(katki("simsek"), p.add(0, 0.05, 0), boyut * buyu * 0.9F, -t * 0.2F, renk(BEYAZ, 0.8F * sonme, true));
				c.kure(katki("parilti"), p.add(0, 0.5, 0), boyut * 0.6F * buyu, 0, renk(MAVI, 0.6F * sonme, true));
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 + o * 3;
					Vec3 u = p.add(Math.cos(a) * boyut * buyu, 0.2, Math.sin(a) * boyut * buyu);
					c.serit(katki("simsek"), p.add(0, 0.6, 0), u, 0.25F, renk(BEYAZ, sonme, true), t * 0.3F, 1, 0);
				}
			}
			case STIL_DP_KURULUM -> {
				c.yatay(katki("halka_ince"), p, boyut * buyu, t * 0.2F, renk(PIRINC, sonme, true));
				c.yatay(katki("yildiz"), p.add(0, 0.02, 0), boyut * buyu * 0.7F, -t * 0.3F, renk(BAKIR, 0.8F * sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		if (ef.stil == STIL_DP_GUCLU) {
			// Büyük Güncelleme: başın üstünde dönen üç dişli
			if (Ciz.kendiGozunden(e)) return;
			for (int k = 0; k < 3; k++) {
				double a = k * TAM / 3 + t * 0.08;
				Vec3 u = taban.add(Math.cos(a) * 0.55, h + 0.35, Math.sin(a) * 0.55);
				c.kure(katki("yildiz"), u, 0.35F, t * 0.2F * (k % 2 == 0 ? 1 : -1), renk(PIRINC, s, true));
			}
			c.kure(katki("parilti"), taban.add(0, h + 0.35, 0), 0.5F, 0, renk(MAVI, 0.5F * s, true));
			return;
		}
		super.varlik(c, ef, e, taban, h, o, t, s);
	}
}

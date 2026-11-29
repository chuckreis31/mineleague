package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.GolgeUstasi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.siluet;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.GolgeUstasi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Gölge Ustası görselleri (STIL_GU_*; kimlikler 1600-1699,
 * sabitler {@link GolgeUstasi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(GolgeUstasi.class)
public final class GolgeUstasiEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_GU_SURIKEN -> {
				ef.izCiz(c, p, 0xC81A2A, 0.3F * boyut, "isin");
				c.kure(katki("parilti"), p, boyut * 1.5F, 0, renk(0xFF2A3A, 0.6F * gorunur, true));
				c.kure(saydam("yildiz"), p, boyut * 1.3F, t * 1.6F, renk(0x14101A, gorunur, false));
				c.kure(katki("yildiz"), p, boyut * 0.9F, t * 1.6F, renk(0xFF5060, gorunur, true));
			}
			case STIL_GU_KAYMA -> {
				// Kayan gölge: silüet + mor duman izi (p ayak hizasının biraz üstü)
				ef.izCiz(c, p.add(0, 0.9, 0), 0x6A2AB0, 0.9F, "akis");
				siluet(c, p.add(0, -0.1, 0), 1.85F, gorunur);
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_GU_KESIK -> {
				// Gölge Kesiği: kara ve kızıl hilaller hızla döner, ince halka genişler
				for (int k = 0; k < 3; k++) {
					Vec3 q = p.add(0, (k - 1) * 0.3, 0);
					c.yatay(saydam("hilal"), q, boyut * buyu, t * 0.8F + k * TAM / 3, renk(0x120A18, 0.85F * sonme, false));
					c.yatay(katki("hilal"), q.add(0, 0.02, 0), boyut * buyu * 0.92F, t * 0.8F + k * TAM / 3, renk(k == 1 ? 0xFFFFFF : 0xE8203A, sonme, true));
				}
				c.yatay(katki("halka_ince"), p.add(0, -0.9, 0), boyut * (0.4F + o), 0, renk(0xB03AE0, sonme, true));
			}
			case STIL_GU_PATLAMA -> {
				c.kure(saydam("karanlik_kure"), p, boyut * buyu * 0.9F, t * 0.1F, renk(0xFFFFFF, sonme, false));
				c.kure(katki("patlama"), p, boyut * buyu * 1.2F, t * 0.1F, renk(0xFF2030, sonme, true));
				c.yatay(katki("halka_kalin"), p.add(0, -0.9, 0), boyut * buyu, t * 0.05F, renk(0xE8203A, sonme, true));
				c.yatay(katki("yildiz"), p.add(0, -0.88, 0), boyut * buyu * 1.2F, -t * 0.04F, renk(0x8A1AE0, sonme * 0.8F, true));
			}
			case STIL_GU_DUMAN -> {
				c.kure(saydam("parilti"), p, boyut * buyu * 1.6F, 0, renk(0x140A1E, 0.9F * sonme, false));
				c.kure(katki("parilti"), p, boyut * buyu * 1.2F, 0, renk(0x8A3AE0, 0.7F * sonme, true));
				c.kure(katki("yildiz"), p, boyut * buyu * 0.7F, t * 0.3F, renk(0xFF3A50, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		switch (ef.stil) {
			case STIL_GU_GOLGE -> {
				float s = solma(o, 0.04F, 0.08F);
				c.yatay(saydam("daire"), p.add(0, 0.005, 0), 0.75F, 0, renk(0x0A0610, 0.6F * s, false));
				c.yatay(katki("halka_ince"), p.add(0, 0.01, 0), 0.8F, t * 0.08F, renk(0x8A2AD8, 0.8F * s, true));
				siluet(c, p, 1.85F, s * (0.85F + 0.15F * Mth.sin(t * 0.3F)));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		Vec3 a = ef.a;
		Vec3 b = ef.b;
		float genislik = ef.genislik;
		switch (ef.stil) {
			case STIL_GU_KAYMA -> {
				c.tup(katki("akis"), a, b, genislik * 0.5F * (1 - o), 6, renk(0x8A2AD8, 1 - o, true), -t * 0.6F, uzunluk / 3, 0);
				c.tup(katki("akis"), a, b, genislik * 0.15F * (1 - o), 6, renk(0xFF3A50, 1 - o, true), -t * 0.6F, uzunluk / 3, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_GU_ISARET -> {
				// Ölüm İşareti: başın üstünde dönen kızıl simge; yerde daralan halka, sona doğru hızlanan nabız
				float nabiz = 0.8F + 0.2F * Mth.sin(t * (0.3F + o * 1.2F));
				c.kure(katki("yildiz"), taban.add(0, h + 0.6, 0), 0.9F * nabiz, t * 0.15F, renk(0xFF2030, s, true));
				c.kure(saydam("yildiz"), taban.add(0, h + 0.6, 0), 0.6F * nabiz, t * 0.15F, renk(0x100810, 0.8F * s, false));
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut * (1.6F - o), t * 0.05F, renk(0xE8203A, 0.8F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.KurmaliBebek.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.KurmaliBebek;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Kurmalı Bebek görselleri (STIL_KUR_*; kimlikler 4800-4899,
 * sabitler {@link KurmaliBebek} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(KurmaliBebek.class)
public final class KurmaliBebekEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KUR_TOP_UCUS -> {
				// Top: pirinç küre, arkasında mavi enerji izi
				ef.izCiz(c, p, 0x40A8FF, 0.45F * boyut, "isin");
				c.kure(saydam("kaya"), p, boyut * 0.9F, t * 0.3F, renk(0xC8A050, gorunur, false));
				c.kure(katki("halka_ince"), p, boyut * 1.4F, t * 0.4F, renk(0x60C0FF, 0.9F * gorunur, true));
				c.kure(katki("parilti"), p, boyut * 1.8F, 0, renk(0x2A80FF, 0.6F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KUR_SOK -> {
				// Şok Dalgası: içe çöken mavi-beyaz dalga + ortada parlama
				Vec3 yer = p.add(0, 0.08, 0);
				float r = boyut * (1.15F - 0.85F * o);
				c.yatay(katki("halka_kalin"), yer, r, t * 0.1F, renk(0x50B8FF, sonme, true));
				c.yatay(katki("ruzgar"), yer.add(0, 0.02, 0), r * 0.9F, -t * 0.12F, renk(0xC0EAFF, sonme * 0.8F, true));
				c.silindir(katki("duvar"), yer, r, 1.6F, 28, renk(0x3A90FF, sonme * 0.5F, true), 6, -t * 0.08F);
				c.kure(katki("parilti"), p.add(0, 1.0, 0), boyut * 0.6F * o, 0, renk(0xE0F4FF, sonme, true));
			}
			case STIL_KUR_ISABET -> {
				c.kure(katki("simsek"), p, boyut * buyu * 1.4F, t * 0.4F, renk(0x80D0FF, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.6F, 0, renk(0x2A80FF, sonme * 0.8F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_KUR_TOP -> {
				// Yerdeki top: süzülen pirinç küre + dönen dişli halka, yerde gölge
				float s = solma(o, 0.02F, 0.02F);
				Vec3 m = p.add(0, 1.1 + 0.12 * Mth.sin(t * 0.15F), 0);
				c.yatay(saydam("daire"), p, 0.45F, 0, renk(0x101828, 0.5F * s, false));
				c.kure(saydam("kaya"), m, 0.75F, t * 0.05F, renk(0xD0A858, s, false));
				c.kure(katki("halka_kalin"), m, 1.05F, t * 0.15F, renk(0x60C0FF, 0.8F * s, true));
				c.yatay(katki("halka_ince"), m, 0.75F, -t * 0.1F, renk(0xFFD890, 0.7F * s, true));
				c.kure(katki("parilti"), m, 1.6F, 0, renk(0x3A90FF, 0.4F * s, true));
			}
			case STIL_KUR_AHENK -> {
				// Ahenksizlik: mavi elektrik alanı (dalgalanan halkalar, şimşek parıltıları)
				float s = solma(o, 0.05F, 0.15F);
				c.yatay(saydam("daire"), p, r, 0, renk(0x0A2050, 0.45F * s, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.01, 0), r, t * 0.08F, renk(0x40A8FF, 0.9F * s, true));
				c.yatay(katki("ruzgar"), p.add(0, 0.02, 0), r * 0.85F, -t * 0.15F, renk(0x90D8FF, 0.7F * s, true));
				for (int k = 0; k < 5; k++) {
					double a = k * TAM / 5 + t * 0.3;
					c.kure(katki("simsek"), p.add(Math.cos(a) * r * 0.6, 0.4, Math.sin(a) * r * 0.6), 0.7F, t * 0.6F + k, renk(0xC0EAFF, 0.8F * s, true));
				}
			}
			case STIL_KUR_UYARI -> {
				// Şok Dalgası hazırlığı: daralan halka
				c.yatay(katki("halka_ince"), p, r * (1.3F - 0.3F * o), t * 0.1F, renk(0x60C0FF, 0.4F + 0.6F * o, true));
				c.yatay(saydam("daire"), p.add(0, -0.01, 0), r * o, 0, renk(0x0A2A60, 0.4F * o, false));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_KUR_TOP_BAGLI -> {
				// Bağlı top: birimin omzu üstünde dönen küre (birinci şahısta yalnız ayak halkası)
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), 0.9F, t * 0.1F, renk(0x60C0FF, 0.6F * s, true));
					return;
				}
				double a = t * 0.12;
				Vec3 m = taban.add(Math.cos(a) * (e.getBbWidth() * 0.5 + 0.55), h * 0.85, Math.sin(a) * (e.getBbWidth() * 0.5 + 0.55));
				c.kure(saydam("kaya"), m, 0.6F, t * 0.05F, renk(0xD0A858, s, false));
				c.kure(katki("halka_kalin"), m, 0.85F, t * 0.15F, renk(0x60C0FF, 0.8F * s, true));
				c.kure(katki("parilti"), m, 1.3F, 0, renk(0x3A90FF, 0.4F * s, true));
			}
			case STIL_KUR_KALKAN -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.0F, t * 0.08F, renk(0x50B0FF, 0.7F * s, true));
					return;
				}
				c.kure(katki("halka_kalin"), taban.add(0, h * 0.5, 0), Math.max(1.2F, h * 0.75F), -t * 0.06F, renk(0x60C0FF, 0.6F * s, true));
				c.silindir(katki("ruzgar"), taban, e.getBbWidth() * 0.8F + 0.2F, h, 14, renk(0xA0E0FF, 0.4F * s, true), 3, t * 0.05F);
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

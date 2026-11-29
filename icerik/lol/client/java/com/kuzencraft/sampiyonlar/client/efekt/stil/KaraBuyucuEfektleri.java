package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.KaraBuyucu.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.KaraBuyucu;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Kara Büyücü görselleri (STIL_KB_*; kimlikler 100-199,
 * sabitler {@link KaraBuyucu} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(KaraBuyucu.class)
public final class KaraBuyucuEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		int yas = ef.yas;
		int id = ef.id;
		switch (ef.stil) {
			case STIL_KB_DARBE -> {
				ef.izCiz(c, p, 0x6A2AC8, 0.55F * boyut, "isin");
				c.kure(katki("parilti"), p, boyut * (1.9F + 0.15F * Mth.sin(t * 0.8F)), 0, renk(0x9A40FF, 0.9F * gorunur, true));
				c.kure(saydam("karanlik_kure"), p, boyut, t * 0.1F, renk(0xFFFFFF, gorunur, false));
			}
			case STIL_KB_PATLAMA_MERMI -> {
				ef.izCiz(c, p, 0x5A2AA8, 0.7F * boyut, "isin");
				c.kure(katki("parilti"), p, boyut * (2.6F + 0.2F * Mth.sin(t)), 0, renk(0xC8A0FF, gorunur, true));
				c.kure(saydam("karanlik_kure"), p, boyut * 1.2F, -t * 0.15F, renk(0xFFFFFF, gorunur, false));
				// Çıtırdayan elektrik arkları: her tick farklı
				long tohum = (long) yas * 7919L + id;
				for (int i = 0; i < 3; i++) {
					double a1 = ((tohum * (i + 3)) % 628) / 100.0, a2 = a1 + 0.8 + ((tohum * (i + 7)) % 100) / 100.0;
					double r = boyut * 0.9;
					Vec3 u1 = p.add(Math.cos(a1) * r, Math.sin(a1 * 1.3) * r, Math.sin(a1) * r);
					Vec3 u2 = p.add(Math.cos(a2) * r * 1.3, Math.sin(a2 * 0.7) * r, Math.sin(a2) * r * 1.3);
					c.serit(katki("simsek"), u1, u2, 0.25F, renk(0xE8E0FF, gorunur, true), 0, 1, 0);
				}
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KB_DARBE_ATIS -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.3F, t * 0.2F, renk(0xFFE070, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.6F, 0, renk(0xA040FF, sonme, true));
			}
			case STIL_KB_MOR_PATLAMA -> {
				c.kure(katki("patlama"), p, boyut * buyu * 1.4F, t * 0.1F, renk(0xB050FF, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.8F, 0, renk(0x7A2AE0, sonme * 0.9F, true));
			}
			case STIL_KB_MADDE_KUBBE -> {
				// Dev eflatun kubbe + altın kenar + şimşek çatlakları
				c.kure(katki("parilti"), p.add(0, boyut * 0.35, 0), boyut * 2.4F * buyu, 0, renk(0xE040FF, sonme, true));
				c.kure(katki("halka_kalin"), p.add(0, boyut * 0.35, 0), boyut * 2.2F * buyu, 0, renk(0xFFA040, sonme * 0.9F, true));
				c.kure(katki("patlama"), p.add(0, boyut * 0.35, 0), boyut * 1.8F * buyu, t * 0.05F, renk(0xFFFFFF, sonme * 0.7F, true));
				c.yatay(katki("halka_kalin"), p.add(0, 0.05, 0), boyut * 1.1F * buyu, 0, renk(0xFF9A40, sonme, true));
			}
			case STIL_KB_SOK -> {
				c.yatay(katki("halka_kalin"), p.add(0, 0.06, 0), boyut * buyu, t * 0.05F, renk(0x6A7AFF, sonme, true));
				c.kure(katki("parilti"), p.add(0, 1, 0), boyut * buyu, 0, renk(0x8A6AFF, sonme, true));
				c.kure(katki("patlama"), p.add(0, 1, 0), boyut * buyu * 0.9F, -t * 0.1F, renk(0xE0D8FF, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_KB_MADDE_UYARI -> {
				// İnce mavi-mor halka; içi yavaş yavaş koyu mora dolar
				float s = solma(o, 0.1F, 0.05F);
				c.yatay(katki("halka_ince"), p, r * 1.08F, t * 0.02F, renk(0x7A6CFF, s * (0.7F + 0.3F * Mth.sin(t * 0.6F)), true));
				c.yatay(saydam("daire"), p.add(0, -0.01, 0), r * o, 0, renk(0x2A0A4A, 0.85F * s, false));
			}
			case STIL_KB_YANIK -> c.yatay(saydam("daire"), p, r, 0, renk(0x1A0628, 0.75F * (1 - o), false));
			default -> super.yer(c, ef, o, t);
		}
	}
}

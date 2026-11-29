package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.DengeBekcisi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.DengeBekcisi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Denge Bekçisi görselleri (STIL_DB_*; kimlikler 5300-5399,
 * sabitler {@link DengeBekcisi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(DengeBekcisi.class)
public final class DengeBekcisiEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_DB_KILIC_UCUS -> {
				// Geri uçan ruh kılıcı: mavi-mor iz, ortada dikey kılıç
				ef.izCiz(c, p, 0x7A9CFF, 0.5F * boyut, "isin");
				c.kure(katki("parilti"), p, boyut * 1.8F, 0, renk(0x6A70FF, 0.7F * gorunur, true));
				c.dikey(katki("kilic"), p.add(0, -0.9 * boyut, 0), 0.7F * boyut, 1.8F * boyut, t * 0.5F, 0, renk(0xC8D8FF, gorunur, true));
				c.dikey(katki("kilic"), p.add(0, -0.9 * boyut, 0), 0.7F * boyut, 1.8F * boyut, t * 0.5F + 1.57F, 0, renk(0x9AB0FF, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		int stil = ef.stil;
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_DB_ISABET, STIL_DB_R_VARIS -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.3F, t * 0.3F, renk(0xB8C8FF, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.6F, 0, renk(0x5A60F0, sonme * 0.8F, true));
				if (stil == STIL_DB_R_VARIS) c.silindir(katki("duvar"), p.add(0, -1, 0), boyut * 0.4F, 3.0F * (1 - o), 16, renk(0x7A90FF, sonme * 0.6F, true), 3, t * 0.1F);
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_DB_KILIC -> {
				// Süzülen ruh kılıcı: yerden yarım blok yukarıda, hafifçe sallanan dikey hayalet kılıç
				float s = solma(o, 0.0005F, 0.0F);
				Vec3 m = p.add(0, 0.5 + 0.12 * Mth.sin(t * 0.12F), 0);
				c.dikey(katki("kilic"), m, 0.8F, 2.0F, t * 0.02F, 0, renk(0xC0D0FF, 0.95F * s, true));
				c.dikey(katki("kilic"), m, 0.8F, 2.0F, t * 0.02F + 1.57F, 0, renk(0x8AA0FF, 0.95F * s, true));
				c.kure(katki("parilti"), m.add(0, 1.0, 0), 1.6F, 0, renk(0x5A60F0, 0.45F * s, true));
				c.yatay(katki("halka_ince"), p, 0.8F, t * 0.05F, renk(0x7A90FF, 0.6F * s, true));
			}
			case STIL_DB_SIGINAK_UYARI -> {
				float s = solma(o, 0.1F, 0.05F);
				c.yatay(katki("halka_ince"), p, r, t * 0.05F, renk(0x8AA0FF, 0.7F * s, true));
				c.yatay(saydam("daire"), p, r * o, 0, renk(0x5A70E0, 0.25F * s, false));
			}
			case STIL_DB_SIGINAK -> {
				// Ruh Sığınağı: yarı saydam mavi-mor kubbe ve yerde parlak halka
				float s = solma(o, 0.08F, 0.15F);
				c.yatay(katki("halka_kalin"), p, r, t * 0.06F, renk(0x8AA0FF, s, true));
				c.silindir(katki("duvar"), p, r, 2.6F, 32, renk(0x6A70FF, 0.35F * s, true), 8, t * 0.03F);
				c.kure(katki("halka_ince"), p.add(0, 0.8, 0), r * 1.9F, t * 0.02F, renk(0xA8B8FF, 0.25F * s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_DB_ATILIS -> {
				if (Ciz.kendiGozunden(e)) return;
				c.silindir(katki("ruzgar"), taban, e.getBbWidth() * 0.8F + 0.2F, h, 14, renk(0x7A50E0, 0.6F * s, true), 3, -t * 0.1F);
				c.kure(katki("parilti"), taban.add(0, h * 0.5, 0), h * 1.1F, 0, renk(0x3A2AA0, 0.5F * s, true));
			}
			case STIL_DB_KI -> c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), e.getBbWidth() * 0.8F + 0.4F, t * 0.1F, renk(0x8AB0FF, 0.8F * s, true));
			case STIL_DB_GUCLU -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), 0.9F, -t * 0.1F, renk(0x8AA0FF, 0.6F * s, true));
					return;
				}
				double a = Math.toRadians(-e.getYRot());
				Vec3 el = taban.add(Math.cos(a) * 0.4 + Math.sin(a) * 0.3, h * 0.55, Math.sin(a) * -0.4 + Math.cos(a) * 0.3);
				c.kure(katki("parilti"), el, 0.8F, 0, renk(0x6A80FF, 0.8F * s, true));
			}
			case STIL_DB_R_KALKAN -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.0F, t * 0.08F, renk(0x8AA0FF, 0.7F * s, true));
					return;
				}
				c.kure(katki("halka_kalin"), taban.add(0, h * 0.5, 0), Math.max(1.3F, h * 0.8F), t * 0.05F, renk(0x8AA0FF, 0.6F * s, true));
				c.kure(katki("parilti"), taban.add(0, h * 0.5, 0), Math.max(1.6F, h), 0, renk(0x4A50E0, 0.3F * s, true));
			}
			case STIL_DB_R_KANAL -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.2F, t * 0.1F, renk(0x8AA0FF, 0.8F * s, true));
					return;
				}
				c.silindir(katki("duvar"), taban, 0.9F, h + 3.0F * o, 16, renk(0x7A90FF, 0.55F * s, true), 3, -t * 0.08F);
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.3F, t * 0.1F, renk(0xA8B8FF, s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		float kalinlik = ef.kalinlik;
		switch (ef.stil) {
			case STIL_DB_R_BAG -> {
				c.serit(katki("isin"), a, b, kalinlik * 2.2F, renk(0x7A90FF, 0.7F * s, true), -t * 0.3F, uz / 3, 0);
				c.serit(katki("isin"), a, b, kalinlik * 0.8F, renk(0xD8E0FF, s, true), -t * 0.5F, uz / 3, 0);
			}
			default -> super.bag(c, ef, a, b, o, t, s, uz);
		}
	}
}

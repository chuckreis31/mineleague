package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.DerinDalgic.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;

import com.kuzencraft.sampiyonlar.champion.champions.DerinDalgic;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Derin Dalgıç görselleri (STIL_DD_*; kimlikler 3600-3699,
 * sabitler {@link DerinDalgic} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(DerinDalgic.class)
public final class DerinDalgicEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_DD_CAPA -> {
				// Tarama Halatı: dönen demir çapa (koyu çelik + yosun yeşili parıltı), zincir izi
				ef.izCiz(c, p, 0x90A0A8, 0.4F * boyut, "zincir");
				c.kure(saydam("kaya"), p, boyut * 1.2F, t * 0.5F, renk(0x707C88, gorunur, false));
				c.kure(katki("halka_kalin"), p, boyut * 1.5F, t * 0.5F, renk(0x40C0A0, 0.6F * gorunur, true));
				c.kure(katki("parilti"), p, boyut * 1.8F, 0, renk(0x2A6A70, 0.5F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_DD_DALGA -> {
				// Girdap: yerden fışkıran su halkası, köpük
				Vec3 yer = p.add(0, 0.05, 0);
				float r = boyut * (0.6F + 0.4F * o);
				c.yatay(katki("halka_kalin"), yer, r, t * 0.05F, renk(0x30A8E0, sonme, true));
				c.yatay(katki("ruzgar"), yer.add(0, 0.02, 0), r * 0.9F, -t * 0.08F, renk(0x80E0FF, sonme * 0.8F, true));
				c.silindir(katki("duvar"), yer, r, 1.2F * (1 - o * 0.5F), 24, renk(0x40B0F0, sonme * 0.6F, true), 6, t * 0.05F);
			}
			case STIL_DD_SOK -> {
				// Yeraltından ilerleyen dalga: yerde kabaran su kabarcığı + toprak çatlağı
				c.yatay(katki("catlak"), p.add(0, 0.06, 0), boyut * 1.2F, t * 0.1F, renk(0x40A0C0, sonme, true));
				c.kure(katki("parilti"), p.add(0, 0.3, 0), boyut * buyu * 1.4F, 0, renk(0x2080C0, sonme * 0.8F, true));
				c.kure(katki("halka_ince"), p.add(0, 0.2, 0), boyut * buyu, t * 0.3F, renk(0x90E8FF, sonme * 0.7F, true));
			}
			case STIL_DD_PATLAMA -> {
				// Derinlik Bombası: yükselen su gayzeri
				for (int k = 0; k < 5; k++) {
					c.kure(katki("parilti"), p.add(0, 0.3 + k * 0.7 * (0.3 + o), 0), (boyut * 1.2F - k * 0.12F * boyut) * buyu, 0,
							renk(k < 2 ? 0x2A90E0 : 0xB0F0FF, sonme * (1 - k * 0.12F), true));
				}
				c.yatay(katki("halka_kalin"), p.add(0, 0.05, 0), boyut * buyu * 1.3F, t * 0.05F, renk(0x40B8F0, sonme, true));
				c.kure(katki("yildiz"), p.add(0, 1.2, 0), boyut * buyu, t * 0.2F, renk(0xFFFFFF, sonme * 0.7F, true));
			}
			case STIL_DD_ISABET -> {
				c.kure(katki("parilti"), p, boyut * buyu * 1.3F, 0, renk(0x40B0F0, sonme, true));
				c.kure(katki("halka_ince"), p, boyut * buyu * 1.6F, t * 0.2F, renk(0xA0F0FF, sonme * 0.8F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_DD_KALKAN -> {
				// Titanın Gazabı: dönen su kabuğu
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.0F, t * 0.08F, renk(0x40B0F0, 0.7F * s, true));
					return;
				}
				Vec3 m = taban.add(0, h * 0.5, 0);
				float b = Math.max(1.2F, h * 0.75F);
				c.kure(katki("halka_kalin"), m, b, t * 0.06F, renk(0x40B8F0, 0.7F * s, true));
				c.silindir(katki("ruzgar"), taban, e.getBbWidth() * 0.8F + 0.2F, h, 14, renk(0x80E0FF, 0.45F * s, true), 3, t * 0.05F);
			}
			case STIL_DD_KOK -> {
				// Sarsan Darbe kökü: ayakta zincir halkası
				c.yatay(katki("halka_kalin"), taban.add(0, 0.08, 0), e.getBbWidth() * 0.7F + 0.25F, t * 0.08F, renk(0x40A0B0, s, true));
				c.silindir(katki("zincir"), taban, e.getBbWidth() * 0.65F, h * 0.4F, 10, renk(0xA0B0B8, 0.8F * s, true), 3, t * 0.05F);
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		float kalinlik = ef.kalinlik;
		switch (ef.stil) {
			case STIL_DD_ZINCIR -> {
				c.serit(katki("isin"), a, b, kalinlik * 3F, renk(0x2A80A0, 0.35F * s, true), 0, 1, 0);
				c.serit(katki("zincir"), a, b, kalinlik * 1.6F, renk(0xB0BCC4, s, true), -t * 0.1F, uz / 0.7F, 0);
			}
			default -> super.bag(c, ef, a, b, o, t, s, uz);
		}
	}
}

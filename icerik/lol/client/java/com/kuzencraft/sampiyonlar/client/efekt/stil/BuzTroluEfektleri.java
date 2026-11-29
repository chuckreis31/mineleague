package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.BuzTrolu.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.BuzTrolu;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Buz Trolü görselleri (STIL_BT_*; kimlikler 10020-10029,
 * sabitler {@link BuzTrolu} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(BuzTrolu.class)
public final class BuzTroluEfektleri extends StilCizici {
	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_BT_ISIRIK -> {
				// Isırık: buzdan çene kapanışı
				float kapan = 0.6F * (1 - Math.min(1, o * 3));
				c.kure(katki("hilal"), p.add(0, kapan, 0), boyut * 0.9F, (float) Math.PI, renk(0xD8F4FF, sonme, true));
				c.kure(katki("hilal"), p.add(0, -kapan, 0), boyut * 0.9F, 0, renk(0xD8F4FF, sonme, true));
				c.kure(katki("yildiz"), p, boyut * buyu * 1.2F, t * 0.3F, renk(0x7AC8F0, sonme * 0.8F, true));
			}
			case STIL_BT_ISABET -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.4F, t * 0.3F, renk(0xC8F0FF, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.3F, 0, renk(0x3A90E0, sonme * 0.7F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_BT_ALAN -> {
				// Donmuş Diyar: yerde buz pisti, çatlaklar ve parlayan kenar
				float s = solma(o, 0.03F, 0.08F);
				c.yatay(saydam("daire"), p, r, 0, renk(0xA8DCFF, 0.35F * s, false));
				c.yatay(katki("catlak"), p.add(0, 0.01, 0), r * 0.95F, 0.2F, renk(0xE0F6FF, 0.55F * s, true));
				c.yatay(katki("halka_kalin"), p.add(0, 0.02, 0), r, t * 0.01F, renk(0x6AC0FF, 0.8F * s, true));
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 + t * 0.01;
					float yuk = (t * 0.03F + k * 0.17F) % 1;
					c.kure(katki("yildiz"), p.add(Math.cos(a) * r * 0.7, 0.2 + yuk * 1.5, Math.sin(a) * r * 0.7), 0.4F, t * 0.1F,
							renk(0xE0F8FF, (1 - yuk) * s, true));
				}
			}
			case STIL_BT_SUTUN -> {
				// Buz Sütunu dibi: kırağı halkası (yavaşlatma alanı)
				float s = solma(o, 0.03F, 0.06F);
				c.yatay(katki("halka_ince"), p, r, t * 0.02F, renk(0x9AD8FF, 0.6F * s, true));
				c.yatay(katki("catlak"), p.add(0, 0.01, 0), r * 0.8F, 0.6F, renk(0xC8F0FF, 0.5F * s, true));
			}
			case STIL_BT_UYARI -> {
				// Buz Sütunu hazırlığı: büyüyen buz çatlağı
				c.yatay(katki("catlak"), p, r * (0.5F + 0.6F * o), 0.3F, renk(0xC0E8FF, 0.4F + 0.6F * o, true));
				c.yatay(katki("halka_ince"), p.add(0, 0.01, 0), r, -t * 0.1F, renk(0x6AB8F0, 0.8F, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_BT_ZINCIR -> {
				// Boyunduruk: buz prangaları
				float w = e.getBbWidth() * 0.7F + 0.25F;
				c.yatay(katki("halka_kalin"), taban.add(0, 0.25, 0), w, t * 0.1F, renk(0xB0E8FF, 0.9F * s, true));
				if (!Ciz.kendiGozunden(e)) c.yatay(katki("halka_kalin"), taban.add(0, h * 0.6, 0), w, -t * 0.1F, renk(0x7AC8F0, 0.8F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		float kalinlik = ef.kalinlik;
		switch (ef.stil) {
			case STIL_BT_BAG -> {
				// Boyunduruk: hedeften trole akan buz zinciri
				c.serit(katki("zincir"), a, b, kalinlik * 1.2F, renk(0x9AD8FF, s, true), -t * 0.05F, uz / 0.7F, 0);
				c.serit(katki("isin"), a, b, kalinlik * 2.2F, renk(0x3A90E0, 0.5F * s, true), -t * 0.4F, uz / 3, 0);
			}
			default -> super.bag(c, ef, a, b, o, t, s, uz);
		}
	}
}

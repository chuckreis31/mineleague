package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.SisNisancisi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.SisNisancisi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Sis Nişancısı görselleri (STIL_SN_*; kimlikler 16300-16399,
 * sabitler {@link SisNisancisi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(SisNisancisi.class)
public final class SisNisancisiEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_SN_W -> {
				// Son Kucak: kara sis küresi, yeşil dallar
				ef.izCiz(c, p, 0x40C890, 0.5F * boyut, "ruzgar");
				c.kure(saydam("karanlik_kure"), p, boyut * 1.2F, t * 0.3F, renk(0x0A1410, 0.9F * gorunur, false));
				c.kure(katki("halka_ince"), p, boyut * 1.6F, -t * 0.4F, renk(0x60FFB0, 0.8F * gorunur, true));
				c.kure(katki("simsek"), p, boyut * 1.8F, t * 0.5F, renk(0x40C890, 0.5F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_SN_ISABET -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.3F, t * 0.3F, renk(0xC0FFE0, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.4F, 0, renk(0x40C890, sonme * 0.8F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_SN_RUH -> {
				// Sis hayaleti: yerden bir blok yukarıda süzülen soluk yeşil ruh
				float s = solma(o, 0.05F, 0.1F);
				Vec3 m = p.add(0, 1.0 + 0.15 * Mth.sin(t * 0.15F), 0);
				c.kure(katki("parilti"), m, 1.4F, 0, renk(0x40C890, 0.6F * s, true));
				c.kure(saydam("siluet"), m, 0.9F, 0, renk(0x9AF0C8, 0.7F * s, false));
				c.yatay(katki("halka_ince"), p.add(0, 0.05, 0), r, t * 0.1F, renk(0x60FFB0, 0.6F * s, true));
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
			case STIL_SN_Q -> {
				// Delen Karanlık: koyu kenarlı, yeşil-beyaz çekirdekli ışın
				float s = 1 - o;
				c.tup(saydam("isin"), a, b, genislik * 0.7F, 8, renk(0x0A1410, 0.7F * s, false), 0, 1, 0);
				c.tup(katki("akis"), a, b, genislik * 0.45F, 8, renk(0x40C890, s, true), -t * 0.3F, uzunluk / 3, 0);
				c.serit(katki("isin"), a, b, genislik * 0.25F, renk(0xE0FFF0, s, true), 0, 1, 0);
			}
			case STIL_SN_R -> {
				// Şafak Gölgesi: dev altın-beyaz ışın, kenarda kara sis
				float s = solma(o, 0.05F, 0.4F);
				c.tup(katki("isin"), a, b, genislik * 0.55F, 12, renk(0xF0C860, 0.7F * s, true), 0, 1, 0);
				c.tup(katki("akis"), a, b, genislik * 0.3F, 10, renk(0xFFF4C0, s, true), -t * 0.4F, uzunluk / 6, 0);
				c.serit(saydam("isin"), a, b, genislik * 1.3F, renk(0x0A1410, 0.35F * s, false), 0, 1, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_SN_YAPIS -> {
				// Son Kucak: hedefi saran kara sis dalları (boyut 2 = kök)
				c.silindir(saydam("duvar"), taban, e.getBbWidth() * 0.7F + 0.1F, h * 0.9F, 12, renk(0x0A1410, 0.7F * s, false), 3, t * 0.05F);
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), e.getBbWidth() + 0.6F, -t * 0.1F, renk(0x40C890, s, true));
				if (boyut >= 2) c.yatay(katki("catlak"), taban.add(0, 0.04, 0), 1.6F, 0, renk(0x60FFB0, 0.7F * s, true));
			}
			case STIL_SN_SIS -> {
				// Kara Sis Laneti: koyu sis bulutu (boyut = yarıçap)
				Vec3 yer = taban.add(0, 0.05, 0);
				c.yatay(saydam("daire"), yer, boyut, 0, renk(0x0A1410, 0.45F * s, false));
				c.yatay(katki("ruzgar"), yer.add(0, 0.3, 0), boyut * 0.9F, t * 0.05F, renk(0x40C890, 0.35F * s, true));
				c.yatay(katki("halka_ince"), yer.add(0, 0.02, 0), boyut, -t * 0.03F, renk(0x60FFB0, 0.5F * s, true));
			}
			case STIL_SN_ISARET -> {
				// Kurtuluş işareti: hedefin üstünde kara sis halkası
				Vec3 ust = taban.add(0, h + 0.45, 0);
				c.yatay(katki("halka_kalin"), ust, 0.55F, t * 0.15F, renk(0x40C890, s, true));
				c.yatay(saydam("daire"), ust.add(0, -0.01, 0), 0.4F, 0, renk(0x0A1410, 0.7F * s, false));
			}
			case STIL_SN_KALKAN -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.0F, t * 0.08F, renk(0xF0C860, 0.7F * s, true));
					return;
				}
				c.silindir(katki("duvar"), taban, e.getBbWidth() * 0.8F + 0.2F, h * 1.05F, 16, renk(0xF0C860, 0.45F * s, true), 4, t * 0.05F);
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

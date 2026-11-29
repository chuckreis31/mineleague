package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.SacmaHaydut.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.SacmaHaydut;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Saçma Haydut görselleri (STIL_SH_*; kimlikler 17200-17299, sabitler {@link SacmaHaydut} sınıfında). Renk dili: barut
 * turuncusu, is grisi, pas rengi demir. Yöntemlerin bağlamı: {@link StilCizici}.
 */
@StilSahibi(SacmaHaydut.class)
public final class SacmaHaydutEfektleri extends StilCizici {
	private static final int ATES = 0xFF8A20, SARI = 0xFFE070, IS = 0x3A3A3A, PAS = 0x9A5A30;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		Vec3 yon = ef.hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : ef.hizVek.normalize();
		switch (ef.stil) {
			case STIL_SH_SACMA -> {
				c.serit(katki("isin"), p.subtract(yon.scale(1.1)), p, 0.12F, renk(ATES, gorunur, true), 0, 1, 0);
				c.kure(katki("parilti"), p, 0.28F, 0, renk(SARI, gorunur, true));
			}
			case STIL_SH_BARUT -> {
				ef.izCiz(c, p, PAS, 0.35F, "ruzgar");
				c.kure(katki("patlama"), p, boyut * 1.1F, t * 0.4F, renk(ATES, gorunur, true));
				c.kure(saydam("daire"), p, boyut * 0.5F, 0, renk(0x201810, 0.9F * gorunur, false));
			}
			case STIL_SH_KUTU -> {
				// İs Bulutu kutusu: dönen koyu teneke, arkasında gri duman
				ef.izCiz(c, p, 0x808080, 0.4F, "ruzgar");
				c.kure(saydam("daire"), p, boyut * 0.7F, t * 0.5F, renk(0x505860, gorunur, false));
				c.kure(katki("parilti"), p, boyut * 0.4F, 0, renk(ATES, 0.6F * gorunur, true));
			}
			case STIL_SH_SON -> {
				// Son Fişek: iri kızgın mermi, kalın ateş izi
				c.tup(katki("isin"), p.subtract(yon.scale(2.5)), p, 0.45F * boyut, 8, renk(ATES, 0.85F * gorunur, true), -t * 0.5F, 2, 0);
				c.kure(katki("patlama"), p, 1.4F * boyut, t * 0.4F, renk(SARI, gorunur, true));
				c.kure(saydam("daire"), p, 0.5F * boyut, 0, renk(0x2A1A10, gorunur, false));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_SH_FLAS -> {
				// Namlu: kısa sarı alev, ardından yükselen is
				c.kure(katki("patlama"), p, boyut * buyu, t * 0.3F, renk(ATES, sonme, true));
				c.kure(katki("yildiz"), p, boyut * buyu * 0.6F, -t * 0.4F, renk(SARI, sonme, true));
				c.kure(saydam("daire"), p.add(0, o * 0.8, 0), boyut * (0.6F + o), 0, renk(IS, 0.5F * sonme, false));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		Vec3 a = ef.a, b = ef.b;
		float g = ef.genislik;
		switch (ef.stil) {
			case STIL_SH_BARUT_YER -> {
				// Yerde bekleyen barut şeridi: yere serilmiş koyu toz lekeleri, üstünde yanıp sönen kıvılcımlar
				int n = Math.max(3, (int) (uzunluk / 0.6F));
				for (int k = 0; k <= n; k++) {
					Vec3 u = a.lerp(b, k / (double) n);
					c.yatay(saydam("daire"), u, g * 0.55F, k * 0.7F, renk(0x302418, 0.8F, false));
					float yan = 0.5F + 0.5F * (float) Math.sin(t * 0.9F + k * 1.7F);
					if (k % 2 == 0) c.kure(katki("parilti"), u.add(0, 0.15, 0), 0.25F + 0.2F * yan, 0, renk(ATES, (0.3F + 0.6F * o) * yan, true));
				}
			}
			case STIL_SH_BARUT_PATLAMA -> {
				// Şerit patlaması: hat boyunca ateş topları ve yükselen is
				float s = 1 - o;
				int n = Math.max(3, (int) (uzunluk / 1.2F));
				for (int k = 0; k <= n; k++) {
					Vec3 u = a.lerp(b, k / (double) n).add(0, 0.4 + o, 0);
					c.kure(katki("patlama"), u, g * (0.6F + o), t * 0.3F + k, renk(ATES, 0.85F * s, true));
					c.kure(saydam("daire"), u.add(0, o * 1.2, 0), g * 0.8F * (0.6F + o), 0, renk(IS, 0.35F * s, false));
				}
				c.yatay(katki("halka_kalin"), a.lerp(b, 0.5), uzunluk * 0.5F * (0.6F + o), 0, renk(SARI, 0.5F * s, true));
			}
			case STIL_SH_KONI -> {
				float s = 1 - o;
				c.tup(katki("patlama"), a, b, g * (0.4F + o), 8, renk(ATES, 0.7F * s, true), -t * 0.3F, uzunluk / 4, 0);
				c.tup(katki("isin"), a, b, g * 0.2F, 6, renk(SARI, 0.8F * s, true), 0, 1, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_SH_DUMAN -> {
				// İs Bulutu: üst üste yığılmış gri duman topakları, yavaşça döner
				float s = solma(o, 0.08F, 0.15F);
				c.yatay(saydam("daire"), p, r, 0, renk(0x202020, 0.45F * s, false));
				for (int k = 0; k < 9; k++) {
					double a = k * TAM / 9 + t * 0.01;
					double rr = r * (0.3 + 0.55 * ((k * 5) % 9) / 9.0);
					Vec3 u = p.add(Math.cos(a) * rr, 0.6 + 0.4 * Math.sin(t * 0.05 + k), Math.sin(a) * rr);
					c.kure(saydam("daire"), u, r * 0.55F, t * 0.01F, renk(k % 2 == 0 ? 0x4A4A4A : 0x606060, 0.55F * s, false));
				}
				c.kure(saydam("daire"), p.add(0, 1.4, 0), r * 0.9F, 0, renk(0x383838, 0.45F * s, false));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_SH_SERTLIK -> {
				// Sertlik: ayak çevresinde pas rengi demir halka, yığın başına bir perçin
				int n = Math.max(1, Math.round(ef.boyut));
				float r = 0.75F;
				c.yatay(katki("halka_kalin"), taban.add(0, 0.05, 0), r, t * 0.03F, renk(PAS, 0.6F * s, true));
				for (int k = 0; k < n; k++) {
					double a = k * TAM / 8 + t * 0.05;
					c.kure(katki("parilti"), taban.add(Math.cos(a) * r, 0.1, Math.sin(a) * r), 0.22F, 0, renk(0xD0A070, 0.8F * s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

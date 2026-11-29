package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.KorKiz.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.KorKiz;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Kor Kız görselleri (STIL_KZ_*; kimlikler 2200-2299,
 * sabitler {@link KorKiz} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(KorKiz.class)
public final class KorKizEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KZ_ATES -> {
				ef.izCiz(c, p, 0xFF6A10, 0.6F * boyut, "isin");
				c.kure(katki("patlama"), p, boyut * 1.6F, t * 0.5F, renk(0xFF7A20, gorunur, true));
				c.kure(katki("parilti"), p, boyut * 2.2F, 0, renk(0xFFB040, 0.7F * gorunur, true));
				c.kure(katki("parilti"), p, boyut * 0.8F, 0, renk(0xFFF6C0, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KZ_PATLAMA -> {
				c.kure(katki("patlama"), p, boyut * buyu * 1.3F, t * 0.2F, renk(0xFF6A10, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.7F, 0, renk(0xFFB040, sonme * 0.8F, true));
			}
			case STIL_KZ_INIS -> {
				// Ateş Ayısı inişi: alev sütunu + yer halkası
				c.yatay(katki("halka_kalin"), p.add(0, -0.45, 0), boyut * buyu, t * 0.05F, renk(0xFF5A10, sonme, true));
				c.yatay(katki("catlak"), p.add(0, -0.47, 0), boyut, 0.7F, renk(0xFFA030, sonme * 0.9F, true));
				for (int k = 0; k < 5; k++) {
					c.kure(katki("patlama"), p.add(0, k * 0.8 * (0.3 + o), 0), (2.2F - k * 0.3F) * buyu, t * 0.2F + k,
							renk(k < 2 ? 0xFF6A10 : 0xFFC040, sonme * (1 - k * 0.15F), true));
				}
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_KZ_AURA -> {
				float s = solma(o, 0.05F, 0.1F);
				c.yatay(katki("halka_kalin"), p, r, t * 0.05F, renk(0xFF6A10, (0.5F + 0.5F * o) * s, true));
				c.yatay(saydam("daire"), p.add(0, -0.01, 0), r * o, 0, renk(0x501008, 0.5F * s, false));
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
			case STIL_KZ_KONI -> {
				// Koni hâlinde yayılan alev: ağızdan uca açılan patlamalar
				Vec3 e = b.subtract(a);
				Vec3 yan = new Vec3(-e.z, 0, e.x);
				yan = yan.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : yan.normalize();
				float s = 1 - o;
				for (int i = 1; i <= 6; i++) {
					float k = i / 6F;
					if (k > o * 1.6F + 0.2F) break;
					Vec3 m = a.add(e.scale(k));
					for (int j = -1; j <= 1; j++) {
						Vec3 q = m.add(yan.scale(j * genislik * 0.35 * k));
						c.kure(katki("patlama"), q, 0.6F + 1.4F * k, t * 0.2F + i + j, renk(k < 0.5F ? 0xFFC040 : 0xFF5A10, s, true));
					}
				}
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KZ_KALKAN -> {
				for (int k = 0; k < 2; k++) {
					c.yatay(katki("halka_kalin"), taban.add(0, h * (0.25 + 0.4 * k), 0), 0.8F, t * (k == 0 ? 0.1F : -0.12F),
							renk(0xFF7A20, 0.8F * s, true));
				}
				if (!Ciz.kendiGozunden(e)) {
					c.silindir(katki("duvar"), taban, 0.7F, h, 14, renk(0xFF5010, 0.3F * s, true), 3, t * 0.08F);
				}
			}
			case STIL_KZ_AURA -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut, t * 0.03F, renk(0xFF5A10, 0.7F * s, true));
				c.yatay(saydam("daire"), taban.add(0, 0.05, 0), boyut, 0, renk(0x501008, 0.25F * s, false));
				for (int k = 0; k < 8; k++) {
					double a = k * TAM / 8 + t * 0.03;
					float yuk = (t * 0.04F + k * 0.13F) % 1;
					Vec3 q = taban.add(Math.cos(a) * boyut * 0.8, 0.2 + yuk * 1.5, Math.sin(a) * boyut * 0.8);
					c.kure(katki("patlama"), q, 0.5F, t * 0.2F + k, renk(0xFF8A20, (1 - yuk) * s, true));
				}
				// Ayının sırtında alevler
				c.kure(katki("patlama"), taban.add(0, h * 0.95, 0), 1.0F + 0.15F * Mth.sin(t * 0.5F), t * 0.2F, renk(0xFF7A20, 0.8F * s, true));
			}
			case STIL_KZ_HAZIR -> {
				for (int k = 0; k < 4; k++) {
					double a = k * TAM / 4 + t * 0.15;
					Vec3 q = taban.add(Math.cos(a) * 0.8, 0.3 + 0.25 * Mth.sin(t * 0.2F + k), Math.sin(a) * 0.8);
					c.kure(katki("parilti"), q, 0.35F, 0, renk(0xFFB040, 0.9F, true));
				}
			}
			case STIL_KZ_OFKE -> {
				for (int k = 0; k < 4; k++) {
					float yuk = (t * 0.08F + k * 0.25F) % 1;
					double a = k * TAM / 4 + t * 0.1;
					Vec3 q = taban.add(Math.cos(a) * e.getBbWidth() * 0.4, h * (0.4 + yuk * 0.9), Math.sin(a) * e.getBbWidth() * 0.4);
					c.kure(katki("patlama"), q, 0.9F, t * 0.3F + k, renk(0xFF3A10, (1 - yuk) * s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

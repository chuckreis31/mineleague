package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.KorsanKralice.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.KorsanKralice;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Korsan Kraliçe görselleri (STIL_KRK_*; kimlikler 6500-6599,
 * sabitler {@link KorsanKralice} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(KorsanKralice.class)
public final class KorsanKraliceEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		Vec3 hizVek = ef.hizVek;
		switch (ef.stil) {
			case STIL_KRK_KURSUN -> {
				// Altın kurşun, arkasında kızıl iz
				Vec3 yon = hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : hizVek.normalize();
				ef.izCiz(c, p, 0xE03040, 0.35F * boyut, "isin");
				c.serit(katki("isin"), p.subtract(yon.scale(boyut * 2.5)), p, 0.5F * boyut, renk(0xFFD050, gorunur, true), 0, 1, 0);
				c.kure(katki("parilti"), p, boyut * 1.5F, 0, renk(0xFFE8A0, gorunur, true));
			}
			case STIL_KRK_DALGA -> {
				Vec3 yon = hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : hizVek.normalize();
				c.serit(katki("isin"), p.subtract(yon.scale(2.2)), p, 0.18F * boyut + 0.08F, renk(0xFFC040, 0.9F * gorunur, true), 0, 1, 0);
				c.kure(katki("parilti"), p, 0.5F * boyut + 0.2F, 0, renk(0xFFF0C0, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KRK_ATIS -> {
				c.kure(katki("yildiz"), p, boyut * buyu, t * 0.3F, renk(0xFFE070, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.4F, 0, renk(0xFF5040, 0.6F * sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_KRK_YAGMUR -> {
				// Yağmur Yağdır: altın halka, içinde gökten düşen kurşun çizgileri
				float s = solma(o, 0.05F, 0.1F);
				c.yatay(katki("halka_kalin"), p, r, t * 0.03F, renk(0xFFC040, 0.8F * s, true));
				c.yatay(saydam("daire"), p.add(0, -0.01, 0), r, 0, renk(0x402010, 0.35F * s, false));
				for (int k = 0; k < 14; k++) {
					double a = k * 2.399 + (k % 3);
					double rr = r * Math.sqrt(((k * 37) % 14 + 0.5) / 14.0);
					float faz = ((t * 0.12F + k * 0.37F) % 1F);
					Vec3 alt = p.add(Math.cos(a) * rr, 0, Math.sin(a) * rr);
					Vec3 ust = alt.add(0, 4.5 * (1 - faz), 0);
					c.serit(katki("isin"), ust.add(0, 0.9, 0), ust, 0.12F, renk(0xFFE090, s, true), 0, 1, 0);
					if (faz > 0.85F) c.yatay(katki("halka_ince"), alt.add(0, 0.02, 0), 0.45F, 0, renk(0xFFD060, s, true));
				}
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KRK_ISARET -> {
				if (Ciz.kendiGozunden(e)) return;
				Vec3 ust = taban.add(0, h + 0.55, 0);
				c.kure(katki("kalp"), ust, 0.55F + 0.06F * Mth.sin(t * 0.3F), 0, renk(0xFF5A9A, s, true));
				c.kure(katki("parilti"), ust, 0.9F, 0, renk(0xFF2060, 0.4F * s, true));
			}
			case STIL_KRK_SALINIM -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut, t * 0.12F, renk(0xFF70B0, 0.8F * s, true));
				c.yatay(katki("yildiz"), taban.add(0, 0.07, 0), boyut * 0.8F, -t * 0.1F, renk(0xFFD060, 0.6F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

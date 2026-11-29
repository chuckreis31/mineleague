package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.AlevLordu.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.AlevLordu;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Alev Lordu görselleri (STIL_AL_*; kimlikler 3500-3599,
 * sabitler {@link AlevLordu} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(AlevLordu.class)
public final class AlevLorduEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_AL_KAVURMA -> {
				// Kavurma: kuyruklu ateş topu, koyu kızıl kenar
				ef.izCiz(c, p, 0xFF4A10, 0.8F * boyut, "isin");
				c.kure(katki("patlama"), p, boyut * 1.7F, t * 0.6F, renk(0xFF5A10, gorunur, true));
				c.kure(katki("parilti"), p, boyut * 2.4F, 0, renk(0xFF9A30, 0.7F * gorunur, true));
				c.kure(katki("parilti"), p, boyut * 0.8F, 0, renk(0xFFF0B0, gorunur, true));
			}
			case STIL_AL_SEKME -> {
				// Alevler Fırtınası: dönen iki alev halkalı ateş küresi
				ef.izCiz(c, p, 0xFF7A20, 0.6F * boyut, "isin");
				c.kure(katki("patlama"), p, boyut * 1.5F, t * 0.8F, renk(0xFF6A10, gorunur, true));
				c.kure(katki("halka_kalin"), p, boyut * 2.0F, t * 0.5F, renk(0xFFB040, 0.8F * gorunur, true));
				c.kure(katki("halka_ince"), p, boyut * 2.6F, -t * 0.4F, renk(0xFF4010, 0.6F * gorunur, true));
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
			case STIL_AL_PATLAMA -> {
				c.kure(katki("patlama"), p, boyut * buyu * 1.4F, t * 0.2F, renk(0xFF5010, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.9F, 0, renk(0xFFA030, sonme * 0.8F, true));
			}
			case STIL_AL_SUTUN -> {
				// Alev sütunu: yerde kor halkası, yukarı yükselen alev topları
				Vec3 yer = p.add(0, 0.05, 0);
				c.yatay(katki("halka_kalin"), yer, boyut * buyu, t * 0.05F, renk(0xFF4A10, sonme, true));
				c.yatay(katki("catlak"), yer.add(0, 0.01, 0), boyut, 0.4F, renk(0xFFA030, sonme * 0.9F, true));
				for (int k = 0; k < 6; k++) {
					float y = k * 0.7F * (0.3F + o * 1.4F);
					c.kure(katki("patlama"), p.add(0, 0.4 + y, 0), (boyut * 1.4F - k * 0.15F * boyut) * buyu, t * 0.2F + k,
							renk(k < 2 ? 0xFF5A10 : 0xFFB040, sonme * (1 - k * 0.12F), true));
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
			case STIL_AL_UYARI -> {
				// Alev Sütunu uyarısı: kızaran rün halkası
				float s = solma(o, 0.05F, 0.05F);
				c.yatay(saydam("daire"), p, r * o, 0, renk(0x501008, 0.5F * s, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.01, 0), r, t * 0.06F, renk(0xFF5A10, (0.4F + 0.6F * o) * s, true));
				c.yatay(katki("diken"), p.add(0, 0.02, 0), r * 0.85F, -t * 0.04F, renk(0xFFA040, 0.6F * s, true));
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
			case STIL_AL_ISIN -> {
				float s = 1 - o;
				c.tup(katki("isin"), a, b, genislik * 0.5F, 6, renk(0xFF6A10, s, true), -t * 0.4F, uzunluk / 2, 0);
				c.serit(katki("isin"), a, b, genislik * 0.4F, renk(0xFFF0B0, s, true), 0, 1, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_AL_YANMA -> {
				// Alev dilleri: yığın sayısı kadar dönen alev
				int n = Math.max(1, Math.round(boyut));
				for (int k = 0; k < 2 * n; k++) {
					float yuk = (t * 0.07F + k * 0.31F) % 1;
					double a = k * TAM / (2 * n) + t * 0.08;
					Vec3 q = taban.add(Math.cos(a) * e.getBbWidth() * 0.45, h * (0.15 + yuk * 0.8), Math.sin(a) * e.getBbWidth() * 0.45);
					c.kure(katki("patlama"), q, 0.35F + 0.12F * n, t * 0.3F + k, renk(n >= 3 ? 0xFF3A10 : 0xFF7A20, (1 - yuk) * s, true));
				}
			}
			case STIL_AL_HALKA -> {
				// 3 yığın: hedefin çevresinde daralan alev halkası
				float r = boyut * (1 - 0.6F * o);
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), r, t * 0.1F, renk(0xFF4A10, (0.5F + 0.5F * o) * s, true));
				c.yatay(katki("diken"), taban.add(0, 0.07, 0), r * 0.9F, -t * 0.08F, renk(0xFFB040, 0.7F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

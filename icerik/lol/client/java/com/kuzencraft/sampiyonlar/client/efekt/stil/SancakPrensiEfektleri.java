package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.SancakPrensi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.SancakPrensi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Sancak Prensi görselleri (STIL_SP_*; kimlikler 4700-4799,
 * sabitler {@link SancakPrensi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(SancakPrensi.class)
public final class SancakPrensiEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_SP_BAYRAK_UCUS -> {
				// Fırlatılan sancak: dönen direk + bayrak parıltısı
				ef.izCiz(c, p, 0xFFD060, 0.3F * boyut, "isin");
				Vec3 uc = p.add(Math.cos(t * 0.6) * 0.9 * boyut, 0.4 * boyut, Math.sin(t * 0.6) * 0.9 * boyut);
				c.serit(katki("isin"), p.subtract(uc.subtract(p)), uc, 0.15F * boyut, renk(0xFFE8A0, gorunur, true), 0, 1, 0);
				c.kure(katki("parilti"), uc, 0.9F * boyut, 0, renk(0x4A80FF, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_SP_DARBE -> {
				// Altın şok halkası, ortada yükselen ışık
				Vec3 yer = p.add(0, 0.06, 0);
				c.yatay(katki("halka_kalin"), yer, boyut * buyu, t * 0.05F, renk(0xFFC840, sonme, true));
				c.yatay(katki("catlak"), yer.add(0, 0.01, 0), boyut * 0.8F, 0.3F, renk(0xFFE8A0, sonme * 0.8F, true));
				c.silindir(katki("duvar"), yer, boyut * buyu, 1.0F * (1 - o), 24, renk(0xFFD060, sonme * 0.5F, true), 6, t * 0.05F);
			}
			case STIL_SP_ISABET -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.3F, t * 0.3F, renk(0xFFE070, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.6F, 0, renk(0xFFB020, sonme * 0.8F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_SP_BAYRAK -> {
				// Sancak: direk + dalgalanan bayrak; yerde soluk aura halkası (r = aura yarıçapı)
				float s = solma(o, 0.03F, 0.06F);
				c.yatay(katki("halka_ince"), p, r, t * 0.01F, renk(0xFFC840, 0.35F * s, true));
				c.yatay(katki("halka_kalin"), p.add(0, 0.01, 0), 1.0F, -t * 0.05F, renk(0xFFE070, 0.8F * s, true));
				c.tup(katki("isin"), p, p.add(0, 3.6, 0), 0.08F, 6, renk(0xFFE8A0, s, true), 0, 1, 0);
				c.kure(katki("yildiz"), p.add(0, 3.7, 0), 0.6F, t * 0.2F, renk(0xFFE070, s, true));
				for (int k = 0; k < 4; k++) {
					float dal = 0.18F * Mth.sin(t * 0.35F + k * 0.9F);
					c.dikey(katki("serit"), p.add(0.35 + k * 0.35, 2.4, dal * k * 0.4), 0.38F, 1.1F, (float) Math.PI / 2 + dal, 0,
							renk(k % 2 == 0 ? 0x2A5AE0 : 0x3A70FF, 0.9F * s, true));
				}
				c.kure(katki("parilti"), p.add(0, 2.9, 0), 1.6F, 0, renk(0xFFD060, 0.35F * s, true));
			}
			case STIL_SP_HALKA -> {
				// Kıyamet arazisi: kayaların dibinde altın kıvılcım halkası
				float s = solma(o, 0.03F, 0.1F);
				c.yatay(katki("halka_kalin"), p, r, t * 0.02F, renk(0xFFB830, 0.7F * s, true));
				c.yatay(katki("halka_ince"), p.add(0, 0.01, 0), r * 1.05F, -t * 0.01F, renk(0xFFE070, 0.5F * s, true));
				for (int k = 0; k < 10; k++) {
					double a = k * TAM / 10 + t * 0.02;
					float yuk = (t * 0.04F + k * 0.13F) % 1;
					c.kure(katki("parilti"), p.add(Math.cos(a) * r, 0.3 + yuk * 3.2, Math.sin(a) * r), 0.5F, 0, renk(0xFFD060, (1 - yuk) * s, true));
				}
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
			case STIL_SP_MIZRAK -> {
				// Ejder Darbesi: ileri saplanan altın mızrak; ucu öne doğru uzar, ucunda ejder parıltısı
				float s = 1 - o * o;
				float uz = Math.min(1, o * 4);
				Vec3 uc = a.add(b.subtract(a).scale(uz));
				c.tup(katki("isin"), a, uc, genislik * 0.25F, 6, renk(0xFFC840, s, true), -t * 0.4F, uzunluk / 2, 0);
				c.serit(katki("isin"), a, uc, genislik * 0.12F, renk(0xFFF4D0, s, true), 0, 1, 0);
				c.kure(katki("yildiz"), uc, genislik * 1.2F, t * 0.3F, renk(0xFFE070, s, true));
				c.kure(katki("parilti"), uc, genislik * 1.8F, 0, renk(0x4A80FF, 0.6F * s, true));
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_SP_KALKAN -> {
				// Altın Kalkan: gövdede altın kubbe (birinci şahısta ayak halkası)
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.0F, t * 0.08F, renk(0xFFC840, 0.7F * s, true));
					return;
				}
				c.kure(katki("halka_kalin"), taban.add(0, h * 0.5, 0), Math.max(1.2F, h * 0.75F), t * 0.05F, renk(0xFFD060, 0.6F * s, true));
				c.silindir(katki("duvar"), taban, e.getBbWidth() * 0.8F + 0.25F, h, 16, renk(0xFFE8A0, 0.35F * s, true), 4, t * 0.04F);
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

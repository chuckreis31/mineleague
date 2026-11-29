package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.DortKursun.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.DortKursun;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Dört Kurşun görselleri (STIL_DK_*; kimlikler 17100-17199, sabitler {@link DortKursun} sınıfında). Renk dili: koyu kırmızı,
 * altın ve krem (sahne perdesi ve çiçek). Yöntemlerin bağlamı: {@link StilCizici}.
 */
@StilSahibi(DortKursun.class)
public final class DortKursunEfektleri extends StilCizici {
	private static final int KIRMIZI = 0xB01828, ALTIN = 0xFFC850, KREM = 0xFFF0D8;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		Vec3 yon = ef.hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : ef.hizVek.normalize();
		switch (ef.stil) {
			case STIL_DK_ATIS -> {
				c.serit(katki("isin"), p.subtract(yon.scale(1.4)), p, 0.18F, renk(ALTIN, gorunur, true), 0, 1, 0);
				c.kure(katki("parilti"), p, 0.4F, 0, renk(KREM, gorunur, true));
			}
			case STIL_DK_DORDUNCU -> {
				// 4. kurşun: kalın kırmızı iz, altın çekirdek, çevresinde dönen dört kıvılcım
				c.serit(katki("isin"), p.subtract(yon.scale(2.6)), p, 0.45F, renk(KIRMIZI, gorunur, true), 0, 1, 0);
				c.serit(katki("isin"), p.subtract(yon.scale(1.6)), p, 0.2F, renk(ALTIN, gorunur, true), 0, 1, 0);
				c.kure(katki("yildiz"), p, 0.9F, t * 0.5F, renk(ALTIN, gorunur, true));
				for (int k = 0; k < 4; k++) {
					double a = t * 0.6 + k * TAM / 4;
					Vec3 yan = new Vec3(-yon.z, 0, yon.x).scale(Math.cos(a) * 0.35).add(0, Math.sin(a) * 0.35, 0);
					c.kure(katki("parilti"), p.add(yan), 0.25F, 0, renk(0xFF5040, gorunur, true));
				}
			}
			case STIL_DK_FISEK -> {
				// Zıplayan Fişek: dönen altın kapsül, kırmızı fitil izi
				ef.izCiz(c, p, KIRMIZI, 0.25F * boyut / 0.5F, "ruzgar");
				c.kure(katki("yildiz"), p, boyut * 1.2F, t * 0.7F, renk(ALTIN, gorunur, true));
				c.kure(saydam("daire"), p, boyut * 0.55F, 0, renk(0x501018, 0.8F * gorunur, false));
			}
			case STIL_DK_FINAL -> {
				// Büyük Final: uzun, parlak top mermisi izi
				float k = boyut;
				c.tup(katki("isin"), p.subtract(yon.scale(5 * k)), p, 0.35F * k, 8, renk(KIRMIZI, 0.8F * gorunur, true), -t * 0.4F, 2, 0);
				c.tup(katki("isin"), p.subtract(yon.scale(3 * k)), p, 0.15F * k, 8, renk(KREM, gorunur, true), -t * 0.6F, 2, 0);
				c.kure(katki("yildiz"), p, 1.3F * k, t * 0.4F, renk(ALTIN, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_DK_FLAS -> {
				c.kure(katki("yildiz"), p, boyut * buyu, t * 0.4F, renk(KREM, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.4F, 0, renk(ALTIN, 0.7F * sonme, true));
			}
			case STIL_DK_PATLAMA -> {
				// Çiçek patlaması: kırmızı taç yaprakları dışa açılır, altın çekirdek
				c.kure(katki("patlama"), p, boyut * buyu * 1.2F, t * 0.2F, renk(KIRMIZI, 0.8F * sonme, true));
				c.kure(katki("yildiz"), p, boyut * buyu * 0.7F, -t * 0.3F, renk(ALTIN, sonme, true));
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 + o;
					Vec3 u = p.add(Math.cos(a) * boyut * buyu * 0.9, 0, Math.sin(a) * boyut * buyu * 0.9);
					c.kure(katki("parilti"), u, boyut * 0.35F, 0, renk(0xFF6070, sonme, true));
				}
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		Vec3 a = ef.a, b = ef.b;
		float g = ef.genislik;
		switch (ef.stil) {
			case STIL_DK_HUKUM -> {
				// Uzak Hüküm: anlık uzun çizgi; kırmızı hale, krem çekirdek, hızla söner
				float s = 1 - o;
				float w = g * (float) Math.sqrt(Math.max(0, Mth.sin((float) Math.PI * Math.min(1, o * 2 + 0.1F))));
				c.tup(katki("isin"), a, b, Math.max(0.12F, w * 0.9F), 8, renk(KIRMIZI, 0.75F * s, true), -t * 0.6F, uzunluk / 6, 0);
				c.tup(katki("isin"), a, b, Math.max(0.05F, w * 0.3F), 8, renk(KREM, s, true), -t, uzunluk / 6, 0);
			}
			case STIL_DK_KONI -> {
				// Büyük Final konisinin kenarı: yerde ince kırmızı çizgi
				c.serit(katki("isin"), a, b, g, renk(KIRMIZI, 0.45F, true), -t * 0.05F, uzunluk / 4, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_DK_ACAN -> {
				// Açan tuzak: kırmızı halka, içe dönen altın taç yaprakları; sona doğru parlar
				float s = solma(o, 0.05F, 0.05F);
				c.yatay(katki("halka_kalin"), p, r, t * 0.04F, renk(KIRMIZI, 0.8F * s, true));
				c.yatay(saydam("daire"), p.add(0, -0.01, 0), r, 0, renk(0x400810, 0.3F * s, false));
				for (int k = 0; k < 8; k++) {
					double a = k * TAM / 8 + t * 0.03;
					float rr = r * (0.35F + 0.45F * o);
					c.yatay(katki("parilti"), p.add(Math.cos(a) * rr, 0.02, Math.sin(a) * rr), r * 0.18F, 0, renk(ALTIN, 0.6F * s, true));
				}
				c.yatay(katki("yildiz"), p.add(0, 0.03, 0), r * 0.4F * (0.5F + o), t * 0.1F, renk(KREM, (0.3F + 0.6F * o) * s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_DK_CICEK -> {
				// Sahne Kapanı: yere kapalı kırmızı çiçek tomurcuğu (tuzak varlığına bağlı; görünmüyorsa istemciye gelmez)
				float sm = solma(o, 0.01F, 0.002F);
				for (int k = 0; k < 5; k++) {
					double a = k * TAM / 5 + 0.3;
					c.dikey(saydam("hilal"), taban.add(Math.cos(a) * 0.12, 0, Math.sin(a) * 0.12), 0.3F, 0.4F, (float) a, 0.35F, renk(0xA01020, sm, false));
				}
				c.kure(saydam("daire"), taban.add(0, 0.2, 0), 0.32F, 0, renk(0xD03040, sm, false));
				c.yatay(katki("halka_ince"), taban.add(0, 0.03, 0), 0.55F, t * 0.02F, renk(ALTIN, 0.35F * sm, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.EgilmezMizrak.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;

import com.kuzencraft.sampiyonlar.champion.champions.EgilmezMizrak;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Eğilmez Mızrak görselleri (STIL_EM_*; kimlikler 22401-22499, sabitler {@link EgilmezMizrak} sınıfında). Tunç-altın
 * mızrak ve kalkan ışığı, kızıl-turuncu kor (sorguç rengi), gök inişinde ateş ve göktaşı. Bağlam: {@link StilCizici}.
 */
@StilSahibi(EgilmezMizrak.class)
public final class EgilmezMizrakEfektleri extends StilCizici {
	private static final int ALTIN = 0xFFC84A, ALTIN_A = 0xFFF0B0, KIZIL = 0xE0381C, KOR = 0xFF7A1E, TUNC = 0xC07A30;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		if (ef.stil != STIL_EM_MIZRAK) {
			super.mermi(c, ef, p, t, gorunur);
			return;
		}
		// Fırlatılan mızrak: tunç sap + altın uç, arkasında kızıl kor izi (kuyruklu yıldız)
		float boyut = ef.boyut;
		Vec3 yon = ef.hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : ef.hizVek.normalize();
		ef.izCiz(c, p, KOR, 0.55F * boyut, "akis");
		c.serit(katki("isin"), p.subtract(yon.scale(boyut * 3.2)), p, 0.28F * boyut, renk(TUNC, gorunur, true), 0, 1, 0);
		c.serit(katki("isin"), p.subtract(yon.scale(boyut * 0.2)), p.add(yon.scale(boyut * 1.1)), 0.5F * boyut, renk(ALTIN_A, gorunur, true), 0, 1, 0);
		c.kure(katki("yildiz"), p.add(yon.scale(boyut * 0.6)), boyut * 1.2F, t * 0.4F, renk(ALTIN, gorunur, true));
		c.kure(katki("parilti"), p, boyut * 1.8F, 0, renk(KIZIL, 0.5F * gorunur, true));
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_EM_DARBE -> {
				// Mızrak isabeti: beyaz-altın yıldız + kızıl kıvılcım
				c.kure(katki("yildiz"), p, boyut * buyu, t * 0.4F, renk(ALTIN_A, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.4F, 0, renk(KOR, sonme * 0.7F, true));
			}
			case STIL_EM_KALKAN -> {
				// Kalkan darbesi: altın şok halkası + tunç hilal
				c.kure(katki("halka_kalin"), p, boyut * buyu, t * 0.08F, renk(ALTIN, sonme, true));
				c.kure(katki("hilal"), p, boyut * buyu * 0.8F, t * 0.2F, renk(ALTIN_A, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.3F, 0, renk(TUNC, sonme * 0.6F, true));
			}
			case STIL_EM_R_INIS -> {
				// Meteor inişi: yerde geniş ateş halkası + çatlak, ortada patlama ve yükselen kor
				c.yatay(katki("halka_kalin"), p.add(0, 0.05, 0), boyut * buyu, t * 0.04F, renk(KOR, sonme, true));
				c.yatay(katki("catlak"), p.add(0, 0.04, 0), boyut * 0.85F, 0.6F, renk(KIZIL, sonme, true));
				c.yatay(saydam("daire"), p.add(0, 0.03, 0), boyut * 0.9F, 0, renk(0x301008, 0.6F * sonme, false));
				c.kure(katki("patlama"), p.add(0, 1.0, 0), boyut * buyu * 0.55F, t * 0.15F, renk(KOR, sonme, true));
				c.kure(katki("yildiz"), p.add(0, 1.2, 0), boyut * 0.4F * buyu, -t * 0.2F, renk(ALTIN_A, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		if (ef.stil != STIL_EM_SAPLAMA) {
			super.isin(c, ef, o, t, uzunluk);
			return;
		}
		// Saplama: hızla uzayıp geri çekilen altın mızrak hamlesi, uçta yıldız
		float s = 1 - o;
		float uz = Math.min(1, o * 4F);
		Vec3 a = ef.a;
		Vec3 b = a.add(ef.b.subtract(a).scale(uz));
		c.serit(katki("isin"), a, b, ef.genislik * 1.2F, renk(KOR, 0.55F * s, true), 0, 1, 0);
		c.serit(katki("isin"), a, b, ef.genislik * 0.45F, renk(ALTIN_A, s, true), 0, 1, 0);
		c.kure(katki("yildiz"), b, ef.genislik * 1.4F, t * 0.3F, renk(ALTIN, s, true));
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_EM_SIPER -> {
				// Siperli Saldırı: ayak altında altın halka; önde (bakış yönü) yarı saydam kalkan ışığı
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.1F, t * 0.1F, renk(ALTIN, 0.85F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					float yaw = e.getYRot() * Mth.DEG_TO_RAD;
					Vec3 on = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
					Vec3 m = taban.add(on.scale(0.9)).add(0, h * 0.55, 0);
					c.kure(katki("halka_kalin"), m, 1.4F + 0.05F * Mth.sin(t * 0.8F), t * 0.05F, renk(ALTIN_A, 0.75F * s, true));
					c.kure(katki("parilti"), m, 1.9F, 0, renk(ALTIN, 0.35F * s, true));
				}
			}
			case STIL_EM_GUCLU -> {
				// Fani Dirayeti dolu: ayakta yavaş dönen kızıl-altın çift halka
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), 0.85F, t * 0.06F, renk(KIZIL, 0.8F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.07, 0), 0.6F, -t * 0.09F, renk(ALTIN, 0.7F * s, true));
			}
			case STIL_EM_W_GUCLU -> {
				// Güçlü W: sonraki vuruş hazır, gövdede kor parıltısı
				c.yatay(katki("ruzgar"), taban.add(0, 0.08, 0), 1.0F, t * 0.25F, renk(KOR, 0.8F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					c.kure(katki("parilti"), taban.add(0, h * 0.55, 0), 1.1F + 0.1F * Mth.sin(t * 0.7F), 0, renk(KOR, 0.5F * s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		if (ef.stil != STIL_EM_R_HEDEF) {
			super.yer(c, ef, o, t);
			return;
		}
		// İniş alanı: koyu kızıl taban, içe kapanan ateş halkası (iniş yaklaştıkça daralır), ortada tatlı nokta
		Vec3 p = ef.p;
		float r = ef.r;
		float s = Efektler.solma(o, 0.05F, 0.05F);
		c.yatay(saydam("daire"), p.add(0, 0.02, 0), r, 0, renk(0x501008, 0.5F * s, false));
		c.yatay(katki("halka_kalin"), p.add(0, 0.03, 0), r, t * 0.03F, renk(KIZIL, 0.9F * s, true));
		c.yatay(katki("halka_ince"), p.add(0, 0.04, 0), r * Math.max(0.28F, 1 - o), -t * 0.05F, renk(KOR, 0.9F * s, true));
		c.yatay(katki("yildiz"), p.add(0, 0.05, 0), r * 0.28F, t * 0.08F, renk(ALTIN, 0.8F * s, true));
	}

	@Override
	public void sutun(Ciz c, Efektler.Sutun ef, float o, float t, float s) {
		if (ef.stil != STIL_EM_R_KALKIS) {
			super.sutun(c, ef, o, t, s);
			return;
		}
		// Havalanma: yerden göğe fırlayan ateş sütunu, tabanda toz halkası
		Vec3 p = ef.p;
		float r = ef.r, h = ef.h;
		float yuksel = Math.min(1, o * 3F);
		c.silindir(katki("duvar"), p, r * (1 - 0.5F * o), h * yuksel, 12, renk(KOR, 0.7F * s, true), 2, -t * 0.1F);
		c.silindir(katki("duvar"), p, r * 0.45F, h * yuksel, 10, renk(ALTIN_A, 0.8F * s, true), 2, -t * 0.15F);
		c.yatay(katki("halka_kalin"), p.add(0, 0.05, 0), r * 2.2F * (0.6F + o), t * 0.05F, renk(TUNC, 0.8F * s, true));
	}

	@Override
	public void dusen(Ciz c, Efektler.Dusen ef, Vec3 p, float o, float t) {
		if (ef.stil != STIL_EM_R_DUSEN) {
			super.dusen(c, ef, p, o, t);
			return;
		}
		float boyut = ef.boyut;
		if (boyut < 1) {
			// Önce düşen mızrak: dik altın şerit, ucunda yıldız
			c.serit(katki("isin"), p, p.add(0, 3.5, 0), 0.35F, renk(ALTIN_A, 1, true), 0, 1, 0);
			c.serit(katki("akis"), p.add(0, 1, 0), p.add(0, 7, 0), 0.6F, renk(KOR, 0.7F, true), t * 0.2F, 1, 0);
			c.kure(katki("yildiz"), p, 0.9F, t * 0.5F, renk(ALTIN, 1, true));
			return;
		}
		// Meteor: kızgın çekirdek, arkasında ateş kuyruğu
		c.serit(katki("isin"), p, p.add(0, 7, 0), boyut * 1.3F, renk(KOR, 0.8F, true), t * 0.2F, 1, 0);
		c.serit(katki("akis"), p, p.add(0, 10, 0), boyut * 0.8F, renk(KIZIL, 0.7F, true), t * 0.3F, 1, 0);
		c.kure(katki("patlama"), p, boyut * 1.4F, t * 0.2F, renk(KOR, 1, true));
		c.kure(katki("yildiz"), p, boyut * 0.9F, -t * 0.3F, renk(ALTIN_A, 1, true));
	}
}

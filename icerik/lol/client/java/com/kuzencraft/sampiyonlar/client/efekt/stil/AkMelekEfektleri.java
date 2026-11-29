package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.AkMelek.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.AkMelek;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Ak Melek görselleri (STIL_AM_*; kimlikler 14300-14399,
 * sabitler {@link AkMelek} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(AkMelek.class)
public final class AkMelekEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		Vec3 hizVek = ef.hizVek;
		switch (ef.stil) {
			case STIL_AM_ISIK -> {
				// Işık kılıcı: uzun altın şerit + beyaz çekirdek
				Vec3 yon = hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : hizVek.normalize();
				ef.izCiz(c, p, 0xFFD050, 0.6F * boyut, "akis");
				c.serit(katki("isin"), p.subtract(yon.scale(boyut * 3.0)), p.add(yon.scale(boyut * 0.8)), 0.7F * boyut, renk(0xFFC030, gorunur, true), 0, 1, 0);
				c.serit(katki("isin"), p.subtract(yon.scale(boyut * 2.2)), p.add(yon.scale(boyut * 0.6)), 0.25F * boyut, renk(0xFFFFFF, gorunur, true), 0, 1, 0);
				c.kure(katki("yildiz"), p, boyut * 1.5F, t * 0.3F, renk(0xFFF0B0, gorunur, true));
			}
			case STIL_AM_OK -> {
				ef.izCiz(c, p, 0xFFD060, 0.3F * boyut, "isin");
				c.kure(katki("parilti"), p, boyut * 1.4F, 0, renk(0xFFC040, gorunur, true));
				c.kure(katki("yildiz"), p, boyut * 0.9F, t * 0.4F, renk(0xFFFFFF, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_AM_ISABET -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.2F, t * 0.2F, renk(0xFFF0B0, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.6F, 0, renk(0xFFB030, sonme * 0.8F, true));
			}
			case STIL_AM_SIFA -> {
				// Yükselen altın tüyler
				c.yatay(katki("halka_ince"), p, boyut * buyu, t * 0.05F, renk(0xFFE070, sonme, true));
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 + t * 0.05;
					Vec3 q = p.add(Math.cos(a) * boyut * 0.6, o * 2.2 + k * 0.1, Math.sin(a) * boyut * 0.6);
					c.kure(katki("parilti"), q, 0.35F, 0, renk(k % 2 == 0 ? 0xFFF0B0 : 0x9AFFB0, sonme, true));
				}
			}
			case STIL_AM_YARGI -> {
				c.yatay(katki("halka_kalin"), p, boyut * buyu, t * 0.03F, renk(0xFFC040, sonme, true));
				c.yatay(katki("diken"), p.add(0, 0.02, 0), boyut * 0.9F, -t * 0.05F, renk(0xFF8A30, sonme * 0.8F, true));
				c.kure(katki("parilti"), p.add(0, 0.8, 0), boyut * 0.4F * buyu, 0, renk(0xFFF0B0, sonme * 0.6F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		Vec3 a = ef.a;
		Vec3 b = ef.b;
		float genislik = ef.genislik;
		switch (ef.stil) {
			case STIL_AM_DALGA -> {
				// İleri akan alev dalgası: a'dan b'ye ilerleyen turuncu-altın şerit
				float s = 1 - o;
				Vec3 u = a.add(b.subtract(a).scale(Math.min(1, o * 1.6)));
				c.serit(katki("akis"), a.add(b.subtract(a).scale(Math.max(0, o * 1.6 - 0.35))), u, genislik * 0.9F, renk(0xFF8A20, s, true), -t * 0.3F, 2, 0);
				c.kure(katki("patlama"), u, genislik * 0.6F, t * 0.3F, renk(0xFFC040, s, true));
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void sutun(Ciz c, Efektler.Sutun ef, float o, float t, float s) {
		Vec3 p = ef.p;
		float r = ef.r;
		float h = ef.h;
		switch (ef.stil) {
			case STIL_AM_KILIC -> {
				// İlahi Yargı: gökten hızla inen alevli altın kılıç
				float inis = Math.min(1, t / 4F);
				Vec3 uc = p.add(0, h * (1 - inis) - 0.6, 0);
				float boy = r * 6;
				c.dikey(saydam("kilic"), uc, r * 1.4F, boy, 0.3F, 0, renk(0xFFE8A0, s, false));
				c.dikey(saydam("kilic"), uc, r * 1.4F, boy, 0.3F + (float) Math.PI / 2, 0, renk(0xFFE8A0, s, false));
				c.silindir(katki("duvar"), uc.add(0, boy * 0.2, 0), r * 0.9F, boy, 10, renk(0xFF8A20, 0.55F * s, true), 2, -t * 0.15F);
				if (inis >= 1) c.kure(katki("patlama"), p.add(0, 0.5, 0), r * 3F, t * 0.2F, renk(0xFFB030, s, true));
				return;
			}
			default -> super.sutun(c, ef, o, t, s);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_AM_ALEV -> {
				// Yıldız Ateşi Kılıcı: elde alevli parıltı
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), 0.8F, t * 0.1F, renk(0xFF9A30, 0.7F * s, true));
					return;
				}
				Vec3 el = taban.add(0, h * 0.55, 0);
				c.kure(katki("patlama"), el, 0.55F, t * 0.4F, renk(0xFF8A20, s, true));
				c.kure(katki("yildiz"), el, 0.4F, t * 0.6F, renk(0xFFF0B0, s, true));
			}
			case STIL_AM_KALKAN -> {
				// İlahi Yargı: altın kubbe (birinci şahısta yalnız yer halkası) + yerde yarıçap halkası
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut, t * 0.02F, renk(0xFFC040, 0.6F * s, true));
				c.yatay(katki("diken"), taban.add(0, 0.07, 0), boyut * (1 - 0.3F * o), -t * 0.03F, renk(0xFF8A30, 0.5F * s, true));
				if (Ciz.kendiGozunden(e)) return;
				Vec3 m = taban.add(0, h * 0.5, 0);
				c.kure(katki("parilti"), m, h * 1.3F, 0, renk(0xFFD050, 0.45F * s, true));
				c.kure(katki("halka_ince"), m, h * 1.5F, t * 0.05F, renk(0xFFF0B0, 0.6F * s, true));
			}
			case STIL_AM_KANAT -> {
				// 5 Gayret: kanatları 3B model açar (AkMelekModeli, görünüş bayrağı); efekt yalnız sırttaki altın parıltı
				if (Ciz.kendiGozunden(e)) return;
				c.kure(katki("parilti"), taban.add(0, h * 0.6, 0), 1.6F, 0, renk(0xFFE070, 0.25F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		float kalinlik = ef.kalinlik;
		switch (ef.stil) {
			case STIL_AM_BAG -> {
				c.serit(katki("isin"), a, b, kalinlik * 2.0F, renk(0xFFC040, 0.6F * s, true), 0, 1, 0);
				c.serit(katki("akis"), a, b, kalinlik * 0.8F, renk(0xFFF0B0, s, true), -t * 0.2F, uz / 2, 0);
			}
			default -> super.bag(c, ef, a, b, o, t, s, uz);
		}
	}
}

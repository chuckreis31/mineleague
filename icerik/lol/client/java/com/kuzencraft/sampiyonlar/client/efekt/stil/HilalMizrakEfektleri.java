package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.HilalMizrak.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.HilalMizrak;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Hilal Mızrak görselleri (STIL_HM_*; kimlikler 6000-6099,
 * sabitler {@link HilalMizrak} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(HilalMizrak.class)
public final class HilalMizrakEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_HM_MIZRAK -> {
				// Rüzgâr Şimşek Olur saplaması: uzun beyaz-mavi mızrak ışığı
				ef.izCiz(c, p, 0xA0D8FF, 0.35F * boyut, "isin");
				c.kure(katki("kilic"), p, boyut * 1.4F, t * 0.2F, renk(0xF0F8FF, gorunur, true));
				c.kure(katki("parilti"), p, boyut * 1.7F, 0, renk(0x5AA8FF, 0.7F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_HM_ISABET -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.3F, t * 0.4F, renk(0xFFE0A0, sonme, true));
				c.kure(katki("kilic"), p, boyut * buyu * 1.2F, 0.8F, renk(0xFF5030, sonme * 0.9F, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.5F, 0, renk(0xD03020, sonme * 0.6F, true));
			}
			case STIL_HM_HILAL -> {
				// Hilal Muhafız süpürmesi: dönen geniş hilal + kızıl şok duvarı (boyut = yarıçap)
				Vec3 yer = p.add(0, 0.06, 0);
				c.yatay(katki("halka_kalin"), yer, boyut * buyu, t * 0.08F, renk(0xFFC040, sonme, true));
				c.yatay(katki("ruzgar"), yer.add(0, 0.02, 0), boyut * 0.95F * buyu, t * 0.3F, renk(0xFFF0C0, sonme * 0.8F, true));
				c.silindir(katki("duvar"), yer, boyut * buyu, 1.4F * (1 - o), 28, renk(0xD03020, sonme * 0.5F, true), 6, t * 0.1F);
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
			case STIL_HM_KONI -> {
				// Rüzgâr Şimşek Olur kesikleri: a = merkez, b = koni ucu, genişlik = koni açısı (derece)
				float s = 1 - o;
				Vec3 e = b.subtract(a);
				Vec3 ileri = new Vec3(e.x, 0, e.z).normalize();
				Vec3 yan = new Vec3(-ileri.z, 0, ileri.x);
				double yarim = Math.toRadians(genislik / 2);
				for (int k = 0; k < 4; k++) {
					double aci = -yarim + 2 * yarim * ((k + 0.5) / 4) + (o - 0.5) * 0.5 * (k % 2 == 0 ? 1 : -1);
					Vec3 yon = ileri.scale(Math.cos(aci)).add(yan.scale(Math.sin(aci)));
					Vec3 uc = a.add(yon.scale(uzunluk * Math.min(1, o * 3 + 0.3)));
					c.serit(katki("isin"), a.add(yon.scale(0.9)), uc, 0.3F, renk(k % 2 == 0 ? 0xFFE0A0 : 0xFF6040, s, true), 0, 1, 0);
				}
			}
			case STIL_HM_HUCUM -> {
				float s = 1 - o;
				c.serit(katki("isin"), a, b, genislik * 0.5F, renk(0xFFD060, s, true), -t * 0.5F, uzunluk / 2, 0);
				c.serit(katki("simsek"), a, b, genislik, renk(0xFF7040, 0.7F * s, true), -t * 0.3F, uzunluk / 3, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_HM_KORUMA -> {
				// Hilal Muhafız: ayakta dönen geniş altın halka (boyut = bağışıklık yarıçapı), kızıl mızrak uçları
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), boyut, t * 0.03F, renk(0xFFC040, 0.6F * s, true));
				for (int k = 0; k < 8; k++) {
					double a = k * TAM / 8 + t * 0.03;
					c.kure(katki("parilti"), taban.add(Math.cos(a) * boyut, 0.4, Math.sin(a) * boyut), 0.6F, 0, renk(0xFF5030, 0.8F * s, true));
				}
				if (!Ciz.kendiGozunden(e)) c.silindir(katki("duvar"), taban, e.getBbWidth() * 0.8F + 0.25F, h, 14, renk(0xFFD060, 0.3F * s, true), 4, t * 0.05F);
			}
			case STIL_HM_MEYDAN -> {
				// Meydan Okuma: başta altın hilal, ayakta ince halka
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), e.getBbWidth() * 0.8F + 0.3F, t * 0.08F, renk(0xFFC040, 0.7F * s, true));
				if (!Ciz.kendiGozunden(e)) c.kure(katki("kilic"), taban.add(0, h + 0.55, 0), 0.7F, 1.57F, renk(0xFFD060, s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

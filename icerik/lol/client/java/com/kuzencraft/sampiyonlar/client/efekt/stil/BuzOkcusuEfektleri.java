package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.BuzOkcusu.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.BuzOkcusu;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Buz Okçusu görselleri (STIL_BO_*; kimlikler 3400-3499,
 * sabitler {@link BuzOkcusu} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(BuzOkcusu.class)
public final class BuzOkcusuEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		Vec3 hizVek = ef.hizVek;
		switch (ef.stil) {
			case STIL_BO_OK -> {
				// Buz oku: beyaz uç, mavi parlak gövde, buz kırıntısı izi
				Vec3 yon = hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : hizVek.normalize();
				ef.izCiz(c, p, 0x80C8FF, 0.35F * boyut, "isin");
				c.serit(katki("isin"), p.subtract(yon.scale(boyut * 3.2)), p, 0.5F * boyut, renk(0x7FD0FF, gorunur, true), 0, 1, 0);
				c.serit(katki("isin"), p.subtract(yon.scale(boyut * 2.2)), p, 0.18F * boyut, renk(0xFFFFFF, gorunur, true), 0, 1, 0);
				c.kure(katki("yildiz"), p, boyut * 1.4F, t * 0.3F, renk(0xD8F4FF, gorunur, true));
			}
			case STIL_BO_SAHIN -> {
				// Işık şahini: mavi parıltılı gövde, çırpan iki kanat, arkada kristal tozu
				Vec3 yon = hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : hizVek.normalize();
				ef.izCiz(c, p, 0x60B8FF, 0.6F * boyut, "isin");
				float aci = (float) Math.atan2(-yon.x, yon.z);
				float cirp = 0.6F * Mth.sin(t * 0.9F);
				c.dikey(katki("kanat"), p.add(0, -0.2, 0), 2.6F * boyut, 1.2F * boyut, aci + (float) Math.PI / 2, 1.2F + cirp, renk(0x9AD8FF, gorunur, true));
				c.dikey(katki("kanat"), p.add(0, -0.2, 0), 2.6F * boyut, 1.2F * boyut, aci - (float) Math.PI / 2, 1.2F + cirp, renk(0x9AD8FF, gorunur, true));
				c.kure(katki("parilti"), p, boyut * 1.6F, 0, renk(0x5AA8FF, 0.8F * gorunur, true));
				c.kure(katki("yildiz"), p, boyut * 0.9F, t * 0.2F, renk(0xFFFFFF, gorunur, true));
			}
			case STIL_BO_KRISTAL -> {
				// Büyülü Kristal Ok: dev buz kristali, uzun buz izi, çevresinde dönen kar taneleri
				Vec3 yon = hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : hizVek.normalize();
				ef.izCiz(c, p, 0x50A0FF, 1.0F * boyut, "akis");
				c.tup(katki("isin"), p.subtract(yon.scale(boyut * 4)), p, 0.35F * boyut, 6, renk(0x80D8FF, 0.9F * gorunur, true), -t * 0.2F, 2, 0);
				c.kure(katki("parilti"), p, boyut * 3.0F, 0, renk(0x4A90FF, 0.7F * gorunur, true));
				c.kure(katki("yildiz"), p, boyut * 2.0F, t * 0.15F, renk(0xE8FAFF, gorunur, true));
				for (int k = 0; k < 4; k++) {
					double a = k * TAM / 4 + t * 0.4;
					Vec3 yan = new Vec3(-yon.z, 0, yon.x);
					yan = yan.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : yan.normalize();
					Vec3 q = p.add(yan.scale(Math.cos(a) * boyut * 1.3)).add(0, Math.sin(a) * boyut * 1.3, 0);
					c.kure(katki("yildiz"), q, boyut * 0.5F, t * 0.5F + k, renk(0xC0EEFF, 0.8F * gorunur, true));
				}
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_BO_PATLAMA -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.4F, t * 0.2F, renk(0xE8FAFF, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.8F, 0, renk(0x60B0FF, sonme * 0.8F, true));
				c.kure(katki("halka_ince"), p, boyut * buyu * 2.0F, 0, renk(0xA0E0FF, sonme * 0.7F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_BO_GOZ -> {
				// Şahinin açtığı görüş: soluk mavi halka + ortada dönen göz
				float s = solma(o, 0.05F, 0.15F);
				c.yatay(katki("halka_ince"), p, r, t * 0.01F, renk(0x60B0FF, 0.6F * s, true));
				c.yatay(katki("halka_kalin"), p.add(0, 0.01, 0), 1.2F, -t * 0.05F, renk(0x9AD8FF, 0.8F * s, true));
				c.kure(katki("parilti"), p.add(0, 2.5 + 0.2 * Mth.sin(t * 0.1F), 0), 1.0F, 0, renk(0x80C8FF, 0.7F * s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_BO_BUZ -> {
				// Ayakta buz kristalleri ve soğuk buhar
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), e.getBbWidth() * 0.8F + 0.3F, t * 0.04F, renk(0x80D0FF, 0.8F * s, true));
				for (int k = 0; k < 5; k++) {
					double a = k * TAM / 5;
					Vec3 q = taban.add(Math.cos(a) * e.getBbWidth() * 0.55, 0, Math.sin(a) * e.getBbWidth() * 0.55);
					c.dikey(katki("diken"), q, 0.35F, 0.6F, (float) a, 0.3F, renk(0xC8F0FF, 0.8F * s, true));
				}
			}
			case STIL_BO_ODAK -> {
				// Korucu Odağı: gövdede ters dönen mavi rüzgar halkaları
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("ruzgar"), taban.add(0, 0.06, 0), 1.0F, t * 0.15F, renk(0x60B8FF, 0.7F * s, true));
					return;
				}
				c.yatay(katki("ruzgar"), taban.add(0, h * 0.35, 0), 0.9F, t * 0.2F, renk(0x60B8FF, 0.8F * s, true));
				c.yatay(katki("ruzgar"), taban.add(0, h * 0.75, 0), 0.8F, -t * 0.25F, renk(0xA0E0FF, 0.7F * s, true));
			}
			case STIL_BO_DONMUS -> {
				// Buz kabuğu: saydam mavi silindir + üstte kristaller
				c.silindir(katki("duvar"), taban, e.getBbWidth() * 0.7F + 0.1F, h * 1.05F, 10, renk(0x80D8FF, 0.6F * s, true), 2, 0);
				c.kure(katki("yildiz"), taban.add(0, h + 0.2, 0), 0.8F, t * 0.05F, renk(0xE0F8FF, 0.8F * s, true));
				c.yatay(katki("halka_kalin"), taban.add(0, 0.05, 0), e.getBbWidth() * 0.9F + 0.3F, 0, renk(0x60B0FF, 0.8F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

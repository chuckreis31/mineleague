package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.Roketci.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.Roketci;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Roketçi görselleri (STIL_RC_*; kimlikler 1200-1299,
 * sabitler {@link Roketci} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(Roketci.class)
public final class RoketciEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		int stil = ef.stil;
		float boyut = ef.boyut;
		Vec3 konum = ef.konum;
		Vec3 onceki = ef.onceki;
		switch (ef.stil) {
			case STIL_RC_MERMI -> {
				ef.izCiz(c, p, 0xFF6AC8, 0.12F, "isin");
				c.kure(katki("parilti"), p, 0.5F, 0, renk(0xFF9AD8, 0.9F * gorunur, true));
			}
			case STIL_RC_ROKET, STIL_RC_MEGA -> {
				boolean mega = stil == STIL_RC_MEGA;
				Vec3 yon = konum.subtract(onceki).lengthSqr() > 1e-6 ? konum.subtract(onceki).normalize() : new Vec3(1, 0, 0);
				float b = boyut * (mega ? 1.0F : 0.6F);
				ef.izCiz(c, p, mega ? 0xFF7A3A : 0xFFA040, (mega ? 0.9F : 0.35F) * b, "isin");
				// Gövde (koyu gri tüp) + pembe burun + kuyrukta alev
				Vec3 kuyruk = p.subtract(yon.scale(1.4 * b));
				c.tup(saydam("beyaz"), kuyruk, p, 0.22F * b, 8, renk(mega ? 0x4A3A5A : 0x5A5A6A, gorunur, false), 0, 1, 0);
				c.kure(katki("parilti"), p, 0.7F * b, 0, renk(0xFF6AC8, gorunur, true));
				c.kure(katki("patlama"), kuyruk, 0.9F * b, t * 0.5F, renk(0xFFB040, 0.9F * gorunur, true));
				if (mega) c.kure(katki("parilti"), p, 2.6F * b, 0, renk(0xFF4A8A, 0.35F * gorunur, true));
			}
			case STIL_RC_SOK -> {
				ef.izCiz(c, p, 0x40E8FF, 0.45F * boyut, "simsek");
				c.kure(katki("parilti"), p, boyut * 1.6F, 0, renk(0x6AF0FF, 0.9F * gorunur, true));
				c.kure(katki("simsek"), p, boyut * 1.2F, t * 0.9F, renk(0xFFFFFF, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_RC_PATLAMA -> {
				c.kure(katki("patlama"), p, boyut * buyu, t * 0.1F, renk(0xFF8A50, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.3F, 0, renk(0xFF5AB8, sonme * 0.7F, true));
				c.yatay(katki("halka_ince"), p, boyut * buyu * 1.1F, t * 0.05F, renk(0x6AE8FF, sonme, true));
			}
			case STIL_RC_MEGA_PATLAMA -> {
				c.kure(katki("patlama"), p, boyut * buyu * 1.1F, t * 0.1F, renk(0xFF7A3A, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.5F, 0, renk(0xFF4AA8, sonme * 0.8F, true));
				c.yatay(katki("halka_kalin"), p.add(0, -0.6, 0), boyut * buyu * 1.3F, t * 0.04F, renk(0xFFC060, sonme, true));
				c.yatay(katki("yildiz"), p.add(0, -0.5, 0), boyut * buyu * 1.6F, -t * 0.03F, renk(0xFF9AE0, sonme * 0.8F, true));
			}
			case STIL_RC_ATIS -> {
				c.kure(katki("simsek"), p, boyut * buyu, t * 0.6F, renk(0x6AF0FF, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.4F, 0, renk(0xFF7AD8, sonme * 0.5F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_RC_TUZAK -> {
				// Kurulunca dişli halka; kuruluş (ilk 0.9 sn) sırasında yanıp söner
				float kur = Math.min(1, t / 18F), s = solma(o, 0.02F, 0.05F);
				float yan = kur < 1 ? 0.4F + 0.4F * Mth.sin(t * 1.5F) : 1;
				c.yatay(katki("diken"), p.add(0, 0.02, 0), r * 1.2F, t * 0.01F, renk(0xFF8A30, 0.8F * s * yan, true));
				c.yatay(katki("halka_ince"), p.add(0, 0.03, 0), r, -t * 0.02F, renk(0xFF5AB8, 0.6F * s * yan, true));
				c.yatay(saydam("daire"), p, r * 0.8F, 0, renk(0x2A1A2A, 0.5F * s, false));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_RC_KOK -> {
				// Ayakta kapanan dişler: diken halkası küçülür, üstünde turuncu silindir
				float kap = Math.max(0.6F, 1 - Math.min(1, t / 6F) * 0.4F);
				c.yatay(katki("diken"), taban.add(0, 0.06, 0), boyut * 1.4F * kap, 0, renk(0xFF8A30, s, true));
				c.silindir(katki("duvar"), taban, boyut * kap, h * 0.35F, 14, renk(0xFF6AC8, 0.5F * s, true), 4, t * 0.05F);
			}
			case STIL_RC_HEYECAN -> {
				for (int k = 0; k < 3; k++) {
					double a = k * TAM / 3 + t * 0.25;
					Vec3 q = taban.add(Math.cos(a) * boyut, 0.3 + (t * 0.05 + k * 0.33) % 1 * h, Math.sin(a) * boyut);
					c.kure(katki("yildiz"), q, 0.35F, t * 0.3F, renk(k == 1 ? 0x6AE8FF : 0xFF7AD8, s, true));
				}
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), boyut, -t * 0.25F, renk(0xFF7AD8, 0.7F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

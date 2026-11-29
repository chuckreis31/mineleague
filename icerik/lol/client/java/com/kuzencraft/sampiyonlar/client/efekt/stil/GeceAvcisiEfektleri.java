package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.GeceAvcisi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.GeceAvcisi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Gece Avcısı görselleri (STIL_GA_*; kimlikler 400-499,
 * sabitler {@link GeceAvcisi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(GeceAvcisi.class)
public final class GeceAvcisiEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		Vec3 hizVek = ef.hizVek;
		switch (ef.stil) {
			case STIL_GA_OK -> {
				// Kızıl ok: uzun ince gövde, parlak uç, kızıl iz
				Vec3 yon = hizVek.normalize();
				c.serit(katki("isin"), p.subtract(yon.scale(1.4)), p, 0.18F, renk(0xFF2A3A, gorunur, true), 0, 1, 0);
				c.kure(katki("yildiz"), p, 0.8F, t * 0.3F, renk(0xFFD0D8, gorunur, true));
				ef.izCiz(c, p, 0xC0182A, 0.25F, "isin");
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		int id = ef.id;
		switch (ef.stil) {
			case STIL_GA_DUMAN -> {
				for (int k = 0; k < 4; k++) {
					double a = k * 1.7 + id;
					Vec3 q = p.add(Math.cos(a) * 0.4 * buyu, 0.3 + k * 0.15, Math.sin(a) * 0.4 * buyu);
					c.kure(saydam("parilti"), q, boyut * (0.8F + 0.3F * k) * buyu, (float) a, renk(0x1A1424, 0.7F * sonme, false));
				}
			}
			case STIL_GA_VURUS -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.4F, t * 0.25F, renk(0xF0E0FF, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.5F, 0, renk(0x9A5AFF, sonme, true));
			}
			case STIL_GA_CIVI -> {
				// Duvara çivilenme: dikey beyaz diken + flaş
				c.dikey(katki("isin"), p.add(0, -0.6, 0), 0.6F, 2.8F * buyu, 0, 0, renk(0xFFFFFF, sonme, true));
				c.dikey(katki("isin"), p.add(0, -0.6, 0), 0.6F, 2.8F * buyu, (float) Math.PI / 2, 0, renk(0xFFE0F0, sonme, true));
				c.kure(katki("yildiz"), p, boyut * 2F * buyu, t * 0.2F, renk(0xFFFFFF, sonme, true));
			}
			case STIL_GA_GUMUS -> {
				// Üç gümüş halka birleşip parlar
				for (int k = 0; k < 3; k++) {
					double a = k * TAM / 3 + t * 0.4;
					Vec3 q = p.add(Math.cos(a) * 0.5 * (1 - o), 0, Math.sin(a) * 0.5 * (1 - o));
					c.kure(katki("halka_ince"), q, boyut * 0.7F, 0, renk(0xE8F0FF, sonme, true));
				}
				c.kure(katki("yildiz"), p, boyut * buyu * 1.6F, t * 0.2F, renk(0xFFFFFF, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_GA_SERSEM -> {
				float s = solma(o, 0.1F, 0.2F);
				c.yatay(katki("halka_kalin"), p, r, t * 0.1F, renk(0xFF7AC8, 0.8F * s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_GA_KANAT -> {
				// Arkada iki mor kanat + ayakta mor aura (birinci şahısta sadece aura)
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut * 0.6F, t * 0.05F, renk(0x8A3CFF, 0.8F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					float govde = (float) Math.toRadians(-e.getVisualRotationYInDegrees());
					Vec3 arka = new Vec3(Math.sin(govde) * 0.25, h * 0.45, -Math.cos(govde) * 0.25);
					float cirp = 0.25F * Mth.sin(t * 0.3F);
					float sagAci = -govde + 0.3F + cirp, solAci = -govde + (float) Math.PI - 0.3F - cirp;
					c.dikey(saydam("kanat"), taban.add(arka).add(Math.cos(sagAci) * boyut * 0.5, 0, Math.sin(sagAci) * boyut * 0.5),
							boyut, boyut * 0.9F, sagAci, 0, renk(0xFFFFFF, 0.9F * s, false));
					c.dikey(saydam("kanat"), taban.add(arka).add(Math.cos(solAci) * boyut * 0.5, 0, Math.sin(solAci) * boyut * 0.5),
							boyut, boyut * 0.9F, solAci + (float) Math.PI, 0, renk(0xFFFFFF, 0.9F * s, false));
					c.kure(katki("parilti"), taban.add(0, h * 0.5, 0), boyut * 1.3F, 0, renk(0x6A2AC8, 0.3F * s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

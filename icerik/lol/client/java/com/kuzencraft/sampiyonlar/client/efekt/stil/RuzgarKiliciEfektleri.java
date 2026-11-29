package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.RuzgarKilici.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.RuzgarKilici;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Rüzgar Kılıcı görselleri (STIL_RK_*; kimlikler 600-699,
 * sabitler {@link RuzgarKilici} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(RuzgarKilici.class)
public final class RuzgarKiliciEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		switch (ef.stil) {
			case STIL_RK_KASIRGA -> {
				// Dönen huni: yukarı doğru genişleyen akan halkalar
				Vec3 taban = p.add(0, -0.9, 0);
				for (int k = 0; k < 5; k++) {
					float rr = 0.35F + k * 0.22F;
					c.silindir(katki("ruzgar"), taban.add(0, k * 0.45, 0), rr, 0.45F, 14, renk(k % 2 == 0 ? 0xCFE8FF : 0x6FD8C8, 0.75F * gorunur, true),
							2, -t * (0.25F + k * 0.04F));
				}
				c.kure(katki("parilti"), p, 2.2F, 0, renk(0x9FE0D8, 0.35F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		int yas = ef.yas;
		int id = ef.id;
		switch (ef.stil) {
			case STIL_RK_DAIRE -> {
				c.yatay(katki("hilal"), p.add(0, 0.9, 0), boyut * buyu, t * 0.9F, renk(0xE8F6FF, sonme, true));
				c.yatay(katki("hilal"), p.add(0, 1.0, 0), boyut * buyu * 0.85F, t * 0.9F + 3.1F, renk(0x6FD8C8, sonme, true));
			}
			case STIL_RK_KESIK -> {
				// Çok sayıda hızlı çapraz kesik (her tick değişir)
				long tohum = (long) yas * 31L + id * 17L;
				for (int k = 0; k < 5; k++) {
					double a = ((tohum * (k + 1) * 7919) % 628) / 100.0, b2 = ((tohum * (k + 3) * 104729) % 314) / 100.0 - 1.57;
					Vec3 d = new Vec3(Math.cos(a) * Math.cos(b2), Math.sin(b2), Math.sin(a) * Math.cos(b2)).scale(boyut);
					c.serit(katki("isin"), p.subtract(d), p.add(d), 0.15F, renk(0xFFFFFF, sonme, true), 0, 1, 0);
				}
				c.kure(katki("parilti"), p, boyut * 1.2F, 0, renk(0x9FE0FF, sonme * 0.6F, true));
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
			case STIL_RK_SAPLAMA -> {
				c.tup(katki("akis"), a, b, genislik * 0.5F, 6, renk(0xE8F6FF, 1 - o, true), -t * 0.5F, uzunluk / 3, 0);
				c.kure(katki("yildiz"), b, 1.2F, t * 0.3F, renk(0xFFFFFF, 1 - o, true));
			}
			case STIL_RK_DUVAR -> {
				// Kıvrık rüzgar perdesi: a→b zemin çizgisi, yükseklik = genişlik parametresi
				float s = solma(o, 0.08F, 0.15F);
				Vec3 orta = a.add(b).scale(0.5);
				Vec3 boy = b.subtract(a);
				Vec3 ileri = new Vec3(-boy.z, 0, boy.x).normalize().scale(0.6); // hafif kavis
				int parca = 8;
				for (int k = 0; k < parca; k++) {
					double f0 = k / (double) parca, f1 = (k + 1) / (double) parca;
					Vec3 p0 = a.add(boy.scale(f0)).add(ileri.scale(Math.sin(f0 * Math.PI)));
					Vec3 p1 = a.add(boy.scale(f1)).add(ileri.scale(Math.sin(f1 * Math.PI)));
					c.panel(katki("ruzgar"), p0, p1, genislik, renk(0xCFE8FF, 0.85F * s, true), -t * 0.08F + k / 4F, 0.25F);
					c.panel(katki("ruzgar"), p0.add(0, 0.2, 0), p1.add(0, 0.2, 0), genislik * 0.8F, renk(0x6FD8C8, 0.4F * s, true),
							-t * 0.13F + k / 3F, 0.3F);
					c.tup(katki("akis"), p0.add(0, 0.05, 0), p1.add(0, 0.05, 0), 0.06F, 4, renk(0xFFD060, s, true), 0, 1, 0);
				}
				c.kure(katki("parilti"), orta.add(0, genislik * 0.5, 0), genislik * 1.5F, 0, renk(0x9FE0D8, 0.15F * s, true));
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_RK_BALON -> {
				Vec3 m = taban.add(0, h * 0.5, 0);
				c.kure(katki("halka_kalin"), m, boyut, t * 0.2F, renk(0x9FE0FF, 0.8F * s, true));
				c.kure(katki("ruzgar"), m, boyut * 0.9F, -t * 0.3F, renk(0xCFE8FF, 0.4F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

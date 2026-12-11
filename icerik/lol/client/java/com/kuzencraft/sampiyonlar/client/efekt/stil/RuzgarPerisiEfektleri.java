package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.RuzgarPerisi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.RuzgarPerisi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Rüzgar Perisi görselleri (STIL_RP_*; kimlikler 18100-18199, sabitler {@link RuzgarPerisi} sınıfında). Renk dili soluk
 * camgöbeği ve beyaz; hortum alttan yukarı genişleyen, dönen halka yığını (ruzgar dokusu). Yöntemlerin bağlamı: {@link StilCizici}.
 */
@StilSahibi(RuzgarPerisi.class)
public final class RuzgarPerisiEfektleri extends StilCizici {
	private static final int CAM = 0xA8E8FF, BEYAZ = 0xF4FCFF, LILA = 0xD8C8FF, SIFA = 0x9CFFB8;

	/** Dönen huni: {@code boy} yüksekliğinde, tabanda {@code dar}, tepede {@code genis} yarıçaplı halkalar. */
	private static void huni(Ciz c, Vec3 taban, float dar, float genis, float boy, float t, float alfa) {
		int kat = 7;
		for (int i = 0; i < kat; i++) {
			float k = i / (float) (kat - 1);
			float r = dar + (genis - dar) * k * k;
			Vec3 m = taban.add(Math.sin(t * 0.3F + k * 4) * 0.12 * k, boy * k, Math.cos(t * 0.3F + k * 4) * 0.12 * k);
			c.yatay(katki("ruzgar"), m, r, t * (0.35F + 0.1F * i), renk(i % 2 == 0 ? CAM : BEYAZ, (0.55F + 0.3F * k) * alfa, true));
		}
		c.silindir(katki("ruzgar"), taban, dar * 0.9F, boy * 0.9F, 10, renk(CAM, 0.35F * alfa, true), 2, t * 0.12F);
	}

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		switch (ef.stil) {
			case STIL_RP_HORTUM -> {
				float b = ef.boyut;
				ef.izCiz(c, p.add(0, -0.8 * b, 0), CAM, 0.6F * b, "ruzgar");
				huni(c, p.add(0, -0.9 * b, 0), 0.25F * b, 1.2F * b, 2.4F * b, t, gorunur);
			}
			case STIL_RP_ESINTI -> {
				ef.izCiz(c, p, CAM, 0.22F, "ruzgar");
				c.kure(katki("parilti"), p, ef.boyut * 1.3F, 0, renk(CAM, 0.6F * gorunur, true));
				c.kure(katki("yildiz"), p, ef.boyut * 0.6F, t * 0.5F, renk(BEYAZ, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float b = ef.boyut;
		switch (ef.stil) {
			case STIL_RP_ISABET -> {
				c.yatay(katki("ruzgar"), p, b * buyu * 1.2F, t * 0.4F, renk(CAM, 0.8F * sonme, true));
				c.yatay(katki("ruzgar"), p.add(0, 0.3, 0), b * buyu * 0.8F, -t * 0.5F, renk(BEYAZ, 0.7F * sonme, true));
				c.kure(katki("parilti"), p, b * buyu, 0, renk(CAM, 0.5F * sonme, true));
			}
			case STIL_RP_SIFA -> {
				c.kure(katki("parilti"), p, b * buyu, 0, renk(SIFA, 0.6F * sonme, true));
				for (int k = 0; k < 3; k++) {
					double a = k * TAM / 3 + o * 3;
					c.kure(katki("kalp"), p.add(Math.cos(a) * 0.4, 0.3 + o * 0.8, Math.sin(a) * 0.4), 0.22F, 0, renk(SIFA, sonme, true));
				}
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		switch (ef.stil) {
			case STIL_RP_DOLUM -> {
				// Dolan hortum: süre ilerledikçe büyür ve hızlanır
				float s = solma(o, 0.05F, 0.02F);
				float k = 0.45F + 0.55F * o;
				huni(c, ef.p, 0.2F * k + 0.1F, ef.r * k * 1.1F, 1.2F + 1.6F * k, t * (1 + o), s);
				c.yatay(katki("halka_ince"), ef.p.add(0, 0.03, 0), ef.r * 1.2F, t * 0.1F, renk(LILA, 0.5F * s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_RP_KALKAN -> {
				// Hava Kalkanı: gövdeyi saran, ters yönlere dönen iki rüzgâr halkası
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("ruzgar"), taban.add(0, 0.1, 0), 0.9F, t * 0.3F, renk(CAM, 0.5F * s, true));
					return;
				}
				for (int i = 0; i < 3; i++) {
					float y = h * (0.25F + 0.3F * i) + (float) Math.sin(t * 0.15F + i) * 0.08F;
					c.yatay(katki("ruzgar"), taban.add(0, y, 0), 0.75F, (i % 2 == 0 ? 1 : -1) * t * 0.35F, renk(i == 1 ? BEYAZ : CAM, 0.7F * s, true));
				}
				c.kure(katki("parilti"), taban.add(0, h * 0.55, 0), h * 0.7F, 0, renk(CAM, 0.18F * s, true));
			}
			case STIL_RP_KASIRGA -> {
				// Şifa Kasırgası: perinin çevresinde dönen geniş rüzgâr duvarı, içinde yükselen esinti
				float r = ef.boyut;
				c.yatay(katki("ruzgar"), taban.add(0, 0.08, 0), r, t * 0.2F, renk(CAM, 0.55F * s, true));
				c.yatay(katki("halka_kalin"), taban.add(0, 0.05, 0), r, -t * 0.05F, renk(SIFA, 0.4F * s, true));
				c.silindir(katki("ruzgar"), taban, r * 0.95F, 2.2F, 24, renk(CAM, 0.22F * s, true), 6, t * 0.08F);
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 + t * 0.12;
					float yy = (float) ((t * 0.08 + k / 6.0) % 1.0) * 2.4F;
					Vec3 u = taban.add(Math.cos(a) * r * 0.7, yy, Math.sin(a) * r * 0.7);
					c.kure(katki("parilti"), u, 0.35F, 0, renk(k % 2 == 0 ? SIFA : BEYAZ, 0.7F * s, true));
				}
				if (!Ciz.kendiGozunden(e)) huni(c, taban, 0.3F, 1.0F, h + 0.6F, t * 1.5F, 0.6F * s);
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

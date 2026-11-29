package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.OlumsuzKomutan.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;

import com.kuzencraft.sampiyonlar.champion.champions.OlumsuzKomutan;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Ölümsüz Komutan görselleri (STIL_OK_*; kimlikler 5400-5499,
 * sabitler {@link OlumsuzKomutan} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(OlumsuzKomutan.class)
public final class OlumsuzKomutanEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_OK_KUKREME -> {
				// Kükreme: genişleyen kırmızı ses halkaları
				ef.izCiz(c, p, 0xFF4030, 0.5F * boyut, "ruzgar");
				c.kure(katki("halka_kalin"), p, boyut * 1.6F, t * 0.3F, renk(0xFF6040, 0.9F * gorunur, true));
				c.kure(katki("ruzgar"), p, boyut * 2.2F, -t * 0.4F, renk(0xC02818, 0.6F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_OK_ISABET -> {
				c.kure(katki("patlama"), p, boyut * buyu * 1.2F, t * 0.2F, renk(0xD05030, sonme, true));
				c.kure(saydam("kaya"), p, boyut * buyu * 0.6F, t * 0.3F, renk(0x6A5040, sonme, false));
			}
			case STIL_OK_OCAK_PATLAMA -> {
				Vec3 yer = p.add(0, -0.9, 0);
				c.yatay(katki("halka_kalin"), yer, boyut * (0.3F + 0.7F * (float) Math.sqrt(o)), t * 0.1F, renk(0x60FF80, sonme, true));
				c.yatay(katki("ruzgar"), yer.add(0, 0.02, 0), boyut * 0.85F * buyu, -t * 0.12F, renk(0x30C050, sonme * 0.8F, true));
				c.kure(katki("parilti"), p, 2.5F * buyu, 0, renk(0x80FFA0, sonme, true));
			}
			case STIL_OK_YERE_VURUS -> {
				Vec3 yer = p.add(0, 0.05, 0);
				c.yatay(katki("catlak"), yer, boyut * 0.8F, 0, renk(0xFF7050, sonme, true));
				c.yatay(katki("halka_kalin"), yer.add(0, 0.02, 0), boyut * (0.2F + 0.8F * (float) Math.sqrt(o)), t * 0.05F, renk(0xD04020, sonme, true));
				c.silindir(saydam("duvar"), yer, boyut * (0.3F + 0.7F * o), 1.4F * (1 - o), 24, renk(0x8A7058, sonme * 0.7F, false), 6, 0);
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
			case STIL_OK_Q_UYARI -> {
				// Kıyım yüklenirken: ucu yükle uzayan kırmızı şerit
				Vec3 aa = a.add(0, 0.06, 0);
				Vec3 uc = aa.add(b.subtract(a).scale(0.55 + 0.45 * Math.min(1, o * 1.05)));
				c.serit(katki("akis"), aa, uc, genislik, renk(0xFF3020, 0.35F + 0.25F * Mth.sin(t * 0.8F), true), -t * 0.1F, uzunluk / 3, 0);
				c.serit(katki("isin"), aa.add(0, 0.01, 0), uc.add(0, 0.01, 0), genislik * 0.15F, renk(0xFFA080, 0.8F, true), 0, 1, 0);
			}
			case STIL_OK_Q_DARBE -> {
				float s = 1 - o;
				Vec3 aa = a.add(0, 0.06, 0), bb = b.add(0, 0.06, 0);
				Vec3 e = bb.subtract(aa);
				int n = Math.max(1, (int) Math.ceil(uzunluk / genislik));
				for (int i = 0; i <= n; i++) {
					Vec3 m = aa.add(e.scale(i / (double) n));
					c.yatay(katki("catlak"), m, genislik * 0.6F, i * 1.3F, renk(0xFF6040, s, true));
					c.kure(saydam("kaya"), m.add(0, 0.3 + o * 1.2, 0), genislik * 0.25F * s, t * 0.2F + i, renk(0x7A6A58, s, false));
				}
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_OK_OCAK -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.0F, t * 0.08F, renk(0x60FF80, 0.7F * s, true));
					return;
				}
				c.silindir(katki("ruzgar"), taban, e.getBbWidth() * 0.8F + 0.25F, h, 14, renk(0x40E060, 0.45F * s, true), 3, -t * 0.06F);
				c.kure(katki("halka_ince"), taban.add(0, h * 0.5, 0), h * 0.9F, t * 0.05F, renk(0x90FFB0, 0.5F * s, true));
			}
			case STIL_OK_HUCUM -> {
				if (Ciz.kendiGozunden(e)) return;
				double a = Math.toRadians(e.getYRot());
				Vec3 yon = new Vec3(-Math.sin(a), 0, Math.cos(a));
				Vec3 on = taban.add(yon.scale(e.getBbWidth() * 0.5 + 0.6)).add(0, h * 0.5, 0);
				c.kure(katki("ruzgar"), on, 1.8F, t * 0.3F, renk(0xFF5030, 0.7F * s, true));
				c.serit(katki("isin"), taban.add(0, h * 0.5, 0).subtract(yon.scale(2.5)), taban.add(0, h * 0.5, 0), 1.2F, renk(0xC02818, 0.5F * s, true), -t * 0.2F, 1, 0);
			}
			case STIL_OK_ZOMBI -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), 1.0F, t * 0.1F, renk(0x80FF60, 0.6F * s, true));
					return;
				}
				c.silindir(katki("ruzgar"), taban, e.getBbWidth() * 0.7F + 0.2F, h * 1.1F, 14, renk(0x70E040, 0.5F * s, true), 4, -t * 0.1F);
				c.kure(katki("parilti"), taban.add(0, h + 0.2, 0), 0.9F, 0, renk(0xFF3020, 0.6F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.BulutMaymunu.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.BulutMaymunu;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Bulut Maymunu görselleri (STIL_BM_*; kimlikler 5900-5999,
 * sabitler {@link BulutMaymunu} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(BulutMaymunu.class)
public final class BulutMaymunuEfektleri extends StilCizici {
	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_BM_DARBE -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.3F, t * 0.3F, renk(0xFFD050, sonme, true));
				c.kure(saydam("kaya"), p, boyut * buyu * 0.6F, t * 0.2F, renk(0x8A6A40, sonme * 0.8F, false));
				c.kure(katki("parilti"), p, boyut * buyu * 1.6F, 0, renk(0xFFA020, sonme * 0.7F, true));
			}
			case STIL_BM_DUMAN -> {
				c.kure(saydam("patlama"), p, boyut * buyu * 1.4F, t * 0.1F, renk(0xD8D0C0, sonme * 0.7F, false));
				c.kure(katki("parilti"), p, boyut * buyu, 0, renk(0xFFE090, sonme * 0.6F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_BM_KOPYA -> {
				// Savaşçı Hilekâr kopyası: kameraya dönük altın-kahve silüet, ayakta bulut
				float s = solma(o, 0.04F, 0.08F);
				c.yatay(saydam("daire"), p.add(0, 0.005, 0), 0.8F, 0, renk(0xE8E4D8, 0.5F * s, false));
				c.yatay(katki("ruzgar"), p.add(0, 0.01, 0), 0.95F, t * 0.06F, renk(0xFFFFFF, 0.6F * s, true));
				float aci = (float) Math.atan2(c.kamera.x - p.x, -(c.kamera.z - p.z));
				c.dikey(katki("siluet"), p.add(0, -0.08, 0), 1.15F, 2.05F, aci, 0, renk(0xFFC040, 0.45F * s, true));
				c.dikey(saydam("siluet"), p, 0.93F, 1.85F, aci, 0, renk(0x6A4A28, 0.92F * s, false));
				c.kure(katki("parilti"), p.add(0, 1.95, 0), 0.4F, 0, renk(0xFFD860, s, true));
			}
			case STIL_BM_KASIRGA_YER -> {
				// Kopyanın Kasırga'sı: yerde dönen asa halkası (r = yarıçap)
				float s = solma(o, 0.05F, 0.1F);
				c.yatay(katki("ruzgar"), p.add(0, 0.06, 0), r, t * 0.35F, renk(0xFFF0C0, 0.6F * s, true));
				c.yatay(katki("halka_kalin"), p.add(0, 0.03, 0), r, -t * 0.2F, renk(0xFFC040, 0.5F * s, true));
				c.silindir(katki("duvar"), p, r * 0.55F, 2.0F, 18, renk(0xFFE8A0, 0.3F * s, true), 4, t * 0.3F);
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		Vec3 a = ef.a;
		Vec3 b = ef.b;
		float genislik = ef.genislik;
		switch (ef.stil) {
			case STIL_BM_BULUT -> {
				// Bulut Darbesi izi: beyaz bulut şeridi + altın çizgi
				float s = 1 - o;
				c.serit(saydam("patlama"), a, b, genislik * 1.4F, renk(0xF4F0E8, 0.6F * s, false), -t * 0.1F, uzunluk / 3, 0);
				c.serit(katki("isin"), a, b, genislik * 0.4F, renk(0xFFD060, s, true), -t * 0.4F, uzunluk / 2, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_BM_KASIRGA -> {
				// Kasırga: ayakta dönen rüzgar ve asa halkaları (boyut = yarıçap); birinci şahısta yalnız yerde
				c.yatay(katki("ruzgar"), taban.add(0, 0.1, 0), boyut, t * 0.35F, renk(0xFFF0C0, 0.7F * s, true));
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut, -t * 0.2F, renk(0xFFC040, 0.6F * s, true));
				if (Ciz.kendiGozunden(e)) return;
				c.silindir(katki("duvar"), taban, boyut * 0.55F, h * 1.1F, 20, renk(0xFFE8A0, 0.35F * s, true), 4, t * 0.3F);
				double a = t * 0.6;
				c.serit(katki("isin"), taban.add(Math.cos(a) * 1.6, h * 0.5, Math.sin(a) * 1.6), taban.add(-Math.cos(a) * 1.6, h * 0.5, -Math.sin(a) * 1.6),
						0.16F, renk(0xFFD050, 0.95F * s, true), 0, 1, 0);
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

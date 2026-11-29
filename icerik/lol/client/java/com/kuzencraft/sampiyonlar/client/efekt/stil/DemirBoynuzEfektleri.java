package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.DemirBoynuz.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.DemirBoynuz;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Demir Boynuz görselleri (STIL_DB_*; kimlikler 16200-16299,
 * sabitler {@link DemirBoynuz} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(DemirBoynuz.class)
public final class DemirBoynuzEfektleri extends StilCizici {
	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_DB_EZME -> {
				// Ezme: yerde çatlayan şok dalgası, toz bulutu
				Vec3 yer = p.add(0, 0.06, 0);
				float r = boyut * (0.2F + 0.8F * (float) Math.sqrt(o));
				c.yatay(saydam("catlak"), yer, boyut * 0.9F, 0, renk(0x3A2010, sonme * 0.8F, false));
				c.yatay(katki("halka_kalin"), yer.add(0, 0.02, 0), r, t * 0.05F, renk(0xFFC080, sonme, true));
				c.silindir(saydam("duvar"), yer, r, 1.2F * (1 - o), 28, renk(0xB89070, sonme * 0.6F, false), 6, 0);
			}
			case STIL_DB_KUKREME -> {
				// Zafer Kükremesi: yeşil şifa dalgası
				Vec3 yer = p.add(0, 0.1, 0);
				float r = boyut * (float) Math.sqrt(o);
				c.yatay(katki("halka_kalin"), yer, r, t * 0.1F, renk(0x80F080, sonme, true));
				c.yatay(katki("ruzgar"), yer.add(0, 0.6, 0), r * 0.8F, -t * 0.15F, renk(0xC0FFC0, sonme * 0.6F, true));
			}
			case STIL_DB_TOZ -> {
				c.kure(saydam("kaya"), p, boyut * buyu * 0.8F, t * 0.2F, renk(0x8A6A4A, sonme, false));
				c.kure(katki("patlama"), p, boyut * buyu * 1.3F, t * 0.2F, renk(0xFFC080, sonme * 0.8F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_DB_KAFA -> {
				// Kafa Atma: önde boynuz parıltısı, ayakta toz
				c.yatay(saydam("daire"), taban.add(0, 0.05, 0), 1.2F, 0, renk(0xB89070, 0.5F * s, false));
				if (!Ciz.kendiGozunden(e)) c.kure(katki("parilti"), taban.add(0, h * 0.85, 0), 1.2F, 0, renk(0xFFB060, 0.6F * s, true));
			}
			case STIL_DB_EZIS -> {
				// Çiğneme: ayak çevresinde dönen toz halkası (boyut = yarıçap)
				Vec3 yer = taban.add(0, 0.05, 0);
				c.yatay(saydam("daire"), yer, boyut, 0, renk(0x5A3A20, 0.3F * s, false));
				c.yatay(katki("ruzgar"), yer.add(0, 0.02, 0), boyut * 0.95F, t * 0.25F, renk(0xD8B890, 0.7F * s, true));
				c.yatay(katki("halka_ince"), yer.add(0, 0.03, 0), boyut, -t * 0.1F, renk(0xFFC080, 0.6F * s, true));
			}
			case STIL_DB_YUK -> {
				// Çiğneme yükü: başın üstünde nal işaretleri; 5'te parlar
				int n = Math.max(1, Math.round(boyut));
				Vec3 ust = taban.add(0, h + 0.5, 0);
				for (int k = 0; k < Math.min(5, n); k++) {
					double a = k * TAM / 5 + t * 0.05;
					c.kure(katki("hilal"), ust.add(Math.cos(a) * 0.45, 0, Math.sin(a) * 0.45), 0.4F, 0, renk(0xFFC080, s, true));
				}
				if (n >= 5) c.kure(katki("parilti"), ust, 1.4F, 0, renk(0xFF8030, 0.7F * s, true));
			}
			case STIL_DB_IRADE -> {
				// Kırılmaz İrade: altın-kızıl öfke halesi
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.2F, t * 0.1F, renk(0xFFB030, 0.8F * s, true));
					return;
				}
				c.silindir(katki("duvar"), taban, e.getBbWidth() * 0.9F + 0.2F, h * 1.1F, 16, renk(0xFF8030, 0.45F * s, true), 4, t * 0.06F);
				c.kure(katki("parilti"), taban.add(0, h * 0.6, 0), 2.4F, 0, renk(0xFFD060, 0.35F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

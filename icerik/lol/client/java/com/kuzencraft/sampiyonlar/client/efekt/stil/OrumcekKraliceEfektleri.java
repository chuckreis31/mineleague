package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.OrumcekKralice.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.OrumcekKralice;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Örümcek Kraliçe görselleri (STIL_OK_*; kimlikler 21200-21299, sabitler {@link OrumcekKralice} sınıfında). Renk dili:
 * kızıl zehir, koyu mor, kemik beyazı ağ; yavru yerde koşan mor bir top (sekiz çizik bacak izi).
 */
@StilSahibi(OrumcekKralice.class)
public final class OrumcekKraliceEfektleri extends StilCizici {
	private static final int KIZIL = 0xE02040, MOR = 0x7A30B0, KOYU = 0x2A0838, AG = 0xF0E8F4, YESIL = 0x80FF60;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		switch (ef.stil) {
			case STIL_OK_ZEHIR -> {
				ef.izCiz(c, p, YESIL, ef.boyut * 0.45F, "akis");
				c.kure(katki("patlama"), p, ef.boyut * 1.2F, t * 0.4F, renk(KIZIL, 0.8F * gorunur, true));
				c.kure(katki("parilti"), p, ef.boyut * 0.6F, 0, renk(YESIL, gorunur, true));
			}
			case STIL_OK_YAVRU -> {
				// Patlayan yavru: yerde koşan mor gövde, çevresinde dönen sekiz bacak izi
				c.kure(katki("patlama"), p, ef.boyut * 1.1F, t * 0.6F, renk(MOR, 0.85F * gorunur, true));
				c.kure(katki("parilti"), p, ef.boyut * 0.55F, 0, renk(KIZIL, gorunur, true));
				for (int k = 0; k < 8; k++) {
					double a = k * TAM / 8 + Math.sin(t * 0.8 + k) * 0.25;
					Vec3 u = p.add(Math.cos(a) * ef.boyut * 1.4, -0.15, Math.sin(a) * ef.boyut * 1.4);
					c.serit(katki("isin"), p, u, 0.07F, renk(KOYU, 0.9F * gorunur, false), 0, 1, 0);
				}
			}
			case STIL_OK_KOZA -> {
				// Koza: dönen beyaz ağ yumağı
				ef.izCiz(c, p, AG, ef.boyut * 0.35F, "akis");
				c.kure(katki("halka_ince"), p, ef.boyut * 1.6F, t * 0.5F, renk(AG, 0.9F * gorunur, true));
				c.kure(katki("yildiz"), p, ef.boyut * 1.2F, -t * 0.4F, renk(AG, 0.7F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		if (ef.stil == STIL_OK_PATLAMA) {
			Vec3 p = ef.p;
			float b = ef.boyut;
			c.kure(katki("patlama"), p, b * buyu, t * 0.3F, renk(KIZIL, 0.8F * sonme, true));
			c.kure(katki("parilti"), p, b * buyu * 0.5F, 0, renk(YESIL, 0.7F * sonme, true));
			c.yatay(katki("halka_ince"), p.add(0, -0.2, 0), b * buyu * 1.2F, t * 0.2F, renk(MOR, 0.6F * sonme, true));
			return;
		}
		super.patlama(c, ef, o, t, buyu, sonme);
	}

	@Override
	public void sutun(Ciz c, Efektler.Sutun ef, float o, float t, float s) {
		if (ef.stil == STIL_OK_IP) {
			// İp: yerden göğe uzanan ince ağ ipi
			Vec3 a = ef.p, b = ef.p.add(0, ef.h * Math.min(1, o * 1.5F) + 6, 0);
			c.serit(katki("isin"), a, b, 0.12F, renk(AG, 0.9F * s, true), 0, 1, 0);
			c.kure(katki("parilti"), a.add(0, ef.h * Math.min(1, o * 1.5F), 0), 0.4F, 0, renk(MOR, 0.7F * s, true));
			return;
		}
		super.sutun(c, ef, o, t, s);
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_OK_SARILI -> {
				// Kozaya sarılı: gövdeyi saran beyaz ağ halkaları
				for (int k = 0; k < 4; k++) {
					c.yatay(katki("halka_ince"), taban.add(0, h * (0.2 + k * 0.22), 0), 0.55F + 0.05F * (k % 2), t * 0.05F * (k % 2 == 0 ? 1 : -1),
							renk(AG, 0.85F * s, true));
				}
				if (!Ciz.kendiGozunden(e)) c.kure(katki("parilti"), taban.add(0, h * 0.5, 0), h * 0.6F, 0, renk(AG, 0.25F * s, true));
			}
			case STIL_OK_COSKU -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.08, 0), 0.9F, t * 0.35F, renk(KIZIL, 0.6F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.1, 0), 1.1F, -t * 0.3F, renk(MOR, 0.5F * s, true));
			}
			case STIL_OK_DONUSUM -> {
				int rk = ef.boyut >= 1 ? KIZIL : MOR;
				float y = h * Math.min(1, o * 1.4F);
				c.yatay(katki("halka_kalin"), taban.add(0, y, 0), 0.9F, t * 0.3F, renk(rk, 0.8F * (1 - o), true));
				c.kure(katki("patlama"), taban.add(0, h * 0.5, 0), 0.9F * (1 - o), t * 0.2F, renk(KOYU, 0.4F * (1 - o), false));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.BuharGolemi.STIL_BG_BARIYER;
import static com.kuzencraft.sampiyonlar.champion.champions.NehirOburu.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.NehirOburu;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Nehir Oburu görselleri (STIL_NO_*; kimlikler 16400-16499,
 * sabitler {@link NehirOburu} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(NehirOburu.class)
public final class NehirOburuEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_NO_DIL -> {
				// Dil Kamçısı: pembe dil ucu, arkasında sümük izi
				ef.izCiz(c, p, 0xF080A0, 0.7F * boyut, "serit");
				c.kure(saydam("daire"), p, boyut * 0.9F, 0, renk(0xFF90B0, gorunur, false));
				c.kure(katki("parilti"), p, boyut * 1.4F, 0, renk(0xC0F0A0, 0.5F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_NO_SICRAMA -> {
				// Derinlere Dalış: su sıçraması ve dalga halkası
				Vec3 yer = p.add(0, 0.06, 0);
				float r = boyut * (0.3F + 0.7F * (float) Math.sqrt(o));
				c.yatay(katki("halka_kalin"), yer, r, t * 0.1F, renk(0x60B0E0, sonme, true));
				c.silindir(katki("duvar"), yer, r * 0.6F, 2.4F * (1 - o), 24, renk(0xA0E0FF, sonme * 0.7F, true), 6, t * 0.1F);
				c.kure(katki("parilti"), p.add(0, 1.0, 0), boyut * 0.5F * (1 - o), 0, renk(0xD0F0FF, sonme, true));
			}
			case STIL_NO_ISABET -> {
				c.kure(saydam("daire"), p, boyut * buyu * 0.7F, 0, renk(0x90C070, sonme * 0.8F, false));
				c.kure(katki("patlama"), p, boyut * buyu * 1.2F, t * 0.3F, renk(0xC0F0A0, sonme * 0.7F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_NO_DALIS -> {
				// Dalış hedefi: dalgalanan su halkası, içi koyu mavi dolar
				c.yatay(katki("halka_kalin"), p, r * (1.1F - 0.1F * o), t * 0.08F, renk(0x60B0E0, 0.5F + 0.5F * o, true));
				c.yatay(saydam("daire"), p.add(0, -0.01, 0), r * o, 0, renk(0x0A2A40, 0.5F * o, false));
				c.yatay(katki("ruzgar"), p.add(0, 0.01, 0), r * 0.8F, -t * 0.2F, renk(0xA0E0FF, 0.5F, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		int stil = ef.stil;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_NO_KALKAN -> {
				// Mana Bariyeri (mavi petek) / Kalın Deri (gri-yeşil pullu kabuk)
				int rgb = stil == STIL_BG_BARIYER ? 0x60A0FF : 0xA0B090;
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.0F, t * 0.08F, renk(rgb, 0.7F * s, true));
					return;
				}
				c.silindir(katki("duvar"), taban, e.getBbWidth() * 0.8F + 0.2F, h * 1.05F, 16, renk(rgb, 0.45F * s, true), 4, -t * 0.04F);
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), e.getBbWidth() * 0.8F + 0.3F, t * 0.08F, renk(rgb, 0.8F * s, true));
			}
			case STIL_NO_YIGIN -> {
				// Edinilmiş Tat: hedefin üstünde yük kadar yeşil damla
				int n = Math.max(1, Math.round(boyut));
				Vec3 ust = taban.add(0, h + 0.5, 0);
				for (int k = 0; k < Math.min(3, n); k++) {
					c.kure(katki("parilti"), ust.add((k - (Math.min(3, n) - 1) / 2.0) * 0.4, 0, 0), 0.45F, 0, renk(n >= 3 ? 0xF080A0 : 0xA0E080, s, true));
				}
			}
			case STIL_NO_YUTMA -> {
				// Yutma: Obur'un karnında dönen kabarcıklar
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.2F, t * 0.15F, renk(0xF080A0, 0.7F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					for (int k = 0; k < 4; k++) {
						double a = k * TAM / 4 + t * 0.2;
						c.kure(katki("parilti"), taban.add(Math.cos(a) * 0.6, h * 0.45, Math.sin(a) * 0.6), 0.4F, 0, renk(0xC0F0A0, 0.8F * s, true));
					}
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.ZehirliIzci.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.ZehirliIzci;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Zehirli İzci görselleri (STIL_ZI_*; kimlikler 10000-10009,
 * sabitler {@link ZehirliIzci} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(ZehirliIzci.class)
public final class ZehirliIzciEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_ZI_DART -> {
				// Kör Eden Dart: mor iz, ucunda yeşil zehir parıltısı
				ef.izCiz(c, p, 0x9050FF, 0.22F * boyut, "isin");
				c.kure(katki("yildiz"), p, boyut * 0.9F, t * 0.4F, renk(0xB8FF60, gorunur, true));
				c.kure(katki("parilti"), p, boyut * 1.4F, 0, renk(0x7030C0, 0.6F * gorunur, true));
			}
			case STIL_ZI_FIRLAT -> {
				// Fırlatılan mantar: kırmızı şapka, beyaz benek
				c.kure(saydam("daire"), p, boyut * 0.9F, 0, renk(0xC82020, gorunur, false));
				c.kure(saydam("daire"), p.add(0, 0.08 * boyut, 0), boyut * 0.3F, 0, renk(0xFFF4E0, gorunur, false));
				c.kure(katki("parilti"), p, boyut * 1.3F, 0, renk(0x70FF50, 0.35F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_ZI_PATLAMA -> {
				// Mantar patlaması: yere yayılan yeşil zehir bulutu (boyut = yarıçap)
				Vec3 yer = p.add(0, 0.06, 0);
				c.yatay(saydam("daire"), yer, boyut * buyu, 0, renk(0x2A6010, 0.45F * sonme, false));
				c.yatay(katki("halka_kalin"), yer.add(0, 0.01, 0), boyut * buyu, t * 0.05F, renk(0x80FF30, sonme, true));
				for (int k = 0; k < 8; k++) {
					double a = k * TAM / 8 + t * 0.03;
					Vec3 m = p.add(Math.cos(a) * boyut * 0.55 * buyu, 0.5 + 0.6 * o, Math.sin(a) * boyut * 0.55 * buyu);
					c.kure(saydam("patlama"), m, boyut * 0.45F, t * 0.05F + k, renk(0x5AB020, 0.55F * sonme, false));
				}
				c.kure(katki("parilti"), p.add(0, 0.8, 0), boyut * 0.8F * buyu, 0, renk(0x90FF40, 0.5F * sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_ZI_MANTAR -> {
				// Zehirli Tuzak: benekli kırmızı şapkalı küçük mantar (tuzak varlığına bağlı; görünmüyorsa istemciye gelmez)
				float sm = solma(o, 0.01F, 0.002F);
				c.silindir(saydam("beyaz"), taban, 0.11F, 0.32F, 10, renk(0xEDE2C4, sm, false), 1, 0);
				c.yatay(saydam("daire"), taban.add(0, 0.33, 0), 0.36F, 0, renk(0xB81818, sm, false));
				c.kure(saydam("daire"), taban.add(0, 0.38, 0), 0.62F, 0, renk(0xC82222, sm, false));
				for (int k = 0; k < 5; k++) {
					double a = k * TAM / 5;
					c.yatay(saydam("daire"), taban.add(Math.cos(a) * 0.18, 0.345, Math.sin(a) * 0.18), 0.06F, 0, renk(0xFFF4E0, sm, false));
				}
				c.yatay(katki("halka_ince"), taban.add(0, 0.03, 0), 0.5F, t * 0.02F, renk(0x60FF40, 0.35F * sm, true));
			}
			case STIL_ZI_KOR -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 0.9F, t * 0.1F, renk(0x502080, 0.6F * s, true));
					return;
				}
				// Körlük: başın çevresinde dönen koyu mor duman
				Vec3 bas = taban.add(0, h * 0.9, 0);
				c.kure(saydam("karanlik_kure"), bas, 0.8F, t * 0.1F, renk(0x2A1040, 0.7F * s, false));
				for (int k = 0; k < 3; k++) {
					double a = k * TAM / 3 + t * 0.15;
					c.kure(saydam("patlama"), bas.add(Math.cos(a) * 0.45, 0.1, Math.sin(a) * 0.45), 0.35F, t * 0.2F, renk(0x401860, 0.6F * s, false));
				}
			}
			case STIL_ZI_ZEHIR -> {
				// Zehir: hedefin üstünde yükselen yeşil kabarcıklar
				for (int k = 0; k < 4; k++) {
					float yuk = (t * 0.04F + k * 0.25F) % 1;
					double a = k * 1.7 + t * 0.05;
					Vec3 m = taban.add(Math.cos(a) * e.getBbWidth() * 0.5, h * (0.3 + 0.8 * yuk), Math.sin(a) * e.getBbWidth() * 0.5);
					if (!Ciz.kendiGozunden(e) || yuk < 0.3) c.kure(katki("parilti"), m, 0.3F, 0, renk(0x80FF30, (1 - yuk) * s, true));
				}
			}
			case STIL_ZI_HIZ -> c.yatay(katki("ruzgar"), taban.add(0, 0.06, 0), 0.9F, t * 0.3F, renk(0x90FF60, 0.8F * s, true));
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

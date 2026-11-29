package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.AgitHortlagi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.AgitHortlagi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Ağıt Hortlağı görselleri (STIL_AH_*; kimlikler 14200-14299,
 * sabitler {@link AgitHortlagi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(AgitHortlagi.class)
public final class AgitHortlagiEfektleri extends StilCizici {
	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		int stil = ef.stil;
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_AH_PATLAMA, STIL_AH_PATLAMA_TEK -> {
				// Yerden fışkıran yeşil ruh alevi; tek hedefte mor çekirdek
				boolean tek = stil == STIL_AH_PATLAMA_TEK;
				c.yatay(katki("halka_kalin"), p.add(0, 0.05, 0), boyut * buyu, t * 0.05F, renk(0x40E080, sonme, true));
				for (int k = 0; k < 4; k++) {
					c.kure(katki("patlama"), p.add(0, 0.3 + k * 0.6 * (0.3 + o), 0), (boyut * 0.9F - k * 0.15F * boyut) * buyu, t * 0.2F + k,
							renk(k == 0 && tek ? 0xB050FF : 0x50FF90, sonme * (1 - k * 0.15F), true));
				}
				if (tek) c.kure(katki("yildiz"), p.add(0, 0.8, 0), boyut * buyu, t * 0.3F, renk(0xE0B0FF, sonme, true));
			}
			case STIL_AH_AGIT_VURUS -> {
				// Gökten inen yeşil ruh sütunu
				c.silindir(katki("duvar"), p.add(0, -1, 0), boyut * 0.6F, 12 * (1 - o * 0.5F), 12, renk(0x40FF90, sonme, true), 2, -t * 0.2F);
				c.kure(katki("patlama"), p, boyut * buyu, t * 0.2F, renk(0x60FFA0, sonme, true));
				c.kure(saydam("karanlik_kure"), p, boyut * buyu * 0.6F, -t * 0.1F, renk(0xFFFFFF, sonme * 0.8F, false));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_AH_UYARI -> {
				float s = solma(o, 0.05F, 0.05F);
				c.yatay(saydam("daire"), p, r * (0.3F + 0.7F * o), 0, renk(0x102010, 0.5F * s, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.01, 0), r, t * 0.08F, renk(0x60FF90, (0.4F + 0.6F * o) * s, true));
				c.yatay(katki("diken"), p.add(0, 0.02, 0), r * 0.8F, -t * 0.06F, renk(0xB060FF, 0.6F * s, true));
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
			case STIL_AH_DUVAR -> {
				// Yerden yükselen soluk yeşil ruh perdesi, üstünde mor ışık
				float s = solma(o, 0.04F, 0.08F), yuk = Math.min(1, t / 6F);
				c.panel(katki("duvar"), a, b, genislik * yuk, renk(0x40E890, 0.5F * s, true), -t * 0.03F, uzunluk / 2);
				c.panel(katki("ruzgar"), a, b, genislik * 0.7F * yuk, renk(0x9A60FF, 0.35F * s, true), t * 0.02F, uzunluk / 3);
				c.serit(katki("isin"), a.add(0, 0.1, 0), b.add(0, 0.1, 0), 0.5F, renk(0x60FFB0, s, true), 0, 1, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_AH_AURA -> {
				// Kirletme: ayakta dönen çürüme halkası (boyut = yarıçap)
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), boyut, t * 0.02F, renk(0x50E080, 0.55F, true));
				c.yatay(katki("ruzgar"), taban.add(0, 0.06, 0), boyut * 0.9F, -t * 0.03F, renk(0x8A40E0, 0.35F, true));
				for (int k = 0; k < 8; k++) {
					double a = k * TAM / 8 + t * 0.02;
					float yuk = (t * 0.03F + k * 0.13F) % 1;
					Vec3 q = taban.add(Math.cos(a) * boyut * 0.8, 0.1 + yuk * 1.4, Math.sin(a) * boyut * 0.8);
					c.kure(katki("parilti"), q, 0.5F, 0, renk(0x60FF90, (1 - yuk) * 0.7F, true));
				}
			}
			case STIL_AH_AGIT -> {
				// Ağıt uyarısı: rakibin üstünde inen kara-yeşil halka
				float in = Math.min(1, o * 1.1F);
				c.yatay(katki("halka_kalin"), taban.add(0, h + 2.5 - 2.4 * in, 0), 1.2F, t * 0.1F, renk(0x40FF90, s, true));
				c.yatay(katki("diken"), taban.add(0, 0.06, 0), 1.0F + in, -t * 0.05F, renk(0x9A50FF, 0.7F * s, true));
			}
			case STIL_AH_HORTLAK -> {
				// Hortlak: gövdede yeşil alev, soluk ruh kabuğu
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.2F, t * 0.08F, renk(0x40FF90, 0.7F * s, true));
					return;
				}
				c.silindir(katki("duvar"), taban, e.getBbWidth() * 0.7F + 0.1F, h * 1.1F, 10, renk(0x60FFA0, 0.4F * s, true), 2, -t * 0.05F);
				for (int k = 0; k < 6; k++) {
					float yuk = (t * 0.06F + k * 0.29F) % 1;
					double a = k * TAM / 6 + t * 0.1;
					Vec3 q = taban.add(Math.cos(a) * e.getBbWidth() * 0.5, h * (0.1 + yuk * 0.9), Math.sin(a) * e.getBbWidth() * 0.5);
					c.kure(katki("patlama"), q, 0.4F, t * 0.3F + k, renk(0x50FF80, (1 - yuk) * s, true));
				}
			}
			case STIL_AH_KANAL -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.6F, t * 0.1F, renk(0x40FF90, 0.8F * s, true));
				for (int k = 0; k < 4; k++) {
					float yuk = (t * 0.04F + k * 0.25F) % 1;
					double a = k * TAM / 4 + t * 0.05;
					Vec3 q = taban.add(Math.cos(a) * 1.0, 0.5 + yuk * (h + 1.5), Math.sin(a) * 1.0);
					c.kure(katki("yildiz"), q, 0.35F, t * 0.2F, renk(0xB0FFD0, (1 - yuk) * s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

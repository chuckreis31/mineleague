package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.KumBilgesi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.KumBilgesi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Kum Bilgesi görselleri (STIL_KUM_*; kimlikler 5600-5699,
 * sabitler {@link KumBilgesi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 * Renkler: altın kum + mor ruh.
 */
@StilSahibi(KumBilgesi.class)
public final class KumBilgesiEfektleri extends StilCizici {
	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KUM_Q_ISABET -> {
				// Ruh emme: dışa açılan sonra içe çöken mor halka + altın yıldız
				c.kure(katki("yildiz"), p, boyut * buyu * 1.2F, t * 0.3F, renk(0xFFD070, sonme, true));
				c.kure(katki("halka_kalin"), p, boyut * (1.4F - o), -t * 0.2F, renk(0xA050FF, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.6F, 0, renk(0x6A2AC8, 0.7F * sonme, true));
			}
			case STIL_KUM_DALGA -> {
				Vec3 yer = p.add(0, 0.06, 0);
				float r = boyut * (0.3F + 0.7F * (float) Math.sqrt(o));
				c.yatay(katki("ruzgar"), yer, r, t * 0.15F, renk(0xE8C080, sonme, true));
				c.yatay(katki("halka_kalin"), yer.add(0, 0.02, 0), r, -t * 0.1F, renk(0xC89A50, sonme, true));
				c.silindir(katki("duvar"), yer, r, 1.4F, 28, renk(0xD8B070, sonme * 0.5F, true), 6, t * 0.08F);
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_KUM_ATES -> {
				// Ruh ateşi: mavi-mor alev dairesi, kenarda yükselen ruh alevleri
				float s = Efektler.solma(o, 0.05F, 0.1F);
				c.yatay(saydam("daire"), p, r, 0, renk(0x1A0A40, 0.45F * s, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.01, 0), r, t * 0.03F, renk(0x6A60FF, 0.9F * s, true));
				c.yatay(katki("ruzgar"), p.add(0, 0.02, 0), r * 0.85F, -t * 0.05F, renk(0x40C0FF, 0.6F * s, true));
				c.silindir(katki("akis"), p, r, 0.9F + 0.2F * Mth.sin(t * 0.3F), 28, renk(0x7A50FF, 0.55F * s, true), 6, -t * 0.06F);
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		boolean ben = Ciz.kendiGozunden(e);
		float w = e.getBbWidth();
		switch (ef.stil) {
			case STIL_KUM_Q_HAZIR -> {
				// Asada mor-altın ruh alevi: el hizasında parlak küre (birinci şahısta yerde halka)
				if (ben) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 0.9F, t * 0.1F, renk(0xB070FF, 0.7F * s, true));
					return;
				}
				double yaw = Math.toRadians(e.getYRot());
				Vec3 el = taban.add(-Math.sin(yaw) * 0.3 + Math.cos(yaw) * 0.45, h * 0.55, Math.cos(yaw) * 0.3 + Math.sin(yaw) * 0.45);
				c.kure(katki("parilti"), el, 1.0F + 0.15F * Mth.sin(t * 0.5F), 0, renk(0x8A3CFF, 0.8F * s, true));
				c.kure(katki("yildiz"), el, 0.6F, t * 0.3F, renk(0xFFD070, s, true));
			}
			case STIL_KUM_SOLMA -> {
				// Hedefin çevresinde dönen kurumuş kum-kül sarmalı, ayakta solgun halka
				c.silindir(katki("ruzgar"), taban, w * 0.8F + 0.25F, h, 14, renk(0xA89070, 0.55F * s, true), 3, t * 0.06F);
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), w + 0.4F, -t * 0.05F, renk(0x8A3CFF, 0.6F * s, true));
				for (int k = 0; k < 3; k++) {
					double a = k * TAM / 3 + t * 0.15;
					c.kure(katki("parilti"), taban.add(Math.cos(a) * (w * 0.7 + 0.3), h * (0.3 + 0.2 * k), Math.sin(a) * (w * 0.7 + 0.3)),
							0.4F, 0, renk(0xC0A070, 0.7F * s, true));
				}
			}
			case STIL_KUM_FIRTINA -> {
				// Çevrede dönen kum fırtınası duvarı (boyut = yarıçap); birinci şahısta yalnız yerde
				c.yatay(katki("ruzgar"), taban.add(0, 0.05, 0), boyut, t * 0.08F, renk(0xE0B870, 0.55F * s, true));
				c.yatay(katki("halka_kalin"), taban.add(0, 0.07, 0), boyut, -t * 0.05F, renk(0xC8964A, 0.6F * s, true));
				if (!ben) {
					c.silindir(katki("ruzgar"), taban, boyut, 2.2F, 32, renk(0xD8B070, 0.35F * s, true), 5, t * 0.07F);
					c.silindir(katki("duvar"), taban, w * 0.7F + 0.3F, h, 14, renk(0x9A50FF, 0.35F * s, true), 3, -t * 0.05F);
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		float kalinlik = ef.kalinlik;
		switch (ef.stil) {
			case STIL_KUM_SOLMA_BAG -> {
				c.serit(katki("isin"), a, b, kalinlik * 2.4F, renk(0x8A3CFF, 0.7F * s, true), -t * 0.3F, uz / 3, 0);
				c.serit(katki("ruzgar"), a, b, kalinlik * 1.2F, renk(0xD8B070, 0.6F * s, true), -t * 0.5F, uz / 2, 0);
			}
			default -> super.bag(c, ef, a, b, o, t, s, uz);
		}
	}
}

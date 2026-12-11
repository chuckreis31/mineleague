package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.DemirMucit.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.DemirMucit;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Demir Mucit görselleri (STIL_DM_*; kimlikler 20300-20399, sabitler {@link DemirMucit} sınıfında). Renk dili turuncu-altın
 * çekirdek ateşi, mavi-mor bükülme, ak şimşek; ışın kalın turuncu çekirdekli.
 */
@StilSahibi(DemirMucit.class)
public final class DemirMucitEfektleri extends StilCizici {
	private static final int TURUNCU = 0xFF9A30, ALTIN = 0xFFD060, MOR = 0x7A50FF, MAVI = 0x50A0FF, AK = 0xF0F4FF;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		switch (ef.stil) {
			case STIL_DM_EMIS -> {
				ef.izCiz(c, p, TURUNCU, ef.boyut * 0.5F, "simsek");
				c.kure(katki("yildiz"), p, ef.boyut * 1.6F, t * 0.6F, renk(ALTIN, 0.9F * gorunur, true));
				c.kure(katki("parilti"), p, ef.boyut, 0, renk(AK, gorunur, true));
			}
			case STIL_DM_VURUS -> {
				ef.izCiz(c, p, TURUNCU, ef.boyut * 0.35F, "akis");
				c.kure(katki("parilti"), p, ef.boyut * 1.1F, 0, renk(ALTIN, 0.9F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		if (ef.stil == STIL_DM_YILDIRIM) {
			c.kure(katki("simsek"), ef.p, ef.boyut * buyu, t * 0.5F, renk(ALTIN, sonme, true));
			c.kure(katki("parilti"), ef.p, ef.boyut * 0.5F, 0, renk(AK, sonme, true));
			return;
		}
		super.patlama(c, ef, o, t, buyu, sonme);
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		switch (ef.stil) {
			case STIL_DM_ALAN -> {
				// Bükülme Alanı: içe dönen mavi-mor sarmal, kenarda mekanik halka
				float s = solma(o, 0.06F, 0.06F);
				Vec3 p = ef.p.add(0, 0.04, 0);
				c.yatay(katki("halka_kalin"), p, ef.r, t * 0.04F, renk(MOR, 0.7F * s, true));
				c.yatay(katki("yildiz"), p.add(0, 0.01, 0), ef.r * 0.95F, -t * 0.08F, renk(MAVI, 0.35F * s, true));
				c.yatay(katki("ruzgar"), p.add(0, 0.02, 0), ef.r * 0.7F, t * 0.15F, renk(MOR, 0.4F * s, true));
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 - t * 0.06;
					double r = ef.r * (0.3 + 0.6 * ((t * 0.02 + k / 6.0) % 1));
					c.kure(katki("parilti"), p.add(Math.cos(a) * r, 0.3, Math.sin(a) * r), 0.22F, 0, renk(MAVI, 0.6F * s, true));
				}
			}
			case STIL_DM_FIRTINA -> {
				// Fırtına: kısa ömürlü bulut halkası (fırtına yürüdükçe yenilenir)
				float s = solma(o, 0.25F, 0.3F);
				Vec3 p = ef.p.add(0, 0.05, 0);
				c.yatay(katki("halka_kalin"), p, ef.r, t * 0.1F, renk(MOR, 0.55F * s, true));
				c.yatay(katki("simsek"), p.add(0, 0.02, 0), ef.r * 0.9F, -t * 0.12F, renk(ALTIN, 0.45F * s, true));
				c.kure(katki("ruzgar"), p.add(0, 3.2, 0), ef.r * 0.9F, t * 0.2F, renk(MAVI, 0.45F * s, true));
				c.kure(katki("parilti"), p.add(0, 3.2, 0), ef.r * 0.5F, 0, renk(AK, 0.35F * s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		switch (ef.stil) {
			case STIL_DM_ISIN -> {
				// Kesici Işın: baştan sona ilerleyen turuncu çekirdekli ışın (çizim ilerlemesi o)
				float s = solma(o, 0.02F, 0.2F);
				float on = Math.min(1, o * 1.6F);
				Vec3 b = ef.a.add(ef.b.subtract(ef.a).scale(on));
				c.serit(katki("isin"), ef.a, b, ef.genislik * 1.4F, renk(TURUNCU, 0.9F * s, true), -t * 0.2F, uzunluk / 2, 0);
				c.serit(katki("isin"), ef.a, b, ef.genislik * 0.6F, renk(AK, s, true), -t * 0.3F, uzunluk / 2, 0);
				c.kure(katki("yildiz"), b, ef.genislik * 2.2F, t * 0.4F, renk(ALTIN, s, true));
			}
			case STIL_DM_ARTCI -> {
				float s = solma(o, 0.05F, 0.5F);
				c.panel(katki("catlak"), ef.a.add(0, -0.7, 0), ef.b.add(0, -0.7, 0), ef.genislik * 2, renk(TURUNCU, 0.7F * s, true), 0, uzunluk / 2);
				c.serit(katki("patlama"), ef.a, ef.b, ef.genislik * 2.5F, renk(ALTIN, 0.6F * s, true), t * 0.1F, uzunluk / 3, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void sutun(Ciz c, Efektler.Sutun ef, float o, float t, float s) {
		if (ef.stil == STIL_DM_YILDIRIM) {
			// Fırtına vuruşu: gökten inen ak-altın şimşek sütunu
			c.silindir(katki("simsek"), ef.p, ef.r, ef.h, 8, renk(ALTIN, 0.85F * s, true), 1, -t * 0.4F);
			c.silindir(katki("isin"), ef.p, ef.r * 0.4F, ef.h, 6, renk(AK, s, true), 1, -t * 0.6F);
			c.yatay(katki("halka_kalin"), ef.p.add(0, 0.05, 0), ef.r * 2, t * 0.1F, renk(MOR, 0.7F * s, true));
			return;
		}
		super.sutun(c, ef, o, t, s);
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_DM_KALKAN -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_ince"), taban.add(0, 0.08, 0), 0.85F * ef.boyut, t * 0.15F, renk(TURUNCU, 0.5F * s, true));
					return;
				}
				c.kure(katki("parilti"), taban.add(0, h * 0.55, 0), h * 0.7F * ef.boyut, 0, renk(TURUNCU, 0.2F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, h * 0.45, 0), 0.75F * ef.boyut, t * 0.2F, renk(ALTIN, 0.75F * s, true));
				// Boşalma hazır: sağ elde yanan kıvılcım
				double a = Math.toRadians(-e.getYRot());
				c.kure(katki("yildiz"), taban.add(-Math.cos(a) * 0.42, h * 0.42, Math.sin(a) * 0.42), 0.3F, t * 0.5F, renk(ALTIN, 0.9F * s, true));
			}
			case STIL_DM_SERSEM -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.05, 0), 0.8F, t * 0.3F, renk(MOR, 0.8F * s, true));
				for (int k = 0; k < 3; k++) {
					double a = k * TAM / 3 + t * 0.2;
					c.kure(katki("yildiz"), taban.add(Math.cos(a) * 0.4, h + 0.25, Math.sin(a) * 0.4), 0.2F, t * 0.3F, renk(MAVI, 0.9F * s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

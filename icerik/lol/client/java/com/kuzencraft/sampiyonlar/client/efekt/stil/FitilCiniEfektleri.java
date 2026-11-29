package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.FitilCini.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.FitilCini;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Fitil Cini görselleri (STIL_FC_*; kimlikler 14100-14199,
 * sabitler {@link FitilCini} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(FitilCini.class)
public final class FitilCiniEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_FC_BOMBA, STIL_FC_KUCUK_BOMBA -> {
				// Yuvarlak koyu bomba, tepesinde çıtırdayan fitil
				ef.izCiz(c, p, 0xFF9A30, 0.35F * boyut, "isin");
				c.kure(saydam("karanlik_kure"), p, boyut * 1.2F, t * 0.3F, renk(0xFFFFFF, gorunur, false));
				c.kure(katki("parilti"), p, boyut * 1.6F, 0, renk(0x6A50C8, 0.5F * gorunur, true));
				Vec3 fitil = p.add(0, boyut * 0.9, 0);
				c.kure(katki("yildiz"), fitil, boyut * (0.9F + 0.3F * Mth.sin(t * 2.1F)), t * 0.7F, renk(0xFFD040, gorunur, true));
			}
			case STIL_FC_CANTA_UCUS -> {
				// Dönen kese: kahverengi gövde, sarı halka
				ef.izCiz(c, p, 0xFFB040, 0.3F * boyut, "isin");
				c.kure(saydam("karanlik_kure"), p, boyut * 1.3F, t * 0.5F, renk(0xC08040, gorunur, false));
				c.kure(katki("halka_kalin"), p, boyut * 1.6F, t * 0.6F, renk(0xFFC040, 0.8F * gorunur, true));
				c.kure(katki("yildiz"), p.add(0, boyut * 0.9, 0), boyut * 0.8F, t * 0.8F, renk(0xFFE070, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_FC_PATLAMA -> {
				c.kure(katki("patlama"), p, boyut * buyu * 1.1F, t * 0.2F, renk(0xFF7A10, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.4F, 0, renk(0xFFD040, sonme * 0.8F, true));
				c.yatay(katki("halka_kalin"), p.add(0, -0.3, 0), boyut * buyu, t * 0.05F, renk(0xFFB040, sonme, true));
				c.kure(saydam("karanlik_kure"), p.add(0, 0.6 * o, 0), boyut * buyu * 0.7F, -t * 0.1F, renk(0x606060, sonme * 0.6F, false));
			}
			case STIL_FC_SEKME -> {
				c.yatay(katki("halka_ince"), p, boyut * buyu * 1.4F, 0, renk(0xD0A070, sonme, true));
				c.kure(katki("yildiz"), p, boyut * buyu, t * 0.4F, renk(0xFFD040, sonme, true));
			}
			case STIL_FC_MEGA_PATLAMA -> {
				// Dev patlama: yerde büyüyen ateş halkası + yükselen mantar bulutu
				c.yatay(katki("halka_kalin"), p, boyut * buyu, t * 0.04F, renk(0xFF5A10, sonme, true));
				c.yatay(katki("catlak"), p.add(0, 0.02, 0), boyut * 0.9F, 0.3F, renk(0xFFA030, sonme, true));
				for (int k = 0; k < 6; k++) {
					float y = k * 1.1F * (0.3F + o * 1.6F);
					float b = (k == 5 ? 3.0F : 1.8F - k * 0.15F) * buyu * (1 + boyut * 0.08F);
					c.kure(katki("patlama"), p.add(0, 0.5 + y, 0), b, t * 0.15F + k, renk(k < 3 ? 0xFF5A10 : 0xFFC040, sonme * (1 - k * 0.08F), true));
				}
				c.kure(katki("parilti"), p.add(0, 1, 0), boyut * buyu * 0.8F, 0, renk(0xFFE080, sonme * 0.7F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_FC_CANTA -> {
				// Yerdeki çanta: yanıp sönen kese + ince yarıçap halkası
				float s = solma(o, 0.02F, 0.03F);
				float yanip = 0.5F + 0.5F * Mth.sin(t * (0.4F + o * 1.2F));
				c.yatay(katki("halka_ince"), p, r, t * 0.02F, renk(0xFFB040, 0.5F * s, true));
				c.kure(saydam("karanlik_kure"), p.add(0, 0.35, 0), 0.7F, t * 0.1F, renk(0xB07838, s, false));
				c.kure(katki("parilti"), p.add(0, 0.8, 0), 0.6F + 0.3F * yanip, 0, renk(0xFF4020, yanip * s, true));
			}
			case STIL_FC_MAYIN -> {
				float s = solma(o, 0.02F, 0.02F);
				float yanip = 0.5F + 0.5F * Mth.sin(t * 0.5F);
				c.yatay(katki("daire"), p, r, 0, renk(0x806020, 0.8F * s, true));
				c.kure(katki("parilti"), p.add(0, 0.15, 0), 0.45F + 0.15F * yanip, 0, renk(0xFF6020, (0.5F + 0.5F * yanip) * s, true));
			}
			case STIL_FC_UYARI -> {
				float s = solma(o, 0.05F, 0.02F);
				c.yatay(saydam("daire"), p, r * o, 0, renk(0x501008, 0.4F * s, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.01, 0), r, t * 0.04F, renk(0xFF3A20, (0.5F + 0.5F * o) * s, true));
				c.yatay(katki("halka_ince"), p.add(0, 0.02, 0), r * 0.48F, -t * 0.06F, renk(0xFFA040, s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_FC_FITIL -> {
				// Kısa Fitil hazır: elde çıtırdayan kıvılcım (birinci şahısta ekranı kaplamasın: yalnız küçük)
				Vec3 el = taban.add(0, h * 0.55, 0);
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), 0.7F, t * 0.1F, renk(0xFFC040, 0.6F * s, true));
					return;
				}
				c.kure(katki("yildiz"), el, 0.45F + 0.2F * Mth.sin(t * 2.3F), t * 0.9F, renk(0xFFD040, s, true));
				c.kure(katki("parilti"), el, 0.7F, 0, renk(0xFF7A20, 0.6F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void dusen(Ciz c, Efektler.Dusen ef, Vec3 p, float o, float t) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_FC_MEGA -> {
				// Mega Bomba: arkasında ateş izi olan dev koyu bomba, tepesinde fitil
				c.serit(katki("isin"), p, p.add(0, 5, 0), boyut * 1.0F, renk(0xFF7A20, 0.8F, true), t * 0.2F, 1, 0);
				c.kure(saydam("karanlik_kure"), p, boyut * 2.2F, t * 0.1F, renk(0xFFFFFF, 1, false));
				c.kure(katki("parilti"), p, boyut * 3.0F, 0, renk(0xFF4A20, 0.6F, true));
				c.kure(katki("yildiz"), p.add(0, boyut * 1.6, 0), boyut * 1.2F, t * 0.8F, renk(0xFFE070, 1, true));
				return;
			}
			default -> super.dusen(c, ef, p, o, t);
		}
	}
}

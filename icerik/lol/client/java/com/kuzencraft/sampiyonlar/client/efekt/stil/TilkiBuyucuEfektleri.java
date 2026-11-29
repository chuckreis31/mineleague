package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.TilkiBuyucu.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.TilkiBuyucu;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Tilki Büyücü görselleri (STIL_TB_*; kimlikler 900-999,
 * sabitler {@link TilkiBuyucu} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(TilkiBuyucu.class)
public final class TilkiBuyucuEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		int stil = ef.stil;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_TB_KURE -> {
				ef.izCiz(c, p, 0xFF6AC8, 0.45F * boyut, "isin");
				c.kure(katki("parilti"), p, boyut * 2.2F, 0, renk(0xFF7AD0, 0.85F * gorunur, true));
				c.kure(katki("halka_ince"), p, boyut * 1.4F, t * 0.5F, renk(0x7AD8FF, gorunur, true));
				c.kure(katki("halka_ince"), p, boyut * 1.1F, -t * 0.7F, renk(0xFFB0E8, gorunur, true));
				c.kure(katki("yildiz"), p, boyut * 0.9F, t * 0.2F, renk(0xFFFFFF, gorunur, true));
			}
			case STIL_TB_ATES, STIL_TB_RUH -> {
				int rgb = stil == STIL_TB_ATES ? 0x6AB8FF : 0xC89AFF;
				ef.izCiz(c, p, rgb, 0.6F * boyut, "isin");
				c.kure(katki("parilti"), p, boyut * 2.0F, 0, renk(rgb, 0.9F * gorunur, true));
				c.kure(katki("yildiz"), p, boyut * 1.1F, t * 0.4F, renk(0xFFFFFF, gorunur, true));
			}
			case STIL_TB_OPUCUK -> {
				ef.izCiz(c, p, 0xFF5AB0, 0.35F * boyut, "isin");
				c.kure(katki("parilti"), p, boyut * 2.0F, 0, renk(0xFF6AC0, 0.7F * gorunur, true));
				c.kure(katki("kalp"), p, boyut * 1.4F * (1 + 0.12F * Mth.sin(t * 0.9F)), 0, renk(0xFFA0D8, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_TB_HUCUM -> {
				c.kure(katki("parilti"), p, boyut * buyu * 1.4F, 0, renk(0x8AC8FF, sonme * 0.8F, true));
				c.kure(katki("yildiz"), p, boyut * buyu, t * 0.3F, renk(0xFFB0E8, sonme, true));
			}
			case STIL_TB_ISABET -> c.kure(katki("patlama"), p, boyut * buyu * 1.3F, t * 0.15F, renk(0xFF7AD0, sonme, true));
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_TB_ATESLER -> {
				for (int k = 0; k < 3; k++) {
					double a = k * TAM / 3 + t * 0.35;
					Vec3 q = taban.add(Math.cos(a) * boyut, h * 0.6, Math.sin(a) * boyut);
					c.kure(katki("parilti"), q, 0.7F, 0, renk(0x6AB8FF, s, true));
				}
			}
			case STIL_TB_BUYU -> {
				for (int k = 0; k < 2; k++) {
					Vec3 q = taban.add((k - 0.5) * 0.5, h + 0.35 + 0.1 * Mth.sin(t * 0.3F + k * 2), 0);
					c.kure(katki("kalp"), q, 0.5F, 0, renk(0xFF7AC8, s, true));
				}
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), boyut, t * 0.1F, renk(0xFF9AD8, 0.7F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

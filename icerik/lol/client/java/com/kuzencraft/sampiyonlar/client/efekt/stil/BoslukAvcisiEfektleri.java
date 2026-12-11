package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.BoslukAvcisi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.BoslukAvcisi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Boşluk Avcısı görselleri (STIL_BA_*; kimlikler 20100-20199, sabitler {@link BoslukAvcisi} sınıfında). Renk dili boşluk
 * moru, koyu kabuk yeşili ve parlak menekşe uçlar; pençe izleri üç çapraz hilal.
 */
@StilSahibi(BoslukAvcisi.class)
public final class BoslukAvcisiEfektleri extends StilCizici {
	private static final int MOR = 0x9A3CFF, MENEKSE = 0xE0A0FF, KABUK = 0x3A2A5A, YESIL = 0x6AE0A0, KOYU = 0x1A0A2A;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		if (ef.stil == STIL_BA_DIKEN) {
			ef.izCiz(c, p, MOR, ef.boyut * 0.4F, "akis");
			c.kure(katki("diken"), p, ef.boyut * 1.3F, t * 0.5F, renk(MENEKSE, 0.9F * gorunur, true));
			c.kure(saydam("parilti"), p, ef.boyut * 0.7F, 0, renk(KABUK, 0.8F * gorunur, false));
			return;
		}
		super.mermi(c, ef, p, t, gorunur);
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float b = ef.boyut;
		switch (ef.stil) {
			case STIL_BA_PENCE -> {
				// Üç çapraz pençe izi (hilal) + mor kıvılcım
				for (int k = -1; k <= 1; k++) {
					c.kure(katki("hilal"), p.add(0, k * 0.18 * b, 0), b * (0.9F + 0.3F * buyu), 0.6F + k * 0.15F, renk(MENEKSE, sonme, true));
				}
				c.kure(katki("parilti"), p, b * 0.6F * buyu, t * 0.3F, renk(MOR, 0.7F * sonme, true));
			}
			case STIL_BA_PATLAMA -> {
				c.kure(katki("diken"), p, b * buyu, t * 0.2F, renk(MOR, 0.85F * sonme, true));
				c.yatay(katki("halka_kalin"), p.add(0, -0.4, 0), b * buyu, t * 0.1F, renk(MENEKSE, 0.7F * sonme, true));
				c.kure(saydam("parilti"), p, b * 0.5F * buyu, 0, renk(KOYU, 0.6F * sonme, false));
			}
			case STIL_BA_INIS -> {
				c.yatay(katki("catlak"), p.add(0, 0.03, 0), b * buyu, t * 0.05F, renk(MOR, 0.8F * sonme, true));
				c.yatay(katki("halka_kalin"), p.add(0, 0.05, 0), b * buyu * 1.1F, 0, renk(MENEKSE, 0.6F * sonme, true));
			}
			case STIL_BA_KILIK -> {
				// Gölge Kılığı: içe çöken koyu duman + menekşe halka
				c.kure(saydam("parilti"), p, b * (1.4F - 0.6F * buyu), t * 0.2F, renk(KOYU, 0.75F * sonme, false));
				c.kure(katki("ruzgar"), p, b * buyu, -t * 0.3F, renk(MOR, 0.6F * sonme, true));
				c.yatay(katki("halka_ince"), p.add(0, -0.9, 0), b * buyu * 1.2F, t * 0.2F, renk(YESIL, 0.5F * sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_BA_PUSU -> {
				// Pasif hazır: iki elin hizasında yanıp sönen menekşe kıvılcım (kendi gözünden: ayakta soluk halka)
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), 0.7F, t * 0.1F, renk(MOR, 0.35F * s, true));
					return;
				}
				double a = Math.toRadians(-e.getYRot());
				for (int i = -1; i <= 1; i += 2) {
					Vec3 el = taban.add(Math.cos(a) * 0.42 * i, h * 0.42, -Math.sin(a) * 0.42 * i);
					c.kure(katki("parilti"), el, 0.22F + 0.06F * (float) Math.sin(t * 0.5F + i), t * 0.4F, renk(MENEKSE, 0.85F * s, true));
				}
			}
			case STIL_BA_EVRIM -> {
				// Evrilme: gövdeyi saran yükselen mor halkalar
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("yildiz"), taban.add(0, 0.05, 0), 1.0F, t * 0.15F, renk(MOR, 0.5F * s, true));
					return;
				}
				for (int k = 0; k < 3; k++) {
					float y = (float) ((t * 0.06 + k / 3.0) % 1.0);
					c.yatay(katki("halka_ince"), taban.add(0, h * y, 0), 0.6F + 0.2F * (1 - y), t * 0.2F + k, renk(k == 1 ? YESIL : MOR, 0.8F * s * (1 - y), true));
				}
				for (int k = 0; k < 4; k++) {
					double a = k * TAM / 4 + t * 0.08;
					c.kure(katki("parilti"), taban.add(Math.cos(a) * 0.6, h * 0.5 + 0.3 * Math.sin(t * 0.2 + k), Math.sin(a) * 0.6), 0.2F, 0,
							renk(MENEKSE, 0.7F * s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

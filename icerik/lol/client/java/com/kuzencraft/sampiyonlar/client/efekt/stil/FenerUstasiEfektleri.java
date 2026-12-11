package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.FenerUstasi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.FenerUstasi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Fener Ustası görselleri (STIL_FU_*; kimlikler 19300-19399, sabitler {@link FenerUstasi} sınıfında). Renk dili: fener
 * sarısı ışık, mor gece. Yöntemlerin bağlamı: {@link StilCizici}.
 */
@StilSahibi(FenerUstasi.class)
public final class FenerUstasiEfektleri extends StilCizici {
	private static final int SARI = 0xFFD25A, KREM = 0xFFF4D0, MOR = 0x7A4AC8;

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_FU_ISABET -> {
				c.kure(katki("yildiz"), p, boyut * buyu, t * 0.4F, renk(SARI, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 0.6F, 0, renk(KREM, sonme, true));
			}
			case STIL_FU_SARSINTI -> {
				c.yatay(katki("halka_kalin"), p, boyut * buyu, t * 0.1F, renk(SARI, 0.9F * sonme, true));
				c.yatay(katki("catlak"), p.add(0, 0.02, 0), boyut * buyu * 0.8F, 0, renk(MOR, 0.6F * sonme, true));
				c.silindir(katki("isin"), p, boyut * buyu, 1.2F * (1 - o), 18, renk(SARI, 0.4F * sonme, true), 3, t * 0.05F);
			}
			case STIL_FU_DARBE -> {
				// Usta Fenerci: yere çakılan fenerin ışık patlaması
				c.yatay(katki("halka_kalin"), p, boyut * buyu, -t * 0.1F, renk(SARI, sonme, true));
				c.yatay(katki("yildiz"), p.add(0, 0.03, 0), boyut * buyu * 0.6F, t * 0.2F, renk(KREM, sonme, true));
				// Gövdeyi saran ışık küresi / sütunu yok: üçüncü şahısta kamerayı kaplıyordu (Parti19Test ekranı); yalnız yerde halka + kıvılcım
				for (int k = 0; k < 8; k++) {
					double a = k * TAM / 8 + o * 2;
					c.kure(katki("yildiz"), p.add(Math.cos(a) * boyut * buyu, 0.3, Math.sin(a) * boyut * buyu), 0.5F, t * 0.2F, renk(SARI, sonme, true));
				}
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		if (ef.stil == STIL_FU_IZ) {
			c.yatay(katki("parilti"), ef.p, ef.r, 0, renk(SARI, 0.5F * (1 - o), true));
			return;
		}
		super.yer(c, ef, o, t);
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_FU_PARILTI -> {
				// Parlayan Fener: elin hizasında dönen sarı ışık
				if (Ciz.kendiGozunden(e)) return;
				double a = Math.toRadians(-e.getYRot() - 50);
				Vec3 el = taban.add(Math.sin(a) * 0.45, h * 0.55, Math.cos(a) * 0.45);
				c.kure(katki("parilti"), el, 0.8F, 0, renk(SARI, (0.6F + 0.2F * (float) Math.sin(t * 0.3)) * s, true));
				c.kure(katki("yildiz"), el, 0.45F, t * 0.2F, renk(KREM, s, true));
			}
			case STIL_FU_KACINMA -> {
				// Karşı Duruş: çevrede dönen fener ışıkları ve yerde sınır halkası
				float sol = solma(o, 0.1F, 0.1F) * s;
				float r = ef.boyut;
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), r, t * 0.05F, renk(SARI, 0.5F * sol, true));
				for (int k = 0; k < 4; k++) {
					double a = k * TAM / 4 + t * 0.25;
					c.kure(katki("parilti"), taban.add(Math.cos(a) * 0.9, h * 0.5, Math.sin(a) * 0.9), 0.45F, 0, renk(SARI, 0.8F * sol, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

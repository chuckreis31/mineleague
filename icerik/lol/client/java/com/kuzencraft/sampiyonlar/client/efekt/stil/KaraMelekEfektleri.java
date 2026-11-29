package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.KaraMelek.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.KaraMelek;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Kara Melek görselleri (STIL_KR_*; kimlikler 2300-2399,
 * sabitler {@link KaraMelek} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(KaraMelek.class)
public final class KaraMelekEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KR_BAG -> {
				// Zincirli koyu mor küre
				ef.izCiz(c, p, 0x6A20C8, 0.5F * boyut, "zincir");
				c.kure(katki("parilti"), p, boyut * 2.0F, 0, renk(0x9A40FF, 0.85F * gorunur, true));
				c.kure(saydam("karanlik_kure"), p, boyut * 1.1F, t * 0.2F, renk(0xFFFFFF, gorunur, false));
				c.kure(katki("halka_ince"), p, boyut * 1.5F, -t * 0.3F, renk(0x60FFB0, 0.6F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KR_PATLAMA -> {
				c.kure(katki("patlama"), p, boyut * buyu * 1.2F, t * 0.1F, renk(0x9A40FF, sonme, true));
				c.kure(saydam("karanlik_kure"), p, boyut * buyu * 0.8F, -t * 0.15F, renk(0xFFFFFF, sonme, false));
				c.kure(katki("halka_ince"), p, boyut * buyu * 1.5F, 0, renk(0x60FFB0, sonme * 0.7F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_KR_HAVUZ -> {
				// Kaynayan gölge havuzu
				float s = solma(o, 0.06F, 0.1F);
				c.yatay(saydam("daire"), p, r, 0, renk(0x180428, 0.75F * s, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.01, 0), r, t * 0.03F, renk(0x8A30E8, 0.8F * s, true));
				c.yatay(katki("ruzgar"), p.add(0, 0.02, 0), r * 0.8F, -t * 0.05F, renk(0x6A20C8, 0.6F * s, true));
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 + k * 1.3;
					float yuk = (t * 0.03F + k * 0.17F) % 1;
					Vec3 q = p.add(Math.cos(a) * r * 0.6, 0.1 + yuk * 1.2, Math.sin(a) * r * 0.6);
					c.kure(katki("parilti"), q, 0.4F, 0, renk(0x60FFB0, (1 - yuk) * 0.7F * s, true));
				}
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_KR_KOK -> {
				for (int k = 0; k < 3; k++) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.1 + k * h * 0.25, 0), e.getBbWidth() * 0.7F + 0.2F,
							t * (k % 2 == 0 ? 0.1F : -0.1F), renk(0x8A30E8, s, true));
				}
				c.silindir(katki("zincir"), taban, e.getBbWidth() * 0.7F, h * 0.7F, 12, renk(0xB070FF, 0.6F * s, true), 3, t * 0.05F);
			}
			case STIL_KR_KALKAN -> {
				Minecraft mc = Minecraft.getInstance();
				if (e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 0.9F, t * 0.05F, renk(0x8A30E8, 0.7F * s, true));
					return;
				}
				Vec3 m = taban.add(0, h * 0.5, 0);
				float b = Math.max(1.1F, h * 0.75F);
				c.kure(saydam("karanlik_kure"), m, b * 0.95F, t * 0.02F, renk(0xFFFFFF, 0.35F * s, false));
				c.kure(katki("halka_kalin"), m, b, -t * 0.03F, renk(0x9A40FF, 0.75F * s, true));
			}
			case STIL_KR_KANAT -> {
				if (Ciz.kendiGozunden(e)) return;
				double a = Math.toRadians(e instanceof net.minecraft.world.entity.LivingEntity le ? le.yBodyRot : e.getYRot());
				// Açılan kırık kanatlar 3B modelde (KaraMelekModeli, BAYRAK_KANAT); burada yalnız sırtta yeşil ruh parıltısı
				Vec3 sirt = taban.add(Math.sin(a) * 0.3, h * 0.72, -Math.cos(a) * 0.3);
				float nabiz = 0.85F + 0.15F * Mth.sin(t * 0.25F);
				c.kure(katki("halka_kalin"), sirt, 0.55F * nabiz, t * 0.04F, renk(0x40E080, 0.45F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		float kalinlik = ef.kalinlik;
		switch (ef.stil) {
			case STIL_KR_ZINCIR -> {
				// Kara Melek teması: yeşil ruh parıltısı içinde mor zincir, zincirin içinden akan yeşil ruh ipliği
				// (katkılı karışım: yeşil çok parlak olursa mor halkalar üstünde beyaza döner; parıltı bu yüzden sönük)
				c.serit(katki("isin"), a, b, kalinlik * 3.2F, renk(0x20C060, 0.3F * s, true), 0, 1, 0);
				c.serit(katki("zincir"), a, b, kalinlik * 1.7F, renk(0x9A30FF, s, true), -t * 0.05F, uz / 0.7F, 0);
				c.serit(katki("isin"), a, b, kalinlik * 0.35F, renk(0x60FF90, 0.6F * s, true), -t * 0.3F, uz / 3, 0);
			}
			default -> super.bag(c, ef, a, b, o, t, s, uz);
		}
	}
}

package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.ZincirBekcisi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.ZincirBekcisi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Zincir Bekçisi görselleri (STIL_ZB_*; kimlikler 800-899,
 * sabitler {@link ZincirBekcisi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(ZincirBekcisi.class)
public final class ZincirBekcisiEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		Vec3 bas = ef.bas;
		switch (ef.stil) {
			case STIL_ZB_KANCA -> {
				// Atandan kancaya uzanan yeşil zincir + orak biçimli kanca başı
				float uz = (float) bas.distanceTo(p);
				c.serit(katki("zincir"), bas, p, 0.32F, renk(0x7AFFC0, 0.95F * gorunur, true), 0, uz / 0.7F, 0);
				c.serit(katki("isin"), bas, p, 0.5F, renk(0x1AA870, 0.35F * gorunur, true), 0, 1, 0);
				c.kure(katki("hilal"), p, boyut * 1.4F, t * 0.6F, renk(0xB0FFE0, gorunur, true));
				c.kure(katki("parilti"), p, boyut * 1.2F, 0, renk(0x3AE8A0, 0.7F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_ZB_KIRIK -> {
				c.kure(katki("patlama"), p, boyut * buyu * 1.3F, t * 0.1F, renk(0x3AE8A0, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.5F, 0, renk(0x1AA870, sonme, true));
			}
			case STIL_ZB_RUH -> {
				Vec3 q = p.add(0, o * 1.2, 0);
				c.kure(katki("parilti"), q, boyut * (1.2F - o * 0.5F), 0, renk(0x5AFFB0, sonme, true));
				c.kure(katki("yildiz"), q, boyut * 0.7F, t * 0.3F, renk(0xE0FFF0, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_ZB_FENER -> {
				float s = solma(o, 0.05F, 0.05F);
				Vec3 f = p.add(0, 1.1 + 0.12 * Mth.sin(t * 0.15F), 0);
				c.yatay(katki("halka_ince"), p, r, t * 0.01F, renk(0x3AE8A0, 0.35F * s, true));
				c.yatay(katki("daire"), p.add(0, 0.01, 0), 1.0F, 0, renk(0x3AE8A0, 0.3F * s, true));
				c.kure(katki("parilti"), f, 1.4F, 0, renk(0x5AFFB0, s, true));
				c.kure(katki("halka_ince"), f, 0.8F, t * 0.1F, renk(0xB0FFD8, s, true));
				c.kure(katki("yildiz"), f, 0.5F, -t * 0.08F, renk(0xFFFFFF, s, true));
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
			case STIL_ZB_SAVURUS -> {
				// Arkadan öne savrulan zincir: zincir boyunca ilerleyen parlak uç
				float s = 1 - o * o;
				c.serit(katki("zincir"), a, b, 0.35F, renk(0x7AFFC0, s, true), 0, uzunluk / 0.7F, 0);
				c.serit(katki("isin"), a, b, genislik * 0.5F, renk(0x1AA870, 0.35F * s, true), -t * 0.3F, 1, 0);
				Vec3 uc = a.add(b.subtract(a).scale(Math.min(1, o * 2)));
				c.kure(katki("hilal"), uc, 1.2F, t * 0.8F, renk(0xB0FFE0, s, true));
				c.kure(katki("parilti"), uc, 1.6F, 0, renk(0x3AE8A0, s, true));
			}
			case STIL_ZB_DUVAR -> {
				float s = solma(o, 0.06F, 0.1F), yuk = Math.min(1, t / 5F);
				c.panel(katki("duvar"), a, b, genislik * yuk, renk(0x3AE8A0, 0.55F * s, true), -t * 0.04F, uzunluk / 2);
				c.serit(katki("zincir"), a.add(0, genislik * yuk, 0), b.add(0, genislik * yuk, 0), 0.3F, renk(0x9AFFD0, s, true), 0, uzunluk / 0.7F, 0);
				c.serit(katki("zincir"), a.add(0, 0.1, 0), b.add(0, 0.1, 0), 0.3F, renk(0x9AFFD0, s, true), 0, uzunluk / 0.7F, 0);
				c.kure(katki("parilti"), a.add(0, genislik * yuk, 0), 0.9F, 0, renk(0x5AFFB0, s, true));
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		float kalinlik = ef.kalinlik;
		switch (ef.stil) {
			case STIL_ZB_ZINCIR -> {
				c.serit(katki("zincir"), a, b, kalinlik * 1.3F, renk(0x7AFFC0, s, true), -t * 0.05F, uz / 0.7F, 0);
				c.serit(katki("isin"), a, b, kalinlik * 2.4F, renk(0x1AA870, 0.4F * s, true), 0, 1, 0);
			}
			case STIL_ZB_IP -> c.serit(katki("isin"), a, b, kalinlik * 2.5F, renk(0x5AFFB0, s, true), -t * 0.3F, uz / 3, 0);
			default -> super.bag(c, ef, a, b, o, t, s, uz);
		}
	}
}

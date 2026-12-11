package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.BoslukKahini.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.BoslukKahini;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Hiçlik Kâhini görselleri (STIL_BK_*; kimlikler 22300-22399, sabitler {@link BoslukKahini} sınıfında). Renk ailesi: koyu
 * mürdüm (Hiçlik), parlak eflatun / pembe-mor kenarlar, yer yer altın. Bağlam ve varsayılanlar: {@link StilCizici}.
 */
@StilSahibi(BoslukKahini.class)
public final class BoslukKahiniEfektleri extends StilCizici {
	private static final int HICLIK = 0x2A0838, EFLATUN = 0xC050FF, PEMBE = 0xFF60E0, ALTIN = 0xFFD070;

	@Override
	public void sutun(Ciz c, Efektler.Sutun ef, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_BK_GECIT -> {
				// Geçit: yerden yükselen dikey yarık; içi karanlık, kenarı eflatun, açılırken büyür
				float ac = Math.min(1, t / 5F);
				Vec3 p = ef.p;
				float h = ef.h * ac, r = ef.r * ac;
				for (int k = 0; k < 3; k++) {
					float a = k * (float) Math.PI / 3 + t * 0.05F;
					c.dikey(saydam("karanlik_kure"), p, r * 1.6F, h, a, 0, renk(0xFFFFFF, 0.9F * s, false));
				}
				c.silindir(katki("duvar"), p, r, h, 10, renk(EFLATUN, 0.7F * s, true), 2, -t * 0.12F);
				c.kure(katki("halka_kalin"), p.add(0, h * 0.5, 0), r * 2.2F, t * 0.2F, renk(PEMBE, 0.6F * s, true));
				c.yatay(katki("halka_kalin"), p.add(0, 0.03, 0), r * 1.8F, -t * 0.1F, renk(EFLATUN, 0.8F * s, true));
			}
			default -> super.sutun(c, ef, o, t, s);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		switch (ef.stil) {
			case STIL_BK_DALGA -> {
				// Geçitler arası Hiçlik dalgası: iki uçtan ortaya doğru akan koyu perde, eflatun çekirdek
				float s = solma(o, 0.1F, 0.4F);
				float gen = ef.genislik;
				c.serit(saydam("akis"), ef.a, ef.b, gen * 0.9F, renk(HICLIK, 0.85F * s, false), -t * 0.2F, uzunluk / 2, 0);
				c.serit(katki("akis"), ef.a, ef.b, gen * 0.7F, renk(EFLATUN, 0.75F * s, true), t * 0.25F, uzunluk / 2, 0);
				c.tup(katki("isin"), ef.a, ef.b, gen * 0.18F, 8, renk(PEMBE, 0.8F * s, true), -t * 0.3F, uzunluk / 3, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		switch (ef.stil) {
			case STIL_BK_CAGIRMA -> {
				// Haşere doğuşu: yerde yarık halkası + kara-mor fışkırma
				Vec3 p = ef.p;
				float b = ef.boyut;
				c.yatay(saydam("catlak"), p.add(0, 0.02, 0), b * 1.4F, 0, renk(0xFFFFFF, 0.9F * sonme, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.04, 0), b * buyu * 1.6F, t * 0.15F, renk(EFLATUN, sonme, true));
				c.kure(saydam("karanlik_kure"), p.add(0, 0.4, 0), b * buyu, t * 0.2F, renk(0xFFFFFF, 0.8F * sonme, false));
				c.kure(katki("parilti"), p.add(0, 0.5, 0), b * buyu * 1.3F, 0, renk(PEMBE, 0.6F * sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		switch (ef.stil) {
			case STIL_BK_ALAN -> {
				// Negatif enerji alanı: koyu taban, dönen eflatun halkalar, içe çekilen kıvılcımlar
				Vec3 p = ef.p;
				float r = ef.r;
				float s = solma(o, 0.05F, 0.1F);
				c.yatay(saydam("daire"), p.add(0, 0.02, 0), r, 0, renk(HICLIK, 0.8F * s, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.03, 0), r, t * 0.04F, renk(EFLATUN, 0.85F * s, true));
				c.yatay(katki("ruzgar"), p.add(0, 0.04, 0), r * 0.85F, -t * 0.08F, renk(PEMBE, 0.55F * s, true));
				c.yatay(katki("halka_ince"), p.add(0, 0.05, 0), r * 0.5F, t * 0.1F, renk(ALTIN, 0.4F * s, true));
				for (int k = 0; k < 8; k++) {
					double a = k * TAM / 8 + t * 0.03;
					float iceri = 1 - (t * 0.04F + k * 0.13F) % 1;
					Vec3 q = p.add(Math.cos(a) * r * iceri, 0.15 + (1 - iceri) * 0.8, Math.sin(a) * r * iceri);
					c.kure(katki("parilti"), q, 0.35F, 0, renk(EFLATUN, iceri * 0.8F * s, true));
				}
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_BK_LANET -> {
				// Lanetli Kehanet: başın üstünde açılıp kapanan göz halkası, gövdeyi saran kara duman
				Vec3 bas = taban.add(0, h + 0.35, 0);
				float nabiz = 0.8F + 0.2F * Mth.sin(t * 0.4F);
				c.kure(saydam("karanlik_kure"), bas, 0.45F * nabiz, t * 0.1F, renk(0xFFFFFF, 0.85F * s, false));
				c.kure(katki("halka_kalin"), bas, 0.7F * nabiz, -t * 0.15F, renk(PEMBE, 0.8F * s, true));
				c.silindir(katki("duvar"), taban, e.getBbWidth() * 0.75F + 0.15F, h * 0.9F, 10, renk(EFLATUN, 0.45F * s, true), 2, t * 0.08F);
			}
			case STIL_BK_GECIS -> {
				// Hiçlik Geçişi hazır: gövdeyi saran yavaş eflatun perde (birinci şahısta yalnız yerde halka)
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.05, 0), 0.9F, t * 0.04F, renk(EFLATUN, 0.6F * s, true));
					return;
				}
				c.silindir(katki("akis"), taban, e.getBbWidth() * 0.8F + 0.2F, h * 1.05F, 12, renk(EFLATUN, 0.35F * s, true), 2, -t * 0.03F);
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), 0.9F, t * 0.04F, renk(PEMBE, 0.55F * s, true));
			}
			case STIL_BK_HASERE -> {
				// Haşere parıltısı: sırtta eflatun ışık, ayak altında küçük koyu halka
				c.kure(katki("parilti"), taban.add(0, h * 0.6, 0), Math.max(0.5F, h) * 0.9F, 0, renk(EFLATUN, 0.55F * s, true));
				c.yatay(saydam("daire"), taban.add(0, 0.03, 0), e.getBbWidth() * 0.8F + 0.2F, 0, renk(HICLIK, 0.6F * s, false));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		switch (ef.stil) {
			case STIL_BK_KAVRAMA -> {
				// Ölümün Pençesi: Kâhin'den hedefe burgulu kara-mor ışın, içinde pembe akış
				float k = ef.kalinlik;
				c.serit(saydam("akis"), a, b, k * 2.6F, renk(HICLIK, 0.8F * s, false), -t * 0.15F, uz / 2, 0);
				c.tup(katki("isin"), a, b, k * 0.6F, 8, renk(EFLATUN, 0.85F * s, true), -t * 0.3F, uz / 2, 0);
				c.tup(katki("simsek"), a, b, k * 0.9F, 6, renk(PEMBE, 0.5F * s, true), t * 0.4F, uz / 3, 0);
				c.kure(katki("halka_kalin"), b, 1.2F + 0.15F * Mth.sin(t * 0.5F), t * 0.2F, renk(EFLATUN, 0.7F * s, true));
			}
			default -> super.bag(c, ef, a, b, o, t, s, uz);
		}
	}
}

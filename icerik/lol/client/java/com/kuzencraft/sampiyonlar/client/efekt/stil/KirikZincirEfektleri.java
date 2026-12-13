package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.KirikZincir.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.KirikZincir;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Sylas görselleri (STIL_KZ_*; kimlikler 25101-25199, sabitler {@link KirikZincir} sınıfında). Petrisit zincirler: koyu
 * demir halkalar, içlerinden akan buz mavisi büyü; patlamalar mavi-beyaz, çalınan güç mor-mavi. Bağlam: {@link StilCizici}.
 */
@StilSahibi(KirikZincir.class)
public final class KirikZincirEfektleri extends StilCizici {
	private static final int MAVI = 0x6FC8FF, MAVI_A = 0xCFEFFF, DEMIR = 0x2A3038, KOYU = 0x0B1420, MOR = 0x9A7CFF;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		if (ef.stil == STIL_KZ_KACIR) {
			// Kaçır zinciri: ucunda pençe gibi parıltı, ardında zincir izi
			float b = ef.boyut;
			ef.izCiz(c, p, MAVI, 0.35F * b, "zincir");
			c.kure(katki("parilti"), p, b * 1.6F, 0, renk(MAVI, 0.6F * gorunur, true));
			c.kure(katki("diken"), p, b * 1.0F, t * 0.4F, renk(MAVI_A, 0.9F * gorunur, true));
			c.kure(saydam("halka_kalin"), p, b * 0.8F, -t * 0.2F, renk(DEMIR, 0.9F * gorunur, false));
			return;
		}
		super.mermi(c, ef, p, t, gorunur);
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float b = ef.boyut;
		switch (ef.stil) {
			case STIL_KZ_Q_PATLAMA -> {
				// Kesişme patlaması: yerde açılan mavi halka, ortada beyaz parlama ve kopan zincir halkaları
				c.yatay(saydam("daire"), p.add(0, -0.55, 0), b * buyu, 0, renk(KOYU, 0.45F * sonme, false));
				c.yatay(katki("halka_kalin"), p.add(0, -0.52, 0), b * buyu, t * 0.05F, renk(MAVI, sonme, true));
				c.kure(katki("patlama"), p, b * (0.5F + 0.6F * buyu), 0.4F, renk(MAVI_A, 0.85F * sonme, true));
				c.kure(katki("simsek"), p, b * 0.9F * buyu, t * 0.2F, renk(MAVI, 0.8F * sonme, true));
			}
			case STIL_KZ_PASIF -> {
				// Petrisit Patlaması: hedefin çevresinde savrulan zincir halkası (yatay), ortada mavi kıvılcım
				c.yatay(katki("halka_ince"), p.add(0, -0.7, 0), b * buyu, t * 0.15F, renk(MAVI, 0.9F * sonme, true));
				c.yatay(saydam("halka_kalin"), p.add(0, -0.68, 0), b * buyu * 0.95F, -t * 0.1F, renk(DEMIR, 0.6F * sonme, false));
				c.kure(katki("parilti"), p, 1.1F + 0.4F * buyu, 0, renk(MAVI_A, 0.7F * sonme, true));
			}
			case STIL_KZ_W -> {
				// Kral Katili: çapraz iki zincir darbesi ve beyaz kıvılcım
				c.kure(katki("hilal"), p, b * buyu, 0.8F, renk(MAVI_A, sonme, true));
				c.kure(katki("hilal"), p, b * buyu * 0.9F, -2.3F, renk(MAVI, sonme, true));
				c.kure(katki("simsek"), p, b * buyu * 0.8F, t * 0.3F, renk(MAVI_A, 0.7F * sonme, true));
			}
			case STIL_KZ_HAVA -> {
				// Kaçır varışı / Gasp: yere çakılan zincir halkası, yükselen kıvılcım
				c.yatay(katki("catlak"), p.add(0, 0.02, 0), b * (0.6F + 0.4F * buyu), 0.3F, renk(MAVI, 0.8F * sonme, true));
				c.yatay(katki("halka_kalin"), p.add(0, 0.04, 0), b * buyu, t * 0.08F, renk(MAVI_A, sonme, true));
				c.kure(katki("parilti"), p.add(0, 0.6, 0), b * 0.8F * buyu, 0, renk(MAVI, 0.5F * sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		if (ef.stil == STIL_KZ_Q_NISAN) {
			// Kesişme noktası: içe dolan mavi uyarı halkası
			Vec3 p = ef.p;
			float r = ef.r, s = solma(o, 0.05F, 0.08F);
			c.yatay(saydam("daire"), p.add(0, 0.03, 0), r, 0, renk(KOYU, 0.3F * s, false));
			c.yatay(katki("halka_ince"), p.add(0, 0.05, 0), r, t * 0.1F, renk(MAVI, 0.8F * s, true));
			c.yatay(katki("daire"), p.add(0, 0.06, 0), r * o, 0, renk(MAVI_A, 0.25F * s, true));
			return;
		}
		super.yer(c, ef, o, t);
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		float s = 1 - o;
		switch (ef.stil) {
			case STIL_KZ_ZINCIR -> {
				// Kırbaç zinciri: koyu demir halkalar, ortasında akan buz mavisi
				c.serit(saydam("zincir"), ef.a, ef.b, ef.genislik * 1.6F, renk(DEMIR, 0.95F * s, false), t * 0.1F, uzunluk / 1.2F, 0);
				c.serit(katki("zincir"), ef.a, ef.b, ef.genislik * 1.3F, renk(MAVI, 0.8F * s, true), t * 0.1F, uzunluk / 1.2F, 0);
				c.serit(katki("isin"), ef.a, ef.b, ef.genislik * 0.4F, renk(MAVI_A, 0.7F * s, true), 0, 1, 0);
			}
			case STIL_KZ_IZ -> {
				// Atılma izi: soluk mavi akış
				c.serit(katki("akis"), ef.a, ef.b, ef.genislik, renk(MAVI, 0.45F * s, true), t * 0.2F, uzunluk / 2, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		if (ef.stil == STIL_KZ_GASP) {
			// Gasp / Kaçır zinciri: gergin demir zincir, üstünde mor-mavi büyü akışı
			float k = ef.kalinlik;
			c.serit(saydam("zincir"), a, b, k * 2.2F, renk(DEMIR, 0.95F * s, false), 0, uz / 1.2F, 0);
			c.tup(katki("akis"), a, b, k * 0.6F, 8, renk(MOR, 0.8F * s, true), t * 0.3F, uz / 2, 0);
			c.serit(katki("zincir"), a, b, k * 1.8F, renk(MAVI, 0.6F * s, true), 0, uz / 1.2F, 0);
			return;
		}
		super.bag(c, ef, a, b, o, t, s, uz);
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		boolean kendi = Ciz.kendiGozunden(e);
		switch (ef.stil) {
			case STIL_KZ_YUK -> {
				// Petrisit yükü: ayakta yük kadar dönen mavi halka, bileklerde kıvılcım (birinci şahısta yalnız yer)
				int yuk = Math.max(1, Math.round(ef.boyut));
				for (int i = 0; i < yuk; i++) {
					c.yatay(katki("halka_ince"), taban.add(0, 0.05 + 0.04 * i, 0), 0.55F + 0.15F * i, t * (0.12F + 0.05F * i),
							renk(MAVI, 0.7F * s, true));
				}
				if (!kendi) {
					float n = 0.8F + 0.2F * Mth.sin(t * 0.6F);
					c.kure(katki("simsek"), taban.add(0, h * 0.5, 0), 0.9F * n, t * 0.3F, renk(MAVI_A, 0.45F * s, true));
				}
			}
			case STIL_KZ_CALINTI -> {
				// Çalınan ulti: ayakta mor halka, başın üstünde dönen kırık zincir halkası
				c.yatay(katki("halka_kalin"), taban.add(0, 0.05, 0), 0.9F, -t * 0.08F, renk(MOR, 0.75F * s, true));
				if (!kendi) {
					Vec3 tepe = taban.add(0, h + 0.5 + 0.05 * Mth.sin(t * 0.15F), 0);
					c.kure(katki("halka_kalin"), tepe, 0.5F, t * 0.1F, renk(MOR, 0.9F * s, true));
					c.kure(katki("zincir"), tepe, 0.45F, -t * 0.05F, renk(MAVI_A, 0.8F * s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

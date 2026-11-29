package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.FirtinaAyisi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.FirtinaAyisi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Fırtına Ayısı görselleri (STIL_FA_*; kimlikler 6100-6199,
 * sabitler {@link FirtinaAyisi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(FirtinaAyisi.class)
public final class FirtinaAyisiEfektleri extends StilCizici {
	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		int stil = ef.stil;
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_FA_PENCE -> {
				c.kure(katki("kilic"), p, boyut * buyu * 1.4F, 0.9F, renk(0xC0E4FF, sonme, true));
				c.kure(katki("kilic"), p, boyut * buyu * 1.2F, -0.6F, renk(0x8A70FF, sonme * 0.9F, true));
				c.kure(katki("simsek"), p, boyut * buyu * 1.5F, t * 0.5F, renk(0x60B0FF, sonme * 0.7F, true));
			}
			case STIL_FA_YILDIRIM, STIL_FA_INIS -> {
				// Gökten düşen yıldırım + yerde mavi şok halkası (boyut = yarıçap)
				boolean inis = stil == STIL_FA_INIS;
				Vec3 yer = p.add(0, 0.06, 0);
				c.yatay(katki("halka_kalin"), yer, boyut * buyu, t * 0.05F, renk(0x60B0FF, sonme, true));
				c.yatay(katki("catlak"), yer.add(0, 0.01, 0), boyut * 0.8F, 0.3F, renk(0xC0E0FF, sonme * 0.8F, true));
				if (o < 0.5F) c.tup(katki("isin"), p.add(0, inis ? 6 : 14, 0), p, (inis ? 0.35F : 0.6F) * (1 - 2 * o), 6, renk(0xE0F0FF, 1 - 2 * o, true), -t * 0.6F, 4, 0);
				c.silindir(katki("duvar"), yer, boyut * buyu, (inis ? 2.2F : 1.2F) * (1 - o), 24, renk(0x4A90FF, sonme * 0.5F, true), 6, -t * 0.06F);
				c.kure(katki("simsek"), p.add(0, 1, 0), Math.min(3.5F, boyut * 0.5F) * buyu, t * 0.5F, renk(0x90C8FF, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_FA_UYARI -> {
				// Gök Yaran uyarısı: içten dolan koyu daire, mavi fırtına halkası
				float s = solma(o, 0.05F, 0.05F);
				c.yatay(saydam("daire"), p, r * o, 0, renk(0x0A1A40, 0.5F * s, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.01, 0), r, t * 0.06F, renk(0x60B0FF, (0.4F + 0.6F * o) * s, true));
				c.yatay(katki("simsek"), p.add(0, 0.02, 0), r * 0.8F, -t * 0.05F, renk(0xC0E0FF, 0.5F * s, true));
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
			case STIL_FA_SIMSEK -> {
				// Zincir yıldırım: zikzak mavi-beyaz şimşek
				float s = 1 - o;
				Vec3 e = b.subtract(a);
				Vec3 yan = new Vec3(-e.z, 0, e.x);
				yan = yan.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : yan.normalize();
				Vec3 onceki = a;
				for (int k = 1; k <= 4; k++) {
					Vec3 n = k == 4 ? b : a.add(e.scale(k / 4.0)).add(yan.scale(Mth.sin(t * 2.1F + k * 2.3F) * 0.35)).add(0, Mth.cos(t * 1.7F + k) * 0.25, 0);
					c.serit(katki("isin"), onceki, n, genislik, renk(0xE0F0FF, s, true), 0, 1, 0);
					c.serit(katki("isin"), onceki, n, genislik * 2.5F, renk(0x4A90FF, 0.5F * s, true), 0, 1, 0);
					onceki = n;
				}
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_FA_YARA -> {
				// Yaralı: gövdede mavi pençe izi, ayakta halka
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), e.getBbWidth() * 0.7F + 0.25F, -t * 0.05F, renk(0x6A90FF, 0.6F * s, true));
				if (!Ciz.kendiGozunden(e)) c.kure(katki("kilic"), taban.add(0, h * 0.6, 0), 0.75F, 0.7F, renk(0x90B8FF, 0.7F * s, true));
			}
			case STIL_FA_DONUSUM -> {
				// Fırtına Getiren dönüşümü: gövdede çakan yıldırım (birinci şahısta ayak halkası)
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), e.getBbWidth() * 0.8F + 0.4F, t * 0.1F, renk(0x60B0FF, 0.6F * s, true));
				if (Ciz.kendiGozunden(e)) return;
				c.kure(katki("simsek"), taban.add(0, h * 0.6, 0), h * 0.7F, t * 0.6F, renk(0x90C8FF, s * (0.4F + 0.4F * Mth.sin(t * 0.7F)), true));
			}
			case STIL_FA_HUCUM -> {
				// Gök Gürültüsü Darbesi koşusu: ayakta dönen şimşek
				c.yatay(katki("simsek"), taban.add(0, 0.08, 0), e.getBbWidth() * 0.8F + 0.5F, t * 0.3F, renk(0x80C0FF, 0.8F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), e.getBbWidth() * 0.8F + 0.4F, -t * 0.1F, renk(0xE0F0FF, 0.6F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

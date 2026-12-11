package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.DemirYumruk.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;

import com.kuzencraft.sampiyonlar.champion.champions.DemirYumruk;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Demir Yumruk görselleri (STIL_DY_*; kimlikler 22201-22299, sabitler {@link DemirYumruk} sınıfında). Pembe-macenta enerji,
 * camgöbeği kalkan, turuncu darbe kıvılcımı. Yöntemlerin bağlamı: {@link StilCizici}.
 */
@StilSahibi(DemirYumruk.class)
public final class DemirYumrukEfektleri extends StilCizici {
	private static final int PEMBE = 0xFF4FA0, PEMBE_A = 0xFFB8DC, CAM = 0x40D8FF, TURUNCU = 0xFF9A30;

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_DY_DARBE -> {
				// Yumruk isabeti: beyaz yıldız + pembe şok halkası + turuncu kıvılcım
				c.kure(katki("yildiz"), p, boyut * buyu, t * 0.4F, renk(0xFFFFFF, sonme, true));
				c.kure(katki("halka_kalin"), p, boyut * buyu * 1.4F, t * 0.1F, renk(PEMBE, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.6F, 0, renk(TURUNCU, sonme * 0.6F, true));
			}
			case STIL_DY_W_EZIK -> {
				// Ezici Darbeler 3. yük: hedefte turuncu çatlak + pembe patlama
				c.kure(katki("patlama"), p, boyut * buyu, t * 0.2F, renk(PEMBE, sonme, true));
				c.kure(katki("catlak"), p, boyut * buyu * 1.2F, 0.3F, renk(TURUNCU, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.5F, 0, renk(PEMBE_A, sonme * 0.6F, true));
			}
			case STIL_DY_R_YUMRUK -> {
				// Son Uyarı'nın yere çakan yumruğu: yerde geniş şok halkası + çatlak, havada pembe patlama
				c.yatay(katki("halka_kalin"), p.add(0, -0.12, 0), boyut * buyu, t * 0.05F, renk(PEMBE, sonme, true));
				c.yatay(katki("catlak"), p.add(0, -0.14, 0), boyut * 0.9F, 0.4F, renk(TURUNCU, sonme * 0.9F, true));
				c.kure(katki("patlama"), p.add(0, 1.2, 0), boyut * buyu * 0.8F, t * 0.15F, renk(PEMBE_A, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		Vec3 a = ef.a;
		Vec3 b = ef.b;
		float genislik = ef.genislik;
		float s = 1 - o;
		switch (ef.stil) {
			case STIL_DY_Q_IZ -> {
				// Duvar Delen hız izi: geniş pembe şerit + ince beyaz çekirdek
				c.serit(katki("isin"), a, b, genislik * 1.5F, renk(PEMBE, 0.65F * s, true), 0, 1, 0);
				c.serit(katki("ruzgar"), a, b, genislik * 1.1F, renk(PEMBE_A, 0.5F * s, true), t * 0.1F, 1, 0);
				c.serit(katki("isin"), a, b, genislik * 0.4F, renk(0xFFFFFF, s, true), 0, 1, 0);
			}
			case STIL_DY_E_KONI -> {
				// Yılmaz Güç patlaması: hedeften arkaya açılan pembe koni (yelpaze üç şerit)
				Vec3 yon = b.subtract(a);
				Vec3 yan = new Vec3(-yon.z, 0, yon.x);
				yan = yan.lengthSqr() < 1.0E-6 ? Vec3.ZERO : yan.normalize().scale(genislik);   // genislik = koninin uçtaki yarı eni
				for (int k = -1; k <= 1; k++) {
					Vec3 uc = b.add(yan.scale(k));
					c.serit(katki("isin"), a, uc, k == 0 ? 1.4F : 1.0F, renk(k == 0 ? PEMBE_A : PEMBE, 0.95F * s, true), 0, 1, 0);
				}
				c.kure(katki("hilal"), b, Math.min(3, genislik) * (0.6F + 0.4F * o), t * 0.3F, renk(PEMBE, s, true));
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_DY_Q_SARJ -> {
				// Q yüklenirken: ayak altında dolan pembe halka, gövdede buhar gibi titreşen enerji
				float dol = Math.min(1, o * 3.2F);
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 0.6F + 0.8F * dol, t * 0.12F, renk(PEMBE, 0.85F * s, true));
				c.yatay(katki("ruzgar"), taban.add(0, 0.1, 0), 1.0F + 0.5F * dol, -t * 0.2F, renk(PEMBE_A, 0.6F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					c.kure(katki("parilti"), taban.add(0, h * 0.55, 0), 0.8F + 0.4F * dol + 0.08F * Mth.sin(t * 0.9F), 0, renk(PEMBE, 0.45F * s, true));
				}
			}
			case STIL_DY_E_HAZIR -> {
				// Güçlenmiş sonraki vuruş: yumruklar çevresinde pembe ışıltı
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), 0.9F, t * 0.1F, renk(PEMBE_A, 0.8F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					c.kure(katki("parilti"), taban.add(0, h * 0.5, 0), 1.1F + 0.1F * Mth.sin(t * 0.6F), 0, renk(PEMBE, 0.5F * s, true));
				}
			}
			case STIL_DY_KALKAN -> {
				// Patlama Kalkanı: camgöbeği yarı saydam kabuk
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 0.95F, t * 0.08F, renk(CAM, 0.8F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					c.silindir(katki("duvar"), taban, 0.75F, h * 1.02F, 14, renk(CAM, 0.3F * s, true), 3, -t * 0.05F);
				}
			}
			case STIL_DY_R_HUCUM -> {
				// Son Uyarı hücumu: arkada pembe rüzgâr, gövdede parıltı
				c.yatay(katki("ruzgar"), taban.add(0, 0.1, 0), 1.3F, t * 0.3F, renk(PEMBE, 0.8F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					c.kure(katki("parilti"), taban.add(0, h * 0.5, 0), 1.5F, 0, renk(PEMBE_A, 0.5F * s, true));
				}
			}
			case STIL_DY_R_ISARET -> {
				// Hedef kilidi: başın üstünde dönen pembe artı-halka, ayakta halka
				if (Ciz.kendiGozunden(e)) return;
				Vec3 m = taban.add(0, h + 0.6, 0);
				c.kure(katki("halka_kalin"), m, 0.7F + 0.1F * Mth.sin(t * 0.5F), t * 0.15F, renk(PEMBE, s, true));
				c.kure(katki("yildiz"), m, 0.5F, -t * 0.2F, renk(PEMBE_A, 0.8F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), e.getBbWidth() + 0.5F, -t * 0.1F, renk(PEMBE, s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.RingPatronu.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.RingPatronu;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Ring Patronu görselleri (STIL_RP_*; kimlikler 22100-22199, sabitler {@link RingPatronu} sınıfında). Renk dili özgün:
 * inat altın sarısı, darbe turuncu-kızıl, toz kum rengi. Yöntemlerin bağlamı: {@link StilCizici}.
 */
@StilSahibi(RingPatronu.class)
public final class RingPatronuEfektleri extends StilCizici {
	private static final int ALTIN = 0xFFC440, TURUNCU = 0xFF7A28, KIZIL = 0xE03020, TOZ = 0xB09070;

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_RP_SAG_YUMRUK -> {
				// Yumruğun çarptığı yerde turuncu şok halkası, ortada beyaz-altın parlama
				c.kure(katki("halka_kalin"), p, boyut * (0.5F + buyu), t * 0.2F, renk(TURUNCU, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 0.9F, 0, renk(ALTIN, sonme, true));
				c.kure(katki("yildiz"), p, boyut * 0.6F * (1 - o * 0.5F), o * 1.5F, renk(0xFFF4D0, sonme, true));
			}
			case STIL_RP_E_CARPMA -> {
				// Kafa kafaya çarpma: dönen yıldızlar, iki yatay şok halkası
				for (int k = 0; k < 4; k++) {
					double a = k * TAM / 4 + t * 0.25;
					Vec3 q = p.add(Math.cos(a) * boyut * 0.45, 0.6 + 0.1 * Math.sin(t * 0.4 + k), Math.sin(a) * boyut * 0.45);
					c.kure(katki("yildiz"), q, 0.55F, t * 0.3F + k, renk(ALTIN, sonme, true));
				}
				c.kure(katki("patlama"), p, boyut * buyu * 0.8F, o, renk(TURUNCU, sonme * 0.8F, true));
				c.yatay(katki("halka_kalin"), p.add(0, -1.1, 0), boyut * (0.4F + o), t * 0.1F, renk(KIZIL, sonme, true));
			}
			case STIL_RP_R_INIS -> {
				// Yere çarpma: yayılan çatlak, genişleyen toz dalgası ve kızıl şok halkası
				Vec3 yer = p.add(0, 0.02, 0);
				c.yatay(katki("catlak"), yer, boyut * 0.55F, 0.3F, renk(TURUNCU, sonme, true));
				c.yatay(saydam("daire"), yer, boyut * 0.6F, 0, renk(0x2A1A10, 0.5F * sonme, false));
				c.yatay(katki("halka_kalin"), yer.add(0, 0.05, 0), boyut * (0.3F + 0.8F * o), t * 0.05F, renk(KIZIL, sonme, true));
				for (int k = 0; k < 10; k++) {
					double a = k * TAM / 10;
					double r = boyut * (0.25 + 0.75 * o);
					Vec3 q = yer.add(Math.cos(a) * r, 0.4 + 0.5 * o, Math.sin(a) * r);
					c.kure(saydam("daire"), q, 1.4F + o, k, renk(TOZ, 0.45F * sonme, false));
				}
				c.kure(katki("parilti"), p.add(0, 0.8, 0), 3F * (1 - o), 0, renk(ALTIN, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		switch (ef.stil) {
			case STIL_RP_W_DARBE -> {
				// Dev hayalet yumruk yamuk boyunca ileri fırlar; arkasında altın iz, sonda yere çarpan dalga
				Vec3 a = ef.a, b = ef.b;
				float ilerleme = Math.min(1, o * 1.8F);
				Vec3 q = a.add(b.subtract(a).scale(ilerleme));
				float s = 1 - Math.max(0, o - 0.55F) / 0.45F;
				// yumruk yamuğun yarı genişliği kadar (iz göze girmesin diye 1,5 blok önden başlar; kamera tünel görmesin)
				float gen = ef.genislik * (0.2F + 0.25F * ilerleme);
				Vec3 izBas = a.add(b.subtract(a).normalize().scale(1.5));
				if (q.distanceTo(a) > 1.6) c.tup(katki("akis"), izBas, q, gen * 0.18F, 8, renk(ALTIN, 0.5F * s, true), -t * 0.5F, uzunluk / 3, 0);
				c.kure(katki("parilti"), q, gen * 0.6F, 0, renk(TURUNCU, 0.8F * s, true));
				c.kure(katki("halka_kalin"), q, gen * 0.45F, t * 0.15F, renk(ALTIN, s, true));
				c.kure(katki("yildiz"), q, gen * 0.3F, -t * 0.2F, renk(0xFFF4D0, s, true));
				// orta çizgi (gerçek hasar) yerde parlak şerit
				c.serit(katki("isin"), a.add(0, -1.05, 0), q.add(0, -1.05, 0), 0.5F, renk(0xFFFFFF, 0.6F * s, true), 0, 1, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		double yaw = Math.toRadians(e instanceof LivingEntity le ? le.yBodyRot : e.getYRot());
		// model -Z'ye bakar; dünyada ileri = (-sin, cos), sağ = (-cos, -sin)
		Vec3 ileri = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
		Vec3 sag = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		switch (ef.stil) {
			case STIL_RP_Q_HAZIR -> {
				// İki yumrukta nabız gibi atan kor
				float nabiz = 0.8F + 0.2F * Mth.sin(t * 0.6F);
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), 0.9F, t * 0.1F, renk(TURUNCU, 0.7F * s, true));
					return;
				}
				for (int k = -1; k <= 1; k += 2) {
					Vec3 el = taban.add(sag.scale(0.38 * k)).add(ileri.scale(0.3)).add(0, h * 0.48, 0);
					c.kure(katki("parilti"), el, 0.55F * nabiz, 0, renk(TURUNCU, s, true));
					c.kure(katki("yildiz"), el, 0.35F, t * 0.25F * k, renk(ALTIN, 0.8F * s, true));
				}
			}
			case STIL_RP_W_HAZIRLIK -> {
				// Yerde yamuk uyarısı (300'den 620'ye genişler), göğüste toplanan altın inat
				for (int i = 1; i <= 9; i++) {
					float f = i / 9F;
					float yari = boyut * (0.21F + 0.22F * f);
					Vec3 q = taban.add(ileri.scale(boyut * f)).add(0, 0.04, 0);
					c.yatay(saydam("daire"), q, yari, 0, renk(0x4A2A08, 0.18F * s, false));
					c.yatay(katki("halka_ince"), q, yari, 0, renk(ALTIN, (0.15F + 0.35F * o) * s, true));
				}
				if (!Ciz.kendiGozunden(e)) {
					Vec3 gogus = taban.add(ileri.scale(0.35)).add(0, h * 0.62, 0);
					c.kure(katki("parilti"), gogus, 0.5F + 1.1F * o, 0, renk(ALTIN, s, true));
					c.kure(katki("halka_ince"), gogus, 1.6F - o, t * 0.3F, renk(0xFFF4D0, s, true));
				}
			}
			case STIL_RP_R_TASIMA -> {
				// Kavranan hedefin çevresinde dönen hız çizgileri
				for (int k = 0; k < 3; k++) {
					double a = k * TAM / 3 + t * 0.5;
					Vec3 q = taban.add(Math.cos(a) * 0.8, h * 0.5 + 0.2 * Math.sin(t * 0.3 + k), Math.sin(a) * 0.8);
					c.kure(katki("ruzgar"), q, 0.9F, (float) a, renk(ALTIN, 0.7F * s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		switch (ef.stil) {
			case STIL_RP_E_CEKIS -> {
				// Yakalayan kol: turuncu akış şeridi, uçta altın el
				c.serit(katki("akis"), a, b, ef.kalinlik * 1.6F, renk(TURUNCU, s, true), -t * 0.3F, uz / 1.2F, 0);
				c.kure(katki("parilti"), b, 0.9F, 0, renk(ALTIN, s, true));
			}
			default -> super.bag(c, ef, a, b, o, t, s, uz);
		}
	}
}

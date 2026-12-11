package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.DikenBahcivan.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.DikenBahcivan;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Diken Bahçıvan görselleri (STIL_DB_*; kimlikler 19100-19199, sabitler {@link DikenBahcivan} sınıfında). Renk dili: koyu
 * yaprak yeşili, sarmaşık zeytini, dikenlerde mor-pembe çiçek. Dikenler yere dik ince {@code dikey} yüzler, sarmaşık yerde
 * {@code serit}. Yöntemlerin bağlamı: {@link StilCizici}.
 */
@StilSahibi(DikenBahcivan.class)
public final class DikenBahcivanEfektleri extends StilCizici {
	private static final int YESIL = 0x3E9A3A, ACIK = 0x8FD86A, ZEYTIN = 0x5B6E22, PEMBE = 0xE04A9A, KOYU = 0x1E3A18;

	/** Yerden fırlayan diken (taban, boy, yön açısı). */
	private static void diken(Ciz c, Vec3 taban, float boy, float aci, float alfa) {
		c.dikey(saydam("diken"), taban, boy * 0.35F, boy, aci, 0, renk(YESIL, alfa, false));
		c.dikey(saydam("diken"), taban, boy * 0.35F, boy, aci + (float) Math.PI / 2, 0, renk(ZEYTIN, alfa, false));
	}

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		switch (ef.stil) {
			case STIL_DB_SARMASIK -> {
				// Yerde ilerleyen sarmaşık: kalın yeşil şerit iz + uçta kıvrılan dikenler
				ef.izCiz(c, p, YESIL, 0.6F, "serit");
				for (int k = 0; k < 3; k++) {
					double a = k * TAM / 3 + t * 0.3;
					diken(c, p.add(Math.cos(a) * 0.35, -0.3, Math.sin(a) * 0.35), 0.7F, (float) a, gorunur);
				}
				c.kure(katki("parilti"), p, 0.8F, 0, renk(ACIK, 0.35F * gorunur, true));
			}
			case STIL_DB_TUKURUK -> {
				ef.izCiz(c, p, ACIK, 0.12F, "isin");
				c.kure(saydam("diken"), p, ef.boyut, t * 0.5F, renk(YESIL, gorunur, false));
				c.kure(katki("parilti"), p, ef.boyut * 1.4F, 0, renk(ACIK, 0.4F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		Vec3 a = ef.a, b = ef.b;
		float g = ef.genislik;
		switch (ef.stil) {
			case STIL_DB_UYARI -> {
				float s = 0.4F + 0.6F * o;
				c.serit(katki("serit"), a, b, g, renk(ACIK, 0.45F * s, true), t * 0.02F, uzunluk / 3, 0);
			}
			case STIL_DB_DIKEN -> {
				// Dikenler fırlar, sonra yere çekilir
				float s = 1 - o;
				float boy = 1.4F * Mth.sin((float) Math.PI * Math.min(1, o * 1.6F + 0.15F));
				int n = Math.max(4, (int) (uzunluk * 2.5F));
				for (int k = 0; k <= n; k++) {
					Vec3 q = a.lerp(b, k / (double) n).add(((k * 37) % 7 - 3) * g * 0.06, 0, ((k * 53) % 7 - 3) * g * 0.06);
					diken(c, q, boy * (0.7F + 0.3F * ((k * 13) % 5) / 4F), k * 1.3F, s);
				}
				c.serit(katki("serit"), a, b, g, renk(YESIL, 0.4F * s, true), 0, uzunluk / 3, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_DB_FIRLATMA -> {
				// Havaya kaldırma: alanın her yerinden fışkıran uzun sarmaşıklar
				for (int k = 0; k < 14; k++) {
					double a = k * TAM / 14 + k * 0.7;
					double r = boyut * (0.25 + 0.7 * ((k * 31) % 10) / 10.0);
					diken(c, p.add(Math.cos(a) * r, -0.3, Math.sin(a) * r), 2.6F * buyu, (float) a, sonme);
				}
				c.yatay(katki("halka_kalin"), p, boyut * buyu, t * 0.05F, renk(YESIL, 0.7F * sonme, true));
			}
			case STIL_DB_KIRBAC -> {
				c.kure(katki("hilal"), p, boyut * buyu, t * 0.4F, renk(ACIK, sonme, true));
				c.kure(katki("parilti"), p, boyut * 0.8F, 0, renk(YESIL, 0.5F * sonme, true));
			}
			case STIL_DB_FILIZ -> {
				c.kure(saydam("daire"), p, boyut * buyu, 0, renk(0x5A3A1E, 0.7F * sonme, false));
				for (int k = 0; k < 5; k++) {
					double a = k * TAM / 5 + o * 2;
					Vec3 u = p.add(Math.cos(a) * boyut * buyu * 0.6, 0.3 * buyu, Math.sin(a) * boyut * buyu * 0.6);
					c.kure(saydam("kalp"), u, 0.25F, (float) a, renk(ACIK, sonme, false));
				}
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_DB_TOHUM -> {
				// Tohum: toprak lekesi, küçük filiz ve yanıp sönen pembe tomurcuk
				float s = solma(o, 0.03F, 0.03F);
				c.yatay(saydam("daire"), p, r, 0, renk(0x4A3018, 0.75F * s, false));
				c.dikey(saydam("kalp"), p, r * 0.6F, r * 0.9F, t * 0.02F, 0, renk(ACIK, s, false));
				c.kure(katki("parilti"), p.add(0, r * 0.9, 0), r * 0.5F, 0, renk(PEMBE, (0.4F + 0.3F * Mth.sin(t * 0.15F)) * s, true));
			}
			case STIL_DB_CALILIK -> {
				// Boğan Çalılık: içten dışa büyüyen dikenli çalı halkası
				float s = solma(o, 0.1F, 0.15F);
				float b = Math.min(1, o * 4);
				c.yatay(saydam("daire"), p, r * b, 0, renk(KOYU, 0.55F * s, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.02, 0), r * b, t * 0.03F, renk(YESIL, 0.8F * s, true));
				int n = 18;
				for (int k = 0; k < n; k++) {
					double a = k * TAM / n;
					diken(c, p.add(Math.cos(a) * r * b * 0.92, 0, Math.sin(a) * r * b * 0.92), 1.1F * b, (float) a, s);
				}
				for (int k = 0; k < 8; k++) {
					double a = k * 2.4;
					double rr = r * b * (0.2 + 0.6 * (k % 4) / 4.0);
					c.kure(katki("parilti"), p.add(Math.cos(a) * rr, 0.25, Math.sin(a) * rr), 0.35F, 0, renk(PEMBE, 0.5F * s, true));
				}
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_DB_KOK -> {
				// Kök: ayaklara dolanan sarmaşık
				if (Ciz.kendiGozunden(e)) return;
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 + t * 0.05;
					diken(c, taban.add(Math.cos(a) * 0.45, 0, Math.sin(a) * 0.45), 0.9F, (float) a, s);
				}
				c.yatay(katki("halka_kalin"), taban.add(0, 0.05, 0), 0.6F, t * 0.05F, renk(YESIL, 0.7F * s, true));
			}
			case STIL_DB_OFKE -> {
				for (int k = 0; k < 4; k++) {
					double a = k * TAM / 4 + t * 0.12;
					c.kure(katki("parilti"), taban.add(Math.cos(a) * 0.5, h * 0.6, Math.sin(a) * 0.5), 0.3F, 0, renk(0xFF4040, 0.6F * s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

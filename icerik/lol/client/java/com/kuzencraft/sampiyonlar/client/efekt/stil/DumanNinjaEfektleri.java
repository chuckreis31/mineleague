package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.DumanNinja.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;

import com.kuzencraft.sampiyonlar.champion.champions.DumanNinja;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Duman Ninja görselleri (STIL_DN_*; kimlikler 23201-23299, sabitler {@link DumanNinja} sınıfında). Gece moru duman, yeşim
 * yeşili ışıltı, parlak çelik. Yöntemlerin bağlamı: {@link StilCizici}.
 */
@StilSahibi(DumanNinja.class)
public final class DumanNinjaEfektleri extends StilCizici {
	private static final int MOR = 0x6A3AB0, MOR_K = 0x1C0E2C, YESIL = 0x40E09A, YESIL_A = 0xB0FFD8, CELIK = 0xE8F0FF;
	/** Alacakaranlık Perdesi'nin büyümesi (sunucu: lol W yaricap 350 → mcYaricapSon 587,5, buyume 5 sn). Yalnız görsel. */
	private static final float DUMAN_BAS = 350F / 587.5F, DUMAN_BUYUME = 100;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		if (ef.stil == STIL_DN_SURIKEN) {
			// Dönen dört kollu shuriken + yeşil iz
			ef.izCiz(c, p, YESIL, 0.25F * boyut, "isin");
			c.kure(katki("parilti"), p, boyut * 1.3F, 0, renk(YESIL, 0.5F * gorunur, true));
			c.kure(saydam("yildiz"), p, boyut * 1.2F, t * 1.8F, renk(0x14101A, gorunur, false));
			c.kure(katki("yildiz"), p, boyut * 0.9F, t * 1.8F, renk(CELIK, gorunur, true));
			return;
		}
		super.mermi(c, ef, p, t, gorunur);
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_DN_DARBE -> {
				// Kama/kunai isabeti: yeşil kıvılcım + beyaz yıldız + hilal kesik
				c.kure(katki("yildiz"), p, boyut * buyu * 0.7F, t * 0.4F, renk(CELIK, sonme, true));
				c.kure(katki("hilal"), p, boyut * buyu * 1.2F, 0.6F, renk(YESIL, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.4F, 0, renk(YESIL, sonme * 0.5F, true));
			}
			case STIL_DN_INFAZ -> {
				// Kusursuz İnfaz: büyük çapraz iki kesik + mor patlama
				c.kure(saydam("parilti"), p, boyut * buyu * 1.4F, 0, renk(MOR_K, 0.8F * sonme, false));
				c.kure(katki("hilal"), p, boyut * buyu * 1.6F, 0.8F, renk(YESIL_A, sonme, true));
				c.kure(katki("hilal"), p, boyut * buyu * 1.6F, 0.8F + (float) Math.PI / 2, renk(MOR, sonme, true));
				c.kure(katki("yildiz"), p, boyut * buyu * 0.8F, t * 0.3F, renk(CELIK, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float s = Math.min(1, (1 - o) * 6) * Math.min(1, t / 3);   // yumuşak aç-kapa
		switch (ef.stil) {
			case STIL_DN_DUMAN -> {
				// Büyüyen duman bulutu: yerde koyu disk + kenar halkası; içinde yavaşça dönen mor puflar, yer yer yeşil kıvılcım
				float r = ef.r * (DUMAN_BAS + (1 - DUMAN_BAS) * Math.min(1, t / DUMAN_BUYUME));
				c.yatay(saydam("daire"), p, r, 0, renk(MOR_K, 0.55F * s, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.03, 0), r, t * 0.01F, renk(MOR, 0.6F * s, true));
				int n = 22;
				for (int i = 0; i < n; i++) {
					float a = i * 2.39996F + t * 0.006F * (i % 2 == 0 ? 1 : -1);         // altın açı: düzgün dağılım
					float u = Mth.sqrt((i + 0.5F) / n) * r * 0.92F;
					float y = 0.4F + (i * 37 % 7) * 0.28F + 0.15F * Mth.sin(t * 0.05F + i);
					Vec3 m = p.add(Mth.cos(a) * u, y, Mth.sin(a) * u);
					float b = 1.6F + (i * 13 % 5) * 0.25F;
					c.kure(saydam("parilti"), m, b, 0, renk(MOR_K, 0.55F * s, false));
					c.kure(katki("parilti"), m, b * 0.7F, 0, renk(MOR, 0.22F * s, true));
				}
				for (int i = 0; i < 6; i++) {
					float a = i * 1.047F + t * 0.02F;
					Vec3 m = p.add(Mth.cos(a) * r * 0.6F, 0.6F + 0.5F * Mth.sin(t * 0.1F + i * 2), Mth.sin(a) * r * 0.6F);
					c.kure(katki("yildiz"), m, 0.25F, t * 0.2F, renk(YESIL_A, 0.8F * s, true));
				}
			}
			case STIL_DN_HALKA -> {
				// Suikastçının Damgası halkası (yalnız Akali görür): ince yeşil halka + yavaş dönen dış çizgi
				c.yatay(katki("halka_ince"), p.add(0, 0.05, 0), ef.r, t * 0.02F, renk(YESIL, 0.9F * s, true));
				c.yatay(katki("halka_ince"), p.add(0, 0.06, 0), ef.r * 0.97F, -t * 0.03F, renk(YESIL_A, 0.45F * s, true));
			}
			case STIL_DN_ISARET_YER -> {
				// İşaretli duman noktası: yeşil halka + ortada dönen shuriken
				c.yatay(katki("halka_kalin"), p.add(0, 0.05, 0), ef.r, t * 0.1F, renk(YESIL, 0.9F * s, true));
				c.kure(katki("yildiz"), p.add(0, 1.0, 0), 0.6F, t * 0.3F, renk(YESIL_A, s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		Vec3 a = ef.a;
		Vec3 b = ef.b;
		float s = 1 - o;
		switch (ef.stil) {
			case STIL_DN_Q_YELPAZE -> {
				// Beş kunai: koninin içine yelpaze gibi beş şerit (genislik = uçtaki yarı en)
				Vec3 yon = b.subtract(a);
				Vec3 yan = new Vec3(-yon.z, 0, yon.x);
				yan = yan.lengthSqr() < 1.0E-6 ? Vec3.ZERO : yan.normalize().scale(ef.genislik);
				float ilerle = Math.min(1, o * 3.5F);
				for (int k = -2; k <= 2; k++) {
					Vec3 uc = b.add(yan.scale(k / 2.0));
					Vec3 son = a.lerp(uc, ilerle);
					c.serit(katki("isin"), a, son, 0.45F, renk(k == 0 ? YESIL_A : YESIL, 0.8F * s, true), 0, 1, 0);
					c.kure(katki("yildiz"), son, 0.35F, t * 0.5F, renk(CELIK, s, true));
				}
			}
			case STIL_DN_ATILIS -> {
				// Atılma izi: geniş mor şerit + ince yeşil çekirdek
				c.serit(saydam("akis"), a, b, ef.genislik * 2.2F, renk(MOR_K, 0.6F * s, false), t * 0.05F, 1, 0);
				c.serit(katki("isin"), a, b, ef.genislik * 1.2F, renk(MOR, 0.7F * s, true), 0, 1, 0);
				c.serit(katki("isin"), a, b, ef.genislik * 0.35F, renk(YESIL_A, s, true), 0, 1, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_DN_KAMA -> {
				// Güçlü kama: ayakta yeşil halka, elde ışıltı (rakip de görür)
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), 0.9F, t * 0.12F, renk(YESIL, 0.9F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					c.kure(katki("parilti"), taban.add(0, h * 0.5, 0), 1.0F + 0.1F * Mth.sin(t * 0.7F), 0, renk(YESIL, 0.45F * s, true));
				}
			}
			case STIL_DN_ISARET -> {
				// Çevik Silah işareti: başın üstünde dönen yeşil shuriken, ayakta halka
				if (Ciz.kendiGozunden(e)) return;
				Vec3 m = taban.add(0, h + 0.55, 0);
				c.kure(katki("yildiz"), m, 0.55F, t * 0.35F, renk(YESIL_A, s, true));
				c.kure(katki("parilti"), m, 0.8F, 0, renk(YESIL, 0.5F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), e.getBbWidth() + 0.4F, -t * 0.1F, renk(YESIL, 0.8F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

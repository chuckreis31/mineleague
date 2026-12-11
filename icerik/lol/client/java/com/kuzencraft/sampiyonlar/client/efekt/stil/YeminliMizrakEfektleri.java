package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.YeminliMizrak.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.YeminliMizrak;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Yeminli Mızrak görselleri (STIL_YM_*; kimlikler 18300-18399, sabitler {@link YeminliMizrak} sınıfında). Renk dili hayalet
 * yeşili ve koyu çelik; mızrak uçuş yönüne yatık ince şerit, saplanan mızraklar gövdeden çıkan çizgiler + baş üstünde sayı.
 */
@StilSahibi(YeminliMizrak.class)
public final class YeminliMizrakEfektleri extends StilCizici {
	private static final int YESIL = 0x50FFC8, KOYU = 0x0E2A24, SOLUK = 0xC8FFF0, MAVI = 0x60C0FF;

	/** Yönüne yatık mızrak: koyu sap + parlayan uç. */
	private static void mizrak(Ciz c, Vec3 uc, Vec3 yon, float boy, float alfa) {
		Vec3 y = yon.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : yon.normalize();
		Vec3 kuyruk = uc.subtract(y.scale(boy));
		c.serit(saydam("beyaz"), kuyruk, uc.subtract(y.scale(boy * 0.25)), boy * 0.07F, renk(KOYU, alfa, false), 0, 1, 0);
		c.serit(katki("isin"), kuyruk, uc, boy * 0.16F, renk(YESIL, 0.6F * alfa, true), 0, 1, 0);
		c.serit(katki("isin"), uc.subtract(y.scale(boy * 0.25)), uc, boy * 0.12F, renk(SOLUK, alfa, true), 0, 1, 0);
	}

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		switch (ef.stil) {
			case STIL_YM_MIZRAK -> {
				ef.izCiz(c, p, YESIL, ef.boyut * 0.4F, "isin");
				Vec3 yon = ef.hizVek != null ? ef.hizVek : p.subtract(ef.bas);
				mizrak(c, p, yon, ef.boyut * 2.6F, gorunur);
			}
			case STIL_YM_GOZCU, STIL_YM_CAGRI -> {
				ef.izCiz(c, p, YESIL, ef.boyut * 0.5F, "ruzgar");
				c.kure(katki("parilti"), p, ef.boyut * 1.4F, 0, renk(YESIL, 0.55F * gorunur, true));
				c.kure(katki("yildiz"), p, ef.boyut * 0.6F, t * 0.3F, renk(SOLUK, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float b = ef.boyut;
		switch (ef.stil) {
			case STIL_YM_SOKUM -> {
				// Söküm: dışarı fırlayan mızrak parçaları
				c.kure(katki("parilti"), p, b * buyu, 0, renk(YESIL, 0.6F * sonme, true));
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 + k * 0.7;
					Vec3 y = new Vec3(Math.cos(a), 0.4 + 0.3 * Math.sin(k), Math.sin(a));
					mizrak(c, p.add(y.scale(b * (0.3 + o * 1.4))), y, 0.6F, sonme);
				}
			}
			case STIL_YM_DAMGA -> {
				c.kure(katki("patlama"), p, b * buyu * 1.2F, t * 0.2F, renk(MAVI, 0.8F * sonme, true));
				c.kure(katki("parilti"), p, b * buyu * 0.6F, 0, renk(SOLUK, sonme, true));
			}
			case STIL_YM_CAGRI -> c.kure(katki("parilti"), p, b * buyu, 0, renk(YESIL, 0.5F * sonme, true));
			case STIL_YM_CARPMA -> {
				c.yatay(katki("halka_kalin"), p, b * buyu, t * 0.1F, renk(YESIL, 0.8F * sonme, true));
				c.yatay(katki("catlak"), p.add(0, 0.02, 0), b * buyu * 0.8F, 0, renk(SOLUK, 0.7F * sonme, true));
				c.kure(katki("patlama"), p.add(0, 0.6, 0), b * buyu * 0.5F, 0, renk(YESIL, 0.6F * sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		switch (ef.stil) {
			case STIL_YM_DEVRIYE -> {
				// Gözcü devriyesi: görüş çemberi ve onun içinde dolaşan hayalet
				float s = solma(o, 0.03F, 0.03F);
				Vec3 p = ef.p.add(0, 0.05, 0);
				c.yatay(katki("halka_ince"), p, ef.r, t * 0.02F, renk(YESIL, 0.35F * s, true));
				double a = t * 0.05;
				Vec3 g = p.add(Math.cos(a) * ef.r * 0.45, 1.0 + 0.15 * Math.sin(t * 0.2), Math.sin(a) * ef.r * 0.45);
				c.kure(katki("parilti"), g, 0.7F, 0, renk(YESIL, 0.6F * s, true));
				c.kure(katki("yildiz"), g, 0.3F, t * 0.3F, renk(SOLUK, s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_YM_YUK -> {
				// Saplanmış mızraklar: gövdeden dışarı çıkan çizgiler (en çok 8 çizilir) + baş üstünde sayı
				int n = Math.max(1, Math.round(ef.boyut));
				int cizilen = Math.min(8, n);
				for (int k = 0; k < cizilen; k++) {
					double a = k * 2.399 + 0.5; // altın açı: üst üste binmesin
					Vec3 y = new Vec3(Math.cos(a), 0.35 - 0.1 * (k % 3), Math.sin(a));
					Vec3 kok = taban.add(0, h * (0.35 + 0.08 * (k % 4)), 0);
					mizrak(c, kok.add(y.scale(0.75)), y, 0.7F, 0.9F * s);
				}
				if (!Ciz.kendiGozunden(e)) c.yazi(taban.add(0, h + 0.55, 0), String.valueOf(n), renk(YESIL, s, false) | 0xFF000000, 1.0F);
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		if (ef.stil == STIL_YM_YEMIN) {
			Efektler.Bag.ip(c, a, b, t, 0.8F * s, uz, ef.kalinlik, YESIL, SOLUK);
			return;
		}
		super.bag(c, ef, a, b, o, t, s, uz);
	}
}

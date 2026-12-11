package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.ZamanBukucu.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;

import com.kuzencraft.sampiyonlar.champion.champions.ZamanBukucu;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Ekko görselleri (STIL_ZB_*; kimlikler 23101-23199, sabitler {@link ZamanBukucu} sınıfında). Camgöbeği zaman enerjisi,
 * mor geri sarma izi, altın dişli kıvılcımı. Bağlam: {@link StilCizici}.
 * <p>Sonradan görüntü ({@link ZamanBukucu#STIL_ZB_GOLGE}): sunucu yalnız Ekko'ya, onu izleyen süreli bir varlık efekti yollar;
 * istemci varlığın son konumlarını kendisi tutar ve 4 sn önceki yerinde camgöbeği bir silüet çizer.
 */
@StilSahibi(ZamanBukucu.class)
public final class ZamanBukucuEfektleri extends StilCizici {
	private static final int CAM = 0x40F0E0, CAM_A = 0xC8FFF8, MOR = 0x8A5CFF, MOR_K = 0x2A1450, ALTIN = 0xFFC84A;
	/** Görüntünün geriden geldiği süre (tick; sunucudaki geri sarma ile aynı: 4 sn). */
	private static final int GERI = 80;

	/** Varlık kimliği → son konumlar (tick başına bir; en eskisi başta). */
	private static final Map<Integer, ArrayDeque<Vec3>> GECMIS = new HashMap<>();
	private static final Map<Integer, Integer> SON_TICK = new HashMap<>();

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		switch (ef.stil) {
			case STIL_ZB_Q, STIL_ZB_Q_DONUS -> {
				// Zaman cihazı: dönen camgöbeği çekirdek, çevresinde iki halka, ardında akış izi (dönüşte mor)
				float b = ef.boyut;
				boolean donus = ef.stil == STIL_ZB_Q_DONUS;
				ef.izCiz(c, p, donus ? MOR : CAM, 0.5F * b, "akis");
				c.kure(katki("halka_kalin"), p, b * 1.5F, t * 0.5F, renk(donus ? MOR : CAM, gorunur, true));
				c.kure(katki("halka_ince"), p, b * 2.1F, -t * 0.35F, renk(CAM_A, 0.7F * gorunur, true));
				c.kure(katki("yildiz"), p, b * 0.9F, t * 0.3F, renk(CAM_A, gorunur, true));
				c.kure(katki("parilti"), p, b * 2.4F, 0, renk(CAM, 0.4F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float b = ef.boyut;
		switch (ef.stil) {
			case STIL_ZB_REZONANS -> {
				// 3. yük: hedefte üç camgöbeği halka içe kapanır, ortada beyaz parıltı
				for (int i = 0; i < 3; i++) {
					float r = b * (1.2F - 0.3F * i) * (1.2F - 0.4F * o);
					c.kure(katki("halka_ince"), p, r, t * (0.1F + 0.05F * i), renk(i == 1 ? MOR : CAM, sonme, true));
				}
				c.kure(katki("yildiz"), p, b * 0.8F * buyu, t * 0.3F, renk(CAM_A, sonme, true));
			}
			case STIL_ZB_W_PATLAMA -> {
				// Küre patlaması: camgöbeği cam kubbe kırılır, yerde mor halka, ortada yıldız
				c.yatay(katki("halka_kalin"), p.add(0, -0.55, 0), b * buyu, t * 0.05F, renk(MOR, sonme, true));
				c.yatay(katki("catlak"), p.add(0, -0.56, 0), b * 0.9F, 0.4F, renk(CAM, sonme, true));
				c.kure(katki("halka_kalin"), p, b * 0.8F * buyu, t * 0.06F, renk(CAM, 0.8F * sonme, true));
				c.kure(katki("parilti"), p, b * buyu, 0, renk(CAM_A, 0.5F * sonme, true));
			}
			case STIL_ZB_E_DARBE -> {
				c.kure(katki("yildiz"), p, b * buyu, t * 0.4F, renk(CAM_A, sonme, true));
				c.kure(katki("hilal"), p, b * buyu * 0.9F, t * 0.25F, renk(ALTIN, sonme, true));
				c.kure(katki("parilti"), p, b * buyu * 1.3F, 0, renk(CAM, 0.6F * sonme, true));
			}
			case STIL_ZB_R_PATLAMA -> {
				// Geri sarma varışı: yerde genişleyen saat kadranı (iki zıt dönen halka), ortada patlama
				c.yatay(saydam("daire"), p.add(0, -0.95, 0), b * buyu, 0, renk(MOR_K, 0.5F * sonme, false));
				c.yatay(katki("halka_kalin"), p.add(0, -0.94, 0), b * buyu, t * 0.06F, renk(CAM, sonme, true));
				c.yatay(katki("halka_ince"), p.add(0, -0.93, 0), b * buyu * 0.7F, -t * 0.12F, renk(MOR, sonme, true));
				c.yatay(katki("yildiz"), p.add(0, -0.92, 0), b * 0.35F, t * 0.1F, renk(ALTIN, sonme, true));
				c.kure(katki("patlama"), p, b * buyu * 0.5F, t * 0.15F, renk(CAM, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_ZB_Q_ALAN -> {
				// Yavaşlatma alanı: koyu mor taban, dönen camgöbeği halka, ortada çekirdek
				float s = Efektler.solma(o, 0.08F, 0.12F);
				c.yatay(saydam("daire"), p.add(0, 0.02, 0), r, 0, renk(MOR_K, 0.45F * s, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.03, 0), r, t * 0.08F, renk(CAM, 0.9F * s, true));
				c.yatay(katki("halka_ince"), p.add(0, 0.04, 0), r * 0.65F, -t * 0.12F, renk(MOR, 0.8F * s, true));
				c.kure(katki("yildiz"), p.add(0, 0.6, 0), 0.6F, t * 0.3F, renk(CAM_A, s, true));
			}
			case STIL_ZB_W_HEDEF -> {
				// Küre oluşmadan: soluk kesik halka, kenardan içe kapanan ince halka (geri sayım)
				float s = Efektler.solma(o, 0.1F, 0.02F);
				c.yatay(katki("halka_ince"), p.add(0, 0.03, 0), r, t * 0.02F, renk(CAM, 0.45F * s, true));
				c.yatay(katki("halka_ince"), p.add(0, 0.04, 0), r * Math.max(0.05F, 1 - o), -t * 0.04F, renk(MOR, 0.7F * s, true));
			}
			case STIL_ZB_W_ALAN -> {
				// Kronoküre: yerde dolu halka + yarım kubbe (dikey halkalarla)
				float s = Efektler.solma(o, 0.05F, 0.1F);
				c.yatay(saydam("daire"), p.add(0, 0.02, 0), r, 0, renk(MOR_K, 0.35F * s, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.03, 0), r, t * 0.05F, renk(CAM, s, true));
				for (int i = 0; i < 3; i++) {
					float aci = i * Mth.PI / 3 + t * 0.02F;
					c.dikey(katki("halka_ince"), p.add(0, 0, 0), r * 2, r, aci, 0, renk(CAM, 0.35F * s, true));
				}
				c.kure(katki("parilti"), p.add(0, r * 0.4, 0), r * 0.9F, 0, renk(CAM, 0.18F * s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		switch (ef.stil) {
			case STIL_ZB_E_IZ -> {
				float s = 1 - o;
				c.serit(katki("akis"), ef.a, ef.b, ef.genislik * 1.4F, renk(CAM, 0.6F * s, true), t * 0.2F, uzunluk * 0.5F, 0);
				c.serit(katki("isin"), ef.a, ef.b, ef.genislik * 0.4F, renk(CAM_A, s, true), 0, 1, 0);
			}
			case STIL_ZB_R_IZ -> {
				// Geri sarma yolu: mor-camgöbeği şerit, iki ucunda saat halkası
				float s = Efektler.solma(o, 0.05F, 0.3F);
				c.serit(katki("akis"), ef.a, ef.b, ef.genislik * 1.6F, renk(MOR, 0.7F * s, true), -t * 0.3F, uzunluk * 0.4F, 0);
				c.serit(katki("isin"), ef.a, ef.b, ef.genislik * 0.5F, renk(CAM_A, s, true), 0, 1, 0);
				c.kure(katki("halka_kalin"), ef.b, 1.2F, t * 0.2F, renk(CAM, s, true));
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_ZB_E_GUCLU -> {
				// Güçlü vuruş hazır: ayakta dönen camgöbeği halka, elde parıltı
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), 0.8F, t * 0.15F, renk(CAM, 0.85F * s, true));
				if (!Ciz.kendiGozunden(e)) c.kure(katki("parilti"), taban.add(0, h * 0.5, 0), 0.9F, 0, renk(CAM, 0.4F * s, true));
			}
			case STIL_ZB_GOLGE -> golge(c, e, s, t);
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	/** 4 sn önceki yerde camgöbeği silüet (geçmiş yetmiyorsa çizilmez). */
	private static void golge(Ciz c, Entity e, float s, float t) {
		ArrayDeque<Vec3> g = GECMIS.computeIfAbsent(e.getId(), k -> new ArrayDeque<>());
		Integer son = SON_TICK.get(e.getId());
		if (son == null || son != e.tickCount) {
			if (son != null && e.tickCount < son) g.clear(); // varlık yeniden doğdu
			SON_TICK.put(e.getId(), e.tickCount);
			g.addLast(e.position());
			while (g.size() > GERI + 1) g.removeFirst();
		}
		if (GECMIS.size() > 16) { // eski varlıkların kaydı birikmesin
			GECMIS.keySet().removeIf(id -> id != e.getId());
			SON_TICK.keySet().removeIf(id -> id != e.getId());
		}
		if (g.size() <= GERI) return;
		Vec3 p = g.peekFirst();
		if (Ciz.kendiGozunden(e) && p.distanceToSqr(e.position()) < 1.5 * 1.5) return; // kendi gözüne binmesin
		float aci = (float) Math.atan2(c.kamera.x - p.x, -(c.kamera.z - p.z));
		float nabiz = 0.85F + 0.15F * Mth.sin(t * 0.2F);
		c.dikey(katki("siluet"), p.add(0, -0.06, 0), 1.1F, 2.0F, aci, 0, renk(CAM, 0.5F * s * nabiz, true));
		c.dikey(saydam("siluet"), p, 0.9F, 1.8F, aci, 0, renk(MOR_K, 0.35F * s, false));
		c.yatay(katki("halka_ince"), p.add(0, 0.04, 0), 0.7F, t * 0.08F, renk(CAM, 0.7F * s, true));
		c.kure(katki("parilti"), p.add(0, 1.0, 0), 0.5F, 0, renk(CAM_A, 0.5F * s * nabiz, true));
	}
}

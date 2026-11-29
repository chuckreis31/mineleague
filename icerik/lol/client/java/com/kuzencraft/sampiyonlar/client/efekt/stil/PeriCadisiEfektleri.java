package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.PeriCadisi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.gokkusagi;

import com.kuzencraft.sampiyonlar.champion.champions.PeriCadisi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Peri Cadısı görselleri (STIL_PC_*; kimlikler 1900-1999,
 * sabitler {@link PeriCadisi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(PeriCadisi.class)
public final class PeriCadisiEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		var iz = ef.iz;
		Vec3 hizVek = ef.hizVek;
		switch (ef.stil) {
			case STIL_PC_PIX_OK -> {
				ef.izCiz(c, p, 0xC080FF, 0.3F * boyut, "isin");
				c.kure(katki("parilti"), p, boyut * 2.0F, 0, renk(0xB060FF, 0.8F * gorunur, true));
				c.kure(katki("yildiz"), p, boyut * 1.3F, t * 0.5F, renk(0xFFD0F0, gorunur, true));
			}
			case STIL_PC_MIZRAK -> {
				// Gökkuşağı parıltılı iz, altın mızrak gövdesi, mor-beyaz yıldız uç
				int i = 0;
				for (Vec3 q : iz) {
					float a = (1 - i / 10F) * gorunur;
					c.kure(katki("parilti"), q, boyut * (1.1F - i * 0.08F), 0, renk(gokkusagi(t * 0.05F + i * 0.1F), a * 0.7F, true));
					i++;
				}
				Vec3 yon = hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : hizVek.normalize();
				c.serit(katki("isin"), p.subtract(yon.scale(boyut * 2.4)), p.add(yon.scale(boyut * 0.6)), 0.5F * boyut,
						renk(0xFFD860, gorunur, true), 0, 1, 0);
				c.kure(katki("parilti"), p, boyut * 2.2F, 0, renk(0xC070FF, 0.9F * gorunur, true));
				c.kure(katki("yildiz"), p, boyut * 1.6F, t * 0.4F, renk(0xFFFFFF, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_PC_ISABET -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.3F, t * 0.3F, renk(0xFFD0F8, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.6F, 0, renk(0xA050FF, sonme, true));
			}
			case STIL_PC_PATLAMA -> {
				c.yatay(katki("halka_kalin"), p.add(0, -0.9, 0), boyut * buyu, t * 0.05F, renk(0x7AE06A, sonme, true));
				c.yatay(katki("yildiz"), p.add(0, -0.88, 0), boyut * buyu * 0.8F, -t * 0.04F, renk(0xFFD860, sonme, true));
				c.kure(katki("yildiz"), p, Math.min(2.5F, boyut) * buyu, t * 0.2F, renk(0xC070FF, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_PC_PIX -> {
				// Pırıl: taşıyıcının sağ omzunda süzülen mor peri (düşmanı izlerken başının üstünde)
				if (Ciz.kendiGozunden(e)) return;
				double a = Math.toRadians(e instanceof net.minecraft.world.entity.LivingEntity le ? le.yBodyRot : e.getYRot());
				float sal = 0.15F * Mth.sin(t * 0.15F);
				Vec3 q = boyut > 1.5F ? taban.add(0, h + 0.6 + sal, 0)
						: taban.add(-Math.cos(a) * 0.7 + Math.sin(a) * 0.3, h * 0.95 + sal, -Math.sin(a) * 0.7 - Math.cos(a) * 0.3);
				// Kameraya göre yanlara çırpan iki küçük saydam kanat
				Vec3 bak = c.kamera.subtract(q);
				Vec3 yan = new Vec3(-bak.z, 0, bak.x);
				yan = yan.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : yan.normalize();
				float cirp = Mth.abs(Mth.sin(t * 0.9F));
				for (int k = -1; k <= 1; k += 2) {
					Vec3 kanat = q.add(yan.scale(k * 0.2)).add(0, 0.08 + 0.06 * cirp, 0);
					c.kure(katki("parilti"), kanat, 0.3F + 0.08F * cirp, 0, renk(0xE8E0FF, 0.7F, true));
				}
				c.kure(katki("parilti"), q, 0.5F, 0, renk(0xA040FF, 0.9F, true));
				c.kure(saydam("parilti"), q, 0.2F, 0, renk(0x5A1A9A, 0.9F, false));
				c.kure(katki("yildiz"), q.add(0, -0.25 - (t * 0.03F % 0.4F), 0), 0.25F, t * 0.3F, renk(0xFFD0F0, 0.7F, true));
			}
			case STIL_PC_DONUSUM -> {
				// Pastel tüylü hayvancık: gövdeyi saran yumuşak top, iki kulak, iki göz
				float r = Math.max(0.45F, e.getBbWidth() * 0.9F);
				Vec3 m = taban.add(0, Math.max(r * 0.6, h * 0.5) + 0.08 * Mth.abs(Mth.sin(t * 0.35F)), 0);
				Vec3 bakis = c.kamera.subtract(m);
				Vec3 duz = new Vec3(bakis.x, 0, bakis.z);
				duz = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
				Vec3 sag = new Vec3(-duz.z, 0, duz.x);
				// Gece de seçilsin: parlayan pastel tüy topu + üstünde açık renkli gövde
				c.kure(katki("parilti"), m, r * 2.8F, 0, renk(0xFFA8E0, 0.8F * s, true));
				c.kure(saydam("parilti"), m, r * 2.0F, 0, renk(0xFFF0FA, 0.95F * s, false));
				for (int k = -1; k <= 1; k += 2) {
					c.kure(katki("parilti"), m.add(sag.scale(k * r * 0.4)).add(0, r * 0.85, 0), r * 1.0F, 0, renk(0xFFC8F0, 0.9F * s, true));
					c.kure(saydam("daire"), m.add(sag.scale(k * r * 0.22)).add(duz.scale(r * 0.75)).add(0, r * 0.12, 0), r * 0.16F, 0,
							renk(0x201028, s, false));
				}
				c.kure(katki("yildiz"), m.add(0, r * 1.3, 0), 0.3F, t * 0.2F, renk(0xFFE070, 0.8F * s, true));
			}
			case STIL_PC_HEVES -> {
				for (int k = 0; k < 3; k++) {
					double a = k * TAM / 3 + t * 0.3;
					Vec3 q = taban.add(Math.cos(a) * 0.6, 0.2 + (t * 0.06 + k * 0.33) % 1 * h * 0.6, Math.sin(a) * 0.6);
					c.kure(katki("yildiz"), q, 0.35F, t * 0.3F, renk(k % 2 == 0 ? 0xFFB0E8 : 0xFFE070, s, true));
				}
				c.yatay(katki("ruzgar"), taban.add(0, 0.08, 0), 0.9F, t * 0.3F, renk(0xFF8AD8, 0.7F * s, true));
			}
			case STIL_PC_KALKAN -> {
				Minecraft mc = Minecraft.getInstance();
				if (e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 0.9F, t * 0.05F, renk(0xC070FF, 0.7F * s, true));
					return;
				}
				Vec3 m = taban.add(0, h * 0.5, 0);
				float b = Math.max(1.1F, h * 0.75F);
				c.kure(katki("halka_kalin"), m, b, t * 0.02F, renk(0xC070FF, 0.7F * s, true));
				c.kure(katki("gokkusagi"), m, b * 0.92F, -t * 0.03F, renk(0xFFC0F0, 0.3F * s, true));
				c.kure(katki("parilti"), m, b * 0.9F, 0, renk(0xE0C0FF, 0.12F * s, true));
			}
			case STIL_PC_BUYUME -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut, t * 0.02F, renk(0x6AD050, 0.7F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.07, 0), boyut * 0.97F, -t * 0.03F, renk(0xFFD860, 0.6F * s, true));
				c.yatay(saydam("daire"), taban.add(0, 0.05, 0), boyut, 0, renk(0x1A4010, 0.25F * s, false));
				for (int k = 0; k < 8; k++) {
					double a = k * TAM / 8 + t * 0.02;
					Vec3 q = taban.add(Math.cos(a) * boyut, 0.3 + 0.15 * Mth.sin(t * 0.2F + k), Math.sin(a) * boyut);
					c.kure(katki("yildiz"), q, 0.45F, t * 0.1F, renk(k % 2 == 0 ? 0x8AF070 : 0xFFD860, 0.8F * s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

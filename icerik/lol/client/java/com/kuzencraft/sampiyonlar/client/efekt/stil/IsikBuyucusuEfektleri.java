package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.IsikBuyucusu.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.gokkusagi;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.IsikBuyucusu;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Işık Büyücüsü görselleri (STIL_IB_*; kimlikler 200-299,
 * sabitler {@link IsikBuyucusu} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(IsikBuyucusu.class)
public final class IsikBuyucusuEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		var iz = ef.iz;
		switch (ef.stil) {
			case STIL_IB_YILDIZ -> {
				// Gökkuşağı parıltılı iz
				int i = 0;
				for (Vec3 q : iz) {
					float a = (1 - i / 10F) * gorunur;
					c.kure(katki("parilti"), q, boyut * (0.9F - i * 0.06F), 0, renk(gokkusagi(t * 0.05F + i * 0.1F), a * 0.8F, true));
					i++;
				}
				c.kure(katki("parilti"), p, boyut * 1.8F, 0, renk(0xFFE080, 0.8F * gorunur, true));
				c.kure(katki("yildiz"), p, boyut * 1.3F, t * 0.3F, renk(0xFFF6D8, gorunur, true));
			}
			case STIL_IB_ASA -> {
				// Dönen asa: iki uçta beyaz-mavi yıldız, arada ince ışık
				float a = t * 0.9F;
				Vec3 uc = new Vec3(Math.cos(a) * boyut * 0.7, 0, Math.sin(a) * boyut * 0.7);
				Vec3 u1 = p.add(uc), u2 = p.subtract(uc);
				c.serit(katki("isin"), u1, u2, 0.12F, renk(0xFFFFFF, 0.8F * gorunur, true), 0, 1, 0);
				for (Vec3 u : new Vec3[] {u1, u2}) {
					c.kure(katki("parilti"), u, 0.8F, 0, renk(0x9FE4FF, gorunur, true));
					c.kure(katki("yildiz"), u, 0.6F, t * 0.4F, renk(0xFFFFFF, gorunur, true));
				}
				ef.izCiz(c, p, 0x9FE4FF, 0.25F, "isin");
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_IB_KIVILCIM_PATLAMA -> {
				c.kure(katki("patlama"), p.add(0, 0.6, 0), boyut * 2.2F * buyu, t * 0.08F, renk(0xFF7AD8, sonme, true));
				c.kure(katki("yildiz"), p.add(0, 0.6, 0), boyut * 1.5F * buyu, -t * 0.12F, renk(0xFFFFFF, sonme, true));
				c.yatay(katki("parilti"), p.add(0, 0.05, 0), boyut * 1.1F, 0, renk(0xFFC8F0, sonme, true));
			}
			case STIL_IB_SARJ -> {
				// Büyüyen ışık topu (patlamanın tersi)
				float g = 0.3F + 1.1F * o;
				c.kure(katki("parilti"), p, boyut * g * 1.6F, 0, renk(0xFFF4D0, 0.9F, true));
				c.kure(katki("halka_ince"), p, boyut * g * 1.4F, t * 0.3F, renk(0xFFFFFF, 0.8F, true));
				c.kure(katki("yildiz"), p, boyut * g, -t * 0.2F, renk(0xFFFFFF, 1, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_IB_KIVILCIM_ALAN -> {
				float s = solma(o, 0.05F, 0.05F);
				c.yatay(katki("halka_ince"), p, r * 1.05F, 0, renk(0x5AB8FF, s, true));
				c.yatay(katki("daire"), p.add(0, 0.01, 0), r, t * 0.05F, renk(0xEFF6FF, 0.12F * s, true));
				c.yatay(katki("patlama"), p.add(0, 0.02, 0), r * 0.9F, -t * 0.03F, renk(0xFFFFFF, 0.14F * s, true));
				Vec3 m = p.add(0, 0.7 + 0.15 * Mth.sin(t * 0.2F), 0);
				c.kure(katki("parilti"), m, 1.2F, 0, renk(0xFFF4D8, s, true));
				c.kure(katki("yildiz"), m, 0.8F, t * 0.15F, renk(0xFFFFFF, s, true));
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
			case STIL_IB_UYARI_CIZGI -> c.tup(katki("akis"), a, b, genislik / 2, 6, renk(0xFFD060, 0.5F + 0.5F * Mth.sin(t * 1.2F), true),
					-t * 0.2F, uzunluk / 4, 0);
			case STIL_IB_SON_KIVILCIM -> {
				// Hızla açılıp kapanan kalın ışın: beyaz çekirdek, bir kenar sarı-turuncu, diğer kenar camgöbeği
				float w = genislik * (float) Math.sqrt(Math.max(0, Mth.sin((float) Math.PI * o)));
				float u = -t * 0.6F, ut = uzunluk / 6;
				// Hacimli tüpler: dış yumuşak hale, iki renkli kenar, beyaz çekirdek
				// Işını atan kişi (kamera ışın ekseninin dibinde) dış haleyi görmesin: tünel gibi ekranı kaplıyor
				Vec3 e = b.subtract(ef.a).normalize();
				double izd = Math.max(0, Math.min(uzunluk, c.kamera.subtract(ef.a).dot(e)));
				boolean icinde = c.kamera.distanceTo(ef.a.add(e.scale(izd))) < 2.5;
				if (!icinde) c.tup(katki("akis"), a, b, w * 0.5F, 10, renk(0xFFF0D8, 0.22F, true), u, ut, 0);
				c.tup(katki("akis"), a, b, w * 0.12F, 8, renk(0xFFB040, 0.9F, true), u * 1.3F, ut, w * 0.3F);
				c.tup(katki("akis"), a, b, w * 0.12F, 8, renk(0x40E0FF, 0.9F, true), u * 1.3F, ut, -w * 0.3F);
				c.tup(katki("akis"), a, b, w * 0.22F, 10, renk(0xFFFFFF, 1, true), u * 0.8F, ut, 0);
				c.kure(katki("parilti"), a, w * 2.2F, 0, renk(0xFFFFFF, 1 - o, true));
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_IB_BAG -> {
				// İki yatay gökkuşağı halka, ters yönlere döner
				c.yatay(katki("gokkusagi"), taban.add(0, h * 0.25, 0), boyut, t * 0.08F, renk(0xFFFFFF, s, true));
				c.yatay(katki("gokkusagi"), taban.add(0, h * 0.7, 0), boyut * 0.9F, -t * 0.1F, renk(0xFFFFFF, s, true));
				c.silindir(katki("duvar"), taban.add(0, h * 0.2, 0), boyut * 0.95F, h * 0.6F, 20, renk(0xFFF0C0, 0.18F * s, true), 4, t * 0.05F);
			}
			case STIL_IB_BALONCUK -> {
				// Birinci şahısta kendi baloncuğun ekranı kaplamasın (başkaları ve F5'te görünür)
				Minecraft mc = Minecraft.getInstance();
				if (e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) return;
				Vec3 m = taban.add(0, h * 0.5, 0);
				c.kure(katki("halka_kalin"), m, boyut, t * 0.02F, renk(0xFFB050, 0.7F * s, true));
				c.kure(katki("gokkusagi"), m, boyut * 0.92F, -t * 0.03F, renk(0xFFFFFF, 0.35F * s, true));
				c.kure(katki("parilti"), m, boyut * 0.9F, 0, renk(0xFFE8C0, 0.12F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

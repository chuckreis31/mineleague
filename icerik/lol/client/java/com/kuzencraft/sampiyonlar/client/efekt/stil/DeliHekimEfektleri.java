package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.DeliHekim.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.DeliHekim;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Deli Hekim görselleri (STIL_DH_*; kimlikler 5800-5899,
 * sabitler {@link DeliHekim} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 * Renkler: zehir yeşili + elektrik mavisi.
 */
@StilSahibi(DeliHekim.class)
public final class DeliHekimEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_DH_TESTERE -> {
				ef.izCiz(c, p, 0x60E040, 0.45F * boyut, "ruzgar");
				// Dönen paslı testere: yatay dişli disk + yeşil zehir parıltısı
				c.yatay(saydam("yildiz"), p, boyut * 1.1F, t * 1.4F, renk(0x8A7A6A, gorunur, false));
				c.yatay(katki("halka_kalin"), p, boyut * 1.15F, -t * 1.4F, renk(0xC8B898, 0.9F * gorunur, true));
				c.kure(katki("parilti"), p, boyut * 1.8F, 0, renk(0x60E040, 0.55F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_DH_ISABET -> {
				c.kure(katki("patlama"), p, boyut * buyu * 1.2F, t * 0.3F, renk(0x70F040, sonme, true));
				c.kure(katki("yildiz"), p, boyut * buyu, t * 0.5F, renk(0xD0FF90, sonme, true));
				c.kure(saydam("parilti"), p, boyut * buyu * 0.9F, 0, renk(0x2A6A10, 0.6F * sonme, false));
			}
			case STIL_DH_SOK_PATLAMA -> {
				Vec3 yer = p.add(0, -0.9, 0);
				float r = boyut * (0.4F + 0.8F * (float) Math.sqrt(o));
				c.yatay(katki("halka_kalin"), yer.add(0, 0.06, 0), r, t * 0.2F, renk(0x60FFB0, sonme, true));
				c.silindir(katki("simsek"), yer, r, 2.0F, 24, renk(0x80E8FF, sonme * 0.8F, true), 4, t * 0.3F);
				c.kure(katki("simsek"), p, boyut * 0.7F * buyu, t * 0.5F, renk(0xC0FFFF, sonme, true));
			}
			case STIL_DH_DARBE -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.3F, t * 0.2F, renk(0xFFF0D0, sonme, true));
				c.kure(katki("catlak"), p, boyut * buyu * 1.1F, t * 0.1F, renk(0xE0D8B0, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.4F, 0, renk(0x60C030, 0.5F * sonme, true));
			}
			case STIL_DH_SAVMA -> {
				// Kırılan zincir: dışa saçılan zincir halkaları + yeşil parıltı
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 + 0.3;
					Vec3 q = p.add(Math.cos(a) * boyut * o, 0.2 * Mth.sin(k), Math.sin(a) * boyut * o);
					c.kure(katki("zincir"), q, 0.5F, t * 0.4F + k, renk(0xC0C8D0, sonme, true));
				}
				c.kure(katki("parilti"), p, boyut * buyu, 0, renk(0x70F040, 0.7F * sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_DH_KAP -> {
				// Yerde yeşil iksir kabı: küçük şişe + yeşil hale (ortada yukarı-aşağı süzülür)
				float s = Efektler.solma(o, 0.05F, 0.05F);
				Vec3 m = p.add(0, 0.45 + 0.08 * Mth.sin(t * 0.2F), 0);
				c.dikey(saydam("beyaz"), m.add(0, -0.3, 0), 0.35F, 0.6F, t * 0.05F, 0, renk(0x3A8A2A, 0.9F * s, false));
				c.dikey(saydam("beyaz"), m.add(0, -0.3, 0), 0.35F, 0.6F, t * 0.05F + 1.57F, 0, renk(0x2A6A1A, 0.9F * s, false));
				c.kure(katki("parilti"), m, 0.9F, 0, renk(0x80FF50, 0.7F * s, true));
				c.yatay(katki("halka_ince"), p, r, t * 0.1F, renk(0x60E040, 0.8F * s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		boolean ben = Ciz.kendiGozunden(e);
		float w = e.getBbWidth();
		switch (ef.stil) {
			case STIL_DH_SOK -> {
				// Çevrede dönen yeşil-mavi şimşek halkası (boyut = yarıçap)
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut, t * 0.3F, renk(0x60FFB0, (0.6F + 0.3F * Mth.sin(t * 1.3F)) * s, true));
				c.silindir(katki("simsek"), taban, boyut, 1.2F, 24, renk(0x80E8FF, 0.6F * s, true), 4, t * 0.4F);
				if (!ben) c.kure(katki("simsek"), taban.add(0, h * 0.6, 0), 0.9F, t * 0.6F, renk(0xC0FFFF, 0.8F * s, true));
			}
			case STIL_DH_DARBE_HAZIR -> {
				if (ben) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 0.9F, t * 0.1F, renk(0xE0D8B0, 0.7F * s, true));
					return;
				}
				double yaw = Math.toRadians(e.getYRot());
				Vec3 el = taban.add(-Math.sin(yaw) * 0.3 + Math.cos(yaw) * 0.45, h * 0.5, Math.cos(yaw) * 0.3 + Math.sin(yaw) * 0.45);
				c.kure(katki("parilti"), el, 0.9F, 0, renk(0x70E040, 0.7F * s, true));
				c.kure(katki("yildiz"), el, 0.5F, t * 0.3F, renk(0xFFF0D0, s, true));
			}
			case STIL_DH_DOZ -> {
				// Yeşil iksir buharı + kalp nabzı
				float nabiz = 0.5F + 0.5F * Mth.sin(t * 0.5F);
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), w + 0.5F + 0.2F * nabiz, t * 0.05F, renk(0x60F040, 0.7F * s, true));
				if (!ben) {
					c.silindir(katki("akis"), taban, w * 0.7F + 0.25F, h * 1.1F, 14, renk(0x70E050, 0.4F * s, true), 3, -t * 0.08F);
					c.kure(katki("kalp"), taban.add(0, h + 0.5, 0), 0.5F + 0.2F * nabiz, 0, renk(0x60FF60, s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.KanliBalta.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.KanliBalta;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Kanlı Balta görselleri (STIL_BA_*; kimlikler 1800-1899,
 * sabitler {@link KanliBalta} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(KanliBalta.class)
public final class KanliBaltaEfektleri extends StilCizici {
	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_BA_SAVURUS -> {
				// Dev balta hilali çevrede bir tur döner; yerde kan halkası
				float a = o * TAM * 1.1F;
				for (int k = 0; k < 3; k++) {
					float ak = a - k * 0.35F;
					Vec3 q = p.add(Math.cos(ak) * boyut * 0.85, -0.2, Math.sin(ak) * boyut * 0.85);
					c.kure(katki("hilal"), q, 1.8F - k * 0.3F, -ak, renk(k == 0 ? 0xFFE8E8 : 0xD01828, sonme * (1 - k * 0.25F), true));
				}
				c.yatay(katki("halka_kalin"), p.add(0, -0.9, 0), boyut * (0.9F + 0.15F * o), a, renk(0xB01020, sonme, true));
				c.yatay(saydam("daire"), p.add(0, -0.92, 0), boyut, 0, renk(0x3A0408, 0.35F * sonme, false));
			}
			case STIL_BA_SAKAT -> {
				c.kure(katki("hilal"), p, boyut * buyu, 0.8F, renk(0xFF3040, sonme, true));
				c.kure(katki("hilal"), p, boyut * buyu * 0.9F, 0.8F + (float) Math.PI / 2, renk(0xFFFFFF, sonme * 0.8F, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.2F, 0, renk(0xA00818, sonme * 0.6F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		Vec3 a = ef.a;
		Vec3 b = ef.b;
		float genislik = ef.genislik;
		switch (ef.stil) {
			case STIL_BA_CEKIS_ISIN -> {
				// a = koni ucu, b = Kanlı Balta: balta izi geri savrulur
				Vec3 u = a.add(b.subtract(a).scale(Math.min(1, o * 1.5)));
				c.tup(katki("akis"), u, b, genislik * 0.35F * (1 - o), 6, renk(0xC01828, 1 - o, true), -t * 0.6F, uzunluk / 3, 0);
				c.kure(katki("hilal"), u, 1.4F, t * 0.6F, renk(0xFFD0D0, 1 - o, true));
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void sutun(Ciz c, Efektler.Sutun ef, float o, float t, float s) {
		Vec3 p = ef.p;
		float r = ef.r;
		float h = ef.h;
		switch (ef.stil) {
			case STIL_BA_GIYOTIN -> {
				// Gökten inen dev balta: ağzı aşağıda, uzun koyu sap; inince yerde kızıl çatlak
				float inis = Math.min(1, t / 4F);
				Vec3 agiz = p.add(0, h * (1 - inis) + 0.3, 0);
				float boy = r * 6;
				c.serit(saydam("beyaz"), agiz.add(0, 0.4, 0), agiz.add(0, boy, 0), r * 0.35F, renk(0x4A2A1A, s, false), 0, 1, 0);
				c.kure(katki("hilal"), agiz.add(0, 0.6, 0), r * 3.4F, (float) Math.PI, renk(0xD8DCE8, s, true));
				c.kure(katki("hilal"), agiz.add(0, 0.6, 0), r * 2.8F, (float) Math.PI, renk(0xE01828, 0.7F * s, true));
				if (inis >= 1) {
					c.yatay(katki("catlak"), p.add(0, 0.05, 0), r * 4F, 0.4F, renk(0xE01828, s, true));
					c.kure(katki("parilti"), p.add(0, 0.5, 0), r * 3F, 0, renk(0xFF2030, s, true));
				}
				return;
			}
			default -> super.sutun(c, ef, o, t, s);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_BA_KANAMA -> {
				int yigin = Math.round(boyut);
				// Yığın sayısı kadar kan damlası gövdeden süzülür
				for (int k = 0; k < yigin; k++) {
					double a = k * TAM / 5 + t * 0.05;
					float dus = (t * 0.04F + k * 0.37F) % 1;
					Vec3 q = taban.add(Math.cos(a) * e.getBbWidth() * 0.6, h * (0.85 - dus * 0.7), Math.sin(a) * e.getBbWidth() * 0.6);
					c.kure(katki("parilti"), q, 0.32F, 0, renk(0xC81020, s * (1 - dus * 0.6F), true));
				}
				c.yatay(saydam("daire"), taban.add(0, 0.04, 0), 0.35F + 0.12F * yigin, 0.7F, renk(0x5A0808, 0.55F * s, false));
				if (yigin >= 5 && !Ciz.kendiGozunden(e)) {
					c.kure(katki("hilal"), taban.add(0, h + 0.55, 0), 0.9F, 0.4F, renk(0xFF2030, s, true));
					c.kure(katki("parilti"), taban.add(0, h + 0.55, 0), 1.1F, 0, renk(0x8A0010, 0.6F * s, true));
				}
			}
			case STIL_BA_HAZIRLIK -> {
				// Daralan kızıl halka (savuruş anı), iç halka sapın vurduğu yer; başın üstünde kalkan balta
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), boyut * (1.25F - 0.25F * o), t * 0.08F, renk(0xE82838, 0.5F + 0.5F * o, true));
				c.yatay(saydam("halka_kalin"), taban.add(0, 0.05, 0), boyut * 0.52F, 0, renk(0x3A0408, 0.35F * s, false));
				if (!Ciz.kendiGozunden(e)) c.kure(katki("hilal"), taban.add(0, h + 0.4 + o * 0.5, 0), 1.3F, -0.6F - o, renk(0xE0E4F0, s, true));
			}
			case STIL_BA_KUDRET -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.1F, t * 0.1F, renk(0xE82030, 0.8F * s, true));
				c.yatay(katki("ruzgar"), taban.add(0, 0.1, 0), 1.3F, -t * 0.2F, renk(0xFF5020, 0.6F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					c.silindir(katki("duvar"), taban, 0.75F, h * 1.05F, 14, renk(0xC01020, 0.35F * s, true), 3, -t * 0.08F);
				}
			}
			case STIL_BA_SAKAT_HAZIR -> {
				float nabiz = 0.8F + 0.2F * Mth.sin(t * 0.5F);
				double a = Math.toRadians(e instanceof net.minecraft.world.entity.LivingEntity le ? le.yBodyRot : e.getYRot());
				// Sağ el hizası; birinci şahısta ayağa
				Vec3 el = Ciz.kendiGozunden(e) ? taban.add(0, 0.3, 0) : taban.add(-Math.cos(a) * 0.45, h * 0.5, -Math.sin(a) * 0.45);
				c.kure(katki("parilti"), el, 0.7F * nabiz, 0, renk(0xFF2030, s, true));
				c.kure(katki("hilal"), el, 0.6F, t * 0.2F, renk(0xFFD0D0, 0.8F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		float kalinlik = ef.kalinlik;
		switch (ef.stil) {
			case STIL_BA_CEKIS -> {
				c.serit(katki("zincir"), a, b, kalinlik * 1.2F, renk(0xB0B4C0, s, true), -t * 0.1F, uz / 0.7F, 0);
				c.serit(katki("isin"), a, b, kalinlik * 2.2F, renk(0xC01828, 0.4F * s, true), 0, 1, 0);
				c.kure(katki("hilal"), b, 1.2F, t * 0.3F, renk(0xE0E4F0, s, true));
			}
			default -> super.bag(c, ef, a, b, o, t, s, uz);
		}
	}
}

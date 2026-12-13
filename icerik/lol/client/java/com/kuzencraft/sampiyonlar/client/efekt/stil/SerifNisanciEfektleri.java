package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.SerifNisanci.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.ustte;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.SerifNisanci;
import com.kuzencraft.sampiyonlar.client.efekt.CanCubugu;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Şerif Nişancı görselleri (STIL_SN_*; kimlikler 2000-2099,
 * sabitler {@link SerifNisanci} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(SerifNisanci.class)
public final class SerifNisanciEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		Vec3 hizVek = ef.hizVek;
		switch (ef.stil) {
			case STIL_SN_MERMI -> {
				// Barış Yapıcı: mor şok halkalı altın çekirdek
				ef.izCiz(c, p, 0x8A5AFF, 0.5F * boyut, "isin");
				Vec3 yon = hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : hizVek.normalize();
				c.serit(katki("isin"), p.subtract(yon.scale(boyut * 3.0)), p, 0.45F * boyut, renk(0xFFD060, gorunur, true), 0, 1, 0);
				c.kure(katki("halka_kalin"), p, boyut * 1.6F, t * 0.4F, renk(0xA070FF, 0.9F * gorunur, true));
				c.kure(katki("parilti"), p, boyut * 1.4F, 0, renk(0xFFF0B0, gorunur, true));
			}
			case STIL_SN_AG -> {
				// Açılan ip ağ: dönen halkalar + ip izi
				Vec3 yon = hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : hizVek.normalize();
				c.kure(saydam("halka_ince"), p, boyut * 1.8F, t * 0.3F, renk(0xD8C8A0, gorunur, false));
				c.kure(saydam("halka_ince"), p, boyut * 1.2F, -t * 0.3F, renk(0xB8A070, gorunur, false));
				c.kure(katki("parilti"), p, boyut * 1.2F, 0, renk(0x80B0FF, 0.5F * gorunur, true));
				c.serit(katki("serit"), p.subtract(yon.scale(1.4)), p, 0.25F, renk(0xE8D8B0, 0.6F * gorunur, true), 0, 1, 0);
			}
			case STIL_SN_KURSUN -> {
				Vec3 yon = hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : hizVek.normalize();
				c.serit(katki("isin"), p.subtract(yon.scale(6)), p, 0.35F, renk(0xFFC040, 0.8F * gorunur, true), 0, 1, 0);
				c.serit(katki("isin"), p.subtract(yon.scale(4)), p, 0.12F, renk(0xFFFFFF, gorunur, true), 0, 1, 0);
				c.kure(katki("parilti"), p, 0.8F, 0, renk(0xFFE8A0, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_SN_KAFA -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.3F, t * 0.3F, renk(0xFFE070, sonme, true));
				c.kure(katki("halka_ince"), p, boyut * buyu * 1.6F, 0, renk(0xFFFFFF, sonme * 0.8F, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.4F, 0, renk(0xFF9A20, sonme * 0.7F, true));
			}
			case STIL_SN_ATIS -> {
				c.kure(katki("patlama"), p, boyut * buyu, t * 0.2F, renk(0xFFC060, sonme, true));
				c.kure(saydam("parilti"), p, boyut * buyu * 1.5F, 0, renk(0x8A8A90, 0.5F * sonme, false));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_SN_TUZAK -> {
				// Kapan: pirinç dişli halka, ortada koyu taban
				float s = solma(o, 0.01F, 0.01F);
				c.yatay(saydam("daire"), p, r * 0.8F, 0, renk(0x2A2030, 0.7F * s, false));
				c.yatay(katki("diken"), p.add(0, 0.01, 0), r, 0, renk(0xE0B050, 0.9F * s, true));
				c.yatay(katki("halka_ince"), p.add(0, 0.02, 0), r * 1.05F, t * 0.02F, renk(0xA070FF, 0.5F * s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_SN_YAKALANDI -> {
				// Ayağa kapanmış pirinç dişler
				c.yatay(katki("diken"), taban.add(0, 0.06, 0), 0.8F, 0, renk(0xE0B050, s, true));
				c.silindir(katki("duvar"), taban, 0.45F, 0.5F, 10, renk(0xC09040, 0.6F * s, true), 2, 0);
			}
			case STIL_SN_AG_HEDEF -> {
				c.silindir(saydam("zincir"), taban, e.getBbWidth() * 0.75F, h * 0.9F, 12, renk(0xD8C8A0, 0.85F * s, false), 4, 0);
				c.yatay(saydam("halka_ince"), taban.add(0, h * 0.5, 0), e.getBbWidth() * 0.8F, t * 0.05F, renk(0xB8A070, s, false));
			}
			case STIL_SN_NISAN -> {
				// Daralan kızıl nişangah (hedefin üstünde); kendine (Barış Yapıcı nişanı) ayakta küçük halka
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), 0.9F, t * 0.1F, renk(0xFFD060, s, true));
					return;
				}
				Vec3 m = taban.add(0, h * 0.6, 0);
				float b2 = boyut * (1.6F - 0.8F * o);
				c.kure(katki("halka_ince"), m, b2, t * 0.05F, renk(0xFF2A2A, 0.9F, true));
				c.kure(katki("yildiz"), m, b2 * 0.4F, 0, renk(0xFF6060, 0.8F, true));
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 0.9F, -t * 0.1F, renk(0xFF2A2A, 0.7F, true));
			}
			case STIL_SN_ISARET -> {
				// Kafadan Vuruş nişanı (yalnız Caitlyn'e gelir): başın çevresinde altın nişangâh halkası, dört çentik, ortada
				// kızıl nokta. Çubuklar gibi ekrana hizalı ve her şeyin önünde (gövde / gökyüzü parlaklığı silmesin); hafif nabız.
				// R'nin daralan kızıl nişangâhından rengi ve biçimiyle ayrılır.
				Vec3 m = taban.add(0, h * 0.8, 0);
				double r = Math.max(0.55, e.getBbWidth() * 0.9) * boyut * (1 + 0.07 * Mth.sin(t * 0.55F));
				Vec3 sag = CanCubugu.ekranSag(c), ust = CanCubugu.ekranUst(c);
				int altin = renk(0xFFC21E, s, false);
				c.dortgen(ustte("halka_kalin"), m, sag, ust, -r, r, -r, r, altin);
				double kal = r * 0.09, ic = r * 0.6, dis = r * 1.22;
				c.dortgen(ustte("beyaz"), m, sag, ust, ic, dis, -kal, kal, altin);
				c.dortgen(ustte("beyaz"), m, sag, ust, -dis, -ic, -kal, kal, altin);
				c.dortgen(ustte("beyaz"), m, sag, ust, -kal, kal, ic, dis, altin);
				c.dortgen(ustte("beyaz"), m, sag, ust, -kal, kal, -dis, -ic, altin);
				c.dortgen(ustte("daire"), m, sag, ust, -r * 0.15, r * 0.15, -r * 0.15, r * 0.15, renk(0xFF3A20, s, false));
			}
			case STIL_SN_KAFA -> {
				// Kafa Vuruşu hazır: elde altın parıltı
				double a = Math.toRadians(e instanceof net.minecraft.world.entity.LivingEntity le ? le.yBodyRot : e.getYRot());
				Vec3 el = Ciz.kendiGozunden(e) ? taban.add(0, 0.3, 0) : taban.add(-Math.cos(a) * 0.45, h * 0.55, -Math.sin(a) * 0.45);
				c.kure(katki("yildiz"), el, 0.5F + 0.1F * Mth.sin(t * 0.4F), t * 0.2F, renk(0xFFE070, 0.9F, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		float kalinlik = ef.kalinlik;
		switch (ef.stil) {
			case STIL_SN_LAZER -> c.serit(katki("isin"), a, b, kalinlik * 2F, renk(0xFF2020, 0.8F * s, true), -t * 0.3F, uz / 3, 0);
			default -> super.bag(c, ef, a, b, o, t, s, uz);
		}
	}
}

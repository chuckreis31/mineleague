package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.CifteTabanca.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;

import com.kuzencraft.sampiyonlar.champion.champions.CifteTabanca;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Çifte Tabanca görselleri (STIL_CT_*; kimlikler 6700-6799,
 * sabitler {@link CifteTabanca} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(CifteTabanca.class)
public final class CifteTabancaEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		Vec3 hizVek = ef.hizVek;
		switch (ef.stil) {
			case STIL_CT_ATIS -> {
				// Kutsal ışık mermisi: beyaz çekirdek, altın şerit (boyut > 0.4: ikinci atış camgöbeği)
				Vec3 yon = hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : hizVek.normalize();
				int renk2 = boyut > 0.4F ? 0x60E0FF : 0xFFD870;
				c.serit(katki("isin"), p.subtract(yon.scale(1.6)), p, 0.3F, renk(renk2, gorunur, true), 0, 1, 0);
				c.kure(katki("parilti"), p, 0.6F, 0, renk(0xFFFFFF, gorunur, true));
			}
			case STIL_CT_ALEV -> {
				ef.izCiz(c, p, 0xFF6020, 0.6F * boyut, "ruzgar");
				c.kure(katki("patlama"), p, boyut * 1.4F, t * 0.3F, renk(0xFFA040, gorunur, true));
				c.kure(katki("yildiz"), p, boyut * 1.0F, -t * 0.4F, renk(0xFFF0A0, gorunur, true));
			}
			case STIL_CT_KIYIM -> {
				Vec3 yon = hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : hizVek.normalize();
				c.serit(katki("isin"), p.subtract(yon.scale(1.8)), p, 0.22F, renk(0x40D8FF, gorunur, true), 0, 1, 0);
				c.kure(katki("parilti"), p, 0.45F, 0, renk(0xE0FFFF, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_CT_FLAS -> {
				c.kure(katki("yildiz"), p, boyut * buyu, t * 0.4F, renk(0xFFFFFF, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.3F, 0, renk(0xFFD060, 0.7F * sonme, true));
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
			case STIL_CT_ISIN -> {
				// Delici Işık: hızla açılıp sönen kalın ışık; beyaz çekirdek, altın hale
				float w = genislik * (float) Math.sqrt(Math.max(0, Mth.sin((float) Math.PI * Math.min(1, o * 1.6F))));
				c.tup(katki("isin"), a, b, w * 0.9F, 8, renk(0xFFC850, 0.7F * (1 - o), true), -t * 0.5F, uzunluk / 5, 0);
				c.tup(katki("isin"), a, b, w * 0.35F, 8, renk(0xFFFFFF, 1 - o, true), -t * 0.8F, uzunluk / 5, 0);
			}
			case STIL_CT_HAC -> {
				float s = 1 - o;
				c.serit(katki("isin"), a, b, genislik * 1.4F, renk(0xFF6A20, 0.8F * s, true), -t * 0.3F, uzunluk / 3, 0);
				c.serit(katki("isin"), a, b, genislik * 0.5F, renk(0xFFE8A0, s, true), 0, 1, 0);
				c.kure(katki("patlama"), a.lerp(b, 0.5), genislik * 1.6F * (0.6F + o), t * 0.2F, renk(0xFFA040, 0.8F * s, true));
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_CT_ISARET -> {
				if (Ciz.kendiGozunden(e)) return;
				Vec3 ust = taban.add(0, h + 0.5, 0);
				c.serit(katki("isin"), ust.add(-0.45, 0, 0), ust.add(0.45, 0, 0), 0.22F, renk(0xFF8030, s, true), 0, 1, 0);
				c.serit(katki("isin"), ust.add(0, -0.45, 0), ust.add(0, 0.45, 0), 0.22F, renk(0xFF8030, s, true), 0, 1, 0);
				c.kure(katki("parilti"), ust, 0.7F, 0, renk(0xFFD060, 0.6F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

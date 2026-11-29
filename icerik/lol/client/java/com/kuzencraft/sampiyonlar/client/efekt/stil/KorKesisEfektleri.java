package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.KorKesis.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;

import com.kuzencraft.sampiyonlar.champion.champions.KorKesis;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Kör Keşiş görselleri (STIL_KK_*; kimlikler 2100-2199,
 * sabitler {@link KorKesis} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(KorKesis.class)
public final class KorKesisEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		Vec3 hizVek = ef.hizVek;
		switch (ef.stil) {
			case STIL_KK_DALGA -> {
				// Ses dalgası: ilerleyen mavi-beyaz hilaller
				Vec3 yon = hizVek.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : hizVek.normalize();
				Vec3 yan = new Vec3(-yon.z, 0, yon.x);
				yan = yan.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : yan.normalize().scale(boyut * 0.9);
				for (int k = 0; k < 3; k++) {
					Vec3 q = p.subtract(yon.scale(k * 0.6 * boyut));
					float a = (1 - k * 0.3F) * gorunur;
					c.serit(katki("hilal"), q.subtract(yan), q.add(yan), boyut * 1.2F, renk(k == 0 ? 0xE8F6FF : 0x50A8FF, a, true), 0, 1, 0);
				}
				c.kure(katki("parilti"), p, boyut * 1.8F, 0, renk(0x4890FF, 0.5F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KK_FIRTINA -> {
				// Yere vurulan mavi şok halkası
				c.yatay(katki("halka_kalin"), p.add(0, -0.85, 0), boyut * buyu, t * 0.05F, renk(0x4AA8FF, sonme, true));
				c.yatay(katki("catlak"), p.add(0, -0.87, 0), boyut * 0.9F, 0.4F, renk(0xA8E0FF, sonme * 0.8F, true));
				c.yatay(katki("ruzgar"), p.add(0, -0.6, 0), boyut * buyu * 0.8F, -t * 0.1F, renk(0xE0F4FF, sonme * 0.7F, true));
			}
			case STIL_KK_TEKME -> {
				// Ejder alevi: turuncu patlama + hilal
				c.kure(katki("patlama"), p, boyut * buyu * 1.2F, t * 0.15F, renk(0xFF7A20, sonme, true));
				c.kure(katki("hilal"), p, boyut * buyu * 1.4F, t * 0.3F, renk(0xFFD060, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.8F, 0, renk(0xFF4010, sonme * 0.6F, true));
			}
			case STIL_KK_YUMRUK -> {
				c.kure(katki("yildiz"), p, boyut * buyu, t * 0.4F, renk(0xFFFFFF, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.3F, 0, renk(0xFF9A40, sonme * 0.8F, true));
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
			case STIL_KK_IZ -> {
				float s = 1 - o;
				c.serit(katki("isin"), a, b, genislik * 1.4F, renk(0xFF8A30, 0.6F * s, true), 0, 1, 0);
				c.serit(katki("isin"), a, b, genislik * 0.5F, renk(0x9FE0FF, s, true), 0, 1, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_KK_ISARET -> {
				if (Ciz.kendiGozunden(e)) return;
				Vec3 m = taban.add(0, h + 0.5, 0);
				c.kure(katki("halka_kalin"), m, 0.7F + 0.1F * Mth.sin(t * 0.5F), t * 0.1F, renk(0x4AA8FF, s, true));
				c.kure(katki("parilti"), m, 0.9F, 0, renk(0xBFE6FF, 0.6F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), e.getBbWidth() + 0.3F, -t * 0.08F, renk(0x4AA8FF, s, true));
			}
			case STIL_KK_KALKAN -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 0.95F, t * 0.08F, renk(0xFFD060, 0.8F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					c.silindir(katki("duvar"), taban, 0.75F, h, 14, renk(0xFFC040, 0.3F * s, true), 3, -t * 0.05F);
				}
			}
			case STIL_KK_DEMIR -> {
				c.yatay(katki("ruzgar"), taban.add(0, 0.08, 0), 1.0F, t * 0.2F, renk(0xFF5020, 0.7F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					c.silindir(katki("duvar"), taban, 0.7F, h * 1.05F, 14, renk(0xD03010, 0.35F * s, true), 3, t * 0.06F);
				}
			}
			case STIL_KK_SAVRULAN -> {
				Vec3 m = taban.add(0, h * 0.5, 0);
				c.kure(katki("patlama"), m, 1.4F, t * 0.3F, renk(0xFF7A20, 0.8F * s, true));
				c.kure(katki("parilti"), m, 1.8F, 0, renk(0xFFC040, 0.5F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

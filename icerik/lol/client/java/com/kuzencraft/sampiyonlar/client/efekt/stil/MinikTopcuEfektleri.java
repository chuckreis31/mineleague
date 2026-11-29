package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.MinikTopcu.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.MinikTopcu;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Minik Topçu görselleri (STIL_MT_*; kimlikler 6600-6699,
 * sabitler {@link MinikTopcu} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(MinikTopcu.class)
public final class MinikTopcuEfektleri extends StilCizici {
	/** Bundan uzun birim yapı sayılır (bomba yüzünde, yere yakın çizilir); bombanın yerden yüksekliği (blok, yalnız görsel). */
	private static final float YAPI_BOYU = 3.5F, YAPI_BOMBA_Y = 1.3F;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_MT_GULLE -> {
				// Gülle: kara demir küre, turuncu alev izi
				ef.izCiz(c, p, 0xFF7A20, 0.6F * boyut, "ruzgar");
				c.kure(katki("parilti"), p, boyut * 2.0F, 0, renk(0xFF8A30, 0.7F * gorunur, true));
				c.kure(saydam("kaya"), p, boyut, t * 0.3F, renk(0x303038, gorunur, false));
			}
			case STIL_MT_BOMBA_ATIS -> {
				ef.izCiz(c, p, 0xFF4020, 0.3F * boyut, "isin");
				c.kure(saydam("kaya"), p, boyut, t * 0.4F, renk(0x502020, gorunur, false));
				c.kure(katki("yildiz"), p.add(0, boyut * 0.8, 0), boyut * 0.8F, t * 0.6F, renk(0xFFD060, gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_MT_PATLAMA -> {
				c.yatay(katki("halka_kalin"), p.add(0, -0.85, 0), boyut * buyu, t * 0.05F, renk(0xFF9030, sonme, true));
				c.kure(katki("patlama"), p, boyut * buyu * 0.9F, t * 0.2F, renk(0xFF7020, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.2F, 0, renk(0xFFD060, 0.8F * sonme, true));
				c.kure(saydam("parilti"), p.add(0, 0.5, 0), boyut * buyu * 1.1F, 0, renk(0x404040, 0.4F * sonme, false));
			}
			case STIL_MT_DUMAN -> c.kure(saydam("parilti"), p, boyut * buyu, 0, renk(0x8A8A8A, 0.6F * sonme, false));
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_MT_BOMBA -> {
				// Patlayıcı Yük: gövdeye yapışık bomba; yığın arttıkça büyür ve daha hızlı yanıp söner
				int n = Math.max(0, Math.round(boyut));
				Vec3 m, yildiz;
				if (h > YAPI_BOYU) {
					// Yapı (kule, inhibitör): bomba gövdenin ortasında havada asılı kalmasın; bakanın gördüğü yüzde, yere yakın
					var ben = net.minecraft.client.Minecraft.getInstance().player;
					Vec3 yon = ben == null ? new Vec3(0, 0, 1) : new Vec3(ben.getX() - taban.x, 0, ben.getZ() - taban.z);
					yon = yon.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : yon.normalize();
					m = taban.add(yon.scale(e.getBbWidth() * 0.5 + 0.2)).add(0, YAPI_BOMBA_Y, 0);
					yildiz = m.add(0, 0.9, 0);
				} else {
					double a = Math.toRadians(e instanceof net.minecraft.world.entity.LivingEntity le ? le.yBodyRot : e.getYRot());
					m = taban.add(-Math.sin(a) * e.getBbWidth() * 0.55, h * 0.55, Math.cos(a) * e.getBbWidth() * 0.55);
					yildiz = taban.add(0, h + 0.35, 0);
				}
				float yanip = 0.5F + 0.5F * Mth.sin(t * (0.3F + 0.25F * n));
				c.kure(saydam("kaya"), m, 0.35F + 0.07F * n, t * 0.1F, renk(0x401818, s, false));
				c.kure(katki("parilti"), m, 0.8F + 0.15F * n, 0, renk(0xFF3020, (0.4F + 0.5F * yanip) * s, true));
				for (int k = 0; k < n; k++) {
					double b = k * TAM / 4 + t * 0.05;
					c.kure(katki("yildiz"), yildiz.add(Math.cos(b) * 0.5, 0, Math.sin(b) * 0.5), 0.3F, t * 0.2F, renk(0xFFA030, s, true));
				}
			}
			case STIL_MT_HIZLI -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), 1.0F, t * 0.3F, renk(0xFF9030, 0.8F * s, true));
					return;
				}
				c.yatay(katki("halka_ince"), taban.add(0, h * 0.45, 0), e.getBbWidth() * 0.9F + 0.2F, t * 0.3F, renk(0xFF9030, 0.8F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, h * 0.75, 0), e.getBbWidth() * 0.7F + 0.2F, -t * 0.4F, renk(0xFFD060, 0.7F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

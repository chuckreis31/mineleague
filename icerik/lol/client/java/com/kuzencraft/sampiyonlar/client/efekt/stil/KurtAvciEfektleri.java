package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.KurtAvci.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;

import com.kuzencraft.sampiyonlar.champion.champions.KurtAvci;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Kurt Avcı görselleri (STIL_KA_*; kimlikler 1700-1799,
 * sabitler {@link KurtAvci} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(KurtAvci.class)
public final class KurtAvciEfektleri extends StilCizici {
	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KA_ISIRIK -> {
				// Kapanan çene: iki kızıl hilal üstten ve alttan birbirine yaklaşır
				float kapan = Math.min(1, o * 2.2F);
				c.kure(katki("hilal"), p.add(0, 0.35 * (1 - kapan), 0), boyut * 1.1F, (float) Math.PI, renk(0xFF3040, sonme, true));
				c.kure(katki("hilal"), p.add(0, -0.35 * (1 - kapan), 0), boyut * 1.1F, 0, renk(0xFF3040, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.3F, 0, renk(0xC81020, sonme * 0.7F, true));
			}
			case STIL_KA_DALGA -> {
				c.yatay(katki("halka_kalin"), p.add(0, -0.9, 0), boyut * buyu, t * 0.03F, renk(0xA8C0E0, sonme, true));
				c.yatay(katki("halka_ince"), p.add(0, -0.6, 0), boyut * buyu * 0.7F, -t * 0.05F, renk(0xFFFFFF, sonme * 0.7F, true));
				c.kure(katki("patlama"), p, boyut * buyu * 0.35F, t * 0.1F, renk(0x8AA8D0, sonme * 0.5F, true));
			}
			case STIL_KA_PENCE -> {
				// Üç paralel pençe izi
				for (int k = -1; k <= 1; k++) {
					c.kure(katki("hilal"), p.add(0, k * 0.22, 0), boyut * buyu * 0.8F, 0.5F, renk(k == 0 ? 0xFFFFFF : 0xFF3040, sonme, true));
				}
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_KA_KAN_IZI -> {
				c.yatay(saydam("daire"), p, r, 0.7F, renk(0x5A0808, 0.75F * (1 - o), false));
				c.yatay(katki("parilti"), p.add(0, 0.01, 0), r * 0.8F, 0, renk(0xC01020, 0.35F * (1 - o), true));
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
			case STIL_KA_SICRAMA -> {
				c.tup(katki("akis"), a, b, genislik * 0.5F * (1 - o), 6, renk(0xC82838, 1 - o, true), -t * 0.7F, uzunluk / 3, 0);
				c.tup(katki("akis"), a, b, genislik * 0.15F * (1 - o), 6, renk(0xFFE0E0, 1 - o, true), -t * 0.7F, uzunluk / 3, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KA_AV -> {
				float nabiz = 0.85F + 0.15F * Mth.sin(t * 0.4F);
				c.kure(katki("parilti"), taban.add(0, h + 0.5, 0), 0.7F * nabiz, 0, renk(0xFF2030, s, true));
				c.kure(katki("halka_ince"), taban.add(0, h + 0.5, 0), 0.9F, t * 0.1F, renk(0xC81020, s, true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.06, 0), boyut, t * 0.06F, renk(0xC81020, 0.7F * s, true));
			}
			case STIL_KA_ULUMA -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut * 1.1F, t * 0.05F, renk(0x8AA8D0, 0.7F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					c.silindir(katki("duvar"), taban, boyut * 0.8F, h * 0.9F, 16, renk(0xA8C0E0, 0.3F * s, true), 3, -t * 0.06F);
				}
			}
			case STIL_KA_BASTIRMA -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut * 1.2F, -t * 0.08F, renk(0xE82838, 0.8F * s, true));
				c.yatay(saydam("daire"), taban.add(0, 0.05, 0), boyut * 1.1F, 0, renk(0x3A0408, 0.5F * s, false));
				if (!Ciz.kendiGozunden(e)) {
					for (int k = -1; k <= 1; k++) {
						c.kure(katki("hilal"), taban.add(0, h * 0.6 + k * 0.25, 0), 0.9F, 0.5F + t * 0.02F, renk(0xFF3040, 0.9F * s, true));
					}
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

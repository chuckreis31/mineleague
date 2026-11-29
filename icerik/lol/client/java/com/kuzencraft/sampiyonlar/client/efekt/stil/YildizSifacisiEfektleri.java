package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.YildizSifacisi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.YildizSifacisi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Yıldız Şifacısı görselleri (STIL_YS_*; kimlikler 1000-1099,
 * sabitler {@link YildizSifacisi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(YildizSifacisi.class)
public final class YildizSifacisiEfektleri extends StilCizici {
	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_YS_CARPMA -> {
				c.yatay(katki("halka_kalin"), p.add(0, 0.08, 0), boyut * buyu * 1.1F, t * 0.04F, renk(0xFFD860, sonme, true));
				c.yatay(katki("yildiz"), p.add(0, 0.1, 0), boyut * buyu * 1.4F, 0.3F, renk(0xFFF0B0, sonme, true));
				c.kure(katki("patlama"), p.add(0, 0.7, 0), boyut * buyu * 1.2F, t * 0.1F, renk(0xFFE890, sonme, true));
				c.kure(katki("parilti"), p.add(0, 0.7, 0), boyut * buyu * 1.4F, 0, renk(0x9AFFB0, sonme * 0.6F, true));
			}
			case STIL_YS_SIFA -> {
				// Ayaktan yükselen, dönerek açılan küçük yıldızlar
				for (int k = 0; k < 5; k++) {
					double a = k * TAM / 5 + t * 0.15;
					Vec3 q = p.add(Math.cos(a) * boyut * 0.5, 0.2 + o * 2.0 + k * 0.1, Math.sin(a) * boyut * 0.5);
					c.kure(katki("yildiz"), q, 0.45F, t * 0.3F, renk(k % 2 == 0 ? 0xFFE070 : 0x8AFFA0, sonme, true));
				}
				c.yatay(katki("halka_ince"), p.add(0, 0.06, 0), boyut * buyu, 0, renk(0x8AFFA0, sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_YS_UYARI -> {
				float s = solma(o, 0.1F, 0.0F);
				c.yatay(katki("halka_ince"), p, r * 1.05F, t * 0.03F, renk(0xFFE070, s, true));
				c.yatay(katki("daire"), p.add(0, -0.01, 0), r * o, 0, renk(0xFFD040, 0.25F * s, true));
			}
			case STIL_YS_ESITLEME -> {
				float s = solma(o, 0.08F, 0.1F);
				c.yatay(katki("halka_kalin"), p, r * 1.05F, t * 0.02F, renk(0x7AFF8A, s, true));
				c.yatay(katki("yildiz"), p.add(0, 0.01, 0), r * 1.3F, -t * 0.02F, renk(0xFFE070, 0.6F * s, true));
				c.yatay(katki("daire"), p.add(0, -0.01, 0), r, 0, renk(0x3AC86A, 0.2F * s, true));
				c.silindir(katki("duvar"), p, r, 0.8F, 28, renk(0x9AFFA0, 0.3F * s, true), 5, -t * 0.03F);
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void sutun(Ciz c, Efektler.Sutun ef, float o, float t, float s) {
		Vec3 p = ef.p;
		float r = ef.r;
		float h = ef.h;
		switch (ef.stil) {
			case STIL_YS_DILEK -> {
				c.silindir(katki("duvar"), p, r, h, 20, renk(0x9AFFB0, s, true), 3, -t * 0.08F);
				c.silindir(katki("duvar"), p, r * 0.4F, h, 12, renk(0xFFE890, s, true), 2, -t * 0.12F);
				c.kure(katki("yildiz"), p.add(0, 1.2, 0), r * 2.2F, t * 0.05F, renk(0xFFF0B0, s, true));
				return;
			}
			default -> super.sutun(c, ef, o, t, s);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_YS_KOK -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut, t * 0.05F, renk(0x6AFF8A, s, true));
				c.silindir(katki("duvar"), taban, boyut * 0.9F, h * 0.5F, 16, renk(0x9AFFA0, 0.4F * s, true), 4, -t * 0.05F);
			}
			case STIL_YS_SUSTUR -> c.yatay(katki("halka_ince"), taban.add(0, h + 0.3, 0), boyut, t * 0.1F, renk(0xFFE070, s, true));
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void dusen(Ciz c, Efektler.Dusen ef, Vec3 p, float o, float t) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_YS_YILDIZ -> {
				c.serit(katki("isin"), p, p.add(0, 4, 0), boyut * 0.9F, renk(0xFFD860, 0.7F, true), t * 0.2F, 1, 0);
				c.kure(katki("parilti"), p, boyut * 2.4F, 0, renk(0xFFE070, 0.9F, true));
				c.kure(katki("yildiz"), p, boyut * 1.8F, t * 0.3F, renk(0xFFFFFF, 1, true));
				return;
			}
			default -> super.dusen(c, ef, p, o, t);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		float kalinlik = ef.kalinlik;
		switch (ef.stil) {
			case STIL_YS_BAGIS -> {
				c.serit(katki("isin"), a, b, kalinlik * 2.0F, renk(0x8AFFA0, 0.8F * s, true), -t * 0.4F, uz / 3, 0);
				c.serit(katki("isin"), a, b, kalinlik * 0.7F, renk(0xFFF0A0, s, true), -t * 0.6F, uz / 3, 0);
				c.kure(katki("yildiz"), a.add(b.subtract(a).scale((t * 0.12) % 1)), 0.6F, t * 0.3F, renk(0xFFFFFF, s, true));
			}
			default -> super.bag(c, ef, a, b, o, t, s, uz);
		}
	}
}

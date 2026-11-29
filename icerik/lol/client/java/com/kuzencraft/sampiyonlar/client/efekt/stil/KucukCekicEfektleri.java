package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.KucukCekic.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.KucukCekic;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Küçük Çekiç görselleri (STIL_KC_*; kimlikler 5500-5599,
 * sabitler {@link KucukCekic} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(KucukCekic.class)
public final class KucukCekicEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KC_KALKAN_UCUS -> {
				// Dönen yuvarlak kalkan: altın kenar, gümüş göbek
				ef.izCiz(c, p, 0xFFD060, 0.3F * boyut, "isin");
				c.kure(katki("halka_kalin"), p, boyut * 1.1F, t * 0.9F, renk(0xFFD060, gorunur, true));
				c.kure(saydam("kaya"), p, boyut * 0.8F, t * 0.9F, renk(0xC8C8D8, gorunur, false));
			}
			case STIL_KC_HUKUM_DALGA -> {
				// Hüküm Çekici dalgası: altın-beyaz şok dalgası
				ef.izCiz(c, p, 0xFFE080, 0.9F * boyut, "ruzgar");
				c.kure(katki("halka_kalin"), p, boyut * 2.0F, t * 0.4F, renk(0xFFF0B0, gorunur, true));
				c.kure(katki("parilti"), p, boyut * 2.6F, 0, renk(0xFFB830, 0.7F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KC_DURUS_ISABET, STIL_KC_ISABET -> {
				c.kure(katki("simsek"), p, boyut * buyu * 1.3F, t * 0.4F, renk(0xFFE070, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.5F, 0, renk(0xFFB020, sonme * 0.8F, true));
			}
			case STIL_KC_CIVI -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.4F, t * 0.2F, renk(0xFFF0C0, sonme, true));
				c.kure(katki("patlama"), p, boyut * buyu * 1.2F, t * 0.3F, renk(0xFFA020, sonme, true));
				c.kure(katki("halka_kalin"), p, boyut * buyu * 1.8F, 0, renk(0xFFD060, sonme * 0.7F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		switch (ef.stil) {
			case STIL_KC_KALKAN_YERDE -> {
				// Yerde yatan yuvarlak kalkan (ilk saniye: düşüyor)
				float s = solma(o, 0.0F, 0.08F);
				Vec3 m = p.add(0, 0.08 + Math.max(0, 1.4 * (1 - o * 5)), 0);
				c.yatay(saydam("kaya"), m, 0.55F, 0, renk(0xB8B8C8, s, false));
				c.yatay(katki("halka_kalin"), m.add(0, 0.02, 0), 0.62F, 0, renk(0xFFD060, s, true));
				c.yatay(katki("parilti"), m.add(0, 0.03, 0), 0.9F + 0.15F * Mth.sin(t * 0.3F), 0, renk(0xFFC040, 0.5F * s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		int stil = ef.stil;
		Vec3 a = ef.a;
		Vec3 b = ef.b;
		float genislik = ef.genislik;
		switch (ef.stil) {
			case STIL_KC_SOK, STIL_KC_SOK_PATLAMA -> {
				boolean patla = stil == STIL_KC_SOK_PATLAMA;
				float s = patla ? 1 - o : solma(o, 0.05F, 0.05F);
				Vec3 aa = a.add(0, 0.06, 0), bb = b.add(0, 0.06, 0);
				Vec3 e = bb.subtract(aa);
				int n = Math.max(1, (int) Math.ceil(uzunluk / genislik));
				for (int i = 0; i <= n; i++) {
					Vec3 m = aa.add(e.scale(i / (double) n));
					c.yatay(katki("catlak"), m, genislik * 0.6F, i * 0.9F, renk(0xFFD060, (patla ? 1F : 0.5F + 0.5F * o) * s, true));
					if (patla) c.kure(katki("parilti"), m.add(0, 0.4 + o, 0), genislik * 0.8F * s, 0, renk(0xFFB020, s, true));
				}
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KC_KALKAN_AL -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.0F, t * 0.08F, renk(0xFFD060, 0.7F * s, true));
					return;
				}
				c.silindir(katki("duvar"), taban, e.getBbWidth() * 0.75F + 0.2F, h * 0.9F, 14, renk(0xFFD060, 0.35F * s, true), 4, -t * 0.04F);
			}
			case STIL_KC_DURUS -> {
				// Sarsılmaz Duruş: çevrede altın aura halkası (boyut = yarıçap)
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut, t * 0.1F, renk(0xFFD060, 0.8F * s, true));
				c.silindir(katki("duvar"), taban, boyut, 1.2F, 32, renk(0xFFB830, 0.25F * s, true), 8, -t * 0.05F);
			}
			case STIL_KC_HUKUM_YUK -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 0.8F + o * 1.2F, t * 0.1F, renk(0xFFE080, 0.8F * s, true));
					return;
				}
				c.kure(katki("parilti"), taban.add(0, h + 0.5, 0), 0.8F + o * 2.2F, 0, renk(0xFFD060, 0.8F * s, true));
				c.kure(katki("yildiz"), taban.add(0, h + 0.5, 0), 0.6F + o * 1.6F, t * 0.3F, renk(0xFFF4C0, s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.BuharGolemi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;

import com.kuzencraft.sampiyonlar.champion.champions.BuharGolemi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Buhar Golemi görselleri (STIL_BG_*; kimlikler 16100-16199,
 * sabitler {@link BuharGolemi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(BuharGolemi.class)
public final class BuharGolemiEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_BG_KANCA -> {
				// Roket Kancası: pirinç pençe, arkasında buhar ve sarı kıvılcım
				ef.izCiz(c, p, 0xE8F0F8, 0.5F * boyut, "ruzgar");
				c.kure(saydam("kaya"), p, boyut * 0.8F, t * 0.2F, renk(0xD8A040, gorunur, false));
				c.kure(katki("simsek"), p, boyut * 1.4F, t * 0.6F, renk(0xFFF080, 0.8F * gorunur, true));
				c.kure(katki("parilti"), p, boyut * 1.6F, 0, renk(0xFFC040, 0.5F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_BG_ALAN -> {
				// Statik Alan: dışa açılan elektrik kubbesi
				Vec3 yer = p.add(0, 0.08, 0);
				float r = boyut * (0.3F + 0.7F * (float) Math.sqrt(o));
				c.yatay(katki("halka_kalin"), yer, r, t * 0.1F, renk(0x80C0FF, sonme, true));
				c.silindir(katki("simsek"), yer, r, 2.2F, 32, renk(0xFFF080, sonme * 0.7F, true), 8, t * 0.2F);
				c.silindir(katki("duvar"), yer, r * 0.98F, 1.4F, 32, renk(0x4080FF, sonme * 0.4F, true), 6, -t * 0.1F);
				c.kure(katki("parilti"), p.add(0, 1.2, 0), 2.5F * (1 - o), 0, renk(0xE0F0FF, sonme, true));
			}
			case STIL_BG_ISABET -> {
				c.kure(katki("simsek"), p, boyut * buyu * 1.4F, t * 0.5F, renk(0xFFF080, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.2F, 0, renk(0x80C0FF, sonme * 0.8F, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		int stil = ef.stil;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_BG_YUMRUK -> {
				// Güç Yumruğu hazır: elde parlayan turuncu yumruk (kendi gözünde ekranın alt köşesinde küçük)
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 0.9F, t * 0.1F, renk(0xFF9030, 0.7F * s, true));
					return;
				}
				Vec3 el = taban.add(Math.cos(Math.toRadians(e.getYRot())) * -0.4, h * 0.45, Math.sin(Math.toRadians(e.getYRot())) * -0.4);
				c.kure(katki("parilti"), el, 1.0F + 0.15F * Mth.sin(t * 0.4F), 0, renk(0xFF9030, s, true));
				c.kure(katki("simsek"), el, 0.8F, t * 0.5F, renk(0xFFF080, 0.7F * s, true));
			}
			case STIL_BG_ISARET -> {
				// Statik Alan işareti: hedefin üstünde çatırdayan şimşek (boyut = işaret sayısı)
				Vec3 ust = taban.add(0, h + 0.5, 0);
				c.kure(katki("simsek"), ust, 0.7F + 0.15F * boyut, t * 0.7F, renk(0xFFF080, s, true));
				c.kure(katki("parilti"), ust, 0.8F, 0, renk(0x80C0FF, 0.6F * s, true));
			}
			case STIL_BG_HIZ -> {
				// Aşırı Yük: ayakta buhar halkası, gövdede kıvılcım
				c.yatay(katki("ruzgar"), taban.add(0, 0.08, 0), 1.0F, -t * 0.3F, renk(0xE8F0F8, 0.7F * s, true));
				if (!Ciz.kendiGozunden(e)) c.silindir(katki("simsek"), taban, e.getBbWidth() * 0.7F, h * 0.8F, 12, renk(0xFFF080, 0.4F * s, true), 3, t * 0.3F);
			}
			case STIL_BG_BARIYER -> {
				// Mana Bariyeri (mavi petek) / Kalın Deri (gri-yeşil pullu kabuk)
				int rgb = stil == STIL_BG_BARIYER ? 0x60A0FF : 0xA0B090;
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.0F, t * 0.08F, renk(rgb, 0.7F * s, true));
					return;
				}
				c.silindir(katki("duvar"), taban, e.getBbWidth() * 0.8F + 0.2F, h * 1.05F, 16, renk(rgb, 0.45F * s, true), 4, -t * 0.04F);
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), e.getBbWidth() * 0.8F + 0.3F, t * 0.08F, renk(rgb, 0.8F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		float kalinlik = ef.kalinlik;
		switch (ef.stil) {
			case STIL_BG_ZINCIR -> {
				c.serit(katki("zincir"), a, b, kalinlik * 1.4F, renk(0xC0C0C8, s, true), -t * 0.1F, uz / 0.7F, 0);
				c.serit(katki("simsek"), a, b, kalinlik * 2.6F, renk(0xFFF080, 0.5F * s, true), -t * 0.3F, uz / 2, 0);
			}
			default -> super.bag(c, ef, a, b, o, t, s, uz);
		}
	}
}

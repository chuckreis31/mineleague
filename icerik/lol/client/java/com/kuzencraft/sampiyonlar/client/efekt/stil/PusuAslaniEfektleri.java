package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.PusuAslani.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;

import com.kuzencraft.sampiyonlar.champion.champions.PusuAslani;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Rengar görselleri (STIL_PA_*; kimlikler 23301-23399, sabitler {@link PusuAslani} sınıfında). Kızıl av izi, kemik beyazı
 * pençe darbeleri, kahverengi-altın yele tozu. Bağlam: {@link StilCizici}.
 */
@StilSahibi(PusuAslani.class)
public final class PusuAslaniEfektleri extends StilCizici {
	private static final int KIZIL = 0xE0302A, KIZIL_K = 0x5A0E0C, KEMIK = 0xF2E8CC, ALTIN = 0xE0A040, KOYU = 0x1A120C;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		if (ef.stil == STIL_PA_BOLA) {
			// Bola: iki kemik ağırlık arasında dönen ip (hilal), ardında soluk iz
			float b = ef.boyut;
			ef.izCiz(c, p, ALTIN, 0.35F * b, "akis");
			c.kure(katki("hilal"), p, b * 1.8F, t * 0.6F, renk(ALTIN, gorunur, true));
			c.kure(katki("halka_ince"), p, b * 1.4F, -t * 0.6F, renk(KEMIK, 0.8F * gorunur, true));
			c.kure(saydam("daire"), p, b * 0.6F, 0, renk(KOYU, 0.7F * gorunur, false));
			return;
		}
		super.mermi(c, ef, p, t, gorunur);
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float b = ef.boyut;
		switch (ef.stil) {
			case STIL_PA_PENCE -> {
				// Üç pençe izi: kemik beyazı hilaller çapraz, kızıl parıltı
				for (int i = 0; i < 3; i++) {
					c.kure(katki("hilal"), p.add(0, (i - 1) * 0.18, 0), b * buyu * (0.9F + 0.1F * i), 0.9F + i * 0.25F, renk(i == 1 ? KEMIK : KIZIL, sonme, true));
				}
				c.kure(katki("parilti"), p, b * buyu * 1.1F, 0, renk(KIZIL, 0.5F * sonme, true));
			}
			case STIL_PA_KUKREME -> {
				// Kükreme: yerde genişleyen iki halka, havada ses dalgası halkaları
				c.yatay(saydam("daire"), p.add(0, -0.95, 0), b * buyu, 0, renk(KIZIL_K, 0.35F * sonme, false));
				c.yatay(katki("halka_kalin"), p.add(0, -0.94, 0), b * buyu, t * 0.04F, renk(ALTIN, sonme, true));
				c.yatay(katki("halka_ince"), p.add(0, -0.93, 0), b * buyu * 0.75F, -t * 0.06F, renk(KIZIL, sonme, true));
				for (int i = 0; i < 3; i++) {
					float r = b * buyu * (0.35F + 0.2F * i);
					c.kure(katki("halka_ince"), p.add(0, 0.2, 0), r, t * 0.05F, renk(KEMIK, 0.5F * sonme * (1 - 0.25F * i), true));
				}
			}
			case STIL_PA_GUCLU -> {
				// Vahşet harcandı: kızıl yıldız patlaması
				c.kure(katki("yildiz"), p, b * buyu, t * 0.3F, renk(KIZIL, sonme, true));
				c.kure(katki("halka_kalin"), p, b * buyu * 0.8F, -t * 0.2F, renk(ALTIN, 0.8F * sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		if (ef.stil == STIL_PA_SICRAMA) {
			// Sıçrama izi: kızıl akış şeridi, ortada kemik beyazı çizgi
			float s = 1 - o;
			c.serit(katki("akis"), ef.a, ef.b, ef.genislik * 1.5F, renk(KIZIL, 0.6F * s, true), t * 0.25F, uzunluk * 0.5F, 0);
			c.serit(katki("isin"), ef.a, ef.b, ef.genislik * 0.35F, renk(KEMIK, s, true), 0, 1, 0);
			return;
		}
		super.isin(c, ef, o, t, uzunluk);
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		boolean kendi = Ciz.kendiGozunden(e);
		switch (ef.stil) {
			case STIL_PA_Q -> {
				// Yabani hazır: ayakta kızıl halka, elde parıltı
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), 0.7F * ef.boyut, t * 0.2F, renk(KIZIL, 0.85F * s, true));
				if (!kendi) c.kure(katki("parilti"), taban.add(0, h * 0.55, 0), 0.7F * ef.boyut, 0, renk(KIZIL, 0.35F * s, true));
			}
			case STIL_PA_BOLA_SARIM -> {
				// Bola dolandı: bacaklarda iki dönen halka (kökte kalın)
				boolean kok = ef.boyut > 1.1F;
				c.yatay(katki(kok ? "halka_kalin" : "halka_ince"), taban.add(0, 0.3, 0), 0.6F, t * 0.25F, renk(ALTIN, s, true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.55, 0), 0.5F, -t * 0.3F, renk(KEMIK, 0.8F * s, true));
			}
			case STIL_PA_R -> {
				// Av: ayak izi gibi koyu leke ve kızıl göz parıltısı (kamuflajda istemci çizimi zaten soluk)
				c.yatay(saydam("daire"), taban.add(0, 0.03, 0), 0.9F, 0, renk(KOYU, 0.35F * s, false));
				c.yatay(katki("halka_ince"), taban.add(0, 0.04, 0), 1.0F, t * 0.05F, renk(KIZIL, 0.45F * s, true));
				if (!kendi) c.kure(katki("parilti"), taban.add(0, h * 0.85, 0), 0.35F, 0, renk(KIZIL, 0.6F * s * (0.8F + 0.2F * Mth.sin(t * 0.3F)), true));
			}
			case STIL_PA_ISARET -> {
				// Tespit edilen av: başının üstünde dönen kızıl göz (yıldız + halka)
				Vec3 tepe = taban.add(0, h + 0.6, 0);
				c.kure(katki("halka_kalin"), tepe, 0.45F, t * 0.1F, renk(KIZIL, s, true));
				c.kure(katki("yildiz"), tepe, 0.3F, -t * 0.15F, renk(KEMIK, 0.9F * s, true));
			}
			case STIL_PA_VAHSET -> {
				// 4 Vahşet: ayakta nabız gibi atan kızıl halka
				float nabiz = 0.75F + 0.25F * Mth.sin(t * 0.35F);
				c.yatay(katki("halka_kalin"), taban.add(0, 0.05, 0), 0.75F * nabiz, t * 0.1F, renk(KIZIL, 0.8F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

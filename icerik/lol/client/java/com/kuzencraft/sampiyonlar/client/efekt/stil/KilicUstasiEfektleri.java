package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.KilicUstasi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.KilicUstasi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Kılıç Ustası görselleri (STIL_KU_*; kimlikler 1300-1399,
 * sabitler {@link KilicUstasi} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(KilicUstasi.class)
public final class KilicUstasiEfektleri extends StilCizici {
	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		int stil = ef.stil;
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		int id = ef.id;
		switch (ef.stil) {
			case STIL_KU_KESIK, STIL_KU_CIFTE -> {
				// Çapraz kılıç izleri: dikey düzlemde, rastgele açılarla (id'den), hızla açılıp sönen
				boolean alfa = stil == STIL_KU_KESIK;
				int adet = alfa ? 3 : 2;
				for (int k = 0; k < adet; k++) {
					float aci = (float) (id * 1.7 + k * TAM / adet);
					c.dikey(katki("hilal"), p.add(0, -boyut * 0.5, 0), boyut * buyu * 1.4F, boyut * buyu * 1.4F, aci, (k - 1) * 0.5F,
							renk(alfa ? 0x9AFF6A : 0xFFFFFF, sonme, true));
				}
				c.kure(katki("yildiz"), p, boyut * buyu * 0.8F, t * 0.3F, renk(alfa ? 0xEFFF9A : 0xFFFFFF, sonme, true));
				if (alfa) c.kure(katki("parilti"), p, boyut * buyu * 1.4F, 0, renk(0x6AFF8A, sonme * 0.6F, true));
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
			case STIL_KU_ALFA_IZ -> {
				c.tup(katki("akis"), a, b, genislik * 0.5F * (1 - o), 6, renk(0x9AFF6A, 1 - o, true), -t * 0.6F, uzunluk / 3, 0);
				c.tup(katki("akis"), a, b, genislik * 0.18F * (1 - o), 6, renk(0xFFFFFF, 1 - o, true), -t * 0.6F, uzunluk / 3, 0);
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KU_MEDITASYON -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut, t * 0.03F, renk(0xFFD860, 0.8F * s, true));
				c.yatay(katki("yildiz"), taban.add(0, 0.08, 0), boyut * 1.3F, -t * 0.02F, renk(0xFFF0B0, 0.5F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					c.silindir(katki("duvar"), taban, boyut * 0.8F, h * 1.1F, 16, renk(0xFFE070, 0.3F * s, true), 3, -t * 0.03F);
				}
				for (int k = 0; k < 4; k++) {
					double a = k * TAM / 4 + t * 0.08;
					Vec3 q = taban.add(Math.cos(a) * boyut * 0.9, (t * 0.04 + k * 0.25) % 1 * h * 1.2, Math.sin(a) * boyut * 0.9);
					c.kure(katki("parilti"), q, 0.4F, 0, renk(0xFFE890, s, true));
				}
			}
			case STIL_KU_WUJU -> {
				// Bel hizasında yeşil kılıç parıltısı (birinci şahısta ayakta halka)
				double y = Ciz.kendiGozunden(e) ? 0.06 : h * 0.45;
				c.yatay(katki("halka_ince"), taban.add(0, y, 0), boyut, t * 0.15F, renk(0x7AFF5A, 0.8F * s, true));
				c.yatay(katki("kilic"), taban.add(0, y + 0.02, 0), boyut * 1.2F, -t * 0.1F, renk(0xC8FF9A, 0.6F * s, true));
			}
			case STIL_KU_DAGLI -> {
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), boyut, t * 0.3F, renk(0xB06AFF, 0.8F * s, true));
				c.yatay(katki("ruzgar"), taban.add(0, 0.1, 0), boyut * 1.4F, -t * 0.25F, renk(0xFFD860, 0.6F * s, true));
				if (!Ciz.kendiGozunden(e)) {
					c.silindir(katki("ruzgar"), taban, boyut * 0.75F, h, 14, renk(0xC89AFF, 0.35F * s, true), 3, -t * 0.08F);
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

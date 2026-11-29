package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.KocaYurek.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.KocaYurek;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Koca Yürek görselleri (STIL_KY_*; kimlikler 4900-4999,
 * sabitler {@link KocaYurek} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 */
@StilSahibi(KocaYurek.class)
public final class KocaYurekEfektleri extends StilCizici {
	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KY_BUZ -> {
				// Kış Isırığı: dönen buz kütlesi, beyaz buğu izi
				ef.izCiz(c, p, 0xB0E8FF, 0.6F * boyut, "ruzgar");
				c.kure(katki("yildiz"), p, boyut * 1.6F, t * 0.5F, renk(0xD8F4FF, gorunur, true));
				c.kure(saydam("kaya"), p, boyut * 1.0F, -t * 0.4F, renk(0x9AD0F0, gorunur, false));
				c.kure(katki("parilti"), p, boyut * 2.2F, 0, renk(0x5AB0FF, 0.6F * gorunur, true));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KY_ISABET -> {
				c.kure(katki("yildiz"), p, boyut * buyu * 1.4F, t * 0.3F, renk(0xE0F8FF, sonme, true));
				c.kure(katki("patlama"), p, boyut * buyu * 1.2F, t * 0.2F, renk(0x7AC8F0, sonme * 0.8F, true));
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
			case STIL_KY_YARIK -> {
				// Buzul Yarığı: ilerleyen buz sivrileri (yolun öndeki kısmı yükselir)
				float s = 1 - o;
				Vec3 e = b.subtract(a);
				double n = Math.max(1, Math.floor(uzunluk / 0.9));
				Vec3 yan = new Vec3(-e.z, 0, e.x);
				yan = yan.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : yan.normalize();
				for (int i = 0; i <= n; i++) {
					float k = (float) (i / n);
					if (k > o * 3) break;
					Vec3 m = a.add(e.scale(k)).add(yan.scale(((i * 7) % 5 - 2) * genislik * 0.12));
					float yuk = Math.min(1, (o * 3 - k) * 2) * (1.2F + (i % 3) * 0.4F);
					c.dikey(katki("kilic"), m, genislik * 0.35F, yuk * 1.6F, (float) Math.atan2(e.x, -e.z) + i, 0, renk(0xBEEBFF, s, true));
					c.dikey(katki("kilic"), m, genislik * 0.35F, yuk * 1.6F, (float) Math.atan2(e.x, -e.z) + i + 1.57F, 0, renk(0x7AC8F0, s, true));
				}
			}
			case STIL_KY_BUZ_ALAN -> {
				// Buz alanı: yerde açık mavi şerit
				float s = solma(o, 0.05F, 0.15F);
				Vec3 aa = a.add(0, 0.05, 0), bb = b.add(0, 0.05, 0);
				Vec3 e = bb.subtract(aa);
				int n = Math.max(1, (int) Math.ceil(uzunluk / genislik));
				for (int i = 0; i <= n; i++) {
					Vec3 m = aa.add(e.scale(i / (double) n));
					c.yatay(saydam("daire"), m, genislik * 0.55F, 0, renk(0x9AD8F8, 0.45F * s, false));
					c.yatay(katki("catlak"), m.add(0, 0.01, 0), genislik * 0.5F, i * 0.7F, renk(0xD8F4FF, 0.6F * s, true));
				}
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KY_KALKAN -> {
				// Kırılmaz: önde dev kapı kalkanı (boyut = yatay açı, derece); birinci şahısta ekranı kapatmasın diye soluk
				double yaw = Math.toRadians(boyut);
				Vec3 yon = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
				float alfa = Ciz.kendiGozunden(e) ? 0.25F : 1F;
				Vec3 on = taban.add(yon.scale(e.getBbWidth() * 0.5 + 0.7));
				float aci = (float) Math.atan2(yon.x, -yon.z);
				// Kapı iki yüzlü: arkadan (F5) da görünsün
				c.dikey(saydam("kaya"), on, 2.2F, 2.6F, aci, 0, renk(0x8A6A48, 0.9F * alfa * s, false));
				c.dikey(saydam("kaya"), on, 2.2F, 2.6F, aci + (float) Math.PI, 0, renk(0x6A5038, 0.9F * alfa * s, false));
				c.dikey(katki("halka_kalin"), on.add(yon.scale(0.05)).add(0, 0.4, 0), 1.6F, 1.6F, aci, 0, renk(0xB0E0FF, 0.8F * alfa * s, true));
				c.dikey(katki("parilti"), on.add(yon.scale(0.08)).add(0, -0.2, 0), 3.0F, 3.0F, aci, 0, renk(0x6AB8F0, 0.45F * alfa * s, true));
			}
			case STIL_KY_YIGIN -> {
				// Sarsıcı Darbeler: hedefin üstünde yığın kadar buz yumruğu (4. yığında büyük parlama)
				int n = Math.max(1, Math.round(boyut));
				Vec3 ust = taban.add(0, h + 0.5, 0);
				for (int k = 0; k < Math.min(4, n); k++) {
					double a = k * TAM / 4 - Math.PI / 4;
					c.kure(katki("yildiz"), ust.add(Math.cos(a) * 0.4, 0, Math.sin(a) * 0.4), 0.45F, t * 0.2F + k, renk(0xC8F0FF, s, true));
				}
				if (n >= 4) c.kure(katki("parilti"), ust, 1.6F, 0, renk(0x5AB0FF, 0.7F * s, true));
			}
			case STIL_KY_DIRENC -> {
				if (Ciz.kendiGozunden(e)) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 1.0F, t * 0.08F, renk(0x9AD8FF, 0.7F * s, true));
					return;
				}
				c.silindir(katki("duvar"), taban, e.getBbWidth() * 0.75F + 0.2F, h * 0.9F, 14, renk(0xB0E8FF, 0.4F * s, true), 4, -t * 0.04F);
				c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), e.getBbWidth() * 0.8F + 0.3F, t * 0.08F, renk(0x7AC8F0, 0.8F * s, true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

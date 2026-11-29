package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.DoymazCanavar.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.DoymazCanavar;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Doymaz Canavar görselleri (STIL_DC_*; kimlikler 5700-5799,
 * sabitler {@link DoymazCanavar} sınıfında). Yöntemlerin bağlamı ve varsayılan görünümler: {@link StilCizici}.
 * Renkler: koyu mor + kemik beyazı.
 */
@StilSahibi(DoymazCanavar.class)
public final class DoymazCanavarEfektleri extends StilCizici {
	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_DC_YARIK -> {
				// Yerden fışkıran mor kemik dikenler (halka biçiminde) + koyu çukur
				Vec3 yer = p.add(0, 0.05, 0);
				c.yatay(saydam("catlak"), yer, boyut * 1.1F, 0.3F, renk(0x2A0A3A, 0.9F * sonme, false));
				c.yatay(katki("halka_kalin"), yer.add(0, 0.02, 0), boyut * (0.8F + 0.4F * o), t * 0.1F, renk(0xB050FF, sonme, true));
				float yuk = Math.min(1, o * 4) * (1 - o * 0.6F);
				for (int k = 0; k < 7; k++) {
					double a = k * TAM / 7 + 0.4;
					float rr = boyut * (k % 2 == 0 ? 0.35F : 0.7F);
					Vec3 m = yer.add(Math.cos(a) * rr, 0, Math.sin(a) * rr);
					c.dikey(katki("kilic"), m, 0.45F, yuk * (1.6F + (k % 3) * 0.4F), (float) a, 0, renk(0xE8D8F8, sonme, true));
					c.dikey(katki("kilic"), m, 0.45F, yuk * (1.6F + (k % 3) * 0.4F), (float) a + 1.57F, 0, renk(0x9A40E0, sonme, true));
				}
			}
			case STIL_DC_ISIRIK -> {
				// Kapanan dev çene: iki dikey hilal birbirine yaklaşır, aralarında dişler
				float kapan = Math.min(1, o * 2.5F);
				float aralik = boyut * 0.6F * (1 - kapan);
				c.kure(katki("hilal"), p.add(0, aralik, 0), boyut * 1.1F, 0, renk(0xF0E8F8, sonme, true));
				c.kure(katki("hilal"), p.add(0, -aralik, 0), boyut * 1.1F, (float) Math.PI, renk(0xF0E8F8, sonme, true));
				c.kure(saydam("karanlik_kure"), p, boyut * 0.8F * (1 - kapan * 0.5F), t * 0.2F, renk(0xFFFFFF, sonme * 0.8F, false));
				c.kure(katki("parilti"), p, boyut * 1.6F, 0, renk(0x8A20C0, 0.6F * sonme, true));
			}
			case STIL_DC_BUYUME -> {
				Vec3 yer = p.add(0, 0.06, 0);
				float r = boyut * (0.4F + 0.8F * o);
				c.yatay(katki("halka_kalin"), yer, r, t * 0.2F, renk(0xB050FF, sonme, true));
				c.silindir(katki("duvar"), yer, r * 0.8F, 2.4F * (1 - o), 20, renk(0x8A30D0, sonme * 0.6F, true), 4, -t * 0.1F);
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_DC_YARIK_UYARI -> {
				// Mor çatlak dairesi; içi koyulaşarak dolar
				c.yatay(katki("halka_ince"), p, r * 1.1F, t * 0.05F, renk(0xB060FF, 0.5F + 0.5F * o, true));
				c.yatay(saydam("catlak"), p.add(0, 0.01, 0), r * Math.max(0.2F, o), t * 0.02F, renk(0x2A0A3A, 0.8F * o, false));
				c.yatay(katki("catlak"), p.add(0, 0.02, 0), r * Math.max(0.2F, o), t * 0.02F, renk(0x9A40E0, 0.6F * o, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		Vec3 a = ef.a;
		Vec3 b = ef.b;
		float genislik = ef.genislik;
		Vec3 e = b.subtract(a);
		switch (ef.stil) {
			case STIL_DC_CIGLIK -> {
				// Genişleyen mor ses konisi: ileri giden birkaç yay
				float s = 1 - o;
				Vec3 yon = e.normalize();
				float aci = (float) Math.atan2(yon.x, -yon.z);
				for (int k = 0; k < 4; k++) {
					float ilerle = ((o * 2.2F + k * 0.25F) % 1);
					Vec3 m = a.add(e.scale(ilerle));
					float gen = Math.max(0.6F, genislik * ilerle);
					c.dikey(katki("hilal"), m.subtract(0, gen * 0.25, 0), gen, gen * 0.5F, aci, 0, renk(0xC070FF, s * (1 - ilerle * 0.5F), true));
				}
				c.tup(katki("ruzgar"), a, b, 0.6F, 6, renk(0x8A30D0, 0.4F * s, true), -t * 0.3F, uzunluk / 4, 0);
			}
			case STIL_DC_DIKEN -> {
				// Çizgi boyunca sırayla yerden fışkıran kemik dikenleri
				float s = 1 - o;
				Vec3 yan = new Vec3(-e.z, 0, e.x);
				yan = yan.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : yan.normalize();
				double n = Math.max(1, Math.floor(uzunluk / 0.8));
				float yonAci = (float) Math.atan2(e.x, -e.z);
				for (int i = 0; i <= n; i++) {
					float k = (float) (i / n);
					if (k > o * 4) break;
					for (int j = -1; j <= 1; j++) {
						Vec3 m = a.add(e.scale(k)).add(yan.scale(j * genislik * 0.3 + ((i * 5) % 3 - 1) * 0.1));
						float yuk = Math.min(1, (o * 4 - k) * 2) * (0.9F + ((i + j) & 1) * 0.5F) * (1 - o * 0.5F);
						c.dikey(katki("kilic"), m, 0.35F, yuk * 1.4F, yonAci + i + j, 0, renk(0xF0E8F0, s, true));
						c.dikey(katki("kilic"), m, 0.35F, yuk * 1.4F, yonAci + i + j + 1.57F, 0, renk(0xA050E0, s, true));
					}
				}
			}
			default -> super.isin(c, ef, o, t, uzunluk);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		float boyut = ef.boyut;
		boolean ben = Ciz.kendiGozunden(e);
		float w = e.getBbWidth();
		switch (ef.stil) {
			case STIL_DC_DIKEN_HAZIR -> {
				// Sırtta parlayan diken sırası (kalan vuruş kadar)
				int n = Math.max(1, Math.round(boyut));
				if (ben) {
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), 0.8F + 0.15F * n, t * 0.1F, renk(0xB050FF, 0.7F * s, true));
					return;
				}
				double yaw = Math.toRadians(e.getYRot());
				Vec3 geri = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw)).scale(w * 0.45);
				for (int k = 0; k < n; k++) {
					Vec3 m = taban.add(geri).add(0, h * (0.45 + 0.17 * k), 0);
					c.dikey(katki("kilic"), m, 0.4F, 0.7F, (float) yaw, 0, renk(0xE8C8FF, s, true));
					c.kure(katki("parilti"), m.add(0, 0.3, 0), 0.5F, 0, renk(0x9A40E0, 0.7F * s, true));
				}
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

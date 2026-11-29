package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.KartFalcisi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.champions.KartFalcisi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Kart Falcısı görselleri (STIL_KF_*; kimlikler 17300-17399, sabitler {@link KartFalcisi} sınıfında). Kartlar dikey, dönen
 * ince dörtgenler (iki {@code dikey} yüz); renk dili mor-altın, seçilen kart kendi renginde. Yöntemlerin bağlamı:
 * {@link StilCizici}.
 */
@StilSahibi(KartFalcisi.class)
public final class KartFalcisiEfektleri extends StilCizici {
	private static final int MOR = 0x8040D0, ALTIN_R = 0xFFD040, MAVI_R = 0x40A0FF, KIRMIZI_R = 0xFF3A30;

	private static int kartRengi(int stil) {
		return switch (stil) {
			case STIL_KF_MAVI -> MAVI_R;
			case STIL_KF_KIRMIZI -> KIRMIZI_R;
			case STIL_KF_ALTIN -> ALTIN_R;
			default -> MOR;
		};
	}

	/** Dikey, kendi ekseninde dönen kart: kendi renginde gövde, ortasında krem şerit, çevresinde hafif parıltı. */
	private static void kart(Ciz c, Vec3 p, float boy, float donme, int rgb, float alfa) {
		Vec3 alt = p.add(0, -boy * 0.5, 0);
		Vec3 on = new Vec3(-Math.sin(donme), 0, Math.cos(donme)).scale(0.015); // iç şerit gövdenin önünde (z çakışması yok)
		c.dikey(saydam("beyaz"), alt, boy * 0.65F, boy, donme, 0, renk(rgb, alfa, false));
		c.dikey(saydam("beyaz"), alt.add(on).add(0, boy * 0.2, 0), boy * 0.3F, boy * 0.6F, donme, 0, renk(0xF4ECDC, alfa, false));
		c.dikey(saydam("beyaz"), alt.subtract(on).add(0, boy * 0.2, 0), boy * 0.3F, boy * 0.6F, donme, 0, renk(0xF4ECDC, alfa, false));
		c.kure(katki("parilti"), p, boy * 0.9F, 0, renk(rgb, 0.35F * alfa, true));
	}

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		switch (ef.stil) {
			case STIL_KF_KART, STIL_KF_MAVI, STIL_KF_KIRMIZI, STIL_KF_ALTIN, STIL_KF_DESTE -> {
				int rgb = ef.stil == STIL_KF_DESTE ? 0xC080FF : kartRengi(ef.stil);
				ef.izCiz(c, p, rgb, 0.25F, "ruzgar");
				kart(c, p, ef.boyut * 1.3F, t * 0.6F, rgb, gorunur);
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float boyut = ef.boyut;
		switch (ef.stil) {
			case STIL_KF_PATLAMA, STIL_KF_MAVI, STIL_KF_KIRMIZI, STIL_KF_ALTIN -> {
				int rgb = ef.stil == STIL_KF_PATLAMA ? MOR : kartRengi(ef.stil);
				c.kure(katki("yildiz"), p, boyut * buyu, t * 0.3F, renk(rgb, sonme, true));
				c.kure(katki("parilti"), p, boyut * buyu * 1.4F, 0, renk(0xFFFFFF, 0.4F * sonme, true));
				for (int k = 0; k < 4; k++) {
					double a = k * TAM / 4 + o * 2;
					Vec3 u = p.add(Math.cos(a) * boyut * buyu * 0.8, 0.2, Math.sin(a) * boyut * buyu * 0.8);
					kart(c, u, 0.35F, (float) a, rgb, sonme);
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
			case STIL_KF_KAPI -> {
				// Yol Falı varış yeri: dönen mor halka, çevresinde dikilen kartlar, ortada yükselen ışık
				float s = solma(o, 0.1F, 0.05F);
				c.yatay(katki("halka_kalin"), p, r * 1.4F, t * 0.08F, renk(MOR, 0.8F * s, true));
				c.yatay(katki("yildiz"), p.add(0, 0.02, 0), r, -t * 0.05F, renk(ALTIN_R, 0.5F * s, true));
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 + t * 0.06;
					kart(c, p.add(Math.cos(a) * r * 1.3, 0.6 + 0.2 * Math.sin(t * 0.2 + k), Math.sin(a) * r * 1.3), 0.6F, (float) a, MOR, s);
				}
				c.silindir(katki("isin"), p, r * 0.5F, 2.5F * o, 12, renk(0xC090FF, 0.4F * s, true), 2, t * 0.05F);
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_KF_MAVI, STIL_KF_KIRMIZI, STIL_KF_ALTIN -> {
				// Üç Renk: başın üstünde dönen kart (seçilen ya da dönerken o anki)
				if (Ciz.kendiGozunden(e)) return;
				kart(c, taban.add(0, h + 0.6, 0), 0.55F, t * 0.15F, kartRengi(ef.stil), s);
			}
			case STIL_KF_KANAL -> {
				// Yol Falı kanalı: oyuncunun çevresinde yükselen kart halkası
				float y = 0.2F + o * (h + 0.3F);
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6 + t * 0.12;
					Vec3 u = taban.add(Math.cos(a) * 0.9, y, Math.sin(a) * 0.9);
					kart(c, u, 0.45F, (float) a, MOR, s);
				}
				c.yatay(katki("halka_kalin"), taban.add(0, 0.05, 0), 1.1F, t * 0.1F, renk(MOR, 0.6F * s, true));
			}
			case STIL_KF_GOZ -> {
				// Açığa çıkarılan rakip: başında mor göz
				if (Ciz.kendiGozunden(e)) return;
				Vec3 u = taban.add(0, h + 0.7, 0);
				c.kure(katki("parilti"), u, 0.55F, 0, renk(MOR, 0.7F * s, true));
				c.kure(saydam("daire"), u, 0.18F, 0, renk(0x100020, s, false));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

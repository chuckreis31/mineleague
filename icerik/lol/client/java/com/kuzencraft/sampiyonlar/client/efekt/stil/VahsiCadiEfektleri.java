package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.VahsiCadi.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.TAM;

import com.kuzencraft.sampiyonlar.champion.champions.VahsiCadi;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Vahşi Cadı görselleri (STIL_VC_*; kimlikler 21100-21199, sabitler {@link VahsiCadi} sınıfında). Renk dili: yeşil-altın
 * orman büyüsü, mızrakta zümrüt iz; pumada turuncu pençe izleri; Avlanan işareti başın üstünde dönen yeşil av halkası.
 */
@StilSahibi(VahsiCadi.class)
public final class VahsiCadiEfektleri extends StilCizici {
	private static final int YESIL = 0x40E070, ZUMRUT = 0x20B060, ALTIN = 0xFFD060, KREM = 0xF0FFE8, TURUNCU = 0xFF9030;

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		if (ef.stil == STIL_VC_MIZRAK) {
			// Mızrak: uzun zümrüt iz, önde parlayan uç
			ef.izCiz(c, p, ZUMRUT, ef.boyut * 0.4F, "akis");
			Vec3 yon = ef.hizVek == null || ef.hizVek.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : ef.hizVek.normalize();
			c.serit(katki("isin"), p.subtract(yon.scale(1.6)), p.add(yon.scale(0.4)), 0.22F, renk(ALTIN, gorunur, true), 0, 1, 0);
			c.kure(katki("parilti"), p, ef.boyut * 0.9F, 0, renk(YESIL, 0.9F * gorunur, true));
			return;
		}
		super.mermi(c, ef, p, t, gorunur);
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float b = ef.boyut;
		switch (ef.stil) {
			case STIL_VC_PENCE -> {
				// Üç turuncu pençe çiziği
				for (int k = -1; k <= 1; k++) {
					Vec3 a = p.add(-0.5 * b + 0.25 * k, 0.6 * b, 0), z = p.add(0.5 * b + 0.25 * k, -0.6 * b, 0);
					c.serit(katki("kilic"), a, z, 0.2F * b, renk(TURUNCU, 0.9F * sonme, true), 0, 1, 0);
				}
				c.kure(katki("parilti"), p, b * 0.6F * buyu, 0, renk(KREM, 0.6F * sonme, true));
			}
			case STIL_VC_INIS -> {
				c.yatay(katki("halka_kalin"), p, b * buyu, t * 0.1F, renk(TURUNCU, 0.8F * sonme, true));
				c.yatay(katki("catlak"), p.add(0, 0.02, 0), b * buyu * 0.8F, 0, renk(ALTIN, 0.6F * sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		switch (ef.stil) {
			case STIL_VC_KAPAN -> {
				// Diken kapanı: yerde yeşil diken çemberi (sahibinin takımına görünür; rakipte varlık çizilmez)
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), 0.7F, t * 0.05F, renk(ZUMRUT, 0.7F * s, true));
				for (int k = 0; k < 6; k++) {
					double a = k * TAM / 6;
					c.dikey(katki("diken"), taban.add(Math.cos(a) * 0.5, 0, Math.sin(a) * 0.5), 0.25F, 0.4F, (float) a, 0.3F, renk(YESIL, 0.8F * s, true));
				}
			}
			case STIL_VC_PINAR -> {
				c.yatay(katki("yildiz"), taban.add(0, 0.08, 0), 1.0F, t * 0.1F, renk(YESIL, 0.6F * s, true));
				for (int k = 0; k < 5; k++) {
					double a = k * TAM / 5 + t * 0.12;
					c.kure(katki("parilti"), taban.add(Math.cos(a) * 0.6, h * (0.2 + 0.6 * ((t * 0.04 + k * 0.2) % 1)), Math.sin(a) * 0.6), 0.25F, 0,
							renk(k % 2 == 0 ? ALTIN : YESIL, 0.8F * s, true));
				}
			}
			case STIL_VC_AV -> {
				// Avlanan: başın üstünde dönen yeşil halka ve aşağı bakan ok
				Vec3 tepe = taban.add(0, h + 0.5, 0);
				c.yatay(katki("halka_kalin"), tepe, 0.45F, t * 0.2F, renk(YESIL, 0.9F * s, true));
				c.kure(katki("parilti"), tepe.add(0, 0.15, 0), 0.25F, 0, renk(ALTIN, s, true));
			}
			case STIL_VC_DONUSUM -> {
				int rk = ef.boyut >= 1 ? TURUNCU : YESIL;
				float y = h * Math.min(1, o * 1.4F);
				c.yatay(katki("halka_kalin"), taban.add(0, y, 0), 0.9F, t * 0.3F, renk(rk, 0.8F * (1 - o), true));
				c.kure(katki("patlama"), taban.add(0, h * 0.5, 0), 0.9F * (1 - o), t * 0.2F, renk(rk, 0.35F * (1 - o), true));
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

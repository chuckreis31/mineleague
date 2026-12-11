package com.kuzencraft.sampiyonlar.client.efekt.stil;

import static com.kuzencraft.sampiyonlar.champion.champions.YikikKral.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;
import static com.kuzencraft.sampiyonlar.client.efekt.Efektler.solma;

import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Kalinti;
import com.kuzencraft.sampiyonlar.champion.champions.YikikKral;
import com.kuzencraft.sampiyonlar.client.Dokular;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.client.efekt.Efektler;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Viego görselleri (STIL_YK_*; kimlikler 24101-24199, sabitler {@link YikikKral} sınıfında). Kara Sis: koyu petrol
 * duman, içinde yeşil-turkuaz parıltı; hortlak ölen şampiyonun portresini taşıyan sis silueti. Bağlam: {@link StilCizici}.
 */
@StilSahibi(YikikKral.class)
public final class YikikKralEfektleri extends StilCizici {
	private static final int SIS = 0x58E0C0, SIS_A = 0x9FF5E0, SIS_K = 0x0E3A34, KARA = 0x07100F, SOLUK = 0xD8F0EA;

	/** Hortlağın üstündeki portre: derinlik testli, saydam (duvar arkasından görünmez). Doku başına önbellekli. */
	private static final Map<Identifier, RenderType> PORTRE = new HashMap<>();

	private static RenderType portre(String sampiyon) {
		return PORTRE.computeIfAbsent(Dokular.portre(sampiyon), RenderTypes::entityTranslucentEmissive);
	}

	@Override
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		float b = ef.boyut;
		switch (ef.stil) {
			case STIL_YK_AGIZ -> {
				// Sis topu: koyu çekirdek, çevresinde dişler gibi dönen dikenler, ardında sis izi
				ef.izCiz(c, p, SIS, 0.5F * b, "akis");
				c.kure(katki("parilti"), p, b * 2.0F, 0, renk(SIS, 0.55F * gorunur, true));
				c.kure(saydam("karanlik_kure"), p, b * 1.1F, t * 0.2F, renk(SIS_K, 0.9F * gorunur, false));
				c.kure(katki("diken"), p, b * 1.5F, t * 0.5F, renk(SIS_A, 0.9F * gorunur, true));
				c.kure(katki("halka_ince"), p, b * 1.3F, -t * 0.4F, renk(SIS, 0.7F * gorunur, true));
			}
			case STIL_YK_HAYALET -> {
				// Ecel Yolu hayaleti: süzülen soluk siluet, geniş sis izi
				ef.izCiz(c, p, SIS_K, 1.6F * b, "akis");
				ef.izCiz(c, p, SIS, 0.6F * b, "akis");
				c.kure(katki("parilti"), p, b * 2.2F, 0, renk(SIS, 0.45F * gorunur, true));
				c.kure(saydam("siluet"), p, b * 1.5F, 0, renk(SOLUK, 0.75F * gorunur, false));
			}
			default -> super.mermi(c, ef, p, t, gorunur);
		}
	}

	@Override
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		Vec3 p = ef.p;
		float b = ef.boyut;
		switch (ef.stil) {
			case STIL_YK_IKINCI -> {
				// İkinci vuruş: çapraz iki hilal ve turkuaz parıltı
				c.kure(katki("hilal"), p, b * buyu, 0.8F, renk(SIS_A, sonme, true));
				c.kure(katki("hilal"), p, b * buyu * 0.9F, -2.3F, renk(SIS, sonme, true));
				c.kure(katki("parilti"), p, b * buyu * 1.2F, 0, renk(SIS, 0.5F * sonme, true));
			}
			case STIL_YK_SERSEM -> {
				// Sis topu isabeti: kapanan dişler (dikenler içe döner), koyu duman
				c.kure(saydam("karanlik_kure"), p, b * (0.6F + 0.6F * buyu), t * 0.1F, renk(SIS_K, 0.8F * sonme, false));
				c.kure(katki("diken"), p, b * (1.6F - 0.6F * buyu), t * 0.3F, renk(SIS_A, sonme, true));
				c.kure(katki("halka_kalin"), p, b * buyu * 1.2F, 0, renk(SIS, 0.8F * sonme, true));
			}
			case STIL_YK_R -> {
				// Kederli Yürek: yerde çatlak ve genişleyen halkalar, ortada yükselen sis sütunu ve kırık kalp
				c.yatay(saydam("daire"), p, b * buyu, 0, renk(KARA, 0.5F * sonme, false));
				c.yatay(katki("catlak"), p.add(0, 0.02, 0), b * (0.5F + 0.5F * buyu), 0.6F, renk(SIS, sonme, true));
				c.yatay(katki("halka_kalin"), p.add(0, 0.03, 0), b * buyu, t * 0.05F, renk(SIS_A, sonme, true));
				c.yatay(katki("halka_ince"), p.add(0, 0.04, 0), b * buyu * 0.6F, -t * 0.08F, renk(SIS, sonme, true));
				c.silindir(katki("akis"), p, 0.45F + 0.25F * buyu, 2.6F * buyu, 10, renk(SIS, 0.28F * sonme, true), 2, t * 0.05F);
				c.kure(katki("kalp"), p.add(0, 1.6 + 0.8 * buyu, 0), 0.9F, 0, renk(SIS_A, sonme, true));
				c.kure(katki("catlak"), p.add(0, 1.6 + 0.8 * buyu, 0), 0.8F, 0.3F, renk(KARA, 0.9F * sonme, false));
			}
			case STIL_YK_DAGILMA -> {
				// Sise karışma / bedenden çıkma: dağılan koyu duman ve turkuaz kıvılcım
				c.kure(saydam("karanlik_kure"), p, b * (0.7F + 0.8F * buyu), t * 0.15F, renk(SIS_K, 0.75F * sonme, false));
				c.kure(katki("halka_ince"), p, b * (0.5F + 0.8F * buyu), -t * 0.2F, renk(SIS, 0.8F * sonme, true));
				c.kure(katki("parilti"), p, b * 1.1F * buyu, 0, renk(SIS_A, 0.4F * sonme, true));
			}
			default -> super.patlama(c, ef, o, t, buyu, sonme);
		}
	}

	@Override
	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		Vec3 p = ef.p;
		float r = ef.r;
		switch (ef.stil) {
			case STIL_YK_SIS -> {
				// Ecel Yolu sisi: sis hücre kümesinin bir karosu. Karolar yan yana, üst üste biner; kenarı belli olmasın diye
				// yumuşak (kenara doğru eriyen) lekeler: yerde koyu gölge, üstünde soluk yeşil pus ve ağır ağır dönen sis telleri
				float s = solma(o, 0.04F, 0.12F);
				c.yatay(saydam("parilti"), p.add(0, 0.03, 0), r * 1.7F, 0, renk(KARA, 0.6F * s, false));
				c.yatay(katki("parilti"), p.add(0, 0.25, 0), r * 1.6F, 0, renk(SIS, 0.2F * s, true));
				c.yatay(katki("ruzgar"), p.add(0, 0.5, 0), r * 0.9F, t * 0.012F, renk(SIS_K, 0.38F * s, true));
			}
			case STIL_YK_R_NISAN -> {
				// İniş noktası: hızla daralan uyarı halkası
				float s = solma(o, 0.05F, 0.1F);
				c.yatay(saydam("daire"), p.add(0, 0.03, 0), r, 0, renk(KARA, 0.3F * s, false));
				c.yatay(katki("halka_kalin"), p.add(0, 0.05, 0), r, t * 0.1F, renk(SIS, 0.8F * s, true));
				c.yatay(katki("halka_ince"), p.add(0, 0.06, 0), r * (1.0F - 0.8F * o), -t * 0.2F, renk(SIS_A, s, true));
			}
			default -> super.yer(c, ef, o, t);
		}
	}

	@Override
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		if (ef.stil == STIL_YK_KILIC) {
			// Saplama: geniş koyu bıçak izi, ortasında turkuaz damar, ucunda parıltı
			float s = 1 - o;
			c.serit(saydam("isin"), ef.a, ef.b, ef.genislik * 1.6F, renk(KARA, 0.6F * s, false), 0, 1, 0);
			c.serit(katki("kilic"), ef.a, ef.b, ef.genislik * 1.3F, renk(SOLUK, 0.9F * s, true), 0, 1, 0);
			c.serit(katki("isin"), ef.a, ef.b, ef.genislik * 0.4F, renk(SIS, s, true), 0, 1, 0);
			c.kure(katki("parilti"), ef.b, 1.0F, 0, renk(SIS_A, 0.7F * s, true));
			return;
		}
		super.isin(c, ef, o, t, uzunluk);
	}

	@Override
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		if (ef.stil == STIL_YK_SARMA) {
			// Hortlağı sarma: hortlaktan (b) Viego'ya (a) akan sis şeritleri; süre ilerledikçe kalınlaşır
			float k = ef.kalinlik * (0.6F + 0.8F * o);
			c.serit(saydam("akis"), a, b, k * 2.4F, renk(SIS_K, 0.8F * s, false), t * 0.12F, uz / 2, 0);
			c.tup(katki("akis"), a, b, k * 0.7F, 8, renk(SIS, 0.9F * s, true), t * 0.25F, uz / 2, 0);
			c.kure(katki("halka_kalin"), a, 1.1F + 0.5F * o, t * 0.25F, renk(SIS_A, 0.7F * s, true));
			return;
		}
		super.bag(c, ef, a, b, o, t, s, uz);
	}

	@Override
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		boolean kendi = Ciz.kendiGozunden(e);
		switch (ef.stil) {
			case STIL_YK_HORTLAK -> {
				// Sis hortlağı: yerde sis halkası, süzülen soluk siluet, başının üstünde ölen şampiyonun portresi
				float dalga = 0.1F * Mth.sin(t * 0.12F);
				double dx = c.kamera.x - taban.x, dz = c.kamera.z - taban.z;
				float aci = (float) Math.atan2(dx, -dz);
				c.yatay(saydam("daire"), taban.add(0, 0.03, 0), 1.0F, 0, renk(KARA, 0.45F * s, false));
				c.yatay(katki("ruzgar"), taban.add(0, 0.2, 0), 1.2F, t * 0.03F, renk(SIS, 0.4F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), 1.0F, -t * 0.05F, renk(SIS_A, 0.8F * s, true));
				c.dikey(katki("siluet"), taban.add(0, 0.12 + dalga, 0), 1.3F, 2.3F, aci, 0, renk(SIS, 0.5F * s, true));
				c.dikey(saydam("siluet"), taban.add(0, 0.2 + dalga, 0), 1.05F, 2.0F, aci, 0, renk(SOLUK, 0.8F * s, false));
				String kim = e instanceof Kalinti k ? k.etiket() : "";
				if (!kim.isEmpty() && ChampionRegistry.get(kim) != null) {
					Vec3 tepe = taban.add(0, 2.85 + dalga, 0);
					c.kure(katki("halka_kalin"), tepe, 0.62F, t * 0.06F, renk(SIS, 0.9F * s, true));
					c.kure(portre(kim), tepe, 0.42F, 0, renk(0xD8FFF4, 0.95F * s, false));
				}
			}
			case STIL_YK_ELE -> {
				// Ele geçirilmiş beden: ayakta kara sis, gövdede yükselen duman, başın üstünde kırık taç işareti
				c.yatay(saydam("daire"), taban.add(0, 0.03, 0), 0.95F, 0, renk(KARA, 0.5F * s, false));
				c.yatay(katki("ruzgar"), taban.add(0, 0.08, 0), 1.05F, t * 0.06F, renk(SIS, 0.55F * s, true));
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), 0.9F, -t * 0.1F, renk(SIS_A, 0.8F * s, true));
				if (!kendi) {
					c.silindir(katki("akis"), taban, 0.55F, h * 0.9F, 8, renk(SIS, 0.22F * s, true), 2, t * 0.03F);
					Vec3 tepe = taban.add(0, h + 0.55 + 0.05 * Mth.sin(t * 0.15F), 0);
					c.kure(katki("diken"), tepe, 0.42F, 0, renk(SIS_A, s, true));
					c.kure(katki("parilti"), tepe, 0.6F, 0, renk(SIS, 0.5F * s, true));
				}
			}
			case STIL_YK_ISARET -> {
				// Kılıç işareti: hedefin gövdesinde sis lekesi, ayakta ince halka
				c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), 0.6F, t * 0.2F, renk(SIS, 0.8F * s, true));
				c.kure(katki("hilal"), taban.add(0, h * 0.6, 0), 0.5F, t * 0.1F, renk(SIS_A, 0.75F * s, true));
			}
			case STIL_YK_SARJ -> {
				// Hortlağın Dişleri şarjı: ayakta büyüyen halka, önde toplanan sis topu
				float n = 0.7F + 0.3F * Mth.sin(t * 0.5F);
				c.yatay(katki("halka_kalin"), taban.add(0, 0.05, 0), 0.6F + 0.5F * Math.min(1, o * 3), t * 0.2F, renk(SIS, 0.8F * s, true));
				if (!kendi) {
					c.kure(saydam("karanlik_kure"), taban.add(0, h * 0.6, 0), 0.5F * n, t * 0.2F, renk(SIS_K, 0.8F * s, false));
					c.kure(katki("diken"), taban.add(0, h * 0.6, 0), 0.7F * n, t * 0.4F, renk(SIS_A, 0.8F * s, true));
				}
			}
			case STIL_YK_SISTE -> {
				// Siste Viego: ayaklarından sarmal sis (kamuflajda istemci çizimi zaten soluk)
				c.yatay(katki("ruzgar"), taban.add(0, 0.1, 0), 0.9F, t * 0.15F, renk(SIS, 0.5F * s, true));
				if (!kendi) c.silindir(katki("akis"), taban, 0.5F, h * 0.6F, 8, renk(SIS, 0.18F * s, true), 2, t * 0.04F);
			}
			default -> super.varlik(c, ef, e, taban, h, o, t, s);
		}
	}
}

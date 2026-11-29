package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.SerifNisanci;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Şerif Nişancı: uzun saçlı şehir şerifi; altın bantlı, dürbünlü mor silindir şapka, pirinç düğmeli lacivert uzun ceket,
 * mor yaka, altın manşet ve apolet; elde uzun dürbünlü tüfek. Doku ve tüfek {@code araclar/model/serif_nisanci.py}
 * (128x64 ek parça, 64x64 tüfek), skin {@code araclar/skin/serif_nisanci.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: hafif yana yatık silindir şapka ({@code sapka}: geniş kenar, uzun gövde, altın bant, bantta
 *       pirinç dürbün), arkaya ve yanlara dökülen uzun koyu saç, mor yaka, kemer + toka, önde ceket eteği ({@code etek}),
 *       arkada bölmeli uzun ceket kuyruğu ({@code pelerin} adıyla: yürürken açılır), altın apolet ve manşet, çizme ağzı.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#IKI_EL}: tüfek göğsün önünde çapraz, namlu sol omzun üstünde.</li>
 *   <li><b>Klipler</b> (tüfek omza dayanır, namlu kolun üstünde): düz vuruş sırayla {@link #OMUZDAN_ATIS} /
 *       {@link #KALCADAN_ATIS}; Q {@link #NISANLI_ATIS} (ayaklar açık, 0,625 sn nişan, sonra sert geri tepme); W
 *       {@link #KAPAN_KURMA} (dize çöküp sol elle yere bırakır); E {@link #GERI_SICRAMA} (önüne ateş edip geri tepmeyle
 *       arkaya uçar); R {@link #DIZ_COKUP_NISAN} (tek dize çöker, 1 sn nişan alıp ateş eder); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(SerifNisanci.class)
public final class SerifNisanciModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.IKI_EL);
		m.silah("serif_nisanci");
		m.duzVurus(OMUZDAN_ATIS).sirayla(KALCADAN_ATIS).onizleme(0.12F, 0.2F, 0.5F);
		m.yuva(0, NISANLI_ATIS).onizleme(0.3F, 0.65F, 0.8F);   // atış 0,625 sn
		m.yuva(1, KAPAN_KURMA).onizleme(0.2F, 0.38F, 0.7F);
		m.yuva(2, GERI_SICRAMA).onizleme(0.2F, 0.38F, 0.62F);   // atış 0,15 sn, sonra geri sıçrama
		m.yuva(3, DIZ_COKUP_NISAN).onizleme(0.3F, 0.73F, 0.85F); // atış 1 sn (1,4 sn'lik klipte 0,71)
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi serif_nisanci.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Kafa: arkaya dökülen uzun saç + iki yanda perçem
		CubeListBuilder kafaKutu = CubeListBuilder.create().texOffs(32, 12).addBox(-4.5F, -7.5F, 3, 9, 10, 2);
		ayna(kafaKutu, false, 54, 12, -4.6F, -7, -1, 1, 7, 4);
		ayna(kafaKutu, true, 54, 12, -4.6F, -7, -1, 1, 7, 4);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		// Silindir şapka: kenar 11x1x11, altın bant 9x2x9, gövde 8x7x8, bantta pirinç dürbün; hafif sola yatık
		kafa.addOrReplaceChild("sapka", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-5.5F, -1, -5.5F, 11, 1, 11)
				.texOffs(44, 0).addBox(-4.5F, -3, -4.5F, 9, 2, 9)
				.texOffs(0, 12).addBox(-4, -9, -4, 8, 7, 8)
				.texOffs(80, 0).addBox(1.2F, -4.2F, -6.2F, 2, 2, 3),
				PartPose.offsetAndRotation(0, -7.8F, 0, -0.05F, 0, 0.09F));
		// Gövde: mor yaka, kemer + toka, önde ceket eteği, arkada bölmeli ceket kuyruğu (pelerin gibi canlanır)
		CubeListBuilder govdeKutu = kemer(CubeListBuilder.create(), 0, 27, true);
		ayna(govdeKutu, false, 64, 12, -3.6F, -0.2F, -3, 2, 6, 1);
		ayna(govdeKutu, true, 64, 12, -3.6F, -0.2F, -3, 2, 6, 1);
		PartDefinition govde = kok.addOrReplaceChild("govde", govdeKutu, PartPose.ZERO);
		pestamal(govde, 36, 27, 8, 7);
		govde.addOrReplaceChild("pelerin", CubeListBuilder.create().texOffs(54, 27).addBox(-4.5F, 0, 0, 9, 10, 1),
				PartPose.offsetAndRotation(0, 8.5F, 2.4F, InsanParcalari.PELERIN_EGIM, 0, 0));
		for (boolean sol : new boolean[] {false, true}) {
			CubeListBuilder kolKutu = bileklik(CubeListBuilder.create(), sol, 74, 27);
			ayna(kolKutu, sol, 94, 27, -3.5F, -2.6F, -2.5F, 5, 1, 5);            // apolet
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolKutu, PartPose.ZERO);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak",
					ayna(CubeListBuilder.create(), sol, 0, 35, -2.5F, 6, -2.5F, 5, 2, 5), PartPose.ZERO);  // çizme ağzı
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler serif_nisanci.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -------------------
	// Nişan pozu: sağ kol toplam −92° (klip −74 + vanilya −18), tüfek kolun uzantısı (silah −92 → namlu yatay), dipçik kolun
	// üstünden omza uzanır; sol el önde kundakta. Namlu yükselişi = silah − kolun toplam açısı.

	/** Omuzdan atış (düz vuruş): tüfeği omza kaldırır, 0,2'de geri tepme (namlu kalkar, gövde geri), nişana döner. */
	public static final Klip OMUZDAN_ATIS = Klip.ozel("omuzdan_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -74, -4, 0), kd(0.18F, -74, -4, 0), kd(0.22F, -86, -4, 0), k(0.4F, -74, -4, 0), k(0.65F, -72, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.12F, 0, 0, 0), pd(0.18F, 0, 0, 0), pd(0.22F, 0, 0, 1.5F), p(0.4F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -84, 40, 0), kd(0.18F, -84, 40, 0), kd(0.22F, -94, 40, 0), k(0.4F, -84, 40, 0), k(0.65F, -82, 40, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, -92, 0, 0), kd(0.18F, -92, 0, 0), kd(0.22F, -88, 0, 0), k(0.4F, -92, 0, 0), k(0.65F, -90, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 0, -10, 0), kd(0.18F, 0, -10, 0), kd(0.22F, -5, -10, 0), k(0.45F, 0, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, 6, -10, 0), k(0.65F, 6, -10, 0), k(1, 0, 0, 0)))
			.build());

	/** Kalçadan atış (düz vuruş, sırayla): tüfek bel hizasında yatay, gövde yarım dönük, 0,2'de geri tepme. */
	public static final Klip KALCADAN_ATIS = Klip.ozel("kalcadan_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -32, -16, 0), kd(0.18F, -32, -16, 0), kd(0.22F, -40, -16, 0), k(0.42F, -32, -16, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -50, 42, 0), kd(0.18F, -50, 42, 0), kd(0.22F, -58, 42, 0), k(0.42F, -50, 42, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, -50, 0, 0), kd(0.18F, -50, 0, 0), kd(0.22F, -48, 0, 0), k(0.42F, -50, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 2, 14, 0), kd(0.18F, 2, 14, 0), kd(0.22F, -4, 14, 0), k(0.45F, 2, 12, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, 4, -12, 0), k(0.6F, 4, -12, 0), k(1, 0, 0, 0)))
			.build());

	/** Nişanlı atış (Q, 1 sn): ayaklar açılır, tüfek omuzda 0,625'e dek sabit nişan, sert geri tepme, toparlanma. */
	public static final Klip NISANLI_ATIS = Klip.ozel("nisanli_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -74, -4, 0), k(0.6F, -73, -4, 0), kd(0.625F, -74, -4, 0), kd(0.67F, -92, -4, 0), k(0.85F, -74, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.6F, 0, 0, 0), pd(0.625F, 0, 0, 0), pd(0.67F, 0, 0, 2.5F), p(0.85F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -84, 40, 0), k(0.6F, -83, 40, 0), kd(0.625F, -84, 40, 0), kd(0.67F, -100, 40, 0), k(0.85F, -84, 40, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -92, 0, 0), k(0.6F, -92, 0, 0), kd(0.625F, -92, 0, 0), kd(0.67F, -86, 0, 0), k(0.85F, -92, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 4, -12, 0), k(0.6F, 4, -12, 0), kd(0.625F, 4, -12, 0), kd(0.67F, -8, -12, 0), k(0.85F, 2, -12, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.6F, 0, 0, 0), pd(0.625F, 0, 0, 0), pd(0.67F, 0, 0, 1.5F), p(0.85F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 8, -10, 0), k(0.85F, 8, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, 12, 0, 8), k(0.85F, 12, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, -14, 0, -8), k(0.85F, -14, 0, -8), k(1, 0, 0, 0)))
			.build());

	/** Kapan kurma (W, 0,7 sn): tüfek sağ yanda, yarım diz çöküp sol elle kapanı önüne bırakır (0,36 = 0,25 sn). */
	public static final Klip KAPAN_KURMA = Klip.ozel("kapan_kurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.25F, 0, -4, 0), p(0.6F, 0, -4, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, 16, 0, 0), k(0.6F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.25F, 46, 0, 0), k(0.6F, 46, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.25F, -56, 0, 0), k(0.6F, -56, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -60, 0, -10), kd(0.36F, -42, 0, -8), k(0.6F, -40, 0, -8), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, 4, 0, 14), k(0.6F, 4, 0, 14), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, 30, 0, 0), k(0.6F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, 20, 0, 0), k(0.6F, 18, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Geri sıçrama (E, 0,85 sn): tüfeği öne-aşağı doğrultur, 0,18'de (0,15 sn) ateş eder; geri tepmeyle gövde arkaya yatıp
	 * havalanır, bacaklar öne savrulur; 0,75'te yere iner, toparlanma.
	 */
	public static final Klip GERI_SICRAMA = Klip.ozel("geri_sicrama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -60, -6, 0), kd(0.18F, -60, -6, 0), kd(0.24F, -96, -6, 0), k(0.6F, -80, -6, 10), k(0.85F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -70, 40, 0), kd(0.18F, -70, 40, 0), kd(0.24F, -110, 30, 0), k(0.6F, -60, 0, -40), k(0.85F, -10, 0, -10), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, -84, 0, 0), kd(0.18F, -84, 0, 0), kd(0.24F, -100, 0, 0), k(0.6F, -90, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 6, -6, 0), kd(0.18F, 6, -6, 0), k(0.3F, -24, -6, 0), k(0.6F, -18, -4, 0), k(0.78F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.18F, 0, 0, 0), p(0.38F, 0, 5, 3), p(0.62F, 0, 3, 5), p(0.78F, 0, -1.5F, 5), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.18F, 0, 0, 0), k(0.38F, -46, 0, 0), k(0.62F, -30, 0, 0), k(0.78F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.18F, 0, 0, 0), k(0.38F, -20, 0, 0), k(0.62F, -36, 0, 0), k(0.78F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, 10, 0, 0), k(0.4F, 18, 0, 0), k(0.8F, 6, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Diz çöküp nişan (R, 1,4 sn): sağ dize çöker, tüfek omuzda; 1 sn sabit nişan (hafif nefes), 0,72'de (1 sn) ateş ve geri
	 * tepme, sonra kalkar.
	 */
	public static final Klip DIZ_COKUP_NISAN = Klip.ozel("diz_cokup_nisan", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.1F, 0, -6, 0), p(0.7F, 0, -6, 0), pd(0.714F, 0, -6, 0), pd(0.75F, 0, -6, 1.5F), p(0.9F, 0, -6, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, 6, -12, 0), k(0.7F, 6, -12, 0), kd(0.714F, 6, -12, 0), kd(0.75F, -4, -12, 0), k(0.9F, 4, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.1F, 72, 0, 0), k(0.9F, 72, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.1F, -62, 0, 0), k(0.9F, -62, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, -74, -4, 0), k(0.4F, -73, -4, 0), k(0.7F, -74, -4, 0), kd(0.714F, -74, -4, 0), kd(0.75F, -92, -4, 0), k(0.9F, -74, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.7F, 0, 0, 0), pd(0.714F, 0, 0, 0), pd(0.75F, 0, 0, 2.5F), p(0.9F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -84, 40, 0), k(0.4F, -83, 40, 0), k(0.7F, -84, 40, 0), kd(0.714F, -84, 40, 0), kd(0.75F, -102, 40, 0), k(0.9F, -84, 40, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.1F, -92, 0, 0), k(0.7F, -92, 0, 0), kd(0.714F, -92, 0, 0), kd(0.75F, -86, 0, 0), k(0.9F, -92, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, 8, -10, 0), k(0.9F, 8, -10, 0), k(1, 0, 0, 0)))
			.build());
}

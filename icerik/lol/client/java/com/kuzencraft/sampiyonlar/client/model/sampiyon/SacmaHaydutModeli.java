package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.SacmaHaydut;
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
 * Saçma Haydut: puro içen, gür sakallı kanun kaçağı; geriye taranmış koyu saç, göğsünde sağ omuzdan sol kalçaya inen pirinç
 * fişekli deri kemer, kalın kemer, pas rengi deri omuz yamaları, kalın eldiven ağzı, tozlu çizme; elde çifte namlulu kısa av
 * tüfeği. Doku ve tüfek {@code araclar/model/sacma_haydut.py} (128x64 ek parça, 64x64 tüfek), skin
 * {@code araclar/skin/sacma_haydut.py}.
 * <ul>
 *   <li><b>Taşıma</b> {@link TasimaPozu#IKI_EL}: tüfek göğsün önünde çapraz.</li>
 *   <li><b>Klipler</b>: düz vuruş {@link #SACMA_ATIS} (kalçadan iki elle, sert geri tepme); şarjör boşalınca {@code ozel(0)}
 *       → {@link #DOLUM} (namlular aşağıda, sol el kemerden iki fişek sürer, tüfeği yukarı silker; süre sunucudan); Q
 *       {@link #OMUZDAN_ATIS} (0,25 sn'de omuzdan atış); W {@link #KUTU_ATMA} (sol elle baş üstünden fırlatma); E
 *       {@link #YANA_KAYIS} (alçalıp yana kayış); R {@link #SON_FISEK} (ayaklar açık, 0,25 sn'de dev atış, geri tepmeyle
 *       geriye savrulur); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(SacmaHaydut.class)
public final class SacmaHaydutModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.IKI_EL);
		m.silah("sacma_haydut");
		m.duzVurus(SACMA_ATIS).onizleme(0.12F, 0.22F, 0.5F);
		m.ozel(SacmaHaydut.ANIM_DOLUM, DOLUM).onizleme(0.25F, 0.55F, 0.86F);
		m.yuva(0, OMUZDAN_ATIS).onizleme(0.2F, 0.39F, 0.7F);
		m.yuva(1, KUTU_ATMA).onizleme(0.18F, 0.36F, 0.6F);
		m.yuva(2, YANA_KAYIS).onizleme(0.2F, 0.5F, 0.8F);
		m.yuva(3, SON_FISEK).onizleme(0.2F, 0.31F, 0.55F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi sacma_haydut.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Kafa: saç kabuğu, çeneyi örten gür sakal (yüzden 0,6 önde), sakalın sol köşesinden uzanan puro
		kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 2, 9)
				.texOffs(36, 0).addBox(-4, -3, -4.6F, 8, 3, 1)
				.texOffs(56, 0).addBox(1.5F, -2, -7.4F, 1, 1, 3), PartPose.ZERO);
		// Gövde: kemer + toka; fişek kemeri sağ omuzdan sol kalçaya (önde ve arkada aynı çapraz)
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 30, true), PartPose.ZERO);
		govde.addOrReplaceChild("kayis_on", CubeListBuilder.create().texOffs(0, 12).addBox(-1, -8, -0.5F, 2, 16, 1),
				PartPose.offsetAndRotation(0, 6, -2.6F, 0, 0, 0.62F));
		govde.addOrReplaceChild("kayis_arka", CubeListBuilder.create().texOffs(8, 12).addBox(-1, -8, -0.5F, 2, 16, 1),
				PartPose.offsetAndRotation(0, 6, 2.6F, 0, 0, 0.62F));
		for (boolean sol : new boolean[] {false, true}) {
			CubeListBuilder kol = bileklik(CubeListBuilder.create(), sol, 40, 20);           // eldiven ağzı
			ayna(kol, sol, 40, 12, -4, -2.6F, -2.5F, 6, 2, 5);                               // omuz yaması
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kol, PartPose.ZERO);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak",
					ayna(CubeListBuilder.create(), sol, 64, 12, -2.5F, 6, -2.5F, 5, 2, 5), PartPose.ZERO);   // çizme ağzı
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler sacma_haydut.json → mcKlipSuresi; düz vuruşta saldırı aralığından) ---------------------
	// Nişan: sağ kol toplam −92° (klip −74 + vanilya −18), tüfek kolun uzantısı (silah −92), sol el önde kundakta
	// (serif_nisanci ile aynı tutuş). Namlu doğrultusu (0 aşağı, 90 öne) = kolun toplam açısı + 90 + silah.

	/** Saçma atışı (düz vuruş): tüfek bel hizasında yatay, gövde yarım dönük, 0,2'de sert geri tepme (namlu kalkar). */
	public static final Klip SACMA_ATIS = Klip.ozel("sacma_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -32, -16, 0), kd(0.18F, -32, -16, 0), kd(0.22F, -48, -16, 0), k(0.45F, -32, -16, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.18F, 0, 0, 0), pd(0.22F, 0, 0, 1.5F), p(0.45F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -50, 42, 0), kd(0.18F, -50, 42, 0), kd(0.22F, -66, 42, 0), k(0.45F, -50, 42, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, -50, 0, 0), kd(0.18F, -50, 0, 0), kd(0.22F, -44, 0, 0), k(0.45F, -50, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 4, 14, 0), kd(0.18F, 4, 14, 0), kd(0.22F, -8, 14, 0), k(0.5F, 3, 12, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.18F, 0, 0, 0), pd(0.22F, 0, 0, 1.2F), p(0.5F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, 4, -12, 0), k(0.6F, 4, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, 8, 0, 6), k(0.6F, 8, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, -10, 0, -6), k(0.6F, -10, 0, -6), k(1, 0, 0, 0)))
			.build());

	/**
	 * Dolum (şarjör boşalınca; süre sunucudan): tüfek sağ kalçada namlular aşağı, sol el kemerden fişek alıp iki kez sürer
	 * (0,3 / 0,6), 0,86'da tüfeği yukarı silkip kapatır, hazır duruşa döner.
	 */
	public static final Klip DOLUM = Klip.ozel("dolum", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, -22, -14, 0), k(0.78F, -22, -14, 0), kd(0.86F, -50, -14, 0), k(0.94F, -34, -10, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.1F, -100, 0, 0), k(0.78F, -100, 0, 0), kd(0.86F, -40, 0, 0), k(0.94F, -50, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -30, 0, -10),
					k(0.2F, -60, 10, 0), k(0.3F, -40, 34, 0), k(0.42F, -60, 10, 0), k(0.6F, -40, 34, 0),
					k(0.78F, -50, 30, 0), k(0.86F, -66, 34, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, 26, -10, 0), k(0.8F, 26, -10, 0), k(0.9F, 6, -6, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, 6, 10, 0), k(0.8F, 6, 10, 0), k(1, 0, 0, 0)))
			.build());

	/** Omuzdan atış (Q, 0,7 sn): tüfeği omza kaldırır, 0,36'da (0,25 sn) atış ve geri tepme, toparlanma. */
	public static final Klip OMUZDAN_ATIS = Klip.ozel("omuzdan_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -74, -4, 0), kd(0.36F, -74, -4, 0), kd(0.41F, -94, -4, 0), k(0.6F, -74, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.36F, 0, 0, 0), pd(0.41F, 0, 0, 2), p(0.6F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -84, 40, 0), kd(0.36F, -84, 40, 0), kd(0.41F, -102, 40, 0), k(0.6F, -84, 40, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, -92, 0, 0), kd(0.36F, -92, 0, 0), kd(0.41F, -86, 0, 0), k(0.6F, -92, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 2, -10, 0), kd(0.36F, 2, -10, 0), kd(0.41F, -8, -10, 0), k(0.62F, 0, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 6, -10, 0), k(0.7F, 6, -10, 0), k(1, 0, 0, 0)))
			.build());

	/** Kutu atma (W, 0,7 sn): tüfek sağ elde yanda, sol kol baş üstünden geriye kurup 0,36'da (0,25 sn) öne fırlatır. */
	public static final Klip KUTU_ATMA = Klip.ozel("kutu_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -160, 0, -24), kd(0.26F, -170, 0, -20), k(0.36F, -80, 0, -4), k(0.6F, -60, 0, -4), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, -10, 0, 14), k(0.6F, -10, 0, 14), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.18F, -50, 0, 0), k(0.6F, -50, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, -8, -16, 0), k(0.36F, 10, 14, 0), k(0.65F, 4, 8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, -6, 14, 0), k(0.36F, 0, -12, 0), k(0.65F, 0, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.36F, -18, 0, 0), k(0.65F, -12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Yana kayış (E, ~0,4 sn): alçalıp yana yatar, bacaklar açılır, tüfek iki elle göğüste; toparlanma. */
	public static final Klip YANA_KAYIS = Klip.ozel("yana_kayis", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 14, 0, -16), k(0.7F, 10, 0, -12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -2.5F, 0), p(0.7F, 0, -2, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, -30, 0, 26), k(0.7F, -24, 0, 20), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, 24, 0, -16), k(0.7F, 20, 0, -12), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -40, -20, 0), k(0.7F, -36, -20, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -56, 40, 0), k(0.7F, -52, 40, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, -40, 0, 0), k(0.7F, -40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -10, 0, 14), k(0.7F, -8, 0, 10), k(1, 0, 0, 0)))
			.build());

	/**
	 * Son fişek (R, 0,9 sn): ayaklar açık, tüfek omuzda; 0,28'de (0,25 sn) dev atış: kollar ve namlu havaya kalkar, gövde
	 * arkaya yaslanıp geriye savrulur, sonra toparlanır.
	 */
	public static final Klip SON_FISEK = Klip.ozel("son_fisek", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -74, -4, 0), kd(0.28F, -74, -4, 0), kd(0.34F, -128, -4, 0), k(0.6F, -100, -4, 0), k(0.85F, -60, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -84, 40, 0), kd(0.28F, -84, 40, 0), kd(0.34F, -140, 30, 0), k(0.6F, -100, 20, 0), k(0.85F, -50, 20, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, -92, 0, 0), kd(0.28F, -92, 0, 0), kd(0.34F, -80, 0, 0), k(0.7F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 6, -10, 0), kd(0.28F, 6, -10, 0), kd(0.36F, -24, -10, 0), k(0.62F, -14, -6, 0), k(0.85F, 2, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.28F, 0, 0, 0), pd(0.36F, 0, 0.5F, 3), p(0.62F, 0, 0, 4), p(0.85F, 0, 0, 1), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 6, -10, 0), k(0.36F, 18, -6, 0), k(0.7F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, 14, 0, 8), k(0.36F, 4, 0, 8), k(0.62F, -16, 0, 6), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, -16, 0, -8), k(0.36F, -26, 0, -8), k(0.62F, -10, 0, -6), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());
}

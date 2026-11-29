package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.SisNisancisi;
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
 * Sis Nişancısı: önü açık derin kapüşonlu, yerlere inen koyu yeşil pelerinli, alnında altın bant, gözleri yeşil parlayan
 * kurtarıcı; iki elle kalçada taşıdığı, kendi boyundan uzun kalıntı topu. Doku ve top {@code araclar/model/sis_nisancisi.py}
 * (128x64 ek parça, 64x64 top), skin {@code araclar/skin/sis_nisancisi.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: kapüşon (ön yüzü çerçeve, arkada sivri uç), alın bandı + yeşil taş, uzun pelerin (sis deseni,
 *       yırtık kenar), pelerinin ön kenarları, omuz örtüleri ({@code omuzluk} adıyla: kolun dönüşünün yarısını geri alır),
 *       göğüste yuvarlak toka, kemer + toka, etek, demir bileklik.</li>
 *   <li><b>Taşıma</b> {@link #TOP_KALCADA}: top kalça hizasında, ağzı öne ve hafif aşağı, sol el üst tutamakta.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #KALCA_ATISI} / {@link #GOGUS_ATISI} (ağır, ağır geri tepme); Q
 *       {@link #DELICI_ISIN} (dizler kırık, 0,4 sn'de atış); W {@link #SIS_FIRLATMA} (topu aşağıdan yukarı savurup sis
 *       fırlatır); E {@link #SIS_CAGIRMA} (topun ağzını yere dayayıp sol eli göğe açar, 1 sn); R {@link #GOK_ISINI}
 *       (geniş, alçak duruş, 1 sn yüklenip ateş, geri kayar); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(SisNisancisi.class)
public final class SisNisancisiModeli extends ModelTanimi {
	/** Kalçada top: kol toplam −28°, hafif yana açık; top ağzı 6° aşağı; sol el üst tutamakta. */
	public static final TasimaPozu TOP_KALCADA = new TasimaPozu("top_kalcada", -28, -10, 10, -34, 0, 0, new float[] {-42, 34, 0});

	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TOP_KALCADA);
		m.silah("sis_nisancisi");
		m.duzVurus(KALCA_ATISI).sirayla(GOGUS_ATISI).onizleme(0.12F, 0.24F, 0.5F);
		m.yuva(0, DELICI_ISIN).onizleme(0.3F, 0.55F, 0.7F);     // atış 0,4 sn (0,75 sn'lik klipte 0,53)
		m.yuva(1, SIS_FIRLATMA).onizleme(0.2F, 0.42F, 0.65F);   // atış 0,25 sn
		m.yuva(2, SIS_CAGIRMA).onizleme(0.3F, 0.6F, 0.85F);     // sis 1 sn'de
		m.yuva(3, GOK_ISINI).onizleme(0.3F, 0.73F, 0.85F);      // atış 1 sn (1,4 sn'lik klipte 0,71)
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi sis_nisancisi.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Kafa: önü açık kapüşon (ön yüzü çerçeve), arkada sivri uç; alın bandı + yeşil taş
		kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 9, 9)
				.texOffs(36, 0).addBox(-1.5F, -8.2F, 3.8F, 3, 3, 3)
				.texOffs(36, 6).addBox(-3, -6.6F, -4.7F, 6, 1, 1)
				.texOffs(50, 6).addBox(-1, -7.1F, -5, 2, 2, 1), PartPose.ZERO);
		// Gövde: göğüste toka, kemer + toka, pelerinin ön kenarları, etek, uzun pelerin
		CubeListBuilder govdeKutu = kemer(CubeListBuilder.create(), 22, 18, true)
				.texOffs(78, 0).addBox(-1.5F, 0.2F, -3.1F, 3, 3, 1);
		ayna(govdeKutu, false, 92, 18, -4.6F, 0.4F, -2.9F, 2, 12, 1);
		ayna(govdeKutu, true, 92, 18, -4.6F, 0.4F, -2.9F, 2, 12, 1);
		PartDefinition govde = kok.addOrReplaceChild("govde", govdeKutu, PartPose.ZERO);
		pestamal(govde, 58, 18, 6, 9);
		pelerin(govde, 0, 18, 10, 19);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", bileklik(CubeListBuilder.create(), sol, 72, 18), PartPose.ZERO);
			kol.addOrReplaceChild("omuzluk", ayna(CubeListBuilder.create(), sol, 56, 0, -3.5F, -2.6F, -3, 5, 4, 6), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler sis_nisancisi.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -------------------
	// Kalça nişanı: sağ kol toplam −30° (klip −12 + vanilya −18), silah −30 (ağız yatay); ağız yükselişi = silah − kolun
	// toplam açısı. Sol el topun üst tutamağında.

	/** Kalçadan atış (düz vuruş): top kalçada, 0,2'de ağır geri tepme (gövde geri, ağız kalkar), toparlanma. */
	public static final Klip KALCA_ATISI = Klip.ozel("kalca_atisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -12, -10, 10), kd(0.2F, -12, -10, 10), kd(0.26F, -30, -10, 10), k(0.55F, -12, -10, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -40, 34, 0), kd(0.2F, -40, 34, 0), kd(0.26F, -58, 34, 0), k(0.55F, -40, 34, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, -30, 0, 0), k(0.55F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 4, 10, 0), kd(0.2F, 4, 10, 0), kd(0.28F, -10, 10, 0), k(0.55F, 2, 8, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, 0, 0), pd(0.28F, 0, 0, 2), p(0.6F, 0, 0, 0.5F), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, 6, -10, 0), k(0.6F, 6, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, 12, 0, 6), k(0.6F, 12, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, -12, 0, -6), k(0.6F, -12, 0, -6), k(1, 0, 0, 0)))
			.build());

	/** Göğüsten atış (düz vuruş, sırayla): topu göğüs hizasına kaldırır, 0,2'de geri tepme. */
	public static final Klip GOGUS_ATISI = Klip.ozel("gogus_atisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -58, -10, 4), kd(0.2F, -58, -10, 4), kd(0.26F, -74, -10, 4), k(0.55F, -58, -10, 4), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -76, 36, 0), kd(0.2F, -76, 36, 0), kd(0.26F, -92, 36, 0), k(0.55F, -76, 36, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, -76, 0, 0), k(0.55F, -76, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 2, -8, 0), kd(0.2F, 2, -8, 0), kd(0.28F, -12, -8, 0), k(0.55F, 0, -6, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, 0, 0), pd(0.28F, 0, 0, 2), p(0.6F, 0, 0, 0.5F), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, 4, -8, 0), k(0.6F, 4, -8, 0), k(1, 0, 0, 0)))
			.build());

	/** Delici ışın (Q, 0,75 sn): dizler kırık, gövde öne yaslı, 0,53'te (0,4 sn) atış: gövde geri savrulur, ağız kalkar. */
	public static final Klip DELICI_ISIN = Klip.ozel("delici_isin", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -14, -10, 10), k(0.5F, -14, -10, 10), kd(0.53F, -14, -10, 10), kd(0.6F, -40, -10, 10), k(0.85F, -14, -10, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -42, 34, 0), k(0.5F, -42, 34, 0), kd(0.53F, -42, 34, 0), kd(0.6F, -66, 34, 0), k(0.85F, -42, 34, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, -32, 0, 0), k(0.85F, -32, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 10, 8, 0), k(0.5F, 11, 8, 0), kd(0.53F, 11, 8, 0), kd(0.62F, -14, 8, 0), k(0.85F, 2, 6, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -2, 0), p(0.53F, 0, -2, 0), pd(0.62F, 0, -1.5F, 3), p(0.85F, 0, -1, 1.5F), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 0, -8, 0), k(0.53F, 0, -8, 0), kd(0.62F, 10, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, 18, 0, 10), k(0.85F, 18, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, -26, 0, -10), k(0.85F, -26, 0, -10), k(1, 0, 0, 0)))
			.build());

	/** Sis fırlatma (W, 0,6 sn): top sağ alttan kurulur, 0,42'de (0,25 sn) yukarı-öne savrulur, gövde sağdan sola döner. */
	public static final Klip SIS_FIRLATMA = Klip.ozel("sis_firlatma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.22F, 4, 10, 26), kd(0.42F, -96, -26, 4), k(0.7F, -80, -20, 4), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.22F, -20, 20, -6), kd(0.42F, -100, 40, 0), k(0.7F, -84, 36, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.22F, 10, 0, 0), kd(0.42F, -80, 0, 0), k(0.7F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.22F, 8, -26, 0), kd(0.42F, -8, 18, 0), k(0.7F, -4, 12, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.22F, 10, 14, 0), k(0.42F, -10, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.42F, -20, 0, 0), k(0.7F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.42F, 14, 0, 0), k(0.7F, 12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Sis çağırma (E, 1,2 sn): topun ağzını sağ yanına, yere dayar; sol el göğe açılır, baş yukarı; 0,83'te (1 sn) sis sarar,
	 * kollar iner.
	 */
	public static final Klip SIS_CAGIRMA = Klip.ozel("sis_cagirma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -26, 14, 22), k(0.85F, -26, 14, 22), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -132, 0, 0), k(0.85F, -132, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -150, 0, -40), k(0.6F, -162, 0, -46), kd(0.83F, -168, 0, -50), k(0.92F, -60, 0, -50), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -4, 0, 0), k(0.6F, -8, 0, 0), k(0.85F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -16, 0, 0), k(0.6F, -26, 0, 0), k(0.85F, -20, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Gök ışını (R, 1,4 sn): bacaklar geniş, gövde alçalıp öne yaslanır, top kalçada; yüklenirken titrer, 0,714'te (1 sn)
	 * atış: gövde geriye savrulup bir adım kayar; toparlanma.
	 */
	public static final Klip GOK_ISINI = Klip.ozel("gok_isini", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -16, -12, 8), kd(0.4F, -18, -12, 8), kd(0.5F, -14, -12, 8), kd(0.6F, -18, -12, 8),
					kd(0.714F, -14, -12, 8), kd(0.78F, -48, -12, 8), k(0.9F, -24, -12, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -44, 34, 0), k(0.714F, -44, 34, 0), kd(0.78F, -70, 30, -10), k(0.9F, -50, 34, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -34, 0, 0), k(0.9F, -34, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 14, 6, 0), k(0.714F, 14, 6, 0), kd(0.8F, -18, 6, 0), k(0.9F, -4, 4, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, -3, 0), p(0.714F, 0, -3, 0), pd(0.8F, 0, -2, 4), p(0.9F, 0, -1.5F, 4), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -6, -6, 0), k(0.714F, -6, -6, 0), kd(0.8F, 14, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, 22, 0, 14), k(0.9F, 22, 0, 14), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, -30, 0, -14), k(0.9F, -30, 0, -14), k(1, 0, 0, 0)))
			.build());
}

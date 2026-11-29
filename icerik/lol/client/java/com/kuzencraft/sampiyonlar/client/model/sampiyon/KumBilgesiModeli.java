package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.KumBilgesi;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * Kum Bilgesi: kum rengi kukuletalı cüppeli yaşlı çöl bilgesi; alında mor taşlı altın bant, göğse inen uzun beyaz sakal, elde
 * ucunda iki altın pençenin tuttuğu mor ruh taşı olan boğumlu asa. Doku ve asa {@code araclar/model/kum_bilgesi.py} (128x64 ek
 * parça, 64x64 asa), skin {@code araclar/skin/kum_bilgesi.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: önü açık kukuleta (sivri tepesi arkaya yatık), alın bandı + mor taş, iki parçalı sakal
 *       ({@code sakal/uc}: uç yürürken sallanır, baş eğilince sarkık kalır); dik yaka, altın işlemeli kemer + mor taşlı toka,
 *       önde cüppe eteği ({@code etek}), arkada uzun kum rengi pelerin; omuzlarda bez omuz örtüsü ({@code omuzluk}: kolun
 *       dönüşünün yarısını geri alır), bilekte geniş cüppe yeni.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#ASA}: asa yürüme sopası gibi yanda.</li>
 *   <li><b>Biçim değişimi</b>: R'deki büyüme sunucunun ölçek özniteliğiyle kendiliğinden yansır (bayrak gerekmez).</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla mızrak kesme / iki elle saplama / ağır dikey (asayla); Q {@link #ASA_DOLDURMA}
 *       (asanın taşı yüze, öbür el taşın üstünde), Q'nun güçlenen vuruşu ağır indirme ({@code ozel}, sunucuda
 *       {@code KumBilgesi.saldiriIsabet}); W {@link #PARMAK_ISARET} (hedefi işaret eden kol); E {@link #ASA_DIKME} (asa
 *       kaldırılıp 0,264 sn'de yere dikilir); R {@link #KUM_CAGRISI} (kollar ve asa göğe, baş arkaya); geri çağırma {@link #ASALI_DIZ_COKME} (taş yukarıda).</li>
 * </ul>
 */
@ModelSahibi(KumBilgesi.class)
public final class KumBilgesiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), KumBilgesiModeli::herKare);
		m.insanPozu(TasimaPozu.ASA);
		m.silah("kum_bilgesi");
		m.duzVurus(Klipler.MIZRAK_KESME).sirayla(Klipler.MIZRAK_IKI_EL_SAPLAMA, Klipler.AGIR_DIKEY);
		m.yuva(0, ASA_DOLDURMA).onizleme(0.2F, 0.45F, 0.7F);
		m.yuva(1, PARMAK_ISARET).onizleme(0.2F, 0.4F, 0.7F);
		m.yuva(2, ASA_DIKME).onizleme(0.25F, 0.44F, 0.65F);
		m.yuva(3, KUM_CAGRISI).onizleme(0.2F, 0.4F, 0.7F);
		m.geriCagirma(ASALI_DIZ_COKME);
		m.ozel(KumBilgesi.ANIM_EMICI_VURUS, Klipler.AGIR_INDIRME).onizleme(0.15F, 0.3F, 0.55F);
	}

	/** Ek parçalar (doku yerleşimi kum_bilgesi.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 9, 9, new CubeDeformation(0.1F))   // kukuleta (önü açık)
				.texOffs(36, 8).addBox(-3.5F, -7.3F, -4.75F, 7, 1, 1)                             // alın bandı
				.texOffs(52, 8).addBox(-1, -7.9F, -5.2F, 2, 2, 1), PartPose.ZERO);                 // mor taş
		kafa.addOrReplaceChild("tepe", CubeListBuilder.create()
				.texOffs(36, 0).addBox(-2.5F, -2, -2.5F, 5, 2, 5)
				.texOffs(56, 0).addBox(-1.5F, -3.8F, -1.5F, 3, 2, 3), PartPose.offsetAndRotation(0, -8.5F, 1.4F, -0.55F, 0, 0));
		PartDefinition sakal = kafa.addOrReplaceChild("sakal", CubeListBuilder.create().texOffs(68, 0).addBox(-3, 0, -0.5F, 6, 5, 1),
				PartPose.offset(0, -3, -4.4F));
		sakal.addOrReplaceChild("uc", CubeListBuilder.create().texOffs(82, 0).addBox(-2, 0, -0.5F, 4, 6, 1),
				PartPose.offset(0, 4.8F, 0.1F));
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 18, true)
				.texOffs(92, 0).addBox(-4.5F, -0.5F, -2.5F, 9, 2, 5), PartPose.ZERO);           // dik yaka
		pestamal(govde, 36, 18, 6, 10);
		pelerin(govde, 50, 18, 10, 16);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol",
					ayna(CubeListBuilder.create(), sol, 96, 18, -4, 5.5F, -3, 6, 4, 6), PartPose.ZERO);      // cüppe yeni
			kol.addOrReplaceChild("omuzluk", ayna(CubeListBuilder.create(), sol, 72, 18, -4, -2.6F, -3, 6, 3, 6), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Standart parçalar (etek, pelerin, omuz örtüsü) + sakalın ucu: yürürken sallanır, baş eğilince sarkık kalır. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		ModelPart kafa = kok.getChild("kafa"), uc = kafa.getChild("sakal").getChild("uc");
		uc.xRot = Mth.sin(adim * 2) * 0.08F * yuru + Mth.sin(s.ageInTicks * 0.06F) * 0.03F - Math.max(0, kafa.xRot) * 0.8F;
		uc.zRot = Mth.sin(adim) * 0.06F * yuru;
	}

	// --- Kendi klipleri (süreler kum_bilgesi.json → mcKlipSuresi) ------------------------------------------------------

	/** Asa doldurma (Q, 0,5 sn): asa önde dik, taşı yüz hizasında; öbür el avuç aşağı taşın üstünde, baş eğik. */
	public static final Klip ASA_DOLDURMA = Klip.ozel("asa_doldurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -60, -30, 0), k(0.75F, -58, -30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, 14, 0, 0), k(0.75F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -104, 34, 0), k(0.5F, -100, 30, 0), k(0.75F, -104, 34, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, 10, 0, 0), k(0.75F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, 4, 0, 0), k(0.75F, 4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Parmak işaret (W, 0,5 sn): öbür kol hedefe uzanıp işaret eder, gövde öne; asa yanda. */
	public static final Klip PARMAK_ISARET = Klip.ozel("parmak_isaret", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -60, 10, -10), kd(0.35F, -96, -10, 0), k(0.75F, -94, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.35F, 0, 0, -1.5F), p(0.75F, 0, 0, -1.5F), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -14, 38, -6), k(0.75F, -14, 38, -6), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, 60, -10, 0), k(0.75F, 60, -10, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 0, 10, 0), k(0.35F, 6, -14, 0), k(0.75F, 6, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.35F, 4, 10, 0), k(0.75F, 4, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.35F, -18, 0, 0), k(0.75F, -16, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Asa dikme (E, 0,6 sn): asa iki elle dik kaldırılır, 0,44'te (0,264 sn = gecikme) eller iner ve asanın dibi yere vurulur; taş yukarıda. */
	public static final Klip ASA_DIKME = Klip.ozel("asa_dikme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -110, -24, 0), kd(0.44F, -46, -22, 0), k(0.75F, -44, -22, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -116, 30, 0), kd(0.44F, -54, 28, 0), k(0.75F, -52, 26, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.3F, -36, 0, 0), kd(0.44F, 28, 0, 0), k(0.75F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, -6, 0, 0), kd(0.46F, 14, 0, 0), k(0.75F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.3F, 0, 1, 0), pd(0.44F, 0, -1.2F, 0), p(0.75F, 0, -1, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -10, 0, 0), k(0.46F, 14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Asalı diz çökme (geri çağırma): ortak diz çökmenin aynısı, ama asa ters saplanmaz, taşı yukarıda dik durur (ortak klipte
	 * {@code silah} −170: kılıç ucu yere; asada taş yere giriyordu). Süre kanala gerilir, giriş / çıkış ilk ve son %5.
	 */
	public static final Klip ASALI_DIZ_COKME = Klip.ozel("asali_diz_cokme", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.05F, 0, -6, 0), p(0.96F, 0, -6, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.05F, 72, 0, 0), k(0.96F, 72, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.05F, -62, 0, 0), k(0.96F, -62, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.05F, -62, -30, 0), k(0.5F, -60, -30, 0), k(0.96F, -62, -30, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.05F, -76, 34, 0), k(0.5F, -74, 34, 0), k(0.96F, -76, 34, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.05F, 10, 0, 0), k(0.96F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.05F, 18, 0, 0), k(0.5F, 24, 0, 0), k(0.96F, 18, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Kum çağrısı (R, 1 sn): asa göğe, öbür kol yana-yukarı açık, göğüs öne, baş arkaya (0-0,3); tutulur, toparlanma. */
	public static final Klip KUM_CAGRISI = Klip.ozel("kum_cagrisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -164, -6, 18), k(0.75F, -160, -6, 18), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.3F, -88, 0, 0), k(0.75F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -150, 0, -36), k(0.75F, -146, 0, -34), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -28, 0, 0), k(0.75F, -24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, -8, 0, 0), k(0.75F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, 0, 0, 8), k(0.75F, 0, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 0, 0, -8), k(0.75F, 0, 0, -8), k(1, 0, 0, 0)))
			.build());
}

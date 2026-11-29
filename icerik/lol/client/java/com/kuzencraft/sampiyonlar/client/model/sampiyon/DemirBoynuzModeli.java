package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.DemirBoynuz;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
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
 * Demir Boynuz: dev boğa-adam. İnsan türü (oyuncu modeli + ek parça), ama kafa tümüyle ek parçadır: oyuncu kafasını saran
 * 10x9x9 boğa kafatası, öne çıkan geniş burun ve demir burun halkası, alın çıkıntısının altında kor sarısı gözler, iki yana
 * açılıp yukarı-öne kıvrılan demir uçlu fildişi boynuzlar, yana sarkan kulaklar, tepede kara perçem. Oyuncu modelinin bütün
 * kemikleri ve klip kitaplığı aynen çalışır; skin kafası yalnız kafatasının içinde kalır. Doku {@code araclar/model/demir_boynuz.py}
 * (128x64), skin {@code araclar/skin/demir_boynuz.py}.
 * <ul>
 *   <li><b>Gövde</b>: enseden sırta kara yeleli kas kamburu, göğüste çapraz kırık zincir (kopuk ucu sarkar), demir tokalı
 *       kemer, önde ve arkada perçinli deri peştamal, kalçadan sallanan püsküllü kuyruk.</li>
 *   <li><b>Kollar / bacaklar</b>: iri yuvarlak, perçinli eski demir omuzluk; bileklerde kırık pranga (zincir ucu sarkar);
 *       baldırda kürk tozluk, ayakta yarık toynak.</li>
 *   <li><b>Klipler</b> (süreler {@code demir_boynuz.json → mcKlipSuresi}): düz vuruş sırayla sağ yumruk / sol yumruk /
 *       boynuzla tos; Q iki yumrukla yere vurma (kitaplık; 0,6 sn → vuruş 0,25 sn); W {@link #ATILIP_TOS} (baş eğik hücum,
 *       sonda boynuzla yukarı savurma); E {@link #TOYNAK_VURMA} (iki kez yere basıp burnundan solur); R {@link #GOGUS_GERME}
 *       (kollar yana-yukarı, göğüs önde, baş göğe; 0,25 sn'de en açık); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(DemirBoynuz.class)
public final class DemirBoynuzModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.ek(tanim(), DemirBoynuzModeli::herKare);
		k.duzVurus(SAG_YUMRUK).sirayla(SOL_YUMRUK, BOYNUZ_TOSU);
		k.yuva(0, Klipler.YERE_VURMA).onizleme(0.25F, 0.42F, 0.7F);
		k.yuva(1, ATILIP_TOS).onizleme(0.2F, 0.5F, 0.85F);
		k.yuva(2, TOYNAK_VURMA).onizleme(0.15F, 0.25F, 0.6F);
		k.yuva(3, GOGUS_GERME).onizleme(0.12F, 0.3F, 0.7F);
		k.geriCagirma(Klipler.DIZ_COKME);
	}

	private static final CubeDeformation INCE = new CubeDeformation(-0.15F);

	/** Ek parçalar (doku yerleşimi demir_boynuz.py → YER ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();

		// --- Kafa: oyuncu kafasını saran boğa kafatası (alt yüzü boyun içinde kalır) --------------------------------------
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-5, -9, -4.5F, 10, 9, 9, new CubeDeformation(0, 0.15F, 0))   // kafatası
				.texOffs(38, 0).addBox(-3, -5, -8.5F, 6, 5, 4)                                       // geniş burun
				.texOffs(58, 0).addBox(-5, -8, -6.5F, 10, 2, 2)                                      // alın çıkıntısı
				.texOffs(58, 4).addBox(-3, -10.5F, -3.5F, 6, 2, 5), PartPose.ZERO);                  // perçem
		// Burun halkası: burnun altından sarkar (ince demir), yürürken sallanır
		kafa.addOrReplaceChild("halka", CubeListBuilder.create()
				.texOffs(38, 9).addBox(-2, 2, -0.5F, 4, 1, 1, INCE)
				.texOffs(48, 9).addBox(-2, 0, -0.5F, 1, 3, 1, INCE)
				.texOffs(48, 9).mirror().addBox(1, 0, -0.5F, 1, 3, 1, INCE), PartPose.offset(0, -1.4F, -8.85F));
		for (boolean sol : new boolean[] {false, true}) {
			float yon = sol ? -1 : 1; // sağ (−x) için 1
			// Kulak: boynuz kökünün altında yana ve hafif aşağı
			kafa.addOrReplaceChild(sol ? "sol_kulak" : "sag_kulak", ayna(CubeListBuilder.create(), sol, 80, 4, -3, -1, -0.5F, 3, 2, 1),
					PartPose.offsetAndRotation(sol ? 5 : -5, -5.5F, 0.5F, 0, 0, -0.35F * yon));
			// Boynuz: kafatasının üst yanından dışa (kök), yukarı-öne kıvrılan orta parça, demir kapak ve sivri uç
			PartDefinition boynuz = kafa.addOrReplaceChild(sol ? "sol_boynuz" : "sag_boynuz",
					ayna(CubeListBuilder.create(), sol, 88, 0, -5, -1.5F, -1.5F, 5, 3, 3),
					PartPose.offsetAndRotation(sol ? 4.6F : -4.6F, -7.6F, -1, 0, -0.15F * yon, 0.2F * yon));
			PartDefinition orta = boynuz.addOrReplaceChild("boynuz_orta", ayna(CubeListBuilder.create(), sol, 104, 0, -1, -5, -1, 2, 5, 2),
					PartPose.offsetAndRotation(sol ? 4.2F : -4.2F, 0.6F, 0, 0.5F, 0, -1.0F * yon));
			orta.addOrReplaceChild("boynuz_uc", CubeListBuilder.create().texOffs(112, 0).mirror(sol).addBox(-1.5F, -2.2F, -1.5F, 3, 3, 3, new CubeDeformation(-0.55F))
					.texOffs(124, 0).mirror(sol).addBox(-0.5F, -4.6F, -0.5F, 1, 3, 1), PartPose.offsetAndRotation(0, -4.6F, 0, 0.2F, 0, 0.45F * yon));
		}

		// --- Gövde: ense kamburu, göğüste kırık zincir, kemer, peştamal, kuyruk ---------------------------------------------
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create().texOffs(0, 18).addBox(-4.5F, 0, 1.6F, 9, 4, 4),
				26, 18, true), PartPose.ZERO);
		PartDefinition zincir = govde.addOrReplaceChild("zincir", CubeListBuilder.create().texOffs(62, 18).addBox(-1, -7, -0.5F, 2, 14, 1),
				PartPose.offsetAndRotation(0, 5.2F, -2.5F, 0, 0, -0.6F));
		zincir.addOrReplaceChild("zincir_ucu", CubeListBuilder.create().texOffs(68, 18).addBox(-0.5F, 0, -0.5F, 1, 4, 1),
				PartPose.offsetAndRotation(0, 6.6F, 0, 0, 0, 0.6F));
		pestamal(govde, 72, 18, 6, 8);
		govde.addOrReplaceChild("arka_etek", CubeListBuilder.create().texOffs(98, 18).addBox(-3, 0, -0.5F, 6, 7, 1),
				PartPose.offset(0, 10, 2.7F));
		PartDefinition kuyruk = govde.addOrReplaceChild("kuyruk", CubeListBuilder.create().texOffs(86, 18).addBox(-0.5F, 0, -0.5F, 1, 8, 1),
				PartPose.offsetAndRotation(0, 8.8F, 3.3F, 0.15F, 0, 0));
		kuyruk.addOrReplaceChild("puskul", CubeListBuilder.create().texOffs(90, 18).addBox(-1, 0, -1, 2, 3, 2), PartPose.offset(0, 7.5F, 0));

		// --- Kollar ve bacaklar --------------------------------------------------------------------------------------------
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol",
					ayna(CubeListBuilder.create(), sol, 56, 34, -3.5F, 6.5F, -2.5F, 5, 3, 5), PartPose.ZERO);   // pranga
			omuzluk(kol, sol, 0, 26, 2, false, true);
			kol.addOrReplaceChild("pranga_zinciri", CubeListBuilder.create().texOffs(76, 34).mirror(sol).addBox(-0.5F, 0, -0.5F, 1, 4, 1),
					PartPose.offsetAndRotation(sol ? 1 : -1, 9.4F, 2.2F, 0.3F, 0, 0));
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", ayna(ayna(CubeListBuilder.create(), sol, 80, 34, -2.5F, 3, -2.5F, 5, 5, 5),
					sol, 100, 34, -2.5F, 9, -2.75F, 5, 3, 5), PartPose.ZERO);                                     // kürk tozluk, toynak
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/**
	 * Her kare: ortak parçalar (peştamal, omuzluk) + burun halkası yürüyüşle sallanır, kuyruk ve püskülü salınır (yürürken
	 * daha çok), zincir uçları adımla sallanır, kulaklar arada bir seğirir.
	 */
	private static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float t = s.ageInTicks;
		ModelPart kafa = kok.getChild("kafa");
		kafa.getChild("halka").xRot = Mth.sin(adim * 2) * 0.5F * yuru + Mth.sin(t * 0.1F) * 0.08F - kafa.xRot * 0.8F;
		float seyirme = Math.max(0, Mth.sin(t * 0.05F) - 0.92F) * 6;
		kafa.getChild("sag_kulak").zRot = -0.35F + seyirme * 0.4F;
		kafa.getChild("sol_kulak").zRot = 0.35F - Math.max(0, Mth.sin(t * 0.05F + 2.2F) - 0.92F) * 2.4F;
		ModelPart govde = kok.getChild("govde");
		ModelPart kuyruk = govde.getChild("kuyruk");
		kuyruk.zRot = Mth.sin(t * 0.07F) * 0.18F + Mth.sin(adim) * 0.3F * yuru;
		kuyruk.xRot = 0.15F + 0.3F * yuru + Mth.sin(t * 0.05F) * 0.05F;
		kuyruk.getChild("puskul").zRot = Mth.sin(t * 0.07F - 0.9F) * 0.3F + Mth.sin(adim - 0.8F) * 0.3F * yuru;
		govde.getChild("arka_etek").xRot = Math.max(0, Math.max(kok.getChild("sag_bacak").xRot, kok.getChild("sol_bacak").xRot)) * 0.9F;
		govde.getChild("zincir").getChild("zincir_ucu").xRot = Mth.sin(adim * 2) * 0.35F * yuru + Mth.sin(t * 0.09F) * 0.06F;
		for (String ad : new String[] {"sag_kol", "sol_kol"}) {
			ModelPart kol = kok.getChild(ad);
			// pranga zinciri kolun dönüşünün bir kısmını geri alır: yere doğru sarkar
			kol.getChild("pranga_zinciri").xRot = 0.3F - kol.xRot * 0.7F + Mth.sin(adim * 2 + 0.6F) * 0.3F * yuru;
		}
	}

	// --- Kendi klipleri (çizelge 0..1; süre veriden) ---------------------------------------------------------------------

	/** Sağ yumruk (düz vuruş): kolu geri kurup gövdeyi burarak öne yumruk (vuruş 0,28), sol kol siperde. */
	public static final Klip SAG_YUMRUK = Klip.ozel("sag_yumruk", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.16F, 28, 10, 14), kd(0.28F, -92, -18, 0), k(0.5F, -84, -16, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.16F, 0, 0, 1.5F), p(0.28F, 0, 0, -2.5F), p(0.5F, 0, 0, -2), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.16F, -50, 20, 0), k(0.5F, -46, 18, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.16F, 0, 18, 0), kd(0.3F, 6, -20, 0), k(0.55F, 4, -14, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.28F, 8, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Sol yumruk (düz vuruş): {@link #SAG_YUMRUK}'un aynası. */
	public static final Klip SOL_YUMRUK = Klip.ozel("sol_yumruk", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.16F, 28, -10, -14), kd(0.28F, -92, 18, 0), k(0.5F, -84, 16, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.16F, 0, 0, 1.5F), p(0.28F, 0, 0, -2.5F), p(0.5F, 0, 0, -2), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.16F, -50, -20, 0), k(0.5F, -46, -18, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.16F, 0, -18, 0), kd(0.3F, 6, 20, 0), k(0.55F, 4, 14, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.28F, 8, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Boynuzla tos (düz vuruş): başı geri çekip öne-aşağı indirir, boynuzlar öne (vuruş 0,3), yukarı kaldırarak toparlanır. */
	public static final Klip BOYNUZ_TOSU = Klip.ozel("boynuz_tosu", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.16F, -8, 0, 0), kd(0.3F, 22, 0, 0), k(0.5F, 16, 0, 0), k(0.7F, -4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.16F, 0, 0, 1), p(0.3F, 0, 0, -2.5F), p(0.5F, 0, 0, -2), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.16F, -14, 0, 0), kd(0.3F, 32, 0, 0), k(0.5F, 26, 0, 0), k(0.7F, -14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.16F, -20, 0, 18), k(0.3F, 30, 0, 22), k(0.6F, 20, 0, 18), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.16F, -20, 0, -18), k(0.3F, 30, 0, -22), k(0.6F, 20, 0, -18), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -24, 0, 0), k(0.6F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 18, 0, 0), k(0.6F, 14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Atılıp tos (W, hedefe atılma süresince): başını indirip boynuzları öne verir, kollar geride, öne eğik hücum (0,15-0,7);
	 * varınca (0,8) başı ve gövdeyi yukarı savurur, toparlanır.
	 */
	public static final Klip ATILIP_TOS = Klip.ozel("atilip_tos", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 30, 0, 0), k(0.7F, 32, 0, 0), kd(0.82F, -12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, -1, 0), p(0.7F, 0, -1, 0), p(0.82F, 0, 1, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 34, 0, 0), k(0.7F, 36, 0, 0), kd(0.82F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 50, 0, 16), k(0.7F, 54, 0, 18), k(0.82F, -30, 0, 30), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, 50, 0, -16), k(0.7F, 54, 0, -18), k(0.82F, -30, 0, -30), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -40, 0, 0), k(0.4F, 30, 0, 0), k(0.7F, -36, 0, 0), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, 30, 0, 0), k(0.4F, -36, 0, 0), k(0.7F, 30, 0, 0), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Toynak vurma (E): sağ toynakla (0,25) sonra sol toynakla (0,55) yere basar, her basışta gövde çöker; burnundan solur. */
	public static final Klip TOYNAK_VURMA = Klip.ozel("toynak_vurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -55, 0, 6), kd(0.25F, 0, 0, 4), k(0.4F, 0, 0, 4), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 0, 0, -4), k(0.45F, -55, 0, -6), kd(0.55F, 0, 0, -4), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, 1.2F, 0), kd2(0.25F, -1.2F), p(0.32F, 0, 0, 0), p(0.45F, 0, 1.2F, 0), kd2(0.55F, -1.2F),
					p(0.65F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, 8, 0, 3), k(0.55F, 8, 0, -3), k(0.8F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -12, 0, 0), k(0.25F, 14, 0, 0), k(0.5F, -12, 0, 0), k(0.55F, 14, 0, 0), k(0.75F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -30, 0, 34), k(0.75F, -28, 0, 30), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -30, 0, -34), k(0.75F, -28, 0, -30), k(1, 0, 0, 0)))
			.build());

	/** Doğrusal konum karesi: yalnız y (çöküş anı keskin olsun). */
	private static net.minecraft.client.animation.Keyframe kd2(float t, float y) {
		return Klip.pd(t, 0, y, 0);
	}

	/**
	 * Göğüs germe (R): kollar yana ve yukarı açılır, göğüs önde, baş göğe kalkar (0,2'de en açık: kitle kontrolünü üstünden
	 * atış), titreyerek tutar, 0,85'ten iner.
	 */
	public static final Klip GOGUS_GERME = Klip.ozel("gogus_germe", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.08F, 20, 0, 20), kd(0.2F, -30, 0, 112), k(0.5F, -28, 0, 106), k(0.85F, -28, 0, 108), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.08F, 20, 0, -20), kd(0.2F, -30, 0, -112), k(0.5F, -28, 0, -106), k(0.85F, -28, 0, -108), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.08F, 10, 0, 0), kd(0.2F, -10, 0, 0), k(0.85F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.08F, 14, 0, 0), kd(0.2F, -34, 0, 0), kd(0.3F, -30, 4, 0), kd(0.4F, -32, -4, 0), kd(0.5F, -30, 4, 0),
					k(0.6F, -30, 0, 0), k(0.85F, -28, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, 0, 0, 10), k(0.85F, 0, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, 0, 0, -10), k(0.85F, 0, 0, -10), k(1, 0, 0, 0)))
			.build());
}

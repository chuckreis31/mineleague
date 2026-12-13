package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.KirikZincir;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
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
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Sylas: zincirlerini silaha çeviren isyancı büyücü. Silah yok; iki bilekte iri demir pranga, prangalardan sarkan kırık
 * zincirler (petrisit taşlı), göğüsten çapraz geçen kayış, tokalı kemer, sol omuzda kaba yün yığını, dağınık saç.
 * Doku {@code araclar/model/kirik_zincir.py} (128x64), skin {@code araclar/skin/kirik_zincir.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: saç (tepe + ense tutamı); kayış (sağ omuzdan sol kalçaya); kemer + toka; sol omuzda yün yığını
 *       ({@code omuzluk}: kolun dönüşünü kısmen geri alır); iki bilekte pranga, dış yanından sarkan üç halkalı zincir
 *       ({@code zincir} → {@code uc}): kol kalkınca da aşağı sarkar, yürürken ve klipte savrulur.</li>
 *   <li><b>Duruş</b> {@link #durus}: kollar yanda hafif önde, yumruklar sıkılı, omuzlar yüklü (zincirleri tartan duruş).</li>
 *   <li><b>Klipler</b>: düz vuruş {@link #ZINCIR_SAVURMA} / {@link #ZINCIR_SAVURMA_SOL} (zincirli kol yandan savrulur);
 *       Q {@link #CAPRAZ_KIRBAC} (iki kol başın üstünden çapraz ileri, 0,5'te = 0,4 sn gecikme); W {@link #ZIPLAYAN_DARBE}
 *       (sıçrayıp iki kolla aşağı); E {@link #FIRAR} (öne eğik atılma), ikinci basış özel klip {@link #ZINCIR_FIRLATMA}
 *       (sağ kol ileri fırlar, 0,42'de = 0,25 sn); R {@link #GASP} (sağ kol ileri uzanır, 0,5'te yumruğunu çekip göğsüne
 *       getirir = 0,25 sn); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(KirikZincir.class)
public final class KirikZincirModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), KirikZincirModeli::herKare);
		m.insanPozu(KirikZincirModeli::durus);
		m.duzVurus(ZINCIR_SAVURMA).sirayla(ZINCIR_SAVURMA_SOL).onizleme(0.15F, 0.32F, 0.55F);
		m.yuva(0, CAPRAZ_KIRBAC).onizleme(0.25F, 0.5F, 0.7F);
		m.yuva(1, ZIPLAYAN_DARBE).onizleme(0.2F, 0.42F, 0.65F);
		m.yuva(2, FIRAR).onizleme(0.15F, 0.4F, 0.7F);
		m.yuva(3, GASP).onizleme(0.25F, 0.5F, 0.75F);
		m.ozel(KirikZincir.ANIM_KACIR, ZINCIR_FIRLATMA).onizleme(0.25F, 0.42F, 0.65F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi kirik_zincir.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.7F, -4.5F, 9, 2, 9)                    // saç tepesi (dağınık)
				.texOffs(36, 0).addBox(-4.5F, -7.5F, 2.6F, 9, 6, 2), PartPose.ZERO);   // ense tutamı
		CubeListBuilder g = CubeListBuilder.create();
		InsanParcalari.kemer(g, 16, 12, true);
		PartDefinition govde = kok.addOrReplaceChild("govde", g, PartPose.ZERO);
		// Kayış: sağ omuzdan sol kalçaya (gövdenin önünü ve arkasını sarar)
		govde.addOrReplaceChild("kayis", CubeListBuilder.create().texOffs(0, 12).addBox(-1, -6, -2.5F, 2, 12, 5),
				PartPose.offsetAndRotation(0, 5.6F, 0, 0, 0, -0.62F));
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol",
					ayna(CubeListBuilder.create(), sol, 52, 12, -4, 6.5F, -3, 6, 3, 6), PartPose.ZERO);   // pranga
			if (sol) InsanParcalari.kurkOmuzluk(kol, true, 58, 0);
			PartDefinition zincir = kol.addOrReplaceChild("zincir", CubeListBuilder.create()
					.texOffs(76, 12).addBox(-0.5F, 0, -1, 1, 2, 2)
					.texOffs(82, 12).addBox(-1, 1.6F, -0.5F, 2, 2, 1),
					PartPose.offset(sol ? 3.6F : -3.6F, 9.3F, 0));
			zincir.addOrReplaceChild("uc", CubeListBuilder.create()
					.texOffs(76, 12).addBox(-0.5F, 0, -1, 1, 2, 2)
					.texOffs(88, 12).addBox(-0.5F, 1.8F, -1, 1, 1, 2),                        // kırık son halka
					PartPose.offset(0, 3.3F, 0));
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Standart parçalar (omuzluk) + zincirler: kol kalkınca da aşağı sarkar, yürürken / savrulurken sallanır. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		for (int i = 0; i < 2; i++) {
			ModelPart kol = kok.getChild(i == 0 ? "sag_kol" : "sol_kol");
			ModelPart zincir = kol.getChild("zincir"), uc = zincir.getChild("uc");
			float faz = i * 1.7F;
			float sal = Mth.sin(adim + faz) * 0.25F * yuru + Mth.sin(s.ageInTicks * 0.1F + faz) * 0.05F;
			// yerçekimi: kolun eğiminin çoğunu geri al (kol öne kalkınca zincir yine aşağı sarkar)
			zincir.xRot = -kol.xRot * 0.85F + sal;
			zincir.zRot = -kol.zRot * 0.8F + (i == 0 ? 0.08F : -0.08F);
			uc.xRot = sal * 0.6F - (kol.xRot + zincir.xRot) * 0.15F;
		}
	}

	private static final float D = Mth.DEG_TO_RAD;

	/**
	 * Zincirleri tartan duruş: kollar yanda hafif önde ve dışa açık (prangalar gövdeye değmesin), dirsekler gevşek; nefesle
	 * omuzlar iner kalkar. Elde gerçek eşya varsa (maç dışı), binerken / yüzerken vanilya pozu kalır.
	 */
	public static void durus(PlayerModel m, ModelPart silah, AvatarRenderState s) {
		if (s.isSpectator || s.isVisuallySwimming || s.isFallFlying || s.isPassenger || s.isUsingItem || s.bedOrientation != null) return;
		if (!s.rightHandItemStack.isEmpty() || !s.leftHandItemStack.isEmpty()) return;
		float ayna = s.mainArm == HumanoidArm.RIGHT ? 1 : -1;
		float w = 1 - TasimaPozu.klipAgirligi((SampiyonRenderState) s);
		float nefes = Mth.sin(s.ageInTicks * 0.08F);
		m.rightArm.xRot = Mth.lerp(w, m.rightArm.xRot, m.rightArm.xRot * 0.8F + (-12 + nefes * 1.5F) * D);
		m.rightArm.zRot = Mth.lerp(w, m.rightArm.zRot, (8 + nefes) * D);
		m.leftArm.xRot = Mth.lerp(w, m.leftArm.xRot, m.leftArm.xRot * 0.8F + (-10 + nefes * 1.5F) * D);
		m.leftArm.zRot = Mth.lerp(w, m.leftArm.zRot, -(8 + nefes) * D);
		m.rightArm.yRot = Mth.lerp(w, m.rightArm.yRot, ayna * 4 * D);
	}

	// --- Kendi klipleri (süreler kirik_zincir.json → mcKlipSuresi; düz vuruşta saldırı aralığından) ------------------------

	/** Sağ zincir savurma (düz vuruş): kol arkaya-yana açılır, 0,32'de önden yatay savrulur, gövde döner. */
	public static final Klip ZINCIR_SAVURMA = Klip.ozel("zincir_savurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -30, 40, 70), kd(0.32F, -80, -50, 20), k(0.55F, -70, -60, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -20, 0, -10), k(0.32F, 10, 0, -20), k(0.6F, 5, 0, -15), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, -20, 0), kd(0.34F, 4, 24, 0), k(0.55F, 3, 16, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.32F, -14, 0, 0), k(0.55F, -12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.32F, 10, 0, 0), k(0.55F, 8, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Sol zincir savurma (düz vuruş): aynası. */
	public static final Klip ZINCIR_SAVURMA_SOL = Klip.ozel("zincir_savurma_sol", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -30, -40, -70), kd(0.32F, -80, 50, -20), k(0.55F, -70, 60, -10), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 10), k(0.32F, 10, 0, 20), k(0.6F, 5, 0, 15), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, 20, 0), kd(0.34F, 4, -24, 0), k(0.55F, 3, -16, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.32F, -14, 0, 0), k(0.55F, -12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.32F, 10, 0, 0), k(0.55F, 8, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kırbaç Zincir (Q, 0,8 sn): iki kol başın üstüne açılır (0-0,3), 0,5'te (× 0,8 = 0,4 sn = gecikme) önde çapraz kesişecek
	 * biçimde iner; gövde öne eğilir, sol ayak önde.
	 */
	public static final Klip CAPRAZ_KIRBAC = Klip.ozel("capraz_kirbac", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -160, 10, 40), kd(0.5F, -70, -40, 0), k(0.75F, -64, -36, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -160, -10, -40), kd(0.5F, -70, 40, 0), k(0.75F, -64, 36, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, -10, 0, 0), kd(0.52F, 16, 0, 0), k(0.75F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.5F, -24, 0, 0), k(0.75F, -22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.5F, 16, 0, 0), k(0.75F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -14, 0, 0), k(0.5F, -6, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Kral Katili (W, 0,6 sn): çömelip sıçrar, iki kol başın üstünde birleşir, 0,42'de hedefe çöküp aşağı vurur. */
	public static final Klip ZIPLAYAN_DARBE = Klip.ozel("ziplayan_darbe", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.1F, 0, -1.2F, 0), p(0.28F, 0, 3, 0), pd(0.42F, 0, -2.5F, 0), p(0.7F, 0, -2, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.28F, -10, 0, 0), kd(0.42F, 26, 0, 0), k(0.7F, 22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.28F, -170, 0, -12), kd(0.42F, -40, 0, -6), k(0.7F, -36, 0, -6), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.28F, -170, 0, 12), kd(0.42F, -40, 0, 6), k(0.7F, -36, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.28F, -30, 0, 6), k(0.42F, -50, 0, 8), k(0.7F, -46, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.28F, 10, 0, -6), k(0.42F, 30, 0, -8), k(0.7F, 28, 0, -8), k(1, 0, 0, 0)))
			.build());

	/** Firar (E, 0,4 sn): öne eğik kısa atılma, kollar geride savrulur, varışta toparlanır. */
	public static final Klip FIRAR = Klip.ozel("firar", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 24, 0, 0), k(0.6F, 26, 0, 0), k(0.85F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 50, 0, 14), k(0.6F, 56, 0, 16), k(0.85F, 0, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, 50, 0, -14), k(0.6F, 56, 0, -16), k(0.85F, 0, 0, -6), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, -40, 0, 0), k(0.45F, 30, 0, 0), k(0.75F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, 34, 0, 0), k(0.45F, -36, 0, 0), k(0.75F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 0), k(0.6F, -22, 0, 0), k(0.85F, 0, 0, 0)))
			.build());

	/** Kaçır (E ikinci basış, 0,6 sn): sağ kol arkaya çekilir, 0,42'de ileri fırlar (zincir atışı), gövde arkasından gelir. */
	public static final Klip ZINCIR_FIRLATMA = Klip.ozel("zincir_firlatma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, 30, 20, 20), kd(0.42F, -100, -6, 0), k(0.7F, -96, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.25F, 0, 0, 2), pd(0.42F, 0, 0, -3), p(0.7F, 0, 0, -2.5F), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -60, 20, 0), kd(0.42F, 20, 0, -20), k(0.7F, 16, 0, -16), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, 0, -26, 0), kd(0.44F, 8, 18, 0), k(0.7F, 6, 12, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.44F, -24, 0, 0), k(0.7F, -22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.44F, 18, 0, 0), k(0.7F, 16, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Gasp (R, 0,5 sn): sağ kol açık avuçla hedefe uzanır (0-0,3), 0,5'te (0,25 sn = gecikme) yumruğunu sıkıp göğsüne çeker,
	 * gövde geriye yaslanır; sol kol dengede yana açık.
	 */
	public static final Klip GASP = Klip.ozel("gasp", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -96, -4, 0), kd(0.5F, -70, -40, 30), k(0.75F, -66, -38, 28), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.3F, 0, 0, -3), pd(0.5F, 0, 0, 1), p(0.75F, 0, 0, 1), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -20, 0, -40), k(0.5F, -10, 0, -50), k(0.75F, -10, 0, -46), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, 10, -10, 0), kd(0.52F, -8, 10, 0), k(0.75F, -6, 8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, 6, 0, 0), k(0.5F, -10, 0, 0), k(0.75F, -8, 0, 0), k(1, 0, 0, 0)))
			.build());
}

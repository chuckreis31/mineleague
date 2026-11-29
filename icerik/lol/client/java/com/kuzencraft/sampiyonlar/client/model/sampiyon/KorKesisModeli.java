package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.KorKesis;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Kör Keşiş: silahsız dövüşçü keşiş; kazınmış baş, arkada düğümlenip iki uzun kuyrukla sarkan kızıl göz bağı, çıplak gövde,
 * göğüste iri ahşap tesbih, turuncu kuşak. Doku {@code araclar/model/kor_kesis.py} (128x64), skin {@code araclar/skin/kor_kesis.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: göz bağı halkası + ense düğümü + iki parçalı iki kuyruk (yürürken arkaya savrulur, nefesle
 *       dalgalanır); boyundan göğse U çizen yedi ahşap boncuk ve göğüs ortasında taş muska; düğümlü turuncu kuşak ve sol
 *       kalçadan sarkan kuşak ucu ({@code etek}: öne çıkan bacakla açılır); bilekten yumruğa bez sargı, baldırda bez dolak.</li>
 *   <li><b>Duruş</b> {@link #durus}: silah yok; iki yumruk göğüs önünde, öndeki el (sol) biraz daha ileride (dövüş duruşu).
 *       Yürürken kollar az sallanır; klipte yumuşakça vanilya tabanına geçer ({@link TasimaPozu#klipAgirligi}).</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #SAG_YUMRUK} / {@link #SOL_YUMRUK} / {@link #ON_TEKME}; Q {@link #AVUC_ITME}
 *       (açık avuçla ileri itiş, 0,25 sn'de; ikinci aşama aynı klip); W {@link #ATILMA} (öne eğik koşu, varışta el uzatma);
 *       E {@link #YERE_YUMRUK} (sıçrayıp iki yumrukla yere, 0,25 sn'de); R {@link #DONEN_TEKME} (gövde yana dönüp 0,25 sn'de
 *       yandan tekme); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(KorKesis.class)
public final class KorKesisModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), KorKesisModeli::herKare);
		m.insanPozu(KorKesisModeli::durus);
		m.duzVurus(SAG_YUMRUK).sirayla(SOL_YUMRUK, ON_TEKME).onizleme(0.15F, 0.3F, 0.55F);
		m.yuva(0, AVUC_ITME).onizleme(0.2F, 0.42F, 0.65F);
		m.yuva(1, ATILMA).onizleme(0.2F, 0.45F, 0.75F);
		m.yuva(2, YERE_YUMRUK).onizleme(0.18F, 0.36F, 0.6F);
		m.yuva(3, DONEN_TEKME).onizleme(0.18F, 0.36F, 0.6F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi kor_kesis.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -4.9F, -4.5F, 9, 2, 9), PartPose.ZERO);       // göz bağı halkası
		PartDefinition dugum = kafa.addOrReplaceChild("dugum", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -1, 0, 3, 2, 2),
				PartPose.offset(0, -3.9F, 4.3F));
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kuyruk = dugum.addOrReplaceChild(sol ? "kuyruk_sol" : "kuyruk_sag",
					CubeListBuilder.create().texOffs(46, 0).mirror(sol).addBox(-1, 0, -0.5F, 2, 7, 1),
					PartPose.offsetAndRotation(sol ? 0.9F : -0.9F, 0.6F, 1.6F, KUYRUK_EGIM, 0, sol ? -0.14F : 0.14F));
			kuyruk.addOrReplaceChild("uc", CubeListBuilder.create().texOffs(52, 0).mirror(sol).addBox(-1, 0, -0.5F, 2, 5, 1),
					PartPose.offsetAndRotation(0, 6.6F, 0, UC_EGIM, 0, 0));
		}
		// Gövde: tesbih (boyundan göğse U), muska, kuşak + düğüm, sol kalçadan sarkan kuşak ucu
		CubeListBuilder g = CubeListBuilder.create();
		for (float[] b : BONCUKLAR) g.texOffs(58, 0).addBox(b[0] - 1, b[1] - 1, -3.1F, 2, 2, 2);
		g.texOffs(66, 0).addBox(-1.5F, 5.4F, -3.3F, 3, 3, 1);                              // taş muska
		g.texOffs(0, 12).addBox(-4.5F, 7.5F, -2.5F, 9, 3, 5);                              // kuşak
		g.texOffs(28, 12).addBox(1.2F, 7.2F, -3.3F, 3, 3, 2);                              // kuşak düğümü (sol önde)
		PartDefinition govde = kok.addOrReplaceChild("govde", g, PartPose.ZERO);
		govde.addOrReplaceChild("etek", CubeListBuilder.create().texOffs(38, 12).addBox(-1.5F, 0, -0.5F, 3, 7, 1),
				PartPose.offset(2.6F, 10, -2.9F));
		for (boolean sol : new boolean[] {false, true}) {
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", ayna(CubeListBuilder.create(), sol, 0, 22, -3.5F, 6, -2.5F, 5, 4, 5), PartPose.ZERO);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", ayna(CubeListBuilder.create(), sol, 20, 22, -2.5F, 6, -2.5F, 5, 5, 5), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Tesbih boncuklarının gövdeye göre merkezleri (x, y): omuzdan göğse U. */
	private static final float[][] BONCUKLAR = {{-3.2F, 0.4F}, {3.2F, 0.4F}, {-2.6F, 2.3F}, {2.6F, 2.3F}, {-1.6F, 4.0F}, {1.6F, 4.0F}, {0, 4.6F}};
	private static final float KUYRUK_EGIM = 0.42F, UC_EGIM = 0.18F;

	/** Standart parçalar (kuşak ucu) + göz bağı kuyrukları: yürürken arkaya savrulur, nefesle ve yürüyüşle dalgalanır. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		ModelPart kafa = kok.getChild("kafa"), dugum = kafa.getChild("dugum");
		for (int i = 0; i < 2; i++) {
			ModelPart kuyruk = dugum.getChild(i == 0 ? "kuyruk_sag" : "kuyruk_sol");
			float faz = i * 1.3F;
			// kafa öne eğilince kuyruk sarkık kalsın (kafanın xRot'unun bir kısmını geri al)
			kuyruk.xRot = KUYRUK_EGIM + 0.55F * yuru + Mth.sin(adim * 2 + faz) * 0.12F * yuru + Mth.sin(s.ageInTicks * 0.09F + faz) * 0.06F
					- kafa.xRot * 0.7F;
			kuyruk.zRot = kuyruk.getInitialPose().zRot() + Mth.sin(s.ageInTicks * 0.07F + faz) * 0.05F;
			ModelPart uc = kuyruk.getChild("uc");
			uc.xRot = UC_EGIM + 0.3F * yuru + Mth.sin(adim * 2 + faz - 0.9F) * 0.2F * yuru + Mth.sin(s.ageInTicks * 0.12F + faz) * 0.08F;
		}
	}

	private static final float D = Mth.DEG_TO_RAD;

	/**
	 * Dövüş duruşu (silahsız): iki yumruk göğüs önünde, öndeki el (öbür el) daha ileride ve yüksekte; nefesle iner kalkar,
	 * yürürken kollar az sallanır. Elde gerçek eşya varsa (maç dışı), binerken / yüzerken vanilya pozu kalır.
	 */
	public static void durus(PlayerModel m, ModelPart silah, AvatarRenderState s) {
		if (s.isSpectator || s.isVisuallySwimming || s.isFallFlying || s.isPassenger || s.isUsingItem || s.bedOrientation != null) return;
		if (!s.rightHandItemStack.isEmpty() || !s.leftHandItemStack.isEmpty()) return;
		boolean sag = s.mainArm == HumanoidArm.RIGHT;
		ModelPart ana = sag ? m.rightArm : m.leftArm, on = sag ? m.leftArm : m.rightArm;
		float ayna = sag ? 1 : -1;
		float w = 1 - TasimaPozu.klipAgirligi((SampiyonRenderState) s);
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float nefes = Mth.sin(s.ageInTicks * 0.08F);
		float comel = s.isCrouching ? 0.4F : 0;
		float sal = Mth.cos(adim) * 9 * yuru;
		// arka el (ana el): yumruk çenenin sağ önünde, dirsek aşağıda
		ana.xRot = Mth.lerp(w, ana.xRot, (-62 + nefes * 1.5F + sal) * D + comel);
		ana.yRot = Mth.lerp(w, ana.yRot, ayna * -12 * D);
		ana.zRot = Mth.lerp(w, ana.zRot, ayna * 4 * D);
		// öndeki el: daha ileride, göz hizasına yakın
		on.xRot = Mth.lerp(w, on.xRot, (-76 + nefes * 1.2F - sal) * D + comel);
		on.yRot = Mth.lerp(w, on.yRot, ayna * 8 * D);
		on.zRot = Mth.lerp(w, on.zRot, ayna * -2 * D);
	}

	// --- Kendi klipleri (süreler kor_kesis.json → mcKlipSuresi; düz vuruşta saldırı aralığından) ------------------------

	/** Sağ düz yumruk (düz vuruş): sağ omuz geri, 0,3'te kol ileri fırlar, gövde yumruğa döner; sol el siperde. */
	public static final Klip SAG_YUMRUK = Klip.ozel("sag_yumruk", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -40, -10, 10), kd(0.3F, -92, -4, 0), k(0.5F, -88, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, 2), pd(0.3F, 0, 0, -3), p(0.5F, 0, 0, -2.5F), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -72, 22, 0), k(0.3F, -60, 30, 0), k(0.6F, -62, 28, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, -16, 0), kd(0.32F, 4, 20, 0), k(0.55F, 3, 14, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, 10, 0, 0), k(0.55F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, -14, 0, 0), k(0.55F, -12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Sol düz yumruk (düz vuruş): aynası; sol omuz ileri, sağ el siperde. */
	public static final Klip SOL_YUMRUK = Klip.ozel("sol_yumruk", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -40, 10, -10), kd(0.3F, -94, 4, 0), k(0.5F, -90, 4, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, 2), pd(0.3F, 0, 0, -3), p(0.5F, 0, 0, -2.5F), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -70, -24, 0), k(0.3F, -58, -30, 0), k(0.6F, -60, -28, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, 16, 0), kd(0.32F, 4, -20, 0), k(0.55F, 3, -14, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 10, 0, 0), k(0.55F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -14, 0, 0), k(0.55F, -12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Ön tekme (düz vuruş): diz toplanır, 0,3'te sağ ayak öne-yukarı fırlar, gövde geriye yaslanır; eller siperde. */
	public static final Klip ON_TEKME = Klip.ozel("on_tekme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -45, 0, 0), kd(0.3F, -88, 0, 0), k(0.48F, -82, 0, 0), k(0.7F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 6, 0, 0), k(0.7F, 2, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -4, 0, 0), kd(0.3F, -14, 6, 0), k(0.5F, -12, 4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -62, -26, 0), k(0.3F, -40, -20, 16), k(0.6F, -50, -22, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -74, 22, 0), k(0.3F, -82, 18, 0), k(0.6F, -74, 20, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, 10, 0, 0), k(0.6F, 6, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Avuç itme (Q, 0,6 sn): sağ el kalçaya çekilir, 0,42'de (0,25 sn = gecikme) açık avuçla ileri itilir, sol ayak öne. */
	public static final Klip AVUC_ITME = Klip.ozel("avuc_itme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.28F, 20, 10, 12), kd(0.42F, -96, -2, 0), k(0.7F, -92, -2, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.28F, 0, 0, 2.5F), pd(0.42F, 0, 0, -3.5F), p(0.7F, 0, 0, -3), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.28F, -82, 30, 0), kd(0.42F, -20, 10, -16), k(0.7F, -16, 8, -14), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.28F, -2, -24, 0), kd(0.44F, 10, 14, 0), k(0.7F, 8, 10, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.28F, 0, -0.8F, 0), p(0.44F, 0, -1.4F, 0), p(0.7F, 0, -1.2F, 0), p(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.44F, -30, 0, 0), k(0.7F, -28, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.44F, 22, 0, 0), k(0.7F, 20, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Atılma (W, 0,6 sn): gövde öne eğik, kollar geride (rüzgâra karşı koşu); varışta (0,6) sol el ileri uzanır, sağ el göğüste. */
	public static final Klip ATILMA = Klip.ozel("atilma", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 26, 0, 0), k(0.5F, 28, 0, 0), k(0.65F, 4, 0, 0), k(0.85F, 2, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 52, 0, 10), k(0.5F, 56, 0, 12), k(0.65F, -70, -30, 0), k(0.85F, -66, -28, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, 52, 0, -10), k(0.5F, 56, 0, -12), kd(0.65F, -96, 6, 0), k(0.85F, -92, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -40, 0, 0), k(0.3F, 30, 0, 0), k(0.45F, -40, 0, 0), k(0.65F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, 34, 0, 0), k(0.3F, -40, 0, 0), k(0.45F, 34, 0, 0), k(0.65F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -22, 0, 0), k(0.5F, -24, 0, 0), k(0.65F, 0, 0, 0)))
			.build());

	/** Yere yumruk (E, 0,7 sn): sıçrayıp iki yumruğu başın üstüne kaldırır, 0,36'da (0,25 sn = gecikme) çöküp yere indirir. */
	public static final Klip YERE_YUMRUK = Klip.ozel("yere_yumruk", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.08F, 0, -1, 0), p(0.22F, 0, 3, 0), pd(0.36F, 0, -4, 0), p(0.65F, 0, -3.5F, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.22F, -8, 0, 0), kd(0.36F, 30, 0, 0), k(0.65F, 26, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.22F, -172, -10, 0), kd(0.36F, -46, -8, 0), k(0.65F, -44, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.22F, -172, 10, 0), kd(0.36F, -46, 8, 0), k(0.65F, -44, 8, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.22F, -20, 0, 8), k(0.36F, -60, 0, 10), k(0.65F, -58, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.22F, -20, 0, -8), k(0.36F, 40, 0, -10), k(0.65F, 38, 0, -10), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.22F, -20, 0, 0), k(0.36F, -26, 0, 0), k(0.65F, -24, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Dönen tekme (R, 0,7 sn): sağ omuz geri burulur, dizler kırık (0-0,2); 0,36'da (0,25 sn = gecikme) gövde sağ yanını öne
	 * çevirir ve sağ bacak yana-öne fırlar (ayak tabanı hedefe), kollar dengede yana; toparlanma.
	 */
	public static final Klip DONEN_TEKME = Klip.ozel("donen_tekme", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 0, -34, 0), kd(0.36F, -6, 88, 0), k(0.55F, -6, 84, 0), k(0.8F, 0, 20, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -1.2F, 0), p(0.36F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, -30, 0, 0), kd(0.36F, 0, 0, 86), k(0.55F, 0, 0, 82), k(0.8F, 0, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, 20, 0, 0), k(0.36F, 0, 0, -8), k(0.6F, 0, 0, -6), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -60, -26, 0), k(0.36F, -20, 0, -40), k(0.6F, -24, 0, -36), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -76, 22, 0), k(0.36F, -30, 0, -70), k(0.6F, -30, 0, -66), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 0, 30, 0), k(0.36F, 0, -60, 0), k(0.6F, 0, -56, 0), k(0.85F, 0, -10, 0), k(1, 0, 0, 0)))
			.build());
}

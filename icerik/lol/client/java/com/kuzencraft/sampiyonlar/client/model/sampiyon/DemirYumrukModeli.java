package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.dizlik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.DemirYumruk;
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
 * Demir Yumruk (Parti 22): insan + iki iri çelik eldiven (silah eşyası değil, kol parçası: iki el de dolu). Doku
 * {@code araclar/model/demir_yumruk.py} (128x64), skin {@code araclar/skin/demir_yumruk.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: önkolu dirsekten yumruğa saran köşeli çelik eldiven (dış yüzde pembe enerji çekirdeği), altta
 *       parmak boğumu plakası, kolun arkasında piston borusu; sağ omuzda çelik plaka (lamlı omuzluk); başta pembe saç kabuğu
 *       ve yana taranmış kakül; deri kemer + toka; dizlik.</li>
 *   <li><b>Duruş</b> {@link #durus}: boksör duruşu; iki iri yumruk çene önünde, öndeki (öbür) el daha ileride. Yürürken kollar
 *       az sallanır; klipte yumuşakça vanilya tabanına geçer ({@link TasimaPozu#klipAgirligi}).</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #SAG_KROSE} / {@link #SOL_KROSE}; Q yüklerken {@link #KURMA} (çömelip sağ
 *       yumruğu geri çeker, tutma boyunca bekler), bırakınca {@link #HAMLE} (öne atılıp yumruk); E {@link #SARJ_YUMRUK}
 *       (yumrukları göğüs önünde çarpıştırır), güçlü vuruşta {@link #PATLATAN_YUMRUK}; R {@link #HUCUM} (öne eğik koşu,
 *       kollar geride), tutuşta {@link #YUKARI_KROSE}; geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(DemirYumruk.class)
public final class DemirYumrukModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(DemirYumrukModeli::durus);
		m.duzVurus(SAG_KROSE).sirayla(SOL_KROSE).onizleme(0.15F, 0.3F, 0.55F);
		m.yuva(0, KURMA).onizleme(0.05F, 0.3F, 0.9F);
		m.yuva(2, SARJ_YUMRUK).onizleme(0.2F, 0.4F, 0.7F);
		m.yuva(3, HUCUM).onizleme(0.15F, 0.5F, 0.85F);
		m.ozel(DemirYumruk.ANIM_HAMLE, HAMLE).onizleme(0.15F, 0.3F, 0.6F);
		m.ozel(DemirYumruk.ANIM_PATLATAN, PATLATAN_YUMRUK).onizleme(0.2F, 0.33F, 0.6F);
		m.ozel(DemirYumruk.ANIM_YUKARI, YUKARI_KROSE).onizleme(0.2F, 0.35F, 0.6F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi demir_yumruk.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Saç kabuğu (başın üstünde hacim) + yana taranmış kakül (sol alın: model +x)
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 26).addBox(-4.5F, -8.6F, -4.5F, 9, 2, 9)
				.texOffs(40, 28).addBox(-0.5F, -7.2F, -4.8F, 5, 2, 1), PartPose.ZERO);
		kafa.addOrReplaceChild("percem", CubeListBuilder.create().texOffs(56, 28).addBox(-1.5F, 0, -0.5F, 3, 3, 1),
				PartPose.offsetAndRotation(3.4F, -6.4F, -4.6F, 0, 0, -0.25F));
		kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 40, true), PartPose.ZERO);
		for (boolean sol : new boolean[] {false, true}) {
			CubeListBuilder b = CubeListBuilder.create();
			ayna(b, sol, 0, 0, -4.5F, 4.5F, -3.5F, 7, 8, 7);      // eldiven gövdesi (önkol → yumruk)
			ayna(b, sol, 0, 16, -4.0F, 12.5F, -3.0F, 6, 2, 6);    // parmak boğumu plakası
			ayna(b, sol, 28, 0, -2.5F, 1.5F, 3.5F, 3, 6, 2);      // arkadaki piston borusu
			ayna(b, sol, 28, 16, -5.0F, 7.0F, -1.5F, 1, 3, 3);    // dış yüzde enerji çekirdeği
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", b, PartPose.ZERO);
			if (!sol) omuzluk(kol, false, 40, 0, 1, false);       // yalnız sağ omuzda plaka
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", dizlik(CubeListBuilder.create(), sol, 80, 34), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	private static final float D = Mth.DEG_TO_RAD;

	/**
	 * Boksör duruşu: iki iri yumruk çene önünde, öndeki el (öbür el) biraz ileride; nefesle iner kalkar, yürürken kollar az
	 * sallanır. Elde gerçek eşya varsa (maç dışı), binerken / yüzerken vanilya pozu kalır.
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
		float sal = Mth.cos(adim) * 8 * yuru;
		// arka el (ana el): yumruk çenenin sağ önünde; iri eldiven yüzü kapatmasın diye dirsek dışa açık
		ana.xRot = Mth.lerp(w, ana.xRot, (-55 + nefes * 1.5F + sal) * D + comel);
		ana.yRot = Mth.lerp(w, ana.yRot, ayna * -8 * D);
		ana.zRot = Mth.lerp(w, ana.zRot, ayna * 10 * D);
		// öndeki el: daha ileride
		on.xRot = Mth.lerp(w, on.xRot, (-70 + nefes * 1.2F - sal) * D + comel);
		on.yRot = Mth.lerp(w, on.yRot, ayna * 6 * D);
		on.zRot = Mth.lerp(w, on.zRot, ayna * -8 * D);
	}

	// --- Kendi klipleri (süreler demir_yumruk.json → mcKlipSuresi; düz vuruşta saldırı aralığından) ----------------------

	/** Sağ kroşe (düz vuruş): sağ omuz geri, 0,3'te yumruk yandan içe savrulur, gövde döner; sol el siperde. */
	public static final Klip SAG_KROSE = Klip.ozel("sag_krose", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -50, 20, 30), kd(0.3F, -88, -30, 4), k(0.5F, -84, -26, 4), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -68, 20, 0), k(0.3F, -58, 26, 0), k(0.6F, -60, 24, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, -18, 0), kd(0.32F, 4, 24, 0), k(0.55F, 3, 16, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, 10, 0, 0), k(0.55F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, -14, 0, 0), k(0.55F, -12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Sol kroşe (düz vuruş): aynası. */
	public static final Klip SOL_KROSE = Klip.ozel("sol_krose", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -50, -20, -30), kd(0.3F, -88, 30, -4), k(0.5F, -84, 26, -4), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -66, -20, 0), k(0.3F, -56, -26, 0), k(0.6F, -58, -24, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, 18, 0), kd(0.32F, 4, -24, 0), k(0.55F, 3, -16, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 10, 0, 0), k(0.55F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -14, 0, 0), k(0.55F, -12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kurma (Q yüklenirken; süre = tutma süresi, sunucu bırakınca kesip {@link #HAMLE}'ye geçer): ilk %8'de çömelir, sağ
	 * yumruk kalçanın arkasına çekilir, sol el önde siper; sonuna kadar bekler (eldiven titrer), son %5'te toparlanır.
	 */
	public static final Klip KURMA = Klip.ozel("kurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.08F, 40, 10, 18), k(0.3F, 42, 10, 20), k(0.5F, 40, 10, 18), k(0.7F, 42, 10, 20),
					k(0.95F, 40, 10, 18), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.08F, -80, 20, 0), k(0.95F, -80, 20, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.08F, 14, -28, 0), k(0.95F, 14, -28, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.08F, 0, -1.5F, 0), p(0.95F, 0, -1.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.08F, 24, 0, 6), k(0.95F, 24, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.08F, -34, 0, -4), k(0.95F, -34, 0, -4), k(1, 0, 0, 0)))
			.build());

	/** Hamle (Q atılması): gövde öne yatar, 0,3'te sağ yumruk dümdüz ileri, sol kol geride; ayaklar açık. */
	public static final Klip HAMLE = Klip.ozel("hamle", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 22, -10, 0), kd(0.3F, 28, 12, 0), k(0.7F, 24, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, 30, 0, 14), kd(0.3F, -100, -4, 0), k(0.7F, -96, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), pd(0.3F, 0, 0, -3), p(0.7F, 0, 0, -2.5F), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, 40, 0, -16), k(0.7F, 36, 0, -14), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, 36, 0, 0), k(0.7F, 32, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, -44, 0, 0), k(0.7F, -40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -20, 0, 0), k(0.7F, -18, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Şarj yumruğu (E): iki yumruk açılıp 0,4'te göğüs önünde çarpışır, gövde hafif geri. */
	public static final Klip SARJ_YUMRUK = Klip.ozel("sarj_yumruk", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -60, 0, 40), kd(0.4F, -84, -34, 0), k(0.7F, -82, -30, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -60, 0, -40), kd(0.4F, -84, 34, 0), k(0.7F, -82, 30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -6, 0, 0), k(0.4F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.4F, 10, 0, 0), k(0.7F, 8, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Patlatan yumruk (E güçlü vuruş): sağ omuz çok geri, 0,33'te tam boy düz yumruk, gövde öne döner, arka ayak itilir. */
	public static final Klip PATLATAN_YUMRUK = Klip.ozel("patlatan_yumruk", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, 30, 30, 24), kd(0.33F, -96, -6, 0), k(0.6F, -92, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.18F, 0, 0, 2), pd(0.33F, 0, 0, -3.5F), p(0.6F, 0, 0, -3), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -80, 20, 0), k(0.33F, -30, 10, -20), k(0.6F, -34, 10, -18), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, -4, -30, 0), kd(0.35F, 10, 22, 0), k(0.6F, 8, 16, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.33F, 24, 0, 0), k(0.6F, 20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.33F, -26, 0, 0), k(0.6F, -22, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Hücum (R atılması): gövde öne eğik, iki eldiven arkada (roket gibi), koşu adımları; sonda yumruklar öne. */
	public static final Klip HUCUM = Klip.ozel("hucum", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 30, 0, 0), k(0.8F, 32, 0, 0), k(0.9F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 60, 0, 12), k(0.8F, 64, 0, 14), k(0.9F, -70, -20, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, 60, 0, -12), k(0.8F, 64, 0, -14), k(0.9F, -70, 20, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -40, 0, 0), k(0.35F, 34, 0, 0), k(0.55F, -40, 0, 0), k(0.75F, 34, 0, 0),
					k(0.9F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, 34, 0, 0), k(0.35F, -40, 0, 0), k(0.55F, 34, 0, 0), k(0.75F, -40, 0, 0),
					k(0.9F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -26, 0, 0), k(0.8F, -28, 0, 0), k(0.9F, -6, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Yukarı kroşe (R tutuşu): dizler kırılır, sağ yumruk kalça altından 0,35'te göğe fırlar, gövde geri yaslanır. */
	public static final Klip YUKARI_KROSE = Klip.ozel("yukari_krose", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 24, 0, 14), kd(0.35F, -168, -8, 0), k(0.65F, -164, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -74, 22, 0), k(0.35F, -40, 10, -20), k(0.65F, -44, 10, -18), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 12, -14, 0), kd(0.37F, -12, 10, 0), k(0.65F, -10, 8, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -1.6F, 0), pd(0.35F, 0, 1.2F, 0), p(0.65F, 0, 0.8F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, 26, 0, 0), k(0.35F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, -30, 0, 0), k(0.35F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.35F, -24, 0, 0), k(0.65F, -20, 0, 0), k(1, 0, 0, 0)))
			.build());
}

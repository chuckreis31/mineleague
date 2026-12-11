package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.RingPatronu;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKaydi;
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
 * Ring Patronu: yarı-canavar yumruk dövüşçüsü; arkaya taranmış kızıl saç ve öne kalkık perçem, iki yanda sivri kulak, omuzlara
 * taşan kürk yaka, altın tokalı geniş kemer, önkollarda sargı, çizmede bağ; iki elde altın muşta. Doku
 * {@code araclar/model/ring_patronu.py} (128x64), skin {@code araclar/skin/ring_patronu.py}.
 * <ul>
 *   <li><b>Duruş</b> {@link #durus}: boksör duruşu; iki yumruk çene önünde, öndeki (sol) el biraz ileride; yürürken kollar az
 *       sallanır, omuzlar adımla yaylanır. Klipte yumuşakça vanilya tabanına geçer.</li>
 *   <li><b>Klipler</b>: düz vuruş {@link #SOL_KROSE} (sol yumruk), sağ yumruk {@link #SAG_KROSE} ({@code ozel(ANIM_SAG)}, sunucu
 *       sırayı bilir); Q {@link #YUMRUK_SIKMA} (yumruğu avuca vurup eklem çıtlatma); W {@link #BALYOZ} (sağ kol omzun arkasına
 *       kurulur, %70'te tüm gövdeyle ileri); E {@link #KAFA_KAFAYA} (kollar iki yana açılıp %40'ta önde çarpışır); R
 *       {@link #KAVRAYIP_CARPMA} (iki kol önde kavrar, sıçrayıp başın üstüne kaldırır, sonda yere çarpar); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(RingPatronu.class)
public final class RingPatronuModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(RingPatronuModeli::durus);
		m.silah("ring_patronu");
		m.yanSilah("ring_patronu_sol");
		m.duzVurus(SOL_KROSE).onizleme(0.15F, 0.3F, 0.55F);
		m.ozel(RingPatronu.ANIM_SAG, SAG_KROSE).onizleme(0.15F, 0.3F, 0.55F);
		m.yuva(0, YUMRUK_SIKMA).onizleme(0.2F, 0.45F, 0.7F);
		m.yuva(1, BALYOZ).onizleme(0.35F, 0.7F, 0.85F);
		m.yuva(2, KAFA_KAFAYA).onizleme(0.2F, 0.4F, 0.65F);
		m.yuva(3, KAVRAYIP_CARPMA).onizleme(0.3F, 0.6F, 0.88F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi ring_patronu.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		CubeListBuilder kafaKutu = CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.7F, -4.6F, 9, 2, 9)          // saç kabuğu (arkaya taranmış)
				.texOffs(36, 0).addBox(-3, -9.6F, -5.1F, 6, 2, 3)            // öne kalkık perçem
				.texOffs(56, 0).addBox(-4.5F, -7, 3.6F, 9, 5, 1);            // ense saçı
		ayna(kafaKutu, false, 78, 0, -5.4F, -6.5F, -0.5F, 1, 3, 2);         // sivri kulaklar
		ayna(kafaKutu, true, 78, 0, -5.4F, -6.5F, -0.5F, 1, 3, 2);
		kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		kok.addOrReplaceChild("govde", CubeListBuilder.create()
				.texOffs(0, 12).addBox(-5, -1, -3, 10, 3, 6)                 // kürk yaka
				.texOffs(0, 22).addBox(-4.5F, 9, -2.5F, 9, 2, 5)             // kemer
				.texOffs(32, 12).addBox(-1.5F, 8.5F, -3.1F, 3, 3, 1),        // altın toka
				PartPose.ZERO);
		for (boolean sol : new boolean[] {false, true}) {
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", ayna(CubeListBuilder.create(), sol, 30, 22, -3.5F, 5, -2.5F, 5, 5, 5), PartPose.ZERO);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", ayna(CubeListBuilder.create(), sol, 52, 22, -2.5F, 8.5F, -2.5F, 5, 2, 5), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	private static final float D = Mth.DEG_TO_RAD;

	/**
	 * Boksör duruşu: iki yumruk (muşta) çene önünde, öndeki el (öbür el) daha ileride; nefesle iner kalkar, yürürken kollar az
	 * sallanır. Elde gerçek eşya varsa (maç dışı), binerken / yüzerken vanilya pozu kalır.
	 */
	public static void durus(PlayerModel m, ModelPart silah, AvatarRenderState s) {
		if (s.isSpectator || s.isVisuallySwimming || s.isFallFlying || s.isPassenger || s.isUsingItem || s.bedOrientation != null) return;
		ModelKaydi kayit = ((SampiyonRenderState) s).sampiyonlar$model();
		boolean sag = s.mainArm == HumanoidArm.RIGHT;
		if (kayit == null) return;
		var anaEl = sag ? s.rightHandItemStack : s.leftHandItemStack;
		var yanEl = sag ? s.leftHandItemStack : s.rightHandItemStack;
		if ((!anaEl.isEmpty() && anaEl != kayit.silah(true)) || (!yanEl.isEmpty() && yanEl != kayit.silah(false))) return;
		ModelPart ana = sag ? m.rightArm : m.leftArm, on = sag ? m.leftArm : m.rightArm;
		float ayna = sag ? 1 : -1;
		float w = 1 - TasimaPozu.klipAgirligi((SampiyonRenderState) s);
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float nefes = Mth.sin(s.ageInTicks * 0.08F);
		float comel = s.isCrouching ? 0.4F : 0;
		float sal = Mth.cos(adim) * 8 * yuru;
		ana.xRot = Mth.lerp(w, ana.xRot, (-58 + nefes * 1.5F + sal) * D + comel);
		ana.yRot = Mth.lerp(w, ana.yRot, ayna * -14 * D);
		ana.zRot = Mth.lerp(w, ana.zRot, ayna * 6 * D);
		on.xRot = Mth.lerp(w, on.xRot, (-72 + nefes * 1.2F - sal) * D + comel);
		on.yRot = Mth.lerp(w, on.yRot, ayna * 10 * D);
		on.zRot = Mth.lerp(w, on.zRot, ayna * -4 * D);
	}

	// --- Kendi klipleri (süreler ring_patronu.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -------------------

	/** Sol kroşe (düz vuruş): sol omuz geri, 0,3'te sol yumruk yandan içeri savrulur, gövde döner; sağ el siperde. */
	public static final Klip SOL_KROSE = Klip.ozel("sol_krose", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -50, 30, -30), kd(0.3F, -90, -20, -6), k(0.5F, -86, -18, -4), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, 1.5F), pd(0.3F, 0, 0, -2.5F), p(0.5F, 0, 0, -2), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -66, -22, 0), k(0.3F, -60, -28, 0), k(0.6F, -62, -26, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, 18, 0), kd(0.32F, 4, -22, 0), k(0.55F, 3, -16, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, -12, 0, 0), k(0.55F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, 10, 0, 0), k(0.55F, 8, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Sağ kroşe (sağ yumruk): daha ağır; sağ omuz derin kurulur, 0,3'te sağ yumruk yandan içeri, gövde tam döner. */
	public static final Klip SAG_KROSE = Klip.ozel("sag_krose", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -46, -36, 36), kd(0.3F, -92, 24, 6), k(0.5F, -88, 20, 4), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, 2), pd(0.3F, 0, 0, -3), p(0.5F, 0, 0, -2.5F), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -70, 24, 0), k(0.3F, -58, 30, 0), k(0.6F, -60, 28, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, -24, 0), kd(0.32F, 6, 28, 0), k(0.55F, 4, 20, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -14, 0, 0), k(0.55F, -12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 12, 0, 0), k(0.55F, 10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Yumruk sıkma (Q): sağ yumruk sol avuca iki kez vurur (0,2 / 0,45), omuzlar kabarır, kafa öne eğilir. */
	public static final Klip YUMRUK_SIKMA = Klip.ozel("yumruk_sikma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, -70, -10, 10), kd(0.2F, -64, 28, 0), k(0.32F, -72, -6, 10), kd(0.45F, -64, 28, 0), k(0.75F, -62, 24, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -64, -26, 0), k(0.45F, -64, -26, 0), k(0.75F, -60, -22, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 6, 0, 0), k(0.45F, 8, 0, 0), k(0.75F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 14, 0, 0), k(0.45F, 16, 0, 0), k(0.75F, 8, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Balyoz (W, 1,07 sn = 0,75 sn hazırlık + toparlanma): sağ kol omzun arkasına kurulur, gövde geri burulur, sol el önde
	 * nişan; 0,7'de tüm gövdeyle ileri dev yumruk, sol ayak öne; toparlanma.
	 */
	public static final Klip BALYOZ = Klip.ozel("balyoz", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -20, -10, 40), k(0.6F, 30, -20, 50), kd(0.7F, -96, -4, 0), k(0.85F, -92, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.6F, 0, 0, 2.5F), pd(0.7F, 0, 0, -4), p(0.85F, 0, 0, -3.5F), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -84, 10, 0), k(0.6F, -88, 14, 0), kd(0.7F, -20, 10, -20), k(0.85F, -18, 8, -18), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -4, -20, 0), k(0.6F, -6, -36, 0), kd(0.72F, 12, 22, 0), k(0.85F, 10, 18, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.6F, 0, -0.6F, 0), p(0.72F, 0, -1.4F, 0), p(0.85F, 0, -1.2F, 0), p(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.6F, 8, 0, 0), k(0.72F, -32, 0, 0), k(0.85F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.6F, -6, 0, 0), k(0.72F, 24, 0, 0), k(0.85F, 22, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Kafa kafaya (E, 0,62 sn): iki kol yanlara açılıp ileri uzanır (0-0,25), %40'ta (0,25 sn) önde çarpışır. */
	public static final Klip KAFA_KAFAYA = Klip.ozel("kafa_kafaya", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -80, 0, 70), kd(0.4F, -84, 30, 0), k(0.65F, -80, 26, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -80, 0, -70), kd(0.4F, -84, -30, 0), k(0.65F, -80, -26, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, -6, 0, 0), kd(0.4F, 10, 0, 0), k(0.65F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.25F, 0, 0, 10), k(0.65F, 0, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.25F, 0, 0, -10), k(0.65F, 0, 0, -10), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kavrayıp çarpma (R, taşıma süresi): iki kol önde kavrar (0-0,15), gövde sıçrayıp kollar başın üstüne kalkar (0,3-0,6),
	 * 0,88'de kollar ve gövde öne-aşağı yere çarpar, dizler kırık.
	 */
	public static final Klip KAVRAYIP_CARPMA = Klip.ozel("kavrayip_carpma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -90, 20, 0), k(0.6F, -170, 10, 0), kd(0.88F, -40, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -90, -20, 0), k(0.6F, -170, -10, 0), kd(0.88F, -40, -10, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, -1, 0), p(0.45F, 0, 6, 0), p(0.7F, 0, 4, 0), pd(0.88F, 0, -3, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.6F, -12, 0, 0), kd(0.88F, 24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.45F, 20, 0, 0), k(0.88F, -50, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.45F, -30, 0, 0), k(0.88F, 30, 0, -6), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.6F, -20, 0, 0), k(0.88F, -16, 0, 0), k(1, 0, 0, 0)))
			.build());
}

package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.DikenBahcivan;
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
 * Diken Bahçıvan: bordo saçlı bahçıvan büyücü; saçından zeytin yeşili dikenler ve bir pembe çiçek çıkar, omuzlarında ve
 * yakasında yaprak, belinde sarmaşık kemer, önde ve arkada yaprak etek; elde ucunda pembe çiçek açmış dikenli sarmaşık asa.
 * Doku ve asa {@code araclar/model/diken_bahcivan.py} (128x64 ek parça, 64x64 asa; aynı betik bitki birimlerinin dokularını
 * da yazar), skin {@code araclar/skin/diken_bahcivan.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: saç kabuğu + yüzü çerçeveleyen perçemler + yana taranmış kâkül + arkada iki boğumlu uzun saç
 *       ({@code sac} → {@code sac_uc}: yürürken savrulur); saçtan çıkan dört iki parçalı diken, solda pembe çiçek
 *       ({@code cicek}: nefesle hafif sallanır); yaprak yaka; sarmaşık kemer + tomurcuk toka; önde {@code etek}, arkada
 *       {@code etek_arka}; omuzlarda yaprak ({@code omuzluk}: kolun dönüşünün yarısını geri alır).</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#ASA}: uzun asa yanda dik, yürüme sopası gibi.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #ASA_DOGRULTMA} (çiçeği hedefe uzatır) / {@link #AVUC_ITME} (boş avucu öne
 *       iter); Q {@link #ASA_YERE_SAPLAMA} (asayı kaldırıp önündeki yere saplar); W {@link #TOHUM_SERPME} (sol elle alttan
 *       tohum atar); E {@link #ALCAK_SUPURME} (çömelip asayı yerden öne süpürür); R {@link Klipler#YERE_VURMA} (iki kolu
 *       kaldırıp yere indirir); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(DikenBahcivan.class)
public final class DikenBahcivanModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), DikenBahcivanModeli::herKare);
		m.insanPozu(TasimaPozu.ASA);
		m.silah("diken_bahcivan");
		m.duzVurus(ASA_DOGRULTMA).sirayla(AVUC_ITME);
		m.yuva(0, ASA_YERE_SAPLAMA).onizleme(0.22F, 0.38F, 0.7F);
		m.yuva(1, TOHUM_SERPME).onizleme(0.2F, 0.42F, 0.65F);
		m.yuva(2, ALCAK_SUPURME).onizleme(0.2F, 0.36F, 0.6F);
		m.yuva(3, Klipler.YERE_VURMA).onizleme(0.25F, 0.42F, 0.7F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi diken_bahcivan.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Saç kabuğu, perçemler, yana taranmış kâkül (alnın önünde)
		CubeListBuilder kafaKutu = CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 1, 9)
				.texOffs(52, 0).addBox(-4.5F, -8.3F, -5.0F, 9, 2, 1);
		ayna(kafaKutu, false, 36, 0, -5, -7.6F, -4.6F, 1, 8, 3);
		ayna(kafaKutu, true, 44, 0, -5, -7.6F, -4.6F, 1, 8, 3);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		// Saçın içinden çıkan dikenler: kök 1x2x1, uç 1x2x1 (incelen); dışa ve arkaya yatık
		float[][] dikenler = {{-3.2F, -8.2F, 1.0F, -0.35F, -0.55F}, {3.1F, -8.2F, 2.2F, -0.5F, 0.6F},
				{-1.2F, -8.3F, 3.3F, -0.95F, -0.2F}, {1.4F, -8.4F, -0.8F, -0.12F, 0.3F}};
		for (int i = 0; i < dikenler.length; i++) {
			float[] d = dikenler[i];
			PartDefinition diken = kafa.addOrReplaceChild("diken" + i, CubeListBuilder.create().texOffs(68, 4).addBox(-0.5F, -2, -0.5F, 1, 2, 1),
					PartPose.offsetAndRotation(d[0], d[1], d[2], d[3], 0, d[4]));
			diken.addOrReplaceChild("diken" + i + "_uc", CubeListBuilder.create().texOffs(72, 4)
					.addBox(-0.5F, -2, -0.5F, 1, 2, 1, new CubeDeformation(-0.18F, 0, -0.18F)), PartPose.offset(0, -1.8F, 0));
		}
		// Pembe çiçek (sol şakakta): artı biçimli taç yaprakları + öne çıkan sarı göbek
		kafa.addOrReplaceChild("cicek", CubeListBuilder.create()
				.texOffs(52, 4).addBox(-1.5F, -0.5F, -0.5F, 3, 1, 1)
				.texOffs(60, 4).addBox(-0.5F, -1.5F, -0.5F, 1, 3, 1, new CubeDeformation(0, 0, -0.05F))
				.texOffs(64, 4).addBox(-0.5F, -0.5F, -1.0F, 1, 1, 1, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(4.6F, -7.0F, -1.2F, 0, -0.55F, 0.2F));
		PartDefinition sac = kafa.addOrReplaceChild("sac", CubeListBuilder.create().texOffs(0, 10).addBox(-4.5F, 0, -1, 9, 10, 2),
				PartPose.offsetAndRotation(0, -8, 4.3F, SAC_EGIM, 0, 0));
		sac.addOrReplaceChild("sac_uc", CubeListBuilder.create().texOffs(24, 12).addBox(-4, 0, -0.5F, 8, 8, 1),
				PartPose.offsetAndRotation(0, 9.6F, 0.2F, SAC_UC_EGIM, 0, 0));
		// Gövde: yaprak yaka, sarmaşık kemer + tomurcuk toka, önde / arkada yaprak etek
		CubeListBuilder govdeKutu = kemer(CubeListBuilder.create(), 32, 24, true)
				.texOffs(0, 24).addBox(-5, -0.6F, -2.5F, 10, 2, 5);
		PartDefinition govde = kok.addOrReplaceChild("govde", govdeKutu, PartPose.ZERO);
		pestamal(govde, 0, 32, 8, 9);
		govde.addOrReplaceChild("etek_arka", CubeListBuilder.create().texOffs(20, 32).addBox(-4, 0, -0.5F, 8, 9, 1),
				PartPose.offsetAndRotation(0, 10, 2.7F, ETEK_ARKA_EGIM, 0, 0));
		// Omuzlarda yaprak: üstte yatık yaprak + dışa sarkan yaprak ({@code omuzluk}: kolun dönüşünün yarısını geri alır)
		for (boolean sol : new boolean[] {false, true}) {
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", CubeListBuilder.create(), PartPose.ZERO); // boş: arka etek bacak açısını okur
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", CubeListBuilder.create(), PartPose.ZERO);
			CubeListBuilder yaprak = ayna(CubeListBuilder.create(), sol, 40, 32, -3.5F, -2.6F, -2.5F, 5, 1, 5);
			ayna(yaprak, sol, 60, 32, -4.0F, -2.2F, -2.0F, 1, 4, 4);
			kol.addOrReplaceChild("omuzluk", yaprak, PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	private static final float SAC_EGIM = 0.12F, SAC_UC_EGIM = 0.1F, ETEK_ARKA_EGIM = 0.05F;

	/** Ortak parçalar + saç (yürürken savrulur), arka etek (geriye giden bacakla açılır), çiçek (nefesle sallanır). */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		ModelPart kafa = kok.getChild("kafa");
		sacSavur(kafa, s);
		arkaEtek(kok, "etek_arka", ETEK_ARKA_EGIM);
		ModelPart cicek = kafa.getChild("cicek");
		cicek.zRot = cicek.getInitialPose().zRot() + 0.08F * Mth.sin(s.ageInTicks * 0.09F);
		float acilma = 1 + 0.05F * Mth.sin(s.ageInTicks * 0.11F);
		cicek.xScale = cicek.yScale = acilma;
	}

	/** Arkadaki uzun saç ({@code sac} → {@code sac_uc}): yürürken arkaya savrulur, adımla dalgalanır, kafa öne eğilince sarkık. */
	static void sacSavur(ModelPart kafa, AvatarRenderState s) {
		ModelPart sac = kafa.getChild("sac");
		ModelPart uc = sac.getChild("sac_uc");
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float t = s.ageInTicks;
		sac.xRot = sac.getInitialPose().xRot() + 0.17F * yuru + Mth.sin(adim * 2) * 0.05F * yuru + Mth.sin(t * 0.06F) * 0.02F
				- Math.min(0, kafa.xRot) * 0.9F;
		uc.xRot = uc.getInitialPose().xRot() + 0.12F * yuru + Mth.sin(adim * 2 - 0.9F) * 0.1F * yuru + Mth.sin(t * 0.08F) * 0.03F;
		uc.zRot = Mth.sin(adim) * 0.08F * yuru;
	}

	/** Gövdenin arkasındaki etek paneli: geriye giden bacağın içine girmez (pelerinin bacak kuralı), gövde eğilince dik kalır. */
	static void arkaEtek(ModelPart kok, String ad, float egim) {
		ModelPart govde = kok.getChild("govde");
		ModelPart e = govde.getChild(ad);
		float bacakGeri = Math.max(0, Math.max(kok.getChild("sag_bacak").xRot, kok.getChild("sol_bacak").xRot));
		e.xRot = egim + bacakGeri * 0.95F - govde.xRot;
	}

	// --- Kendi klipleri (süreler diken_bahcivan.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -----------------

	/** Asa doğrultma (düz vuruş): asayı hafif geri çekip çiçekli ucu hedefe uzatır (0,35), sol el geride; toparlanma. */
	public static final Klip ASA_DOGRULTMA = Klip.ozel("asa_dogrultma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, -30, 14, 14), kd(0.35F, -82, -6, 0), k(0.6F, -76, -4, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.18F, -24, 0, 0), kd(0.35F, -88, 0, 0), k(0.6F, -84, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.35F, 16, 0, -16), k(0.6F, 12, 0, -14), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, -4, -12, 0), kd(0.35F, 6, 10, 0), k(0.6F, 5, 8, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.35F, -14, 0, 0), k(0.6F, -12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Avuç itme (düz vuruş, sıradaki): sol avucu göğse çekip (0,18) hedefe iter (0,34), asa yanda; gövde döner. */
	public static final Klip AVUC_ITME = Klip.ozel("avuc_itme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -60, -40, 10), kd(0.34F, -92, 8, 0), k(0.6F, -86, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.18F, 0, 0, 1.5F), pd(0.34F, 0, 0, -2), p(0.6F, 0, 0, -1.5F), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.34F, 14, 0, 14), k(0.6F, 12, 0, 12), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.34F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, -2, 14, 0), kd(0.34F, 6, -14, 0), k(0.6F, 4, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.34F, -12, 0, 0), k(0.6F, -10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Asayı yere saplama (Q, 0,7 sn): asa baş üstüne kalkar (0,22), çiçekli uç önündeki yere inerek saplanır (0,38 = 0,25 sn
	 * büyü anı), sol avuç yana açık, baş yere bakar; dikenler fışkırana dek bekler, toparlanır.
	 */
	public static final Klip ASA_YERE_SAPLAMA = Klip.ozel("asa_yere_saplama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.22F, -165, -10, 10), kd(0.38F, -52, -14, 0), k(0.75F, -48, -12, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.22F, -88, 0, 0), kd(0.38F, -88, 0, 0), k(0.75F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.22F, -40, 0, -30), k(0.38F, -24, 0, -42), k(0.75F, -22, 0, -40), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.22F, -6, 0, 0), kd(0.38F, 16, 0, 0), k(0.75F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.22F, -12, 0, 0), k(0.38F, 14, 0, 0), k(0.75F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.38F, -22, 0, 0), k(0.75F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.38F, 12, 0, 0), k(0.75F, 10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Tohum serpme (W, 0,6 sn): sol el aşağıda geriye kurulur (0,2), alttan öne-yukarı yay çizerek tohumu atar (0,42). */
	public static final Klip TOHUM_SERPME = Klip.ozel("tohum_serpme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, 38, 0, -10), kd(0.42F, -96, -8, -8), k(0.65F, -88, -6, -8), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.42F, -20, 0, 16), k(0.65F, -18, 0, 14), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.42F, 18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 6, 0, 0), k(0.42F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 6, 14, 0), kd(0.42F, -2, -10, 0), k(0.65F, -2, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.42F, -18, 0, 0), k(0.65F, -16, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Alçak süpürme (E, 0,7 sn): diz kırıp asayı sağ arkada yere yakın kurar (0,2), yerden öne-sola süpürür (0,36 = 0,25 sn
	 * çıkış), sol el dengede; toparlanma.
	 */
	public static final Klip ALCAK_SUPURME = Klip.ozel("alcak_supurme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 24, 30, 34), kd(0.36F, -58, -36, 0), k(0.6F, -54, -34, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, -50, 0, 0), kd(0.36F, -88, 0, 0), k(0.6F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -30, 0, -28), k(0.36F, 10, 0, -36), k(0.6F, 8, 0, -32), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 10, -26, 0), kd(0.36F, 18, 16, 0), k(0.6F, 14, 12, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -1.2F, 0), p(0.6F, 0, -1.2F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, -18, 0, 6), k(0.6F, -20, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, 16, 0, -6), k(0.6F, 18, 0, -6), k(1, 0, 0, 0)))
			.build());
}

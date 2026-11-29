package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bacakZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.gogusPlakasi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kolZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.GunesMuhafizi;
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
import net.minecraft.world.entity.HumanoidArm;

/**
 * Güneş Muhafızı: uzun kızıl saçlı, güneş taçlı altın zırhlı kalkan savaşçısı; öbür kolunda iri yuvarlak güneş kalkanı,
 * elde geniş ağızlı güneş kılıcı. Doku ve kılıç {@code araclar/model/gunes_muhafizi.py} (128x64 zırh, 64x64 kılıç), skin
 * {@code araclar/skin/gunes_muhafizi.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: altın taç halkası, alnın üstünde güneş diski ve ondan yelpaze gibi açılan beş ışın; arkada omuz
 *       altına inen iki parçalı kızıl saç kütlesi ({@code sac/uc}: yürürken savrulur), yüzün iki yanında saç perçemi; güneş
 *       armalı göğüs plakası, kemer + toka, turuncu peştamal, kalçada altın lam etek; iri yuvarlak altın omuzluk, dirseklik,
 *       bileklik, uyluk plakası, dizlik.</li>
 *   <li><b>Kalkan</b>: iki kolda da tanımlı ({@code kalkan}), yalnız öbür eldeki görünür ({@link #herKare}; sol elli oyuncuda
 *       sağ kolda). Artı biçimli iki kat + göbek; dış yüzünde güneş arması.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#YAN_TEK_EL}: kılıç yanda, ucu öne-aşağı; kalkan kolu yarım salınır.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla kılıç savurma / {@link #TERS_KESIS} / saplama; Q {@link #KALKAN_KALDIRMA} (kalkan
 *       göğe, kılıç geride), Q'nun güçlenen vuruşu {@link #KALKAN_DARBESI} ({@code ozel}, sunucuda {@code GunesMuhafizi.vurdu});
 *       W {@link #KALKAN_SIPERI} (çömelip kalkanın arkasına); E {@link #KILIC_FIRLATMA} (kılıcı omuz üstünden ileri savurma);
 *       R {@link #GOGE_ISARET} (kılıç göğe, 0,625 sn'de hedefe indirilir); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(GunesMuhafizi.class)
public final class GunesMuhafiziModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), GunesMuhafiziModeli::herKare);
		m.insanPozu(TasimaPozu.YAN_TEK_EL);
		m.silah("gunes_muhafizi");
		m.duzVurus(Klipler.KILIC_SAVURMA).sirayla(TERS_KESIS, Klipler.SAPLAMA);
		m.yuva(0, KALKAN_KALDIRMA);
		m.yuva(1, KALKAN_SIPERI).onizleme(0.15F, 0.4F, 0.75F);
		m.yuva(2, KILIC_FIRLATMA).onizleme(0.15F, 0.3F, 0.55F);
		m.yuva(3, GOGE_ISARET).onizleme(0.3F, 0.55F, 0.66F);
		m.geriCagirma(Klipler.DIZ_COKME);
		m.ozel(GunesMuhafizi.ANIM_KALKAN_DARBESI, KALKAN_DARBESI).onizleme(0.15F, 0.3F, 0.5F);
	}

	/** Ek parçalar (doku yerleşimi gunes_muhafizi.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		CubeListBuilder kb = CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.4F, -4.5F, 9, 2, 9)                                 // taç halkası
				.texOffs(36, 0).addBox(-2.5F, -10.7F, -5.3F, 5, 3, 1)                               // güneş diski (artı)
				.texOffs(48, 0).addBox(-1.5F, -11.7F, -5.3F, 3, 5, 1, new CubeDeformation(0, 0, -0.04F))
				.texOffs(72, 0).addBox(-4.5F, -8.5F, 3.4F, 9, 9, 2);                                 // arka saç
		ayna(kb, false, 60, 0, -4.9F, -7, -3, 1, 8, 5);                                            // perçemler
		ayna(kb, true, 60, 0, -4.9F, -7, -3, 1, 8, 5);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kb, PartPose.ZERO);
		for (int i = 0; i < ISINLAR.length; i++) {
			kafa.addOrReplaceChild("isin" + i, CubeListBuilder.create().texOffs(56, 0).addBox(-0.5F, -5.6F, -0.5F, 1, 3, 1),
					PartPose.offsetAndRotation(0, -9.2F, -4.8F, 0, 0, ISINLAR[i]));
		}
		kafa.addOrReplaceChild("sac", CubeListBuilder.create().texOffs(94, 0).addBox(-3, 0, -1, 6, 7, 2),
				PartPose.offsetAndRotation(0, 0.3F, 4.5F, SAC_EGIM, 0, 0));
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(gogusPlakasi(CubeListBuilder.create(), 0, 14, true), 28, 14, true)
				.texOffs(78, 14).addBox(-4.5F, 9.6F, -2.6F, 9, 3, 5), PartPose.ZERO);              // kalçada lam etek
		pestamal(govde, 64, 14, 6, 8);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolZirhi(CubeListBuilder.create(), sol, 56, 24), PartPose.ZERO);
			omuzluk(kol, sol, 0, 24, 1, false, true);
			kol.addOrReplaceChild("kalkan", kalkan(sol), PartPose.rotation(0, sol ? KALKAN_DONUS : -KALKAN_DONUS, 0));
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 108, 24), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Güneş ışınlarının açıları (radyan, diskin merkezinden yelpaze). */
	private static final float[] ISINLAR = {0, -0.62F, 0.62F, -1.2F, 1.2F};
	private static final float SAC_EGIM = 0.12F;
	/** Kalkanın kol ekseninde öne dönüşü (radyan): dış yüzü yandan değil öne-dışa baksın, önden arma görünsün. */
	private static final float KALKAN_DONUS = 0.75F;

	/**
	 * Yuvarlak güneş kalkanı, kolun dış yanında (sağ kol koordinatı; sol ayna): artı biçimli iki kat 1x11x9 (56, 32) ve 1x9x11
	 * (76, 32; milim içeride), dışta göbek 1x3x3 (100, 40). Dış yüz ("sağ" yüz) güneş armalı.
	 */
	private static CubeListBuilder kalkan(boolean sol) {
		CubeListBuilder b = ayna(CubeListBuilder.create(), sol, 56, 32, -4.4F, 1.5F, -4.5F, 1, 11, 9);
		b.texOffs(76, 32).mirror(sol).addBox(sol ? 3.4F : -4.4F, 2.5F, -5.5F, 1, 9, 11, new CubeDeformation(-0.04F, 0, 0));
		return ayna(b, sol, 100, 40, -5.4F, 5.5F, -1.5F, 1, 3, 3);
	}

	/** Standart parçalar + kalkan yalnız öbür kolda görünür, arka saç yürürken savrulur ve kafa eğilince sarkık kalır. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		boolean sag = s.mainArm == HumanoidArm.RIGHT;
		kok.getChild("sag_kol").getChild("kalkan").visible = !sag;
		kok.getChild("sol_kol").getChild("kalkan").visible = sag;
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		ModelPart kafa = kok.getChild("kafa"), sac = kafa.getChild("sac");
		sac.xRot = SAC_EGIM + 0.25F * yuru + Mth.sin(adim * 2) * 0.06F * yuru + Mth.sin(s.ageInTicks * 0.08F) * 0.02F
				- Math.min(0, kafa.xRot) * 0.2F - Math.max(0, kafa.xRot) * 0.9F;
	}

	// --- Kendi klipleri (süreler gunes_muhafizi.json → mcKlipSuresi; düz vuruşta saldırı aralığından) ------------------

	/** Ters kesiş (düz vuruş): kılıç sol kalçadan sağ omuz üstüne ters savrulur (0,32), gövde açılır; kalkan önde. */
	public static final Klip TERS_KESIS = Klip.ozel("ters_kesis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.16F, -58, -68, 0), kd(0.32F, -112, 40, 28), k(0.52F, -104, 36, 24), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.16F, -40, 20, -10), k(0.32F, -24, 10, -16), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.16F, -80, 0, 0), k(0.32F, -70, 0, 0), k(0.52F, -66, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.16F, 0, 20, 0), kd(0.34F, 2, -22, 0), k(0.55F, 2, -14, 0), k(1, 0, 0, 0)))
			.build());

	/** Kalkan darbesi (Q'nun güçlenen vuruşu): kalkan kolu öne-içe fırlar, sol omuz ileri (0,3); kılıç kolu geride. */
	public static final Klip KALKAN_DARBESI = Klip.ozel("kalkan_darbesi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -30, -10, -18), kd(0.3F, -80, 52, 0), k(0.5F, -76, 50, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, 2), p(0.3F, 0, 0, -2.5F), p(0.5F, 0, 0, -2), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 0, 0, 14), k(0.3F, 18, 0, 18), k(0.6F, 14, 0, 14), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.3F, 30, 0, 0), k(0.6F, 24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -2, 18, 0), kd(0.32F, 8, -24, 0), k(0.55F, 6, -18, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.32F, -26, 0, 0), k(0.55F, -24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.32F, 18, 0, 0), k(0.55F, 16, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Kalkanı göğe kaldırma (Q, 0,6 sn): kalkan başın üstünde öne yatık, kılıç geride aşağıda, baş kalkık. */
	public static final Klip KALKAN_KALDIRMA = Klip.ozel("kalkan_kaldirma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -150, 20, -10), k(0.7F, -146, 18, -10), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, 16, 0, 22), k(0.7F, 14, 0, 20), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, 20, 0, 0), k(0.7F, 18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -18, 0, 0), k(0.7F, -15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, -5, 0, 0), k(0.7F, -4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Kalkan siperi (W, 0,8 sn): diz kırık, kalkan göğsün önünde içe dönük, kılıç alçakta geride; tutulup toparlanma. */
	public static final Klip KALKAN_SIPERI = Klip.ozel("kalkan_siperi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -72, 58, 0), k(0.8F, -70, 56, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 10, 0, 22), k(0.8F, 8, 0, 20), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, 30, 0, 0), k(0.8F, 28, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 8, -14, 0), k(0.8F, 8, -12, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, -1.5F, 0), p(0.8F, 0, -1.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, -26, 0, -6), k(0.8F, -26, 0, -6), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, 20, 0, 8), k(0.8F, 20, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 6, 0, 0), k(0.8F, 6, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Kılıç fırlatma (E, 0,6 sn): kılıç omuz üstünde geriye kurulur, 0,3'te öne savrulup uzanır (fırlatış), kalkan önde. */
	public static final Klip KILIC_FIRLATMA = Klip.ozel("kilic_firlatma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -150, 18, 10), kd(0.3F, -84, -10, 0), k(0.55F, -80, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, 1.5F), p(0.3F, 0, 0, -2.5F), p(0.55F, 0, 0, -2), p(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, 24, 0, 0), kd(0.3F, -86, 0, 0), k(0.55F, -84, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -60, 30, 0), k(0.3F, -20, 10, -14), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -6, -18, 0), kd(0.32F, 12, 14, 0), k(0.55F, 10, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.32F, -24, 0, 0), k(0.55F, -22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.32F, 16, 0, 0), k(0.55F, 14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Göğe işaret (R, 1 sn): kılıç göğe kaldırılır, kalkan yana açık, baş göğe (0-0,5); 0,625'te (0,625 sn = gecikme) kılıç
	 * hedefe doğru indirilip öne uzatılır, gövde öne; toparlanma.
	 */
	public static final Klip GOGE_ISARET = Klip.ozel("goge_isaret", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -168, -8, 10), k(0.52F, -172, -8, 10), kd(0.625F, -92, -6, 0), k(0.85F, -88, -6, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.3F, -88, 0, 0), k(0.625F, -88, 0, 0), k(0.85F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -30, 0, -40), k(0.52F, -32, 0, -42), k(0.625F, -40, 20, -10), k(0.85F, -36, 18, -10), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -26, 0, 0), k(0.52F, -28, 0, 0), k(0.625F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, -7, 0, 0), k(0.52F, -8, 0, 0), kd(0.64F, 12, 0, 0), k(0.85F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.64F, -20, 0, 0), k(0.85F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.64F, 14, 0, 0), k(0.85F, 12, 0, 0), k(1, 0, 0, 0)))
			.build());
}

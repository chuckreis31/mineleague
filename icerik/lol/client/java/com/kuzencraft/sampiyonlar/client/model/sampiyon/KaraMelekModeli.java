package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.KaraMelek;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * Kara Melek: düşmüş melek; dizlere inen siyah saç (mor parıltılı), alında üç sivri uçlu mor taç, mor korse üstünde yeşil taş,
 * gümüş tokalı koyu kuşak, yere değen yırtık uçlu koyu mor etek (ön, arka, iki yan), yırtık çan yenler; sırtta iki kırık
 * kanat: her biri iki boğumlu kemik (orta eklemden aşağı kırık; sol kanat daha çok), boğumlardan sarkan yırtık, delikli zar
 * ve uçta pençe. Silah yok. Doku {@code araclar/model/kara_melek.py} (128x64), skin {@code araclar/skin/kara_melek.py}.
 * <ul>
 *   <li><b>Biçim değiştiren yetenek</b>: R süresince ({@link KaraMelek#BAYRAK_KANAT}) kanatlar yana açılır, kırık boğum
 *       doğrulur, yavaşça çırpar; zarların arkasında yeşil ruh tüyleri görünür ({@code goster("ruh_sag/ruh_sol")}).</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #EL_SAVURMA} (göğüsten dışa ters el) / {@link Klipler#BUYU_FIRLATMA}; Q
 *       {@link #KURE_ITME} (kalçada toplayıp iki avuçla itme, 0,25 sn); W {@link #YERE_BASTIRMA} (baş üstünden yere avuç,
 *       0,25 sn); E {@link #KORUMA} (sol el dosta uzanır, sağ el göğüste); R {@link #KOLLARI_ACMA} (kollar göğüste
 *       çaprazlanıp 0,35 sn'de iki yana açılır, baş geriye); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(KaraMelek.class)
public final class KaraMelekModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), KaraMelekModeli::herKare).goster("ruh_sag", KaraMelek.BAYRAK_KANAT).goster("ruh_sol", KaraMelek.BAYRAK_KANAT);
		m.duzVurus(EL_SAVURMA).sirayla(Klipler.BUYU_FIRLATMA);
		m.yuva(0, KURE_ITME).onizleme(0.22F, 0.42F, 0.65F);
		m.yuva(1, YERE_BASTIRMA).onizleme(0.22F, 0.42F, 0.65F);
		m.yuva(2, KORUMA).onizleme(0.12F, 0.3F, 0.6F);
		m.yuva(3, KOLLARI_ACMA).onizleme(0.25F, 0.44F, 0.75F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi kara_melek.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Saç kabuğu, çene altına inen perçemler, taç bandı (önde + iki yanda)
		CubeListBuilder kafaKutu = CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 1, 9)
				.texOffs(52, 0).addBox(-5, -8.4F, -5.0F, 10, 1, 1);
		ayna(kafaKutu, false, 36, 0, -5, -7.6F, -4.6F, 1, 9, 3);
		ayna(kafaKutu, true, 44, 0, -5, -7.6F, -4.6F, 1, 9, 3);
		ayna(kafaKutu, false, 74, 0, -5.1F, -8.4F, -4, 1, 1, 8);
		ayna(kafaKutu, true, 74, 0, -5.1F, -8.4F, -4, 1, 1, 8);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		// Taç sivrileri: ortada uzun, iki yanda dışa yatık kısa (taban + uç)
		PartDefinition orta = kafa.addOrReplaceChild("sivri", CubeListBuilder.create().texOffs(52, 3).addBox(-1, -3, -0.5F, 2, 3, 1),
				PartPose.offset(0, -8.4F, -4.5F));
		orta.addOrReplaceChild("sivri_uc", CubeListBuilder.create().texOffs(58, 3).addBox(-0.5F, -2, -0.5F, 1, 2, 1), PartPose.offset(0, -3, 0));
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition yan = kafa.addOrReplaceChild(sol ? "sivri_sol" : "sivri_sag", CubeListBuilder.create().texOffs(62, 3).mirror(sol)
					.addBox(-1, -2, -0.5F, 2, 2, 1), PartPose.offsetAndRotation(sol ? 3 : -3, -8.4F, -4.5F, 0, 0, sol ? 0.32F : -0.32F));
			yan.addOrReplaceChild(sol ? "sivri_sol_uc" : "sivri_sag_uc", CubeListBuilder.create().texOffs(58, 3).mirror(sol)
					.addBox(-0.5F, -2, -0.5F, 1, 2, 1), PartPose.offset(0, -2, 0));
		}
		PartDefinition sac = kafa.addOrReplaceChild("sac", CubeListBuilder.create().texOffs(0, 10).addBox(-4.5F, 0, -1, 9, 11, 2),
				PartPose.offsetAndRotation(0, -8, 4.3F, SAC_EGIM, 0, 0));
		sac.addOrReplaceChild("sac_uc", CubeListBuilder.create().texOffs(24, 12).addBox(-4, 0, -0.5F, 8, 10, 1),
				PartPose.offsetAndRotation(0, 10.6F, 0.2F, SAC_UC_EGIM, 0, 0));
		// Gövde: korse + yeşil taş, kuşak + toka, ön / arka / yan etekler, iki kırık kanat
		CubeListBuilder govdeKutu = kemer(CubeListBuilder.create(), 92, 0, true)
				.texOffs(44, 12).addBox(-4.5F, 0.5F, -2.8F, 9, 7, 1)
				.texOffs(64, 12).addBox(-1, 2.5F, -3.5F, 2, 2, 1);
		PartDefinition govde = kok.addOrReplaceChild("govde", govdeKutu, PartPose.ZERO);
		pestamal(govde, 0, 24, 8, 12);
		govde.addOrReplaceChild("etek_arka", CubeListBuilder.create().texOffs(18, 24).addBox(-4, 0, -0.5F, 8, 13, 1),
				PartPose.offsetAndRotation(0, 10, 2.7F, ETEK_ARKA_EGIM, 0, 0));
		for (boolean sol : new boolean[] {false, true}) {
			govde.addOrReplaceChild(sol ? "etek_sol" : "etek_sag", ayna(CubeListBuilder.create(), sol, 36, 24, -4.9F, 0, -2, 1, 12, 4),
					PartPose.offset(0, 10, 0));
			PartDefinition kanat = govde.addOrReplaceChild(sol ? "kanat_sol" : "kanat_sag", CubeListBuilder.create(),
					PartPose.offsetAndRotation(sol ? 2 : -2, 2.5F, 2.6F, 0, sol ? -KANAT_Y : KANAT_Y, sol ? -KANAT_Z : KANAT_Z));
			kanat.addOrReplaceChild("kemik", ayna(CubeListBuilder.create(), sol, 66, 24, -9, -1, -1, 9, 2, 2), PartPose.ZERO);
			kanat.addOrReplaceChild("zar", ayna(CubeListBuilder.create(), sol, 88, 24, -9, 0.5F, -0.5F, 9, 10, 1), PartPose.ZERO);
			kanat.addOrReplaceChild(sol ? "ruh_sol" : "ruh_sag", ayna(CubeListBuilder.create(), sol, 66, 34, -8.5F, 3, 0.6F, 7, 9, 1), PartPose.ZERO);
			PartDefinition kirik = kanat.addOrReplaceChild("kirik", CubeListBuilder.create(),
					PartPose.offsetAndRotation(sol ? 9 : -9, 0, 0, 0, 0, sol ? KIRIK_SOL : KIRIK_SAG));
			kirik.addOrReplaceChild("kemik2", ayna(CubeListBuilder.create(), sol, 66, 28, -8, -1, -1, 8, 2, 2), PartPose.ZERO);
			kirik.addOrReplaceChild("zar2", ayna(CubeListBuilder.create(), sol, 108, 24, -7.5F, 0.5F, -0.5F, 7, 8, 1), PartPose.ZERO);
			kirik.addOrReplaceChild("pence", ayna(CubeListBuilder.create(), sol, 108, 34, -9.6F, -0.5F, -0.5F, 2, 1, 1), PartPose.ZERO);
			// Yırtık çan yen
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", CubeListBuilder.create(), PartPose.ZERO); // boş: arka etek bacak açısını okur
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", ayna(CubeListBuilder.create(), sol, 46, 24, -3.5F, 6.5F, -2.5F, 5, 3, 5), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}


	private static final float SAC_EGIM = 0.12F, SAC_UC_EGIM = 0.08F, ETEK_ARKA_EGIM = 0.06F;
	/** Kapalı kanat (radyan; sağ, sol aynası): arkaya-dışa (y), omuz üstünde yukarı (z); kırık boğum aşağı (sol daha çok): kemer biçimi. */
	private static final float KANAT_Y = 0.6F, KANAT_Z = 0.92F, KIRIK_SAG = -0.62F, KIRIK_SOL = 1.0F;
	/** Açık kanat (R): yana yayılır; kırık boğum neredeyse doğrulur. */
	private static final float ACIK_Y = 0.15F, ACIK_Z = 0.55F;

	/** Ortak parçalar + saç, arka ve yan etekler, kanatlar (bayrakla açık, nefes, yürüme, açıkken çırpma). */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		IsikBuyucusuModeli.sacSavur(kok.getChild("kafa"), s);
		IsikBuyucusuModeli.arkaEtek(kok, "etek_arka", ETEK_ARKA_EGIM);
		boolean acik = (((SampiyonRenderState) s).sampiyonlar$bayraklar() & (1 << KaraMelek.BAYRAK_KANAT)) != 0;
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float t = s.ageInTicks;
		float nefes = Mth.sin(t * 0.08F);
		ModelPart govde = kok.getChild("govde");
		// yan etekler adımla hafif dışa salınır
		float salin = Mth.sin(adim) * 0.06F * yuru;
		govde.getChild("etek_sag").zRot = Math.abs(salin);
		govde.getChild("etek_sol").zRot = -Math.abs(salin);
		float cirp = acik ? Mth.sin(t * 0.22F) * 0.18F : nefes * 0.03F;
		float y = (acik ? ACIK_Y : KANAT_Y) + 0.12F * yuru;
		float z = (acik ? ACIK_Z : KANAT_Z) + cirp - 0.05F * yuru;
		for (boolean sol : new boolean[] {false, true}) {
			ModelPart kanat = govde.getChild(sol ? "kanat_sol" : "kanat_sag");
			float ayna = sol ? -1 : 1;
			kanat.yRot = ayna * y;
			kanat.zRot = ayna * z;
			ModelPart kirik = kanat.getChild("kirik");
			float bogum = sol ? KIRIK_SOL : KIRIK_SAG;
			kirik.zRot = bogum * (acik ? 0.3F : 1) + (acik ? ayna * cirp * 0.6F : 0);
		}
	}

	// --- Kendi klipleri (süreler kara_melek.json → mcKlipSuresi; düz vuruşta saldırı aralığından) ----------------------

	/** El savurma (düz vuruş): sağ el göğsün önünden (0,2) dışa-öne ters el savrulur (0,38); toparlanma. */
	public static final Klip EL_SAVURMA = Klip.ozel("el_savurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -78, -44, 0), kd(0.38F, -86, 32, 12), k(0.6F, -72, 26, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.38F, 10, 0, -14), k(0.6F, 8, 0, -12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 0, 16, 0), kd(0.38F, 2, -12, 0), k(0.6F, 2, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 0, -10, 0), k(0.38F, 0, 6, 0), k(1, 0, 0, 0)))
			.build());

	/** Küre itme (Q, 0,6 sn): iki el sağ kalçada karanlığı toplar (0,22), 0,42'de (0,25 sn) iki avuç birlikte öne itilir. */
	public static final Klip KURE_ITME = Klip.ozel("kure_itme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.22F, 22, -8, 6), kd(0.42F, -88, -16, 0), k(0.65F, -84, -14, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.22F, -34, 42, 0), kd(0.42F, -88, 16, 0), k(0.65F, -84, 14, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.22F, -4, -26, 0), kd(0.42F, 8, 6, 0), k(0.65F, 6, 4, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.22F, 0, 18, 0), k(0.42F, 0, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.42F, -18, 0, 0), k(0.65F, -16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.42F, 12, 0, 0), k(0.65F, 10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Yere bastırma (W, 0,6 sn): sağ el baş üstüne kalkar (0,22), öne eğilip 0,42'de (0,25 sn) avucuyla yere bastırır. */
	public static final Klip YERE_BASTIRMA = Klip.ozel("yere_bastirma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.22F, -162, 0, 12), kd(0.42F, -48, -10, 0), k(0.65F, -44, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.22F, -30, 0, -30), k(0.42F, 12, 0, -36), k(0.65F, 10, 0, -32), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.22F, -8, 0, 0), kd(0.42F, 16, 0, 0), k(0.65F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.22F, 0, 0.5F, 0), p(0.42F, 0, -1, 0), p(0.65F, 0, -1, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.22F, -12, 0, 0), k(0.42F, 18, 0, 0), k(0.65F, 16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.42F, -26, 0, 0), k(0.65F, -24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.42F, 16, 0, 0), k(0.65F, 14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Koruma (E, 0,6 sn): sol el avuç açık dosta uzanır (0,25), sağ el göğüste; baş hafif yana eğik. */
	public static final Klip KORUMA = Klip.ozel("koruma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -108, -12, -10), k(0.7F, -104, -10, -10), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -62, -48, 0), k(0.7F, -58, -46, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -6, -10, 8), k(0.7F, -4, -8, 6), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, -4, -12, 0), k(0.7F, -3, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.25F, -14, 0, 0), k(0.7F, -12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kolları açma (R, 0,8 sn): kollar göğüste çaprazlanır, gövde büzülür (0,25); 0,44'te (0,35 sn) iki kol yana-yukarı açılır,
	 * baş geriye, gövde yükselir; toparlanma.
	 */
	public static final Klip KOLLARI_ACMA = Klip.ozel("kollari_acma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -70, -50, 0), kd(0.44F, -20, 0, 112), k(0.8F, -20, 0, 106), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -70, 50, 0), kd(0.44F, -20, 0, -112), k(0.8F, -20, 0, -106), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, 14, 0, 0), k(0.44F, -24, 0, 0), k(0.8F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, 8, 0, 0), kd(0.44F, -10, 0, 0), k(0.8F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.25F, 0, -1, 0), p(0.44F, 0, 2, 0), p(0.8F, 0, 1.5F, 0), p(1, 0, 0, 0)))
			.build());
}

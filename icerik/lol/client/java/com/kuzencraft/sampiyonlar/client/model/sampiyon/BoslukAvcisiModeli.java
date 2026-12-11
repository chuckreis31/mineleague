package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bacakZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.dirseklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.gogusPlakasi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.BoslukAvcisi;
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
 * Boşluk Avcısı: mor-siyah kabuklu, böcek başlı avcı. İnsan türü (oyuncu modeli + ek parça; silahsız, pençe kolun parçası).
 * Doku {@code araclar/model/bosluk_avcisi.py} (128x64), skin {@code araclar/skin/bosluk_avcisi.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: kafada sivri kabuk, arkaya uzanan ense kabuğu, iki boynuz dikeni, iki çene kıskacı; göğüs ve sırt
 *       kabuğu, kemer; kollarda dirsek kabuğu ve önkoldan ele uzanan pençe; bacak kabuğu.</li>
 *   <li><b>Evrim görünüşü</b> (görünüş bayrakları, sunucu {@link BoslukAvcisi}): Hilal Pençeler {@code orak_*} (önkolda iri
 *       orak), Diken Yelpazesi {@code sirt_diken} (sırtta üç diken), Zar Kanatlar {@code kanat_*} (yarı açık, nefesle
 *       titrer, yürürken arkaya yatar), Bukalemun Kabuk {@code kabuk_*} (omuzda kabuk plakası).</li>
 *   <li><b>Klipler</b> (süreler {@code bosluk_avcisi.json → mcKlipSuresi}): düz vuruş {@link #PENCE} / {@link #PENCE_SOL}
 *       sırayla; Q {@link #PENCE}; W ortak büyü fırlatma; E ortak sıçrama; R {@link #KILIK} (çömelip gövdeyi saklama);
 *       geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(BoslukAvcisi.class)
public final class BoslukAvcisiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.ek(tanim(), BoslukAvcisiModeli::herKare);
		k.goster("orak_sag", BoslukAvcisi.BAYRAK_PENCE).goster("orak_sol", BoslukAvcisi.BAYRAK_PENCE);
		k.goster("sirt_diken", BoslukAvcisi.BAYRAK_DIKEN);
		k.goster("kanat_sag", BoslukAvcisi.BAYRAK_KANAT).goster("kanat_sol", BoslukAvcisi.BAYRAK_KANAT);
		k.goster("kabuk_sag", BoslukAvcisi.BAYRAK_KABUK).goster("kabuk_sol", BoslukAvcisi.BAYRAK_KABUK);
		k.duzVurus(PENCE).sirayla(PENCE_SOL).onizleme(0.15F, 0.32F, 0.6F);
		k.yuva(0, PENCE).onizleme(0.15F, 0.32F, 0.6F);
		k.yuva(1, Klipler.BUYU_FIRLATMA);
		k.yuva(2, Klipler.SICRAMA);
		k.yuva(3, KILIK).onizleme(0.2F, 0.5F, 0.8F);
		k.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi bosluk_avcisi.py → YER ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		CubeListBuilder kafaKutu = CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -9, -4.5F, 9, 2, 9)        // sivri kabuk tepesi
				.texOffs(36, 0).addBox(-3, -8, 4, 6, 4, 4);             // ense kabuğu (arkaya uzanır)
		ayna(kafaKutu, false, 60, 0, -3, -2, -4.6F, 1, 2, 1);           // çene kıskacı
		ayna(kafaKutu, true, 60, 0, -3, -2, -4.6F, 1, 2, 1);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		for (boolean sol : new boolean[] {false, true}) {
			kafa.addOrReplaceChild(sol ? "boynuz_sol" : "boynuz_sag", ayna(CubeListBuilder.create(), sol, 56, 0, -0.5F, -5, -0.5F, 1, 5, 1),
					PartPose.offsetAndRotation(sol ? 3 : -3, -9, 0, -0.5F, 0, sol ? -0.35F : 0.35F));
		}
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(gogusPlakasi(CubeListBuilder.create(), 0, 12, false), 0, 21, false)
				.texOffs(28, 12).addBox(-4, 0.5F, 2, 8, 8, 1), PartPose.ZERO);   // sırt kabuğu
		// Diken Yelpazesi: sırtta yukarı-geri bakan üç diken
		PartDefinition diken = govde.addOrReplaceChild("sirt_diken", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 2, 3, -0.5F, 0, 0));
		for (int i = -1; i <= 1; i++) {
			diken.addOrReplaceChild("diken" + (i + 1), CubeListBuilder.create().texOffs(46 + (i + 1) * 4, 12).addBox(-0.5F, -5, -0.5F, 1, 5, 1),
					PartPose.offsetAndRotation(i * 2.2F, 0, 0, 0, 0, i * 0.35F));
		}
		// Zar Kanatlar: kemik + zar (sol ayna)
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kanat = govde.addOrReplaceChild(sol ? "kanat_sol" : "kanat_sag", CubeListBuilder.create(),
					PartPose.offsetAndRotation(sol ? 1.5F : -1.5F, 2, 3, 0, sol ? -KANAT_Y : KANAT_Y, sol ? -KANAT_Z : KANAT_Z));
			kanat.addOrReplaceChild("kemik", ayna(CubeListBuilder.create(), sol, 24, 30, -12, -0.5F, -0.5F, 12, 1, 1), PartPose.ZERO);
			kanat.addOrReplaceChild("zar", ayna(CubeListBuilder.create(), sol, 0, 30, -11, 0.5F, 0, 11, 9, 1), PartPose.ZERO);
		}
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol",
					ayna(dirseklik(CubeListBuilder.create(), sol, 100, 0), sol, 84, 0, -2.5F, 8, -2, 3, 6, 1), PartPose.ZERO); // pençe
			// Hilal Pençeler: önkolun dışında iri orak
			kol.addOrReplaceChild(sol ? "orak_sol" : "orak_sag", ayna(CubeListBuilder.create(), sol, 92, 0, -4.2F, 0, -1.5F, 1, 10, 3),
					PartPose.offsetAndRotation(0, 3, 0, -0.25F, 0, 0));
			// Bukalemun Kabuk: omuzda kabuk plakası
			kol.addOrReplaceChild(sol ? "kabuk_sol" : "kabuk_sag", ayna(CubeListBuilder.create(), sol, 64, 0, -4, -2.5F, -2.5F, 5, 3, 5), PartPose.ZERO);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 64, 40), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Kanadın duruştaki dönüşü (radyan; sağ kanat, sol aynası): arkaya-dışa (y), ucu yukarı (z). */
	private static final float KANAT_Y = 0.75F, KANAT_Z = 0.55F;

	/** Ortak parçalar + kanatların nefesle titremesi, yürürken arkaya yatması. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		if ((((SampiyonRenderState) s).sampiyonlar$bayraklar() & (1 << BoslukAvcisi.BAYRAK_KANAT)) == 0) return;
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float titre = Mth.sin(s.ageInTicks * 0.9F) * 0.05F + Mth.sin(s.ageInTicks * 0.08F) * 0.04F;
		ModelPart govde = kok.getChild("govde");
		ModelPart sag = govde.getChild("kanat_sag"), sol = govde.getChild("kanat_sol");
		float y = KANAT_Y + 0.25F * yuru, z = KANAT_Z + titre - 0.1F * yuru;
		sag.yRot = y;
		sag.zRot = z;
		sol.yRot = -y;
		sol.zRot = -z;
	}

	// --- Kendi klipleri (süreler bosluk_avcisi.json → mcKlipSuresi) ----------------------------------------------------

	/** Pençe (düz vuruş / Q): sağ kol baş üstüne kalkar (0,15), 0,32'de çapraz aşağı yırtar, gövde döner; toparlanma. */
	public static final Klip PENCE = Klip.ozel("ba_pence", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -160, 10, 30), kd(0.32F, -40, -30, -10), k(0.6F, -34, -26, -8), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -30, 0, -20), k(0.32F, -50, 0, -10), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -4, 16, 0), kd(0.32F, 12, -14, 0), k(0.6F, 10, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.32F, -16, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Sol pençe (düz vuruş sırası): {@link #PENCE}'in aynası. */
	public static final Klip PENCE_SOL = Klip.ozel("ba_pence_sol", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -160, -10, -30), kd(0.32F, -40, 30, 10), k(0.6F, -34, 26, 8), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -30, 0, 20), k(0.32F, -50, 0, 10), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -4, -16, 0), kd(0.32F, 12, 14, 0), k(0.6F, 10, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.32F, -16, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Kılık (R): çömelir, kollarını gövdeye kapar (0,2-0,5; görünmezliğe giriş), yavaşça doğrulur. */
	public static final Klip KILIK = Klip.ozel("ba_kilik", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -70, -40, 10), k(0.5F, -76, -44, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -70, 40, -10), k(0.5F, -76, 44, -10), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 20, 0, 0), k(0.5F, 22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 18, 0, 0), k(0.5F, 20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -2, 0), p(0.5F, 0, -2.2F, 0), p(1, 0, 0, 0)))
			.build());
}

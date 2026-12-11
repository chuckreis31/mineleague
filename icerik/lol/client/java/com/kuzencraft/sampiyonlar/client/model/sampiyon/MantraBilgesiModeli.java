package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.MantraBilgesi;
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
 * Mantra Bilgesi: tepesinde altın halkalı topuz, mor cüppeli bilge. İnsan türü (oyuncu modeli + ek parça), silahsız (eller
 * ruh ateşiyle büyü yapar: görseli efekt). Doku {@code araclar/model/mantra_bilgesi.py} (128x64), skin
 * {@code araclar/skin/mantra_bilgesi.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: siyah saç tepesi + ense, iki yanda perçem, tepede topuz ve altın halka, alında pembe taş; uzun
 *       siyah saç ({@code pelerin} adıyla, yürürken arkaya açılır); altın işlemeli mor kemer + toka, dört panelli mor cüppe
 *       eteği (pembe kenar), altın kenarlı mor omuz yakası, altın bilezik.</li>
 *   <li><b>Klipler</b> (süreler {@code mantra_bilgesi.json → mcKlipSuresi}): düz vuruş ortak büyü fırlatma, Q {@link #IKI_EL}
 *       (iki el önde, küreyi itme), W {@link #BAG_CEKME} (sol el hedefe uzanıp bağı geri çeker), E {@link #KALKAN_ACMA} (eller
 *       dosta açılır), R {@link #SOZ} (eller göğüste kavuşur, sonra yana alevlenir); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(MantraBilgesi.class)
public final class MantraBilgesiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.ek(tanim(), MantraBilgesiModeli::herKare);
		k.duzVurus(Klipler.BUYU_FIRLATMA);
		k.yuva(0, IKI_EL).onizleme(0.15F, 0.3F, 0.6F);
		k.yuva(1, BAG_CEKME).onizleme(0.2F, 0.45F, 0.8F);
		k.yuva(2, KALKAN_ACMA).onizleme(0.2F, 0.4F, 0.7F);
		k.yuva(3, SOZ).onizleme(0.2F, 0.5F, 0.75F);
		k.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi mantra_bilgesi.py → YER ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();

		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 3, 9, new CubeDeformation(0.05F))
				.texOffs(36, 0).addBox(-4.5F, -8, 4.3F, 9, 8, 1)
				.texOffs(110, 0).addBox(-0.5F, -6.6F, -4.6F, 1, 1, 1), PartPose.ZERO);
		PartDefinition topuz = kafa.addOrReplaceChild("topuz", CubeListBuilder.create().texOffs(64, 0).addBox(-2, -4, -2, 4, 4, 4),
				PartPose.offsetAndRotation(0, -8.4F, 0.8F, -0.15F, 0, 0));
		topuz.addOrReplaceChild("halka", CubeListBuilder.create().texOffs(64, 8).addBox(-2.5F, -0.5F, -2.5F, 5, 1, 5),
				PartPose.offset(0, -0.6F, 0));
		for (boolean sol : new boolean[] {false, true}) {
			kafa.addOrReplaceChild(sol ? "sol_perce" : "sag_perce", ayna(CubeListBuilder.create(), sol, 56, 0, -6, -6.5F, -3.8F, 2, 10, 2),
					PartPose.ZERO);
		}

		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 14, true), PartPose.ZERO);
		govde.addOrReplaceChild("pelerin", CubeListBuilder.create().texOffs(88, 0).addBox(-4.5F, 0, 0, 9, 16, 2),
				PartPose.offsetAndRotation(0, 0.3F, 3.4F, InsanParcalari.PELERIN_EGIM, 0, 0));
		pestamal(govde, 36, 14, 9, 11);
		govde.addOrReplaceChild("arka_etek", CubeListBuilder.create().texOffs(56, 14).addBox(-4.5F, 0, -0.5F, 9, 11, 1),
				PartPose.offset(0, 10, 2.7F));
		for (boolean sol : new boolean[] {false, true}) {
			govde.addOrReplaceChild(sol ? "sol_etek" : "sag_etek", ayna(CubeListBuilder.create(), sol, 76, 14, -0.5F, 0, -2.5F, 1, 11, 5),
					PartPose.offsetAndRotation(sol ? 4.6F : -4.6F, 10, 0, 0, 0, sol ? -0.1F : 0.1F));
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", bileklik(CubeListBuilder.create(), sol, 20, 30), PartPose.ZERO);
			kol.addOrReplaceChild("omuzluk", ayna(CubeListBuilder.create(), sol, 0, 30, -3.5F, -2.3F, -2.5F, 5, 3, 5), PartPose.ZERO);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", CubeListBuilder.create(), PartPose.ZERO); // boş: herKare bacak açısını okur
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Her kare: ortak parçalar + arka etek geri giden bacakla açılır, perçemler sallanır, topuz yürüyüşle hafif sallanır. */
	private static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		ModelPart govde = kok.getChild("govde");
		ModelPart etek = govde.getChild("etek");
		etek.xRot = Math.max(etek.xRot, -0.75F);
		ModelPart sac = govde.getChild("pelerin");
		sac.xRot = Math.min(sac.xRot, 0.55F);
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float geri = Math.max(0, Math.max(kok.getChild("sag_bacak").xRot, kok.getChild("sol_bacak").xRot));
		govde.getChild("arka_etek").xRot = Math.min(0.75F, geri * 0.95F - govde.xRot);
		ModelPart kafa = kok.getChild("kafa");
		float sarkma = -kafa.xRot * 0.8F;
		kafa.getChild("sag_perce").xRot = sarkma + Mth.sin(adim * 2) * 0.06F * yuru;
		kafa.getChild("sol_perce").xRot = sarkma + Mth.sin(adim * 2 + 0.7F) * 0.06F * yuru;
		kafa.getChild("topuz").xRot = -0.15F + Mth.sin(adim * 2) * 0.05F * yuru;
	}

	// --- Kendi klipleri (çizelge 0..1; süre veriden) ---------------------------------------------------------------------

	/** İki el itme (Q): eller göğüste kavuşur (0,15), 0,3'te öne itilir (küre), toparlanır. */
	public static final Klip IKI_EL = Klip.ozel("mb_iki_el", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -50, -40, 0), kd(0.3F, -88, -8, 0), k(0.6F, -84, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -50, 40, 0), kd(0.3F, -88, 8, 0), k(0.6F, -84, 8, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -6, 0, 0), kd(0.3F, 8, 0, 0), k(0.6F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -16, 0, 0), k(0.6F, -14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 12, 0, 0), k(0.6F, 10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Bağ çekme (W): sol el hedefe uzanır (0,2), parmaklar bağı yakalar (0,45), kol geri çekilir, gövde arkaya yaslanır (0,8). */
	public static final Klip BAG_CEKME = Klip.ozel("mb_bag_cekme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -94, 10, 0), k(0.45F, -92, 10, 0), kd(0.8F, -40, 20, -10), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -20, 0, 20), k(0.8F, -10, 0, 30), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 6, -10, 0), k(0.45F, 6, -10, 0), kd(0.8F, -8, 8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 4, 8, 0), k(0.8F, -4, 4, 0), k(1, 0, 0, 0)))
			.build());

	/** Kalkan açma (E): eller önde birleşik (0,2), avuçlar dosta doğru yelpaze gibi açılır (0,4), tutar. */
	public static final Klip KALKAN_ACMA = Klip.ozel("mb_kalkan_acma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -80, -30, 0), kd(0.4F, -96, 10, 30), k(0.7F, -94, 8, 28), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -80, 30, 0), kd(0.4F, -96, -10, -30), k(0.7F, -94, -8, -28), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.4F, -6, 0, 0), k(0.7F, -4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Söz (R): eller göğüste kavuşur, baş eğik (0,2), sonra kollar yana açılıp eller alevlenir (0,5), hafif yükselir. */
	public static final Klip SOZ = Klip.ozel("mb_soz", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -62, -42, 0), k(0.3F, -64, -42, 0), kd(0.5F, -60, 0, 70), k(0.75F, -58, 0, 66), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -62, 42, 0), k(0.3F, -64, 42, 0), kd(0.5F, -60, 0, -70), k(0.75F, -58, 0, -66), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 18, 0, 0), k(0.3F, 16, 0, 0), k(0.5F, -10, 0, 0), k(0.75F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.3F, 0, 0, 0), p(0.5F, 0, 0.8F, 0), p(0.75F, 0, 0.8F, 0), p(1, 0, 0, 0)))
			.build());
}

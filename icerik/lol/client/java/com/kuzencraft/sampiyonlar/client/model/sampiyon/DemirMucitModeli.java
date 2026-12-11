package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bacakZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kolZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;

import com.kuzencraft.sampiyonlar.champion.champions.DemirMucit;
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
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * Demir Mucit: kukuletalı, metal maskeli mucit; sırtında omzunun üstünden öne kıvrılan mekanik üçüncü kol, elinde çekirdekli
 * demir asa. İnsan türü (oyuncu modeli + ek parça + silah). Doku ve asa {@code araclar/model/demir_mucit.py} (128x64 ek
 * parça, 64x64 asa), skin {@code araclar/skin/demir_mucit.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: kukuleta (üst, arka, iki yan), yüzün tamamında metal maske (turuncu göz yarığı); kemer + çekirdek
 *       tokası, göğüste çekirdek, uzun pelerin; sırtta mekanik kol (omuz mafsalı, iki boğum, pençeli çekirdek ucu: nefesle
 *       hafif salınır); yuvarlak omuzluk, dirsek / bilek zırhı; bacak zırhı.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#ASA}: asa sağ yanda dik.</li>
 *   <li><b>Klipler</b> (süreler {@code demir_mucit.json → mcKlipSuresi}): düz vuruş ortak büyü fırlatma; Q {@link #EMIS}
 *       (asa ucu hedefe); W {@link #ALAN} (sol el yere bastırır); E {@link #ISIN} (asa yatay süpürür); R {@link #FIRTINA}
 *       (iki kol göğe); geri çağırma diz çökme. Evrimler görünüşü değiştirmez (LoL'de de yalnız efekt).</li>
 * </ul>
 */
@ModelSahibi(DemirMucit.class)
public final class DemirMucitModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.ek(tanim(), DemirMucitModeli::herKare);
		k.insanPozu(TasimaPozu.ASA);
		k.silah("demir_mucit");
		k.duzVurus(Klipler.BUYU_FIRLATMA);
		k.yuva(0, EMIS).onizleme(0.2F, 0.35F, 0.65F);
		k.yuva(1, ALAN).onizleme(0.2F, 0.4F, 0.7F);
		k.yuva(2, ISIN).onizleme(0.15F, 0.45F, 0.75F);
		k.yuva(3, FIRTINA).onizleme(0.25F, 0.5F, 0.8F);
		k.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi demir_mucit.py → YER ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-5, -9, -5, 10, 1, 10)                  // kukuleta üstü
				.texOffs(40, 0).addBox(-5, -8, 4, 10, 9, 1)                   // kukuleta arkası
				.texOffs(82, 0).addBox(-4, -7.6F, -4.6F, 8, 7, 1), PartPose.ZERO); // metal maske
		for (boolean sol : new boolean[] {false, true}) {
			kafa.addOrReplaceChild(sol ? "sol_kukuleta" : "sag_kukuleta", ayna(CubeListBuilder.create(), sol, 62, 0, -5, -8, -5, 1, 9, 9), PartPose.ZERO);
		}
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 20, true)
				.texOffs(58, 20).addBox(-1.5F, 2, -3, 3, 3, 1), PartPose.ZERO);   // göğüs çekirdeği
		pelerin(govde, 36, 20, 10, 16);
		// Mekanik kol: sağ omzun arkasından yukarı, sonra öne kıvrılır
		PartDefinition omuz = govde.addOrReplaceChild("mk_omuz", CubeListBuilder.create().texOffs(66, 20).addBox(-1, -1, -1, 2, 2, 2),
				PartPose.offsetAndRotation(-3.5F, 1.5F, 3, 0, 0, 0));
		PartDefinition kol1 = omuz.addOrReplaceChild("mk_kol1", CubeListBuilder.create().texOffs(74, 20).addBox(-1, -8, -1, 2, 8, 2),
				PartPose.offsetAndRotation(0, 0, 0, KOL1_X, 0, KOL1_Z));
		PartDefinition kol2 = kol1.addOrReplaceChild("mk_kol2", CubeListBuilder.create().texOffs(82, 20).addBox(-1, -7, -1, 2, 7, 2),
				PartPose.offsetAndRotation(0, -8, 0, KOL2_X, 0, 0));
		kol2.addOrReplaceChild("mk_uc", CubeListBuilder.create().texOffs(90, 20).addBox(-1.5F, -3, -1.5F, 3, 3, 3),
				PartPose.offsetAndRotation(0, -7, 0, 0.5F, 0, 0));
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolZirhi(CubeListBuilder.create(), sol, 0, 40), PartPose.ZERO);
			omuzluk(kol, sol, 60, 37, 2, false, true);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 40, 40), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Mekanik kolun duruşu (radyan): alt boğum hafif geriye ve dışa (sağa), üst boğum omzun üstünden öne kıvrık. */
	private static final float KOL1_X = -0.15F, KOL1_Z = -0.55F, KOL2_X = 1.3F;

	/** Ortak parçalar + mekanik kolun nefesle salınması. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		ModelPart kol1 = kok.getChild("govde").getChild("mk_omuz").getChild("mk_kol1");
		float t = s.ageInTicks;
		kol1.xRot = KOL1_X + Mth.sin(t * 0.07F) * 0.06F;
		kol1.zRot = KOL1_Z + Mth.sin(t * 0.05F + 1) * 0.05F;
		kol1.getChild("mk_kol2").xRot = KOL2_X + Mth.sin(t * 0.09F) * 0.08F;
	}

	// --- Kendi klipleri (süreler demir_mucit.json → mcKlipSuresi; asa = Klip.SILAH) --------------------------------------

	/** Emiş (Q): asayı öne uzatır, ucu hedefe (0,35), sol el göğüste; toparlanma. */
	public static final Klip EMIS = Klip.ozel("dm_emis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -50, 0, 10), kd(0.35F, -82, -6, 0), k(0.65F, -78, -6, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.35F, -80, 0, 0), k(0.65F, -76, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.35F, -40, 30, 0), k(0.65F, -36, 28, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.35F, 6, -10, 0), k(0.65F, 4, -8, 0), k(1, 0, 0, 0)))
			.build());

	/** Alan (W): sol kol öne-aşağı uzanıp avucunu yere bastırır (0,4), gövde eğilir; toparlanma. */
	public static final Klip ALAN = Klip.ozel("dm_alan", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -100, 0, -20), kd(0.4F, -50, 0, -10), k(0.7F, -46, 0, -10), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.4F, 10, 0, 14), k(0.7F, 8, 0, 12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.4F, 12, 8, 0), k(0.7F, 10, 6, 0), k(1, 0, 0, 0)))
			.build());

	/** Işın (E): asa yana yatay açılır (0,15), 0,45'e dek önden öbür yana süpürür; toparlanma. */
	public static final Klip ISIN = Klip.ozel("dm_isin", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -80, 0, 60), kd(0.45F, -84, -50, 0), k(0.75F, -80, -46, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -88, 0, 0), k(0.75F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, 20, 0), kd(0.45F, 0, -20, 0), k(0.75F, 0, -16, 0), k(1, 0, 0, 0)))
			.build());

	/** Fırtına (R): iki kol göğe kalkar, asa dik yukarı, baş yukarı bakar (0,5); toparlanma. */
	public static final Klip FIRTINA = Klip.ozel("dm_firtina", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -150, 0, 14), k(0.5F, -166, 0, 10), k(0.8F, -160, 0, 10), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, -60, 0, 0), k(0.5F, -88, 0, 0), k(0.8F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -140, 0, -20), k(0.5F, -156, 0, -16), k(0.8F, -150, 0, -16), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.5F, -26, 0, 0), k(0.8F, -22, 0, 0), k(1, 0, 0, 0)))
			.build());
}

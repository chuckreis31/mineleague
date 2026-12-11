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

import com.kuzencraft.sampiyonlar.champion.champions.RuzgarPerisi;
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
 * Rüzgar Perisi: ak saçlı rüzgâr perisi. İnsan türü (oyuncu modeli + ek parça) + elde rüzgâr asası. Doku ve asa
 * {@code araclar/model/ruzgar_perisi.py} (128x64 ek parça, 64x64 asa), skin {@code araclar/skin/ruzgar_perisi.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: ak saç (tepe, ense, yüzün iki yanında perçem, dize inen uzun saç: {@code pelerin} adıyla, yürürken
 *       arkaya açılır), şakaklarda arkaya kıvrık iki rüzgâr kanadı ve alında camgöbeği taş (taç), açık mavi kemer + kıvrım
 *       toka, puf omuz, gümüş bilezik; dört panelli açık mavi etek (ön panel öne çıkan bacakla, arka panel geri giden bacakla
 *       açılır).</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#ASA}: rüzgâr asası sağ yanda, yürüme sopası gibi.</li>
 *   <li><b>Klipler</b> (süreler {@code ruzgar_perisi.json → mcKlipSuresi}): düz vuruş ortak büyü fırlatma; Q {@link #HORTUM}
 *       (asayı baş üstünde çevirip öne savurma), W ortak büyü fırlatma, E {@link #KALKAN} (asa önde dik, sol el dosta
 *       uzanır), R ortak kanal (kanal boyunca); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(RuzgarPerisi.class)
public final class RuzgarPerisiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.ek(tanim(), RuzgarPerisiModeli::herKare);
		k.insanPozu(TasimaPozu.ASA);
		k.silah("ruzgar_perisi");
		k.duzVurus(Klipler.BUYU_FIRLATMA);
		k.yuva(0, HORTUM).onizleme(0.2F, 0.45F, 0.7F);
		k.yuva(1, Klipler.BUYU_FIRLATMA);
		k.yuva(2, KALKAN).onizleme(0.15F, 0.35F, 0.65F);
		k.yuva(3, Klipler.KANAL).toplam("kanal");
		k.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi ruzgar_perisi.py → YER ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();

		// --- Kafa: saç tepesi, ense, perçemler, taç (alın taşı + iki rüzgâr kanadı) -------------------------------------
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 3, 9, new CubeDeformation(0.05F))
				.texOffs(36, 0).addBox(-4.5F, -8, 4.3F, 9, 8, 1)
				.texOffs(64, 0).addBox(-1, -7.6F, -4.9F, 2, 2, 1), PartPose.ZERO);
		for (boolean sol : new boolean[] {false, true}) {
			kafa.addOrReplaceChild(sol ? "sol_perce" : "sag_perce", ayna(CubeListBuilder.create(), sol, 56, 0, -6, -6.5F, -3.8F, 2, 10, 2),
					PartPose.ZERO);
			kafa.addOrReplaceChild(sol ? "sol_kanat" : "sag_kanat", ayna(CubeListBuilder.create(), sol, 76, 0, -1, -5, 0, 1, 5, 3),
					PartPose.offsetAndRotation(sol ? 4.4F : -4.4F, -6.2F, -1.5F, -0.55F, 0, sol ? 0.35F : -0.35F));
		}

		// --- Gövde: kemer, uzun saç (pelerin), dört panelli etek ---------------------------------------------------------
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 12, true), PartPose.ZERO);
		govde.addOrReplaceChild("pelerin", CubeListBuilder.create().texOffs(88, 0).addBox(-4.5F, 0, 0, 9, 16, 2),
				PartPose.offsetAndRotation(0, 0.3F, 3.4F, InsanParcalari.PELERIN_EGIM, 0, 0));
		pestamal(govde, 36, 12, 9, 11);
		govde.addOrReplaceChild("arka_etek", CubeListBuilder.create().texOffs(56, 12).addBox(-4.5F, 0, -0.5F, 9, 11, 1),
				PartPose.offset(0, 10, 2.7F));
		for (boolean sol : new boolean[] {false, true}) {
			govde.addOrReplaceChild(sol ? "sol_etek" : "sag_etek", ayna(CubeListBuilder.create(), sol, 76, 12, -0.5F, 0, -2.5F, 1, 11, 5),
					PartPose.offsetAndRotation(sol ? 4.6F : -4.6F, 10, 0, 0, 0, sol ? -0.1F : 0.1F));
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", bileklik(CubeListBuilder.create(), sol, 20, 24), PartPose.ZERO);
			kol.addOrReplaceChild("omuzluk", ayna(CubeListBuilder.create(), sol, 0, 24, -3.5F, -2.3F, -2.5F, 5, 3, 5), PartPose.ZERO);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", CubeListBuilder.create(), PartPose.ZERO); // boş: herKare bacak açısını okur
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Her kare: ortak parçalar + arka etek geri giden bacakla açılır, perçemler ve rüzgâr kanatları esintide salınır. */
	private static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		// Uzun etek ve uzun saç diz çökmede / yürürken tabla gibi açılmasın (Yıldız Şifacısı'ndaki sınırın aynısı)
		ModelPart etek = kok.getChild("govde").getChild("etek");
		etek.xRot = Math.max(etek.xRot, -0.75F);
		ModelPart uzun = kok.getChild("govde").getChild("pelerin");
		uzun.xRot = Math.min(uzun.xRot, 0.6F);
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float t = s.ageInTicks;
		ModelPart govde = kok.getChild("govde");
		float geri = Math.max(0, Math.max(kok.getChild("sag_bacak").xRot, kok.getChild("sol_bacak").xRot));
		govde.getChild("arka_etek").xRot = Math.min(0.75F, geri * 0.95F - govde.xRot);
		// Uzun saç durunca da esintide hafif dalgalanır
		ModelPart sac = govde.getChild("pelerin");
		sac.xRot += 0.05F + Mth.sin(t * 0.09F) * 0.04F;
		ModelPart kafa = kok.getChild("kafa");
		float sarkma = -kafa.xRot * 0.8F;
		kafa.getChild("sag_perce").xRot = sarkma + Mth.sin(adim * 2) * 0.06F * yuru + Mth.sin(t * 0.11F) * 0.03F;
		kafa.getChild("sol_perce").xRot = sarkma + Mth.sin(adim * 2 + 0.7F) * 0.06F * yuru + Mth.sin(t * 0.11F + 1) * 0.03F;
		float kanat = Mth.sin(t * 0.13F) * 0.07F;
		kafa.getChild("sag_kanat").zRot = -0.35F - kanat;
		kafa.getChild("sol_kanat").zRot = 0.35F + kanat;
	}

	// --- Kendi klipleri (çizelge 0..1; süre veriden) ---------------------------------------------------------------------

	/** Hortum (Q): asayı baş üstüne kaldırıp iki tur çevirir (0-0,45), sonra öne savurur (0,55), toparlanır. */
	public static final Klip HORTUM = Klip.ozel("rp_hortum", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -160, 0, 18), k(0.3F, -164, 20, 10), k(0.45F, -160, -10, 20),
					kd(0.58F, -80, -10, 0), k(0.75F, -76, -8, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, 0, 90, 0), k(0.3F, 0, 270, 0), k(0.45F, 0, 450, 0), k(0.58F, -40, 540, 0),
					k(0.75F, -30, 540, 0), k(1, 0, 720, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -20, 0, -30), k(0.58F, -40, 10, -10), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -5, 10, 0), k(0.45F, -5, -10, 0), kd(0.58F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.3F, 0, 0.6F, 0), p(0.58F, 0, 0, 0), p(1, 0, 0, 0)))
			.build());

	/** Kalkan (E): asa önde dik (0,15), sol el avuç açık öne uzanır (0,35'te tam), baş hafif yana eğik; toparlanır. */
	public static final Klip KALKAN = Klip.ozel("rp_kalkan", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -40, -20, 0), k(0.65F, -38, -18, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -60, 12, 0), kd(0.35F, -92, 6, 0), k(0.65F, -88, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.35F, 0, 0, -1.5F), p(0.65F, 0, 0, -1), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.35F, 6, 0, -8), k(0.65F, 4, 0, -6), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.35F, 4, -8, 0), k(0.65F, 3, -6, 0), k(1, 0, 0, 0)))
			.build());
}

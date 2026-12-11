package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bacakZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kolZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.FenerUstasi;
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
 * Fener Ustası: yüzü gölgede kalan, gözleri sarı parlayan usta dövüşçü; kafayı saran önü açık mor kukuleta (arkada sarkan
 * sivri ucu), gri-mor ağız örtüsü, demir omuzluklar, deri kemer ve demir toka, önde ve arkada mor peştamal, demir dirseklik /
 * bileklik / dizlik; elde uzun saplı demir sokak feneri (tepede sarı ışıklı kafes). Doku ve fener
 * {@code araclar/model/fener_ustasi.py} (128x64 ek parça, 64x64 fener), skin {@code araclar/skin/fener_ustasi.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: kukuleta (tepe, iki yan, arka, alın kenarı, tepe kubbesi) + arkada sarkan {@code kuku_uc}
 *       (yürürken savrulur); ağız örtüsü + sarkan ucu; kemer + toka; önde {@code etek}, arkada {@code etek_arka}; tek lamlı
 *       demir omuzluk, dirseklik, bileklik, uyluk plakası, dizlik (hepsi {@code InsanParcalari}).</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#ASA}: uzun saplı fener yanda dik.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link Klipler#MIZRAK_KESME} / {@link Klipler#MIZRAK_UST_SAPLAMA} /
 *       {@link Klipler#MIZRAK_IKI_EL_SAPLAMA}; Q {@link #SICRAYIP_INDIRME} (çöküp sıçrar, feneri başının üstünden indirir);
 *       W {@link Klipler#GOGE_KALDIRMA} (feneri kaldırıp parlatma); E {@link #KARSI_DURUS} (yeteneğin süresi boyunca fener
 *       önde dik savunma, sonunda yere vurma); R {@link Klipler#GOKTEN_INDIRME} (0,25 sn'de feneri yere çakma); geri çağırma
 *       diz çökme.</li>
 * </ul>
 */
@ModelSahibi(FenerUstasi.class)
public final class FenerUstasiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), FenerUstasiModeli::herKare);
		m.insanPozu(TasimaPozu.ASA);
		m.silah("fener_ustasi");
		m.duzVurus(Klipler.MIZRAK_KESME).sirayla(Klipler.MIZRAK_UST_SAPLAMA, Klipler.MIZRAK_IKI_EL_SAPLAMA);
		m.yuva(0, SICRAYIP_INDIRME).onizleme(0.12F, 0.35F, 0.56F);
		m.yuva(1, Klipler.GOGE_KALDIRMA);
		m.yuva(2, KARSI_DURUS).toplam("sure").onizleme(0.3F, 0.89F, 0.95F);
		m.yuva(3, Klipler.GOKTEN_INDIRME).onizleme(0.15F, 0.27F, 0.6F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi fener_ustasi.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Kukuleta: tepe, iki yan (önü açık), arka, alın kenarı, tepe kubbesi; ağız örtüsü ve sarkan ucu
		CubeListBuilder kafaKutu = CubeListBuilder.create()
				.texOffs(0, 0).addBox(-5, -9, -5, 10, 1, 10)
				.texOffs(60, 0).addBox(-5, -8, 4, 10, 8, 1)
				.texOffs(82, 0).addBox(-5, -9.4F, -5.6F, 10, 2, 1)
				.texOffs(82, 4).addBox(-3, -10, -2.5F, 6, 1, 6)
				.texOffs(0, 11).addBox(-4.5F, -3.2F, -4.7F, 9, 3, 1)
				.texOffs(20, 11).addBox(-2.5F, -0.4F, -4.6F, 5, 2, 1);
		ayna(kafaKutu, false, 40, 0, -5, -8, -4.5F, 1, 8, 9);
		ayna(kafaKutu, true, 40, 0, -5, -8, -4.5F, 1, 8, 9);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		kafa.addOrReplaceChild("kuku_uc", CubeListBuilder.create().texOffs(106, 0).addBox(-1.5F, 0, -0.5F, 3, 6, 1),
				PartPose.offsetAndRotation(0, -7.5F, 4.7F, KUKU_EGIM, 0, 0));
		// Gövde: kemer + demir toka, önde / arkada peştamal
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 24, true), PartPose.ZERO);
		pestamal(govde, 36, 24, 6, 9);
		govde.addOrReplaceChild("etek_arka", CubeListBuilder.create().texOffs(50, 24).addBox(-3, 0, -0.5F, 6, 8, 1),
				PartPose.offsetAndRotation(0, 10, 2.7F, ETEK_ARKA_EGIM, 0, 0));
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolZirhi(CubeListBuilder.create(), sol, 0, 40), PartPose.ZERO);
			omuzluk(kol, sol, 64, 24, 1, false);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 40, 40), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	private static final float KUKU_EGIM = 0.35F, ETEK_ARKA_EGIM = 0.05F;

	/** Ortak parçalar + kukuletanın sarkan ucu (yürürken savrulur, kafa öne eğilince sarkık) + arka peştamal. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		ModelPart kafa = kok.getChild("kafa");
		ModelPart uc = kafa.getChild("kuku_uc");
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		uc.xRot = KUKU_EGIM + 0.3F * yuru + Mth.sin(adim * 2) * 0.08F * yuru + Mth.sin(s.ageInTicks * 0.07F) * 0.03F - Math.min(0, kafa.xRot) * 0.9F;
		uc.zRot = Mth.sin(adim) * 0.1F * yuru;
		ModelPart govde = kok.getChild("govde");
		ModelPart e = govde.getChild("etek_arka");
		float bacakGeri = Math.max(0, Math.max(kok.getChild("sag_bacak").xRot, kok.getChild("sol_bacak").xRot));
		e.xRot = ETEK_ARKA_EGIM + bacakGeri * 0.95F - govde.xRot;
	}

	// --- Kendi klipleri (süreler fener_ustasi.json → mcKlipSuresi; E'ninki yeteneğin "sure"si) -------------------------

	/**
	 * Sıçrayıp indirme (Q, 0,7 sn): diz kırıp çöker (0,12), feneri iki elle baş üstüne kaldırarak sıçrar (0,35), inerken
	 * önüne indirir (0,55), çökük toparlanır.
	 */
	public static final Klip SICRAYIP_INDIRME = Klip.ozel("sicrayip_indirme", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, -1.5F, 0), p(0.35F, 0, 7, 0), pd(0.55F, 0, -1, 0), p(0.8F, 0, -1, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 10, 0, 0), k(0.35F, -10, 0, 0), kd(0.55F, 24, 0, 0), k(0.8F, 18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -20, 0, 10), k(0.35F, -168, -10, 8), kd(0.55F, -40, -24, 0), k(0.8F, -38, -22, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, 20, 0, -10), k(0.35F, -175, 14, -6), kd(0.55F, -56, 30, 0), k(0.8F, -54, 28, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, -20, 0, 0), k(0.35F, -88, 0, 0), k(0.55F, -82, 0, 0), k(0.8F, -80, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, 8, 0, 0), k(0.35F, -20, 0, 0), k(0.55F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, -30, 0, 0), k(0.35F, -45, 0, 0), k(0.55F, -28, 0, 0), k(0.8F, -26, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, 20, 0, 0), k(0.35F, 30, 0, 0), k(0.55F, 18, 0, 0), k(0.8F, 16, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Karşı duruş (E; yeteneğin süresine gerilir): feneri iki elle önüne dikip dizleri kırık savunmada bekler, gövde sağa sola
	 * döner (0,05-0,85); sonunda feneri baş üstüne kaldırıp (0,89) yere vurur (0,94).
	 */
	public static final Klip KARSI_DURUS = Klip.ozel("karsi_durus", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.05F, -35, -38, 0), k(0.45F, -40, -34, 0), k(0.85F, -35, -38, 0), k(0.89F, -168, -10, 8),
					kd(0.94F, -40, -22, 0), k(0.98F, -38, -20, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.05F, -53, 40, 0), k(0.45F, -58, 36, 0), k(0.85F, -53, 40, 0), k(0.89F, -175, 14, -6),
					kd(0.94F, -56, 30, 0), k(0.98F, -54, 28, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.05F, 36, 0, 0), k(0.85F, 36, 0, 0), k(0.89F, -88, 0, 0), k(0.94F, -82, 0, 0), k(0.98F, -80, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.05F, -4, 0, 0), k(0.25F, -4, 14, 0), k(0.45F, -4, -12, 0), k(0.65F, -4, 12, 0),
					k(0.85F, -4, 0, 0), k(0.89F, -10, 0, 0), kd(0.94F, 22, 0, 0), k(0.98F, 18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.05F, 0, -1, 0), p(0.85F, 0, -1, 0), p(0.89F, 0, 1, 0), pd(0.94F, 0, -1.5F, 0), p(0.98F, 0, -1, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.05F, 6, 0, 0), k(0.85F, 6, 0, 0), k(0.89F, -14, 0, 0), k(0.94F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.05F, -10, 0, 6), k(0.85F, -10, 0, 6), k(0.94F, -28, 0, 0), k(0.98F, -26, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.05F, 12, 0, -6), k(0.85F, 12, 0, -6), k(0.94F, 18, 0, 0), k(0.98F, 16, 0, 0), k(1, 0, 0, 0)))
			.build());
}

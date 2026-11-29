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
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.BulutMaymunu;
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
 * Bulut Maymunu: taş derili, kürklü maymun savaşçı; kızıl taşlı altın taç bandı, kızıl lake zırh, soru işareti gibi kıvrık
 * kuyruk, elde iki ucu altın başlıklı uzun asa. Doku ve asa {@code araclar/model/bulut_maymunu.py} (128x64 zırh, 64x64 asa),
 * skin {@code araclar/skin/bulut_maymunu.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: maymun ağzı (krem, öne çıkık), kalın kürk kaş, iki yanda iri yuvarlak kulak, tepede kabarık kürk;
 *       alında kızıl taşlı altın taç bandı; altın göğüs plakası (kızıl taş), kemer + toka, kızıl peştamal; kızıl lake kat kat
 *       omuzluk (altın kenar), kürk bileklik, dirseklik, uyluk plakası, dizlik; kuyruk üç boğum ({@code kuyruk1..3}: yürürken
 *       sallanır, duruşta ucu kıvrılıp açılır).</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#IKI_EL}: asa göğsün önünde çapraz, öbür el sapta.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla mızrak kesme / {@link #ASA_SAVURMA} / üstten saplama; Q {@link #ASA_CEVIRME} (asayı
 *       önde pervane gibi çevirme); W {@link #YANA_KACIS} (çöküp yana sıçrama; oyuncu görünmez olur); E {@link #BULUT_HUCUMU}
 *       (asa önde atılma, varışta baş üstünden indirme); R {@link #ASA_KASIRGASI} (döngülü: asa yana uzanmış tam turlar, süre
 *       boyunca {@code bulut_maymunu.json → R.mcDonusTur}); geri çağırma diz çökme. Kopya ({@code Golgeler}) ayrı efekt.</li>
 * </ul>
 */
@ModelSahibi(BulutMaymunu.class)
public final class BulutMaymunuModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), BulutMaymunuModeli::herKare);
		m.insanPozu(TasimaPozu.IKI_EL);
		m.silah("bulut_maymunu");
		m.duzVurus(Klipler.MIZRAK_KESME).sirayla(ASA_SAVURMA, Klipler.MIZRAK_UST_SAPLAMA);
		m.yuva(0, ASA_CEVIRME).onizleme(0.2F, 0.4F, 0.6F);
		m.yuva(1, YANA_KACIS).onizleme(0.15F, 0.35F, 0.6F);
		m.yuva(2, BULUT_HUCUMU).onizleme(0.2F, 0.42F, 0.6F);
		m.yuva(3, ASA_KASIRGASI).toplam("sure").tekrar("mcDonusTur");
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi bulut_maymunu.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		CubeListBuilder kb = CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -7.6F, -4.5F, 9, 2, 9)          // taç bandı
				.texOffs(36, 0).addBox(-1, -7.9F, -5.2F, 2, 2, 1)            // kızıl taş
				.texOffs(42, 0).addBox(-2.5F, -3, -5.6F, 5, 3, 2)            // ağız
				.texOffs(56, 0).addBox(-4, -5.3F, -4.8F, 8, 1, 1)            // kürk kaş
				.texOffs(74, 0).addBox(-3, -9.4F, -2.5F, 6, 2, 6);           // tepe kürkü
		ayna(kb, false, 56, 3, -6, -6.5F, -1, 2, 4, 3);                      // kulaklar
		ayna(kb, true, 56, 3, -6, -6.5F, -1, 2, 4, 3);
		kok.addOrReplaceChild("kafa", kb, PartPose.ZERO);
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(gogusPlakasi(CubeListBuilder.create(), 0, 16, true), 28, 16, true), PartPose.ZERO);
		pestamal(govde, 64, 16, 6, 8);
		PartDefinition k1 = govde.addOrReplaceChild("kuyruk1", CubeListBuilder.create().texOffs(98, 0).addBox(-1, -1, 0, 2, 2, 6),
				PartPose.offsetAndRotation(0, 10.5F, 2.2F, K1, 0, 0));
		PartDefinition k2 = k1.addOrReplaceChild("kuyruk2", CubeListBuilder.create().texOffs(98, 8).addBox(-1, -1, 0, 2, 2, 6),
				PartPose.offsetAndRotation(0, 0, 5.6F, K2, 0, 0));
		k2.addOrReplaceChild("kuyruk3", CubeListBuilder.create().texOffs(114, 0).addBox(-1, -1, 0, 2, 2, 5),
				PartPose.offsetAndRotation(0, 0, 5.6F, K3, 0, 0));
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolZirhi(CubeListBuilder.create(), sol, 40, 26), PartPose.ZERO);
			omuzluk(kol, sol, 0, 26);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 80, 26), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Kuyruk boğumlarının duruş eğimleri (radyan): kökten arkaya-aşağı, sonra yukarı kıvrılıp soru işareti. */
	private static final float K1 = -0.45F, K2 = 0.95F, K3 = 1.0F;

	/** Standart parçalar + kuyruk: yürürken iki yana sallanır ve geriye uzar, duruşta ucu yavaşça kıvrılıp açılır. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float t = s.ageInTicks;
		ModelPart govde = kok.getChild("govde"), k1 = govde.getChild("kuyruk1"), k2 = k1.getChild("kuyruk2"), k3 = k2.getChild("kuyruk3");
		k1.yRot = Mth.sin(t * 0.06F) * 0.25F + Mth.sin(adim) * 0.35F * yuru;
		k1.xRot = K1 - 0.1F * yuru + Mth.sin(t * 0.05F) * 0.06F - govde.xRot * 0.5F;
		k2.xRot = K2 - 0.35F * yuru + Mth.sin(t * 0.07F + 0.8F) * 0.12F;
		k2.yRot = Mth.sin(t * 0.06F - 0.6F) * 0.15F;
		k3.xRot = K3 - 0.3F * yuru + Mth.sin(t * 0.09F + 1.6F) * 0.2F;
	}

	// --- Kendi klipleri (süreler bulut_maymunu.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -------------------

	/** Asa savurma (düz vuruş): asa iki elle sağdan sola alçak yatay süpürülür (0,32), gövde döner, sol ayak öne. */
	public static final Klip ASA_SAVURMA = Klip.ozel("asa_savurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.16F, -46, 50, 20), kd(0.32F, -62, -52, 0), k(0.55F, -56, -46, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.16F, -30, 20, 0), k(0.32F, -58, 40, 0), k(0.55F, -52, 36, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.16F, -10, 0, 0), k(0.32F, -4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.16F, 2, -26, 0), kd(0.34F, 6, 28, 0), k(0.55F, 4, 18, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.34F, -24, 0, 0), k(0.55F, -22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.34F, 16, 0, 0), k(0.55F, 14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Asa çevirme (Q, 0,6 sn): kol önde, asa gövdenin yanında dikey düzlemde değirmen gibi iki tur döner; öbür el yana açık. */
	public static final Klip ASA_CEVIRME = Klip.ozel("asa_cevirme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -82, -14, 0), k(0.8F, -82, -14, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(kd(0, 0, 0, 0), kd(0.12F, -40, 0, 0), kd(0.8F, -720, 0, 0), k(1, -720, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -20, 0, -34), k(0.8F, -22, 0, -34), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 4, -8, 0), k(0.8F, 4, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, 4, 8, 0), k(0.8F, 4, 8, 0), k(1, 0, 0, 0)))
			.build());

	/** Yana kaçış (W, 0,5 sn): çöküp sola yuvarlanır gibi sıçrar (kök yana kayar ve yatar), asa göğüste; doğrulma. */
	public static final Klip YANA_KACIS = Klip.ozel("yana_kacis", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, -2, 0), pd(0.35F, 6, 3, 0), p(0.6F, 8, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 12, 0, 0), k(0.35F, 4, 0, -24), k(0.6F, 6, 0, -8), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, -30, 0, 0), k(0.35F, -50, 0, 20), k(0.6F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, -30, 0, 0), k(0.35F, -40, 0, -6), k(0.6F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -50, -30, 0), k(0.35F, -60, -34, 0), k(0.6F, -40, -24, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -40, 20, -10), k(0.35F, -30, 0, -60), k(0.6F, -20, 0, -20), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, -30, 0, 0), k(0.6F, -30, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Bulut hücumu (E, 0,6 sn): gövde öne eğik, asa iki elle önde yatay (0-0,3); 0,42'de asa baş üstünden hedefe indirilir;
	 * toparlanma.
	 */
	public static final Klip BULUT_HUCUMU = Klip.ozel("bulut_hucumu", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -70, -10, 0), k(0.3F, -72, -10, 0), k(0.36F, -168, -10, 0), kd(0.42F, -44, -18, 0), k(0.65F, -40, -16, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -66, 34, 0), k(0.3F, -68, 34, 0), k(0.36F, -164, 10, 0), kd(0.42F, -52, 24, 0), k(0.65F, -48, 22, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -80, 0, 0), k(0.3F, -80, 0, 0), k(0.36F, -40, 0, 0), kd(0.42F, -60, 0, 0), k(0.65F, -58, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 22, 0, 0), k(0.3F, 22, 0, 0), k(0.36F, -6, 0, 0), kd(0.42F, 24, 0, 0), k(0.65F, 20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.3F, 0, 0, 0), p(0.36F, 0, 2, 0), pd(0.42F, 0, -1.5F, 0), p(0.65F, 0, -1, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -30, 0, 0), k(0.3F, 26, 0, 0), k(0.42F, -30, 0, 0), k(0.65F, -26, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, 26, 0, 0), k(0.3F, -30, 0, 0), k(0.42F, 22, 0, 0), k(0.65F, 18, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Asa kasırgası (R, döngülü): kollar iki yana açık, asa elin ucunda yatay; bütün gövde bir tam tur, hafif yükselmiş. */
	public static final Klip ASA_KASIRGASI = Klip.ozel("asa_kasirgasi", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, don(kd(0, 0, 0, 0), kd(1, 0, -360, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 1, 0), p(0.5F, 0, 1.6F, 0), p(1, 0, 1, 0)))
			.addAnimation("sag_kol", don(k(0, -14, 0, 82), k(1, -14, 0, 82)))
			.addAnimation("sol_kol", don(k(0, -14, 0, -70), k(1, -14, 0, -70)))
			.addAnimation(Klip.SILAH, don(k(0, -6, 0, 0), k(1, -6, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, -8, 0, 8), k(1, -8, 0, 8)))
			.addAnimation("sol_bacak", don(k(0, 8, 0, -8), k(1, 8, 0, -8)))
			.build());
}

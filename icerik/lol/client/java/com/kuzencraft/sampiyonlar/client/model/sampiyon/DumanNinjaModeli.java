package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.DumanNinja;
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
 * Duman Ninja (Akali; özgün tasarım): tepede topuzlu, arkada uzun at kuyruğu saçlı suikastçı; burnuna kadar çekili koyu mor
 * yüz örtüsü (yeşil dikiş), boynunda arkaya savrulan yeşil atkı, belde mor kuşak ve yanda sarkan kuşak ucu, bilek ve
 * baldırlarda sargı; sağ elde orak biçimli kama, sol elde ters tutulan kunai. Doku ve silahlar
 * {@code araclar/model/duman_ninja.py} (128x64 ek parça, 64x64 kama / kunai), skin {@code araclar/skin/duman_ninja.py}.
 * <ul>
 *   <li><b>Silah</b>: ana elde {@code duman_ninja} (kama), öbür elde {@code duman_ninja_sol} (kunai).</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #SAG_KAMA} / {@link #SOL_KAMA}; güçlü pasif vuruş {@link #KAMA_SAVURUS}
 *       ({@code ozel(ANIM_KAMA)}); Q {@link #BES_BICAK}; W {@link #DUMAN_BOMBASI}; E {@link #GERI_TAKLA}; E ikinci atılma ve
 *       R {@link #ATILIS}; geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(DumanNinja.class)
public final class DumanNinjaModeli extends ModelTanimi {
	/** Kama taşıyışı: kol yanda hafif önde, orak ağzı öne-aşağı. */
	public static final TasimaPozu TASIMA = new TasimaPozu("kama", -14, 10, 12, -24, 0, 0, null);

	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), DumanNinjaModeli::herKare);
		m.insanPozu(TASIMA);
		m.silah("duman_ninja");
		m.yanSilah("duman_ninja_sol");
		m.duzVurus(SAG_KAMA).sirayla(SOL_KAMA);
		m.yuva(0, BES_BICAK).onizleme(0.12F, 0.28F, 0.5F);
		m.yuva(1, DUMAN_BOMBASI).onizleme(0.15F, 0.32F, 0.6F);
		m.yuva(2, GERI_TAKLA).onizleme(0.2F, 0.4F, 0.65F);
		m.yuva(3, ATILIS).onizleme(0.1F, 0.3F, 0.55F);
		m.ozel(DumanNinja.ANIM_KAMA, KAMA_SAVURUS).onizleme(0.12F, 0.3F, 0.5F);
		m.ozel(DumanNinja.ANIM_E_ATILMA, ATILIS);
		m.ozel(DumanNinja.ANIM_R_IKINCI, ATILIS);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi duman_ninja.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Kafa: tepede saç kabuğu, ensede topuz; burnun altından çeneye yüz örtüsü (önü + yanlar)
		CubeListBuilder kafaKutu = CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 1, 9)                              // saç kabuğu
				.texOffs(36, 0).addBox(-4.3F, -4.2F, -4.4F, 8.6F, 4.4F, 5)                       // yüz örtüsü
				.texOffs(64, 0).addBox(-1.5F, -10.4F, 0.5F, 3, 2, 3);                            // topuz
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		// At kuyruğu: topuzun arkasından iner (herKare savurur)
		PartDefinition sac = kafa.addOrReplaceChild("sac", CubeListBuilder.create().texOffs(0, 10).addBox(-1.5F, 0, -1, 3, 9, 2),
				PartPose.offsetAndRotation(0, -9.2F, 3.6F, SAC_EGIM, 0, 0));
		sac.addOrReplaceChild("sac_uc", CubeListBuilder.create().texOffs(12, 10).addBox(-1, 0, -0.5F, 2, 6, 1),
				PartPose.offsetAndRotation(0, 8.6F, 0.1F, SAC_UC_EGIM, 0, 0));
		// Gövde: mor kuşak + yeşil toka; boyunda atkı (arkaya savrulan uç); sol kalçada sarkan kuşak ucu
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 26, true)
				.texOffs(40, 26).addBox(-4.4F, -0.6F, -2.6F, 8.8F, 2, 5.2F), PartPose.ZERO);   // atkı halkası
		PartDefinition atki = govde.addOrReplaceChild("atki", CubeListBuilder.create().texOffs(72, 26).addBox(-1.5F, 0, -0.5F, 3, 8, 1),
				PartPose.offsetAndRotation(1.2F, 0.6F, 2.7F, ATKI_EGIM, 0, 0.12F));
		atki.addOrReplaceChild("atki_uc", CubeListBuilder.create().texOffs(80, 26).addBox(-1.5F, 0, -0.5F, 3, 4, 1),
				PartPose.offsetAndRotation(0, 7.8F, 0, 0.15F, 0, 0));
		govde.addOrReplaceChild("kusak", CubeListBuilder.create().texOffs(88, 26).addBox(-1, 0, -0.5F, 2, 7, 1),
				PartPose.offsetAndRotation(3.4F, 11.5F, -2.3F, -0.05F, 0, -0.15F));
		for (boolean sol : new boolean[] {false, true}) {
			// bilek sargısı ve baldır sargısı
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", ayna(CubeListBuilder.create(), sol, 96, 26, -3.5F, 6.5F, -2.5F, 5, 3, 5), PartPose.ZERO);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", ayna(CubeListBuilder.create(), sol, 96, 40, -2.5F, 6.5F, -2.5F, 5, 4, 5), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	private static final float SAC_EGIM = 0.25F, SAC_UC_EGIM = 0.12F, ATKI_EGIM = 0.2F;

	/** Ortak parçalar + at kuyruğu ve atkı: yürürken arkaya savrulur, adımla dalgalanır. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		ModelPart kafa = kok.getChild("kafa");
		ModelPart sac = kafa.getChild("sac");
		ModelPart uc = sac.getChild("sac_uc");
		ModelPart atki = kok.getChild("govde").getChild("atki");
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float t = s.ageInTicks;
		sac.xRot = SAC_EGIM + 0.45F * yuru + Mth.sin(adim * 2) * 0.08F * yuru + Mth.sin(t * 0.07F) * 0.03F - Math.min(0, kafa.xRot) * 0.9F;
		sac.zRot = Mth.sin(adim) * 0.12F * yuru;
		uc.xRot = SAC_UC_EGIM + 0.3F * yuru + Mth.sin(adim * 2 - 0.9F) * 0.12F * yuru;
		atki.xRot = ATKI_EGIM + 0.7F * yuru + Mth.sin(adim * 2 + 0.5F) * 0.1F * yuru + Mth.sin(t * 0.09F) * 0.04F;
	}

	// --- Kendi klipleri (süreler duman_ninja.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -----------------------

	/** Sağ kama (düz vuruş): orak dışarıdan içe çapraz aşağı çekilir (0,25), sol kol karşı denge. */
	public static final Klip SAG_KAMA = Klip.ozel("sag_kama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -120, 30, 40), kd(0.25F, -56, -46, -4), k(0.45F, -48, -36, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, -60, 0, 0), k(0.25F, -80, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -30, 0, -16), k(0.25F, 12, 0, -12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, -2, -16, 0), kd(0.27F, 6, 18, 0), k(1, 0, 0, 0)))
			.build());

	/** Sol kama (düz vuruş): ters tutulan kunaiyle yukarıdan saplama (0,25), sağ kol geride. */
	public static final Klip SOL_KAMA = Klip.ozel("sol_kama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -150, -20, -24), kd(0.25F, -64, 34, 4), k(0.45F, -54, 28, 4), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -10, 0, 20), k(0.25F, 18, 0, 16), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, -4, 18, 0), kd(0.27F, 8, -20, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.25F, -14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Kama savuruşu (güçlü pasif vuruş): ileri sıçrayıp orağı baş üstünden geniş yayla indirir (0,3). */
	public static final Klip KAMA_SAVURUS = Klip.ozel("kama_savurus", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, -170, 10, 30), kd(0.3F, -40, -30, -10), k(0.5F, -30, -24, -6), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.14F, -40, 0, 0), k(0.3F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, -40, 0, -40), k(0.3F, 30, 0, -24), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.14F, -10, -10, 0), kd(0.3F, 18, 8, 0), k(0.55F, 10, 4, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.14F, 0, 1.5F, 0), p(0.3F, 0, -1, -1.5F), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 20, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Beş bıçak (Q): iki kol göğüste çaprazlanır, yelpaze gibi öne açılır (0,25), gövde öne yaslanır. */
	public static final Klip BES_BICAK = Klip.ozel("bes_bicak", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -70, -60, 0), kd(0.25F, -88, 36, 6), k(0.55F, -84, 30, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -70, 60, 0), kd(0.25F, -88, -36, -6), k(0.55F, -84, -30, -6), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, -40, 0, 0), k(0.25F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, -4, 0, 0), kd(0.25F, 10, 0, 0), k(0.6F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.25F, -22, 0, 0), k(0.6F, -18, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Duman bombası (W): çömelip sağ eliyle bombayı önündeki yere çarpar (0,3), sol kol yüzünü örter. */
	public static final Klip DUMAN_BOMBASI = Klip.ozel("duman_bombasi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -150, 0, 10), kd(0.3F, -30, 0, 6), k(0.6F, -24, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -110, 40, 0), k(0.7F, -106, 36, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, 0), p(0.3F, 0, -3, 0), p(0.7F, 0, -2.5F, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, 22, 0, 0), k(0.7F, 18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -50, 0, 10), k(0.7F, -44, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 36, 0, -10), k(0.7F, 30, 0, -8), k(1, 0, 0, 0)))
			.build());

	/** Geri takla (E): kunai fırlatıp (0,15) arkaya tam takla atar (0,2-0,7), çömelerek iner. */
	public static final Klip GERI_TAKLA = Klip.ozel("geri_takla", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.08F, -100, -40, 0), kd(0.15F, -90, 20, 0), k(0.4F, -150, 0, -30), k(0.8F, -40, 0, -20), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -150, 0, 30), k(0.6F, -150, 0, 30), k(0.8F, -40, 0, 20), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), kd(0.18F, -10, 0, 0), kd(0.7F, -370, 0, 0), k(0.85F, -360, 0, 0), k(1, -360, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.18F, 0, 0, 0), p(0.3F, 0, 20, 0), p(0.45F, 0, 35, 0), p(0.6F, 0, 11, 0), p(0.7F, 0, 1, 0), p(0.8F, 0, -2.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -80, 0, 0), k(0.6F, -80, 0, 0), k(0.8F, -40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, -80, 0, 0), k(0.6F, -80, 0, 0), k(0.8F, 20, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Atılış (E ikinci, R): öne eğik, kama geride, kunai önde; atılış boyunca alçak durur, sonunda çapraz kesik (0,55). */
	public static final Klip ATILIS = Klip.ozel("atilis", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, 26, 0, 0), k(0.45F, 26, 0, 0), kd(0.55F, 10, 20, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.1F, 0, -2, 0), p(0.45F, 0, -2, 0), p(0.7F, 0, -0.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, 40, 0, 30), k(0.45F, 44, 0, 34), kd(0.55F, -80, -50, 0), k(0.75F, -60, -40, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -80, 10, -10), k(0.45F, -84, 10, -10), k(0.55F, 20, 0, -20), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.1F, -20, 0, 0), k(0.55F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.1F, -46, 0, 0), k(0.45F, -46, 0, 0), k(0.7F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.1F, 40, 0, 0), k(0.45F, 40, 0, 0), k(0.7F, 16, 0, 0), k(1, 0, 0, 0)))
			.build());
}

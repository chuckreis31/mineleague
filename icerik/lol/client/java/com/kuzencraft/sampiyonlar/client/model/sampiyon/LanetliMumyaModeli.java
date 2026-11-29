package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.LanetliMumya;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.MinikIskelet;
import com.kuzencraft.sampiyonlar.client.model.MinikModel;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.NesneParcalari;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * Lanetli Mumya (minik): baştan ayağa krem sargılı, tıknaz, hüzünlü ufaklık. Ortak minik iskelet + başı çapraz saran iki
 * sargı katı, gözlerin hizasında koyu bant ve içinde parlayan yeşil gözler (birinin altında gözyaşı), göğüste çapraz sargı,
 * belde kalın kuşak sargısı, öne çıkık göbek, bileklerde ve dizlerde sargı halkaları; başın yanından, sağ bilekten ve belden
 * sarkan, yürürken savrulan sargı uçları. Elde bir şey taşımaz; Q'da boş elde sargı yumağı belirir.
 * Doku {@code araclar/model/lanetli_mumya.py} (2 kat çözünürlük).
 * <p>Klipler (süreleri {@code lol/sampiyonlar/lanetli_mumya.json → mcKlipSuresi}; düz vuruşta süre saldırı aralığından):
 * <ul>
 *   <li>{@link #TOKAT} düz vuruş: kolunu başının üstüne kaldırıp öne-aşağı şaplatır (%20).</li>
 *   <li>{@link #SARGI_ATMA} Q: elinde beliren sargı yumağını omzunun üstünden fırlatır (%18), sonra çekilir gibi öne uzanır.</li>
 *   <li>{@link #HICKIRIK} W: omuzları düşer, öne kapanır, hıçkırarak titrer.</li>
 *   <li>{@link #TEPINME} E: sıçrayıp iki ayağını ve iki kolunu yere vurur (%15), bir kez daha tepinir.</li>
 *   <li>{@link #ACILARAK_HAYKIRMA} R: kendine kapanıp büzülür (%15), %25'te kollarını ve başını iki yana-yukarı açarak patlar.</li>
 *   <li>{@link #DIZ_SARILMA} geri çağırma (döngülü): oturup dizlerine sarılır, başı dizlerinde, omuzları sarsılır.</li>
 * </ul>
 * Sürekli hareket ({@link Govde}): üç sargı ucu yerçekimine göre sarkar, yürürken arkaya savrulur ve sallanır. Biçim
 * değiştiren yetenek yok (W açık / kapalı yalnız sunucu efekti).
 */
@ModelSahibi(LanetliMumya.class)
public final class LanetliMumyaModeli extends ModelTanimi {
	/** Konum ofsetleri minikte {@link MinikIskelet#KONUM_OLCEGI} ile küçülür: piksel yazmak için bu çarpanla yaz. */
	private static final float PX = 1 / MinikIskelet.KONUM_OLCEGI;

	@Override
	public void kur(ModelKurucu k) {
		k.minik(ag(), Govde::new).boy(1.25F).birinciSahisKolu(MinikIskelet.birinciSahisKolu());
		k.duzVurus(TOKAT).onizleme(0.12F, 0.2F, 0.4F);
		k.yuva(0, SARGI_ATMA).onizleme(0.1F, 0.18F, 0.45F);
		k.yuva(1, HICKIRIK).onizleme(0.2F, 0.35F, 0.55F);
		k.yuva(2, TEPINME).onizleme(0.08F, 0.15F, 0.4F);
		k.yuva(3, ACILARAK_HAYKIRMA).onizleme(0.15F, 0.25F, 0.5F);
		k.geriCagirma(DIZ_SARILMA);
	}

	// --- Ağ -------------------------------------------------------------------------------------------------------------

	static MeshDefinition ag() {
		MeshDefinition ag = MinikIskelet.govde();
		PartDefinition kok = ag.getRoot();
		PartDefinition kafa = kok.getChild("kafa");
		// Başı çapraz saran iki sargı katı (üstü / altı açık halka): alında sağa, çenede sola yatık
		kafa.addOrReplaceChild("alin_sargisi", CubeListBuilder.create().texOffs(64, 4).addBox(-4.5F, -1, -4, 9, 1.5F, 8, new CubeDeformation(0.3F)),
				PartPose.offsetAndRotation(0, -6.9F, 0, 0, 0, 0.12F));
		kafa.addOrReplaceChild("cene_sargisi", CubeListBuilder.create().texOffs(64, 14).addBox(-4.5F, -0.5F, -4, 9, 1, 8, new CubeDeformation(0.25F)),
				PartPose.offsetAndRotation(0, -1.2F, 0, 0, 0, -0.1F));
		serit(kafa, "bas_sargi", -4.9F, -6.6F, 1.6F, 0.15F, 0.25F);
		MinikIskelet.kapaklar(kafa, 64, 0);

		PartDefinition govde = kok.getChild("govde");
		// Göğüste çapraz sargı, belde kalın kuşak, önde göbek; belden sarkan uç
		govde.addOrReplaceChild("gogus_sargisi", CubeListBuilder.create().texOffs(64, 24).addBox(-4, -0.6F, -2.5F, 8, 1.2F, 5, new CubeDeformation(0.2F)),
				PartPose.offsetAndRotation(0, 2.6F, 0, 0, 0, 0.5F));
		govde.addOrReplaceChild("kusak", CubeListBuilder.create().texOffs(98, 0).addBox(-3.5F, 4.6F, -2, 7, 1.5F, 4, new CubeDeformation(0.35F)), PartPose.ZERO);
		govde.addOrReplaceChild("gobek", CubeListBuilder.create().texOffs(98, 6).addBox(-3, 2.2F, -2.7F, 6, 4, 1), PartPose.ZERO);
		serit(govde, "bel_sargi", 2.6F, 5.7F, -2.5F, -0.2F, -0.15F);
		// Bileklerde ve dizlerde sargı halkaları; sağ bilekten sarkan uç
		for (boolean sol : new boolean[] {false, true}) {
			String yan = sol ? "sol" : "sag";
			PartDefinition kol = kok.getChild(yan + "_kol");
			kol.addOrReplaceChild(yan + "_bilek", (sol ? CubeListBuilder.create().mirror() : CubeListBuilder.create()).texOffs(114, 6)
					.addBox(sol ? 0 : -2, 2.4F, -1, 2, 1, 2, new CubeDeformation(0.3F)), PartPose.ZERO);
			kok.getChild(yan + "_bacak").addOrReplaceChild(yan + "_diz", (sol ? CubeListBuilder.create().mirror() : CubeListBuilder.create()).texOffs(98, 12)
					.addBox(-1.5F, 1.2F, -1.5F, 3, 1, 3, new CubeDeformation(0.25F)), PartPose.ZERO);
		}
		serit(kok.getChild("sag_kol"), "kol_sargi", -1.3F, 3.2F, 1.1F, 0.2F, 0.1F);

		// Q: boş elde sargı yumağı ve ucundan sarkan şerit (klipte görünür)
		MinikIskelet.elde(kok, "yumak", b -> NesneParcalari.kure(b, 0, 32, 10, 32, 18, 32, 3, 2)
				.texOffs(72, 0).addBox(-0.75F, 1, -0.25F, 1.5F, 3, 0.5F), PartPose.offset(MinikIskelet.EL_X, MinikIskelet.EL_Y + 0.8F, 0));
		return ag;
	}

	/** Sarkan iki parçalı sargı ucu ({@code ad}, {@code ad + "2"}): 1,5x3x0,5 şerit (72, 0). */
	private static void serit(PartDefinition ebeveyn, String ad, float x, float y, float z, float xRot, float zRot) {
		PartDefinition s1 = ebeveyn.addOrReplaceChild(ad, CubeListBuilder.create().texOffs(72, 0).addBox(-0.75F, 0, -0.25F, 1.5F, 3, 0.5F),
				PartPose.offsetAndRotation(x, y, z, xRot, 0, zRot));
		s1.addOrReplaceChild(ad + "2", CubeListBuilder.create().texOffs(72, 0).addBox(-0.75F, 0, -0.25F, 1.5F, 3, 0.5F),
				PartPose.offsetAndRotation(0, 2.8F, 0, 0.1F, 0, 0.05F));
	}

	// --- Klipler (çizelge 0..1; süre veriden) ---------------------------------------------------------------------------

	/** Düz vuruş: kolunu başının üstüne kaldırıp geriye yaslanır (%12), öne-aşağı şaplatır (%20), boş kol savrulur. */
	public static final Klip TOKAT = Klip.ozel("tokat", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -175, 0, 14), kd(0.2F, -40, 0, -4), k(0.4F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -20, 0, -30), k(0.2F, 30, 0, -20), k(0.45F, 10, 0, -10), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, -12, 14, 0), kd(0.2F, 18, -10, 0), k(0.45F, 8, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, -10, -8, 0), k(0.2F, 10, 6, 0), k(0.5F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, 10, 0, 0), k(0.2F, -24, 0, 0), k(0.5F, -6, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Q: boş elde sargı yumağı belirir, kolu arkaya kurar (%8), omzunun üstünden fırlatır (%18), sonra sargıyla çekiliyormuş
	 * gibi iki kolu önde, öne kapanık uzanır (%30-60), toparlanır.
	 */
	public static final Klip SARGI_ATMA = Klip.ozel("sargi_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.08F, -150, 0, 20), kd(0.18F, -95, 0, 0), k(0.3F, -100, 0, 0), k(0.6F, -95, 0, 0),
					k(0.85F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.08F, -40, 0, -20), k(0.18F, 20, 0, -12), k(0.3F, -100, 0, 0), k(0.6F, -95, 0, 0),
					k(0.85F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.08F, -10, 20, 0), kd(0.18F, 12, -10, 0), k(0.3F, 26, 0, 0), k(0.6F, 24, 0, 0), k(0.85F, 2, 0, 0),
					k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.3F, 0, 0.8F * PX, -1 * PX), p(0.6F, 0, 0.8F * PX, -1 * PX), p(0.85F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.08F, -6, -14, 0), k(0.18F, 4, 8, 0), k(0.3F, -24, 0, 0), k(0.6F, -22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.18F, -14, 0, 0), k(0.3F, 34, 0, 0), k(0.6F, 30, 0, 0), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.18F, 10, 0, 0), k(0.3F, 46, 0, 0), k(0.6F, 42, 0, 0), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** W: omuzları düşer, öne kapanır (%20), hıçkırarak sarsılır (%25-65), toparlanır. */
	public static final Klip HICKIRIK = Klip.ozel("hickirik", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 14, 0, 0), k(0.3F, 10, 0, 3), k(0.4F, 15, 0, -3), k(0.5F, 10, 0, 3), k(0.6F, 15, 0, -3),
					k(0.8F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -0.5F * PX, 0), p(0.3F, 0, -0.2F * PX, 0), p(0.4F, 0, -0.6F * PX, 0), p(0.5F, 0, -0.2F * PX, 0),
					p(0.6F, 0, -0.6F * PX, 0), p(0.8F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 24, 0, 0), k(0.3F, 18, 0, 6), k(0.4F, 26, 0, -6), k(0.5F, 18, 0, 6), k(0.6F, 26, 0, -6),
					k(0.8F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -25, 18, -6), k(0.4F, -32, 18, -6), k(0.6F, -25, 18, -6), k(0.8F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -25, -18, 6), k(0.4F, -32, -18, 6), k(0.6F, -25, -18, 6), k(0.8F, -6, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** E: çömelip sıçrar (%8), iki ayağını ve iki kolunu yere vurur (%15), bir kez daha tepinir (%35), toparlanır. */
	public static final Klip TEPINME = Klip.ozel("tepinme", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.08F, 0, 1.6F * PX, 0), pd(0.15F, 0, -0.8F * PX, 0), p(0.25F, 0, 0.8F * PX, 0), pd(0.35F, 0, -0.6F * PX, 0),
					p(0.55F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.08F, -10, 0, 0), kd(0.15F, 16, 0, 0), k(0.25F, 0, 0, 6), kd(0.35F, 14, 0, -4), k(0.6F, 0, 0, 0),
					k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.08F, -170, 0, 20), kd(0.15F, -30, 0, 30), k(0.25F, -150, 0, 20), kd(0.35F, -30, 0, 26), k(0.6F, -10, 0, 6),
					k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.08F, -170, 0, -20), kd(0.15F, -30, 0, -30), k(0.25F, -150, 0, -20), kd(0.35F, -30, 0, -26),
					k(0.6F, -10, 0, -6), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.08F, -16, 0, 0), k(0.15F, 14, 0, 0), k(0.25F, -10, 0, 8), k(0.35F, 12, 0, -6), k(0.6F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.08F, -30, 0, 8), k(0.15F, 0, 0, 10), k(0.25F, -40, 0, 6), k(0.35F, 0, 0, 8), k(0.6F, 0, 0, 0),
					k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.08F, -30, 0, -8), k(0.15F, 0, 0, -10), k(0.25F, 0, 0, -6), k(0.35F, -10, 0, -8), k(0.6F, 0, 0, 0),
					k(1, 0, 0, 0)))
			.build());

	/**
	 * R: kollarını göğsünde kavuşturup büzülür (%15), %25'te kollarını ve başını iki yana-yukarı açarak patlar (haykırış),
	 * öyle kalır, toparlanır.
	 */
	public static final Klip ACILARAK_HAYKIRMA = Klip.ozel("acilarak_haykirma", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, -1.2F * PX, 0), p(0.25F, 0, 1.2F * PX, 0), p(0.4F, 0, 0.6F * PX, 0), p(0.6F, 0, 0, 0),
					p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 18, 0, 0), kd(0.25F, -14, 0, 0), k(0.6F, -10, 0, 0), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -60, 40, -30), kd(0.25F, -150, 0, 60), k(0.6F, -145, 0, 55), k(0.85F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -60, -40, 30), kd(0.25F, -150, 0, -60), k(0.6F, -145, 0, -55), k(0.85F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 24, 0, 0), kd(0.25F, -30, 0, 0), k(0.6F, -26, 0, 0), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -30, 0, 0), k(0.25F, 0, 0, 16), k(0.6F, 0, 0, 14), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, -30, 0, 0), k(0.25F, 0, 0, -16), k(0.6F, 0, 0, -14), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Geri çağırma (döngülü): oturup dizlerine sarılır, başı dizlerinde, omuzları hıçkırıkla sarsılır; gözler kapalı. */
	public static final Klip DIZ_SARILMA = Klip.ozel("diz_sarilma", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, tasi(p(0, 0, -2.4F * PX, 0), p(1, 0, -2.4F * PX, 0)))
			.addAnimation(Klip.KOK, don(k(0, 10, 0, 0), k(0.25F, 13, 0, 2), k(0.5F, 10, 0, 0), k(0.75F, 13, 0, -2), k(1, 10, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, -100, 10, 0), k(1, -100, 10, 0)))
			.addAnimation("sol_bacak", don(k(0, -100, -10, 0), k(1, -100, -10, 0)))
			.addAnimation("sag_kol", don(k(0, -70, 30, 0), k(0.25F, -74, 30, 0), k(0.5F, -70, 30, 0), k(0.75F, -74, 30, 0), k(1, -70, 30, 0)))
			.addAnimation("sol_kol", don(k(0, -70, -30, 0), k(0.25F, -74, -30, 0), k(0.5F, -70, -30, 0), k(0.75F, -74, -30, 0), k(1, -70, -30, 0)))
			.addAnimation("kafa", don(k(0, 26, 0, 4), k(0.25F, 30, 0, 0), k(0.5F, 26, 0, -4), k(0.75F, 30, 0, 0), k(1, 26, 0, 4)))
			.build());

	// --- Sürekli hareket ------------------------------------------------------------------------------------------------

	/** Sargı uçları sarkar ve savrulur; Q'da elde yumak; geri çağırmada gözler kapalı. */
	static final class Govde extends MinikModel {
		private final ModelPart[] bas = new ModelPart[2], bel = new ModelPart[2], kol = new ModelPart[2];

		Govde(ModelPart kok) {
			super(kok);
			bas[0] = kafa.getChild("bas_sargi");
			bas[1] = bas[0].getChild("bas_sargi2");
			bel[0] = govde.getChild("bel_sargi");
			bel[1] = bel[0].getChild("bel_sargi2");
			kol[0] = sagKol.getChild("kol_sargi");
			kol[1] = kol[0].getChild("kol_sargi2");
			eldeGoster("yumak", SARGI_ATMA, 0, 0.18F).anaElde();
		}

		@Override
		protected void minikPoz(AvatarRenderState s) {
			sarkit(bas, kafa, s, 0, 1);
			sarkit(bel, govde, s, 1.3F, -1);
			sarkit(kol, sagKol, s, 2.1F, 1);
		}

		@Override
		protected boolean gozlerKapali(AvatarRenderState s) {
			return ((SampiyonRenderState) s).sampiyonlar$klip() == DIZ_SARILMA;
		}
	}
}

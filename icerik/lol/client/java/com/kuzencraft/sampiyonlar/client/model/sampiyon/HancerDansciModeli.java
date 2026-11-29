package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.HancerDansci;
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
 * Hançer Dansçısı: uzun kızıl saçlı, sol gözü yara izli suikastçı; kara deri giysi, göğüste çapraz kızıl kayışlar, altın
 * tokalı kızıl kemer ve iki kalçada yedek hançer kını, solda tek deri omuzluk, diz boyu çizme; iki elde hançer (sağda düz,
 * solda ters tutuş). Doku ve hançerler {@code araclar/model/hancer_dansci.py} (128x64 ek parça, 64x64 hançer ×2), skin
 * {@code araclar/skin/hancer_dansci.py}.
 * <ul>
 *   <li><b>Silah</b>: ana elde {@code hancer_dansci}, öbür elde {@code hancer_dansci_sol} (aynı hançer, ters tutuş).</li>
 *   <li><b>Taşıma</b> {@link #TASIMA}: hançer yanda, uç öne; sol kol yarım salınır.</li>
 *   <li><b>Klipler</b> (hançer: kısa ve çok hızlı): düz vuruş sırayla {@link #SAG_KESIS} / {@link #SOL_KESIS} /
 *       {@link Klipler#SAPLAMA}; Q {@link #YANDAN_ATIS}; W {@link #HAVAYA_ATIS}; E {@link #BELIRIS_KESIS}; R
 *       {@link #BICAK_KASIRGASI} (döngülü, kanal süresince; bozulunca sunucu keser); yerdeki hançeri alınca dönerek kesiş
 *       {@link #HANCER_DONUSU} ({@code ozel(0)}, sunucuda {@code HancerDansci.ANIM_DONUS}); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(HancerDansci.class)
public final class HancerDansciModeli extends ModelTanimi {
	/** Hançer taşıyışı: kol yanda hafif önde ve dışa açık, kısa namlu öne-aşağı. */
	public static final TasimaPozu TASIMA = new TasimaPozu("hancer", -16, 8, 10, -20, 0, 0, null);

	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), HancerDansciModeli::herKare);
		m.insanPozu(TASIMA);
		m.silah("hancer_dansci");
		m.yanSilah("hancer_dansci_sol");
		m.duzVurus(SAG_KESIS).sirayla(SOL_KESIS, Klipler.SAPLAMA);
		m.yuva(0, YANDAN_ATIS).onizleme(0.15F, 0.3F, 0.55F);
		m.yuva(1, HAVAYA_ATIS).onizleme(0.15F, 0.3F, 0.55F);
		m.yuva(2, BELIRIS_KESIS).onizleme(0.12F, 0.3F, 0.55F);
		m.yuva(3, BICAK_KASIRGASI).toplam("sure");
		m.geriCagirma(Klipler.DIZ_COKME);
		m.ozel(HancerDansci.ANIM_DONUS, HANCER_DONUSU).onizleme(0.1F, 0.25F, 0.45F);
	}

	/** Ek parçalar (doku yerleşimi hancer_dansci.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Saç: tepede ince kabuk, iki yanda yüzü çerçeveleyen perçem, arkada omuz altına inen dalgalı kütle (herKare savurur)
		CubeListBuilder kafaKutu = CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 1, 9);
		ayna(kafaKutu, false, 36, 0, -5, -7.6F, -4.6F, 1, 8, 3);
		ayna(kafaKutu, true, 44, 0, -5, -7.6F, -4.6F, 1, 8, 3);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		PartDefinition sac = kafa.addOrReplaceChild("sac", CubeListBuilder.create().texOffs(0, 10).addBox(-4.5F, 0, -1, 9, 10, 2),
				PartPose.offsetAndRotation(0, -8, 4.3F, SAC_EGIM, 0, 0));
		sac.addOrReplaceChild("sac_uc", CubeListBuilder.create().texOffs(52, 0).addBox(-3.5F, 0, -0.5F, 7, 5, 1),
				PartPose.offsetAndRotation(0, 9.6F, 0.2F, SAC_UC_EGIM, 0, 0));
		// Gövde: kızıl kemer + altın toka, göğüste çapraz iki kayış, iki kalçada yedek hançer (kın + sap)
		CubeListBuilder govdeKutu = kemer(CubeListBuilder.create(), 0, 26, true);
		PartDefinition govde = kok.addOrReplaceChild("govde", govdeKutu, PartPose.ZERO);
		govde.addOrReplaceChild("kayis_sag", CubeListBuilder.create().texOffs(40, 26).addBox(-0.5F, -6, -0.5F, 1, 12, 1),
				PartPose.offsetAndRotation(0, 4.5F, -2.45F, 0, 0, -0.6F));
		govde.addOrReplaceChild("kayis_sol", CubeListBuilder.create().texOffs(44, 26).addBox(-0.5F, -6, -0.5F, 1, 12, 1),
				PartPose.offsetAndRotation(0, 4.5F, -2.55F, 0, 0, 0.6F));
		for (boolean sol : new boolean[] {false, true}) {
			// kın kalçanın yanında, ucu arkaya-aşağı eğik; sapı yukarı-öne
			PartDefinition kin = govde.addOrReplaceChild(sol ? "kin_sol" : "kin_sag", CubeListBuilder.create().mirror(sol)
					.texOffs(48, 26).addBox(-0.5F, 0, -1, 1, 5, 2)
					.texOffs(56, 26).addBox(-0.5F, -3, -0.5F, 1, 3, 1)
					.texOffs(60, 26).addBox(-1, -0.6F, -1.5F, 2, 1, 3), PartPose.offsetAndRotation(sol ? 4.7F : -4.7F, 9, 0.4F, 0.5F, 0, sol ? -0.12F : 0.12F));
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol",
					ayna(CubeListBuilder.create(), sol, 70, 26, -3.5F, 7.5F, -2.5F, 5, 2, 5), PartPose.ZERO);   // deri bilek kaftanı
			if (sol) omuzluk(kol, true, 70, 34, 1, false);                    // solda tek deri omuzluk
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", ayna(CubeListBuilder.create(), sol, 90, 26, -2.5F, 5.5F, -2.5F, 5, 2, 5), PartPose.ZERO); // çizme ağzı
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	private static final float SAC_EGIM = 0.12F, SAC_UC_EGIM = 0.1F;

	/** Ortak parçalar + saç: yürürken arkaya savrulur, adımla dalgalanır; kafa öne eğilince sarkık kalır. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		ModelPart kafa = kok.getChild("kafa");
		ModelPart sac = kafa.getChild("sac");
		ModelPart uc = sac.getChild("sac_uc");
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float t = s.ageInTicks;
		sac.xRot = SAC_EGIM + 0.3F * yuru + Mth.sin(adim * 2) * 0.05F * yuru + Mth.sin(t * 0.06F) * 0.02F - Math.min(0, kafa.xRot) * 0.9F;
		uc.xRot = SAC_UC_EGIM + 0.25F * yuru + Mth.sin(adim * 2 - 0.9F) * 0.1F * yuru + Mth.sin(t * 0.08F) * 0.03F;
		uc.zRot = Mth.sin(adim) * 0.08F * yuru;
	}

	// --- Kendi klipleri (süreler hancer_dansci.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -------------------

	/** Sağ kesiş (düz vuruş): sağ hançer dışarıdan içe yatay çok kısa kesik (0,25), sol kol karşı denge. */
	public static final Klip SAG_KESIS = Klip.ozel("sag_kesis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -60, 40, 40), kd(0.25F, -76, -50, 0), k(0.45F, -60, -40, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, -70, 0, 0), k(0.25F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -30, 0, -20), k(0.25F, 10, 0, -10), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 0, -16, 0), kd(0.27F, 4, 18, 0), k(1, 0, 0, 0)))
			.build());

	/** Sol kesiş (düz vuruş): ters tutuşlu sol hançerle sağdan sola değil, yukarıdan çapraz aşağı yumruk gibi iniş (0,25). */
	public static final Klip SOL_KESIS = Klip.ozel("sol_kesis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -150, -20, -24), kd(0.25F, -60, 36, 4), k(0.45F, -50, 30, 4), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -10, 0, 20), k(0.25F, 16, 0, 16), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, -4, 18, 0), kd(0.27F, 8, -20, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.25F, -14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Yandan atış (Q, 0,4 sn): hançeri sol kalça önüne çeker, bilekten yatay savurup bırakır (0,3), kol hedefte kalır. */
	public static final Klip YANDAN_ATIS = Klip.ozel("yandan_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -40, -64, 0), kd(0.3F, -84, 30, 10), k(0.55F, -80, 24, 8), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -40, 0, 0), k(0.3F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, 26, 0), kd(0.3F, 4, -16, 0), k(0.6F, 2, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -50, 0, -10), k(0.3F, 20, 0, -18), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 0, -16, 0), k(0.3F, 0, 10, 0), k(1, 0, 0, 0)))
			.build());

	/** Havaya atış (W, 0,5 sn): dizleri kırıp sağ hançeri baş üstüne fırlatır (0,3), başı yukarı bakar, sol kol yana açık. */
	public static final Klip HAVAYA_ATIS = Klip.ozel("havaya_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 20, 0, 10), kd(0.3F, -170, -10, 10), k(0.55F, -160, -10, 8), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -60, 0, 0), k(0.3F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -40, 0, 0), k(0.6F, -36, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -20, 0, -60), k(0.6F, -16, 0, -50), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, -1.5F, 0), p(0.3F, 0, 1.5F, 0), p(0.5F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 8, 0, 0), k(0.3F, -10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Beliriş kesişi (E, 0,45 sn): ışınlandığı yerde çömelik belirir, iki hançer geride yana açık (0-0,12); iki kol önünde
	 * çapraz kesişir (0,25), toparlanma.
	 */
	public static final Klip BELIRIS_KESIS = Klip.ozel("beliris_kesis", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.08F, 0, -3, 0), p(0.25F, 0, -1.5F, 0), p(0.6F, 0, -1, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.08F, 22, 0, 0), k(0.25F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, 30, 0, 70), kd(0.25F, -84, -60, 0), k(0.55F, -70, -50, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, 30, 0, -70), kd(0.25F, -84, 60, 0), k(0.55F, -70, 50, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.1F, -86, 0, 0), k(0.25F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.08F, -40, 0, 14), k(0.6F, -20, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.08F, 30, 0, -14), k(0.6F, 14, 0, -8), k(1, 0, 0, 0)))
			.build());

	/**
	 * Bıçak kasırgası (R, döngülü, bir tur): çömelik, kollar yana açık, bütün gövde bir tam tur döner; kollar sırayla
	 * aşağı-yukarı savrulur (her yöne fırlatılan hançerler). Kanal süresince döner, kesilince sunucu durdurur.
	 */
	public static final Klip BICAK_KASIRGASI = Klip.ozel("bicak_kasirgasi", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, don(kd(0, 8, 0, 0), kd(1, 8, -360, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, -2, 0), p(0.5F, 0, -2.5F, 0), p(1, 0, -2, 0)))
			.addAnimation("sag_kol", don(k(0, -20, 0, 84), k(0.25F, -40, 0, 70), k(0.5F, -10, 0, 96), k(0.75F, -40, 0, 70), k(1, -20, 0, 84)))
			.addAnimation("sol_kol", don(k(0, -30, 0, -70), k(0.25F, -10, 0, -96), k(0.5F, -40, 0, -70), k(0.75F, -10, 0, -96), k(1, -30, 0, -70)))
			.addAnimation(Klip.SILAH, don(k(0, -86, 0, 0), k(1, -86, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, -20, 0, 12), k(1, -20, 0, 12)))
			.addAnimation("sol_bacak", don(k(0, 16, 0, -12), k(1, 16, 0, -12)))
			.build());

	/** Hançer dönüşü (yerdeki hançeri alınca, 0,4 sn): iki kol yana açık, tek hızlı tur (0,05-0,3), toparlanma. */
	public static final Klip HANCER_DONUSU = Klip.ozel("hancer_donusu", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.05F, -10, 0, 86), k(0.32F, -10, 0, 86), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.05F, -10, 0, -86), k(0.32F, -10, 0, -86), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.05F, -86, 0, 0), k(0.32F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), kd(0.05F, 4, 0, 0), kd(0.3F, 4, -360, 0), k(0.5F, 0, -360, 0), k(1, 0, -360, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.05F, 0, -1.5F, 0), p(0.32F, 0, -1.5F, 0), p(1, 0, 0, 0)))
			.build());
}

package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.RuzgarKilici;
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
 * Rüzgar Kılıcı: yara izli gezgin; tepeden toplanmış, yürürken savrulan uzun at kuyruğu, lacivert kimono ve geniş paçalı
 * şalvar, krem bel bağı ve solda sarkan uçları, yalnız sağ omuzda kızıl lamel omuzluk ve onu tutan göğüs ipi; elde tek
 * ağızlı, hafif kavisli ince kılıç. Doku ve kılıç {@code araclar/model/ruzgar_kilici.py} (128x64 ek parça, 64x64 kılıç),
 * skin {@code araclar/skin/ruzgar_kilici.py}.
 * <ul>
 *   <li><b>Taşıma</b> {@link KilicUstasiModeli#TASIMA} (hafif tek el; {@link TasimaPozu#YAN_TEK_EL}'in cilalısı).</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #YATAY_KESIS} / {@link #YUKSELEN_KESIS} / {@link Klipler#KILIC_SAVURMA};
 *       Q {@link Klipler#SAPLAMA}, yük dolunca fırlatılan hortum {@link #GIRDAP_SAVURMA} ({@code ozel(0)}), atılırken
 *       dairesel kesiş {@link #DAIRE_KESIS} ({@code ozel(1)}; sunucuda {@code RuzgarKilici.ANIM_*}); W {@link #EL_ITME};
 *       E {@link #SUZULME}; R {@link #HAVADA_KESIS}; geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(RuzgarKilici.class)
public final class RuzgarKiliciModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), RuzgarKiliciModeli::herKare);
		m.insanPozu(KilicUstasiModeli.TASIMA);
		m.silah("ruzgar_kilici");
		m.duzVurus(YATAY_KESIS).sirayla(YUKSELEN_KESIS, Klipler.KILIC_SAVURMA);
		m.yuva(0, Klipler.SAPLAMA);
		m.yuva(1, EL_ITME).onizleme(0.2F, 0.35F, 0.6F);
		m.yuva(2, SUZULME).onizleme(0.15F, 0.4F, 0.75F);
		m.yuva(3, HAVADA_KESIS).onizleme(0.2F, 0.4F, 0.62F);
		m.geriCagirma(Klipler.DIZ_COKME);
		m.ozel(RuzgarKilici.ANIM_HORTUM, GIRDAP_SAVURMA).onizleme(0.2F, 0.36F, 0.55F);
		m.ozel(RuzgarKilici.ANIM_DAIRE, DAIRE_KESIS).onizleme(0.12F, 0.25F, 0.4F);
	}

	/** Ek parçalar (doku yerleşimi ruzgar_kilici.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// At kuyruğu: tepenin arkasında bağ düğümü, ondan sarkan iki boğumlu kuyruk (herKare savurur)
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-1.5F, -8.6F, 2.6F, 3, 3, 2), PartPose.ZERO);   // bağ düğümü
		PartDefinition kuyruk = kafa.addOrReplaceChild("kuyruk", CubeListBuilder.create().texOffs(10, 0).addBox(-1.5F, 0, -1, 3, 7, 2),
				PartPose.offsetAndRotation(0, -6.6F, 4.2F, KUYRUK_EGIM, 0, 0));
		kuyruk.addOrReplaceChild("kuyruk_uc", CubeListBuilder.create().texOffs(20, 0).addBox(-1, 0, -0.5F, 2, 6, 1),
				PartPose.offsetAndRotation(0, 6.6F, 0, KUYRUK_UC_EGIM, 0, 0));
		// Gövde: bel bağı (krem kuşak, toka yerine düğüm), solda sarkan iki uç ("etek": öne çıkan bacakla açılır); göğüs ipi
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 12, true), PartPose.ZERO);
		govde.addOrReplaceChild("etek", CubeListBuilder.create().texOffs(36, 12).addBox(-1.5F, 0, -0.5F, 3, 7, 1),
				PartPose.offset(2.2F, 10, -2.7F));
		govde.addOrReplaceChild("ip", CubeListBuilder.create().texOffs(44, 12).addBox(-0.5F, -6.5F, -0.5F, 1, 13, 1),
				PartPose.offsetAndRotation(-0.4F, 5.2F, -2.45F, 0, 0, -0.66F));
		// Sağ omuz: kızıl lamel omuzluk (tek lam, kanatsız); sol kol çıplak sargılı (skin)
		PartDefinition sagKol = kok.addOrReplaceChild("sag_kol", CubeListBuilder.create(), PartPose.ZERO);
		omuzluk(sagKol, false, 60, 0, 1, false);
		kok.addOrReplaceChild("sol_kol", CubeListBuilder.create(), PartPose.ZERO);
		// Geniş paçalı şalvar: baldırda bacaktan taşan paça (iç yüzü bacak hizasında: iki paça birbirine girmez)
		for (boolean sol : new boolean[] {false, true}) {
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", ayna(CubeListBuilder.create(), sol, 0, 30, -3, 4.5F, -2.5F, 5, 6, 5), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	private static final float KUYRUK_EGIM = 0.42F, KUYRUK_UC_EGIM = -0.25F;

	/** Ortak parçalar + at kuyruğu: yürürken arkaya savrulur, adımla sallanır, nefesle hafif salınır; uç gecikmeli izler. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		ModelPart kafa = kok.getChild("kafa");
		ModelPart kuyruk = kafa.getChild("kuyruk");
		ModelPart uc = kuyruk.getChild("kuyruk_uc");
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float t = s.ageInTicks;
		// kafa öne eğilince kuyruk yerçekimiyle sarkık kalsın (kafanın eğiminin bir kısmını geri al)
		kuyruk.xRot = KUYRUK_EGIM + 0.45F * yuru + Mth.sin(adim * 2) * 0.08F * yuru + Mth.sin(t * 0.07F) * 0.03F - kafa.xRot * 0.6F;
		kuyruk.zRot = Mth.sin(adim) * 0.12F * yuru + Mth.sin(t * 0.05F) * 0.03F;
		uc.xRot = KUYRUK_UC_EGIM + 0.25F * yuru + Mth.sin(adim * 2 - 0.9F) * 0.12F * yuru + Mth.sin(t * 0.09F) * 0.04F;
		uc.zRot = Mth.sin(adim - 0.8F) * 0.1F * yuru;
	}

	// --- Kendi klipleri (süreler ruzgar_kilici.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -------------------

	/** Yatay kesiş (düz vuruş): kılıç sağ kalçadan bel hizasında sola süpürülür (0,32), gövde sağdan sola burulur. */
	public static final Klip YATAY_KESIS = Klip.ozel("yatay_kesis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.16F, -50, 40, 34), kd(0.32F, -72, -52, -4), k(0.5F, -56, -40, -2), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.16F, -20, 0, -10), k(0.32F, 14, 0, -12), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.16F, -76, 0, 0), k(0.32F, -86, 0, 0), k(0.5F, -76, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.16F, 0, -20, 0), kd(0.34F, 0, 22, 0), k(1, 0, 0, 0)))
			.build());

	/** Yükselen kesiş (düz vuruş): kılıç sol alttan sağ üste çekilir (0,3; kından çekiş gibi), gövde soldan sağa açılır. */
	public static final Klip YUKSELEN_KESIS = Klip.ozel("yukselen_kesis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -20, -50, -10), kd(0.3F, -150, 26, 36), k(0.5F, -130, 20, 28), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -80, 0, 0), k(0.3F, -40, 0, 0), k(0.5F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 6, 18, 0), kd(0.32F, -6, -18, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -40, 20, 0), k(0.32F, 10, 0, -16), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Girdap savurma (Q, yük dolu, 0,55 sn): kılıcı alçakta geriye kurar, gövde sağa burulur (0-0,2); kılıç alttan öne-yukarı
	 * savrulur, gövde sola açılıp öne eğilir (0,36: hortum çıkar), toparlanma.
	 */
	public static final Klip GIRDAP_SAVURMA = Klip.ozel("girdap_savurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 44, 30, 40), kd(0.36F, -150, -18, 10), k(0.55F, -136, -14, 8), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, -84, 0, 0), k(0.36F, -70, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 10, 40, 0), kd(0.36F, -4, -30, 0), k(0.55F, 0, -24, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -2, 0), p(0.36F, 0, 0.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -60, 0, -20), k(0.36F, 20, 0, -30), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, -20, 0, 10), k(0.5F, -14, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, 18, 0, -10), k(0.5F, 12, 0, -8), k(1, 0, 0, 0)))
			.build());

	/** Daire kesiş (atılırken Q, 0,4 sn): kollar yana açık, kılıç kolun uzantısı, çömelerek bir tam tur (0,05-0,3). */
	public static final Klip DAIRE_KESIS = Klip.ozel("daire_kesis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.06F, -16, 0, 80), k(0.36F, -16, 0, 80), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.06F, -10, 0, -60), k(0.36F, -10, 0, -60), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.06F, -86, 0, 0), k(0.36F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), kd(0.06F, 6, 0, 0), kd(0.32F, 6, -360, 0), k(0.6F, 0, -360, 0), k(1, 0, -360, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.06F, 0, -2.5F, 0), p(0.36F, 0, -2.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.06F, -30, 0, 14), k(0.36F, -30, 0, 14), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.06F, 20, 0, -14), k(0.36F, 20, 0, -14), k(1, 0, 0, 0)))
			.build());

	/** El itme (W, 0,5 sn): sol avuç öne itilir (0,2: rüzgar perdesi kalkar), kılıç sağda geride alçak, gövde öne yaslanır. */
	public static final Klip EL_ITME = Klip.ozel("el_itme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -40, 30, 0), kd(0.2F, -92, -6, 0), k(0.6F, -88, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.1F, 0, 0, 1.5F), p(0.2F, 0, 0, -2), p(0.6F, 0, 0, -1.5F), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 30, 0, 22), k(0.6F, 28, 0, 20), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, -60, 0, 0), k(0.6F, -56, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, -4, 12, 0), kd(0.2F, 8, -14, 0), k(0.6F, 6, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, -24, 0, 0), k(0.6F, -22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, 16, 0, 0), k(0.6F, 14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Süzülme (E atılışı, 0,45 sn): gövde öne yatar, kılıç geride yere paralel (kolun uzantısı), öbür kol geride, bacaklar
	 * uzun adım; varışta doğrulur.
	 */
	public static final Klip SUZULME = Klip.ozel("suzulme", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 26, 0, 0), k(0.75F, 24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, -1.5F, 0), p(0.75F, 0, -1.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 62, 0, 26), k(0.75F, 64, 0, 24), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -86, 0, 0), k(0.75F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, 50, 0, -20), k(0.75F, 52, 0, -18), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -24, 0, 0), k(0.75F, -22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -40, 0, 0), k(0.75F, -38, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, 36, 0, 0), k(0.75F, 34, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Havada kesiş (R, 1 sn): sıçrar, bacaklar toplanır, kılıç baş üstünde (0-0,2); havada iki hızlı aşağı kesik (0,3 ve
	 * 0,46), son kesikle iner (0,62), çömelip doğrulur.
	 */
	public static final Klip HAVADA_KESIS = Klip.ozel("havada_kesis", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, 8, 0), p(0.46F, 0, 9, 0), kd(0.62F, 0, -2.5F, 0), k(0.8F, 0, -1, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -10, 0, 0), k(0.3F, 12, 0, 0), k(0.38F, -4, 0, 0), k(0.46F, 14, 0, 0), k(0.62F, 18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -160, 10, 14), kd(0.3F, -40, -30, 0), k(0.38F, -150, 24, 20),
					kd(0.46F, -30, 20, 10), k(0.62F, -40, 10, 30), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, 20, 0, 0), k(0.3F, -40, 0, 0), k(0.38F, 10, 0, 0), k(0.46F, -50, 0, 0), k(0.62F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -120, 0, -30), k(0.46F, -20, 0, -40), k(0.62F, 10, 0, -50), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, -60, 0, 0), k(0.46F, -50, 0, 0), k(0.62F, -40, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, 30, 0, 0), k(0.46F, 20, 0, 0), k(0.62F, 30, 0, -8), k(1, 0, 0, 0)))
			.build());
}

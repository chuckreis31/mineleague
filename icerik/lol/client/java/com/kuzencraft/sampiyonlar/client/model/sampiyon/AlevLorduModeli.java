package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.AlevLordu;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.NesneParcalari;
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
 * Alev Lordu: bedeni yanan kömürden ateş ruhu; lav damarlı kara gövde ve yüz çatlakları, kor gözler (skin), başta yedi alev
 * dilinden taç (kor taban üstünde, ortası uzun), omuzlarda lav çatlaklı kaya parçası ve üstünden yükselen alev, alev saçan
 * eller (yumrukta kor halka + önkola yalayan üç alev dili), göğüste lav çatlaklı kaya, dizde kaya parçası; taçta ve ellerde
 * uçuşan kıvılcım. Silah yok. Doku {@code araclar/model/alev_lordu.py} (128x64), skin {@code araclar/skin/alev_lordu.py}.
 * <ul>
 *   <li><b>Canlanma</b>: her alev dili kendi fazında boy atar ve yalpalar (taban ve uçlar ayrı), yürürken geriye yatar;
 *       kıvılcımlar döner, titrer.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #SAG_FISKE} / {@link #SOL_FISKE} (iki elden sırayla alev fiskesi); Q
 *       {@link #ATES_ATMA} (omuz üstünden atış, 0,25 sn); W {@link #YERDEN_KALDIRMA} (avuçlar yerden göğe, 0,627 sn); E
 *       {@link #ISARET_PATLATMA} (sol el hedefi gösterir, sağ yumruk açılır); R {@link #IKI_ELLE_SAVURMA} (baş üstünde toplayıp
 *       öne savurma, 0,25 sn); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(AlevLordu.class)
public final class AlevLorduModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), AlevLorduModeli::herKare);
		m.duzVurus(SAG_FISKE).sirayla(SOL_FISKE);
		m.yuva(0, ATES_ATMA).onizleme(0.22F, 0.42F, 0.65F);
		m.yuva(1, YERDEN_KALDIRMA).onizleme(0.3F, 0.7F, 0.85F);
		m.yuva(2, ISARET_PATLATMA).onizleme(0.15F, 0.3F, 0.6F);
		m.yuva(3, IKI_ELLE_SAVURMA).onizleme(0.2F, 0.36F, 0.6F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Taç alev dilleri: ad, büyük mü, konum (x, z), dışa eğim (xRot, zRot). Başın tepesinde (y −8). */
	private static final Object[][] TAC = {
			{"alev_orta", true, 0F, 0.5F, 0F, 0F},
			{"alev_on_sag", false, -2.6F, -2.6F, -0.3F, -0.25F}, {"alev_on_sol", false, 2.6F, -2.6F, -0.3F, 0.25F},
			{"alev_sag", false, -3.4F, 0.6F, 0F, -0.4F}, {"alev_sol", false, 3.4F, 0.6F, 0F, 0.4F},
			{"alev_arka_sag", false, -2.2F, 3.2F, 0.35F, -0.2F}, {"alev_arka_sol", false, 2.2F, 3.2F, 0.35F, 0.2F},
	};
	/** El alevleri (önkol boyunca yukarı yalayan; kol kemiğine göre, sağ kol koordinatı): ad, x, z, xRot, zRot. */
	private static final Object[][] EL = {
			{"el_alev_dis", -3.4F, 0F, 0F, -0.3F}, {"el_alev_on", -1F, -2.4F, -0.3F, 0F}, {"el_alev_arka", -1F, 2.4F, 0.3F, 0F},
	};

	/** Ek parçalar (doku yerleşimi alev_lordu.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -8.5F, -4.5F, 9, 1, 9), PartPose.ZERO);
		for (Object[] a : TAC) {
			alev(kafa, (String) a[0], (Boolean) a[1], false, (Float) a[2], -8.2F, (Float) a[3], (Float) a[4], (Float) a[5]);
		}
		NesneParcalari.kivilcim(kafa, 76, 0, 2.5F, -15, 1);
		kok.addOrReplaceChild("govde", CubeListBuilder.create().texOffs(44, 10).addBox(-4.5F, 0.5F, -2.8F, 9, 5, 1), PartPose.ZERO);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol",
					ayna(CubeListBuilder.create(), sol, 24, 10, -3.5F, 8.5F, -2.5F, 5, 3, 5), PartPose.ZERO);
			// Omuzda kaya + yükselen alev (omuzluk adıyla: kol kalkınca karşı dönüş)
			PartDefinition omuz = kol.addOrReplaceChild("omuzluk", ayna(CubeListBuilder.create(), sol, 0, 10, -5, -3.5F, -3, 6, 4, 6), PartPose.ZERO);
			alev(omuz, "alev_omuz", true, sol, -2.2F, -3.3F, 0, 0, -0.2F);
			for (Object[] a : EL) {
				alev(kol, (String) a[0], false, sol, (Float) a[1], 9, (Float) a[2], (Float) a[3], (Float) a[4]);
			}
			NesneParcalari.kivilcim(kol, 76, 0, sol ? 1 : -1, 12.2F, -1.5F);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", ayna(CubeListBuilder.create(), sol, 64, 10, -1.5F, 3.5F, -3, 3, 3, 2), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/**
	 * Alev dili: taban (büyük 3x4x3 / küçük 2x3x2) → uç (2x3x2 / 1x2x1) → (büyükte) ince uç 1x2x1; kökten yukarı (−y). Sağ
	 * taraf koordinatı ve eğimiyle yazılır; {@code sol} ise x ve zRot aynalanır.
	 */
	private static void alev(PartDefinition ebeveyn, String ad, boolean buyuk, boolean sol, float x, float y, float z, float xRot, float zRot) {
		CubeListBuilder taban = buyuk ? CubeListBuilder.create().texOffs(36, 0).mirror(sol).addBox(-1.5F, -4, -1.5F, 3, 4, 3)
				: CubeListBuilder.create().texOffs(60, 0).mirror(sol).addBox(-1, -3, -1, 2, 3, 2);
		PartDefinition t = ebeveyn.addOrReplaceChild(ad, taban, PartPose.offsetAndRotation(sol ? -x : x, y, z, xRot, 0, sol ? -zRot : zRot));
		if (buyuk) {
			PartDefinition uc = t.addOrReplaceChild(ad + "_uc", CubeListBuilder.create().texOffs(48, 0).mirror(sol).addBox(-1, -3, -1, 2, 3, 2),
					PartPose.offset(0, -3.8F, 0));
			uc.addOrReplaceChild(ad + "_uc2", CubeListBuilder.create().texOffs(56, 0).mirror(sol).addBox(-0.5F, -2, -0.5F, 1, 2, 1), PartPose.offset(0, -2.8F, 0));
		} else {
			t.addOrReplaceChild(ad + "_uc", CubeListBuilder.create().texOffs(56, 0).mirror(sol).addBox(-0.5F, -2, -0.5F, 1, 2, 1), PartPose.offset(0, -2.8F, 0));
		}
	}

	/** Ortak parçalar (omuzluk karşı dönüşü) + alev dillerinin titremesi + kıvılcımlar. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		float t = s.ageInTicks;
		float yuru = Math.min(1, s.walkAnimationSpeed);
		ModelPart kafa = kok.getChild("kafa");
		for (int i = 0; i < TAC.length; i++) {
			titret(kafa, (String) TAC[i][0], t, i * 1.7F, yuru * 0.35F);
		}
		NesneParcalari.kivilcimCanlandir(kafa.getChild("kivilcim"), t);
		for (String ad : new String[] {"sag_kol", "sol_kol"}) {
			ModelPart kol = kok.getChild(ad);
			titret(kol.getChild("omuzluk"), "alev_omuz", t, ad.length() * 0.9F, yuru * 0.25F);
			for (int i = 0; i < EL.length; i++) {
				titret(kol, (String) EL[i][0], t, 3.1F + i * 2.3F + ad.length(), 0);
			}
			NesneParcalari.kivilcimCanlandir(kol.getChild("kivilcim"), t + ad.length() * 5);
		}
	}

	/** Alev dili (ebeveyndeki {@code ad}): taban boy atar (0,85-1,2), uçlar ayrı fazda büzülür, hafif yalpalar; yürürken geriye yatar. */
	private static void titret(ModelPart ebeveyn, String ad, float t, float faz, float geri) {
		ModelPart alev = ebeveyn.getChild(ad);
		float a = t * 0.45F + faz;
		alev.yScale = 1 + 0.17F * Mth.sin(a) + 0.06F * Mth.sin(a * 2.3F);
		alev.xScale = alev.zScale = 1 - 0.06F * Mth.sin(a * 1.3F);
		alev.xRot = alev.getInitialPose().xRot() + 0.08F * Mth.sin(a * 0.7F) + geri;
		alev.zRot = alev.getInitialPose().zRot() + 0.08F * Mth.cos(a * 0.9F);
		ModelPart uc = alev.getChild(ad + "_uc");
		float b = a * 1.4F + 1.3F;
		uc.yScale = 1 + 0.25F * Mth.sin(b);
		uc.xRot = 0.15F * Mth.sin(b * 0.8F);
		if (uc.hasChild(ad + "_uc2")) {
			ModelPart uc2 = uc.getChild(ad + "_uc2");
			float c = b * 1.3F + 0.7F;
			uc2.yScale = 1 + 0.3F * Mth.sin(c);
			uc2.zRot = 0.18F * Mth.sin(c * 0.9F);
		}
	}

	// --- Kendi klipleri (süreler alev_lordu.json → mcKlipSuresi; düz vuruşta saldırı aralığından) ----------------------

	/** Sağ fiske (düz vuruş): sağ el hafif geri-yana kurulur (0,2), 0,36'da öne fiske; gövde sağdan sola burulur. */
	public static final Klip SAG_FISKE = Klip.ozel("sag_fiske", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -40, 14, 24), kd(0.36F, -92, -14, 0), k(0.6F, -82, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.36F, 12, 0, -12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 0, -14, 0), kd(0.36F, 4, 12, 0), k(0.6F, 3, 8, 0), k(1, 0, 0, 0)))
			.build());

	/** Sol fiske (düz vuruş, sıradaki): aynısı sol elle; gövde soldan sağa burulur. */
	public static final Klip SOL_FISKE = Klip.ozel("sol_fiske", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -40, -14, -24), kd(0.36F, -92, 14, 0), k(0.6F, -82, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.36F, 12, 0, 12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 0, 14, 0), kd(0.36F, 4, -12, 0), k(0.6F, 3, -8, 0), k(1, 0, 0, 0)))
			.build());

	/** Ateş atma (Q, 0,6 sn): sağ el omuz üstünde geriye kurulur (0,22), 0,42'de (0,25 sn) öne fırlatır; sol kol önde denge. */
	public static final Klip ATES_ATMA = Klip.ozel("ates_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.22F, -158, 22, 22), kd(0.42F, -72, -12, 0), k(0.65F, -62, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.22F, -70, 12, -10), k(0.42F, 10, 0, -22), k(0.65F, 8, 0, -20), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.22F, -6, -24, 0), kd(0.42F, 10, 14, 0), k(0.65F, 8, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.22F, 10, 0, 0), k(0.42F, -18, 0, 0), k(0.65F, -16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.42F, 14, 0, 0), k(0.65F, 12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Yerden kaldırma (W, 0,9 sn): çömelip iki avuç yere yakın (0,3-0,6), 0,7'de (0,627 sn = sütun gecikmesi) avuçlar göğe
	 * fırlar, gövde doğrulur; toparlanma.
	 */
	public static final Klip YERDEN_KALDIRMA = Klip.ozel("yerden_kaldirma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -30, 0, 28), k(0.6F, -34, 0, 26), kd(0.7F, -150, 0, 18), k(0.85F, -146, 0, 16), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -30, 0, -28), k(0.6F, -34, 0, -26), kd(0.7F, -150, 0, -18), k(0.85F, -146, 0, -16), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, 12, 0, 0), k(0.6F, 12, 0, 0), kd(0.7F, -8, 0, 0), k(0.85F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.3F, 0, -1.5F, 0), p(0.6F, 0, -1.5F, 0), p(0.7F, 0, 1, 0), p(0.85F, 0, 0.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, 18, 0, 0), k(0.6F, 18, 0, 0), k(0.7F, -20, 0, 0), k(0.85F, -16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -22, 0, 0), k(0.6F, -22, 0, 0), k(0.7F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 14, 0, 0), k(0.6F, 14, 0, 0), k(0.7F, 4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** İşaret patlatma (E, 0,5 sn): sol el hedefi gösterir (0,15-0,3), sağ yumruk göğüste sıkılıp 0,3'te yana açılır (patlama). */
	public static final Klip ISARET_PATLATMA = Klip.ozel("isaret_patlatma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -80, 10, -10), k(0.3F, -92, 0, 0), k(0.7F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -46, -34, 6), kd(0.3F, -24, 22, 34), k(0.7F, -20, 18, 30), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, 10, 0), kd(0.3F, 4, -10, 0), k(0.7F, 3, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, 6, -8, 0), k(0.7F, 4, -6, 0), k(1, 0, 0, 0)))
			.build());

	/** İki elle savurma (R, 0,7 sn): iki el baş üstünde ateşi toplar (0,2), 0,36'da (0,25 sn) öne savurur, öne adım; toparlanma. */
	public static final Klip IKI_ELLE_SAVURMA = Klip.ozel("iki_elle_savurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -168, -12, -8), kd(0.36F, -62, -12, 0), k(0.6F, -56, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -168, 12, 8), kd(0.36F, -62, 12, 0), k(0.6F, -56, 10, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -12, 0, 0), kd(0.36F, 14, 0, 0), k(0.6F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -16, 0, 0), k(0.36F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.36F, -22, 0, 0), k(0.6F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.36F, 14, 0, 0), k(0.6F, 12, 0, 0), k(1, 0, 0, 0)))
			.build());
}

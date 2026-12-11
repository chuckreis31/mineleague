package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bacakZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.gogusPlakasi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kolZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.migfer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.tuy;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.EgilmezMizrak;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Eğilmez Mızrak: kapalı tunç miğferli, kızıl at kılı sorguçlu, yuvarlak tunç kalkanlı mızrakçı. Doku ve mızrak
 * {@code araclar/model/egilmez_mizrak.py} (128x64 zırh, 64x64 mızrak), skin {@code araclar/skin/egilmez_mizrak.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: tunç miğfer (bant + kubbe + tepe), yüzü saran iki yanaklık ve burun siperi (T yarık), tepeden
 *       önden arkaya kızıl at kılı sorguç sırtı + arkaya akan sorguç ({@code tuy}: yürüyüşle savrulur); tunç göğüs plakası,
 *       deri kemer, kızıl peştamal, kızıl pelerin; iki lamlı tunç omuzluk, dirseklik, bileklik, uyluk plakası, dizlik.</li>
 *   <li><b>Kalkan</b>: iki kolda da tanımlı ({@code kalkan}), yalnız öbür eldeki görünür (Güneş Muhafızı yolu; sol elli
 *       oyuncuda sağ kolda). Artı biçimli iki kat + göbek.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#ASA}: mızrak yanda dik.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla saplama / omuz üstünden saplama; Q {@link #MIZRAK_KURMA} (mızrak omuz üstünde
 *       öne yatık, tutuldukça bekler), bırakınca {@link #MIZRAK_FIRLATMA} ({@code ozel}); W {@link #KALKAN_ATILISI} (kalkanla
 *       öne atılış); E {@link #SIPER_SAPLAMA} (kalkan önde, altı hızlı saplama); R {@link #GOK_SICRAMA} (çömelip göğe
 *       sıçrama), inişte {@link #GOK_INIS} ({@code ozel}); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(EgilmezMizrak.class)
public final class EgilmezMizrakModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), EgilmezMizrakModeli::herKare);
		m.insanPozu(TasimaPozu.ASA);
		m.silah("egilmez_mizrak");
		m.duzVurus(Klipler.SAPLAMA).sirayla(Klipler.MIZRAK_UST_SAPLAMA);
		m.yuva(0, MIZRAK_KURMA).onizleme(0.03F, 0.2F, 0.6F);
		m.yuva(1, KALKAN_ATILISI).onizleme(0.2F, 0.45F, 0.7F);
		m.yuva(2, SIPER_SAPLAMA).onizleme(0.1F, 0.28F, 0.45F);
		m.yuva(3, GOK_SICRAMA).onizleme(0.4F, 0.85F, 0.95F);
		m.geriCagirma(Klipler.DIZ_COKME);
		m.ozel(EgilmezMizrak.ANIM_FIRLATMA, MIZRAK_FIRLATMA).onizleme(0.1F, 0.3F, 0.55F);
		m.ozel(EgilmezMizrak.ANIM_INIS, GOK_INIS).onizleme(0.05F, 0.2F, 0.5F);
	}

	/** Ek parçalar (doku yerleşimi egilmez_mizrak.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		CubeListBuilder kb = migfer(CubeListBuilder.create(), 0, 0)
				.texOffs(72, 0).addBox(-1, -14, -5, 2, 3, 10)                     // sorguç sırtı (önden arkaya)
				.texOffs(110, 0).addBox(-0.5F, -6.6F, -4.7F, 1, 4, 1);            // burun siperi
		ayna(kb, false, 96, 0, -4.6F, -6.6F, -4.6F, 2, 7, 5);                     // yanaklıklar
		ayna(kb, true, 96, 0, -4.6F, -6.6F, -4.6F, 2, 7, 5);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kb, PartPose.ZERO);
		tuy(kafa, 60, 0);                                                          // arkaya akan sorguç
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(gogusPlakasi(CubeListBuilder.create(), 0, 23, true), 28, 23, true), PartPose.ZERO);
		pestamal(govde, 22, 31, 6, 8);
		pelerin(govde, 0, 31, 10, 16);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolZirhi(CubeListBuilder.create(), sol, 64, 23), PartPose.ZERO);
			omuzluk(kol, sol, 36, 31, 2, false);
			kol.addOrReplaceChild("kalkan", kalkan(sol), PartPose.rotation(0, sol ? KALKAN_DONUS : -KALKAN_DONUS, 0));
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 108, 37), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Kalkanın kol ekseninde öne dönüşü (radyan): dış yüzü öne-dışa baksın. */
	private static final float KALKAN_DONUS = 0.75F;

	/**
	 * Yuvarlak tunç kalkan, kolun dış yanında (sağ kol koordinatı; sol ayna): artı biçimli iki kat 1x11x9 (64, 31) ve 1x9x11
	 * (84, 31; milim içeride), dışta göbek 1x3x3 (108, 31).
	 */
	private static CubeListBuilder kalkan(boolean sol) {
		CubeListBuilder b = ayna(CubeListBuilder.create(), sol, 64, 31, -4.4F, 1.5F, -4.5F, 1, 11, 9);
		b.texOffs(84, 31).mirror(sol).addBox(sol ? 3.4F : -4.4F, 2.5F, -5.5F, 1, 9, 11, new CubeDeformation(-0.04F, 0, 0));
		return ayna(b, sol, 108, 31, -5.4F, 5.5F, -1.5F, 1, 3, 3);
	}

	/** Standart parçalar + kalkan yalnız öbür kolda görünür. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		boolean sag = s.mainArm == HumanoidArm.RIGHT;
		kok.getChild("sag_kol").getChild("kalkan").visible = !sag;
		kok.getChild("sol_kol").getChild("kalkan").visible = sag;
	}

	// --- Kendi klipleri (süreler egilmez_mizrak.json → mcKlipSuresi) ----------------------------------------------------

	/**
	 * Mızrak kurma (Q tutma, 4 sn'ye gerilir): mızrak hızla omzun üstüne kalkar, ucu öne yatık (atmaya hazır); kalkan önde,
	 * gövde geriye yaslı; bırakılana dek bekler.
	 */
	public static final Klip MIZRAK_KURMA = Klip.ozel("mizrak_kurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.04F, -150, 12, 14), k(0.97F, -150, 12, 14), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.04F, 140, 0, 0), k(0.97F, 140, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.04F, -60, 30, 0), k(0.97F, -60, 30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.04F, -6, -16, 0), k(0.97F, -6, -16, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.04F, 16, 0, 0), k(0.97F, 16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.04F, -18, 0, 0), k(0.97F, -18, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Mızrak fırlatma (Q bırakma, 0,45 sn): omuz üstünden öne savrulup (0,3) kol uzanır, gövde öne döner. */
	public static final Klip MIZRAK_FIRLATMA = Klip.ozel("mizrak_firlatma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, -150, 12, 14), kd(0.3F, -78, -8, 0), k(0.6F, -70, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.3F, 0, 0, -2.5F), p(0.6F, 0, 0, -2), p(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 140, 0, 0), kd(0.3F, -82, 0, 0), k(0.6F, -80, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -60, 30, 0), k(0.3F, -20, 10, -14), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, -6, -16, 0), kd(0.32F, 12, 14, 0), k(0.6F, 10, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 16, 0, 0), k(0.32F, -24, 0, 0), k(0.6F, -22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, -18, 0, 0), k(0.32F, 16, 0, 0), k(0.6F, 14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Kalkanla atılış (W, 0,5 sn): kalkan kolu öne fırlar, omuz ileri (0,45 vuruş), mızrak geride; öne adım. */
	public static final Klip KALKAN_ATILISI = Klip.ozel("kalkan_atilisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -40, -10, -18), kd(0.45F, -84, 50, 0), k(0.7F, -80, 48, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.2F, 0, 0, 2), pd(0.45F, 0, 0, -3), p(0.7F, 0, 0, -2.5F), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 10, 0, 16), k(0.45F, 20, 0, 18), k(0.7F, 16, 0, 14), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.45F, 20, 0, 0), k(0.7F, 18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 14, 16, 0), kd(0.45F, 14, -24, 0), k(0.7F, 10, -18, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, -30, 0, 0), k(0.45F, -28, 0, 0), k(0.7F, -24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, 24, 0, 0), k(0.45F, 20, 0, 0), k(0.7F, 16, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Siper saplama (E, 1,5 sn): kalkan göğsün önünde, diz kırık; mızrak kolun uzantısı öne yatay, kalkanın yanından altı
	 * hızlı saplama (her 1/6'da ileri-geri).
	 */
	public static final Klip SIPER_SAPLAMA;

	static {
		AnimationDefinition.Builder b = AnimationDefinition.Builder.withLength(1);
		int n = 6;
		Keyframe[] kol = new Keyframe[2 + n * 2];
		Keyframe[] ileri = new Keyframe[2 + n * 2];
		kol[0] = k(0, 0, 0, 0);
		ileri[0] = p(0, 0, 0, 0);
		for (int i = 0; i < n; i++) {
			float t0 = 0.08F + i * 0.15F;
			kol[1 + i * 2] = k(t0, -82, -6, 0);
			kol[2 + i * 2] = kd(t0 + 0.07F, -92, -4, 0);
			ileri[1 + i * 2] = p(t0, 0, 0, 2);
			ileri[2 + i * 2] = pd(t0 + 0.07F, 0, 0, -4);
		}
		kol[1 + n * 2] = k(1, 0, 0, 0);
		ileri[1 + n * 2] = p(1, 0, 0, 0);
		SIPER_SAPLAMA = Klip.ozel("siper_saplama", b
				.addAnimation("sag_kol", don(kol))
				.addAnimation("sag_kol", tasi(ileri))
				.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.08F, -88, 0, 0), k(0.95F, -88, 0, 0), k(1, 0, 0, 0)))
				.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.08F, -72, 58, 0), k(0.95F, -70, 56, 0), k(1, 0, 0, 0)))
				.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.08F, 8, -10, 0), k(0.95F, 8, -10, 0), k(1, 0, 0, 0)))
				.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.08F, 0, -1.5F, 0), p(0.95F, 0, -1.5F, 0), p(1, 0, 0, 0)))
				.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.08F, -26, 0, -6), k(0.95F, -26, 0, -6), k(1, 0, 0, 0)))
				.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.08F, 20, 0, 8), k(0.95F, 20, 0, 8), k(1, 0, 0, 0)))
				.build());
	}

	/**
	 * Göğe sıçrama (R hazırlığı, 2 sn): mızrak göğe kalkar, çömelerek güç toplar (0-0,8), 0,9'da gövde yukarı fırlar (sıçrama),
	 * kollar yukarıda.
	 */
	public static final Klip GOK_SICRAMA = Klip.ozel("gok_sicrama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -168, -6, 10), k(0.85F, -170, -6, 10), k(0.95F, -176, -4, 6), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -88, 0, 0), k(0.95F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -30, 20, -10), k(0.85F, -36, 24, -10), k(0.95F, -150, 10, -20), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 0), k(0.85F, -24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -3, 0), p(0.85F, 0, -3.5F, 0), pd(0.95F, 0, 12, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 10, 0, 0), k(0.85F, 12, 0, 0), k(0.95F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, -40, 0, 6), k(0.85F, -44, 0, 6), k(0.95F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, -40, 0, -6), k(0.85F, -44, 0, -6), k(0.95F, 10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Gökten iniş (R inişi, 0,6 sn): yere çömelerek düşer, mızrak yere saplanır (0,1), kalkan yana açık; yavaşça doğrulur. */
	public static final Klip GOK_INIS = Klip.ozel("gok_inis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, -60, 0, 0), kd(0.1F, -60, -6, 0), k(0.6F, -56, -6, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 150, 0, 0), k(0.6F, 150, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -40, 0, -50), k(0.1F, -30, 0, -60), k(0.6F, -28, 0, -55), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, -4, 0), pd(0.1F, 0, -4, 0), p(0.6F, 0, -3, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 18, 0, 0), k(0.1F, 20, 0, 0), k(0.6F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, -50, 0, 8), k(0.1F, -60, 0, 8), k(0.6F, -50, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 30, 0, -6), k(0.1F, 40, 0, -6), k(0.6F, 30, 0, -4), k(1, 0, 0, 0)))
			.build());
}

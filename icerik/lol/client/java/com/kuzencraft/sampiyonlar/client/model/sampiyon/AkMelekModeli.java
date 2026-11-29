package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.AkMelek;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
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
 * Ak Melek: uzun gümüş saçlı, başının üstünde sekiz köşeli altın hale taşıyan göksel savaşçı; gök mavisi şeritli beyaz cüppe
 * ve önde uzun etek, altın kemer, altın kanatlı küçük omuzluklar ve bileklikler, sırtta iki beyaz tüy kanat; elde alevli
 * ışık kılıcı. Doku ve kılıç {@code araclar/model/ak_melek.py} (128x64 ek parça, 64x64 kılıç), skin
 * {@code araclar/skin/ak_melek.py}.
 * <ul>
 *   <li><b>Kanatlar</b> ({@code kanat_sag / kanat_sol}, gövdenin çocuğu; kol salınımının süpürdüğü hacmin üstünde ve
 *       arkasında): duruşta yarı açık, arkaya-dışa yatık, nefesle hafif kımıldar, yürürken biraz daha geriye yatar.
 *       <b>Biçim değiştiren yetenek</b>: 5 Gayret yığınında (sunucu görünüş bayrağı {@link AkMelek#BAYRAK_KANAT}) iki
 *       yana tam açılır, çırpar ({@link #herKare} bayrağı okur) ve dış tüylerin altında altın uç tüyleri belirir
 *       ({@code goster("isik_*")}).</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#MUHAFIZ}: ışık kılıcı omzun önünde dik.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link Klipler#KILIC_SAVURMA} / {@link Klipler#AGIR_TERS} / {@link Klipler#SAPLAMA};
 *       Q {@link #ISIK_ATISI}; W {@link #KUTSAMA}; E {@link Klipler#GOGE_KALDIRMA}; R {@link #YARGI_CAGRISI}; geri çağırma diz
 *       çökme.</li>
 * </ul>
 */
@ModelSahibi(AkMelek.class)
public final class AkMelekModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), AkMelekModeli::herKare).goster("isik_sag", AkMelek.BAYRAK_KANAT).goster("isik_sol", AkMelek.BAYRAK_KANAT);
		m.insanPozu(TasimaPozu.MUHAFIZ);
		m.silah("ak_melek");
		m.duzVurus(Klipler.KILIC_SAVURMA).sirayla(Klipler.AGIR_TERS, Klipler.SAPLAMA);
		m.yuva(0, ISIK_ATISI).onizleme(0.2F, 0.42F, 0.6F);
		m.yuva(1, KUTSAMA).onizleme(0.2F, 0.42F, 0.7F);
		m.yuva(2, Klipler.GOGE_KALDIRMA);
		m.yuva(3, YARGI_CAGRISI).onizleme(0.3F, 0.62F, 0.8F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi ak_melek.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Saç: tepe kabuğu, yüzü çerçeveleyen perçemler, arkada omuza inen gümüş kütle
		CubeListBuilder kafaKutu = CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 1, 9)
				.texOffs(0, 10).addBox(-4, -8, 3.6F, 8, 9, 2);
		ayna(kafaKutu, false, 36, 0, -5, -7.6F, -4.4F, 1, 7, 3);
		ayna(kafaKutu, true, 44, 0, -5, -7.6F, -4.4F, 1, 7, 3);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		// Hale: başın üstünde, hafif arkaya yatık iki kare halka (biri 45° dönük: sekiz köşeli)
		PartDefinition hale = kafa.addOrReplaceChild("hale", halka(52, 0, 70, 52, 2, 84), PartPose.offsetAndRotation(0, -11.2F, 1.2F, 0.3F, 0, 0));
		hale.addOrReplaceChild("hale2", halka(52, 4, 98, 52, 6, 112), PartPose.rotation(0, Mth.PI / 4, 0));
		// Gövde: altın kemer + toka, önde uzun beyaz etek, sırtta iki kanat
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 52, 10, true), PartPose.ZERO);
		pestamal(govde, 88, 10, 7, 10);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kanat = govde.addOrReplaceChild(sol ? "kanat_sol" : "kanat_sag", CubeListBuilder.create(),
					PartPose.offsetAndRotation(sol ? 2 : -2, 2.5F, 2.6F, 0, sol ? -KANAT_Y : KANAT_Y, sol ? -KANAT_Z : KANAT_Z));
			kanat.addOrReplaceChild("kemik", ayna(CubeListBuilder.create(), sol, 0, 22, -13, -1, -1, 13, 2, 2), PartPose.ZERO);
			kanat.addOrReplaceChild("tuy", ayna(CubeListBuilder.create(), sol, 0, 26, -12.5F, 0.5F, -0.5F, 12, 8, 1)
					.texOffs(30, 22).mirror(sol).addBox(sol ? -1 : -7, 0.5F, 0.6F, 8, 5, 1), PartPose.ZERO);
			// 5 Gayret: dış tüylerin altından görünen altın uç tüyleri (yalnız bayrak açıkken)
			kanat.addOrReplaceChild(sol ? "isik_sol" : "isik_sag", ayna(CubeListBuilder.create(), sol, 104, 10, -13.2F, 1, 0.6F, 5, 10, 1), PartPose.ZERO);
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", bileklik(CubeListBuilder.create(), sol, 88, 30), PartPose.ZERO);
			omuzluk(kol, sol, 48, 30, 1, true);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Kare halka: ön / arka çubuk 8x1x1, sağ / sol çubuk 1x1x6 (her biri kendi doku yerinde). */
	private static CubeListBuilder halka(int onU, int onV, int sagU, int arkaU, int arkaV, int solU) {
		return CubeListBuilder.create()
				.texOffs(onU, onV).addBox(-4, -0.5F, -4, 8, 1, 1)
				.texOffs(arkaU, arkaV).addBox(-4, -0.5F, 3, 8, 1, 1)
				.texOffs(sagU, 0).addBox(-4, -0.5F, -3, 1, 1, 6)
				.texOffs(solU, 0).addBox(3, -0.5F, -3, 1, 1, 6);
	}

	/** Kanadın duruştaki dönüşü (radyan; sağ kanat, sol aynası): arkaya-dışa (y), ucu yukarı (z). */
	private static final float KANAT_Y = 0.62F, KANAT_Z = 0.66F;
	/** Açık kanat (5 Gayret): neredeyse yana, ucu daha yukarı. */
	private static final float ACIK_Y = 0.18F, ACIK_Z = 0.82F;

	/** Ortak parçalar + kanatlar (bayrakla açık / yarı açık, nefes, yürüme, açıkken çırpma) + halenin yavaş salınımı. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		boolean acik = (((SampiyonRenderState) s).sampiyonlar$bayraklar() & (1 << AkMelek.BAYRAK_KANAT)) != 0;
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float t = s.ageInTicks;
		float nefes = Mth.sin(t * 0.08F);
		float cirp = acik ? Mth.sin(t * 0.3F) * 0.16F : nefes * 0.03F;
		float y = (acik ? ACIK_Y : KANAT_Y) + 0.14F * yuru;
		float z = (acik ? ACIK_Z : KANAT_Z) + cirp - 0.06F * yuru;
		ModelPart govde = kok.getChild("govde");
		ModelPart sag = govde.getChild("kanat_sag"), sol = govde.getChild("kanat_sol");
		sag.yRot = y;
		sag.zRot = z;
		sol.yRot = -y;
		sol.zRot = -z;
		ModelPart hale = kok.getChild("kafa").getChild("hale");
		hale.y = hale.getInitialPose().y() + Mth.sin(t * 0.06F) * 0.25F;
		hale.yRot = t * 0.01F;
	}

	// --- Kendi klipleri (süreler ak_melek.json → mcKlipSuresi) ------------------------------------------------------

	/**
	 * Işık atışı (Q, 0,6 sn): kılıcı baş üstüne kaldırır (0-0,25), ucu hedefe uzatarak öne savurur (0,42 = gecikme 0,25 sn),
	 * öbür kol yana açık; toparlanma.
	 */
	public static final Klip ISIK_ATISI = Klip.ozel("isik_atisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -160, 10, 14), kd(0.42F, -80, -6, 0), k(0.65F, -76, -6, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, 10, 0, 0), k(0.42F, -86, 0, 0), k(0.65F, -84, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -30, 0, -30), k(0.42F, 10, 0, -40), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, -8, -10, 0), kd(0.42F, 10, 8, 0), k(0.65F, 8, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.42F, -18, 0, 0), k(0.65F, -16, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kutsama (W, 0,6 sn): sol el avucu yukarı öne-yukarı kalkar (0,42 = gecikme 0,25 sn: dosta ışık), başı kalkık, kılıç
	 * sağda aşağı inik; toparlanma.
	 */
	public static final Klip KUTSAMA = Klip.ozel("kutsama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -60, 10, -10), kd(0.42F, -128, -14, -10), k(0.75F, -124, -12, -10), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.42F, 14, 0, 14), k(0.75F, 12, 0, 12), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.42F, -60, 0, 0), k(0.75F, -56, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.42F, -20, 0, 0), k(0.75F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.42F, -6, 10, 0), k(0.75F, -5, 8, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Yargı çağrısı (R, 0,8 sn): kılıcı göğe dik kaldırır, sol kol nişan aldığı dosta uzanır, gövde arkaya yaslanır, parmak
	 * uçlarında yükselir (0,62 = gecikme 0,5 sn); toparlanma.
	 */
	public static final Klip YARGI_CAGRISI = Klip.ozel("yargi_cagrisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -150, 0, 16), k(0.62F, -164, 0, 10), k(0.85F, -160, 0, 10), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.3F, -70, 0, 0), k(0.62F, -86, 0, 0), k(0.85F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -70, 0, -20), kd(0.62F, -96, -10, -10), k(0.85F, -92, -10, -10), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -24, 0, 0), k(0.62F, -30, 0, 0), k(0.85F, -26, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, -8, 0, 0), k(0.62F, -10, 0, 0), k(0.85F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.3F, 0, 1, 0), p(0.62F, 0, 2, 0), p(0.85F, 0, 1.5F, 0), p(1, 0, 0, 0)))
			.build());
}

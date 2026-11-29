package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.BuzOkcusu;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Buz Okçusu: kuzeyli okçu; kar beyazı kürk kenarlı koyu mavi kapüşonlu parka, buz kristali tokalar, sırtta çapraz sadak,
 * elde buz kristali uçlu ince yay. Doku ve yay {@code araclar/model/buz_okcusu.py} (128x64 parka, 64x64 yay), skin
 * {@code araclar/skin/buz_okcusu.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: yuvarlak kapüşon (önü açık; yüzü çevreleyen kalın kürk çerçeve, enseye sarkan uç); boyunda kürk
 *       yaka ve buz kristali toka; kristal tokalı kemer; sırtta sağ kalçadan sol omza çapraz deri sadak ve üstünden çıkan
 *       üç okun tüyleri; parka eteği (bacaklara bağlı, yürürken önü açılır), kürk manşet ve çizme ağzı, sağ önkolda deri
 *       kol koruyucu. 20 blokta: beyaz çerçeveli mavi kapüşon + sol omzun üstünde ok tüyleri.</li>
 *   <li><b>Taşıma</b> {@link #TASIMA}: yay sağ elde yanda dik (uçlar yukarı-aşağı; {@code YAN_TEK_EL} yayı öne yatırıyordu).</li>
 *   <li><b>Klipler</b>: yay sağ elde (birinci şahısta da ana elde), kirişi sol el çeker (kitaplığın ok germesinin aynası).
 *       Düz vuruş sırayla {@link #YAY_ATISI} / {@link #YATIK_ATIS}; Q {@link #ODAK_TOPLAMA}; W {@link #YELPAZE_ATIS} (yay
 *       yatık, bırakıp yelpaze gibi süpürür); E {@link #SAHIN_SALMA} (sol elden yukarı salar); R {@link #BUYUK_CEKIS} (geri
 *       yaslanıp derin çekiş, 0,3 sn'de bırakır: LoL gecikmesi 0,25); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(BuzOkcusu.class)
public final class BuzOkcusuModeli extends ModelTanimi {
	/** Yay yanda dik: kol hafif önde sarkık, yayın uçları yukarı-aşağı (silah x ≈ 90 + kol). Öbür kol yarım salınır. */
	public static final TasimaPozu TASIMA = new TasimaPozu("yay_yanda", -8, 0, 8, 80, 0, 0, null);

	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TASIMA);
		m.silah("buz_okcusu");
		m.duzVurus(YAY_ATISI).sirayla(YATIK_ATIS).onizleme(0.2F, 0.36F, 0.5F);
		m.yuva(0, ODAK_TOPLAMA).onizleme(0.25F, 0.5F, 0.75F);
		m.yuva(1, YELPAZE_ATIS).onizleme(0.25F, 0.4F, 0.6F);
		m.yuva(2, SAHIN_SALMA).onizleme(0.15F, 0.32F, 0.55F);
		m.yuva(3, BUYUK_CEKIS).onizleme(0.25F, 0.38F, 0.55F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi buz_okcusu.py → YER ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Kapüşon: önü açık yuvarlak kutu (ön ve alt yüz yalnız çerçeve), yüzü çevreleyen kürk, enseye sarkan uç
		CubeListBuilder kapus = CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.5F, -4.5F, 9, 9, 9)
				.texOffs(36, 0).addBox(-5, -9.5F, -5.5F, 10, 2, 2)              // kürk alın
				.texOffs(36, 4).addBox(-2, -7.5F, 4.6F, 4, 6, 1);               // enseye sarkan uç
		ayna(kapus, false, 60, 0, -5, -7.5F, -5.5F, 2, 8, 2);                  // kürk yanaklar
		ayna(kapus, true, 60, 0, -5, -7.5F, -5.5F, 2, 8, 2);
		kok.addOrReplaceChild("kafa", kapus, PartPose.ZERO);
		// Gövde: kürk yaka + kristal toka, kristal tokalı kemer, sırtta çapraz sadak
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create()
				.texOffs(0, 18).addBox(-4.5F, -0.5F, -2.5F, 9, 2, 5)
				.texOffs(28, 18).addBox(-1, 0.5F, -3.5F, 2, 2, 1), 0, 25, true), PartPose.ZERO);
		// sadak: sağ kalçadan sol omza (tepe +x'e yatık), sırta 0,2 piksel boşlukla
		PartDefinition sadak = govde.addOrReplaceChild("sadak", CubeListBuilder.create()
				.texOffs(36, 18).addBox(-2, -5.5F, -1.5F, 4, 11, 3)
				.texOffs(50, 18).addBox(-2.5F, -6.5F, -2, 5, 1, 4),
				PartPose.offsetAndRotation(0.4F, 5.2F, 3.7F, 0, 0, 0.5F));
		float[][] oklar = {{-1.1F, 0, 0.14F}, {0.2F, -0.5F, -0.04F}, {1.2F, 0.4F, -0.2F}};
		for (int i = 0; i < oklar.length; i++) {
			PartDefinition ok = sadak.addOrReplaceChild("ok" + i, CubeListBuilder.create()
					.texOffs(50, 24).addBox(-0.5F, -4, -0.5F, 1, 4, 1)
					.texOffs(54, 24).addBox(-1, -7, -0.5F, 2, 3, 1),
					PartPose.offsetAndRotation(oklar[i][0], -6.5F, oklar[i][1], 0, i == 1 ? 1.5708F : 0, oklar[i][2]));
		}
		// Kollar: kürk manşet; sağ (yay) önkolda deri kol koruyucu
		for (boolean sol : new boolean[] {false, true}) {
			CubeListBuilder kol = bileklik(CubeListBuilder.create(), sol, 86, 7);
			if (!sol) ayna(kol, false, 106, 0, -3.5F, 4.5F, -2.5F, 5, 3, 5);
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kol, PartPose.ZERO);
			// Bacaklar: parka eteği (ortada yarık) ve kürk çizme ağzı
			CubeListBuilder bacak = ayna(CubeListBuilder.create(), sol, 68, 0, -2.5F, -0.5F, -2.5F, 4, 6, 5);
			ayna(bacak, sol, 86, 0, -2.5F, 8, -2.5F, 5, 2, 5);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacak, PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler buz_okcusu.json → mcKlipSuresi; düz vuruşta saldırı aralığından) ------------------------
	// Yay sağ elde: kol −72 + vanilya tabanı −18 = −90 (öne yatay), silah 0 = yay dik. Sol el kirişi çeker (y+ = içe).

	/** Yay atışı (düz vuruş): yayı öne kaldırır, sol el kirişi yanağa çeker, 0,36'da bırakır; gövde sola burulu. */
	public static final Klip YAY_ATISI = Klip.ozel("yay_atisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.16F, -72, -18, 0), k(0.5F, -72, -18, 0), k(0.6F, -70, -16, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.16F, -96, 42, 0), k(0.33F, -92, 10, 0), kd(0.36F, -92, 10, 0), k(0.44F, -96, 46, -14), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.16F, 0, 0, 0), p(0.33F, 0, 0, 3), p(0.36F, 0, 0, 3), p(0.44F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, 0, 22, 0), k(0.55F, 0, 22, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, 0, -14, 0), k(0.55F, 0, -14, 0), k(1, 0, 0, 0)))
			.build());

	/** Yatık atış (düz vuruş, ikinci): yayı yana yatırıp kalçadan hızlı atar (0,3'te bırakır), gövde az burulur. */
	public static final Klip YATIK_ATIS = Klip.ozel("yatik_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, -64, -12, 0), k(0.45F, -64, -12, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.14F, 0, 0, 55), k(0.45F, 0, 0, 55), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.14F, 0, -1.5F, 0), p(0.5F, 0, -1.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.14F, -26, 0, 6), k(0.5F, -26, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.14F, 22, 0, -4), k(0.5F, 22, 0, -4), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, -84, 40, 0), k(0.28F, -82, 14, 0), kd(0.3F, -82, 14, 0), k(0.38F, -80, 44, -16), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.14F, 0, 0, 0), p(0.28F, 0, 0, 2.5F), p(0.3F, 0, 0, 2.5F), p(0.38F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.16F, 6, 12, 0), k(0.5F, 6, 12, 0), k(1, 0, 0, 0)))
			.build());

	/** Odak toplama (Q): yay yana iner, sol yumruk göğse, baş eğilir; sonra baş kalkar, yay öne gelir (hazır). */
	public static final Klip ODAK_TOPLAMA = Klip.ozel("odak_toplama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, 16, 0, 16), k(0.55F, 16, 0, 16), k(0.72F, -46, -8, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.3F, 80, 0, 0), k(0.55F, 80, 0, 0), k(0.72F, 24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -62, 48, 0), k(0.55F, -64, 48, 0), k(0.72F, -20, 10, -8), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, 26, 0, 0), k(0.55F, 28, 0, 0), k(0.72F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.3F, 0, -1, 0), p(0.55F, 0, -1, 0), p(0.72F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, 8, 0, 0), k(0.55F, 8, 0, 0), k(0.72F, -4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Yelpaze atış (W): yay yatay, kiriş çekilir, 0,4'te bırakır ve yay sağdan sola yelpaze gibi süpürür; gövde öne eğik. */
	public static final Klip YELPAZE_ATIS = Klip.ozel("yelpaze_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -70, -34, 0), kd(0.4F, -70, -34, 0), k(0.62F, -70, 18, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, 0, 0, 86), k(0.65F, 0, 0, 86), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -94, 50, 0), k(0.37F, -90, 16, 0), kd(0.4F, -90, 16, 0), k(0.48F, -88, 52, -16), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.2F, 0, 0, 0), p(0.37F, 0, 0, 3), p(0.4F, 0, 0, 3), p(0.48F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.22F, 12, 16, 0), k(0.4F, 12, 16, 0), k(0.62F, 10, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.22F, -16, 0, 0), k(0.7F, -16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.22F, 14, 0, 0), k(0.7F, 14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Şahin salma (E): sol el alçaktan geriye kurulur, 0,32'de öne-yukarı açılıp salar, baş yukarı bakar; yay aşağıda. */
	public static final Klip SAHIN_SALMA = Klip.ozel("sahin_salma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, 20, 0, -24), kd(0.32F, -156, -6, -12), k(0.55F, -148, 0, -16), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 14, 0, 14), k(0.6F, 14, 0, 14), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, 82, 0, 0), k(0.6F, 82, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 8, 0, 0), k(0.36F, -26, 0, 0), k(0.6F, -22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 4, 16, 0), k(0.34F, -6, -8, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Büyük çekiş (R): geri yaslanıp yayı hafif yukarı kaldırır, sol el kirişi omzun arkasına dek çeker, 0,38'de (0,8 sn ×
	 * 0,38 = 0,3 sn) bırakır; geri tepmeyle yay kalkar, gövde öne gelir. Ayaklar açık.
	 */
	public static final Klip BUYUK_CEKIS = Klip.ozel("buyuk_cekis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -84, -18, 0), kd(0.38F, -84, -18, 0), k(0.46F, -96, -14, 0), k(0.7F, -80, -14, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, -100, 44, 0), k(0.34F, -96, 4, -12), kd(0.38F, -96, 4, -12), k(0.46F, -100, 52, -24), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.14F, 0, 0, 0), p(0.34F, 0, 0, 4), p(0.38F, 0, 0, 4), p(0.46F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, -10, 26, 0), kd(0.38F, -10, 26, 0), k(0.5F, 6, 20, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -4, -18, 0), k(0.5F, 0, -16, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -18, 0, 4), k(0.75F, -18, 0, 4), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 18, 0, -4), k(0.75F, 18, 0, -4), k(1, 0, 0, 0)))
			.build());

}

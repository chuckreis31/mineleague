package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.KocaYurek;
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
 * Koca Yürek: iri yürekli kuzey köylüsü; dev beyaz bıyık, ensede beyaz örgü, kürk yaka, göbekli mavi yün gömlek, kocaman
 * deri eldivenler, elde kalkan diye taşınan eski bir kale kapısı. Doku ve kapı {@code araclar/model/koca_yurek.py} (128x64
 * ek parça, 64x64 kapı), skin {@code araclar/skin/koca_yurek.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: iki yana taşıp sarkan bıyık (orta + kanat + uç), gür kaşlar, ensede üç boğumlu örgü (deri bağ +
 *       püskül; yürürken sallanır, baş eğilince sarkık kalır); kürk yaka, omuzda kürk yığını, mavi gömlek + öne taşan göbek,
 *       çapraz deri kayış, geniş deri kemer + pirinç toka; kürk manşet, kocaman eldiven; kürk çizme + kalın taban.</li>
 *   <li><b>Taşıma</b> {@link #KAPI} ({@link TasimaPozu#ONDE_DIK}'un kapıya uyarlaması): kapı gövdenin önünde dik, geniş yüzü öne.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #KALKAN_ITME} (kapıyla öne itiş) / {@link #SOL_YUMRUK}; Q {@link #KALKAN_VURMA}
 *       (kapıyı kaldırıp 0,25 sn'de öne-aşağı çarpar); W {@link #KAPI_SICRAMA} (kapı önde dik sıçrama: dosta atılma); E {@link #KALKAN_KALDIRMA} (kapıyı yüzünün
 *       önüne dikip yaslanır; sürece gerilir); R {@link #KALKAN_DOVME} (kapıyı iki elle başının üstüne kaldırıp 0,5 sn'de
 *       yere vurur); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(KocaYurek.class)
public final class KocaYurekModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), KocaYurekModeli::herKare);
		m.insanPozu(KAPI);
		m.silah("koca_yurek");
		m.duzVurus(KALKAN_ITME).sirayla(SOL_YUMRUK);
		m.yuva(0, KALKAN_VURMA).onizleme(0.25F, 0.42F, 0.7F);
		m.yuva(1, KAPI_SICRAMA).onizleme(0.15F, 0.45F, 0.8F);
		m.yuva(2, KALKAN_KALDIRMA).toplam("sure").onizleme(0.04F, 0.3F, 0.9F);
		m.yuva(3, KALKAN_DOVME).onizleme(0.38F, 0.5F, 0.75F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi koca_yurek.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		CubeListBuilder kafaKutu = CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -2.6F, -4.8F, 7, 2, 1); // bıyığın ortası
		for (boolean sol : new boolean[] {false, true}) {
			ayna(kafaKutu, sol, 16, 0, -7.5F, -2.4F, -4.6F, 4, 2, 1);   // yana taşan kanat
			ayna(kafaKutu, sol, 26, 0, -8.5F, -1.2F, -4.5F, 2, 3, 1);   // sarkan uç
			ayna(kafaKutu, sol, 32, 0, -3.8F, -5.3F, -4.5F, 3, 1, 1);   // gür kaş
		}
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		// Ensede üç boğumlu örgü (her boğum bir öncekinin ucunda; herKare sallar)
		PartDefinition orgu = kafa.addOrReplaceChild("orgu", CubeListBuilder.create().texOffs(40, 0).addBox(-1, 0, -1, 2, 3, 2),
				PartPose.offsetAndRotation(0, -5, 4.3F, ORGU_EGIM, 0, 0));
		PartDefinition orgu2 = orgu.addOrReplaceChild("orgu2", CubeListBuilder.create().texOffs(40, 0).addBox(-1, 0, -1, 2, 3, 2),
				PartPose.offsetAndRotation(0, 2.8F, 0, -0.1F, 0, 0));
		orgu2.addOrReplaceChild("orgu3", CubeListBuilder.create().texOffs(40, 0).addBox(-1, 0, -1, 2, 3, 2)
				.texOffs(48, 0).addBox(-1.5F, 2.6F, -1.5F, 3, 1, 3)       // deri bağ
				.texOffs(60, 0).addBox(-1, 3.4F, -1, 2, 2, 2),             // püskül
				PartPose.offsetAndRotation(0, 2.8F, 0, -0.08F, 0, 0));

		PartDefinition govde = kok.addOrReplaceChild("govde", CubeListBuilder.create()
				.texOffs(0, 8).addBox(-6, -1, -3.5F, 12, 3, 7)            // kürk yaka
				.texOffs(38, 8).addBox(-4.5F, 0.5F, -2.5F, 9, 8, 5)       // mavi yün gömlek
				.texOffs(66, 8).addBox(-3.5F, 3.5F, -3.5F, 7, 5, 1)       // öne taşan göbek
				.texOffs(88, 8).addBox(-4.5F, 8.5F, -3, 9, 2, 6)          // geniş deri kemer
				.texOffs(118, 8).addBox(-1.5F, 8, -3.5F, 3, 3, 1),        // pirinç toka
				PartPose.ZERO);
		govde.addOrReplaceChild("kayis", CubeListBuilder.create().texOffs(82, 8).addBox(-1, -7, -0.5F, 2, 14, 1),
				PartPose.offsetAndRotation(0, 5, -3.2F, 0, 0, 0.62F));
		for (boolean sol : new boolean[] {false, true}) {
			CubeListBuilder kolKutu = ayna(CubeListBuilder.create(), sol, 60, 24, -4, 6, -3, 6, 5, 6);   // kocaman eldiven
			ayna(kolKutu, sol, 84, 24, -3.5F, 4.5F, -2.5F, 5, 2, 5);                                      // kürk manşet
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolKutu, PartPose.ZERO);
			InsanParcalari.kurkOmuzluk(kol, sol, 0, 24);
			CubeListBuilder bacak = ayna(CubeListBuilder.create(), sol, 0, 36, -2.5F, 7, -2.5F, 5, 4, 5); // kürk çizme
			ayna(bacak, sol, 20, 36, -2.5F, 11, -3.5F, 5, 1, 6);                                         // kalın taban
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacak, PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	private static final float ORGU_EGIM = 0.2F;

	/**
	 * Kapı taşıma: {@link TasimaPozu#ONDE_DIK} kolu içe çevirdiği için kapı yan dönüyordu (geniş yüzü çapraza bakıyordu);
	 * kol daha az içe, silah kolun içe dönüşünü geri alır: kapının geniş yüzü öne bakar, el gövdenin önünde.
	 */
	public static final TasimaPozu KAPI = new TasimaPozu("kapi", -46, -24, 4, 44, 16, 0, null);

	/** Ortak parçalar + örgü: yürürken arkaya savrulur ve yana sallanır; baş öne eğilince sarkık kalır. */
	private static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		ModelPart kafa = kok.getChild("kafa");
		ModelPart orgu = kafa.getChild("orgu");
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		orgu.xRot = ORGU_EGIM + 0.28F * yuru + Mth.sin(adim * 2) * 0.08F * yuru - Math.max(0, kafa.xRot) * 0.9F;
		orgu.zRot = Mth.sin(adim) * 0.12F * yuru + Mth.sin(s.ageInTicks * 0.07F) * 0.03F;
	}

	// --- Kendi klipleri (süreler koca_yurek.json → mcKlipSuresi) --------------------------------------------------------
	// Kapının dik durması: kol klip açısı A (taban −18 eklenir) iken silah x ≈ 72 + A.

	/** Kalkan itme (düz vuruş): kapıyı göğsüne çekip (0,15) 0,35'te iki elle öne iter, gövde öne atılır. */
	public static final Klip KALKAN_ITME = Klip.ozel("kalkan_itme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -30, -25, 0), kd(0.35F, -72, -18, 0), k(0.6F, -68, -18, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, 1), p(0.35F, 0, 0, -2.5F), p(0.6F, 0, 0, -2), p(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, 42, 0, 0), k(0.35F, 0, 0, 0), k(0.6F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -40, 30, 0), kd(0.35F, -78, 34, 0), k(0.6F, -74, 32, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -5, 12, 0), kd(0.35F, 9, -4, 0), k(0.6F, 7, -3, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.35F, 0, 0, -2), p(0.6F, 0, 0, -1.5F), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.35F, -22, 0, 0), k(0.6F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.35F, 16, 0, 0), k(0.6F, 12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Sol yumruk (düz vuruş): kapı yanda siperde, sol kocaman yumruğu geri çekip (0,15) 0,32'de düz öne savurur. */
	public static final Klip SOL_YUMRUK = Klip.ozel("sol_yumruk", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -40, -22, -12), kd(0.32F, -96, 14, 0), k(0.55F, -90, 12, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, 1.5F), p(0.32F, 0, 0, -2.5F), p(0.55F, 0, 0, -2), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -26, -10, 0), k(0.55F, -24, -10, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, 44, 0, 0), k(0.55F, 44, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, -16, 0), kd(0.32F, 6, 22, 0), k(0.55F, 4, 18, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 0, 10, 0), k(0.32F, 6, -16, 0), k(0.55F, 4, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.32F, -20, 0, 0), k(0.55F, -16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.32F, 14, 0, 0), k(0.55F, 12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kalkan vurma (Q, 0,6 sn): kapıyı iki elle omuz üstüne kaldırır, gövde geriye (0,25); 0,42'de (0,25 sn = gecikme) kapıyı
	 * öne-aşağı çarpar, diz kırılır; toparlanma.
	 */
	public static final Klip KALKAN_VURMA = Klip.ozel("kalkan_vurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -118, -18, 10), kd(0.42F, -62, -16, 0), k(0.7F, -58, -16, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, -40, 0, 0), kd(0.42F, 22, 0, 0), k(0.7F, 18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -120, 30, 0), kd(0.42F, -70, 30, 0), k(0.7F, -66, 28, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, -10, 8, 0), kd(0.42F, 18, -4, 0), k(0.7F, 14, -3, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.25F, 0, 0.5F, 0), p(0.42F, 0, -1.5F, -1.5F), p(0.7F, 0, -1.2F, -1), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -12, 0, 0), k(0.42F, -14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.42F, -26, 0, 4), k(0.7F, -22, 0, 4), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.42F, 18, 0, -4), k(0.7F, 15, 0, -4), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kalkan kaldırma (E, kalkan süresine gerilir): kapıyı yüzünün önüne dik kaldırır, sol omzunu arkasına dayar, öne eğilip
	 * bacaklarını açar; giriş / çıkış ilk ve son %6'da.
	 */
	public static final Klip KALKAN_KALDIRMA = Klip.ozel("kalkan_kaldirma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.06F, -76, -12, 0), k(0.5F, -74, -12, 0), k(0.94F, -76, -12, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.06F, -4, 0, 0), k(0.94F, -4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.06F, -72, 36, 0), k(0.94F, -72, 36, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.06F, 8, 0, 0), k(0.94F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.06F, 6, 0, 0), k(0.94F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.06F, -14, 0, 6), k(0.94F, -14, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.06F, 14, 0, -6), k(0.94F, 14, 0, -6), k(1, 0, 0, 0)))
			.build());

	/** Kapı sıçrama (W, 0,6 sn): çöküp yukarı fırlar, bacaklar toplanır; kapı hep önde dik (kol açısıyla silah dengelenir). */
	public static final Klip KAPI_SICRAMA = Klip.ozel("kapi_sicrama", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, -2, 0), p(0.45F, 0, 7, 0), p(0.8F, 0, 1, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 10, 0, 0), k(0.45F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.45F, -35, 0, 0), k(0.85F, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.45F, 25, 0, 0), k(0.85F, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -40, -14, 0), k(0.45F, -72, -14, 0), k(0.8F, -60, -14, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, 32, 0, 0), k(0.45F, 0, 0, 0), k(0.8F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, 30, 0, -10), k(0.45F, -140, 0, -20), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kalkan dövme (R, 1,0 sn): kapıyı iki elle başının üstüne kaldırır, gövde geriye gerilir (0-0,4); 0,5'te (0,5 sn = gecikme)
	 * kapıyı yere indirir, çöker; 0,75'e dek yerde tutar, toparlanma.
	 */
	public static final Klip KALKAN_DOVME = Klip.ozel("kalkan_dovme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.38F, -160, -20, 0), kd(0.5F, -48, -22, 0), k(0.75F, -46, -22, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.38F, -84, 0, 0), kd(0.5F, 30, 0, 0), k(0.75F, 28, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.38F, -165, 26, 0), kd(0.5F, -60, 30, 0), k(0.75F, -58, 30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.38F, -12, 0, 0), kd(0.5F, 26, 0, 0), k(0.75F, 22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.38F, 0, 0.8F, 0), p(0.5F, 0, -2.5F, -1), p(0.75F, 0, -2.2F, -1), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.38F, -26, 0, 0), k(0.5F, -16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.5F, -36, 0, 6), k(0.75F, -32, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.5F, 24, 0, -6), k(0.75F, 22, 0, -6), k(1, 0, 0, 0)))
			.build());
}

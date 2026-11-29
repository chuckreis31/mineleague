package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.KurtAvci;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.VarlikModeli;
import com.kuzencraft.sampiyonlar.client.model.YaratikParcalari;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import java.util.Map;
import net.minecraft.client.animation.AnimationChannel;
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
 * Kurt Avcı tam modeli (oyuncu modelinin yerine): öne eğik, uzun burunlu gri bir kurt-adam. İnce bel (deri kemer, kemik
 * toka), geniş göğüs, omuzlardan sırta dökülen koyu yele (ense örtüsü + sırt boyunca yele tutamları), alçakta öne uzanan
 * kafa (uzun burun, alt çene, dört köpek dişi, sivri kulaklar, gözlerin üstünde kızıl savaş boyası), uzun kollar (bilekte deri
 * sargı, beyaz tırnaklı pençe), geriye kıvrık (dijitigrad) bacaklar, gür ve sarkık üç parçalı kuyruk. Göğüste çapraz deri
 * kayış (dokuda). Boy ~2,2 blok (kulak uçları biraz üstünde; vuruş kutusu yine oyuncununki), ~50 kutu.
 * <p>
 * Doku 128x128 ({@code araclar/model/kurt_avci.py}); kutuların doku yerleri {@link #YER}'de, betikteki {@code YER} ile aynı.
 * <p>
 * Klipler (kendi kliplerin süreleri {@code lol/sampiyonlar/kurt_avci.json → mcKlipSuresi}):
 * <ul>
 *   <li>düz vuruş sırayla {@link Klipler#PENCE} ve {@link Klipler#SOL_PENCE} (sağ / sol pençe);</li>
 *   <li>Q {@link #ATILMA} (atılma süresi boyunca): ağzı açık öne uzanır, 0,85'te (varış) çene kapanır;</li>
 *   <li>W {@link #KOKLAMA}: burnunu kaldırıp havayı koklar, sonra öne dönüp hırlar;</li>
 *   <li>E {@link #SINME} (hasar azaltma süresi boyunca): sinip kollarını önünde çaprazlar, kulaklar geride, hırlar; uluma anı
 *       sunucunun özel 1'i {@link #ULUMA}: başını göğe kaldırıp ulur;</li>
 *   <li>R {@link #ATLAYIS}: kollar önde, gövde gerili ileri atılır; yakaladığında sunucunun özel 0'ı {@link #BASKI} (bastırma
 *       süresi boyunca): üstüne eğilip altı kez sırayla pençe atar;</li>
 *   <li>geri çağırma {@link Klipler#COKME}.</li>
 * </ul>
 * Sürekli hareket: bakış, nefes (göğüs, çene aralığı), kulak seğirmesi, kuyruk salınımı, sinsi yürüme.
 */
@ModelSahibi(KurtAvci.class)
public final class KurtAvciModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.tam(tanim(), Govde::new).boy(2.2F).birinciSahisKolu(birinciSahisKolu());
		k.duzVurus(Klipler.PENCE).sirayla(Klipler.SOL_PENCE);
		k.ozel(0, BASKI).onizleme(0.1F, 0.25F, 0.6F);
		k.ozel(1, ULUMA).onizleme(0.2F, 0.4F, 0.7F);
		k.yuva(0, ATILMA).toplam("atilmaSure").onizleme(0.3F, 0.85F, 0.95F);
		k.yuva(1, KOKLAMA);
		k.yuva(2, SINME).toplam("sure");
		k.yuva(3, ATLAYIS).onizleme(0.15F, 0.4F, 0.8F);
		k.geriCagirma(Klipler.COKME);
	}

	// --- Doku yerleri: ad → (u, v). Kutu ölçüleri addBox'ta; betikteki YER tablosu ikisini birlikte tutar (aynı olmalı). -----
	private static final Map<String, int[]> YER = Map.ofEntries(
			Map.entry("kalca", new int[] {56, 20}), Map.entry("karin", new int[] {48, 0}), Map.entry("kemer", new int[] {42, 34}),
			Map.entry("toka", new int[] {0, 56}), Map.entry("gogus", new int[] {0, 0}), Map.entry("yele", new int[] {16, 20}),
			Map.entry("kafa", new int[] {88, 20}), Map.entry("ense", new int[] {16, 34}), Map.entry("burun", new int[] {0, 47}),
			Map.entry("cene", new int[] {98, 34}), Map.entry("dis", new int[] {18, 56}), Map.entry("kulak", new int[] {116, 47}),
			Map.entry("kol", new int[] {102, 0}), Map.entry("on_kol", new int[] {0, 20}), Map.entry("el", new int[] {88, 47}),
			Map.entry("pence", new int[] {8, 56}), Map.entry("uyluk", new int[] {80, 0}), Map.entry("baldir", new int[] {0, 34}),
			Map.entry("ayak", new int[] {20, 47}), Map.entry("ayak_tirnak", new int[] {12, 56}), Map.entry("kuyruk1", new int[] {42, 47}),
			Map.entry("kuyruk2", new int[] {78, 34}), Map.entry("kuyruk3", new int[] {58, 47}), Map.entry("tutam_taban", new int[] {74, 47}),
			Map.entry("tutam_uc", new int[] {108, 47}));

	private static CubeListBuilder kup(String ad) {
		int[] uv = YER.get(ad);
		return CubeListBuilder.create().texOffs(uv[0], uv[1]);
	}

	private static CubeListBuilder kup(String ad, boolean ayna) {
		return kup(ad).mirror(ayna);
	}

	/** Yele tutamı: taban + uzun uç, geriye yatık ({@link YaratikParcalari#katli}; tek kemik). */
	private static final YaratikParcalari.Kat[] TUTAM = YaratikParcalari.tutam(74, 47, 2, 3, 5, 108, 47, 1, 3, 3, 0.5F);

	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();

		// Gövde: dar kalça (yerden 14 piksel) → ince bel (kemer, toka) → geniş göğüs; öne eğik (toplam ~0,85 rad)
		PartDefinition kalca = kok.addOrReplaceChild("kalca", kup("kalca").addBox(-4.5F, -3, -3.5F, 9, 6, 7),
				PartPose.offsetAndRotation(0, 10, 2.5F, 0.25F, 0, 0));
		PartDefinition karin = kalca.addOrReplaceChild("karin", kup("karin").addBox(-4.5F, -8, -3.5F, 9, 8, 7)
						.texOffs(YER.get("kemer")[0], YER.get("kemer")[1]).addBox(-5, -2.5F, -4, 10, 2, 8),
				PartPose.offsetAndRotation(0, -2.5F, 0, 0.3F, 0, 0));
		karin.addOrReplaceChild("toka", kup("toka").addBox(-1.5F, -3, -4.6F, 3, 3, 1), PartPose.ZERO);
		PartDefinition gogus = karin.addOrReplaceChild("gogus", kup("gogus").addBox(-7, -10, -5, 14, 10, 10),
				PartPose.offsetAndRotation(0, -7.5F, 0, 0.3F, 0, 0));
		// Yele: omuzların üstü ve arkası koyu tüy örtüsü; sırt boyunca kalçaya inen tutamlar
		gogus.addOrReplaceChild("yele", kup("yele").addBox(-5.5F, -12, -3, 11, 4, 9), PartPose.ZERO);
		YaratikParcalari.katli(gogus, "tutam1", TUTAM, 0, -11.5F, 2, -0.7F);
		YaratikParcalari.katli(gogus, "tutam2", TUTAM, 0, -10, 5.5F, -1.2F);
		YaratikParcalari.katli(gogus, "tutam3", TUTAM, 0, -4.5F, 4.6F, -1.5F);
		YaratikParcalari.katli(karin, "tutam4", TUTAM, 0, -5, 3.2F, -1.4F);

		// Kuyruk: gür, sarkık, uca doğru savrulur
		PartDefinition k1 = kalca.addOrReplaceChild("kuyruk1", kup("kuyruk1").addBox(-1.5F, -1.5F, 0, 3, 3, 5),
				PartPose.offsetAndRotation(0, -1, 3, -0.55F, 0, 0));
		PartDefinition k2 = k1.addOrReplaceChild("kuyruk2", kup("kuyruk2").addBox(-2, -2, 0, 4, 4, 6), PartPose.offsetAndRotation(0, 0.2F, 4.5F, -0.35F, 0, 0));
		k2.addOrReplaceChild("kuyruk3", kup("kuyruk3").addBox(-1.5F, -1.5F, 0, 3, 3, 5), PartPose.offsetAndRotation(0, 0.3F, 5.5F, -0.25F, 0, 0));

		// Kafa: göğsün ön üstünde, alçak; ense örtüsü (yelenin devamı), uzun burun, alt çene, köpek dişleri, sivri kulaklar
		PartDefinition kafa = gogus.addOrReplaceChild("kafa", kup("kafa").addBox(-4, -4, -5, 8, 7, 6),
				PartPose.offsetAndRotation(0, -8.5F, -4, -0.72F, 0, 0));
		kafa.addOrReplaceChild("ense", kup("ense").addBox(-4.5F, -4.5F, -0.5F, 9, 7, 4), PartPose.ZERO);
		kafa.addOrReplaceChild("burun", kup("burun").addBox(-2, -1.5F, -11, 4, 3, 6)
				.texOffs(YER.get("dis")[0], YER.get("dis")[1]).addBox(-2.3F, 1.3F, -10.5F, 1, 2, 1).addBox(1.3F, 1.3F, -10.5F, 1, 2, 1), PartPose.ZERO);
		kafa.addOrReplaceChild("cene", kup("cene").addBox(-2, 0, -6.5F, 4, 2, 7)
				.texOffs(YER.get("dis")[0], YER.get("dis")[1]).addBox(-2.2F, -1.4F, -6, 1, 2, 1).addBox(1.2F, -1.4F, -6, 1, 2, 1),
				PartPose.offsetAndRotation(0, 1.3F, -4.5F, 0.12F, 0, 0));
		for (int y : new int[] {-1, 1}) {
			kafa.addOrReplaceChild(y < 0 ? "sag_kulak" : "sol_kulak", kup("kulak", y > 0).addBox(-1.5F, -5, -0.5F, 3, 5, 1),
					PartPose.offsetAndRotation(2.7F * y, -3.6F, -1.5F, -0.35F, 0, 0.25F * y));
		}

		// Kollar: uzun; bilekte deri sargı (dokuda), pençe + dört beyaz tırnak
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition kol = gogus.addOrReplaceChild(t + "kol", kup("kol", ayna).addBox(-2.5F, -2, -2.5F, 5, 10, 5),
					PartPose.offsetAndRotation(8 * y, -7.5F, -1, -0.8F, 0, -0.15F * y));
			PartDefinition onKol = kol.addOrReplaceChild(t + "on_kol", kup("on_kol", ayna).addBox(-2, -0.5F, -2, 4, 10, 4),
					PartPose.offsetAndRotation(0, 8, 0, -0.45F, 0, 0));
			PartDefinition el = onKol.addOrReplaceChild(t + "el", kup("el", ayna).addBox(-2.5F, 0, -3, 5, 2, 5),
					PartPose.offsetAndRotation(0, 9.5F, 0, 0.3F, 0, 0));
			el.addOrReplaceChild(t + "pence", kup("pence").addBox(-2.4F, 0, -0.5F, 1, 3, 1).addBox(-1.1F, 0, -0.8F, 1, 3, 1)
					.addBox(0.2F, 0, -0.8F, 1, 3, 1).addBox(1.5F, 0, -0.5F, 1, 3, 1), PartPose.offsetAndRotation(0, 1.5F, -2.6F, -0.5F, 0, 0));
		}

		// Bacaklar: uyluk öne, baldır geriye (dijitigrad), ayak yerde; üç tırnak
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition uyluk = kok.addOrReplaceChild(t + "bacak", kup("uyluk", ayna).addBox(-2.5F, -2, -3, 5, 9, 6),
					PartPose.offsetAndRotation(3.6F * y, 10, 3.5F, -0.55F, 0, -0.05F * y));
			PartDefinition baldir = uyluk.addOrReplaceChild(t + "baldir", kup("baldir", ayna).addBox(-2, -1, -2, 4, 9, 4),
					PartPose.offsetAndRotation(0, 6.5F, 0, 1.05F, 0, 0));
			baldir.addOrReplaceChild(t + "ayak", kup("ayak", ayna).addBox(-2.5F, 0, -5, 5, 2, 6)
							.texOffs(YER.get("ayak_tirnak")[0], YER.get("ayak_tirnak")[1]).addBox(-2.2F, 0.8F, -6.5F, 1, 1, 2)
							.addBox(-0.5F, 0.8F, -6.8F, 1, 1, 2).addBox(1.2F, 0.8F, -6.5F, 1, 1, 2),
					PartPose.offsetAndRotation(0, 7.5F, 0, -0.5F, 0, 0.05F * y));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Birinci şahıs: gri ön kol (bilek sargılı), pençe ve kol doğrultusunda dört beyaz tırnak. */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		for (int y : new int[] {-1, 1}) {
			boolean ayna = y > 0;
			PartDefinition kol = kok.addOrReplaceChild(y < 0 ? "sag_kol" : "sol_kol", kup("on_kol", ayna).addBox(-2, -5, -2, 4, 10, 4),
					PartPose.offset(7 * y, 2, 0));
			PartDefinition el = kol.addOrReplaceChild("el", kup("el", ayna).addBox(-2.5F, 0, -3, 5, 2, 5), PartPose.offset(0, 5, 0));
			el.addOrReplaceChild("pence", kup("pence").addBox(-2.4F, 0, -0.5F, 1, 3, 1).addBox(-1.1F, 0, -0.8F, 1, 3, 1)
					.addBox(0.2F, 0, -0.8F, 1, 3, 1).addBox(1.5F, 0, -0.5F, 1, 3, 1), PartPose.offsetAndRotation(0, 1.8F, -1.8F, 0.15F, 0, 0));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Sürekli hareket: bakış, nefes, kulak seğirmesi, kuyruk, yürüme. */
	private static final class Govde extends VarlikModeli {
		private final ModelPart kafa, cene, gogus, karin, sagKol, solKol, sagKulak, solKulak, kuyruk1, kuyruk2, kuyruk3;

		Govde(ModelPart kok) {
			super(kok);
			karin = kok.getChild("kalca").getChild("karin");
			gogus = karin.getChild("gogus");
			kafa = gogus.getChild("kafa");
			cene = kafa.getChild("cene");
			sagKulak = kafa.getChild("sag_kulak");
			solKulak = kafa.getChild("sol_kulak");
			sagKol = gogus.getChild("sag_kol");
			solKol = gogus.getChild("sol_kol");
			kuyruk1 = kok.getChild("kalca").getChild("kuyruk1");
			kuyruk2 = kuyruk1.getChild("kuyruk2");
			kuyruk3 = kuyruk2.getChild("kuyruk3");
		}

		@Override
		protected void poz(AvatarRenderState s) {
			float t = s.ageInTicks;
			float yaw = Mth.clamp(s.yRot, -50, 50) * Mth.DEG_TO_RAD, pitch = Mth.clamp(s.xRot, -35, 35) * Mth.DEG_TO_RAD;
			kafa.yRot += yaw * 0.75F;
			gogus.yRot += yaw * 0.25F;
			kafa.xRot += pitch * 0.7F;
			// Nefes: göğüs kalkar, çene hafif aralık (soluma)
			float nefes = Mth.sin(t * 0.11F);
			gogus.xRot -= nefes * 0.03F;
			karin.y += nefes * 0.2F;
			sagKol.zRot += nefes * 0.03F;
			solKol.zRot -= nefes * 0.03F;
			cene.xRot += (nefes + 1) * 0.06F;
			float segir = Math.max(0, Mth.sin(t * 0.05F) - 0.9F) * 5;
			sagKulak.xRot += Mth.sin(t * 1.4F) * 0.3F * segir;
			solKulak.xRot += Mth.sin(t * 1.2F + 1) * 0.3F * segir;
			// Kuyruk: yavaş yan salınım, uca doğru gecikmeli
			kuyruk1.yRot += Mth.sin(t * 0.08F) * 0.12F;
			kuyruk2.yRot += Mth.sin(t * 0.08F - 0.8F) * 0.18F;
			kuyruk3.yRot += Mth.sin(t * 0.08F - 1.6F) * 0.24F;
			yuru(YURUME, s, 1.8F, 2.5F);
		}
	}

	// --- Klipler -------------------------------------------------------------------------------------------------------
	// Eksenler: x+ = öne eğilme / kol geriye; kol x− = öne kalkar; çene x+ = açılır. Uzunluk yazım çizelgesi (1.0); süre veriden.

	/** Yürüme: sinsi ve yaylı; dijitigrad bacaklar, kollar karşı bacakla sallanır, kuyruk dengeler. */
	private static final Klip YURUME = Klip.ozel("yurume", AnimationDefinition.Builder.withLength(1.0F).looping()
			.addAnimation("sag_bacak", don(k(0, -30, 0, 0), k(0.25F, 0, 0, 0), k(0.5F, 28, 0, 0), k(0.75F, -5, 0, 0), k(1, -30, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 10, 0, 0), k(0.25F, 0, 0, 0), k(0.5F, 5, 0, 0), k(0.75F, 42, 0, 0), k(1, 10, 0, 0)))
			.addAnimation("sag_ayak", don(k(0, 20, 0, 0), k(0.25F, 0, 0, 0), k(0.5F, -33, 0, 0), k(0.75F, -32, 0, 0), k(1, 20, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 28, 0, 0), k(0.25F, -5, 0, 0), k(0.5F, -30, 0, 0), k(0.75F, 0, 0, 0), k(1, 28, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 5, 0, 0), k(0.25F, 42, 0, 0), k(0.5F, 10, 0, 0), k(0.75F, 0, 0, 0), k(1, 5, 0, 0)))
			.addAnimation("sol_ayak", don(k(0, -33, 0, 0), k(0.25F, -32, 0, 0), k(0.5F, 20, 0, 0), k(0.75F, 0, 0, 0), k(1, -33, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 26, 0, 0), k(0.5F, -26, 0, 0), k(1, 26, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -26, 0, 0), k(0.5F, 26, 0, 0), k(1, -26, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.5F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, -18, 0, 0), k(0.5F, 0, 0, 0), k(1, -18, 0, 0)))
			.addAnimation("kalca", tasi(p(0, 0, -0.6F, 0), p(0.25F, 0, 0.5F, 0), p(0.5F, 0, -0.6F, 0), p(0.75F, 0, 0.5F, 0), p(1, 0, -0.6F, 0)))
			.addAnimation("gogus", don(k(0, 0, 6, 0), k(0.5F, 0, -6, 0), k(1, 0, 6, 0)))
			.addAnimation("kafa", don(k(0, 0, -4, 0), k(0.5F, 0, 4, 0), k(1, 0, -4, 0)))
			.addAnimation("kuyruk1", don(k(0, 0, -12, 0), k(0.5F, 0, 12, 0), k(1, 0, -12, 0)))
			.addAnimation("kuyruk2", don(k(0.1F, 0, -14, 0), k(0.6F, 0, 14, 0), k(1.1F, 0, -14, 0)))
			.build());

	/** Q atılma (atılma süresi boyunca, 0,5 sn): ağzı açık, kollar önde gerili uzanır; 0,85'te (varış) çene kapanır. */
	public static final Klip ATILMA = Klip.ozel("atilma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kok", don(k(0, 0, 0, 0), k(0.25F, 18, 0, 0), k(0.8F, 22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -25, 0, 0), k(0.75F, -28, 0, 0), kd(0.85F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", tasi(p(0, 0, 0, 0), p(0.75F, 0, 0, -2), pd(0.85F, 0, -1, -3.5F), p(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.25F, 55, 0, 0), k(0.75F, 60, 0, 0), kd(0.85F, -4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -70, 0, 20), k(0.75F, -80, 0, 15), kd(0.85F, -40, -15, 5), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -70, 0, -20), k(0.75F, -80, 0, -15), kd(0.85F, -40, 15, -5), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.25F, 25, 0, 0), k(0.8F, 20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.25F, -15, 0, 0), k(0.8F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kuyruk1", don(k(0, 0, 0, 0), k(0.25F, 30, 0, 0), k(0.8F, 25, 0, 0), k(1, 0, 0, 0)))
			.build());

	private static final AnimationChannel KOKLA_KAFA = don(k(0, 0, 0, 0), k(0.15F, -38, 0, 0),
			k(0.22F, -34, 5, 0), k(0.29F, -40, -4, 0), k(0.36F, -35, 6, 0), k(0.43F, -40, 0, 0), k(0.6F, 2, 0, 0), k(0.85F, 2, 0, 0), k(1, 0, 0, 0));

	/** W koklama (0,9 sn): burnunu göğe kaldırıp kısa kısa koklar (başı iki yana), sonra öne dönüp hırlar (dişler görünür). */
	public static final Klip KOKLAMA = Klip.ozel("koklama", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kafa", KOKLA_KAFA)
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.5F, 0, 0, 0), k(0.62F, 28, 0, 0), k(0.85F, 24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.15F, -10, 0, 0), k(0.45F, -10, 0, 0), k(0.6F, 8, 0, 0), k(0.85F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kulak", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 0), k(0.5F, -20, 0, 0), k(0.62F, 35, 0, 0), k(0.85F, 35, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kulak", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 0), k(0.5F, -20, 0, 0), k(0.62F, 35, 0, 0), k(0.85F, 35, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.62F, -20, 0, 20), k(0.85F, -20, 0, 20), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.62F, -20, 0, -20), k(0.85F, -20, 0, -20), k(1, 0, 0, 0)))
			.build());

	/**
	 * E savunma (hasar azaltma süresi boyunca, 2,75 sn): siner, kollarını yüzünün önünde çaprazlar, kulaklar
	 * geride, dişleri açık hırlar; sonda doğrulur. Uluma {@link #ULUMA}.
	 */
	public static final Klip SINME = Klip.ozel("sinme", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kok", tasi(p(0, 0, 0, 0), p(0.08F, 0, -2.5F, 0), p(0.94F, 0, -2.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.08F, 14, 0, 0), k(0.94F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.08F, -75, -35, 0), k(0.5F, -72, -32, 0), k(0.94F, -75, -35, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.08F, -80, 40, 0), k(0.5F, -77, 37, 0), k(0.94F, -80, 40, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.08F, -40, 0, 0), k(0.94F, -40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, 0, 0, 0), k(0.08F, -40, 0, 0), k(0.94F, -40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.08F, 10, 0, 0), k(0.94F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.08F, 22, 0, 0), k(0.3F, 18, 0, 0), k(0.6F, 24, 0, 0), k(0.94F, 20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kulak", don(k(0, 0, 0, 0), k(0.08F, 50, 0, 0), k(0.94F, 50, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kulak", don(k(0, 0, 0, 0), k(0.08F, 50, 0, 0), k(0.94F, 50, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.08F, -20, 0, 0), k(0.94F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.08F, -20, 0, 0), k(0.94F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 0, 0, 0), k(0.08F, 25, 0, 0), k(0.94F, 25, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 0, 0, 0), k(0.08F, 25, 0, 0), k(0.94F, 25, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kuyruk1", don(k(0, 0, 0, 0), k(0.08F, -25, 0, 0), k(0.94F, -25, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** E uluma (özel 1, 0,8 sn): göğsü geriye açıp başını göğe kaldırır, ağzı açık ulur (kollar yana), toparlanır. */
	public static final Klip ULUMA = Klip.ozel("uluma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kok", don(k(0, 0, 0, 0), k(0.2F, -15, 0, 0), k(0.75F, -15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.2F, -18, 0, 0), k(0.75F, -16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -60, 0, 0), k(0.45F, -64, 0, 0), k(0.75F, -60, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.2F, 35, 0, 0), k(0.75F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 25, 0, 45), k(0.75F, 25, 0, 40), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, 25, 0, -45), k(0.75F, 25, 0, -40), k(1, 0, 0, 0)))
			.addAnimation("sag_kulak", don(k(0, 0, 0, 0), k(0.2F, 30, 0, 0), k(0.75F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kulak", don(k(0, 0, 0, 0), k(0.2F, 30, 0, 0), k(0.75F, 30, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** R sıçrayış (0,5 sn): çömelip kollar önde ileri atılır, gövde gerili, bacaklar geride. */
	public static final Klip ATLAYIS = Klip.ozel("atlayis", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kok", don(k(0, 0, 0, 0), k(0.15F, 15, 0, 0), k(0.4F, 35, 0, 0), k(0.8F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kok", tasi(p(0, 0, 0, 0), p(0.15F, 0, -2, 0), p(0.4F, 0, 2, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 20, 0, 15), k(0.4F, -120, 0, 15), k(0.8F, -115, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, 20, 0, -15), k(0.4F, -120, 0, -15), k(0.8F, -115, 0, -10), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -30, 0, 0), k(0.4F, 45, 0, 0), k(0.8F, 40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, -30, 0, 0), k(0.4F, 35, 0, 0), k(0.8F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.4F, -30, 0, 0), k(0.8F, -28, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.4F, 45, 0, 0), k(0.8F, 40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kuyruk1", don(k(0, 0, 0, 0), k(0.4F, 35, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * R bastırma (özel 0, bastırma süresi boyunca): hedefin üstüne eğilir, altı kez sırayla (sağ, sol...)
	 * pençe atar (her darbe ~1/6'da bir), arada kafayla dalar.
	 */
	public static final Klip BASKI = Klip.ozel("baski", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kok", don(k(0, 0, 0, 0), k(0.06F, 22, 0, 0), k(0.94F, 22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.06F, -140, 0, 20), kd(0.12F, -35, 0, 5), k(0.22F, -140, 0, 20), kd(0.45F, -35, 0, 5),
					k(0.56F, -140, 0, 20), kd(0.78F, -35, 0, 5), k(0.9F, -60, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -60, 0, -10), k(0.2F, -140, 0, -20), kd(0.28F, -35, 0, -5), k(0.4F, -140, 0, -20),
					kd(0.62F, -35, 0, -5), k(0.72F, -140, 0, -20), kd(0.94F, -35, 0, -5), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.12F, 6, -10, 0), k(0.28F, 6, 10, 0), k(0.45F, 6, -10, 0), k(0.62F, 6, 10, 0),
					k(0.78F, 6, -10, 0), k(0.94F, 6, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, -15, 0, 0), k(0.35F, 20, 0, 0), k(0.5F, -15, 0, 0), k(0.7F, 20, 0, 0), k(0.85F, -15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.1F, 40, 0, 0), k(0.35F, 5, 0, 0), k(0.5F, 40, 0, 0), k(0.7F, 5, 0, 0), k(0.85F, 40, 0, 0), k(1, 0, 0, 0)))
			.build());
}

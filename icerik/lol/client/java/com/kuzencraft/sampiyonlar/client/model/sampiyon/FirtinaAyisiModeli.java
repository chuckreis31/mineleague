package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.FirtinaAyisi;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.VarlikModeli;
import com.kuzencraft.sampiyonlar.client.model.YaratikParcalari;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import java.util.Map;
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
 * Fırtına Ayısı tam modeli (oyuncu modelinin yerine): kar beyazı, kambur, iri omuzlu bir fırtına ayısı. Kalçadan öne eğilen
 * üç parçalı gövde, omuzların arkasında yüksek bir kambur (sırt tepesi kafadan yüksek: uzaktan tanınan siluet), kamburdan
 * kalçaya inen kabarık kürk tutamları (uçları fırtına mavisi), alçakta öne uzanan kafa (kısa burun, alt çene, yuvarlak
 * kulaklar, yanak yeleleri, alnında şimşek izi, parlak mavi gözler), yere uzanan kalın kollar (dirsek arkasında kürk saçağı,
 * koca pençe ve dört koyu mavi-gri tırnak), kalın ve kısa ayı bacakları (taban yere tam basar), küt kuyruk. Sırtta boydan
 * boya mavi şimşek çizgisi (dokuda). Boy ~2,35 blok (vuruş kutusu yine oyuncununki), ~45 kutu.
 * <p>
 * R dönüşümündeki büyüme ölçek özniteliğinden gelir ({@code FirtinaAyisi} → {@code Attributes.SCALE} +%35): çizici
 * modeli, can çubuğunu ve etiketi aynı oranda büyütür, modelde ek iş yok.
 * <p>
 * Doku 128x128 ({@code araclar/model/firtina_ayisi.py}); kutuların doku yerleri {@link #YER}'de, betikteki {@code YER} ile aynı.
 * <p>
 * Klipler (kendi kliplerin süreleri {@code lol/sampiyonlar/firtina_ayisi.json → mcKlipSuresi}):
 * <ul>
 *   <li>düz vuruş sırayla {@link Klipler#PENCE} (sağ) ve {@link Klipler#SOL_PENCE}; Q'nun güçlenen vuruşu sunucunun özel 0'ı
 *       {@link #KALDIRIP_CARPMA}: iki pençeyle başının üstüne kaldırıp önüne çarpar;</li>
 *   <li>Q {@link #HUCUM} (hızlanma süresi boyunca): kükreyip başını indirir, öne eğik hücum duruşunda kalır;</li>
 *   <li>W {@link Klipler#ISIRIK}: ısırık 0,34 × 0,74 sn = 0,25 sn gecikmede kapanır;</li>
 *   <li>E {@link #GOK_CAGRISI}: şaha kalkıp sağ pençesini göğe uzatır, kükrer (0,3), pençeyi öne indirip yıldırımı gösterir;</li>
 *   <li>R {@link #SICRAYIS} (sıçrama süresi 1 sn): çömelir, kollar yukarıda havalanır, 0,9'da iki pençeyle yere iner;</li>
 *   <li>geri çağırma {@link Klipler#COKME}.</li>
 * </ul>
 * Sürekli hareket: bakış, ağır nefes (göğüs, çene), kulak seğirmesi, kürk saçağı ve kuyruk salınımı, ağır yürüme.
 * Birinci şahısta kürklü ön kol ve pençe.
 */
@ModelSahibi(FirtinaAyisi.class)
public final class FirtinaAyisiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.tam(tanim(), Govde::new).boy(2.35F).birinciSahisKolu(birinciSahisKolu());
		k.duzVurus(Klipler.PENCE).sirayla(Klipler.SOL_PENCE);
		k.ozel(0, KALDIRIP_CARPMA).onizleme(0.2F, 0.35F, 0.6F);
		k.yuva(0, HUCUM).toplam("sure").onizleme(0.04F, 0.3F, 0.7F);
		k.yuva(1, Klipler.ISIRIK).onizleme(0.18F, 0.34F, 0.6F);
		k.yuva(2, GOK_CAGRISI).onizleme(0.3F, 0.45F, 0.6F);
		k.yuva(3, SICRAYIS).toplam("sicramaSure").onizleme(0.15F, 0.5F, 0.92F);
		k.geriCagirma(Klipler.COKME);
	}

	// --- Doku yerleri: ad → (u, v). Kutu ölçüleri addBox'ta; betikteki YER tablosu ikisini birlikte tutar (aynı olmalı). -----
	private static final Map<String, int[]> YER = Map.ofEntries(
			Map.entry("kalca", new int[] {0, 25}), Map.entry("karin", new int[] {66, 0}), Map.entry("gogus", new int[] {0, 0}),
			Map.entry("kambur", new int[] {64, 43}), Map.entry("kafa", new int[] {0, 80}), Map.entry("burun", new int[] {40, 80}),
			Map.entry("cene", new int[] {108, 59}), Map.entry("kulak", new int[] {64, 80}), Map.entry("yanak", new int[] {76, 59}),
			Map.entry("kol", new int[] {46, 25}), Map.entry("on_kol", new int[] {74, 25}), Map.entry("sacak", new int[] {0, 69}),
			Map.entry("el", new int[] {0, 59}), Map.entry("pence", new int[] {48, 69}), Map.entry("uyluk", new int[] {36, 43}),
			Map.entry("baldir", new int[] {56, 59}), Map.entry("ayak", new int[] {28, 59}), Map.entry("ayak_tirnak", new int[] {60, 69}),
			Map.entry("kuyruk", new int[] {26, 69}), Map.entry("tutam_taban", new int[] {12, 69}), Map.entry("tutam_uc", new int[] {38, 69}));

	private static CubeListBuilder kup(String ad) {
		int[] uv = YER.get(ad);
		return CubeListBuilder.create().texOffs(uv[0], uv[1]);
	}

	private static CubeListBuilder kup(String ad, boolean ayna) {
		return kup(ad).mirror(ayna);
	}

	/** Kürk tutamı: geniş taban + dar uç (uçlar fırtına mavisi), geriye yatık; {@link YaratikParcalari#katli} ile tek kemik. */
	private static final YaratikParcalari.Kat[] TUTAM = YaratikParcalari.tutam(12, 69, 3, 2, 4, 38, 69, 2, 2, 3, 0);

	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();

		// Gövde: kalça (yerden 13 piksel) → karın → göğüs, her biri öne eğik (toplam ~0,85 rad); göğsün üstünde kambur
		PartDefinition kalca = kok.addOrReplaceChild("kalca", kup("kalca").addBox(-6.5F, -4, -5, 13, 8, 10),
				PartPose.offsetAndRotation(0, 11, 3.5F, 0.2F, 0, 0));
		PartDefinition karin = kalca.addOrReplaceChild("karin", kup("karin").addBox(-7, -9, -5.5F, 14, 10, 11),
				PartPose.offsetAndRotation(0, -3, -0.5F, 0.35F, 0, 0));
		PartDefinition gogus = karin.addOrReplaceChild("gogus", kup("gogus").addBox(-9.5F, -10, -7, 19, 11, 14),
				PartPose.offsetAndRotation(0, -8, -0.5F, 0.3F, 0, 0));
		gogus.addOrReplaceChild("kambur", kup("kambur").addBox(-7.5F, -13, -2, 15, 4, 10), PartPose.ZERO);
		// Kürk tutamları: kamburun tepesinden kalçaya, geriye yatık
		YaratikParcalari.katli(gogus, "tutam1", TUTAM, 0, -12.5F, 1, -0.5F);
		YaratikParcalari.katli(gogus, "tutam2", TUTAM, 0, -12, 6, -1.0F);
		YaratikParcalari.katli(gogus, "tutam3", TUTAM, 0, -6, 7, -1.4F);
		YaratikParcalari.katli(karin, "tutam4", TUTAM, 0, -6.5F, 5.5F, -1.3F);
		YaratikParcalari.katli(kalca, "tutam5", TUTAM, 0, -3.5F, 4, -0.9F);
		kalca.addOrReplaceChild("kuyruk1", kup("kuyruk").addBox(-1.5F, -1.5F, 0, 3, 3, 3), PartPose.offsetAndRotation(0, -1.5F, 4.5F, -0.4F, 0, 0));

		// Kafa: göğsün önünde alçak; eğimi geri alıp ileri bakar. Kısa burun, alt çene, yuvarlak kulaklar, yanak yeleleri
		PartDefinition kafa = gogus.addOrReplaceChild("kafa", kup("kafa").addBox(-5.5F, -5, -8, 11, 9, 9),
				PartPose.offsetAndRotation(0, -7.5F, -7.5F, -0.72F, 0, 0));
		kafa.addOrReplaceChild("burun", kup("burun").addBox(-3, -0.5F, -12.5F, 6, 4, 5), PartPose.ZERO);
		kafa.addOrReplaceChild("cene", kup("cene").addBox(-2.5F, 0, -5, 5, 2, 5), PartPose.offsetAndRotation(0, 3.7F, -7.3F, 0.08F, 0, 0));
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			kafa.addOrReplaceChild(t + "kulak", kup("kulak", y > 0).addBox(-2, -4, -0.5F, 4, 4, 1),
					PartPose.offsetAndRotation(4.3F * y, -4.6F, -3, -0.2F, 0, 0.3F * y));
			kafa.addOrReplaceChild(t + "yanak", kup("yanak", y > 0).addBox(-1, -2, -2, 2, 5, 4),
					PartPose.offsetAndRotation(5.6F * y, 1.2F, -3.5F, 0, 0.3F * -y, 0.45F * y));
		}

		// Kollar: kamburun önünden yere uzanır; dirsek arkasında kürk saçağı, koca pençe + dört tırnak
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition kol = gogus.addOrReplaceChild(t + "kol", kup("kol", ayna).addBox(-3.5F, -2.5F, -3.5F, 7, 11, 7),
					PartPose.offsetAndRotation(10.5F * y, -7, -1.5F, -0.9F, 0, -0.12F * y));
			PartDefinition onKol = kol.addOrReplaceChild(t + "on_kol", kup("on_kol", ayna).addBox(-3, -0.5F, -3, 6, 11, 6),
					PartPose.offsetAndRotation(0, 8.5F, 0, -0.3F, 0, 0.06F * y));
			onKol.addOrReplaceChild(t + "sacak", kup("sacak", ayna).addBox(-2.5F, 0, -0.5F, 5, 6, 1), PartPose.offsetAndRotation(0, 0.5F, 3, 0.35F, 0, 0));
			PartDefinition el = onKol.addOrReplaceChild(t + "el", kup("el", ayna).addBox(-3.5F, 0, -4, 7, 3, 7),
					PartPose.offsetAndRotation(0, 10, 0, 0.3F, 0, 0));
			el.addOrReplaceChild(t + "pence", kup("pence").addBox(-3.2F, 0, -0.5F, 1, 4, 1).addBox(-1.3F, 0, -0.8F, 1, 4, 1)
					.addBox(0.4F, 0, -0.8F, 1, 4, 1).addBox(2.2F, 0, -0.5F, 1, 4, 1), PartPose.offsetAndRotation(0, 2, -3.4F, -0.55F, 0, 0));
		}

		// Bacaklar: kalın ayı bacağı; uyluk öne, baldır geriye, taban yere tam basar; üç kısa tırnak
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition uyluk = kok.addOrReplaceChild(t + "bacak", kup("uyluk", ayna).addBox(-3.5F, -2, -3.5F, 7, 9, 7),
					PartPose.offsetAndRotation(5 * y, 12, 5, -0.35F, 0, -0.05F * y));
			PartDefinition baldir = uyluk.addOrReplaceChild(t + "baldir", kup("baldir", ayna).addBox(-2.5F, -0.5F, -2.5F, 5, 5, 5),
					PartPose.offsetAndRotation(0, 7, 0, 0.55F, 0, 0));
			baldir.addOrReplaceChild(t + "ayak", kup("ayak", ayna).addBox(-3, -1, -6, 6, 2, 8)
							.texOffs(YER.get("ayak_tirnak")[0], YER.get("ayak_tirnak")[1]).addBox(-2.5F, 0, -7.5F, 1, 1, 2)
							.addBox(-0.5F, 0, -7.8F, 1, 1, 2).addBox(1.5F, 0, -7.5F, 1, 1, 2),
					PartPose.offsetAndRotation(0, 4.5F, 0, -0.2F, 0, 0.05F * y));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Birinci şahıs: kürklü ön kol, koca pençe ve kol doğrultusunda dört tırnak (HUD'un yanında). */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		for (int y : new int[] {-1, 1}) {
			boolean ayna = y > 0;
			PartDefinition kol = kok.addOrReplaceChild(y < 0 ? "sag_kol" : "sol_kol", kup("on_kol", ayna).addBox(-3, -6, -3, 6, 11, 6),
					PartPose.offset(7.5F * y, 2, 0));
			PartDefinition el = kol.addOrReplaceChild("el", kup("el", ayna).addBox(-3.5F, 0, -4, 7, 3, 7), PartPose.offset(0, 4.5F, 0));
			el.addOrReplaceChild("pence", kup("pence").addBox(-3.2F, 0, -0.5F, 1, 4, 1).addBox(-1.3F, 0, -0.8F, 1, 4, 1)
					.addBox(0.4F, 0, -0.8F, 1, 4, 1).addBox(2.2F, 0, -0.5F, 1, 4, 1), PartPose.offsetAndRotation(0, 2.5F, -2.6F, 0.15F, 0, 0));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Sürekli hareket: bakış, ağır nefes, kulak seğirmesi, saçak ve kuyruk, yürüme. */
	private static final class Govde extends VarlikModeli {
		private final ModelPart kafa, cene, gogus, karin, sagKol, solKol, sagKulak, solKulak, sagSacak, solSacak, kuyruk;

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
			sagSacak = sagKol.getChild("sag_on_kol").getChild("sag_sacak");
			solSacak = solKol.getChild("sol_on_kol").getChild("sol_sacak");
			kuyruk = kok.getChild("kalca").getChild("kuyruk1");
		}

		@Override
		protected void poz(AvatarRenderState s) {
			float t = s.ageInTicks;
			float yaw = Mth.clamp(s.yRot, -50, 50) * Mth.DEG_TO_RAD, pitch = Mth.clamp(s.xRot, -35, 35) * Mth.DEG_TO_RAD;
			kafa.yRot += yaw * 0.75F;
			gogus.yRot += yaw * 0.25F;
			kafa.xRot += pitch * 0.7F;
			// Ağır nefes: göğüs kalkar, kollar açılır, çene aralanır
			float nefes = Mth.sin(t * 0.07F);
			gogus.xRot -= nefes * 0.035F;
			karin.y += nefes * 0.3F;
			sagKol.zRot += nefes * 0.025F;
			solKol.zRot -= nefes * 0.025F;
			cene.xRot += (nefes + 1) * 0.05F;
			// Kulak seğirmesi: ara sıra kısa bir titreme
			float segir = Math.max(0, Mth.sin(t * 0.045F) - 0.92F) * 6;
			sagKulak.zRot += Mth.sin(t * 1.3F) * 0.25F * segir;
			solKulak.zRot -= Mth.sin(t * 1.1F + 1) * 0.25F * segir;
			kuyruk.yRot += Mth.sin(t * 0.1F) * 0.12F;
			yuru(YURUME, s, 1.5F, 2.5F);
			// yürürken saçaklar geriye savrulur
			float savrulma = Math.min(s.walkAnimationSpeed * 2.5F, 1);
			sagSacak.xRot += savrulma * 0.4F + Mth.sin(t * 0.3F) * 0.08F * savrulma;
			solSacak.xRot += savrulma * 0.4F + Mth.sin(t * 0.3F + 1) * 0.08F * savrulma;
		}
	}

	// --- Klipler -------------------------------------------------------------------------------------------------------
	// Eksenler: x+ = öne eğilme / kol geriye; kol x− = öne kalkar; çene x+ = açılır. Uzunluk yazım çizelgesi (1.0); süre veriden.

	/** Yürüme: ağır ve sallantılı; kambur yalpalar, kollar karşı bacakla öne savrulur, ön kol yere pençe atar gibi. */
	private static final Klip YURUME = Klip.ozel("yurume", AnimationDefinition.Builder.withLength(1.0F).looping()
			.addAnimation("sag_bacak", don(k(0, -26, 0, 0), k(0.5F, 22, 0, 0), k(1, -26, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 4, 0, 0), k(0.5F, 0, 0, 0), k(0.75F, 30, 0, 0), k(1, 4, 0, 0)))
			.addAnimation("sag_ayak", don(k(0, 20, 0, 0), k(0.5F, -20, 0, 0), k(0.75F, -24, 0, 0), k(1, 20, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 22, 0, 0), k(0.5F, -26, 0, 0), k(1, 22, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 0, 0, 0), k(0.25F, 30, 0, 0), k(0.5F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_ayak", don(k(0, -20, 0, 0), k(0.25F, -24, 0, 0), k(0.5F, 20, 0, 0), k(1, -20, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 24, 0, 0), k(0.5F, -26, 0, 0), k(1, 24, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -26, 0, 0), k(0.5F, 24, 0, 0), k(1, -26, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 10, 0, 0), k(0.5F, -20, 0, 0), k(1, 10, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, -20, 0, 0), k(0.5F, 10, 0, 0), k(1, -20, 0, 0)))
			.addAnimation("kalca", tasi(p(0, 0, -0.6F, 0), p(0.25F, 0, 0.5F, 0), p(0.5F, 0, -0.6F, 0), p(0.75F, 0, 0.5F, 0), p(1, 0, -0.6F, 0)))
			.addAnimation("gogus", don(k(0, 0, 7, 3), k(0.5F, 0, -7, -3), k(1, 0, 7, 3)))
			.addAnimation("kafa", don(k(0, 0, -6, -2), k(0.5F, 0, 6, 2), k(1, 0, -6, -2)))
			.addAnimation("kuyruk1", don(k(0, 0, -15, 0), k(0.5F, 0, 15, 0), k(1, 0, -15, 0)))
			.build());
	/** Q güçlenen vuruşu (özel 0, 0,6 sn): iki pençeyle kavrayıp başının üstüne kaldırır, 0,35'te önüne çarpar. */
	public static final Klip KALDIRIP_CARPMA = Klip.ozel("kaldirip_carpma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, -60, 0, 10), k(0.22F, -170, 0, 8), kd(0.35F, -30, 0, 5), k(0.6F, -25, 0, 5), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -60, 0, -10), k(0.22F, -170, 0, -8), kd(0.35F, -30, 0, -5), k(0.6F, -25, 0, -5), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.22F, -30, 0, 0), kd(0.35F, 5, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, 0, 0, 0), k(0.22F, -30, 0, 0), kd(0.35F, 5, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("karin", don(k(0, 0, 0, 0), k(0.22F, -24, 0, 0), kd(0.35F, 16, 0, 0), k(0.6F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.22F, -12, 0, 0), kd(0.35F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.22F, -20, 0, 0), kd(0.35F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.22F, 35, 0, 0), k(0.5F, 10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Q hücum (hızlanma süresi boyunca, 4 sn): ilk anda başını kaldırıp kükrer, sonra kambur öne iner, kafa
	 * alçakta ileri bakar, kollar önde: hücum duruşu; sonda doğrulur.
	 */
	public static final Klip HUCUM = Klip.ozel("hucum", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.04F, -30, 0, 0), k(0.09F, -26, 0, 0), k(0.14F, -12, 0, 0), k(0.95F, -12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.04F, 45, 0, 0), k(0.1F, 40, 0, 0), k(0.14F, 8, 0, 0), k(0.95F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("karin", don(k(0, 0, 0, 0), k(0.04F, -10, 0, 0), k(0.14F, 10, 0, 0), k(0.95F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.14F, 8, 0, 0), k(0.95F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.04F, 20, 0, 25), k(0.14F, -15, 0, 5), k(0.95F, -15, 0, 5), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.04F, 20, 0, -25), k(0.14F, -15, 0, -5), k(0.95F, -15, 0, -5), k(1, 0, 0, 0)))
			.addAnimation("kok", tasi(p(0, 0, 0, 0), p(0.14F, 0, -1.5F, 0), p(0.95F, 0, -1.5F, 0), p(1, 0, 0, 0)))
			.build());

	/**
	 * E gök çağrısı (0,9 sn): şaha kalkar, sağ pençesini göğe uzatır ve 0,3'te kükrer (yıldırımı çağırır), 0,45'te pençeyi
	 * hedefe doğru indirir, toparlanır.
	 */
	public static final Klip GOK_CAGRISI = Klip.ozel("gok_cagrisi", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kok", don(k(0, 0, 0, 0), k(0.25F, -18, 0, 0), k(0.4F, -18, 0, 0), kd(0.5F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -175, 0, 15), k(0.4F, -180, 0, 12), kd(0.5F, -70, -10, 0), k(0.7F, -60, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.25F, 10, 0, 0), k(0.5F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -30, 0, -35), k(0.5F, 10, 0, -15), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -35, 0, 0), k(0.4F, -38, 0, 0), kd(0.5F, -5, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.25F, 20, 0, 0), kd(0.3F, 55, 0, 0), k(0.45F, 50, 0, 0), k(0.6F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.25F, -10, 10, 0), k(0.4F, -10, 10, 0), kd(0.5F, 6, -8, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * R sıçrayış (sıçrama süresi 1 sn; yüksekliği sunucunun hareketi verir): çömelir (0,15), kollar havada
	 * gövde gerili uçar, 0,9'da iki pençeyle yere iner (iniş darbesi), toparlanmaya kalmadan klip biter.
	 */
	public static final Klip SICRAYIS = Klip.ozel("sicrayis", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kok", tasi(p(0, 0, 0, 0), p(0.15F, 0, -3, 0), p(0.3F, 0, 0, 0), p(0.88F, 0, 0, 0), pd(0.94F, 0, -2.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("kok", don(k(0, 0, 0, 0), k(0.15F, 8, 0, 0), k(0.3F, -15, 0, 0), k(0.75F, -10, 0, 0), kd(0.92F, 18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 30, 0, 20), k(0.35F, -165, 0, 30), k(0.75F, -170, 0, 25), kd(0.92F, -45, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, 30, 0, -20), k(0.35F, -165, 0, -30), k(0.75F, -170, 0, -25), kd(0.92F, -45, 0, -10), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -40, 0, 0), k(0.35F, 25, 0, 0), k(0.75F, -35, 0, 0), k(0.92F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, -40, 0, 0), k(0.35F, 25, 0, 0), k(0.75F, -35, 0, 0), k(0.92F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 0, 0, 0), k(0.15F, 50, 0, 0), k(0.35F, 10, 0, 0), k(0.75F, 50, 0, 0), k(0.92F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 0, 0, 0), k(0.15F, 50, 0, 0), k(0.35F, 10, 0, 0), k(0.75F, 50, 0, 0), k(0.92F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.35F, -25, 0, 0), k(0.75F, -20, 0, 0), k(0.92F, 5, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.35F, 40, 0, 0), k(0.75F, 35, 0, 0), k(0.92F, 50, 0, 0), k(1, 0, 0, 0)))
			.build());
}

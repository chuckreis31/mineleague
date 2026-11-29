package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.o;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.olcek;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.AgitHortlagi;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.VarlikModeli;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/**
 * Ağıt Hortlağı tam modeli (oyuncu modelinin yerine): uzun, sıska, kambur bir ölü ozan. Koyu deniz yeşili cüppe: dar göğüs,
 * omuzlarda yırtık uçlu pelerin yakası, mor kuşaklı ince bel, aşağı doğru genişleyen ve yere değmeden yırtık uçlarla biten
 * etek, arkasında sallanan iki paçavra şerit; sivri, öne taşan kukuleta (yüz iki piksel içeride, gölgede: soluk kafatası
 * yüz, yeşil parlayan göz çukurları, dikişli ağız), boynunda kemik kolye ve kafatası pandantif, sırtında kemik lir. Uzun
 * kollar: geniş ağızlı yırtık yenler, sıska kemik eller; eteğin altından kemik ayaklar görünür. Boy ~2,7 blok.
 * <p>
 * Görünüş bayrağı {@link AgitHortlagi#BAYRAK_HORTLAK}: hortlak süresince kukuletanın tepesinde ve iki omuzda yeşil ruh alevi.
 * <p>
 * Doku 128x128 ({@code araclar/model/agit_hortlagi.py}); kutuların doku yerleri {@link #YER}'de, betikteki {@code YER} ile aynı.
 * <p>
 * Klipler (süreleri {@code lol/sampiyonlar/agit_hortlagi.json → mcKlipSuresi}):
 * <ul>
 *   <li>düz vuruş sırayla {@link #EL_SAVURMA} ve {@link #SOL_EL_SAVURMA}: kemik eli omuzdan öne silker (0,36);</li>
 *   <li>Q {@link #TOPRAK_CAGIRMA} (0,75 sn): sağ eli avucu yukarı kaldırır (0,2), 0,4'te yere doğru indirip işaret eder,
 *       patlamaya (0,528 sn) dek tutar;</li>
 *   <li>W {@link #KOL_ACMA} (0,7 sn): iki kolu önünde çaprazlar, 0,4'te iki yana yayar (perde açılır);</li>
 *   <li>E {@link #AURA_ACMA} (0,6 sn): kollar aşağı-yana açılır, baş eğilir, etek kabarır, hafifçe yükselir;</li>
 *   <li>R {@link #SARKI} (kanal süresi, 3 sn; kesilirse sunucu durdurur): kollar göğe kalkar, baş geriye, çene açık
 *       sallanarak söyler, havalanır; sonunda kollar aşağı iner;</li>
 *   <li>geri çağırma {@link #SUZULME} (döngülü): havada süzülür, eller göğüste birleşik, baş eğik.</li>
 * </ul>
 * Sürekli hareket: bakış, havada süzülür gibi hafif inip kalkma, etek ve paçavralar dalgalanır, yenler sallanır, kukuleta
 * ucu salınır; sürüklenen, kısa adımlı yürüme. Birinci şahısta yırtık yen ve kemik el.
 */
@ModelSahibi(AgitHortlagi.class)
public final class AgitHortlagiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.tam(tanim(), Govde::new).boy(2.7F).birinciSahisKolu(birinciSahisKolu());
		k.duzVurus(EL_SAVURMA).sirayla(SOL_EL_SAVURMA);
		k.yuva(0, TOPRAK_CAGIRMA).onizleme(0.2F, 0.4F, 0.7F);
		k.yuva(1, KOL_ACMA).onizleme(0.2F, 0.4F, 0.7F);
		k.yuva(2, AURA_ACMA).onizleme(0.2F, 0.45F, 0.7F);
		k.yuva(3, SARKI).toplam("kanal").onizleme(0.1F, 0.5F, 0.94F);
		k.geriCagirma(SUZULME);
		k.goster("ruh_alevi", AgitHortlagi.BAYRAK_HORTLAK);
		k.goster("sag_ruh_izi", AgitHortlagi.BAYRAK_HORTLAK);
		k.goster("sol_ruh_izi", AgitHortlagi.BAYRAK_HORTLAK);
	}

	// --- Doku yerleri: ad → (u, v). Kutu ölçüleri addBox'ta; betikteki YER tablosu ikisini birlikte tutar (aynı olmalı). -----
	static final Map<String, int[]> YER = Map.ofEntries(
			Map.entry("gogus", new int[] {0, 0}), Map.entry("pelerin", new int[] {32, 0}), Map.entry("karin", new int[] {70, 0}),
			Map.entry("kalca", new int[] {94, 0}), Map.entry("etek", new int[] {0, 15}), Map.entry("parca", new int[] {36, 15}),
			Map.entry("kafa", new int[] {44, 15}), Map.entry("cene", new int[] {72, 15}), Map.entry("kukuleta", new int[] {0, 33}),
			Map.entry("uc1", new int[] {38, 33}), Map.entry("uc2", new int[] {62, 33}), Map.entry("kolye", new int[] {74, 33}),
			Map.entry("kolye_kafa", new int[] {90, 33}), Map.entry("kol", new int[] {0, 52}), Map.entry("on_kol", new int[] {16, 52}),
			Map.entry("el", new int[] {36, 52}), Map.entry("bacak", new int[] {46, 52}), Map.entry("baldir", new int[] {54, 52}),
			Map.entry("ayak", new int[] {62, 52}), Map.entry("lir_kol", new int[] {78, 52}), Map.entry("lir_bar", new int[] {82, 52}),
			Map.entry("lir_taban", new int[] {82, 55}), Map.entry("tel", new int[] {94, 55}), Map.entry("alev", new int[] {100, 52}),
			Map.entry("alev_yan", new int[] {110, 52}));

	private static final Set<Direction> KUZEY = EnumSet.of(Direction.NORTH), BATI = EnumSet.of(Direction.WEST), GUNEY = EnumSet.of(Direction.SOUTH);

	private static CubeListBuilder kup(String ad) {
		int[] uv = YER.get(ad);
		return CubeListBuilder.create().texOffs(uv[0], uv[1]);
	}

	private static CubeListBuilder kup(String ad, boolean ayna) {
		return kup(ad).mirror(ayna);
	}

	/** Ruh alevi: çapraz iki düzlem (5x7, tek yüzlü: önden ve yandan görünür), tabanı (0, 0, 0)'da, yukarı uzanır. */
	private static CubeListBuilder alev() {
		int[] n = YER.get("alev"), w = YER.get("alev_yan");
		return CubeListBuilder.create().texOffs(n[0], n[1]).addBox(-2.5F, -7, 0, 5, 7, 0, KUZEY)
				.texOffs(w[0], w[1]).addBox(0, -7, -2.5F, 0, 7, 5, BATI);
	}

	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();

		// Gövde: kalça (yerden 13 piksel) → ince bel → dar göğüs; belden ve göğüsten öne kambur
		PartDefinition kalca = kok.addOrReplaceChild("kalca", kup("kalca").addBox(-4, -2, -3, 8, 4, 6),
				PartPose.offsetAndRotation(0, 11, 1, 0.05F, 0, 0));
		// Etek: kalçadan yere dek genişleyen cüppe (yırtık alt kenar saydam), arkada iki paçavra şerit
		PartDefinition etek = kalca.addOrReplaceChild("etek", kup("etek").addBox(-5, 0, -4, 10, 10, 8), PartPose.offset(0, 1.5F, 0));
		for (int y : new int[] {-1, 1})
			etek.addOrReplaceChild(y < 0 ? "sag_parca" : "sol_parca", kup("parca", y > 0).addBox(-1.5F, 0, -0.5F, 3, 6, 1),
					PartPose.offsetAndRotation(2.5F * y, 3.5F, 4.1F, 0.1F, 0, 0.08F * y));
		PartDefinition karin = kalca.addOrReplaceChild("karin", kup("karin").addBox(-3.5F, -7, -2.5F, 7, 7, 5),
				PartPose.offsetAndRotation(0, -1.5F, 0, 0.15F, 0, 0));
		PartDefinition gogus = karin.addOrReplaceChild("gogus", kup("gogus").addBox(-5, -9, -3, 10, 9, 6),
				PartPose.offsetAndRotation(0, -6.5F, 0, 0.3F, 0, 0));
		gogus.addOrReplaceChild("pelerin", kup("pelerin").addBox(-6, -9.5F, -3.5F, 12, 4, 7), PartPose.ZERO);
		// Kemik kolye (oyuk desenli ince levha) ve kafatası pandantif
		PartDefinition kolye = gogus.addOrReplaceChild("kolye", kup("kolye").addBox(-3.5F, -5.5F, -3.7F, 7, 3, 1), PartPose.ZERO);
		kolye.addOrReplaceChild("kolye_kafa", kup("kolye_kafa").addBox(-1, -2.6F, -4.1F, 2, 2, 1), PartPose.ZERO);
		// Sırtta kemik lir: iki kol, üst çubuk, taban, teller (arkadan görünen tek yüz); sırta çapraz asılı
		PartDefinition lir = gogus.addOrReplaceChild("lir", kup("lir_taban").addBox(-2, 3, -0.5F, 4, 2, 1)
						.texOffs(82, 52).addBox(-2.5F, -4.2F, -0.5F, 5, 1, 1)
						.texOffs(94, 55).addBox(-1.5F, -3.2F, 0.2F, 3, 6, 0, GUNEY),
				PartPose.offsetAndRotation(-0.5F, -4.5F, 4.2F, 0.1F, 0, 0.45F));
		for (int y : new int[] {-1, 1}) // lirin kolları: tabandan dışa açılan iki kemik boynuz
			lir.addOrReplaceChild(y < 0 ? "lir_sag" : "lir_sol", kup("lir_kol").addBox(-0.5F, -6.5F, -0.5F, 1, 6, 1),
					PartPose.offsetAndRotation(1.6F * y, 3.5F, 0, 0, 0, 0.2F * y));

		// Kafa: kukuletanın içinde iki piksel geride soluk kafatası yüz; ayrı çene (dikişli ağız); kukuleta öne taşar, tepesi sivri
		PartDefinition kafa = gogus.addOrReplaceChild("kafa", kup("kafa").addBox(-3.5F, -7, -3.5F, 7, 7, 7),
				PartPose.offsetAndRotation(0, -9.5F, -0.5F, -0.3F, 0, 0));
		kafa.addOrReplaceChild("cene", kup("cene").addBox(-3, 0, -4, 6, 2, 5), PartPose.offset(0, -2, 0.3F));
		PartDefinition kukuleta = kafa.addOrReplaceChild("kukuleta", kup("kukuleta").addBox(-4.5F, -8.5F, -5.5F, 9, 9, 10), PartPose.ZERO);
		PartDefinition uc1 = kukuleta.addOrReplaceChild("kukuleta_uc", kup("uc1").addBox(-3, -3, -3, 6, 3, 6),
				PartPose.offsetAndRotation(0, -8, 0.5F, -0.3F, 0, 0));
		uc1.addOrReplaceChild("kukuleta_uc2", kup("uc2").addBox(-1.5F, -3, -1.5F, 3, 3, 3), PartPose.offsetAndRotation(0, -2.5F, 0.5F, -0.35F, 0, 0));
		kukuleta.addOrReplaceChild("ruh_alevi", alev(), PartPose.offset(0, -10, 0.5F));
		for (int y : new int[] {-1, 1})
			gogus.addOrReplaceChild(y < 0 ? "sag_ruh_izi" : "sol_ruh_izi", alev(), PartPose.offsetAndRotation(5 * y, -9.5F, 0.5F, 0, 0, 0.25F * y));

		// Kollar: dar omuz, ince yen, geniş ağızlı yırtık yen (ön kol), sıska kemik el (oyuk parmaklar)
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition kol = gogus.addOrReplaceChild(t + "kol", kup("kol", ayna).addBox(-2, -1.5F, -2, 4, 9, 4),
					PartPose.offsetAndRotation(6 * y, -7.5F, 0, -0.35F, 0, -0.08F * y));
			PartDefinition onKol = kol.addOrReplaceChild(t + "on_kol", kup("on_kol", ayna).addBox(-2.5F, -0.5F, -2.5F, 5, 8, 5),
					PartPose.offsetAndRotation(0, 7, 0, -0.25F, 0, 0));
			onKol.addOrReplaceChild(t + "el", kup("el", ayna).addBox(-1, 0, -1.5F, 2, 5, 3), PartPose.offsetAndRotation(0, 6.5F, 0, 0.1F, 0, 0));
		}

		// Bacaklar: eteğin içinde sıska kemik bacaklar; yalnız ayaklar eteğin altından görünür
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition uyluk = kok.addOrReplaceChild(t + "bacak", kup("bacak", ayna).addBox(-1, -1, -1, 2, 6, 2),
					PartPose.offsetAndRotation(2 * y, 12, 1, -0.1F, 0, 0));
			PartDefinition baldir = uyluk.addOrReplaceChild(t + "baldir", kup("baldir", ayna).addBox(-1, 0, -1, 2, 6, 2),
					PartPose.offsetAndRotation(0, 5, 0, 0.15F, 0, 0));
			baldir.addOrReplaceChild(t + "ayak", kup("ayak", ayna).addBox(-1.5F, -1, -3.5F, 3, 2, 5), PartPose.offsetAndRotation(0, 6, 0, -0.05F, 0, 0));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Birinci şahıs: yırtık yen ve sıska kemik el (HUD'un yanında). */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		for (int y : new int[] {-1, 1}) {
			boolean ayna = y > 0;
			PartDefinition kol = kok.addOrReplaceChild(y < 0 ? "sag_kol" : "sol_kol", kup("on_kol", ayna).addBox(-2.5F, -6, -2.5F, 5, 8, 5),
					PartPose.offset(6.5F * y, 2, 0));
			kol.addOrReplaceChild("el", kup("el", ayna).addBox(-1, 0, -1.5F, 2, 5, 3), PartPose.offset(0, 1.5F, 0));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Sürekli hareket: bakış, süzülme, etek / paçavra / yen / kukuleta ucu salınımı, ruh alevi titremesi, yürüme. */
	private static final class Govde extends VarlikModeli {
		private final ModelPart kalca, etek, sagParca, solParca, gogus, kafa, kukuletaUc, sagOnKol, solOnKol, alev, sagIz, solIz;

		Govde(ModelPart kok) {
			super(kok);
			kalca = kok.getChild("kalca");
			etek = kalca.getChild("etek");
			sagParca = etek.getChild("sag_parca");
			solParca = etek.getChild("sol_parca");
			gogus = kalca.getChild("karin").getChild("gogus");
			kafa = gogus.getChild("kafa");
			ModelPart kukuleta = kafa.getChild("kukuleta");
			kukuletaUc = kukuleta.getChild("kukuleta_uc");
			alev = kukuleta.getChild("ruh_alevi");
			sagIz = gogus.getChild("sag_ruh_izi");
			solIz = gogus.getChild("sol_ruh_izi");
			sagOnKol = gogus.getChild("sag_kol").getChild("sag_on_kol");
			solOnKol = gogus.getChild("sol_kol").getChild("sol_on_kol");
		}

		private static void titret(ModelPart a, float t, float faz) {
			a.yScale = 0.8F + 0.3F * Mth.abs(Mth.sin(t * 0.35F + faz));
			a.xScale = a.zScale = 0.9F + 0.15F * Mth.sin(t * 0.5F + faz);
			a.yRot += t * 0.08F;
		}

		@Override
		protected void poz(AvatarRenderState s) {
			float t = s.ageInTicks;
			float yaw = Mth.clamp(s.yRot, -50, 50) * Mth.DEG_TO_RAD, pitch = Mth.clamp(s.xRot, -35, 35) * Mth.DEG_TO_RAD;
			kafa.yRot += yaw * 0.75F;
			gogus.yRot += yaw * 0.25F;
			kafa.xRot += pitch * 0.7F;
			// Süzülme: gövde ağır ağır iner kalkar, etek ve paçavralar gecikmeyle dalgalanır
			float suz = Mth.sin(t * 0.05F);
			kalca.y += suz * 0.6F;
			etek.xRot += Mth.sin(t * 0.07F) * 0.04F;
			etek.zRot += Mth.sin(t * 0.05F + 1) * 0.03F;
			sagParca.xRot += Mth.sin(t * 0.11F) * 0.18F;
			solParca.xRot += Mth.sin(t * 0.11F + 1.3F) * 0.18F;
			sagOnKol.zRot += Mth.sin(t * 0.06F) * 0.04F;
			solOnKol.zRot -= Mth.sin(t * 0.06F + 0.7F) * 0.04F;
			kukuletaUc.zRot += Mth.sin(t * 0.06F + 2) * 0.08F;
			titret(alev, t, 0);
			titret(sagIz, t, 1.7F);
			titret(solIz, t, 3.1F);
			yuru(YURUME, s, 1.3F, 2.5F);
			// yürürken paçavralar ve etek arkaya savrulur
			float savrulma = Math.min(s.walkAnimationSpeed * 2.5F, 1);
			sagParca.xRot += savrulma * 0.5F;
			solParca.xRot += savrulma * 0.5F;
			etek.xRot -= savrulma * 0.08F;
		}
	}

	// --- Klipler -------------------------------------------------------------------------------------------------------
	// Eksenler: x+ = öne eğilme / kol geriye; kol x− = öne kalkar; sağ kol z+ = yana açılır. Uzunluk yazım çizelgesi (1.0).

	/** Yürüme: sürüklenen kısa adımlar (eteğin altında), gövde yalpalar, uzun kollar gevşek sallanır. */
	private static final Klip YURUME = Klip.ozel("yurume", AnimationDefinition.Builder.withLength(1.0F).looping()
			.addAnimation("sag_bacak", don(k(0, -22, 0, 0), k(0.5F, 18, 0, 0), k(1, -22, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 4, 0, 0), k(0.5F, 0, 0, 0), k(0.75F, 26, 0, 0), k(1, 4, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 18, 0, 0), k(0.5F, -22, 0, 0), k(1, 18, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 0, 0, 0), k(0.25F, 26, 0, 0), k(0.5F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 14, 0, 0), k(0.5F, -14, 0, 0), k(1, 14, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -14, 0, 0), k(0.5F, 14, 0, 0), k(1, -14, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0.1F, 6, 0, 0), k(0.6F, -10, 0, 0), k(1.1F, 6, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0.1F, -10, 0, 0), k(0.6F, 6, 0, 0), k(1.1F, -10, 0, 0)))
			.addAnimation("etek", don(k(0, 0, 0, 3), k(0.5F, 0, 0, -3), k(1, 0, 0, 3)))
			.addAnimation("kalca", tasi(p(0, 0, -0.4F, 0), p(0.25F, 0, 0.3F, 0), p(0.5F, 0, -0.4F, 0), p(0.75F, 0, 0.3F, 0), p(1, 0, -0.4F, 0)))
			.addAnimation("gogus", don(k(0, 0, 4, 2), k(0.5F, 0, -4, -2), k(1, 0, 4, 2)))
			.addAnimation("kafa", don(k(0, 0, -3, 0), k(0.5F, 0, 3, 0), k(1, 0, -3, 0)))
			.build());

	private static Klip elSavurma(String ad, String kol, String onKol, String el, String karsi, float y) {
		return Klip.ozel(ad, AnimationDefinition.Builder.withLength(1.0F)
				.addAnimation(kol, don(k(0, 0, 0, 0), k(0.2F, -75, 25 * y, 30 * y), kd(0.36F, -85, -20 * y, -5 * y), k(0.6F, -50, -10 * y, 0), k(1, 0, 0, 0)))
				.addAnimation(onKol, don(k(0, 0, 0, 0), k(0.2F, -70, 0, 0), kd(0.36F, 5, 0, 0), k(1, 0, 0, 0)))
				.addAnimation(el, don(k(0, 0, 0, 0), k(0.2F, 40, 0, 0), kd(0.36F, -35, 0, 0), k(1, 0, 0, 0)))
				.addAnimation(karsi, don(k(0, 0, 0, 0), k(0.3F, 15, 0, -10 * y), k(1, 0, 0, 0)))
				.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.2F, -5, 15 * y, 0), kd(0.36F, 6, -14 * y, 0), k(1, 0, 0, 0)))
				.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 0, -8 * y, 0), k(0.36F, 4, 8 * y, 0), k(1, 0, 0, 0)))
				.build());
	}

	/** Düz vuruş (sağ): kemik eli omzunun önüne çeker (0,2), 0,36'da öne silker (büyü fırlatır), yen savrulur. */
	public static final Klip EL_SAVURMA = elSavurma("el_savurma", "sag_kol", "sag_on_kol", "sag_el", "sol_kol", 1);
	/** Düz vuruş (sol, {@link #EL_SAVURMA}'nın aynası). */
	public static final Klip SOL_EL_SAVURMA = elSavurma("sol_el_savurma", "sol_kol", "sol_on_kol", "sol_el", "sag_kol", -1);

	/**
	 * Q toprak çağırma (0,75 sn): sağ eli avucu yukarı göğsünün önüne kaldırır (0,2), 0,4'te öne-aşağı indirip parmakla yere
	 * işaret eder (0,3 sn), patlama anına (0,528 sn = 0,7) dek tutar, geri çeker.
	 */
	public static final Klip TOPRAK_CAGIRMA = Klip.ozel("toprak_cagirma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -110, -25, 15), kd(0.4F, -55, -10, 5), k(0.75F, -55, -10, 5), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.2F, -60, 0, 0), kd(0.4F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_el", don(k(0, 0, 0, 0), k(0.2F, -60, 0, 0), kd(0.4F, 30, 0, 0), k(0.75F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.2F, -10, 8, 0), kd(0.4F, 10, -5, 0), k(0.75F, 8, -5, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -10, 0, 0), k(0.4F, 18, 0, 0), k(0.75F, 15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, 10, 0, -15), k(0.75F, 10, 0, -15), k(1, 0, 0, 0)))
			.build());

	/** W kol açma (0,7 sn): iki kolu önünde çaprazlar (0,2), 0,4'te iki yana yayar, avuçlar dışarı; yavaşça indirir. */
	public static final Klip KOL_ACMA = Klip.ozel("kol_acma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -75, -40, -15), kd(0.4F, -80, 25, 70), k(0.7F, -70, 20, 60), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -75, 40, 15), kd(0.4F, -80, -25, -70), k(0.7F, -70, -20, -60), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.2F, -40, 0, 0), kd(0.4F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, 0, 0, 0), k(0.2F, -40, 0, 0), kd(0.4F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.2F, 10, 0, 0), kd(0.4F, -10, 0, 0), k(0.7F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 12, 0, 0), k(0.4F, -12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("etek", olcek(o(0, 1, 1, 1), o(0.4F, 1.12F, 1, 1.12F), o(0.8F, 1.05F, 1, 1.05F), o(1, 1, 1, 1)))
			.build());

	/** E aura açma (0,6 sn): kollar aşağı-yana açılır, avuçlar yere, baş öne eğilir, etek kabarır, hafifçe yükselir. */
	public static final Klip AURA_ACMA = Klip.ozel("aura_acma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.45F, -10, 0, 45), k(0.75F, -10, 0, 40), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.45F, -10, 0, -45), k(0.75F, -10, 0, -40), k(1, 0, 0, 0)))
			.addAnimation("sag_el", don(k(0, 0, 0, 0), k(0.45F, 0, 0, 40), k(1, 0, 0, 0)))
			.addAnimation("sol_el", don(k(0, 0, 0, 0), k(0.45F, 0, 0, -40), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.45F, 25, 0, 0), k(0.75F, 22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.45F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("etek", olcek(o(0, 1, 1, 1), o(0.45F, 1.2F, 1, 1.2F), o(0.75F, 1.15F, 1, 1.15F), o(1, 1, 1, 1)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.45F, 0, 1.2F, 0), p(0.75F, 0, 1, 0), p(1, 0, 0, 0)))
			.build());

	/**
	 * R şarkı (kanal süresi, 3 sn): kollar yavaşça göğe kalkar (0-0,15), baş geriye düşer, çene açılır; havalanıp iki yana
	 * sallanarak söyler; 0,9'da kollar iki yana-aşağı savrulur (şarkının sonu, hasar anı = kanal sonu), toparlanır.
	 */
	public static final Klip SARKI = Klip.ozel("sarki", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -160, 0, 25), k(0.35F, -165, 0, 32), k(0.55F, -158, 0, 22), k(0.75F, -165, 0, 32),
					k(0.88F, -160, 0, 25), kd(0.94F, -40, 0, 60), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -160, 0, -25), k(0.35F, -158, 0, -22), k(0.55F, -165, 0, -32), k(0.75F, -158, 0, -22),
					k(0.88F, -160, 0, -25), kd(0.94F, -40, 0, -60), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.15F, -15, 0, 0), k(0.88F, -15, 0, 0), k(0.94F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, 0, 0, 0), k(0.15F, -15, 0, 0), k(0.88F, -15, 0, 0), k(0.94F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -35, 0, 0), k(0.35F, -35, 0, 10), k(0.55F, -38, 0, -10), k(0.75F, -35, 0, 10),
					k(0.88F, -35, 0, 0), kd(0.94F, 15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.15F, 25, 0, 0), k(0.3F, 15, 0, 0), k(0.45F, 28, 0, 0), k(0.6F, 15, 0, 0), k(0.75F, 28, 0, 0),
					k(0.88F, 30, 0, 0), k(0.94F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.15F, -18, 0, 0), k(0.35F, -18, 0, 6), k(0.55F, -20, 0, -6), k(0.75F, -18, 0, 6),
					k(0.88F, -18, 0, 0), kd(0.94F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("karin", don(k(0, 0, 0, 0), k(0.15F, -8, 0, 0), k(0.88F, -8, 0, 0), k(0.94F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("etek", olcek(o(0, 1, 1, 1), o(0.15F, 1.15F, 1, 1.15F), o(0.88F, 1.15F, 1, 1.15F), o(0.94F, 1.3F, 1, 1.3F), o(1, 1, 1, 1)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, 2, 0), p(0.5F, 0, 3, 0), p(0.88F, 0, 2.5F, 0), p(0.94F, 0, 0.5F, 0), p(1, 0, 0, 0)))
			.build());

	/** Geri çağırma (döngülü): havada süzülür (inip kalkar), eller göğsünde birleşik, baş eğik, etek ağır dalgalanır. */
	public static final Klip SUZULME = Klip.ozel("suzulme", AnimationDefinition.Builder.withLength(1.0F).looping()
			.addAnimation(Klip.KOK, tasi(p(0, 0, 2, 0), p(0.5F, 0, 3, 0), p(1, 0, 2, 0)))
			.addAnimation("sag_kol", don(k(0, -55, -35, 0), k(1, -55, -35, 0)))
			.addAnimation("sol_kol", don(k(0, -55, 35, 0), k(1, -55, 35, 0)))
			.addAnimation("sag_on_kol", don(k(0, -55, 0, 0), k(1, -55, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, -55, 0, 0), k(1, -55, 0, 0)))
			.addAnimation("kafa", don(k(0, 25, 0, 0), k(0.5F, 30, 0, 0), k(1, 25, 0, 0)))
			.addAnimation("etek", don(k(0, 4, 0, 0), k(0.5F, -4, 0, 0), k(1, 4, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 10, 0, 0), k(1, 10, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 10, 0, 0), k(1, 10, 0, 0)))
			.build());
}

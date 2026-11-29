package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.o;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.olcek;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.TasDev;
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
 * Taş Dev tam modeli (oyuncu modelinin yerine): kaya bloklarından yontulmuş, goril duruşlu iri bir dev. Kalçadan öne eğik
 * üç parçalı gövde, göğsün arkasında kambur kaya sırtı ve oradan fışkıran sivri kayalar, iki dev omuz kayası (yanlarına
 * yaslı ikinci bir parça ve sivri uç), omuzların arasına gömülü küt kafa (çıkıntılı kaş kayası, altında lav turuncusu göz
 * yarıkları, öne taşan alt çene ve iki taş diş), yere sarkan kalın kollar (ön kol üst koldan iri) ve kocaman yumruklar
 * (önde boğum sırası), kısa kalın bacaklar ve blok ayaklar. Dokuda lav çatlakları, aşınmış kenarlar, üstlerde yosun.
 * Boy ~2,6 blok (vuruş kutusu yine oyuncununki).
 * <p>
 * Görünüş bayrağı {@link TasDev#BAYRAK_KABUK}: taş kalkan (pasif) varken göğsün önünde ve iki ön kolda kaya kabuk belirir.
 * <p>
 * Doku 128x128 ({@code araclar/model/tas_dev.py}); kutuların doku yerleri {@link #YER}'de, betikteki {@code YER} ile aynı.
 * <p>
 * Klipler (kendi kliplerinin süreleri {@code lol/sampiyonlar/tas_dev.json → mcKlipSuresi}):
 * <ul>
 *   <li>düz vuruş sırayla {@link Klipler#PENCE} (sağ yumruk) ve {@link Klipler#SOL_PENCE};</li>
 *   <li>Q {@link #KAYA_FIRLATMA} (0,7 sn): elinde beliren kayayı baş üstünden savurur, 0,36'da (0,25 sn) bırakır;</li>
 *   <li>W {@link #YUMRUK_CARPISTIRMA} (0,8 sn): iki yumruğu göğsünün önünde 0,3'te çarpıştırır, silkinir;</li>
 *   <li>E {@link #YER_DOVME} (0,75 sn): iki kolu başının üstüne kaldırıp 0,35'te (0,26 sn) yumruklarını yere indirir;</li>
 *   <li>R {@link #OMUZ_HUCUMU} (0,9 sn): omzunu indirip öne atılır, varışta (0,75) iki yumrukla yere çarpar;</li>
 *   <li>geri çağırma {@link Klipler#OTURMA} (ağır gövde yere oturur).</li>
 * </ul>
 * Sürekli hareket: bakış, ağır nefes (göğüs, omuz kayaları), ağır ve yalpalayan yürüme. Birinci şahısta kaya ön kol ve yumruk.
 */
@ModelSahibi(TasDev.class)
public final class TasDevModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.tam(tanim(), Govde::new).boy(2.6F).birinciSahisKolu(birinciSahisKolu());
		k.duzVurus(Klipler.PENCE).sirayla(Klipler.SOL_PENCE);
		k.yuva(0, KAYA_FIRLATMA).onizleme(0.2F, 0.36F, 0.6F);
		k.yuva(1, YUMRUK_CARPISTIRMA).onizleme(0.15F, 0.3F, 0.55F);
		k.yuva(2, YER_DOVME).onizleme(0.2F, 0.35F, 0.6F);
		k.yuva(3, OMUZ_HUCUMU).onizleme(0.35F, 0.68F, 0.76F);
		k.geriCagirma(Klipler.OTURMA);
		k.goster("gogus_kabuk", TasDev.BAYRAK_KABUK);
		k.goster("sag_kabuk", TasDev.BAYRAK_KABUK);
		k.goster("sol_kabuk", TasDev.BAYRAK_KABUK);
	}

	// --- Doku yerleri: ad → (u, v). Kutu ölçüleri addBox'ta; betikteki YER tablosu ikisini birlikte tutar (aynı olmalı). -----
	static final Map<String, int[]> YER = Map.ofEntries(
			Map.entry("gogus", new int[] {0, 0}), Map.entry("kafa", new int[] {74, 0}), Map.entry("kas", new int[] {74, 18}),
			Map.entry("karin", new int[] {0, 27}), Map.entry("kalca", new int[] {56, 27}), Map.entry("cene", new int[] {0, 49}),
			Map.entry("omuz", new int[] {36, 49}), Map.entry("omuz2", new int[] {78, 49}), Map.entry("kol", new int[] {0, 66}),
			Map.entry("on_kol", new int[] {32, 66}), Map.entry("el", new int[] {68, 66}), Map.entry("uyluk", new int[] {0, 86}),
			Map.entry("baldir", new int[] {28, 86}), Map.entry("ayak", new int[] {52, 86}), Map.entry("diken", new int[] {86, 86}),
			Map.entry("diken_uc", new int[] {102, 86}), Map.entry("diken_k", new int[] {110, 86}), Map.entry("diken_k_uc", new int[] {110, 94}),
			Map.entry("dis", new int[] {110, 100}), Map.entry("parmak", new int[] {0, 101}), Map.entry("gogus_kabuk", new int[] {0, 109}),
			Map.entry("kol_kabuk", new int[] {36, 109}), Map.entry("kambur", new int[] {78, 109}), Map.entry("tas", new int[] {106, 49}));

	private static CubeListBuilder kup(String ad) {
		int[] uv = YER.get(ad);
		return CubeListBuilder.create().texOffs(uv[0], uv[1]);
	}

	private static CubeListBuilder kup(String ad, boolean ayna) {
		return kup(ad).mirror(ayna);
	}

	/** Sivri kaya: kalın taban 4x6x4 + uç 2x4x2; küçük 3x4x3 + 2x3x2 ({@link YaratikParcalari#diken}). */
	private static final YaratikParcalari.Diken KAYA_BUYUK = new YaratikParcalari.Diken(86, 86, 4, 6, 102, 86, 2, 4, -5.6F);
	private static final YaratikParcalari.Diken KAYA_KUCUK = new YaratikParcalari.Diken(110, 86, 3, 4, 110, 94, 2, 3, -3.6F);

	/** Gövde zincirinin toplam öne eğimi (kalça + karın + göğüs), sırt kayalarının dünya açısı için. */
	private static final float KALCA_EGIM = 0.1F, KARIN_EGIM = 0.2F, GOGUS_EGIM = 0.25F;

	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();

		// Gövde: kalça (yerden ~14 piksel) → karın → geniş göğüs; her biri öne eğik; göğsün arkasında kambur kaya sırtı
		PartDefinition kalca = kok.addOrReplaceChild("kalca", kup("kalca").addBox(-7, -3.5F, -5, 14, 7, 10),
				PartPose.offsetAndRotation(0, 9.5F, 2.5F, KALCA_EGIM, 0, 0));
		PartDefinition karin = kalca.addOrReplaceChild("karin", kup("karin").addBox(-8, -9, -6, 16, 10, 12),
				PartPose.offsetAndRotation(0, -3, -0.5F, KARIN_EGIM, 0, 0));
		PartDefinition gogus = karin.addOrReplaceChild("gogus", kup("gogus").addBox(-11, -11, -7.5F, 22, 12, 15),
				PartPose.offsetAndRotation(0, -8, -0.5F, GOGUS_EGIM, 0, 0));
		gogus.addOrReplaceChild("kambur", kup("kambur").addBox(-8, -14, -1, 16, 5, 8), PartPose.ZERO);
		gogus.addOrReplaceChild("gogus_kabuk", kup("gogus_kabuk").addBox(-8, -9.5F, -8.6F, 16, 10, 2), PartPose.ZERO);

		// Sırttan fışkıran sivri kayalar: dünyada geriye-yukarı yatık (eğik zincirde göreli açı)
		float zincir = KALCA_EGIM + KARIN_EGIM + GOGUS_EGIM;
		YaratikParcalari.diken(gogus, "sirt_kaya1", KAYA_BUYUK, -4, -13, 2.5F, YaratikParcalari.goreliAci(-0.25F, zincir), -0.35F);
		YaratikParcalari.diken(gogus, "sirt_kaya2", KAYA_BUYUK, 4, -13, 3.5F, YaratikParcalari.goreliAci(-0.4F, zincir), 0.4F);
		YaratikParcalari.diken(gogus, "sirt_kaya3", KAYA_BUYUK, 0, -12, 6, YaratikParcalari.goreliAci(-0.75F, zincir), 0.05F);
		YaratikParcalari.diken(gogus, "sirt_kaya4", KAYA_KUCUK, -2.5F, -7, 7.2F, YaratikParcalari.goreliAci(-1.1F, zincir), -0.2F);
		YaratikParcalari.diken(karin, "sirt_kaya5", KAYA_KUCUK, 2, -6, 5.8F, YaratikParcalari.goreliAci(-1.2F, KALCA_EGIM + KARIN_EGIM), 0.25F);

		// Kafa: göğsün ön üstünde, omuz kayalarının arasına gömülü; eğimi geri alıp ileri bakar. Çıkıntılı kaş kayası, çene
		PartDefinition kafa = gogus.addOrReplaceChild("kafa", kup("kafa").addBox(-5.5F, -8, -8, 11, 9, 9),
				PartPose.offsetAndRotation(0, -9, -6.5F, -zincir, 0, 0));
		kafa.addOrReplaceChild("kas", kup("kas").addBox(-6, -8.5F, -9, 12, 3, 3), PartPose.ZERO);
		PartDefinition cene = kafa.addOrReplaceChild("cene", kup("cene").addBox(-5, -0.5F, -8.5F, 10, 3, 8),
				PartPose.offsetAndRotation(0, 0, -0.5F, 0.05F, 0, 0));
		cene.addOrReplaceChild("disler", kup("dis").addBox(-4, -2.4F, -8.3F, 1, 2, 1).addBox(3, -2.4F, -8.3F, 1, 2, 1), PartPose.ZERO);

		// Kollar: göğsün üst yanlarından; dev omuz kayası (+ yaslı ikinci parça, sivri uç), iri ön kol, kocaman yumruk
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition kol = gogus.addOrReplaceChild(t + "kol", kup("kol", ayna).addBox(-4, -2, -4, 8, 11, 8),
					PartPose.offsetAndRotation(12.5F * y, -8, -0.5F, -0.5F, 0, -0.14F * y));
			PartDefinition omuz = kol.addOrReplaceChild(t + "omuz", kup("omuz", ayna).addBox(-5.5F, -6, -5, 11, 7, 10),
					PartPose.offsetAndRotation(0.5F * y, 0, 0, 0, 0, 0.1F * y));
			omuz.addOrReplaceChild(t + "omuz_parca", kup("omuz2", ayna).addBox(-3.5F, -3, -3.5F, 7, 5, 7),
					PartPose.offsetAndRotation(3.5F * y, -4, 2, 0.35F, 0.3F * y, 0.45F * y));
			YaratikParcalari.diken(omuz, t + "omuz_kaya", KAYA_KUCUK, 1.5F * y, -5.5F, -1, -0.2F, 0.35F * y);
			PartDefinition onKol = kol.addOrReplaceChild(t + "on_kol", kup("on_kol", ayna).addBox(-4.5F, -1, -4.5F, 9, 11, 9),
					PartPose.offsetAndRotation(0, 8.5F, 0, -0.35F, 0, 0.04F * y));
			onKol.addOrReplaceChild(t + "kabuk", kup("kol_kabuk", ayna).addBox(-5, 0.5F, -5, 10, 6, 10), PartPose.ZERO);
			PartDefinition el = onKol.addOrReplaceChild(t + "el", kup("el", ayna).addBox(-5, 0, -5, 10, 8, 10),
					PartPose.offsetAndRotation(0, 9.5F, 0, 0.3F, 0, 0));
			el.addOrReplaceChild(t + "parmak", kup("parmak", ayna).addBox(-4.5F, 1.5F, -6.2F, 9, 5, 2), PartPose.ZERO);
			if (y < 0) // Q'da sağ yumrukta beliren kaya (çizimde ölçeği 0; klip büyütür)
				el.addOrReplaceChild("tas", kup("tas").addBox(-2.5F, -2.5F, -2.5F, 5, 5, 5), PartPose.offsetAndRotation(0, 6, -5, 0.4F, 0.6F, 0.2F));
		}

		// Bacaklar: kısa ve kalın; uyluk öne, baldır geriye, blok ayak yere tam basar
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition uyluk = kok.addOrReplaceChild(t + "bacak", kup("uyluk", ayna).addBox(-3.5F, -2, -3.5F, 7, 8, 7),
					PartPose.offsetAndRotation(6 * y, 11, 3, -0.3F, 0, -0.05F * y));
			PartDefinition baldir = uyluk.addOrReplaceChild(t + "baldir", kup("baldir", ayna).addBox(-3, -0.5F, -3, 6, 6, 6),
					PartPose.offsetAndRotation(0, 6, 0, 0.45F, 0, 0));
			baldir.addOrReplaceChild(t + "ayak", kup("ayak", ayna).addBox(-4, -1, -6, 8, 3, 9),
					PartPose.offsetAndRotation(0, 5, 0, -0.15F, 0, 0.05F * y));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Birinci şahıs: kaya ön kol ve boğumlu yumruk (HUD'un yanında, oyuncu kolundan dışarıda). */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		for (int y : new int[] {-1, 1}) {
			boolean ayna = y > 0;
			PartDefinition kol = kok.addOrReplaceChild(y < 0 ? "sag_kol" : "sol_kol", kup("on_kol", ayna).addBox(-4.5F, -6, -4.5F, 9, 11, 9),
					PartPose.offset(8 * y, 2, 0));
			PartDefinition el = kol.addOrReplaceChild("el", kup("el", ayna).addBox(-5, 0, -5, 10, 8, 10), PartPose.offset(0, 4.5F, 0));
			el.addOrReplaceChild("parmak", kup("parmak", ayna).addBox(-4.5F, 1.5F, -6.2F, 9, 5, 2), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Sürekli hareket: bakış, ağır nefes, yürüme; Q kayası çizimde gizli (ölçek 0), klip büyütür. */
	private static final class Govde extends VarlikModeli {
		private final ModelPart kafa, gogus, karin, sagKol, solKol, sagOmuz, solOmuz, tas;

		Govde(ModelPart kok) {
			super(kok);
			karin = kok.getChild("kalca").getChild("karin");
			gogus = karin.getChild("gogus");
			kafa = gogus.getChild("kafa");
			sagKol = gogus.getChild("sag_kol");
			solKol = gogus.getChild("sol_kol");
			sagOmuz = sagKol.getChild("sag_omuz");
			solOmuz = solKol.getChild("sol_omuz");
			tas = sagKol.getChild("sag_on_kol").getChild("sag_el").getChild("tas");
		}

		@Override
		protected void poz(AvatarRenderState s) {
			float t = s.ageInTicks;
			float yaw = Mth.clamp(s.yRot, -45, 45) * Mth.DEG_TO_RAD, pitch = Mth.clamp(s.xRot, -30, 30) * Mth.DEG_TO_RAD;
			kafa.yRot += yaw * 0.6F;
			gogus.yRot += yaw * 0.35F;
			kafa.xRot += pitch * 0.6F;
			// Ağır nefes: göğüs kalkar, omuz kayaları hafif kalkıp iner, kollar açılır
			float nefes = Mth.sin(t * 0.06F);
			gogus.xRot -= nefes * 0.025F;
			karin.y += nefes * 0.3F;
			sagOmuz.y -= (nefes + 1) * 0.2F;
			solOmuz.y -= (nefes + 1) * 0.2F;
			sagKol.zRot += nefes * 0.02F;
			solKol.zRot -= nefes * 0.02F;
			// Q kayası: çizimde yok (ölçek 0); KAYA_FIRLATMA ölçek kanalına +1 ekleyerek gösterir
			tas.xScale = tas.yScale = tas.zScale = 0;
			yuru(YURUME, s, 1.3F, 2.5F);
		}
	}

	// --- Klipler -------------------------------------------------------------------------------------------------------
	// Eksenler: x+ = öne eğilme / kol geriye; kol x− = öne kalkar; sağ kol z+ = yana açılır. Uzunluk yazım çizelgesi (1.0).

	/** Yürüme: ağır, yalpalayan; kısa bacaklar, kollar karşı bacakla sallanır (yumruklar yere yakın), omuzlar iner kalkar. */
	private static final Klip YURUME = Klip.ozel("yurume", AnimationDefinition.Builder.withLength(1.0F).looping()
			.addAnimation("sag_bacak", don(k(0, -24, 0, 0), k(0.5F, 20, 0, 0), k(1, -24, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 4, 0, 0), k(0.5F, 0, 0, 0), k(0.75F, 28, 0, 0), k(1, 4, 0, 0)))
			.addAnimation("sag_ayak", don(k(0, 20, 0, 0), k(0.5F, -20, 0, 0), k(0.75F, -22, 0, 0), k(1, 20, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 20, 0, 0), k(0.5F, -24, 0, 0), k(1, 20, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 0, 0, 0), k(0.25F, 28, 0, 0), k(0.5F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_ayak", don(k(0, -20, 0, 0), k(0.25F, -22, 0, 0), k(0.5F, 20, 0, 0), k(1, -20, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 18, 0, 0), k(0.5F, -20, 0, 0), k(1, 18, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -20, 0, 0), k(0.5F, 18, 0, 0), k(1, -20, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 5, 0, 0), k(0.5F, -12, 0, 0), k(1, 5, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, -12, 0, 0), k(0.5F, 5, 0, 0), k(1, -12, 0, 0)))
			.addAnimation("kalca", tasi(p(0, 0, -0.7F, 0), p(0.25F, 0, 0.4F, 0), p(0.5F, 0, -0.7F, 0), p(0.75F, 0, 0.4F, 0), p(1, 0, -0.7F, 0)))
			.addAnimation("gogus", don(k(0, 0, 6, 4), k(0.5F, 0, -6, -4), k(1, 0, 6, 4)))
			.addAnimation("kafa", don(k(0, 0, -4, -2), k(0.5F, 0, 4, 2), k(1, 0, -4, -2)))
			.build());

	/**
	 * Q kaya fırlatma (0,7 sn): sağ yumrukta kaya belirir (0,1), kol baş üstünden geriye kurulur, gövde döner (0,2), 0,36'da
	 * (= 0,25 sn) kol öne savrulur ve kaya bırakılır (kaybolur); sol kol karşı savrulur, toparlanır.
	 */
	public static final Klip KAYA_FIRLATMA = Klip.ozel("kaya_firlatma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("tas", olcek(o(0, 1, 1, 1), o(0.05F, 1, 1, 1), o(0.14F, 2, 2, 2), o(0.35F, 2, 2, 2), o(0.37F, 1, 1, 1), o(1, 1, 1, 1)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, -40, 0, 25), k(0.24F, -165, 15, 25), kd(0.36F, -70, -15, 0), k(0.55F, -35, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.24F, -50, 0, 0), kd(0.36F, -5, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_el", don(k(0, 0, 0, 0), k(0.24F, 35, 0, 0), kd(0.36F, -25, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.24F, -45, 0, -20), kd(0.36F, 25, 0, -15), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.24F, -14, 25, 0), kd(0.36F, 14, -22, 0), k(0.6F, 6, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("karin", don(k(0, 0, 0, 0), k(0.24F, -8, 10, 0), kd(0.36F, 8, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.24F, -10, -15, 0), k(0.36F, 6, 12, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.3F, 22, 0, 0), k(0.6F, 0, 0, 0)))
			.build());

	/** W yumruk çarpıştırma (0,8 sn): kolları yana açar (0,15), 0,3'te iki yumruğu göğsünün önünde çarpıştırır, silkinir. */
	public static final Klip YUMRUK_CARPISTIRMA = Klip.ozel("yumruk_carpistirma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -30, 0, 45), kd(0.3F, -75, -30, -12), k(0.36F, -70, -25, -8), k(0.6F, -70, -28, -10), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -30, 0, -45), kd(0.3F, -75, 30, 12), k(0.36F, -70, 25, 8), k(0.6F, -70, 28, 10), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 0), kd(0.3F, -35, 0, 0), k(0.6F, -35, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 0), kd(0.3F, -35, 0, 0), k(0.6F, -35, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.15F, -12, 0, 0), kd(0.3F, 6, 0, 0), k(0.38F, 2, 0, 3), k(0.46F, 2, 0, -3), k(0.54F, 2, 0, 2),
					k(0.7F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", olcek(o(0, 1, 1, 1), o(0.15F, 1.06F, 1.04F, 1.06F), o(0.3F, 1, 1, 1), o(1, 1, 1, 1)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -18, 0, 0), kd(0.3F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.15F, 25, 0, 0), k(0.4F, 5, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * E yere dövme (0,75 sn): doğrulup iki kolu başının üstüne kaldırır (0,2), 0,35'te (= 0,26 sn) yumruklarını önüne,
	 * yere indirir; gövde öne çöker, dizler kırılır; toparlanır.
	 */
	public static final Klip YER_DOVME = Klip.ozel("yer_dovme", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -170, 0, 15), kd(0.35F, -25, 0, 8), k(0.6F, -20, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -170, 0, -15), kd(0.35F, -25, 0, -8), k(0.6F, -20, 0, -6), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.2F, -30, 0, 0), kd(0.35F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, 0, 0, 0), k(0.2F, -30, 0, 0), kd(0.35F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("karin", don(k(0, 0, 0, 0), k(0.2F, -22, 0, 0), kd(0.35F, 16, 0, 0), k(0.6F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.2F, -14, 0, 0), kd(0.35F, 14, 0, 0), k(0.6F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -20, 0, 0), kd(0.35F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.2F, 25, 0, 0), k(0.35F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, 1, 0), pd(0.35F, 0, -2, 0), p(0.6F, 0, -1.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, 5, 0, 0), kd(0.35F, -22, 0, 0), k(0.6F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, 5, 0, 0), kd(0.35F, -22, 0, 0), k(0.6F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 0, 0, 0), kd(0.35F, 30, 0, 0), k(0.6F, 24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 0, 0, 0), kd(0.35F, 30, 0, 0), k(0.6F, 24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_ayak", don(k(0, 0, 0, 0), kd(0.35F, -8, 0, 0), k(0.6F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_ayak", don(k(0, 0, 0, 0), kd(0.35F, -8, 0, 0), k(0.6F, -6, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * R omuz hücumu (0,9 sn): çömelir (0,1), sağ omzunu öne verip başını indirir, kollar geride: hücum duruşu (0,15-0,6);
	 * varmadan iki kolu kaldırır (0,68), 0,75'te (çarpma) yumruklarını yere indirir, toparlanır.
	 */
	public static final Klip OMUZ_HUCUMU = Klip.ozel("omuz_hucumu", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, 6, 0, 0), k(0.2F, 16, -18, 0), k(0.6F, 16, -18, 0), k(0.68F, -6, 0, 0), kd(0.75F, 10, 0, 0),
					k(0.85F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.1F, 0, -2, 0), p(0.2F, 0, -1, -2), p(0.6F, 0, -1, -2), p(0.68F, 0, 1, 0), pd(0.75F, 0, -2, 0),
					p(0.85F, 0, -1.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -55, -20, -5), k(0.6F, -55, -20, -5), k(0.68F, -165, 0, 15), kd(0.75F, -30, 0, 8),
					k(0.85F, -25, 0, 5), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, 35, 0, -15), k(0.6F, 35, 0, -15), k(0.68F, -165, 0, -15), kd(0.75F, -30, 0, -8),
					k(0.85F, -25, 0, -5), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.2F, -40, 0, 0), k(0.6F, -40, 0, 0), k(0.68F, -20, 0, 0), kd(0.75F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -12, 10, 0), k(0.6F, -12, 10, 0), k(0.68F, -15, 0, 0), kd(0.75F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.2F, 20, 0, 0), k(0.6F, 18, 0, 0), k(0.75F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.1F, -25, 0, 0), k(0.2F, -35, 0, 0), k(0.4F, 15, 0, 0), k(0.6F, -35, 0, 0), k(0.75F, -15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.1F, -25, 0, 0), k(0.2F, 15, 0, 0), k(0.4F, -35, 0, 0), k(0.6F, 15, 0, 0), k(0.75F, -15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 0, 0, 0), k(0.1F, 30, 0, 0), k(0.3F, 25, 0, 0), k(0.75F, 20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 0, 0, 0), k(0.1F, 30, 0, 0), k(0.5F, 25, 0, 0), k(0.75F, 20, 0, 0), k(1, 0, 0, 0)))
			.build());
}

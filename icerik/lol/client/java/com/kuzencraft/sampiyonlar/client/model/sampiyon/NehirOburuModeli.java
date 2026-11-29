package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.o;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.olcek;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.NehirOburu;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.VarlikModeli;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import java.util.Map;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * Nehir Oburu tam modeli (oyuncu modelinin yerine): basık, göbekli, yayın balığı ile kurbağa arası bir nehir yaratığı. Yere
 * yayılan kalça, iri göbek (ayrı yumru: yutunca şişer), üstünde düğmeli açık yelek, boyunsuz omuzlar; gövdeye gömülü geniş
 * yassı kafa ve boydan boya ağız (alt çene öne taşar, içinde katlı dil), tepede iki pörtlek göz ve arkaya itilmiş sazdan
 * şapka (kırmızı bantlı), dudak köşelerinden sarkan yosun bıyıklar, sırtta yosun tutamları, kalçanın arkasında yayın
 * balığı kuyruk yüzgeci. Kurbağa bacakları yana açık çömelir, ayaklar perdeli; kollar göbeğin yanından iner, eller perdeli üç
 * parmaklı. Boy ~2,45 blok (şapka dahil; vuruş kutusu yine oyuncununki), ~45 kutu.
 * <p>
 * Doku 128x128 ({@code araclar/model/nehir_oburu.py}); kutuların doku yerleri {@link #YER}'de, betikteki {@code YER} ile aynı.
 * <p>
 * Klipler (kendi kliplerin süreleri {@code lol/sampiyonlar/nehir_oburu.json → mcKlipSuresi}):
 * <ul>
 *   <li>düz vuruş {@link Klipler#PENCE}: perdeli elle tokat;</li>
 *   <li>Q {@link #DIL_FIRLATMA}: ağzını açıp dilini ileri fırlatır (dil 0,42'de en uzakta = 0,25 sn gecikme / 0,6 sn);</li>
 *   <li>W {@link #DALIS} (kanal 1,35 sn boyunca): çömelir, zıplar, başı önde yere dalar ve yerin altında kalır; inişte
 *       sunucunun özel 1'i {@link #CIKIS}: yerden fışkırır, kolları açık;</li>
 *   <li>E {@link #GOBEK_SISIRME}: göbeğini şişirip kaslarını gösterir, derisi titrer;</li>
 *   <li>R {@link #YUTMA} (yutma süresi boyunca): ağzı açık atılır, 0,1'de çene kapanır, yutkunur, göbek şişer ve süre boyunca
 *       şiş kalır (biçim değişimi: {@code gobek} ölçeği); tükürünce sunucunun özel 0'ı {@link #TUKURME}: göbek iner, ağızdan
 *       fırlatır. Klip yerine geçen bir düz vuruş göbeği erken indirir (varlık başına tek klip).</li>
 *   <li>geri çağırma {@link #OTURMA}: yere çöküp oturur, elleri göbeğinde, başı uykulu sallanır (döngülü).</li>
 * </ul>
 * Sürekli hareket: bakış, nefes (göbek ve gırtlak), bıyık ve kuyruk salınımı, paytak yürüme. Birinci şahısta perdeli el.
 */
@ModelSahibi(NehirOburu.class)
public final class NehirOburuModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.tam(tanim(), Govde::new).boy(2.45F).birinciSahisKolu(birinciSahisKolu());
		k.duzVurus(Klipler.PENCE);
		k.ozel(0, TUKURME);
		k.ozel(1, CIKIS);
		k.yuva(0, DIL_FIRLATMA).onizleme(0.2F, 0.42F, 0.7F); // dil 0,42'de en uzakta
		k.yuva(1, DALIS).toplam("kanal").onizleme(0.3F, 0.5F, 0.75F);
		k.yuva(2, GOBEK_SISIRME);
		k.yuva(3, YUTMA).toplam("sure").onizleme(0.07F, 0.12F, 0.5F);
		k.geriCagirma(OTURMA);
	}

	// --- Doku yerleri: ad → (u, v). Kutu ölçüleri addBox'ta; betikteki YER tablosu ikisini birlikte tutar (aynı olmalı). -----
	private static final Map<String, int[]> YER = Map.ofEntries(
			Map.entry("kalca", new int[] {70, 47}), Map.entry("karin", new int[] {0, 0}), Map.entry("gobek", new int[] {66, 100}),
			Map.entry("gogus", new int[] {0, 67}), Map.entry("yelek", new int[] {116, 109}), Map.entry("kafa", new int[] {0, 47}),
			Map.entry("cene", new int[] {0, 26}), Map.entry("dil", new int[] {94, 109}), Map.entry("goz", new int[] {20, 102}),
			Map.entry("sapka_kenar", new int[] {62, 85}), Map.entry("sapka_kenar2", new int[] {62, 68}),
			Map.entry("sapka_tepe", new int[] {0, 87}), Map.entry("biyik1", new int[] {12, 114}), Map.entry("biyik2", new int[] {112, 118}),
			Map.entry("kol", new int[] {0, 102}), Map.entry("on_kol", new int[] {20, 112}), Map.entry("el", new int[] {66, 111}),
			Map.entry("parmak", new int[] {104, 118}), Map.entry("uyluk", new int[] {40, 100}), Map.entry("baldir", new int[] {36, 113}),
			Map.entry("ayak", new int[] {94, 100}), Map.entry("ayak_parmak", new int[] {66, 119}), Map.entry("yosun", new int[] {90, 118}),
			Map.entry("kuyruk1", new int[] {52, 113}), Map.entry("kuyruk2", new int[] {0, 114}));

	private static CubeListBuilder kup(String ad) {
		int[] uv = YER.get(ad);
		return CubeListBuilder.create().texOffs(uv[0], uv[1]);
	}

	private static CubeListBuilder kup(String ad, boolean ayna) {
		return kup(ad).mirror(ayna);
	}

	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();

		// Gövde: yere yayılan kalça (yerden 5 piksel) → iri karın + göbek yumrusu → boyunsuz omuz; hafif geriye yaslanık
		PartDefinition kalca = kok.addOrReplaceChild("kalca", kup("kalca").addBox(-8, -4, -6.5F, 16, 8, 13), PartPose.offset(0, 15, 1));
		PartDefinition karin = kalca.addOrReplaceChild("karin", kup("karin").addBox(-9, -10, -7.5F, 18, 11, 15),
				PartPose.offsetAndRotation(0, -3, 0, -0.06F, 0, 0));
		// Göbek: karnın önünde ayrı yumru; ölçeği ortasından (yutunca şişer, nefeste kalkar)
		karin.addOrReplaceChild("gobek", kup("gobek").addBox(-5.5F, -4, -2, 11, 8, 3), PartPose.offset(0, -4.5F, -8));
		// Yelek: göbeğin iki yanında açık duran ön kanatlar (düğmeler dokuda); yeleğin sırtı ve yanları gövdenin dokusunda
		karin.addOrReplaceChild("sag_yelek", kup("yelek").addBox(-9.4F, -10.3F, -7.9F, 4, 10, 1), PartPose.ZERO);
		karin.addOrReplaceChild("sol_yelek", kup("yelek", true).addBox(5.4F, -10.3F, -7.9F, 4, 10, 1), PartPose.ZERO);
		karin.addOrReplaceChild("yosun1", kup("yosun").addBox(-2, -1, -1, 4, 2, 3), PartPose.offsetAndRotation(2.5F, -5, 7.2F, -0.5F, 0, 0.2F));
		// Kuyruk: kalçanın arkasında aşağı sarkan yayın balığı yüzgeci (iki parça)
		PartDefinition k1 = kalca.addOrReplaceChild("kuyruk1", kup("kuyruk1").addBox(-1, -2, 0, 2, 4, 5),
				PartPose.offsetAndRotation(0, 1.5F, 5.5F, 0.55F, 0, 0));
		k1.addOrReplaceChild("kuyruk2", kup("kuyruk2").addBox(-0.5F, -2, 0, 1, 4, 5), PartPose.offsetAndRotation(0, 0.2F, 4.5F, -0.35F, 0, 0));

		PartDefinition gogus = karin.addOrReplaceChild("gogus", kup("gogus").addBox(-9, -6, -6.5F, 18, 7, 13),
				PartPose.offsetAndRotation(0, -9.5F, 0, 0.04F, 0, 0));
		gogus.addOrReplaceChild("yosun2", kup("yosun").addBox(-2, -1, -1, 4, 2, 3), PartPose.offsetAndRotation(-3, -4.5F, 5.8F, -0.4F, 0, -0.25F));

		// Kafa: omuzlara gömülü, geniş ve yassı üst çene; alt çene ayrı kemik (biraz geniş, öne taşar: boydan boya ağız)
		PartDefinition kafa = gogus.addOrReplaceChild("kafa", kup("kafa").addBox(-10, -5, -12, 20, 5, 15), PartPose.offset(0, -5, -0.5F));
		PartDefinition cene = kafa.addOrReplaceChild("cene", kup("cene").addBox(-10.5F, 0, -13, 21, 5, 16),
				PartPose.offsetAndRotation(0, -0.4F, 0.5F, 0.05F, 0, 0));
		// Dil: çenenin üstünde katlı yatar (ağız kapalıyken görünmez); Q'da z ölçeğiyle ileri fırlar
		cene.addOrReplaceChild("dil", kup("dil").addBox(-1.5F, -1, -9, 3, 1, 8), PartPose.offset(0, 0.2F, -2));
		// Pörtlek gözler: kafanın ön üst köşelerinden
		for (int y : new int[] {-1, 1}) {
			kafa.addOrReplaceChild(y < 0 ? "sag_goz" : "sol_goz", kup("goz", y > 0).addBox(-2.5F, -4, -2.5F, 5, 5, 5), PartPose.offset(6 * y, -5, -8.5F));
		}
		// Sazdan şapka: gözlerin arkasında, arkaya itilmiş ve hafif yana yatık; artı biçimli iki kenar (yuvarlak görünsün) + tepe
		kafa.addOrReplaceChild("sapka", kup("sapka_kenar").addBox(-9, -1, -7, 18, 1, 14)
						.texOffs(YER.get("sapka_kenar2")[0], YER.get("sapka_kenar2")[1]).addBox(-7, -1, -8, 14, 1, 16, new CubeDeformation(0, -0.03F, 0))
						.texOffs(YER.get("sapka_tepe")[0], YER.get("sapka_tepe")[1]).addBox(-5, -6, -5, 10, 5, 10),
				PartPose.offsetAndRotation(0, -5.3F, 3, -0.1F, 0, 0.14F));
		// Yosun bıyıklar: dudak köşelerinden aşağı-dışarı sarkan iki parçalı püskül
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			PartDefinition b = kafa.addOrReplaceChild(t + "biyik", kup("biyik1", y > 0).addBox(-1, 0, -1, 2, 4, 2),
					PartPose.offsetAndRotation(9 * y, -0.8F, -10.5F, -0.45F, 0, 0.55F * -y));
			b.addOrReplaceChild(t + "biyik_uc", kup("biyik2", y > 0).addBox(-0.5F, 0, -0.5F, 1, 5, 1), PartPose.offsetAndRotation(0, 3.6F, 0, 0.6F, 0, 0.3F * y));
		}

		// Kollar: omuzdan göbeğin yanına iner; ön kol öne kalkık, el perdeli, üç kalın parmak
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition kol = gogus.addOrReplaceChild(t + "kol", kup("kol", ayna).addBox(-2.5F, -1.5F, -2.5F, 5, 7, 5),
					PartPose.offsetAndRotation(9.5F * y, -2, -0.5F, 0.1F, 0, -0.38F * y));
			PartDefinition onKol = kol.addOrReplaceChild(t + "on_kol", kup("on_kol", ayna).addBox(-2, -0.5F, -2, 4, 7, 4),
					PartPose.offsetAndRotation(0, 5.5F, 0, -0.7F, 0, 0.22F * y));
			PartDefinition el = onKol.addOrReplaceChild(t + "el", kup("el", ayna).addBox(-3, 0, -3.5F, 6, 2, 6),
					PartPose.offsetAndRotation(0, 6.2F, 0, 0.4F, 0, 0));
			el.addOrReplaceChild(t + "parmak", kup("parmak").addBox(-2.6F, -0.5F, -3, 1, 1, 3).addBox(-0.5F, -0.5F, -3.4F, 1, 1, 3)
					.addBox(1.6F, -0.5F, -3, 1, 1, 3), PartPose.offsetAndRotation(0, 1.2F, -3, 0.55F, 0, 0));
		}

		// Kurbağa bacakları: uyluk öne ve yana açık, baldır geriye katlı, perdeli ayak dışa dönük yerde
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition uyluk = kok.addOrReplaceChild(t + "bacak", kup("uyluk", ayna).addBox(-3, -1, -3.5F, 6, 6, 7),
					PartPose.offsetAndRotation(6.5F * y, 16.5F, 2.5F, -0.7F, 0, -0.4F * y));
			PartDefinition baldir = uyluk.addOrReplaceChild(t + "baldir", kup("baldir", ayna).addBox(-2, -0.5F, -2, 4, 5, 4),
					PartPose.offsetAndRotation(0, 5, 0, 1.0F, 0, 0));
			baldir.addOrReplaceChild(t + "ayak", kup("ayak", ayna).addBox(-3.5F, -0.3F, -6, 7, 1, 8)
							.texOffs(YER.get("ayak_parmak")[0], YER.get("ayak_parmak")[1]).addBox(-3.4F, -0.3F, -8.5F, 1, 1, 3)
							.addBox(-0.5F, -0.3F, -9, 1, 1, 3).addBox(2.4F, -0.3F, -8.5F, 1, 1, 3),
					PartPose.offsetAndRotation(0, 4.0F, 0, -0.3F, 0.35F * -y, 0.4F * y));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Birinci şahıs: oyuncu kolunun yerine yeşil ön kol + perdeli el; parmaklar kol doğrultusunda aşağı (HUD'un yanında). */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		for (int y : new int[] {-1, 1}) {
			boolean ayna = y > 0;
			PartDefinition kol = kok.addOrReplaceChild(y < 0 ? "sag_kol" : "sol_kol", kup("on_kol", ayna).addBox(-2, -1, -2, 4, 7, 4),
					PartPose.offset(7 * y, 2, 0));
			PartDefinition el = kol.addOrReplaceChild("el", kup("el", ayna).addBox(-3, 0, -3.5F, 6, 2, 6), PartPose.offset(0, 6, 0));
			el.addOrReplaceChild("parmak", kup("parmak").addBox(-2.6F, -0.5F, -3, 1, 1, 3).addBox(-0.5F, -0.5F, -3.4F, 1, 1, 3)
					.addBox(1.6F, -0.5F, -3, 1, 1, 3), PartPose.offsetAndRotation(0, 2, -1, 1.45F, 0, 0));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Sürekli hareket: bakış, nefes (göbek, gırtlak), bıyık ve kuyruk salınımı, yürüme. */
	private static final class Govde extends VarlikModeli {
		private final ModelPart kafa, cene, gogus, gobek, kuyruk1, kuyruk2, sagBiyik, solBiyik, sagBiyikUc, solBiyikUc, sagKol, solKol;

		Govde(ModelPart kok) {
			super(kok);
			ModelPart karin = kok.getChild("kalca").getChild("karin");
			gobek = karin.getChild("gobek");
			gogus = karin.getChild("gogus");
			kafa = gogus.getChild("kafa");
			cene = kafa.getChild("cene");
			sagBiyik = kafa.getChild("sag_biyik");
			solBiyik = kafa.getChild("sol_biyik");
			sagBiyikUc = sagBiyik.getChild("sag_biyik_uc");
			solBiyikUc = solBiyik.getChild("sol_biyik_uc");
			kuyruk1 = kok.getChild("kalca").getChild("kuyruk1");
			kuyruk2 = kuyruk1.getChild("kuyruk2");
			sagKol = gogus.getChild("sag_kol");
			solKol = gogus.getChild("sol_kol");
		}

		@Override
		protected void poz(AvatarRenderState s) {
			float t = s.ageInTicks;
			// Bakış: boyun yok, kafa ve omuz birlikte döner
			float yaw = Mth.clamp(s.yRot, -50, 50) * Mth.DEG_TO_RAD, pitch = Mth.clamp(s.xRot, -30, 30) * Mth.DEG_TO_RAD;
			kafa.yRot += yaw * 0.6F;
			gogus.yRot += yaw * 0.3F;
			kafa.xRot += pitch * 0.6F;
			// Nefes: göbek şişip iner, gırtlak (alt çene) kurbağa gibi kabarır, kollar açılır
			float nefes = Mth.sin(t * 0.08F);
			gobek.xScale *= 1 + nefes * 0.03F;
			gobek.zScale *= 1 + nefes * 0.06F;
			float girtlak = Math.max(0, Mth.sin(t * 0.21F)) * Math.max(0, Mth.sin(t * 0.035F));
			cene.yScale *= 1 + girtlak * 0.12F;
			sagKol.zRot += nefes * 0.03F;
			solKol.zRot -= nefes * 0.03F;
			// Bıyıklar ve kuyruk: ağır salınım, uca doğru gecikmeli
			sagBiyik.zRot += Mth.sin(t * 0.07F) * 0.08F;
			solBiyik.zRot += Mth.sin(t * 0.07F + 1.3F) * 0.08F;
			sagBiyikUc.xRot += Mth.sin(t * 0.07F - 0.9F) * 0.15F;
			solBiyikUc.xRot += Mth.sin(t * 0.07F + 0.4F) * 0.15F;
			kuyruk1.yRot += Mth.sin(t * 0.09F) * 0.15F;
			kuyruk2.yRot += Mth.sin(t * 0.09F - 0.9F) * 0.25F;
			yuru(YURUME, s, 1.7F, 2.5F);
			// yürürken bıyıklar savrulur
			float savrulma = Math.min(s.walkAnimationSpeed * 2.5F, 1);
			sagBiyik.xRot -= savrulma * 0.35F;
			solBiyik.xRot -= savrulma * 0.35F;
		}
	}

	// --- Klipler -------------------------------------------------------------------------------------------------------
	// Eksenler: x+ = öne eğilme / kol geriye; kol x− = öne kalkar; çene x+ = açılır. Uzunluk yazım çizelgesi (1.0); süre veriden.

	/** Yürüme: paytak; gövde iki yana yalpalar ve her adımda zıplar, bacaklar yana açık savrulur, kollar karşı bacakla. */
	private static final Klip YURUME = Klip.ozel("yurume", AnimationDefinition.Builder.withLength(1.0F).looping()
			.addAnimation("sag_bacak", don(k(0, -22, 0, 0), k(0.5F, 18, 0, 0), k(1, -22, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 0, 0, 0), k(0.5F, 0, 0, 0), k(0.75F, 28, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_ayak", don(k(0, 10, 0, 0), k(0.5F, -10, 0, 0), k(0.75F, -18, 0, 0), k(1, 10, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 18, 0, 0), k(0.5F, -22, 0, 0), k(1, 18, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 0, 0, 0), k(0.25F, 28, 0, 0), k(0.5F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_ayak", don(k(0, -10, 0, 0), k(0.25F, -18, 0, 0), k(0.5F, 10, 0, 0), k(1, -10, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 16, 0, 0), k(0.5F, -16, 0, 0), k(1, 16, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -16, 0, 0), k(0.5F, 16, 0, 0), k(1, -16, 0, 0)))
			.addAnimation("kalca", don(k(0, 0, 0, -5), k(0.5F, 0, 0, 5), k(1, 0, 0, -5)))
			.addAnimation("kalca", tasi(p(0, 0, 0, 0), p(0.25F, 0, 0.9F, 0), p(0.5F, 0, 0, 0), p(0.75F, 0, 0.9F, 0), p(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 4, 2), k(0.5F, 0, -4, -2), k(1, 0, 4, 2)))
			.addAnimation("kafa", don(k(0, 0, -3, 3), k(0.5F, 0, 3, -3), k(1, 0, -3, 3)))
			.addAnimation("gobek", tasi(p(0, 0, 0, 0), p(0.3F, 0, -0.6F, 0), p(0.55F, 0, 0, 0), p(0.8F, 0, -0.6F, 0), p(1, 0, 0, 0)))
			.addAnimation("kuyruk1", don(k(0, 0, -12, 0), k(0.5F, 0, 12, 0), k(1, 0, -12, 0)))
			.build());

	/**
	 * Q dil fırlatma (0,6 sn): başını geri atıp ağzını açar, 0,42'de (= gecikme 0,25 sn) dil altı kat uzar ve öne fırlar,
	 * sonra geri sarılır, ağız kapanır.
	 */
	public static final Klip DIL_FIRLATMA = Klip.ozel("dil_firlatma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -14, 0, 0), kd(0.42F, 4, 0, 0), k(0.6F, 2, 0, 0), k(0.85F, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.25F, 38, 0, 0), k(0.6F, 38, 0, 0), k(0.85F, 0, 0, 0)))
			.addAnimation("dil", don(k(0, 0, 0, 0), k(0.3F, -30, 0, 0), k(0.6F, -30, 0, 0), k(0.8F, 0, 0, 0)))
			.addAnimation("dil", olcek(o(0, 1, 1, 1), o(0.3F, 1.2F, 1.5F, 1.5F), o(0.42F, 1.5F, 2, 6.5F), o(0.55F, 1.4F, 1.8F, 5), o(0.75F, 1, 1, 1), o(1, 1, 1, 1)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.25F, -6, 0, 0), kd(0.42F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, 15, 0, 15), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, 15, 0, -15), k(1, 0, 0, 0)))
			.build());

	/**
	 * W dalış (kanal süresi boyunca): çömelir (0-0,3), zıplar (0,5), başı ve kolları önde yere dalar (0,85) ve
	 * kanal bitene kadar yerin altında kalır; çıkışı {@link #CIKIS}.
	 */
	public static final Klip DALIS = Klip.ozel("dalis", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kok", tasi(p(0, 0, 0, 0), p(0.3F, 0, -3, 0), p(0.5F, 0, 9, -3), pd(0.85F, 0, -42, -8), p(1, 0, -42, -8)))
			.addAnimation("kok", don(k(0, 0, 0, 0), k(0.3F, -8, 0, 0), k(0.5F, 30, 0, 0), kd(0.85F, 85, 0, 0), k(1, 85, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -30, 0, 0), k(0.5F, 35, 0, 0), k(1, 40, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, -30, 0, 0), k(0.5F, 35, 0, 0), k(1, 40, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 0, 0, 0), k(0.3F, 20, 0, 0), k(0.5F, -50, 0, 0), k(1, -50, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 0, 0, 0), k(0.3F, 20, 0, 0), k(0.5F, -50, 0, 0), k(1, -50, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, 25, 0, 20), k(0.5F, -150, 0, 10), k(1, -165, 0, 5)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, 25, 0, -20), k(0.5F, -150, 0, -10), k(1, -165, 0, -5)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.5F, 35, 0, 0), k(1, 35, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, 0, 0, 0), k(0.5F, 35, 0, 0), k(1, 35, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, 10, 0, 0), k(0.5F, -10, 0, 0), k(1, -15, 0, 0)))
			.addAnimation("gobek", olcek(o(0, 1, 1, 1), o(0.3F, 1.08F, 0.92F, 1.1F), o(0.5F, 0.95F, 1.05F, 0.95F), o(1, 1, 1, 1)))
			.build());

	/** W çıkışı (özel 1, 0,6 sn): yerin altından fışkırır, kollar iki yana açık sıçrar, iner ve toparlanır. */
	public static final Klip CIKIS = Klip.ozel("cikis", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kok", tasi(p(0, 0, -30, 0), pd(0.25F, 0, 7, 0), p(0.45F, 0, 2, 0), p(0.6F, 0, -1.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("kok", don(k(0, -40, 0, 0), k(0.25F, -12, 0, 0), k(0.5F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, -160, 0, 10), k(0.25F, -140, 0, 40), k(0.6F, -30, 0, 25), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -160, 0, -10), k(0.25F, -140, 0, -40), k(0.6F, -30, 0, -25), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 35, 0, 0), k(0.25F, 20, 0, 0), k(0.6F, -15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 35, 0, 0), k(0.25F, 20, 0, 0), k(0.6F, -15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, -20, 0, 0), k(0.25F, -25, 0, 0), k(0.6F, 5, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.25F, 30, 0, 0), k(0.6F, 0, 0, 0)))
			.addAnimation("gobek", olcek(o(0, 1, 1, 1), o(0.6F, 1.12F, 0.9F, 1.12F), o(0.75F, 1, 1, 1), o(1, 1, 1, 1)))
			.build());

	/** E göbek şişirme (0,7 sn): göbeğini şişirir, kollarını yana açıp büker (güç gösterisi), derisi titrer. */
	public static final Klip GOBEK_SISIRME = Klip.ozel("gobek_sisirme", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("gobek", olcek(o(0, 1, 1, 1), o(0.25F, 1.22F, 1.12F, 1.35F), o(0.75F, 1.18F, 1.1F, 1.3F), o(1, 1, 1, 1)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, 0, 0, 55), k(0.75F, 0, 0, 50), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, 0, 0, -55), k(0.75F, 0, 0, -50), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.25F, -70, 0, 0), k(0.75F, -70, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, 0, 0, 0), k(0.25F, -70, 0, 0), k(0.75F, -70, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.25F, -8, 0, 0), k(0.35F, -8, 0, 4), k(0.45F, -8, 0, -4), k(0.55F, -8, 0, 3),
					k(0.65F, -8, 0, -2), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -12, 0, 0), k(0.75F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.25F, 12, 0, 0), k(0.4F, 0, 0, 0)))
			.build());

	/**
	 * R Yutma (yutma süresi boyunca, 3 sn): ağzı sonuna kadar açık öne atılır, 0,1'de çene kapanır, başını kaldırıp yutkunur;
	 * göbek şişer ve süre boyunca şiş kalır (yutulan içeride), elleri göbeğinde; sonda iner.
	 */
	public static final Klip YUTMA = Klip.ozel("yutma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kok", don(k(0, 0, 0, 0), k(0.06F, 14, 0, 0), k(0.12F, 8, 0, 0), k(0.22F, -6, 0, 0), k(0.93F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kok", tasi(p(0, 0, 0, 0), p(0.06F, 0, 0, -3), p(0.15F, 0, 0, -1), p(0.3F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.06F, -18, 0, 0), kd(0.1F, 10, 0, 0), k(0.16F, -26, 0, 0), k(0.24F, -6, 0, 0),
					k(0.93F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.06F, 75, 0, 0), kd(0.1F, -3, 0, 0), k(0.2F, 0, 0, 0), k(1, 0, 0, 0)))
			// yutkunma: gırtlak şişip iner, ardından göbek şişer ve şiş kalır (ağır ağır dalgalanır)
			.addAnimation("cene", olcek(o(0, 1, 1, 1), o(0.12F, 1, 1, 1), o(0.17F, 1.1F, 1.5F, 1.05F), o(0.23F, 1, 1, 1), o(1, 1, 1, 1)))
			.addAnimation("gobek", olcek(o(0, 1, 1, 1), o(0.17F, 1, 1, 1), o(0.26F, 1.6F, 1.5F, 3.2F), o(0.45F, 1.52F, 1.42F, 2.9F),
					o(0.65F, 1.6F, 1.5F, 3.2F), o(0.85F, 1.52F, 1.42F, 2.9F), o(0.93F, 1.56F, 1.46F, 3.0F), o(1, 1, 1, 1)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.06F, -50, 0, 30), k(0.12F, -20, 0, 10), k(0.26F, -45, -20, 25), k(0.93F, -45, -20, 25),
					k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.06F, -50, 0, -30), k(0.12F, -20, 0, -10), k(0.26F, -45, 20, -25), k(0.93F, -45, 20, -25),
					k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.26F, -25, 0, 0), k(0.93F, -25, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, 0, 0, 0), k(0.26F, -25, 0, 0), k(0.93F, -25, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** R tükürme (özel 0, 0,5 sn): göbek söner, başını öne atıp ağzından fırlatır, toparlanır. */
	public static final Klip TUKURME = Klip.ozel("tukurme", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("gobek", olcek(o(0, 1.56F, 1.46F, 3.0F), o(0.3F, 0.9F, 0.95F, 0.85F), o(0.55F, 1.05F, 1.02F, 1.05F), o(1, 1, 1, 1)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 0), kd(0.3F, 14, 0, 0), k(0.6F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.15F, 15, 0, 0), kd(0.3F, 65, 0, 0), k(0.6F, 40, 0, 0), k(0.85F, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.15F, -10, 0, 0), kd(0.3F, 16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("dil", olcek(o(0, 1, 1, 1), o(0.3F, 1, 1, 2.5F), o(0.5F, 1, 1, 1), o(1, 1, 1, 1)))
			.build());

	/** Geri çağırma (döngülü): yere çöküp oturur, elleri göbeğinde, göbek ağır ağır kalkar, başı uykulu sallanır. */
	public static final Klip OTURMA = Klip.ozel("oturma", Klipler.oturmaTaslak()
			// ortak oturma + şişip inen göbek ve öne düşen şapka
			.addAnimation("gobek", olcek(o(0, 1, 1, 1), o(0.5F, 1.08F, 1.04F, 1.12F), o(1, 1, 1, 1)))
			.addAnimation("sapka", don(k(0, 8, 0, 0), k(0.5F, 12, 0, 0), k(1, 8, 0, 0)))
			.build());
}

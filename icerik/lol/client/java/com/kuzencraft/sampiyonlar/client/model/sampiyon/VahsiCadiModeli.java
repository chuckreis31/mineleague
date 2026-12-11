package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kurkOmuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.VahsiCadi;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.VarlikModeli;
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
 * Vahşi Cadı (Parti 21): iki biçim ({@link ModelKurucu#bicim}, bayrak {@link VahsiCadi#BAYRAK_PUMA}).
 * <ul>
 *   <li><b>İnsan</b>: oyuncu modeli + kürk omuzluk, deri kemer, önde post peştamal, başta yeşil tüy; elde taş uçlu mızrak
 *       ({@code silah("vahsi_cadi")}, yürüme sopası gibi taşınır). Düz vuruş omuz üstünden saplama, 1 geri yaslanıp mızrak
 *       fırlatma, 2 yere vurma (kapan), 3 büyü (pınar), 4 göğe kaldırma.</li>
 *   <li><b>Puma</b> (tam model, {@code textures/model/vahsi_cadi_puma.png}): altın-kahve postlu, uzun kuyruklu iri bir puma;
 *       boynunda yeşil taşlı kolye, kuyruk ucu koyu. Düz vuruş sağ / sol pençe, 1 ısırık, 2 sıçrayış, 3 pençe, 4 kükreme,
 *       geri çağırma oturma; sürekli hareket: bakış, nefes, kuyruk salınımı, dört ayak yürüme.</li>
 * </ul>
 */
@ModelSahibi(VahsiCadi.class)
public final class VahsiCadiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(insan(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.ASA);
		m.silah("vahsi_cadi");
		m.duzVurus(Klipler.MIZRAK_UST_SAPLAMA);
		m.yuva(0, Klipler.MIZRAK_ATILIS).onizleme(0.3F, 0.57F, 0.75F);
		m.yuva(1, Klipler.YERE_VURMA);
		m.yuva(2, Klipler.BUYU_FIRLATMA);
		m.yuva(3, Klipler.GOGE_KALDIRMA);
		m.geriCagirma(Klipler.DIZ_COKME);
		m.bicim(VahsiCadi.BAYRAK_PUMA, "puma", b -> {
			b.tam(puma(), Puma::new).boy(1.35F).birinciSahisKolu(pumaKolu());
			b.duzVurus(Klipler.PENCE).sirayla(Klipler.SOL_PENCE);
			b.yuva(0, Klipler.ISIRIK);
			b.yuva(1, SICRAYIS).onizleme(0.2F, 0.45F, 0.8F);
			b.yuva(2, Klipler.PENCE);
			b.yuva(3, Klipler.KUKREME);
			b.geriCagirma(Klipler.OTURMA);
		});
	}

	// --- İnsan: ek parçalar (doku vahsi_cadi.png, 128x64; betikteki PARCALAR ile aynı) ------------------------------------------

	private static LayerDefinition insan() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create(), PartPose.ZERO);
		kafa.addOrReplaceChild("tuy", CubeListBuilder.create().texOffs(80, 0).addBox(-0.5F, -6, -1, 1, 6, 2),
				PartPose.offsetAndRotation(3.5F, -7, 1, -0.35F, 0, 0.3F));
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 16, true), PartPose.ZERO);
		pestamal(govde, 64, 0);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", CubeListBuilder.create(), PartPose.ZERO);
			kurkOmuzluk(kol, sol, 0, 0);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Puma: tam model (doku vahsi_cadi_puma.png, 128x64; betikteki PUMA ile aynı (u, v)) -------------------------------------

	private static final Map<String, int[]> YER = Map.ofEntries(
			Map.entry("kalca", new int[] {0, 0}), Map.entry("gogus", new int[] {32, 0}), Map.entry("kafa", new int[] {68, 0}),
			Map.entry("burun", new int[] {90, 0}), Map.entry("cene", new int[] {102, 0}), Map.entry("kulak", new int[] {114, 0}),
			Map.entry("kol", new int[] {0, 20}), Map.entry("on_kol", new int[] {12, 20}), Map.entry("el", new int[] {20, 20}),
			Map.entry("uyluk", new int[] {34, 20}), Map.entry("baldir", new int[] {48, 20}), Map.entry("ayak", new int[] {56, 20}),
			Map.entry("kuyruk1", new int[] {70, 20}), Map.entry("kuyruk2", new int[] {84, 20}), Map.entry("kuyruk3", new int[] {98, 20}));

	private static CubeListBuilder kup(String ad, boolean ayna) {
		int[] uv = YER.get(ad);
		return CubeListBuilder.create().texOffs(uv[0], uv[1]).mirror(ayna);
	}

	private static LayerDefinition puma() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Gövde: arka (kalça) + ön (göğüs), yatay; ayaklar y = 24, öne −Z
		PartDefinition kalca = kok.addOrReplaceChild("kalca", kup("kalca", false).addBox(-4, -3.5F, -4, 8, 7, 8), PartPose.offset(0, 12.5F, 4));
		PartDefinition gogus = kalca.addOrReplaceChild("gogus", kup("gogus", false).addBox(-4.5F, -4, -9, 9, 8, 9), PartPose.offset(0, -0.5F, -4));
		PartDefinition kafa = gogus.addOrReplaceChild("kafa", kup("kafa", false).addBox(-3, -3, -5, 6, 5, 5), PartPose.offset(0, -3, -9));
		kafa.addOrReplaceChild("burun", kup("burun", false).addBox(-1.5F, -0.5F, -3, 3, 2, 3), PartPose.offset(0, 0, -5));
		kafa.addOrReplaceChild("cene", kup("cene", false).addBox(-1.5F, 0, -3, 3, 1, 3), PartPose.offset(0, 1.5F, -5));
		for (int y : new int[] {-1, 1}) {
			kafa.addOrReplaceChild(y < 0 ? "sag_kulak" : "sol_kulak", kup("kulak", y > 0).addBox(-0.5F, -2, -0.5F, 1, 2, 1),
					PartPose.offsetAndRotation(2 * y, -3, -2, -0.2F, 0, 0.2F * y));
		}
		// Kuyruk: arkadan yukarı kalkıp aşağı kıvrılır
		PartDefinition k1 = kalca.addOrReplaceChild("kuyruk1", kup("kuyruk1", false).addBox(-1, -1, 0, 2, 2, 5), PartPose.offsetAndRotation(0, -2.5F, 4, 0.45F, 0, 0));
		PartDefinition k2 = k1.addOrReplaceChild("kuyruk2", kup("kuyruk2", false).addBox(-1, -1, 0, 2, 2, 5), PartPose.offsetAndRotation(0, 0, 4.6F, 0.35F, 0, 0));
		k2.addOrReplaceChild("kuyruk3", kup("kuyruk3", false).addBox(-1, -1, 0, 2, 2, 5), PartPose.offsetAndRotation(0, 0, 4.6F, -0.5F, 0, 0));
		// Ön bacaklar (kol → ön kol → pati) ve arka bacaklar (uyluk → baldır → ayak)
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition kol = kok.addOrReplaceChild(t + "kol", kup("kol", ayna).addBox(-1.5F, -1, -1.5F, 3, 6, 3), PartPose.offset(2.8F * y, 15, -6));
			PartDefinition on = kol.addOrReplaceChild(t + "on_kol", kup("on_kol", ayna).addBox(-1, 0, -1, 2, 3, 2), PartPose.offset(0, 5, 0));
			on.addOrReplaceChild(t + "el", kup("el", ayna).addBox(-1.5F, 0, -2.5F, 3, 1, 4), PartPose.offset(0, 3, 0));
			PartDefinition uyluk = kok.addOrReplaceChild(t + "bacak", kup("uyluk", ayna).addBox(-1.5F, -1, -2, 3, 6, 4), PartPose.offset(2.8F * y, 14, 6));
			PartDefinition baldir = uyluk.addOrReplaceChild(t + "baldir", kup("baldir", ayna).addBox(-1, 0, -1, 2, 4, 2), PartPose.offset(0, 5, 0.5F));
			baldir.addOrReplaceChild(t + "ayak", kup("ayak", ayna).addBox(-1.5F, 0, -2.5F, 3, 1, 4), PartPose.offset(0, 4, 0));
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Birinci şahıs: altın postlu ön bacak ve pati (kol doğrultusunda). */
	private static LayerDefinition pumaKolu() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		for (int y : new int[] {-1, 1}) {
			boolean ayna = y > 0;
			PartDefinition kol = kok.addOrReplaceChild(y < 0 ? "sag_kol" : "sol_kol", kup("kol", ayna).addBox(-1.5F, -5, -1.5F, 3, 6, 3), PartPose.offset(7 * y, 2, 0));
			PartDefinition on = kol.addOrReplaceChild("on_kol", kup("on_kol", ayna).addBox(-1, 0, -1, 2, 3, 2), PartPose.offset(0, 1, 0));
			on.addOrReplaceChild("el", kup("el", ayna).addBox(-1.5F, 0, -2.5F, 3, 1, 4), PartPose.offset(0, 3, 0));
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Sürekli hareket: bakış, nefes, kuyruk salınımı, yürüme. */
	private static final class Puma extends VarlikModeli {
		private final ModelPart kafa, gogus, kuyruk1, kuyruk2, kuyruk3, sagKulak, solKulak;

		Puma(ModelPart kok) {
			super(kok);
			ModelPart kalca = kok.getChild("kalca");
			gogus = kalca.getChild("gogus");
			kafa = gogus.getChild("kafa");
			sagKulak = kafa.getChild("sag_kulak");
			solKulak = kafa.getChild("sol_kulak");
			kuyruk1 = kalca.getChild("kuyruk1");
			kuyruk2 = kuyruk1.getChild("kuyruk2");
			kuyruk3 = kuyruk2.getChild("kuyruk3");
		}

		@Override
		protected void poz(AvatarRenderState s) {
			float t = s.ageInTicks;
			kafa.yRot += Mth.clamp(s.yRot, -50, 50) * Mth.DEG_TO_RAD * 0.8F;
			kafa.xRot += Mth.clamp(s.xRot, -35, 35) * Mth.DEG_TO_RAD * 0.7F;
			float nefes = Mth.sin(t * 0.12F);
			gogus.y += nefes * 0.15F;
			float segir = Math.max(0, Mth.sin(t * 0.05F) - 0.9F) * 5;
			sagKulak.zRot += Mth.sin(t * 1.4F) * 0.3F * segir;
			solKulak.zRot -= Mth.sin(t * 1.2F) * 0.3F * segir;
			kuyruk1.yRot += Mth.sin(t * 0.09F) * 0.15F;
			kuyruk2.yRot += Mth.sin(t * 0.09F - 0.8F) * 0.22F;
			kuyruk3.yRot += Mth.sin(t * 0.09F - 1.6F) * 0.3F;
			yuru(YURUME, s, 1.6F, 2.2F);
		}
	}

	// --- Klipler (Eksenler: bacak x− = öne; kok x+ = öne eğilir) -------------------------------------------------------------

	/** Dört ayak yürüme: çapraz ayaklar birlikte, gövde hafif yaylanır, kuyruk dengeler. */
	private static final Klip YURUME = Klip.ozel("vc_puma_yurume", AnimationDefinition.Builder.withLength(1.0F).looping()
			.addAnimation("sag_kol", don(k(0, -28, 0, 0), k(0.5F, 28, 0, 0), k(1, -28, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 28, 0, 0), k(0.5F, -28, 0, 0), k(1, 28, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.25F, 25, 0, 0), k(0.5F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, 0, 0, 0), k(0.5F, 0, 0, 0), k(0.75F, 25, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 26, 0, 0), k(0.5F, -26, 0, 0), k(1, 26, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, -26, 0, 0), k(0.5F, 26, 0, 0), k(1, -26, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 0, 0, 0), k(0.75F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 0, 0, 0), k(0.25F, 30, 0, 0), k(0.5F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kalca", tasi(p(0, 0, 0, 0), p(0.25F, 0, -0.5F, 0), p(0.5F, 0, 0, 0), p(0.75F, 0, -0.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("kuyruk1", don(k(0, 0, -10, 0), k(0.5F, 0, 10, 0), k(1, 0, -10, 0)))
			.build());

	/** 2 sıçrayış: çömelip öne fırlar, ön patiler uzanır, arka bacaklar geride; iner. */
	public static final Klip SICRAYIS = Klip.ozel("vc_sicrayis", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kok", don(k(0, 0, 0, 0), k(0.2F, 10, 0, 0), k(0.45F, -18, 0, 0), k(0.8F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kok", tasi(p(0, 0, 0, 0), p(0.2F, 0, -2, 0), p(0.45F, 0, 3, 0), p(0.8F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 30, 0, 0), k(0.45F, -75, 0, 0), k(0.8F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, 30, 0, 0), k(0.45F, -75, 0, 0), k(0.8F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, -30, 0, 0), k(0.45F, 60, 0, 0), k(0.8F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, -30, 0, 0), k(0.45F, 60, 0, 0), k(0.8F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kuyruk1", don(k(0, 0, 0, 0), k(0.45F, -30, 0, 0), k(1, 0, 0, 0)))
			.build());
}

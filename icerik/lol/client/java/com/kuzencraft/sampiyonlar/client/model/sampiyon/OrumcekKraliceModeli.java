package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.OrumcekKralice;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.VarlikModeli;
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
 * Örümcek Kraliçe (Parti 21): iki biçim ({@link ModelKurucu#bicim}, bayrak {@link OrumcekKralice#BAYRAK_ORUMCEK}).
 * <ul>
 *   <li><b>İnsan</b>: oyuncu modeli + sivri kızıl taç, omuzlarda örümcek bacağı gibi kıvrık sivri omuzluklar, siyah-kızıl
 *       elbise (önde peştamal, arkada uzun pelerin, kemer). Silahsız büyücü: düz vuruş ve yetenekler büyü fırlatma, 2 yere
 *       eğilip yavru salma, geri çağırma diz çökme.</li>
 *   <li><b>Örümcek</b> (tam model, {@code textures/model/orumcek_kralice_orumcek.png}): kara-mor kabuklu iri örümcek; sırtında
 *       kızıl kum saati işareti, başında taç, iki kızıl dişi, sekiz bacak (ön ikisi kol gibi kalkar). Düz vuruş ve 1 ısırık,
 *       2 kükreme (koşuşturma), 3 ipe yükselme, 4 kükreme; yürürken bacaklar dörtlü dalga.</li>
 * </ul>
 */
@ModelSahibi(OrumcekKralice.class)
public final class OrumcekKraliceModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(insan(), InsanParcalari::herKare);
		m.duzVurus(Klipler.BUYU_FIRLATMA);
		m.yuva(0, Klipler.BUYU_FIRLATMA);
		m.yuva(1, Klipler.YERE_VURMA);
		m.yuva(2, Klipler.BUYU_FIRLATMA);
		m.yuva(3, Klipler.GOGE_KALDIRMA);
		m.geriCagirma(Klipler.DIZ_COKME);
		m.bicim(OrumcekKralice.BAYRAK_ORUMCEK, "orumcek", b -> {
			b.tam(orumcek(), Orumcek::new).boy(1.15F).birinciSahisKolu(orumcekKolu());
			b.duzVurus(Klipler.ISIRIK);
			b.yuva(0, Klipler.ISIRIK);
			b.yuva(1, Klipler.KUKREME);
			b.yuva(2, IP).onizleme(0.2F, 0.5F, 0.8F);
			b.yuva(3, Klipler.KUKREME);
			b.geriCagirma(Klipler.COKME);
		});
	}

	// --- İnsan: ek parçalar (doku orumcek_kralice.png, 128x64; betikteki PARCALAR ile aynı) ----------------------------------

	private static LayerDefinition insan() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Taç: başın üstünde bant + beş sivri uç
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create().texOffs(40, 0).addBox(-4.5F, -9.2F, -4.5F, 9, 2, 9), PartPose.ZERO);
		for (int i = -2; i <= 2; i++) {
			kafa.addOrReplaceChild("tac_uc" + (i + 2), CubeListBuilder.create().texOffs(76, 0).addBox(-0.5F, -3, -0.5F, 1, 3, 1),
					PartPose.offsetAndRotation(i * 1.8F, -9, -4.4F, -0.15F, 0, -i * 0.12F));
		}
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 16, true), PartPose.ZERO);
		pestamal(govde, 24, 30);
		pelerin(govde, 0, 30, 10, 18);
		// Omuzlarda iki kıvrık örümcek bacağı (iki parça: kök ve uç)
		for (boolean sol : new boolean[] {false, true}) {
			int y = sol ? 1 : -1;
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", CubeListBuilder.create(), PartPose.ZERO);
			for (int n = 0; n < 2; n++) {
				PartDefinition b = kol.addOrReplaceChild("omuz_bacak" + n, CubeListBuilder.create().texOffs(80, 0).mirror(sol)
						.addBox(-0.5F, -6, -0.5F, 1, 6, 1), PartPose.offsetAndRotation(y * 1.5F, -1.5F, n == 0 ? -1 : 1.5F, n == 0 ? -0.3F : 0.4F, 0, y * 0.6F));
				b.addOrReplaceChild("uc", CubeListBuilder.create().texOffs(84, 0).mirror(sol).addBox(-0.5F, -4, -0.5F, 1, 4, 1),
						PartPose.offsetAndRotation(0, -6, 0, 0, 0, -y * 1.1F));
			}
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Örümcek: tam model (doku orumcek_kralice_orumcek.png, 128x64; betikteki ORUMCEK ile aynı (u, v)) -------------------

	/** Bacak çiftlerinin z konumu ve yatay açısı (öne doğru açılır). */
	private static final float[] BACAK_Z = {-7, -4, -1, 2}, BACAK_Y = {-0.65F, -0.22F, 0.22F, 0.65F};

	private static LayerDefinition orumcek() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition gogus = kok.addOrReplaceChild("gogus", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -2.5F, -6, 8, 5, 8), PartPose.offset(0, 15, -2));
		gogus.addOrReplaceChild("karin", CubeListBuilder.create().texOffs(32, 0).addBox(-5, -5, 0, 10, 8, 11), PartPose.offsetAndRotation(0, -1, 2, 0.15F, 0, 0));
		PartDefinition kafa = gogus.addOrReplaceChild("kafa", CubeListBuilder.create().texOffs(74, 0).addBox(-3, -2, -4, 6, 4, 4), PartPose.offset(0, -0.5F, -6));
		kafa.addOrReplaceChild("cene", CubeListBuilder.create().texOffs(94, 0).addBox(-2, 0, -1, 1, 3, 1).addBox(1, 0, -1, 1, 3, 1),
				PartPose.offsetAndRotation(0, 1, -3.5F, -0.2F, 0, 0));
		kafa.addOrReplaceChild("tac", CubeListBuilder.create().texOffs(100, 0).addBox(-2.5F, -2, -1, 5, 2, 2), PartPose.offset(0, -2, -1.5F));
		for (int y : new int[] {-1, 1}) {
			boolean sol = y > 0;
			String t = sol ? "sol_" : "sag_";
			for (int n = 0; n < 4; n++) {
				String ad = n == 0 ? t + "kol" : t + "bacak" + (n + 1);
				String alt = n == 0 ? t + "on_kol" : ad + "_alt";
				PartDefinition ust = kok.addOrReplaceChild(ad, CubeListBuilder.create().texOffs(0, 20).mirror(sol)
						.addBox(sol ? 0 : -8, -1, -1, 8, 2, 2), PartPose.offsetAndRotation(4 * y, 14, BACAK_Z[n], 0, -y * BACAK_Y[n], -y * 0.5F));
				ust.addOrReplaceChild(alt, CubeListBuilder.create().texOffs(20, 20).mirror(sol).addBox(-1, 0, -1, 2, 14, 2),
						PartPose.offsetAndRotation(8 * y, 0, 0, 0, 0, y * 0.35F));
			}
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Birinci şahıs: iki ön bacak, kol yerinde (uçları aşağı). */
	private static LayerDefinition orumcekKolu() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		for (int y : new int[] {-1, 1}) {
			boolean sol = y > 0;
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", CubeListBuilder.create().texOffs(20, 20).mirror(sol)
					.addBox(-1, -5, -1, 2, 14, 2), PartPose.offset(7 * y, 2, 0));
			kol.addOrReplaceChild("uc", CubeListBuilder.create().texOffs(0, 20).mirror(sol).addBox(-1, -1, 0, 8, 2, 2),
					PartPose.offsetAndRotation(0, 8, 1, 0, 1.57F, -0.6F));
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Sürekli hareket: bakış, karın nefesi, bacak titremesi, yürüme. */
	private static final class Orumcek extends VarlikModeli {
		private final ModelPart kafa, karin, cene;

		Orumcek(ModelPart kok) {
			super(kok);
			ModelPart gogus = kok.getChild("gogus");
			karin = gogus.getChild("karin");
			kafa = gogus.getChild("kafa");
			cene = kafa.getChild("cene");
		}

		@Override
		protected void poz(AvatarRenderState s) {
			float t = s.ageInTicks;
			kafa.yRot += Mth.clamp(s.yRot, -40, 40) * Mth.DEG_TO_RAD * 0.6F;
			kafa.xRot += Mth.clamp(s.xRot, -30, 30) * Mth.DEG_TO_RAD * 0.5F;
			karin.xRot += Mth.sin(t * 0.1F) * 0.04F;
			cene.xRot += Math.max(0, Mth.sin(t * 0.07F) - 0.8F) * 1.5F;
			yuru(YURUME, s, 2.2F, 1.6F);
		}
	}

	// --- Klipler -------------------------------------------------------------------------------------------------------------

	/** Yürüme: bacaklar dörtlü dalga (1. ve 3. çift bir yanda, 2. ve 4. öbür yanda) öne-arkaya ve yukarı. */
	private static final Klip YURUME;

	static {
		var b = AnimationDefinition.Builder.withLength(1.0F).looping();
		for (int y : new int[] {-1, 1}) {
			String t = y > 0 ? "sol_" : "sag_";
			for (int n = 0; n < 4; n++) {
				String ad = n == 0 ? t + "kol" : t + "bacak" + (n + 1);
				float faz = ((n + (y > 0 ? 1 : 0)) % 2) * 0.5F;
				b.addAnimation(ad, don(k(0, 0, 18 * (faz == 0 ? 1 : -1), -y * 8 * (faz == 0 ? 1 : 0)), k(0.5F, 0, 18 * (faz == 0 ? -1 : 1), -y * 8 * (faz == 0 ? 0 : 1)),
						k(1, 0, 18 * (faz == 0 ? 1 : -1), -y * 8 * (faz == 0 ? 1 : 0))));
			}
		}
		b.addAnimation("gogus", tasi(p(0, 0, 0, 0), p(0.25F, 0, -0.4F, 0), p(0.5F, 0, 0, 0), p(0.75F, 0, -0.4F, 0), p(1, 0, 0, 0)));
		YURUME = Klip.ozel("ok_orumcek_yurume", b.build());
	}

	/** 3 ipe yükselme: gövde göğe doğru kalkar, bacaklar içe toplanır; iner. */
	public static final Klip IP = Klip.ozel("ok_ip", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kok", tasi(p(0, 0, 0, 0), p(0.4F, 0, 14, 0), p(0.8F, 0, 14, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.4F, 0, 0, -40), k(0.8F, 0, 0, -40), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.4F, 0, 0, 40), k(0.8F, 0, 0, 40), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak4", don(k(0, 0, 0, 0), k(0.4F, 0, 0, -40), k(0.8F, 0, 0, -40), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak4", don(k(0, 0, 0, 0), k(0.4F, 0, 0, 40), k(0.8F, 0, 0, 40), k(1, 0, 0, 0)))
			.build());
}

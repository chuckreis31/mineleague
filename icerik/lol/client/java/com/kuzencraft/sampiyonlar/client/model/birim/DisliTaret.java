package com.kuzencraft.sampiyonlar.client.model.birim;

import com.kuzencraft.sampiyonlar.client.YerlesikBirimRenderer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Dişli Taret (Dişli Profesör'ün taretı): üç ayaklı pirinç sehpa ve göbek, üstünde hedefe dönen bakır kafa; önde tek namlu
 * (ağız halkalı), yanlarda dönen dişliler, arkada egzoz, tepede çerçeveli mavi ışık camı. Doku 64x32
 * ({@code araclar/model/disli_profesor.py → TARET}; kutu yerleşimi o tabloyla aynı).
 * <p>Poz: kafa hedefe döner ({@code yRot}), namlu bakışa eğilir ({@code xRot}); saldırıda namlu geri teper; ışın yükü
 * ({@code gosterge} 0-100) arttıkça cam büyür, doluyken titreşir; uykuda namlu aşağı sarkar, dişliler durur.
 */
public class DisliTaret extends BirimModeli {
	@Override
	public String tur() {
		return "disli_profesor_taret";
	}

	@Override
	public LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Üç ayak (göbekten dışa yatık, uçta taban), göbek
		PartDefinition ayaklar = kok.addOrReplaceChild("ayaklar", CubeListBuilder.create().texOffs(12, 0).addBox(-2, -1, -2, 4, 2, 4), PartPose.offset(0, 17, 0));
		for (int i = 0; i < 3; i++) {
			ayaklar.addOrReplaceChild("ayak" + i, CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, 0, -0.5F, 1, 8, 1)
					.texOffs(4, 0).addBox(-1, 7, -1, 2, 1, 2), PartPose.offsetAndRotation(0, 0, 0, -0.5F, i * Mth.TWO_PI / 3 + Mth.PI / 3, 0));
		}
		// Dönen kafa: gövde, egzoz, cam çerçevesi + cam, namlu + ağız, iki yanda dişli
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 10).addBox(-2.5F, -4, -3, 5, 4, 6)
				.texOffs(46, 10).addBox(-1.5F, -3, 3, 3, 2, 1)
				.texOffs(20, 20).addBox(-2, -5, -2, 4, 1, 4), PartPose.offset(0, 16, 0));
		kafa.addOrReplaceChild("cam", CubeListBuilder.create().texOffs(0, 20).addBox(-1.5F, -2, -1.5F, 3, 2, 3), PartPose.offset(0, -5, 0));
		kafa.addOrReplaceChild("namlu", CubeListBuilder.create()
				.texOffs(22, 10).addBox(-1, -1, -6, 2, 2, 6)
				.texOffs(38, 10).addBox(-1.5F, -1.5F, -7, 3, 3, 1), PartPose.offset(0, -2, -3));
		kafa.addOrReplaceChild("disli_sag", CubeListBuilder.create().texOffs(12, 20).addBox(-1, -1.5F, -1.5F, 1, 3, 3), PartPose.offset(-2.5F, -2, 0.5F));
		kafa.addOrReplaceChild("disli_sol", CubeListBuilder.create().texOffs(12, 20).mirror().addBox(0, -1.5F, -1.5F, 1, 3, 3), PartPose.offset(2.5F, -2, 0.5F));
		return LayerDefinition.create(mesh, 64, 32);
	}

	@Override
	public void poz(ModelPart kok, YerlesikBirimRenderer.Durum s) {
		DisliTaret.taretPozu(kok, s, 1.5F, new String[] {"namlu"});
	}

	/** İki taretin ortak pozu: kafa döner, namlular eğilir / geri teper / uykuda sarkar, cam ışın yüküyle büyür, dişliler döner. */
	static void taretPozu(ModelPart kok, YerlesikBirimRenderer.Durum s, float tepme, String[] namlular) {
		float t = s.ageInTicks, sal = s.saldiri, uyku = s.uykuda ? 1 : 0;
		ModelPart kafa = kok.getChild("kafa");
		kafa.yRot = s.yRot * Mth.DEG_TO_RAD;
		kafa.xRot = 0.1F * uyku - 0.06F * sal;
		for (String ad : namlular) {
			ModelPart n = kafa.getChild(ad);
			n.xRot = s.xRot * Mth.DEG_TO_RAD * (1 - uyku) + 0.7F * uyku;
			n.z = n.getInitialPose().z() + tepme * sal;
		}
		float yuk = Mth.clamp(s.gosterge / 100F, 0, 1);
		ModelPart cam = kafa.getChild("cam");
		float olcek = (1 + 0.55F * yuk + (yuk >= 1 ? 0.07F * Mth.sin(t * 0.9F) : 0)) * (1 - 0.15F * uyku);
		cam.xScale = cam.zScale = olcek;
		cam.yScale = 1 + 0.8F * yuk;
		float don = t * (0.08F + 0.25F * yuk) * (1 - uyku);
		kafa.getChild("disli_sag").xRot = don;
		kafa.getChild("disli_sol").xRot = -don;
	}
}

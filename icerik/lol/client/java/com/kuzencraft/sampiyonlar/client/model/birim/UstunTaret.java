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
 * Üstün Taret (Dişli Profesör'ün güçlendirilmiş taretı): {@link DisliTaret}'in dilinde daha iri; kalın ayaklı sehpa, geniş
 * kafa, yanlarda dişli taşıyan zırh plakaları, önde yan yana iki namlu, arkada iki egzoz, tepede anten ve çerçeveli turuncu
 * ışık camı. Doku 64x64 ({@code araclar/model/disli_profesor.py → USTUN}).
 * <p>Poz {@link DisliTaret#taretPozu} ile aynı (iki namlu birlikte teper).
 */
public final class UstunTaret extends BirimModeli {
	private static final String[] NAMLULAR = {"namlu_sag", "namlu_sol"};

	@Override
	public String tur() {
		return "disli_profesor_ustun";
	}

	@Override
	public LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition ayaklar = kok.addOrReplaceChild("ayaklar", CubeListBuilder.create().texOffs(20, 0).addBox(-3, -1.5F, -3, 6, 3, 6),
				PartPose.offset(0, 14.4F, 0));
		for (int i = 0; i < 3; i++) {
			ayaklar.addOrReplaceChild("ayak" + i, CubeListBuilder.create().texOffs(0, 0).addBox(-1, 0, -1, 2, 11, 2)
					.texOffs(8, 0).addBox(-1.5F, 10, -1.5F, 3, 1, 3), PartPose.offsetAndRotation(0, 0, 0, -0.5F, i * Mth.TWO_PI / 3 + Mth.PI / 3, 0));
		}
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 13).addBox(-4, -6, -4, 8, 6, 8)
				.texOffs(42, 27).addBox(-2.5F, -7, -2.5F, 5, 1, 5)
				.texOffs(30, 27).addBox(-3, -4.5F, 4, 2, 3, 2)
				.texOffs(30, 27).addBox(1, -4.5F, 4, 2, 3, 2)
				.texOffs(16, 27).addBox(-5, -5.5F, -3, 1, 5, 6)
				.texOffs(16, 27).mirror().addBox(4, -5.5F, -3, 1, 5, 6), PartPose.offset(0, 13, 0));
		kafa.addOrReplaceChild("cam", CubeListBuilder.create().texOffs(0, 27).addBox(-2, -3, -2, 4, 3, 4), PartPose.offset(0, -7, 0));
		kafa.addOrReplaceChild("anten", CubeListBuilder.create().texOffs(38, 27).addBox(-0.5F, -4, -0.5F, 1, 4, 1),
				PartPose.offsetAndRotation(3, -6, 3, 0.15F, 0, 0.2F));
		for (int i = 0; i < 2; i++) {
			kafa.addOrReplaceChild(NAMLULAR[i], CubeListBuilder.create()
					.texOffs(32, 13).addBox(-1, -1, -8, 2, 2, 8)
					.texOffs(52, 13).addBox(-1.5F, -1.5F, -9, 3, 3, 1), PartPose.offset(i == 0 ? -2 : 2, -3, -4));
		}
		kafa.addOrReplaceChild("disli_sag", CubeListBuilder.create().texOffs(0, 38).addBox(-1, -2, -2, 1, 4, 4), PartPose.offset(-5, -3, 0));
		kafa.addOrReplaceChild("disli_sol", CubeListBuilder.create().texOffs(0, 38).mirror().addBox(0, -2, -2, 1, 4, 4), PartPose.offset(5, -3, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void poz(ModelPart kok, YerlesikBirimRenderer.Durum s) {
		DisliTaret.taretPozu(kok, s, 2, NAMLULAR);
		ModelPart anten = kok.getChild("kafa").getChild("anten");
		anten.zRot = anten.getInitialPose().zRot() + Mth.sin(s.ageInTicks * 0.2F) * 0.06F + 0.25F * s.saldiri;
	}
}

package com.kuzencraft.sampiyonlar.client.model.birim;

import com.kuzencraft.sampiyonlar.client.YerlesikBirimRenderer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Kırbaç Sarmaşığı (Diken Bahçıvan'ın bitkisi): yerde yayılan dört yaprağın ortasından çıkan, geriye kıvrık dört boğumlu
 * sarmaşık ({@code bogum1} → {@code bogum2} → {@code bogum3} → {@code uc}); boğumlarda diken ve küçük yaprak, uçta üç dikenli
 * sivri kırbaç ucu. Doku 64x32 ({@code araclar/model/diken_bahcivan.py → SARMASIK}).
 * <p>Poz: boşta boğumlar gecikmeli dalga gibi salınır; saldırıda (saldırı oranı 1 → 0) öne kırbaç gibi savrulur, uç en
 * çok; öfkeliyken salınım hızlanır, uç dikenleri büyür; uykuda öne sarkar. Gövde hedefe döner ({@code yRot}).
 */
public final class KirbacSarmasigi extends BirimModeli {
	private static final float EGIM1 = 0.1F, EGIM2 = -0.38F, EGIM3 = -0.5F, EGIM_UC = -0.45F;

	@Override
	public String tur() {
		return "diken_bahcivan_sarmasik";
	}

	@Override
	public LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition taban = kok.addOrReplaceChild("taban", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
		for (int i = 0; i < 4; i++) {
			taban.addOrReplaceChild("yaprak" + i, CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -0.5F, -6, 3, 1, 6),
					PartPose.offsetAndRotation(0, -0.4F, 0, -0.2F, i * Mth.HALF_PI, 0));
		}
		CubeListBuilder diken = CubeListBuilder.create().texOffs(32, 8).addBox(-0.5F, -1, -0.5F, 1, 1, 1);
		PartDefinition b1 = taban.addOrReplaceChild("bogum1", CubeListBuilder.create().texOffs(0, 8).addBox(-1.5F, -5, -1.5F, 3, 5, 3),
				PartPose.rotation(EGIM1, 0, 0));
		b1.addOrReplaceChild("yaprak_k1", CubeListBuilder.create().texOffs(36, 8).addBox(0, -0.5F, -1, 3, 1, 2),
				PartPose.offsetAndRotation(1.2F, -3.5F, 0, 0, 0.4F, -0.5F));
		PartDefinition b2 = b1.addOrReplaceChild("bogum2", CubeListBuilder.create().texOffs(12, 8).addBox(-1, -5, -1, 2, 5, 2),
				PartPose.offsetAndRotation(0, -4.8F, 0, EGIM2, 0, 0));
		b2.addOrReplaceChild("diken_b2", diken, PartPose.offsetAndRotation(-1, -2.5F, 0, 0, 0, -1.3F));
		b2.addOrReplaceChild("yaprak_k2", CubeListBuilder.create().texOffs(36, 8).mirror().addBox(-3, -0.5F, -1, 3, 1, 2),
				PartPose.offsetAndRotation(-0.8F, -4, 0, 0, -0.4F, 0.5F));
		PartDefinition b3 = b2.addOrReplaceChild("bogum3", CubeListBuilder.create().texOffs(20, 8).addBox(-1, -4, -1, 2, 4, 2,
				new CubeDeformation(-0.15F, 0, -0.15F)), PartPose.offsetAndRotation(0, -4.8F, 0, EGIM3, 0, 0));
		b3.addOrReplaceChild("diken_b3", diken, PartPose.offsetAndRotation(1, -2, 0, 0, 0, 1.3F));
		PartDefinition uc = b3.addOrReplaceChild("uc", CubeListBuilder.create().texOffs(28, 8).addBox(-0.5F, -4, -0.5F, 1, 4, 1),
				PartPose.offsetAndRotation(0, -3.8F, 0, EGIM_UC, 0, 0));
		uc.addOrReplaceChild("uc_diken0", diken, PartPose.offsetAndRotation(-0.5F, -2.5F, 0, 0, 0, -1.0F));
		uc.addOrReplaceChild("uc_diken1", diken, PartPose.offsetAndRotation(0.5F, -1.5F, 0, 0, 0, 1.0F));
		uc.addOrReplaceChild("uc_diken2", diken, PartPose.offsetAndRotation(0, -3.5F, 0.5F, 1.0F, 0, 0));
		return LayerDefinition.create(mesh, 64, 32);
	}

	@Override
	public void poz(ModelPart kok, YerlesikBirimRenderer.Durum s) {
		float t = s.ageInTicks, sal = s.saldiri;
		float uyku = s.uykuda ? 1 : 0, hiz = s.ofkeli ? 1.9F : 1, guc = (s.ofkeli ? 1.3F : 1) * (1 - 0.7F * uyku);
		ModelPart b1 = kok.getChild("taban").getChild("bogum1");
		ModelPart b2 = b1.getChild("bogum2"), b3 = b2.getChild("bogum3"), uc = b3.getChild("uc");
		float f = t * 0.06F * hiz;
		// Kırbaç: saldırı anında öne açılmış (savrulma), sönerken geri kıvrılır; uç gecikmeli şaklar
		float savur = sal, saklama = Mth.sin(sal * Mth.PI);
		b1.yRot = s.yRot * Mth.DEG_TO_RAD * (1 - uyku);
		b1.zRot = Mth.sin(t * 0.045F * hiz) * 0.1F * guc;
		b1.xRot = EGIM1 + Mth.sin(f) * 0.08F * guc + 0.35F * savur + 0.3F * uyku;
		b2.xRot = EGIM2 + Mth.sin(f - 0.7F) * 0.12F * guc + 0.65F * savur + 0.25F * uyku;
		b3.xRot = EGIM3 + Mth.sin(f - 1.4F) * 0.16F * guc + 0.75F * savur + 0.3F * saklama + 0.3F * uyku;
		uc.xRot = EGIM_UC + Mth.sin(f - 2.1F) * 0.22F * guc + 0.7F * savur + 0.45F * saklama + 0.3F * uyku;
		b2.zRot = Mth.sin(t * 0.045F * hiz - 0.8F) * 0.12F * guc;
		uc.zRot = Mth.sin(t * 0.045F * hiz - 1.6F) * 0.16F * guc;
		float olcek = s.ofkeli ? 1.6F : 1;
		for (int i = 0; i < 3; i++) {
			ModelPart d = uc.getChild("uc_diken" + i);
			d.xScale = d.yScale = d.zScale = olcek;
		}
	}
}

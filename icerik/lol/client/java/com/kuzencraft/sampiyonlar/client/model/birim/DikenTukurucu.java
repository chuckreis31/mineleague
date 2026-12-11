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
 * Diken Tükürücü (Diken Bahçıvan'ın bitkisi): yerde yayılan dört iri yaprağın ortasından çıkan etli sap, boynunda iki yaprak,
 * üstte arkası şişkin tohum keseli, öne açılan ağızlı kafa; kafada ve üst çenede dikenler. Doku 64x32
 * ({@code araclar/model/diken_bahcivan.py → TUKURUCU}; kutu yerleşimi o tabloyla aynı).
 * <p>Poz: boşta sap ve boyun yavaşça sallanır, ağız arada bir kıpırdar; kafa hedefe döner ({@code yRot / xRot}); saldırıda
 * (saldırı oranı 1 → 0) ağız açılır, kafa ve boyun geri teper; öfkeliyken dikenler büyür, ağız hırlar gibi aralık titrer;
 * uykuda boyun ve kafa öne sarkar, ağız kapalı.
 */
public final class DikenTukurucu extends BirimModeli {
	private static final String[] DIKENLER = {"diken0", "diken1", "diken2", "diken3", "diken4"};

	@Override
	public String tur() {
		return "diken_bahcivan_tukuren";
	}

	@Override
	public LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition taban = kok.addOrReplaceChild("taban", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
		// Yerde yayılan dört yaprak (uçları hafif kalkık)
		for (int i = 0; i < 4; i++) {
			taban.addOrReplaceChild("yaprak" + i, CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -0.5F, -6, 3, 1, 6),
					PartPose.offsetAndRotation(0, -0.4F, 0, -0.22F, 0.4F + i * Mth.HALF_PI, 0));
		}
		PartDefinition sap = taban.addOrReplaceChild("sap", CubeListBuilder.create().texOffs(0, 8).addBox(-1.5F, -5, -1.5F, 3, 5, 3), PartPose.ZERO);
		PartDefinition boyun = sap.addOrReplaceChild("boyun", CubeListBuilder.create().texOffs(12, 8).addBox(-1, -5, -1, 2, 5, 2),
				PartPose.offset(0, -4.8F, 0));
		boyun.addOrReplaceChild("boyun_yaprak", CubeListBuilder.create().texOffs(44, 8).addBox(0, -0.5F, -1, 3, 1, 2),
				PartPose.offsetAndRotation(0.8F, -1.5F, 0, 0, 0.3F, -0.45F));
		boyun.addOrReplaceChild("boyun_yaprak2", CubeListBuilder.create().texOffs(44, 8).mirror().addBox(-3, -0.5F, -1, 3, 1, 2),
				PartPose.offsetAndRotation(-0.8F, -2.8F, 0, 0, -0.3F, 0.45F));
		// Kafa: arkada şişkin kese (z −1..3), önde menteşeli iki çene
		PartDefinition kafa = boyun.addOrReplaceChild("kafa", CubeListBuilder.create().texOffs(20, 8).addBox(-3, -6, -1, 6, 6, 4),
				PartPose.offset(0, -4.8F, 0));
		PartDefinition ust = kafa.addOrReplaceChild("ust_cene", CubeListBuilder.create().texOffs(0, 19).addBox(-3, -3, -6, 6, 3, 6),
				PartPose.offset(0, -3, -0.6F));
		kafa.addOrReplaceChild("alt_cene", CubeListBuilder.create().texOffs(24, 19).addBox(-3, 0, -6, 6, 2, 6), PartPose.offset(0, -3, -0.6F));
		// Dikenler: üst çenede üç (öne-yukarı yatık), kesenin iki yanında birer (dışa)
		CubeListBuilder diken = CubeListBuilder.create().texOffs(40, 8).addBox(-0.5F, -2, -0.5F, 1, 2, 1);
		ust.addOrReplaceChild("diken0", diken, PartPose.offsetAndRotation(-1.6F, -3, -2.2F, -0.3F, 0, -0.35F));
		ust.addOrReplaceChild("diken1", diken, PartPose.offsetAndRotation(1.6F, -3, -2.2F, -0.3F, 0, 0.35F));
		ust.addOrReplaceChild("diken2", diken, PartPose.offsetAndRotation(0, -3, -4.6F, -0.55F, 0, 0));
		kafa.addOrReplaceChild("diken3", diken, PartPose.offsetAndRotation(-3, -4, 1.2F, 0, 0, -1.2F));
		kafa.addOrReplaceChild("diken4", diken, PartPose.offsetAndRotation(3, -4, 1.2F, 0, 0, 1.2F));
		return LayerDefinition.create(mesh, 64, 32);
	}

	@Override
	public void poz(ModelPart kok, YerlesikBirimRenderer.Durum s) {
		float t = s.ageInTicks, sal = s.saldiri;
		float uyku = s.uykuda ? 1 : 0, canli = 1 - 0.7F * uyku;
		ModelPart sap = kok.getChild("taban").getChild("sap");
		ModelPart boyun = sap.getChild("boyun");
		ModelPart kafa = boyun.getChild("kafa");
		ModelPart ust = kafa.getChild("ust_cene"), alt = kafa.getChild("alt_cene");
		// Boşta salınım; saldırıda geri tepme (xRot −: üst kısım geriye)
		sap.zRot = Mth.sin(t * 0.07F) * 0.05F * canli;
		sap.xRot = Mth.sin(t * 0.05F + 1) * 0.03F * canli - 0.12F * sal;
		boyun.xRot = Mth.sin(t * 0.09F) * 0.06F * canli - 0.28F * sal + 0.55F * uyku;
		boyun.zRot = Mth.sin(t * 0.06F + 2) * 0.04F * canli;
		kafa.yRot = s.yRot * Mth.DEG_TO_RAD * (1 - uyku);
		kafa.xRot = s.xRot * Mth.DEG_TO_RAD * 0.6F * (1 - uyku) - 0.22F * sal + 0.35F * uyku;
		// Ağız: saldırıda açılır, öfkede hırlar gibi aralık titrer, boşta arada bir kıpırdar
		float kipir = Math.max(0, Mth.sin(t * 0.045F)) * 0.12F;
		float hirla = s.ofkeli ? 0.28F + 0.1F * Mth.sin(t * 0.9F) : 0;
		float ac = Math.max(sal * 1.1F, Math.max(hirla, kipir)) * (1 - uyku);
		ust.xRot = -0.75F * ac;
		alt.xRot = 0.32F * ac;
		// Öfke: dikenler büyür (renk dokuda sabit)
		float olcek = s.ofkeli ? 1.55F + 0.08F * Mth.sin(t * 0.7F) : 1;
		for (String ad : DIKENLER) {
			ModelPart d = ad.equals("diken3") || ad.equals("diken4") ? kafa.getChild(ad) : ust.getChild(ad);
			d.xScale = d.yScale = d.zScale = olcek;
		}
	}
}

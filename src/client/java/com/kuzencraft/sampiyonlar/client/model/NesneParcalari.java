package com.kuzencraft.sampiyonlar.client.model;

import java.util.EnumSet;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/**
 * Her model türünün kullanabildiği eşya / nesne parçaları (1. turdan: Fitil Cini, Küçük Çekiç): küre / bomba / büyü
 * küresi, yuvarlak kalkan, fitil ucunda kıvılcım. Kutular parçanın <b>merkezine göre</b> kurulur; elde tutmak için
 * {@code MinikIskelet.elde(kok, ad, b -> NesneParcalari.kure(b, ...), poz)}, sırtta / kemerde ise kemiğe çocuk olarak.
 * Dokuları {@code araclar/model/_minik.py}: {@code kure_boya}, {@code yuvarlak_kalkan_boya}, {@code kivilcim_boya} (Tuval
 * ölçeği 1 de olabilir: insan ek parçasında da çalışır).
 */
public final class NesneParcalari {
	private NesneParcalari() {}

	private static final Set<Direction> KUZEY = EnumSet.of(Direction.NORTH), BATI = EnumSet.of(Direction.WEST);

	/**
	 * Küre (bomba, büyü küresi, top güllesi): artı biçimli üç kutu, köşeler oyuk kalır ve küre gibi okunur; ikinci ve
	 * üçüncü kutu milim içeride (yüzleri çakışmasın). Kutu 1 {@code buyuk x kucuk x kucuk} (u1, v1), kutu 2 dikey (u2, v2),
	 * kutu 3 derin (u3, v3). Fitil Cini: bomba 4/3 → (0, 32) (14, 32) (26, 32); dev bomba 8/6 → (0, 40) (28, 40) (64, 36).
	 * Doku {@code _minik.kure_boya} (üç kutuya yayılan tek ışık; kutu3b konumu (−buyuk/2, −kucuk/2, −kucuk/2) ...).
	 */
	public static CubeListBuilder kure(CubeListBuilder b, int u1, int v1, int u2, int v2, int u3, int v3, float buyuk, float kucuk) {
		float B = buyuk / 2, K = kucuk / 2;
		return b.texOffs(u1, v1).addBox(-B, -K, -K, buyuk, kucuk, kucuk)
				.texOffs(u2, v2).addBox(-K, -B, -K, kucuk, buyuk, kucuk, new CubeDeformation(-0.03F, 0, -0.06F))
				.texOffs(u3, v3).addBox(-K, -K, -B, kucuk, kucuk, buyuk, new CubeDeformation(-0.06F, -0.06F, 0));
	}

	/**
	 * Yuvarlak kalkan, merkezine göre (yüzleri −z / +z): artı biçimli iki kutu 7x5x1 (u, v) ve 5x7x1 (u + 16, v; milim ince)
	 * + dış yüzde göbek 2x2x1 (u + 28, v). Blok 34x9 ({@code _minik.yuvarlak_kalkan_boya}: kenar çemberi, iç halka, perçin).
	 * Küçük Çekiç sırtta ve boş elde; insan kalkanı için de (yanSilah yerine ek parça olarak).
	 */
	public static CubeListBuilder yuvarlakKalkan(CubeListBuilder b, int u, int v) {
		return b.texOffs(u, v).addBox(-3.5F, -2.5F, -0.5F, 7, 5, 1)
				.texOffs(u + 16, v).addBox(-2.5F, -3.5F, -0.5F, 5, 7, 1, new CubeDeformation(0, 0, -0.04F))
				.texOffs(u + 28, v).addBox(-1, -1, 0.3F, 2, 2, 1);
	}

	/**
	 * Kıvılcım ({@code kivilcim}): çapraz iki düzlem 2x2 (u, v kuzey yüzü; u + 4, v batı yüzü), ebeveynin (fitil, asa ucu,
	 * meşale) {@code (x, y, z)} noktasında. Her kare {@link #kivilcimCanlandir} döndürür ve boyunu titretir. Doku
	 * {@code _minik.kivilcim_boya}.
	 */
	public static PartDefinition kivilcim(PartDefinition ebeveyn, int u, int v, float x, float y, float z) {
		return ebeveyn.addOrReplaceChild("kivilcim", CubeListBuilder.create()
				.texOffs(u, v).addBox(-1, -1, 0, 2, 2, 0, KUZEY)
				.texOffs(u + 4, v).addBox(0, -1, -1, 0, 2, 2, BATI), PartPose.offset(x, y, z));
	}

	/** Kıvılcım her kare: kendi ekseninde döner, boyu 0,75-1,1 arası titrer. @param t {@code s.ageInTicks} */
	public static void kivilcimCanlandir(ModelPart kivilcim, float t) {
		kivilcim.yRot = t * 0.9F;
		float olcek = 0.75F + 0.35F * Mth.abs(Mth.sin(t * 1.7F));
		kivilcim.xScale = kivilcim.yScale = kivilcim.zScale = olcek;
	}
}

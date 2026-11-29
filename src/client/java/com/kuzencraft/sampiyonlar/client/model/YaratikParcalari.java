package com.kuzencraft.sampiyonlar.client.model;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Tam model yaratıkların (Doymaz Canavar pilotundan) diken ve yüzgeç kurucuları. Doku yerleri şampiyonun: tür kaydında
 * ({@link Diken}, {@link Kat}) verilir, betikte aynı yerler {@code _doku.kemik_boyayici} ile boyanır (kök deriye karışsın:
 * {@code kok_karistir}).
 * <ul>
 *   <li><b>Eğik parçaya diken:</b> zincirde her parça bir öncekine göre döner (kalça 0,1 → karın 0,25 → göğüs 0,25 rad öne).
 *       Göğse takılan dikende yerel −y artık "yukarı" değildir: istenen dünya açısından ebeveynlerin toplam eğimini düş
 *       ({@link #goreliAci}). Kafadan hesaplamak yerine bunu yaz, kontak sayfasının yan karesine bak.</li>
 *   <li><b>Uç parça ve ölçek:</b> diken {@code ad} (taban) + {@code ad_uc} (uç, tabanın çocuğu). Klipte {@code olcek} kanalı
 *       tabana verilirse uç da büyür (çocuklar ebeveynin ölçeğini alır): bütün diken büyüsün istiyorsan tabana, yalnız uç
 *       uzasın istiyorsan {@code ad_uc}'a ver. Şişme / yutkunma gibi yerel büyümede yaprak parça seç (gövdeye verilen
 *       ölçek kafayı ve kolları da büyütür).</li>
 * </ul>
 */
public final class YaratikParcalari {
	private YaratikParcalari() {}

	/**
	 * Diken türü: kalın taban (kare kesit {@code tabanEn}, boy {@code tabanBoy}; doku (tabanU, tabanV)) + ince uç ({@code ucEn},
	 * {@code ucBoy}; doku (ucU, ucV)); uç tabanın {@code ucY} kadar yukarısından başlar (üst üste binsin: ~boy − 0,4).
	 * Diken yerel −y yönünde uzanır.
	 */
	public record Diken(int tabanU, int tabanV, float tabanEn, float tabanBoy, int ucU, int ucV, float ucEn, float ucBoy, float ucY) {}

	/** Çok katlı parçanın bir kutusu (yüzgeç-diken katı): doku (u, v), addBox (x, y, z, w, h, d). */
	public record Kat(int u, int v, float x, float y, float z, float w, float h, float d) {}

	/**
	 * Kemik diken: taban {@code ad}, uç {@code ad_uc}. @param xRot / zRot ebeveynine göre eğim (radyan; eğik ebeveynde
	 * {@link #goreliAci})
	 */
	public static PartDefinition diken(PartDefinition ebeveyn, String ad, Diken t, float x, float y, float z, float xRot, float zRot) {
		PartDefinition d = ebeveyn.addOrReplaceChild(ad, CubeListBuilder.create().texOffs(t.tabanU, t.tabanV)
				.addBox(-t.tabanEn / 2, -t.tabanBoy, -t.tabanEn / 2, t.tabanEn, t.tabanBoy, t.tabanEn), PartPose.offsetAndRotation(x, y, z, xRot, 0, zRot));
		d.addOrReplaceChild(ad + "_uc", CubeListBuilder.create().texOffs(t.ucU, t.ucV)
				.addBox(-t.ucEn / 2, -t.ucBoy, -t.ucEn / 2, t.ucEn, t.ucBoy, t.ucEn), PartPose.offset(0, t.ucY, 0));
		return d;
	}

	/**
	 * Katlı parça (sırt yüzgeç-dikeni: yanlardan ince, boyuna uzun, geriye yatık taban → orta → uç; yandan testere sırtı,
	 * önden ince diken). Tek kemik: klipte bütün yüzgeç birlikte döner / büyür.
	 */
	public static PartDefinition katli(PartDefinition ebeveyn, String ad, Kat[] katlar, float x, float y, float z, float xRot) {
		CubeListBuilder b = CubeListBuilder.create();
		for (Kat k : katlar) b.texOffs(k.u, k.v).addBox(k.x, k.y, k.z, k.w, k.h, k.d);
		return ebeveyn.addOrReplaceChild(ad, b, PartPose.offsetAndRotation(x, y, z, xRot, 0, 0));
	}

	/**
	 * Kürk / yele tutamı ({@link #katli} için iki kat): geniş taban (en x boy x derinlik, doku (tu, tv)) ve üstünde dar uç
	 * (doku (uu, uv)); uç tabana {@code binme} kadar girer, bir piksel arkaya kayıktır. Tutam yerel −y'ye uzanır; katli'nin
	 * xRot'u ile geriye yatır (−0,5 … −1,5). Fırtına Ayısı: {@code tutam(12, 69, 3, 2, 4, 38, 69, 2, 2, 3, 0)} (kısa, kalın);
	 * Kurt Avcı yelesi: {@code tutam(74, 47, 2, 3, 5, 108, 47, 1, 3, 3, 0.5F)} (uzun, ince). Doku {@code _doku.kurk_boyayici},
	 * uç için dar uzun tutam ((1, 2) / (1, 3)).
	 */
	public static Kat[] tutam(int tu, int tv, float en, float boy, float derinlik, int uu, int uv, float ucEn, float ucBoy, float ucDerinlik, float binme) {
		return new Kat[] {
				new Kat(tu, tv, -en / 2, -boy, -derinlik / 2, en, boy, derinlik),
				new Kat(uu, uv, -ucEn / 2, -boy - ucBoy + binme, -ucDerinlik / 2 + 1, ucEn, ucBoy, ucDerinlik)};
	}

	/**
	 * Eğik zincirdeki parçaya takılan dikenin ebeveynine göre açısı: istenen dünya açısı − ebeveynlerin toplam eğimi (aynı
	 * eksende, radyan). Ör. göğüs zinciri 0,1 + 0,25 + 0,25 = 0,6 rad öne eğikken dünyada 0,2 rad geriye yatık diken:
	 * {@code goreliAci(-0.2F, 0.1F, 0.25F, 0.25F)} = −0,8.
	 */
	public static float goreliAci(float dunyaAcisi, float... ebeveynEgimleri) {
		float a = dunyaAcisi;
		for (float e : ebeveynEgimleri) a -= e;
		return a;
	}
}

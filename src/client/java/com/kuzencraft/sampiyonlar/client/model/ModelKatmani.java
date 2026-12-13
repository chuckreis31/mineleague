package com.kuzencraft.sampiyonlar.client.model;

import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/**
 * Oyuncu çizicisine eklenen tek katman: şampiyonun ek parçalarını (insan) ya da gövde modelini (tam / minik) çizer. Poz
 * yığını oyuncu modelininkiyle aynıdır (gövde dönüşü, ölçek, takla, çalı önü yaklaştırması uygulanmış). Hasar kırmızısı
 * ve parlama çerçevesi oyuncununkiyle aynı.
 * <p>Görünmezlik: başkasına görünmeyen oyuncu hiç çizilmez (sis, gizlilik ve Yutma'da çizici zaten çalışmaz); yalnız
 * kendine / takımına hayalet görünen (gizlenmiş yerel oyuncu, çalıdaki dost) yarı saydam çizilir, oyuncu modeli gibi.
 * <p>Kameraya çok yakın dost ({@link YakinDost}, Ar-Ge 27): model mesafeye göre saydam; insan türünde oyuncu gövdesini de bu
 * katman saydam çizer (vanilya gövdesi {@link ModelCizimi} tarafından kapatılır).
 */
public class ModelKatmani extends RenderLayer<AvatarRenderState, PlayerModel> {
	/** Vanilya'nın "görünmez ama bana görünür" gövde rengi (beyaz, %15 opak). */
	private static final int HAYALET = 0x26FFFFFF;

	public ModelKatmani(RenderLayerParent<AvatarRenderState, PlayerModel> ebeveyn) {
		super(ebeveyn);
	}

	@Override
	public void submit(PoseStack ps, SubmitNodeCollector c, int isik, AvatarRenderState s, float yRot, float xRot) {
		ModelKaydi k = ((SampiyonRenderState) s).sampiyonlar$model();
		if (k == null) return;
		// Ar-Ge 27: kameraya çok yakın dost (YakinDost): gövde ve model mesafeye göre saydam; insan türünde vanilya gövdesi
		// çizilmedi (ModelCizimi), oyuncu modeli burada saydam çizilir
		float alfa = YakinDost.alfa(s);
		if (alfa < 0.999F) {
			int kaplama = LivingEntityRenderer.getOverlayCoords(s, 0), renk = YakinDost.renk(alfa);
			if (!k.oyuncuModeliGizli()) {
				c.submitModel(getParentModel(), s, ps, RenderTypes.entityTranslucent(s.skin.body().texturePath()), isik, kaplama, renk, null, s.outlineColor);
			}
			if (k.ek != null || k.govde != null) c.submitModel(k.ek != null ? k.ek : k.govde, s, ps, k.cizimTuru(true), isik, kaplama, renk, null, s.outlineColor);
			return;
		}
		if (k.ek == null && k.govde == null) return;
		if (s.isInvisible && s.isInvisibleToPlayer) return;
		boolean hayalet = s.isInvisible;
		int kaplama = LivingEntityRenderer.getOverlayCoords(s, 0);
		c.submitModel(k.ek != null ? k.ek : k.govde, s, ps, k.cizimTuru(hayalet), isik, kaplama, hayalet ? HAYALET : -1, null, s.outlineColor);
	}
}

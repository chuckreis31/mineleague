package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

/**
 * Minyon: insansı model, takım ve türe göre özgün doku ({@code textures/entity/minyon/<takim>_<tur>.png},
 * {@code araclar/minyonlar.py} üretir). Boy farkı sunucudaki SCALE özniteliğinden gelir. Kameraya çok yakın dost minyon
 * yarı saydam ({@code model/YakinDost}, Ar-Ge 27).
 */
public class MinyonRenderer extends HumanoidMobRenderer<Minyon, MinyonRenderer.Durum, HumanoidModel<MinyonRenderer.Durum>> {
	public static class Durum extends HumanoidRenderState {
		public boolean mavi;
		public Minyon.Tur tur = Minyon.Tur.YAKIN;
		/** Kameraya çok yakın dost minyonun saydamlığı (1 = katı; Ar-Ge 27, {@code model/YakinDost}). */
		public float alfa = 1;
	}

	private static final Identifier[][] DOKU = new Identifier[2][Minyon.Tur.values().length];

	static {
		for (int t = 0; t < 2; t++) {
			for (Minyon.Tur tur : Minyon.Tur.values()) {
				DOKU[t][tur.ordinal()] = Sampiyonlar.id("textures/entity/minyon/" + (t == 0 ? "mavi" : "kirmizi") + "_" + tur.id + ".png");
			}
		}
	}

	public MinyonRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE)), 0.4F);
	}

	@Override
	public boolean shouldRender(Minyon m, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z, float kesir) {
		// Testler: minyon katmanı kapalı (KatmanAnahtari, varsayılan açık)
		return !com.kuzencraft.sampiyonlar.client.efekt.KatmanAnahtari.minyonKapali && super.shouldRender(m, f, x, y, z, kesir);
	}

	@Override
	public Durum createRenderState() {
		return new Durum();
	}

	@Override
	public void extractRenderState(Minyon m, Durum s, float kesir) {
		super.extractRenderState(m, s, kesir);
		s.mavi = m.mavi();
		s.tur = m.tur();
		s.alfa = com.kuzencraft.sampiyonlar.client.model.YakinDost.alfa(m);
		if (s.alfa < 0.999F) com.kuzencraft.sampiyonlar.client.model.YakinDost.saydamCizilen++;
	}

	@Override
	protected net.minecraft.client.renderer.rendertype.RenderType getRenderType(Durum s, boolean gorunur, boolean saydam, boolean parlak) {
		// Yakın dost: vanilyanın saydam varlık türü, opaklık getModelTint'ten
		if (gorunur && s.alfa < 0.999F) return net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucent(getTextureLocation(s));
		return super.getRenderType(s, gorunur, saydam, parlak);
	}

	@Override
	protected int getModelTint(Durum s) {
		return s.alfa < 0.999F ? com.kuzencraft.sampiyonlar.client.model.YakinDost.renk(s.alfa) : super.getModelTint(s);
	}

	@Override
	public Identifier getTextureLocation(Durum s) {
		// LoL: kendi minyonların mavi, rakibinkiler kırmızı (hangi tarafta olursan ol)
		return DOKU[TakimRengi.dost(s.mavi) ? 0 : 1][s.tur.ordinal()];
	}
}

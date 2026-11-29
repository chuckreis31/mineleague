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
 * {@code araclar/minyonlar.py} üretir). Boy farkı sunucudaki SCALE özniteliğinden gelir.
 */
public class MinyonRenderer extends HumanoidMobRenderer<Minyon, MinyonRenderer.Durum, HumanoidModel<MinyonRenderer.Durum>> {
	public static class Durum extends HumanoidRenderState {
		public boolean mavi;
		public Minyon.Tur tur = Minyon.Tur.YAKIN;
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
	public Durum createRenderState() {
		return new Durum();
	}

	@Override
	public void extractRenderState(Minyon m, Durum s, float kesir) {
		super.extractRenderState(m, s, kesir);
		s.mavi = m.mavi();
		s.tur = m.tur();
	}

	@Override
	public Identifier getTextureLocation(Durum s) {
		// LoL: kendi minyonların mavi, rakibinkiler kırmızı (hangi tarafta olursan ol)
		return DOKU[TakimRengi.dost(s.mavi) ? 0 : 1][s.tur.ordinal()];
	}
}

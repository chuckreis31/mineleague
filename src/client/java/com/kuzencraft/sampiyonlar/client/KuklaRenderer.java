package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

/**
 * Antrenman kuklası: insansı model, çuval / saman dokusu ({@code araclar/kukla.py}). Bakana göre renk: kendi takımının
 * kuklası mavi ("dost"), diğerleri kırmızı ("dusman").
 */
public class KuklaRenderer extends HumanoidMobRenderer<Kukla, KuklaRenderer.Durum, HumanoidModel<KuklaRenderer.Durum>> {
	public static class Durum extends HumanoidRenderState {
		public boolean dost;
	}

	private static final Identifier DOST = Sampiyonlar.id("textures/entity/kukla/dost.png");
	private static final Identifier DUSMAN = Sampiyonlar.id("textures/entity/kukla/dusman.png");

	public KuklaRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE)), 0.4F);
	}

	@Override
	public Durum createRenderState() {
		return new Durum();
	}

	@Override
	public void extractRenderState(Kukla k, Durum s, float kesir) {
		super.extractRenderState(k, s, kesir);
		var ben = Minecraft.getInstance().player;
		s.dost = k.getTeam() != null && ben != null && k.getTeam() == ben.getTeam();
	}

	@Override
	public Identifier getTextureLocation(Durum s) {
		return s.dost ? DOST : DUSMAN;
	}
}

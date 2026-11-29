package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.champion.Yoldas;
import net.minecraft.client.model.animal.polarbear.PolarBearModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.PolarBearRenderState;
import net.minecraft.resources.Identifier;

/**
 * Çağrılmış yoldaşlar (champion/Yoldas). Kor Kız'ın Ateş Ayısı: Minecraft'ın kutup ayısı modeli kor turuncusuna
 * boyanır (Riot görseli yok), saldırırken ayağa kalkar; öfkeliyken daha kızıl. Alevler efekt motorundan
 * ({@code STIL_KZ_AURA}, {@code STIL_KZ_OFKE}) gelir.
 */
public class YoldasRenderer extends MobRenderer<Yoldas, YoldasRenderer.Durum, PolarBearModel> {
	private static final Identifier DOKU = Identifier.withDefaultNamespace("textures/entity/bear/polarbear.png");

	public YoldasRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new PolarBearModel(ctx.bakeLayer(ModelLayers.POLAR_BEAR)), 1.0F);
	}

	@Override
	public Durum createRenderState() {
		return new Durum();
	}

	public static class Durum extends PolarBearRenderState {
		boolean ofkeli;
	}

	@Override
	public void extractRenderState(Yoldas e, Durum s, float kesir) {
		super.extractRenderState(e, s, kesir);
		s.standScale = e.saldiriOrani();
		s.isBaby = false;
		s.ofkeli = e.ofkeliGorunur();
	}

	@Override
	public Identifier getTextureLocation(Durum s) {
		return DOKU;
	}

	@Override
	protected int getModelTint(Durum s) {
		return s.ofkeli ? 0xFFFF5A2A : 0xFFFF9A50;
	}
}

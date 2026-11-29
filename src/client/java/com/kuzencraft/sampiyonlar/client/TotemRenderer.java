package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.mac.Totem;
import net.minecraft.client.model.monster.vex.VexModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.VexRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/**
 * Totem (ward): küçük süzülen ruh (vanilla vex modeli, açık gri dokusu kendi rengimizle boyanır; Riot görseli yok).
 * Gizli totem sarı, kontrol totemi kırmızı; kendi ışığıyla parlar.
 */
public class TotemRenderer extends MobRenderer<Totem, TotemRenderer.Durum, VexModel> {
	public static class Durum extends VexRenderState {
		public boolean kontrol;
	}

	private static final Identifier DOKU = Identifier.withDefaultNamespace("textures/entity/illager/vex.png");

	public TotemRenderer(EntityRendererProvider.Context c) {
		super(c, new VexModel(c.bakeLayer(ModelLayers.VEX)), 0.2F);
	}

	@Override
	public Durum createRenderState() {
		return new Durum();
	}

	@Override
	public void extractRenderState(Totem t, Durum s, float kesir) {
		super.extractRenderState(t, s, kesir);
		s.kontrol = t.kontrol();
	}

	@Override
	public Identifier getTextureLocation(Durum s) {
		return DOKU;
	}

	@Override
	protected int getModelTint(Durum s) {
		return s.kontrol ? 0xFFFF3050 : 0xFFFFD820;
	}

	@Override
	protected int getBlockLightLevel(Totem t, BlockPos p) {
		return 15;
	}
}

package com.kuzencraft.sampiyonlar.test;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.ZombieRenderer;

/** {@link YabanciTestModu}'nun istemci yanı: sahte modun zombisi vanilya zombisi gibi çizilir. */
public final class YabanciTestModuIstemci implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(YabanciTestModu.ZOMBI, ZombieRenderer::new);
		EntityRendererRegistry.register(YabanciTestModu.OTURAK, net.minecraft.client.renderer.entity.NoopRenderer::new);
	}
}

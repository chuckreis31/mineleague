package com.kuzencraft.sampiyonlar.client.mixin;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Eşya çizim katmanının dörtgenleri ({@code SaydamEsya}; yazan yol vanilyanın {@code setQuads}'ı). */
@Mixin(ItemStackRenderState.LayerRenderState.class)
public interface EsyaKatmaniAccessor {
	@Accessor("quads")
	ItemQuads sampiyonlar$dortgenler();
}

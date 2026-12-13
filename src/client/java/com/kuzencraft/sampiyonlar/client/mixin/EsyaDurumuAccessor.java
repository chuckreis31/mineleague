package com.kuzencraft.sampiyonlar.client.mixin;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Eşya çizim durumunun katmanları ({@code SaydamEsya}: saydam dostun silahı). */
@Mixin(ItemStackRenderState.class)
public interface EsyaDurumuAccessor {
	@Accessor("layers")
	ItemStackRenderState.LayerRenderState[] sampiyonlar$katmanlar();

	@Accessor("activeLayerCount")
	int sampiyonlar$katmanSayisi();
}

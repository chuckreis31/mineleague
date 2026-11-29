package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.CaliOnuDurumu;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class)
public class EntityRenderStateMixin implements CaliOnuDurumu {
	@Unique private float yaklasma;

	@Override
	public float sampiyonlar$yaklasma() {
		return yaklasma;
	}

	@Override
	public void sampiyonlar$yaklasma(float blok) {
		yaklasma = blok;
	}
}

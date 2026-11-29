package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.Dokular;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Şampiyon seçiliyken pelerin çizilmez (AvatarRendererMixin {@code showCape = false} yazar). Quick Skin kendi pelerinini
 * {@code CapeLayer.submit}'in başında {@code showCape}'e bakmadan çizer; {@code @WrapMethod} bu kancayı da sarar.
 */
@Mixin(CapeLayer.class)
public abstract class PelerinMixin {
	@WrapMethod(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V")
	private void sampiyonlar$sampiyondaPelerinYok(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state,
			float yRot, float xRot, Operation<Void> asil) {
		if (Dokular.sampiyonSkiniMi(state.skin)) return;
		asil.call(poseStack, collector, light, state, yRot, xRot);
	}
}

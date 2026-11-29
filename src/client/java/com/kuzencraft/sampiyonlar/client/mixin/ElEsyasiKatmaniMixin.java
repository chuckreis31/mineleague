package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.SilahKemigi;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Klip oynarken ana eldeki eşya "silah" kemiğinin dönüşünü de alır (mixin/PlayerModelMixin): saplamada kılıç ileri
 * uzanır, savurmada bilekten döner. Eşya zaten el kemiğine bağlı çizilir; bu yalnız tutuş noktasındaki ek dönüştür.
 * Klip ve insan pozu ({@code ModelKurucu.insanPozu}) yoksa hiçbir şey değişmez.
 */
@Mixin(ItemInHandLayer.class)
public abstract class ElEsyasiKatmaniMixin {
	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
	private void sampiyonlar$silahKemigi(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack itemStack, HumanoidArm arm,
			PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, CallbackInfo ci) {
		if (!(state instanceof SampiyonRenderState ek) || arm != state.mainArm) return;
		// Klip ya da insan pozu (silahı omuzda taşıma) silah kemiğini döndürür; ikisi de yoksa kemik sıfırdadır
		if (ek.sampiyonlar$klip() == null && (ek.sampiyonlar$model() == null || ek.sampiyonlar$model().insanPozu() == null)) return;
		if (((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof SilahKemigi sk) {
			sk.sampiyonlar$silahKemigi().translateAndRotate(poseStack);
		}
	}
}

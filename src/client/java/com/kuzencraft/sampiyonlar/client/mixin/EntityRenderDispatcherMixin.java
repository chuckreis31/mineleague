package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.CaliOnuDurumu;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Çalıdaki görünür birim çalının önünde çizilsin ({@link com.kuzencraft.sampiyonlar.client.CaliOnu}): poz yığını kamera
 * (orijin) etrafında {@code s = (d - Δ) / d} ölçeklenir; ekrandaki görüntü aynı, derinlik çimenin önünde.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
	/** Bu çizimde poz yığınına ekleme yapıldı mı (varlıklar iç içe değil, tek tek çizilir). */
	@Unique private boolean sampiyonlar$olcekli;

	@Inject(method = "submit", at = @At("HEAD"))
	private void sampiyonlar$caliOnuBasla(EntityRenderState state, CameraRenderState camera, double x, double y, double z,
			PoseStack poseStack, SubmitNodeCollector collector, CallbackInfo ci) {
		sampiyonlar$olcekli = false;
		float yaklas = ((CaliOnuDurumu) state).sampiyonlar$yaklasma();
		if (yaklas <= 0) return;
		double ortaY = y + state.boundingBoxHeight * 0.5;
		double d = Math.sqrt(x * x + ortaY * ortaY + z * z);
		if (d <= yaklas) return;
		float s = (float) ((d - yaklas) / d);
		poseStack.pushPose();
		poseStack.scale(s, s, s);
		sampiyonlar$olcekli = true;
	}

	@Inject(method = "submit", at = @At("RETURN"))
	private void sampiyonlar$caliOnuBitir(EntityRenderState state, CameraRenderState camera, double x, double y, double z,
			PoseStack poseStack, SubmitNodeCollector collector, CallbackInfo ci) {
		if (sampiyonlar$olcekli) {
			poseStack.popPose();
			sampiyonlar$olcekli = false;
		}
	}
}

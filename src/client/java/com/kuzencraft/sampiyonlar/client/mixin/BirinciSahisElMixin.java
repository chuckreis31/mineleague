package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.EfektDurumu;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Birinci şahıs büyü animasyonu: yetenek atınca ana el (eşyasıyla birlikte) kısa bir hareket yapar.
 * Yuvaya göre: 1. ve 3. yetenek öne itme (fırlatma/saplama), 2. yetenek göğse çekme, ulti yukarı kaldırıp öne savurma.
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class BirinciSahisElMixin {
	/**
	 * Oyuncu modeli gizli şampiyonda (tam / minik model) boş elde insan kolu çizilmez: modelin kendi birinci şahıs kolu
	 * (pençe, minik kol) ya da hiç. Aşağıdaki büyü hareketi poz yığınında olduğu için bu kolu da oynatır.
	 */
	@Inject(method = "renderPlayerHand", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$modelKolu(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
			net.minecraft.world.entity.HumanoidArm arm, PlayerRenderState playerState, CallbackInfo ci) {
		if (playerState.avatarRenderState != null && com.kuzencraft.sampiyonlar.client.model.ModelCizimi.birinciSahisEl(
				playerState.avatarRenderState, arm, poseStack, collector, lightCoords)) {
			ci.cancel();
		}
	}

	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",
			shift = At.Shift.AFTER, ordinal = 0))
	private void sampiyonlar$buyuAnimasyonu(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks,
			float xRot, InteractionHand hand, float attack, ItemStack itemStack, float inverseArmHeight, PoseStack poseStack,
			SubmitNodeCollector collector, int lightCoords, CallbackInfo ci) {
		if (hand != InteractionHand.MAIN_HAND) return;
		float k = EfektDurumu.buyuIlerleme(partialTicks);
		if (k <= 0) return;
		switch (EfektDurumu.buyuYuva()) {
			case 1 -> { // göğse çekip parlatma (kalkan, güçlenme)
				poseStack.translate(-0.18F * k, 0.18F * k, 0.02F * k);
				poseStack.rotateDegrees(Axis.YP, 28 * k);
				poseStack.rotateDegrees(Axis.XP, 15 * k);
			}
			case 3 -> { // ulti: kolu yukarı kaldırıp öne uzatma
				poseStack.translate(-0.08F * k, 0.34F * k, -0.22F * k);
				poseStack.rotateDegrees(Axis.XP, 48 * k);
				poseStack.rotateDegrees(Axis.ZP, 8 * k);
			}
			default -> { // fırlatma / saplama: kolu kaldırıp hızla öne itme
				poseStack.translate(-0.1F * k, 0.2F * k, -0.3F * k);
				poseStack.rotateDegrees(Axis.XP, 24 * k);
			}
		}
	}
}

package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.StatHud;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hasar alınca kamera sarsılması (vanilla "hasar eğimi") şampiyon seçiliyken kapalı: LoL'de yok, minyon kalabalığında
 * ekran sürekli sallanıyordu (kullanıcı isteği, 13 Kasım 2026).
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$sarsintiYok(CameraRenderState kamera, PoseStack poz, CallbackInfo ci) {
		if (StatHud.aktif()) ci.cancel();
	}
}

package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.VadiGunduzu;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vadi alanında hava açık ({@link VadiGunduzu}): istemci dünyasının yağmur düzeyi 0 (yağış çizimi, yağmur sesi, gök/bulut
 * rengi, fırtına düzeyi = yağmur × fırtına). Yalnız {@link ClientLevel}: tek oyunculuda aynı JVM'deki sunucu dünyası etkilenmez.
 */
@Mixin(Level.class)
public abstract class VadiGunduzHavaMixin {
	@Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$vadiKuru(float a, CallbackInfoReturnable<Float> cir) {
		if (VadiGunduzu.etkin() && (Object) this instanceof ClientLevel) cir.setReturnValue(0F);
	}
}

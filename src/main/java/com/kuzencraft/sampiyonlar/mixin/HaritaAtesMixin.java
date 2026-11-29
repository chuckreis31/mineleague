package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.HaritaKoruma;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vadi'de ateş yayılmaz ve çevresini yakmaz (ateş ve lav, "fire_spread_radius_around_player" kuralının yerine). */
@Mixin(ServerLevel.class)
public abstract class HaritaAtesMixin {
	@Inject(method = "canSpreadFireAround", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$atesYayilmaz(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (HaritaKoruma.korunur((ServerLevel) (Object) this, pos)) cir.setReturnValue(false);
	}
}

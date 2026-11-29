package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlaniSunucu;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vadi alanına yabancı yaratık doğmaz (Ar-Ge 18 F): doğurucuların, olayların (fırtınada iskelet tuzağı, devriye, köy kedisi),
 * komutların ve modların ortak kapısı. {@code addEntity} değil: omuzdan inen / boyuttan gelen var olan yaratık silinmesin.
 */
@Mixin(ServerLevel.class)
abstract class VadiYaratikEklemeMixin {
	@Inject(method = "addFreshEntity", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$vadideDogmasin(Entity e, CallbackInfoReturnable<Boolean> cir) {
		if (VadiAlaniSunucu.yeniEklenen(e)) cir.setReturnValue(false);
	}
}

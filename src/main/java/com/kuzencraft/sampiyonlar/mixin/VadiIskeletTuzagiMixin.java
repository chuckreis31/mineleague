package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlaniSunucu;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.animal.equine.SkeletonTrapGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vadi alanında kalmış iskelet tuzağı açılmaz (Ar-Ge 18 F: dört iskelet atın kaynağı). */
@Mixin(SkeletonTrapGoal.class)
abstract class VadiIskeletTuzagiMixin {
	@Shadow @Final private SkeletonHorse horse;

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$vadideAcilmasin(CallbackInfo ci) {
		if (VadiAlaniSunucu.tuzakAcilamaz(horse)) ci.cancel();
	}
}

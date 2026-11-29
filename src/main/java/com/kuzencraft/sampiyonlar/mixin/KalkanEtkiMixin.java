package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.kalkan.EtkiKalkani;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vadi kalkanı (Ar-Ge 14 §3): kalkan altındaki oyuncuya yabancı ad alanlı etki uygulanamaz. {@code addEffect} ve
 * {@code forceAddEffect} ikisi de {@code canBeAffected}'e sorar.
 */
@Mixin(LivingEntity.class)
abstract class KalkanEtkiMixin {
	@Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$kalkan(MobEffectInstance etki, CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof ServerPlayer p && EtkiKalkani.engelle(p, etki)) cir.setReturnValue(false);
	}
}

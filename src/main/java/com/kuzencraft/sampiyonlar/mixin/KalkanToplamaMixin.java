package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.kalkan.EsyaKasasi;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vadi kalkanı (Ar-Ge 14 §1): kasası dolu (kalkan altındaki) oyuncu dünyadan eşya toplayamaz. */
@Mixin(ItemEntity.class)
abstract class KalkanToplamaMixin {
	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$kalkan(Player oyuncu, CallbackInfo ci) {
		if (oyuncu instanceof ServerPlayer p && EsyaKasasi.toplayamaz(p)) ci.cancel();
	}
}

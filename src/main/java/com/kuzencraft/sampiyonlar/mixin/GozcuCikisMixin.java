package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.GozcuParali;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Binici oyundan çıkarsa vanilla bineği de "oyuncuyla birlikte" dünyadan siler; Gözcü kalmalı: önce iner (koşu, binicisi
 * olmayınca kendiliğinden biter).
 */
@Mixin(PlayerList.class)
public abstract class GozcuCikisMixin {
	@Inject(method = "remove", at = @At("HEAD"))
	private void sampiyonlar$gozcudenIn(ServerPlayer p, CallbackInfo ci) {
		if (p.getVehicle() instanceof GozcuParali) p.stopRiding();
	}
}

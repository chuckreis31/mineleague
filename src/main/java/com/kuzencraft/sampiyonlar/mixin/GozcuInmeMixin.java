package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.GozcuParali;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gözcü binicisi koşu bitene kadar Shift ile inemez (LoL: binici koşu boyunca hiçbir şey yapamaz). */
@Mixin(Player.class)
public abstract class GozcuInmeMixin {
	@Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$gozcudenInilmez(CallbackInfoReturnable<Boolean> cir) {
		if (((Player) (Object) this).getVehicle() instanceof GozcuParali) cir.setReturnValue(false);
	}
}

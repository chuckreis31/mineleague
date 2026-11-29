package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.Sis;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * {@link EntityTakipMixin}'in şampiyonlar için eşi: {@code ServerPlayer.broadcastToPlayer} izleyici moddaki bakana
 * {@code super}'i çağırmadan cevap verir; maçta ölüler izleyici moduna geçtiği için sis burada da sorulmalı.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerTakipMixin {
	@Inject(method = "broadcastToPlayer", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$sis(ServerPlayer izleyen, CallbackInfoReturnable<Boolean> cir) {
		if (Sis.istemcidenGizle(izleyen, (ServerPlayer) (Object) this)) cir.setReturnValue(false);
	}
}

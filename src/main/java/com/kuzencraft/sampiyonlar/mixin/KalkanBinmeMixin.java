package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.kalkan.BinmeKalkani;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vadi kalkanı, binme katmanı ({@link BinmeKalkani}): kalkan altındaki oyuncu yalnız modun kendi (ve izinli) varlıklarına
 * biner. Bütün binme yolları (sağ tık, başka modun oturağı, {@code /ride}) {@code startRiding}'den geçer.
 */
@Mixin(Entity.class)
abstract class KalkanBinmeMixin {
	@Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$kalkanBinme(Entity arac, boolean zorla, boolean bildir, CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof ServerPlayer p && BinmeKalkani.engelle(p, arac)) cir.setReturnValue(false);
	}
}

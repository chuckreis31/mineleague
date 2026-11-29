package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.kalkan.BlokEtkilesimi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Vadi kalkanı, blok etkileşimi katmanı ({@link BlokEtkilesimi}): Fabric olaylarına kaydedilen dinleyici kayıt anında
 * {@link BlokEtkilesimi#sar}'dan geçer; yalnız başka modların {@code UseBlockCallback} dinleyicileri sarılır (kalkan altındaki
 * oyuncu için atlanır), öbür her şey olduğu gibi kaydedilir. {@code register(T)} de bu yöntemi çağırır.
 */
@Mixin(targets = "net.fabricmc.fabric.impl.base.event.ArrayBackedEvent", remap = false)
abstract class KalkanOlayMixin {
	@ModifyVariable(method = "register(Lnet/minecraft/resources/Identifier;Ljava/lang/Object;)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private Object sampiyonlar$kalkanSar(Object dinleyici) {
		return BlokEtkilesimi.sar(dinleyici);
	}
}

package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Maç kuruluyken evcil hayvan Vadi'deki sahibinin yanına gelmez (Ar-Ge 18 F): dışarı taşınan kurt yoksa her saniye geri
 * ışınlanırdı. Maç bitince ya da sahibi alandan çıkınca eskisi gibi izler.
 */
@Mixin(TamableAnimal.class)
abstract class VadiEvcilMixin {
	@Inject(method = "unableToMoveToOwner", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$vadiyeGelmesin(CallbackInfoReturnable<Boolean> cir) {
		TamableAnimal hayvan = (TamableAnimal) (Object) this;
		if (hayvan.level().isClientSide() || Mac.asama() == Mac.Asama.BEKLEME) return;
		LivingEntity sahip = hayvan.getOwner();
		if (sahip != null && VadiAlani.icinde(sahip)) cir.setReturnValue(true);
	}
}

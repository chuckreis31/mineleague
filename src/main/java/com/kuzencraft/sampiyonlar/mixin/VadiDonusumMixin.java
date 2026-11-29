package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlaniSunucu;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vadi alanında yaratık dönüşmez (yıldırım, boğulma, bölünme); null vanilyada "dönüşemedi" demektir. */
@Mixin(Mob.class)
abstract class VadiDonusumMixin {
	@Inject(method = "convertTo(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/ConversionParams;"
			+ "Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/world/entity/ConversionParams$AfterConversion;)"
			+ "Lnet/minecraft/world/entity/Mob;", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$vadideDonusmesin(CallbackInfoReturnable<Mob> cir) {
		if (VadiAlaniSunucu.donusemez((Mob) (Object) this)) cir.setReturnValue(null);
	}
}

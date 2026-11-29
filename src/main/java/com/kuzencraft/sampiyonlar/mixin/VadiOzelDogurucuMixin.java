package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vadi boyutunda özel doğurucular (fantom, devriye, kuşatma...) da çalışmaz. Yerleştirilmiş Vadi'de dünyanın tamamını
 * kapatmak olmaz: alanda doğanı {@code VadiYaratikEklemeMixin} engeller.
 */
@Mixin(ServerLevel.class)
abstract class VadiOzelDogurucuMixin {
	@Inject(method = "tickCustomSpawners", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$vadideDogmasin(boolean dusmanlar, CallbackInfo ci) {
		if (VadiAlani.ayriBoyut((ServerLevel) (Object) this)) ci.cancel();
	}
}

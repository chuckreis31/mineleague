package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.VadiGunduzu;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vadi alanında hep gündüz ({@link VadiGunduzu}): istemcinin dünya saati okuması aynı günün öğlenine döner. Gökyüzü, güneş/ay,
 * yıldız, ışık (zaman çizelgesi katmanları) bu değerden türer. Sayaç alanı değişmez; yalnız istemci (sunucu saati ayrı sınıf).
 */
@Mixin(ClientClockManager.ClientClockInstance.class)
public abstract class VadiGunduzSaatiMixin {
	@Inject(method = "totalTicks", at = @At("RETURN"), cancellable = true)
	private void sampiyonlar$vadiGunduzu(CallbackInfoReturnable<Long> cir) {
		if (VadiGunduzu.etkin()) cir.setReturnValue(VadiGunduzu.gunduz(cir.getReturnValueJ()));
	}
}

package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.HaritaKoruma;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vadi'de mermiler blokla etkileşmez: yanan ok TNT'yi ateşlemez, saksı/koro çiçeği/sarkıt kırmaz, kamp ateşi yakmaz. */
@Mixin(Projectile.class)
public abstract class HaritaMermiMixin {
	@Inject(method = "mayInteract", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$blokEtkilesimi(ServerLevel level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (HaritaKoruma.korunur(level, pos)) cir.setReturnValue(false);
	}
}

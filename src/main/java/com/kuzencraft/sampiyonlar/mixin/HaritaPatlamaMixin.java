package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.HaritaKoruma;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vadi'de patlamalar (TNT, yaratık, yatak...) blok kırmaz ve ateş yakmaz; varlıklara hasarı aynen kalır. Vadi boyutunda bütün
 * patlama; gerçek dünyaya yerleştirilmiş Vadi'de yalnız alanın blokları listeden çıkar (dışarıdaki dünya eskisi gibi kırılır).
 */
@Mixin(ServerExplosion.class)
public abstract class HaritaPatlamaMixin {
	@Shadow
	@Final
	private ServerLevel level;

	@Inject(method = "interactWithBlocks", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$blokKirma(List<BlockPos> hedefler, CallbackInfo ci) {
		if (HaritaKoruma.korunur(this.level)) ci.cancel();
		else if (HaritaKoruma.alanVar(this.level)) hedefler.removeIf(p -> HaritaKoruma.korunur(this.level, p));
	}

	@Inject(method = "createFire", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$atesYakma(List<BlockPos> hedefler, CallbackInfo ci) {
		if (HaritaKoruma.korunur(this.level)) ci.cancel();
		else if (HaritaKoruma.alanVar(this.level)) hedefler.removeIf(p -> HaritaKoruma.korunur(this.level, p));
	}
}

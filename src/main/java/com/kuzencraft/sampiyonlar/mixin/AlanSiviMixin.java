package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.yerlesim.AlanSiniri;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Yerleştirilmiş Vadi'nin sınırını geçen sıvı yayılması (dışarıdan içeri ya da içeriden dışarı) olmaz ({@link AlanSiniri};
 * lav kendi {@code spreadTo}'sunda: {@link AlanLavMixin}). Ayrı Vadi boyutunda etkisiz.
 */
@Mixin(FlowingFluid.class)
public abstract class AlanSiviMixin {
	@Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$sinir(LevelAccessor level, BlockPos pos, BlockState state, Direction direction, FluidState target, CallbackInfo ci) {
		if (level instanceof Level l && AlanSiniri.siviGecer(l, pos, direction)) ci.cancel();
	}
}

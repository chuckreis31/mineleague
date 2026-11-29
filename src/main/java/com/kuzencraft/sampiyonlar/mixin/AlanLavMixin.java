package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.yerlesim.AlanSiniri;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.LavaFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lavın sınırı geçen yayılması (suyla karşılaşıp taş yapması dahil) olmaz: {@link AlanSiviMixin}'in lav eşi. */
@Mixin(LavaFluid.class)
public abstract class AlanLavMixin {
	@Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$sinir(LevelAccessor level, BlockPos pos, BlockState state, Direction direction, FluidState target, CallbackInfo ci) {
		if (level instanceof Level l && AlanSiniri.siviGecer(l, pos, direction)) ci.cancel();
	}
}

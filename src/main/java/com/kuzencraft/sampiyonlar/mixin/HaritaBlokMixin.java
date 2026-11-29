package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.HaritaOnarim;
import com.kuzencraft.sampiyonlar.mac.yerlesim.AlanSiniri;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vadi alanında ({@link VadiAlani}: Vadi boyutu ya da yerleştirilmiş Vadi'nin kutusu) değişen blokların bölümünü
 * {@link HaritaOnarim} için "kirli" işaretler (maç başında yalnız onlar taranır). {@code pos} dünya koordinatı.
 */
@Mixin(LevelChunk.class)
public abstract class HaritaBlokMixin {
	@Shadow
	@Final
	private Level level;

	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void sampiyonlar$kirli(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir) {
		if (cir.getReturnValue() != null && this.level instanceof ServerLevel && AlanSiniri.onarimda(this.level, pos)) HaritaOnarim.degisti(pos);
	}
}

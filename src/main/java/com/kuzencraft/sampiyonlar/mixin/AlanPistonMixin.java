package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.yerlesim.AlanSiniri;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Piston yerleştirilmiş Vadi'nin sınırının öbür yanındaki bloğu itemez/çekemez/kıramaz ve bloğu sınırın öbür yanına
 * götüremez ({@link AlanSiniri#pistonGecer}): hareket "itilemez" gibi olmaz. Ayrı Vadi boyutunda etkisiz.
 */
@Mixin(PistonStructureResolver.class)
public abstract class AlanPistonMixin {
	@Shadow
	@Final
	private Level level;

	@Shadow
	@Final
	private BlockPos pistonPos;

	@Shadow
	@Final
	private Direction pushDirection;

	@Shadow
	@Final
	private Direction pistonDirection;

	@Shadow
	@Final
	private List<BlockPos> toPush;

	@Shadow
	@Final
	private List<BlockPos> toDestroy;

	@Inject(method = "resolve", at = @At("RETURN"), cancellable = true)
	private void sampiyonlar$sinir(CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ() && AlanSiniri.pistonGecer(this.level, this.pistonPos, this.pistonDirection, this.pushDirection, this.toPush,
				this.toDestroy)) {
			cir.setReturnValue(false);
		}
	}
}

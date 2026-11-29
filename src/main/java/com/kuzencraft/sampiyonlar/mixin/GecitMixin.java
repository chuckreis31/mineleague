package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.Gecitler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Üs geçitleri ({@link Gecitler}): kendi takımının geçit camı, o takımdan bir varlık için çarpışmasız. Sunucu ve istemcide
 * aynı çalışır (hareket tahmini titremesin). Ayağının altındaki cam katı kalır.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class GecitMixin {
	@Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
			at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$gecit(BlockGetter level, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
		if (!(context instanceof EntityCollisionContext ec) || ec.getEntity() == null) return;
		BlockState s = (BlockState) (Object) this;
		if (!Gecitler.cam(s)) return;
		if (context.isAbove(Shapes.block(), pos, false)) return; // üstünde duruyor: zemin olarak katı
		var e = ec.getEntity();
		// Dünya: sorgu bir Level'den geliyorsa o (bloğun dünyası), değilse (yol bulma bölgesi vb.) varlığınki
		if (Gecitler.gecebilir(e, level instanceof Level l ? l : e.level(), pos, s)) cir.setReturnValue(Shapes.empty());
	}
}

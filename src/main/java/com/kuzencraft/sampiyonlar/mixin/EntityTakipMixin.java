package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.Sis;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hilesiz savaş sisi: {@code ChunkMap.TrackedEntity.updatePlayer} bir varlığı oyuncuya göndermeden önce
 * {@link Entity#broadcastToPlayer} sorar. Sisteki rakip birim için false → varlık o istemciye hiç gelmez (gelmişse
 * kaldırılır). {@code ServerPlayer} bu metodu ezer ama izleyici değilse {@code super}'i çağırır, o da buraya düşer.
 */
@Mixin(Entity.class)
public abstract class EntityTakipMixin {
	@Inject(method = "broadcastToPlayer", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$sis(ServerPlayer izleyen, CallbackInfoReturnable<Boolean> cir) {
		if (Sis.istemcidenGizle(izleyen, (Entity) (Object) this)) cir.setReturnValue(false);
	}
}

package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.champion.KilitKonumu;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sersemken/köklüyken/bastırılmışken istemcinin bildirdiği konumu sunucuda denetler ({@link KilitKonumu}, Ar-Ge 8 G4):
 * izin payını aşan hareket paketi işlenmez, oyuncu sunucudaki son geçerli konumuna ışınlanır. Sunucunun her ışınlaması
 * çapayı yeni yere taşır (Sıçrama, duvar aşımı, doğma).
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class KilitHareketMixin {
	@Shadow public ServerPlayer player;

	@Shadow
	public abstract void teleport(double x, double y, double z, float yRot, float xRot);

	@Inject(method = "handlePlayerPositionChange", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$kilit(double x, double y, double z, float yRot, float xRot, boolean yerde, boolean yatayCarpisma, CallbackInfo ci) {
		if (KilitKonumu.reddet(player, x, y, z)) {
			KilitKonumu.geriAl(() -> teleport(player.getX(), player.getY(), player.getZ(), yRot, xRot));
			ci.cancel();
		}
	}

	@Inject(method = "teleport(Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;)V", at = @At("TAIL"))
	private void sampiyonlar$isinlandi(PositionMoveRotation hedef, Set<Relative> goreli, CallbackInfo ci) {
		KilitKonumu.isinlandi(player);
	}
}

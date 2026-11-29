package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.Sis;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Savaş sisinde parçacıklar: {@code ServerLevel.sendParticles} her oyuncu için bu metottan geçer (yetenek parçacıkları,
 * {@code champion.Gorsel} halkaları/çizgileri, mermi izleri). Parçacığın noktasını takımı görmeyen oyuncuya gitmez; her
 * tick yeniden yollanan mermi izi görüşe girdiği yerden itibaren görünür (LoL).
 */
@Mixin(ServerLevel.class)
public abstract class SisParcacikMixin {
	@Inject(method = "sendParticles(Lnet/minecraft/server/level/ServerPlayer;ZDDDLnet/minecraft/network/protocol/Packet;)Z",
			at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$sisParcacik(ServerPlayer oyuncu, boolean sinirsiz, double x, double y, double z, Packet<?> paket,
			CallbackInfoReturnable<Boolean> cir) {
		if (oyuncu.level() == (Object) this && !Sis.izleyenAlir(oyuncu, new Vec3(x, y, z))) cir.setReturnValue(false);
	}
}

package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.Izleyiciler;
import java.util.Set;
import net.minecraft.network.protocol.game.ServerboundTeleportToEntityPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Maçın izleyicisi ({@link Izleyiciler#izleyiciMi}) vanilya izleyici menüsüyle ("oyuncuya ışınlan") yalnız maçın dünyasındaki
 * bir varlığa ışınlanabilir. Yoksa Vadi'den başka boyuttaki herhangi bir oyuncunun yanına geçer, maç sonunda eski oyun modunu
 * orada geri alırdı (izleyici modu üzerinden ışınlanma açığı).
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class IzleyiciIsinlanmaMixin {
	@Inject(method = "handleTeleportToEntityPacket", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$izleyiciBoyutta(ServerboundTeleportToEntityPacket paket, CallbackInfo ci) {
		ServerPlayer p = ((ServerGamePacketListenerImpl) (Object) this).player;
		if (!p.level().getServer().isSameThread() || !p.isSpectator() || !Izleyiciler.izleyiciMi(p)) return;
		ci.cancel();
		Entity e = paket.getEntity(p.level());
		if (e != null) p.teleportTo(p.level(), e.getX(), e.getY(), e.getZ(), Set.of(), e.getYRot(), e.getXRot(), true);
	}
}

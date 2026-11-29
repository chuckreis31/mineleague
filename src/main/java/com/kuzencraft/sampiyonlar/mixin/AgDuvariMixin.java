package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.kalkan.AgDuvari;
import net.minecraft.network.protocol.common.ServerCommonPacketListener;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vadi kalkanının ağ duvarı ({@link AgDuvari}): istemciden gelen her özel paket buradan geçer (Fabric networking'in alıcıları
 * ve vanilya {@code handleCustomPayload}'a kanca atan modlar bu çağrının içinde çalışır). Yalnız oyun evresi
 * ({@link ServerGamePacketListenerImpl}); yapılandırma evresi geçer. Ağ iş parçacığında çalışır.
 */
@Mixin(ServerboundCustomPayloadPacket.class)
public abstract class AgDuvariMixin {
	@Inject(method = "handle(Lnet/minecraft/network/protocol/common/ServerCommonPacketListener;)V", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$agDuvari(ServerCommonPacketListener dinleyici, CallbackInfo ci) {
		if (dinleyici instanceof ServerGamePacketListenerImpl oyun
				&& AgDuvari.sustur(oyun.player, ((ServerboundCustomPayloadPacket) (Object) this).payload().type().id())) {
			ci.cancel();
		}
	}
}

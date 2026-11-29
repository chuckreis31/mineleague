package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.KomutDili;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Oyuncu oyun içinde dil değiştirince (istemci bilgisi paketi) komut ağacı yeni dilde yeniden gider
 * ({@link KomutDiliMixin}); yeniden bağlanmak gerekmez. Komut dili aynı kalıyorsa (ör. de_de → en_us, ikisi de
 * İngilizce görür) gönderilmez.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class KomutDiliYenileMixin {
	@WrapOperation(method = "handleClientInformation",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;updateOptions(Lnet/minecraft/server/level/ClientInformation;)V"))
	private void sampiyonlar$dilDegisti(ServerPlayer oyuncu, ClientInformation bilgi, Operation<Void> asil) {
		String once = KomutDili.dil(oyuncu);
		asil.call(oyuncu, bilgi);
		if (!once.equals(KomutDili.dil(oyuncu))) oyuncu.level().getServer().getCommands().sendCommands(oyuncu);
	}
}

package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.Sis;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Savaş sisinde sesler (LoL: sisteki birimin sesi duyulmaz): {@code PlayerList.broadcast} konumlu sesleri
 * ({@code ServerLevel.playSeededSound} — adım, vuruş, yetenek sesleri) ve dünya olaylarını ({@code levelEvent}: blok kırılma
 * vb.) menzildeki herkese yollar. Ses noktasını takımı görmeyen oyuncuya gönderilmez ({@link Sis#izleyenAlir}). Yapıların
 * (her zaman görünür) üstündeki sesler — kule atışı, yıkım — çevreleri sisteyken de gider ({@link Sis#yapidan}: kaynağa göre, konuma göre değil).
 */
@Mixin(PlayerList.class)
public abstract class SisSesMixin {
	@WrapWithCondition(method = "broadcast", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/Packet;)V"))
	private boolean sampiyonlar$sisSes(ServerGamePacketListenerImpl baglanti, Packet<?> paket,
			@Local(argsOnly = true, ordinal = 0) double x, @Local(argsOnly = true, ordinal = 1) double y,
			@Local(argsOnly = true, ordinal = 2) double z) {
		if (!(paket instanceof ClientboundSoundPacket || paket instanceof ClientboundSoundEntityPacket
				|| paket instanceof ClientboundLevelEventPacket)) return true;
		// Sis süzgecinden sonra minyon sesi payı (Sesler.minyon: oyuncu başına pencerede sınırlı)
		return Sis.sesAlir(baglanti.player, new Vec3(x, y, z)) && com.kuzencraft.sampiyonlar.mac.Sesler.oyuncuyaIzin(baglanti.player);
	}
}

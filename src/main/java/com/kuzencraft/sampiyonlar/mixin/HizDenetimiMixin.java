package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Atılma sırasında ve hemen sonrasında vanilla "moved too quickly" payını genişletir ({@link Hareket#hizDenetimiAtla}).
 * Gecikmede bir atılmanın paketleri tek tick'te gelince (5'ten fazla) vanilla payı 10 bloğa (100 = 10²) indirip
 * oyuncuyu atılmanın başladığı yere geri ışınlıyordu (Tilki Büyücü R'si gibi art arda atılmalarda belirgin).
 * {@code @ModifyExpressionValue} (MixinExtras): aynı sabiti değiştiren başka bir modla zincirlenir; {@code @ModifyConstant}
 * ikinci modda açılışta çökerdi (Ar-Ge 9 U7).
 * Denetim kapanmaz: pay 20 bloğa (400) çıkar; bir atılmanın tamamı (~9-14 blok) sığar, daha uzun sıçrama yine geri çevrilir.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class HizDenetimiMixin {
	@Shadow public ServerPlayer player;

	@ModifyExpressionValue(method = "handlePlayerPositionChange", at = @At(value = "CONSTANT", args = "floatValue=100.0"))
	private float sampiyonlar$atilmaPayi(float pay) {
		return Hareket.hizDenetimiAtla(player) ? 400.0F : pay;
	}
}

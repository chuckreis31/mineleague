package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import net.minecraft.commands.CommandSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BaseCommandBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hazır haritanın komut blokları Vadi boyutunda çalışmaz. Harita çalıya gireni kendi komut bloklarıyla vanilla görünmez
 * yapıyordu: sohbet "[@: Applied effect Invisibility ...]" ile doluyordu ve modun çalı/sis sistemiyle çakışıyordu
 * (kullanıcı, 14 Kasım 2026). Çalı, görüş ve haritanın bütün oyun kuralları modda. Yerleştirilmiş Vadi'de alan kutusunun
 * içindekiler (dünyanın başka yerindeki komut blokları çalışır).
 */
@Mixin(BaseCommandBlock.class)
abstract class VadiKomutBloguMixin {
	@Inject(method = "performCommand", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$vadideCalismasin(ServerLevel level, CallbackInfoReturnable<Boolean> cir) {
		if (VadiAlani.ayriBoyut(level) || VadiAlani.dunyasi(level) && VadiAlani.icinde(level,
				((BaseCommandBlock) (Object) this).createCommandSourceStack(level, CommandSource.NULL).getPosition())) cir.setReturnValue(false);
	}
}

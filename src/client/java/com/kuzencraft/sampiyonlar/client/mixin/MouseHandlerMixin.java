package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.PingIstemci;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ping radyal menüsü açıkken kamera dönmez; fare hareketi menüde dilim seçer ({@link PingIstemci}).
 * Vadi yerleştirme kalıbı açıkken tekerlek hotbar yerine kalıbın zeminini kaydırır ({@code KalipModu.tekerlek}); kapalıyken
 * tekerlek vanilyanındır (sessiz mod).
 * {@code @WrapOperation} (MixinExtras, Fabric Loader'da hazır): başka bir mod aynı çağrıyı sararsa çakışıp çökmez.
 */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
	@WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void sampiyonlar$pingMenusu(LocalPlayer oyuncu, double xo, double yo, Operation<Void> asil) {
		if (PingIstemci.menuAcik()) {
			PingIstemci.fare(xo, yo);
			return;
		}
		asil.call(oyuncu, xo, yo);
	}

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$kalipTekerlegi(long pencere, double xo, double yo, CallbackInfo ci) {
		if (pencere != 0L && pencere == net.minecraft.client.Minecraft.getInstance().getWindow().handle()
				&& com.kuzencraft.sampiyonlar.client.kalip.KalipModu.tekerlek(yo)) {
			ci.cancel();
		}
	}

	@Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$tabTik(long pencere, net.minecraft.client.input.MouseButtonInfo tus, int eylem, CallbackInfo ci) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (eylem == 1 && pencere != 0L && pencere == mc.getWindow().handle()
				&& com.kuzencraft.sampiyonlar.client.TabEkrani.tik(mc, tus.button())) {
			ci.cancel();
		}
	}
}

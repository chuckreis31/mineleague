package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.TusKalkani;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vadi kalkanı tuş katmanı ({@link TusKalkani}): maçta modun tuşuyla aynı tuştaki başka mod atamaları basılı sayılmaz,
 * tıklamaları tüketilir, tuş olaylarıyla eşleşmez. Maç dışında {@code TusKalkani.susar} hep false (hiçbir şey değişmez).
 */
@Mixin(KeyMapping.class)
public abstract class TusKalkaniMixin {
	@Shadow
	protected InputConstants.Key key;
	@Shadow
	private int clickCount;

	private boolean sampiyonlar$susar() {
		return TusKalkani.susar((KeyMapping) (Object) this, key);
	}

	@Inject(method = "isDown", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$basiliDegil(CallbackInfoReturnable<Boolean> cir) {
		if (sampiyonlar$susar()) cir.setReturnValue(false);
	}

	@Inject(method = "consumeClick", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$tikYut(CallbackInfoReturnable<Boolean> cir) {
		if (!sampiyonlar$susar()) return;
		if (clickCount > 0) TusKalkani.yutulan += clickCount;
		clickCount = 0;
		cir.setReturnValue(false);
	}

	@Inject(method = "matches(Lnet/minecraft/client/input/KeyEvent;)Z", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$olayEslesmez(KeyEvent olay, CallbackInfoReturnable<Boolean> cir) {
		if (sampiyonlar$susar()) cir.setReturnValue(false);
	}

	@Inject(method = "matchesMouse", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$fareEslesmez(MouseButtonEvent olay, CallbackInfoReturnable<Boolean> cir) {
		if (sampiyonlar$susar()) cir.setReturnValue(false);
	}

	@Inject(method = "matches(Lcom/mojang/blaze3d/platform/InputConstants$Key;)Z", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$tusEslesmez(InputConstants.Key tus, CallbackInfoReturnable<Boolean> cir) {
		if (sampiyonlar$susar()) cir.setReturnValue(false);
	}
}

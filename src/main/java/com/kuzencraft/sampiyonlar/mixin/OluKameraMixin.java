package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.Mac;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ölüm ekranında kamera titremesi (kullanıcı, 15 Kasım 2026): maçta ölen oyuncu izleyici moduna geçer ve vanilla izleyicide
 * sol tık, tıklanan varlığı "izle"r (kamera onun gözüne geçer, sunucu oyuncuyu her tick oraya taşır). MOBA'da sol tık
 * saldırı için basılı tutulduğundan ölünce kamera yakındaki minyona/şampiyona geçip onun kafa hareketleriyle sallanıyordu
 * (sis onu gizleyince de geri sıçrıyordu); ayrıca rakibin gözünden bakmak hile olurdu. Maç sürerken katılımcı başka
 * varlığı izleyemez; kendi kamerasına dönmesi serbest.
 */
@Mixin(ServerPlayer.class)
public abstract class OluKameraMixin {
	@Inject(method = "setCamera", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$izlemeYok(Entity yeni, CallbackInfo ci) {
		ServerPlayer bu = (ServerPlayer) (Object) this;
		if (yeni != null && yeni != bu && Mac.asama() == Mac.Asama.OYUN && Mac.katilimciMi(bu)) ci.cancel();
	}
}

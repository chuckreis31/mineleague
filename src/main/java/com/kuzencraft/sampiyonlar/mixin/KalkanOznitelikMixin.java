package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.kalkan.KalkanOzniteligi;
import com.kuzencraft.sampiyonlar.mac.kalkan.StatArindirma;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vadi kalkanı (Ar-Ge 14 §2): kalkan altındaki oyuncunun özniteliğine yabancı ad alanlı değiştirici eklenemez. Dört genel
 * ekleme kapısı (geçici/kalıcı, ekle/değiştir) ayrı ayrı: {@code addPermanentModifier} özel {@code addModifier}'dan sonra
 * kalıcı listeye de yazdığı için içteki metodu kesmek yetmez (kalıcı listeye kayıt kalır, oyuncu verisine yazılırdı).
 */
@Mixin(AttributeInstance.class)
abstract class KalkanOznitelikMixin implements KalkanOzniteligi {
	@Unique private AttributeMap sampiyonlar$harita;

	@Override
	public void sampiyonlar$haritaAyarla(AttributeMap harita) {
		sampiyonlar$harita = harita;
	}

	@Inject(method = {"addTransientModifier", "addOrUpdateTransientModifier", "addPermanentModifier", "addOrReplacePermanentModifier"},
			at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$kalkan(AttributeModifier degistirici, CallbackInfo ci) {
		if (sampiyonlar$harita != null && StatArindirma.engelle(sampiyonlar$harita, degistirici)) ci.cancel();
	}
}

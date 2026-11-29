package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Paralı Gözcü'ye gerçek binme (kullanıcı, 15 Kasım 2026: "sürme animasyonu çok titreşimli, at sürer gibi olsun"). Vanilla
 * sunucu kaydedilmeyen ({@code noSave}) varlık türlerine binmeyi reddeder; Gözcü kaydedilmesin diye noSave kalır (oyuncu
 * verisine yazılsa bile türü kimliksiz olduğu için yeniden doğmaz), yalnızca binme denetiminde bu türe izin verilir.
 * {@code @WrapOperation} (MixinExtras): başka bir mod aynı çağrıyı sararsa çakışıp çökmez.
 */
@Mixin(Entity.class)
public abstract class GozcuBinmeMixin {
	@WrapOperation(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;canSerialize()Z"))
	private boolean sampiyonlar$gozcuyeBinilir(EntityType<?> tur, Operation<Boolean> asil) {
		return asil.call(tur) || tur == Sampiyonlar.PARALI_GOZCU;
	}
}

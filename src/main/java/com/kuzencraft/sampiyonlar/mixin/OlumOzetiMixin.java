package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.OlumOzeti;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ölüm özeti için oyuncunun aldığı hasarı ölçer: hurtServer başında can + kalkan, hasar işlendikten sonra (ölüm
 * kontrolünden ve Fabric'in ALLOW_DEATH olayından önce, resolveMobResponsibleForDamage çağrısında) farkı
 * {@link OlumOzeti#kaydet}'e yazar. Böylece öldüren vuruş da kaydedilir (Mac.olumIzni canı doldurmadan önce).
 */
@Mixin(LivingEntity.class)
public abstract class OlumOzetiMixin {
	@Unique private float sampiyonlar$ozetCan = -1;
	@Unique private float sampiyonlar$ozetKalkan;

	@Inject(method = "hurtServer", at = @At("HEAD"))
	private void sampiyonlar$ozetBasi(ServerLevel level, DamageSource kaynak, float miktar, CallbackInfoReturnable<Boolean> cir) {
		LivingEntity bu = (LivingEntity) (Object) this;
		if (!(bu instanceof ServerPlayer)) return;
		sampiyonlar$ozetCan = bu.getHealth();
		sampiyonlar$ozetKalkan = bu.getAbsorptionAmount();
	}

	@Inject(method = "hurtServer", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;resolveMobResponsibleForDamage(Lnet/minecraft/world/damagesource/DamageSource;)V"))
	private void sampiyonlar$ozetSonu(ServerLevel level, DamageSource kaynak, float miktar, CallbackInfoReturnable<Boolean> cir) {
		LivingEntity bu = (LivingEntity) (Object) this;
		if (!(bu instanceof ServerPlayer sp) || sampiyonlar$ozetCan < 0) return;
		float can = Math.max(0, sampiyonlar$ozetCan - Math.max(0, bu.getHealth()));
		float kalkan = Math.max(0, sampiyonlar$ozetKalkan - bu.getAbsorptionAmount());
		sampiyonlar$ozetCan = -1;
		OlumOzeti.kaydet(sp, kaynak, can, kalkan);
		com.kuzencraft.sampiyonlar.stat.Hasar.gercekKayipBildir(sp, can + kalkan);
	}
}

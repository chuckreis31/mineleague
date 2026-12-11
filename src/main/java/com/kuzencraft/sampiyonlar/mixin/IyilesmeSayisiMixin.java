package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.stat.SavasSayilari;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Uçan iyileşme sayısı (Ar-Ge 23 A4): {@code heal} öncesi ve sonrası can farkı (iyileşme azaltma ve can sınırı sonrası gerçekten
 * dolan) {@link SavasSayilari#iyilesme}'ye. Yalnız sunucuda; can yenilenmesini {@code SavasSayilari.yenilenme} ayıklar.
 */
@Mixin(LivingEntity.class)
public abstract class IyilesmeSayisiMixin {
	@Unique
	private float sampiyonlar$iyilesmeOncesi = -1;

	@Inject(method = "heal", at = @At("HEAD"))
	private void sampiyonlar$iyilesmeBasi(float miktar, CallbackInfo ci) {
		LivingEntity bu = (LivingEntity) (Object) this;
		sampiyonlar$iyilesmeOncesi = bu.level().isClientSide() ? -1 : bu.getHealth();
	}

	@Inject(method = "heal", at = @At("TAIL"))
	private void sampiyonlar$iyilesmeSonu(float miktar, CallbackInfo ci) {
		if (sampiyonlar$iyilesmeOncesi < 0) return;
		LivingEntity bu = (LivingEntity) (Object) this;
		float fark = bu.getHealth() - sampiyonlar$iyilesmeOncesi;
		sampiyonlar$iyilesmeOncesi = -1;
		if (fark > 0) SavasSayilari.iyilesme(bu, fark);
	}
}

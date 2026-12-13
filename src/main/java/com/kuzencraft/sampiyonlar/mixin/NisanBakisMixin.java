package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Can çubuğuna bakarak nişan (Ar-Ge 27 tur 3): oyuncu yeteneği rakibin baş üstü bloğuna bakarken kullandıysa, o kullanım
 * süresince bakışı rakibin gövdesine yönelir ({@link Hedefleme#cubukBaslat}). Şampiyon sınıfları yönü doğrudan
 * {@code oyuncu.getLookAngle()} ile okuduğu için düzeltme burada; kilit yokken tek bir alan okumasıdır.
 * Gerçek bakış: {@link Hedefleme#gercekBakis}.
 */
@Mixin(Entity.class)
public abstract class NisanBakisMixin {
	@Inject(method = "getLookAngle", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$cubugaBakis(CallbackInfoReturnable<Vec3> cir) {
		Vec3 yon = Hedefleme.bakisKilidi((Entity) (Object) this);
		if (yon != null) cir.setReturnValue(yon);
	}
}

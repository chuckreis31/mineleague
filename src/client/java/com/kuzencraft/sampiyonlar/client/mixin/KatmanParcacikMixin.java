package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.efekt.KatmanAnahtari;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Yalnız testler (savaş okunabilirliği): çizilen parçacığı sayar, {@link KatmanAnahtari} parçacık / toz katmanını
 * kapattıysa çizmez. Anahtarlar varsayılan açık: oyunda parçacıklar değişmez.
 */
@Mixin(SingleQuadParticle.class)
public abstract class KatmanParcacikMixin {
	@Inject(method = "extract", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$katman(QuadParticleRenderState durum, Camera kamera, float kesir, CallbackInfo ci) {
		if (!KatmanAnahtari.parcacikCizilir((Particle) (Object) this)) ci.cancel();
	}
}

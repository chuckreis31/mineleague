package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.EfektDurumu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
	/** Gizlilikteki başka oyuncular hiç çizilmez: gövde, zırh, eşya, isim, gölge dahil. */
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$gizle(Entity entity, Frustum culler, double camX, double camY, double camZ, float partialTicks,
			CallbackInfoReturnable<Boolean> cir) {
		if (entity instanceof Player && entity != Minecraft.getInstance().player && EfektDurumu.gizli(entity)) {
			cir.setReturnValue(false);
		}
		// Savaş sisi: takımımın göremediği rakip / tarafsız birimler çizilmez
		if (com.kuzencraft.sampiyonlar.client.Gorus.sisde(entity)) cir.setReturnValue(false);
	}

	/**
	 * Çalıdaki / çalı arkasındaki görünür birim çimenin önüne çizilsin ({@link com.kuzencraft.sampiyonlar.client.CaliOnu}).
	 * Gölge yerdeki bloklara göre hesaplandığı için yaklaştırılmış modelde havada kalır; o yüzden kaldırılır.
	 */
	@Inject(method = "createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;",
			at = @At("RETURN"))
	private void sampiyonlar$caliOnu(Entity entity, float partialTicks, CallbackInfoReturnable<EntityRenderState> cir) {
		EntityRenderState state = cir.getReturnValue();
		float yaklas = com.kuzencraft.sampiyonlar.client.CaliOnu.yaklasma(entity, partialTicks);
		((com.kuzencraft.sampiyonlar.client.CaliOnuDurumu) state).sampiyonlar$yaklasma(yaklas);
		if (yaklas > 0) state.shadowPieces.clear();
	}
}

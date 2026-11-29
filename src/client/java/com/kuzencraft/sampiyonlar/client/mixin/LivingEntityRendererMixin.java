package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.EfektDurumu;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {

	/** Render durumuna takla açısını yaz; gizli yerel oyuncuyu kendine yarı saydam göster. */
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
			at = @At("TAIL"))
	private void sampiyonlar$durumYaz(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
		if (!(state instanceof AvatarRenderState avatar) || !(entity instanceof Player)) return;

		float[] takla = EfektDurumu.takla(entity, partialTicks);
		SampiyonRenderState ek = (SampiyonRenderState) avatar;
		if (takla != null) {
			ek.sampiyonlar$takla(takla[0], takla[1], takla[2]);
			avatar.isCrouching = true; // yuvarlanırken toplansın
		} else {
			ek.sampiyonlar$takla(0, 0, 0);
		}

		Minecraft mc = Minecraft.getInstance();
		boolean kendi = entity == mc.player;
		// Çalıda (Vadi'de): kendin ve takım arkadaşların yarı saydam görünür (LoL'deki gibi; rakip zaten hiç çizilmez,
		// sunucu göndermez). Önceden çalıdaki oyuncu kendine normal görünüyordu (kullanıcı, 14 Kasım 2026).
		boolean calida = mc.level != null && mc.player != null && com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.icinde(entity)
				&& (kendi || entity.isAlliedTo(mc.player)) && com.kuzencraft.sampiyonlar.mac.Cali.caliBlokta(entity);
		if (kendi && EfektDurumu.gizli(entity) || calida) {
			// Kendini F5'te hayalet gibi gör: gövde yarı saydam çizilir
			state.isInvisible = true;
			state.isInvisibleToPlayer = false;
		}
	}

	/** Model çizilmeden önce, dünya ekseninde hareket yönüne doğru 360° döndür. */
	@Inject(method = "setupRotations", at = @At("HEAD"))
	private void sampiyonlar$taklaDondur(LivingEntityRenderState state, PoseStack poseStack, float bodyRot, float entityScale, CallbackInfo ci) {
		if (!(state instanceof SampiyonRenderState ek)) return;
		float aci = ek.sampiyonlar$taklaAci();
		if (aci == 0) return;
		float ex = ek.sampiyonlar$eksenX();
		float ez = ek.sampiyonlar$eksenZ();
		float uzunluk = (float) Math.sqrt(ex * ex + ez * ez);
		if (uzunluk < 1.0E-4F) return;
		float merkez = state.boundingBoxHeight * 0.5F / entityScale;
		poseStack.rotateAround(new Quaternionf().rotateAxis(aci, ex / uzunluk, 0, ez / uzunluk), 0, merkez, 0);
	}
}

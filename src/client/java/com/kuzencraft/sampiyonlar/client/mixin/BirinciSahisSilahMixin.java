package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.model.ModelCizimi;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Birinci şahısta yumruğun yerinde şampiyonun silahı: çizim durumu çıkarıldıktan sonra boş ele istemcide üretilen silah
 * konur ({@code client/model/ModelCizimi}). Oyuncunun envanteri ve el değiştirme animasyonu etkilenmez; gerçek eşya
 * tutuluyorsa dokunulmaz.
 */
@Mixin(FirstPersonHandsAndItems.class)
public abstract class BirinciSahisSilahMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void sampiyonlar$silah(LocalPlayer player, float partialTicks, FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
		ModelCizimi.birinciSahisSilah(player, state);
	}
}

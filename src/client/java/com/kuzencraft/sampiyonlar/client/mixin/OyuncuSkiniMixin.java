package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.Dokular;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Şampiyon seçili oyuncunun skini (varlıktan okunan) şampiyonunkidir. 3D Skin Layers dış katmanın 3B ağını, ETF skin
 * özelliklerini, birinci şahıs kolu ve başka modlar skini {@code getSkin()}'den okur; özel skin modları (Quick Skin
 * {@code @Inject RETURN}) burada kendi skinlerini döndürür. {@code @WrapMethod} onları da sarar: şampiyonda dönüş her zaman
 * şampiyon skinidir (3B dış katman şampiyonun skininden kurulur), şampiyon yokken asıl metot ve modlar aynen çalışır
 * (sessiz mod). Tab listesi / sohbet başı {@code PlayerInfo}'dan okur: orada oyuncunun kendi yüzü kalır.
 */
@Mixin(AbstractClientPlayer.class)
public abstract class OyuncuSkiniMixin {
	@WrapMethod(method = "getSkin()Lnet/minecraft/world/entity/player/PlayerSkin;")
	private PlayerSkin sampiyonlar$sampiyonSkini(Operation<PlayerSkin> asil) {
		PlayerSkin oz = asil.call();
		PlayerSkin sampiyon = Dokular.secilenSkin((AbstractClientPlayer) (Object) this, oz == null ? null : oz.elytra());
		return sampiyon != null ? sampiyon : oz;
	}
}

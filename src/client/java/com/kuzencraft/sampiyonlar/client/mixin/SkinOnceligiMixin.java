package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.Dokular;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Şampiyon seçili oyuncunun gövdesi her zaman şampiyonun skiniyle çizilir. Skin modları çizim dokusunu
 * {@code getTextureLocation}'ın başında kendi dokularıyla değiştirir (Quick Skin: {@code @Inject HEAD} + iptal, çizim
 * durumundaki skine bakmaz); {@code @WrapMethod} (MixinExtras) başka modların bu metoda kancalarını da sarar, yani şampiyon
 * skininde onlar hiç çalışmaz. Şampiyon yokken asıl metot (ve modların kancaları) aynen çalışır: oyuncunun özel skini kalır.
 * Hiçbir modun sınıfına dokunulmaz: mod yoksa da aynı yol.
 * <p>Skin dokusunu varlıktan okuyan modlar (3D Skin Layers'ın 3B dış katmanı, ETF) için {@link OyuncuSkiniMixin};
 * pelerin için {@link PelerinMixin}.
 */
@Mixin(AvatarRenderer.class)
public abstract class SkinOnceligiMixin {
	@WrapMethod(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Lnet/minecraft/resources/Identifier;")
	private Identifier sampiyonlar$sampiyonDokusu(AvatarRenderState state, Operation<Identifier> asil) {
		// AvatarRendererMixin seçili şampiyonda çizim durumuna şampiyon skinini yazdı
		if (Dokular.sampiyonSkiniMi(state.skin)) return state.skin.body().texturePath();
		return asil.call(state);
	}
}

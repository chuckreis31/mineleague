package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Oyuncu modeline özel durumlar. {@code AvatarRenderer.extractRenderState} üst sınıftan SONRA skini ve pozu yeniden
 * yazdığı için bunlar burada, onun sonunda ayarlanır.
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
			at = @At("TAIL"))
	private void sampiyonlar$skinVePoz(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
		// Şampiyon seçiliyse model şampiyonun skinini giyer (pelerin gizlenir). Birinci şahıs el de bunu kullanır.
		String secili = com.kuzencraft.sampiyonlar.champion.KitOdunc.gorunum(entity); // ödünç kit: ele geçirilen şampiyonun skini
		if (secili != null && ChampionRegistry.get(secili) != null) {
			// Pelerin şampiyon görünüşünü bozmasın: şampiyon seçiliyken gizlenir (bırakınca geri gelir)
			state.skin = com.kuzencraft.sampiyonlar.client.Dokular.sampiyonSkini(secili, state.skin.elytra());
			state.showCape = false;
			// Skinin şapka/ceket katmanları (kapüşon, saç, pelerin) her zaman görünsün
			state.showHat = true;
			state.showJacket = true;
			state.showLeftSleeve = true;
			state.showRightSleeve = true;
			state.showLeftPants = true;
			state.showRightPants = true;
		}
		// Maçta isim: duvar arkasındaki rakibin adı görünmez (fog of war); renk LoL gibi takım arkadaşı mavi, rakip kırmızı.
		// F1'de (HUD gizli) etiket yok: vanilla takımlı oyuncuda bunu atlıyor. Şampiyonun etiketi maçta çubuğun üstünde
		// uzaklıkla büyüyerek çizilir (SampiyonTanima), vanillanınki kapanır; maç dışında "lakap · ad".
		if (entity instanceof net.minecraft.world.entity.player.Player oyuncu && oyuncu != net.minecraft.client.Minecraft.getInstance().player
				&& state.nameTag != null) {
			boolean mac = com.kuzencraft.sampiyonlar.client.Gorus.macta();
			boolean sampiyon = com.kuzencraft.sampiyonlar.client.efekt.SampiyonTanima.sampiyon(oyuncu) != null;
			if (sampiyon && com.kuzencraft.sampiyonlar.client.efekt.SampiyonTanima.etiketCiziliyor()
					|| mac && (!com.kuzencraft.sampiyonlar.client.Gorus.gorunur(oyuncu)
					|| net.minecraft.client.Minecraft.getInstance().gui.hud.isHidden())) {
				state.nameTag = null;
				state.scoreText = null;
			} else if (sampiyon) {
				state.nameTag = com.kuzencraft.sampiyonlar.client.efekt.SampiyonTanima.isimEtiketi(oyuncu, state.nameTag);
			} else if (mac) {
				boolean dost = oyuncu.getTeam() != null && com.kuzencraft.sampiyonlar.client.TakimRengi.dost(oyuncu.getTeam().getName());
				state.nameTag = net.minecraft.network.chat.Component.literal(oyuncu.getScoreboardName()).withColor(dost ? 0x6AB0FF : 0xFF6A6A);
			}
		}
		// Takla sırasında toplanma pozu (üst sınıftaki ayar burada eziliyordu)
		if (((SampiyonRenderState) state).sampiyonlar$taklaAci() != 0) {
			state.isCrouching = true;
		}
		// 3B şampiyon modeli: model kaydı, oynayan klip, elde silah, etiket yüksekliği (etiket yukarıda son hâlini aldı)
		com.kuzencraft.sampiyonlar.client.model.ModelCizimi.durumYaz(entity, state, partialTicks);
	}
}

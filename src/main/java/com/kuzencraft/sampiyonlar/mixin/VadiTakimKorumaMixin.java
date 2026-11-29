package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vadi takımındaki (mavi/kırmızı) bir oyuncu ya da birim başka bir mod/veri paketi tarafından başka bir scoreboard takımına
 * alınamaz. Örnek: KuzenCraft'taki {@code lib-5555ff} veri paketi her tick takımı olmayan ya da kendi takımında olmayan herkesi
 * {@code jodek.default}'a sokuyordu; maçta oyuncular takımsız kalıyor, maç başlamıyordu (KuzenCraft uyumluluk denemesi,
 * 20 Kasım 2026). Vadi takımından çıkmak {@code removePlayerFromTeam} ile (/vadi ayril, maç sonu) eskisi gibi serbest; Vadi
 * takımları arasında geçiş serbest. Bilerek başka takıma almak isteyen önce Vadi takımından çıkarır.
 */
@Mixin(Scoreboard.class)
public abstract class VadiTakimKorumaMixin {
	@Inject(method = "addPlayerToTeam", at = @At("HEAD"), cancellable = true)
	private void sampiyonlar$vadiTakiminiKoru(String oyuncu, PlayerTeam hedef, CallbackInfoReturnable<Boolean> cir) {
		PlayerTeam simdiki = ((Scoreboard) (Object) this).getPlayersTeam(oyuncu);
		if (simdiki == null || simdiki == hedef || !vadiTakimi(simdiki)) return;
		if (hedef != null && vadiTakimi(hedef)) return;
		cir.setReturnValue(false);
	}

	private static boolean vadiTakimi(PlayerTeam t) {
		String ad = t.getName();
		return Takimlar.MAVI.equals(ad) || Takimlar.KIRMIZI.equals(ad);
	}
}

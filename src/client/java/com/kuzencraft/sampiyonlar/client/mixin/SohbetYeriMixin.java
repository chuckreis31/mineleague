package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.IstatistikHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Maçta sohbet alt paneli (istatistik kutusu, portre, yetenekler) örtmesin: sohbetin yerleşimini hesaplayan tek yöntemin
 * ekran yüksekliği {@link IstatistikHud#sohbetKaydirma} kadar kısalır. Çizim, tıklanabilir yazı yakalama ve sohbet ekranı
 * aynı yöntemden geçer; tıklama yeri çizimle hep aynı.
 */
@Mixin(ChatComponent.class)
public abstract class SohbetYeriMixin {
	@ModifyVariable(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
			at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private int sampiyonlar$panelinUstunde(int ekranYuksekligi) {
		var pencere = Minecraft.getInstance().getWindow();
		return ekranYuksekligi - IstatistikHud.sohbetKaydirma(pencere.getGuiScaledWidth(), ekranYuksekligi);
	}
}

package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.KomutDili;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Oyuncuya giden komut ağacı (sohbetteki öneriler) yalnız oyuncunun dilindeki komut adlarını taşır
 * ({@link KomutDili#onerilir}): {@code sendCommands → fillUsableCommands} her dalı {@code canUse} ile süzer; bu sarmalayıcı
 * yetki kararına dil kararını ekler. Sunucudaki ağaç değişmez: öbür dilin adı yazılırsa yine çalışır.
 * {@code @WrapOperation} (MixinExtras): aynı çağrıyı saran başka bir modla zincirlenir.
 */
@Mixin(Commands.class)
public abstract class KomutDiliMixin {
	@WrapOperation(method = "fillUsableCommands",
			at = @At(value = "INVOKE", target = "Lcom/mojang/brigadier/tree/CommandNode;canUse(Ljava/lang/Object;)Z"))
	private static boolean sampiyonlar$dilSuzmesi(CommandNode<?> dal, Object kaynak, Operation<Boolean> asil,
			@Local(argsOnly = true, ordinal = 0) CommandNode<?> ebeveyn) {
		return asil.call(dal, kaynak) && KomutDili.onerilir(ebeveyn, dal, kaynak);
	}
}

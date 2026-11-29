package com.kuzencraft.sampiyonlar.mixin;

import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Öznitelik üst sınırını değiştirmek için (en yüksek can 1024 ile sınırlı; LoL canları 2000-5000). */
@Mixin(RangedAttribute.class)
public interface RangedAttributeErisim {
	@Mutable
	@Accessor("maxValue")
	void sampiyonlar$setMaxValue(double deger);
}

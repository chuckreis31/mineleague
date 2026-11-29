package com.kuzencraft.sampiyonlar.mac.kalkan;

import net.minecraft.world.entity.ai.attributes.AttributeMap;

/**
 * {@code AttributeInstance}'a mixin'le eklenen sahip haritası ({@code mixin/KalkanOznitelikMixin}): örnek kendi haritasını
 * bilmez; {@code AttributeMap.getInstance} döndürürken yazar ({@code mixin/KalkanHaritaMixin}).
 */
public interface KalkanOzniteligi {
	void sampiyonlar$haritaAyarla(AttributeMap harita);
}

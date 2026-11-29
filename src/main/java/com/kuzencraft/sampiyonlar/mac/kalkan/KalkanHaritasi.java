package com.kuzencraft.sampiyonlar.mac.kalkan;

import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;

/**
 * {@link AttributeMap}'e mixin'le eklenen kalkan bayrağı ve erişimler ({@code mixin/KalkanHaritaMixin}). Bayraklı haritanın
 * öznitelik örneklerine yabancı ad alanlı değiştirici eklenemez ({@code mixin/KalkanOznitelikMixin} → {@link StatArindirma#engelle}).
 */
public interface KalkanHaritasi {
	boolean sampiyonlar$kalkanda();

	void sampiyonlar$kalkanAyarla(boolean kalkanda);

	/** Haritanın şu ana dek oluşmuş öznitelik örnekleri (salt okunur kullan). */
	Map<Holder<Attribute>, AttributeInstance> sampiyonlar$ornekler();

	/** Varlık türünün varsayılan taban değeri (türde yoksa özniteliğin kendi varsayılanı). */
	double sampiyonlar$varsayilanTaban(Holder<Attribute> oznitelik);

	static KalkanHaritasi of(AttributeMap harita) {
		return (KalkanHaritasi) harita;
	}
}

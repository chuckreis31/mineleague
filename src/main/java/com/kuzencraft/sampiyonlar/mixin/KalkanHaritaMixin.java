package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.kalkan.KalkanHaritasi;
import com.kuzencraft.sampiyonlar.mac.kalkan.KalkanOzniteligi;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vadi kalkanı (Ar-Ge 14 §2): öznitelik haritasına kalkan bayrağı. Örnekler haritalarını bilmez: {@code getInstance}
 * döndürdüğü her örneğe sahibini yazar (yeni oluşan örnek de), {@code KalkanOznitelikMixin} ekleme anında bayrağa bakar.
 */
@Mixin(AttributeMap.class)
abstract class KalkanHaritaMixin implements KalkanHaritasi {
	@Shadow @Final private Map<Holder<Attribute>, AttributeInstance> attributes;
	@Shadow @Final private AttributeSupplier supplier;
	@Unique private boolean sampiyonlar$kalkan;

	@Inject(method = "getInstance", at = @At("RETURN"))
	private void sampiyonlar$sahibiniYaz(Holder<Attribute> oznitelik, CallbackInfoReturnable<AttributeInstance> cir) {
		AttributeInstance ornek = cir.getReturnValue();
		if (ornek != null) ((KalkanOzniteligi) ornek).sampiyonlar$haritaAyarla((AttributeMap) (Object) this);
	}

	@Override
	public boolean sampiyonlar$kalkanda() {
		return sampiyonlar$kalkan;
	}

	@Override
	public void sampiyonlar$kalkanAyarla(boolean kalkanda) {
		sampiyonlar$kalkan = kalkanda;
		// Şu ana dek oluşmuş örnekler de sahibini bilsin (getInstance'tan geçmeden tutulan örnek kalmasın)
		for (AttributeInstance ornek : attributes.values()) ((KalkanOzniteligi) ornek).sampiyonlar$haritaAyarla((AttributeMap) (Object) this);
	}

	@Override
	public Map<Holder<Attribute>, AttributeInstance> sampiyonlar$ornekler() {
		return attributes;
	}

	@Override
	public double sampiyonlar$varsayilanTaban(Holder<Attribute> oznitelik) {
		return supplier.hasAttribute(oznitelik) ? supplier.getBaseValue(oznitelik) : oznitelik.value().getDefaultValue();
	}
}

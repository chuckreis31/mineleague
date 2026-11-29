package com.kuzencraft.sampiyonlar.mac.kalkan;

import java.util.ArrayList;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;

/**
 * Vadi kalkanı §3: etkiler. Kalkana girişte {@code sampiyonlar} (ve izinli ad alanları) ile maçın kendisinin kullandığı vanilya
 * etkileri ({@link KalkanAyarlari#macVanilyaEtkileri}) dışındaki bütün etkiler kaldırılır ve <b>saklanmaz</b> (kısa süreli;
 * oyun başında {@code Mac.hazirla} zaten hepsini siler). Kalkan süresince yabancı ad alanlı (minecraft ve sampiyonlar dışı)
 * etki uygulanamaz ({@code mixin/KalkanEtkiMixin}); maçın vanilya etkileri (görünmezlik, yorgunluk...) serbest.
 */
public final class EtkiKalkani {
	private EtkiKalkani() {}

	static Identifier kimlik(Holder<MobEffect> etki) {
		return etki.unwrapKey().map(ResourceKey::identifier).orElse(null);
	}

	/** Girişte: yabancı etkileri kaldırır. Kaldırma kancası hata atan etki (başka mod) kalır, diğerleri sürer. */
	static void temizle(ServerPlayer p, Kalkan.Rapor rapor) {
		if (!KalkanAyarlari.etkiler()) return;
		for (MobEffectInstance e : new ArrayList<>(p.getActiveEffects())) {
			Identifier id = kimlik(e.getEffect());
			if (id == null || KalkanAyarlari.modSerbest(id.getNamespace())) continue;
			if (StatArindirma.vanilya(id) && KalkanAyarlari.macVanilyaEtkileri().contains(id.getPath())) continue;
			if (KalkanHatasi.calistir(p, "etki temizliği: " + id, () -> p.removeEffect(e.getEffect()))) {
				rapor.etki++;
				rapor.adAlani(id.getNamespace());
			}
		}
	}

	/** Mixin kapısı: bu etki kalkan altındaki oyuncuya uygulanamaz mı? */
	public static boolean engelle(ServerPlayer p, MobEffectInstance etki) {
		if (!KalkanAyarlari.etkiler() || !Kalkan.kalkanda(p)) return false;
		Identifier id = kimlik(etki.getEffect());
		if (id == null || StatArindirma.vanilya(id) || KalkanAyarlari.modSerbest(id.getNamespace())) return false;
		Kalkan.engellendi(Kalkan.ENGELLENEN_ETKI, id.getNamespace(), id.toString());
		return true;
	}
}

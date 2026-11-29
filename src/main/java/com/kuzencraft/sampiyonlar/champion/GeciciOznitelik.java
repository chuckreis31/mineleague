package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * Süreli öznitelik değiştiricileri (boyut büyütme, şampiyon olmayan birimlere geçici azami can vb.).
 * Geçicidir (dünyaya kaydedilmez); süre bitince, birim ölünce ya da sunucu kapanınca kaldırılır.
 * Aynı kimlikle tekrar eklemek süreyi ve miktarı yeniler.
 */
public final class GeciciOznitelik {
	private record Kayit(Holder<Attribute> oznitelik, Identifier id) {}

	private static final Map<LivingEntity, Map<Kayit, int[]>> KAYITLAR = new HashMap<>();

	private GeciciOznitelik() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
	}

	/** {@code tick} süreliğine değiştirici ekler (aynı kimlik varsa yeniler). */
	public static void ekle(LivingEntity e, Holder<Attribute> oznitelik, Identifier id, double miktar,
			AttributeModifier.Operation islem, int tick) {
		AttributeInstance inst = e.getAttribute(oznitelik);
		if (inst == null || tick <= 0) return;
		inst.removeModifier(id);
		inst.addTransientModifier(new AttributeModifier(id, miktar, islem));
		KAYITLAR.computeIfAbsent(e, x -> new HashMap<>()).put(new Kayit(oznitelik, id), new int[] {tick});
	}

	/** Değiştiriciyi hemen kaldırır. */
	public static void kaldir(LivingEntity e, Holder<Attribute> oznitelik, Identifier id) {
		Map<Kayit, int[]> m = KAYITLAR.get(e);
		Kayit k = new Kayit(oznitelik, id);
		if (m != null) m.remove(k);
		sil(e, k);
	}

	/** Kalan süre (tick; yoksa 0). */
	public static int kalan(LivingEntity e, Holder<Attribute> oznitelik, Identifier id) {
		Map<Kayit, int[]> m = KAYITLAR.get(e);
		int[] s = m == null ? null : m.get(new Kayit(oznitelik, id));
		return s == null ? 0 : s[0];
	}

	private static void sil(LivingEntity e, Kayit k) {
		AttributeInstance inst = e.getAttribute(k.oznitelik());
		if (inst != null) inst.removeModifier(k.id());
		// Azami can düşünce mevcut can taşmasın
		if (e.getHealth() > e.getMaxHealth()) e.setHealth(e.getMaxHealth());
	}

	private static void tick() {
		Iterator<Map.Entry<LivingEntity, Map<Kayit, int[]>>> it = KAYITLAR.entrySet().iterator();
		while (it.hasNext()) {
			var en = it.next();
			LivingEntity e = en.getKey();
			boolean gitti = !e.isAlive() || e.isRemoved();
			List<Kayit> biten = new ArrayList<>();
			for (var k : en.getValue().entrySet()) {
				if (gitti || --k.getValue()[0] <= 0) biten.add(k.getKey());
			}
			for (Kayit k : biten) {
				en.getValue().remove(k);
				sil(e, k);
			}
			if (en.getValue().isEmpty()) it.remove();
		}
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}) ve sunucu kapanışı: bütün süreli değiştiriciler (hız, azami can...) kalkar. */
	public static void hepsiniTemizle() {
		for (var en : KAYITLAR.entrySet()) {
			for (Kayit k : en.getValue().keySet()) sil(en.getKey(), k);
		}
		KAYITLAR.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("GeciciOznitelik", GeciciOznitelik::hepsiniTemizle); } // sıfırlama defteri
}

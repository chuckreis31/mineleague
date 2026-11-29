package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Ölüm işareti (Zed'in ultisi gibi): {@code kaynak} oyuncunun işaretli hedefe süre boyunca verdiği bütün hasar biriktirilir;
 * süre bitince {@code patlat(hedef, birikim)} çağrılır (birikim LoL canı cinsinden: vanilla yaratıkta ×30). Şampiyon,
 * patlamada birikimin bir yüzdesini ve ek hasarı kendisi verir. Hedef ölürse işaret düşer.
 */
public final class OlumIsareti {
	private static final class Isaret {
		final ServerPlayer kaynak;
		final LivingEntity hedef;
		int kalan;
		double birikim;
		final BiConsumer<LivingEntity, Double> patlat;
		int gorsel;

		Isaret(ServerPlayer kaynak, LivingEntity hedef, int kalan, BiConsumer<LivingEntity, Double> patlat) {
			this.kaynak = kaynak;
			this.hedef = hedef;
			this.kalan = kalan;
			this.patlat = patlat;
		}
	}

	private static final List<Isaret> ISARETLER = new ArrayList<>();

	private OlumIsareti() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
	}

	/**
	 * @param tick  patlamaya kadar süre
	 * @param stil  hedefin üstünde süre boyunca görünen {@link GorselEfekt} varlık stili (0 = yok)
	 */
	public static void isaretle(ServerPlayer kaynak, LivingEntity hedef, int tick, int stil, BiConsumer<LivingEntity, Double> patlat) {
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.karisamaz(kaynak, hedef)) return;
		ISARETLER.removeIf(i -> i.kaynak == kaynak && i.hedef == hedef);
		Isaret i = new Isaret(kaynak, hedef, tick, patlat);
		if (stil > 0) i.gorsel = GorselEfekt.varlik(kaynak.level(), stil, hedef, 1, tick);
		ISARETLER.add(i);
	}

	/** Bu oyuncunun bu hedefteki işaretinin şu ana kadarki birikimi (işaret yoksa -1). */
	public static double birikim(ServerPlayer kaynak, LivingEntity hedef) {
		for (Isaret i : ISARETLER) if (i.kaynak == kaynak && i.hedef == hedef) return i.birikim;
		return -1;
	}

	public static boolean isaretliMi(LivingEntity hedef) {
		for (Isaret i : ISARETLER) if (i.hedef == hedef) return true;
		return false;
	}

	/** Her hasar olayında (AbilityManager): işaret sahibinin verdiği hasarı biriktirir. */
	public static void hasar(LivingEntity hedef, DamageSource kaynak, float alinan) {
		if (ISARETLER.isEmpty() || alinan <= 0 || !(kaynak.getEntity() instanceof ServerPlayer p)) return;
		for (Isaret i : ISARETLER) {
			if (i.kaynak == p && i.hedef == hedef) i.birikim += Hasar.lolOlcekli(hedef) ? alinan : alinan * Hasar.VANILLA_OLCEK;
		}
	}

	private static void tick() {
		if (ISARETLER.isEmpty()) return;
		List<Isaret> patlayan = new ArrayList<>();
		ISARETLER.removeIf(i -> {
			if (!i.hedef.isAlive() || i.hedef.isRemoved() || i.kaynak.isRemoved()) {
				if (i.gorsel > 0) GorselEfekt.bitir(i.kaynak.level(), i.gorsel, i.hedef.position());
				return true;
			}
			if (--i.kalan > 0) return false;
			patlayan.add(i);
			return true;
		});
		// Patlama hasarı listeyi değiştirebilir (yeni işaret): döngüden sonra
		for (Isaret i : patlayan) Baglam.calistir(i.kaynak, "ölüm işareti patlaması", () -> i.patlat.accept(i.hedef, i.birikim));
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}) ve sunucu kapanışı: bütün işaretler patlamadan silinir. */
	public static void hepsiniTemizle() {
		ISARETLER.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("OlumIsareti", OlumIsareti::hepsiniTemizle); } // sıfırlama defteri
}

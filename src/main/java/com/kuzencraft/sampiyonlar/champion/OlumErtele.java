package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Ölümü erteleme (LoL Karthus'un "Ölüme Meydan Okuma"sı gibi): ölümcül hasar alan şampiyon hemen ölmez, {@code tick} süre
 * "hortlak" kalır: 1 canla ayakta, hedef alınamaz ve hasar almaz ({@link Dokunulmazlik}), kitle kontrole bağışık
 * ({@link KitleKontrol#bagisikMi}), yürüyemez ve otomatik saldırı yapamaz (şampiyon {@code saldiriyaIzin}'de
 * {@link #aktif} sorar), yeteneklerini kullanabilir. Süre dolunca gerçekten ölür: maçın ölüm akışı (öldüren = son 10 sn'de
 * en son vuran, asist, ölüm özeti, izleyici olma) o anda işler.
 * <p>Ertelemek isteyen şampiyon {@link Erteleyen}'i uygular. Dinleyici ALLOW_DEATH'in varsayılan aşamasından ÖNCE çalışır
 * (maçın ölüm sayımı ertelenen ölümü görmez).
 */
public final class OlumErtele {
	/** Ölümü erteleyen şampiyon. */
	public interface Erteleyen {
		/** @return hortlak süresi (tick); 0 = ertelenmez */
		int olumuErtele(ServerPlayer oyuncu, PlayerState durum, DamageSource kaynak);

		/** Hortlaklık bitti, oyuncu şimdi ölecek. */
		default void ertelemeBitti(ServerPlayer oyuncu, PlayerState durum) {}
	}

	private static final Identifier ASAMA = Sampiyonlar.id("olum_ertele");
	private static final Identifier HIZ = Sampiyonlar.id("olum_ertele_hiz");
	private static final Identifier ZIPLAMA = Sampiyonlar.id("olum_ertele_ziplama");

	private static final class Kayit {
		final ServerPlayer oyuncu;
		final int toplam;
		int kalan;

		Kayit(ServerPlayer oyuncu, int tick) {
			this.oyuncu = oyuncu;
			this.toplam = tick;
			this.kalan = tick;
		}
	}

	private static final Map<UUID, Kayit> HORTLAKLAR = new HashMap<>();
	/** Şu an gerçekten öldürülüyor (dinleyici yeniden ertelemesin). */
	private static boolean olduruluyor;

	private OlumErtele() {}

	public static void init() {
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(ASAMA, Event.DEFAULT_PHASE);
		ServerLivingEntityEvents.ALLOW_DEATH.register(ASAMA, (e, kaynak, miktar) -> {
			if (olduruluyor || !(e instanceof ServerPlayer p)) return true;
			if (HORTLAKLAR.containsKey(p.getUUID())) {
				// Hortlakken (dokunulmaz) gelen ölümcül hasar (ör. /kill): ertelemeye devam
				p.setHealth(1);
				return false;
			}
			PlayerState d = AbilityManager.durum(p);
			if (d == null || !(d.sampiyon instanceof Erteleyen er)) return true;
			// Şampiyon kodu ölüm olayının içinde: hata verirse erteleme olmaz, ölüm (maçın akışı) sürer
			int[] tick = {0};
			HataKalkani.calistir(d.sampiyon.id() + ".olumuErtele", () -> tick[0] = er.olumuErtele(p, d, kaynak));
			if (tick[0] <= 0) return true;
			baslat(p, tick[0]);
			return false;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Kayit k : new ArrayList<>(HORTLAKLAR.values())) {
				// Hata veren hortlaklık biter (oyuncu ölmeden): sunucu ve öteki hortlaklar sürer
				if (!HataKalkani.calistir("ölüm erteleme tick", () -> tick(k))) HataKalkani.calistir("ölüm erteleme bitişi", () -> bitir(k.oyuncu));
			}
		});
		// Hortlakken bağlantıyı kesmek ölümden kaçırmasın: oyuncu kaydedilmeden önce ertelenen ölüm hemen işler
		// (sunucu iş parçacığında: ölüm dünyayı değiştirir; DISCONNECT ağ iş parçacığında gelir)
		OyuncuCikisi.dinle("ölüm erteleme", oyuncu -> {
			if (aktif(oyuncu)) oldur(oyuncu);
		});
	}

	private static void baslat(ServerPlayer p, int tick) {
		p.setHealth(1);
		HORTLAKLAR.put(p.getUUID(), new Kayit(p, tick));
		Dokunulmazlik.ver(p, tick + 1);
		KitleKontrol.arindir(p);
		Kanal.kes(p);
		Hareket.durdur(p);
		var hiz = p.getAttribute(Attributes.MOVEMENT_SPEED);
		if (hiz != null) hiz.addOrUpdateTransientModifier(new AttributeModifier(HIZ, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		var zip = p.getAttribute(Attributes.JUMP_STRENGTH);
		if (zip != null) zip.addOrUpdateTransientModifier(new AttributeModifier(ZIPLAMA, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	private static void tick(Kayit k) {
		ServerPlayer p = k.oyuncu;
		if (p.isRemoved() || !p.isAlive() || p.isSpectator()) {
			bitir(p);
			return;
		}
		if (p.getHealth() < 1) p.setHealth(1);
		if (--k.kalan > 0) return;
		oldur(p);
	}

	/** Hortlaklığı bitirir ve oyuncuyu gerçekten öldürür (maçın ölüm akışı işler). */
	private static void oldur(ServerPlayer p) {
		PlayerState d = AbilityManager.durum(p);
		bitir(p);
		if (d != null && d.sampiyon instanceof Erteleyen er) HataKalkani.calistir(d.sampiyon.id() + ".ertelemeBitti", () -> er.ertelemeBitti(p, d));
		olduruluyor = true;
		try {
			p.damageCooldownTime = 0;
			p.hurtServer(p.level(), p.damageSources().genericKill(), Float.MAX_VALUE);
		} finally {
			olduruluyor = false;
		}
	}

	/** Hortlaklık kayıtlarını ve hareket kilidini kaldırır (ölmeden). */
	private static void bitir(ServerPlayer p) {
		HORTLAKLAR.remove(p.getUUID());
		Dokunulmazlik.kaldir(p);
		var hiz = p.getAttribute(Attributes.MOVEMENT_SPEED);
		if (hiz != null) hiz.removeModifier(HIZ);
		var zip = p.getAttribute(Attributes.JUMP_STRENGTH);
		if (zip != null) zip.removeModifier(ZIPLAMA);
	}

	/** Oyuncu şu an ertelenmiş ölümde (hortlak) mı? */
	public static boolean aktif(net.minecraft.world.entity.LivingEntity e) {
		return e instanceof ServerPlayer && HORTLAKLAR.containsKey(e.getUUID());
	}

	/** Hortlaklığın başından beri geçen tick (değilse -1). */
	public static int gecen(ServerPlayer p) {
		Kayit k = HORTLAKLAR.get(p.getUUID());
		return k == null ? -1 : k.toplam - k.kalan;
	}

	/** Kalan tick (değilse 0). */
	public static int kalan(ServerPlayer p) {
		Kayit k = HORTLAKLAR.get(p.getUUID());
		return k == null ? 0 : k.kalan;
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}) ve şampiyon bırakılınca: hortlaklık ölmeden biter. */
	public static void hepsiniTemizle() {
		for (Kayit k : new ArrayList<>(HORTLAKLAR.values())) bitir(k.oyuncu);
		HORTLAKLAR.clear();
	}

	public static void kaldir(ServerPlayer p) {
		if (HORTLAKLAR.containsKey(p.getUUID())) bitir(p);
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("OlumErtele", OlumErtele::hepsiniTemizle); } // sıfırlama defteri
}

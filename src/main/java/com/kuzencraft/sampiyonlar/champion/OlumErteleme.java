package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Ölümü erteleyen pasifler (LoL Ölümsüz Komutan "Ölümde Şan": ölünce bir süre daha yaşar). {@link AbilityManager#init} içinde, maçın
 * ölüm işleyişinden ({@code Mac.olumIzni}: skor, öldürme duyurusu, izleyici) <b>önce</b> kaydolur: bir erteleyici true
 * dönerse birim ölmez ve maç ölümü hiç görmez. Erteleme bitince erteleyen {@link #gercektenOldur} çağırır; bu ölüm
 * erteleyicilere sorulmadan maça (ve öldüren olarak asıl kaynağa) gider.
 * <p>Yeni pasif: {@code OlumErteleme.ERTELEYICILER.add((e, kaynak) -> ...)}.
 */
public final class OlumErteleme {
	private OlumErteleme() {}

	public interface Erteleyici {
		/** @return ölümü erteledi mi (birimin canını kendisi ayarlar) */
		boolean ertele(LivingEntity e, DamageSource kaynak);
	}

	public static final List<Erteleyici> ERTELEYICILER = new ArrayList<>();
	/** Şu an gerçekten öldürülen (erteleyicilere sorulmayacak) birimler. */
	private static final Set<UUID> IZINLI = ConcurrentHashMap.newKeySet();

	public static void init() {
		ServerLivingEntityEvents.ALLOW_DEATH.register((e, kaynak, miktar) -> {
			if (IZINLI.contains(e.getUUID())) return true;
			for (Erteleyici r : new ArrayList<>(ERTELEYICILER)) {
				// Şampiyon kodu ölüm olayının içinde: hata veren erteleyici "ertelemedi" sayılır, ölüm sürer
				boolean[] erteledi = {false};
				HataKalkani.calistir("ölüm erteleyici", () -> erteledi[0] = r.ertele(e, kaynak));
				if (erteledi[0]) return false;
			}
			return true;
		});
	}

	/** Ertelenmiş birimi asıl öldüren kaynakla öldürür (erteleyicilere sorulmaz). */
	public static void gercektenOldur(LivingEntity e, DamageSource kaynak) {
		if (!e.isAlive() || !(e.level() instanceof ServerLevel level)) return;
		IZINLI.add(e.getUUID());
		try {
			Dokunulmazlik.kaldir(e);
			e.damageCooldownTime = 0;
			e.setHealth(Math.min(e.getHealth(), 0.01F));
			e.hurtServer(level, kaynak, Float.MAX_VALUE);
			if (e.isAlive() && e.getHealth() <= 0.01F) e.kill(level); // hasarı engelleyen bir şey olduysa
		} finally {
			IZINLI.remove(e.getUUID());
		}
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.sunucuDurunca("OlumErteleme", IZINLI::clear); } // sıfırlama defteri
}

package com.kuzencraft.sampiyonlar.champion;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Asgari can eşiği (LoL "minimum health threshold"; ör. Ölmez Savaşçı'nın Ölümsüz Öfke'si): süre boyunca birimin canı
 * eşiğin altına inmez, öldüren hasar da onu öldürmez. Ölüm kontrolü Fabric {@code ALLOW_DEATH}'in en erken aşamasında
 * (maçın ölüm işleyişinden önce) yapılır; ölümcül olmayan hasarlarla eşiğin altına inen can her tick'te eşiğe çekilir.
 * Gerçek hasar (/kill, boşluk) ve yaratıcı/izleyici ölümleri etkilenmez ({@code BYPASSES_INVULNERABILITY}).
 * <p>Ortak parça: {@link #init} şampiyon sınıfının kurucusundan bir kez çağrılır (sunucu başlamadan).
 */
public final class OlumEsigi {
	private record Esik(double lolCan, long bitis) {}

	private static final Map<UUID, Esik> ESIKLER = new ConcurrentHashMap<>();
	private static final Identifier ERKEN = com.kuzencraft.sampiyonlar.Sampiyonlar.id("olum_esigi");
	private static boolean kuruldu;

	private OlumEsigi() {}

	public static synchronized void init() {
		if (kuruldu) return;
		kuruldu = true;
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(ERKEN, Event.DEFAULT_PHASE);
		ServerLivingEntityEvents.ALLOW_DEATH.register(ERKEN, (e, kaynak, miktar) -> {
			if (kaynak.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
			float esik = esik(e);
			if (esik <= 0) return true;
			e.setHealth(esik);
			return false;
		});
		ServerTickEvents.END_SERVER_TICK.register(OlumEsigi::tick);
	}

	/** {@code tick} süre canı {@code lolCan}'ın (LoL canı; birimin ölçeğine çevrilir) altına inmez. */
	public static void ver(LivingEntity e, double lolCan, int tick) {
		if (!e.isAlive() || tick <= 0) return;
		ESIKLER.put(e.getUUID(), new Esik(lolCan, e.level().getGameTime() + tick));
	}

	/** Etkin eşik (Minecraft canı); yoksa 0. */
	public static float esik(LivingEntity e) {
		Esik s = ESIKLER.get(e.getUUID());
		if (s == null) return 0;
		if (e.level().getGameTime() >= s.bitis()) {
			ESIKLER.remove(e.getUUID());
			return 0;
		}
		return Math.min(e.getMaxHealth(), Math.max(0.5F, com.kuzencraft.sampiyonlar.stat.Hasar.olcekle(e, s.lolCan())));
	}

	public static boolean aktif(LivingEntity e) {
		return esik(e) > 0;
	}

	public static void kaldir(LivingEntity e) {
		ESIKLER.remove(e.getUUID());
	}

	/** Eşiği olan birimler (süresi dolmuş olabilir; {@link #aktif} ile bak). */
	public static java.util.Set<UUID> kimler() {
		return ESIKLER.keySet();
	}

	private static void tick(MinecraftServer server) {
		if (ESIKLER.isEmpty()) return;
		for (ServerLevel level : server.getAllLevels()) {
			for (UUID u : ESIKLER.keySet()) {
				Entity x = level.getEntity(u);
				if (!(x instanceof LivingEntity e)) continue;
				float esik = esik(e);
				if (esik > 0 && e.isAlive() && e.getHealth() < esik) e.setHealth(esik);
			}
		}
	}

	/** Maç başı/sonu temizliği. */
	public static void hepsiniTemizle() {
		ESIKLER.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("OlumEsigi", OlumEsigi::hepsiniTemizle); } // sıfırlama defteri
}

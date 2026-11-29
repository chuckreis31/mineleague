package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.network.OlumsuzPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * LoL "ölümsüz" (invulnerable) durumu (Ak Melek'in İlahi Yargı'sı gibi): birim hiçbir hasar almaz ama {@link Dokunulmazlik}'in
 * aksine <b>hedef alınabilir</b> kalır (dostlar iyileştirebilir, düşmanlar vurabilir ama hasar işlemez; kitle kontrol işler).
 * Hasar kancaları: {@code Hasar.ver}, {@code Hasar.birimden} ve vanilla hasar ({@code LivingEntityHasarMixin}).
 * <p>
 * Görünüm: ölümsüz ve ölüm eşikli ({@link OlumEsigi}: Ölmez Savaşçı'nın ultisi) birimlerin kimlikleri onları görebilen
 * herkese gider ({@link OlumsuzPayload}; alıcı başına sis süzgeci, {@link #gorunenler(MinecraftServer, ServerPlayer)}); istemci can çubuklarını rakip de olsa altın renkte çizer (LoL'deki gibi). Yeni bir
 * ölümsüzlük etkisi bu iki sınıftan birini kullanırsa görünümü kendiliğinden gelir.
 */
public final class Olumsuzluk {
	private static final Map<UUID, Long> BITIS = new ConcurrentHashMap<>();
	/**
	 * Oyuncu → ona son giden dolu liste (boş liste alan / hiç almayan oyuncu burada yok: istemcinin başlangıç durumu boştur).
	 * Maç başı/sonunda silinmez: istemcide kalan dolu liste bir sonraki tick'te boşuyla düzeltilsin.
	 */
	private static final Map<ServerPlayer, List<Integer>> SON = new java.util.WeakHashMap<>();

	private Olumsuzluk() {}

	/** @param tick süre (oyun tiki) */
	public static void ver(LivingEntity e, int tick) {
		long bitis = e.level().getGameTime() + tick;
		BITIS.merge(e.getUUID(), bitis, Math::max);
	}

	public static void kaldir(LivingEntity e) {
		BITIS.remove(e.getUUID());
	}

	public static boolean aktif(LivingEntity e) {
		Long b = BITIS.get(e.getUUID());
		if (b == null) return false;
		if (e.level().getGameTime() >= b) {
			BITIS.remove(e.getUUID());
			return false;
		}
		return true;
	}

	/** Kalan süre (tick; yoksa 0). */
	public static int kalan(LivingEntity e) {
		Long b = BITIS.get(e.getUUID());
		return b == null ? 0 : (int) Math.max(0, b - e.level().getGameTime());
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Olumsuzluk::gorunumTick);
	}

	/** Bu tick'te hasar verilemeyen birimler. */
	private static List<LivingEntity> birimler(MinecraftServer server) {
		List<LivingEntity> l = new ArrayList<>();
		if (BITIS.isEmpty() && OlumEsigi.kimler().isEmpty()) return l;
		Set<UUID> hepsi = new HashSet<>(BITIS.keySet());
		hepsi.addAll(OlumEsigi.kimler());
		for (ServerLevel level : server.getAllLevels()) {
			for (UUID u : hepsi) {
				Entity x = level.getEntity(u);
				if (x instanceof LivingEntity e && e.isAlive() && (aktif(e) || OlumEsigi.aktif(e))) l.add(e);
			}
		}
		return l;
	}

	/** Bu tick'te hasar verilemeyen birimlerin kimlikleri (sıralı; süzülmemiş). */
	public static List<Integer> gorunenler(MinecraftServer server) {
		List<Integer> ids = new ArrayList<>();
		for (LivingEntity e : birimler(server)) ids.add(e.getId());
		ids.sort(null);
		return ids;
	}

	/**
	 * Bu oyuncuya gidecek kimlikler (sıralı): yalnız istemcisine gönderilen birimler. Maçta sis kuralı uygulanır
	 * ({@code Sis.izleyenAlir}: {@code SisPayload} ve varlık takibiyle aynı kural); sisteki rakibin ölümsüz olduğu bilgisi
	 * (kimliği) rakip istemciye gitmez (Ar-Ge 9 M6).
	 */
	public static List<Integer> gorunenler(MinecraftServer server, ServerPlayer izleyen) {
		return suz(birimler(server), izleyen);
	}

	private static List<Integer> suz(List<LivingEntity> birimler, ServerPlayer izleyen) {
		if (birimler.isEmpty()) return List.of();
		List<Integer> ids = new ArrayList<>();
		for (LivingEntity e : birimler) {
			if (e.level() == izleyen.level() && com.kuzencraft.sampiyonlar.mac.Sis.izleyenAlir(izleyen, e)) ids.add(e.getId());
		}
		ids.sort(null);
		return ids;
	}

	private static void gorunumTick(MinecraftServer server) {
		List<LivingEntity> birimler = birimler(server);
		if (birimler.isEmpty() && SON.isEmpty()) return; // kimse ölümsüz değil, kimsede dolu liste yok
		boolean tazele = server.getTickCount() % 20 == 0;
		for (ServerPlayer o : server.getPlayerList().getPlayers()) {
			if (!ServerPlayNetworking.canSend(o, OlumsuzPayload.TYPE)) continue;
			List<Integer> ids = suz(birimler, o);
			// Değişince hemen; doluyken saniyede bir (sonradan bağlanan / yüklenen istemci için)
			if (ids.equals(SON.getOrDefault(o, List.of())) && (ids.isEmpty() || !tazele)) continue;
			ServerPlayNetworking.send(o, new OlumsuzPayload(ids));
			if (ids.isEmpty()) SON.remove(o);
			else SON.put(o, ids);
		}
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}). */
	public static void hepsiniTemizle() {
		BITIS.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Olumsuzluk", Olumsuzluk::hepsiniTemizle); } // sıfırlama defteri
}

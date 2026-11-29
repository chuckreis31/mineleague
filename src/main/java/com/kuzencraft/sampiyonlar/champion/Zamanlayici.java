package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Gecikmeli işler (D5): şampiyon sınıflarının kendi {@code record Is(...)} kuyruklarının yerine.
 * <ul>
 *   <li>{@link #sonra(ServerPlayer, int, Runnable)}: oyuncuya bağlı iş. Şampiyon tick'inin ardından, aynı bağlamda
 *       ({@code AbilityManager}: rün bağlamı, destek vericisi) çalışır; oyuncu ölünce (maçta izleyici olunca da),
 *       şampiyonu bırakınca ({@link #temizle}) ve maç başı/sonunda silinir — ölü oyuncunun bekleyen işi dirilince
 *       patlamaz (H10).</li>
 *   <li>{@link #sonra(ServerLevel, int, Runnable)}: kimseye bağlı olmayan iş (eşya pasifleri); sunucu tick'inin
 *       sonunda çalışır, maç başı/sonunda silinir.</li>
 * </ul>
 * Süre oyun zamanıyla ({@code getGameTime}) ölçülür; {@code tick} ≤ 0 bir sonraki çalıştırmada olur.
 */
public final class Zamanlayici {
	private Zamanlayici() {}

	private record Is(long zaman, Runnable r) {}

	private record DunyaIsi(ServerLevel level, long zaman, Runnable r) {}

	private static final Map<UUID, List<Is>> OYUNCU = new HashMap<>();
	private static final List<DunyaIsi> DUNYA = new ArrayList<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> dunyaTick());
	}

	/** {@code tick} sonra (oyuncunun şampiyon tick'inde) çalışır; oyuncu ölürse ya da şampiyonu bırakırsa çalışmaz. */
	public static void sonra(ServerPlayer oyuncu, int tick, Runnable is) {
		sonra(oyuncu, (long) tick, is);
	}

	public static void sonra(ServerPlayer oyuncu, long tick, Runnable is) {
		OYUNCU.computeIfAbsent(oyuncu.getUUID(), k -> new ArrayList<>()).add(new Is(oyuncu.level().getGameTime() + tick, is));
	}

	/** {@code tick} sonra sunucu tick'inin sonunda çalışır (oyuncuya bağlı değil). */
	public static void sonra(ServerLevel level, long tick, Runnable is) {
		DUNYA.add(new DunyaIsi(level, level.getGameTime() + tick, is));
	}

	/** Oyuncunun bekleyen işi var mı? (testler) */
	public static int bekleyen(ServerPlayer oyuncu) {
		List<Is> l = OYUNCU.get(oyuncu.getUUID());
		return l == null ? 0 : l.size();
	}

	/** AbilityManager: şampiyon tick'inden sonra, süresi gelen işler. */
	public static void calistir(ServerPlayer oyuncu) {
		List<Is> l = OYUNCU.get(oyuncu.getUUID());
		if (l == null || l.isEmpty()) return;
		long simdi = oyuncu.level().getGameTime();
		List<Is> hazir = new ArrayList<>();
		l.removeIf(i -> {
			if (i.zaman() > simdi) return false;
			hazir.add(i);
			return true;
		});
		for (Is i : hazir) i.r().run(); // iş yeni iş ekleyebilir (aynı listeye; sonraki tick'te bakılır)
	}

	/** Oyuncunun bütün bekleyen işleri silinir (ölüm, şampiyonu bırakma). */
	public static void temizle(ServerPlayer oyuncu) {
		OYUNCU.remove(oyuncu.getUUID());
	}

	private static void dunyaTick() {
		if (DUNYA.isEmpty()) return;
		List<DunyaIsi> hazir = new ArrayList<>();
		DUNYA.removeIf(i -> {
			if (i.level().getGameTime() < i.zaman()) return false;
			hazir.add(i);
			return true;
		});
		// Korumasız END_SERVER_TICK: bir işin hatası ötekileri ve sunucuyu durdurmasın (oyuncu işleri şampiyon tick'inin kalkanında)
		for (DunyaIsi i : hazir) HataKalkani.calistir("gecikmeli iş (dünya)", i.r());
	}

	public static void hepsiniTemizle() {
		OYUNCU.clear();
		DUNYA.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Zamanlayici", Zamanlayici::hepsiniTemizle); }
}

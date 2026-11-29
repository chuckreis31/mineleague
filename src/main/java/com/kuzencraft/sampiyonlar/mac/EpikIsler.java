package com.kuzencraft.sampiyonlar.mac;

import java.util.ArrayList;
import java.util.List;

/**
 * Epik canavar yeteneklerinin gecikmeli işleri (asit havuzunun inişi, dokunacın patlaması, şimşek sırası...). Oyun saatine
 * göre çalışır; maç sıfırlanınca hepsi silinir. Epikler.tick her tick çağırır.
 */
public final class EpikIsler {
	private record Is(int zaman, Runnable r) {}

	private static final List<Is> ISLER = new ArrayList<>();

	private EpikIsler() {}

	/** {@code tick} oyun tick'i sonra çalıştır (0 = bu tick'in sonunda). */
	public static void sonra(int tick, Runnable r) {
		ISLER.add(new Is(Mac.oyunSuresi() + Math.max(0, tick), r));
	}

	static void tick(int simdi) {
		if (ISLER.isEmpty()) return;
		List<Is> hazir = new ArrayList<>();
		ISLER.removeIf(i -> {
			if (i.zaman() > simdi) return false;
			hazir.add(i);
			return true;
		});
		for (Is i : hazir) i.r().run();
	}

	static void sifirla() {
		ISLER.clear();
	}

	public static int bekleyen() {
		return ISLER.size();
	}
}

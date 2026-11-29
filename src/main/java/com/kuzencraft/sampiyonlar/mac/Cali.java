package com.kuzencraft.sampiyonlar.mac;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Çalılar (LoL brush). Vadi haritasındaki çalılar <b>uzun çimen</b> ve <b>iri eğrelti</b> kümeleridir (harita tarandı:
 * 39 LoL çalısının yerinde ~1900 uzun çimen bloğu, kenarlarında iri eğrelti; kısa çim ve yeşil halı harita dışındaki süs).
 * Bitişik çalı blokları tek bir çalı sayılır: aynı çalıdaki birimler birbirini görür, dışarıdakiler içeriyi göremez.
 * <p>Her çalıya bir kimlik verilir (ilk sorulduğunda taşma doldurmayla bulunur, önbelleğe alınır).
 */
public final class Cali {
	private Cali() {}

	/** Çalı bloğunun konumu → çalı kimliği (o çalıdaki en küçük konum). */
	private static final Map<Long, Long> KIMLIK = new HashMap<>();
	/** Bir çalının en fazla blok sayısı (harita dışı büyük çimenlikte sonsuz aramayı önler). */
	private static final int EN_FAZLA = 4000;

	public static boolean caliBlok(BlockState s) {
		return s.is(Blocks.TALL_GRASS) || s.is(Blocks.LARGE_FERN);
	}

	/** Ayağı ya da gövdesi çalı bloğunda mı? (Önbelleksiz; istemci çizimi için — çalı kimliği hesaplamaz.) */
	public static boolean caliBlokta(Entity e) {
		BlockPos a = e.blockPosition();
		return caliBlok(e.level().getBlockState(a)) || caliBlok(e.level().getBlockState(a.above()));
	}

	/** Varlık bir çalının içinde mi? (ayağı ya da gövdesi çalı bloğunda) */
	public static boolean icinde(Entity e) {
		return kimlik(e) != 0;
	}

	/** Varlığın içinde durduğu çalının kimliği; çalıda değilse 0. */
	public static long kimlik(Entity e) {
		Level l = e.level();
		BlockPos a = e.blockPosition();
		if (!l.isClientSide() && !l.isLoaded(a)) return 0; // yüklenmemiş chunk'ı eşzamanlı yükleme (Sis.yuklu)
		if (caliBlok(l.getBlockState(a))) return kimlik(l, a);
		if (caliBlok(l.getBlockState(a.above()))) return kimlik(l, a.above());
		return 0;
	}

	/** Haritadaki bloklar değişebilir (testler, düzenleme): maç sonunda önbelleği boşalt. */
	public static void temizle() {
		KIMLIK.clear();
	}

	/** Çalı bloğunun ait olduğu çalının kimliği (blok çalı bloğu olmalı). */
	public static long kimlik(Level l, BlockPos bas) {
		Long k = KIMLIK.get(bas.asLong());
		if (k != null) return k;
		// Taşma doldurma: yatay 8 komşu ve bir blok aşağı/yukarı (eğimli zemindeki çalılar)
		ArrayDeque<BlockPos> kuyruk = new ArrayDeque<>();
		java.util.List<Long> bulunan = new java.util.ArrayList<>();
		java.util.Set<Long> gorulen = new java.util.HashSet<>();
		kuyruk.add(bas);
		gorulen.add(bas.asLong());
		long enKucuk = Long.MAX_VALUE;
		while (!kuyruk.isEmpty() && bulunan.size() < EN_FAZLA) {
			BlockPos p = kuyruk.poll();
			bulunan.add(p.asLong());
			enKucuk = Math.min(enKucuk, p.asLong());
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					for (int dz = -1; dz <= 1; dz++) {
						if (dx == 0 && dy == 0 && dz == 0) continue;
						BlockPos q = p.offset(dx, dy, dz);
						if (!gorulen.add(q.asLong())) continue;
						if (l.isLoaded(q) && caliBlok(l.getBlockState(q))) kuyruk.add(q);
					}
				}
			}
		}
		// Kimlik 0 "çalıda değil" demek; 0 konumu (0,0,0) olsa bile karışmasın
		long id = enKucuk == 0 ? 1 : enKucuk;
		for (long b : bulunan) KIMLIK.put(b, id);
		return id;
	}
}

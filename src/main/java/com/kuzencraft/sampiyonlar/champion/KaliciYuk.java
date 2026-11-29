package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Maç boyu kalıcı yükler (LoL "kalıcı yığın": Kum Bilgesi'nin Emici Darbe'si, Doymaz Canavar'ın Ziyafet'i). Oyuncuya
 * yazılır (dünya kaydına girer, ölünce ve oyundan düşüp gelince korunur), maç başında ve sonunda {@link MacTemizligi}
 * hepsini siler: kum havuzunda biriken yük maça taşınmaz.
 * <p>Anahtarlar şampiyon kimliğiyle başlar ({@code "kum_bilgesi.q"}); bir şampiyon kendi yüklerini {@link #sil} ile
 * (bırakılınca) temizleyebilir.
 */
public final class KaliciYuk {
	private KaliciYuk() {}

	public static final AttachmentType<Map<String, Double>> YUKLER = AttachmentRegistry.<Map<String, Double>>builder()
			.persistent(Codec.unboundedMap(Codec.STRING, Codec.DOUBLE))
			.copyOnDeath()
			.buildAndRegister(Sampiyonlar.id("kalici_yuk"));

	public static double al(ServerPlayer p, String anahtar) {
		Map<String, Double> m = p.getAttached(YUKLER);
		Double d = m == null ? null : m.get(anahtar);
		return d == null ? 0 : d;
	}

	public static void ayarla(ServerPlayer p, String anahtar, double deger) {
		Map<String, Double> m = p.getAttached(YUKLER);
		Map<String, Double> yeni = m == null ? new HashMap<>() : new HashMap<>(m); // codec'ten gelen harita değişmez olabilir
		if (deger == 0) yeni.remove(anahtar);
		else yeni.put(anahtar, deger);
		if (yeni.isEmpty()) p.removeAttached(YUKLER);
		else p.setAttached(YUKLER, yeni);
	}

	/** @return yeni değer */
	public static double ekle(ServerPlayer p, String anahtar, double miktar) {
		double d = al(p, anahtar) + miktar;
		ayarla(p, anahtar, d);
		return d;
	}

	/** {@code onEk} ile başlayan bütün yükleri siler (ör. "doymaz_canavar."). */
	public static void sil(ServerPlayer p, String onEk) {
		Map<String, Double> m = p.getAttached(YUKLER);
		if (m == null) return;
		Map<String, Double> yeni = new HashMap<>(m);
		yeni.keySet().removeIf(k -> k.startsWith(onEk));
		if (yeni.isEmpty()) p.removeAttached(YUKLER);
		else p.setAttached(YUKLER, yeni);
	}

	/** Maç başı/sonu: oyuncuların bütün kalıcı yükleri sıfırlanır ({@link MacTemizligi}). */
	public static void hepsiniTemizle(List<ServerPlayer> oyuncular) {
		for (ServerPlayer p : oyuncular) p.removeAttached(YUKLER);
	}

	/**
	 * LoL "büyük" birim (kalıcı yük kazançlarında fazla verir): şampiyon, kuşatma/süper minyon, büyük orman canavarı,
	 * epik canavar, nehir yengeci. (Kara Büyücü'nün aynı ayrımıyla eş.)
	 */
	public static boolean buyukBirim(LivingEntity e) {
		if (Katilim.sampiyonMu(e)) return true;
		if (e instanceof com.kuzencraft.sampiyonlar.mac.Minyon m) {
			return m.tur() == com.kuzencraft.sampiyonlar.mac.Minyon.Tur.KUSATMA || m.tur() == com.kuzencraft.sampiyonlar.mac.Minyon.Tur.SUPER;
		}
		if (e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar || e instanceof com.kuzencraft.sampiyonlar.mac.NehirYengeci) return true;
		if (e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari c) {
			return switch (c.tur()) {
				case "kurt", "yirtici", "kaya", "kucuk_kaya" -> false;
				default -> true;
			};
		}
		return false;
	}

	/** Epik canavar mı (ejderha, Baron...)? Doymaz Canavar'ın yük sınırı epiklere işlemez. */
	public static boolean epik(LivingEntity e) {
		return e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar;
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("KaliciYuk", b -> hepsiniTemizle(b.oyuncular()), b -> hepsiniTemizle(b.oyuncular()), null); } // sıfırlama defteri: oyuncu verisi (statik değil): sunucu duruşunda yok
}

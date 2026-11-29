package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/**
 * Büyü kalkanı (LoL Morgana'nın Kara Kalkan'ı gibi): süre boyunca
 * <ul>
 *   <li>yalnız <b>büyü hasarını</b> emer ({@link Hasar#ver} → {@link #emer}); fiziksel ve gerçek hasar geçer,</li>
 *   <li>kalkan sürdükçe sahibini <b>kitle kontrolden</b> korur ({@link KitleKontrol#bagisikMi} → {@link #kkEngeller}):
 *       sersemletme, kökleme, yavaşlatma, susturma, havaya kaldırma, büyüleme, korku, dönüşüm, bastırma ve zorla yer
 *       değiştirme (çekme, itme, savurma: {@link Hareket#surukle}, {@link Hareket#cek}, {@link Hareket#it}).</li>
 * </ul>
 * Kalkan büyü hasarıyla kırılınca (miktar biter) kitle kontrol bağışıklığı da biter. Miktar hedefin ölçeğinde tutulur
 * ({@link Hasar#olcekle}); fiziksel kalkanlardan ({@link Destek#kalkan}) ayrıdır, sarı kalp göstermez.
 */
public final class BuyuKalkani {
	private static final class Kayit {
		double miktar;
		int kalan;
		final double ilk;

		Kayit(double miktar, int kalan) {
			this.miktar = miktar;
			this.kalan = kalan;
			this.ilk = miktar;
		}
	}

	private static final Map<LivingEntity, Kayit> KALKANLAR = new HashMap<>();

	private BuyuKalkani() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Iterator<Map.Entry<LivingEntity, Kayit>> it = KALKANLAR.entrySet().iterator(); it.hasNext();) {
				var en = it.next();
				if (!en.getKey().isAlive() || --en.getValue().kalan <= 0) it.remove();
			}
		});
	}

	/**
	 * Büyü kalkanı verir (öncekinin yerine geçer; güçlü olan kalır değil, yenisi yazılır — LoL'de yeniden atılan kalkan da
	 * yenilenir). @param lolMiktar LoL ölçeğinde emilim (hedefin ölçeğine çevrilir) @param tick süre
	 */
	public static void ver(LivingEntity e, double lolMiktar, int tick) {
		if (!e.isAlive() || tick <= 0) return;
		var st = Hasar.statlar(e);
		if (st != null) lolMiktar *= 1 + st.bonus("iyilesmeGucu"); // kalkan gücü (Kimya ejderhası, eşyalar)
		KALKANLAR.put(e, new Kayit(Hasar.olcekle(e, lolMiktar), tick));
	}

	public static boolean aktif(LivingEntity e) {
		Kayit k = KALKANLAR.get(e);
		return k != null && k.kalan > 0 && k.miktar > 0;
	}

	/** Kalan emilim (hedefin ölçeğinde; yoksa 0). */
	public static double kalan(LivingEntity e) {
		Kayit k = KALKANLAR.get(e);
		return k == null ? 0 : k.miktar;
	}

	/** Kalan süre (tick). */
	public static int kalanSure(LivingEntity e) {
		Kayit k = KALKANLAR.get(e);
		return k == null ? 0 : k.kalan;
	}

	public static void kaldir(LivingEntity e) {
		KALKANLAR.remove(e);
	}

	/** Kitle kontrol bu hedefe işlemez mi? (Kalkan sürüyor ve kırılmadı.) */
	public static boolean kkEngeller(LivingEntity e) {
		if (!aktif(e)) return false;
		if (e.level() instanceof ServerLevel level) {
			level.sendParticles(new DustParticleOptions(0x9A50FF, 1.0F), e.getX(), e.getY(0.6), e.getZ(), 5, 0.35, 0.45, 0.35, 0);
		}
		return true;
	}

	/**
	 * Gelen büyü hasarını emer. @param son hedefe gidecek miktar (hedefin ölçeğinde) @return emilmeden kalan
	 */
	public static double emer(LivingEntity hedef, double son) {
		Kayit k = KALKANLAR.get(hedef);
		if (k == null || son <= 0 || k.miktar <= 0) return son;
		double emilen = Math.min(k.miktar, son);
		k.miktar -= emilen;
		if (k.miktar <= 1.0E-6) KALKANLAR.remove(hedef);
		if (hedef.level() instanceof ServerLevel level) {
			level.sendParticles(new DustParticleOptions(0x6A20C8, 0.9F), hedef.getX(), hedef.getY(0.6), hedef.getZ(), 8, 0.4, 0.5, 0.4, 0);
		}
		return son - emilen;
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}) ve sunucu kapanışı: bütün büyü kalkanları kalkar. */
	public static void hepsiniTemizle() {
		KALKANLAR.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("BuyuKalkani", BuyuKalkani::hepsiniTemizle); } // sıfırlama defteri
}

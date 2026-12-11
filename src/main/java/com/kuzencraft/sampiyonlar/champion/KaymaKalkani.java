package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;

/**
 * Kayma kalkanı (LoL Malzahar'ın Void Shift'i gibi; Parti 22): hazırken sahibi
 * <ul>
 *   <li>minyon olmayan kaynaklardan (şampiyon, kule, canavar, çağrılan birim) gelen hasarı {@code oran} kadar az alır
 *       ({@link Hasar#ver} ve birim vuruşları buraya sorar); gerçek hasar azalmaz ama kalkanı yine harcar,</li>
 *   <li>kitle kontrol ve zorla yer değiştirmeyi bir kez engeller ({@link KitleKontrol#kkEngellendi}).</li>
 * </ul>
 * İlk tetiklenişten sonra {@code sonme} tick daha sürer (LoL "lingers 0.25 s"), sonra kalkar. Bekleme ve yeniden verme
 * şampiyonun işidir ({@link #harcandiMi} / {@link #ver}). Minyon vuruşları kalkanı harcamaz.
 */
public final class KaymaKalkani {
	private static final class Kayit {
		final double oran;
		final int sonme;
		long bitis = Long.MAX_VALUE;
		boolean harcandi;

		Kayit(double oran, int sonme) {
			this.oran = oran;
			this.sonme = sonme;
		}
	}

	private static final Map<UUID, Kayit> KALKANLAR = new ConcurrentHashMap<>();

	private KaymaKalkani() {}

	/** Kalkanı verir (öncekinin yerine). @param oran hasar azaltma (0..1) @param sonme ilk tetiklemeden sonra süren tick */
	public static void ver(LivingEntity e, double oran, int sonme) {
		KALKANLAR.put(e.getUUID(), new Kayit(Math.max(0, Math.min(1, oran)), Math.max(0, sonme)));
	}

	public static void kaldir(LivingEntity e) {
		KALKANLAR.remove(e.getUUID());
	}

	/** Kalkan şu an hasarı azaltıyor / KK engelliyor mu? */
	public static boolean aktif(LivingEntity e) {
		Kayit k = KALKANLAR.get(e.getUUID());
		if (k == null) return false;
		if (e.level().getGameTime() >= k.bitis) {
			KALKANLAR.remove(e.getUUID());
			return false;
		}
		return true;
	}

	/** Kalkan tetiklendi mi (sönüyor ya da söndü)? Söndüyse kaydı yok: false. Şampiyon bekleme başlatmak için okur. */
	public static boolean harcandiMi(LivingEntity e) {
		Kayit k = KALKANLAR.get(e.getUUID());
		return k != null && k.harcandi;
	}

	private static void harca(LivingEntity e, Kayit k) {
		if (k.harcandi) return;
		k.harcandi = true;
		k.bitis = e.level().getGameTime() + k.sonme;
	}

	/** Gelen hasar: minyon değilse kalkanı harcar, gerçek hasar dışını azaltır. */
	public static double uygula(LivingEntity kaynak, LivingEntity hedef, double miktar, Hasar.Tur tur) {
		if (miktar <= 0 || kaynak instanceof com.kuzencraft.sampiyonlar.mac.Minyon || !aktif(hedef)) return miktar;
		Kayit k = KALKANLAR.get(hedef.getUUID());
		if (k == null) return miktar;
		harca(hedef, k);
		return tur == Hasar.Tur.GERCEK ? miktar : miktar * (1 - k.oran);
	}

	/** Kitle kontrol: kalkan aktifse engeller (ve harcar). */
	public static boolean kkEngeller(LivingEntity e) {
		if (!aktif(e)) return false;
		Kayit k = KALKANLAR.get(e.getUUID());
		if (k == null) return false;
		harca(e, k);
		return true;
	}

	public static void hepsiniTemizle() {
		KALKANLAR.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("KaymaKalkani", KaymaKalkani::hepsiniTemizle); } // sıfırlama defteri
}

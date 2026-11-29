package com.kuzencraft.sampiyonlar.champion;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Yönlü kalkan (Koca Yürek'in Kırılmaz'ı gibi): bir birimin önüne tutulan kalkan.
 * <ul>
 *   <li>Önden (kalkanın baktığı yarım düzlemden) gelen hasar {@code azaltma} oranında azalır; isteğe bağlı olarak ilk örnek
 *       tamamen yok olur. {@link com.kuzencraft.sampiyonlar.stat.Hasar#ver} ve {@code birimden} uygular; kuleler etkilenmez.</li>
 *   <li>Önden gelen düşman mermileri (büyü mermileri, uçan normal vuruşlar) kalkana çarpıp durur ({@link Mermi#ENGELLER}).</li>
 * </ul>
 * Kalkan birimle birlikte yürür; yönü verildiği andaki gibi kalır.
 */
public final class YonluKalkan {
	private YonluKalkan() {}

	private static final class Kayit {
		final LivingEntity sahip;
		final Vec3 yon;
		final double azaltma;
		final double mesafe;
		final long bitis;
		boolean ilkSonuyor;

		Kayit(LivingEntity sahip, Vec3 yon, double azaltma, double mesafe, long bitis, boolean ilkSonuyor) {
			this.sahip = sahip;
			this.yon = yon;
			this.azaltma = azaltma;
			this.mesafe = mesafe;
			this.bitis = bitis;
			this.ilkSonuyor = ilkSonuyor;
		}
	}

	private static final Map<UUID, Kayit> AKTIF = new HashMap<>();

	public static void init() {
		Mermi.ENGELLER.add(YonluKalkan::engeller);
	}

	/**
	 * @param yon        kalkanın baktığı yatay yön
	 * @param azaltma    önden gelen hasar azaltması (0,4 = %40)
	 * @param mesafe     mermilerin durduğu uzaklık (blok; birimin merkezinden)
	 * @param ilkSonuyor önden gelen ilk hasar örneği tamamen yok olur
	 */
	public static void ver(LivingEntity e, Vec3 yon, double azaltma, double mesafe, int tick, boolean ilkSonuyor) {
		Vec3 duz = new Vec3(yon.x, 0, yon.z);
		if (duz.lengthSqr() < 1.0E-6) duz = new Vec3(0, 0, 1);
		AKTIF.put(e.getUUID(), new Kayit(e, duz.normalize(), azaltma, mesafe, e.level().getGameTime() + tick, ilkSonuyor));
	}

	public static void kaldir(LivingEntity e) {
		AKTIF.remove(e.getUUID());
	}

	private static Kayit kayit(LivingEntity e) {
		Kayit k = AKTIF.get(e.getUUID());
		if (k == null) return null;
		if (!e.isAlive() || e.level().getGameTime() >= k.bitis || k.sahip != e) {
			AKTIF.remove(e.getUUID());
			return null;
		}
		return k;
	}

	public static boolean aktif(LivingEntity e) {
		return kayit(e) != null;
	}

	/** Kalkanın baktığı yön (aktif değilse null). */
	public static Vec3 yon(LivingEntity e) {
		Kayit k = kayit(e);
		return k == null ? null : k.yon;
	}

	public static boolean ilkSonuyorMu(LivingEntity e) {
		Kayit k = kayit(e);
		return k != null && k.ilkSonuyor;
	}

	/** Kaynak noktası kalkanın önünde mi? */
	private static boolean onden(Kayit k, Vec3 kaynak) {
		Vec3 fark = new Vec3(kaynak.x - k.sahip.getX(), 0, kaynak.z - k.sahip.getZ());
		return fark.lengthSqr() > 1.0E-4 && fark.dot(k.yon) > 0;
	}

	/**
	 * Hasar uygulanmadan hemen önce: önden gelen hasarı azaltır (ilk örnek yok olur).
	 * @param kaynak hasarı veren (null ya da kule: etkilenmez)
	 * @return yeni miktar
	 */
	public static double uygula(LivingEntity hedef, Entity kaynak, double miktar) {
		if (AKTIF.isEmpty() || kaynak == null || miktar <= 0 || kaynak instanceof com.kuzencraft.sampiyonlar.mac.Kule) return miktar;
		Kayit k = kayit(hedef);
		if (k == null || !onden(k, kaynak.position())) return miktar;
		if (k.ilkSonuyor && (kaynak instanceof net.minecraft.server.level.ServerPlayer || kaynak instanceof Kukla)) {
			k.ilkSonuyor = false;
			return 0;
		}
		return miktar * (1 - Math.max(0, Math.min(1, k.azaltma)));
	}

	/** Mermi engeli: düşmanın mermisi kalkanın önündeki yarım çembere girdi mi? */
	private static boolean engeller(Vec3 konum, LivingEntity atan) {
		if (AKTIF.isEmpty()) return false;
		for (Kayit k : AKTIF.values()) {
			if (!k.sahip.isAlive() || k.sahip.level().getGameTime() >= k.bitis) continue;
			if (atan == k.sahip || atan == null || atan.isAlliedTo(k.sahip) || k.sahip.level() != atan.level()) continue;
			if (atan instanceof com.kuzencraft.sampiyonlar.mac.Minyon m && k.sahip.getTeam() != null
					&& m.takim().equals(k.sahip.getTeam().getName())) continue;
			Vec3 fark = new Vec3(konum.x - k.sahip.getX(), 0, konum.z - k.sahip.getZ());
			double dy = konum.y - k.sahip.getY();
			if (dy < -0.5 || dy > k.sahip.getBbHeight() + 1.0) continue;
			if (fark.length() <= k.mesafe && fark.dot(k.yon) > 0) return true; // yalnız ön yarım çember
		}
		return false;
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}). */
	public static void hepsiniTemizle() {
		AKTIF.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("YonluKalkan", YonluKalkan::hepsiniTemizle); } // sıfırlama defteri
}

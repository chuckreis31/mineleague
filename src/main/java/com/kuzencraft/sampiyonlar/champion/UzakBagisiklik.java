package com.kuzencraft.sampiyonlar.champion;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Uzaktan gelen şampiyon hasarına bağışıklık (LoL Xin Zhao'nun Hilal Muhafız'ı: "uzaktaki düşman şampiyonlardan hasar
 * almaz"). Birim süre boyunca kendi çevresindeki {@code yaricap} dairesinin <b>dışındaki</b> şampiyonların verdiği bütün
 * hasarı (yetenek, normal vuruş, mermi, süreli hasar) almaz; daire birimle birlikte gezer. Kuleler, minyonlar ve canavarlar
 * etkilenmez (LoL'deki gibi yalnız şampiyonlar). Kanca: {@code stat/Hasar.ver} (kaynak = şampiyon oyuncu).
 */
public final class UzakBagisiklik {
	private record Kayit(double yaricap, long bitis) {}

	private static final Map<UUID, Kayit> KAYIT = new ConcurrentHashMap<>();

	private UzakBagisiklik() {}

	/** {@code e}, {@code tick} süre {@code yaricap} (blok) dışındaki şampiyonların hasarına bağışık olur. */
	public static void ver(LivingEntity e, double yaricap, int tick) {
		KAYIT.put(e.getUUID(), new Kayit(yaricap, e.level().getGameTime() + tick));
	}

	public static void kaldir(LivingEntity e) {
		KAYIT.remove(e.getUUID());
	}

	/** Etkin mi? (süresi dolan kayıt silinir) */
	public static boolean aktif(LivingEntity e) {
		Kayit k = KAYIT.get(e.getUUID());
		if (k == null) return false;
		if (!e.isAlive() || e.level().getGameTime() >= k.bitis) {
			KAYIT.remove(e.getUUID());
			return false;
		}
		return true;
	}

	/** Dairenin yarıçapı (blok; etkin değilse 0). */
	public static double yaricap(LivingEntity e) {
		return aktif(e) ? KAYIT.get(e.getUUID()).yaricap : 0;
	}

	/**
	 * Bu hasar engellenir mi? Kaynak bir şampiyon (oyuncu) ve hedefin dairesinin dışında (yatay mesafe, kenardan kenara)
	 * ise evet.
	 */
	public static boolean engeller(LivingEntity hedef, Entity kaynak) {
		if (KAYIT.isEmpty() || !(kaynak instanceof ServerPlayer) || kaynak == hedef) return false;
		if (!aktif(hedef)) return false;
		double dx = kaynak.getX() - hedef.getX(), dz = kaynak.getZ() - hedef.getZ();
		double mesafe = Math.sqrt(dx * dx + dz * dz) - kaynak.getBbWidth() / 2;
		return mesafe > KAYIT.get(hedef.getUUID()).yaricap;
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}). */
	public static void hepsiniTemizle() {
		KAYIT.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("UzakBagisiklik", UzakBagisiklik::hepsiniTemizle); } // sıfırlama defteri
}

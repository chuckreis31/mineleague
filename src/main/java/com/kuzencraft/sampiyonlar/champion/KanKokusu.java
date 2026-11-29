package com.kuzencraft.sampiyonlar.champion;

import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Kan kokusu (Warwick'in Kan Avı gibi): canı bir eşiğin altındaki düşman şampiyonları bulur ve oyuncunun onlara doğru
 * ilerleyip ilerlemediğini söyler (iz sürerken hız bonusu için). Oyuncu hareketi istemcide olduğu için hareket yönünü
 * şampiyon kendi tutar (birkaç tick arayla konum farkı) ve {@link #yoneliyor}'a verir.
 */
public final class KanKokusu {
	private KanKokusu() {}

	/** Can oranı (0..1). */
	public static double canOrani(LivingEntity e) {
		return e.getHealth() / Math.max(1, e.getMaxHealth());
	}

	/** {@code yaricap} (blok) içindeki, can oranı {@code esik}'in altındaki düşman şampiyonlar; en düşük canlı önce. */
	public static List<LivingEntity> dusukCanlilar(ServerPlayer oyuncu, double yaricap, double esik) {
		List<LivingEntity> l = new java.util.ArrayList<>(KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), yaricap, yaricap));
		l.removeIf(e -> !Katilim.sampiyonMu(e) || canOrani(e) >= esik);
		l.sort(Comparator.comparingDouble(KanKokusu::canOrani));
		return l;
	}

	/**
	 * Oyuncu hedefe doğru mu ilerliyor? @param hareket son birkaç tick'teki yatay konum farkı
	 * @return hareket {@code esikHiz} bloktan uzun ve hedef yönüyle arasındaki açı ~60°'den küçükse true
	 */
	public static boolean yoneliyor(Vec3 oyuncuKonum, Vec3 hareket, Vec3 hedefKonum, double esikHiz) {
		Vec3 h = new Vec3(hareket.x, 0, hareket.z);
		Vec3 y = new Vec3(hedefKonum.x - oyuncuKonum.x, 0, hedefKonum.z - oyuncuKonum.z);
		if (h.length() < esikHiz || y.lengthSqr() < 1.0E-4) return false;
		return h.normalize().dot(y.normalize()) > 0.5;
	}
}

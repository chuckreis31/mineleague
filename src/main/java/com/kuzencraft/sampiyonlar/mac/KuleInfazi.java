package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Kule infazı (LoL Ziggs'in Çanta Bombası "kule yıkımı" gibi): canı en yüksek canının belli bir oranının altındaki rakip kule
 * yetenekle bir anda yıkılır. Yapı kuralları korunur: yalnız maçta, korunmayan (önündeki yapı yıkılmış) rakip kuleler;
 * yıkım normal yıkılma akışından geçer ({@link Yapilar}: küresel/ilk kule altını, duyuru, yeniden doğma, taş yapının
 * silinmesi). Öldüren = infaz eden şampiyon. (Parti 14)
 */
public final class KuleInfazi {
	private KuleInfazi() {}

	/** Bu kule şu an bu oyuncu tarafından {@code esik} (0..1, can oranı) ile infaz edilebilir mi? */
	public static boolean infazEdilebilir(Kule k, ServerPlayer p, double esik) {
		return k.isAlive() && !k.korunuyor() && Mac.asama() == Mac.Asama.OYUN && Mac.katilimciMi(p)
				&& !k.takim().equals(Takimlar.takimi(p)) && k.getHealth() <= k.getMaxHealth() * esik;
	}

	/** Kuleyi yıkar (koşullar sağlanıyorsa). @return yıkıldı mı */
	public static boolean infaz(Kule k, ServerPlayer p, double esik) {
		if (!infazEdilebilir(k, p, esik)) return false;
		k.setHealth(0);
		k.die(k.damageSources().playerAttack(p));
		return true;
	}

	/** {@code merkez}'in {@code yaricap} (blok, yatay; kulenin genişliği dahil) yakınındaki rakip kuleleri infaz eder. @return yıkılan sayısı */
	public static int alanda(ServerPlayer p, Vec3 merkez, double yaricap, double esik) {
		List<Kule> l = new ArrayList<>();
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (!(y instanceof Kule k) || k.level() != p.level()) continue;
			double dx = k.getX() - merkez.x, dz = k.getZ() - merkez.z;
			if (Math.sqrt(dx * dx + dz * dz) <= yaricap + k.getBbWidth() / 2) l.add(k);
		}
		int n = 0;
		for (Kule k : l) if (infaz(k, p, esik)) n++;
		return n;
	}
}

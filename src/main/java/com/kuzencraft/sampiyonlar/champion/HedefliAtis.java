package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Hedefe kilitli mermi (LoL "unit-targeted missile": Korsan Kraliçe'nin Çifte Atış'ı, Minik Topçu'nun bombası ve gülle
 * ultisi, Çifte Tabanca'nın ikinci atışı). Hedefi takip eder, ıskalamaz; menzilli normal vuruş gibi yolda rüzgar duvarına
 * ({@link Mermi#engellendi}) takılır. {@link Mermi}'den farkı: {@link KitleKontrol#dusmanMi} şartı yok (yapılara —
 * kule, inhibitör — da atılabilir) ve varış süresi baştan bellidir (uzaklık / hız). Hedef ölür ya da kaybolursa isabet etmez.
 */
public final class HedefliAtis {
	private static final class Atis {
		final ServerPlayer atan;
		final LivingEntity hedef;
		final Vec3 bas;
		final long cikis, varis;
		final Consumer<LivingEntity> isabet;
		final int gorsel;

		Atis(ServerPlayer atan, LivingEntity hedef, Vec3 bas, long cikis, long varis, Consumer<LivingEntity> isabet, int gorsel) {
			this.atan = atan;
			this.hedef = hedef;
			this.bas = bas;
			this.cikis = cikis;
			this.varis = varis;
			this.isabet = isabet;
			this.gorsel = gorsel;
		}
	}

	private static final List<Atis> ATISLAR = new ArrayList<>();

	private HedefliAtis() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
	}

	/**
	 * @param hiz    blok/tick
	 * @param stil   {@link GorselEfekt} mermi stili (0 = görsel yok)
	 * @param isabet varınca (hedef hâlâ canlıysa) çağrılır
	 */
	public static void at(ServerPlayer atan, LivingEntity hedef, Vec3 bas, double hiz, int stil, double boyut, Consumer<LivingEntity> isabet) {
		ServerLevel level = atan.level();
		Vec3 son = hedef.getBoundingBox().getCenter();
		double uzaklik = bas.distanceTo(son);
		long simdi = level.getGameTime();
		int g = stil > 0 ? GorselEfekt.mermi(level, stil, bas, son.subtract(bas), hiz, uzaklik + 2, boyut, hedef) : 0;
		ATISLAR.add(new Atis(atan, hedef, bas, simdi, simdi + Math.max(1, (long) Math.ceil(uzaklik / Math.max(0.05, hiz))), isabet, g));
	}

	/** Uçan atış sayısı (testler için). */
	public static int ucanSayisi() {
		return ATISLAR.size();
	}

	private static void tick() {
		if (ATISLAR.isEmpty()) return;
		List<Atis> varan = new ArrayList<>();
		ATISLAR.removeIf(a -> {
			if (a.atan.isRemoved() || !a.hedef.isAlive() || a.hedef.level() != a.atan.level()) {
				bitir(a, a.hedef.position());
				return true;
			}
			ServerLevel level = a.atan.level();
			long simdi = level.getGameTime();
			double sure = Math.max(1, a.varis - a.cikis);
			Vec3 hedefNokta = a.hedef.getBoundingBox().getCenter();
			Vec3 onceki = a.bas.lerp(hedefNokta, Math.min(1, Math.max(0, (simdi - 1 - a.cikis) / sure)));
			Vec3 yeni = a.bas.lerp(hedefNokta, Math.min(1, Math.max(0, (simdi - a.cikis) / sure)));
			if (Mermi.engellendi(level, onceki, yeni, a.atan)) {
				bitir(a, yeni);
				return true;
			}
			if (simdi >= a.varis) {
				varan.add(a);
				return true;
			}
			return false;
		});
		for (Atis a : varan) {
			bitir(a, a.hedef.getBoundingBox().getCenter());
			if (a.hedef.isAlive()) Baglam.calistir(a.atan, "hedefli atış isabeti", () -> a.isabet.accept(a.hedef));
		}
	}

	private static void bitir(Atis a, Vec3 son) {
		if (a.gorsel > 0) GorselEfekt.bitir(a.atan.level(), a.gorsel, son);
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}): uçan atışlar isabet etmeden yok olur. */
	public static void hepsiniTemizle() {
		ATISLAR.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("HedefliAtis", HedefliAtis::hepsiniTemizle); } // sıfırlama defteri
}

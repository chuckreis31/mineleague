package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Görünmezlik alanı (LoL: Akali'nin Alacakaranlık Örtüsü gibi duman bulutu). Sahibi alanın içindeyken {@link Gorunmezlik}
 * ile görünmez olur; böylece savaş sisi ({@code mac/Sis}: görünmez birim rakibe gönderilmez, yalnız kulenin gerçek görüşü
 * açar), hedefli nişan ({@link Hedefleme#secilebilir}) ve normal vuruş ({@code OtomatikSaldiri.hedefOlabilir}) kendiliğinden
 * uyar. Alandan çıkınca, atılırken ({@link Hareket#atiliyorMu}) ya da ölünce görünür olur.
 * <ul>
 *   <li>{@link #engelle}: saldırı ya da yetenek görünmezliği bozar ve verilen süre alana yeniden gizlenmeyi kilitler
 *       (LoL: "Casting a basic attack or an ability breaks invisibility and prevents re-entering for 1 – 0.625 s";
 *       sonraki saldırı/yetenek kilidi tazeler).</li>
 *   <li>{@link #hasarAldi}: alandayken hasar alan sahip kısa süre açığa çıkar (Minecraft uyarlaması; süreyi çağıran verir).</li>
 *   <li>Yarıçap {@code r0}'dan {@code r1}'e {@code buyume} tick'te doğrusal büyür; dikeyde alan {@link #YUKSEKLIK} bloktur.</li>
 * </ul>
 * Alanlar sahibine bağlıdır (başka birimi gizlemez). Tick dinleyicisi ilk alan kurulunca kaydolur.
 */
public final class GorunmezlikAlani {
	/** Alanın zeminden yukarı/aşağı kapsadığı yükseklik (blok). */
	public static final double YUKSEKLIK = 3.5;

	/** Bir duman alanı. */
	public static final class Bolge {
		public final ServerPlayer sahip;
		public final ServerLevel level;
		public final Vec3 merkez;
		public final double r0, r1;
		public final long bas, bitis;
		final int buyume;

		Bolge(ServerPlayer sahip, Vec3 merkez, double r0, double r1, int buyume, int sure) {
			this.sahip = sahip;
			this.level = sahip.level();
			this.merkez = merkez;
			this.r0 = r0;
			this.r1 = r1;
			this.buyume = Math.max(1, buyume);
			this.bas = level.getGameTime();
			this.bitis = bas + sure;
		}

		/** Şu anki yarıçap (blok). */
		public double yaricap() {
			double o = Math.min(1, (level.getGameTime() - bas) / (double) buyume);
			return r0 + (r1 - r0) * o;
		}

		/** Nokta alanın içinde mi (yatay yarıçap + dikey pay)? */
		public boolean icinde(Vec3 p) {
			double dx = p.x - merkez.x, dz = p.z - merkez.z, r = yaricap();
			return dx * dx + dz * dz <= r * r && Math.abs(p.y - merkez.y) <= YUKSEKLIK;
		}

		public boolean bitti() {
			return level.getGameTime() >= bitis;
		}

		/** Kalan süre (tick). */
		public int kalan() {
			return (int) Math.max(0, bitis - level.getGameTime());
		}
	}

	private static final List<Bolge> BOLGELER = new ArrayList<>();
	/** Yeniden gizlenme kilidinin bittiği oyun tiki (saldırı/yetenek). */
	private static final Map<UUID, Long> KILIT = new HashMap<>();
	/** Hasarla açığa çıkmanın bittiği oyun tiki. */
	private static final Map<UUID, Long> ACIGA = new HashMap<>();
	/** Görünmezliği bu sınıfın verdiği oyuncular. */
	private static final Set<UUID> VERILEN = new HashSet<>();
	private static boolean kayitli;

	private GorunmezlikAlani() {}

	/**
	 * Sahibine bağlı yeni alan kurar.
	 * @param r0 başlangıç yarıçapı (blok) @param r1 en büyük yarıçap @param buyume r0 → r1 süresi (tick) @param sure ömür (tick)
	 */
	public static Bolge kur(ServerPlayer sahip, Vec3 merkez, double r0, double r1, int buyume, int sure) {
		if (!kayitli) {
			kayitli = true;
			ServerTickEvents.END_SERVER_TICK.register(GorunmezlikAlani::tick);
		}
		Bolge b = new Bolge(sahip, merkez, r0, r1, buyume, sure);
		BOLGELER.add(b);
		guncelle(sahip);
		return b;
	}

	/** Sahibin süren alanları. */
	public static List<Bolge> alanlari(ServerPlayer sahip) {
		List<Bolge> l = new ArrayList<>();
		for (Bolge b : BOLGELER) if (b.sahip == sahip && !b.bitti()) l.add(b);
		return l;
	}

	/** Sahibin süren alanlarından {@code p} noktasını içeren ilki (yoksa null). */
	public static Bolge iceren(ServerPlayer sahip, Vec3 p) {
		for (Bolge b : BOLGELER) if (b.sahip == sahip && !b.bitti() && b.icinde(p)) return b;
		return null;
	}

	/** Sahip kendi alanlarından birinin içinde mi? */
	public static boolean icinde(ServerPlayer sahip) {
		return iceren(sahip, sahip.position()) != null;
	}

	/** Şu an alan görünmezliği altında mı? */
	public static boolean gizli(ServerPlayer sahip) {
		return VERILEN.contains(sahip.getUUID()) && Gorunmezlik.aktif(sahip);
	}

	/** Saldırı / yetenek: görünmezlik bozulur, {@code tick} süre alana yeniden gizlenilemez (kilit tazelenir). */
	public static void engelle(ServerPlayer sahip, int tick) {
		KILIT.merge(sahip.getUUID(), sahip.level().getGameTime() + tick, Math::max);
		guncelle(sahip);
	}

	/** Alandayken hasar aldı: {@code tick} süre açığa çıkar. Alanda değilse bir şey yapmaz. */
	public static void hasarAldi(ServerPlayer sahip, int tick) {
		if (tick <= 0 || !icinde(sahip)) return;
		ACIGA.merge(sahip.getUUID(), sahip.level().getGameTime() + tick, Math::max);
		guncelle(sahip);
	}

	/** Sahibin bütün alanları biter, görünür olur (şampiyon bırakıldı, öldü). */
	public static void kaldir(ServerPlayer sahip) {
		BOLGELER.removeIf(b -> b.sahip == sahip);
		KILIT.remove(sahip.getUUID());
		ACIGA.remove(sahip.getUUID());
		if (VERILEN.remove(sahip.getUUID())) Gorunmezlik.boz(sahip);
	}

	private static void tick(MinecraftServer server) {
		if (BOLGELER.isEmpty() && VERILEN.isEmpty()) return;
		Set<ServerPlayer> sahipler = new HashSet<>();
		for (Iterator<Bolge> it = BOLGELER.iterator(); it.hasNext();) {
			Bolge b = it.next();
			if (b.bitti() || b.sahip.isRemoved()) it.remove();
			sahipler.add(b.sahip);
		}
		for (UUID u : new ArrayList<>(VERILEN)) {
			ServerPlayer p = server.getPlayerList().getPlayer(u);
			if (p == null) VERILEN.remove(u);
			else sahipler.add(p);
		}
		for (ServerPlayer p : sahipler) guncelle(p);
	}

	/** Sahibin görünmezliğini alan kurallarına göre aç/kapa. */
	private static void guncelle(ServerPlayer p) {
		long simdi = p.level().getGameTime();
		Bolge b = p.isAlive() && !p.isRemoved() ? iceren(p, p.position()) : null;
		boolean gizlenmeli = b != null && simdi >= KILIT.getOrDefault(p.getUUID(), 0L) && simdi >= ACIGA.getOrDefault(p.getUUID(), 0L)
				&& !Hareket.atiliyorMu(p);
		boolean verildi = VERILEN.contains(p.getUUID());
		if (gizlenmeli && (!verildi || !Gorunmezlik.aktif(p))) {
			VERILEN.add(p.getUUID());
			Gorunmezlik.ver(p, b.kalan());
		} else if (!gizlenmeli && verildi) {
			VERILEN.remove(p.getUUID());
			Gorunmezlik.boz(p);
		}
	}

	/** Maç başı/sonu temizliği: alanlar biter, gizlenenler görünür olur. */
	public static void hepsiniTemizle() {
		BOLGELER.clear();
		KILIT.clear();
		ACIGA.clear();
		VERILEN.clear(); // görünmezlik kayıtlarını Gorunmezlik kendi temizler
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("GorunmezlikAlani", GorunmezlikAlani::hepsiniTemizle); } // sıfırlama defteri
}

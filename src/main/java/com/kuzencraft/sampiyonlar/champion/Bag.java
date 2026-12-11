package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/**
 * İki birim arasındaki ip (LoL "tether": Mantra Bilgesi'nin kök bağı, Yeminli Mızrak'ın yemin bağı; Parti 18). Bağ her tick
 * iki ucu denetler:
 * <ul>
 *   <li>uçlardan biri ölür, dünyadan çıkar ya da başka boyuta geçerse bağ <b>kopar</b> ({@link #kopunca});</li>
 *   <li>uçlar arası uzaklık {@code kopma} bloğu aşarsa: sıkı bağ kopar; {@link #gevsek()} bağ yalnız gevşer
 *       ({@link #gergin()} false, görsel söner) ve uçlar yeniden yaklaşınca kendiliğinden gerilir;</li>
 *   <li>süre dolunca (kopmadan) {@link #bitince} çalışır (kök, kalkan, iyileştirme gibi "bağ tuttu" olayı). Süre ≤ 0: süresiz
 *       (yemin bağı gibi; {@link #kes} ile biter).</li>
 * </ul>
 * Görsel {@link GorselEfekt#bag} ile çizilir (stil şampiyonun aralığında; çizimi o şampiyonun {@code StilCizici}'si). Uzun
 * bağın görseli parça parça yenilenir ({@value #GORSEL_PARCA} tick), gevşek bağda menzil dışındayken çizilmez.
 * Geri çağrılar {@link Baglam#calistir} ile sahibin (a ucunun) bağlamında çalışır. Maç başı/sonu bütün bağlar sessizce silinir.
 */
public final class Bag {
	/** Bağ olayı. */
	@FunctionalInterface
	public interface Olay {
		void calis(Bag bag);
	}

	/** Uzun bağın görsel parçası (tick). */
	static final int GORSEL_PARCA = 200;

	private static final List<Bag> AKTIF = new ArrayList<>();

	public final LivingEntity a, b;
	private final double kopma;
	private final int sure;
	private final int stil;
	private final double kalinlik;
	private int gecen;
	private boolean gevsek, gergin = true, bitti;
	private int gorselId, gorselKalan;
	private Olay bitince, kopunca, herTick;

	private Bag(LivingEntity a, LivingEntity b, double kopma, int sure, int stil, double kalinlik) {
		this.a = a;
		this.b = b;
		this.kopma = kopma;
		this.sure = sure;
		this.stil = stil;
		this.kalinlik = kalinlik;
	}

	/**
	 * Yeni bağ kurar. @param a sahip (bağlam bunun adına) @param kopma bağın koptuğu / gevşediği uzaklık (blok)
	 * @param sure tick (≤ 0: süresiz) @param stil görsel stil (0: görsel yok) @param kalinlik görsel kalınlığı (blok)
	 */
	public static Bag kur(LivingEntity a, LivingEntity b, double kopma, int sure, int stil, double kalinlik) {
		Bag bag = new Bag(a, b, kopma, sure, stil, kalinlik);
		AKTIF.add(bag);
		bag.gorselTazele();
		return bag;
	}

	public Bag bitince(Olay o) {
		this.bitince = o;
		return this;
	}

	public Bag kopunca(Olay o) {
		this.kopunca = o;
		return this;
	}

	/** Her tick (bağ gerginken). */
	public Bag herTick(Olay o) {
		this.herTick = o;
		return this;
	}

	/** Menzil dışında kopmaz, gevşer (yemin bağı). Süresiz bağla birlikte kullanılır. */
	public Bag gevsek() {
		this.gevsek = true;
		return this;
	}

	/** Bağ sürüyor mu (kopmadı, bitmedi, kesilmedi). */
	public boolean aktif() {
		return !bitti;
	}

	/** Bağ sürüyor ve uçlar menzil içinde mi (gevşek bağda "bağlı" sayılan an). */
	public boolean gergin() {
		return !bitti && gergin;
	}

	/** Geçen süre (tick). */
	public int gecen() {
		return gecen;
	}

	/** Kalan süre (tick; süresiz bağda {@link Integer#MAX_VALUE}). */
	public int kalan() {
		return sure <= 0 ? Integer.MAX_VALUE : Math.max(0, sure - gecen);
	}

	public double kopmaMenzili() {
		return kopma;
	}

	/** Bağın öbür ucu. */
	public LivingEntity obur(LivingEntity uc) {
		return uc == a ? b : a;
	}

	/** Bağı sessizce bitirir (hiçbir olay çalışmaz). */
	public void kes() {
		if (bitti) return;
		bitti = true;
		gorselBitir();
	}

	/** Bağı kopmuş sayar ({@link #kopunca} çalışır). */
	public void kopar() {
		if (bitti) return;
		kes();
		if (kopunca != null) Baglam.calistir(a, "bağ kopması", () -> kopunca.calis(this));
	}

	private boolean ucGecersiz(LivingEntity e) {
		return e == null || e.isRemoved() || !e.isAlive() || e.isSpectator();
	}

	private void tick() {
		if (bitti) return;
		if (ucGecersiz(a) || ucGecersiz(b) || a.level() != b.level()) {
			kopar();
			return;
		}
		boolean menzilde = a.distanceToSqr(b) <= kopma * kopma;
		if (!menzilde && !gevsek) {
			kopar();
			return;
		}
		if (menzilde != gergin) {
			gergin = menzilde;
			if (gergin) gorselTazele();
			else gorselBitir();
		}
		gecen++;
		if (gergin && herTick != null) Baglam.calistir(a, "bağ tick", () -> herTick.calis(this));
		if (bitti) return;
		if (sure > 0 && gecen >= sure) {
			kes();
			if (bitince != null) Baglam.calistir(a, "bağ bitişi", () -> bitince.calis(this));
			return;
		}
		if (gergin && stil != 0 && --gorselKalan <= 0) gorselTazele();
	}

	private void gorselTazele() {
		gorselBitir();
		if (stil == 0 || !(a.level() instanceof ServerLevel level) || !gergin) return;
		int parca = sure > 0 ? Math.max(1, sure - gecen) : GORSEL_PARCA;
		parca = Math.min(parca, GORSEL_PARCA);
		gorselId = GorselEfekt.bag(level, stil, a, b, kalinlik, parca + 2);
		gorselKalan = parca;
	}

	private void gorselBitir() {
		if (gorselId > 0 && a.level() instanceof ServerLevel level) GorselEfekt.bitir(level, gorselId, b.position());
		gorselId = 0;
	}

	/** Bu birimin ucu olduğu süren bağlar (testler ve şampiyonlar için). */
	public static List<Bag> baglari(LivingEntity e) {
		List<Bag> l = new ArrayList<>();
		for (Bag bag : AKTIF) if (!bag.bitti && (bag.a == e || bag.b == e)) l.add(bag);
		return l;
	}

	public static int aktifSayisi() {
		int n = 0;
		for (Bag bag : AKTIF) if (!bag.bitti) n++;
		return n;
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (AKTIF.isEmpty()) return;
			for (Bag bag : new ArrayList<>(AKTIF)) HataKalkani.calistir("bağ", bag::tick);
			AKTIF.removeIf(bag -> bag.bitti);
		});
	}

	/** Maç başı/sonu ve sunucu duruşu: bütün bağlar sessizce biter. */
	public static void hepsiniTemizle() {
		AKTIF.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Bag", Bag::hepsiniTemizle); } // sıfırlama defteri
}

package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Süreli alan: yere konan, belli aralıklarla içindekileri etkileyen bölge (zehir bulutu, yavaşlatan alan,
 * iyileştiren halka...). Kara Büyücü'nün kafesi gibi özel davranışlar için {@link #herTick} kullanılabilir.
 *
 * <pre>
 * Alan.koy(new Alan(oyuncu, merkez, 3.0, 60)
 *     .gecikme(10)                                   // önce 10 tick uyarı
 *     .aralik(10)                                    // her 10 tick'te bir
 *     .dusmanlara(h -> KitleKontrol.yavaslat(h, 15, 0.4))
 *     .gorsel(m -> Gorsel.halka(level, m, 3.0, 24, renk)));
 * </pre>
 */
public final class Alan {
	private static final List<Alan> AKTIF = new ArrayList<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			List<Alan> kopya = new ArrayList<>(AKTIF);
			AKTIF.clear();
			List<Alan> devam = new ArrayList<>();
			for (Alan a : kopya) {
				boolean[] surer = {false};
				// hatalı alan (geri çağrı) atılır, diğerleri ve sunucu sürer
				HataKalkani.calistir("alan (" + a.sahip.getScoreboardName() + ")", () -> Baglam.icinde(a.sahip, () -> surer[0] = a.tick()));
				if (surer[0]) devam.add(a);
			}
			AKTIF.addAll(0, devam);
		});
	}

	public static void koy(Alan a) {
		AKTIF.add(a);
	}

	/** Etkin alanlar (kopya; testler için). */
	public static List<Alan> aktifler() {
		return List.copyOf(AKTIF);
	}

	public final ServerPlayer sahip;
	public final Vec3 merkez;
	public final double yaricap;
	private int gecikme;
	private int sure;
	private int aralik = 20;
	private double yukseklik = 2.5;
	private int sayac;
	private Consumer<LivingEntity> dusmanlara;
	private Consumer<LivingEntity> dostlara;
	private Consumer<Vec3> uyari = m -> {};
	private Consumer<Vec3> gorsel = m -> {};
	private BiConsumer<Alan, Integer> herTick;
	private Consumer<Alan> bitince = a -> {};

	/** @param sure gecikmeden sonra kaç tick sürer */
	public Alan(ServerPlayer sahip, Vec3 merkez, double yaricap, int sure) {
		this.sahip = sahip;
		// Merkez yerin altına gömülmesin, havada kalmasın (yan yüze nişan, yarım blok, basamak)
		this.merkez = Hedefleme.zemineOturt(sahip.level(), merkez, 1.5);
		this.yaricap = yaricap;
		this.sure = sure;
	}

	/** Etkinleşmeden önce bekleme (bu sürede sadece {@link #uyari} görseli çizilir). */
	public Alan gecikme(int tick) {
		this.gecikme = tick;
		return this;
	}

	/** Kaç tick'te bir etki uygulanır (varsayılan 20 = saniyede bir). */
	public Alan aralik(int tick) {
		this.aralik = Math.max(1, tick);
		return this;
	}

	public Alan yukseklik(double y) {
		this.yukseklik = y;
		return this;
	}

	public Alan dusmanlara(Consumer<LivingEntity> etki) {
		this.dusmanlara = etki;
		return this;
	}

	public Alan dostlara(Consumer<LivingEntity> etki) {
		this.dostlara = etki;
		return this;
	}

	/** Gecikme sırasında her 2 tick'te çizilir. */
	public Alan uyari(Consumer<Vec3> uyari) {
		this.uyari = uyari;
		return this;
	}

	/** Etkinken her 2 tick'te çizilir. */
	public Alan gorsel(Consumer<Vec3> gorsel) {
		this.gorsel = gorsel;
		return this;
	}

	/** Etkinken her tick çağrılır (kalan süreyle); özel davranışlar için. */
	public Alan herTick(BiConsumer<Alan, Integer> herTick) {
		this.herTick = herTick;
		return this;
	}

	public Alan bitince(Consumer<Alan> bitince) {
		this.bitince = bitince;
		return this;
	}

	/** Alanı bir sonraki tick'te bitirir ({@link #bitince} çağrılır). */
	public void iptal() {
		this.gecikme = 0;
		this.sure = 0;
	}

	public boolean bittiMi() {
		return sure <= 0 && gecikme <= 0;
	}

	/** @return devam ediyorsa true */
	private boolean tick() {
		if (sahip.isRemoved()) return false;
		if (gecikme > 0) {
			if (gecikme % 2 == 0) uyari.accept(merkez);
			gecikme--;
			return true;
		}
		if (sure-- <= 0) {
			bitince.accept(this);
			return false;
		}
		if (sayac % 2 == 0) gorsel.accept(merkez);
		if (herTick != null) herTick.accept(this, sure);
		if (sayac % aralik == 0) {
			if (dusmanlara != null) {
				KitleKontrol.alandakiDusmanlar(sahip, merkez, yaricap, yukseklik).forEach(dusmanlara);
			}
			if (dostlara != null) {
				KitleKontrol.alandakiDostlar(sahip, merkez, yaricap, yukseklik).forEach(dostlara);
			}
		}
		sayac++;
		return true;
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}): süren bütün alanlar etkisiz biter ({@code bitince} çalışmaz). */
	public static void hepsiniTemizle() {
		AKTIF.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Alan", Alan::hepsiniTemizle); } // sıfırlama defteri
}

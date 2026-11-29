package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Atılma kesme (LoL Küçük Çekiç W "atılmaları durdurur": knockdown), yere bağlama (LoL "grounded") ve hareket yeteneği kapısı
 * (LoL: köklü ya da yere bağlı birim "movement spell" kullanamaz).
 * <p>Birimin <b>kendi</b> atılması ({@link Hareket#atil}) her tick buraya sorar ({@link #durdurulsunMu}); bir engel true
 * dönerse atılma hemen biter ({@code varinca} çalışmaz, {@link Hareket#kesilince} çalışır). Zorla yer değiştirme
 * ({@link Hareket#surukle}, itme, kanca) etkilenmez; ışınlanma (blink) atılma sayılmaz (kesilmez). Durdurulamaz birimin
 * ({@link Durdurulamaz}) atılması kesilmez (wiki Dash: knockdown CC'ye bağışık birimi durdurmaz). Atılmayı kendi koduyla
 * yapan yetenekler (Ölümsüz Komutan'ın Durdurulamaz Saldırı'sı gibi) her tick {@link #durdurulsunMu} çağırır.
 * <p><b>Kök ve yere bağlılık süren atılmayı kesmez</b> (wiki Root/Ground: "does not innately knockdown a target that is
 * already performing a dash"); yalnız <b>başlatmayı</b> engeller: wiki Root "unable to ... activate movement spells",
 * wiki Dash "Dash abilities cannot be cast while under the effect of ground or root, unless otherwise stated", wiki Blink
 * "Blink abilities cannot be cast while under the effects of ground or root". Kapı iki katmanlı:
 * <ol>
 *   <li>{@link AbilityManager#useAbility}: şampiyon yuvanın bu basışını hareket yeteneği bildiriyorsa
 *       ({@link Champion#hareketYetenegi}) ve {@link #hareketEngeli} doluysa yetenek hiç çalışmaz; bekleme ve bedel
 *       harcanmaz, oyuncuya sebebi söylenir.</li>
 *   <li>Emniyet: yetenek tuşu işlenirken ({@link #kullanimda}) köklü/yere bağlı kullanıcının kendi atılması ya da
 *       ışınlanması {@link Hareket}'te başlamaz ({@link #baslatabilir}); bildirmeyi unutan şampiyon uyarı loglar.
 *       LoL'de köklüyken de çalışan yer değiştirme (ör. Kurt Avcı Q'nun normal basışı: "Kurt Avcı can only use the normal
 *       cast") {@link #kokeRagmen} içinde başlatılır.</li>
 * </ol>
 * Yetenek tuşu dışında başlayan atılma (isabette atılma, kanal sonu, gecikmeli iş) kapıya takılmaz: wiki Lanetli Mumya "Immobilizing
 * effects will not prevent Lanetli Mumya from commencing the dash", Sancak Prensi "will still pull Sancak Prensi to Demacian Standard
 * even if he is immobilized or grounded".
 * <p>Yeni bir atılma kesici: {@code AtilmaEngeli.ENGELLER.add(atilan -> ...)} (true = durdurdum; etkisini kendisi uygular).
 */
public final class AtilmaEngeli {
	private AtilmaEngeli() {}

	public interface Engel {
		/** @return bu atılmayı durdurdu mu (durdurduysa kendi etkisini — hasar, havaya kaldırma — uygular) */
		boolean durdur(LivingEntity atilan);
	}

	public static final List<Engel> ENGELLER = new ArrayList<>();
	private static final Map<UUID, Long> YERE_BAGLI = new ConcurrentHashMap<>();

	/** Yetenek tuşu işlenen oyuncu ({@link #kullanimda}); yoksa null. Sunucu ana iş parçacığı. */
	private static LivingEntity kullanan;
	/** {@link #kokeRagmen} içinde mi? */
	private static boolean serbest;
	/** Emniyetin başlatmadığı hareket sayısı (testler: bildirilmemiş hareket yeteneği). */
	public static int emniyetEngeli;

	/**
	 * Atılan birim bu tick durdurulsun mu? Engeller her durumda sorulur (kendi etkilerini — hasar — uygularlar: wiki Küçük Çekiç
	 * "still trigger the aura and take the damage"); durdurulamaz birim yine de durmaz (wiki Dash: knockdown kitle kontrole
	 * bağışık birimi durdurmaz). Kök ve yere bağlılık süren atılmayı durdurmaz (yalnız başlatmayı: {@link #hareketEngeli}).
	 */
	public static boolean durdurulsunMu(LivingEntity atilan) {
		for (Engel e : new ArrayList<>(ENGELLER)) {
			if (e.durdur(atilan)) return !Durdurulamaz.aktif(atilan);
		}
		return false;
	}

	/**
	 * Bu birim şu an hareket yeteneği (atılma, ışınlanma, sıçrama) başlatamaz mı? @return sebebin çeviri anahtarı soneki
	 * ({@code "koklu"} / {@code "yere_bagli"}), engel yoksa null. Kök kapısı {@link KitleKontrol#kokluMu} (sersem, havada,
	 * bastırılmış da hareketsizdir).
	 */
	public static String hareketEngeli(LivingEntity e) {
		if (KitleKontrol.kokluMu(e)) return "koklu";
		if (yereBagliMi(e)) return "yere_bagli";
		return null;
	}

	/** İşi {@code oyuncu}'nun yetenek tuşu bağlamında çalıştırır (emniyet: {@link #baslatabilir}). İç içe çağrıda önceki geri gelir. */
	public static void kullanimda(ServerPlayer oyuncu, Runnable is) {
		LivingEntity onceki = kullanan;
		boolean oncekiSerbest = serbest;
		kullanan = oyuncu;
		serbest = false;
		try {
			is.run();
		} finally {
			kullanan = onceki;
			serbest = oncekiSerbest;
		}
	}

	/**
	 * LoL'de köklüyken de çalışan yer değiştirmeyi başlatır: emniyet ({@link #baslatabilir}) bu iş için kapalı. Yalnız
	 * wiki'nin açıkça izin verdiği hareketler için (yeri yorumla belirt).
	 */
	public static void kokeRagmen(Runnable is) {
		boolean onceki = serbest;
		serbest = true;
		try {
			is.run();
		} finally {
			serbest = onceki;
		}
	}

	/**
	 * {@link Hareket}: {@code kim}'in kendi atılması/ışınlanması başlayabilir mi? Yetenek tuşu işlenirken köklü/yere bağlı
	 * kullanıcı için hayır (şampiyon {@link Champion#hareketYetenegi} bildirmeyi unutmuş: uyarı loglanır). Başka her durumda evet.
	 */
	static boolean baslatabilir(LivingEntity kim) {
		if (kim != kullanan || serbest || hareketEngeli(kim) == null) return true;
		emniyetEngeli++;
		com.kuzencraft.sampiyonlar.Sampiyonlar.LOGGER.warn("Köklü/yere bağlı {} yetenek tuşuyla hareket başlatmak istedi; şampiyon "
				+ "hareketYetenegi bildirmiyor (emniyet durdurdu)", kim.getName().getString());
		return false;
	}

	/** Yere bağlar: süre boyunca atılma/ışınlanma yeteneği kullanılamaz (süren atılma sürer). Sebat kısaltır. */
	public static void yereBagla(LivingEntity e, int tick) {
		if (!e.isAlive() || KitleKontrol.bagisikMi(e)) return;
		tick = KitleKontrol.sebatli(e, tick);
		YERE_BAGLI.merge(e.getUUID(), e.level().getGameTime() + tick, Math::max);
		if (e instanceof ServerPlayer p) p.sendOverlayMessage(Component.translatable("sampiyonlar.kk.yere_bagli"));
	}

	public static boolean yereBagliMi(LivingEntity e) {
		Long b = YERE_BAGLI.get(e.getUUID());
		if (b == null) return false;
		if (b <= e.level().getGameTime()) {
			YERE_BAGLI.remove(e.getUUID());
			return false;
		}
		return true;
	}

	/** Maç başı/sonu temizliği ({@link Hareket#hepsiniTemizle} üzerinden): yere bağlamalar kalkar (engeller kalıcı kayıttır). */
	public static void hepsiniTemizle() {
		YERE_BAGLI.clear();
		kullanan = null;
		serbest = false;
	}
}

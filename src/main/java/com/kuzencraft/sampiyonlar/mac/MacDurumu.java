package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Sıfırlama defteri (H13): statik durum tutan her sınıf burada kendini kaydeder; {@link Mac} evre başına tek çağrı yapar.
 * Eskiden üç ayrı elle yazılmış zincir vardı (maç başı/sonu {@code MacTemizligi}, maç sonu {@code Mac.sifirla}, sunucu
 * duruşu {@code Mac.init}); bir kısmı yalnız maç sonunda sıfırlandığı için tek oyunculuda dünya değişince ve testler arasında
 * durum sızıyordu (Sesler, Sis, şampiyon kayıtları).
 *
 * <p><b>Evreler:</b>
 * <ul>
 *   <li>{@link Evre#MAC_BASI}: oyun başlarken (seçim bitti), oyuncular = maça girenler.</li>
 *   <li>{@link Evre#MAC_SONU}: maç bitip herkes dönerken (ya da iptal), oyuncular = maçtaki çevrimiçi oyuncular.</li>
 *   <li>{@link Evre#SUNUCU_DUR}: sunucu kapanırken (tek oyunculuda dünyadan çıkınca da); oyuncular boş, sunucu var.
 *       Statik kayıt bir sonraki dünyaya taşınmasın diye <b>hemen her kayıt</b> bu evrede de sıfırlanmalı.</li>
 * </ul>
 * <b>Test kancaları</b> ({@link #kanca}): testlerin elle açıp kapattığı {@code public static} ayarlar (ör.
 * {@code Minyonlar.dalgalarKapali}). Oyunda hiç değişmezler; test koşucusu her testten önce {@link #kancalariSifirla} ile
 * varsayılana döndürür (test yarıda düşse de sonrakine sızmaz).
 *
 * <p><b>Yeni statik durum eklersen:</b> sınıfın başına {@code static { MacDurumu.kaydet("Ad", ...); }} yaz (sınıf hiç
 * yüklenmediyse durumu da yoktur, kayıt gerekmez). Sıra önemliyse {@code sira} ver (küçük önce): {@link #DUNYA} maç
 * dünyasının birimleri/yapıları, {@link #OYUNCU} oyuncu durumlarının yenilenmesi, {@link #NORMAL}, {@link #SON} istemci
 * görselleri. Bir kaydın hatası diğerlerini durdurmaz (log'a yazılır).
 */
public final class MacDurumu {
	private MacDurumu() {}

	public enum Evre { MAC_BASI, MAC_SONU, SUNUCU_DUR }

	/** @param oyuncular evreye göre (bkz. {@link Evre}); {@link Evre#SUNUCU_DUR}'da boş */
	public record Baglam(Evre evre, MinecraftServer server, List<ServerPlayer> oyuncular) {}

	@FunctionalInterface
	public interface Is {
		void calistir(Baglam b);
	}

	/** Maç dünyasındaki birimler/yapılar (eski {@code Mac.sifirla} zinciri; şampiyon izlerinden önce). */
	public static final int DUNYA = -200;
	/** Oyuncu şampiyon durumları yenilenir ({@code MacTemizligi}). */
	public static final int OYUNCU = -100;
	public static final int NORMAL = 0;
	/** En sonda: istemcilerdeki görseller. */
	public static final int SON = 1000;

	record Kayit(String ad, int sira, int no, Is macBasi, Is macSonu, Is sunucuDur) {
		Is is(Evre e) {
			return switch (e) {
				case MAC_BASI -> macBasi;
				case MAC_SONU -> macSonu;
				case SUNUCU_DUR -> sunucuDur;
			};
		}
	}

	record Kanca(String ad, Runnable varsayilan) {}

	private static final List<Kayit> KAYITLAR = new CopyOnWriteArrayList<>();
	private static final List<Kanca> KANCALAR = new CopyOnWriteArrayList<>();
	private static boolean kuruldu;
	private static int sayac;

	/** Mac.init çağırır (sınıf yüklenmeden de kayıt yapılabilir; olay bir kez kaydedilir). */
	public static synchronized void init() {
		if (kuruldu) return;
		kuruldu = true;
		ServerLifecycleEvents.SERVER_STOPPING.register(MacDurumu::sunucuDur);
	}

	// --- Kayıt ---------------------------------------------------------------------------------------------------------

	/** Her evre için ayrı iş; {@code null} = o evrede bir şey yapma. */
	public static void kaydet(String ad, Is macBasi, Is macSonu, Is sunucuDur) {
		kaydet(ad, NORMAL, macBasi, macSonu, sunucuDur);
	}

	public static synchronized void kaydet(String ad, int sira, Is macBasi, Is macSonu, Is sunucuDur) {
		KAYITLAR.removeIf(k -> k.ad.equals(ad)); // aynı ad iki kez (sınıf yeniden yüklenmez ama init iki kez çağrılabilir)
		KAYITLAR.add(new Kayit(ad, sira, sayac++, macBasi, macSonu, sunucuDur));
	}

	/** Aynı sıfırlama maç başı, maç sonu ve sunucu duruşunda. */
	public static void kaydet(String ad, Runnable sifirla) {
		Is is = b -> sifirla.run();
		kaydet(ad, NORMAL, is, is, is);
	}

	/** Test kancası: testten önce {@code varsayilan} çalışır (alanı varsayılan değerine döndürür). */
	public static synchronized void kanca(String ad, Runnable varsayilan) {
		KANCALAR.removeIf(k -> k.ad.equals(ad));
		KANCALAR.add(new Kanca(ad, varsayilan));
	}

	/** Kaydı kaldırır (testler). */
	public static void sil(String ad) {
		KAYITLAR.removeIf(k -> k.ad.equals(ad));
	}

	/** Yalnız sunucu duruşunda (dünya değişince) sıfırlanan durum. */
	public static void sunucuDurunca(String ad, Runnable sifirla) {
		kaydet(ad, NORMAL, null, null, b -> sifirla.run());
	}

	// --- Evreler -------------------------------------------------------------------------------------------------------

	public static void macBasi(MinecraftServer server, List<ServerPlayer> oyuncular) {
		calistir(new Baglam(Evre.MAC_BASI, server, List.copyOf(oyuncular)));
	}

	public static void macSonu(MinecraftServer server, List<ServerPlayer> oyuncular) {
		calistir(new Baglam(Evre.MAC_SONU, server, List.copyOf(oyuncular)));
	}

	public static void sunucuDur(MinecraftServer server) {
		calistir(new Baglam(Evre.SUNUCU_DUR, server, List.of()));
	}

	/** Test koşucusu: her testten önce bütün test kancaları varsayılana. */
	public static void kancalariSifirla() {
		for (Kanca k : KANCALAR) {
			try {
				k.varsayilan.run();
			} catch (RuntimeException e) {
				Sampiyonlar.LOGGER.error("Test kancası sıfırlanamadı: {}", k.ad, e);
			}
		}
	}

	private static void calistir(Baglam b) {
		List<Kayit> sirali = new ArrayList<>(KAYITLAR);
		sirali.sort(Comparator.comparingInt(Kayit::sira).thenComparingInt(Kayit::no));
		for (Kayit k : sirali) {
			Is is = k.is(b.evre);
			if (is == null) continue;
			try {
				is.calistir(b);
			} catch (RuntimeException e) {
				Sampiyonlar.LOGGER.error("Sıfırlama defteri: {} ({}) hata verdi", k.ad, b.evre, e);
			}
		}
	}

	// --- Sorgu (testler, rapor) ---------------------------------------------------------------------------------------

	/** Kayıtlı adlar, çalışma sırasıyla. */
	public static List<String> kayitlar() {
		List<Kayit> sirali = new ArrayList<>(KAYITLAR);
		sirali.sort(Comparator.comparingInt(Kayit::sira).thenComparingInt(Kayit::no));
		return sirali.stream().map(Kayit::ad).toList();
	}

	public static List<String> kancalar() {
		return KANCALAR.stream().map(Kanca::ad).toList();
	}
}

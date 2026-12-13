package com.kuzencraft.sampiyonlar.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * İstemci görünüm tercihleri ({@code config/sampiyonlar-gorunum.json}; Ar-Ge 27 savaş okunabilirliği). Çizim kodu değerleri
 * {@code GorunumAyari.get().alan} ile okur; ayar ekranı ve kaydetme bu sınıfın sahibinindir (Ar-Ge 27 oturum C).
 * Varsayılanlar kullanıcının 12.12.2026 kararlarıdır ({@code docs/arge/27_savas_okunabilirligi_teshis.md} §3).
 */
public final class GorunumAyari {
	/** Baş üstü çubuğun üstündeki ad. */
	public enum Ad {
		YOK,
		SAMPIYON,
		SAMPIYON_VE_OYUNCU
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static GorunumAyari ornek;

	/** Bütün yetenek efektlerinin yoğunluğu (0,3–1): ikincil süsleri ve dolguyu kısar, biçim/kenar çizgisi kalır. */
	public float efektYogunlugu = 1F;
	/**
	 * Dost efektlerinin yoğunluğu (0,3–1). Varsayılan 1: kullanıcı dostun kitle kontrolünü ve hasarını görmek istiyor
	 * (giriş zamanlaması); sönükleştirme isteyen oyuncu buradan kısar. Düşman ve kendi efektlerim hep tam.
	 */
	public float dostEfektYogunlugu = 1F;
	/** Yer alanlarının kenarı takım rengiyle (dost mavi, düşman kırmızı) çizilsin. */
	public boolean alanKenariTakimRengi = true;
	/** Yön atışı mermisinin halkası ve ışının kenar şeridi takım rengiyle (alan kenarından bağımsız). */
	public boolean mermiIsinIsareti = true;
	/** Kameraya çok yakın dost şampiyon ve dost minyon yarı saydam (düşman hep katı). */
	public boolean yakinDostSaydam = true;
	/** Baş üstü ad: varsayılan yalnız şampiyon adı. */
	public Ad ad = Ad.SAMPIYON;
	/** Uçan hasar / iyileşme sayıları. */
	public boolean savasYazilari = true;
	/** Hasar alınca ekran kenarında kırmızı parlama. */
	public boolean hasarKenarUyarisi = true;
	/** Can azken ekran kenarında kalıcı uyarı. */
	public boolean dusukCanUyarisi = true;
	/** Sıradaki mermi özel son mermiyken (Dört Kurşun'un 4. kurşunu) ekranın iki yanında hafif kırmızı. */
	public boolean sonMermiUyarisi = true;
	/** Kitle kontrolü altındayken ekran ortasında ikon + süre. */
	public boolean kkOrtaGosterge = true;
	/** Hasarın geldiği yönü gösteren ok (yalnız görünen kaynak için). */
	public boolean hasarYonu = true;
	/** Son vuruş göstergesi: bir düz vuruşumla ölecek minyonun can çubuğu beyaz (LoL Last Hit Assist). */
	public boolean sonVurusGostergesi = true;
	/** Renk körü paleti: düşman kırmızı yerine turuncu, takım ayrımı renge ek olarak biçimle de verilir. */
	public boolean renkKoru;

	private static Path dosya() {
		return FabricLoader.getInstance().getConfigDir().resolve("sampiyonlar-gorunum.json");
	}

	public static synchronized GorunumAyari get() {
		if (ornek == null) yukle();
		return ornek;
	}

	/** Diskten okur (yoksa ya da bozuksa varsayılanlar). */
	public static synchronized void yukle() {
		GorunumAyari a = new GorunumAyari();
		Path p = dosya();
		if (!Files.exists(p)) eskiTercihler(a, FabricLoader.getInstance().getConfigDir().resolve("sampiyonlar_savas_sayilari.txt"));
		if (Files.exists(p)) {
			try {
				GorunumAyari okunan = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), GorunumAyari.class);
				if (okunan != null) a = okunan;
			} catch (IOException | RuntimeException e) {
				Sampiyonlar.LOGGER.warn("Görünüm ayarları okunamadı, varsayılanlar kullanılıyor: {}", e.toString());
				a = new GorunumAyari();
			}
		}
		a.duzelt();
		ornek = a;
	}

	/**
	 * İlk yükleme (json yok): eski ayrı dosyalardaki tercihler aktarılır. {@code config/sampiyonlar_savas_sayilari.txt}
	 * "0" diyorsa uçan savaş sayıları kapalı başlar (eski dosyaya dokunulmaz). Testler başka yolla çağırır.
	 */
	public static void eskiTercihler(GorunumAyari a, Path eski) {
		try {
			if (Files.exists(eski) && "0".equals(Files.readString(eski, StandardCharsets.UTF_8).trim())) a.savasYazilari = false;
		} catch (IOException | RuntimeException e) {
			Sampiyonlar.LOGGER.warn("Eski savaş sayısı ayarı okunamadı: {}", e.toString());
		}
	}

	public static synchronized void kaydet() {
		GorunumAyari a = get();
		a.duzelt();
		try {
			Files.createDirectories(dosya().getParent());
			Files.writeString(dosya(), GSON.toJson(a), StandardCharsets.UTF_8);
		} catch (IOException e) {
			Sampiyonlar.LOGGER.warn("Görünüm ayarları yazılamadı: {}", e.toString());
		}
	}

	/** Testler: diske dokunmadan varsayılanlara döner. */
	public static synchronized void varsayilan() {
		ornek = new GorunumAyari();
	}

	private void duzelt() {
		efektYogunlugu = sinirla(efektYogunlugu);
		dostEfektYogunlugu = sinirla(dostEfektYogunlugu);
		if (ad == null) ad = Ad.SAMPIYON;
	}

	private static float sinirla(float v) {
		return Float.isNaN(v) ? 1F : Math.max(0.3F, Math.min(1F, v));
	}
}

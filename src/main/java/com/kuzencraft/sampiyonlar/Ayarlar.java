package com.kuzencraft.sampiyonlar;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Denge ayarları: {@code config/sampiyonlar.json}. Sunucu tarafında okunur; derlemeden denge yapılabilir.
 * Oyunda {@code /sampiyon ayar yenile} (op) ile dosyadan tekrar yüklenir.
 *
 * <pre>
 * {
 *   "hasarCarpani": 1.0,        // tüm yetenek hasarları
 *   "pvpHasarCarpani": 0.7,     // oyunculara karşı ek çarpan (yaratıklara değil)
 *   "beklemeCarpani": 1.0,      // tüm bekleme süreleri
 *   "sampiyonlar": {            // şampiyon başına (isteğe bağlı)
 *     "kara_buyucu": { "hasar": 0.9, "bekleme": 1.1 }
 *   }
 * }
 * </pre>
 */
public final class Ayarlar {
	public double hasarCarpani = 1.0;
	public double pvpHasarCarpani = 1.0;    // LoL değerleri zaten dengeli: 1.0
	public int ayarSurumu = 4;
	public double beklemeCarpani = 1.0;
	// --- Sihirdar Vadisi maçı ---
	public int macHedefOldurme = 0;         // >0 ise bu kadar öldürmeye ulaşan takım da kazanır (0 = sadece nexus)
	public int macYasakSuresi = 30;         // seçimden önceki yasaklama (sn; 0 = yasak yok)
	public int macYasakEnAzOyuncu = 2;      // yasaklama ancak bu kadar katılımcı varsa (tek başına denemede yok)
	// Nexus canı ve yeniden doğma süresi LoL değerleriyle json'da: lol/yapilar.json → nexus, lol/mac.json → dogma (Ar-Ge 15 F4/F5)
	public double macFiskiyeYaricap = 7;    // üs fıskiyesi (iyileştirme / düşmana hasar) yarıçapı
	public int macEnAzOyuncu = 1;           // /vadi baslat için en az katılımcı
	// Kum havuzu denemesi (LoL'de yok, varsayılan kapalı): maç dışında ölen antrenman kuklası rakip şampiyon ölümü sayılır;
	// ölüme bağlı şampiyon pasifleri kuklayla denenebilir (Viego: kukla rastgele bir şampiyonun hortlağını bırakır)
	public boolean kuklaOlumPasifleri = false;
	public Map<String, SampiyonAyari> sampiyonlar = new LinkedHashMap<>();

	public static final class SampiyonAyari {
		public double hasar = 1.0;
		public double bekleme = 1.0;
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Ayarlar aktif = new Ayarlar();

	public static Ayarlar get() {
		return aktif;
	}

	private static Path dosya() {
		return FabricLoader.getInstance().getConfigDir().resolve("sampiyonlar.json");
	}

	/** Dosyayı okur; yoksa varsayılanlarla oluşturur. @return hata mesajı ya da null */
	public static String yukle() {
		Path p = dosya();
		try {
			if (Files.notExists(p)) {
				Ayarlar varsayilan = new Ayarlar();
				try (Writer w = Files.newBufferedWriter(p, StandardCharsets.UTF_8)) {
					GSON.toJson(varsayilan, w);
				}
				aktif = varsayilan;
				return null;
			}
			try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
				Ayarlar okunan = GSON.fromJson(r, Ayarlar.class);
				if (okunan == null) okunan = new Ayarlar();
				if (okunan.sampiyonlar == null) okunan.sampiyonlar = new LinkedHashMap<>();
				if (okunan.ayarSurumu < 4) {
					// Sürüm 4: seçim süresi ayarı vardı; Ar-Ge 23 A12'den beri süreler lol/mac.json'da (alan kaldırıldı)
					if (okunan.ayarSurumu < 2) {
						// LoL değerlerine geçiş: eski küçük-sayı dengesi için konan çarpanlar artık gerekmiyor
						okunan.pvpHasarCarpani = 1.0;
					}
					// Sürüm 3: zamanla gelen TP (macPasifTp) kaldırıldı; dosya yeniden yazılınca o satır silinir
					okunan.ayarSurumu = 4;
					try (Writer w = Files.newBufferedWriter(p, StandardCharsets.UTF_8)) {
						GSON.toJson(okunan, w);
					}
				}
				aktif = okunan;
			}
			return null;
		} catch (IOException | RuntimeException e) {
			Sampiyonlar.LOGGER.error("config/sampiyonlar.json okunamadı, varsayılanlar kullanılıyor", e);
			return e.getMessage();
		}
	}

	/** Bir şampiyonun yetenek hasarına uygulanacak toplam çarpan. */
	public double hasar(String sampiyon, boolean oyuncuyaKarsi) {
		SampiyonAyari s = sampiyonlar.get(sampiyon);
		return hasarCarpani * (s == null ? 1.0 : s.hasar) * (oyuncuyaKarsi ? pvpHasarCarpani : 1.0);
	}

	public double bekleme(String sampiyon) {
		SampiyonAyari s = sampiyonlar.get(sampiyon);
		return beklemeCarpani * (s == null ? 1.0 : s.bekleme);
	}

	// Testler ayarı doğrudan değiştirir (ör. macYasakSuresi = 0): her testten önce dosyadaki değerlere döner
	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("Ayarlar.aktif", Ayarlar::yukle); }
}

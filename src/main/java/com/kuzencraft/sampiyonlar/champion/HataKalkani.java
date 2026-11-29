package com.kuzencraft.sampiyonlar.champion;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Şampiyon/yetenek kodundaki bir hata sunucuyu düşürmesin: tick olaylarından çıkan istisna Minecraft'ı durdurur. Bu sınıf
 * işi çalıştırır, hata olursa <b>bir kez</b> loglar (aynı yer + aynı hata türü tekrar loglanmaz) ve oyuncunun yetenek
 * durumunu sıfırlar ({@link AbilityManager#yetenekDurumunuSifirla}: seviye/eşya/mana kalır). Maç sürer.
 * <p>Yeni bir ortak yardımcı her tick'te şampiyon kodu (geri çağrı) çalıştırıyorsa döngüsünü bununla sarsın.
 */
public final class HataKalkani {
	private static final Logger LOG = LoggerFactory.getLogger("sampiyonlar");
	private static final Set<String> LOGLANAN = ConcurrentHashMap.newKeySet();
	/** Testler için: yakalanan hata sayısı. */
	public static int yakalanan;

	private HataKalkani() {}

	/** İşi çalıştırır; hata olursa loglar ve false döner. */
	public static boolean calistir(String yer, Runnable is) {
		try {
			is.run();
			return true;
		} catch (RuntimeException | LinkageError | StackOverflowError hata) {
			logla(yer, hata);
			return false;
		}
	}

	/** Oyuncunun şampiyon kodunu çalıştırır; hata olursa loglar, oyuncunun yetenek durumunu sıfırlar, false döner. */
	public static boolean oyuncu(ServerPlayer oyuncu, String yer, Runnable is) {
		try {
			is.run();
			return true;
		} catch (RuntimeException | LinkageError | StackOverflowError hata) {
			logla(yer + " (" + oyuncu.getScoreboardName() + ")", hata);
			calistir("yetenek durumu sıfırlama", () -> AbilityManager.yetenekDurumunuSifirla(oyuncu));
			return false;
		}
	}

	private static void logla(String yer, Throwable hata) {
		yakalanan++;
		StackTraceElement[] iz = hata.getStackTrace();
		String anahtar = yer.replaceAll(" \\(.*\\)$", "") + "|" + hata.getClass().getName() + "|" + (iz.length > 0 ? iz[0] : "");
		if (LOGLANAN.add(anahtar)) {
			LOG.error("Şampiyon kodunda hata ({}); maç sürüyor (oyuncu varsa yetenek durumu sıfırlandı, yinelenen aynı hata loglanmaz)", yer, hata);
		} else {
			LOG.debug("Şampiyon kodunda yine hata ({}): {}", yer, hata.toString());
		}
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("HataKalkani.yakalanan", () -> yakalanan = 0); } // sıfırlama defteri
}

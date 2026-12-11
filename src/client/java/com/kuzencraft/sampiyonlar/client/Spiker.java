package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.network.DuyuruPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;

/**
 * Sesli spiker (Ar-Ge 25 P1): duyuru türünden satır adını bulur ({@code docs/arge/25_ekler/spiker_kayit_metni.md}) ve
 * oyunun dilinde çalar: Türkçe istemcide {@code spiker.tr.<ad>}, öbür dillerde {@code spiker.en.<ad>} ({@code sounds.json};
 * dosyalar içerik setinde {@code assets/sampiyonlar/sounds/spiker/}). Arayüz (UI) kategorisinde, konumsuz çalar: oyuncu
 * Seçenekler → Müzik ve Sesler → Arayüz ile kısar. Sesler ElevenLabs ile üretildi (yapay zekâ beyanı: docs/YAYIN.md).
 */
public final class Spiker {
	/** Testler için: son çalınan satır ({@code tr/ilk_kan} biçiminde). */
	public static volatile String sonSatir = "";
	/** Testler için: çalınan satır sayısı. */
	public static volatile int calinan;

	private Spiker() {}

	/** Oyunun dilinin spiker klasörü: Türkçe ya da İngilizce (başka diller İngilizceye düşer). */
	public static String dil(Minecraft mc) {
		String d = mc.getLanguageManager().getSelected();
		return d != null && d.startsWith("tr") ? "tr" : "en";
	}

	/** Duyurunun satırını çalar; satırı olmayan duyuruda false (çağıran eski işaret sesini çalabilir). */
	public static boolean duyuru(Minecraft mc, DuyuruPayload d, boolean dost) {
		String ad = satir(mc, d, dost);
		if (ad == null) return false;
		cal(mc, ad);
		return true;
	}

	/** Bakana göre satır adı (dosya adı; dil eki yok). */
	static String satir(Minecraft mc, DuyuruPayload d, boolean dost) {
		String ben = mc.player == null ? "" : mc.player.getScoreboardName();
		String yan = dost ? "_dost" : "_rakip";
		return switch (d.tur()) {
			case "oldurme" -> d.olduren().equals(ben) ? "oldurme_ben" : d.kurban().equals(ben) ? "oldurme_bana" : "oldurme" + yan;
			case "idam" -> d.kurban().equals(ben) ? "idam_ben" : "idam" + yan;
			case "ilk_kan", "kapatma" -> d.tur();
			case "coklu" -> "coklu_" + Math.max(2, Math.min(5, d.sayi()));
			case "seri" -> "seri_" + Math.max(3, Math.min(8, d.sayi()));
			case "ace" -> "ace" + yan;
			// sayi 1 = maçın ilk kulesi (LoL'de yalnız "ilk kule" cümlesi okunur)
			case "yapi" -> ("inhibitor".equals(d.ek()) ? "inhib" : d.sayi() == 1 ? "ilk_kule" : "kule") + yan;
			case "epik" -> d.ek().isEmpty() ? null : d.ek() + yan;
			case "spiker" -> switch (d.ek()) {
				case "mac_sonu" -> dost ? "zafer" : "bozgun";
				case "inhib_dogdu" -> "inhib_dogdu" + yan;
				case "" -> null;
				default -> d.ek();
			};
			default -> null;
		};
	}

	private static void cal(Minecraft mc, String ad) {
		String satir = dil(mc) + "/" + ad;
		sonSatir = satir;
		calinan++;
		SoundEvent s = SoundEvent.createVariableRangeEvent(Sampiyonlar.id("spiker." + dil(mc) + "." + ad));
		mc.getSoundManager().play(SimpleSoundInstance.forUI(s, 1.0F, 1.0F));
	}
}

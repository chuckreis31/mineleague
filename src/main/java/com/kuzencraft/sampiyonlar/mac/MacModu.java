package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

/**
 * Maç modu (Ar-Ge 26 aşama 4): {@link #KLASIK} (Sihirdar Vadisi kuralları) ya da {@link #ARAM} (tek koridor, rastgele şampiyon).
 * <ul>
 * <li><b>Seçili</b> mod: sunucunun bir sonraki maçının modu. Varsayılanı seçili haritanınki ({@link HaritaTanimi#mod()}: ARAM
 * haritası "aram"); {@code /vadi mod <klasik|aram>} bunu ezer (harita değişince ezme kalkar).</li>
 * <li><b>Etkin</b> mod: {@code /vadi baslat}'ta kilitlenir ({@link #macaBasla}), maç bitince klasiğe döner ({@link #macBitti}).
 * ARAM'da {@code lol/aram.json → katman} klasik blokların üstüne biner ({@link LolVeri#katmanAyarla}); ARAM'a özel kurallar
 * {@link #aram()} sorar. Klasik maçta katman yoktur: bütün okumalar klasik nesnenin kendisi (bit bit aynı).</li>
 * </ul>
 */
public enum MacModu {
	KLASIK("klasik"), ARAM("aram");

	public final String kimlik;

	MacModu(String kimlik) {
		this.kimlik = kimlik;
	}

	/** Kimlikten mod (bilinmeyen → klasik). */
	public static MacModu bul(String kimlik) {
		for (MacModu m : values()) if (m.kimlik.equals(kimlik)) return m;
		return KLASIK;
	}

	private static MacModu etkin = KLASIK;
	/** {@code /vadi mod} ezmesi (null = seçili haritanın modu) ve ezmenin yapıldığı haritanın kimliği. */
	private static MacModu ezme;
	private static String ezmeHaritasi;

	/** Sürmekte olan maçın modu (maç yokken klasik). */
	public static MacModu etkin() {
		return etkin;
	}

	/** Sürmekte olan maç ARAM mı? (ARAM'a özel kurallar bunu sorar.) */
	public static boolean aram() {
		return etkin == ARAM;
	}

	/** Bir sonraki maçın modu: {@code /vadi mod} ezmesi (aynı haritadaysa), yoksa seçili haritanın varsayılanı. */
	public static MacModu secili() {
		String harita = HaritaTanimi.hazir().kimlik();
		if (ezme != null && java.util.Objects.equals(harita, ezmeHaritasi)) return ezme;
		return bul(HaritaTanimi.hazir().mod());
	}

	/** {@code /vadi baslat}: seçili modu kilitler, ARAM'sa katmanı kurar. */
	static void macaBasla() {
		ayarla(secili());
	}

	/** Maç sonu / iptal / sunucu duruşu: klasik, katman yok. */
	static void macBitti() {
		ayarla(KLASIK);
	}

	/** Testler: etkin modu doğrudan kurar (maç başlatmadan kural okumak için). */
	public static void ayarla(MacModu m) {
		etkin = m;
		JsonObject a = LolVeri.aram();
		LolVeri.katmanAyarla(m == ARAM && a.has("katman") ? a.getAsJsonObject("katman") : null);
	}

	/** Lobiden mod seçimi ({@code /vadi mod <klasik|aram>} ile aynı kural). @return hata kodu ya da null */
	static String sec(String kimlik) {
		MacModu m = null;
		for (MacModu x : values()) if (x.kimlik.equals(kimlik)) m = x;
		if (m == null) return Ceviri.kod("sampiyonlar.lobi.gecersiz");
		if (Mac.asama() != Mac.Asama.BEKLEME) return Ceviri.kod("sampiyonlar.vadi.mod_macta");
		ezme = m;
		ezmeHaritasi = HaritaTanimi.hazir().kimlik();
		return null;
	}

	/** {@code /vadi mod}: seçili modu gösterir. */
	static int goster(CommandSourceStack k) {
		MacModu s = secili();
		k.sendSuccess(() -> Component.translatable("sampiyonlar.vadi.mod_secili", Component.translatable("sampiyonlar.mod." + s.kimlik),
				String.valueOf(HaritaTanimi.hazir().kimlik())), false);
		return 1;
	}

	/** {@code /vadi mod <klasik|aram>}: bir sonraki maçın modunu seçer (maç yokken). */
	static int komut(CommandSourceStack k, MacModu m) {
		if (Mac.asama() != Mac.Asama.BEKLEME) {
			k.sendFailure(Ceviri.coz(Ceviri.kod("sampiyonlar.vadi.mod_macta")));
			return 0;
		}
		ezme = m;
		ezmeHaritasi = HaritaTanimi.hazir().kimlik();
		k.sendSuccess(() -> Component.translatable("sampiyonlar.vadi.mod_secildi", Component.translatable("sampiyonlar.mod." + m.kimlik)), true);
		return 1;
	}

	static {
		MacDurumu.sunucuDurunca("MacModu", () -> {
			ezme = null;
			ezmeHaritasi = null;
			ayarla(KLASIK);
		});
		MacDurumu.kanca("MacModu.etkin", () -> {
			if (Mac.asama() == Mac.Asama.BEKLEME) ayarla(KLASIK);
			ezme = null;
			ezmeHaritasi = null;
		});
	}
}

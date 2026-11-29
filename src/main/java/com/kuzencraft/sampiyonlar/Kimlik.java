package com.kuzencraft.sampiyonlar;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * İçerik setinin oyuncuya görünen kimliği (Ar-Ge 20): mod adı ve yardım komutunun adı. Kaynak: içerik setindeki
 * {@code data/sampiyonlar/kimlik.json} ({@code icerik/ozgun} → Ironvale, {@code icerik/lol} → MineLeague). Dil dosyalarındaki
 * {@code {MOD}} ve {@code {KOMUT}} yer tutucularını derleme ({@code veriBirlestir}) aynı dosyadan doldurur.
 *
 * <p>İç adlar (mod kimliği {@code sampiyonlar}, dünya klasörü {@code <dünya>/mineleague}, komut çevirilerindeki Türkçe yol
 * {@code mineleague}, yardım anahtarları {@code sampiyonlar.yardim.mineleague.*}) değişmez: kayıtlar ve ayarlar bozulmasın.
 */
public final class Kimlik {
	private Kimlik() {}

	/** Komut yollarında ve yardım listesinde yardım kökünün iç (Türkçe) adı; oyuncuya {@link #komut()} görünür. */
	public static final String IC_KOK = "mineleague";

	private static final String MOD_ADI;
	private static final String KOMUT;
	private static final String KISA_KOMUT;
	/** dil -> (Türkçe kelime -> ad): komutlar.json kelimelerinin üstüne yazılır (ör. ozgun: en_us vadi -> vale). */
	private static final java.util.Map<String, java.util.Map<String, String>> KOMUT_KELIMELERI = new java.util.LinkedHashMap<>();

	static {
		String ad = "MineLeague", komut = "mineleague", kisa = "ml";
		try (InputStream in = Kimlik.class.getResourceAsStream("/data/sampiyonlar/kimlik.json")) {
			if (in != null) {
				JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
				ad = o.get("modAdi").getAsString();
				komut = o.get("komut").getAsString();
				kisa = o.get("kisaKomut").getAsString();
				if (o.has("komutKelimeleri")) {
					for (var d : o.getAsJsonObject("komutKelimeleri").entrySet()) {
						java.util.Map<String, String> m = new java.util.LinkedHashMap<>();
						d.getValue().getAsJsonObject().entrySet().forEach(e -> m.put(e.getKey(), e.getValue().getAsString()));
						KOMUT_KELIMELERI.put(d.getKey(), m);
					}
				}
			}
		} catch (Exception e) {
			Sampiyonlar.LOGGER.error("kimlik.json okunamadı", e);
		}
		MOD_ADI = ad;
		KOMUT = komut;
		KISA_KOMUT = kisa;
	}

	/** Oyuncuya görünen mod adı ("Ironvale"). */
	public static String modAdi() {
		return MOD_ADI;
	}

	/** Yardım komutunun adı ("ironvale" → /ironvale). */
	public static String komut() {
		return KOMUT;
	}

	/** Yardım komutunun kısa adı ("iv" → /iv). */
	public static String kisaKomut() {
		return KISA_KOMUT;
	}

	/** Setin komut kelimesi ayarları (dil -> Türkçe kelime -> ad); boş olabilir. */
	public static java.util.Map<String, java.util.Map<String, String>> komutKelimeleri() {
		return KOMUT_KELIMELERI;
	}

	/** Türkçe komut yolunun başındaki iç kök adını ({@link #IC_KOK}) görünen komut adıyla değiştirir. */
	public static String gorunenYol(String yol) {
		if (yol.equals(IC_KOK) || yol.startsWith(IC_KOK + " ")) return KOMUT + yol.substring(IC_KOK.length());
		return yol;
	}
}

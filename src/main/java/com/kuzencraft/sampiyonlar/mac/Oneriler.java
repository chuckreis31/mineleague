package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Önerilen eşyalar ({@code lol_degerleri.json → ekonomi.oneriler}, parça {@code lol/ekonomi/oneriler.json}): dükkânın
 * "Önerilen" sekmesi ve botların eşya dizilimi aynı veriden okur. Ortak kod (istemci de çağırır).
 */
public final class Oneriler {
	private Oneriler() {}

	/** Blokların sırası; görünen adı {@code sampiyonlar.dukkan.oneri.<blok>}. */
	public static final List<String> BLOKLAR = List.of("baslangic", "ilk", "cekirdek", "durum");
	/** Türler (görünen adı {@code sampiyonlar.dukkan.tur.<tur>}). */
	public static final List<String> TURLER = List.of("nisanci", "buyucu", "dovuscu", "tank", "destek", "orman");

	private static JsonObject veri() {
		return LolVeri.ekonomi().getAsJsonObject("oneriler");
	}

	/** Şampiyon + rol → öneri türü: json "sampiyonlar"da tür adı yazılıysa o, Orman rolü orman, değilse şampiyonun türü. */
	public static String tur(Champion c, String rol) {
		if (c != null) {
			JsonElement o = veri().getAsJsonObject("sampiyonlar").get(c.id());
			if (o != null && o.isJsonPrimitive()) return o.getAsString();
		}
		if ("orman".equals(rol)) return "orman";
		return c == null ? "dovuscu" : Botlar.tur(c);
	}

	/**
	 * Şampiyonun bu rol için kendi blokları (json "sampiyonlar" → kimlik): "diger" altında rol yazılıysa o; yoksa ana bloklar,
	 * rolleri uyuşuyorsa. Uyuşma: rol boş (rol seçilmemiş) ya da aynı; Orman ve Destek yalnız kendi rolüyle uyuşur (yavru/destek
	 * eşyaları farklı), üst/orta/alt birbiriyle uyuşur. Yoksa null (türün blokları kullanılır).
	 */
	private static JsonObject ozel(Champion c, String rol) {
		if (c == null) return null;
		JsonElement o = veri().getAsJsonObject("sampiyonlar").get(c.id());
		if (o == null || !o.isJsonObject()) return null;
		JsonObject e = o.getAsJsonObject();
		String r = rol == null ? "" : rol;
		if (!r.isEmpty() && e.has("diger") && e.getAsJsonObject("diger").has(r)) return e.getAsJsonObject("diger").getAsJsonObject(r);
		String ana = e.has("rol") ? e.get("rol").getAsString() : "";
		boolean uyusur = r.isEmpty() || ana.isEmpty() || ana.equals(r) || koridor(ana) && koridor(r);
		return uyusur ? e : null;
	}

	private static boolean koridor(String rol) {
		return rol.equals("ust") || rol.equals("orta") || rol.equals("alt");
	}

	/** Testler: şampiyonun kendi blokları olan roller (ana rol + "diger" altındakiler); özel bloğu yoksa boş. */
	public static List<String> ozelRoller(String sampiyonId) {
		List<String> l = new ArrayList<>();
		JsonElement o = veri().getAsJsonObject("sampiyonlar").get(sampiyonId);
		if (o == null || !o.isJsonObject()) return l;
		JsonObject e = o.getAsJsonObject();
		if (e.has("rol")) l.add(e.get("rol").getAsString());
		if (e.has("diger")) l.addAll(e.getAsJsonObject("diger").keySet());
		return l;
	}

	/** Bir bloğun eşyaları (şampiyona özel blok varsa o, yoksa türünki). */
	public static List<String> blok(Champion c, String rol, String blok) {
		JsonObject e = ozel(c, rol);
		if (e != null && e.has(blok)) return liste(e, blok);
		return blok(tur(c, rol), blok);
	}

	/** Türün bloğu (bilinmeyen tür → dovuscu). */
	public static List<String> blok(String tur, String blok) {
		JsonObject r = veri().getAsJsonObject("roller");
		JsonObject t = r.has(tur) ? r.getAsJsonObject(tur) : r.getAsJsonObject("dovuscu");
		return liste(t, blok);
	}

	/**
	 * Botun sırayla tamamladığı eşyalar: çekirdek + duruma göre, yuva eşyası olanlar, tek çizme, aynı sınır grubundan tek eşya
	 * ({@link DukkanKurali#sinirEngeli}), yuva sayısı kadar.
	 */
	public static List<String> botSirasi(Champion c, String rol) {
		Set<String> l = new LinkedHashSet<>();
		boolean cizme = false;
		for (String b : List.of("cekirdek", "durum")) {
			for (String id : blok(c, rol, b)) {
				JsonObject e = LolVeri.esya(id);
				if (e == null || l.size() >= Dukkan.yuvaSayisi()) continue;
				String tur = e.get("tur").getAsString();
				if (!tur.equals("efsanevi") && !tur.equals("cizme") && !tur.equals("destansi")) continue;
				if (tur.equals("cizme")) {
					if (cizme) continue;
					cizme = true;
				}
				// LoL eşya sınırı: sıradaki bir eşyayla aynı gruptan olan (ör. iki zırh delme eşyası) alınamaz; öneride seçenek
				// olarak görünür ama botun sırasına girmez
				if (DukkanKurali.sinirEngeli(id, new ArrayList<>(l), List.of()) != null) continue;
				l.add(id);
			}
		}
		return new ArrayList<>(l);
	}

	/** Testler: bütün türlerin ve şampiyona özel blokların bütün kimlikleri (esyalar.json'da olmalı). */
	public static List<String> butunKimlikler() {
		List<String> l = new ArrayList<>();
		for (var t : veri().getAsJsonObject("roller").entrySet()) {
			for (String b : BLOKLAR) l.addAll(liste(t.getValue().getAsJsonObject(), b));
		}
		for (var s : veri().getAsJsonObject("sampiyonlar").entrySet()) {
			if (!s.getValue().isJsonObject()) continue;
			JsonObject e = s.getValue().getAsJsonObject();
			for (String b : BLOKLAR) l.addAll(liste(e, b));
			if (e.has("diger")) {
				for (var d : e.getAsJsonObject("diger").entrySet()) for (String b : BLOKLAR) l.addAll(liste(d.getValue().getAsJsonObject(), b));
			}
		}
		return l;
	}

	private static List<String> liste(JsonObject o, String anahtar) {
		List<String> l = new ArrayList<>();
		if (o != null && o.has(anahtar)) for (JsonElement e : o.getAsJsonArray(anahtar)) l.add(e.getAsString());
		return l;
	}
}

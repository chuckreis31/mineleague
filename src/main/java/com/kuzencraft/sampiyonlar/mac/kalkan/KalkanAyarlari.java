package com.kuzencraft.sampiyonlar.mac.kalkan;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Vadi kalkanının sunucu durumu katmanlarının (K1) ayarları, tek kaynaktan: {@link KalkanAyari} ({@code kalkan.json} +
 * {@code config/sampiyonlar-kalkan.json}). Katmanlar {@code katmanlar.esya/ekYuvalar/statlar/etkiler}; izin listesi
 * {@code sunucu.izinliAdAlanlari} (ad alanıyla, mod adına göre değil): {@code sampiyonlar} her zaman serbest, {@code minecraft}
 * kuralları {@link StatArindirma} ve {@link EtkiKalkani}'nda. Mixin kapıları sık çağırır: türetilen kümeler etkin ayar nesnesi
 * değişene dek önbellekte.
 */
public final class KalkanAyarlari {
	private KalkanAyarlari() {}

	private static volatile Onbellek onbellek;

	private record Onbellek(KalkanAyari kaynak, Set<String> izinli, Set<String> vanilya) {}

	private static Onbellek onbellek() {
		KalkanAyari a = KalkanAyari.aktif();
		Onbellek o = onbellek;
		if (o != null && o.kaynak == a) return o;
		JsonObject sv = a.sunucu();
		o = new Onbellek(a, liste(sv.get("izinliAdAlanlari"), Set.of()),
				liste(sv.get("macVanilyaEtkileri"), Set.of("invisibility", "mining_fatigue", "slowness", "speed")));
		onbellek = o;
		return o;
	}

	private static Set<String> liste(JsonElement e, Set<String> varsayilan) {
		if (!(e instanceof JsonArray a)) return varsayilan;
		Set<String> s = new LinkedHashSet<>();
		for (JsonElement x : a) if (x.isJsonPrimitive() && x.getAsJsonPrimitive().isString()) s.add(x.getAsString().trim());
		return Set.copyOf(s);
	}

	/** Eşya kasası (envanter, zırh, ikinci el, imleç, zanaat ızgarası). Kapalıysa envantere dokunulmaz. */
	public static boolean esyaKasasi() {
		return KalkanAyari.katman(KalkanAyari.ESYA);
	}

	/** Ek yuva modları (Trinkets, Accessories; yüklüyse) kasaya. */
	public static boolean ekYuvalar() {
		return esyaKasasi() && KalkanAyari.katman(KalkanAyari.EK_YUVALAR);
	}

	/** Yabancı değiştiricileri saklayıp kaldırma, tabanları varsayılana çekme, maçta yabancı değiştirici engeli. */
	public static boolean statArindirma() {
		return KalkanAyari.katman(KalkanAyari.STATLAR);
	}

	/** Girişte yabancı etkileri kaldırma, maçta yabancı etki engeli. */
	public static boolean etkiler() {
		return KalkanAyari.katman(KalkanAyari.ETKILER);
	}

	/** Kalkana girişte silinmeyen vanilya etkileri (yol: {@code speed}...). */
	public static Set<String> macVanilyaEtkileri() {
		return onbellek().vanilya();
	}

	/** Kalkan altında bu ad alanının değiştiricisi/etkisi serbest mi (minecraft kuralı ayrı)? */
	public static boolean modSerbest(String adAlani) {
		return Sampiyonlar.MOD_ID.equals(adAlani) || onbellek().izinli().contains(adAlani);
	}
}

package com.kuzencraft.sampiyonlar;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * lol_degerleri.json'daki görünen adların (eşya, sihirdar büyüsü, ejderha) oyuncunun dilindeki hâli.
 * json'daki "ad"/"aciklama" Türkçenin kaynağıdır: {@code python araclar/ceviri_json.py} bunları tr_tr parçalarına
 * ({@code src/main/veri/lang/tr_tr/}) aktarır, İngilizcesi {@code en_us/} altındaki aynı adlı parçaya elle yazılır
 * (derleme ikisini tr_tr.json/en_us.json yapar). Anahtar dil dosyasında yoksa json'daki Türkçe metin görünür.
 * İstemcide String gerekiyorsa {@code .getString()} (istemcinin dilinde çözülür).
 */
public final class Ceviri {
	private Ceviri() {}

	public static MutableComponent esyaAdi(String id) {
		return metin("sampiyonlar.esya." + id, LolVeri.esya(id), "ad");
	}

	public static MutableComponent esyaAciklamasi(String id) {
		return metin("sampiyonlar.esya." + id + ".aciklama", LolVeri.esya(id), "aciklama");
	}

	/** Rün (stat/Runler): ad ve açıklama; ağaç ve stat parçası adları. */
	public static MutableComponent runAdi(String id) {
		return metin("sampiyonlar.run." + id, com.kuzencraft.sampiyonlar.stat.Runler.run(id), "ad");
	}

	public static MutableComponent runAciklamasi(String id) {
		return metin("sampiyonlar.run." + id + ".aciklama", com.kuzencraft.sampiyonlar.stat.Runler.run(id), "aciklama");
	}

	public static MutableComponent runAgaciAdi(String id) {
		return metin("sampiyonlar.run_agac." + id, com.kuzencraft.sampiyonlar.stat.Runler.agacVerisi(id), "ad");
	}

	public static MutableComponent parcaAdi(String id) {
		return metin("sampiyonlar.run_parca." + id, com.kuzencraft.sampiyonlar.stat.Runler.parca(id), "ad");
	}

	public static MutableComponent parcaAciklamasi(String id) {
		return metin("sampiyonlar.run_parca." + id + ".aciklama", com.kuzencraft.sampiyonlar.stat.Runler.parca(id), "aciklama");
	}

	public static MutableComponent buyuAdi(String id) {
		return metin("sampiyonlar.buyu." + id, buyu(id), "ad");
	}

	public static MutableComponent buyuAciklamasi(String id) {
		return metin("sampiyonlar.buyu." + id + ".aciklama", buyu(id), "aciklama");
	}

	/** Serbest Işınlanma gibi büyünün dönüşmüş adı. */
	public static MutableComponent serbestBuyuAdi(String id) {
		JsonObject b = buyu(id);
		return metin("sampiyonlar.buyu." + id + ".serbest", b == null ? null : b.getAsJsonObject("serbest"), "ad");
	}

	public static MutableComponent ejderAdi(String tur) {
		return metin("sampiyonlar.ejder." + tur, ejder(tur), "ad");
	}

	public static MutableComponent ejderAciklamasi(String tur) {
		return metin("sampiyonlar.ejder." + tur + ".aciklama", ejder(tur), "aciklama");
	}

	// --- Şampiyonlar: Türkçenin kaynağı şampiyon sınıfındaki ad()/rol()/yetenekAdlari()/... (ceviri_json.py aktarır) ---

	public static MutableComponent sampiyonAdi(com.kuzencraft.sampiyonlar.champion.Champion c) {
		return yedekli("sampiyonlar.sampiyon." + c.id(), c.ad());
	}

	/** id'den şampiyon adı (bilinmeyen id ise id). */
	public static MutableComponent sampiyonAdi(String id) {
		var c = com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get(id);
		return c == null ? Component.literal(id) : sampiyonAdi(c);
	}

	public static MutableComponent rol(com.kuzencraft.sampiyonlar.champion.Champion c) {
		return yedekli("sampiyonlar.sampiyon." + c.id() + ".rol", c.rol());
	}

	public static MutableComponent yetenekAdi(com.kuzencraft.sampiyonlar.champion.Champion c, int slot) {
		return yedekli("sampiyonlar.sampiyon." + c.id() + ".yetenek." + slot, c.yetenekAdlari()[slot]);
	}

	public static MutableComponent yetenekAciklamasi(com.kuzencraft.sampiyonlar.champion.Champion c, int slot) {
		return yedekli("sampiyonlar.sampiyon." + c.id() + ".yetenek." + slot + ".aciklama", c.yetenekAciklamalari()[slot]);
	}

	/** Pasif adı (pasifi yoksa null). */
	public static MutableComponent pasifAdi(com.kuzencraft.sampiyonlar.champion.Champion c) {
		String[] p = c.pasif();
		return p == null ? null : yedekli("sampiyonlar.sampiyon." + c.id() + ".pasif", p[0]);
	}

	public static MutableComponent pasifAciklamasi(com.kuzencraft.sampiyonlar.champion.Champion c) {
		String[] p = c.pasif();
		return p == null ? null : yedekli("sampiyonlar.sampiyon." + c.id() + ".pasif.aciklama", p[1]);
	}

	/** Yetenek adları virgülle ("Takla, Gümüş Oklar, ..."). */
	public static MutableComponent yetenekAdlari(com.kuzencraft.sampiyonlar.champion.Champion c) {
		MutableComponent m = Component.empty();
		for (int i = 0; i < c.yetenekAdlari().length; i++) {
			if (i > 0) m.append(", ");
			m.append(yetenekAdi(c, i));
		}
		return m;
	}

	/**
	 * Yalnız istemcide çağrılan (ör. HUD etiketi) ortak koddan oyuncunun dilinde metin. Sunucuda çağırma: sunucunun
	 * dili kullanılır; sunucu mesajı için Component.translatable gönder.
	 */
	public static String istemcide(String anahtar, Object... args) {
		return Component.translatable(anahtar, args).getString();
	}

	// --- String dönen ret/hata mesajları (ör. Dukkan.satinAl): imzayı bozmadan çevrilebilir mesaj ---

	private static final String KOD = "#";
	private static final String AYRAC = "\u001F";
	private static final String REF = "@t:";

	/**
	 * Çevrilebilir mesaj kodu: String dönen kontrol metotları ("hata ya da null") bunu döndürür, gösteren yer
	 * {@link #coz} ile oyuncunun dilinde Component yapar. Argümanlar String'e çevrilir; çevrilecek ad için {@link #ref}.
	 */
	public static String kod(String anahtar, Object... args) {
		StringBuilder sb = new StringBuilder(KOD).append(anahtar);
		for (Object a : args) sb.append(AYRAC).append(a);
		return sb.toString();
	}

	/** {@link #kod} argümanı olarak başka bir çeviri anahtarı (alıcının dilinde çözülür). */
	public static String ref(String anahtar) {
		return REF + anahtar;
	}

	/** {@link #kod} argümanı olarak şampiyon adı. */
	public static String sampiyon(com.kuzencraft.sampiyonlar.champion.Champion c) {
		return ref("sampiyonlar.sampiyon." + c.id());
	}

	/** {@link #kod} ile üretilmiş mesajı (ya da düz metni) Component yapar; null → null. */
	public static MutableComponent coz(String mesaj) {
		if (mesaj == null) return null;
		if (!mesaj.startsWith(KOD)) return Component.literal(mesaj);
		String[] p = mesaj.substring(KOD.length()).split(AYRAC, -1);
		Object[] args = new Object[p.length - 1];
		for (int i = 1; i < p.length; i++) args[i - 1] = p[i].startsWith(REF) ? Component.translatable(p[i].substring(REF.length())) : p[i];
		return Component.translatable(p[0], args);
	}

	/** Eşyanın etkin özelliğinin adı (json "aktif.ad"). */
	public static MutableComponent aktifAdi(String id) {
		JsonObject e = LolVeri.esya(id);
		return metin("sampiyonlar.esya." + id + ".aktif", e == null ? null : e.getAsJsonObject("aktif"), "ad");
	}

	private static MutableComponent yedekli(String anahtar, String turkce) {
		return Component.translatableWithFallback(anahtar, turkce.replace("%", "%%"));
	}

	private static JsonObject buyu(String id) {
		JsonObject b = LolVeri.sihirdarBuyuleri().getAsJsonObject("buyuler");
		return b == null ? null : b.getAsJsonObject(id);
	}

	private static JsonObject ejder(String tur) {
		JsonObject e = LolVeri.epik().getAsJsonObject("ejder");
		JsonObject t = e == null ? null : e.getAsJsonObject("turler");
		return t == null ? null : t.getAsJsonObject(tur);
	}

	/** Çeviri anahtarı; dil dosyasında yoksa json alanı (yoksa id) görünür. */
	private static MutableComponent metin(String anahtar, JsonObject kaynak, String alan) {
		String yedek = kaynak != null && kaynak.has(alan) ? kaynak.get(alan).getAsString() : anahtar;
		return Component.translatableWithFallback(anahtar, yedek.replace("%", "%%"));
	}
}

package com.kuzencraft.sampiyonlar.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Oyuncunun özel eşya setleri ({@code config/sampiyonlar-esya-setleri.json}): şampiyona ya da tümüne ({@code "*"})
 * bağlı adlandırılmış eşya blokları. Geçersiz ya da dükkânda satılmayan eşyalar yüklemede ve kayıtta süzülür.
 */
public final class EsyaSetleri {
	public static final String TUM_SAMPIYONLAR = "*";
	public static final int AD_SINIRI = 40;

	public record Blok(String ad, List<String> esyalar) {
		public Blok {
			ad = ad == null ? "" : ad.trim();
			if (ad.length() > AD_SINIRI) ad = ad.substring(0, AD_SINIRI);
			esyalar = esyalar == null ? List.of() : List.copyOf(esyalar);
		}
	}

	public record SetKaydi(String id, String ad, String sampiyon, List<Blok> bloklar) {
		public SetKaydi {
			id = id == null || id.isBlank() ? UUID.randomUUID().toString() : id;
			ad = ad == null ? "" : ad.trim();
			if (ad.length() > AD_SINIRI) ad = ad.substring(0, AD_SINIRI);
			sampiyon = sampiyon == null || sampiyon.isBlank() ? TUM_SAMPIYONLAR : sampiyon.trim();
			bloklar = bloklar == null ? List.of() : List.copyOf(bloklar);
		}
	}

	private static final class Dosya {
		List<SetKaydi> setler = new ArrayList<>();
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static List<SetKaydi> kayitlar;

	private EsyaSetleri() {}

	public static Path dosya() {
		return FabricLoader.getInstance().getConfigDir().resolve("sampiyonlar-esya-setleri.json");
	}

	public static boolean adGecerli(String ad) {
		return ad != null && !ad.trim().isEmpty();
	}

	/** Dükkânda satılan geçerli bir eşya mı? */
	public static boolean gecerliEsya(String id) {
		if (id == null || id.isBlank()) return false;
		JsonObject e = LolVeri.esya(id);
		return e != null && !Dukkan.dukkandaYok(e);
	}

	private static SetKaydi temizle(SetKaydi s) {
		if (s == null || !adGecerli(s.ad())) return null;
		List<Blok> temizBloklar = new ArrayList<>();
		if (s.bloklar() != null) {
			for (Blok b : s.bloklar()) {
				if (b == null) continue;
				List<String> gecerli = new ArrayList<>();
				if (b.esyalar() != null) {
					for (String eid : b.esyalar()) {
						if (gecerliEsya(eid)) gecerli.add(eid);
					}
				}
				String bad = adGecerli(b.ad()) ? b.ad().trim() : "Blok";
				temizBloklar.add(new Blok(bad, gecerli));
			}
		}
		return new SetKaydi(s.id(), s.ad().trim(), s.sampiyon(), temizBloklar);
	}

	public static synchronized void yukle() {
		List<SetKaydi> liste = new ArrayList<>();
		Path p = dosya();
		if (Files.exists(p)) {
			try {
				Dosya d = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), Dosya.class);
				if (d != null && d.setler != null) {
					for (SetKaydi s : d.setler) {
						SetKaydi t = temizle(s);
						if (t != null) liste.add(t);
					}
				}
			} catch (Exception e) {
				Sampiyonlar.LOGGER.warn("Eşya setleri okunamadı: {}", e.toString());
			}
		}
		kayitlar = liste;
	}

	public static synchronized void kaydet() {
		if (kayitlar == null) return;
		Dosya d = new Dosya();
		d.setler = new ArrayList<>(kayitlar);
		try {
			Path p = dosya();
			Files.createDirectories(p.getParent());
			Files.writeString(p, GSON.toJson(d), StandardCharsets.UTF_8);
		} catch (IOException e) {
			Sampiyonlar.LOGGER.warn("Eşya setleri yazılamadı: {}", e.toString());
		}
	}

	private static synchronized List<SetKaydi> liste() {
		if (kayitlar == null) yukle();
		return kayitlar;
	}

	public static synchronized List<SetKaydi> tumu() {
		return List.copyOf(liste());
	}

	/** Bu şampiyona özel setler önce, ardından tüm şampiyonlara ("*") ait setler. */
	public static synchronized List<SetKaydi> sampiyonIcin(String sampiyonId) {
		List<SetKaydi> ozel = new ArrayList<>(), genel = new ArrayList<>();
		for (SetKaydi s : liste()) {
			if (sampiyonId != null && !sampiyonId.isEmpty() && sampiyonId.equals(s.sampiyon())) ozel.add(s);
			else if (TUM_SAMPIYONLAR.equals(s.sampiyon())) genel.add(s);
		}
		ozel.addAll(genel);
		return List.copyOf(ozel);
	}

	public static synchronized SetKaydi bul(String id) {
		if (id == null) return null;
		for (SetKaydi s : liste()) if (s.id().equals(id)) return s;
		return null;
	}

	/** Yeni set ekler ve diske yazar; ad geçersizse null döner. */
	public static synchronized SetKaydi ekle(String ad, String sampiyon, List<Blok> bloklar) {
		SetKaydi t = temizle(new SetKaydi(UUID.randomUUID().toString(), ad, sampiyon, bloklar));
		if (t == null) return null;
		liste().add(t);
		kaydet();
		return t;
	}

	/** Var olan seti günceller (yoksa ekler) ve diske yazar. */
	public static synchronized SetKaydi guncelle(SetKaydi kayit) {
		SetKaydi t = temizle(kayit);
		if (t == null) return null;
		List<SetKaydi> l = liste();
		for (int i = 0; i < l.size(); i++) {
			if (l.get(i).id().equals(t.id())) {
				l.set(i, t);
				kaydet();
				return t;
			}
		}
		l.add(t);
		kaydet();
		return t;
	}

	public static synchronized boolean sil(String id) {
		if (id == null) return false;
		boolean silindi = liste().removeIf(s -> s.id().equals(id));
		if (silindi) kaydet();
		return silindi;
	}

	/** Testler için: bellekteki listeyi temizler (isteğe bağlı olarak dosyayı da sıfırlar). */
	public static synchronized void temizleTest(boolean diskSil) {
		kayitlar = new ArrayList<>();
		if (diskSil) {
			try {
				Files.deleteIfExists(dosya());
			} catch (IOException ignored) {}
		}
	}
}

package com.kuzencraft.sampiyonlar.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import net.fabricmc.loader.api.FabricLoader;

/**
 * İstemci atış tercihleri ({@code config/sampiyonlar-atis.json}): 4 yetenek (0..3) ve 2 sihirdar büyüsü (0..1) için
 * yuva başına Hızlı / Göstergeli / Normal atış modu ile "Yalnız şampiyonları hedefle" basılı tutma tercihi.
 * Aynı dosyada skor tablosu tercihi de durur ({@link #tabFareSerbest}): ayar ekranı tektir ({@link AtisAyarEkrani}).
 */
public final class AtisAyari {
	public enum Mod {
		HIZLI("hizli"),
		GOSTERGELI("gostergeli"),
		NORMAL("normal");

		public final String anahtar;

		Mod(String anahtar) {
			this.anahtar = anahtar;
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static AtisAyari ornek;

	public Mod[] yetenek = {Mod.GOSTERGELI, Mod.GOSTERGELI, Mod.GOSTERGELI, Mod.GOSTERGELI};
	public Mod[] buyu = {Mod.GOSTERGELI, Mod.GOSTERGELI};
	public boolean yalnizSampiyonBasiliTut;
	/**
	 * Skor tablosu (Tab) basılıyken fare: {@code true} = imleç serbest, satıra tıklanır (kamera dönmez, saldırı tıklaması gitmez);
	 * {@code false} = kamera serbest, tabloya tıklamak için imleç tuşu ({@code SampiyonlarClient.TABLO_IMLEC_TUSU}) basılı tutulur.
	 */
	public boolean tabFareSerbest = true;

	private static Path dosya() {
		return FabricLoader.getInstance().getConfigDir().resolve("sampiyonlar-atis.json");
	}

	public static synchronized AtisAyari get() {
		if (ornek == null) yukle();
		return ornek;
	}

	/** Diskten okur (yoksa ya da bozuksa varsayılan göstergeli ayarlar). */
	public static synchronized void yukle() {
		AtisAyari a = new AtisAyari();
		Path p = dosya();
		if (Files.exists(p)) {
			try {
				AtisAyari okunan = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), AtisAyari.class);
				if (okunan != null) {
					a.yetenek = duzelt(okunan.yetenek, 4);
					a.buyu = duzelt(okunan.buyu, 2);
					a.yalnizSampiyonBasiliTut = okunan.yalnizSampiyonBasiliTut;
					a.tabFareSerbest = okunan.tabFareSerbest; // eski dosyada alan yoksa Gson varsayılanı (true) bırakır
				}
			} catch (Exception e) {
				Sampiyonlar.LOGGER.warn("Atış ayarları okunamadı, varsayılana dönülüyor: {}", e.toString());
			}
		}
		ornek = a;
	}

	private static Mod[] duzelt(Mod[] dizi, int boy) {
		Mod[] r = new Mod[boy];
		Arrays.fill(r, Mod.GOSTERGELI);
		if (dizi != null) {
			for (int i = 0; i < Math.min(boy, dizi.length); i++) {
				if (dizi[i] != null) r[i] = dizi[i];
			}
		}
		return r;
	}

	/** Geçerli ayarları {@code config/sampiyonlar-atis.json} dosyasına yazar. */
	public synchronized void kaydet() {
		try {
			Path p = dosya();
			Files.createDirectories(p.getParent());
			Files.writeString(p, GSON.toJson(this), StandardCharsets.UTF_8);
		} catch (IOException e) {
			Sampiyonlar.LOGGER.warn("Atış ayarları yazılamadı: {}", e.toString());
		}
	}

	public Mod yetenekModu(int slot) {
		return slot >= 0 && slot < yetenek.length && yetenek[slot] != null ? yetenek[slot] : Mod.GOSTERGELI;
	}

	public Mod buyuModu(int slot) {
		return slot >= 0 && slot < buyu.length && buyu[slot] != null ? buyu[slot] : Mod.GOSTERGELI;
	}

	public void yetenekAyarla(int slot, Mod m) {
		if (slot >= 0 && slot < yetenek.length && m != null) yetenek[slot] = m;
	}

	public void buyuAyarla(int slot, Mod m) {
		if (slot >= 0 && slot < buyu.length && m != null) buyu[slot] = m;
	}

	/** Bütün yetenek ve büyü yuvalarını aynı moda ayarlar (diske yazmadan). */
	public void hepsiniAyarla(Mod m) {
		if (m == null) return;
		Arrays.fill(yetenek, m);
		Arrays.fill(buyu, m);
	}

	public boolean hepsiHizliMi() {
		for (Mod m : yetenek) if (m != Mod.HIZLI) return false;
		for (Mod m : buyu) if (m != Mod.HIZLI) return false;
		return true;
	}

	/** Testler arası bellek içi sıfırlama (disk dosyasını silmez). */
	public static synchronized void varsayilanaDon() {
		ornek = new AtisAyari();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("AtisAyari.ornek", AtisAyari::varsayilanaDon); } // sıfırlama defteri (yalnız testler)
}

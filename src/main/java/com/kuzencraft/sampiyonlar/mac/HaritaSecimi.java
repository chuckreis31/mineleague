package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.yerlesim.Insaci;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Sunucunun seçili haritası (Ar-Ge 26 §2): maç, kurulum ({@code /vadi kur onay}), {@code /vadi git} ve onarım bu haritayla
 * çalışır ({@link HaritaTanimi#hazir()}). Seçim dünya klasöründe {@code sampiyonlar_harita.json}'da kalır (sunucu yeniden
 * açılınca aynı harita); dosya yoksa varsayılan harita (SR). Her haritanın kurulum kaydı ayrıdır ({@link VadiNoktalari#dosyaAdi}):
 * seçim değişince öbür haritanın kaydına dokunulmaz.
 * <p>
 * Seçim yalnız maç yokken ve kurulum/onarım/yerleşim sürmüyorken değişir. Gerçek dünyaya yerleşim (Ar-Ge 13) seçili
 * haritayla; gerçek dünyada başka haritanın yerleşimi varken yerleşim komutları durur ({@link #yerlesimHatasi}).
 */
public final class HaritaSecimi {
	public static final String DOSYA = "sampiyonlar_harita.json";
	/** Seçimin okunduğu dünya klasörü (dünya değişince yeniden okunur). */
	private static Path okunan;

	private HaritaSecimi() {}

	/** Dünyanın seçimini (bir kez) okur. {@link VadiNoktalari#get} her çağrıda çağırır; ucuzdur. */
	public static void yukle(MinecraftServer server) {
		Path kok = server.getWorldPath(LevelResource.ROOT);
		if (kok.equals(okunan)) return;
		okunan = kok;
		String k = null;
		Path dosya = kok.resolve(DOSYA);
		if (Files.exists(dosya)) {
			try (Reader r = Files.newBufferedReader(dosya, StandardCharsets.UTF_8)) {
				JsonObject j = JsonParser.parseReader(r).getAsJsonObject();
				if (j.has("secili")) k = j.get("secili").getAsString();
			} catch (IOException | RuntimeException e) {
				Sampiyonlar.LOGGER.error("{} okunamadı; varsayılan harita", DOSYA, e);
			}
		}
		if (k != null && !HaritaTanimi.al(k).var()) {
			Sampiyonlar.LOGGER.warn("{}: '{}' haritası bu sürümde yok; varsayılan harita", DOSYA, k);
			k = null;
		}
		HaritaTanimi.secimAyarla(k);
	}

	/** Seçili haritanın kimliği (tanım yoksa null). */
	public static String secili(MinecraftServer server) {
		yukle(server);
		return HaritaTanimi.hazir().kimlik();
	}

	/** Haritayı seçer; olmuyorsa hatanın {@link Ceviri#kod} karşılığı, olunca null. */
	public static String sec(MinecraftServer server, String kimlik) {
		yukle(server);
		HaritaTanimi t = HaritaTanimi.al(kimlik);
		if (!t.var()) return Ceviri.kod("sampiyonlar.vadi.harita_bilinmiyor", kimlik);
		if (t == HaritaTanimi.hazir()) return null;
		if (Mac.asama() != Mac.Asama.BEKLEME) return Ceviri.kod("sampiyonlar.vadi.harita_macta");
		if (VadiHaritasi.kuruluyor() || HaritaOnarim.suruyor() || Insaci.calisiyor()) return Ceviri.kod("sampiyonlar.vadi.zaten_kuruluyor");
		JsonObject j = new JsonObject();
		j.addProperty("secili", t.kimlik());
		try (Writer w = Files.newBufferedWriter(server.getWorldPath(LevelResource.ROOT).resolve(DOSYA), StandardCharsets.UTF_8)) {
			w.write(j.toString());
		} catch (IOException e) {
			Sampiyonlar.LOGGER.error("{} yazılamadı", DOSYA, e);
		}
		HaritaTanimi.secimAyarla(t.kimlik());
		com.kuzencraft.sampiyonlar.mac.yerlesim.VadiPaketi.unut(); // onarım referansı seçili haritanın paketi
		Sampiyonlar.LOGGER.info("Seçili harita: {}", t.kimlik());
		return null;
	}

	/**
	 * Gerçek dünyaya yerleşim komutları seçili haritayla çalışır; gerçek dünyada başka bir haritanın yerleşimi varsa (bir anda
	 * tek yerleşim, {@code Yerlesim} kaydı) hata kodu, yoksa null.
	 */
	public static String yerlesimHatasi(MinecraftServer server) {
		yukle(server);
		String secili = com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi.kimlik(HaritaTanimi.hazir());
		// Bekleyen (kalıpla seçilmiş) yerleşim ya da kurulmuş yerleşim: ikisi de tek; başka haritanınsa dur
		var k = com.kuzencraft.sampiyonlar.mac.yerlesim.Yerlesim.kayit(server);
		String baska = k != null && !java.util.Objects.equals(k.harita, secili) ? java.util.Objects.requireNonNullElse(k.harita, "") : null;
		if (baska == null) {
			var yer = VadiNoktalari.alanYerlesimi(server);
			if (yer != null && !java.util.Objects.equals(yer.harita(), secili)) baska = java.util.Objects.requireNonNullElse(yer.harita(), "");
		}
		if (baska == null) return null;
		return Ceviri.kod("sampiyonlar.vadi.harita_yerlesim_baska", baska.isEmpty() ? HaritaTanimi.varsayilan().kimlik() : baska);
	}

	/** {@code /vadi harita}: seçili harita ve bilinen haritalar. */
	public static int goster(CommandSourceStack kaynak) {
		String s = secili(kaynak.getServer());
		kaynak.sendSuccess(() -> Component.translatable("sampiyonlar.vadi.harita_secili", String.valueOf(s),
				String.join(", ", HaritaTanimi.kimlikler())), false);
		return 1;
	}

	/** {@code /vadi harita <kimlik>}. */
	public static int komut(CommandSourceStack kaynak, String kimlik) {
		String hata = sec(kaynak.getServer(), kimlik);
		if (hata != null) {
			kaynak.sendFailure(Ceviri.coz(hata));
			return 0;
		}
		kaynak.sendSuccess(() -> Component.translatable("sampiyonlar.vadi.harita_secildi", kimlik), true);
		return 1;
	}

	static { MacDurumu.sunucuDurunca("HaritaSecimi", () -> { okunan = null; HaritaTanimi.secimAyarla(null); }); } // sıfırlama defteri
}

package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Tuş düzeni göçü (0.30.0'da yetenekler Z/X/C/V → 1/2/3/4, derece artırma Alt → Ctrl, eşyalar 1-6 → 5-0;
 * 0.42.0'da sihirdar büyüleri G/H → F/G).
 * Minecraft atamaları {@code options.txt}'de sakladığı için eski sürümü oynamış herkes eski tuşlarda kalıyordu (kullanıcı,
 * 14 Kasım 2026). Oyun açılışında bir kez: hâlâ ESKİ VARSAYILANDA duran atamalar yeni varsayılana çekilir; oyuncunun
 * bilerek değiştirdiği atamalara dokunulmaz. Yapıldığı {@code config/sampiyonlar_tuslar.txt} ile hatırlanır.
 */
public final class TusGocu {
	private static final int SURUM = 3;

	private TusGocu() {}

	public static void uygula(Minecraft mc) {
		Path dosya = FabricLoader.getInstance().getConfigDir().resolve("sampiyonlar_tuslar.txt");
		try {
			if (Files.exists(dosya) && Integer.parseInt(Files.readString(dosya, StandardCharsets.UTF_8).trim()) >= SURUM) return;
		} catch (IOException | NumberFormatException ignored) {
			// bozuk dosya: göçü yeniden dene (yalnız eski varsayılandakileri değiştirir, zararsız)
		}
		int degisen = 0;
		String[] eskiYetenek = {"key.keyboard.z", "key.keyboard.x", "key.keyboard.c", "key.keyboard.v"};
		for (int i = 0; i < SampiyonlarClient.TUSLAR.length && i < eskiYetenek.length; i++) {
			degisen += cek(SampiyonlarClient.TUSLAR[i], eskiYetenek[i]);
		}
		degisen += cek(SampiyonlarClient.GELISTIR_TUSU, "key.keyboard.left.alt");
		for (int i = 0; i < SampiyonlarClient.ESYA_TUSLARI.length; i++) {
			degisen += cek(SampiyonlarClient.ESYA_TUSLARI[i], "key.keyboard." + (i + 1));
		}
		String[] eskiBuyu = {"key.keyboard.g", "key.keyboard.h"};
		for (int i = 0; i < SampiyonlarClient.BUYU_TUSLARI.length && i < eskiBuyu.length; i++) {
			degisen += cek(SampiyonlarClient.BUYU_TUSLARI[i], eskiBuyu[i]);
		}
		if (degisen > 0) {
			KeyMapping.resetMapping();
			mc.options.save();
			Sampiyonlar.LOGGER.info("Tuş düzeni yeni varsayılana taşındı ({} atama): yetenekler 1-4, Ctrl+tuş derece, eşyalar 5-0, büyüler F/G", degisen);
		}
		try {
			Files.writeString(dosya, String.valueOf(SURUM), StandardCharsets.UTF_8);
		} catch (IOException e) {
			Sampiyonlar.LOGGER.warn("sampiyonlar_tuslar.txt yazılamadı", e);
		}
	}

	private static int cek(KeyMapping k, String eski) {
		if (!eski.equals(k.saveString()) || k.isDefault()) return 0;
		k.setKey(k.getDefaultKey());
		return 1;
	}
}

package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

/**
 * Modun bir paketindeki sınıfları bulur (liste dosyası tutmamak için): {@link ChampionRegistry} şampiyonları, istemcide
 * {@code client.efekt.Stiller} stil çizicilerini bununla toplar. Geliştirmede sınıf klasörlerine, oyunda jar'a bakar.
 */
public final class PaketTarama {
	private PaketTarama() {}

	/** Paketin kendi (alt paketsiz) üst düzey sınıfları; iç sınıflar ({@code A$B}) gelmez. Sınıflar yüklenir ama başlatılmaz. */
	public static List<Class<?>> siniflar(String paket, ClassLoader yukleyici) {
		ModContainer mod = FabricLoader.getInstance().getModContainer(Sampiyonlar.MOD_ID)
				.orElseThrow(() -> new IllegalStateException("mod kabı yok: " + Sampiyonlar.MOD_ID));
		java.util.Set<Class<?>> out = new java.util.LinkedHashSet<>(); // aynı kök iki kez gelirse
		for (Path kok : mod.getRootPaths()) {
			Path klasor = kok.resolve(paket.replace('.', '/'));
			if (!Files.isDirectory(klasor)) continue;
			try (Stream<Path> s = Files.list(klasor)) {
				for (Path p : s.toList()) {
					String dosya = p.getFileName().toString();
					if (!dosya.endsWith(".class") || dosya.contains("$")) continue;
					out.add(Class.forName(paket + "." + dosya.substring(0, dosya.length() - 6), false, yukleyici));
				}
			} catch (Exception e) {
				throw new IllegalStateException("Paketteki sınıflar okunamadı: " + klasor, e);
			}
		}
		return new ArrayList<>(out);
	}
}

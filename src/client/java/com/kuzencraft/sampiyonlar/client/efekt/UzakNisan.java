package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.client.DonusumHud;
import com.kuzencraft.sampiyonlar.client.OduncHud;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.network.DurumPayload;
import net.minecraft.client.Minecraft;

/**
 * Can çubuğuna bakarak nişan, uzun menzil (Ar-Ge 27 tur 5): elimdeki hedefli (rakip; {@link Nisan.Tur#HEDEF}) yeteneklerin
 * en uzun nişan menzili. Şampiyon bloğu normalde 40 bloğa dek çizilir ({@link SampiyonGorseli}); menzili daha uzun hedefli
 * yetenek (Caitlyn R, 62 blok) varken rakip blokları o menzile dek çizilir ve çubuk hedefi olur; duvar arkasındaki rakibin
 * soluk bloğu da yalnız bu menzil içindedir ({@code gorunum.json → gosterge → mcUzakBlok*}, {@code mcDuvarArkasi}).
 * Menzil şampiyonun kendi göstergesinden ({@code Champion.nisan}, json sayıları) okunur: şampiyona özel istisna yok.
 * Öğrenilmemiş yuva sayılmaz. Oyun tick'inde bir kez hesaplanır.
 */
public final class UzakNisan {
	private static long tick = Long.MIN_VALUE;
	private static double hazir, hepsi;
	/** Testler: son karede çizilen duvar arkası bloğu ve 40 bloktan uzak (uzun menzil) blok sayısı ({@link SampiyonGorseli} yazar). */
	public static int duvarArkasi, uzakBlok;

	private UzakNisan() {}

	/**
	 * En uzun hedefli yetenek menzili (blok); yoksa 0.
	 * @param yalnizHazir beklemedeki yeteneği sayma
	 */
	public static double menzil(boolean yalnizHazir) {
		guncelle();
		return yalnizHazir ? hazir : hepsi;
	}

	private static void guncelle() {
		Minecraft mc = Minecraft.getInstance();
		long t = mc.level == null ? Long.MIN_VALUE + 1 : mc.level.getGameTime();
		if (t == tick) return;
		tick = t;
		hazir = 0;
		hepsi = 0;
		DurumPayload d = SampiyonlarClient.durum;
		if (mc.player == null || mc.player.isSpectator() || d == null || d.sampiyon().isEmpty()) return;
		Champion c = ChampionRegistry.get(d.sampiyon());
		if (c == null) return;
		int[] aktif = d.aktifSureler().stream().mapToInt(Integer::intValue).toArray();
		var st = SampiyonlarClient.stat;
		for (int i = 0; i < 4 && i < d.sayaclar().size(); i++) {
			Champion yc = OduncHud.yuvaSampiyonu(c, i); // ödünç kit: yuvanın sahibi
			Nisan n;
			try {
				n = yc.nisan(i, aktif);
			} catch (RuntimeException e) {
				continue; // gösterge hesaplanamadı (veri eksik): uzak blok yok
			}
			if (n == null || n.tur() != Nisan.Tur.HEDEF) continue;
			if (st.aktif() && DonusumHud.derece(c, st, i) == 0 && !OduncHud.serbest(c, i)) continue; // öğrenilmemiş
			hepsi = Math.max(hepsi, n.menzil());
			if (d.sayaclar().get(i) <= 0) hazir = Math.max(hazir, n.menzil());
		}
	}
}

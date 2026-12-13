package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import net.minecraft.client.Minecraft;

/**
 * LoL renkleri: herkes kendi takımını <b>mavi</b>, rakibi <b>kırmızı</b> görür (hangi tarafta olursa olsun).
 * Minyon dokuları, can çubukları, minimap, skor şeridi ve tablo bunu kullanır. Takımsız izleyici için mavi taraf dosttur
 * (mavi = mavi, kırmızı = kırmızı görür).
 */
public final class TakimRengi {
	private TakimRengi() {}

	/** Kendi takımım: 0 mavi, 1 kırmızı, -1 takımsız. */
	public static int benim() {
		// Maçta takımı sunucu söyler (kadrodaki takım): eski takımı kalmış kadro dışı izleyici iki tarafı da gerçek rengiyle görür
		if (MacHud.durum.asama() != 0 && Gorus.macBenim()) return MacHud.durum.takim();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.player.getTeam() != null) {
			String t = mc.player.getTeam().getName();
			if (Takimlar.MAVI.equals(t)) return 0;
			if (Takimlar.KIRMIZI.equals(t)) return 1;
		}
		return MacHud.durum.takim();
	}

	/** Mavi taraftaki (true) ya da kırmızı taraftaki (false) bir birim bana dost mu? */
	public static boolean dost(boolean birimMavi) {
		int b = benim();
		return b < 0 ? birimMavi : (b == 0) == birimMavi;
	}

	/** @param takim 0 mavi taraf, 1 kırmızı taraf */
	public static boolean dost(int takim) {
		return dost(takim == 0);
	}

	public static boolean dost(String takim) {
		return dost(Takimlar.MAVI.equals(takim));
	}

	/** Ortak takım paleti (Ar-Ge 27): can çubuğu, yer alanı kenarı, etiket ve kenar uyarıları aynı tonu kullanır. */
	public static final int DOST = 0x4E9BFF, RAKIP = 0xFF4E4E, RAKIP_RENK_KORU = 0xFF9A2E;

	/** Dost rengi (mavi; renk körü paletinde de aynı). */
	public static int dostRengi() {
		return DOST;
	}

	/** Rakip rengi: kırmızı, {@code GorunumAyari.renkKoru} açıksa turuncu. */
	public static int rakipRengi() {
		return GorunumAyari.get().renkKoru ? RAKIP_RENK_KORU : RAKIP;
	}

	/** Paletten: dost ya da rakip rengi. */
	public static int iliskiRengi(boolean dost) {
		return dost ? dostRengi() : rakipRengi();
	}

	/** Dostsa {@code mavi}, rakipse {@code kirmizi}. */
	public static int renk(boolean birimMavi, int mavi, int kirmizi) {
		return dost(birimMavi) ? mavi : kirmizi;
	}
}

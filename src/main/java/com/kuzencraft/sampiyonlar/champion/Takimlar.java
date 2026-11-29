package com.kuzencraft.sampiyonlar.champion;

import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.TeamColor;

/**
 * Mavi / Kırmızı takımlar. Minecraft'ın kendi scoreboard takımlarını kullanır, yani vanilla {@code /team}
 * komutuyla da uyumludur. Aynı takımdakiler birbirine yetenekle ve kılıçla hasar veremez, görünmez takım
 * arkadaşlarını yarı saydam görür; destek yetenekleri (iyileştirme, kalkan) sadece takım arkadaşlarına gider.
 */
public final class Takimlar {
	public static final String MAVI = "mavi";
	public static final String KIRMIZI = "kirmizi";

	private Takimlar() {}

	/** Takımı yoksa oluşturur. */
	public static PlayerTeam takim(ServerScoreboard skor, String ad) {
		PlayerTeam t = skor.getPlayerTeam(ad);
		if (t == null) {
			t = skor.addPlayerTeam(ad);
			boolean mavi = ad.equals(MAVI);
			t.setDisplayName(Component.translatable(mavi ? "sampiyonlar.takim.mavi" : "sampiyonlar.takim.kirmizi"));
			t.setColor(Optional.of(mavi ? TeamColor.BLUE : TeamColor.RED));
			t.setAllowFriendlyFire(false);
			t.setSeeFriendlyInvisibles(true);
		}
		return t;
	}

	/** Oyuncuyu takıma koyar; {@code ad} null ise takımdan çıkarır. */
	public static void katil(ServerPlayer oyuncu, String ad) {
		ServerScoreboard skor = oyuncu.level().getServer().getScoreboard();
		String isim = oyuncu.getScoreboardName();
		if (ad == null) {
			skor.removePlayerFromTeam(isim);
			return;
		}
		skor.addPlayerToTeam(isim, takim(skor, ad));
	}

	/**
	 * Oyuncunun Vadi takımı (mavi/kirmizi) ya da null. Başka modların/veri paketlerinin scoreboard takımları (ör. KuzenCraft'taki
	 * {@code lib-5555ff} herkesi {@code jodek.default}'a koyar) Vadi takımı sayılmaz: o oyuncu Vadi için takımsızdır.
	 */
	public static String takimi(ServerPlayer oyuncu) {
		PlayerTeam t = oyuncu.getTeam();
		if (t == null) return null;
		String ad = t.getName();
		return MAVI.equals(ad) || KIRMIZI.equals(ad) ? ad : null;
	}

	// --- LoL renkleri: herkes kendi takımını mavi, rakibi kırmızı görür ---------------------------------

	/** Bakan oyuncu bu takımdan mı? Takımsız (izleyici) için mavi taraf "dost" sayılır. */
	public static boolean dostGorur(ServerPlayer bakan, String takim) {
		String b = takimi(bakan);
		return b == null ? MAVI.equals(takim) : b.equals(takim);
	}

	/** Bakana göre takım adı: "Takımın" ya da "Rakip takım". */
	public static String goreliAd(ServerPlayer bakan, String takim) {
		return dostGorur(bakan, takim) ? "Takımın" : "Rakip takım";
	}

	/** Herkese kendi bakışına göre mesaj: {@code f(dost mu)}. */
	public static void duyurGoreli(net.minecraft.server.MinecraftServer server, String takim, java.util.function.Function<Boolean, Component> f) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(f.apply(dostGorur(p, takim)));
	}

	/** Herkese kendi bakışına göre mesaj: {@code f(bakan)}. */
	public static void duyurHerkese(net.minecraft.server.MinecraftServer server, java.util.function.Function<ServerPlayer, Component> f) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(f.apply(p));
	}

	/**
	 * Takım renkli toz parçacığı, her oyuncuya kendi bakışıyla: o takım bakana dostsa {@code dostRenk} (mavi), değilse
	 * {@code rakipRenk}. Anlamı {@code sendParticles(dust, x, y, z, adet, dx, dy, dz, 0)}; tick sonunda oyuncu başına tek
	 * pakette gider ({@link TozTamponu}), renk istemcide seçilir.
	 */
	public static void tozGoreli(net.minecraft.server.level.ServerLevel level, String takim, int dostRenk, int rakipRenk, float boyut,
			double x, double y, double z, int adet, double dx, double dy, double dz) {
		TozTamponu.ekle(level, takim, dostRenk, rakipRenk, boyut, x, y, z, adet, dx, dy, dz);
	}
}

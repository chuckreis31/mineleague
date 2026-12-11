package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.DuyuruPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Maç duyuruları (LoL duyurucusu; wiki Announcer / Multikill / Killing spree). Her şampiyon ölümünde bir başlık:
 * sıradan öldürme, ilk kan, çoklu öldürme (Çifte/Üçlü/Dörtlü/Penta: önceki öldürmeden sonra 10 sn içinde, dörtlüden
 * pentaya 30 sn), öldürme serisi (3-8+, ölünce sıfırlanır), seri kapatma, şampiyon dışı ölüm; bir takımın hepsi ölüyse
 * Ace. Yapı yıkımı ve epik canavarlar da başlık olur. Başlıklar {@link DuyuruPayload} ile herkese gider; istemci üst ortada
 * gösterir ({@code client.DuyuruHud}). Sohbete yalnız çoklu öldürme / seri / Ace satırı eklenir (öldürme, ilk kan,
 * kapatma, yapı ve epik satırları zaten {@link Mac}, {@link Dukkan}, {@link Yapilar}, {@link Epikler}'de).
 * Değerler: lol_degerleri.json → ekonomi.duyurular.
 */
public final class Duyurular {
	private Duyurular() {}

	/** Bir öldürmenin sayım sonucu. */
	public record Sonuc(boolean ilkKan, int coklu, int seri, int kapatilanSeri) {}

	/** Öldürme sayacı (saf mantık; testler kendi örneğini kurar). Süreler tick. */
	public static final class Sayac {
		private final Map<UUID, Integer> seri = new HashMap<>();
		/** öldüren → {çoklu sayısı, son öldürme tiki} */
		private final Map<UUID, int[]> coklu = new HashMap<>();
		private boolean ilkKan;

		/**
		 * Bir ölüm: kurbanın serisi biter (kapatılan seri döner); öldüren şampiyonsa ({@code olduren != null}) serisi ve
		 * çoklu öldürmesi artar. Çoklu: önceki öldürmeden en geç {@code pencere} tick sonra (dörtlüden pentaya {@code pentaPencere}),
		 * pentadan sonra yeniden 1'den başlar.
		 */
		public Sonuc oldurme(UUID olduren, UUID kurban, int tick, int pencere, int pentaPencere) {
			Integer k = seri.remove(kurban);
			int kapatilan = k == null ? 0 : k;
			if (olduren == null) return new Sonuc(false, 0, 0, kapatilan);
			boolean ilk = !ilkKan;
			ilkKan = true;
			int s = seri.merge(olduren, 1, Integer::sum);
			int[] c = coklu.get(olduren);
			int n = 1;
			if (c != null && c[0] < 5 && tick - c[1] <= (c[0] >= 4 ? pentaPencere : pencere)) n = c[0] + 1;
			coklu.put(olduren, new int[] {n, tick});
			return new Sonuc(ilk, n, s, kapatilan);
		}

		public int seri(UUID oyuncu) {
			return seri.getOrDefault(oyuncu, 0);
		}

		public void sifirla() {
			seri.clear();
			coklu.clear();
			ilkKan = false;
		}
	}

	/** Maçın sayacı. */
	private static final Sayac SAYAC = new Sayac();

	/** Testler için: gönderilen son duyuru türleri (en yeni sonda, en fazla 32). */
	public static final List<String> SON = new ArrayList<>();

	private static JsonObject veri() {
		return LolVeri.ekonomi().getAsJsonObject("duyurular");
	}

	private static int sn(String anahtar) {
		return (int) Math.round(veri().get(anahtar).getAsDouble() * 20);
	}

	public static int pencere() {
		return sn("cokluPencere");
	}

	public static int pentaPencere() {
		return sn("pentaPencere");
	}

	/** Seri duyurusu verilen en küçük seri (Killing Spree: 3). */
	public static int seriBaslangic() {
		return veri().getAsJsonArray("seriEsikleri").get(0).getAsInt();
	}

	/** En uzun adlı seri (Legendary: 8; sonrası hep bu). */
	public static int seriSon() {
		JsonArray a = veri().getAsJsonArray("seriEsikleri");
		return a.get(a.size() - 1).getAsInt();
	}

	/** Bir öldürmenin başlık türleri (sırayla gösterilir): ana başlık + gerekiyorsa seri kapatma. */
	public static List<String> turler(Sonuc s, boolean sampiyonOldurdu) {
		List<String> l = new ArrayList<>();
		boolean kapatma = sampiyonOldurdu && s.kapatilanSeri() >= veri().get("kapatmaSerisi").getAsInt();
		if (!sampiyonOldurdu) l.add("idam");
		else if (s.coklu() >= 2) l.add("coklu");
		else if (s.ilkKan()) l.add("ilk_kan");
		else if (s.seri() >= seriBaslangic()) l.add("seri");
		else if (!kapatma) l.add("oldurme");
		if (kapatma) l.add("kapatma");
		return l;
	}

	/** Ace: takımın bütün şampiyonları ölü (en az {@code aceEnAz} kişilik takımda). */
	public static boolean ace(int takimdaki, int olu) {
		return takimdaki >= veri().get("aceEnAz").getAsInt() && olu >= takimdaki;
	}

	public static void sifirla() {
		SAYAC.sifirla();
		SON.clear();
	}

	// --- Maç kancaları ------------------------------------------------------------------------------------------

	/**
	 * Maçta bir şampiyon öldü (kurban artık ölü sayılıyor). {@code olduren} maçtaki rakip şampiyon ya da null (kule,
	 * minyon, canavar...).
	 */
	public static void olum(MinecraftServer server, ServerPlayer kurban, ServerPlayer olduren) {
		Sonuc s = SAYAC.oldurme(olduren == null ? null : olduren.getUUID(), kurban.getUUID(), Mac.oyunSuresi(), pencere(), pentaPencere());
		String kurbanTakim = Takimlar.takimi(kurban);
		String kazanan = olduren != null ? Takimlar.takimi(olduren) : rakip(kurbanTakim);
		String oAd = olduren == null ? "" : olduren.getScoreboardName(), oSam = sampiyon(olduren);
		String kAd = kurban.getScoreboardName(), kSam = sampiyon(kurban);
		for (String tur : turler(s, olduren != null)) {
			int sayi = switch (tur) {
				case "coklu" -> s.coklu();
				case "seri" -> s.seri();
				case "kapatma" -> s.kapatilanSeri();
				default -> 0;
			};
			gonder(server, new DuyuruPayload(tur, kazanan, oAd, oSam, kAd, kSam, sayi, "", sn("baslikSure")));
			if (tur.equals("coklu") || tur.equals("seri")) {
				Component baslik = baslik(tur, sayi);
				Takimlar.duyurGoreli(server, kazanan, dost -> Component.translatable("sampiyonlar.duyuru.sohbet", oAd, baslik)
						.withStyle(dost ? ChatFormatting.AQUA : ChatFormatting.RED, ChatFormatting.BOLD));
			}
		}
		// Ace: kurbanın takımında yaşayan kalmadı
		int toplam = 0, olu = 0;
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (kurbanTakim == null || !kurbanTakim.equals(Takimlar.takimi(p))) continue;
			toplam++;
			if (Mac.oluMu(p) || p == kurban) olu++;
		}
		if (ace(toplam, olu)) {
			gonder(server, new DuyuruPayload("ace", kazanan, oAd, oSam, "", "", toplam, "", sn("baslikSure")));
			Takimlar.duyurGoreli(server, kazanan, dost -> Component.literal("» ").append(Component.translatable(dost ? "sampiyonlar.duyuru.ace.dost" : "sampiyonlar.duyuru.ace.rakip"))
					.withStyle(dost ? ChatFormatting.AQUA : ChatFormatting.RED, ChatFormatting.BOLD));
		}
	}

	/** Yapı yıkıldı: {@code kazanan} yıkan takım, {@code yapi} yapı türü kimliği (dis, ic, inhibKule, nexusKule, inhibitor). */
	public static void yapi(MinecraftServer server, String kazanan, ServerPlayer yikan, String yapi) {
		yapi(server, kazanan, yikan, yapi, false);
	}

	/** {@code ilkKule}: maçın ilk kulesi (sayı 1; spiker "ilk kule" satırını okur). */
	public static void yapi(MinecraftServer server, String kazanan, ServerPlayer yikan, String yapi, boolean ilkKule) {
		gonder(server, new DuyuruPayload("yapi", kazanan, yikan == null ? "" : yikan.getScoreboardName(), sampiyon(yikan), "", "", ilkKule ? 1 : 0, yapi, sn("baslikSure")));
	}

	/**
	 * Başlıksız, yalnız sesli spiker anonsu ({@code client.Spiker}): {@code satir} hos_geldin, minyon_30, minyon_hareket,
	 * inhib_dogdu (takım göreli), mac_sonu (kazanan takıma zafer, öbürüne bozgun). {@code takim} göreli satırın takımı.
	 */
	public static void spiker(MinecraftServer server, String takim, String satir) {
		gonder(server, new DuyuruPayload("spiker", takim == null ? "" : takim, "", "", "", "", 0, satir, 0));
	}

	/** Epik canavar kesildi: {@code epik} ejder, kadim ya da baron. */
	public static void epik(MinecraftServer server, String kazanan, ServerPlayer olduren, String epik) {
		gonder(server, new DuyuruPayload("epik", kazanan, olduren == null ? "" : olduren.getScoreboardName(), sampiyon(olduren), "", "", 0, epik, sn("baslikSure")));
	}

	/** Herkese (izleyiciler dahil) bir duyuru. */
	public static void gonder(MinecraftServer server, DuyuruPayload d) {
		SON.add(d.tur() + (d.sayi() > 0 ? ":" + d.sayi() : "") + (d.ek().isEmpty() ? "" : ":" + d.ek()));
		while (SON.size() > 32) SON.removeFirst();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (ServerPlayNetworking.canSend(p, DuyuruPayload.TYPE)) ServerPlayNetworking.send(p, d);
		}
	}

	/** Başlığın çeviri bileşeni (sohbet satırı için). */
	public static Component baslik(String tur, int sayi) {
		return switch (tur) {
			case "coklu" -> Component.translatable("sampiyonlar.duyuru.coklu." + Math.min(5, sayi));
			case "seri" -> Component.translatable("sampiyonlar.duyuru.seri." + Math.min(seriSon(), sayi));
			default -> Component.translatable("sampiyonlar.duyuru." + tur);
		};
	}

	private static String sampiyon(ServerPlayer p) {
		PlayerState s = p == null ? null : AbilityManager.asilDurum(p); // ödünç kit sürse de kendi şampiyonu
		return s == null || s.sampiyon == null ? "" : s.sampiyon.id();
	}

	private static String rakip(String takim) {
		return Takimlar.MAVI.equals(takim) ? Takimlar.KIRMIZI : Takimlar.MAVI;
	}

	static { MacDurumu.kaydet("Duyurular", MacDurumu.DUNYA, null, b -> sifirla(), b -> sifirla()); } // sıfırlama defteri
}

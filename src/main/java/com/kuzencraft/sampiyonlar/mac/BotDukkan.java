package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/**
 * Botun alışverişi (mac/Oneriler: dükkânın Önerilen sekmesiyle aynı veri; başlangıç eşyaları, sonra sıradaki eşya ya da
 * alınabilen en pahalı parçası) ve
 * altınla geri dönüşü (Ar-Ge 4, 3.4: altın sıradaki alıma yetiyor ve güvendeyse geri çağırır).
 */
final class BotDukkan {
	private final BotZeka z;
	private final Bot bot;

	int alisverisBekleme;
	/** Başlangıç eşyalarını aldığı maçın istatistiği (her maçta bir kez). */
	private Mac.Istatistik baslangicMaci;
	// Altınla geri dönüş (Ar-Ge 4, 3.4)
	private int donusBekleme, donusDurma;

	BotDukkan(BotZeka z) {
		this.z = z;
		this.bot = z.bot;
	}

	// --- Dükkân --------------------------------------------------------------------------------------------

	/** Önerilen eşyalar (Oneriler): başlangıçta başlangıç eşyaları, sonra sıradaki eşya ya da alınabilen parçası. */
	void alisveris() {
		alisverisBekleme = 40;
		Mac.Istatistik s = Mac.istatistik(bot);
		String id = bot.getAttached(Sampiyonlar.SECILI_SAMPIYON);
		Champion c = id == null ? null : ChampionRegistry.get(id);
		if (s == null || c == null) return;
		// Başlangıç eşyaları maçın ilk alışverişinde (maç başında verilen çizme/totem envanteri boş saydırmaz)
		if (baslangicMaci != s) {
			baslangicMaci = s;
			for (String e : Oneriler.blok(c, z.rol, "baslangic")) if (!BotAram.alinmaz(e)) Dukkan.satinAl(bot, e); // ARAM: orman/totem yok
			return;
		}
		for (int deneme = 0; deneme < 6; deneme++) {
			String sira = null;
			for (String e : Oneriler.botSirasi(c, z.rol)) {
				// Grup sınırına takılan eşya (LoL "Limited to 1": ör. iki Hayat Çizgisi eşyası) atlanır; yoksa parçalarını alıp takılırdı
				List<String> yuvalar = s.esyalar.subList(0, Dukkan.yuvaSayisi(s));
				if (!s.esyalar.contains(e) && !BotAram.alinmaz(e) && DukkanKurali.sinirEngeli(e, yuvalar, Dukkan.parcalar(e, yuvalar)) == null) {
					sira = e;
					break;
				}
			}
			if (sira == null) return;
			if (Dukkan.satinAl(bot, sira) == null) continue;
			// Tamamı alınamıyor: en pahalı alınabilir parçası
			if (!parcaAl(sira, s)) return;
		}
	}

	/** Eşyanın (iç içe) eksik parçalarından alınabilen en pahalısını alır. */
	private boolean parcaAl(String id, Mac.Istatistik s) {
		JsonObject e = com.kuzencraft.sampiyonlar.stat.LolVeri.esya(id);
		if (e == null || !e.has("parcalar")) return false;
		List<String> parcalar = Botlar.liste(e.getAsJsonArray("parcalar"));
		List<String> sahip = new ArrayList<>(s.esyalar);
		List<String> eksik = new ArrayList<>();
		for (String p : parcalar) {
			if (!sahip.remove(p)) eksik.add(p);
		}
		eksik.sort((a, b) -> Integer.compare(fiyat(b), fiyat(a)));
		for (String p : eksik) {
			if (Dukkan.fiyat(p, s.esyalar) <= s.altin && Dukkan.satinAl(bot, p) == null) return true;
			if (parcaAl(p, s)) return true;
		}
		return false;
	}

	private static int fiyat(String id) {
		JsonObject e = com.kuzencraft.sampiyonlar.stat.LolVeri.esya(id);
		return e == null ? 0 : e.get("altin").getAsInt();
	}

	// --- Altınla geri dönüş (Ar-Ge 4, 3.4) ------------------------------------------------------------------

	private static double donusAyar(String a) {
		return Botlar.veri().getAsJsonObject("geriDonus").get(a).getAsDouble();
	}

	/**
	 * Altın sıradaki alıma (eşya ya da en pahalı eksik parçası) yetiyorsa ve güvendeyse geri çağırır. An uygun değilse
	 * (koridorda dalga önümde, ormanda kamp başında) yalnız can/mana düşükken ya da altın alımı {@code fazla} kadar
	 * aşınca (biriktirmesin). Güvenli: 4 sn hasar almadım, {@code rakipMesafe} içinde rakip yok, rakip kulesinde değilim.
	 */
	boolean geriDon(double oran, Statlar st, List<ServerPlayer> rakipler, List<Kule> rakipKule, boolean uygunAn) {
		if (z.sayac < donusBekleme || z.savas.takasHedefi != null || Dukkan.dukkanda(bot) || GeriCagir.kapali()) return false;
		Mac.Istatistik s = Mac.istatistik(bot);
		if (s == null) return false;
		int alim = Math.max(sonrakiAlim(s), (int) donusAyar("enAz"));
		if (sonrakiAlim(s) <= 0 || s.altin < alim) return false;
		boolean dusuk = oran < donusAyar("can")
				|| st.veri.kaynak == com.kuzencraft.sampiyonlar.stat.LolVeri.Kaynak.MANA && st.maxMana() > 0 && st.mana < st.maxMana() * donusAyar("mana");
		if (!uygunAn && !dusuk && s.altin < alim + donusAyar("fazla")) return false;
		if (z.sayac - z.sonHasar < 80) return false;
		for (ServerPlayer p : rakipler) if (p.distanceTo(bot) < donusAyar("rakipMesafe")) return false;
		for (Kule k : rakipKule) if (k.menzilde(bot)) return false;
		// Yürürken başlatılan kanal kaymayla (0.15 blok) hemen kesilir: önce dur, sonraki kararda geri çağır
		if (bot.getDeltaMovement().horizontalDistanceSqr() > 0.001 && donusDurma++ < 5) {
			z.durum = "geri_cagir";
			z.dur();
			return true;
		}
		donusDurma = 0;
		donusBekleme = z.sayac + 100;
		GeriCagir.baslat(bot);
		if (!GeriCagir.kanalda(bot)) return false;
		z.altinDonusSayisi++;
		z.durum = "geri_cagir";
		z.dur();
		return true;
	}

	/**
	 * Üste alınacak ilk şeyin fiyatı: dizilimdeki sıradaki eşya (sahip olunan parçalar düşülmüş) ya da, daha ucuzsa,
	 * en pahalı eksik parçası ({@link #alisveris} de alınabilen en pahalı parçayı alır). Alınacak yoksa 0.
	 */
	private int sonrakiAlim(Mac.Istatistik s) {
		String id = bot.getAttached(Sampiyonlar.SECILI_SAMPIYON);
		Champion c = id == null ? null : ChampionRegistry.get(id);
		if (c == null) return 0;
		String sira = null;
		for (String e : Oneriler.botSirasi(c, z.rol)) {
			if (!s.esyalar.contains(e)) {
				sira = e;
				break;
			}
		}
		if (sira == null) return 0;
		int tam = Dukkan.fiyat(sira, s.esyalar);
		JsonObject e = com.kuzencraft.sampiyonlar.stat.LolVeri.esya(sira);
		int parca = 0;
		if (e != null && e.has("parcalar")) {
			List<String> sahip = new ArrayList<>(s.esyalar);
			for (String p : Botlar.liste(e.getAsJsonArray("parcalar"))) {
				if (!sahip.remove(p)) parca = Math.max(parca, Dukkan.fiyat(p, s.esyalar));
			}
		}
		return parca > 0 ? Math.min(tam, parca) : tam;
	}
}

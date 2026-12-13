package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.BotZeka;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Lobi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacModu;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Roller;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;

/**
 * ARAM'da botlar (Ar-Ge 26; kullanıcının gördüğü iki sorun, 11.12.2026):
 * <ol>
 * <li><b>Orman rolü yok:</b> klasik modda eklenen 5 kişilik kırmızı takımda bir bot ormancı olur; mod ARAM'a geçince
 * ({@code /vadi mod aram}) rol dağıtımı onu ormandan çıkarır. Lobide insan orman seçemez ({@code sampiyonlar.rol.aram_orman}).
 * Maçta hiçbir katılımcının rolü orman değil, kimsede Çarpma yok.</li>
 * <li><b>Botlar savaşa çıkar:</b> 1 insan (mavi) + 4 mavi bot + 5 kırmızı bot, gerçek ARAM seçimi, minyon dalgaları açık.
 * Önceden üst/alt/destek rollü botlar ARAM'da olmayan koridoru izliyor, geri çekilen bot üste (fıskiye yenilemez) can
 * bekleyip kalıyordu. Ölçüm: 45. saniyeden 110. saniyeye 5 sn'de bir her canlı botun üs dışında mı (dükkân alanı dışı ve
 * koridorda kendi nexusundan 25 bloktan ileride) olduğu; iki takımda da her bot ölçümlerin en az yarısında dışarıda olmalı.</li>
 * <li><b>Az canla üste takılmaz:</b> bir bot %30 canla üssüne konur; 10 sn içinde fıskiyeden uzaklaşır (eskiden kaçış fıskiyede biter, can dolmadığı için orada kalırdı) ("usde" beklemesi yok).</li>
 * </ol>
 */
@Katman(Katman.ORTA)
public class AramBotTest extends AramTabani {
	private static final double US_DISI = 25;

	private static String f(double d) {
		return String.format(Locale.ROOT, "%.0f", d);
	}

	@Override
	protected void macOncesi() {
		// Klasikte kırmızı takım 5 bot: beşinci ormancı olur (ROL_SIRASI); ARAM'a geçince ormandan çıkmalı
		s.runCommand("vadi mod klasik");
		s.runCommand("execute as @p run vadi katil mavi");
		s.runOnServer(sv -> {
			for (int i = 0; i < 5; i++) Botlar.ekle(sv, Takimlar.KIRMIZI, null, BotZeka.Zorluk.ORTA);
		});
		String klasik = s.computeOnServer(sv -> roller(Takimlar.KIRMIZI));
		kontrol("klasikte kırmızıda ormancı bot var (ön koşul)", klasik, klasik.contains("orman"));
		s.runCommand("vadi mod aram");
		c.waitTicks(25); // rol dağıtımı saniyede bir
		String aram = s.computeOnServer(sv -> roller(Takimlar.KIRMIZI) + " çarpma=" + carpmaVar());
		kontrol("ARAM seçilince ormancı bot ormandan çıktı, Çarpma kalktı", aram, !aram.contains("orman") && aram.endsWith("çarpma=false"));
		s.runOnServer(sv -> {
			for (int i = 0; i < 4; i++) Botlar.ekle(sv, Takimlar.MAVI, null, BotZeka.Zorluk.ORTA);
		});
		String mavi = s.computeOnServer(sv -> roller(Takimlar.MAVI) + " bot=" + Botlar.hepsi().size());
		kontrol("ARAM'da eklenen botlara orman verilmez", mavi, !mavi.contains("orman") && mavi.endsWith("bot=9"));
		String insan = s.computeOnServer(sv -> String.valueOf(Lobi.rolSec(oyuncu(sv), "orman")) + " rol=" + Roller.rol(oyuncu(sv)));
		kontrol("ARAM lobisinde insan orman seçemez", insan, insan.contains("aram_orman") && !insan.endsWith("rol=orman"));
	}

	/** Takımdaki botların rolleri (zekânın rolü / lobideki rol). */
	private static String roller(String takim) {
		List<String> l = new ArrayList<>();
		for (Bot b : Botlar.hepsi()) if (takim.equals(Takimlar.takimi(b))) l.add(b.zeka().rol() + "/" + b.getAttached(Sampiyonlar.ROL));
		return l.toString();
	}

	private static boolean carpmaVar() {
		for (Bot b : Botlar.hepsi()) for (String x : SihirdarBuyuleri.secili(b)) if ("carpma".equals(x)) return true;
		return false;
	}

	@Override
	protected void oyun() {
		s.runOnServer(sv -> Minyonlar.dalgalarKapali = false);
		String rol = s.computeOnServer(sv -> {
			StringBuilder b = new StringBuilder();
			for (ServerPlayer p : sv.getPlayerList().getPlayers()) {
				if (!Mac.katilimciMi(p)) continue;
				String r = p instanceof Bot bot ? bot.zeka().rol() : Roller.rol(p);
				if ("orman".equals(r) || "orman".equals(p.getAttached(Sampiyonlar.ROL))) b.append(p.getScoreboardName()).append(' ');
			}
			return b + "çarpma=" + carpmaVar();
		});
		kontrol("maçta ormancı ve Çarpma yok", rol, rol.equals("çarpma=false"));
		kontrol("10 kişilik ARAM (9 bot)", "", s.computeOnServer(sv -> MacModu.aram() && Botlar.hepsi().size() == 9));

		// Botlar üs dışına çıkıp savaşıyor mu: 45-110. saniye, 5 sn'de bir
		Map<String, int[]> sayim = new HashMap<>(); // ad → {canlı ölçüm, üs dışı}
		Map<String, String> son = new HashMap<>();
		int[] kavga = {0};
		while (s.computeOnServer(sv -> Mac.oyunSuresi()) < 110 * 20) {
			c.waitTicks(100);
			if (s.computeOnServer(sv -> Mac.asama() != Mac.Asama.OYUN)) break;
			if (s.computeOnServer(sv -> Mac.oyunSuresi()) < 45 * 20) continue;
			s.runOnServer(sv -> {
				for (Bot b : Botlar.hepsi()) {
					String ad = Takimlar.takimi(b) + ":" + b.getScoreboardName();
					if (Mac.oluMu(b) || !b.isAlive()) {
						son.put(ad, "ölü");
						continue;
					}
					double il = b.zeka().koridorIlerlemesi();
					boolean disari = !Dukkan.dukkanda(b) && il > US_DISI;
					int[] n = sayim.computeIfAbsent(ad, k -> new int[2]);
					n[0]++;
					if (disari) n[1]++;
					if (b.zeka().saldiriHedefi() != null) kavga[0]++;
					son.put(ad, b.zeka().rol() + " " + b.zeka().durum + " il=" + f(il) + (disari ? "" : " ÜSTE"));
				}
			});
		}
		StringBuilder rapor = new StringBuilder();
		boolean hepsi = sayim.size() == 9;
		int maviBot = 0, kirmiziBot = 0;
		for (var e : new java.util.TreeMap<>(sayim).entrySet()) {
			int[] n = e.getValue();
			boolean ok = n[0] > 0 && n[1] * 2 >= n[0];
			hepsi &= ok;
			if (e.getKey().startsWith(Takimlar.MAVI)) maviBot++;
			else kirmiziBot++;
			rapor.append(e.getKey()).append(' ').append(n[1]).append('/').append(n[0]).append(" [").append(son.get(e.getKey())).append(ok ? "] " : "] HATA ");
		}
		Sampiyonlar.LOGGER.info("[AramBotTest] {} saldırı ölçümü={}", rapor, kavga[0]);
		kontrol("iki takımda da her bot ölçümlerin en az yarısında üs dışında", rapor, hepsi && maviBot == 4 && kirmiziBot == 5);
		kontrol("botlar savaşıyor (ölçümlerde saldırı hedefi var)", kavga[0], kavga[0] > 0);

		// Az canla üste konan bot orada beklemez (fıskiye yenilemez)
		String[] secilen = new String[1];
		s.runOnServer(sv -> {
			for (Bot b : Botlar.hepsi()) {
				if (!Takimlar.MAVI.equals(Takimlar.takimi(b)) || Mac.oluMu(b) || !b.isAlive()) continue;
				Mac.usseIsinla(b);
				b.setHealth(b.getMaxHealth() * 0.3F);
				secilen[0] = b.getScoreboardName();
				break;
			}
		});
		if (secilen[0] == null) {
			kontrol("az canlı bot ölçümü için canlı mavi bot", "yok", false);
			return;
		}
		c.waitTicks(200);
		String sonra = s.computeOnServer(sv -> {
			for (Bot b : Botlar.hepsi()) {
				if (!b.getScoreboardName().equals(secilen[0])) continue;
				VadiNoktalari.Us us = VadiNoktalari.get(sv).us(Takimlar.takimi(b));
				double d = Math.hypot(b.getX() - us.x, b.getZ() - us.z);
				return b.zeka().durum + (d > 10 ? " uzak" : " yakın") + " üsse=" + f(d) + " dükkânda=" + Dukkan.dukkanda(b) + " il=" + f(b.zeka().koridorIlerlemesi())
						+ " can=" + f(100 * b.getHealth() / b.getMaxHealth());
			}
			return "yok";
		});
		kontrol("%30 canla üsteki bot 10 sn içinde fıskiyeden 10 bloktan fazla uzaklaştı (üste can beklemiyor)", sonra,
				!sonra.startsWith("usde") && !sonra.startsWith("kacis") && sonra.contains(" uzak "));
		s.runOnServer(Botlar::temizle);
	}

}

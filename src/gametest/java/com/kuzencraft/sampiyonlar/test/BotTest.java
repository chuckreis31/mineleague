package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.GeriCagir;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Orman;
import com.kuzencraft.sampiyonlar.mac.Roller;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * Bot şampiyonlar ({@code /vadi bot}) hazır Vadi haritasında: ekleme (Tab'da görünür), seçimde kilitleme, başlangıç eşyaları,
 * koridora yürüme, minyon kesme, rakip kulesine (dost minyon yokken) girmeme, can üstünlüğünde kısa takas ve sonra geri
 * çekilme (kovalamama), düşük canda kaçış ve geri çağırma, ölüm/skor/yeniden doğma, temizleme; rol dağılımı (oyuncunun
 * rolü hariç üst/orman/orta/nişancı/destek, role uygun şampiyon); sonra 5v5 bot maçı: her bot kendi koridorunda, ormancı
 * Çarpma ile kamp kesiyor, her koridorda minyon kesiliyor, takaslar kısa; sunucu tick süresi ölçümü.
 * Test oyuncusu takımsız izleyicidir (maça katılmaz; sis ona uygulanmaz, kamerayı gezdirir).
 */
@Katman(Katman.GECE)
public class BotTest extends TestTabani {
	private TestServerContext sv;

	private static void yaz(String s) {
		System.out.println("[BOT] " + s);
	}

	private static Bot bot(MinecraftServer s, String takim) {
		for (Bot b : Botlar.hepsi()) if (takim.equals(Takimlar.takimi(b))) return b;
		return null;
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			sv = dunya.getServer();
			sv.runCommand("vadi kur onay");
			int bekle = 0;
			while (sv.computeOnServer(s -> VadiHaritasi.kuruluyor()) && bekle < 20 * 90) {
				c.waitTicks(10);
				bekle += 10;
			}
			sv.runOnServer(s -> {
				VadiNoktalari.unut();
				Minyonlar.dalgalarKapali = false; // başka testler kapatmış olabilir
				Dukkan.pasifAltinKapali = false;
			});
			sv.runCommand("gamerule advance_time false");
			sv.runCommand("time set noon");
			sv.runCommand("gamemode spectator @p");

			yolAgi();
			ekleVeSecim();
			koridorVeMinyon();
			savasVeKacis();
			olumVeDogma();
			temizle();
			rolDagilimi();
			performans();
		}
		if (!hatalar.isEmpty()) throw new AssertionError("BotTest: " + String.join("; ", hatalar));
	}

	// --- Yol ağı (Ar-Ge 4, 2.1) --------------------------------------------------------------------------------

	/**
	 * Ormancıların Ar-Ge 4 ölçümünde takıldığı 6 noktadan gitmek istedikleri yere yol ağında rota var (vanilya yol
	 * bulucunun 48 blok sınırına takılan uzun yollar); bir de bütün kendi kamplar arasında.
	 */
	private void yolAgi() {
		String sonuc = sv.computeOnServer(s -> {
			net.minecraft.server.level.ServerLevel l = s.getLevel(VadiBoyutu.ANAHTAR);
			if (l == null) return "vadi boyutu yok";
			long bas = System.nanoTime();
			com.kuzencraft.sampiyonlar.mac.YolAgi ag = com.kuzencraft.sampiyonlar.mac.YolAgi.get(l);
			long kurulum = (System.nanoTime() - bas) / 1_000_000;
			if (ag == null) return "ağ yok";
			double[][] ciftler = {{2, 87, 52, 63}, {175, 52, 123, 74}, {127, 75, 103, 132}, {49, 65, 73, 7}, {105, -20, 97, 0}, {75, 137, 67, 164}};
			List<String> l2 = new ArrayList<>();
			int bulunan = 0;
			for (double[] c : ciftler) {
				var r = ag.rota(new net.minecraft.world.phys.Vec3(c[0], 11, c[1]), new net.minecraft.world.phys.Vec3(c[2], 11, c[3]));
				if (r != null) bulunan++;
				l2.add((int) c[0] + "," + (int) c[1] + "→" + (int) c[2] + "," + (int) c[3] + "=" + (r == null ? "YOK" : r.size()));
			}
			int kamp = 0, kampRota = 0;
			List<Orman.Kamp> k = Orman.kamplar();
			for (Orman.Kamp a : k) {
				for (Orman.Kamp b : k) {
					if (a == b) continue;
					kamp++;
					if (ag.rota(a.merkez, b.merkez) != null) kampRota++;
				}
			}
			return bulunan + "/" + ciftler.length + " kamp " + kampRota + "/" + kamp + " kurulum " + kurulum + " ms " + l2;
		});
		kontrol("yol ağı: takılma noktalarından rota, kamplar arası rota", sonuc,
				sonuc.startsWith("6/6") && sonuc.matches(".* kamp (\\d+)/\\1 .*"));
	}

	// --- Ekle, Tab, seçim, başlangıç eşyaları ------------------------------------------------------------------

	private void ekleVeSecim() {
		sv.runCommand("vadi bot ekle mavi kasif orta");
		sv.runCommand("vadi bot ekle kirmizi tas_dev orta");
		String durum = sv.computeOnServer(s -> {
			StringBuilder sb = new StringBuilder();
			for (Bot b : Botlar.hepsi()) {
				sb.append(b.getScoreboardName()).append('/').append(Takimlar.takimi(b)).append('/').append(b.zeka().rol())
						.append('/').append(b.getAttached(Sampiyonlar.SECILI_SAMPIYON)).append('/').append(s.getPlayerList().getPlayer(b.getUUID()) == b)
						.append('/').append(b.level() == VadiBoyutu.seviye(s)).append(' ');
			}
			return sb.toString().trim();
		});
		kontrol("iki bot eklendi (takım, rol orta, şampiyon, oyuncu listesinde, Vadi'de)", durum,
				durum.equals("BotMavi1/mavi/orta/kasif/true/true BotKirmizi1/kirmizi/orta/tas_dev/true/true"));
		c.waitTicks(10);
		boolean tabda = c.computeOnClient(mc -> mc.getConnection().getPlayerInfo("BotMavi1") != null && mc.getConnection().getPlayerInfo("BotKirmizi1") != null);
		kontrol("istemcinin oyuncu listesinde (Tab) botlar var", tabda, tabda);
		String dolu = sv.computeOnServer(s -> {
			List<String> h = new ArrayList<>();
			for (int i = 0; i < 4; i++) {
				String e = Botlar.ekle(s, Takimlar.MAVI, null, com.kuzencraft.sampiyonlar.mac.BotZeka.Zorluk.KOLAY);
				if (e != null) h.add(e);
			}
			String fazla = Botlar.ekle(s, Takimlar.MAVI, null, com.kuzencraft.sampiyonlar.mac.BotZeka.Zorluk.KOLAY);
			List<String> roller = new ArrayList<>();
			for (Bot b : Botlar.hepsi()) if (Takimlar.MAVI.equals(Takimlar.takimi(b))) roller.add(b.zeka().rol());
			// Fazlalar çıkarılsın: testin geri kalanı 1v1 orta
			for (Bot b : Botlar.hepsi()) if (Takimlar.MAVI.equals(Takimlar.takimi(b)) && !b.getScoreboardName().equals("BotMavi1")) {
				Botlar.temizleBir(s, b);
			}
			return h.size() + " " + (fazla != null) + " " + roller;
		});
		kontrol("takım 5'e kadar dolar, 6. bot reddedilir, roller farklı (orta, ust, alt, destek, orman)", dolu,
				dolu.equals("0 true [orta, ust, alt, destek, orman]"));

		String hata = sv.computeOnServer(Mac::baslat);
		kontrol("maç botlarla başladı (seçim)", hata, hata == null);
		int t = 0;
		while (Mac.asama() != Mac.Asama.OYUN && t < 20 * 40) {
			c.waitTicks(20);
			t += 20;
		}
		kontrol("botlar kendileri kilitledi, oyun başladı (" + t / 20 + " sn)", Mac.asama(), Mac.asama() == Mac.Asama.OYUN);
		String secim = sv.computeOnServer(s -> bot(s, Takimlar.MAVI).getAttached(Sampiyonlar.SECILI_SAMPIYON) + "/"
				+ bot(s, Takimlar.KIRMIZI).getAttached(Sampiyonlar.SECILI_SAMPIYON) + "/" + bot(s, Takimlar.MAVI).gameMode());
		kontrol("tercih edilen şampiyonlar kilitlendi, macera modu", secim, secim.equals("kasif/tas_dev/ADVENTURE"));
		boolean minimapte = sv.computeOnServer(s -> Mac.katilimcilar(s).containsAll(Botlar.hepsi()));
		kontrol("botlar katılımcı (minimap ve sis bunları kullanır)", minimapte, minimapte);
		c.waitTicks(40);
		String esya = sv.computeOnServer(s -> Mac.istatistik(bot(s, Takimlar.MAVI)).esyalar + " " + Mac.istatistik(bot(s, Takimlar.KIRMIZI)).esyalar);
		// Başlangıç eşyaları şampiyonun önerisinden (mac/Oneriler: Kaşif = Doran'ın Kılıcı, Taş Dev = Doran'ın Yüzüğü) + iksir
		List<String> beklenen = sv.computeOnServer(s -> {
			List<String> l = new ArrayList<>();
			for (String takim : List.of(Takimlar.MAVI, Takimlar.KIRMIZI)) {
				Bot b = bot(s, takim);
				l.addAll(com.kuzencraft.sampiyonlar.mac.Oneriler.blok(com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get(b.getAttached(Sampiyonlar.SECILI_SAMPIYON)), b.zeka().rol(), "baslangic"));
			}
			return l;
		});
		kontrol("üste şampiyonun başlangıç eşyaları alındı " + beklenen, esya,
				!beklenen.isEmpty() && esya.contains("can_iksiri") && new java.util.HashSet<>(beklenen).stream().allMatch(esya::contains));
		// Maç tablosu yalnız kadroya ve maçın dünyasındaki izleyiciye gider (Ar-Ge 9 U5): takımsız test oyuncusu Vadi'ye gelsin
		sv.runCommand("execute in sampiyonlar:vadi run tp " + gercekAd(sv) + " " + TestHaritasi.merkez(60) + " 0 90");
		c.waitTicks(40);
		String tablo = c.computeOnClient(mc -> {
			StringBuilder sb = new StringBuilder();
			for (var satir : com.kuzencraft.sampiyonlar.client.TabEkrani.tablo.satirlar()) sb.append(satir.ad()).append(' ');
			return sb.toString().trim();
		});
		kontrol("modun Tab skor tablosunda botlar", tablo, tablo.contains("BotMavi1") && tablo.contains("BotKirmizi1"));
	}

	// --- Koridor, minyon, kule kuralı ----------------------------------------------------------------------

	private void koridorVeMinyon() {
		double[] once = sv.computeOnServer(s -> new double[] {bot(s, Takimlar.MAVI).zeka().koridorIlerlemesi(), bot(s, Takimlar.KIRMIZI).zeka().koridorIlerlemesi()});
		Map<String, Integer> durumlar = new TreeMap<>();
		int kuleIhlal = 0, ornek = 0, t = 0;
		boolean minyonKesildi = false;
		double[] sonra = once;
		while (t < 20 * 75) {
			c.waitTicks(10);
			t += 10;
			Object[] o = sv.computeOnServer(s -> {
				int ihlal = 0;
				StringBuilder d = new StringBuilder();
				for (Bot b : Botlar.hepsi()) {
					d.append(b.zeka().durum).append(',');
					String takim = Takimlar.takimi(b);
					for (VadiYapisi y : Yapilar.hepsi()) {
						if (!(y instanceof Kule k) || !k.isAlive() || k.getTeam() == null || takim.equals(k.getTeam().getName())) continue;
						if (!k.sekilIcinde(b.getX(), b.getZ(), 0)) continue;
						boolean dost = false;
						for (Minyon m : Minyonlar.canli()) if (m.isAlive() && takim.equals(m.takim()) && k.sekilIcinde(m.getX(), m.getZ(), 0.5)) dost = true;
						if (!dost) ihlal++;
					}
				}
				int kesilen = 0;
				for (Bot b : Botlar.hepsi()) kesilen += Mac.istatistik(b).minyon;
				return new Object[] {ihlal, d.toString(), kesilen,
						new double[] {bot(s, Takimlar.MAVI).zeka().koridorIlerlemesi(), bot(s, Takimlar.KIRMIZI).zeka().koridorIlerlemesi()}};
			});
			kuleIhlal += (int) o[0];
			ornek += 2;
			for (String d : ((String) o[1]).split(",")) if (!d.isEmpty()) durumlar.merge(d, 1, Integer::sum);
			// En ileri nokta (F36), bitiş anındaki konum değil: tohumsuz benzetimde bot minyon/kule hasarıyla geri çekilip ya da
			// geri çağırıp ölçüm anında üste olabilir; "koridora yürüdü" sorusunu en ilerisi cevaplar
			double[] simdi = (double[]) o[3];
			sonra = new double[] {Math.max(sonra[0], simdi[0]), Math.max(sonra[1], simdi[1])};
			if (t == 20 * 30) {
				sv.runCommand("execute in sampiyonlar:vadi run tp " + gercekAd(sv) + " " + TestHaritasi.merkez(38) + " 0 90");
				c.waitTicks(20);
				t += 20;
				c.takeScreenshot("bot-koridor");
			}
			if ((int) o[2] >= 2 && t > 20 * 30) {
				minyonKesildi = true;
				break;
			}
		}
		yaz("karar dağılımı: " + durumlar);
		kontrol("botlar orta koridora yürüdü (en ileri: mavi " + fmt(once[0]) + "→" + fmt(sonra[0]) + ", kırmızı " + fmt(once[1]) + "→" + fmt(sonra[1]) + ")",
				fmt(sonra[0]) + "/" + fmt(sonra[1]), sonra[0] - once[0] > 50 && sonra[1] - once[1] > 50);
		int kesilen = sv.computeOnServer(s -> {
			int k = 0;
			for (Bot b : Botlar.hepsi()) k += Mac.istatistik(b).minyon;
			return k;
		});
		kontrol("botlar minyon kesti (toplam CS, " + t / 20 + " sn / 75)", kesilen, minyonKesildi && kesilen >= 2);
		kontrol("dost minyonu yokken rakip kulesinin menzilinde (örneklerin %)", kuleIhlal + "/" + ornek, kuleIhlal * 10 <= ornek);
		String altin = sv.computeOnServer(s -> Mac.istatistik(bot(s, Takimlar.MAVI)).altin + "/" + Mac.istatistik(bot(s, Takimlar.MAVI)).seviye);
		yaz("mavi bot altın/seviye: " + altin);
	}

	// --- Savaş (yetenek), düşük can (kaçış, geri çağırma) ---------------------------------------------------------

	private void savasVeKacis() {
		// İki botu orta koridorda (kulelerden uzak) karşı karşıya getir
		int[] once = sv.computeOnServer(s -> {
			Bot m = bot(s, Takimlar.MAVI), k = bot(s, Takimlar.KIRMIZI);
			ServerLevel l = VadiBoyutu.seviye(s);
			m.teleportTo(l, 84.5, VadiNoktalari.guvenliY(l, 84.5, 10, 64.5), 64.5, java.util.Set.of(), 45, 0, true);
			k.teleportTo(l, 90.5, VadiNoktalari.guvenliY(l, 90.5, 10, 70.5), 70.5, java.util.Set.of(), -135, 0, true);
			for (Bot b : new Bot[] {m, k}) {
				b.setHealth(b.getMaxHealth());
				com.kuzencraft.sampiyonlar.champion.AbilityManager.sayaclariSifirla(b); // koridordaki bekleme süreleri bitsin
				var ps = com.kuzencraft.sampiyonlar.champion.AbilityManager.durum(b);
				ps.statlar.mana = ps.statlar.maxMana();
			}
			// Mavinin can üstünlüğü var (takas fırsatı); kırmızı ölmek üzere değil (kovalanacak kadar düşük değil)
			k.setHealth(k.getMaxHealth() * 0.6F);
			return new int[] {m.zeka().yetenekSayisi, k.zeka().yetenekSayisi, m.zeka().takasSayisi};
		});
		sv.runCommand("execute in sampiyonlar:vadi run tp " + gercekAd(sv) + " 80.5 22 58.5 -40 45");
		int t = 0;
		int[] sonra = once;
		float[] can = {0, 0};
		// Takas kısa sürmeli: "takas" kararının art arda en uzun süresi; sonra geri çekilme (takas dışı karar)
		int seri = 0, enUzunSeri = 0;
		boolean takasSonrasiCekildi = false;
		Map<String, Integer> durumlar = new TreeMap<>();
		while (t < 20 * 12) {
			c.waitTicks(10);
			t += 10;
			if (t == 60) c.takeScreenshot("bot-savas");
			Object[] o = sv.computeOnServer(s -> new Object[] {
					new int[] {bot(s, Takimlar.MAVI).zeka().yetenekSayisi, bot(s, Takimlar.KIRMIZI).zeka().yetenekSayisi, bot(s, Takimlar.MAVI).zeka().takasSayisi},
					new float[] {bot(s, Takimlar.MAVI).getHealth() / bot(s, Takimlar.MAVI).getMaxHealth(),
							bot(s, Takimlar.KIRMIZI).getHealth() / bot(s, Takimlar.KIRMIZI).getMaxHealth()},
					bot(s, Takimlar.MAVI).zeka().durum});
			sonra = (int[]) o[0];
			can = (float[]) o[1];
			String d = (String) o[2];
			durumlar.merge(d, 1, Integer::sum);
			if (d.equals("takas")) {
				seri++;
				enUzunSeri = Math.max(enUzunSeri, seri);
			} else {
				if (seri > 0 && !d.equals("oldur")) takasSonrasiCekildi = true;
				seri = 0;
			}
			if (takasSonrasiCekildi && t >= 20 * 6) break;
		}
		yaz("1v1 mavi karar dağılımı: " + durumlar);
		kontrol("can üstünlüğündeki mavi bot takas yaptı / dürttü, yetenek kullandı (mavi " + once[0] + "→" + sonra[0] + ", kırmızı "
				+ once[1] + "→" + sonra[1] + ", takas " + once[2] + "→" + sonra[2] + ")",
				sonra[0] - once[0] + "/" + (sonra[2] - once[2]), sonra[0] > once[0] && (sonra[2] > once[2] || durumlar.containsKey("durt")));
		// Bilgi: dürtme yetenekleri ıskalayabilir; takasın kendisi yukarıda ölçülür
		yaz("1v1 can oranları (mavi/kırmızı, kırmızı 0.60'tan başladı): " + fmt(can[0]) + "/" + fmt(can[1]));
		kontrol("takas kısa sürdü, sonra geri çekildi (en uzun takas serisi " + enUzunSeri * 10 / 20.0 + " sn)",
				enUzunSeri + "/" + takasSonrasiCekildi, enUzunSeri <= 8 && (takasSonrasiCekildi || durumlar.containsKey("durt")));

		// Düşük can: mavi bot kaçar, güvende geri çağırır, üste döner. Kırmızı bot kendi üssüne: tam canlı rakip %15 canlı
		// botu yanı başında (rünlerle) bir iki vuruşta öldürebilir; burada ölçülen kaçış ve geri çağırma.
		double ilk = sv.computeOnServer(s -> {
			Bot k = bot(s, Takimlar.KIRMIZI);
			ServerLevel l = VadiBoyutu.seviye(s);
			VadiNoktalari.Us us = VadiNoktalari.get(s).us(Takimlar.KIRMIZI);
			k.teleportTo(l, us.x, VadiNoktalari.guvenliY(l, us.x, us.y, us.z), us.z, java.util.Set.of(), us.yaw, 0, true);
			Bot m = bot(s, Takimlar.MAVI);
			m.setHealth(m.getMaxHealth() * 0.15F);
			return m.zeka().koridorIlerlemesi();
		});
		c.waitTicks(40);
		String kacis = sv.computeOnServer(s -> {
			Bot m = bot(s, Takimlar.MAVI);
			return m.zeka().geriCekiliyor() + "/" + m.zeka().durum;
		});
		kontrol("düşük canda geri çekilmeye başladı", kacis, kacis.startsWith("true/"));
		boolean cagirdi = false, usde = false;
		double enGeri = ilk;
		t = 0;
		while (t < 20 * 40 && !usde) {
			c.waitTicks(10);
			t += 10;
			Object[] o = sv.computeOnServer(s -> {
				Bot m = bot(s, Takimlar.MAVI);
				return new Object[] {GeriCagir.kanalda(m), Dukkan.dukkanda(m) && !Mac.oluMu(m), m.zeka().koridorIlerlemesi(), Mac.oluMu(m)};
			});
			cagirdi |= (boolean) o[0];
			usde = (boolean) o[1];
			enGeri = Math.min(enGeri, (double) o[2]);
			if ((boolean) o[3]) {
				yaz("mavi bot kaçarken öldü (rakip yetişti)");
				break;
			}
		}
		kontrol("kaçarken koridorda geri gitti (" + fmt(ilk) + "→" + fmt(enGeri) + ")", fmt(ilk - enGeri), ilk - enGeri > 4 || usde);
		kontrol("geri çağırdı ve üsse döndü (" + t / 20 + " sn)", cagirdi + "/" + usde, cagirdi && usde);
		c.waitTicks(100);
		String iyilesti = sv.computeOnServer(s -> {
			Bot m = bot(s, Takimlar.MAVI);
			return fmt(m.getHealth() / m.getMaxHealth()) + "/" + m.zeka().durum;
		});
		yaz("üste 5 sn sonra can/durum: " + iyilesti);
	}

	// --- Ölüm, skor, yeniden doğma -------------------------------------------------------------------------

	private void olumVeDogma() {
		String olum = sv.computeOnServer(s -> {
			Bot m = bot(s, Takimlar.MAVI), k = bot(s, Takimlar.KIRMIZI);
			ServerLevel l = VadiBoyutu.seviye(s);
			k.setHealth(1);
			com.kuzencraft.sampiyonlar.stat.Hasar.ver(m, k, 1.0E5, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK, false);
			return Mac.oluMu(k) + "/" + k.gameMode() + "/" + Mac.istatistik(k).olum + "/" + Mac.istatistik(m).oldurme + "/" + Mac.skor(Takimlar.MAVI);
		});
		kontrol("bot öldü: izleyici, ölüm/öldürme/skor işlendi", olum, olum.equals("true/SPECTATOR/1/1/1"));
		sv.runOnServer(s -> Mac.istatistik(bot(s, Takimlar.KIRMIZI)).oluSure = 30);
		c.waitTicks(50);
		String dogdu = sv.computeOnServer(s -> {
			Bot k = bot(s, Takimlar.KIRMIZI);
			VadiNoktalari.Us us = VadiNoktalari.get(s).us(Takimlar.KIRMIZI);
			return Mac.oluMu(k) + "/" + k.gameMode() + "/" + (Math.hypot(k.getX() - us.x, k.getZ() - us.z) < 6) + "/" + fmt(k.getHealth() / k.getMaxHealth());
		});
		kontrol("süre dolunca kendi üssünde, tam canla doğdu", dogdu, dogdu.equals("false/ADVENTURE/true/1.00"));
		c.waitTicks(160);
		String ilerleme = sv.computeOnServer(s -> {
			Bot k = bot(s, Takimlar.KIRMIZI);
			VadiNoktalari.Us us = VadiNoktalari.get(s).us(Takimlar.KIRMIZI);
			return fmt(Math.hypot(k.getX() - us.x, k.getZ() - us.z)) + "/" + k.zeka().durum;
		});
		kontrol("doğduktan sonra 8 sn'de üsten koridora çıktı (fıskiyeden uzaklık)", ilerleme, Double.parseDouble(ilerleme.split("/")[0]) > 25);
	}

	protected void temizle() {
		sv.runOnServer(Mac::iptal);
		int n = sv.computeOnServer(s -> {
			s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "vadi bot temizle");
			return Botlar.hepsi().size() + s.getPlayerList().getPlayers().size() * 100;
		});
		c.waitTicks(10);
		boolean tabdaYok = c.computeOnClient(mc -> mc.getConnection().getPlayerInfo("BotMavi1") == null);
		kontrol("temizle: bot kalmadı, oyuncu listesinde yalnız test oyuncusu, Tab'dan silindi", n + "/" + tabdaYok, n == 100 && tabdaYok);
	}

	// --- Rol dağılımı ---------------------------------------------------------------------------------------------

	protected static ServerPlayer oyuncu(MinecraftServer s) {
		for (ServerPlayer p : s.getPlayerList().getPlayers()) if (!(p instanceof Bot)) return p;
		return null;
	}

	private static String roller(MinecraftServer s, String takim) {
		List<String> l = new ArrayList<>();
		for (Bot b : Botlar.hepsi()) if (takim.equals(Takimlar.takimi(b))) l.add(b.zeka().rol());
		java.util.Collections.sort(l);
		return String.join(",", l);
	}

	/**
	 * Oyuncu mavi takımda orta rolündeyken doldur: dört mavi bot kalan rolleri (üst, orman, nişancı, destek) birer kez alır,
	 * şampiyonları role uygun. Oyuncu ormana geçince ormancı bot ortaya geçer (şampiyonu da). Sonra oyuncu takımdan çıkar.
	 */
	private void rolDagilimi() {
		sv.runOnServer(s -> {
			ServerPlayer p = oyuncu(s);
			Takimlar.katil(p, Takimlar.MAVI);
			Roller.sec(p, "orta");
		});
		sv.runCommand("vadi bot doldur");
		c.waitTicks(30);
		String r = sv.computeOnServer(s -> roller(s, Takimlar.MAVI) + " | " + roller(s, Takimlar.KIRMIZI));
		kontrol("oyuncu orta: mavi botlar kalan rolleri aldı (alt=nişancı, destek de alt koridorda), kırmızı tam", r,
				r.equals("alt,destek,orman,ust | alt,destek,orman,orta,ust"));
		String uyum = sv.computeOnServer(s -> {
			StringBuilder sb = new StringBuilder();
			for (Bot b : Botlar.hepsi()) if (!Botlar.rolUyumlu(b)) sb.append(b.getScoreboardName()).append('/').append(b.zeka().rol()).append('/').append(b.getAttached(Sampiyonlar.SECILI_SAMPIYON)).append(' ');
			return sb.toString().trim();
		});
		kontrol("her botun şampiyonu rolüne uygun (nişancı alt, destek destek, büyücü orta...)", uyum.isEmpty() ? "hepsi" : uyum, uyum.isEmpty());
		String ormanci = sv.computeOnServer(s -> {
			for (Bot b : Botlar.hepsi()) {
				if (!Takimlar.MAVI.equals(Takimlar.takimi(b)) || !b.zeka().rol().equals("orman")) continue;
				String[] buyu = com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.secili(b);
				return b.getScoreboardName() + "/" + buyu[0] + "," + buyu[1];
			}
			return "yok";
		});
		kontrol("mavi ormancı botun büyülerinde Çarpma var", ormanci, ormanci.contains("carpma"));
		String buyuUyum = sv.computeOnServer(s -> {
			StringBuilder sb = new StringBuilder();
			for (Bot b : Botlar.hepsi()) {
				String[] beklenen = Botlar.buyuCifti(b.getAttached(Sampiyonlar.SECILI_SAMPIYON), b.zeka().rol());
				String[] var = com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.secili(b);
				if (beklenen == null || !beklenen[0].equals(var[0]) || !beklenen[1].equals(var[1])) sb.append(b.getScoreboardName()).append('/').append(String.join(",", var)).append(' ');
			}
			return sb.toString().trim();
		});
		kontrol("her botun büyüleri rol/şampiyon tablosundaki çift (buyuSecimi)", buyuUyum.isEmpty() ? "hepsi" : buyuUyum, buyuUyum.isEmpty());
		sv.runOnServer(s -> Roller.sec(oyuncu(s), "orman"));
		c.waitTicks(30);
		String yeni = sv.computeOnServer(s -> {
			Bot eski = null;
			for (Bot b : Botlar.hepsi()) if (b.getScoreboardName().equals(ormanci.split("/")[0])) eski = b;
			return roller(s, Takimlar.MAVI) + " | " + (eski == null ? "-" : eski.zeka().rol() + "/" + Botlar.rolUyumlu(eski) + "/"
					+ String.join(",", com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.secili(eski)));
		});
		kontrol("oyuncu ormana geçti: ormancı bot ortaya geçti, şampiyonu orta uyumlu, Çarpma bırakıldı", yeni,
				yeni.startsWith("alt,destek,orta,ust | orta/true/") && !yeni.contains("carpma"));
		sv.runOnServer(s -> {
			ServerPlayer p = oyuncu(s);
			Roller.sec(p, "");
			Takimlar.katil(p, null);
		});
	}

	/** Noktaya en yakın koridor ve uzaklığı ("orta:3.2"). */
	private static String enYakinKoridor(MinecraftServer s, net.minecraft.world.phys.Vec3 p) {
		String en = "-";
		double enD = Double.MAX_VALUE;
		for (String k : new String[] {"ust", "orta", "alt"}) {
			List<net.minecraft.world.phys.Vec3> yol = VadiNoktalari.get(s).koridor(k);
			for (int i = 0; i + 1 < yol.size(); i++) {
				var a = yol.get(i);
				var b = yol.get(i + 1);
				double dx = b.x - a.x, dz = b.z - a.z, uz = dx * dx + dz * dz;
				double u = uz < 1.0E-6 ? 0 : Math.max(0, Math.min(1, ((p.x - a.x) * dx + (p.z - a.z) * dz) / uz));
				double d = Math.hypot(p.x - (a.x + dx * u), p.z - (a.z + dz * u));
				if (d < enD) {
					enD = d;
					en = k;
				}
			}
		}
		return en + ":" + fmt(enD);
	}

	private static String koridorOf(String rol) {
		return switch (rol) {
			case "ust" -> "ust";
			case "alt", "destek" -> "alt";
			case "orman" -> "orman";
			default -> "orta";
		};
	}

	/** Takımın kendi yarısında kesilmiş (yeniden doğmayı bekleyen) kamp sayısı. */
	private static int kesilenKamp(MinecraftServer s, String takim) {
		VadiNoktalari n = VadiNoktalari.get(s);
		var kendi = n.us(takim).konum();
		var karsi = n.us(Takimlar.MAVI.equals(takim) ? Takimlar.KIRMIZI : Takimlar.MAVI).konum();
		int k = 0;
		for (Orman.Kamp kamp : Orman.kamplar()) {
			double dk = Math.hypot(kamp.merkez.x - kendi.x, kamp.merkez.z - kendi.z), dr = Math.hypot(kamp.merkez.x - karsi.x, kamp.merkez.z - karsi.z);
			// İlk doğuş en geç 1:07; ondan sonraki bir doğma zamanı = kamp kesildi
			if (dk <= dr && kamp.dogacak() > 67 * 20) k++;
		}
		return k;
	}

	/**
	 * Maçın ilk dakikası: her koridor botu kendi koridorunda, ormancı kendi ormanında; sonra ormancılar kamp kesip Çarpma
	 * kullanıyor, her takımın her koridorunda minyon kesiliyor, hiçbir bot uzun süre takas (kovalama) yapmıyor.
	 */
	private void koridorlarVeOrman() {
		String yerler = sv.computeOnServer(s -> {
			StringBuilder hata = new StringBuilder(), hepsi = new StringBuilder();
			for (Bot b : Botlar.hepsi()) {
				String rol = b.zeka().rol();
				String yer = enYakinKoridor(s, b.position());
				hepsi.append(b.getScoreboardName()).append('/').append(rol).append('→').append(yer).append('/').append(b.zeka().durum).append(' ');
				boolean tamam;
				if (rol.equals("orman")) {
					double enYakinKamp = Double.MAX_VALUE;
					for (Orman.Kamp k : Orman.kamplar()) enYakinKamp = Math.min(enYakinKamp, Math.hypot(k.merkez.x - b.getX(), k.merkez.z - b.getZ()));
					tamam = b.zeka().durum.startsWith("orman") && enYakinKamp < 16;
				} else {
					String[] y = yer.split(":");
					tamam = y[0].equals(koridorOf(rol)) && Double.parseDouble(y[1]) < 12 && b.zeka().koridorIlerlemesi() > 20;
				}
				if (!tamam) hata.append(b.getScoreboardName()).append('/').append(rol).append('→').append(yer).append('/').append(b.zeka().durum).append(' ');
			}
			yaz("1. dakika konumlar: " + hepsi);
			return hata.toString().trim();
		});
		kontrol("~1. dakikada her bot kendi koridorunda, ormancılar kendi ormanında", yerler.isEmpty() ? "hepsi" : yerler, yerler.isEmpty());

		Map<String, Integer> seri = new java.util.HashMap<>(), enUzun = new java.util.HashMap<>();
		Map<String, List<String>> takasIz = new java.util.concurrent.ConcurrentHashMap<>(), enUzunIz = new TreeMap<>();
		Map<String, Integer> durumlar = new TreeMap<>();
		int t = 0;
		boolean bitti = false;
		String ozet = "";
		while (t < 20 * 150 && !bitti) {
			c.waitTicks(10);
			t += 10;
			Object[] o = sv.computeOnServer(s -> {
				StringBuilder d = new StringBuilder();
				for (Bot b : Botlar.hepsi()) {
					d.append(b.getScoreboardName()).append('=').append(b.zeka().durum).append(',');
					// Uzun takasın nedeni: rol, can, gerekçe (BotTakas), hedef
					if (b.zeka().durum.equals("takas")) {
						var h = b.zeka().saldiriHedefi();
						takasIz.computeIfAbsent(b.getScoreboardName(), x -> new ArrayList<>()).add(String.format(Locale.ROOT, "%.0fs %s can=%.2f hedef=%s %s",
								Mac.oyunSuresi() / 20.0, b.zeka().rol(), b.getHealth() / b.getMaxHealth(), h == null ? "-" : h.getScoreboardName(), b.zeka().takasGerekcesi()));
					} else takasIz.remove(b.getScoreboardName());
				}
				// Koridor (takım/koridor) başına CS
				Map<String, Integer> cs = new TreeMap<>();
				int carpma = 0;
				for (Bot b : Botlar.hepsi()) {
					String k = koridorOf(b.zeka().rol());
					if (!k.equals("orman")) cs.merge(Takimlar.takimi(b) + "/" + k, Mac.istatistik(b).minyon, Integer::sum);
					carpma += b.zeka().carpmaSayisi;
				}
				int km = kesilenKamp(s, Takimlar.MAVI), kk = kesilenKamp(s, Takimlar.KIRMIZI);
				boolean csTamam = cs.size() == 6 && !cs.containsValue(0);
				return new Object[] {d.toString(), csTamam && km >= 2 && kk >= 2 && carpma >= 1,
						"cs=" + cs + " kamp mavi=" + km + " kırmızı=" + kk + " çarpma=" + carpma + " süre=" + Mac.oyunSuresi() / 20 + " sn"};
			});
			for (String x : ((String) o[0]).split(",")) {
				if (x.isEmpty()) continue;
				String[] a = x.split("=", 2);
				String d = a.length > 1 ? a[1] : "";
				durumlar.merge(d, 1, Integer::sum);
				int n = d.equals("takas") ? seri.getOrDefault(a[0], 0) + 1 : 0;
				seri.put(a[0], n);
				if (n > enUzun.getOrDefault(a[0], 0) && n > 8) enUzunIz.put(a[0], new ArrayList<>(takasIz.getOrDefault(a[0], List.of())));
				enUzun.merge(a[0], n, Math::max);
			}
			ozet = (String) o[2];
			bitti = (boolean) o[1] && t >= 20 * 20;
			if (t == 20 * 40) {
				sv.runCommand("execute in sampiyonlar:vadi run tp " + gercekAd(sv) + " " + TestHaritasi.merkez(60) + " 0 90");
				c.takeScreenshot("bot-5v5-orman");
			}
		}
		yaz("5v5 karar dağılımı: " + durumlar);
		yaz("5v5 orman/koridor: " + ozet + " (" + t / 20 + " sn izlendi)");
		kontrol("her takımın her koridorunda minyon kesildi, iki ormancı da en az 2 kamp kesti, Çarpma kullanıldı", ozet, bitti);
		int enUzunSeri = 0;
		for (int x : enUzun.values()) enUzunSeri = Math.max(enUzunSeri, x);
		for (var e : enUzunIz.entrySet()) yaz("uzun takas " + e.getKey() + ": " + e.getValue());
		kontrol("hiçbir bot 4 sn'den uzun takas yapmadı (kovalamadı)", enUzunSeri * 10 / 20.0 + " sn", enUzunSeri <= 8);
	}

	// --- 5v5 bot maçı: sunucu tick süresi ----------------------------------------------------------------------

	private void performans() {
		sv.runCommand("vadi bot doldur");
		int adet = sv.computeOnServer(s -> Botlar.hepsi().size());
		kontrol("doldur: iki takım 5'er bot", adet, adet == 10);
		sv.computeOnServer(Mac::baslat);
		int t = 0;
		while (Mac.asama() != Mac.Asama.OYUN && t < 20 * 60) {
			c.waitTicks(20);
			t += 20;
		}
		kontrol("5v5 bot maçı başladı (yasak + seçim " + t / 20 + " sn)", Mac.asama(), Mac.asama() == Mac.Asama.OYUN);
		sv.runCommand("execute in sampiyonlar:vadi run tp " + gercekAd(sv) + " " + TestHaritasi.merkez(60) + " 0 90");
		c.waitTicks(20 * 25); // ilk dalga (0:30) çıkana kadar koridorlara yürüsünler
		long[] once = sv.computeOnServer(s -> new long[] {Botlar.zekaNs, Botlar.zekaTick});
		long t0 = System.nanoTime();
		List<Long> tickler = new ArrayList<>();
		for (int i = 0; i < 30; i++) {
			c.waitTicks(20);
			tickler.add(sv.computeOnServer(MinecraftServer::getAverageTickTimeNanos));
		}
		long gecen = System.nanoTime() - t0;
		long[] sonra = sv.computeOnServer(s -> new long[] {Botlar.zekaNs, Botlar.zekaTick});
		c.takeScreenshot("bot-5v5");
		long enFazla = 0, toplam = 0;
		for (long x : tickler) {
			enFazla = Math.max(enFazla, x);
			toplam += x;
		}
		double ort = toplam / (double) tickler.size() / 1.0E6;
		double zeka = (sonra[0] - once[0]) / (double) Math.max(1, sonra[1] - once[1]) / 1.0E6;
		String durum = sv.computeOnServer(s -> {
			StringBuilder sb = new StringBuilder();
			int minyon = 0;
			for (Minyon m : Minyonlar.canli()) if (m.isAlive()) minyon++;
			sb.append("minyon=").append(minyon).append(" cs=");
			int cs = 0;
			for (Bot b : Botlar.hepsi()) cs += Mac.istatistik(b).minyon;
			sb.append(cs).append(" skor=").append(Mac.skor(Takimlar.MAVI)).append('-').append(Mac.skor(Takimlar.KIRMIZI)).append(" roller=");
			for (Bot b : Botlar.hepsi()) sb.append(b.zeka().rol()).append(':').append(b.zeka().durum).append(' ');
			return sb.toString();
		});
		yaz("5v5: " + durum);
		yaz(String.format(Locale.ROOT, "5v5 performans: ortalama tick %.2f ms (en kötü 1 sn ort. %.2f ms), bot zekası %.3f ms/tick, 600 tick %.1f sn sürdü",
				ort, enFazla / 1.0E6, zeka, gecen / 1.0E9));
		kontrol("10 bot + minyonlar: ortalama sunucu tick'i 50 ms altında", fmt(ort) + " ms", ort < 50);
		kontrol("bot zekası tick başına 5 ms altında (10 bot)", fmt(zeka) + " ms", zeka < 5);
		boolean gizliHedefYok = sv.computeOnServer(s -> {
			for (Bot b : Botlar.hepsi()) {
				var h = b.zeka().saldiriHedefi();
				if (h != null && Sis.gizliMi(Takimlar.takimi(b), h)) return false;
			}
			return true;
		});
		kontrol("hiçbir bot sisteki (görmediği) birime saldırmıyor", gizliHedefYok, gizliHedefYok);
		koridorlarVeOrman();
		sv.runOnServer(s -> {
			Mac.iptal(s);
			Botlar.temizle(s);
		});
		c.waitTicks(10);
		boolean bitti = sv.computeOnServer(s -> s.getPlayerList().getPlayers().size() == 1 && s.getPlayerList().getPlayers().getFirst().gameMode() != GameType.ADVENTURE
				|| s.getPlayerList().getPlayers().size() == 1);
		kontrol("maç iptal + temizle sonrası yalnız test oyuncusu", bitti, bitti);
	}

	private static String fmt(double d) {
		return String.format(Locale.ROOT, "%.2f", d);
	}
}

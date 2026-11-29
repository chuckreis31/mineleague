package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.RunHud;
import com.kuzencraft.sampiyonlar.client.RunSecimEkrani;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.OlumOzeti;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Runler;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Rünler (stat/Runler): sayfa kuralları ve öneri, stat parçaları, uygulanan her ana rün için bir sayısal ölçüm (antrenman
 * kuklasına; seviye 18 kum havuzu), seçili küçük rünler, HUD eşitlemesi ve rün seçim ekranı (gerçek fare tıklamasıyla).
 * Güncel yamada eklenen dokuz rün: Doruk Büyüsü, Suda Yürüme, Hexflash maç dışında; Mühürsüz Büyü Kitabı, Büyülü Ayakkabı,
 * Bisküvi, Altıncı His, Üç İksir, Derin Totem maçta (dükkân, maç saati, totemler).
 * Beklenen hasarlar {@link Hasar#sonMiktar} ile (kukla zırhsız, ayar çarpanları dahil).
 */
public class RunTest extends TestTabani {
	public RunTest() {
		bicim = "%.3f";
	}

	/** Etkisiz küçük rünler: ana rünün ölçümüne karışmasınlar (oyuncu tam canda, maç dışında). */
	private static String sayfa(String ana, String parcalar) {
		String agac = Runler.agac(ana);
		String kucuk = switch (agac) {
			case "kesinlik" -> "can_emme,efsane_hiz,son_direnis";
			case "hukmetme" -> "kan_tadi,urkutucu_hatiralar,nihai_avci";
			case "buyuculuk" -> "bulut_pelerini,suratlilik,firtina_toplama";
			case "azim" -> "yasam_pinari,kondisyon,sarsilmaz";
			default -> "geri_odeme,zaman_tonigi,kozmik_icgoru";
		};
		String ikincil = agac.equals("ilham") ? "suratlilik,firtina_toplama" : "zaman_tonigi,kozmik_icgoru";
		return ana + "," + kucuk + "," + ikincil + "," + parcalar;
	}

	private static String sayfa(String ana) {
		return sayfa(ana, "adaptif,adaptif,can");
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		boolean oneriKapali = Runler.oneriKapali;
		Runler.oneriKapali = false; // bu test önerilen sayfayı da ölçer
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runCommand("tp @p 0.5 -60 0.5 0 0");
			s.runOnServer(sv -> {
				Takimlar.katil(oyuncu(sv), Takimlar.MAVI);
				ModNetworking.sec(oyuncu(sv), "kral_muhafizi");
			});
			c.waitTicks(10);

			kurallar();
			parcalar();
			fatih();
			elektrikleme();
			seriSaldiri();
			tempo();
			cevikAyak();
			hasat();
			kilicYagmuru();
			kuyrukluYildiz();
			peri();
			firtinaAkini();
			olumAtesi();
			kavrayis();
			artciSarsinti();
			muhafiz();
			buzul();
			ilkDarbe();
			kucukRunler();
			dorukBuyusu();
			sudaYurume();
			hexflash();
			ekran();
			macliRunler();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> oyuncu(sv).removeAttached(Sampiyonlar.RUN_SAYFASI));
		} finally {
			Runler.oneriKapali = oneriKapali;
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Rün testleri başarısız: " + hatalar);
	}

	// --- Kurallar ---

	private void kurallar() {
		String[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			p.removeAttached(Sampiyonlar.RUN_SAYFASI);
			String oneri = Runler.sayfa(p).ana();
			String ayniAgac = Runler.sec(p, "fatih,zafer,efsane_hiz,son_direnis,zafer,olumcul_darbe,adaptif,adaptif,can");
			String yanlisSatir = Runler.sec(p, "fatih,zafer,efsane_hiz,son_direnis,kan_tadi,ucuz_vurus,adaptif,adaptif,can");
			String altinci = Runler.sec(p, "fatih,zafer,efsane_hiz,son_direnis,altinci_his,nihai_avci,adaptif,adaptif,can");
			int uygulanan = 0, toplam = 0;
			for (String a : Runler.agaclar()) for (int i = 0; i < 4; i++) for (String k : Runler.satirRunleri(a, i)) {
				toplam++;
				if (Runler.uygulandi(k)) uygulanan++;
			}
			String parca = Runler.sec(p, "fatih,zafer,efsane_hiz,son_direnis,kan_tadi,nihai_avci,can,adaptif,can");
			String iyi = Runler.sec(p, "elektrikleme,ani_darbe,urkutucu_hatiralar,nihai_avci,zafer,olumcul_darbe,adaptif,adaptif,can_olcekli");
			String kayit = p.getAttached(Sampiyonlar.RUN_SAYFASI);
			int hazirGecerli = 0;
			for (String h : Runler.hazirAdlari()) if (Runler.coz(Runler.hazir(h)) != null) hazirGecerli++;
			int oneriGecerli = 0;
			for (var ch : ChampionRegistry.all()) if (Runler.oneri(ch.id(), null) != null) oneriGecerli++;
			return new String[] {oneri, ayniAgac, yanlisSatir, altinci, parca, iyi, kayit, hazirGecerli + "/" + Runler.hazirAdlari().size(),
					oneriGecerli + "/" + ChampionRegistry.all().size(), uygulanan + "/" + toplam};
		});
		// Öneri veriden (runler.json → sampiyonOnerisi, u.gg); varsayılandan farklı olmalı ki şampiyona göre seçildiği ölçülsün
		String beklenenOneri = Runler.oneri("kral_muhafizi", null).ana(), varsayilan = Runler.oneri(null, null).ana();
		kontrol("oneri: Kral Muhafizi -> sampiyon onerisi " + beklenenOneri, 0, beklenenOneri.equals(r[0]) && !beklenenOneri.equals(varsayilan));
		kontrol("ikincil ana agactan olamaz", 0, r[1] != null);
		kontrol("ikincil ayni satirdan iki run olamaz", 0, r[2] != null);
		kontrol("Altinci His artik secilir", 0, r[3] == null);
		kontrol("butun runler uygulandi " + r[9], 0, r[9].split("/")[0].equals(r[9].split("/")[1]));
		kontrol("parca satiri yanlis (1. satirda can) reddedilir", 0, r[4] != null);
		kontrol("gecerli sayfa secildi ve kaydedildi", 0, r[5] == null && r[6] != null && r[6].startsWith("elektrikleme,"));
		kontrol("butun hazir sayfalar gecerli " + r[7], 0, r[7].split("/")[0].equals(r[7].split("/")[1]));
		kontrol("her sampiyonun onerisi gecerli " + r[8], 0, r[8].split("/")[0].equals(r[8].split("/")[1]));
		// Uygulanan ana rün sayısı (rapor)
		int[] ana = s.computeOnServer(sv -> {
			int n = 0, u = 0;
			for (String a : Runler.agaclar()) for (String k : Runler.satirRunleri(a, 0)) {
				n++;
				if (Runler.uygulandi(k)) u++;
			}
			return new int[] {u, n};
		});
		kontrol("uygulanan ana run " + ana[0] + "/" + ana[1], ana[0], ana[0] >= 15);
	}

	private void parcalar() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("fatih", "adaptif,adaptif,can"));
			return new double[] {st(sv).bonus("ad"), st(sv).bonus("can"), st(sv).bonus("ap")};
		});
		kontrol("2 uyarlanir parca SG'ci: +10.8 SG (18 x 0.6)", r[0], Math.abs(r[0] - 10.8) < 0.01 && r[2] == 0);
		kontrol("can parcasi: +65", r[1], Math.abs(r[1] - 65) < 0.01);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("fatih", "saldiri_hizi,hareket,sebat"));
			return new double[] {st(sv).bonus("saldiriHizi"), st(sv).bonus("hareket"), st(sv).sebat(), st(sv).bonus("yavaslamaDirenci")};
		});
		kontrol("saldiri hizi parcasi +%10", r2[0], Math.abs(r2[0] - 0.10) < 1e-6);
		kontrol("hareket parcasi +%2.5", r2[1], Math.abs(r2[1] - 0.025) < 1e-6);
		kontrol("sebat + yavaslama direnci %15", r2[2], Math.abs(r2[2] - 0.15) < 1e-6 && Math.abs(r2[3] - 0.15) < 1e-6);
		double[] r3 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("fatih", "yetenek_hizi,can_olcekli,can_olcekli"));
			return new double[] {st(sv).bonus("yetenekHizi"), st(sv).bonus("can")};
		});
		kontrol("yetenek hizi +8, artan can sv18 2 x 180", r3[1], Math.abs(r3[0] - 8) < 1e-6 && Math.abs(r3[1] - 360) < 0.01);
		// Büyücü: uyarlanır güç YG olur
		double[] r4 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			ModNetworking.sec(p, "isik_buyucusu");
			sec(p, sayfa("kuyruklu_yildiz", "adaptif,adaptif,can"));
			double[] x = {st(sv).bonus("ap"), st(sv).bonus("ad")};
			ModNetworking.sec(p, "kral_muhafizi");
			return x;
		});
		kontrol("buyucu: 2 uyarlanir parca +18 YG", r4[0], Math.abs(r4[0] - 18) < 0.01 && r4[1] == 0);
		c.waitTicks(5);
	}

	// --- Ana rünler ---

	private void fatih() {
		Kukla[] k = {null};
		s.runOnServer(sv -> {
			sec(oyuncu(sv), sayfa("fatih"));
			k[0] = kukla(sv);
		});
		for (int i = 0; i < 6; i++) {
			s.runOnServer(sv -> Hasar.ver(oyuncu(sv), k[0], 10, Hasar.Tur.FIZIKSEL, true));
			c.waitTicks(1);
		}
		c.waitTicks(6);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			int yuk = Runler.durum(p).fatih;
			double ek = st(sv).bonus("ad") - 10.8;
			p.setHealth(p.getMaxHealth() - 300);
			double can = p.getHealth();
			float kayip = Hasar.ver(p, k[0], 100, Hasar.Tur.FIZIKSEL, true);
			return new double[] {yuk, ek, p.getHealth() - can, kayip};
		});
		kontrol("Fatih: 6 yakin vurus = 12 yuk", r[0], r[0] == 12);
		kontrol("Fatih: 12 yuk x 2.56 = +30.72 SG", r[1], Math.abs(r[1] - 30.72) < 0.01);
		kontrol("Fatih: tam yukte hasarin %8'i iyilesme", r[2], Math.abs(r[2] - r[3] * 0.08) < 0.05);
		c.waitTicks(8);
		int[] hud = c.computeOnClient(mc -> new int[] {RunHud.durum.ana().equals("fatih") ? 1 : 0, RunHud.durum.yuk()});
		kontrol("HUD: ana run Fatih, 12 yuk", hud[1], hud[0] == 1 && hud[1] == 12);
		c.takeScreenshot("run-hud-fatih");
	}

	private void elektrikleme() {
		Kukla[] k = {null};
		s.runOnServer(sv -> {
			sec(oyuncu(sv), sayfa("elektrikleme"));
			k[0] = kukla(sv);
		});
		double[] h = new double[3];
		for (int i = 0; i < 3; i++) {
			int j = i;
			h[i] = s.computeOnServer(sv -> {
				double can = k[0].getHealth();
				Hasar.ver(oyuncu(sv), k[0], 20, Hasar.Tur.FIZIKSEL, j != 1);
				return can - k[0].getHealth();
			});
			c.waitTicks(1);
		}
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double bek = Hasar.sonMiktar(p, k[0], 240 + 0.1 * st(sv).bonusAd(), Runler.uyarlanir(p));
			return new double[] {bek, Runler.durum(p).anaHazir - p.level().getGameTime()};
		});
		kontrol("Elektrikleme: 3. isabet +240 (+%10 bonus SG)", h[2] - h[0], Math.abs(h[2] - h[0] - r[0]) < 0.1);
		kontrol("Elektrikleme: bekleme 20 sn", r[1], r[1] > 390 && r[1] <= 400);
	}

	private void seriSaldiri() {
		Kukla[] k = {null};
		s.runOnServer(sv -> {
			sec(oyuncu(sv), sayfa("seri_saldiri"));
			k[0] = kukla(sv);
		});
		double[] h = new double[3];
		for (int i = 0; i < 3; i++) {
			h[i] = s.computeOnServer(sv -> {
				double can = k[0].getHealth();
				EsyaPasifleri.isabetEtkileri(oyuncu(sv), k[0], true);
				return can - k[0].getHealth();
			});
			c.waitTicks(1);
		}
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double ayar = com.kuzencraft.sampiyonlar.Ayarlar.get().hasar("kral_muhafizi", false);
			float acik = Hasar.ver(p, k[0], 100, Hasar.Tur.GERCEK, false);
			return new double[] {160 * ayar, acik, ayar};
		});
		kontrol("Seri Saldiri: 3. vurus 160 uyarlanir", h[2], h[0] == 0 && Math.abs(h[2] - r[0]) < 0.1);
		kontrol("Seri Saldiri: acik hedefe %8 fazla", r[1], Math.abs(r[1] - 108 * r[2]) < 0.1);
	}

	private void tempo() {
		Kukla[] k = {null};
		s.runOnServer(sv -> {
			sec(oyuncu(sv), sayfa("olumcul_tempo"));
			k[0] = kukla(sv);
		});
		for (int i = 0; i < 6; i++) {
			s.runOnServer(sv -> EsyaPasifleri.isabetEtkileri(oyuncu(sv), k[0], true));
			c.waitTicks(1);
		}
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double hiz = st(sv).bonus("saldiriHizi");
			double can = k[0].getHealth();
			EsyaPasifleri.isabetEtkileri(p, k[0], true);
			double bek = Hasar.sonMiktar(p, k[0], 30 * (1 + st(sv).bonus("saldiriHizi")), Runler.uyarlanir(p));
			return new double[] {hiz, can - k[0].getHealth(), bek};
		});
		kontrol("Olumcul Tempo: 6 yuk x %6 = +%36 saldiri hizi", r[0], Math.abs(r[0] - 0.36) < 1e-6);
		kontrol("Olumcul Tempo: tam yukte 30 x (1 + bonus SH)", r[1], Math.abs(r[1] - r[2]) < 0.1);
	}

	private void cevikAyak() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("cevik_ayak"));
			Kukla k = kukla(sv);
			Runler.durum(p).enerji = 100;
			p.setHealth(p.getMaxHealth() - 500);
			double can = p.getHealth();
			EsyaPasifleri.isabetEtkileri(p, k, true);
			return new double[] {p.getHealth() - can, 160 + 0.1 * st(sv).bonusAd(), st(sv).bonus("hareket"), Runler.durum(p).enerji};
		});
		kontrol("Cevik Ayak: dolu vurus 160 (+%10 bonus SG) iyilestirir", r[0], Math.abs(r[0] - r[1]) < 0.1);
		kontrol("Cevik Ayak: %20 hareket hizi, enerji sifirlandi", r[2], Math.abs(r[2] - 0.2) < 1e-6 && r[3] == 0);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
	}

	private void hasat() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("hasat"));
			Kukla k = kukla(sv);
			k.setHealth(400);
			Hasar.ver(p, k, 10, Hasar.Tur.GERCEK, false);
			double h = 400 - k.getHealth();
			double bek = Hasar.sonMiktar(p, k, 10, Hasar.Tur.GERCEK) + Hasar.sonMiktar(p, k, 30 + 0.1 * st(sv).bonusAd(), Runler.uyarlanir(p));
			return new double[] {h, bek, Runler.durum(p).ruh};
		});
		kontrol("Karanlik Hasat: %50 altina 30 (+%10 bonus SG), 1 ruh", r[0], Math.abs(r[0] - r[1]) < 0.1 && r[2] == 1);
	}

	private void kilicYagmuru() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("kilic_yagmuru"));
			Kukla k = kukla(sv);
			double can = k.getHealth();
			EsyaPasifleri.isabetEtkileri(p, k, true);
			double bek = Hasar.sonMiktar(p, k, 20 + 0.12 * st(sv).bonusAd(), Hasar.Tur.GERCEK);
			return new double[] {can - k.getHealth(), bek, st(sv).bonus("saldiriHizi"), Runler.durum(p).yagmur, st(sv).bonus("saldiriHiziSiniri")};
		});
		kontrol("Kilic Yagmuru: vurus 20 (+%12 bonus SG) gercek", r[0], Math.abs(r[0] - r[1]) < 0.1);
		kontrol("Kilic Yagmuru: +%90 saldiri hizi, 2 vurus kaldi, sinir +1", r[2], Math.abs(r[2] - 0.9) < 1e-6 && r[3] == 2 && r[4] == 1);
	}

	private void kuyrukluYildiz() {
		Kukla[] k = {null};
		double[] once = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("kuyruklu_yildiz"));
			k[0] = kukla(sv);
			Hasar.ver(p, k[0], 10, Hasar.Tur.GERCEK, false);
			double mesafe = p.position().distanceTo(k[0].position()) * 56;
			double bek = Hasar.sonMiktar(p, k[0], (100 + 0.1 * st(sv).bonusAd()) * (1 + Math.min(1, mesafe / 750)), Runler.uyarlanir(p));
			return new double[] {k[0].getHealth(), bek};
		});
		c.waitTicks(25);
		double sonra = s.computeOnServer(sv -> (double) k[0].getHealth());
		kontrol("Kuyruklu Yildiz: 1 sn sonra 100 (+%10 bonus SG) x uzaklik", once[0] - sonra, Math.abs(once[0] - sonra - once[1]) < 0.1);
	}

	private void peri() {
		Kukla[] k = {null};
		double[] once = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("peri"));
			k[0] = kukla(sv);
			Hasar.ver(p, k[0], 10, Hasar.Tur.GERCEK, false);
			return new double[] {k[0].getHealth(), Hasar.sonMiktar(p, k[0], 50 + 0.1 * st(sv).bonusAd(), Runler.uyarlanir(p))};
		});
		c.waitTicks(6);
		double sonra = s.computeOnServer(sv -> (double) k[0].getHealth());
		kontrol("Peri: 50 (+%10 bonus SG) uyarlanir", once[0] - sonra, Math.abs(once[0] - sonra - once[1]) < 0.1);
	}

	private void firtinaAkini() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("firtina_akini"));
			Kukla k = kukla(sv);
			double h0 = st(sv).bonus("hareket");
			Hasar.ver(p, k, 200, Hasar.Tur.GERCEK, false);
			double h1 = st(sv).bonus("hareket");
			Hasar.ver(p, k, 100, Hasar.Tur.GERCEK, false);
			return new double[] {h0, h1, st(sv).bonus("hareket") - h0, st(sv).bonus("yavaslamaDirenci")};
		});
		kontrol("Firtina Akini: %20'de yok, %25'i gecince +%48 hiz, %50 yavaslama direnci", r[2],
				r[1] == r[0] && Math.abs(r[2] - 0.48) < 1e-6 && Math.abs(r[3] - 0.5) < 1e-6);
	}

	private void olumAtesi() {
		Kukla[] k = {null};
		double[] once = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("olum_atesi"));
			k[0] = kukla(sv);
			Hasar.ver(p, k[0], 10, Hasar.Tur.GERCEK, false);
			double tik = Hasar.sonMiktar(p, k[0], 12 + 0.07 * st(sv).bonusAd(), Hasar.Tur.BUYU);
			return new double[] {k[0].getHealth(), tik};
		});
		c.waitTicks(95);
		double sonra = s.computeOnServer(sv -> (double) k[0].getHealth());
		kontrol("Olum Atesi: tek hedef 4 sn, son tik %75 fazla (4.75 tik)", once[0] - sonra, Math.abs(once[0] - sonra - 4.75 * once[1]) < 0.2);
	}

	private void kavrayis() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("olumsuz_kavrayis"));
			Kukla k = kukla(sv);
			Runler.durum(p).kavrayisDolu = true;
			double can = k.getHealth();
			EsyaPasifleri.isabetEtkileri(p, k, true);
			return new double[] {can - k.getHealth(), Hasar.sonMiktar(p, k, p.getMaxHealth() * 0.035, Hasar.Tur.BUYU), Runler.durum(p).kaliciCan};
		});
		kontrol("Kavrayis: azami canin %3.5'i buyu hasari, +5 kalici can", r[0], Math.abs(r[0] - r[1]) < 0.1 && Math.abs(r[2] - 5) < 1e-6);
	}

	private void artciSarsinti() {
		Kukla[] k = {null};
		double[] once = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("artci_sarsinti"));
			k[0] = kukla(sv);
			double z0 = st(sv).bonus("zirh");
			Runler.baglamla(p, () -> KitleKontrol.sersemlet(k[0], 20));
			double bek = Hasar.sonMiktar(p, k[0], 120 + 0.08 * st(sv).bonusCan(), Hasar.Tur.BUYU);
			return new double[] {st(sv).bonus("zirh") - z0, st(sv).bonus("buyuDirenci"), k[0].getHealth(), bek};
		});
		kontrol("Artci Sarsinti: +45 zirh ve buyu direnci", once[0], Math.abs(once[0] - 45) < 1e-6 && once[1] >= 45);
		c.waitTicks(55);
		double sonra = s.computeOnServer(sv -> (double) k[0].getHealth());
		kontrol("Artci Sarsinti: 2.5 sn sonra 120 (+%8 bonus can) patlama", once[2] - sonra, Math.abs(once[2] - sonra - once[3]) < 0.1);
	}

	private void muhafiz() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("muhafiz"));
			Kukla k = kukla(sv);
			Runler.hasarAlindi(p, k, 100, Hasar.Tur.BUYU, false);
			double az = Destek.kalkanKalan(p, "run_muhafiz");
			Runler.hasarAlindi(p, k, 100, Hasar.Tur.BUYU, false);
			return new double[] {az, Destek.kalkanKalan(p, "run_muhafiz"), 150 + 0.06 * st(sv).bonusCan()};
		});
		kontrol("Muhafiz: 165 hasar esigini gecince 150 (+%6 bonus can) kalkan", r[1], r[0] == 0 && Math.abs(r[1] - r[2]) < 0.1);
	}

	private void buzul() {
		Kukla[] k = {null};
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("buzul"));
			k[0] = kukla(sv);
			Runler.baglamla(p, () -> KitleKontrol.kokle(k[0], 20));
		});
		c.waitTicks(8);
		double[] r = s.computeOnServer(sv -> new double[] {KitleKontrol.yavaslamaOrani(k[0]), 0.2 + 0.07 * st(sv).bonusAd() / 100});
		kontrol("Buzul: donmus bolgede %20 (+100 bonus SG basina %7) yavaslama", r[0], Math.abs(r[0] - r[1]) < 1e-6);
		c.takeScreenshot("run-buzul-isin");
	}

	private void ilkDarbe() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, sayfa("ilk_darbe"));
			Kukla k = kukla(sv);
			double bek = Hasar.sonMiktar(p, k, 100, Hasar.Tur.GERCEK);
			float h = Hasar.ver(p, k, 100, Hasar.Tur.GERCEK, false);
			return new double[] {h, bek, Runler.durum(p).anaHazir - p.level().getGameTime()};
		});
		kontrol("Ilk Darbe: savasa giris vurusu %7 fazla, bekleme 15 sn (sv18)", r[0], Math.abs(r[0] - r[1] * 1.07) < 0.1 && r[2] > 290 && r[2] <= 300);
	}

	// --- Küçük rünler ---

	private void kucukRunler() {
		// Zafer + Efsane: Çabukluk (kukla öldürme = şampiyon katılımı)
		double[] zafer = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, "fatih,zafer,efsane_cabukluk,son_direnis,zaman_tonigi,kozmik_icgoru,adaptif,adaptif,can");
			Kukla k = kukla(sv);
			double hiz0 = st(sv).bonus("saldiriHizi");
			p.setHealth(p.getMaxHealth() / 2);
			double can = p.getHealth(), eksik = p.getMaxHealth() - can;
			Hasar.ver(p, k, 5000, Hasar.Tur.GERCEK, false);
			double bek = eksik * 0.05 + p.getMaxHealth() * 0.025;
			return new double[] {p.getHealth() - can, bek, Runler.durum(p).efsanePuani, hiz0, st(sv).bonus("sihirdarBuyuHizi")};
		});
		kontrol("Zafer: eksik canin %5'i + azami canin %2.5'i", zafer[0], Math.abs(zafer[0] - zafer[1]) < 0.5);
		kontrol("Efsane: sampiyon katilimi 100 puan", zafer[2], zafer[2] == 100);
		kontrol("Efsane Cabukluk: yuksuz %3 saldiri hizi", zafer[3], Math.abs(zafer[3] - 0.03) < 1e-6);
		kontrol("Kozmik Icgoru: +18 sihirdar buyusu hizi", zafer[4], Math.abs(zafer[4] - 18) < 1e-6);
		c.waitTicks(6);
		double hiz = s.computeOnServer(sv -> st(sv).bonus("saldiriHizi"));
		kontrol("Efsane Cabukluk: 1 yukte %4.5", hiz, Math.abs(hiz - 0.045) < 1e-6);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
		c.waitTicks(45); // kukla yeniden çıksın, savaş bitsin

		// Ucuz Vuruş + Kan Tadı (Elektrikleme sayfası)
		double[] ucuz = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, "elektrikleme,ucuz_vurus,urkutucu_hatiralar,nihai_avci,zaman_tonigi,kozmik_icgoru,adaptif,adaptif,can");
			Kukla.temizle(sv);
			Kukla k = kukla(sv);
			KitleKontrol.yavaslat(k, 60, 0.3);
			double can = k.getHealth();
			Hasar.ver(p, k, 10, Hasar.Tur.GERCEK, false);
			double h = can - k.getHealth();
			double bek = Hasar.sonMiktar(p, k, 10, Hasar.Tur.GERCEK) + Hasar.sonMiktar(p, k, 45, Hasar.Tur.GERCEK);
			return new double[] {h, bek, st(sv).bonus("ultiYetenekHizi")};
		});
		kontrol("Ucuz Vurus: kisitli hedefe +45 gercek", ucuz[0], Math.abs(ucuz[0] - ucuz[1]) < 0.1);
		kontrol("Nihai Avci: ulti +6 yetenek hizi (yuksuz)", ucuz[2], Math.abs(ucuz[2] - 6) < 1e-6);
		double[] kan = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, "elektrikleme,kan_tadi,urkutucu_hatiralar,nihai_avci,zaman_tonigi,kozmik_icgoru,adaptif,adaptif,can");
			Kukla k = kukla(sv);
			p.setHealth(p.getMaxHealth() - 300);
			double can = p.getHealth();
			Hasar.ver(p, k, 10, Hasar.Tur.GERCEK, false);
			return new double[] {p.getHealth() - can, 40 + 0.1 * st(sv).bonusAd()};
		});
		kontrol("Kan Tadi: 40 (+%10 bonus SG) iyilestirir", kan[0], Math.abs(kan[0] - kan[1]) < 0.1);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));

		// Mana Akış Bandı + Aşkınlık + Kavurma (Fırtına Akını sayfası, küçük hasarla tetiklenmez)
		Kukla[] k = {null};
		double[] buyu = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			ModNetworking.sec(p, "isik_buyucusu");
			sec(p, "firtina_akini,mana_bandi,askinlik,kavurma,zaman_tonigi,kozmik_icgoru,adaptif,adaptif,can");
			k[0] = kukla(sv);
			double m0 = st(sv).maxMana();
			Hasar.ver(p, k[0], 10, Hasar.Tur.GERCEK, false);
			return new double[] {k[0].getHealth(), Hasar.sonMiktar(p, k[0], 40, Hasar.Tur.BUYU), Runler.durum(p).manaBandi, st(sv).bonus("yetenekHizi"), m0};
		});
		c.waitTicks(25);
		double[] sonra = s.computeOnServer(sv -> new double[] {k[0].getHealth(), st(sv).maxMana()});
		kontrol("Kavurma: 1 sn sonra 40 buyu hasari", buyu[0] - sonra[0], Math.abs(buyu[0] - sonra[0] - buyu[1]) < 0.1);
		kontrol("Mana Akis Bandi: yetenek isabeti +25 azami mana", sonra[1] - buyu[4], buyu[2] == 25 && Math.abs(sonra[1] - buyu[4] - 25) < 1e-6);
		kontrol("Askinlik: sv18 +10 yetenek hizi", buyu[3], Math.abs(buyu[3] - 10) < 1e-6);

		// Kemik Zırh + İkinci Nefes (düşman şampiyondan hasar)
		double[] kemik = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			ModNetworking.sec(p, "kral_muhafizi");
			sec(p, "artci_sarsinti,yasam_pinari,kemik_zirh,sarsilmaz,zaman_tonigi,kozmik_icgoru,adaptif,adaptif,can");
			FakePlayer f = sahte(sv);
			Runler.hasarAlindi(p, f, 50, Hasar.Tur.FIZIKSEL, true);
			double a = Runler.gelenHasar(p, f, 100);
			double b = Runler.gelenHasar(p, f, 100);
			double c2 = Runler.gelenHasar(p, f, 100);
			double d4 = Runler.gelenHasar(p, f, 100);
			return new double[] {a, b, c2, d4};
		});
		kontrol("Kemik Zirh: sonraki 3 hasar 60 az, 4. tam", kemik[0], kemik[0] == 40 && kemik[2] == 40 && kemik[3] == 100);
		// Mutlak Odak (canın %70'in üstünde +18 SG uyarlanır)
		double[] odak = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, "firtina_akini,bulut_pelerini,mutlak_odak,firtina_toplama,zaman_tonigi,kozmik_icgoru,yetenek_hizi,can_olcekli,can");
			p.setHealth(p.getMaxHealth());
			return new double[] {st(sv).bonus("ad")};
		});
		kontrol("Mutlak Odak: canin %70 ustunde 30 guc = +18 SG", odak[0], Math.abs(odak[0] - 18) < 0.01);
	}

	// --- Güncel yamada eklenen dokuz rün (maç dışı) ---

	/** İlham ana, Büyücülük ikincil (Doruk Büyüsü + Suda Yürüme); küçük rünler etkisiz (sihirdar büyüsü hızı yok). */
	private static final String DORUK_SAYFA = "buzul,hextech_cakma,zaman_tonigi,her_ise_yarar,yok_eden_kure,suda_yurume,adaptif,adaptif,can";

	private void dorukBuyusu() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, DORUK_SAYFA);
			Kukla k = kukla(sv);
			Kukla k2 = Kukla.oyuncuyaKoy(p, false, 5);
			k2.setNoAi(true);
			double bek = Hasar.sonMiktar(p, k, 100, Hasar.Tur.GERCEK), bek2 = Hasar.sonMiktar(p, k2, 100, Hasar.Tur.GERCEK);
			OlumOzeti.yetenekKullanildi(p, 0); // Q: güçlenmez
			double q = Hasar.ver(p, k, 100, Hasar.Tur.GERCEK, false);
			OlumOzeti.yetenekKullanildi(p, 3); // R
			double r1 = Hasar.ver(p, k, 100, Hasar.Tur.GERCEK, false); // tek hedef: %12
			double r2 = Hasar.ver(p, k2, 100, Hasar.Tur.GERCEK, false); // aynı tick ikinci hedef: alan %8
			double oto = Hasar.ver(p, k, 100, Hasar.Tur.GERCEK, true); // normal vuruş: güçlenmez
			// Ulti iyileştirmesi: dosta %12, kendine güçlenmez
			Kukla dost = Kukla.oyuncuyaKoy(p, true, 4);
			dost.setNoAi(true);
			dost.setHealth(dost.getMaxHealth() / 2);
			OlumOzeti.yetenekKullanildi(p, 0);
			float a0 = dost.getHealth();
			Runler.baglamla(p, () -> Destek.iyilestir(dost, 100));
			double qIy = dost.getHealth() - a0;
			OlumOzeti.yetenekKullanildi(p, 3);
			float a1 = dost.getHealth();
			Runler.baglamla(p, () -> Destek.iyilestir(dost, 100));
			double rIy = dost.getHealth() - a1;
			// Kendine iyileşme: Q'dan sonra ve R'den sonra aynı (küçük miktar: can tavanına çarpmasın)
			p.setHealth(1);
			Runler.baglamla(p, () -> Destek.iyilestir(p, 5));
			double kendiQ = p.getHealth() - 1;
			OlumOzeti.yetenekKullanildi(p, 3);
			p.setHealth(1);
			Runler.baglamla(p, () -> Destek.iyilestir(p, 5));
			double kendi = kendiQ > 0 ? (p.getHealth() - 1) / kendiQ : -1;
			p.setHealth(p.getMaxHealth());
			// Katılım: ultinin kalan beklemesi %7 azalır
			AbilityManager.durum(p).sayaclar[3] = 1000;
			Hasar.ver(p, k, 1.0e7, Hasar.Tur.GERCEK, false);
			int kalan = AbilityManager.durum(p).sayaclar[3];
			return new double[] {q, bek, r1, r2, bek2, oto, qIy, rIy, kendi, kalan};
		});
		kontrol("Doruk Buyusu: Q hasari guclenmez", r[0], Math.abs(r[0] - r[1]) < 0.05);
		kontrol("Doruk Buyusu: R tek hedefe %12 fazla", r[2], Math.abs(r[2] - r[1] * 1.12) < 0.05);
		kontrol("Doruk Buyusu: ayni tick ikinci hedef alan %8", r[3], Math.abs(r[3] - r[4] * 1.08) < 0.05);
		kontrol("Doruk Buyusu: normal vurus guclenmez", r[5], Math.abs(r[5] - r[1]) < 0.05);
		kontrol("Doruk Buyusu: R dosta iyilestirme %12 fazla", r[7] / r[6], Math.abs(r[7] / r[6] - 1.12) < 0.005);
		kontrol("Doruk Buyusu: kendi iyilesmesi buyumez (R / Q orani 1)", r[8], Math.abs(r[8] - 1) < 1e-4);
		kontrol("Doruk Buyusu: katilim ulti beklemesi 1000 -> 930", r[9], r[9] == 930);
		c.waitTicks(45); // kukla yeniden çıksın
	}

	private void sudaYurume() {
		double[] kara = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, DORUK_SAYFA);
			return new double[] {st(sv).bonus("ad"), st(sv).bonus("hareketDuz")};
		});
		net.minecraft.core.BlockPos[] alt = {null};
		net.minecraft.world.level.block.state.BlockState[] eski = {null};
		s.runOnServer(sv -> {
			alt[0] = oyuncu(sv).blockPosition().below();
			eski[0] = oyuncu(sv).level().getBlockState(alt[0]);
			oyuncu(sv).level().setBlockAndUpdate(alt[0], net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState()); // nehir camı
		});
		c.waitTicks(8);
		double[] nehir = s.computeOnServer(sv -> new double[] {st(sv).bonus("ad"), st(sv).bonus("hareketDuz"), Runler.durum(oyuncu(sv)).nehirde ? 1 : 0});
		kontrol("Suda Yurume: nehirde 30 guc (sv18) = +18 SG", nehir[0] - kara[0], nehir[2] == 1 && Math.abs(nehir[0] - kara[0] - 18) < 0.01);
		kontrol("Suda Yurume: nehirde +10 hareket hizi", nehir[1] - kara[1], Math.abs(nehir[1] - kara[1] - 10) < 1e-6);
		s.runOnServer(sv -> oyuncu(sv).level().setBlockAndUpdate(alt[0], eski[0]));
		c.waitTicks(8);
		double[] cikis = s.computeOnServer(sv -> new double[] {st(sv).bonus("ad"), st(sv).bonus("hareketDuz")});
		kontrol("Suda Yurume: karada guc hemen gider, hiz 1 sn'de azalir", cikis[1] - kara[1],
				Math.abs(cikis[0] - kara[0]) < 0.01 && cikis[1] - kara[1] > 0 && cikis[1] - kara[1] < 10);
		c.waitTicks(25);
		double sonra = s.computeOnServer(sv -> st(sv).bonus("hareketDuz"));
		kontrol("Suda Yurume: 1 sn sonra karada hiz yok", sonra - kara[1], Math.abs(sonra - kara[1]) < 1e-6);
	}

	private void hexflash() {
		Object[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			sec(p, DORUK_SAYFA);
			p.setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, "sicrama,tutusturma");
			SihirdarBuyuleri.beklemeSifirla(p);
			String once = SihirdarBuyuleri.etkin(p)[0];
			SihirdarBuyuleri.kullan(p, 0); // Sıçrama: beklemeye girer, yerine Hexflash gelir
			return new Object[] {once, SihirdarBuyuleri.etkin(p)[0], SihirdarBuyuleri.hexflashKalan(p)};
		});
		kontrol("Hextech: Sicrama hazirken Sicrama, kullaninca Hexflash (kendi beklemesi 20 sn)", r[2],
				"sicrama".equals(r[0]) && "hexflash".equals(r[1]) && (long) r[2] == 400);
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		c.waitTicks(3);
		double[] bas = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			SihirdarBuyuleri.hexflashHazirla(p);
			SihirdarBuyuleri.kullan(p, 0); // kanal başlar
			return new double[] {p.getX(), p.getZ(), p.level().getGameTime(), SihirdarBuyuleri.hexflashKanalda(p) ? 1 : 0};
		});
		c.waitTicks(30);
		double[] son = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double t = p.level().getGameTime() - bas[2];
			SihirdarBuyuleri.kullan(p, 0); // 1.5 sn: ışınlan
			double menzil = 200 + 200 * Math.min(1, t / 40.0);
			return new double[] {Math.hypot(p.getX() - bas[0], p.getZ() - bas[1]), LolVeri.blok(menzil), SihirdarBuyuleri.hexflashKalan(p),
					SihirdarBuyuleri.hexflashKanalda(p) ? 1 : 0};
		});
		kontrol("Hexflash: 1.5 sn kanal sonra kanal suresine gore 200-400 birim", son[0],
				bas[3] == 1 && son[3] == 0 && Math.abs(son[0] - son[1]) < 0.2);
		kontrol("Hexflash: isinlaninca 20 sn bekleme", son[2], son[2] == 400);
		long[] erken = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			SihirdarBuyuleri.hexflashHazirla(p);
			SihirdarBuyuleri.kullan(p, 0);
			return new long[] {0};
		});
		c.waitTicks(5);
		long[] iptal = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double x = p.getX();
			SihirdarBuyuleri.kullan(p, 0); // 1 sn dolmadan: iptal, 10 sn bekleme
			return new long[] {SihirdarBuyuleri.hexflashKalan(p), SihirdarBuyuleri.hexflashKanalda(p) ? 1 : 0, Math.abs(p.getX() - x) < 1e-3 ? 1 : 0};
		});
		kontrol("Hexflash: 1 sn dolmadan yeniden basinca iptal, 10 sn bekleme", iptal[0], erken[0] == 0 && iptal[1] == 0 && iptal[2] == 1
				&& iptal[0] >= 195 && iptal[0] <= 200);
		long savas = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			SihirdarBuyuleri.hexflashHazirla(p);
			Hasar.ver(p, kukla(sv), 10, Hasar.Tur.GERCEK, false); // şampiyon savaşına giriş
			return SihirdarBuyuleri.hexflashKalan(p);
		});
		kontrol("Hexflash: sampiyon savasina girince 10 sn bekleme", savas, savas == 200);
		s.runOnServer(sv -> SihirdarBuyuleri.beklemeSifirla(oyuncu(sv)));
		c.waitTicks(45);
	}

	// --- Güncel yamada eklenen dokuz rün (maçta: dükkân, zaman, totem, büyü kitabı) ---

	/** İlham ana (Mühürsüz Büyü Kitabı, Büyülü Ayakkabı, Bisküvi), Hükmetme ikincil (Altıncı His). */
	private static final String KITAP_SAYFA = "muhurlu_kitap,buyulu_ayakkabi,biskuvi,her_ise_yarar,altinci_his,hazine_avcisi,adaptif,adaptif,can";
	/** İlham ana (Üç İksir), Hükmetme ikincil (Derin Totem). */
	private static final String TONIK_SAYFA = "buzul,hextech_cakma,kusursuz_zamanlama,her_ise_yarar,derin_totem,hazine_avcisi,adaptif,adaptif,can";

	private void macliRunler() {
		Minyonlar.dalgalarKapali = true;
		Dukkan.pasifAltinKapali = true;
		try {
			s.runOnServer(sv -> {
				Kukla.temizle(sv);
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -45);
				n.kirmizi = new VadiNoktalari.Us(200.5, -60, 200.5, 135);
				VadiNoktalari.kaydet(sv, n);
				ServerPlayer p = oyuncu(sv);
				ModNetworking.sec(p, "kral_muhafizi");
				sec(p, KITAP_SAYFA);
				p.setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, "sicrama,tutusturma");
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kral_muhafizi"));
			c.waitTicks(70);
			kontrol("macli runler: mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			biskuvi(); // önce: sonraki adımlar maç saatini ileri alır (6:00'da üçüncü bisküvi gelir)
			muhurluKitap();
			buyuluAyakkabi();
			altinciHis();
			ucIksir();
			derinTotem();
		} finally {
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
		}
	}

	private void muhurluKitap() {
		Object[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Mac.oyunSuresiAyarla(5 * 60 * 20);
			String erken = SihirdarBuyuleri.sec(p, 1, "bariyer");
			Mac.oyunSuresiAyarla(6 * 60 * 20 + 20);
			Runler.Durum d = Runler.durum(p);
			d.sonSavas = -100000;
			String ok = SihirdarBuyuleri.sec(p, 1, "bariyer");
			long simdi = p.level().getGameTime();
			String yine = SihirdarBuyuleri.sec(p, 0, "hayalet");
			return new Object[] {erken, ok, SihirdarBuyuleri.takili(p)[1], SihirdarBuyuleri.kalanTick(p, 1), d.kitapHazir - simdi, yine,
					SihirdarBuyuleri.secili(p)[1]};
		});
		kontrol("Muhursuz Kitap: 6:00'dan once degisim yok", 0, r[0] != null);
		kontrol("Muhursuz Kitap: 6:00'da Tutusturma -> Bariyer (asil secim ayni), 5 sn bekleme", r[3],
				r[1] == null && "bariyer".equals(r[2]) && (long) r[3] == 100 && "tutusturma".equals(r[6]));
		kontrol("Muhursuz Kitap: 1 farkli buyu -> bekleme 245 sn, beklemede yeniden olmaz", r[4], (long) r[4] == 245 * 20 && r[5] != null);
		c.waitTicks(10);
		int[] hud = c.computeOnClient(mc -> new int[] {"muhurlu_kitap".equals(RunHud.durum.ana()) ? 1 : 0, RunHud.durum.kalan(), RunHud.durum.yuk()});
		kontrol("HUD: Muhursuz Kitap beklemesi ve 1 farkli buyu", hud[1], hud[0] == 1 && hud[1] > 4800 && hud[2] == 1);
		c.takeScreenshot("run-hud-kitap");
		Object[] k = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Runler.Durum d = Runler.durum(p);
			d.kitapHazir = 0;
			String takili = SihirdarBuyuleri.sec(p, 0, "bariyer");
			d.sonSavas = p.level().getGameTime();
			String savasta = SihirdarBuyuleri.sec(p, 0, "hayalet");
			d.sonSavas = -100000;
			SihirdarBuyuleri.beklemeSifirla(p);
			SihirdarBuyuleri.kullan(p, 1); // Bariyer kullanılır: yuva Tutuşturma'ya döner (10 sn)
			String geri = SihirdarBuyuleri.takili(p)[1];
			long bekleme = SihirdarBuyuleri.kalanTick(p, 1);
			String tekrar = SihirdarBuyuleri.sec(p, 1, "bariyer");
			String hayalet = SihirdarBuyuleri.sec(p, 1, "hayalet");
			return new Object[] {takili, savasta, geri, bekleme, tekrar, hayalet, d.kitapHazir - p.level().getGameTime()};
		});
		kontrol("Muhursuz Kitap: takili buyu ve savasta degisim reddedilir", 0, k[0] != null && k[1] != null);
		kontrol("Muhursuz Kitap: secilen buyu kullaninca yuva 10 sn beklemeyle asila doner", k[3], "tutusturma".equals(k[2]) && (long) k[3] == 200);
		kontrol("Muhursuz Kitap: son 3 secimdeki buyu secilemez; 2. farkli buyu bekleme 220 sn", k[6],
				k[4] != null && k[5] == null && (long) k[6] == 220 * 20);
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			SihirdarBuyuleri.beklemeSifirla(p);
			SihirdarBuyuleri.kullan(p, 1); // Hayalet: asıl büyüye dön
			SihirdarBuyuleri.beklemeSifirla(p);
		});
	}

	private void buyuluAyakkabi() {
		Object[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Mac.Istatistik ist = Mac.istatistik(p);
			Mac.oyunSuresiAyarla(60 * 20);
			ist.altin = 3000;
			String erken = Dukkan.satinAl(p, "cizme");
			Runler.Durum d = Runler.durum(p);
			d.ayakkabiKatilim = 2;
			int zaman = Runler.ayakkabiZamani(d);
			Mac.oyunSuresiAyarla(zaman + 2);
			return new Object[] {erken, zaman, st(sv).bonus("hareketDuz")};
		});
		kontrol("Buyulu Ayakkabi: vaktinden once cizme alinmaz", 0, r[0] != null && String.valueOf(r[0]).contains("ayakkabi_bekle"));
		kontrol("Buyulu Ayakkabi: 12:00 - 2 katilim x 45 sn = 10:30", r[1], (int) r[1] == 630 * 20);
		c.waitTicks(15);
		Object[] g = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Mac.Istatistik ist = Mac.istatistik(p);
			boolean var = ist.esyalar.contains("buyulu_cizme");
			double hiz = st(sv).bonus("hareketDuz");
			int altin = ist.altin;
			String yuksel = Dukkan.satinAl(p, "ruzgar_cizmeleri");
			return new Object[] {var, hiz, altin - ist.altin, yuksel, ist.esyalar.contains("ruzgar_cizmeleri") && !ist.esyalar.contains("buyulu_cizme")};
		});
		kontrol("Buyulu Ayakkabi: bedava cizme geldi, +25 +10 hareket hizi", (double) g[1] - (double) r[2],
				(boolean) g[0] && Math.abs((double) g[1] - (double) r[2] - 35) < 1e-6);
		kontrol("Buyulu Ayakkabi: Cizme gibi yukselir (Ruzgar Cizmeleri 1000 - 300 = 700)", g[2], g[3] == null && (int) g[2] == 700 && (boolean) g[4]);
		s.runOnServer(sv -> bosalt(oyuncu(sv)));
	}

	private void biskuvi() {
		s.runOnServer(sv -> Mac.oyunSuresiAyarla(4 * 60 * 20 + 5));
		s.runCommand("tp @p 40.5 -60 0.5 0 0"); // fıskiye iyileştirmesi ölçüme karışmasın
		c.waitTicks(15);
		// Bisküvisiz yenilenme (aynı canda, aynı süre): iyileşme ölçümünden düşülür
		double[] yen = s.computeOnServer(sv -> {
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() / 2);
			return new double[] {oyuncu(sv).getHealth()};
		});
		c.waitTicks(110);
		double yenilenme = s.computeOnServer(sv -> (double) oyuncu(sv).getHealth()) - yen[0];
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Mac.Istatistik ist = Mac.istatistik(p);
			int yuva = ist.esyalar.indexOf("biskuvi");
			int adet = yuva < 0 ? 0 : ist.adetler[yuva];
			p.setHealth(p.getMaxHealth() / 2);
			double max0 = p.getMaxHealth(), can0 = p.getHealth();
			double bek = (20 + 0.015 * max0) * (1 + Math.min(1, 0.5 / 0.7));
			String h = Dukkan.kullan(p, yuva);
			double sira = 0;
			for (double[] b : Runler.durum(p).biskuviIyilesme) sira += (b[1] - b[0]) * b[2];
			return new double[] {Runler.durum(p).biskuviVerilen, adet, bek, sira, max0, can0, h == null ? 1 : 0};
		});
		kontrol("Biskuvi: 4:00'te 2 biskuvi (yigin)", r[1], r[0] == 2 && r[1] == 2);
		kontrol("Biskuvi: yarim canda 5 sn'de (20 + %1.5 azami can) x (1 + %71)", r[3], r[6] == 1 && Math.abs(r[3] - r[2]) < 0.01);
		c.waitTicks(110);
		double[] can = s.computeOnServer(sv -> new double[] {oyuncu(sv).getMaxHealth(), oyuncu(sv).getHealth()});
		s.runCommand("tp @p 0.5 -60 0.5 0 0"); // satmak için fıskiyeye
		c.waitTicks(3);
		double[] s2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Mac.Istatistik ist = Mac.istatistik(p);
			double max1 = can[0], can1 = can[1];
			int altin = ist.altin;
			String sat = Dukkan.sat(p, ist.esyalar.indexOf("biskuvi"));
			return new double[] {max1, can1, p.getMaxHealth(), ist.altin - altin, sat == null ? 1 : 0, Dukkan.geriAlinabilir(p) ? 1 : 0};
		});
		kontrol("Biskuvi: yiyince kalici +30 azami can", s2[0] - r[4], Math.abs(s2[0] - r[4] - 30) < 0.01);
		kontrol("Biskuvi: 5 sn'de iyilesme geldi (yenilenme dusuldu)", s2[1] - r[5] - yenilenme, Math.abs(s2[1] - r[5] - yenilenme - r[2]) < 3);
		kontrol("Biskuvi: satinca 5 altin, +30 azami can, geri alinamaz", s2[3], s2[4] == 1 && s2[3] == 5 && Math.abs(s2[2] - s2[0] - 30) < 0.01 && s2[5] == 0);
		s.runOnServer(sv -> {
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
			bosalt(oyuncu(sv));
		});
	}

	private void altinciHis() {
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		com.kuzencraft.sampiyonlar.mac.Totem[] t = new com.kuzencraft.sampiyonlar.mac.Totem[2];
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			st(sv).seviye = 11;
			t[0] = Totemler.olustur(p.level(), p.position().add(4, 0, 0), Takimlar.KIRMIZI, false, UUID.randomUUID(), 2400);
		});
		c.waitTicks(80); // dikildikten 3 sn sonra gizlenir; sonra sezilir
		s.runOnServer(sv -> t[1] = Totemler.olustur(oyuncu(sv).level(), oyuncu(sv).position().add(-4, 0, 0), Takimlar.KIRMIZI, false, UUID.randomUUID(), 2400));
		c.waitTicks(80);
		boolean[] r = s.computeOnServer(sv -> new boolean[] {Runler.izleniyor(t[0], Takimlar.MAVI), Totemler.aciga(t[0], Takimlar.MAVI),
				Runler.izleniyor(t[1], Takimlar.MAVI), Totemler.aciga(t[1], Takimlar.MAVI)});
		kontrol("Altinci His: gizli rakip totem sezildi, sv11'de aciga cikti", 0, r[0] && r[1]);
		kontrol("Altinci His: 250 sn beklemede ikinci totem sezilmez (gizli kalir)", 0, !r[2] && !r[3]);
		c.takeScreenshot("run-altinci-his");
		s.runOnServer(sv -> {
			for (var x : t) x.discard();
		});
	}

	private void ucIksir() {
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			p.setAttached(Sampiyonlar.RUN_SAYFASI, TONIK_SAYFA); // maçta sayfa değişmez: test doğrudan yazar
			st(sv).seviye = 2;
		});
		c.waitTicks(15);
		int once = s.computeOnServer(sv -> Runler.durum(oyuncu(sv)).tonikVerilen);
		s.runOnServer(sv -> st(sv).seviye = 3);
		c.waitTicks(15);
		Object[] a = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Mac.Istatistik ist = Mac.istatistik(p);
			int yuva = ist.esyalar.indexOf("acgozluluk_iksiri");
			String h = yuva < 0 ? "yok" : Dukkan.kullan(p, yuva);
			Runler.Durum d = Runler.durum(p);
			long sure = d.acgozBitis - p.level().getGameTime();
			d.acgozBitis = p.level().getGameTime(); // süreyi bitir
			return new Object[] {yuva, h, sure, ist.altin};
		});
		kontrol("Uc Iksir: sv2'de iksir yok, sv3'te Acgozluluk Iksiri", (int) a[0], once == 0 && (int) a[0] >= 0 && a[1] == null);
		kontrol("Uc Iksir: Acgozluluk 60 sn", (long) a[2], (long) a[2] == 1200);
		c.waitTicks(15);
		int altin = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
		kontrol("Uc Iksir: Acgozluluk bitince 60 altin", altin - (int) a[3], altin - (int) a[3] == 60);
		s.runOnServer(sv -> st(sv).seviye = 6);
		c.waitTicks(15);
		double[] g = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Mac.Istatistik ist = Mac.istatistik(p);
			double ad0 = st(sv).bonus("ad");
			Dukkan.kullan(p, ist.esyalar.indexOf("guc_iksiri"));
			return new double[] {st(sv).bonus("ad") - ad0, Runler.durum(p).gucBitis - p.level().getGameTime()};
		});
		kontrol("Uc Iksir: Guc Iksiri 25 uyarlanir = +15 SG, 60 sn", g[0], Math.abs(g[0] - 15) < 0.01 && g[1] == 1200);
		// Beceri İksiri: envanter doluyken kendiliğinden içilir
		int[] b = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Mac.Istatistik ist = Mac.istatistik(p);
			for (int i = 0; i < Dukkan.yuvaSayisi(); i++) {
				ist.esyalar.set(i, "uzun_kilic");
				ist.adetler[i] = 1;
			}
			int puan = st(sv).puan;
			st(sv).seviye = 9;
			return new int[] {puan};
		});
		c.waitTicks(15);
		int[] b2 = s.computeOnServer(sv -> new int[] {st(sv).puan, Mac.istatistik(oyuncu(sv)).esyalar.contains("beceri_iksiri") ? 1 : 0,
				Runler.durum(oyuncu(sv)).tonikVerilen});
		kontrol("Uc Iksir: sv9 envanter doluyken Beceri Iksiri kendiliginden icilir (+1 yetenek puani)", b2[0] - b[0],
				b2[0] - b[0] == 1 && b2[1] == 0 && b2[2] == 3);
		s.runOnServer(sv -> bosalt(oyuncu(sv)));
	}

	private void derinTotem() {
		// Ortalama seviye 9 (kadroda yalnız bu oyuncu): gizli totem süresi ve derin totemin ek süresi buna göre
		int[] derin = totemDik("tp @p 150.5 -60 100.5 0 90", false);
		int[] kendi = totemDik("tp @p 50.5 -60 100.5 0 90", false);
		int[] nehir = totemDik("tp @p 60.5 -60 120.5 0 90", true);
		int[] bek = s.computeOnServer(sv -> new int[] {Totemler.gizliSureTick(sv),
				(int) Math.round(LolVeri.seviyeArasi(45, 150, (int) Math.round(Totemler.ortalamaSeviye(sv))) * 20)});
		kontrol("Derin Totem: rakip ormaninda +1 can ve 45-150 sn (ortalama sv) uzun omur", derin[1],
				derin[0] == 4 && derin[1] == bek[0] + bek[1]);
		kontrol("Derin Totem: kendi yarisinda olagan totem", kendi[1], kendi[0] == 3 && kendi[1] == bek[0]);
		kontrol("Derin Totem: sv9'dan sonra nehirdeki totem de derin", nehir[1], nehir[0] == 4 && nehir[1] == bek[0] + bek[1]);
	}

	/** Oyuncuyu ışınla, ayağının dibine gizli totem dik: {can, kalan ömür}. @param nehir ayağının altı nehir camı */
	private int[] totemDik(String tp, boolean nehir) {
		s.runCommand(tp);
		c.waitTicks(5);
		return s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			net.minecraft.core.BlockPos alt = p.blockPosition().below();
			var eski = p.level().getBlockState(alt);
			if (nehir) p.level().setBlockAndUpdate(alt, net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState());
			com.kuzencraft.sampiyonlar.mac.Totem t = Totemler.koy(p, false);
			int[] r = t == null ? new int[] {-1, -1} : new int[] {(int) t.getMaxHealth(), Totemler.kalanOmur(t)};
			if (nehir) p.level().setBlockAndUpdate(alt, eski);
			if (t != null) t.discard();
			return r;
		});
	}

	/** Maçta envanteri boşalt. */
	private static void bosalt(ServerPlayer p) {
		Mac.Istatistik ist = Mac.istatistik(p);
		if (ist == null) return;
		for (int i = 0; i < Dukkan.yuvaSayisi(); i++) {
			ist.esyalar.set(i, "");
			ist.adetler[i] = 0;
		}
		Dukkan.statlariUygula(p);
	}

	// --- Arayüz ---

	private void ekran() {
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			ModNetworking.sec(p, "kral_muhafizi");
			Runler.sec(p, "");
		});
		c.waitTicks(5);
		c.runOnClient(mc -> mc.gui.setScreen(new RunSecimEkrani(null, "kral_muhafizi")));
		c.waitTicks(5);
		String ilk = c.computeOnClient(RunSecimEkrani::duzenlenen);
		kontrol("ekran: onerilen sayfa acilir", 0, ilk != null && ilk.equals(Runler.oneri("kral_muhafizi", null).dize()));
		c.takeScreenshot("run-secim-ekrani");
		tikla(mc -> RunSecimEkrani.merkez(mc, 0, "buyuculuk", 0));
		tikla(mc -> RunSecimEkrani.merkez(mc, 2, "kuyruklu_yildiz", 0));
		tikla(mc -> RunSecimEkrani.merkez(mc, 2, "mana_bandi", 0));
		tikla(mc -> RunSecimEkrani.merkez(mc, 4, "saldiri_hizi", 0));
		String yeni = c.computeOnClient(RunSecimEkrani::duzenlenen);
		kontrol("ekran: Buyuculuk -> Kuyruklu Yildiz + Mana Bandi, ilk parca saldiri hizi", 0,
				yeni != null && yeni.startsWith("kuyruklu_yildiz,mana_bandi,") && yeni.split(",")[6].equals("saldiri_hizi"));
		// Güncel yamada eklenen rünler seçilir: Doruk Büyüsü (eski Etkisizleştiren Küre) ve Suda Yürüme
		tikla(mc -> RunSecimEkrani.merkez(mc, 2, "yok_eden_kure", 0));
		tikla(mc -> RunSecimEkrani.merkez(mc, 2, "suda_yurume", 0));
		String buyucu = c.computeOnClient(RunSecimEkrani::duzenlenen);
		kontrol("ekran: Doruk Buyusu ve Suda Yurume secilir", 0, buyucu != null && buyucu.startsWith("kuyruklu_yildiz,yok_eden_kure,") && buyucu.contains(",suda_yurume,"));
		c.takeScreenshot("run-secim-buyuculuk");
		// İlham: Mühürsüz Büyü Kitabı, Hextech, Üç İksir; Büyülü Ayakkabı ve Bisküvi aynı satırlarda; ikincil Hükmetme: Altıncı His, Derin Totem
		tikla(mc -> RunSecimEkrani.merkez(mc, 0, "ilham", 0));
		tikla(mc -> RunSecimEkrani.merkez(mc, 2, "muhurlu_kitap", 0));
		tikla(mc -> RunSecimEkrani.merkez(mc, 2, "hextech_cakma", 0));
		tikla(mc -> RunSecimEkrani.merkez(mc, 2, "kusursuz_zamanlama", 0));
		tikla(mc -> RunSecimEkrani.merkez(mc, 1, "hukmetme", 0));
		tikla(mc -> RunSecimEkrani.merkez(mc, 3, "altinci_his", 0));
		String ilham1 = c.computeOnClient(RunSecimEkrani::duzenlenen);
		c.takeScreenshot("run-secim-ilham-1");
		tikla(mc -> RunSecimEkrani.merkez(mc, 2, "buyulu_ayakkabi", 0));
		tikla(mc -> RunSecimEkrani.merkez(mc, 2, "biskuvi", 0));
		tikla(mc -> RunSecimEkrani.merkez(mc, 3, "derin_totem", 0));
		String ilham2 = c.computeOnClient(RunSecimEkrani::duzenlenen);
		c.takeScreenshot("run-secim-ilham-2");
		kontrol("ekran: Muhursuz Kitap, Hextech, Uc Iksir, Altinci His secilir", 0,
				ilham1 != null && ilham1.startsWith("muhurlu_kitap,hextech_cakma,kusursuz_zamanlama,") && ilham1.contains("altinci_his"));
		kontrol("ekran: Buyulu Ayakkabi, Biskuvi, Derin Totem secilir", 0,
				ilham2 != null && ilham2.startsWith("muhurlu_kitap,buyulu_ayakkabi,biskuvi,") && ilham2.contains("derin_totem"));
		yeni = ilham2;
		c.runOnClient(RunSecimEkrani::kaydet); // Kaydet: yeni sayfa olur ve (maç dışında) etkin sayfa olur
		c.waitTicks(5);
		String kayit = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.RUN_SAYFASI));
		kontrol("Kaydet ile sayfa sunucuya kaydedildi", 0, yeni.equals(kayit));
		String istemci = c.computeOnClient(mc -> mc.player.getAttached(Sampiyonlar.RUN_SAYFASI));
		kontrol("sayfa istemciye esitlendi", 0, yeni.equals(istemci));
	}

	private void tikla(Function<net.minecraft.client.Minecraft, int[]> konum) {
		int[] k = c.computeOnClient(konum::apply);
		c.getInput().setCursorPos(k[0], k[1]);
		c.waitTicks(2);
		c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(2);
	}

	// --- Yardımcılar ---

	private static void sec(ServerPlayer p, String sayfa) {
		String h = Runler.sec(p, sayfa);
		if (h != null) throw new IllegalStateException("sayfa reddedildi: " + sayfa + " -> " + h);
		Kukla.temizle(p.level().getServer());
	}

	/** Oyuncunun 3 blok önünde düşman kukla (tam canla). */
	private static Kukla kukla(MinecraftServer sv) {
		Kukla k = Kukla.oyuncuyaKoy(oyuncu(sv), false, 3);
		k.setNoAi(true);
		return k;
	}

	/** Sahte kırmızı şampiyon (Taş Dev); dünyaya eklenmez. */
	private static FakePlayer sahte(MinecraftServer sv) {
		FakePlayer f = FakePlayer.get(sv.overworld(), new GameProfile(UUID.fromString("00000000-0000-0000-0000-0000000a0e11"), "RunSahte"));
		AbilityManager.sampiyonSec(f, ChampionRegistry.get("tas_dev"));
		Statlar fs = AbilityManager.durum(f).statlar;
		StatMotoru.uygula(f, fs);
		Takimlar.katil(f, Takimlar.KIRMIZI);
		return f;
	}
}

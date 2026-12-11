package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.client.BuyuHud;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Sihirdar büyüleri: seçim (varsayılan, komut, yer değiştirme), gerçek G/H tuşlarıyla Sıçrama ve İyileştirme, bekleme,
 * tekrar İyileştirme yarısı, Bariyer, Hayalet, Çarpma (yük, 600 gerçek hasar), Arındırma; sahte kırmızı şampiyon
 * üzerinde Tutuşturma (iyileşme azaltma) ve Bitkinlik (verilen hasar azaltma); seviye formülleri. Sebat grupları
 * (Arındırma %75), sihirdar büyüsü hızı (Berrak Çizmeler), Işınlanma (kanal, atılma, kesilme) ve 10:00'da Serbest Işınlanma.
 */
public class BuyuTest extends TestTabani {

	/** Haritada tıklanacak dost minyon. */
	private int kanalHedefi;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;

			// --- Seçim: varsayılan Sıçrama + Tutuşturma; komutla G = İyileştirme; aynı büyü öbür yuvadaysa yer değiştirir ---
			String[] v = s.computeOnServer(sv -> SihirdarBuyuleri.secili(oyuncu(sv)));
			kontrol("varsayilan: sicrama + tutusturma", 0, v[0].equals("sicrama") && v[1].equals("tutusturma"));
			s.runCommand("execute as @p run sampiyon buyu g iyilestirme");
			s.runCommand("execute as @p run sampiyon buyu f iyilestirme");
			String[] takas = s.computeOnServer(sv -> SihirdarBuyuleri.secili(oyuncu(sv)));
			kontrol("ayni buyu ote yuvadaysa yer degistirir (F iyilestirme, G sicrama)", 0, takas[0].equals("iyilestirme") && takas[1].equals("sicrama"));
			s.runCommand("execute as @p run sampiyon buyu f sicrama");
			String[] son = s.computeOnServer(sv -> SihirdarBuyuleri.secili(oyuncu(sv)));
			kontrol("secim: F sicrama, G iyilestirme", 0, son[0].equals("sicrama") && son[1].equals("iyilestirme"));

			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -45);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 135);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			String macta = s.computeOnServer(sv -> SihirdarBuyuleri.sec(oyuncu(sv), 0, "hayalet"));
			kontrol("macta secim degistirilemez", macta == null ? 0 : 1, macta != null);

			// --- Sıçrama (gerçek G tuşu): doğuya 400 birim = 7.14 blok; ikinci basış beklemede ---
			s.runCommand("tp @p 20.5 -60 20.5 -90 0");
			c.waitTicks(5);
			double x0 = s.computeOnServer(sv -> oyuncu(sv).getX());
			c.getInput().pressKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
			c.waitTicks(4);
			double x1 = s.computeOnServer(sv -> oyuncu(sv).getX());
			kontrol("sicrama 7.14 blok", x1 - x0, Math.abs(x1 - x0 - 7.14) < 0.4);
			c.getInput().pressKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
			c.waitTicks(8);
			double x2 = s.computeOnServer(sv -> oyuncu(sv).getX());
			int hudKalan = c.computeOnClient(mc -> BuyuHud.durum.kalan().isEmpty() ? 0 : BuyuHud.durum.kalan().get(0));
			kontrol("sicrama beklemede (300 sn), ikinci basis isinlamadi", hudKalan, Math.abs(x2 - x1) < 0.2 && hudKalan > 290 * 20);

			// --- İyileştirme (gerçek H tuşu): seviye 1 → 66 + 14 = 80; 35 sn içinde ikincisi yarım ---
			float[] iyi = new float[2];
			for (int i = 0; i < 2; i++) {
				float once = s.computeOnServer(sv -> {
					ServerPlayer p = oyuncu(sv);
					SihirdarBuyuleri.beklemeSifirla(p);
					p.setHealth(p.getMaxHealth() - 300);
					return p.getHealth();
				});
				c.getInput().pressKey(o -> SampiyonlarClient.BUYU_TUSLARI[1]);
				c.waitTicks(3);
				iyi[i] = s.computeOnServer(sv -> oyuncu(sv).getHealth()) - once;
			}
			kontrol("iyilestirme 80", iyi[0], Math.abs(iyi[0] - 80) < 1);
			kontrol("35 sn icinde ikinci iyilestirme yarim (40)", iyi[1], Math.abs(iyi[1] - 40) < 1);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.waitTicks(6);
			c.takeScreenshot("buyu-hud");

			// --- Bariyer 100, Hayalet %24 (seviye 1) ---
			double[] bh = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, "bariyer,hayalet");
				SihirdarBuyuleri.beklemeSifirla(p);
				SihirdarBuyuleri.kullan(p, 0);
				double h0 = AbilityManager.durum(p).statlar.bonus("hareket"); // İyileştirme'nin 1 sn'lik %30'u sürüyor olabilir
				SihirdarBuyuleri.kullan(p, 1);
				return new double[] {p.getAbsorptionAmount(), AbilityManager.durum(p).statlar.bonus("hareket") - h0};
			});
			kontrol("bariyer 100 kalkan", bh[0], Math.abs(bh[0] - 100) < 0.5);
			kontrol("hayalet %24 hareket hizi", bh[1], Math.abs(bh[1] - 0.24) < 0.001);

			// --- Çarpma: maça 1 yükle başlar; düşman minyona 600 gerçek hasar (465 canlı yakın minyon ölür) ---
			int[] carpma = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, "carpma,arindirma");
				SihirdarBuyuleri.beklemeSifirla(p);
				int yuk0 = SihirdarBuyuleri.carpmaYuku(p);
				Minyon m = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
				m.snapTo(p.getX() + 4, p.getY(), p.getZ(), 0, 0);
				SihirdarBuyuleri.kullan(p, 0);
				int sonuc = m.isAlive() ? 0 : 1;
				Minyonlar.sifirla();
				return new int[] {yuk0, sonuc, SihirdarBuyuleri.carpmaYuku(p)};
			});
			kontrol("carpma: maca 1 yukle baslar", carpma[0], carpma[0] == 1);
			kontrol("carpma: 600 gercek hasar minyonu oldurdu, yuk 0", carpma[1], carpma[1] == 1 && carpma[2] == 0);

			// --- Arındırma: sersemletmeyi kaldırır ---
			boolean arindi = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				KitleKontrol.sersemlet(p, 100);
				boolean once2 = KitleKontrol.sersemMi(p);
				SihirdarBuyuleri.kullan(p, 1);
				return once2 && !KitleKontrol.sersemMi(p);
			});
			kontrol("arindirma sersemletmeyi kaldirdi", arindi ? 1 : 0, arindi);

			// --- Sebat: Arındırma %75 (B grubu); eşyalar (A) kendi içinde çarpımsal, gruplar toplanır ---
			double[] sebat = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Statlar st = AbilityManager.durum(p).statlar;
				double a = st.sebat(), b = KitleKontrol.sebatli(p, 100);
				st.kaliciAyarla("sebat", "test1", 0.2);
				double c2 = KitleKontrol.sebatli(p, 100); // 0.75 + 0.2 = 0.95 → 5
				st.geciciKaldir("arindirma");
				st.kaliciAyarla("sebat", "test2", 0.3);
				double d2 = KitleKontrol.sebatli(p, 100); // 1 − 0.8 × 0.7 = 0.44 → 56
				KitleKontrol.kokle(p, 100);
				st.kaliciAyarla("sebat", "test1", 0);
				st.kaliciAyarla("sebat", "test2", 0);
				KitleKontrol.arindir(p);
				return new double[] {a, b, c2, d2};
			});
			kontrol("arindirma: %75 sebat (100 tick -> 25)", sebat[1], Math.abs(sebat[0] - 0.75) < 1e-9 && sebat[1] == 25);
			kontrol("sebat gruplari toplanir: arindirma + %20 esya = %95 (100 -> 5)", sebat[2], sebat[2] == 5);
			kontrol("esya sebati carpimsal: %20 ve %30 = %44 (100 -> 56)", sebat[3], sebat[3] == 56);

			// --- Arındırma Tutuşturma'nın yanmasını kaldırır ama iyileşme azaltması kalır ---
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				SihirdarBuyuleri.beklemeSifirla(p);
				p.setHealth(p.getMaxHealth() - 300);
				SihirdarBuyuleri.tutusturmaUygula(p, p);
				SihirdarBuyuleri.kullan(p, 1);
			});
			float canOnce = s.computeOnServer(sv -> oyuncu(sv).getHealth());
			c.waitTicks(90);
			double[] yanma = s.computeOnServer(sv -> new double[] {oyuncu(sv).getHealth() - canOnce,
					AbilityManager.durum(oyuncu(sv)).statlar.bonus("iyilesmeAzaltma"), SihirdarBuyuleri.yaniyor(oyuncu(sv)) ? 1 : 0});
			kontrol("arindirma yanmayi kaldirdi (can dusmedi)", yanma[0], yanma[0] >= -0.01 && yanma[2] == 0);
			kontrol("arindirma tutusturmanin %40 iyilesme azaltmasini kaldirmaz", yanma[1], Math.abs(yanma[1] - 0.4) < 1e-9);

			// --- Sihirdar büyüsü hızı: Berrak Çizmeler +10 → Arındırma 240 × 100/110 = 218.18 sn, Çarpma yükü 81.82 sn ---
			double[] hiz = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Statlar st = AbilityManager.durum(p).statlar;
				double json = com.kuzencraft.sampiyonlar.stat.LolVeri.esya("berrak_cizmeler").getAsJsonObject("statlar").get("sihirdarBuyuHizi").getAsDouble();
				st.kaliciAyarla("sihirdarBuyuHizi", "test", json);
				SihirdarBuyuleri.beklemeSifirla(p);
				SihirdarBuyuleri.kullan(p, 1);
				double r = SihirdarBuyuleri.kalanTick(p, 1) / 20.0;
				double carpmaYuk = SihirdarBuyuleri.hizli(p, 90);
				st.kaliciAyarla("sihirdarBuyuHizi", "test", 0);
				return new double[] {json, r, carpmaYuk};
			});
			kontrol("berrak cizmeler +10 sihirdar buyusu hizi", hiz[0], hiz[0] == 10);
			kontrol("arindirma beklemesi 218.18 sn", hiz[1], Math.abs(hiz[1] - 218.18) < 0.06);
			kontrol("carpma yuk suresi 81.82 sn", hiz[2], Math.abs(hiz[2] - 81.82) < 0.01);

			// --- Işınlanma (gerçek G tuşu): 40 blok doğudaki dost minyona; 3 sn kanal, (4.5 × 2240/5000 + 0.5) = 2.52 sn atılma ---
			s.runCommand("tp @p 20.5 -60 20.5 -90 0");
			int dusmanId = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, "isinlanma,arindirma");
				SihirdarBuyuleri.beklemeSifirla(p);
				Minyon dusman = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
				dusman.snapTo(40.5, -60, 20.5, 0, 0);
				dusman.setNoAi(true);
				return dusman.getId();
			});
			c.waitTicks(3);
			c.getInput().pressKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
			c.waitTicks(5);
			boolean dusmanaYok = s.computeOnServer(sv -> SihirdarBuyuleri.isinlaniyor(oyuncu(sv)));
			kontrol("isinlanma dusman minyona olmaz", dusmanaYok ? 1 : 0, !dusmanaYok);

			// --- Haritadan seçim (gerçek fare): nişangahta dost yok → harita ekranı; rakibe tık olmaz, dosta tık ışınlar ---
			boolean haritaAcik = c.computeOnClient(mc -> mc.gui.screen() instanceof com.kuzencraft.sampiyonlar.client.IsinlanmaEkrani);
			kontrol("nisangahta dost yok -> harita ekrani acildi", haritaAcik ? 1 : 0, haritaAcik);
			int dostId = s.computeOnServer(sv -> {
				Minyon dost = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				dost.snapTo(20.5, -60, 60.5, 0, 0); // güneyde: nişangahta değil
				dost.setNoAi(true);
				return dost.getId();
			});
			for (int i = 0; i < 40 && c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.MinimapHud.durum().birimler().stream()
					.noneMatch(b -> b.id() == dostId)); i++) c.waitTicks(1);
			c.waitTicks(2);
			int[] dusmanNokta = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.IsinlanmaEkrani.merkez(mc, dusmanId));
			c.getInput().setCursorPos(dusmanNokta[0], dusmanNokta[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(4);
			boolean rakibeYok = s.computeOnServer(sv -> SihirdarBuyuleri.isinlaniyor(oyuncu(sv)));
			boolean halaAcik = c.computeOnClient(mc -> mc.gui.screen() instanceof com.kuzencraft.sampiyonlar.client.IsinlanmaEkrani);
			kontrol("haritada rakip minyona tik isinlamaz (ekran acik kalir)", dusmanNokta[0], dusmanNokta[0] > 0 && !rakibeYok && halaAcik);
			int[] dostNokta = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.IsinlanmaEkrani.merkez(mc, dostId));
			c.getInput().setCursorPos(dostNokta[0], dostNokta[1]);
			c.waitTicks(2);
			c.takeScreenshot("isinlanma-harita");
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(4);
			int haritaHedef = s.computeOnServer(sv -> {
				var h = SihirdarBuyuleri.tpHedefi(oyuncu(sv));
				return h == null ? -1 : h.getId();
			});
			boolean kapandi = c.computeOnClient(mc -> mc.gui.screen() == null);
			kontrol("haritada dost minyona tik -> o minyona isinlanma, ekran kapandi", haritaHedef, haritaHedef == dostId && kapandi);
			// Haritadan başlayan kanalı kes (sersemletme: tam bekleme), sonra kanal + atılma ölçümü (yine haritadan)
			s.runOnServer(sv -> KitleKontrol.sersemlet(oyuncu(sv), 10));
			c.waitTicks(4);
			boolean haritaKesildi = s.computeOnServer(sv -> !SihirdarBuyuleri.isinlaniyor(oyuncu(sv)));
			kontrol("haritadan baslayan kanal sersemletmeyle kesildi", haritaKesildi ? 1 : 0, haritaKesildi);
			s.runOnServer(sv -> {
				KitleKontrol.arindir(oyuncu(sv));
				SihirdarBuyuleri.beklemeSifirla(oyuncu(sv));
			});
			c.waitTicks(2);
			s.runOnServer(sv -> {
				Minyonlar.sifirla();
				Minyon dost = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				dost.snapTo(60.5, -60, 20.5, 0, 0);
				dost.setNoAi(true);
				kanalHedefi = dost.getId();
			});
			c.waitTicks(3);
			// Bakış minyonun üstünde olsa da maçta hedef haritada tıklanır
			c.getInput().pressKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
			int[] kanalNokta = {-1, -1};
			for (int i = 0; i < 40 && kanalNokta[0] < 0; i++) {
				c.waitTicks(1);
				kanalNokta = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.IsinlanmaEkrani.merkez(mc, kanalHedefi));
			}
			c.getInput().setCursorPos(kanalNokta[0], kanalNokta[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(17);
			double[] kanal = s.computeOnServer(sv -> new double[] {SihirdarBuyuleri.isinlaniyor(oyuncu(sv)) ? 1 : 0, oyuncu(sv).getX()});
			int hudKanal = c.computeOnClient(mc -> BuyuHud.durum.kanal());
			kontrol("isinlanma kanalda, yerinde (x 20.5), HUD kanal cubugu", hudKanal, kanal[0] == 1 && Math.abs(kanal[1] - 20.5) < 0.2 && hudKanal > 0);
			c.takeScreenshot("isinlanma-kanal");
			c.waitTicks(45); // 3 sn kanal (60 tick) bitti, atılma sürüyor
			double[] atilma = s.computeOnServer(sv -> new double[] {SihirdarBuyuleri.atiliyor(oyuncu(sv)) ? 1 : 0,
					com.kuzencraft.sampiyonlar.champion.Dokunulmazlik.aktif(oyuncu(sv)) ? 1 : 0, SihirdarBuyuleri.atilmaTick(false, 40)});
			kontrol("atilma: hedef alinamaz, 40 blok = 50 tick", atilma[2], atilma[0] == 1 && atilma[1] == 1 && atilma[2] == 50);
			c.waitTicks(60);
			double[] vardi = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				return new double[] {p.getX(), SihirdarBuyuleri.isinlaniyor(p) ? 1 : 0, SihirdarBuyuleri.kalanTick(p, 0) / 20.0};
			});
			kontrol("isinlanma minyonun yanina vardi (x ~60.5)", vardi[0], Math.abs(vardi[0] - 60.5) < 4 && vardi[1] == 0);
			kontrol("isinlanma beklemesi atilmadan sonra 300 sn", vardi[2], vardi[2] > 297 && vardi[2] <= 300);

			// --- Kanal sersemletmeyle kesilir (tam bekleme) ---
			double[] kesik = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				SihirdarBuyuleri.beklemeSifirla(p);
				p.teleportTo(20.5, -60, 20.5);
				Minyon dost = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				dost.snapTo(30.5, -60, 20.5, 0, 0);
				dost.setNoAi(true);
				SihirdarBuyuleri.isinlanmaBaslat(p, 0, dost);
				return new double[] {SihirdarBuyuleri.isinlaniyor(p) ? 1 : 0};
			});
			c.waitTicks(10);
			s.runOnServer(sv -> KitleKontrol.sersemlet(oyuncu(sv), 10));
			c.waitTicks(2);
			double[] kesildi = s.computeOnServer(sv -> new double[] {SihirdarBuyuleri.isinlaniyor(oyuncu(sv)) ? 1 : 0,
					SihirdarBuyuleri.kalanTick(oyuncu(sv), 0) / 20.0, oyuncu(sv).getX()});
			kontrol("sersemletme kanali keser, tam bekleme", kesildi[1], kesik[0] == 1 && kesildi[0] == 0 && kesildi[1] > 295 && Math.abs(kesildi[2] - 20.5) < 0.5);

			// --- 10:00 → Serbest Işınlanma: 2 sn bekleme, 330 − 10 × (sv − 1) (10. seviyede 240), varınca 3 sn %50 hız ---
			s.runOnServer(sv -> {
				SihirdarBuyuleri.beklemeSifirla(oyuncu(sv));
				KitleKontrol.arindir(oyuncu(sv));
				Mac.oyunSuresiAyarla(10 * 60 * 20);
			});
			c.waitTicks(3);
			double[] serbest = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				return new double[] {SihirdarBuyuleri.serbestMi(p) ? 1 : 0, SihirdarBuyuleri.kalanTick(p, 0) / 20.0,
						SihirdarBuyuleri.bekleme(p, "isinlanma"), SihirdarBuyuleri.serbestBekleme(5), SihirdarBuyuleri.serbestBekleme(10),
						SihirdarBuyuleri.serbestBekleme(18), SihirdarBuyuleri.atilmaTick(true, 10),
						SihirdarBuyuleri.serbestBekleme(AbilityManager.durum(p).statlar.seviye)};
			});
			kontrol("10:00'da serbest isinlanma, 2 sn bekleme", serbest[1], serbest[0] == 1 && serbest[1] > 1.7 && serbest[1] <= 2);
			kontrol("serbest bekleme (seviyede) / sv5 290 / sv10 240 / sv18 240", serbest[2],
					serbest[2] == serbest[7] && serbestBekleme1(s) == 330 && serbest[3] == 290 && serbest[4] == 240 && serbest[5] == 240);
			kontrol("serbest atilma 10 blok = (3.5 x 560/18000 + 0.5) sn = 12 tick", serbest[6], serbest[6] == 12);
			c.waitTicks(40);
			s.runCommand("tp @p 20.5 -60 20.5 -90 0");
			c.waitTicks(3);
			s.runOnServer(sv -> { // haritada 30.5'teki dost minyona tık (paketin sunucudaki kapısı)
				for (Minyon m : Minyonlar.canli()) {
					if (Math.abs(m.getX() - 30.5) < 1) SihirdarBuyuleri.haritadanIsinlan(oyuncu(sv), 0, m.getId());
				}
			});
			c.waitTicks(3);
			c.takeScreenshot("isinlanma-serbest-kanal");
			c.waitTicks(60 + 15);
			double[] serbestVaris = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				return new double[] {p.getX(), AbilityManager.durum(p).statlar.bonus("hareket"), SihirdarBuyuleri.kalanTick(p, 0) / 20.0};
			});
			kontrol("serbest isinlanma vardi, +%50 hareket hizi, seviyedeki bekleme", serbestVaris[2],
					Math.abs(serbestVaris[0] - 30.5) < 4 && Math.abs(serbestVaris[1] - 0.5) < 0.001 && serbestVaris[2] > serbest[7] - 3
							&& serbestVaris[2] <= serbest[7]);
			s.runOnServer(sv -> Minyonlar.sifirla());
			s.runOnServer(sv -> oyuncu(sv).setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, "carpma,arindirma"));

			// --- Tutuşturma ve Bitkinlik: sahte kırmızı şampiyon (Taş Dev) ---
			double[] sahte = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				FakePlayer f = FakePlayer.get(sv.overworld(), new GameProfile(UUID.fromString("00000000-0000-0000-0000-00000000beef"), "KirmiziSahte"));
				kadroya(f, "kirmizi"); // maçta kadro dışı oyuncu karışamaz (Izleyiciler)
				AbilityManager.sampiyonSec(f, ChampionRegistry.get("tas_dev"));
				Statlar fs = AbilityManager.durum(f).statlar;
				StatMotoru.uygula(f, fs);
				SihirdarBuyuleri.tutusturmaUygula(p, f);
				f.setHealth(f.getMaxHealth() - 300);
				float h0 = f.getHealth();
				f.heal(100);
				double iyilesen = f.getHealth() - h0;
				double cikisOnce = Hasar.sonMiktar(f, p, 100, Hasar.Tur.FIZIKSEL);
				SihirdarBuyuleri.bitkinlikUygula(p, f);
				double cikis = Hasar.sonMiktar(f, p, 100, Hasar.Tur.FIZIKSEL);
				double gercek = Hasar.sonMiktar(f, p, 100, Hasar.Tur.GERCEK);
				double[] r = {fs.bonus("iyilesmeAzaltma"), iyilesen, fs.bonus("hasarCikisAzaltma"), cikis / cikisOnce, gercek};
				AbilityManager.sampiyonSec(f, null);
				kadroya(f, null);
				return r;
			});
			kontrol("tutusturma: %40 iyilesme azaltma (100 → 60)", sahte[1], Math.abs(sahte[0] - 0.4) < 0.001 && Math.abs(sahte[1] - 60) < 0.5);
			kontrol("bitkinlik: verdigi fiziksel hasar %35 az, gercek 100 kaldi", sahte[3], Math.abs(sahte[2] - 0.35) < 0.001 && Math.abs(sahte[3] - 0.65) < 0.01 && Math.abs(sahte[4] - 100) < 0.01);
			double[] formul = s.computeOnServer(sv -> new double[] {SihirdarBuyuleri.tutusturmaHasari(1), SihirdarBuyuleri.tutusturmaHasari(5),
					SihirdarBuyuleri.tutusturmaHasari(6), SihirdarBuyuleri.tutusturmaHasari(18), SihirdarBuyuleri.iyilestirmeMiktari(18),
					SihirdarBuyuleri.bariyerMiktari(20)});
			kontrol("tutusturma 70 / 150 / 175 / 475", formul[3], formul[0] == 70 && formul[1] == 150 && formul[2] == 175 && formul[3] == 475);
			kontrol("iyilestirme sv18 318, bariyer sv20 502.35", formul[4], formul[4] == 318 && Math.abs(formul[5] - 502.35) < 0.01);

			// --- Seçim ekranı ---
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(new com.kuzencraft.sampiyonlar.client.BuyuSecimEkrani(null)));
			c.waitTicks(5);
			c.takeScreenshot("buyu-secim-ekrani");
			// Gerçek fare tıklamasıyla iki adım: önce [H] yuvası (Tutuşturma), sonra Çarpma kartı
			s.runOnServer(sv -> oyuncu(sv).setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, "sicrama,tutusturma"));
			c.waitTicks(3);
			int[] hYuva = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.BuyuSecimEkrani.merkez(mc, 1, null));
			c.getInput().setCursorPos(hYuva[0], hYuva[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(2);
			int[] carpmaKart = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.BuyuSecimEkrani.merkez(mc, 0, "carpma"));
			c.getInput().setCursorPos(carpmaKart[0], carpmaKart[1]);
			c.waitTicks(2);
			c.takeScreenshot("buyu-secim-yuva-secili");
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(5);
			String tikla = s.computeOnServer(sv -> String.join(",", SihirdarBuyuleri.secili(oyuncu(sv))));
			kontrol("secim ekrani: H yuvasi -> Carpma (iki tik)", tikla.equals("sicrama,carpma") ? 1 : 0, tikla.equals("sicrama,carpma"));
			// Listede takılı büyüye (Sıçrama, G) tıklamak da yuvayı seçer; sonra İyileştirme
			int[] sicrama = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.BuyuSecimEkrani.merkez(mc, 0, "sicrama"));
			c.getInput().setCursorPos(sicrama[0], sicrama[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(2);
			int[] iyiKart = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.BuyuSecimEkrani.merkez(mc, 0, "iyilestirme"));
			c.getInput().setCursorPos(iyiKart[0], iyiKart[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(5);
			String tikla2 = s.computeOnServer(sv -> String.join(",", SihirdarBuyuleri.secili(oyuncu(sv))));
			kontrol("secim ekrani: listedeki Sicrama -> Iyilestirme", tikla2.equals("iyilestirme,carpma") ? 1 : 0, tikla2.equals("iyilestirme,carpma"));
			c.takeScreenshot("buyu-secim-sonra");
			c.runOnClient(mc -> mc.gui.setScreen(null));

			// --- Rol: Orman Çarpma'yı verir, başka rol geri alır ---
			s.runOnServer(sv -> oyuncu(sv).setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, "sicrama,tutusturma"));
			String[] rol = s.computeOnServer(sv -> {
				com.kuzencraft.sampiyonlar.mac.Roller.sec(oyuncu(sv), "orman");
				String a1 = String.join(",", SihirdarBuyuleri.secili(oyuncu(sv)));
				com.kuzencraft.sampiyonlar.mac.Roller.sec(oyuncu(sv), "orta");
				String a2 = String.join(",", SihirdarBuyuleri.secili(oyuncu(sv)));
				com.kuzencraft.sampiyonlar.mac.Roller.sec(oyuncu(sv), "");
				return new String[] {a1, a2};
			});
			kontrol("rol: orman -> Sicrama + Carpma", rol[0].equals("sicrama,carpma") ? 1 : 0, rol[0].equals("sicrama,carpma"));
			kontrol("rol: ormandan cikinca Carpma gider", rol[1].equals("sicrama,tutusturma") ? 1 : 0, rol[1].equals("sicrama,tutusturma"));
			s.runOnServer(sv -> oyuncu(sv).setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, "sicrama,tutusturma"));
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Büyü testleri başarısız: " + hatalar);
	}

	private static double serbestBekleme1(TestServerContext s) {
		return s.computeOnServer(sv -> SihirdarBuyuleri.serbestBekleme(1));
	}
}

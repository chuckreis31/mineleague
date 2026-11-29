package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.client.PingIstemci;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.efekt.Gosterge;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;

/**
 * Göstergeli atış: gerçek tuş basışlarıyla (oyuncu gibi) basılı tut → gösterge, bırak → atış, sağ tık → iptal,
 * hızlı dokunuş → atış, N → hızlı atış modu. Göstergelerin ekran görüntüleri "gosterge-*".
 * Sihirdar büyüleri gerçek F/G tuşlarıyla (F el değiştirmez); maçta E envanteri açmaz.
 */
@Katman(Katman.HIZLI)
public class GostergeTest extends TestTabani {
	public GostergeTest() {
		bicim = "%.0f";
	}

	private int x = 0;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set midnight");
			s.runCommand("gamerule advance_time false");
			s.runCommand("effect give @a minecraft:resistance infinite 255 true");
			context.runOnClient(mc -> SampiyonlarClient.hizliAtis = false);

			// --- Alan göstergesi (Kara Büyücü X): basılıyken atılmamalı, bırakınca atılmalı ---
			hazirla("kara_buyucu", 25);
			context.getInput().holdKey(SampiyonlarClient.TUSLAR[1]);
			c.waitTicks(5);
			boolean gostergeVar = context.computeOnClient(mc -> Gosterge.aktif != null);
			kontrol("alan: basiliyken gosterge acik", gostergeVar ? 1 : 0, gostergeVar);
			kontrol("alan: basiliyken henuz atilmadi (bekleme 0)", sayac(1), sayac(1) == 0);
			ekran("gosterge-alan");
			context.getInput().releaseKey(SampiyonlarClient.TUSLAR[1]);
			c.waitTicks(4);
			kontrol("alan: birakinca atildi (bekleme > 0)", sayac(1), sayac(1) > 0);
			boolean kapandi = context.computeOnClient(mc -> Gosterge.aktif == null);
			kontrol("alan: birakinca gosterge kapandi", kapandi ? 1 : 0, kapandi);

			// --- Çizgi göstergesi (Kara Büyücü Z) ---
			hazirla("kara_buyucu", 0);
			context.getInput().holdKey(SampiyonlarClient.TUSLAR[0]);
			c.waitTicks(4);
			ekran("gosterge-cizgi");
			context.getInput().releaseKey(SampiyonlarClient.TUSLAR[0]);
			c.waitTicks(4);
			kontrol("cizgi: birakinca atildi", sayac(0), sayac(0) > 0);

			// --- Hedef göstergesi (Kara Büyücü V) zombiyle ---
			zombi(0, 8);
			c.waitTicks(3);
			context.getInput().holdKey(SampiyonlarClient.TUSLAR[3]);
			c.waitTicks(4);
			ekran("gosterge-hedef");
			context.getInput().releaseKey(SampiyonlarClient.TUSLAR[3]);
			c.waitTicks(4);
			kontrol("hedef: birakinca atildi", sayac(3), sayac(3) > 0);
			s.runCommand("kill @e[type=minecraft:zombie]");

			// --- Sağ tıkla iptal ---
			hazirla("kara_buyucu", 25);
			context.getInput().holdKey(SampiyonlarClient.TUSLAR[2]);
			c.waitTicks(3);
			context.getInput().holdKey(o -> o.keyUse);
			c.waitTicks(2);
			context.getInput().releaseKey(o -> o.keyUse);
			context.getInput().releaseKey(SampiyonlarClient.TUSLAR[2]);
			c.waitTicks(4);
			kontrol("iptal: sag tik sonrasi birakinca atilmadi", sayac(2), sayac(2) == 0);

			// --- Hızlı dokunuş (bas-bırak) yine atar ---
			context.getInput().pressKey(SampiyonlarClient.TUSLAR[2]);
			c.waitTicks(4);
			kontrol("dokunus: hizli bas-birak atti", sayac(2), sayac(2) > 0);

			// --- N: hızlı atış modu, basınca hemen atılır ---
			hazirla("isik_buyucusu", 0);
			context.getInput().pressKey(SampiyonlarClient.MOD_TUSU);
			c.waitTicks(2);
			int paket0 = context.computeOnClient(mc -> SampiyonlarClient.yetenekPaketi);
			context.getInput().holdKey(SampiyonlarClient.TUSLAR[0]);
			for (int i = 0; i < 12; i++) {
				// İşletim sisteminin tuş tekrarı: vanilya her tekrar olayında KeyMapping.click çağırır (KeyboardHandler.keyPress)
				context.runOnClient(mc -> net.minecraft.client.KeyMapping.click(
						net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.getBoundKeyOf(SampiyonlarClient.TUSLAR[0])));
				c.waitTicks(1);
			}
			kontrol("hizli mod: basili tutarken atildi", sayac(0), sayac(0) > 0);
			int paket = context.computeOnClient(mc -> SampiyonlarClient.yetenekPaketi) - paket0;
			kontrol("hizli mod: basili tut + tus tekrari = tek yetenek paketi (H6)", paket, paket == 1);
			context.getInput().releaseKey(SampiyonlarClient.TUSLAR[0]);
			context.getInput().pressKey(SampiyonlarClient.MOD_TUSU);
			c.waitTicks(2);
			boolean geriDondu = context.computeOnClient(mc -> !SampiyonlarClient.hizliAtis);
			kontrol("N: gostergeli moda geri dondu", geriDondu ? 1 : 0, geriDondu);

			// --- Diğer gösterge türlerinin görüntüleri (önceki atışların efektlerinden uzakta) ---
			x = 80;
			gorsel("kasif", 0, 10, "gosterge-cizgi-temiz");
			gorsel("kasif", 2, 10, "gosterge-yon");
			gorsel("ruzgar_kilici", 1, 15, "gosterge-duvar");
			gorsel("gunes_muhafizi", 1, 30, "gosterge-cevre");
			gorsel("gunes_muhafizi", 3, 20, "gosterge-gunes-alan");

			pasifDerece();
			ping();
			buyuVeEnvanter();
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Gösterge testleri başarısız: " + hatalar);
	}

	/**
	 * Ping tuşu (orta tık): kısa basış = genel ping; basılı tut → radyal menü (kamera dönmez), fare yukarı → Tehlike.
	 * Sunucu pingi takıma (oyuncunun kendisine de) yollar. Görüntüler "ping-menu", "ping-tehlike".
	 */
	private void ping() {
		x = 120;
		hazirla("kasif", 30);
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Takimlar.katil(oyuncu(sv), com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI));
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.mac.Pingler.sifirla());
		c.waitTicks(2);
		int g0 = c.computeOnClient(mc -> PingIstemci.gonderilen), a0 = c.computeOnClient(mc -> PingIstemci.alinan);
		c.getInput().pressKey(SampiyonlarClient.PING_TUSU);
		c.waitTicks(4);
		int g1 = c.computeOnClient(mc -> PingIstemci.gonderilen), tur1 = c.computeOnClient(mc -> PingIstemci.sonGonderilen);
		kontrol("ping: kisa basis genel ping gonderdi", tur1, g1 == g0 + 1 && tur1 == com.kuzencraft.sampiyonlar.mac.Pingler.GENEL);
		int a1 = c.computeOnClient(mc -> PingIstemci.alinan);
		kontrol("ping: sunucu takima (bana) yolladi", a1 - a0, a1 == a0 + 1);

		// Test penceresinde fare yakalı değil (oyunda olduğu gibi yakala); yakalamadan sonraki ilk hareket yutulur
		c.runOnClient(mc -> mc.mouseHandler.grabMouse());
		c.waitTicks(2);
		c.getInput().moveCursor(1, 0);
		c.waitTicks(2);
		float[] bakis0 = c.computeOnClient(mc -> new float[] {mc.player.getYRot(), mc.player.getXRot()});
		c.getInput().holdKey(SampiyonlarClient.PING_TUSU);
		c.waitTicks(6);
		c.getInput().moveCursor(0, -300);
		c.waitTicks(3);
		boolean acik = c.computeOnClient(mc -> PingIstemci.menuAcik());
		int secili = c.computeOnClient(mc -> PingIstemci.secili());
		kontrol("ping: basili tutunca radyal menu acik", acik ? 1 : 0, acik);
		kontrol("ping: fare yukari = Tehlike secili", secili, secili == com.kuzencraft.sampiyonlar.mac.Pingler.TEHLIKE);
		float[] bakis1 = c.computeOnClient(mc -> new float[] {mc.player.getYRot(), mc.player.getXRot()});
		double donme = Math.abs(bakis1[0] - bakis0[0]) + Math.abs(bakis1[1] - bakis0[1]);
		kontrol("ping: menu acikken kamera donmedi", donme, donme < 0.5);
		ekran("ping-menu");
		c.getInput().releaseKey(SampiyonlarClient.PING_TUSU);
		c.waitTicks(4);
		int tur2 = c.computeOnClient(mc -> PingIstemci.sonGonderilen);
		kontrol("ping: birakinca Tehlike gonderildi", tur2, tur2 == com.kuzencraft.sampiyonlar.mac.Pingler.TEHLIKE);
		boolean kapandi = c.computeOnClient(mc -> !PingIstemci.menuAcik());
		kontrol("ping: birakinca menu kapandi", kapandi ? 1 : 0, kapandi);
		ekran("ping-tehlike");
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Takimlar.katil(oyuncu(sv), null));
	}

	/**
	 * Pasif yuva da derece alır (LoL): maç başı (seviye 1, 1 puan) Gece Avcısı'nın Gümüş Oklar'ında HUD "+" gösterir,
	 * gerçek Ctrl+2 ile derecesi 1 olur. Görüntü "derece-pasif".
	 */
	private void pasifDerece() {
		x = 100;
		hazirla("gece_avcisi", 0);
		s.runOnServer(sv -> AbilityManager.durum(oyuncu(sv)).statlar.macBasi());
		c.waitTicks(10);
		boolean arti = c.computeOnClient(mc -> SampiyonlarClient.stat.aktif() && SampiyonlarClient.stat.puan() > 0
				&& SampiyonlarClient.stat.derece().get(1) == 0
				&& com.kuzencraft.sampiyonlar.client.YetenekHud.gelistirilebilir(SampiyonlarClient.stat, 1));
		kontrol("pasif derece: mac basi Gumus Oklar'da + gorunur", arti ? 1 : 0, arti);
		ekran("derece-pasif");
		c.getInput().holdKey(SampiyonlarClient.GELISTIR_TUSU);
		c.waitTicks(1);
		c.getInput().pressKey(SampiyonlarClient.TUSLAR[1]);
		c.waitTicks(3);
		c.getInput().releaseKey(SampiyonlarClient.GELISTIR_TUSU);
		c.waitTicks(5);
		int[] d = s.computeOnServer(sv -> {
			var st = AbilityManager.durum(oyuncu(sv)).statlar;
			return new int[] {st.derece[1], st.puan};
		});
		kontrol("pasif derece: Ctrl+2 ile W derecesi 1, puan 0", d[0] * 10 + d[1], d[0] == 1 && d[1] == 0);
		int istemci = c.computeOnClient(mc -> SampiyonlarClient.stat.derece().get(1));
		kontrol("pasif derece: HUD'a W derecesi 1 geldi", istemci, istemci == 1);
		ekran("derece-pasif-sonra");
	}

	/** F/G sihirdar büyüleri (F vanilla el değiştirmeyi tetiklemez); maçta E envanter ekranını açmaz, maç dışında açar. */
	private void buyuVeEnvanter() {
		x = 160;
		hazirla("kasif", 0);
		s.runCommand("execute as @p run sampiyon buyu f sicrama");
		s.runCommand("execute as @p run sampiyon buyu g iyilestirme");
		s.runCommand("item replace entity @p weapon.mainhand with minecraft:stick");
		s.runCommand("item replace entity @p weapon.offhand with minecraft:air");
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.beklemeSifirla(oyuncu(sv)));
		c.waitTicks(3);
		String tuslar = c.computeOnClient(mc -> SampiyonlarClient.BUYU_TUSLARI[0].saveString() + " " + SampiyonlarClient.BUYU_TUSLARI[1].saveString());
		kontrol("buyu tuslari F/G (" + tuslar + ")", 0, tuslar.equals("key.keyboard.f key.keyboard.g"));
		net.minecraft.world.phys.Vec3 k0 = s.computeOnServer(sv -> oyuncu(sv).position());
		c.getInput().pressKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
		c.waitTicks(5);
		long f = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.kalanTick(oyuncu(sv), 0));
		double yol = s.computeOnServer(sv -> oyuncu(sv).position()).subtract(k0).horizontalDistance();
		kontrol("F: sicrama kullanildi (bekleme " + f + ")", yol, f > 0 && yol > 3);
		boolean elAyni = s.computeOnServer(sv -> oyuncu(sv).getMainHandItem().is(net.minecraft.world.item.Items.STICK)
				&& oyuncu(sv).getOffhandItem().isEmpty());
		kontrol("F: el degistirmedi (cubuk ana elde)", elAyni ? 1 : 0, elAyni);
		c.getInput().pressKey(o -> SampiyonlarClient.BUYU_TUSLARI[1]);
		c.waitTicks(5);
		long g = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.kalanTick(oyuncu(sv), 1));
		kontrol("G: iyilestirme kullanildi (bekleme)", g, g > 0);

		// Maç dışında E envanteri açar (karşılaştırma), maçta açmaz (maç durumu istemcide taklit edilir)
		c.getInput().pressKey(o -> o.keyInventory);
		c.waitTicks(3);
		boolean disarida = c.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen);
		kontrol("mac disi: E envanteri acti", disarida ? 1 : 0, disarida);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(2);
		c.runOnClient(mc -> com.kuzencraft.sampiyonlar.client.EsyaHud.durum = new com.kuzencraft.sampiyonlar.network.EnvanterPayload(
				true, 0, List.of(), List.of(), false, "", 0, 0, List.of(), List.of(), false, com.kuzencraft.sampiyonlar.network.EnvanterPayload.Yavru.YOK, ""));
		c.waitTicks(2);
		c.getInput().pressKey(o -> o.keyInventory);
		c.waitTicks(3);
		boolean macta = c.computeOnClient(mc -> mc.gui.screen() == null);
		kontrol("macta: E envanteri acmadi", macta ? 1 : 0, macta);
		// Maçta T sohbet açmaz (yutulur), Enter açar (LoL); maç dışında T açar, Enter bir şey yapmaz (sessiz mod)
		// (sunucunun maç dışı boş envanter paketi en geç 40 tick'te bir gelir: taklit edilen maç durumunu tazele)
		c.runOnClient(mc -> com.kuzencraft.sampiyonlar.client.EsyaHud.durum = new com.kuzencraft.sampiyonlar.network.EnvanterPayload(
				true, 0, List.of(), List.of(), false, "", 0, 0, List.of(), List.of(), false, com.kuzencraft.sampiyonlar.network.EnvanterPayload.Yavru.YOK, ""));
		int yutulan0 = c.computeOnClient(mc -> SampiyonlarClient.yutulanSohbet);
		c.getInput().pressKey(o -> o.keyChat);
		c.waitTicks(3);
		boolean tKapali = c.computeOnClient(mc -> mc.gui.screen() == null && SampiyonlarClient.yutulanSohbet > yutulan0);
		kontrol("macta: T sohbet acmadi (yutuldu)", tKapali ? 1 : 0, tKapali);
		c.getInput().pressKey(SampiyonlarClient.SOHBET_TUSU);
		c.waitTicks(3);
		boolean enterActi = c.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen);
		kontrol("macta: Enter sohbet acti", enterActi ? 1 : 0, enterActi);
		ekran("macta-enter-sohbet");
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(3);
		boolean kapaliKaldi = c.computeOnClient(mc -> mc.gui.screen() == null);
		kontrol("macta: sohbet kapaninca kendiliginden yeniden acilmadi", kapaliKaldi ? 1 : 0, kapaliKaldi);
		c.runOnClient(mc -> com.kuzencraft.sampiyonlar.client.EsyaHud.durum = com.kuzencraft.sampiyonlar.network.EnvanterPayload.BOS);
		c.waitTicks(2);
		c.getInput().pressKey(SampiyonlarClient.SOHBET_TUSU);
		c.waitTicks(3);
		boolean enterDisarida = c.computeOnClient(mc -> mc.gui.screen() == null);
		kontrol("mac disi: Enter sohbet acmadi", enterDisarida ? 1 : 0, enterDisarida);
		c.getInput().pressKey(o -> o.keyChat);
		c.waitTicks(3);
		boolean tDisarida = c.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen);
		kontrol("mac disi: T sohbet acti", tDisarida ? 1 : 0, tDisarida);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(2);
		s.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
	}

	private void gorsel(String sampiyon, int slot, int egim, String ad) {
		hazirla(sampiyon, egim);
		c.getInput().holdKey(SampiyonlarClient.TUSLAR[slot]);
		c.waitTicks(4);
		ekran(ad);
		// atmadan iptal et (sağ tık), sonra bırak
		c.getInput().holdKey(o -> o.keyUse);
		c.waitTicks(2);
		c.getInput().releaseKey(o -> o.keyUse);
		c.getInput().releaseKey(SampiyonlarClient.TUSLAR[slot]);
		c.waitTicks(2);
	}

	private void hazirla(String sampiyon, int egim) {
		s.runCommand("tp @p " + x + " -60 0 0 " + egim);
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), sampiyon);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
		});
		c.waitTicks(5);
	}

	private int sayac(int slot) {
		return s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[slot]);
	}

	private void ekran(String ad) {
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot(ad);
	}

	private void zombi(double dx, double dz) {
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Zombie z = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
			z.snapTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180, 0);
			z.setNoAi(true);
			z.setPersistenceRequired();
			p.level().addFreshEntity(z);
		});
	}
}

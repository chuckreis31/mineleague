package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;

/**
 * Oyunu açıp bir dünya kurar ve:
 *  1) HUD'un ve seçim ekranının ekran görüntülerini alır (run/screenshots altında),
 *  2) Zirve Kılıcı'nın oyuncuyu hedefe doğru gerçekten taşıdığını kontrol eder.
 */
public class GorselTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return; // harita testi çalışıyor, bunu atla
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			var sunucu = dunya.getServer();

			// --- HUD: Güneş Muhafızı ---
			sunucu.runOnServer(s -> {
				ServerPlayer p = oyuncu(s);
				ModNetworking.sec(p, "gunes_muhafizi");
			});
			context.waitTicks(10);
			context.takeScreenshot("sampiyonlar-hud-bos");

			sunucu.runOnServer(s -> {
				ServerPlayer p = oyuncu(s);
				AbilityManager.useAbility(p, new YetenekKullanPayload(0, 0, 0)); // Şafak Kalkanı (aktif çerçeve)
				AbilityManager.useAbility(p, new YetenekKullanPayload(1, 0, 0)); // Tutulma (aktif + bekleme)
			});
			context.waitTicks(10);
			context.takeScreenshot("sampiyonlar-hud-aktif");

			// --- Zirve Kılıcı atılması ---
			sunucu.runCommand("tp @p 0 -60 0 0 0"); // güneye (+Z) bak
			context.waitTicks(10);
			sunucu.runOnServer(s -> {
				ServerPlayer p = oyuncu(s);
				Zombie z = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
				z.snapTo(p.getX(), p.getY(), p.getZ() + 8, 0, 0);
				z.setNoAi(true);
				z.setPersistenceRequired();
				p.level().addFreshEntity(z);
			});
			context.waitTicks(5);
			double[] once = sunucu.computeOnServer(s -> new double[] {oyuncu(s).getZ()});
			sunucu.runOnServer(s -> AbilityManager.useAbility(oyuncu(s), new YetenekKullanPayload(2, 0, 0)));
			context.waitTicks(25);
			double[] sonra = sunucu.computeOnServer(s -> new double[] {oyuncu(s).getZ()});
			double yol = sonra[0] - once[0];
			System.out.println("[SAMPIYON-TEST] Zirve Kilici atilma mesafesi: " + yol + " blok");
			if (yol < 4.0) {
				throw new AssertionError("Zirve Kılıcı oyuncuyu hedefe taşımadı (sadece " + yol + " blok)");
			}
			context.takeScreenshot("sampiyonlar-zirve-sonrasi");

			// --- Kara Büyücü ---
			sunucu.runOnServer(s -> ModNetworking.sec(oyuncu(s), "kara_buyucu"));
			sunucu.runCommand("kill @e[type=minecraft:zombie]");
			sunucu.runCommand("tp @p 0 -60 30 0 0");
			context.waitTicks(10);
			int[] zombiId = new int[1];
			sunucu.runOnServer(s -> {
				ServerPlayer p = oyuncu(s);
				Zombie z = zombi(p, 0, 7);
				zombiId[0] = z.getId();
			});
			context.waitTicks(5);

			// Kötücül Darbe: zombiye isabet etmeli ve Güç kazandırmalı
			sunucu.runOnServer(s -> AbilityManager.useAbility(oyuncu(s), new YetenekKullanPayload(0, 0, 0)));
			context.waitTicks(15);
			float[] sonuc = sunucu.computeOnServer(s -> {
				ServerPlayer p = oyuncu(s);
				var z = (Zombie) p.level().getEntity(zombiId[0]);
				Integer guc = p.getAttached(com.kuzencraft.sampiyonlar.champion.champions.KaraBuyucu.GUC);
				return new float[] {z == null ? -1 : z.getHealth(), guc == null ? 0 : guc};
			});
			System.out.println("[SAMPIYON-TEST] Kotucul Darbe sonrasi zombi cani: " + sonuc[0] + ", Guc: " + sonuc[1]);
			// LoL: Q 240 büyü hasarı (seviye 18, derece 5, 0 YG) → zombiye /30 = 8. Güç sadece şampiyon isabetinden gelir.
			if (sonuc[0] > 12.6 || sonuc[0] < 10.4) { // gündüz: güneşte yanma 1-2 can ekleyebilir
				throw new AssertionError("Kötücül Darbe LoL hasarı (240/30=8) vermedi: zombi canı " + sonuc[0]);
			}

			// İlkel Patlama: takip eden mermi zombiye ulaşmalı
			sunucu.runOnServer(s -> AbilityManager.useAbility(oyuncu(s), new YetenekKullanPayload(3, 0, 0)));
			context.waitTicks(20);
			float sonrakiCan = sunucu.computeOnServer(s -> {
				var z = (Zombie) oyuncu(s).level().getEntity(zombiId[0]);
				return z == null || !z.isAlive() ? 0F : z.getHealth();
			});
			System.out.println("[SAMPIYON-TEST] Ilkel Patlama sonrasi zombi cani: " + sonrakiCan);
			if (sonrakiCan >= sonuc[0]) {
				throw new AssertionError("İlkel Patlama hasar vermedi");
			}

			// Olay Ufku ve Karanlık Madde: görsel kontrol (aşağı bakarak yere nişan al)
			sunucu.runCommand("tp @p 0 -60 30 0 35");
			context.waitTicks(5);
			sunucu.runOnServer(s -> {
				ServerPlayer p = oyuncu(s);
				zombi(p, 0, 3);
				AbilityManager.sayaclariSifirla(p);
				AbilityManager.useAbility(p, new YetenekKullanPayload(2, 0, 0));
			});
			sunucu.runCommand("tp @p 0 -56 22 0 35"); // geri çekil, yukarıdan bak
			context.waitTicks(16);
			context.takeScreenshot("sampiyonlar-buyucu-kafes");
			sunucu.runCommand("tp @p 0 -60 30 0 35");
			context.waitTicks(2);
			sunucu.runOnServer(s -> AbilityManager.useAbility(oyuncu(s), new YetenekKullanPayload(1, 0, 0)));
			sunucu.runCommand("tp @p 0 -56 22 0 35");
			context.waitTicks(14);
			context.takeScreenshot("sampiyonlar-buyucu-madde");
			context.waitTicks(30);

			// --- Seçim ekranı ---
			sunucu.runOnServer(s -> ModNetworking.ekranAc(oyuncu(s)));
			context.waitTicks(5);
			context.takeScreenshot("sampiyonlar-secim-ekrani");
		}
	}

	/** Oyuncunun önüne (dx, dz) uzaklıkta, yapay zekası kapalı bir zombi koyar. */
	private static Zombie zombi(ServerPlayer p, double dx, double dz) {
		Zombie z = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
		z.snapTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180, 0);
		z.setNoAi(true);
		z.setPersistenceRequired();
		p.level().addFreshEntity(z);
		return z;
	}
}

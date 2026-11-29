package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.TozTamponu;
import com.kuzencraft.sampiyonlar.client.efekt.TakimTozu;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Takım renkli toz (İ12): {@code Takimlar.tozGoreli} tick sonunda oyuncu başına tek {@code TozPayload} gider, istemci
 * {@code TakimRengi} ile boyar. Ekran: solda yeni yol (toplu paket), sağda eski yol (nokta başına vanilla paketi) aynı
 * halka/mermi; ikisi aynı görünmeli. Mavi bakışta mavi takım mavi, kırmızı bakışta aynı mavi takım kırmızı.
 * Ayrıca: tick başına tek paket, 32 bloktan uzak nokta gitmez, istemci noktaları alır.
 */
@Katman(Katman.HIZLI)
public class TakimTozuTest extends TestTabani {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("tp @p 0.5 -60 0.5 180 25");
			c.waitTicks(10);

			// Bir tick: 2 halka (40 nokta) + 1 mermi noktası + 40 blok uzakta 1 nokta → tek paket, 41 nokta
			int[] once = s.computeOnServer(sv -> new int[] {TozTamponu.yollananPaket, TozTamponu.yollananNokta});
			int alinan0 = c.computeOnClient(mc -> TakimTozu.alinanNokta);
			s.runOnServer(sv -> {
				ciz(sv, Takimlar.MAVI, -1.5, false);
				Takimlar.tozGoreli(sv.overworld(), Takimlar.MAVI, 0x5AA0FF, 0xFF5A5A, 1.2F, 0.5, -59, -40, 1, 0, 0, 0);
			});
			c.waitTicks(3);
			int[] sonra = s.computeOnServer(sv -> new int[] {TozTamponu.yollananPaket, TozTamponu.yollananNokta});
			kontrol("tick basina tek paket", sonra[0] - once[0], sonra[0] - once[0] == 1);
			kontrol("menzildeki noktalar gider, 40 blok uzaktaki gitmez (21)", sonra[1] - once[1], sonra[1] - once[1] == 21);
			int alinan = c.computeOnClient(mc -> TakimTozu.alinanNokta) - alinan0;
			kontrol("istemci noktalari aldi (21)", alinan, alinan == 21);

			// Görsel: mavi bakış (kendi takımı mavi), sonra kırmızı bakış (aynı mavi takım kırmızı görünür)
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			goster("mavi-bakis");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.KIRMIZI));
			goster("kirmizi-bakis");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		}
		bitir("Takım tozu");
	}

	/** 20 tick boyunca solda yeni yol, sağda eski vanilla yolu; sonra ekran görüntüsü. */
	private void goster(String ad) {
		for (int i = 0; i < 20; i++) {
			s.runOnServer(sv -> {
				ciz(sv, Takimlar.MAVI, -1.5, false);
				ciz(sv, Takimlar.MAVI, 2.5, true);
			});
			c.waitTick();
		}
		c.takeScreenshot(ekranOnEki + ad);
	}

	/** Geri çağırma halkası (20 nokta) ve kule mermisi noktası; {@code vanilla}: eski yol (nokta başına vanilla paketi). */
	private static void ciz(MinecraftServer sv, String takim, double x, boolean vanilla) {
		ServerLevel l = sv.overworld();
		for (int i = 0; i < 20; i++) {
			double a = i * Math.PI * 2 / 20;
			toz(l, takim, 0x5AA0FF, 0xFF5A5A, 1.2F, x + Math.cos(a) * 1.2, -59.9, -4 + Math.sin(a) * 1.2, 1, 0, vanilla);
		}
		toz(l, takim, 0x7FC0FF, 0xFF8A6A, 3.0F, x, -58.5, -4, 3, 0.08, vanilla);
	}

	private static void toz(ServerLevel l, String takim, int dost, int rakip, float boyut, double x, double y, double z, int adet,
			double d, boolean vanilla) {
		if (!vanilla) {
			Takimlar.tozGoreli(l, takim, dost, rakip, boyut, x, y, z, adet, d, d, d);
			return;
		}
		for (ServerPlayer p : l.players()) {
			l.sendParticles(p, new DustParticleOptions(Takimlar.dostGorur(p, takim) ? dost : rakip, boyut), false, false, x, y, z, adet, d, d, d, 0);
		}
	}
}

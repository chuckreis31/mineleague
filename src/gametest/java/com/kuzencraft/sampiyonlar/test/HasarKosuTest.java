package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Kanama;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;

/**
 * Hasar koşuyu bozmaz (LoL'de hasar hareketi etkilemez; yalnız yavaşlatma etkileri). Gerçek istemci girdisiyle ileri + koşma
 * tuşu basılı oyuncu art arda minyon vuruşu, yanma, kanama ve yetenek hasarı alırken 2 sn'de (40 tick) aldığı yol hasarsız koşuyla
 * aynı (±%5) olmalı ve koşma hiç bırakılmamalı. Eski hata: vanilla hurtServer'ın markHurt'ü her vuruşta oyuncuya sunucunun
 * bayat hızını gönderiyor, istemci koşu ivmesini kaybediyordu.
 */
@Katman(Katman.HIZLI)
public class HasarKosuTest extends TestTabani {
	private Minyon minyon;
	/** Kırmızı takımda sahte şampiyon oyuncu: oyuncu kaynaklı hasarların (yanma, kanama, yetenek, otomatik) kaynağı. */
	private ServerPlayer dusman;

	private static void yaz(String s) {
		System.out.println("[HASARKOSU] " + s);
	}

	/** Bir koşu: başlangıca ışınla, ileri + koşma basılı tut; her tick sunucuda {@code hasar(tick, oyuncu)}. */
	private record Sonuc(double yol, int kosmayan, float alinan) {}

	private Sonuc kos(ClientGameTestContext context, TestServerContext s, String ad, java.util.function.BiConsumer<Integer, ServerPlayer> hasar) {
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
		context.waitTicks(10);
		context.getInput().holdKey(o -> o.keyUp);
		context.getInput().holdKey(o -> o.keySprint);
		float[] alinan = new float[1];
		int kosmayan = 0;
		double bas = 0;
		for (int t = 0; t < 60; t++) {
			int tt = t;
			s.runOnServer(sv -> hasar.accept(tt, oyuncu(sv)));
			context.waitTick();
			float kayip = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				float k = p.getMaxHealth() - p.getHealth();
				p.setHealth(p.getMaxHealth()); // ölmesin; hız ölçümü can kaybından bağımsız
				return k;
			});
			alinan[0] += kayip;
			if (t == 19) bas = context.computeOnClient(mc -> mc.player.getZ()); // 1 sn hızlanma, sonra 2 sn ölçüm
			if (t >= 20 && !context.computeOnClient(mc -> mc.player.isSprinting())) kosmayan++;
		}
		double son = context.computeOnClient(mc -> mc.player.getZ());
		context.getInput().releaseKey(o -> o.keySprint);
		context.getInput().releaseKey(o -> o.keyUp);
		context.waitTicks(10);
		Sonuc r = new Sonuc(son - bas, kosmayan, alinan[0]);
		yaz(String.format(Locale.ROOT, "%s: 40 tickte yol %.2f blok, koşmayan tick %d, alınan can %.1f", ad, r.yol, r.kosmayan, r.alinan));
		return r;
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			TestServerContext s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("gamerule advance_time false");
			s.runCommand("time set noon");
			// Düz koşu yolu: önünde engel yok
			s.runCommand("fill -3 -60 -2 3 -55 90 air");
			s.runCommand("fill -3 -61 -2 3 -61 90 stone");
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				ModNetworking.sec(p, "kara_buyucu");
				Takimlar.katil(p, Takimlar.MAVI);
				// Kırmızı minyon (yolun dışında, yapay zekâsız): vuruşu Hasar.birimden (minyonun gerçek yolu)
				minyon = Sampiyonlar.MINYON.create(p.level(), EntitySpawnReason.EVENT);
				minyon.setNoAi(true);
				minyon.setNoGravity(true);
				minyon.snapTo(8.5, -55, 0.5, 0, 0);
				p.level().addFreshEntity(minyon);
				sv.getScoreboard().addPlayerToTeam(minyon.getScoreboardName(), Takimlar.takim(sv.getScoreboard(), Takimlar.KIRMIZI));
				dusman = net.fabricmc.fabric.api.entity.FakePlayer.get(p.level(),
						new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("hasar-kosu-dusman".getBytes()), "HasarKosuDusman"));
				dusman.snapTo(-8.5, -60, 0.5, 0, 0);
				ModNetworking.sec(dusman, "kara_buyucu");
				Takimlar.katil(dusman, Takimlar.KIRMIZI);
			});
			context.waitTicks(20);

			Sonuc temel = kos(context, s, "hasarsız", (t, p) -> {});
			kontrol("hasarsız koşu: koşma hep açık", temel.kosmayan, temel.kosmayan == 0);
			kontrol("hasarsız koşu: yol > 8 blok", String.format(Locale.ROOT, "%.2f", temel.yol), temel.yol > 8);

			// Minyon vuruşu: her 10 tickte (LoL'de ~1,25 sn; kalabalıkta art arda)
			olc(context, s, temel, "minyon vuruşu", (t, p) -> {
				if (t % 10 == 0) Hasar.birimden(minyon, p, 40, false);
			});
			// Yanma (Alev Lordu): saniyede bir tik; hep yenilenir; ayrıca 5 tickte bir yetenek hasarı gibi küçük vuruş
			olc(context, s, temel, "yanma", (t, p) -> {
				if (t == 0) KitleKontrol.yak(p, dusman, 80, 30);
				if (t % 5 == 0) com.kuzencraft.sampiyonlar.champion.AbilityManager.ekHasar(dusman, p, 5);
			});
			// Kanama (Kanlı Balta): 5 yığın, 10 tickte bir fiziksel tik
			olc(context, s, temel, "kanama", (t, p) -> {
				if (t == 0) Kanama.uygula(dusman, p, "hasar_kosu_test", 5, 5, 80, 10, 4, Hasar.Tur.FIZIKSEL, 0);
			});
			// Otomatik saldırı (şampiyon vuruşu): her 8 tickte
			olc(context, s, temel, "otomatik saldırı", (t, p) -> {
				if (t % 8 == 0) Hasar.ver(dusman, p, 40, Hasar.Tur.FIZIKSEL, true);
			});

			s.runOnServer(sv -> {
				minyon.discard();
				Takimlar.katil(dusman, null);
				Takimlar.katil(oyuncu(sv), null);
			});
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Hasar koşu testleri başarısız: " + hatalar);
	}

	private void olc(ClientGameTestContext context, TestServerContext s, Sonuc temel, String ad,
			java.util.function.BiConsumer<Integer, ServerPlayer> hasar) {
		Sonuc r = kos(context, s, ad, hasar);
		kontrol(ad + ": hasar alındı", String.format(Locale.ROOT, "%.1f", r.alinan), r.alinan > 0);
		kontrol(ad + ": koşma hep açık (koşmayan tick)", r.kosmayan, r.kosmayan == 0);
		double oran = r.yol / temel.yol;
		kontrol(ad + ": yol / hasarsız (±%5)", String.format(Locale.ROOT, "%.2f / %.2f = %.3f", r.yol, temel.yol, oran), Math.abs(oran - 1) <= 0.05);
	}
}

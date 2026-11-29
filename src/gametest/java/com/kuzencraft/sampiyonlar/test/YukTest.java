package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Ayarlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Sunucu yükü ölçümü (kiralık sunucu planı için): hazır Vadi haritasında 10 kişilik maç (1 gerçek oyuncu + 9 sahte
 * oyuncu) oynatır ve sunucunun tick süresini (MSPT; 50 ms'nin altı = 20 TPS) ölçer. Sahte oyuncular PlayerList'e eklenir ki
 * sis, minimap, HUD gibi oyuncu başına çalışan her şey 10 oyuncu için hesaplansın; koridorlarında en yakın rakip minyonun
 * yanına gidip yetenek atarlar. Varsayılan test listesinde yok: {@code gradlew runClientGameTest -Ptest=YukTest}.
 */
@Katman(Katman.ELLE)
public class YukTest extends TestTabani {
	private static final String[] KORIDOR = {"ust", "orta", "alt", "orta", "alt"};
	private final List<FakePlayer> botlar = new ArrayList<>();
	private final List<String> botKoridor = new ArrayList<>();

	/** Fabric'in FakePlayer'ı takımda görünmez (getTeam hep null); maç takımı skor tablosundan okusun. */
	private static final class Bot extends FakePlayer {
		Bot(ServerLevel level, GameProfile profil) {
			super(level, profil);
		}

		@Override
		public net.minecraft.world.scores.PlayerTeam getTeam() {
			return level().getScoreboard().getPlayersTeam(getScoreboardName());
		}
	}

	private static void yaz(String s) {
		System.out.println("[YUK] " + s);
	}

	@Override
	public void runTest(ClientGameTestContext c) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		try (TestSingleplayerContext dunya = c.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			TestServerContext sv = dunya.getServer();
			sv.runCommand("gamerule advance_time false");
			sv.runCommand("vadi kur onay");
			int bekle = 0;
			while (sv.computeOnServer(s -> VadiHaritasi.kuruluyor()) && bekle < 20 * 120) {
				c.waitTicks(10);
				bekle += 10;
			}
			yaz("harita kuruldu (" + bekle + " tick)");
			sv.runCommand("effect give @p minecraft:resistance infinite 255 true");
			sv.runCommand("execute in sampiyonlar:vadi run tp @p " + TestHaritasi.merkez(100) + " 0 90");
			c.waitTicks(100);
			dunya.getConnection().waitForChunksRender();
			olc(c, sv, "A: harita yuklu, mac yok, 1 oyuncu", 200);

			// --- 9 sahte oyuncu: mavi 4 (+ gerçek oyuncu), kırmızı 5 ---
			sv.runOnServer(s -> {
				ServerLevel vadi = VadiBoyutu.seviye(s);
				ServerPlayer gercek = s.getPlayerList().getPlayers().getFirst();
				Takimlar.katil(gercek, Takimlar.MAVI);
				for (int i = 0; i < 9; i++) {
					FakePlayer b = new Bot(vadi, new GameProfile(UUID.nameUUIDFromBytes(("bot" + i).getBytes()), "Bot" + i));
					b.snapTo(gercek.getX() + i, gercek.getY(), gercek.getZ(), 0, 0);
					s.getPlayerList().getPlayers().add(b);
					vadi.addNewPlayer(b);
					Takimlar.katil(b, i < 4 ? Takimlar.MAVI : Takimlar.KIRMIZI);
					botlar.add(b);
					botKoridor.add(KORIDOR[i < 4 ? i + 1 : i - 4]);
				}
				Ayarlar.get().macYasakSuresi = 0;
				yaz("mac baslat: " + Mac.baslat(s));
				List<Champion> hepsi = new ArrayList<>(ChampionRegistry.all());
				ModNetworking.sec(gercek, hepsi.getFirst().id());
				for (int i = 0; i < botlar.size(); i++) ModNetworking.sec(botlar.get(i), hepsi.get((i + 1) % hepsi.size()).id());
			});
			c.waitTicks(100);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			yaz("asama: " + Mac.asama() + ", katilimci: " + sv.computeOnServer(s -> Mac.katilimcilar(s).size()));
			sv.runOnServer(s -> {
				for (FakePlayer b : botlar) {
					PlayerState st = AbilityManager.durum(b);
					if (st != null && st.statlar != null) Arrays.fill(st.statlar.derece, 1);
				}
			});
			sv.runCommand("execute in sampiyonlar:vadi run tp @p " + TestHaritasi.merkez(100) + " 0 90");
			sv.runOnServer(s -> Mac.oyunSuresiAyarla(595)); // ilk dalga hemen çıksın
			c.waitTicks(20 * 20);
			for (int pencere = 1; pencere <= 9; pencere++) {
				for (int t = 0; t < 400; t += 5) {
					final int tick = t;
					sv.runOnServer(s -> botlariOynat(tick));
					c.waitTicks(5);
				}
				olc(c, sv, "B" + pencere + ": 10 oyunculu mac, " + (pencere * 20 + 20) + ". sn", 0);
			}

			// Karşılaştırma: sahte oyuncular listeden çıkınca (maç sürüyor) oyuncu başına maliyet
			sv.runOnServer(s -> s.getPlayerList().getPlayers().removeAll(botlar));
			c.waitTicks(100);
			olc(c, sv, "C: ayni mac, botlar oyuncu listesinden cikarildi", 200);
			sv.runOnServer(s -> {
				s.getPlayerList().getPlayers().addAll(botlar);
				Mac.iptal(s);
				s.getPlayerList().getPlayers().removeAll(botlar);
				for (FakePlayer b : botlar) b.discard();
			});
			c.waitTicks(20);
		}
	}

	/** Botlar: koridorlarındaki en yakın rakip minyona 4 blok yaklaşır, ona döner, sırayla yetenek atar. */
	private void botlariOynat(int tick) {
		List<Minyon> minyonlar = Minyonlar.canli();
		for (int i = 0; i < botlar.size(); i++) {
			FakePlayer b = botlar.get(i);
			String takim = Takimlar.takimi(b);
			Minyon hedef = null;
			double en = Double.MAX_VALUE;
			for (Minyon m : minyonlar) {
				if (m.takim().equals(takim) || !m.koridor.equals(botKoridor.get(i))) continue;
				double d = m.distanceToSqr(b);
				if (d < en) {
					en = d;
					hedef = m;
				}
			}
			if (hedef == null) continue;
			double dx = b.getX() - hedef.getX(), dz = b.getZ() - hedef.getZ();
			double uz = Math.max(0.01, Math.hypot(dx, dz));
			if (uz > 4) {
				double adim = Math.min(uz - 4, 1.8); // 5 tickte ~1.8 blok ≈ LoL hareket hızı
				b.setPos(b.getX() - dx / uz * adim, hedef.getY(), b.getZ() - dz / uz * adim);
			}
			float yaw = (float) Math.toDegrees(Math.atan2(dx, -dz));
			b.setYRot(yaw);
			b.setYHeadRot(yaw);
			b.setXRot(0);
			if (tick % 40 == (i * 5) % 40) AbilityManager.useAbility(b, new YetenekKullanPayload((tick / 40 + i) % 4, 0, 0));
		}
	}

	private static void olc(ClientGameTestContext c, TestServerContext sv, String ad, int bekleTick) {
		if (bekleTick > 0) c.waitTicks(bekleTick);
		String sonuc = sv.computeOnServer(s -> ozet(s));
		yaz(ad + " -> " + sonuc);
	}

	private static String ozet(MinecraftServer s) {
		long[] t = s.getTickTimesNanos().clone();
		Arrays.sort(t);
		double ort = Arrays.stream(t).average().orElse(0) / 1e6;
		double p95 = t[(int) (t.length * 0.95)] / 1e6;
		double max = t[t.length - 1] / 1e6;
		ServerLevel vadi = VadiBoyutu.seviye(s);
		int varlik = 0;
		if (vadi != null) for (var e : vadi.getAllEntities()) varlik++;
		return String.format(Locale.ROOT, "MSPT ort %.1f ms, p95 %.1f ms, en kotu %.1f ms | minyon %d, vadide varlik %d, oyuncu %d",
				ort, p95, max, Minyonlar.canli().size(), varlik, s.getPlayerList().getPlayers().size());
	}
}

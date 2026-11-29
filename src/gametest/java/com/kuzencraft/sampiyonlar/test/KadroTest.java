package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Bütün şampiyonlar yan yana (manken + şampiyon skini), gündüz, basamaklı sıralar: "kadro" ekran görüntüsü.
 * Sıra ChampionRegistry sırası; soldan sağa, önden arkaya. Liste konsola "[KADRO]" ile yazılır.
 */
@Katman(Katman.HIZLI)
public class KadroTest extends TestTabani {
	private static final int SIRA = 8;
	private static final double ARA = 1.4;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			TestServerContext s = dunya.getServer();
			s.runCommand("time set 6000");
			s.runCommand("gamerule advance_time false");
			s.runCommand("weather clear");
			List<String> idler = context.computeOnClient(mc -> {
				List<String> l = new ArrayList<>();
				for (Champion c : ChampionRegistry.all()) l.add(c.id());
				return l;
			});
			int satir = (idler.size() + SIRA - 1) / SIRA;
			// Arka sıralar birer blok yüksek basamakta
			for (int r = 1; r < satir; r++) {
				int z = 5 + r * 2;
				s.runCommand("fill -7 -60 " + z + " 7 " + (-61 + r) + " " + (z + 1) + " minecraft:smooth_stone");
			}
			StringBuilder liste = new StringBuilder();
			for (int i = 0; i < idler.size(); i++) {
				int r = i / SIRA, k = i % SIRA;
				int buSira = Math.min(SIRA, idler.size() - r * SIRA);
				double x = (k - (buSira - 1) / 2.0) * ARA;
				double y = -60 + r;
				double z = 5.5 + r * 2;
				String id = idler.get(i);
				s.runCommand(String.format(java.util.Locale.ROOT,
						"summon minecraft:mannequin %.2f %.1f %.1f {Rotation:[180f,0f],immovable:1b,Tags:[\"kadro\",\"kd%d\"],profile:{texture:\"entity/player/wide/steve\",model:\"wide\"}}",
						-x, y, z, i)); // oyuncu +z'ye bakıyor: ekranda soldan sağa için x ters
				int no = i;
				s.runOnServer(sv -> {
					for (var e : sv.overworld().getAllEntities()) {
						if (e.entityTags().contains("kd" + no)) e.setAttached(Sampiyonlar.SECILI_SAMPIYON, id);
					}
				});
				liste.append(r + 1).append('.').append(k + 1).append(' ').append(id).append("; ");
			}
			System.out.println("[KADRO] " + idler.size() + " şampiyon (sıra.konum): " + liste);
			s.runCommand("gamemode spectator @a"); // yukarıdan bak: arka sıralar öndekilerin üstünden görünsün
			s.runCommand("tp @p 0 -55.6 0.3 0 22");
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.waitTicks(30);
			context.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
			context.waitTicks(2);
			context.takeScreenshot("kadro");
			context.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		}
	}
}

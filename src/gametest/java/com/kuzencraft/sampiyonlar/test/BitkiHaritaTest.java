package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiBitkileri;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Vadi bitkilerinin hazır haritadaki yerleri: maç 10. dakikaya alınır, her bitkinin bloğu dikili mi, altı dolu mu, gövdesi
 * duvarın içinde değil mi bakılır; her biri için kuşbakışı ekran görüntüsü ({@code bitki-harita-N}). Harita paketi yoksa atlanır.
 */
@Katman(Katman.ELLE)
public class BitkiHaritaTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext c) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		List<String> hatalar = new ArrayList<>();
		try (TestSingleplayerContext dunya = c.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			TestServerContext s = dunya.getServer();
			s.runCommand("vadi kur onay");
			int bekle = 0;
			while (s.computeOnServer(sv -> VadiHaritasi.kuruluyor()) && bekle < 20 * 90) {
				c.waitTicks(10);
				bekle += 10;
			}
			s.runOnServer(sv -> VadiNoktalari.unut());
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runCommand("gamerule advance_time false");
			s.runCommand("time set noon");
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(sv.getPlayerList().getPlayers().getFirst(), "kasif"));
			int t = 0;
			while (Mac.asama() != Mac.Asama.OYUN && t < 20 * 40) {
				c.waitTicks(20);
				t += 20;
			}
			Mac.oyunSuresiAyarla(600 * 20);
			c.waitTicks(3);
			List<String> satirlar = s.computeOnServer(sv -> {
				ServerLevel l = VadiBoyutu.seviye(sv);
				List<String> r = new ArrayList<>();
				for (var b : VadiBitkileri.bitkiler()) {
					BlockPos p = b.yer;
					boolean dikili = !b.olgun() || !l.getBlockState(p).isAir();
					boolean zemin = l.getBlockState(p.below()).isSolid() || !l.getFluidState(p.below()).isEmpty()
							|| l.getBlockState(p.below()).is(net.minecraft.tags.BlockTags.IMPERMEABLE);
					boolean acik = l.getBlockState(p.above()).isAir() && l.getBlockState(p.above(2)).isAir();
					r.add(String.format(Locale.ROOT, "%s %s %d %d %d olgun=%b dikili=%b zemin=%b ustuAcik=%b", b.tur, b.ic ? "ic" : (b.nehir == null ? "dis" : b.nehir),
							p.getX(), p.getY(), p.getZ(), b.olgun(), dikili, zemin, acik));
				}
				return r;
			});
			// Kuşbakışı tarama + bitki listesi (araclar/bitki_harita.py işaretler): build/run/clientGameTest/bitki-tarama.{png,tsv}, bitki-yerleri.txt
			s.runOnServer(sv -> {
				double[] m = com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir().minimapSiniri(); // setin minimap sınırları (SR: -52,-71,228,209)
				HaritaTest.kusbakisi(VadiBoyutu.seviye(sv), (int) m[0], (int) m[1], (int) m[2], (int) m[3], 1, false, "bitki-tarama");
			});
			try {
				java.nio.file.Files.write(java.nio.file.Path.of("bitki-yerleri.txt"), satirlar);
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
			for (String r : satirlar) {
				System.out.println("[BITKI-HARITA] " + r);
				if (r.contains("dikili=false") || r.contains("zemin=false") || r.contains("ustuAcik=false")) hatalar.add(r);
			}
			if (satirlar.size() != 28) hatalar.add("bitki sayısı " + satirlar.size() + " (28 bekleniyordu: 8 patlangaç + 12 bal meyvesi + 8 keşif çiçeği)");
			savurmaOlc(c, s, hatalar);
			s.runCommand("gamemode spectator @p");
			for (int i = 0; i < satirlar.size(); i++) {
				String[] p = satirlar.get(i).split(" ");
				s.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %d %d %d 0 50", Integer.parseInt(p[2]), Integer.parseInt(p[3]) + 9, Integer.parseInt(p[4]) - 7));
				c.waitTicks(10);
				dunya.getConnection().waitForChunksRender();
				c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
				c.takeScreenshot("bitki-harita-" + i);
			}
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Bitki harita testi: " + hatalar);
	}

	/**
	 * Her patlangacın savurması bir duvarı aşmalı: oyuncu bitkinin 1.2 blok yanına konur, savrulur, yere inene dek izlenir.
	 * Geçtiği sütunların en yükseği başlangıçtan en az 2 blok yüksek, en az 8 blok öteye ve benzer yüksekliğe inmeli. Yön
	 * yükseklik dökümüyle benzetimden (VadiBitkileri.vadiYerleri; açı: x = cos, z = sin); yön ±7.5° ile üç deneme, biri yeter.
	 * Çukur yanındaki iki patlangaç çukura atmalı (çukur merkezine 7 bloktan yakın iniş).
	 */
	private static void savurmaOlc(ClientGameTestContext c, TestServerContext s, List<String> hatalar) {
		// Bitki bloğu → savurma yönü (derece)
		java.util.Map<BlockPos, Double> yon = new java.util.LinkedHashMap<>();
		yon.put(new BlockPos(86, 11, 15), 300.0);
		yon.put(new BlockPos(124, 11, -7), 270.0);
		yon.put(new BlockPos(15, 11, 49), 112.5);
		yon.put(new BlockPos(17, 11, 94), 67.5);   // Ejderha çukuruna
		yon.put(new BlockPos(86, 11, 122), 180.0);
		yon.put(new BlockPos(46, 11, 149), 202.5);
		yon.put(new BlockPos(160, 11, 88), 7.5);
		yon.put(new BlockPos(156, 11, 47), 240.0); // Baron çukuruna
		s.runCommand("gamemode adventure @p");
		int sira = 0;
		for (var en : yon.entrySet()) {
			BlockPos b = en.getKey();
			boolean var = s.computeOnServer(sv -> VadiBitkileri.bitkiler().stream().anyMatch(x -> x.tur == VadiBitkileri.Tur.PATLANGAC && x.yer.equals(b)));
			if (!var) {
				hatalar.add("patlangaç " + b.toShortString() + " listede yok");
				continue;
			}
			boolean cukur = b.equals(new BlockPos(17, 11, 94)) || b.equals(new BlockPos(156, 11, 47));
			String enIyi = null;
			for (double d : new double[] {en.getValue(), en.getValue() - 7.5, en.getValue() + 7.5}) {
				double dx = Math.cos(Math.toRadians(d)), dz = Math.sin(Math.toRadians(d));
				double sx = b.getX() + 0.5 + dx * 1.2, sz = b.getZ() + 0.5 + dz * 1.2;
				s.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.2f %d %.2f %.1f 10", sx, b.getY(), sz, d + 90));
				c.waitTicks(4);
				double y0 = s.computeOnServer(sv -> sv.getPlayerList().getPlayers().getFirst().getY());
				s.runOnServer(sv -> VadiBitkileri.patlangac(sv.getPlayerList().getPlayers().getFirst(), net.minecraft.world.phys.Vec3.atBottomCenterOf(b),
						VadiBitkileri.veri().getAsJsonObject("patlangac"), false));
				int enYuksek = Integer.MIN_VALUE;
				double[] son = null;
				for (int t = 0; t < 60; t++) {
					c.waitTicks(1);
					final int tt = t;
					double[] r = s.computeOnServer(sv -> {
						var p = sv.getPlayerList().getPlayers().getFirst();
						ServerLevel l = VadiBoyutu.seviye(sv);
						int ust = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ());
						return new double[] {p.getX(), p.getY(), p.getZ(), ust, p.onGround() && tt > 3 ? 1 : 0};
					});
					enYuksek = Math.max(enYuksek, (int) r[3]);
					son = r;
					if (r[4] > 0) break;
				}
				double mesafe = Math.hypot(son[0] - sx, son[2] - sz), duvar = enYuksek - y0;
				boolean cukuraIndi = !cukur || cukurYakin(s, b, son);
				boolean iyi = son[4] > 0 && duvar >= 2 && mesafe >= 8 && Math.abs(son[1] - y0) <= 3 && cukuraIndi;
				String sat = String.format(Locale.ROOT, "patlangac %s yon %.1f: duvar +%.0f, %.1f blok, inis %.1f %.1f %.1f (y0 %.1f)%s -> %s",
						b.toShortString(), d, duvar, mesafe, son[0], son[1], son[2], y0, cukur ? (cukuraIndi ? " cukura" : " cukur DISI") : "", iyi ? "ASTI" : "ASAMADI");
				System.out.println("[BITKI-SAVURMA] " + sat);
				if (iyi) {
					enIyi = sat;
					if (sira < 2) c.takeScreenshot("bitki-savurma-" + sira++);
					break;
				}
			}
			if (enIyi == null) hatalar.add("patlangaç " + b.toShortString() + " savurması duvarı aşmadı");
		}
	}

	private static boolean cukurYakin(TestServerContext s, BlockPos b, double[] son) {
		return s.computeOnServer(sv -> {
			VadiNoktalari n = VadiNoktalari.get(sv);
			VadiNoktalari.Us u = b.getZ() > 60 ? n.ejderCukuru() : n.baronCukuru();
			return u != null && Math.hypot(u.x - son[0], u.z - son[2]) < 7;
		});
	}
}

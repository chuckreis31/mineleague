package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiUretici;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Modun kendi haritası: düz test dünyasına {@code /vadi kur ozgun onay} ile Sihirdar Vadisi kurar, kuşbakışı tarar
 * (build/run/clientGameTest/vadi-tarama.png, minimap için vadi-minimap.png), ekran görüntüleri alır ve gerçek bir maçta
 * minyonların 6 koridorda (2 takım × 3) ilerlediğini, kampların/çukurların/yengeçlerin doğduğunu ölçer.
 * Sadece {@code gradlew runClientGameTest -PvadiUret} ile çalışır (diğer testler o zaman atlanır).
 */
@Katman(Katman.ELLE)
public class VadiUreticiTest extends TestTabani {
	private static void yaz(String s) {
		System.out.println("[SAMPIYON-VADI] " + s);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.vadiUret") == null) throw TestAtlandi.mod("yalnız -PvadiUret ile");
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			var sv = dunya.getServer();
			int zemin = sv.computeOnServer(s -> VadiUretici.varsayilanZemin(vadi(s)));
			yaz("varsayilan zemin y=" + zemin + " (boyut " + sv.computeOnServer(s -> vadi(s) == null ? "YOK" : vadi(s).dimension().identifier().toString()) + ")");
			// Ana dünya: kurulumdan önceki yükseklikler (kurulum ana dünyaya dokunmamalı) ve oyuncunun yeri/eşyası/oyun modu
			String anaOnce = sv.computeOnServer(VadiUreticiTest::anaDunyaOzeti);
			String oyuncuOnce = sv.computeOnServer(s -> {
				var p = s.getPlayerList().getPlayers().getFirst();
				p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
				return oyuncuOzeti(p);
			});
			yaz("oyuncu once: " + oyuncuOnce);
			long t0 = System.currentTimeMillis();
			sv.runCommand("vadi kur ozgun onay");
			int bekle = 0;
			while (sv.computeOnServer(s -> VadiUretici.calisiyor()) && bekle < 20 * 600) {
				context.waitTicks(20);
				bekle += 20;
			}
			yaz("kurulum " + (System.currentTimeMillis() - t0) / 1000 + " sn, bitti=" + !sv.computeOnServer(s -> VadiUretici.calisiyor()));
			VadiNoktalari n = sv.computeOnServer(s -> {
				VadiNoktalari.unut();
				return VadiNoktalari.get(s);
			});
			String anaSonra = sv.computeOnServer(VadiUreticiTest::anaDunyaOzeti);
			yaz("ana dunya degismedi=" + anaOnce.equals(anaSonra) + " (" + anaSonra + ")");
			yaz("noktalar: boyut=" + n.boyut + " seviye=" + sv.computeOnServer(s -> VadiNoktalari.seviye(s).dimension().identifier().toString())
					+ " uretici=" + n.uretici + " vadiMi=" + n.vadiMi() + " mavi=" + n.mavi.x + "," + n.mavi.y + "," + n.mavi.z
					+ " yapi=" + n.yapilar().size() + " kamp=" + n.kamplar().size() + " ejder=" + n.ejderCukuru().x + "," + n.ejderCukuru().z);

			// Kuşbakışı: ızgaralı tam tarama ve minimap sınırlarında (MinimapHud: -75,-93,250,232) ızgarasız tarama
			sv.runOnServer(s -> {
				HaritaTest.kusbakisi(vadi(s), VadiUretici.X0, VadiUretici.Z0, VadiUretici.X1 + 1, VadiUretici.Z1 + 1, 1, true, "vadi-tarama");
				HaritaTest.kusbakisi(vadi(s), -75, -93, 250, 232, 1, false, "vadi-minimap");
			});
			// Simetri: her blok sütunu, aynasıyla aynı türde mi? (yükseklik karşılaştırması)
			String simetri = sv.computeOnServer(s -> {
				var level = vadi(s);
				int fark = 0, toplam = 0;
				for (int x = VadiUretici.X0; x <= VadiUretici.X1; x += 3) {
					for (int z = VadiUretici.Z0; z <= VadiUretici.Z1; z += 3) {
						int a = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
						int b = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 174 - x, 136 - z);
						toplam++;
						if (a != b) fark++;
					}
				}
				return fark + "/" + toplam;
			});
			yaz("simetri farki (yukseklik) " + simetri);

			// Oyuncu vadiye: /vadi git (oyuncunun kendi komutu; ana dünyadaki yeri kaydedilir)
			yaz("vadi git: " + sv.computeOnServer(s -> {
				var p = s.getPlayerList().getPlayers().getFirst();
				s.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "vadi git");
				String yol = "komut";
				if (p.level() != vadi(s)) { // komut izni yoksa aynı yolu elle
					com.kuzencraft.sampiyonlar.mac.VadiBoyutu.girisKaydet(p, vadi(s));
					p.teleportTo(vadi(s), -36.5, zemin + 1, -54.5, java.util.Set.of(), 0, 0, true);
					yol = "elle";
				}
				return yol + ", simdi " + oyuncuOzeti(p) + ", donus kaydi=" + p.getAttached(com.kuzencraft.sampiyonlar.mac.VadiBoyutu.DONUS);
			}));
			context.waitTicks(20);
			dunya.getConnection().waitForChunksRender();

			// Bakış noktaları: x, zeminden yükseklik, z, yaw, pitch
			String[] bakislar = {"87.5 140 68.5 0 90", "-36.5 30 -54.5 -45 35", "87.5 22 30 0 40", "87.5 14 68.5 135 30",
					String.format(Locale.ROOT, "%.1f 22 %.1f 0 60", VadiUretici.EJDER[0], VadiUretici.EJDER[1] - 14),
					String.format(Locale.ROOT, "%.1f 22 %.1f 180 60", VadiUretici.BARON[0], VadiUretici.BARON[1] + 14),
					"60 3 0 -60 15", "-26 3 60 180 10", "-26 3 0 0 10", "-30 6 -46 -135 25", "65 4 63 -135 20"};
			int i = 0;
			for (String bakis : bakislar) {
				String[] p = bakis.split(" ");
				double y = zemin + Double.parseDouble(p[1]);
				sv.runCommand("gamemode spectator @p");
				sv.runCommand("execute in sampiyonlar:vadi run tp @p " + p[0] + " " + y + " " + p[2] + " " + p[3] + " " + p[4]);
				context.waitTicks(10);
				dunya.getConnection().waitForChunksRender();
				context.waitTicks(10);
				context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
				context.takeScreenshot("vadi-bakis-" + (i++));
			}

			// Gerçek maç: 6 koridorda minyonlar
			sv.runOnServer(s -> {
				var p = s.getPlayerList().getPlayers().getFirst();
				com.kuzencraft.sampiyonlar.champion.Takimlar.katil(p, "mavi");
				yaz("mac baslat: " + Mac.baslat(s));
				com.kuzencraft.sampiyonlar.network.ModNetworking.sec(p, "kasif");
			});
			context.waitTicks(80);
			context.runOnClient(mc -> mc.gui.setScreen(null));
			sv.runOnServer(s -> Mac.oyunSuresiAyarla(595));
			for (int adim = 1; adim <= 5; adim++) {
				context.waitTicks(20 * 8);
				String rapor = sv.computeOnServer(s -> {
					StringBuilder sb = new StringBuilder();
					for (String takim : new String[] {"mavi", "kirmizi"}) {
						for (String k : VadiNoktalari.KORIDOR_ADLARI) {
							int adet = 0, enIleri = 0, uzunluk = 0, savas = 0;
							double x = 0, z = 0;
							for (var m : Minyonlar.canli()) {
								if (!m.koridor.equals(k) || !m.takim().equals(takim)) continue;
								adet++;
								uzunluk = m.yolUzunlugu();
								if (m.hedef() != null) savas++;
								if (m.yolIndeks() >= enIleri) {
									enIleri = m.yolIndeks();
									x = m.getX();
									z = m.getZ();
								}
							}
							sb.append(String.format(Locale.ROOT, "%s/%s: %d minyon (%d savasta), nokta %d/%d (%.0f, %.0f); ",
									takim, k, adet, savas, enIleri, uzunluk, x, z));
						}
					}
					return sb.toString();
				});
				yaz("minyonlar +" + adim * 8 + " sn: " + rapor);
				if (adim == 1) {
					// Çalı: haritada uzun ot var mı; rakip minyonun 4 blok yanındaki oyuncu çalıya girince rakipten gizlenir mi?
					String cali = sv.computeOnServer(s -> {
						var level = vadi(s);
						var p = s.getPlayerList().getPlayers().getFirst();
						p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
						var hb = net.minecraft.core.BlockPos.containing(77.6, zemin + 1, 51.4);
						String blok = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(hb).getBlock()).getPath();
						com.kuzencraft.sampiyonlar.mac.Minyon kirmizi = null;
						for (var m : Minyonlar.canli()) if (m.takim().equals("kirmizi") && m.koridor.equals("orta")) kirmizi = m;
						if (kirmizi == null) return "harita " + blok + "; kirmizi orta minyon yok";
						double w = Math.sqrt(2) / 2;
						var yer = kirmizi.position().add(4 * w, 0, 4 * w);
						p.teleportTo(level, yer.x, yer.y, yer.z, java.util.Set.of(), 0, 0, true);
						boolean acikta = com.kuzencraft.sampiyonlar.mac.Sis.goruyor(s, "kirmizi", p);
						var ayak = p.blockPosition();
						var eski = level.getBlockState(ayak);
						level.setBlock(ayak, net.minecraft.world.level.block.Blocks.TALL_GRASS.defaultBlockState(), 2 | 16);
						boolean calida = com.kuzencraft.sampiyonlar.mac.Sis.goruyor(s, "kirmizi", p);
						boolean caliMi = com.kuzencraft.sampiyonlar.mac.Sis.caliMi(p);
						com.kuzencraft.sampiyonlar.mac.Sis.saldirdi(p);
						boolean saldirinca = com.kuzencraft.sampiyonlar.mac.Sis.goruyor(s, "kirmizi", p);
						return "harita (77,51) " + blok + "; acikta gorunur=" + acikta + ", calida(" + caliMi + ") gorunur=" + calida
								+ ", calidan saldirinca gorunur=" + saldirinca;
					});
					yaz("cali: " + cali);
					context.waitTicks(45);
					yaz("cali: saldiridan 2.25 sn sonra gorunur=" + sv.computeOnServer(s -> {
						var p = s.getPlayerList().getPlayers().getFirst();
						com.kuzencraft.sampiyonlar.mac.Minyon km = null;
						for (var m : Minyonlar.canli()) if (m.takim().equals("kirmizi") && m.koridor.equals("orta")) km = m;
						if (km != null) {
							var yer2 = km.position().add(4 * Math.sqrt(0.5), 0, 4 * Math.sqrt(0.5));
							p.teleportTo(vadi(s), yer2.x, yer2.y, yer2.z, java.util.Set.of(), 0, 0, true);
						}
						var ayak = p.blockPosition();
						var eski = vadi(s).getBlockState(ayak);
						vadi(s).setBlock(ayak, net.minecraft.world.level.block.Blocks.TALL_GRASS.defaultBlockState(), 2 | 16);
						boolean calida = com.kuzencraft.sampiyonlar.mac.Sis.caliMi(p);
						boolean g = com.kuzencraft.sampiyonlar.mac.Sis.goruyor(s, "kirmizi", p);
						vadi(s).setBlock(ayak, eski, 2 | 16);
						boolean acikta = com.kuzencraft.sampiyonlar.mac.Sis.goruyor(s, "kirmizi", p);
						return g + " (calida=" + calida + "; ayni yerde acikta gorunur=" + acikta + ")";
					}));
				}
				if (adim == 2) {
					sv.runOnServer(s -> com.kuzencraft.sampiyonlar.champion.Takimlar.katil(s.getPlayerList().getPlayers().getFirst(), null));
					sv.runCommand("gamemode spectator @p");
					sv.runCommand("execute in sampiyonlar:vadi run tp @p 87.5 " + (zemin + 90) + " 68.5 0 90");
					context.waitTicks(10);
					dunya.getConnection().waitForChunksRender();
					context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
					context.takeScreenshot("vadi-minyonlar-kusbakisi");
				}
			}
			sv.runCommand("execute in sampiyonlar:vadi run tp @p 40 " + (zemin + 14) + " -60 -30 35");
			context.waitTicks(10);
			dunya.getConnection().waitForChunksRender();
			context.takeScreenshot("vadi-minyon-alt");

			// Orman, epikler, yengeçler
			sv.runOnServer(s -> Mac.oyunSuresiAyarla(68 * 20));
			context.waitTicks(10);
			yaz("orman: " + sv.computeOnServer(s -> {
				StringBuilder sb = new StringBuilder();
				int toplam = 0;
				for (var k : com.kuzencraft.sampiyonlar.mac.Orman.kamplar()) {
					toplam += k.uyeler().size();
					var ilk = k.uyeler().isEmpty() ? null : k.uyeler().getFirst();
					sb.append(k.tur).append(String.format(Locale.ROOT, "(%.0f,%.0f)", k.merkez.x, k.merkez.z)).append('=').append(k.uyeler().size())
							.append(ilk == null ? "" : String.format(Locale.ROOT, " y%.0f", ilk.getY())).append("; ");
				}
				return toplam + " canavar: " + sb;
			}));
			sv.runOnServer(s -> Mac.oyunSuresiAyarla(1200 * 20));
			context.waitTicks(10);
			yaz("epik: " + sv.computeOnServer(s -> {
				var e = com.kuzencraft.sampiyonlar.mac.Epikler.ejder();
				var b = com.kuzencraft.sampiyonlar.mac.Epikler.baron();
				return (e == null ? "ejderha yok" : String.format(Locale.ROOT, "ejderha (%.1f, %.1f, %.1f)", e.getX(), e.getY(), e.getZ()))
						+ "; " + (b == null ? "baron yok" : String.format(Locale.ROOT, "baron (%.1f, %.1f, %.1f)", b.getX(), b.getY(), b.getZ()));
			}));
			java.util.function.Supplier<String> yengec = () -> sv.computeOnServer(s -> {
				StringBuilder sb = new StringBuilder();
				for (var nh : com.kuzencraft.sampiyonlar.mac.Yengecler.nehirler()) {
					var y = nh.yengec();
					sb.append(nh.ad).append(": yol ").append(nh.yol.size()).append(" nokta, ")
							.append(y == null ? "yengec yok" : String.format(Locale.ROOT, "yengec (%.1f, %.1f, %.1f)", y.getX(), y.getY(), y.getZ())).append("; ");
				}
				return sb.toString();
			});
			yaz("yengec " + yengec.get());
			context.waitTicks(100);
			yaz("yengec +5 sn " + yengec.get());
			sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.1f %d %.1f 0 70", VadiUretici.EJDER[0], zemin + 16, VadiUretici.EJDER[1] - 8));
			context.waitTicks(10);
			dunya.getConnection().waitForChunksRender();
			context.takeScreenshot("vadi-ejder-cukuru");
			sv.runOnServer(s -> {
				Mac.iptal(s);
				com.kuzencraft.sampiyonlar.champion.Takimlar.katil(s.getPlayerList().getPlayers().getFirst(), null);
			});
			context.waitTicks(5);
			// Maç bitti: oyuncu ana dünyadaki eski yerine, eski oyun moduyla, elmaslarıyla dönmüş olmalı
			String oyuncuSonra = sv.computeOnServer(s -> oyuncuOzeti(s.getPlayerList().getPlayers().getFirst()));
			yaz("oyuncu sonra: " + oyuncuSonra + " -> eski yerine dondu=" + oyuncuOnce.equals(oyuncuSonra));
			context.waitTicks(20);
			dunya.getConnection().waitForChunksRender();
			context.takeScreenshot("vadi-donus");
		}
	}

	private static net.minecraft.server.level.ServerLevel vadi(net.minecraft.server.MinecraftServer s) {
		return com.kuzencraft.sampiyonlar.mac.VadiBoyutu.seviye(s);
	}

	/** Ana dünyada harita alanındaki bir sütun ızgarasının yükseklik toplamı (kurulum ana dünyayı değiştirmemeli). */
	private static String anaDunyaOzeti(net.minecraft.server.MinecraftServer s) {
		var level = s.overworld();
		long dolu = 0;
		int sayi = 0;
		var p = new net.minecraft.core.BlockPos.MutableBlockPos();
		for (int x = VadiUretici.X0; x <= VadiUretici.X1; x += 16) {
			for (int z = VadiUretici.Z0; z <= VadiUretici.Z1; z += 16) {
				level.getChunk(x >> 4, z >> 4); // tam yüklü olsun (yükseklik haritası yüklenmemiş parçada yanıltıcı)
				for (int y = level.getMinY(); y < 120; y++) if (!level.getBlockState(p.set(x, y, z)).isAir()) dolu++;
				sayi++;
			}
		}
		return sayi + " sutun, dolu blok " + dolu;
	}

	private static String oyuncuOzeti(net.minecraft.server.level.ServerPlayer p) {
		return String.format(Locale.ROOT, "%s (%.1f, %.1f, %.1f) %s elmas=%d", p.level().dimension().identifier(), p.getX(), p.getY(), p.getZ(),
				p.gameMode(), p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND));
	}
}

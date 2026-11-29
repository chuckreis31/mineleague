package com.kuzencraft.sampiyonlar.test;

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import java.io.IOException;
import java.lang.reflect.Field;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * Hazır bir dünya kaydını (ör. Sihirdar Vadisi haritası) açıp ekran görüntüleri alır.
 * Sadece şu şekilde çalıştırılınca devreye girer:
 *   gradlew runClientGameTest -Pharita=haritalar/sr
 * Ayrıca -PharitaNoktalari="x,y,z,yaw,pitch;..." ile bakılacak noktalar verilebilir.
 */
@Katman(Katman.ELLE)
public class HaritaTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		String yol = System.getProperty("sampiyonlar.harita");
		if (yol == null || System.getProperty("sampiyonlar.vadiUret") != null) throw TestAtlandi.mod("yalnız -Pharita=<dünya klasörü> ile");
		Path kaynak = Path.of(yol);

		// 1) Boş bir test dünyası kur, kapat, içini haritayla değiştir
		TestWorldSave kayit;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			kayit = dunya.getWorldSave();
		}
		Path hedef = kayit.getSaveDirectory();
		temizle(hedef);
		kopyala(kaynak, hedef);
		System.out.println("[SAMPIYON-HARITA] Harita kopyalandi: " + hedef);

		// 2) Minecraft eski dosyaları yeni biçime çevirince "Yükseltme bitti, şimdi girilsin mi?" diye sorar.
		//    Test çerçevesi bu ekranı tıklayamaz; oyunun kendi döngüsünde "Evet" diyoruz.
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.gui.screen() instanceof ConfirmScreen ekran
					&& ekran.getTitle().getContents() instanceof TranslatableContents t
					&& t.getKey().equals("upgradeWorld.done")) {
				try {
					Field f = ConfirmScreen.class.getDeclaredField("callback");
					f.setAccessible(true);
					System.out.println("[SAMPIYON-HARITA] Yukseltme onaylandi");
					((BooleanConsumer) f.get(ekran)).accept(true);
				} catch (ReflectiveOperationException e) {
					throw new RuntimeException(e);
				}
			}
		});

		// 3) Haritayı aç
		try (TestSingleplayerContext dunya = kayit.open()) {
			dunya.getConnection().waitForChunksRender();
			context.waitTicks(40);
			context.takeScreenshot("harita-dogma-noktasi");

			// İsteğe bağlı: kuşbakışı tarama (-PharitaTara="x0,z0,x1,z1,adim") → build/run/clientGameTest/harita-tarama.png
			String tara = System.getProperty("sampiyonlar.haritaTara");
			if (tara != null) {
				int[] t = java.util.Arrays.stream(tara.split(",")).mapToInt(Integer::parseInt).toArray();
				dunya.getServer().runOnServer(sv -> kusbakisi(sv.overworld(), t[0], t[1], t[2], t[3], t[4], t.length < 6 || t[5] != 0));
			}

			// İsteğe bağlı: blok sütunu dökümü (-PharitaSutun="x,z;x,z") — çukur zemini, su derinliği
			String sutun = System.getProperty("sampiyonlar.haritaSutun");
			if (sutun != null) {
				dunya.getServer().runOnServer(sv -> {
					for (String xz : sutun.split(";")) {
						String[] p = xz.split(",");
						int x = Integer.parseInt(p[0]), z = Integer.parseInt(p[1]);
						StringBuilder sb = new StringBuilder();
						for (int y = 2; y <= 22; y++) {
							var st = sv.overworld().getBlockState(new net.minecraft.core.BlockPos(x, y, z));
							sb.append(y).append('=').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath()).append(' ');
						}
						System.out.println("[SAMPIYON-HARITA] sutun " + xz + ": " + sb);
					}
				});
			}
			String noktalar = System.getProperty("sampiyonlar.haritaNoktalari",
					"-37,120,-55,0,90;-37,40,-55,0,30;-37,40,-55,180,30;-37,40,-55,90,30;-37,40,-55,270,30");
			int n = 0;
			for (String nokta : noktalar.split(";")) {
				String[] p = nokta.split(",");
				dunya.getServer().runCommand("gamemode spectator @p");
				dunya.getServer().runCommand("tp @p " + p[0] + " " + p[1] + " " + p[2] + " " + p[3] + " " + p[4]);
				context.waitTicks(10);
				dunya.getConnection().waitForChunksRender();
				// -PharitaBekle=<tick>: uzak görüş modlarının (Distant Horizons) ve geç yüklenen parçaların çizilmesi için ek bekleme
				context.waitTicks(20 + Integer.getInteger("sampiyonlar.haritaBekle", 0));
				context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
				context.takeScreenshot("harita-nokta-" + (n++) + "_" + nokta.replace(',', '_'));
			}
			// Hazır üs noktalarını (/vadi nokta harita) doğrula: güvenli yükseklik + üçüncü şahıs görüntü
			var usler = com.kuzencraft.sampiyonlar.mac.VadiNoktalari.vadiHaritasi();
			for (String takim : new String[] {"mavi", "kirmizi"}) {
				var us = us(usler, takim);
				double y = dunya.getServer().computeOnServer(sv ->
						com.kuzencraft.sampiyonlar.mac.VadiNoktalari.guvenliY(sv.overworld(), us.x, us.y, us.z));
				System.out.println("[SAMPIYON-HARITA] us " + takim + ": " + us.x + ", " + y + " (verilen " + us.y + "), " + us.z);
				dunya.getServer().runCommand("gamemode creative @p");
				dunya.getServer().runCommand("tp @p " + us.x + " " + y + " " + us.z + " " + us.yaw + " 25");
				context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
				context.waitTicks(10);
				dunya.getConnection().waitForChunksRender();
				context.waitTicks(20);
				context.takeScreenshot("harita-us-" + takim);
			}
			context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));

			// Haritada gerçek bir maç: nexuslar doğru yerde mi?
			dunya.getServer().runOnServer(sv -> {
				var p = sv.getPlayerList().getPlayers().getFirst();
				com.kuzencraft.sampiyonlar.mac.VadiNoktalari.kaydet(sv, usler);
				com.kuzencraft.sampiyonlar.champion.Takimlar.katil(p, "mavi");
				System.out.println("[SAMPIYON-HARITA] mac baslat: " + com.kuzencraft.sampiyonlar.mac.Mac.baslat(sv));
				com.kuzencraft.sampiyonlar.network.ModNetworking.sec(p, "kasif"); // baslat seçimleri sıfırlar
			});
			context.waitTicks(80);
			context.runOnClient(mc -> mc.gui.setScreen(null));
			// Minyonlar gerçek haritada (merdiven, duvar, yokuş) koridorları yürüyebiliyor mu? İlk dalga 0:30'da doğar.
			dunya.getServer().runOnServer(sv -> com.kuzencraft.sampiyonlar.mac.Mac.oyunSuresiAyarla(595));
			context.waitTicks(20 * 20);
			String rapor = dunya.getServer().computeOnServer(sv -> {
				StringBuilder sb = new StringBuilder();
				for (String takim : new String[] {"mavi", "kirmizi"}) {
					for (String k : com.kuzencraft.sampiyonlar.mac.VadiNoktalari.KORIDOR_ADLARI) {
						int adet = 0, enIleri = 0, uzunluk = 0;
						double x = 0, z = 0;
						for (var m : com.kuzencraft.sampiyonlar.mac.Minyonlar.canli()) {
							if (!m.koridor.equals(k) || !m.takim().equals(takim)) continue;
							adet++;
							uzunluk = m.yolUzunlugu();
							if (m.yolIndeks() >= enIleri) {
								enIleri = m.yolIndeks();
								x = m.getX();
								z = m.getZ();
							}
						}
						sb.append(takim).append('/').append(k).append(": ").append(adet).append(" minyon, en ileri nokta ")
								.append(enIleri).append('/').append(uzunluk).append(String.format(" (%.0f, %.0f)", x, z)).append("; ");
					}
				}
				return sb.toString();
			});
			System.out.println("[SAMPIYON-HARITA] minyonlar 20 sn sonra: " + rapor);
			System.out.println("[SAMPIYON-HARITA] zorla yuklu parca: " + com.kuzencraft.sampiyonlar.mac.Minyonlar.yukluParca());
			String yapilar = dunya.getServer().computeOnServer(sv -> {
				StringBuilder sb = new StringBuilder();
				for (var y : com.kuzencraft.sampiyonlar.mac.Yapilar.hepsi()) {
					sb.append(y.takim()).append('/').append(y.koridor).append('/').append(y.tur().id)
							.append(String.format(" (%.1f, %.0f, %.1f)", y.getX(), y.getY(), y.getZ()))
							.append(y.korunuyor() ? " korunuyor" : " acik").append("; ");
				}
				return com.kuzencraft.sampiyonlar.mac.Yapilar.hepsi().size() + " yapi: " + sb;
			});
			System.out.println("[SAMPIYON-HARITA] " + yapilar);
			// Menzil çemberi: oyuncu hâlâ mavide; kırmızı alt dış kulenin (204.5, 15.5) menzil kenarında dur
			for (String yer : new String[] {"204 15 0 0 35", "204 15 6 0 45"}) {
				dunya.getServer().runCommand("tp @p " + yer);
				context.waitTicks(15);
				dunya.getConnection().waitForChunksRender();
				context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
				context.takeScreenshot("harita-kule-menzil-cemberi_" + yer.replace(' ', '_'));
			}
			// Yan koridor dalgaları nerede çarpışıyor? (savaşan minyonların ortalama konumu)
			dunya.getServer().runCommand("tp @p -37 15 -55");
			for (int t = 0; t < 4; t++) {
				context.waitTicks(80);
				String savas = dunya.getServer().computeOnServer(sv -> {
					StringBuilder sb = new StringBuilder();
					for (String k : com.kuzencraft.sampiyonlar.mac.VadiNoktalari.KORIDOR_ADLARI) {
						double x = 0, z = 0;
						int adet = 0;
						for (var m : com.kuzencraft.sampiyonlar.mac.Minyonlar.canli()) {
							if (m.koridor.equals(k) && m.hedef() instanceof com.kuzencraft.sampiyonlar.mac.Minyon) {
								x += m.getX();
								z += m.getZ();
								adet++;
							}
						}
						sb.append(k).append(adet == 0 ? ": -" : String.format(": %d minyon (%.0f, %.0f)", adet, x / adet, z / adet)).append("; ");
					}
					return sb.toString();
				});
				System.out.println("[SAMPIYON-HARITA] savas noktalari +" + (t + 1) * 4 + " sn: " + savas);
			}
			// Orman kampları: 1:07'de hepsi doğmuş olmalı; yerleri ve canavar sayıları
			dunya.getServer().runOnServer(sv -> com.kuzencraft.sampiyonlar.mac.Mac.oyunSuresiAyarla(68 * 20));
			context.waitTicks(10);
			String orman = dunya.getServer().computeOnServer(sv -> {
				StringBuilder sb = new StringBuilder();
				int toplam = 0;
				for (var k : com.kuzencraft.sampiyonlar.mac.Orman.kamplar()) {
					toplam += k.uyeler().size();
					var ilk = k.uyeler().isEmpty() ? null : k.uyeler().getFirst();
					sb.append(k.tur).append(String.format("(%.0f,%.0f)", k.merkez.x, k.merkez.z)).append('=').append(k.uyeler().size())
							.append(ilk == null ? "" : String.format(" y%.0f", ilk.getY())).append("; ");
				}
				return toplam + " canavar: " + sb;
			});
			System.out.println("[SAMPIYON-HARITA] orman " + orman);
			// Kampların çukura oturduğunu görmek için üstten görüntü (kullanıcı, 13 Kasım 2026: kamplar çukurun kenarındaydı)
			java.util.List<double[]> kampYerleri = dunya.getServer().computeOnServer(sv -> {
				java.util.List<double[]> l = new java.util.ArrayList<>();
				for (var k : com.kuzencraft.sampiyonlar.mac.Orman.kamplar()) l.add(new double[] {k.merkez.x, k.merkez.y, k.merkez.z});
				return l;
			});
			for (int i = 0; i < kampYerleri.size(); i++) {
				double[] k = kampYerleri.get(i);
				dunya.getServer().runCommand(String.format(java.util.Locale.ROOT, "tp @p %.1f %.1f %.1f facing %.1f %.1f %.1f",
						k[0] - 3, k[1] + 20, k[2] - 3, k[0], k[1], k[2]));
				context.waitTicks(8);
				dunya.getConnection().waitForChunksRender();
				context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
				context.takeScreenshot("harita-kamp-" + i);
			}
			// Orta kule menzil çemberi (haritaya özgü menzil koridoru kaplamalı): kırmızı orta dış kuleye mavi oyuncu gözüyle
			dunya.getServer().runCommand("tp @p 88 24 78 facing 104 12 94.5");
			context.waitTicks(10);
			dunya.getConnection().waitForChunksRender();
			context.takeScreenshot("harita-orta-kule-menzil");
			String menziller = dunya.getServer().computeOnServer(sv -> {
				StringBuilder sb = new StringBuilder();
				for (var y : com.kuzencraft.sampiyonlar.mac.Yapilar.hepsi()) {
					if (y instanceof com.kuzencraft.sampiyonlar.mac.Kule k && "orta".equals(y.koridor)) {
						sb.append(y.takim()).append(' ').append(y.tur().id).append(String.format("=%.1f; ", k.menzil()));
					}
				}
				return sb.toString();
			});
			System.out.println("[SAMPIYON-HARITA] orta kule menzilleri (blok) " + menziller);
			// Ejderha ve Baron çukurları: 20:00'de ikisi de çıkmış olmalı
			dunya.getServer().runOnServer(sv -> com.kuzencraft.sampiyonlar.mac.Mac.oyunSuresiAyarla(1200 * 20));
			context.waitTicks(10);
			String epik = dunya.getServer().computeOnServer(sv -> {
				var e = com.kuzencraft.sampiyonlar.mac.Epikler.ejder();
				var b = com.kuzencraft.sampiyonlar.mac.Epikler.baron();
				return (e == null ? "ejderha yok" : "ejderha " + e.element() + String.format(" (%.1f, %.1f, %.1f)", e.getX(), e.getY(), e.getZ()))
						+ "; " + (b == null ? "baron yok" : String.format("baron (%.1f, %.1f, %.1f)", b.getX(), b.getY(), b.getZ()));
			});
			System.out.println("[SAMPIYON-HARITA] epik " + epik);
			// Nehir yengeçleri: 2:55'te doğdular (süre atlandı); yol noktaları nehirde mi, yürüyebiliyorlar mı?
			java.util.function.Supplier<String> yengecRapor = () -> dunya.getServer().computeOnServer(sv -> {
				StringBuilder sb = new StringBuilder();
				for (var nh : com.kuzencraft.sampiyonlar.mac.Yengecler.nehirler()) {
					var y = nh.yengec();
					sb.append(nh.ad).append(": yol ").append(nh.yol.size()).append(" nokta, ")
							.append(y == null ? "yengec yok" : String.format("yengec (%.1f, %.1f, %.1f)", y.getX(), y.getY(), y.getZ())).append("; ");
				}
				return sb.toString();
			});
			System.out.println("[SAMPIYON-HARITA] yengec " + yengecRapor.get());
			context.waitTicks(100);
			System.out.println("[SAMPIYON-HARITA] yengec +5 sn " + yengecRapor.get());
			net.minecraft.world.phys.Vec3 yg = dunya.getServer().computeOnServer(sv -> {
				var y = com.kuzencraft.sampiyonlar.mac.Yengecler.nehirler().getFirst().yengec();
				return y == null ? new net.minecraft.world.phys.Vec3(130, 10, 32) : y.position();
			});
			dunya.getServer().runCommand(String.format(java.util.Locale.ROOT, "tp @p %.1f %.1f %.1f facing %.1f %.1f %.1f", yg.x - 5, yg.y + 3, yg.z + 5, yg.x, yg.y, yg.z));
			context.waitTicks(10);
			dunya.getConnection().waitForChunksRender();
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("harita-yengec");

			// Hız türbeleri (kullanıcı, 15 Kasım 2026: "ejderin önü"): iki nehirde de kurulup nehir zeminine oturmalı
			java.util.List<net.minecraft.world.phys.Vec3> turbeler = dunya.getServer().computeOnServer(sv -> {
				var p = sv.getPlayerList().getPlayers().getFirst();
				java.util.List<net.minecraft.world.phys.Vec3> l = new java.util.ArrayList<>();
				for (var nh : com.kuzencraft.sampiyonlar.mac.Yengecler.nehirler()) {
					com.kuzencraft.sampiyonlar.mac.Yengecler.turbeKur(sv, nh, p);
					var t = nh.turbe;
					var lv = com.kuzencraft.sampiyonlar.mac.VadiNoktalari.seviye(sv);
					System.out.println("[SAMPIYON-HARITA] turbe " + nh.ad + String.format(java.util.Locale.ROOT, " (%.1f, %.1f, %.1f)", t.x, t.y, t.z)
							+ " nehir=" + com.kuzencraft.sampiyonlar.mac.Yengecler.nehirMi(lv, t.x, t.z, t.y));
					l.add(t);
				}
				return l;
			});
			for (int i = 0; i < turbeler.size(); i++) {
				var t = turbeler.get(i);
				dunya.getServer().runCommand(String.format(java.util.Locale.ROOT, "tp @p %.1f %.1f %.1f facing %.1f %.1f %.1f", t.x + 7, t.y + 4, t.z + 7, t.x, t.y, t.z));
				context.waitTicks(20);
				dunya.getConnection().waitForChunksRender();
				context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
				context.takeScreenshot("harita-turbe-" + i);
			}
			// Gözcü Gözü (kullanıcı, 15 Kasım 2026: "tam pitin ortasında olması lazım"): Gözcü'yü doğurup öldür, göz çukurun ortasında
			dunya.getServer().runOnServer(sv -> {
				var p = sv.getPlayerList().getPlayers().getFirst();
				com.kuzencraft.sampiyonlar.mac.Gozcu.dogurTest(sv);
				var g = com.kuzencraft.sampiyonlar.mac.Gozcu.gozcu();
				if (g == null) return;
				g.setHealth(1);
				com.kuzencraft.sampiyonlar.stat.Hasar.ver(p, g, 100, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK, true);
				p.teleportTo(87.5, 30, 68.5); // göze basıp almasın
			});
			context.waitTicks(40);
			net.minecraft.world.phys.Vec3 goz = dunya.getServer().computeOnServer(sv -> com.kuzencraft.sampiyonlar.mac.Gozcu.gozYeri());
			System.out.println("[SAMPIYON-HARITA] gozcu gozu " + goz);
			if (goz != null) {
				for (double[] a : new double[][] {{8, 5, 0}, {0, 14, 1}}) {
					dunya.getServer().runCommand(String.format(java.util.Locale.ROOT, "tp @p %.1f %.1f %.1f facing %.1f %.1f %.1f",
							goz.x + a[0], goz.y + a[1], goz.z + a[2], goz.x, goz.y, goz.z));
					context.waitTicks(20);
					dunya.getConnection().waitForChunksRender();
					context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
					context.takeScreenshot("harita-gozcu-gozu-" + (int) a[1]);
				}
			}

			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			for (String bakis : new String[] {"22.5 22 70.5 0 28", "20.5 22 39.5 0 28", "103.5 22 -23.5 0 28"}) {
				dunya.getServer().runCommand("tp @p " + bakis);
				context.waitTicks(10);
				dunya.getConnection().waitForChunksRender();
				context.waitTicks(5);
				context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
				context.takeScreenshot("harita-orman-" + bakis.replace(' ', '_'));
			}
			dunya.getServer().runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Takimlar.katil(sv.getPlayerList().getPlayers().getFirst(), null));
			dunya.getServer().runCommand("gamemode spectator @p");
			dunya.getServer().runCommand("tp @p " + TestHaritasi.merkez(75) + " 0 90");
			context.waitTicks(20);
			dunya.getConnection().waitForChunksRender();
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("harita-minyonlar-kusbakisi");
			for (String bakis : new String[] {"40 30 20 -45 35", "165 34 -50 -30 50", "-15 34 140 -27 50", "58 21 28 -38 12", "142.5 17 9.5 0 25", "33.5 17 128.5 180 25"}) {
				dunya.getServer().runCommand("tp @p " + bakis);
				context.waitTicks(10);
				dunya.getConnection().waitForChunksRender();
				context.waitTicks(5);
				context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
				context.takeScreenshot("harita-minyon-" + bakis.replace(' ', '_'));
			}
			// Takımdan çık ki izleyici modunda maç kodu üsse geri doğurmasın (nexuslar maçta kalır)
			dunya.getServer().runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Takimlar.katil(sv.getPlayerList().getPlayers().getFirst(), null));
			int k = 0;
			for (var nx : new com.kuzencraft.sampiyonlar.mac.VadiNoktalari.Us[] {usler.maviNexus, usler.kirmiziNexus}) {
				for (String bakis : new String[] {" 0 90", " 0 35"}) {
					double yy = bakis.endsWith("90") ? nx.y + 22 : nx.y + 6;
					double zz = bakis.endsWith("90") ? nx.z : nx.z - 10;
					dunya.getServer().runCommand("gamemode spectator @p");
					dunya.getServer().runCommand("tp @p " + nx.x + " " + yy + " " + zz + bakis);
					context.waitTicks(10);
					dunya.getConnection().waitForChunksRender();
					context.waitTicks(10);
					context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
					context.takeScreenshot("harita-nexus-" + (k++));
				}
			}
			dunya.getServer().runOnServer(sv -> {
				com.kuzencraft.sampiyonlar.mac.Mac.iptal(sv);
				com.kuzencraft.sampiyonlar.champion.Takimlar.katil(sv.getPlayerList().getPlayers().getFirst(), null);
			});
			context.waitTicks(5);

			// Kayıt başka yere kopyalanabilir: oyuncuyu izleyici modunda ve havada bırakma
			dunya.getServer().runCommand("gamemode creative @p");
			dunya.getServer().runCommand("tp @p -37 14 -55");
			context.waitTicks(5);
		}
	}

	private static com.kuzencraft.sampiyonlar.mac.VadiNoktalari.Us us(com.kuzencraft.sampiyonlar.mac.VadiNoktalari n, String takim) {
		return takim.equals("mavi") ? n.mavi : n.kirmizi;
	}

	/** Her sütunun en üst bloğunun harita rengiyle PNG; her 50 blokta bir ızgara çizgisi, (0,0) kırmızı artı. */
	/** @param izgara false: ızgara ve başlangıç artısı yok (minimap dokusu için: -PharitaTara="x0,z0,x1,z1,adim,0") */
	static void kusbakisi(net.minecraft.server.level.ServerLevel level, int x0, int z0, int x1, int z1, int adim, boolean izgara) {
		kusbakisi(level, x0, z0, x1, z1, adim, izgara, "harita-tarama");
	}

	static void kusbakisi(net.minecraft.server.level.ServerLevel level, int x0, int z0, int x1, int z1, int adim, boolean izgara, String ad) {
		int w = (x1 - x0) / adim, h = (z1 - z0) / adim;
		java.awt.image.BufferedImage im = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
		net.minecraft.core.BlockPos.MutableBlockPos bp = new net.minecraft.core.BlockPos.MutableBlockPos();
		int enYuksek = Integer.MIN_VALUE;
		// Sayısal döküm (araçlar için): x z yükseklik blok (yapraksız yüzey) — kamp çukurları ve koridor kenarları buradan bulunur
		// renk/derinlik/altRenk/yuzeyBlok: araclar/minimap.py'nin kabartmalı dokusu için (ham harita rengi, su derinliği, dibin rengi)
		StringBuilder tsv = new StringBuilder("x\tz\ty\tblok\tyuzeyY\trenk\tderinlik\taltRenk\tyuzeyBlok\n");
		for (int i = 0; i < w; i++) {
			for (int j = 0; j < h; j++) {
				int x = x0 + i * adim, z = z0 + j * adim;
				level.getChunk(x >> 4, z >> 4);
				int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
				bp.set(x, y, z);
				var st = level.getBlockState(bp);
				int renk = st.isAir() ? 0 : st.getMapColor(level, bp).col;
				// Yüksekliğe göre hafif gölge
				float k = Math.max(0.55F, Math.min(1.25F, 0.8F + (y - 10) * 0.012F));
				int r = Math.min(255, (int) (((renk >> 16) & 255) * k)), g = Math.min(255, (int) (((renk >> 8) & 255) * k)),
						b = Math.min(255, (int) ((renk & 255) * k));
				if (izgara && (Math.floorMod(x, 50) < adim || Math.floorMod(z, 50) < adim)) { r = r / 2 + 60; g = g / 2 + 60; b = b / 2 + 60; }
				if (izgara && ((Math.abs(x) < adim && Math.abs(z) < 6) || (Math.abs(z) < adim && Math.abs(x) < 6))) { r = 255; g = 0; b = 0; }
				im.setRGB(i, j, (r << 16) | (g << 8) | b);
				int yy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
				tsv.append(x).append('\t').append(z).append('\t').append(yy).append('\t')
						.append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(bp.set(x, yy, z)).getBlock()).getPath())
						.append('\t').append(y);
				int derinlik = 0, alt = renk;
				if (!st.getFluidState().isEmpty()) {
					var dip = level.getBlockState(bp.set(x, y, z));
					while (derinlik < 12 && !dip.getFluidState().isEmpty()) {
						derinlik++;
						dip = level.getBlockState(bp.set(x, y - derinlik, z));
					}
					alt = dip.getMapColor(level, bp).col;
				}
				tsv.append('\t').append(Integer.toHexString(renk)).append('\t').append(derinlik).append('\t').append(Integer.toHexString(alt))
						.append('\t').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath()).append('\n');
				if (!st.isAir()) enYuksek = Math.max(enYuksek, y);
			}
		}
		try {
			javax.imageio.ImageIO.write(im, "png", new java.io.File(ad + ".png"));
			java.nio.file.Files.writeString(java.nio.file.Path.of(ad + ".tsv"), tsv);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		System.out.println("[SAMPIYON-HARITA] Tarama yazildi: " + w + "x" + h + ", en yuksek blok y=" + enYuksek);
	}

	private static void temizle(Path klasor) {
		try (Stream<Path> s = Files.walk(klasor)) {
			s.sorted(Comparator.reverseOrder()).filter(p -> !p.equals(klasor)).forEach(p -> {
				try {
					Files.delete(p);
				} catch (IOException e) {
					throw new UncheckedIOException(e);
				}
			});
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void kopyala(Path kaynak, Path hedef) {
		try (Stream<Path> s = Files.walk(kaynak)) {
			s.forEach(p -> {
				Path h = hedef.resolve(kaynak.relativize(p).toString());
				try {
					if (Files.isDirectory(p)) {
						Files.createDirectories(h);
					} else if (!p.getFileName().toString().equals("session.lock")) {
						Files.copy(p, h);
					}
				} catch (IOException e) {
					throw new UncheckedIOException(e);
				}
			});
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}

package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Can çubuklarının okunurluğu (kullanıcı, 15 Kasım 2026: "can azaldıkça bar kararıyor", "Alamet'in barı gövdenin içinde").
 * Bir düşman kukla ve epik canavarlar (Alamet = Gözcü, Ejder, Baron) %100, %50 ve %20 cana getirilip çubuk yakından ve
 * uzaktan çekilir ("cubuk-*" ekran görüntüleri). Ayrıca istemcideki ölçülerle çubuğun modelin üstünde kaldığı denetlenir.
 */
@Katman(Katman.HIZLI)
public class CanCubuguTest extends TestTabani {
	private static final float[] ORANLAR = {1F, 0.5F, 0.2F};

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode creative @a");
			s.runCommand("time set 6000");
			s.runCommand("gamerule advance_time false");
			s.runCommand("gamerule spawn_mobs false");
			// Çubuklar yalnızca maçta çizilir: istemciye maç sürüyor de (bekleme aşamasında sunucu durum göndermez)
			c.runOnClient(mc -> com.kuzencraft.sampiyonlar.client.MacHud.durum = new com.kuzencraft.sampiyonlar.network.MacPayload(
					com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN.ordinal(), 0, 600, 0, 0, 0, 0, 0, 0, 0, 0, -1, 100, 100));

			// Düşman kukla (şampiyon çubuğuyla aynı: kalın, çentikli)
			s.runCommand("tp @p 0 -60 0 180 0");
			c.waitTicks(3);
			s.runCommand("execute as @p run sampiyon kukla dusman 1");
			c.waitTicks(10);
			for (float oran : ORANLAR) {
				canYap(Kukla.class, oran);
				cek("tp @p 0 -60 1 180 5", "cubuk-kukla-yakin-" + yuzde(oran));
				cek("tp @p 0 -58 14 180 12", "cubuk-kukla-uzak-" + yuzde(oran));
				s.runCommand("tp @p 0 -60 0 180 0");
			}
			s.runOnServer(Kukla::temizle);

			// Görünen model boyu: birim havada, gökyüzü önünde; boş kareyle farkın en üst satırı modelin tepesi
			c.runOnClient(mc -> {
				com.kuzencraft.sampiyonlar.client.MacHud.durum = com.kuzencraft.sampiyonlar.network.MacPayload.BOS;
				mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
				mc.options.particles().set(net.minecraft.server.level.ParticleStatus.MINIMAL);
			});
			for (String tur : new String[] {"gozcu", "ejder:cehennem", "kadim", "baron", "larva", "kiymik"}) olc(tur);
			c.runOnClient(mc -> {
				com.kuzencraft.sampiyonlar.client.MacHud.durum = new com.kuzencraft.sampiyonlar.network.MacPayload(
						com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN.ordinal(), 0, 600, 0, 0, 0, 0, 0, 0, 0, 0, -1, 100, 100);
			});
			s.runCommand("tp @p 0 -60 0 180 0");
			c.waitTicks(5);

			epik("gozcu", 9, 6, 22);
			epik("ejder", 8, 8, 26);
			epik("baron", 11, 9, 26);
			c.runOnClient(mc -> com.kuzencraft.sampiyonlar.client.MacHud.durum = com.kuzencraft.sampiyonlar.network.MacPayload.BOS);
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Can çubuğu: " + hatalar);
	}

	/** Epik canavarı 8 blok önüne koyar, AI'sını kapatır, üç can düzeyinde yakından ve uzaktan çeker. */
	private void epik(String tur, int seviye, int yakin, int uzak) {
		String ad = tur.equals("gozcu") ? "alamet" : tur;
		s.runOnServer(sv -> {
			EpikCanavar e = Epikler.testDogur(sv.overworld(), tur.equals("ejder") ? "ejder:cehennem" : tur, new Vec3(0.5, -60, -8), seviye);
			if (e != null) e.setNoAi(true);
		});
		c.waitTicks(20);
		// Çubuk modelin üstünde mi? İstemcide çubuğun yüksekliği ≥ görünen kutunun tepesi (ölçek dahil)
		String olcu = c.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) {
				if (!(e instanceof EpikCanavar ep)) continue;
				double kutu = ep.getBoundingBox().getYsize();
				double model = ep.getType().getDimensions().height() * ep.getScale();
				return ep.tur() + " kutu=" + String.format("%.2f", kutu) + " tur*olcek=" + String.format("%.2f", model)
						+ " olcek=" + ep.getScale();
			}
			return "yok";
		});
		System.out.println("[CUBUK] " + ad + ": " + olcu);
		for (float oran : ORANLAR) {
			canYap(EpikCanavar.class, oran);
			cek("tp @p 0.5 -60 " + (-8 + yakin) + " 180 -12", "cubuk-" + ad + "-yakin-" + yuzde(oran));
			cek("tp @p 0.5 -56 " + (-8 + uzak) + " 180 10", "cubuk-" + ad + "-uzak-" + yuzde(oran));
		}
		epikleriKaldir();
		c.waitTicks(5);
	}

	/** Uzaklık (blok) ve kameranın ayaktan yüksekliği: ölçüm düzeni. */
	private static final double OLCU_UZAK = 20, OLCU_Y = -40;

	/**
	 * {@code tur}'ü havada (yerçekimsiz, AI'sız) kameranın 20 blok önüne koyar; birkaç karede boş kareden farklı en üst satırı
	 * bulup görünen model tepesinin ayaktan yüksekliğini hesaplar. Çubuk bunun üstünde, ama çok yukarıda değil olmalı.
	 */
	private void olc(String tur) {
		double gozY = OLCU_Y + 1.62, ayak = gozY + 1.0; // model artı imlecin üstünde kalsın (imleç farka karışmasın)
		s.runCommand("tp @p 0.5 " + OLCU_Y + " " + (-8 + OLCU_UZAK) + " 180 0");
		s.runOnServer(sv -> {
			var p = sv.getPlayerList().getPlayers().getFirst();
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		// Elle tutulan eşya/kol kareler arasında sallanıp (önceki testten kalan sallanma, bakış gecikmesi) modelden büyük
		// küme olarak "tepe" sanılıyordu (karışık sırada 3,20 ölçüldü): ölçüm karelerinde HUD (el, imleç, çubuk) gizli
		c.runOnClient(mc -> {
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		c.waitTicks(10);
		java.awt.image.BufferedImage bos = oku(c.takeScreenshot("cubuk-olcu-bos"));
		s.runOnServer(sv -> {
			EpikCanavar e = Epikler.testDogur(sv.overworld(), tur, new Vec3(0.5, ayak, -8), 11);
			if (e != null) {
				e.setNoAi(true);
				e.setNoGravity(true);
			}
		});
		c.waitTicks(20);
		double fov = c.computeOnClient(mc -> (double) mc.options.fov().get());
		double enUst = -1;
		String ad = tur.replace("ejder:", "");
		for (int k = 0; k < 8; k++) {
			c.runOnClient(mc -> mc.particleEngine.clearParticles()); // canavarın parçacıkları modelin tepesi sanılmasın
			java.awt.image.BufferedImage dolu = oku(c.takeScreenshot("cubuk-olcu-" + ad + "-" + k));
			if (bos == null || dolu == null) break;
			int h = dolu.getHeight(), satir = enUstSatir(bos, dolu);
			if (satir < 0) continue;
			double ust = gozY + (h / 2.0 - satir) / (h / 2.0) * OLCU_UZAK * Math.tan(Math.toRadians(fov / 2)) - ayak;
			enUst = Math.max(enUst, ust);
			c.waitTicks(3);
		}
		double[] cubuk = c.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) {
				if (e instanceof EpikCanavar ep) return new double[] {com.kuzencraft.sampiyonlar.client.efekt.CanCubugu.tepe(ep), ep.getBbHeight()};
			}
			return new double[] {-1, -1};
		});
		c.runOnClient(mc -> {
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		System.out.println("[CUBUK] olcu " + ad + ": model tepesi=" + String.format("%.2f", enUst) + " kutu=" + String.format("%.2f", cubuk[1])
				+ " oran=" + String.format("%.2f", enUst / cubuk[1]) + " cubuk tepe=" + String.format("%.2f", cubuk[0]));
		if (enUst < 0) hatalar.add(ad + ": model ölçülemedi");
		else if (cubuk[0] < enUst - 0.15 || cubuk[0] > enUst + 0.8) {
			hatalar.add(ad + ": çubuk yeri " + String.format("%.2f", cubuk[0]) + ", model tepesi " + String.format("%.2f", enUst));
		}
		epikleriKaldir();
		c.waitTicks(5);
	}

	/**
	 * Boş kareden farklı piksellerin en büyük bağlı kümesinin (modelin kendisi; parçacıklar küçük ayrı kümeler) en üst
	 * satırı; yoksa -1. Sadece ekranın orta üçte biri (kenarlardaki ufuk titremesi sayılmasın).
	 */
	private static int enUstSatir(java.awt.image.BufferedImage bos, java.awt.image.BufferedImage dolu) {
		int w = dolu.getWidth(), h = dolu.getHeight(), x0 = w / 3, x1 = w * 2 / 3;
		boolean[][] m = new boolean[h][w];
		for (int y = 0; y < h; y++) {
			for (int x = x0; x < x1; x++) {
				int a = bos.getRGB(x, y), b = dolu.getRGB(x, y);
				int d = Math.abs(((a >> 16) & 255) - ((b >> 16) & 255)) + Math.abs(((a >> 8) & 255) - ((b >> 8) & 255)) + Math.abs((a & 255) - (b & 255));
				m[y][x] = d > 60;
			}
		}
		boolean[][] gor = new boolean[h][w];
		int enBuyuk = 0, ust = -1;
		java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
		for (int y = 0; y < h; y++) {
			for (int x = x0; x < x1; x++) {
				if (!m[y][x] || gor[y][x]) continue;
				int boy = 0, kUst = y;
				gor[y][x] = true;
				q.add(new int[] {x, y});
				while (!q.isEmpty()) {
					int[] p = q.poll();
					boy++;
					kUst = Math.min(kUst, p[1]);
					for (int dy = -1; dy <= 1; dy++) {
						for (int dx = -1; dx <= 1; dx++) {
							int nx = p[0] + dx, ny = p[1] + dy;
							if (nx < x0 || nx >= x1 || ny < 0 || ny >= h || gor[ny][nx] || !m[ny][nx]) continue;
							gor[ny][nx] = true;
							q.add(new int[] {nx, ny});
						}
					}
				}
				if (boy > enBuyuk) {
					enBuyuk = boy;
					ust = kUst;
				}
			}
		}
		return enBuyuk >= 20 ? ust : -1;
	}

	private static java.awt.image.BufferedImage oku(java.nio.file.Path yol) {
		try {
			return javax.imageio.ImageIO.read(yol.toFile());
		} catch (java.io.IOException ex) {
			return null;
		}
	}

	/** Öldürmeden kaldır: ölüm animasyonu bir sonraki ölçümün boş karesine girmesin. */
	private void epikleriKaldir() {
		s.runOnServer(sv -> sv.overworld().getEntitiesOfClass(EpikCanavar.class, new AABB(-40, -70, -50, 40, 0, 50)).forEach(e -> e.discard()));
	}

	private void canYap(Class<? extends LivingEntity> sinif, float oran) {
		s.runOnServer(sv -> {
			for (LivingEntity e : sv.overworld().getEntitiesOfClass(sinif, new AABB(-30, -70, -40, 30, -30, 30))) {
				e.setHealth(Math.max(1, e.getMaxHealth() * oran));
			}
		});
	}

	private void cek(String tp, String ad) {
		s.runCommand(tp);
		c.waitTicks(4);
		// Kukla kendini yenileyebilir: çekmeden hemen önce canı bir daha kontrol et
		String can = c.computeOnClient(mc -> {
			StringBuilder sb = new StringBuilder();
			for (var e : mc.level.entitiesForRendering()) {
				if (e instanceof Kukla || e instanceof EpikCanavar) {
					LivingEntity l = (LivingEntity) e;
					sb.append(String.format("%.0f/%.0f ", l.getHealth(), l.getMaxHealth()));
				}
			}
			return sb.toString();
		});
		System.out.println("[CUBUK] " + ad + " can: " + can);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot(ad);
	}

	private static String yuzde(float oran) {
		return Integer.toString(Math.round(oran * 100));
	}
}

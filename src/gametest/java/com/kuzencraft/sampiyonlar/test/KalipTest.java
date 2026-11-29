package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.kalip.KalipModu;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import com.kuzencraft.sampiyonlar.network.KalipAcPayload;
import com.kuzencraft.sampiyonlar.network.PaketSiniri;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Vadi yerleştirme kalıbı, istemci (Ar-Ge 13 §3, aşama C), düz dünyada. Önce sessiz mod: kalıp kapalıyken tekerlek hotbar'ı
 * değiştirir, R/Enter/Backspace/PageUp/tıklar paket yollamaz. Sonra sunucu {@code KalipAcPayload(true)} yollar: kalıp bakılan
 * yere oturur (köken = merkez − yerel alan merkezi, ky = zemin − 10), bakışla kayar, R ile donar, tekerlek/PageUp/PageDown
 * (Shift ±5) zemini kaydırır, Enter ve sağ tık onay paketini doğru kökenle yollar (sunucuya ulaşır), sol tık dondurur ve blok
 * kırmaz, {@code KalipAcPayload(false)} / Backspace / Esc / ölüm / boyut değişimi kapatır. Çerçeve Vadi maskesinin dış hattı,
 * arazi tahmini yalnız maskeden. Görüntüler "kalip-*": yakın (köşe), üstten, uzak (260 blok öteden; görüş mesafesi dışı
 * sadeleşir), boş KD köşesi.
 */
@Katman(Katman.HIZLI)
public class KalipTest extends TestTabani {
	public KalipTest() {
		bicim = "%.0f";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		TumTestler.haritaTanimiGerekli(); // setin hazır harita tanımı (ozgun: yok, atlanır)
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("gamemode creative @a");
			ucur(0.5, -40, 0.5, 0, 50);
			c.waitTicks(5);
			satir("görüş mesafesi: " + c.computeOnClient(mc -> mc.options.getEffectiveRenderDistance()) + " parça");

			sessizMod();

			// --- Açılış ve bakışla kayma ---
			ac();
			dogru("kalıp açıldı", c.computeOnClient(mc -> KalipModu.durum() == KalipModu.Durum.ACIK));
			c.waitTicks(3);
			int[] bakilan = bakilanNokta();
			int[] m = c.computeOnClient(mc -> KalipModu.merkez());
			kontrol("merkez = bakılan nokta (fark)", Math.abs(m[0] - bakilan[0]) + Math.abs(m[1] - bakilan[1]),
					Math.abs(m[0] - bakilan[0]) + Math.abs(m[1] - bakilan[1]) <= 2);
			BlockPos k = koken();
			// Düz dünyada zemin -60, dünyanın dibi -64: Vadi'nin zeminin altındaki 10 bloğu sığmaz, zemin -54'e sınırlanır
			int dip = c.computeOnClient(mc -> mc.level.getMinY());
			int beklenenKy = Math.max(-60 - VadiYerlesimi.YEREL_ZEMIN, dip);
			kontrol("köken.y = zemin - 10 (dünyanın dibine sınırlı)", k.getY(), k.getY() == beklenenKy);
			BoundingBox yerel = VadiYerlesimi.YEREL_ALAN;
			int mxY = yerel.minX() + yerel.getXSpan() / 2, mzY = yerel.minZ() + yerel.getZSpan() / 2;
			kontrol("köken.x = merkez - yerel merkez", k.getX(), k.getX() == m[0] - mxY && k.getZ() == m[1] - mzY);
			String hud = c.computeOnClient(mc -> KalipModu.hudMetni());
			satir("HUD:\n" + hud);
			dogru("HUD kökeni yazıyor", hud.contains(k.getX() + ", " + k.getY() + ", " + k.getZ()));
			kontrol("çizilen dörtgen (hafif)", (int) c.computeOnClient(mc -> KalipModu.cizilenDortgen()),
					c.computeOnClient(mc -> KalipModu.cizilenDortgen()) > 100 && c.computeOnClient(mc -> KalipModu.cizilenDortgen()) < 20000);
			c.takeScreenshot("kalip-bakis");

			bak(90, 50);
			int[] m2 = c.computeOnClient(mc -> KalipModu.merkez());
			kontrol("bakış değişince kalıp kaydı (blok)", Math.abs(m2[0] - m[0]) + Math.abs(m2[1] - m[1]),
					Math.abs(m2[0] - m[0]) + Math.abs(m2[1] - m[1]) > 10);

			// --- Dondur ---
			c.getInput().pressKey(KalipModu.DONDUR_TUSU);
			c.waitTicks(2);
			dogru("R donduruyor", c.computeOnClient(mc -> KalipModu.donuk()));
			BlockPos donukKoken = koken();
			bak(0, 50);
			dogru("donukken bakış kalıbı kaydırmıyor", koken().equals(donukKoken));

			// --- Zemin: tekerlek, PageUp/PageDown, Shift ---
			int y0 = koken().getY(); // en alt sınırda
			c.getInput().scroll(-1);
			c.waitTicks(2);
			kontrol("tekerlek aşağı: dünyanın dibinde durur", koken().getY() - y0, koken().getY() == y0);
			c.getInput().scroll(1);
			c.waitTicks(2);
			kontrol("tekerlek yukarı: +1", koken().getY() - y0, koken().getY() == y0 + 1);
			c.getInput().scroll(1);
			c.getInput().scroll(1);
			c.getInput().scroll(-1);
			c.waitTicks(2);
			kontrol("tekerlek +1 +1 -1: +2", koken().getY() - y0, koken().getY() == y0 + 2);
			c.getInput().pressKey(KalipModu.YUKARI_TUSU);
			c.waitTicks(2);
			kontrol("PageUp: +3", koken().getY() - y0, koken().getY() == y0 + 3);
			c.getInput().holdShift();
			c.waitTick();
			c.getInput().scroll(1);
			c.waitTicks(2);
			c.getInput().releaseShift();
			kontrol("Shift+tekerlek: +8", koken().getY() - y0, koken().getY() == y0 + 8);
			c.getInput().pressKey(KalipModu.ASAGI_TUSU);
			c.waitTicks(2);
			kontrol("PageDown: +7", koken().getY() - y0, koken().getY() == y0 + 7);
			int hotbar = c.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
			kontrol("kalıp açıkken tekerlek hotbar'ı değiştirmedi", hotbar, hotbar == 0);
			int yeniZemin = koken().getY() + VadiYerlesimi.YEREL_ZEMIN;
			dogru("HUD yeni zemini yazıyor", c.computeOnClient(mc -> KalipModu.hudMetni()).contains("y=" + yeniZemin));
			c.takeScreenshot("kalip-donuk-yukseltilmis");

			// --- Onay (Enter) ---
			BlockPos beklenen = koken();
			int g0 = c.computeOnClient(mc -> KalipModu.gonderilen);
			int a0 = s.computeOnServer(sv -> PaketSiniri.alinan);
			c.getInput().pressKey(KalipModu.ONAY_TUSU);
			c.waitTicks(2);
			kontrol("Enter onay paketi", c.computeOnClient(mc -> KalipModu.gonderilen) - g0, c.computeOnClient(mc -> KalipModu.gonderilen) == g0 + 1);
			BlockPos giden = c.computeOnClient(mc -> KalipModu.sonGonderilen);
			kontrol("onay kökeni = kalıbın kökeni", String.valueOf(giden), beklenen.equals(giden));
			int t = bekle(20, sv -> PaketSiniri.alinan > a0);
			kontrol("onay paketi sunucuya ulaştı (tick)", t, t >= 0);
			dogru("onaydan sonra kalıp donuk, gönderildi",
					c.computeOnClient(mc -> KalipModu.durum() == KalipModu.Durum.GONDERILDI && KalipModu.donuk()));
			c.takeScreenshot("kalip-gonderildi");
			gonder(false);
			dogru("KalipAcPayload(false) kapatıyor", bekleIstemci(() -> !KalipModu.gorunur(), 20));

			// --- Sağ tık onay, sol tık dondur (blok kırmaz) ---
			ucur(0.5, -56, 0.5, 0, 60); // zemine 4 blok: sol tık menzilde
			ac();
			BlockPos hedefBlok = c.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult b
					&& mc.hitResult.getType() == HitResult.Type.BLOCK ? b.getBlockPos() : null);
			c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(3);
			dogru("sol tık donduruyor", c.computeOnClient(mc -> KalipModu.donuk()));
			if (hedefBlok != null) {
				BlockPos hb = hedefBlok;
				dogru("sol tık blok kırmadı", s.computeOnServer(sv -> !sv.overworld().getBlockState(hb).isAir()));
			}
			int g1 = c.computeOnClient(mc -> KalipModu.gonderilen);
			c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			c.waitTicks(3);
			kontrol("sağ tık onay paketi", c.computeOnClient(mc -> KalipModu.gonderilen) - g1, c.computeOnClient(mc -> KalipModu.gonderilen) == g1 + 1);
			gonder(false);
			bekleIstemci(() -> !KalipModu.gorunur(), 20);

			// --- İptal: Backspace, Esc ---
			ucur(0.5, -40, 0.5, 0, 50);
			ac();
			c.getInput().pressKey(KalipModu.IPTAL_TUSU);
			dogru("Backspace iptal", bekleIstemci(() -> !KalipModu.gorunur(), 10));
			ac();
			c.getInput().pressKey(InputConstants.KEY_ESCAPE);
			dogru("Esc iptal", bekleIstemci(() -> !KalipModu.gorunur(), 10));
			c.waitTicks(2);
			dogru("Esc duraklatma ekranı açık kalmadı", c.computeOnClient(mc -> mc.gui.screen() == null));

			// --- Görüntüler: yakın (köşe), üstten, uzak (görüş mesafesinin dışı kameraya çekilir, ızgara sadeleşir) ---
			ucur(0.5, -40, 0.5, 0, 50);
			ac();
			c.getInput().pressKey(KalipModu.DONDUR_TUSU);
			c.waitTicks(3);
			BoundingBox a = c.computeOnClient(mc -> KalipModu.alan());
			double kx = a.minX(), kz = a.minZ(), zemin = c.computeOnClient(mc -> KalipModu.zemin());
			kameraBak(dunya, kx - 12, zemin + 10, kz - 16, kx + 10, zemin + 2, kz + 14);
			c.takeScreenshot("kalip-yakin-kose");
			double ox = (a.minX() + a.maxX() + 1) / 2.0, oz = (a.minZ() + a.maxZ() + 1) / 2.0;
			kameraBak(dunya, ox - 40, zemin + 150, oz + 140, ox, zemin, oz);
			c.takeScreenshot("kalip-ustten");
			kameraBak(dunya, ox - 230, zemin + 60, oz + 230, ox, zemin, oz);
			c.takeScreenshot("kalip-uzak");
			// Maske: çerçeve kutu değil Vadi'nin dış hattı (boş KD köşesi çerçevenin dışında); arazi tahmini yalnız maskeden
			kameraBak(dunya, a.maxX() + 20, zemin + 45, a.minZ() - 20, a.maxX() - 50, zemin, a.minZ() + 50);
			c.takeScreenshot("kalip-kose-kd");
			String maske = c.computeOnClient(mc -> {
				var o = KalipModu.olcum();
				int kutu = ((a.getXSpan() + 4) / 5) * ((a.getZSpan() + 4) / 5);
				// Haritanın kendi maskesi çerçevenin ne kadarı (SR: köşeler boş, ~%80; Iron Vale gri kutusu: kare, %100)
				var cer = com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir().cerceve();
				int ic = 0, top = 0;
				for (int x = cer.minX(); x <= cer.maxX(); x += 5) for (int z = cer.minZ(); z <= cer.maxZ(); z += 5) {
					top++;
					if (com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi.maskede(x, z)) ic++;
				}
				return (o == null ? -1 : o.toplam) + " " + kutu + " " + com.kuzencraft.sampiyonlar.mac.yerlesim.VadiMaskesi.disHat().size() + " "
						+ String.format(java.util.Locale.ROOT, "%.3f", ic / (double) Math.max(1, top));
			});
			String[] mp = maske.split(" ");
			int tahmin = Integer.parseInt(mp[0]), kutuSay = Integer.parseInt(mp[1]);
			boolean tamKare = Double.parseDouble(mp[3]) > 0.98; // maske çerçevenin tamamı: tahmin kutu kadar olur
			kontrol("tahmin yalniz maske sutunlarindan, dis hat var (" + maske + ")", maske,
					(tamKare ? tahmin >= kutuSay * 0.95 && tahmin <= kutuSay : tahmin > kutuSay * 0.7 && tahmin < kutuSay * 0.95)
							&& Integer.parseInt(mp[2]) >= 1);
			kontrol("uzaktan da çiziliyor (dörtgen)", (int) c.computeOnClient(mc -> KalipModu.cizilenDortgen()),
					c.computeOnClient(mc -> KalipModu.cizilenDortgen()) > 100);
			gonder(false);
			bekleIstemci(() -> !KalipModu.gorunur(), 20);

			// --- Ölüm ve boyut değişimi kapatır ---
			ucur(0.5, -40, 0.5, 0, 50);
			ac();
			s.runCommand("kill @a");
			dogru("ölüm kapatıyor", bekleIstemci(() -> !KalipModu.gorunur(), 20));
			c.runOnClient(mc -> mc.player.respawn());
			bekleIstemci(() -> net.minecraft.client.Minecraft.getInstance().player != null
					&& net.minecraft.client.Minecraft.getInstance().player.isAlive(), 40);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			ucur(0.5, -40, 0.5, 0, 50);
			ac();
			s.runCommand("execute in minecraft:the_nether run tp @a 0 100 0");
			dogru("boyut değişimi kapatıyor", bekleIstemci(() -> !KalipModu.gorunur(), 60));
			s.runCommand("execute in minecraft:overworld run tp @a 0.5 -40 0.5");
			c.waitTicks(10);
		}
		bitir("Kalıp");
	}

	/** Kalıp kapalıyken: tekerlek vanilyanın, kalıp tuşları ve tıklar paket yollamaz, hiçbir şey açılmaz. */
	private void sessizMod() {
		c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		c.waitTick();
		int g0 = c.computeOnClient(mc -> KalipModu.gonderilen), a0 = s.computeOnServer(sv -> PaketSiniri.alinan);
		int y0 = c.computeOnClient(mc -> SampiyonlarClient.yutulanVanilya);
		c.getInput().scroll(-1);
		c.waitTicks(2);
		int slot = c.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
		kontrol("sessiz: tekerlek hotbar'ı değiştirdi (yuva)", slot, slot != 0);
		for (var tus : new net.minecraft.client.KeyMapping[] {KalipModu.ONAY_TUSU, KalipModu.IPTAL_TUSU, KalipModu.DONDUR_TUSU,
				KalipModu.YUKARI_TUSU, KalipModu.ASAGI_TUSU}) {
			c.getInput().pressKey(tus);
			c.waitTick();
		}
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
		kontrol("sessiz: onay paketi yok", c.computeOnClient(mc -> KalipModu.gonderilen) - g0, c.computeOnClient(mc -> KalipModu.gonderilen) == g0);
		kontrol("sessiz: sunucuya mod paketi yok", s.computeOnServer(sv -> PaketSiniri.alinan) - a0, s.computeOnServer(sv -> PaketSiniri.alinan) == a0);
		kontrol("sessiz: vanilya tuşu yutulmadı", c.computeOnClient(mc -> SampiyonlarClient.yutulanVanilya) - y0,
				c.computeOnClient(mc -> SampiyonlarClient.yutulanVanilya) == y0);
		dogru("sessiz: kalıp kapalı, ekran yok",
				c.computeOnClient(mc -> !KalipModu.gorunur() && mc.gui.screen() == null));
		c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
	}

	private void ac() {
		gonder(true);
		bekleIstemci(KalipModu::gorunur, 20);
		c.waitTicks(2);
	}

	private void gonder(boolean ac) {
		s.runOnServer(sv -> ServerPlayNetworking.send(oyuncu(sv), new KalipAcPayload(ac)));
	}

	private BlockPos koken() {
		return c.computeOnClient(mc -> KalipModu.koken());
	}

	/** İstemcinin şu anki bakış ışınının çarptığı nokta (x, z). */
	private int[] bakilanNokta() {
		return c.computeOnClient(mc -> {
			Vec3 p = mc.player.pick(KalipModu.ISIN, 1, true).getLocation();
			return new int[] {(int) Math.floor(p.x), (int) Math.floor(p.z)};
		});
	}

	/** Oyuncuyu uçarak konuma alır (sunucu + istemci), bakış yönüyle. */
	private void ucur(double x, double y, double z, float yaw, float pitch) {
		s.runOnServer(sv -> {
			var p = oyuncu(sv);
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		s.runCommand(String.format(java.util.Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
		c.waitTicks(4);
	}

	private void bak(float yaw, float pitch) {
		c.runOnClient(mc -> {
			mc.player.setYRot(yaw);
			mc.player.setXRot(pitch);
			mc.player.yRotO = yaw;
			mc.player.xRotO = pitch;
		});
		c.waitTicks(3);
	}

	/** Kamerayı (oyuncuyu) {@code (x,y,z)}'ye alıp {@code (hx,hy,hz)}'ye baktırır, parçalar çizilene kadar bekler. */
	private void kameraBak(TestSingleplayerContext dunya, double x, double y, double z, double hx, double hy, double hz) {
		double dx = hx - x, dy = hy - y, dz = hz - z;
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
		ucur(x, y, z, yaw, pitch);
		c.waitTicks(10);
		parcalariBekle(100);
		c.runOnClient(mc -> {
			mc.gui.hud.getChat().clearMessages(false);
			mc.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
		});
	}

	/**
	 * Kameranın çevresindeki parçalar gelip çizilene kadar bekler (en çok {@code sinir} tick). Fabric'in
	 * {@code waitForChunksRender}'ı görüş mesafesi değişince bitmiyordu.
	 */
	private void parcalariBekle(int sinir) {
		int r = 6, t = 0;
		for (; t < sinir; t += 5) {
			boolean hazir = c.computeOnClient(mc -> {
				int cx = mc.player.chunkPosition().x(), cz = mc.player.chunkPosition().z();
				for (int a = -r; a <= r; a++) {
					for (int b = -r; b <= r; b++) if (!mc.level.getChunkSource().hasChunk(cx + a, cz + b)) return false;
				}
				return mc.levelRenderer.hasRenderedAllSections();
			});
			if (hazir && t >= 20) break;
			c.waitTicks(5);
		}
		c.waitTicks(10);
	}

	private void dogru(String ad, boolean tamam) {
		kontrol(ad, tamam ? 1 : 0, tamam);
	}

	private boolean bekleIstemci(Supplier<Boolean> kosul, int sinir) {
		for (int i = 0; i <= sinir; i++) {
			if (c.computeOnClient(mc -> kosul.get())) return true;
			c.waitTick();
		}
		return false;
	}
}

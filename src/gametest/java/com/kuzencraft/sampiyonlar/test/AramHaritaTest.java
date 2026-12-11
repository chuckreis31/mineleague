package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.HaritaSecimi;
import com.kuzencraft.sampiyonlar.mac.HaritaTanimi;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Ar-Ge 26 aşama 2: ARAM gri kutusu ({@code harita_aram.json} + {@code aram.bin}, jar'da) gerçek bir ek harita olarak kurulur.
 * Tanım ölçüleri (LoL Howling Abyss, {@code docs/arge/26_ekler/aram_olculeri.md}), {@code /vadi harita aram} + {@code /vadi kur onay}
 * ile paketin Vadi boyutuna (SR'den uzak yerel x ≈ 1280) kurulması, kurulum kaydının kendi dosyasında olması, kurulu blokların
 * plandaki yerinde olması (üs platosu, koridor, duvar, işaretler) ve varsayılana dönüş. Kuşbakışı + göz hizası kareleri:
 * {@code aram-*} (paketin kendisinden; gri kutu kurulumunun kareleri GriKutuInsaTest'te).
 */
@Katman(Katman.ORTA)
public class AramHaritaTest extends TestTabani {
	private static final String ARAM = "aram";

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		katalog();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			try {
				kurulum(dunya.getServer());
			} finally {
				s.runOnServer(sv -> HaritaSecimi.sec(sv, HaritaTanimi.varsayilan().kimlik()));
			}
		}
		bitir("ARAM haritası");
	}

	/** Sunucusuz: tanımın ölçüleri (LoL'den, aram_olculeri.md) ve paketin jar'da olması. */
	private void katalog() {
		HaritaTanimi t = HaritaTanimi.al(ARAM);
		kontrol("ARAM tanımı okunur, bilinen haritalarda", HaritaTanimi.kimlikler(), t.var() && HaritaTanimi.kimlikler().contains(ARAM));
		kontrol("tek koridor", t.koridorlar().keySet(), t.koridorlar().keySet().equals(java.util.Set.of("orta")));
		StringBuilder yapi = new StringBuilder();
		int dis = 0, ic = 0, inhibKule = 0, inhib = 0, nexusKule = 0;
		for (var y : t.yapilar()) {
			switch (y.tur) {
				case "dis" -> dis++;
				case "ic" -> ic++;
				case "inhibKule" -> inhibKule++;
				case "inhibitor" -> inhib++;
				case "nexusKule" -> nexusKule++;
				default -> yapi.append(y.tur);
			}
		}
		kontrol("yapılar takım başı dış + inhibitör kulesi + inhibitör + 2 nexus kulesi, iç kule yok",
				dis + "/" + ic + "/" + inhibKule + "/" + inhib + "/" + nexusKule, dis == 2 && ic == 0 && inhibKule == 2 && inhib == 2 && nexusKule == 4 && yapi.isEmpty());
		var mn = t.nexus("mavi");
		var kn = t.nexus("kirmizi");
		double nexusArasi = Math.hypot(kn.x - mn.x, kn.z - mn.z);
		kontrol("nexuslar arası 225 blok (LoL 12595 birim / 56)", nexusArasi, Math.abs(nexusArasi - 225) < 1.5);
		double disZ = 0;
		for (var y : t.yapilar()) if (y.tur.equals("dis") && y.takim.equals("mavi")) disZ = y.z;
		kontrol("mavi dış kule nexustan 76 blok", disZ - mn.z, Math.abs(disZ - mn.z - 76.1) < 1.5);
		kontrol("sağlık paketi yuvaları 4", t.yuvalar("saglikPaketi").size(), t.yuvalar("saglikPaketi").size() == 4);
		kontrol("SR'den uzak yerel alan (x ≥ 1024)", t.cerceve(), t.cerceve().minX() >= 1024);
		kontrol("minimap dokusu haritaya özgü", t.minimapDoku(), "textures/gui/minimap_aram.png".equals(t.minimapDoku()));
		boolean paket;
		try (InputStream in = HaritaTanimi.class.getResourceAsStream(t.paketYolu())) {
			paket = in != null && in.readNBytes(4).length == 4;
		} catch (java.io.IOException e) {
			paket = false;
		}
		kontrol("paket jar'da (" + t.paketYolu() + ")", paket, paket);
	}

	private void kurulum(TestServerContext sv) {
		s.runCommand("vadi harita " + ARAM);
		kontrol("/vadi harita aram seçer", HaritaTanimi.hazir().kimlik(), ARAM.equals(HaritaTanimi.hazir().kimlik()));
		kontrol("paket var (seçili harita)", "", s.computeOnServer(x -> VadiHaritasi.var()));
		s.runCommand("vadi kur onay");
		int bekle = 0;
		while (s.computeOnServer(x -> VadiHaritasi.kuruluyor()) && bekle < 20 * 120) {
			c.waitTicks(10);
			bekle += 10;
		}
		satir("kurulum " + bekle + " tick");
		String kayit = s.computeOnServer(x -> {
			VadiNoktalari.unut();
			VadiNoktalari n = VadiNoktalari.get(x);
			var u = n.us(Takimlar.MAVI);
			return n.harita + " " + n.vadiMi() + " " + u.x + "," + u.y + "," + u.z + " yapı " + n.yapilar().size() + " "
					+ Files.exists(x.getWorldPath(LevelResource.ROOT).resolve("sampiyonlar_vadi_" + ARAM + ".json"))
					+ " " + Files.exists(x.getWorldPath(LevelResource.ROOT).resolve("sampiyonlar_vadi.json"));
		});
		kontrol("kayıt kendi dosyasında, noktalar tanımdan (SR kaydı yok)", kayit, kayit.equals("aram true 1280.5,13.0,-135.5 yapı 10 true false"));

		// Kurulan bloklar plandaki yerinde: üs platosu (zemin 10 + 2), koridor (zemin 10), iki yanda duvar, ortada işaret yok
		String bloklar = s.computeOnServer(x -> {
			ServerLevel l = VadiBoyutu.seviye(x);
			return ad(l, 1280, 12, -140) + " " + ad(l, 1280, 13, -140) + " | " + ad(l, 1280, 10, 0) + " " + ad(l, 1280, 11, 0) + " "
					+ ad(l, 1280, 13, 0) + " | " + ad(l, 1300, 10, 0) + " " + ad(l, 1300, 12, 0) + " | " + ad(l, 1260, 12, 0);
		});
		kontrol("üs platosu, koridor, açık hava, duvar", bloklar,
				bloklar.startsWith("polished_andesite air | light_gray_concrete air air | stone ") && bloklar.contains(" | stone"));
		// Sağlık paketi işareti (mavi, dış kulenin önü): plan (−20,4; v 9,1) → dünya (1270,9; −20,4)
		String paketBlok = s.computeOnServer(x -> ad(VadiBoyutu.seviye(x), 1270, 10, -21));
		kontrol("sağlık paketi zemin işareti", paketBlok, paketBlok.equals("lime_concrete"));
		// Simetri: koridorun iki ucundaki aynı sütunlar aynı blok (z ↔ −1−z)
		String ayna = s.computeOnServer(x -> {
			ServerLevel l = VadiBoyutu.seviye(x);
			int fark = 0;
			for (int xx = 1250; xx <= 1310; xx += 3) {
				for (int zz = 0; zz < 150; zz += 3) {
					for (int y = 9; y <= 14; y++) {
						String a = ad(l, xx, y, zz), b = ad(l, xx, y, -1 - zz);
						if (!a.equals(b) && !(a.endsWith("_concrete") && b.endsWith("_concrete"))) fark++;
					}
				}
			}
			return String.valueOf(fark);
		});
		kontrol("kurulu harita ayna simetrik (renk dışı)", ayna, ayna.equals("0"));

		// Kareler: kuşbakışı tarama (minimap için) + göz hizası
		s.runOnServer(x -> {
			double[] m = HaritaTanimi.hazir().minimapSiniri();
			HaritaTest.kusbakisi(VadiBoyutu.seviye(x), (int) m[0], (int) m[1], (int) m[2], (int) m[3], 1, false, "aram-tarama");
		});
		int eskiMesafe = c.computeOnClient(mc -> mc.options.renderDistance().get());
		c.runOnClient(mc -> {
			mc.options.renderDistance().set(12);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		String[][] bakislar = {{"us", "1280.5 16 -135.5 0 10"}, {"orta", "1280.5 12.6 -3 0 4"}, {"yandan", "1350.5 75 0 90 50"}};
		for (String[] b : bakislar) {
			s.runCommand("gamemode spectator @p");
			s.runCommand("execute in sampiyonlar:vadi run tp @p " + b[1]);
			c.waitTicks(100);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("aram-" + b[0]);
		}
		c.runOnClient(mc -> {
			mc.options.renderDistance().set(eskiMesafe);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		s.runCommand("gamemode creative @p");

		// Varsayılana dönüş: SR seçili, ARAM kaydı diskte kalır
		String geri = s.computeOnServer(x -> {
			String h = HaritaSecimi.sec(x, HaritaTanimi.varsayilan().kimlik());
			return h + " " + HaritaTanimi.varsayilanSecili() + " "
					+ Files.exists(x.getWorldPath(LevelResource.ROOT).resolve("sampiyonlar_vadi_" + ARAM + ".json"));
		});
		kontrol("varsayılana dönüş", geri, geri.equals("null true true"));
	}

	private static String ad(ServerLevel l, int x, int y, int z) {
		return BuiltInRegistries.BLOCK.getKey(l.getBlockState(new BlockPos(x, y, z)).getBlock()).getPath();
	}

	@SuppressWarnings("unused")
	private static String f(double d) {
		return String.format(Locale.ROOT, "%.1f", d);
	}
}

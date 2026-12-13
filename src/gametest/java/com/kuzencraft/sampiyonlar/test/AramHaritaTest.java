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
 * Ar-Ge 26: ARAM haritası ({@code harita_aram.json} + {@code aram.bin}, jar'da) gerçek bir ek harita olarak kurulur. 11.12.2026'dan
 * beri paket hazır harita: Howling Abyss (ChaosCrafter, izinli), {@code araclar/harita_olcekle.py} ile 5/8 ölçekte (zemin y=80).
 * Tanım ölçüleri (LoL, {@code docs/arge/26_ekler/aram_olculeri.md}), {@code /vadi harita aram} + {@code /vadi kur onay}
 * ile paketin Vadi boyutuna (SR'den uzak yerel x ≈ 1280) kurulması, kurulum kaydının kendi dosyasında olması, kurulu blokların
 * yerinde olması (nexus, kule tepeleri, köprü zemini, uçurum), köprü dışında arazi olmaması (11.12.2026: karlı alan kaldırıldı),
 * ortadaki boşluğun görünmez duvarı ve varsayılana dönüş. Kuşbakışı + göz hizası kareleri: {@code aram-*}.
 */
@Katman(Katman.ORTA)
public class AramHaritaTest extends TestTabani {
	private static final String ARAM = "aram";
	/** Köprü kulesinden yürünür köprünün kenarındaki oyuncunun merkezine yatay uzaklık (blok; {@link #kurulum} bloklardan doğrular). */
	private static final double KENAR = 12.2;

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
		// Haritanın kendi dış kulesi LoL'dekinden (76,1) 6 blok önde; yapı yeri kule bloklarıyla aynı yerde olmalı
		kontrol("mavi dış kule nexustan 82 blok (haritanın kulesi)", disZ - mn.z, Math.abs(disZ - mn.z - 82.0) < 1.0);
		// Köprü kuleleri koridoru kapatır (kullanıcı, 12.12.2026: "ikinci kulelerin menzili koridoru kapatmaya yetmiyor"):
		// köprünün kenarından yürüyen (kuleden KENAR blok yanda; kurulumda bloklardan ölçülür) kulenin en az 10 blok önünde vurulur.
		// LoL'ün düz 750 birimlik dairesiyle bu pencere yalnız 6 bloktu.
		double enAz = Double.MAX_VALUE;
		boolean seritler = true;
		for (HaritaTanimi.Yapi y : t.yapilar()) {
			if (!y.tur.equals("dis") && !y.tur.equals("inhibKule")) continue;
			double menzil = y.menzilBlok == null ? com.kuzencraft.sampiyonlar.mac.Kule.lolMenzili() : y.menzilBlok;
			enAz = Math.min(enAz, Math.sqrt(Math.max(0, Math.pow(menzil + 0.3, 2) - KENAR * KENAR)));
			seritler &= y.serit != null && y.serit.length == 3 && y.serit[1] <= -KENAR && y.serit[2] >= KENAR;
		}
		kontrol("köprü kuleleri kenardan yürüyeni en az 10 blok önde vurur (dış + inhibitör kulesi)", enAz, enAz >= 10);
		kontrol("köprü kulelerinin şeridi yürünür köprüyü kapsar", seritler, seritler);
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
		kontrol("kayıt kendi dosyasında, noktalar tanımdan (SR kaydı yok)", kayit, kayit.equals("aram true 1280.5,81.0,-135.5 yapı 10 true false"));

		// Kurulan bloklar yerinde: nexus işareti (beacon), dış kule tepeleri, köprü zemini (y 80) ve üstü açık, köprü dışı uçurum
		String bloklar = s.computeOnServer(x -> {
			ServerLevel l = VadiBoyutu.seviye(x);
			return ad(l, 1280, 81, -113) + " " + ad(l, 1280, 81, 112) + " | " + ad(l, 1280, 86, -31) + " " + ad(l, 1280, 86, 30)
					+ " | " + (ad(l, 1280, 80, 0).equals("air") ? "bos" : "zemin") + " " + ad(l, 1280, 82, 0) + " " + ad(l, 1280, 83, 0)
					+ " | " + ad(l, 1340, 85, 0);
		});
		kontrol("nexus, kule tepesi, köprü zemini, uçurum", bloklar,
				bloklar.equals("beacon beacon | chiseled_stone_bricks chiseled_stone_bricks | zemin air air | air"));
		// 11.12.2026: köprünün çevresindeki karlı arazi yok (yalnız köprü, üsler ve ayaklar); düşülen yerlerde görünmez duvar
		String arazi = s.computeOnServer(x -> {
			ServerLevel l = VadiBoyutu.seviye(x);
			int dolu = 0, kopruAlti = 0;
			for (int y = 0; y < 120; y++) {
				for (int[] k : new int[][] {{1340, 0}, {1200, -60}, {1380, 120}, {1280, -185}}) if (!l.getBlockState(new BlockPos(k[0], y, k[1])).isAir()) dolu++;
			}
			for (int y = 33; y < 75; y++) if (!l.getBlockState(new BlockPos(1280, y, 0)).isAir()) kopruAlti++;
			boolean orta = false;
			for (int y = 78; y <= 87; y++) orta |= l.getBlockState(new BlockPos(1290, y, 0)).is(net.minecraft.world.level.block.Blocks.BARRIER);
			return dolu + " " + kopruAlti + " " + (orta ? "bariyer" : "acik");
		});
		kontrol("köprü dışı arazi yok, köprünün altı boş, ortadaki boşlukta bariyer", arazi, arazi.equals("0 0 bariyer"));
		// Köprünün yürünür eni iki kulenin hizasında (zemin katı, üstünde iki blok boş): x 1268..1292 → kule (1280,5) kenardaki
		// oyuncunun merkezine (blok kenarından 0,3 içeride) 12,2 blok; katalog() kule menzilini bununla ölçer
		String en = s.computeOnServer(x -> {
			ServerLevel l = VadiBoyutu.seviye(x);
			StringBuilder sb = new StringBuilder();
			for (int zz : new int[] {-63, -31, 30, 62}) {
				int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
				for (int xx = 1255; xx <= 1305; xx++) {
					boolean yurunur = false;
					for (int y = 80; y <= 81; y++) {
						yurunur |= !l.getBlockState(new BlockPos(xx, y, zz)).getCollisionShape(l, new BlockPos(xx, y, zz)).isEmpty()
								&& l.getBlockState(new BlockPos(xx, y + 1, zz)).getCollisionShape(l, new BlockPos(xx, y + 1, zz)).isEmpty()
								&& l.getBlockState(new BlockPos(xx, y + 2, zz)).getCollisionShape(l, new BlockPos(xx, y + 2, zz)).isEmpty();
					}
					if (!yurunur) continue;
					min = Math.min(min, xx);
					max = Math.max(max, xx);
				}
				sb.append(min).append('-').append(max).append(' ');
			}
			return sb.toString().trim();
		});
		kontrol("köprünün yürünür eni kulelerin hizasında x 1268..1292 (kule menzili ölçüsünün dayanağı)", en,
				en.equals("1268-1292 1268-1292 1268-1292 1268-1292"));
		// Simetri (z ↔ −1−z): dolu/boş aynı; süs (mavide kar, kırmızıda mor) ve renkler sayılmaz (fark satırda yazılır)
		String ayna = s.computeOnServer(x -> {
			ServerLevel l = VadiBoyutu.seviye(x);
			int fark = 0, hepsi = 0;
			for (int xx = 1250; xx <= 1310; xx += 3) {
				for (int zz = 0; zz < 150; zz += 3) {
					for (int y = 80; y <= 92; y++) {
						boolean a = l.getBlockState(new BlockPos(xx, y, zz)).isAir(), b = l.getBlockState(new BlockPos(xx, y, -1 - zz)).isAir();
						hepsi++;
						if (a != b) fark++;
					}
				}
			}
			return fark + "/" + hepsi;
		});
		satir("ayna farkı " + ayna);
		int fark = Integer.parseInt(ayna.split("/")[0]), hepsi = Integer.parseInt(ayna.split("/")[1]);
		kontrol("kurulu harita ayna simetrik (dolu/boş, %5'ten az fark)", ayna, fark * 20 < hepsi);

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
		String[][] bakislar = {{"us", "1280.5 84 -135.5 0 10"}, {"orta", "1280.5 83 -3 0 4"}, {"yandan", "1360.5 110 0 90 35"},
				{"uctan", "1280.5 105 -170 0 25"}, {"kirmizi", "1280.5 84 135.5 180 10"}};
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

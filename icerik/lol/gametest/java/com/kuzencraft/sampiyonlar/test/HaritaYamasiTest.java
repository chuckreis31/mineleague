package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.HaritaOnarim;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiPaketi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Harita yaması ({@code vadi_haritasi/yama.json}, {@link VadiPaketi#tasimalar}): GB köşesindeki kaya sütununun tepesindeki
 * geyik heykeli yanındaki düz taş platforma taşındı (kullanıcı isteği, 20 Kasım 2026; maske o köşeyi kesiyor). Referansta
 * ({@link VadiPaketi}: yerleşim + onarım) eski yer boş, yeni yerde 39 blok, bacaklar (4 ladin çit) y 16'da, kayanın yosunu
 * yerinde; ayrı boyut kurulumundan ({@code /vadi kur onay}: ham parçalar) sonra paket hazır olunca yama yazılır: dünyadaki iki kutu
 * referansla bire bir aynı, yeni yer maskede. Ekran görüntüleri: yama-geyik-yeni, yama-geyik-eski.
 */
public class HaritaYamasiTest extends TestTabani {
	/** Geyiğin blok sayısı (paketteki kaya tepesinde sayıldı: 4 + 9 + 10 + 4 + 6 + 6). */
	private static final int GEYIK_BLOK = 39;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("vadi kur onay");
			int t = bekle(20 * 60, sv -> !VadiHaritasi.kuruluyor());
			kontrol("harita kuruldu", t, t >= 0);
			int to = bekle(20 * 60, sv -> !HaritaOnarim.suruyor() && VadiPaketi.hazir());
			kontrol("paket hazir, onarim yok", to, to >= 0);
			c.waitTicks(5); // yama, paket hazır olduktan sonraki ilk tick'te yazılır

			var tasima = s.computeOnServer(sv -> VadiPaketi.tasimalar().stream().filter(x -> x.ad().equals("geyik")).findFirst().orElse(null));
			kontrol("yamada geyik var", String.valueOf(tasima), tasima != null);
			if (tasima == null) {
				bitir("HaritaYamasi");
				return;
			}
			BoundingBox kaynak = tasima.kutu(), hedef = tasima.hedef();

			// Referans (yerel): eski yerde geyik bloğu yok, yeni yerde 39; bacaklar y16, kayanın yosunu yerinde
			String ref = s.computeOnServer(sv -> {
				int eski = say(kaynak, tasima.bloklar(), (x, y, z) -> VadiPaketi.blok(x, y, z));
				int yeni = say(hedef, tasima.bloklar(), (x, y, z) -> VadiPaketi.blok(x, y, z));
				int bacak = 0;
				for (int[] b : new int[][] {{-31, 207}, {-32, 206}, {-33, 209}, {-34, 208}}) {
					if (VadiPaketi.blok(b[0] + 26, 16, b[1] - 13).is(Blocks.SPRUCE_FENCE)) bacak++;
				}
				int yosun = 0;
				for (int x = kaynak.minX(); x <= kaynak.maxX(); x++)
					for (int z = kaynak.minZ(); z <= kaynak.maxZ(); z++) if (VadiPaketi.blok(x, 23, z).is(net.minecraft.tags.BlockTags.WOOL_CARPETS)) yosun++;
				int hali = 0;
				for (int x = hedef.minX(); x <= hedef.maxX(); x++)
					for (int z = hedef.minZ(); z <= hedef.maxZ(); z++) if (VadiPaketi.blok(x, 16, z).is(net.minecraft.tags.BlockTags.WOOL_CARPETS)) hali++;
				return eski + " " + yeni + " " + bacak + " " + yosun + " " + hali + " " + VadiYerlesimi.maskede(-6, 194);
			});
			String[] r = ref.split(" ");
			kontrol("referans: eski yer bos, yeni yerde " + GEYIK_BLOK + " blok, 4 bacak y16 (" + ref + ")", ref,
					r[0].equals("0") && r[1].equals(String.valueOf(GEYIK_BLOK)) && r[2].equals("4"));
			kontrol("referans: kayanin yosunu yerinde, hedefte geyigin altinda hali yok, yeni yer maskede", ref,
					Integer.parseInt(r[3]) > 5 && r[4].equals("0") && r[5].equals("true"));

			// Ayrı boyut: dünyadaki iki kutu referansla bire bir aynı (ham parçalara yama onarımla konmuş olmalı)
			String dunyada = s.computeOnServer(sv -> {
				ServerLevel v = VadiBoyutu.seviye(sv);
				if (v == null) return "boyut yok";
				int fark = 0;
				StringBuilder ornek = new StringBuilder();
				for (BoundingBox k : new BoundingBox[] {kaynak, hedef}) {
					for (int x = k.minX(); x <= k.maxX(); x++)
						for (int y = k.minY(); y <= k.maxY(); y++)
							for (int z = k.minZ(); z <= k.maxZ(); z++) {
								BlockPos p = new BlockPos(x, y, z);
								v.getChunk(x >> 4, z >> 4);
								BlockState olmali = VadiPaketi.blok(x, y, z), var = v.getBlockState(p);
								if (olmali != var) {
									fark++;
									if (ornek.length() < 300) ornek.append(String.format(Locale.ROOT, "(%d,%d,%d) %s!=%s ", x, y, z, var, olmali));
								}
							}
				}
				int yeni = say(hedef, tasima.bloklar(), (x, y, z) -> v.getBlockState(new BlockPos(x, y, z)));
				return fark + " fark, yeni yerde " + yeni + " " + ornek;
			});
			kontrol("ayri boyut: eski ve yeni yer referansla ayni", dunyada, dunyada.startsWith("0 fark, yeni yerde " + GEYIK_BLOK));

			// Dolgu (Ar-Ge 16 G1-2): ejder çukurunun arkasındaki uçurum bariyerle dolu; referans ve dünya aynı, düşen oyuncu
			// uçurumun dibine (y 6) inmez, bariyerin üstünde (y 13) durur
			String dolgu = s.computeOnServer(sv -> {
				var d = VadiPaketi.dolgular().stream().filter(x -> x.ad().equals("ejder_ucurumu")).findFirst().orElse(null);
				if (d == null) return "dolgu yok";
				ServerLevel v = VadiBoyutu.seviye(sv);
				int bariyer = 0, fark = 0;
				for (int[] k : d.kutular())
					for (int x = k[0]; x <= k[2]; x++)
						for (int z = k[1]; z <= k[3]; z++)
							for (int y = d.y0(); y <= d.y1(); y++) {
								if (VadiPaketi.blok(x, y, z).is(Blocks.BARRIER)) bariyer++;
								if (v != null && v.getBlockState(new BlockPos(x, y, z)) != VadiPaketi.blok(x, y, z)) fark++;
							}
				return bariyer + " " + fark;
			});
			String[] dr = dolgu.split(" ");
			kontrol("dolgu: ucurum bariyerli (referans), ayri boyutta ayni (" + dolgu + ")", dolgu,
					dr.length == 2 && Integer.parseInt(dr[0]) > 500 && dr[1].equals("0"));
			String ad = gercekAd(s);
			s.runCommand("gamemode survival " + ad);
			s.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp %s 18.5 15 118.5", ad));
			c.waitTicks(40);
			double dusus = s.computeOnServer(sv -> sv.getPlayerList().getPlayers().getFirst().getY());
			kontrol("ejder ucurumuna dusulmez (y >= 13)", dusus, dusus >= 12.99);

			// Ekran görüntüleri
			s.runCommand("gamemode spectator " + ad);
			ekran(dunya, String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp %s 4 22 204 136 15", ad), "yama-geyik-yeni");
			ekran(dunya, String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp %s -20 31 216 126 25", ad), "yama-geyik-eski");
		}
		bitir("HaritaYamasi");
	}

	private interface Okuyucu {
		BlockState blok(int x, int y, int z);
	}

	private static int say(BoundingBox k, java.util.Set<net.minecraft.world.level.block.Block> bloklar, Okuyucu o) {
		int n = 0;
		for (int x = k.minX(); x <= k.maxX(); x++)
			for (int y = k.minY(); y <= k.maxY(); y++)
				for (int z = k.minZ(); z <= k.maxZ(); z++) if (bloklar.contains(o.blok(x, y, z).getBlock())) n++;
		return n;
	}

	private void ekran(TestSingleplayerContext dunya, String tp, String ad) {
		s.runCommand(tp);
		c.waitTicks(20);
		dunya.getConnection().waitForChunksRender();
		c.waitTicks(20);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot(ad);
	}
}

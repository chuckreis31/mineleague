package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import com.kuzencraft.sampiyonlar.mac.yerlesim.Insaci;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.Yerlesim;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Hazır haritaya <b>maç içinden</b> bakış (Ar-Ge 21 görsel cila): setin paketini kurar, iki takımı botla doldurup maçı başlatır,
 * oyun saatini ileri alır (kamplar, epikler, minyon dalgaları sahada), sonra sabit kameralardan ekran görüntüsü alır
 * ({@code macbakis-<zaman>-<ad>}). Kameralar {@code -Dsampiyonlar.macBakis=<dosya>} ("ad x y z yaw pitch" satırları;
 * {@code araclar/harita_sanat.py --bolge hepsi} → {@code build/harita_sanat/hepsi/mac_bakislari.txt}). Önce öğlen, sonra gece
 * ({@code -Dsampiyonlar.macBakisZaman=noon,midnight}). Satır sonuna {@code hud} yazılırsa o kare HUD açık alınır.
 * Ölçüm yok: kareler göz içindir. JAVA_TOOL_OPTIONS ile çalıştır (build.gradle'a özellik eklenmedi).
 */
@Katman(Katman.ELLE)
public class MacBakisTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		String dosya = System.getProperty("sampiyonlar.macBakis");
		if (dosya == null) throw TestAtlandi.mod("yalnız -Dsampiyonlar.macBakis=<dosya> ile");
		TumTestler.haritaGerekli();
		c = context;
		List<String[]> bakis = new ArrayList<>();
		try {
			for (String l : Files.readAllLines(Path.of(dosya), StandardCharsets.UTF_8)) {
				l = l.strip();
				if (l.isEmpty() || l.startsWith("#")) continue;
				int i = l.indexOf(' ');
				bakis.add(new String[] {l.substring(0, i), l.substring(i + 1)});
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		// Vadi boyutu sabit saatlidir (dimension_type vadi.json has_fixed_time): gece yalnız gerçek dünyaya yerleşimde olur.
		// Bu yüzden gece kareleri overworld'e yerleştirilmiş haritadan (maçsız, Ar-Ge 13 Yerlesim) alınır.
		String[] zamanlar = System.getProperty("sampiyonlar.macBakisZaman", "noon").split(",");
		List<String> gece = List.of(System.getProperty("sampiyonlar.macBakisGece",
				"m01_orta_kamera,m03_inhibitor_goz,m05_us_kamera,m06_ust_kamera,m09_ejder_kamera,m11_kurtlar,m12_mavi_bekci,m17_nehir_goz,m22_genel_mavi").split(","));
		int dakika = Integer.getInteger("sampiyonlar.macBakisDakika", 21);
		// Doğal dünya (gece aşaması haritayı overworld'e yerleştirir; düz dünyada zemin y −60, yerleşim reddeder)
		try (TestSingleplayerContext dunya = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(st -> st.setSeed("mineleague-yerlesim")).create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			BlockPos merkez = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				var p = oyuncu(sv);
				int x = p.getBlockX(), z = p.getBlockZ();
				l.getChunk(x >> 4, z >> 4);
				return new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
			});
			s.runCommand("vadi kur onay");
			int bekle = 0;
			while (s.computeOnServer(x -> VadiHaritasi.kuruluyor()) && bekle < 20 * 120) {
				c.waitTicks(10);
				bekle += 10;
			}
			s.runOnServer(x -> VadiNoktalari.unut());
			s.runCommand("gamerule advance_time false");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_weather false");
			s.runCommand("weather clear");
			String ad = gercekAd(s); // @p bot seçebilir (botlar oyuncu listesinde)
			s.runCommand("gamemode spectator " + ad);
			if (!gece.isEmpty() && !gece.getFirst().isEmpty()) geceBakisi(context, ad, bakis, gece, merkez);
			if (zamanlar[0].isBlank()) {
				bitir("Maç içi bakış (yalnız gece)");
				return;
			}
			// Oyuncu maça katılmaz (katılımcıyı maç kuralları üsse / yere alır): izleyici kamerası, iki takım botla dolu
			s.runCommand("vadi bot doldur");
			String hata = s.computeOnServer(Mac::baslat);
			kontrol("maç başladı", hata, hata == null);
			int t = 0;
			while (Mac.asama() != Mac.Asama.OYUN && t < 20 * 200) {
				c.waitTicks(20);
				t += 20;
				c.runOnClient(mc -> mc.gui.setScreen(null));
			}
			kontrol("oyun aşaması", Mac.asama(), Mac.asama() == Mac.Asama.OYUN);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			// Önce 1:40'a (kamplar doğar, ilk dalgalar yolda), sonra istenen dakikaya (epikler)
			Mac.oyunSuresiAyarla(100 * 20);
			c.waitTicks(20 * 25);
			Mac.oyunSuresiAyarla(dakika * 60 * 20);
			c.waitTicks(20 * 10);
			s.runCommand("gamemode spectator " + ad);
			s.runCommand("execute in sampiyonlar:vadi run tp " + ad + " 0 40 0");
			c.waitTicks(40);
			int eskiMesafe = context.computeOnClient(mc -> mc.options.renderDistance().get());
			context.runOnClient(mc -> mc.options.renderDistance().set(12));
			for (String zaman : zamanlar) {
				s.runCommand("time set " + zaman);
				for (String[] b : bakis) {
					boolean hud = b[1].endsWith(" hud");
					String konum = hud ? b[1].substring(0, b[1].length() - 4) : b[1];
					context.runOnClient(mc -> {
						if (mc.gui.hud.isHidden() == hud) mc.gui.hud.toggle();
					});
					s.runCommand("execute in sampiyonlar:vadi run tp " + ad + " " + konum);
					c.waitTicks(70);
					context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
					context.takeScreenshot("macbakis-" + zaman + "-" + b[0]);
				}
			}
			context.runOnClient(mc -> {
				mc.options.renderDistance().set(eskiMesafe);
				if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			});
		}
		bitir("Maç içi bakış");
	}

	/** Haritayı overworld'e (oyuncunun yanına) yerleştirir, gece yarısı seçilen kameralardan kare alır, yerleşimi kaldırır. */
	private void geceBakisi(ClientGameTestContext context, String ad, List<String[]> bakis, List<String> secim, BlockPos merkez) {
		s.runCommand("execute in minecraft:overworld run tp " + ad + " " + merkez.getX() + " " + (merkez.getY() + 5) + " " + merkez.getZ());
		c.waitTicks(20);
		String hata = s.computeOnServer(sv -> String.valueOf(Yerlesim.dogrula(sv, sv.overworld(), Yerlesim.merkezden(sv.overworld(), merkez), null)));
		satir("gece: yerleşim doğrulama " + hata + " (merkez " + merkez.toShortString() + ")");
		s.runCommand(String.format(Locale.ROOT, "execute as %s in minecraft:overworld run vadi yerlestir %d %d %d onay", ad, merkez.getX(), merkez.getY(), merkez.getZ()));
		c.waitTicks(5);
		int t = bekle(20 * 60 * 15, sv -> !Insaci.calisiyor());
		VadiYerlesimi yer = s.computeOnServer(Yerlesim::etkin);
		kontrol("gece: yerleşim kuruldu (" + t + " tick)", yer, yer != null);
		if (yer == null) return;
		s.runCommand("gamerule advance_time false");
		s.runCommand("time set midnight");
		context.runOnClient(mc -> {
			mc.options.renderDistance().set(12);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		for (String[] b : bakis) {
			if (!secim.contains(b[0])) continue;
			String[] p = b[1].split(" ");
			String konum = String.format(Locale.ROOT, "%.1f %.1f %.1f %s %s", Double.parseDouble(p[0]) + yer.kx(), Double.parseDouble(p[1]) + yer.ky(),
					Double.parseDouble(p[2]) + yer.kz(), p[3], p[4]);
			s.runCommand("execute in minecraft:overworld run tp " + ad + " " + konum);
			c.waitTicks(80);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("macbakis-gece-" + b[0]);
		}
		s.runCommand("time set noon");
		s.runCommand("vadi yerlesim kaldir onay");
		bekle(20 * 60 * 15, sv -> !Insaci.calisiyor());
	}
}

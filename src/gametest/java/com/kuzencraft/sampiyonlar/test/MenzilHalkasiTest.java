package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.efekt.MenzilHalkasi;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Otomatik saldırı menzili halkası: maçta yakın dövüşçü (Kılıç Ustası) ve menzilli (Buz Okçusu) için istemcide çizilen
 * halkanın yarıçapı sunucunun {@link OtomatikSaldiri#halkaMenzili} değerine eşit; kenarı halkanın hemen içindeki kukla
 * vurulur, hemen dışındaki vurulmaz. Üçüncü ve birinci şahıs ekran görüntüsü; K tuşu halkayı kapatıp açar.
 */
@Katman(Katman.GECE)
public class MenzilHalkasiTest extends TestTabani {
	public MenzilHalkasiTest() {
		super("HALKA");
		bicim = "%.3f";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(100.5, -60, 0.5, 90);
				n.yapilar = new ArrayList<>(List.of(new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "dis", 55.5, 0.5)));
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kilic_ustasi")); // seçim aşaması bitsin
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			s.runOnServer(sv -> {
				for (VadiYapisi y : Yapilar.hepsi()) if (y instanceof Kule k) k.menzilAyarla(1);
			});
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));

			sampiyon("kilic_ustasi", "yakin");
			sampiyon("buz_okcusu", "menzilli");
			// Parti 15: Minik Topçu'nun Nişan Al pasifi (18. seviyede +167,65 menzil) halkaya ve vuruşa yansır
			sampiyon("minik_topcu", "pasif menzil (sv 18)", 18);
			double tr = s.computeOnServer(sv -> OtomatikSaldiri.halkaMenzili(oyuncu(sv), AbilityManager.durum(oyuncu(sv))));
			double beklenen = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(550 + 167.65) + OtomatikSaldiri.MENZIL_PAYI;
			kontrol("Minik Topcu sv18: halka = 717,65 birim + pay", tr, Math.abs(tr - beklenen) < 0.01);

			// K tuşu: kapat → çizilmez, aç → yine çizilir
			c.getInput().pressKey(o -> SampiyonlarClient.MENZIL_TUSU);
			c.waitTicks(3);
			boolean kapali = c.computeOnClient(mc -> !MenzilHalkasi.acik && MenzilHalkasi.sonYaricap == 0);
			kontrol("K tusu halkayi kapatti", 0, kapali);
			c.getInput().pressKey(o -> SampiyonlarClient.MENZIL_TUSU);
			c.waitTicks(3);
			boolean acik = c.computeOnClient(mc -> MenzilHalkasi.acik && MenzilHalkasi.sonYaricap > 0);
			kontrol("K tusu halkayi yeniden acti", 0, acik);

			c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
			s.runOnServer(Mac::iptal);
			s.runOnServer(sv -> Minyonlar.sifirla());
			Minyonlar.dalgalarKapali = false;
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Menzil halkası testleri başarısız: " + hatalar);
	}

	private void sampiyon(String id, String ad) {
		sampiyon(id, ad, 0);
	}

	/** @param seviye 0 = maçtaki seviye (değiştirme) */
	private void sampiyon(String id, String ad, int seviye) {
		s.runOnServer(sv -> { // maçta seçim kilitli: doğrudan değiştir
			AbilityManager.sampiyonSec(oyuncu(sv), com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get(id));
			if (seviye > 0) AbilityManager.durum(oyuncu(sv)).statlar.seviye = seviye;
			com.kuzencraft.sampiyonlar.stat.StatMotoru.uygula(oyuncu(sv), AbilityManager.durum(oyuncu(sv)).statlar);
		});
		c.waitTicks(20);
		s.runCommand("tp @p 20.5 -60 0.5 -90 30");
		c.waitTicks(15);
		double sunucu = s.computeOnServer(sv -> OtomatikSaldiri.halkaMenzili(oyuncu(sv), AbilityManager.durum(oyuncu(sv))));
		double istemci = c.computeOnClient(mc -> MenzilHalkasi.sonYaricap);
		System.out.printf("[HALKA] %s: sunucu %.3f istemci %.3f%n", id, sunucu, istemci);
		kontrol(ad + ": halka cizildi, yaricap = sunucu menzili", istemci, istemci > 1 && Math.abs(istemci - sunucu) < 0.011);

		// Kenarı halkanın 0.15 içindeki kukla vurulur, 0.4 dışındaki vurulmaz
		kontrol(ad + ": kenari halkanin icindeki kukla vurulur", 0, vurulur(sunucu - 0.15));
		kontrol(ad + ": kenari halkanin disindaki kukla vurulmaz", 0, !vurulur(sunucu + 0.4));

		s.runCommand("tp @p 20.5 -60 0.5 -90 30");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(10);
		c.takeScreenshot("menzil-halkasi-" + ad + "-3sahis");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		s.runCommand("tp @p 20.5 -60 0.5 -90 45");
		c.waitTicks(10);
		c.takeScreenshot("menzil-halkasi-" + ad + "-1sahis");
	}

	/** Oyuncunun önüne, kenarı {@code kenar} blok uzakta kukla koyup otomatik saldırı dener. */
	private boolean vurulur(double kenar) {
		float[] once = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			p.snapTo(20.5, -60, 0.5, -90, 0);
			Kukla k = Kukla.koy(sv.overworld(), Vec3.ZERO, 90, "kirmizi", false);
			k.snapTo(20.5 + kenar + k.getBbWidth() / 2, -60, 0.5, 90, 0);
			AbilityManager.durum(p).statlar.sonrakiSaldiri = 0;
			float can = k.getHealth();
			boolean olabilir = OtomatikSaldiri.hedefOlabilir(p, k);
			OtomatikSaldiri.dene(p, k);
			System.out.printf("[HALKA]   kenar %.2f hedefOlabilir %s can %.1f -> %.1f takim %s%n", kenar, olabilir, can, k.getHealth(),
					k.getTeam() == null ? "-" : k.getTeam().getName());
			return new float[] {k.getId(), can};
		});
		c.waitTicks(30); // menzilli: mermi varsın
		return s.computeOnServer(sv -> {
			var e = sv.overworld().getEntity((int) once[0]);
			boolean vurdu = e instanceof Kukla k && k.getHealth() < once[1] - 0.01F || e == null;
			Kukla.temizle(sv);
			return vurdu;
		});
	}
}

package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Kamuflaj;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.PusuAslani;
import com.kuzencraft.sampiyonlar.mac.Cali;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.player.Input;

/**
 * 23. parti: Rengar (iç kimlik {@code pusu_aslani}). Hedefler antrenman kuklası (1000 can, 0 zırh / büyü direnci, şampiyon
 * sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, eşya yok,
 * kritik yok). SG 68 + 3×17 = 119, bonus SG 0, YG 0. 1 blok = 56 LoL birimi.
 * <ul>
 *   <li>Pasif: çalıdan 8 blok ötedeki kuklaya vuruş sıçramadır (yanına varır, SG kadar hasar, 1 Vahşet); çalı dışında
 *       aynı uzaklıkta vuruş olmaz.</li>
 *   <li>Q: ilk vuruş +160 + SG×0,05; güçlü (4 Vahşet) +240 + SG×0,2 ve %101 saldırı hızı, beklemedeyken de basılır.</li>
 *   <li>W: 170 büyü, son 1,5 sn'deki hasarın %50'si iyileşir; güçlü 220 + kitle kontrolünden arınma.</li>
 *   <li>E: 235 fiziksel + %90 yavaşlatma; güçlü 305 + kök.</li>
 *   <li>R: %60 hareket hızı, 2 sn sonra kamuflaj, en yakın rakip işaretlenir; kamuflajdan sıçrama, vuruş +SG×1,0 ve R biter.</li>
 * </ul>
 * Ekran görüntüleri: sıçrama, Q, W, E, R kamuflajı, skin önden ve HUD (4 Vahşet).
 */
public class Parti23RengarTest extends TestTabani {
	private static final double SG = 68 + 3 * 17;
	private static final String ID = "pusu_aslani";

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		this.ekranOnEki = "parti23rengar-";
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok

			caliSicramasi();
			yabani();
			kukreme();
			bola();
			avHeyecani();
			gorunum();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> oyuncu(sv).setLastClientInput(Input.EMPTY));
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti23rengar-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("23. parti (Rengar) testleri başarısız: " + hatalar);
	}

	private void sifir() {
		hazirla(ID);
		s.runOnServer(sv -> PusuAslani.vahsetAyarla(durum(sv), 0));
		PusuAslani.sonQ = -1;
		PusuAslani.sonR = -1;
		PusuAslani.sonW = null;
		PusuAslani.sonE = null;
	}

	private void cali(boolean koy) {
		String blok = koy ? "minecraft:tall_grass[half=lower]" : "minecraft:air";
		s.runCommand("fill -2 -60 -2 2 -60 2 " + blok);
		s.runCommand("fill -2 -59 -2 2 -59 2 " + (koy ? "minecraft:tall_grass[half=upper]" : "minecraft:air"));
	}

	private double uzaklik(int k) {
		return s.computeOnServer(sv -> (double) oyuncu(sv).distanceTo(kuklaVarlik(sv, k)));
	}

	// --- Pasif: Görünmez Yırtıcı (çalıdan sıçrama) ------------------------------------------------------------------------------

	private void caliSicramasi() {
		// Çalı yokken 8 blok ötedeki kukla vurulamaz
		sifir();
		int uzak = kukla(0, 8);
		saldir(uzak);
		c.waitTicks(15);
		float yok = kayip(uzak);
		kontrol("Rengar pasif: çalı dışında 8 blok ötesine vuruş yok", yok, yok == 0);
		temizle();

		sifir();
		cali(true);
		c.waitTicks(3);
		boolean icinde = s.computeOnServer(sv -> Cali.icinde(oyuncu(sv)));
		boolean hazir = s.computeOnServer(sv -> PusuAslani.pusuHazir(oyuncu(sv), durum(sv)));
		kontrol("Rengar pasif: oyuncu çalıda", icinde, icinde);
		kontrol("Rengar pasif: çalıda sıçrama hazır", hazir, hazir);
		int k = kukla(0, 8);
		double once = uzaklik(k);
		saldir(k);
		c.waitTicks(3);
		f5Ekran("sicrama");
		c.waitTicks(12);
		double sonra = uzaklik(k);
		float h = kayip(k);
		int vahset = s.computeOnServer(sv -> PusuAslani.vahset(durum(sv)));
		kontrol("Rengar pasif: sıçrama başladı", PusuAslani.sonSicrama, PusuAslani.sonSicrama > 0);
		kontrol("Rengar pasif: kuklanın yanına sıçradı (" + Math.round(once) + " → ? blok)", sonra, sonra < 2.5);
		kontrol("Rengar pasif: sıçrama vuruşu SG = 119", h, Math.abs(h - SG) < 1.5);
		kontrol("Rengar pasif: sıçrama 1 Vahşet", vahset, vahset == 1);
		cali(false);
		temizle();
	}

	// --- Q: Yabani ------------------------------------------------------------------------------------------------------------

	private void yabani() {
		sifir();
		int k = kukla(0, 2);
		yetenek(0);
		saldir(k);
		c.waitTicks(4);
		f5Ekran("q");
		c.waitTicks(4);
		float h = kayip(k);
		double beklenen = 160 + 0.05 * SG;
		int vahset = s.computeOnServer(sv -> PusuAslani.vahset(durum(sv)));
		kontrol("Rengar Q: ek hasar 160 + SG×0,05 = " + Math.round(beklenen), PusuAslani.sonQ, Math.abs(PusuAslani.sonQ - beklenen) < 0.5);
		kontrol("Rengar Q: vuruş + ek = " + Math.round(SG + beklenen), h, Math.abs(h - (SG + beklenen)) < 2);
		kontrol("Rengar Q: ilk vuruşta 1 Vahşet", vahset, vahset == 1);

		// Güçlü Q: 4 Vahşet, Q beklemedeyken de basılır, bekleme değişmez
		int bekleme0 = s.computeOnServer(sv -> durum(sv).sayaclar[0]);
		s.runOnServer(sv -> PusuAslani.vahsetAyarla(durum(sv), 4));
		c.waitTicks(1);
		yetenek(0);
		c.waitTicks(3);
		int bekleme1 = s.computeOnServer(sv -> durum(sv).sayaclar[0]);
		int vahset0 = s.computeOnServer(sv -> PusuAslani.vahset(durum(sv)));
		double sh0 = s.computeOnServer(sv -> st(sv).bonus("saldiriHizi"));
		saldir(k);
		c.waitTicks(6);
		double sh1 = s.computeOnServer(sv -> st(sv).bonus("saldiriHizi"));
		double guclu = 240 + 0.2 * SG;
		kontrol("Rengar Q: beklemedeyken güçlü Q basıldı (Vahşet harcandı)", vahset0, vahset0 == 0);
		kontrol("Rengar Q: güçlü Q beklemeyi uzatmaz (" + bekleme0 + " → " + bekleme1 + ")", bekleme1, bekleme0 > 0 && bekleme1 <= bekleme0);
		kontrol("Rengar Q: güçlü ek hasar 240 + SG×0,2 = " + Math.round(guclu), PusuAslani.sonQ, Math.abs(PusuAslani.sonQ - guclu) < 0.5);
		kontrol("Rengar Q: güçlü Q %101 saldırı hızı", sh1 - sh0, Math.abs((sh1 - sh0) - 1.01) < 0.02);
		temizle();
	}

	// --- W: Savaş Kükremesi -------------------------------------------------------------------------------------------------

	private void kukreme() {
		sifir();
		int k = kukla(0, 3);
		// Gri can: oyuncuya hasar, %50'si W ile geri gelir
		s.runOnServer(sv -> oyuncu(sv).hurtServer(sv.overworld(), oyuncu(sv).damageSources().generic(), 6F));
		c.waitTicks(2);
		double gri = s.computeOnServer(sv -> PusuAslani.griCanTest(oyuncu(sv), durum(sv)));
		float can0 = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		yetenek(1);
		c.waitTicks(2);
		f5Ekran("w");
		float can1 = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		float h = kayip(k);
		double[] w = PusuAslani.sonW;
		kontrol("Rengar W: 170 büyü", h, Math.abs(h - 170) < 1.5);
		kontrol("Rengar W: gri can > 0", gri, gri > 0);
		kontrol("Rengar W: gri can kadar iyileşme", w == null ? -1 : w[2], w != null && Math.abs(w[2] - gri) < 0.5);
		kontrol("Rengar W: can arttı", can1 - can0, can1 > can0);
		int vahset = s.computeOnServer(sv -> PusuAslani.vahset(durum(sv)));
		kontrol("Rengar W: 1 Vahşet", vahset, vahset == 1);

		// Güçlü W: 220 + yavaşlatmadan arınma
		s.runOnServer(sv -> {
			PusuAslani.vahsetAyarla(durum(sv), 4);
			KitleKontrol.yavaslat(oyuncu(sv), 60, 0.5);
		});
		c.waitTicks(2);
		double yavas0 = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(oyuncu(sv)));
		yetenek(1);
		c.waitTicks(2);
		double yavas1 = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(oyuncu(sv)));
		double[] g = PusuAslani.sonW;
		kontrol("Rengar W: güçlü hasar 220", g == null ? -1 : g[0], g != null && Math.abs(g[0] - 220) < 0.5);
		kontrol("Rengar W: güçlü arınma (" + yavas0 + " → " + yavas1 + ")", yavas1, yavas0 > 0.3 && yavas1 < 0.01);
		temizle();
	}

	// --- E: Bola Atışı -------------------------------------------------------------------------------------------------------

	private void bola() {
		sifir();
		int k = kukla(0, 6);
		yetenek(2);
		c.waitTicks(12);
		f5Ekran("e");
		float h = kayip(k);
		double yavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, k)));
		kontrol("Rengar E: 235 fiziksel", h, Math.abs(h - 235) < 1.5);
		kontrol("Rengar E: %90 yavaşlatma", yavas, Math.abs(yavas - 0.9) < 0.02);
		temizle();

		sifir();
		int k2 = kukla(0, 6);
		s.runOnServer(sv -> PusuAslani.vahsetAyarla(durum(sv), 4));
		yetenek(2);
		c.waitTicks(12);
		float h2 = kayip(k2);
		boolean kok = s.computeOnServer(sv -> KitleKontrol.kokluMu(kuklaVarlik(sv, k2)));
		kontrol("Rengar E: güçlü 305 fiziksel", h2, Math.abs(h2 - 305) < 1.5);
		kontrol("Rengar E: güçlü kök", kok, kok);
		temizle();
	}

	// --- R: Av Heyecanı ------------------------------------------------------------------------------------------------------

	private void avHeyecani() {
		sifir();
		int k = kukla(0, 8);
		double hiz0 = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		yetenek(3);
		c.waitTicks(2);
		double hiz1 = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		boolean kamuflajErken = s.computeOnServer(sv -> Kamuflaj.aktif(oyuncu(sv)));
		kontrol("Rengar R: %60 hareket hızı", hiz1 - hiz0, Math.abs((hiz1 - hiz0) - 0.6) < 0.01);
		kontrol("Rengar R: kamuflaj 2 sn sonra (henüz yok)", kamuflajErken, !kamuflajErken);
		c.waitTicks(44);
		boolean kamuflaj = s.computeOnServer(sv -> Kamuflaj.aktif(oyuncu(sv)));
		int isaret = s.computeOnServer(sv -> PusuAslani.isaretli(durum(sv)));
		boolean hazir = s.computeOnServer(sv -> PusuAslani.pusuHazir(oyuncu(sv), durum(sv)));
		kontrol("Rengar R: 2 sn sonra kamuflaj", kamuflaj, kamuflaj);
		kontrol("Rengar R: en yakın rakip işaretlendi", isaret, isaret == k);
		kontrol("Rengar R: kamuflajda sıçrama hazır", hazir, hazir);
		f5Ekran("r-kamuflaj");
		saldir(k);
		c.waitTicks(15);
		float h = kayip(k);
		double sonra = uzaklik(k);
		boolean bitti = s.computeOnServer(sv -> !PusuAslani.avAktif(durum(sv)) && !Kamuflaj.aktif(oyuncu(sv)));
		kontrol("Rengar R: kamuflajdan kuklanın yanına sıçradı", sonra, sonra < 2.5);
		kontrol("Rengar R: vuruş ek hasarı SG×1,0", PusuAslani.sonR, Math.abs(PusuAslani.sonR - SG) < 0.5);
		kontrol("Rengar R: sıçrama vuruşu SG + SG = " + Math.round(2 * SG), h, Math.abs(h - 2 * SG) < 2);
		kontrol("Rengar R: vuruşla bitti (kamuflaj kalktı)", bitti, bitti);
		temizle();
	}

	// --- Görünüm ------------------------------------------------------------------------------------------------------------

	private void gorunum() {
		sifir();
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			mc.gui.hud.getChat().clearMessages(false);
		});
		c.waitTicks(4);
		c.takeScreenshot(ekranOnEki + "skin-on");
		s.runOnServer(sv -> PusuAslani.vahsetAyarla(durum(sv), 4));
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		c.waitTicks(25);
		c.takeScreenshot(ekranOnEki + "hud");
		s.runOnServer(sv -> PusuAslani.vahsetAyarla(durum(sv), 0));
	}
}

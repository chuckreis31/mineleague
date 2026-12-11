package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.client.AtisAyarEkrani;
import com.kuzencraft.sampiyonlar.client.AtisAyari;
import com.kuzencraft.sampiyonlar.client.AtisAyari.Mod;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.efekt.Gosterge;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;

/**
 * B11 (Yuva başına hızlı / göstergeli / normal atış ayarı ve {@link AtisAyarEkrani}):
 * <ul>
 *   <li>X ile {@link AtisAyarEkrani} açılır, yerleşim sorunsuzdur, yapılan seçimler {@code config/sampiyonlar-atis.json}'a kaydedilir.</li>
 *   <li>Q = Hızlı (hemen), W = Normal (tuş bırakılınca nişan açık kalır, sağ tık iptal eder, sol tık atar), E = Göstergeli (bırakınca atar).</li>
 *   <li>{@link SampiyonlarClient#hizliAtis} ve N tuşu geriye dönük uyumludur.</li>
 * </ul>
 */
@Katman(Katman.HIZLI)
public class AtisAyariTest extends TestTabani {
	public AtisAyariTest() {
		bicim = "%.0f";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		Path dosya = FabricLoader.getInstance().getConfigDir().resolve("sampiyonlar-atis.json");
		byte[] yedek = null;
		boolean vardi = Files.exists(dosya);
		try {
			if (vardi) yedek = Files.readAllBytes(dosya);
		} catch (Exception ignored) {}

		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("effect give @a minecraft:resistance infinite 255 true");
			hazirla("kara_buyucu");
			c.waitTicks(5);

			// --- 1. X tuşuyla AtisAyarEkrani açılır ---
			c.getInput().pressKey(SampiyonlarClient.ATIS_AYAR_TUSU);
			c.waitTicks(3);
			boolean acildi = c.computeOnClient(mc -> mc.gui.screen() instanceof AtisAyarEkrani);
			kontrol("X tusu AtisAyarEkrani acti", acildi ? 1 : 0, acildi);
			List<String> sorunlar = c.computeOnClient(AtisAyarEkrani::yerlesimSorunlari);
			kontrol("AtisAyarEkrani yerlesim sorunsuz (" + sorunlar + ")", sorunlar.size(), sorunlar.isEmpty());

			// Yuva ayarlarını tıkla: Q=Hızlı, W=Normal, Z=Basılı tut
			tikla(c.computeOnClient(mc -> AtisAyarEkrani.dugmeKonumu(mc, "yetenek_0_hizli")));
			tikla(c.computeOnClient(mc -> AtisAyarEkrani.dugmeKonumu(mc, "yetenek_1_normal")));
			tikla(c.computeOnClient(mc -> AtisAyarEkrani.dugmeKonumu(mc, "yalniz_basili_tut")));
			tikla(c.computeOnClient(mc -> AtisAyarEkrani.dugmeKonumu(mc, "tab_kamera_serbest")));
			c.waitTicks(2);
			c.takeScreenshot("atisayar-ekrani");

			// Disk kalıcılığı kontrolü
			AtisAyari.yukle();
			Mod qMod = c.computeOnClient(mc -> AtisAyari.get().yetenekModu(0));
			Mod wMod = c.computeOnClient(mc -> AtisAyari.get().yetenekModu(1));
			Mod eMod = c.computeOnClient(mc -> AtisAyari.get().yetenekModu(2));
			boolean zBas = c.computeOnClient(mc -> AtisAyari.get().yalnizSampiyonBasiliTut);
			boolean tabKamera = c.computeOnClient(mc -> !AtisAyari.get().tabFareSerbest);
			kontrol("skor tablosu ayari diskten yuklendi (kamera serbest)", tabKamera ? 1 : 0, tabKamera);
			kontrol("AtisAyari diskten yuklendi (Q=HIZLI, W=NORMAL, E=GOSTERGELI, Z=basiliTut)",
					qMod == Mod.HIZLI && wMod == Mod.NORMAL && eMod == Mod.GOSTERGELI && zBas ? 1 : 0,
					qMod == Mod.HIZLI && wMod == Mod.NORMAL && eMod == Mod.GOSTERGELI && zBas);

			// X ile ekranı kapat
			c.getInput().pressKey(SampiyonlarClient.ATIS_AYAR_TUSU);
			c.waitTicks(3);
			boolean kapandi = c.computeOnClient(mc -> mc.gui.screen() == null);
			kontrol("X tusu AtisAyarEkrani kapatti", kapandi ? 1 : 0, kapandi);

			// --- 2. Yuva başına davranış: Q=HIZLI, W=NORMAL, E=GOSTERGELI ---
			// Q (HIZLI): basılı tutunca hemen atar
			c.getInput().holdKey(SampiyonlarClient.TUSLAR[0]);
			c.waitTicks(3);
			int qSayac = sayac(0);
			c.getInput().releaseKey(SampiyonlarClient.TUSLAR[0]);
			kontrol("Q (HIZLI): basili tutarken hemen atildi", qSayac, qSayac > 0);

			// W (NORMAL): bas-bırak yapınca gösterge açık kalır, sağ tık iptal eder
			c.getInput().pressKey(SampiyonlarClient.TUSLAR[1]);
			c.waitTicks(4);
			int wBekleyen = c.computeOnClient(mc -> SampiyonlarClient.normalNisanYuva());
			boolean gostergeVar = c.computeOnClient(mc -> Gosterge.aktif != null);
			int wSayac0 = sayac(1);
			kontrol("W (NORMAL): birakinca nisan acik, henuz atilmadi", wBekleyen, wBekleyen == 1 && gostergeVar && wSayac0 == 0);
			c.takeScreenshot("atisayar-normal-nisan");

			// Sağ tık iptali
			c.getInput().pressKey(o -> o.keyUse);
			c.waitTicks(3);
			int wIptal = c.computeOnClient(mc -> SampiyonlarClient.normalNisanYuva());
			kontrol("W (NORMAL): sag tik iptal etti", wIptal, wIptal == -1 && sayac(1) == 0);

			// Yeniden W + sol tıkla atış
			c.getInput().pressKey(SampiyonlarClient.TUSLAR[1]);
			c.waitTicks(3);
			c.getInput().pressKey(o -> o.keyAttack);
			c.waitTicks(4);
			int wSonra = c.computeOnClient(mc -> SampiyonlarClient.normalNisanYuva());
			int wSayac1 = sayac(1);
			kontrol("W (NORMAL): sol tikla atildi ve nisan kapandi", wSayac1, wSayac1 > 0 && wSonra == -1);

			// E (GOSTERGELI): basılı tutunca bekle, bırakınca at
			c.getInput().holdKey(SampiyonlarClient.TUSLAR[2]);
			c.waitTicks(4);
			int eBasili = sayac(2);
			c.getInput().releaseKey(SampiyonlarClient.TUSLAR[2]);
			c.waitTicks(4);
			int eBirakti = sayac(2);
			kontrol("E (GOSTERGELI): basiliyken bekle, birakinca at", eBirakti, eBasili == 0 && eBirakti > 0);

			// --- 3. Geriye dönük uyumluluk: SampiyonlarClient.hizliAtis ---
			c.runOnClient(mc -> SampiyonlarClient.hizliAtis = true);
			c.waitTicks(2);
			Mod wHizli = c.computeOnClient(mc -> SampiyonlarClient.yetenekModu(1));
			kontrol("hizliAtis=true AtisAyari'ni HIZLI yapti", wHizli == Mod.HIZLI ? 1 : 0, wHizli == Mod.HIZLI);
		} finally {
			try {
				if (vardi && yedek != null) Files.write(dosya, yedek);
				else Files.deleteIfExists(dosya);
			} catch (Exception ignored) {}
		}
		bitir("Atis ayari");
	}

	private int sayac(int slot) {
		return s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[slot]);
	}

	private void tikla(int[] k) {
		c.getInput().setCursorPos(k[0], k[1]);
		c.waitTicks(1);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(1);
	}
}

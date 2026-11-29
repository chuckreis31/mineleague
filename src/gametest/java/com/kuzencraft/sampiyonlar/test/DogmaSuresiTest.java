package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.Mac;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * Yeniden doğma süresi LoL'deki gibi (Ar-Ge 15 F4; wiki Death, Kasım 2026): seviyenin temel bekleyişi (BRW 10 … 52,5 sn)
 * × (1 + TIF); TIF 15:00'ten sonra yarım dakikada bir %0,425 (15-30), %0,3 (30-45), %1,45 (45-55), en çok %50.
 * Örnekler wiki tablosundan elle hesaplandı.
 */
@Katman(Katman.HIZLI)
public class DogmaSuresiTest extends TestTabani {
	public DogmaSuresiTest() {
		super("DOGMA");
		bicim = "%.0f";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		int dk = 1200;
		// {seviye, oyun tiki, beklenen tick}
		int[][] ornekler = {
				{1, 0, 200},                 // 10 sn
				{3, 5 * dk, 240},            // 12 sn (15:00'ten önce yalnız BRW)
				{18, 14 * dk + 1100, 1050},  // 52,5 sn
				{6, 20 * dk, 334},           // 16 × (1 + 10 × %0,425) = 16,68 sn
				{18, 30 * dk, 1184},         // 52,5 × 1,1275 = 59,19 sn (geç oyunda ≈ 1 dk)
				{18, 45 * dk, 1278},         // 52,5 × 1,2175 = 63,92 sn
				{18, 60 * dk, 1575},         // tavan %50: 78,75 sn
				{11, 40 * dk, 831},          // 35 × (1 + %12,75 + 20 × %0,3) = 41,56 sn
		};
		for (int[] o : ornekler) {
			int sure = Mac.dogmaSuresi(o[0], o[1]);
			kontrol("seviye " + o[0] + ", " + o[1] / dk + ". dk: " + o[2] + " tick", sure, sure == o[2]);
		}
		bitir("Doğma süresi");
	}
}

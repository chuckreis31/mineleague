package com.kuzencraft.sampiyonlar.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * Vitrin (Modrinth/CurseForge galerisi) için 1920x1080 ekran görüntüleri: pencereyi büyütüp GUI ölçeği 3'te ekran
 * görüntüsü üreten testleri sırayla çalıştırır. Varsayılan test listesinde YOK; yalnız
 * {@code gradlew runClientGameTest -Ptest=VitrinTest} ile çalışır. Çıktı build/run/clientGameTest/screenshots.
 * MacTest arayüz bölümünden sonra pencereyi 854x480'e döndürdüğü için en sonda.
 */
@Katman(Katman.ELLE)
public class VitrinTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext c) {
		FabricClientGameTest[] testler = {new KadroTest(), new GorselEfektTest(), new MenzilHalkasiTest(), new DukkanTest(),
				new MacSonuTest(), new MacTest()};
		for (FabricClientGameTest t : testler) {
			c.getInput().resizeWindow(1920, 1080);
			c.runOnClient(mc -> {
				mc.options.guiScale().set(3);
				mc.resizeGui();
			});
			c.waitTicks(3);
			t.runTest(c);
		}
	}
}

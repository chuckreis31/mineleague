package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * Koşucunun kendi sınaması ({@code -Ptest=@deneme}): bilerek düşer. Bir ölçüm geçer, biri kalır; dünyayı açık bırakır ve
 * bir statik kancayı kirletir. {@link TumTestler} bunu "DÜŞTÜ" yazmalı, dünyayı kapatmalı ve sonraki testi
 * ({@link KosucuSonrakiTest}) koşmalı.
 */
@Katman(Katman.DENEME)
public class KosucuDusenTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		context.worldBuilder().create(); // bilerek kapatılmıyor
		Minyonlar.dalgalarKapali = true; // bilerek geri alınmıyor
		kontrol(true);
		kontrol(false);
		throw new AssertionError("bilerek düşen sahte test");
	}

	private void kontrol(boolean tamam) {
		TumTestler.olcum(tamam);
	}
}

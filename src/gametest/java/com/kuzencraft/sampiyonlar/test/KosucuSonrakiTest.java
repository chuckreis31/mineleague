package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * Koşucunun kendi sınaması ({@code -Ptest=@deneme}): {@link KosucuDusenTest}'ten sonra koşar; koşucu ortalığı toplamış
 * mı (ana ekran, dünya kapalı, statik kanca sıfır) ve yeni dünya açılabiliyor mu.
 */
@Katman(Katman.DENEME)
public class KosucuSonrakiTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		boolean anaEkran = context.computeOnClient(mc -> mc.gui.screen() instanceof TitleScreen && mc.level == null);
		TumTestler.olcum(anaEkran);
		TumTestler.olcum(!Minyonlar.dalgalarKapali);
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			TumTestler.olcum(dunya.getServer().computeOnServer(s -> s.getPlayerList().getPlayerCount() == 1));
		}
		if (!anaEkran || Minyonlar.dalgalarKapali) throw new AssertionError("koşucu önceki düşen testten sonra toparlamadı");
	}
}

package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.locale.Language;

/**
 * B8: Ölümde gereksiz "ÖLDÜN" vanilla başlığının kaldırılması: maçta ölünce HUD'daki yeniden doğma
 * sayacı aktif olurken dil dosyalarında artık sampiyonlar.mac.oldun/oldun_alt anahtarları yoktur;
 * ekran görüntüsüyle doğrulanır.
 */
@Katman(Katman.HIZLI)
public class OlumBasligiTest extends TestTabani {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(80.5, -60, 80.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);

			boolean anahtarYok = c.computeOnClient(mc ->
					!Language.getInstance().has("sampiyonlar.mac.oldun") && !Language.getInstance().has("sampiyonlar.mac.oldun_alt"));
			kontrol("sampiyonlar.mac.oldun ve oldun_alt anahtarlari kaldirildi", anahtarYok ? 1 : 0, anahtarYok);

			// Oyuncuyu öldür → izleyiciye geçer ve yeniden doğma süresi başlar (title paketi olmadan)
			s.runCommand("title @a clear");
			s.runOnServer(sv -> oyuncu(sv).hurtServer(sv.overworld(), sv.overworld().damageSources().generic(), 1000F));
			c.waitTicks(4);
			boolean[] durum = s.computeOnServer(sv -> new boolean[] {
					Mac.oluMu(oyuncu(sv)),
					oyuncu(sv).isSpectator(),
					Mac.istatistik(oyuncu(sv)).oluSure > 0
			});
			kontrol("olumde izleyici ve yeniden dogma sayaci calisir", durum[0] && durum[1] && durum[2] ? 1 : 0,
					durum[0] && durum[1] && durum[2]);

			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("olum-basliksiz");

			s.runOnServer(Mac::iptal);
		}
		bitir("Ölüm başlığı kaldırılması (B8)");
	}
}

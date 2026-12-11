package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.client.EsyaHud;
import com.kuzencraft.sampiyonlar.client.MacHud;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.TabEkrani;
import com.kuzencraft.sampiyonlar.client.VurusHissi;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.network.EnvanterPayload;
import com.kuzencraft.sampiyonlar.network.MacPayload;
import com.kuzencraft.sampiyonlar.network.TabloPayload;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * Testlerin değiştirdiği statik kancaları varsayılana döndürür. {@link TumTestler} her testten önce çağırır: bir test
 * yarıda düşse de (geri alma satırına varmadan) sonrakine sızmaz.
 *
 * <p>Sunucu tarafı kancalar oyunun sıfırlama defterinde: sınıfında {@code MacDurumu.kanca("Sinif.alan", () -> alan = ...)}
 * (ör. {@code Minyonlar.dalgalarKapali}, {@code EsyaPasifleri.kritikZar}); buraya yazma. Oyun durumu (maç, şampiyon
 * izleri, sis...) dünya kapanırken {@code MacDurumu.sunucuDur} ile sıfırlanır. Burada yalnız istemci durumu ve henüz
 * deftere girmemiş kancalar kalır.
 */
public final class TestSifirla {
	private TestSifirla() {}

	public static void hepsi(ClientGameTestContext c) {
		// Sunucu tarafı kancalar (dünya kapalıyken çağrılır; sunucu iş parçacığı yok)
		MacDurumu.kancalariSifirla();
		// İstemci durumu (bir önceki dünyadan kalan HUD paketleri, atış modu): testler gibi istemci iş parçacığında
		c.runOnClient(mc -> {
			// Atış ayarları ve dükkân tercihleri defterde (AtisAyari.ornek, DukkanEkrani.tercihler kancaları, yukarıda sıfırlandı);
			// hızlı atış bayrağı sıfırlanan ayardan yeniden türetilir
			SampiyonlarClient.modYenilendi();
			// Fare yakalama defterde olamaz: statik alan değil, pencere durumu (GLFW; yalnız istemci iş parçacığında, mc ile)
			if (mc.mouseHandler.isMouseGrabbed()) mc.mouseHandler.releaseMouse();
			MacHud.durum = MacPayload.BOS;
			TabEkrani.tablo = TabloPayload.BOS;
			EsyaHud.durum = EnvanterPayload.BOS;
			VurusHissi.sonSonuc = -1;
			VurusHissi.sonHedef = -1;
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); // F1 durumu ayarlarla sıfırlanmaz
		});
	}
}

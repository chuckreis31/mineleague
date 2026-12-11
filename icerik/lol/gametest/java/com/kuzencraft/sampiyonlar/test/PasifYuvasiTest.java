package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.AltPanel;
import com.kuzencraft.sampiyonlar.client.EsyaHud;
import com.kuzencraft.sampiyonlar.client.MacHud;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.YetenekHud;
import com.kuzencraft.sampiyonlar.network.EnvanterPayload;
import com.kuzencraft.sampiyonlar.network.MacPayload;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;

/**
 * Şampiyon pasif yuvası (Ar-Ge 23 A7): alt panelde ana rün ile Q arasında, çakışmasız; Deli Hekim'in pasif beklemesi
 * ({@code Champion.pasifBeklemesi}) sunucudakiyle aynı toplamla istemciye gelir ve azalır; sayaç etiketi olan şampiyonun yükü
 * yuvada ({@code Champion.pasifYuku}), olmayanınki 0; ipucu iki dilde çevrilmiş ad verir; şampiyon bırakılınca bekleme
 * verisi sıfırlanır. Görüntüler "pasif-*".
 */
@Katman(Katman.HIZLI)
public class PasifYuvasiTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("gamerule spawn_mobs false");
			c.getInput().resizeWindow(1920, 1080);

			boolean yerlesim = AltPanel.RUN_X + AltPanel.RUN <= AltPanel.PASIF_X && AltPanel.PASIF_X + AltPanel.PASIF < AltPanel.YETENEK_X
					&& AltPanel.PASIF_Y + AltPanel.PASIF <= AltPanel.CAN_Y && AltPanel.ANA_SAG < AltPanel.ESYA_X;
			kontrol("pasif yuvasi run ile Q arasinda, cubuklarin ustunde", AltPanel.PASIF_X, yerlesim);

			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			hazirla("deli_hekim");
			macta();
			// Pasif: ilk sersemletme savuşturulur, bekleme başlar (Parti12Test ile aynı tetik)
			int[] sunucu = s.computeOnServer(sv -> {
				KitleKontrol.sersemlet(oyuncu(sv), 20);
				var d = durum(sv);
				return d.sampiyon.pasifBeklemesi(oyuncu(sv), d);
			});
			c.waitTicks(12);
			int[] istemci = c.computeOnClient(mc -> new int[] {SampiyonlarClient.stat.pasifKalan(), SampiyonlarClient.stat.pasifToplam()});
			satir("Deli Hekim pasif: sunucu " + sunucu[0] + "/" + sunucu[1] + " istemci " + istemci[0] + "/" + istemci[1]);
			kontrol("pasif beklemesi basladi (sunucu)", sunucu[0], sunucu[0] > 0 && sunucu[0] <= sunucu[1]);
			kontrol("istemci toplam = sunucu toplam", istemci[1], istemci[1] == sunucu[1]);
			kontrol("istemci kalan azaliyor", istemci[0], istemci[0] > 0 && istemci[0] < sunucu[0] + 5);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("pasif-bekleme");

			// Yük: sayaç etiketli şampiyon (Ak Melek) yükü yuvaya yazar, etiketsiz (Alev Lordu) yazmaz
			int akMelek = ChampionRegistry.get("ak_melek").pasifYuku(5), alev = ChampionRegistry.get("alev_lordu").pasifYuku(5);
			kontrol("yuk: etiketli sampiyonda 5, etiketsizde 0", akMelek, akMelek == 5 && alev == 0);
			// Bulgu (j): Deli Hekim'in yükü bekleme saniyesi; yuva onu saat gölgesi + geri sayımla gösterir, sağ alta ikinci kez yazılmaz
			var deli = ChampionRegistry.get("deli_hekim");
			kontrol("(j) Deli Hekim: bekleme sayisi yuvada tek (pasif yuku 0, ipucu etiketi duruyor)", deli.pasifYuku(15),
					deli.pasifYuku(15) == 0 && deli.hudYukEtiketi(15) != null);

			// İpucu: ad çevrilmiş (anahtar değil), en az iki satır
			for (String id : new String[] {"deli_hekim", "ak_melek", "alev_lordu"}) {
				List<String> ip = c.computeOnClient(mc -> YetenekHud.pasifIpucu(ChampionRegistry.get(id), 3).stream().map(Component::getString).toList());
				kontrol("ipucu " + id + ": " + (ip.isEmpty() ? "" : ip.get(0)), ip.size(), ip.size() >= 2 && !ip.get(0).startsWith("sampiyonlar."));
			}

			hazirla("ak_melek");
			macta();
			c.waitTicks(8);
			c.takeScreenshot("pasif-ak-melek");

			s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), null));
			c.waitTicks(8);
			int kalan = c.computeOnClient(mc -> SampiyonlarClient.stat.pasifKalan());
			kontrol("sampiyon birakilinca pasif beklemesi 0", kalan, kalan == 0);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		}
		bitir("Pasif yuvasi");
		if (!hatalar.isEmpty()) throw new AssertionError("Pasif yuvası: " + hatalar);
	}

	private void macta() {
		c.runOnClient(mc -> {
			MacHud.durum = new MacPayload(com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN.ordinal(), 0, 600, 0, 0, 0, 0, 0, 0, 0, 0, -1, 100, 100);
			EsyaHud.durum = new EnvanterPayload(true, 500, List.of(), List.of(), false, "", 0, 0, List.of(), List.of(), false,
					EnvanterPayload.Yavru.YOK, "");
		});
	}
}
